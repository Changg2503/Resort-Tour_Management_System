package com.dev.backend.support;

import com.dev.backend.entity.BaseEntity;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Id;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "CSDL" trong bộ nhớ cho test (thay MySQL): mỗi entity class một bảng (id -> entity).
 * Dùng chung bởi mọi repository giả lập (InMemoryRepositoryAnswer) và bởi test để seed / kiểm tra dữ liệu đã lưu.
 * Không mô phỏng ràng buộc DB (UNIQUE, FK) — service phải tự kiểm tra (vd existsByEmail).
 */
public class InMemoryStore {

    private final Map<Class<?>, Map<Object, Object>> tables = new ConcurrentHashMap<>();

    /** Handler cho method repository (theo tên interface -> tên method), xem InMemoryRepositories. */
    final Map<String, Map<String, java.util.function.Function<Object[], Object>>> handlers = new ConcurrentHashMap<>();

    /** Đăng ký hành vi cho 1 method repository (thường là @Query mà bộ mô phỏng không hiểu). Bị xóa ở test kế tiếp. */
    public void handle(Class<?> repository, String method, java.util.function.Function<Object[], Object> handler) {
        handlers.computeIfAbsent(repository.getSimpleName(), k -> new ConcurrentHashMap<>()).put(method, handler);
    }

    private Map<Object, Object> table(Class<?> type) {
        return tables.computeIfAbsent(type, k -> java.util.Collections.synchronizedMap(new LinkedHashMap<>()));
    }

    public synchronized void clear() {
        tables.clear();
    }

    @SuppressWarnings("unchecked")
    public synchronized <T> List<T> all(Class<T> type) {
        List<T> out = new ArrayList<>();
        for (Map.Entry<Class<?>, Map<Object, Object>> e : tables.entrySet()) {
            if (type.isAssignableFrom(e.getKey())) {
                synchronized (e.getValue()) {
                    e.getValue().values().forEach(v -> out.add((T) v));
                }
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public synchronized <T> T find(Class<T> type, Object id) {
        if (id == null) return null;
        for (T t : all(type)) {
            if (id.equals(idOf(t))) return t;
        }
        return null;
    }

    /** Lưu (insert/update). Sinh UUID nếu entity chưa có id (giống @UuidGenerator). */
    public synchronized <T> T save(T entity) {
        if (entity == null) throw new IllegalArgumentException("Entity must not be null");
        Object id = idOf(entity);
        if (id == null) {
            id = UUID.randomUUID().toString();
            setId(entity, id);
        }
        stampTimestamps(entity);
        table(entity.getClass()).put(id, entity);
        return entity;
    }

    /** Mô phỏng @CreationTimestamp (điền nếu null) và @UpdateTimestamp (luôn cập nhật) của Hibernate. */
    private static void stampTimestamps(Object entity) {
        for (Class<?> k = entity.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                boolean created = f.isAnnotationPresent(org.hibernate.annotations.CreationTimestamp.class);
                boolean updated = f.isAnnotationPresent(org.hibernate.annotations.UpdateTimestamp.class);
                if (!created && !updated) continue;
                try {
                    f.setAccessible(true);
                    if (created && f.get(entity) != null) continue;
                    if (f.getType() == java.time.LocalDateTime.class) f.set(entity, java.time.LocalDateTime.now());
                    else if (f.getType() == java.time.Instant.class) f.set(entity, java.time.Instant.now());
                    else if (f.getType() == java.time.LocalDate.class) f.set(entity, java.time.LocalDate.now());
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }

    public synchronized boolean remove(Object entity) {
        if (entity == null) return false;
        Object id = idOf(entity);
        for (Map<Object, Object> t : tables.values()) {
            if (t.remove(id) != null) return true;
        }
        return false;
    }

    public synchronized boolean removeById(Class<?> type, Object id) {
        Object e = find(type, id);
        return e != null && remove(e);
    }

    public synchronized int count(Class<?> type) {
        return all(type).size();
    }

    public static Object idOf(Object entity) {
        if (entity instanceof BaseEntity b) return b.getId();
        Field f = idField(entity.getClass());
        if (f == null) return System.identityHashCode(entity);
        try {
            f.setAccessible(true);
            return f.get(entity);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setId(Object entity, Object id) {
        if (entity instanceof BaseEntity b) {
            b.setId((String) id);
            return;
        }
        Field f = idField(entity.getClass());
        if (f == null || f.getType() != String.class) return;
        try {
            f.setAccessible(true);
            f.set(entity, id);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field idField(Class<?> c) {
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (f.isAnnotationPresent(Id.class) || f.isAnnotationPresent(EmbeddedId.class)) return f;
            }
        }
        return null;
    }
}
