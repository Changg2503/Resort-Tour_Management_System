package com.dev.backend.support;

import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.data.jpa.domain.Specification;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Bộ thông dịch tối giản JPA Criteria API cho {@link InMemoryRepositoryAnswer}: chạy Specification của dev trên dữ liệu
 * trong bộ nhớ (thay cho Hibernate + SQL). Hỗ trợ: root.get / join (INNER/LEFT, nhiều tầng) / fetch, cb.equal/notEqual/
 * and/or/not/isNull/isNotNull/isTrue/isFalse/like/notLike(+escape)/lower/upper/trim/greaterThan.../between/in/
 * isMember/isEmpty/conjunction/disjunction/literal/coalesce, path.in(...), query.distinct/getResultType.
 * Ngoài phạm vi (subquery, hàm SQL khác) -> UnsupportedOperationException -> answer in cảnh báo [InMemoryRepo] và trả toàn bảng.
 * Kết quả = các entity gốc (distinct) có ít nhất 1 tổ hợp join thỏa điều kiện.
 */
final class SpecificationEvaluator {

    private SpecificationEvaluator() {
    }

    static boolean isSpecification(Object o) {
        return o instanceof Specification<?> || o instanceof PredicateSpecification<?>;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static List<Object> filter(Object spec, List<Object> entities, Class<?> entityType, boolean countQuery) {
        Ctx ctx = new Ctx(entityType, countQuery);
        Predicate p;
        if (spec instanceof Specification s) {
            p = s.toPredicate((Root) ctx.root, (CriteriaQuery) ctx.query, ctx.cb);
        } else {
            p = ((PredicateSpecification) spec).toPredicate((From) ctx.root, ctx.cb);
        }
        List<Object> out = new ArrayList<>();
        for (Object e : entities) {
            for (Map<Node, Object> tuple : ctx.tuples(e)) {
                if (p == null || truthy(eval(p, tuple))) {
                    out.add(e);
                    break;
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ node & eval

    static final class Node {
        final Function<Map<Node, Object>, Object> fn;
        Node parent;
        String attribute;
        JoinType joinType;

        Node(Function<Map<Node, Object>, Object> fn) {
            this.fn = fn;
        }
    }

    static Node node(Object proxy) {
        if (proxy != null && Proxy.isProxyClass(proxy.getClass()) && Proxy.getInvocationHandler(proxy) instanceof Handler h) {
            return h.node;
        }
        return null;
    }

    static Object eval(Object x, Map<Node, Object> tuple) {
        Node n = node(x);
        return n == null ? x : n.fn.apply(tuple);
    }

    static boolean truthy(Object v) {
        return Boolean.TRUE.equals(v);
    }

    static Object field(Object target, String name) {
        if (target == null) return null;
        var f = InMemoryRepositoryAnswer.PropertyPath.field(target.getClass(), name);
        if (f == null) throw new UnsupportedOperationException("Không có thuộc tính '" + name + "' trên " + target.getClass().getSimpleName());
        try {
            f.setAccessible(true);
            return f.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static List<Object> flatten(Object[] args) {
        List<Object> out = new ArrayList<>();
        if (args == null) return out;
        for (Object a : args) {
            if (a instanceof Object[] arr) out.addAll(Arrays.asList(arr));
            else if (a instanceof Collection<?> c && !(node(a) != null)) out.addAll(c);
            else out.add(a);
        }
        return out;
    }

    static String attrName(Object a) {
        if (a instanceof String s) return s;
        if (a instanceof jakarta.persistence.metamodel.Attribute<?, ?> at) return at.getName();
        throw new UnsupportedOperationException("Tham chiếu thuộc tính không hỗ trợ: " + a);
    }

    // ------------------------------------------------------------------ context

    static final class Ctx {
        final Class<?> entityType;
        final boolean countQuery;
        final List<Node> joins = new ArrayList<>();
        final Node rootNode;
        final Object root;
        final Object query;
        final CriteriaBuilder cb;

        Ctx(Class<?> entityType, boolean countQuery) {
            this.entityType = entityType;
            this.countQuery = countQuery;
            Node[] self = new Node[1];
            rootNode = new Node(t -> t.get(self[0]));
            self[0] = rootNode;
            root = proxy(Root.class, rootNode);
            query = Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{CriteriaQuery.class}, new QueryHandler());
            cb = (CriteriaBuilder) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{CriteriaBuilder.class}, new CbHandler());
        }

        List<Map<Node, Object>> tuples(Object entity) {
            List<Map<Node, Object>> cur = new ArrayList<>();
            Map<Node, Object> start = new HashMap<>();
            start.put(rootNode, entity);
            cur.add(start);
            for (Node j : joins) {
                List<Map<Node, Object>> next = new ArrayList<>();
                for (Map<Node, Object> t : cur) {
                    Object pv = j.parent.fn.apply(t);
                    Object v = field(pv, j.attribute);
                    boolean left = j.joinType == JoinType.LEFT;
                    if (v instanceof Collection<?> c) {
                        if (c.isEmpty()) {
                            if (left) next.add(with(t, j, null));
                        } else {
                            for (Object el : c) next.add(with(t, j, el));
                        }
                    } else if (v != null || left) {
                        next.add(with(t, j, v));
                    }
                }
                cur = next;
            }
            return cur;
        }

        private static Map<Node, Object> with(Map<Node, Object> t, Node j, Object v) {
            Map<Node, Object> m = new HashMap<>(t);
            m.put(j, v);
            return m;
        }

        Object proxy(Class<?> iface, Node n) {
            return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{iface}, new Handler(this, n, iface));
        }

        Object predicate(Function<Map<Node, Object>, Object> fn) {
            return proxy(Predicate.class, new Node(fn));
        }

        Object expression(Function<Map<Node, Object>, Object> fn) {
            return proxy(Expression.class, new Node(fn));
        }

        Object join(Node parent, String attr, JoinType type, Class<?> iface) {
            Node[] self = new Node[1];
            Node j = new Node(t -> t.get(self[0]));
            self[0] = j;
            j.parent = parent;
            j.attribute = attr;
            j.joinType = type == null ? JoinType.INNER : type;
            joins.add(j);
            return proxy(iface, j);
        }

        // -------------------------------------------------------------- CriteriaQuery

        final class QueryHandler implements InvocationHandler {
            boolean distinct;

            @Override
            public Object invoke(Object p, Method m, Object[] a) {
                switch (m.getName()) {
                    case "distinct":
                        distinct = (Boolean) a[0];
                        return p;
                    case "isDistinct":
                        return distinct;
                    case "getResultType":
                        return countQuery ? Long.class : entityType;
                    case "where", "orderBy", "groupBy", "having", "select", "multiselect":
                        return p;
                    case "getRoots":
                        return Set.of(root);
                    case "getOrderList", "getGroupList":
                        return List.of();
                    case "hashCode":
                        return System.identityHashCode(p);
                    case "equals":
                        return p == a[0];
                    case "toString":
                        return "InMemoryCriteriaQuery";
                    default:
                        throw new UnsupportedOperationException("CriteriaQuery." + m.getName());
                }
            }
        }

        // -------------------------------------------------------------- CriteriaBuilder

        final class CbHandler implements InvocationHandler {
            @Override
            public Object invoke(Object p, Method m, Object[] a) {
                String n = m.getName();
                switch (n) {
                    case "and": {
                        List<Object> ps = flatten(a);
                        return predicate(t -> ps.stream().allMatch(x -> truthy(eval(x, t))));
                    }
                    case "or": {
                        List<Object> ps = flatten(a);
                        return predicate(t -> ps.stream().anyMatch(x -> truthy(eval(x, t))));
                    }
                    case "not":
                        return predicate(t -> !truthy(eval(a[0], t)));
                    case "conjunction":
                        return predicate(t -> true);
                    case "disjunction":
                        return predicate(t -> false);
                    case "equal":
                        return predicate(t -> InMemoryRepositoryAnswer.eq(eval(a[0], t), eval(a[1], t), false));
                    case "notEqual":
                        return predicate(t -> !InMemoryRepositoryAnswer.eq(eval(a[0], t), eval(a[1], t), false));
                    case "isNull":
                        return predicate(t -> eval(a[0], t) == null);
                    case "isNotNull":
                        return predicate(t -> eval(a[0], t) != null);
                    case "isTrue":
                        return predicate(t -> truthy(eval(a[0], t)));
                    case "isFalse":
                        return predicate(t -> Boolean.FALSE.equals(eval(a[0], t)));
                    case "like":
                    case "notLike": {
                        boolean neg = n.equals("notLike");
                        return predicate(t -> {
                            Object v = eval(a[0], t);
                            Object pat = eval(a[1], t);
                            Character esc = a.length > 2 ? (Character) eval(a[2], t) : null;
                            boolean r = v != null && pat != null && String.valueOf(v).matches(likeToRegex(String.valueOf(pat), esc));
                            return neg != r;
                        });
                    }
                    case "lower":
                        return expression(t -> {
                            Object v = eval(a[0], t);
                            return v == null ? null : String.valueOf(v).toLowerCase(Locale.ROOT);
                        });
                    case "upper":
                        return expression(t -> {
                            Object v = eval(a[0], t);
                            return v == null ? null : String.valueOf(v).toUpperCase(Locale.ROOT);
                        });
                    case "trim":
                        return expression(t -> {
                            Object v = eval(a[a.length - 1], t);
                            return v == null ? null : String.valueOf(v).trim();
                        });
                    case "length":
                        return expression(t -> {
                            Object v = eval(a[0], t);
                            return v == null ? null : String.valueOf(v).length();
                        });
                    case "literal":
                        return expression(t -> a[0]);
                    case "nullLiteral":
                        return expression(t -> null);
                    case "coalesce":
                        if (a.length == 2) return expression(t -> {
                            Object v = eval(a[0], t);
                            return v != null ? v : eval(a[1], t);
                        });
                        throw new UnsupportedOperationException("cb.coalesce()");
                    case "concat":
                        return expression(t -> String.valueOf(eval(a[0], t)) + eval(a[1], t));
                    case "greaterThan", "gt":
                        return cmp(a, c -> c > 0);
                    case "greaterThanOrEqualTo", "ge":
                        return cmp(a, c -> c >= 0);
                    case "lessThan", "lt":
                        return cmp(a, c -> c < 0);
                    case "lessThanOrEqualTo", "le":
                        return cmp(a, c -> c <= 0);
                    case "between":
                        return predicate(t -> {
                            Object v = eval(a[0], t);
                            return v != null && InMemoryRepositoryAnswer.compare(v, eval(a[1], t)) >= 0
                                    && InMemoryRepositoryAnswer.compare(v, eval(a[2], t)) <= 0;
                        });
                    case "in": {
                        Object expr = a[0];
                        List<Object> values = new ArrayList<>();
                        Node nd = new Node(t -> {
                            Object v = eval(expr, t);
                            return values.stream().anyMatch(x -> InMemoryRepositoryAnswer.eq(v, eval(x, t), false));
                        });
                        return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{CriteriaBuilder.In.class},
                                new InHandler(Ctx.this, nd, expr, values));
                    }
                    case "isMember":
                    case "isNotMember": {
                        boolean neg = n.equals("isNotMember");
                        return predicate(t -> {
                            Object el = eval(a[0], t);
                            Object coll = eval(a[1], t);
                            boolean r = coll instanceof Collection<?> c && c.stream().anyMatch(x -> InMemoryRepositoryAnswer.eq(x, el, false));
                            return neg != r;
                        });
                    }
                    case "isEmpty":
                        return predicate(t -> {
                            Object coll = eval(a[0], t);
                            return coll == null || (coll instanceof Collection<?> c && c.isEmpty());
                        });
                    case "isNotEmpty":
                        return predicate(t -> eval(a[0], t) instanceof Collection<?> c && !c.isEmpty());
                    case "hashCode":
                        return System.identityHashCode(p);
                    case "equals":
                        return p == a[0];
                    case "toString":
                        return "InMemoryCriteriaBuilder";
                    default:
                        throw new UnsupportedOperationException("CriteriaBuilder." + n);
                }
            }

            private Object cmp(Object[] a, java.util.function.IntPredicate test) {
                return predicate(t -> {
                    Object v = eval(a[0], t);
                    Object w = eval(a[1], t);
                    return v != null && w != null && test.test(InMemoryRepositoryAnswer.compare(v, w));
                });
            }
        }
    }

    static String likeToRegex(String like, Character esc) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < like.length(); i++) {
            char c = like.charAt(i);
            if (esc != null && c == esc && i + 1 < like.length()) {
                sb.append(Pattern.quote(String.valueOf(like.charAt(++i))));
            } else if (c == '%') {
                sb.append("(?s).*");
            } else if (c == '_') {
                sb.append('.');
            } else {
                sb.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ Path / Root / Join / Expression / Predicate

    static class Handler implements InvocationHandler {
        final Ctx ctx;
        final Node node;
        final Class<?> iface;

        Handler(Ctx ctx, Node node, Class<?> iface) {
            this.ctx = ctx;
            this.node = node;
            this.iface = iface;
        }

        @Override
        public Object invoke(Object p, Method m, Object[] a) {
            String n = m.getName();
            switch (n) {
                case "get": {
                    String attr = attrName(a[0]);
                    Node child = new Node(t -> field(node.fn.apply(t), attr));
                    child.parent = node;
                    child.attribute = attr;
                    return ctx.proxy(Path.class, child);
                }
                case "join":
                case "joinSet":
                case "joinList":
                case "joinCollection": {
                    String attr = attrName(a[0]);
                    JoinType jt = a.length > 1 && a[1] instanceof JoinType t ? t : JoinType.INNER;
                    Class<?> type = switch (n) {
                        case "joinSet" -> SetJoin.class;
                        case "joinList" -> ListJoin.class;
                        case "joinCollection" -> CollectionJoin.class;
                        default -> m.getReturnType().isInterface() && Join.class.isAssignableFrom(m.getReturnType()) ? m.getReturnType() : Join.class;
                    };
                    return ctx.join(node, attr, jt, type);
                }
                case "fetch": {
                    String attr = attrName(a[0]);
                    JoinType jt = a.length > 1 && a[1] instanceof JoinType t ? t : JoinType.INNER;
                    return ctx.join(node, attr, jt, Fetch.class);
                }
                case "in": {
                    List<Object> values = flatten(a);
                    return ctx.predicate(t -> {
                        Object v = node.fn.apply(t);
                        return values.stream().anyMatch(x -> InMemoryRepositoryAnswer.eq(v, eval(x, t), false));
                    });
                }
                case "isNull":
                    return ctx.predicate(t -> node.fn.apply(t) == null);
                case "isNotNull":
                    return ctx.predicate(t -> node.fn.apply(t) != null);
                case "not":
                    return ctx.predicate(t -> !truthy(node.fn.apply(t)));
                case "as":
                case "alias":
                    return p;
                case "getJavaType":
                    return Object.class;
                case "getAlias":
                    return null;
                case "getParentPath":
                case "getParent":
                    return node.parent == null ? null : ctx.proxy(Path.class, node.parent);
                case "getJoins":
                case "getFetches":
                    return new HashSet<>();
                case "getModel":
                    return null;
                case "getJoinType":
                    return node.joinType;
                case "isNegated":
                case "isCompoundSelection":
                case "isCorrelated":
                    return false;
                case "getOperator":
                    return Predicate.BooleanOperator.AND;
                case "getExpressions":
                case "getCompoundSelectionItems":
                    return new ArrayList<>();
                case "hashCode":
                    return System.identityHashCode(p);
                case "equals":
                    return p == a[0];
                case "toString":
                    return "InMemory" + iface.getSimpleName() + (node.attribute == null ? "" : "(" + node.attribute + ")");
                default:
                    throw new UnsupportedOperationException(iface.getSimpleName() + "." + n);
            }
        }
    }

    /** cb.in(expr).value(x).value(y) */
    static final class InHandler extends Handler {
        final Object expr;
        final List<Object> values;

        InHandler(Ctx ctx, Node node, Object expr, List<Object> values) {
            super(ctx, node, CriteriaBuilder.In.class);
            this.expr = expr;
            this.values = values;
        }

        @Override
        public Object invoke(Object p, Method m, Object[] a) {
            switch (m.getName()) {
                case "value":
                    if (a[0] instanceof Collection<?> c && node(a[0]) == null) values.addAll(c);
                    else values.add(a[0]);
                    return p;
                case "getExpression":
                    return expr;
                default:
                    return super.invoke(p, m, a);
            }
        }
    }
}
