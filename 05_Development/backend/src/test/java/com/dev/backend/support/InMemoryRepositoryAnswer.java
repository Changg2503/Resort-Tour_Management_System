package com.dev.backend.support;

import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Default Answer của mock repository: mô phỏng Spring Data JPA trên {@link InMemoryStore}.
 * <ul>
 *   <li>CRUD chuẩn: save/saveAll/saveAndFlush, findById, existsById, findAll(...), count, delete*, getReferenceById...</li>
 *   <li>Derived query: findBy/existsBy/countBy/deleteBy + And/Or, IgnoreCase, IsNull/IsNotNull, Not, In, True/False,
 *       LessThan/GreaterThan/Before/After, Containing/StartingWith, First/Top, OrderBy...Asc/Desc, đường dẫn thuộc tính
 *       lồng nhau (NguoiDung_Id, RolesCode...).</li>
 *   <li>Specification / PredicateSpecification: thông dịch Criteria API trên bộ nhớ ({@link SpecificationEvaluator});
 *       phần không hỗ trợ (subquery...) -> trả toàn bộ bảng + cảnh báo [InMemoryRepo].</li>
 *   <li>@Query (JPQL/native): không đánh giá được -> dùng handler đăng ký qua {@link InMemoryStore#handle}
 *       hoặc trả giá trị mặc định + in cảnh báo [InMemoryRepo] ra stderr.</li>
 * </ul>
 * Stub Mockito thông thường (doReturn/when) vẫn ghi đè được hành vi này.
 */
public class InMemoryRepositoryAnswer implements Answer<Object> {

    private static final Pattern DERIVED = Pattern.compile(
            "^(find|read|get|query|search|stream|count|exists|delete|remove)(.*?)By(.*)$");
    private static final Pattern TOP = Pattern.compile("(?:First|Top)(\\d*)");

    private final Class<?> repositoryInterface;
    private final Class<?> entityType;
    private final InMemoryStore store;
    private final Map<String, Function<Object[], Object>> handlers;

    public InMemoryRepositoryAnswer(Class<?> repositoryInterface, Class<?> entityType, InMemoryStore store,
                                    Map<String, Function<Object[], Object>> handlers) {
        this.repositoryInterface = repositoryInterface;
        this.entityType = entityType;
        this.store = store;
        this.handlers = handlers;
    }

    @Override
    public Object answer(InvocationOnMock inv) {
        Method m = inv.getMethod();
        String name = m.getName();
        Object[] args = inv.getArguments();
        Class<?> rt = m.getReturnType();

        Function<Object[], Object> h = handlers.get(name);
        if (h != null) return h.apply(args);

        if (args.length > 0 && SpecificationEvaluator.isSpecification(args[0])) {
            return specificationQuery(name, args, rt);
        }

        switch (name) {
            case "toString":
                return "InMemory" + repositoryInterface.getSimpleName();
            case "save":
            case "saveAndFlush":
                return store.save(args[0]);
            case "saveAll":
            case "saveAllAndFlush": {
                List<Object> out = new ArrayList<>();
                for (Object o : (Iterable<?>) args[0]) out.add(store.save(o));
                return out;
            }
            case "flush":
                return null;
            case "findById":
                return Optional.ofNullable(store.find(entityType, args[0]));
            case "getReferenceById":
            case "getById":
            case "getOne": {
                Object e = store.find(entityType, args[0]);
                if (e == null) throw new jakarta.persistence.EntityNotFoundException("Không tìm thấy " + entityType.getSimpleName() + " id=" + args[0]);
                return e;
            }
            case "existsById":
                return store.find(entityType, args[0]) != null;
            case "findAllById": {
                List<Object> out = new ArrayList<>();
                for (Object id : (Iterable<?>) args[0]) {
                    Object e = store.find(entityType, id);
                    if (e != null) out.add(e);
                }
                return out;
            }
            case "findAll":
                return findAll(args, rt);
            case "findOne":
                return all().stream().findFirst();
            case "count":
                return (long) all().size();
            case "exists":
                return !all().isEmpty();
            case "delete":
                if (args.length == 1 && entityType.isInstance(args[0])) {
                    store.remove(args[0]);
                    return null;
                }
                break; // delete(Specification) -> không hỗ trợ
            case "deleteById":
                store.removeById(entityType, args[0]);
                return null;
            case "deleteAll":
            case "deleteAllInBatch":
            case "deleteInBatch":
                if (args.length == 0) {
                    all().forEach(store::remove);
                } else {
                    for (Object o : (Iterable<?>) args[0]) store.remove(o);
                }
                return null;
            case "deleteAllById":
            case "deleteAllByIdInBatch":
                for (Object id : (Iterable<?>) args[0]) store.removeById(entityType, id);
                return null;
            default:
                break;
        }

        // @Lock + @Query "select x from X x where x.<prop> = :p" đặt tên findForUpdateBy<Prop> -> xử lý như findBy<Prop>
        Matcher fu = Pattern.compile("^(find|get)ForUpdateBy(.+)$").matcher(name);
        if (fu.matches()) {
            return derived("find", "", fu.group(2), args, rt);
        }

        if (m.isAnnotationPresent(Query.class)) {
            System.err.println("[InMemoryRepo] " + repositoryInterface.getSimpleName() + "." + name
                    + " dùng @Query — không mô phỏng được, trả giá trị mặc định. Đăng ký InMemoryRepositories.handle(...) nếu test cần.");
            return defaultValue(rt);
        }

        Matcher dm = DERIVED.matcher(name);
        if (dm.matches()) {
            try {
                return derived(dm.group(1), dm.group(2), dm.group(3), args, rt);
            } catch (UnsupportedOperationException ex) {
                System.err.println("[InMemoryRepo] " + repositoryInterface.getSimpleName() + "." + name + ": " + ex.getMessage());
                return defaultValue(rt);
            }
        }
        System.err.println("[InMemoryRepo] " + repositoryInterface.getSimpleName() + "." + name + " không được mô phỏng — trả mặc định");
        return defaultValue(rt);
    }

    private List<Object> all() {
        return new ArrayList<>(store.all(entityType));
    }

    private Object findAll(Object[] args, Class<?> rt) {
        List<Object> list = all();
        Pageable pageable = null;
        for (Object a : args) {
            if (a instanceof Pageable p) pageable = p;
            if (a instanceof Sort s) sortInPlace(list, s);
        }
        if (pageable != null) {
            if (pageable.getSort().isSorted()) sortInPlace(list, pageable.getSort());
            return page(list, pageable);
        }
        return adapt(list, rt);
    }

    // ------------------------------------------------------------------ Specification (JpaSpecificationExecutor)

    private Object specificationQuery(String name, Object[] args, Class<?> rt) {
        List<Object> matched;
        try {
            matched = SpecificationEvaluator.filter(args[0], all(), entityType, name.equals("count") || name.equals("exists"));
        } catch (UnsupportedOperationException | ClassCastException ex) {
            System.err.println("[InMemoryRepo] " + repositoryInterface.getSimpleName() + "." + name
                    + "(Specification): không thông dịch được (" + ex.getMessage() + ") -> trả toàn bộ bảng");
            matched = all();
        }
        switch (name) {
            case "count":
                return number(matched.size(), rt);
            case "exists":
                return !matched.isEmpty();
            case "findOne":
                return matched.stream().findFirst();
            case "delete":
                matched.forEach(store::remove);
                return number(matched.size(), rt);
            case "findAll": {
                Pageable pageable = null;
                for (int i = 1; i < args.length; i++) {
                    if (args[i] instanceof Pageable p) pageable = p;
                    if (args[i] instanceof Sort so) sortInPlace(matched, so);
                }
                if (pageable != null) {
                    if (pageable.getSort().isSorted()) sortInPlace(matched, pageable.getSort());
                    return page(matched, pageable);
                }
                return adapt(matched, rt);
            }
            default:
                System.err.println("[InMemoryRepo] " + repositoryInterface.getSimpleName() + "." + name + "(Specification) không hỗ trợ");
                return defaultValue(rt);
        }
    }

    // ------------------------------------------------------------------ derived queries

    private Object derived(String verb, String subject, String criteria, Object[] args, Class<?> rt) {
        String orderBy = null;
        int ob = criteria.indexOf("OrderBy");
        if (ob >= 0) {
            orderBy = criteria.substring(ob + "OrderBy".length());
            criteria = criteria.substring(0, ob);
        }
        boolean allIgnoreCase = false;
        if (criteria.endsWith("AllIgnoreCase")) {
            allIgnoreCase = true;
            criteria = criteria.substring(0, criteria.length() - "AllIgnoreCase".length());
        } else if (criteria.endsWith("AllIgnoringCase")) {
            allIgnoreCase = true;
            criteria = criteria.substring(0, criteria.length() - "AllIgnoringCase".length());
        }

        List<Object> criteriaArgs = new ArrayList<>();
        Pageable pageable = null;
        Sort sort = null;
        for (Object a : args) {
            if (a instanceof Pageable p) pageable = p;
            else if (a instanceof Sort s) sort = s;
            else if (a != null && a.getClass().getName().startsWith("org.springframework.data.domain.Limit")) continue;
            else criteriaArgs.add(a);
        }

        List<List<Criterion>> orGroups = new ArrayList<>();
        int[] argIdx = {0};
        if (!criteria.isEmpty()) {
            for (String orPart : criteria.split("(?<=[a-z0-9_])Or(?=[A-Z])")) {
                List<Criterion> and = new ArrayList<>();
                for (String part : orPart.split("(?<=[a-z0-9_])And(?=[A-Z])")) {
                    and.add(Criterion.parse(entityType, part, allIgnoreCase, criteriaArgs, argIdx));
                }
                orGroups.add(and);
            }
        }

        List<Object> matched = new ArrayList<>();
        for (Object e : all()) {
            boolean ok = orGroups.isEmpty();
            for (List<Criterion> g : orGroups) {
                if (g.stream().allMatch(c -> c.test(e))) {
                    ok = true;
                    break;
                }
            }
            if (ok) matched.add(e);
        }
        if (orderBy != null && !orderBy.isEmpty()) sortInPlace(matched, parseOrderBy(orderBy));
        if (sort != null) sortInPlace(matched, sort);
        if (pageable != null && pageable.getSort().isSorted()) sortInPlace(matched, pageable.getSort());

        Matcher top = TOP.matcher(subject);
        if (top.find()) {
            int n = top.group(1).isEmpty() ? 1 : Integer.parseInt(top.group(1));
            if (matched.size() > n) matched = new ArrayList<>(matched.subList(0, n));
        }

        switch (verb) {
            case "count":
                return number(matched.size(), rt);
            case "exists":
                return !matched.isEmpty();
            case "delete":
            case "remove":
                matched.forEach(store::remove);
                if (rt == void.class || rt == Void.class) return null;
                if (Collection.class.isAssignableFrom(rt)) return matched;
                return number(matched.size(), rt);
            default:
                if (pageable != null && (Page.class.isAssignableFrom(rt) || Slice.class.isAssignableFrom(rt))) {
                    return page(matched, pageable);
                }
                return adapt(matched, rt);
        }
    }

    private static Sort parseOrderBy(String orderBy) {
        List<Sort.Order> orders = new ArrayList<>();
        Matcher m = Pattern.compile("([A-Z][A-Za-z0-9_]*?)(Asc|Desc)(?=[A-Z]|$)").matcher(orderBy);
        int end = 0;
        while (m.find()) {
            orders.add(new Sort.Order("Desc".equals(m.group(2)) ? Sort.Direction.DESC : Sort.Direction.ASC, m.group(1)));
            end = m.end();
        }
        if (orders.isEmpty() || end < orderBy.length()) {
            orders.add(Sort.Order.asc(orderBy.substring(end)));
        }
        return Sort.by(orders);
    }

    private void sortInPlace(List<Object> list, Sort sort) {
        Comparator<Object> cmp = null;
        for (Sort.Order o : sort) {
            List<String> path = PropertyPath.resolve(entityType, o.getProperty().contains(".")
                    ? o.getProperty().replace('.', '_') : o.getProperty());
            if (path == null) continue;
            Comparator<Object> c = Comparator.comparing(e -> first(PropertyPath.values(e, path)),
                    Comparator.nullsFirst(InMemoryRepositoryAnswer::compare));
            if (o.isDescending()) c = c.reversed();
            cmp = cmp == null ? c : cmp.thenComparing(c);
        }
        if (cmp != null) list.sort(cmp);
    }

    private static Object first(List<Object> vs) {
        return vs.isEmpty() ? null : vs.get(0);
    }

    // ------------------------------------------------------------------ helpers

    private static Page<Object> page(List<Object> list, Pageable pageable) {
        if (pageable.isUnpaged()) return new PageImpl<>(list);
        int from = (int) Math.min(pageable.getOffset(), list.size());
        int to = Math.min(from + pageable.getPageSize(), list.size());
        return new PageImpl<>(new ArrayList<>(list.subList(from, to)), pageable, list.size());
    }

    private Object adapt(List<Object> list, Class<?> rt) {
        if (rt == Optional.class) return list.stream().findFirst();
        if (rt == Set.class || rt == LinkedHashSet.class || rt == HashSet.class) return new LinkedHashSet<>(list);
        if (rt == Stream.class) return list.stream();
        if (Page.class.isAssignableFrom(rt) || rt == Slice.class) return new PageImpl<>(list);
        if (Iterable.class.isAssignableFrom(rt) || rt.isAssignableFrom(List.class)) {
            if (rt == Object.class) return list.isEmpty() ? null : list.get(0);
            return list;
        }
        return list.isEmpty() ? null : list.get(0);
    }

    private static Object number(long n, Class<?> rt) {
        if (rt == int.class || rt == Integer.class) return (int) n;
        if (rt == boolean.class || rt == Boolean.class) return n > 0;
        return n;
    }

    static Object defaultValue(Class<?> rt) {
        if (rt == boolean.class || rt == Boolean.class) return false;
        if (rt == long.class || rt == Long.class) return 0L;
        if (rt == int.class || rt == Integer.class) return 0;
        if (rt == Optional.class) return Optional.empty();
        if (rt == List.class || rt == Collection.class || rt == Iterable.class) return new ArrayList<>();
        if (rt == Set.class) return new LinkedHashSet<>();
        if (rt == Stream.class) return Stream.empty();
        if (Page.class.isAssignableFrom(rt) || rt == Slice.class) return Page.empty();
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static int compare(Object a, Object b) {
        if (a instanceof Number x && b instanceof Number y) {
            return new BigDecimal(x.toString()).compareTo(new BigDecimal(y.toString()));
        }
        if (a instanceof Enum<?> ea && b instanceof String sb) return ea.name().compareTo(sb);
        if (a instanceof String sa && b instanceof Enum<?> eb) return sa.compareTo(eb.name());
        if (a instanceof Comparable ca) return ca.compareTo(b);
        return String.valueOf(a).compareTo(String.valueOf(b));
    }

    static boolean eq(Object v, Object arg, boolean ignoreCase) {
        if (v == null || arg == null) return v == arg;
        if (v instanceof Enum<?> e && arg instanceof String s) return ignoreCase ? e.name().equalsIgnoreCase(s) : e.name().equals(s);
        if (arg instanceof Enum<?> e && v instanceof String s) return ignoreCase ? e.name().equalsIgnoreCase(s) : e.name().equals(s);
        if (v instanceof Number && arg instanceof Number) return compare(v, arg) == 0;
        if (ignoreCase && v instanceof String a && arg instanceof String b) return a.equalsIgnoreCase(b);
        if (v instanceof byte[] a && arg instanceof byte[] b) return Arrays.equals(a, b);
        if (!(arg instanceof String) && !(arg instanceof Number) && !(arg instanceof Enum<?>)
                && !(arg instanceof java.time.temporal.Temporal) && !(arg instanceof Boolean)
                && v.getClass() != arg.getClass()) {
            // so sánh entity với entity (findByNguoiDung(nguoiDung)) theo id
            try {
                return Objects.equals(InMemoryStore.idOf(v), InMemoryStore.idOf(arg));
            } catch (RuntimeException ignored) {
                return false;
            }
        }
        if (!(v instanceof String) && !(v instanceof Number) && !(v instanceof Enum<?>) && !(v instanceof Boolean)
                && !(v instanceof java.time.temporal.Temporal) && v.getClass() == arg.getClass()) {
            return v == arg || Objects.equals(InMemoryStore.idOf(v), InMemoryStore.idOf(arg));
        }
        return v.equals(arg);
    }

    // ------------------------------------------------------------------ criterion

    enum Op {
        NOT_NULL(0), NULL(0), TRUE(0), FALSE(0), NOT_EMPTY(0), EMPTY(0), NOT_IN(1), IN(1), LTE(1), LT(1), GTE(1), GT(1),
        BETWEEN(2), STARTING(1), ENDING(1), NOT_CONTAINING(1), CONTAINING(1), NOT_LIKE(1), LIKE(1), NE(1), EQ(1);
        final int arity;

        Op(int arity) {
            this.arity = arity;
        }
    }

    private static final LinkedHashMap<String, Op> SUFFIXES = new LinkedHashMap<>();

    static {
        String[][] s = {
                {"IsNotNull", "NOT_NULL"}, {"NotNull", "NOT_NULL"}, {"IsNull", "NULL"}, {"Null", "NULL"},
                {"IsTrue", "TRUE"}, {"True", "TRUE"}, {"IsFalse", "FALSE"}, {"False", "FALSE"},
                {"IsNotEmpty", "NOT_EMPTY"}, {"NotEmpty", "NOT_EMPTY"}, {"IsEmpty", "EMPTY"}, {"Empty", "EMPTY"},
                {"IsNotIn", "NOT_IN"}, {"NotIn", "NOT_IN"}, {"IsIn", "IN"}, {"In", "IN"},
                {"IsLessThanEqual", "LTE"}, {"LessThanEqual", "LTE"}, {"IsLessThan", "LT"}, {"LessThan", "LT"},
                {"IsBefore", "LT"}, {"Before", "LT"},
                {"IsGreaterThanEqual", "GTE"}, {"GreaterThanEqual", "GTE"}, {"IsGreaterThan", "GT"}, {"GreaterThan", "GT"},
                {"IsAfter", "GT"}, {"After", "GT"}, {"IsBetween", "BETWEEN"}, {"Between", "BETWEEN"},
                {"IsStartingWith", "STARTING"}, {"StartingWith", "STARTING"}, {"StartsWith", "STARTING"},
                {"IsEndingWith", "ENDING"}, {"EndingWith", "ENDING"}, {"EndsWith", "ENDING"},
                {"IsNotContaining", "NOT_CONTAINING"}, {"NotContaining", "NOT_CONTAINING"}, {"NotContains", "NOT_CONTAINING"},
                {"IsContaining", "CONTAINING"}, {"Containing", "CONTAINING"}, {"Contains", "CONTAINING"},
                {"IsNotLike", "NOT_LIKE"}, {"NotLike", "NOT_LIKE"}, {"IsLike", "LIKE"}, {"Like", "LIKE"},
                {"IsNot", "NE"}, {"Not", "NE"}, {"Equals", "EQ"}, {"Is", "EQ"}};
        for (String[] kv : s) SUFFIXES.put(kv[0], Op.valueOf(kv[1]));
    }

    record Criterion(List<String> path, Op op, boolean ignoreCase, Object[] args) {

        static Criterion parse(Class<?> entity, String part, boolean allIgnoreCase, List<Object> args, int[] idx) {
            boolean ic = allIgnoreCase;
            if (part.endsWith("IgnoreCase")) {
                ic = true;
                part = part.substring(0, part.length() - "IgnoreCase".length());
            } else if (part.endsWith("IgnoringCase")) {
                ic = true;
                part = part.substring(0, part.length() - "IgnoringCase".length());
            }
            List<String> path = null;
            Op op = Op.EQ;
            for (Map.Entry<String, Op> e : SUFFIXES.entrySet()) {
                if (part.endsWith(e.getKey()) && part.length() > e.getKey().length()) {
                    List<String> p = PropertyPath.resolve(entity, part.substring(0, part.length() - e.getKey().length()));
                    if (p != null) {
                        path = p;
                        op = e.getValue();
                        break;
                    }
                }
            }
            if (path == null) {
                path = PropertyPath.resolve(entity, part);
                op = Op.EQ;
            }
            if (path == null) {
                throw new UnsupportedOperationException("không phân giải được thuộc tính '" + part + "' của " + entity.getSimpleName());
            }
            Object[] a = new Object[op.arity];
            for (int i = 0; i < op.arity; i++) a[i] = idx[0] < args.size() ? args.get(idx[0]++) : null;
            return new Criterion(path, op, ic, a);
        }

        boolean test(Object entity) {
            List<Object> vs = PropertyPath.values(entity, path);
            Object arg = args.length > 0 ? args[0] : null;
            switch (op) {
                case NULL:
                    return vs.stream().allMatch(Objects::isNull);
                case NOT_NULL:
                    return vs.stream().anyMatch(Objects::nonNull);
                case TRUE:
                    return vs.stream().anyMatch(Boolean.TRUE::equals);
                case FALSE:
                    return vs.stream().anyMatch(Boolean.FALSE::equals);
                case EMPTY:
                    return vs.stream().allMatch(Objects::isNull);
                case NOT_EMPTY:
                    return vs.stream().anyMatch(Objects::nonNull);
                case NE:
                    return vs.stream().noneMatch(v -> eq(v, arg, ignoreCase));
                case EQ:
                    return vs.stream().anyMatch(v -> eq(v, arg, ignoreCase));
                case IN:
                    return vs.stream().anyMatch(v -> asCollection(arg).stream().anyMatch(x -> eq(v, x, ignoreCase)));
                case NOT_IN:
                    return vs.stream().noneMatch(v -> asCollection(arg).stream().anyMatch(x -> eq(v, x, ignoreCase)));
                case LT:
                    return vs.stream().anyMatch(v -> v != null && arg != null && compare(v, arg) < 0);
                case LTE:
                    return vs.stream().anyMatch(v -> v != null && arg != null && compare(v, arg) <= 0);
                case GT:
                    return vs.stream().anyMatch(v -> v != null && arg != null && compare(v, arg) > 0);
                case GTE:
                    return vs.stream().anyMatch(v -> v != null && arg != null && compare(v, arg) >= 0);
                case BETWEEN:
                    return vs.stream().anyMatch(v -> v != null && compare(v, args[0]) >= 0 && compare(v, args[1]) <= 0);
                case STARTING:
                    return vs.stream().anyMatch(v -> v != null && norm(v).startsWith(norm(arg)));
                case ENDING:
                    return vs.stream().anyMatch(v -> v != null && norm(v).endsWith(norm(arg)));
                case CONTAINING:
                    return vs.stream().anyMatch(v -> v != null && norm(v).contains(norm(arg)));
                case NOT_CONTAINING:
                    return vs.stream().noneMatch(v -> v != null && norm(v).contains(norm(arg)));
                case LIKE:
                    return vs.stream().anyMatch(v -> v != null && norm(v).matches(likeToRegex(norm(arg))));
                case NOT_LIKE:
                    return vs.stream().noneMatch(v -> v != null && norm(v).matches(likeToRegex(norm(arg))));
                default:
                    return false;
            }
        }

        private String norm(Object o) {
            String s = o instanceof Enum<?> e ? e.name() : String.valueOf(o);
            return ignoreCase ? s.toLowerCase(Locale.ROOT) : s;
        }

        private static String likeToRegex(String like) {
            StringBuilder sb = new StringBuilder();
            for (char c : like.toCharArray()) {
                if (c == '%') sb.append(".*");
                else if (c == '_') sb.append('.');
                else sb.append(Pattern.quote(String.valueOf(c)));
            }
            return sb.toString();
        }

        private static Collection<?> asCollection(Object o) {
            if (o == null) return List.of();
            if (o instanceof Collection<?> c) return c;
            if (o instanceof Object[] arr) return Arrays.asList(arr);
            return List.of(o);
        }
    }

    // ------------------------------------------------------------------ property path

    static final class PropertyPath {

        /** "NguoiDung_Id" / "NguoiDungId" / "RolesCode" -> [nguoiDung, id] ... null nếu không phân giải được. */
        static List<String> resolve(Class<?> type, String camel) {
            if (camel == null || camel.isEmpty()) return null;
            if (camel.contains("_")) {
                List<String> out = new ArrayList<>();
                Class<?> t = type;
                for (String seg : camel.split("_")) {
                    if (seg.isEmpty()) continue;
                    List<String> sub = resolve(t, seg);
                    if (sub == null) return null;
                    for (String f : sub) {
                        Field fld = field(t, f);
                        t = elementType(fld);
                    }
                    out.addAll(sub);
                }
                return out;
            }
            for (int i = camel.length(); i >= 1; i--) {
                String candidate = uncap(camel.substring(0, i));
                Field f = field(type, candidate);
                if (f == null) continue;
                if (i == camel.length()) return new ArrayList<>(List.of(candidate));
                List<String> rest = resolve(elementType(f), camel.substring(i));
                if (rest != null) {
                    List<String> out = new ArrayList<>();
                    out.add(candidate);
                    out.addAll(rest);
                    return out;
                }
            }
            return null;
        }

        static List<Object> values(Object root, List<String> path) {
            List<Object> cur = new ArrayList<>();
            cur.add(root);
            for (String p : path) {
                List<Object> next = new ArrayList<>();
                for (Object o : cur) {
                    if (o == null) {
                        next.add(null);
                        continue;
                    }
                    Field f = field(o.getClass(), p);
                    if (f == null) {
                        next.add(null);
                        continue;
                    }
                    try {
                        f.setAccessible(true);
                        Object v = f.get(o);
                        if (v instanceof Collection<?> c) next.addAll(c);
                        else next.add(v);
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
                cur = next;
            }
            return cur;
        }

        static Field field(Class<?> type, String name) {
            for (Class<?> k = type; k != null && k != Object.class; k = k.getSuperclass()) {
                try {
                    return k.getDeclaredField(name);
                } catch (NoSuchFieldException ignored) {
                    // lên lớp cha
                }
            }
            return null;
        }

        static Class<?> elementType(Field f) {
            if (Collection.class.isAssignableFrom(f.getType())) {
                Type g = f.getGenericType();
                if (g instanceof ParameterizedType pt && pt.getActualTypeArguments()[0] instanceof Class<?> c) return c;
                return Object.class;
            }
            return f.getType();
        }

        private static String uncap(String s) {
            return Character.toLowerCase(s.charAt(0)) + s.substring(1);
        }
    }
}
