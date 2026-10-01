package com.dev.backend.devA;

import com.dev.backend.constant.enums.BookingStatus;
import jakarta.persistence.Entity;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.query.sqm.tree.SqmStatement;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * W2-M1 (review): harness EntityManager giả không bắt được JPQL sai tên trường. Test này dựng Hibernate thật trên
 * metadata các entity (KHÔNG kết nối DB) và phân tích ngữ nghĩa (SQM) từng câu JPQL dùng trong UC05 —
 * sai tên entity/thuộc tính sẽ ném lỗi.
 */
class AnonymizationJpqlDevATest {

    private static StandardServiceRegistry registry;
    private static SessionFactory sessionFactory;

    /** Các câu JPQL của DataAnonymizationService (giữ đồng bộ với code). */
    static final List<String> STATEMENTS = List.of(
            "update ThanhToan t set t.gatewayResponse = null where t.gatewayResponse is not null and ("
                    + "t.datPhong.id in (select d.id from DatPhong d where d.nguoiDung.id = :uid) "
                    + "or t.donMon.id in (select m.id from DonMon m where m.nguoiDung.id = :uid) "
                    + "or t.datTour.id in (select r.id from DatTour r where r.nguoiDung.id = :uid))",
            "update DatBan d set d.contactName = :name, d.contactPhone = null, d.note = null where d.nguoiDung.id = :uid",
            "update DatTour t set t.contactName = :name, t.contactPhone = null where t.nguoiDung.id = :uid",
            "update DonMon m set m.note = null where m.note is not null and ("
                    + "m.nguoiDung.id = :uid or m.datPhong.id in (select d.id from DatPhong d where d.nguoiDung.id = :uid))",
            "delete from KhaiBaoLuuTru k where k.exportedAt is not null "
                    + "and k.chiTietDatPhong.id in (select c.id from ChiTietDatPhong c "
                    + "where c.datPhong.nguoiDung.id = :uid and c.datPhong.status = :checkedOut)",
            "select count(k) from KhaiBaoLuuTru k join k.chiTietDatPhong c join c.datPhong d where d.nguoiDung.id = :uid",
            "delete from KhaiBaoLuuTru k where k.exportedAt is not null "
                    + "and k.chiTietDatPhong.id in (select c.id from ChiTietDatPhong c "
                    + "where c.datPhong.status = :checkedOut and c.datPhong.checkOutDate <= :cutoff)",
            "select count(k) from KhaiBaoLuuTru k join k.chiTietDatPhong c join c.datPhong d where k.exportedAt is null "
                    + "and d.status = :checkedOut and d.checkOutDate <= :cutoff",
            // repository @Query mới của Dev A
            "select h.nguoiDung.id from HoSoKhach h where h.idDocumentImageUrl is not null "
                    + "and (h.idDocumentUploadedAt is null or h.idDocumentUploadedAt < :uploadedBefore) "
                    + "and exists (select 1 from DatPhong d where d.nguoiDung.id = h.nguoiDung.id and d.status = :checkedOut) "
                    + "and not exists (select 1 from DatPhong d where d.nguoiDung.id = h.nguoiDung.id "
                    + "and (d.status in :activeStatuses or (d.status = :checkedOut and d.checkOutDate > :cutoff)))",
            "select h from HoSoKhach h where h.nguoiDung.id = :uid",
            "select y from YeuCauDuLieu y where y.id = :id");

    @BeforeAll
    static void boot() throws Exception {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .applySetting("hibernate.connection.provider_class",
                        "org.hibernate.engine.jdbc.connections.internal.UserSuppliedConnectionProviderImpl")
                .build();
        MetadataSources sources = new MetadataSources(registry);
        entityClasses().forEach(sources::addAnnotatedClass);
        sessionFactory = sources.buildMetadata().buildSessionFactory();
    }

    @AfterAll
    static void close() {
        if (sessionFactory != null) sessionFactory.close();
        if (registry != null) StandardServiceRegistryBuilder.destroy(registry);
    }

    private static List<Class<?>> entityClasses() throws IOException, URISyntaxException {
        Path dir = Paths.get(com.dev.backend.entity.NguoiDung.class.getResource(".").toURI());
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".class") && !n.contains("$"))
                    .map(n -> "com.dev.backend.entity." + n.substring(0, n.length() - 6))
                    .<Class<?>>map(n -> {
                        try {
                            return Class.forName(n);
                        } catch (ClassNotFoundException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .filter(c -> c.isAnnotationPresent(Entity.class))
                    .toList();
        }
    }

    @Test
    void moiCauJpqlUC05_hopLeVoiEntity() {
        var engine = sessionFactory.unwrap(SessionFactoryImplementor.class).getQueryEngine();
        for (String hql : STATEMENTS) {
            assertThatCode(() -> {
                SqmStatement<?> st = engine.getHqlTranslator().translate(hql, null);
                if (st == null) throw new IllegalStateException("null SQM");
            }).as(hql).doesNotThrowAnyException();
        }
        // tham chiếu để giữ import enum (tham số :checkedOut là BookingStatus)
        assertThatCode(() -> BookingStatus.valueOf("CHECKED_OUT")).doesNotThrowAnyException();
    }

    @Test
    void cauJpqlSaiTenTruong_biBat() {
        var engine = sessionFactory.unwrap(SessionFactoryImplementor.class).getQueryEngine();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> engine.getHqlTranslator()
                .translate("update DatTour t set t.khongTonTai = null where t.nguoiDung.id = :uid", null))
                .isInstanceOf(RuntimeException.class);
    }
}
