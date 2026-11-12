-- =====================================================================
-- PhucNguyen Resort & Tour Hub  (SWP391-HOS-02)
-- Lược đồ CSDL MySQL 8.0.16+
--
-- Quy ước:
--   - Tên bảng: tiếng Việt không dấu, snake_case. Tên cột: tiếng Anh.
--   - Khóa chính / khóa ngoại: CHAR(36) UUID, sinh bằng DEFAULT (UUID()).
--   - Tiền tệ: DECIMAL(15,2) VND.
--   - Engine InnoDB, charset utf8mb4.
--
-- Yêu cầu phiên bản: MySQL >= 8.0.16 (DEFAULT (UUID()) cần 8.0.13,
-- CHECK constraint được thực thi từ 8.0.16).
-- =====================================================================

DROP DATABASE IF EXISTS hotel_management;
CREATE DATABASE hotel_management
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;
USE hotel_management;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;


-- =====================================================================
-- MODULE 1 — TÀI KHOẢN, HỒ SƠ, DỮ LIỆU NỀN
-- =====================================================================

-- ---------------------------------------------------------------------
-- Tài khoản đăng nhập. Không chứa dữ liệu cá nhân nhạy cảm
-- (CCCD/passport) — phần đó tách sang ho_so_khach để phục vụ
-- Luật BVDLCN 91/2025/QH15 và NĐ 356/2025/NĐ-CP.
-- ---------------------------------------------------------------------
CREATE TABLE nguoi_dung (
                            id                  CHAR(36)     NOT NULL DEFAULT (UUID()),
                            email               VARCHAR(190) NOT NULL,
                            password_hash       VARCHAR(255) NOT NULL,
                            full_name           VARCHAR(150) NOT NULL,
                            phone               VARCHAR(20)      NULL,
                            status              ENUM('PENDING_VERIFICATION','ACTIVE','LOCKED','DISABLED','ANONYMIZED')
                                NOT NULL DEFAULT 'PENDING_VERIFICATION',
                            email_verified_at   DATETIME         NULL,
                            verification_token  VARCHAR(100)     NULL,   -- SHA-256 của token xác thực email
                            verification_expires_at DATETIME     NULL,   -- BR-BIZ-04: token sống 24h
                            temp_password_hash  VARCHAR(100)     NULL,   -- UC01 quên mật khẩu: BCrypt của mật khẩu tạm gửi qua email
                            temp_password_expires_at DATETIME    NULL,   -- mật khẩu tạm sống 30 phút; mật khẩu cũ vẫn dùng được tới khi dùng mật khẩu tạm
                            last_login_at       DATETIME         NULL,
                            failed_login_count  INT          NOT NULL DEFAULT 0,   -- BR-BIZ-02
                            locked_until        DATETIME         NULL,             -- BR-BIZ-02: khóa tạm 15 phút
                            must_change_password TINYINT(1)  NOT NULL DEFAULT 0,   -- UC03: mật khẩu tạm
                            anonymized_at       DATETIME         NULL,   -- UC05: quyền xóa dữ liệu
                            deleted_at          DATETIME         NULL,   -- BR-DATA-04: soft delete
                            created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                ON UPDATE CURRENT_TIMESTAMP,
                            CONSTRAINT pk_nguoi_dung PRIMARY KEY (id),
                            CONSTRAINT uq_nguoi_dung_email UNIQUE (email)
) ENGINE = InnoDB;


CREATE TABLE vai_tro (
                         id          CHAR(36)    NOT NULL DEFAULT (UUID()),
                         code        VARCHAR(30) NOT NULL,   -- GUEST, RECEPTIONIST, FNB_STAFF, TOUR_GUIDE, MANAGER, ADMIN
                         name        VARCHAR(80) NOT NULL,
                         description TEXT            NULL,
                         CONSTRAINT pk_vai_tro PRIMARY KEY (id),
                         CONSTRAINT uq_vai_tro_code UNIQUE (code)
) ENGINE = InnoDB;

CREATE TABLE nguoi_dung_vai_tro (
                                    nguoi_dung_id CHAR(36) NOT NULL,
                                    vai_tro_id    CHAR(36) NOT NULL,
                                    assigned_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    CONSTRAINT pk_nguoi_dung_vai_tro PRIMARY KEY (nguoi_dung_id, vai_tro_id),
                                    CONSTRAINT uq_ndvt_one_role UNIQUE (nguoi_dung_id),   -- BR-BIZ-05: 1 vai trò
                                    CONSTRAINT fk_ndvt_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                                        REFERENCES nguoi_dung (id) ON DELETE CASCADE,
                                    CONSTRAINT fk_ndvt_vai_tro FOREIGN KEY (vai_tro_id)
                                        REFERENCES vai_tro (id) ON DELETE RESTRICT
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Dữ liệu cá nhân nhạy cảm — bảng tách riêng, cột giấy tờ lưu ở dạng
-- mã hóa (AES phía ứng dụng, lưu base64). id_number_hash dùng cho
-- tra cứu chính xác mà không cần giải mã.
-- Ẩn danh hóa = xóa nội dung bảng này, giữ nguyên bản ghi tài chính.
-- ---------------------------------------------------------------------
CREATE TABLE ho_so_khach (
                             id                    CHAR(36)     NOT NULL DEFAULT (UUID()),
                             nguoi_dung_id         CHAR(36)     NOT NULL,
                             id_type               ENUM('CCCD','PASSPORT','OTHER') NOT NULL DEFAULT 'CCCD',
                             id_number_encrypted   VARBINARY(512)   NULL,
                             id_number_hash        CHAR(64)         NULL,   -- SHA-256, phục vụ tìm kiếm
                             id_issued_date        DATE             NULL,
                             id_issued_place       VARCHAR(150)     NULL,
                             date_of_birth         DATE             NULL,
                             gender                ENUM('MALE','FEMALE','OTHER') NULL,
                             nationality           VARCHAR(80)      NULL,
                             permanent_address     VARCHAR(255)     NULL,
                             id_document_image_url VARCHAR(500)     NULL,   -- khóa lưu trữ file đã mã hóa AES-256-GCM
                             id_document_mime      VARCHAR(50)      NULL,
                             id_document_uploaded_at DATETIME       NULL,
                             created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                 ON UPDATE CURRENT_TIMESTAMP,
                             CONSTRAINT pk_ho_so_khach PRIMARY KEY (id),
                             CONSTRAINT uq_ho_so_khach_nguoi_dung UNIQUE (nguoi_dung_id),
                             CONSTRAINT fk_hsk_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                                 REFERENCES nguoi_dung (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE INDEX ix_ho_so_khach_id_hash ON ho_so_khach (id_number_hash);

-- ---------------------------------------------------------------------
-- Nhật ký đồng ý xử lý dữ liệu — append-only, chứng minh "sự đồng ý
-- tường minh" theo Luật BVDLCN. Thu hồi bằng cách ghi revoked_at.
-- ---------------------------------------------------------------------
CREATE TABLE dong_y_du_lieu (
                                id             CHAR(36)     NOT NULL DEFAULT (UUID()),
                                nguoi_dung_id  CHAR(36)     NOT NULL,
                                consent_type   ENUM('IDENTITY_DOCUMENT','MARKETING','PAYMENT_STORAGE','POLICE_REPORTING')
                                                            NOT NULL,
                                policy_version VARCHAR(20)  NOT NULL,
                                granted        TINYINT(1)   NOT NULL DEFAULT 1,
                                granted_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                revoked_at     DATETIME         NULL,
                                ip_address     VARCHAR(45)      NULL,
                                CONSTRAINT pk_dong_y_du_lieu PRIMARY KEY (id),
                                CONSTRAINT fk_dydl_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                                    REFERENCES nguoi_dung (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE INDEX ix_dong_y_nguoi_dung ON dong_y_du_lieu (nguoi_dung_id, consent_type);

-- ---------------------------------------------------------------------
-- Yêu cầu thực hiện quyền của chủ thể dữ liệu (UC05)
-- ---------------------------------------------------------------------
CREATE TABLE yeu_cau_du_lieu (
                                 id             CHAR(36)  NOT NULL DEFAULT (UUID()),
                                 nguoi_dung_id  CHAR(36)  NOT NULL,
                                 request_type   ENUM('ERASURE','ACCESS','RECTIFICATION') NOT NULL,
                                 status         ENUM('RECEIVED','PROCESSING','COMPLETED','REJECTED')
                                     NOT NULL DEFAULT 'RECEIVED',
                                 reason         VARCHAR(500)  NULL,
                                 requested_at   DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 approved_at    DATETIME      NULL,
                                 due_at         DATETIME      NULL,   -- BR-LEGAL-03: approved_at + 72h
                                 escalated_at   DATETIME      NULL,   -- EF05-B: quá 72h chưa xét duyệt
                                 reject_reason  VARCHAR(500)  NULL,
                                 processed_at   DATETIME      NULL,
                                 processed_by   CHAR(36)      NULL,
                                 CONSTRAINT pk_yeu_cau_du_lieu PRIMARY KEY (id),
                                 CONSTRAINT fk_ycdl_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                                     REFERENCES nguoi_dung (id) ON DELETE CASCADE,
                                 CONSTRAINT fk_ycdl_processed_by FOREIGN KEY (processed_by)
                                     REFERENCES nguoi_dung (id) ON DELETE SET NULL
) ENGINE = InnoDB;


-- ---------- refresh_token (BR-BIZ-03) ----------
CREATE TABLE refresh_token (
    id            CHAR(36)    NOT NULL DEFAULT (UUID()),
    nguoi_dung_id CHAR(36)    NOT NULL,
    token_hash    CHAR(64)    NOT NULL,           -- SHA-256 của token, không lưu token gốc
    expires_at    DATETIME    NOT NULL,
    revoked_at    DATETIME        NULL,
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_ip    VARCHAR(45)     NULL,
    CONSTRAINT pk_refresh_token PRIMARY KEY (id),
    CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_rt_nguoi_dung FOREIGN KEY (nguoi_dung_id)
        REFERENCES nguoi_dung (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE INDEX ix_refresh_token_user ON refresh_token (nguoi_dung_id, revoked_at);

-- ---------- nhat_ky_kiem_toan (BR-LEGAL-05) ----------
-- Append-only. KHÔNG có FK tới nguoi_dung để bản ghi tồn tại đủ 5 năm kể cả
-- khi tài khoản bị ẩn danh hóa. Cột detail KHÔNG được chứa dữ liệu cá nhân.
CREATE TABLE nhat_ky_kiem_toan (
    id          CHAR(36)      NOT NULL DEFAULT (UUID()),
    actor_id    CHAR(36)          NULL,           -- NULL = hệ thống / khách chưa đăng nhập
    actor_role  VARCHAR(30)       NULL,
    action      VARCHAR(50)   NOT NULL,
    target_type VARCHAR(50)       NULL,
    target_id   VARCHAR(36)       NULL,
    detail      VARCHAR(1000)     NULL,
    ip_address  VARCHAR(45)       NULL,
    user_agent  VARCHAR(255)      NULL,
    created_at  DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT pk_nhat_ky_kiem_toan PRIMARY KEY (id)
) ENGINE = InnoDB;

CREATE INDEX ix_nkkt_target ON nhat_ky_kiem_toan (target_type, target_id, created_at);
CREATE INDEX ix_nkkt_actor ON nhat_ky_kiem_toan (actor_id, created_at);
CREATE INDEX ix_nkkt_action ON nhat_ky_kiem_toan (action, created_at);


-- =====================================================================
-- MODULE 2 — HẠNG PHÒNG, PHÒNG VẬT LÝ, TỒN KHO, ĐẶT PHÒNG
-- =====================================================================

CREATE TABLE hang_phong (
                            id             CHAR(36)      NOT NULL DEFAULT (UUID()),
                            code           VARCHAR(20)   NOT NULL,   -- DLX, STE, VIL...
                            name           VARCHAR(120)  NOT NULL,
                            description    TEXT              NULL,
                            base_price     DECIMAL(15,2) NOT NULL,
                            vat_rate       DECIMAL(5,2)  NOT NULL DEFAULT 8.00,  -- [BR-BIZ-40] % Thuế VAT
                            max_adults     TINYINT       NOT NULL DEFAULT 2,
                            max_children   TINYINT       NOT NULL DEFAULT 1,
                            bed_type       VARCHAR(60)       NULL,
                            area_sqm       DECIMAL(6,2)      NULL,
                            amenities      JSON              NULL,   -- TCVN 4391:2015: tiện nghi theo hạng sao
                            is_active      TINYINT(1)    NOT NULL DEFAULT 1,
                            created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
                                ON UPDATE CURRENT_TIMESTAMP,
                            CONSTRAINT pk_hang_phong PRIMARY KEY (id),
                            CONSTRAINT uq_hang_phong_code UNIQUE (code),
                            CONSTRAINT ck_hang_phong_price CHECK (base_price >= 0),
                            CONSTRAINT ck_hang_phong_vat CHECK (vat_rate >= 0 AND vat_rate <= 100)
) ENGINE = InnoDB;

CREATE TABLE anh_hang_phong (
                                id            CHAR(36)     NOT NULL DEFAULT (UUID()),
                                hang_phong_id CHAR(36)     NOT NULL,
                                image_url     VARCHAR(500) NOT NULL,
                                caption       VARCHAR(200)     NULL,
                                sort_order    SMALLINT     NOT NULL DEFAULT 0,
                                CONSTRAINT pk_anh_hang_phong PRIMARY KEY (id),
                                CONSTRAINT fk_ahp_hang_phong FOREIGN KEY (hang_phong_id)
                                    REFERENCES hang_phong (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Phòng vật lý. Trạng thái tách thành 3 trục độc lập thay vì một enum
-- gộp: chiếm dụng / vệ sinh / khả dụng kỹ thuật (OOO, OOS).
-- Vòng đời AHLEI: VACANT+CLEAN -> OCCUPIED+CLEAN -> OCCUPIED+DIRTY
--                 -> VACANT+DIRTY -> (housekeeping) -> VACANT+CLEAN
-- ---------------------------------------------------------------------
CREATE TABLE phong (
                       id                  CHAR(36)    NOT NULL DEFAULT (UUID()),
                       hang_phong_id       CHAR(36)    NOT NULL,
                       room_number         VARCHAR(10) NOT NULL,
                       floor_no            TINYINT     NOT NULL,
                       bed_type            ENUM('KING','TWIN') NOT NULL DEFAULT 'KING',
                       occupancy_status    ENUM('VACANT','OCCUPIED')               NOT NULL DEFAULT 'VACANT',
                       housekeeping_status ENUM('CLEAN','DIRTY','INSPECTED')       NOT NULL DEFAULT 'CLEAN',
                       service_status      ENUM('IN_SERVICE','OUT_OF_ORDER','OUT_OF_SERVICE')
                           NOT NULL DEFAULT 'IN_SERVICE',
                       note                VARCHAR(255)    NULL,
                       updated_at          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
                           ON UPDATE CURRENT_TIMESTAMP,
                       CONSTRAINT pk_phong PRIMARY KEY (id),
                       CONSTRAINT uq_phong_number UNIQUE (room_number),
                       CONSTRAINT fk_phong_hang_phong FOREIGN KEY (hang_phong_id)
                           REFERENCES hang_phong (id) ON DELETE RESTRICT
) ENGINE = InnoDB;

CREATE INDEX ix_phong_hang_trang_thai
    ON phong (hang_phong_id, occupancy_status, housekeeping_status);

-- ---------------------------------------------------------------------
-- Giá phòng theo từng ngày (rate plan tối giản). Đặc tả gốc không nêu,
-- nhưng UC24 (báo cáo doanh thu) và night audit cần giá theo đêm.
-- Không có dòng cho ngày nào thì lấy hang_phong.base_price.
-- ---------------------------------------------------------------------
CREATE TABLE gia_phong_theo_ngay (
                                     hang_phong_id CHAR(36)      NOT NULL,
                                     rate_date     DATE          NOT NULL,
                                     price         DECIMAL(15,2) NOT NULL,
                                     CONSTRAINT pk_gia_phong_theo_ngay PRIMARY KEY (hang_phong_id, rate_date),
                                     CONSTRAINT fk_gptn_hang_phong FOREIGN KEY (hang_phong_id)
                                         REFERENCES hang_phong (id) ON DELETE CASCADE,
                                     CONSTRAINT ck_gptn_price CHECK (price >= 0)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- TỒN KHO PHÒNG THEO NGÀY — cơ chế chống double-booking (Business Rule 1).
-- Mỗi (hạng phòng, ngày) là một dòng. Đặt phòng = UPDATE nguyên tử
-- sold = sold + n WHERE sold + n <= allotment. Không cần khóa thủ công.
-- ---------------------------------------------------------------------
CREATE TABLE ton_kho_phong (
                               hang_phong_id CHAR(36)  NOT NULL,
                               stay_date     DATE      NOT NULL,
                               allotment     SMALLINT  NOT NULL,   -- số phòng bán được của hạng này trong ngày
                               sold          SMALLINT  NOT NULL DEFAULT 0,
                               CONSTRAINT pk_ton_kho_phong PRIMARY KEY (hang_phong_id, stay_date),
                               CONSTRAINT fk_tkp_hang_phong FOREIGN KEY (hang_phong_id)
                                   REFERENCES hang_phong (id) ON DELETE CASCADE,
                               CONSTRAINT ck_tkp_sold CHECK (sold >= 0 AND sold <= allotment)
) ENGINE = InnoDB;

CREATE INDEX ix_ton_kho_ngay ON ton_kho_phong (stay_date);

-- ---------------------------------------------------------------------
-- Đơn đặt phòng (header). Khách đặt theo HẠNG PHÒNG; số phòng vật lý
-- chỉ được gán lúc check-in (UC09).
-- ---------------------------------------------------------------------
CREATE TABLE dat_phong (
                           id                  CHAR(36)      NOT NULL DEFAULT (UUID()),
                           booking_code        VARCHAR(20)   NOT NULL,
                           nguoi_dung_id       CHAR(36)          NULL,   -- NULL = đặt tại quầy cho khách vãng lai
                           contact_name        VARCHAR(150)  NOT NULL,   -- snapshot; UC05 thay bằng Anon_<8 ký tự cuối id> khi ẩn danh
                           contact_email       VARCHAR(190)      NULL,
                           contact_phone       VARCHAR(20)       NULL,
                           id_number_raw       VARCHAR(50)       NULL,   -- DEPRECATED (V2): luôn NULL, chỉ giữ để migrate dữ liệu cũ
                           id_number_encrypted VARBINARY(512)    NULL,   -- BR-LEGAL-01: AES-256-GCM
                           id_number_hash      CHAR(64)          NULL,   -- SHA-256 để tra cứu
                           check_in_date       DATE          NOT NULL,
                           check_out_date      DATE          NOT NULL,
                           num_adults          TINYINT       NOT NULL DEFAULT 1,
                           num_children        TINYINT       NOT NULL DEFAULT 0,
                           status              ENUM('PENDING','CONFIRMED','CHECKED_IN','CHECKED_OUT','CANCELLED','NO_SHOW')
                               NOT NULL DEFAULT 'PENDING',
                           deposit_amount      DECIMAL(15,2) NOT NULL DEFAULT 0,   -- số tiền ĐÃ TRẢ TRƯỚC (0 khi chờ thanh toán, = estimated_total khi đã trả đủ)
                           estimated_total     DECIMAL(15,2) NOT NULL DEFAULT 0,
                           special_request     VARCHAR(500)      NULL,
                           cancelled_at        DATETIME          NULL,   -- chỉ hệ thống hủy đơn quá hạn thanh toán; khách không tự hủy
                           refund_amount       DECIMAL(15,2)     NULL,   -- không dùng: dự án không hoàn tiền
                           created_by          CHAR(36)          NULL,   -- lễ tân tạo hộ
                           created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
                               ON UPDATE CURRENT_TIMESTAMP,
                           CONSTRAINT pk_dat_phong PRIMARY KEY (id),
                           CONSTRAINT uq_dat_phong_code UNIQUE (booking_code),
                           CONSTRAINT fk_dp_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                               REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                           CONSTRAINT fk_dp_created_by FOREIGN KEY (created_by)
                               REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                           CONSTRAINT ck_dp_date_range CHECK (check_out_date > check_in_date)
) ENGINE = InnoDB;

CREATE INDEX ix_dat_phong_arrival  ON dat_phong (check_in_date, status);
CREATE INDEX ix_dat_phong_departure ON dat_phong (check_out_date, status);
CREATE INDEX ix_dat_phong_nguoi_dung ON dat_phong (nguoi_dung_id);

-- ---------------------------------------------------------------------
-- Dòng đặt phòng = một lượt lưu trú của một phòng. Đây cũng là bản ghi
-- check-in/check-out thực tế (không tách thêm bảng stay).
-- ---------------------------------------------------------------------
CREATE TABLE chi_tiet_dat_phong (
                                    id               CHAR(36)      NOT NULL DEFAULT (UUID()),
                                    dat_phong_id     CHAR(36)      NOT NULL,
                                    hang_phong_id    CHAR(36)      NOT NULL,
                                    phong_id         CHAR(36)          NULL,   -- gán lúc check-in
                                    rate_per_night   DECIMAL(15,2) NOT NULL,   -- giá chốt tại thời điểm đặt
                                    actual_check_in  DATETIME          NULL,
                                    actual_check_out DATETIME          NULL,
                                    checked_in_by    CHAR(36)          NULL,
                                    checked_out_by   CHAR(36)          NULL,
                                    CONSTRAINT pk_chi_tiet_dat_phong PRIMARY KEY (id),
                                    CONSTRAINT fk_ctdp_dat_phong FOREIGN KEY (dat_phong_id)
                                        REFERENCES dat_phong (id) ON DELETE CASCADE,
                                    CONSTRAINT fk_ctdp_hang_phong FOREIGN KEY (hang_phong_id)
                                        REFERENCES hang_phong (id) ON DELETE RESTRICT,
                                    CONSTRAINT fk_ctdp_phong FOREIGN KEY (phong_id)
                                        REFERENCES phong (id) ON DELETE RESTRICT,
                                    CONSTRAINT fk_ctdp_checkin_by FOREIGN KEY (checked_in_by)
                                        REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                                    CONSTRAINT fk_ctdp_checkout_by FOREIGN KEY (checked_out_by)
                                        REFERENCES nguoi_dung (id) ON DELETE SET NULL
) ENGINE = InnoDB;

CREATE INDEX ix_ctdp_phong ON chi_tiet_dat_phong (phong_id, actual_check_out);

-- ---------------------------------------------------------------------
-- Khai báo lưu trú — Luật Cư trú 2020 & Thông tư 55/2021/TT-BCA.
-- Bắt buộc đủ trường cho mọi khách ở thực tế (kể cả khách đi kèm),
-- phục vụ xuất danh sách gửi công an phường/xã.
-- ---------------------------------------------------------------------
CREATE TABLE khai_bao_luu_tru (
                                  id                     CHAR(36)     NOT NULL DEFAULT (UUID()),
                                  chi_tiet_dat_phong_id  CHAR(36)     NOT NULL,
                                  full_name              VARCHAR(150) NOT NULL,
                                  date_of_birth          DATE         NOT NULL,
                                  gender                 ENUM('MALE','FEMALE','OTHER') NOT NULL,
                                  id_type                ENUM('CCCD','PASSPORT','OTHER') NOT NULL,
                                  id_number_encrypted    VARBINARY(512) NOT NULL,
                                  nationality            VARCHAR(80)  NOT NULL,
                                  permanent_address      VARCHAR(255)     NULL,
                                  stay_purpose           VARCHAR(150)     NULL,   -- lý do lưu trú (Luật Cư trú Đ.30)
                                  is_primary_guest       TINYINT(1)   NOT NULL DEFAULT 0,
                                  declared_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                  exported_at            DATETIME         NULL,   -- thời điểm đưa vào báo cáo
                                  exported_by            CHAR(36)         NULL,   -- nhân viên đánh dấu đã khai báo
                                  updated_at             DATETIME         NULL,
                                  CONSTRAINT pk_khai_bao_luu_tru PRIMARY KEY (id),
                                  CONSTRAINT fk_kblt_ctdp FOREIGN KEY (chi_tiet_dat_phong_id)
                                      REFERENCES chi_tiet_dat_phong (id) ON DELETE CASCADE,
                                  CONSTRAINT fk_kblt_exported_by FOREIGN KEY (exported_by)
                                      REFERENCES nguoi_dung (id) ON DELETE SET NULL
) ENGINE = InnoDB;

CREATE INDEX ix_kblt_declared ON khai_bao_luu_tru (declared_at);
CREATE INDEX ix_kblt_exported ON khai_bao_luu_tru (exported_at, declared_at);


-- =====================================================================
-- MODULE 3 — NHÀ HÀNG: THỰC ĐƠN, BÀN, ĐẶT BÀN, ĐƠN MÓN (KOT)
-- =====================================================================

CREATE TABLE nhom_mon_an (
                             id         CHAR(36)     NOT NULL DEFAULT (UUID()),
                             name       VARCHAR(100) NOT NULL,
                             sort_order SMALLINT     NOT NULL DEFAULT 0,
                             is_active  TINYINT(1)   NOT NULL DEFAULT 1,
                             CONSTRAINT pk_nhom_mon_an PRIMARY KEY (id),
                             CONSTRAINT uq_nhom_mon_an_name UNIQUE (name)
) ENGINE = InnoDB;

CREATE TABLE mon_an (
                        id             CHAR(36)      NOT NULL DEFAULT (UUID()),
                        nhom_mon_an_id CHAR(36)      NOT NULL,
                        code           VARCHAR(20)   NOT NULL,
                        name           VARCHAR(150)  NOT NULL,
                        description    TEXT              NULL,
                        price          DECIMAL(15,2) NOT NULL,
                        image_url      VARCHAR(500)      NULL,
                        prep_minutes   SMALLINT          NULL,
                        is_available   TINYINT(1)    NOT NULL DEFAULT 1,
                        created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        CONSTRAINT pk_mon_an PRIMARY KEY (id),
                        CONSTRAINT uq_mon_an_code UNIQUE (code),
                        CONSTRAINT fk_ma_nhom FOREIGN KEY (nhom_mon_an_id)
                            REFERENCES nhom_mon_an (id) ON DELETE RESTRICT,
                        CONSTRAINT ck_mon_an_price CHECK (price >= 0)
) ENGINE = InnoDB;

CREATE TABLE ban_an (
                        id           CHAR(36)    NOT NULL DEFAULT (UUID()),
                        table_number VARCHAR(10) NOT NULL,
                        capacity     TINYINT     NOT NULL,
                        zone         VARCHAR(50)     NULL,   -- Indoor / Poolside / Terrace
                        is_active    TINYINT(1)  NOT NULL DEFAULT 1,
                        CONSTRAINT pk_ban_an PRIMARY KEY (id),
                        CONSTRAINT uq_ban_an_number UNIQUE (table_number),
                        CONSTRAINT ck_ban_an_capacity CHECK (capacity > 0)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Đặt bàn theo KHUNG GIỜ (khác hẳn cơ chế đặt phòng theo khoảng ngày).
-- active_slot là cột sinh: NULL khi đơn đã hủy, nhờ đó UNIQUE index
-- không chặn việc đặt lại cùng bàn/cùng giờ sau khi hủy.
-- ---------------------------------------------------------------------

CREATE TABLE dat_ban (
                        id CHAR(36) NOT NULL DEFAULT (UUID()),
                        nguoi_dung_id CHAR(36) NULL,
                        dat_phong_id CHAR(36) NULL,
                        ban_an_id CHAR(36) NOT NULL,
                        reservation_date DATE NOT NULL,
                        slot_start TIME NOT NULL,
                        slot_end TIME NOT NULL,
                        party_size TINYINT NOT NULL,
                        contact_name VARCHAR(150) NOT NULL,
                        contact_phone VARCHAR(20) NULL,
                        contact_email VARCHAR(190) NULL,
                        preferred_zone VARCHAR(50) NULL,
                        status ENUM('CONFIRMED','SEATED','COMPLETED','CANCELLED','NO_SHOW') NOT NULL DEFAULT 'CONFIRMED',
                        note VARCHAR(300) NULL,
                        created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        active_slot CHAR(1) GENERATED ALWAYS AS (IF(status IN ('CANCELLED','NO_SHOW'), NULL, 'Y')) STORED,
                        CONSTRAINT pk_dat_ban PRIMARY KEY (id),
                        CONSTRAINT uq_dat_ban_slot UNIQUE (ban_an_id, reservation_date, slot_start, active_slot),
                        CONSTRAINT fk_db_nguoi_dung FOREIGN KEY (nguoi_dung_id) REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                        CONSTRAINT fk_db_dat_phong FOREIGN KEY (dat_phong_id) REFERENCES dat_phong (id) ON DELETE SET NULL,
                        CONSTRAINT fk_db_ban_an FOREIGN KEY (ban_an_id) REFERENCES ban_an (id) ON DELETE RESTRICT,
                        CONSTRAINT ck_db_slot CHECK (slot_end <> slot_start),
                        CONSTRAINT ck_db_party CHECK (party_size > 0)
) ENGINE = InnoDB;

CREATE INDEX ix_dat_ban_ngay ON dat_ban (reservation_date, slot_start);


-- ---------------------------------------------------------------------
-- Đơn món = KOT (Kitchen Order Ticket). charge_to_room quyết định
-- đơn này có được đẩy vào folio hay thu tiền ngay.
-- ---------------------------------------------------------------------
CREATE TABLE don_mon (
                         id             CHAR(36)      NOT NULL DEFAULT (UUID()),
                         order_code     VARCHAR(20)   NOT NULL,
                         order_type     ENUM('ROOM_SERVICE','DINE_IN','TAKEAWAY') NOT NULL,
                         dat_phong_id   CHAR(36)          NULL,   -- bắt buộc khi charge_to_room = 1
                         ban_an_id      CHAR(36)          NULL,
                         dat_ban_id     CHAR(36)          NULL,
                         nguoi_dung_id  CHAR(36)          NULL,
                         status         ENUM('PENDING','PREPARING','SERVED','CANCELLED')
                             NOT NULL DEFAULT 'PENDING',
                         charge_to_room TINYINT(1)    NOT NULL DEFAULT 0,
                         total_amount   DECIMAL(15,2) NOT NULL DEFAULT 0,
                         note           VARCHAR(300)      NULL,
                         ordered_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         served_at      DATETIME          NULL,
                         handled_by     CHAR(36)          NULL,
                         CONSTRAINT pk_don_mon PRIMARY KEY (id),
                         CONSTRAINT uq_don_mon_code UNIQUE (order_code),
                         CONSTRAINT fk_dm_dat_phong FOREIGN KEY (dat_phong_id)
                             REFERENCES dat_phong (id) ON DELETE RESTRICT,
                         CONSTRAINT fk_dm_ban_an FOREIGN KEY (ban_an_id)
                             REFERENCES ban_an (id) ON DELETE SET NULL,
                         CONSTRAINT fk_dm_dat_ban FOREIGN KEY (dat_ban_id)
                             REFERENCES dat_ban (id) ON DELETE RESTRICT,
                         CONSTRAINT fk_dm_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                             REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                         CONSTRAINT fk_dm_handled_by FOREIGN KEY (handled_by)
                             REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                         CONSTRAINT ck_dm_charge_to_room CHECK (charge_to_room = 0 OR dat_phong_id IS NOT NULL)
) ENGINE = InnoDB;

CREATE INDEX ix_don_mon_kitchen ON don_mon (status, ordered_at);
CREATE INDEX ix_don_mon_dat_phong ON don_mon (dat_phong_id);
CREATE INDEX ix_don_mon_dat_ban ON don_mon (dat_ban_id);

CREATE TABLE chi_tiet_don_mon (
                                  id         CHAR(36)      NOT NULL DEFAULT (UUID()),
                                  don_mon_id CHAR(36)      NOT NULL,
                                  mon_an_id  CHAR(36)      NOT NULL,
                                  quantity   SMALLINT      NOT NULL,
                                  unit_price DECIMAL(15,2) NOT NULL,   -- snapshot giá tại thời điểm gọi món
                                  note       VARCHAR(200)      NULL,
                                  line_total DECIMAL(15,2) GENERATED ALWAYS AS (quantity * unit_price) STORED,
                                  CONSTRAINT pk_chi_tiet_don_mon PRIMARY KEY (id),
                                  CONSTRAINT fk_ctdm_don_mon FOREIGN KEY (don_mon_id)
                                      REFERENCES don_mon (id) ON DELETE CASCADE,
                                  CONSTRAINT fk_ctdm_mon_an FOREIGN KEY (mon_an_id)
                                      REFERENCES mon_an (id) ON DELETE RESTRICT,
                                  CONSTRAINT ck_ctdm_quantity CHECK (quantity > 0)
) ENGINE = InnoDB;

CREATE TABLE lich_su_trang_thai_don (
                                        id          CHAR(36) NOT NULL DEFAULT (UUID()),
                                        don_mon_id  CHAR(36) NOT NULL,
                                        from_status VARCHAR(20)  NULL,
                                        to_status   VARCHAR(20) NOT NULL,
                                        changed_by  CHAR(36)     NULL,
                                        changed_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                        CONSTRAINT pk_lich_su_trang_thai_don PRIMARY KEY (id),
                                        CONSTRAINT fk_lsttd_don_mon FOREIGN KEY (don_mon_id)
                                            REFERENCES don_mon (id) ON DELETE CASCADE,
                                        CONSTRAINT fk_lsttd_changed_by FOREIGN KEY (changed_by)
                                            REFERENCES nguoi_dung (id) ON DELETE SET NULL
) ENGINE = InnoDB;


-- =====================================================================
-- MODULE 4 — TOUR: CATALOG, LỊCH KHỞI HÀNH, ĐẶT TOUR, ĐÁNH GIÁ
-- =====================================================================

CREATE TABLE tour (
                      id                CHAR(36)      NOT NULL DEFAULT (UUID()),
                      code              VARCHAR(20)   NOT NULL,
                      name              VARCHAR(180)  NOT NULL,
                      description       TEXT              NULL,
                      itinerary         TEXT              NULL,
                      duration_hours    DECIMAL(5,2)  NOT NULL,
                      price_per_person  DECIMAL(15,2) NOT NULL,
                      min_participants  TINYINT       NOT NULL DEFAULT 1,
                      meeting_point     VARCHAR(255)      NULL,
                      latitude          DECIMAL(10,7)     NULL,   -- Google Maps / OpenWeather
                      longitude         DECIMAL(10,7)     NULL,
    -- Luật Du lịch 2017, Chương VI: thông tin an toàn & bảo hiểm bắt buộc hiển thị
    -- (không có chính sách hoàn tiền: booking đã thanh toán không hủy/hoàn)
                      safety_warning    TEXT          NOT NULL,
                      insurance_info    TEXT          NOT NULL,
                      is_active         TINYINT(1)    NOT NULL DEFAULT 1,
                      created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      updated_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
                          ON UPDATE CURRENT_TIMESTAMP,
                      CONSTRAINT pk_tour PRIMARY KEY (id),
                      CONSTRAINT uq_tour_code UNIQUE (code),
                      CONSTRAINT ck_tour_price CHECK (price_per_person >= 0)
) ENGINE = InnoDB;

CREATE TABLE anh_tour (
                          id         CHAR(36)     NOT NULL DEFAULT (UUID()),
                          tour_id    CHAR(36)     NOT NULL,
                          image_url  VARCHAR(500) NOT NULL,
                          caption    VARCHAR(200)     NULL,
                          sort_order SMALLINT     NOT NULL DEFAULT 0,
                          CONSTRAINT pk_anh_tour PRIMARY KEY (id),
                          CONSTRAINT fk_at_tour FOREIGN KEY (tour_id)
                              REFERENCES tour (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Lịch khởi hành = TỒN KHO CHỖ NGỒI. Khác đặt phòng ở chỗ đây là đếm
-- chỗ còn lại, không phải khóa độc quyền một tài nguyên.
-- ---------------------------------------------------------------------
CREATE TABLE lich_khoi_hanh_tour (
                                     id             CHAR(36)  NOT NULL DEFAULT (UUID()),
                                     tour_id        CHAR(36)  NOT NULL,
                                     departure_date DATE      NOT NULL,
                                     departure_time TIME          NULL,
                                     capacity       SMALLINT  NOT NULL,
                                     booked_seats   SMALLINT  NOT NULL DEFAULT 0,
                                     guide_id       CHAR(36)      NULL,   -- Tour Guide, xem manifest (UC17)
                                     status         ENUM('SCHEDULED','FULL','DEPARTED','COMPLETED','CANCELLED')
                                         NOT NULL DEFAULT 'SCHEDULED',
                                     actual_departure_at  DATETIME NULL,   -- UC17: thời gian thực tế bắt đầu khởi hành (HDV đóng list điểm danh)
                                     actual_completion_at DATETIME NULL,   -- UC17: thời gian thực tế kết thúc tour (HDV đánh dấu hoàn thành)
                                     CONSTRAINT pk_lich_khoi_hanh_tour PRIMARY KEY (id),
                                     CONSTRAINT uq_lkht_tour_date UNIQUE (tour_id, departure_date, departure_time),
                                     CONSTRAINT fk_lkht_tour FOREIGN KEY (tour_id)
                                         REFERENCES tour (id) ON DELETE CASCADE,
                                     CONSTRAINT fk_lkht_guide FOREIGN KEY (guide_id)
                                         REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                                     CONSTRAINT ck_lkht_seats CHECK (booked_seats >= 0 AND booked_seats <= capacity)
) ENGINE = InnoDB;

CREATE INDEX ix_lkht_guide_ngay ON lich_khoi_hanh_tour (guide_id, departure_date);

CREATE TABLE dat_tour (
                          id                 CHAR(36)      NOT NULL DEFAULT (UUID()),
                          booking_code       VARCHAR(20)   NOT NULL,
                          lich_khoi_hanh_id  CHAR(36)      NOT NULL,
                          nguoi_dung_id      CHAR(36)          NULL,
                          dat_phong_id       CHAR(36)          NULL,   -- bắt buộc khi charge_to_room = 1
                          contact_name       VARCHAR(150)  NOT NULL,
                          contact_email      VARCHAR(190)      NULL,   -- NULL: lễ tân đặt tại quầy, khách không cung cấp email
                          contact_phone      VARCHAR(20)       NULL,
                          num_participants   SMALLINT      NOT NULL,
                          unit_price         DECIMAL(15,2) NOT NULL,
                          total_amount       DECIMAL(15,2) GENERATED ALWAYS AS (num_participants * unit_price) STORED,
                          charge_to_room     TINYINT(1)    NOT NULL DEFAULT 0,
                          status             ENUM('PENDING','CONFIRMED','COMPLETED','CANCELLED','NO_SHOW')
                              NOT NULL DEFAULT 'PENDING',
                          special_requests   VARCHAR(500)      NULL,
                          created_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          cancelled_at       DATETIME          NULL,
                          attendance_note    VARCHAR(500)      NULL,   -- UC17: ghi chú của HDV khi điểm danh (trường hợp đặc biệt)
                          CONSTRAINT pk_dat_tour PRIMARY KEY (id),
                          CONSTRAINT uq_dat_tour_code UNIQUE (booking_code),
                          CONSTRAINT fk_dt_lkht FOREIGN KEY (lich_khoi_hanh_id)
                              REFERENCES lich_khoi_hanh_tour (id) ON DELETE RESTRICT,
                          CONSTRAINT fk_dt_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                              REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                          CONSTRAINT fk_dt_dat_phong FOREIGN KEY (dat_phong_id)
                              REFERENCES dat_phong (id) ON DELETE RESTRICT,
                          CONSTRAINT ck_dt_participants CHECK (num_participants > 0),
                          CONSTRAINT ck_dt_charge_to_room CHECK (charge_to_room = 0 OR dat_phong_id IS NOT NULL)
) ENGINE = InnoDB;

CREATE INDEX ix_dat_tour_lkht ON dat_tour (lich_khoi_hanh_id, status);
CREATE INDEX ix_dat_tour_dat_phong ON dat_tour (dat_phong_id);

-- UC16: danh sách người tham gia của một booking tour (đặt cho nhiều người).
CREATE TABLE khach_tham_gia_tour (
                          id             CHAR(36)     NOT NULL DEFAULT (UUID()),
                          dat_tour_id    CHAR(36)     NOT NULL,
                          sort_order     SMALLINT     NOT NULL,   -- thứ tự Khách 1, Khách 2…
                          full_name      VARCHAR(150) NOT NULL,
                          phone          VARCHAR(20)      NULL,
                          date_of_birth  DATE             NULL,
                          is_booker      TINYINT(1)   NOT NULL DEFAULT 0, -- người đặt tour cũng tham gia
                          attendance_status ENUM('PRESENT','ABSENT') NULL,  -- UC17: điểm danh từng khách, NULL = chưa điểm danh
                          CONSTRAINT pk_khach_tham_gia_tour PRIMARY KEY (id),
                          CONSTRAINT fk_ktgt_dat_tour FOREIGN KEY (dat_tour_id)
                              REFERENCES dat_tour (id) ON DELETE CASCADE,
                          CONSTRAINT uq_ktgt_thu_tu UNIQUE (dat_tour_id, sort_order)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Đánh giá đa đối tượng (phòng / tour / nhà hàng) — UC18, UC19.
-- Ràng buộc "chỉ đánh giá sau khi trải nghiệm" thực thi ở tầng service.
-- ---------------------------------------------------------------------
CREATE TABLE danh_gia (
                          id             CHAR(36)  NOT NULL DEFAULT (UUID()),
                          nguoi_dung_id  CHAR(36)  NOT NULL,
                          target_type    ENUM('ROOM_STAY','TOUR','RESTAURANT') NOT NULL,
                          target_id      CHAR(36)  NOT NULL,   -- dat_phong.id | dat_tour.id | don_mon.id
                          rating         TINYINT   NOT NULL,
                          comment        TEXT          NULL,
                          is_visible     TINYINT(1) NOT NULL DEFAULT 1,
                          moderated_by   CHAR(36)      NULL,
                          moderated_at   DATETIME      NULL,
                          created_at     DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          CONSTRAINT pk_danh_gia PRIMARY KEY (id),
                          CONSTRAINT uq_danh_gia_target UNIQUE (nguoi_dung_id, target_type, target_id),
                          CONSTRAINT fk_dg_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                              REFERENCES nguoi_dung (id) ON DELETE CASCADE,
                          CONSTRAINT fk_dg_moderated_by FOREIGN KEY (moderated_by)
                              REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                          CONSTRAINT ck_dg_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE = InnoDB;

CREATE INDEX ix_danh_gia_target ON danh_gia (target_type, target_id, is_visible);


-- =====================================================================
-- MODULE 5 — FOLIO, HÓA ĐƠN HỢP NHẤT, THANH TOÁN, NIGHT AUDIT
-- =====================================================================

-- ---------------------------------------------------------------------
-- Ngày làm việc (business date) — tách khỏi ngày hệ thống. Night audit
-- đóng ngày, post tiền phòng và chốt số liệu công suất/doanh thu.
-- ---------------------------------------------------------------------
CREATE TABLE ngay_lam_viec (
                               business_date    DATE          NOT NULL,
                               status           ENUM('OPEN','CLOSED') NOT NULL DEFAULT 'OPEN',
                               rooms_available  SMALLINT      NOT NULL DEFAULT 0,
                               rooms_sold       SMALLINT      NOT NULL DEFAULT 0,
                               occupancy_rate   DECIMAL(5,2)  NOT NULL DEFAULT 0,   -- UC22
                               room_revenue     DECIMAL(15,2) NOT NULL DEFAULT 0,   -- USALI: Rooms
                               fnb_revenue      DECIMAL(15,2) NOT NULL DEFAULT 0,   -- USALI: Food & Beverage
                               tour_revenue     DECIMAL(15,2) NOT NULL DEFAULT 0,   -- USALI: Minor Operated
                               closed_at        DATETIME          NULL,
                               closed_by        CHAR(36)          NULL,
                               CONSTRAINT pk_ngay_lam_viec PRIMARY KEY (business_date),
                               CONSTRAINT fk_nlv_closed_by FOREIGN KEY (closed_by)
                                   REFERENCES nguoi_dung (id) ON DELETE SET NULL
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- FOLIO — sổ ghi nợ của một lượt lưu trú. Một đơn đặt phòng một folio.
-- ---------------------------------------------------------------------
CREATE TABLE so_khach (
                          id           CHAR(36)    NOT NULL DEFAULT (UUID()),
                          folio_number VARCHAR(20) NOT NULL,
                          dat_phong_id CHAR(36)    NOT NULL,
                          status       ENUM('OPEN','CLOSED') NOT NULL DEFAULT 'OPEN',
                          opened_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          closed_at    DATETIME        NULL,
                          CONSTRAINT pk_so_khach PRIMARY KEY (id),
                          CONSTRAINT uq_so_khach_number UNIQUE (folio_number),
                          CONSTRAINT uq_so_khach_dat_phong UNIQUE (dat_phong_id),
                          CONSTRAINT fk_sk_dat_phong FOREIGN KEY (dat_phong_id)
                              REFERENCES dat_phong (id) ON DELETE RESTRICT
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- GIAO DỊCH FOLIO — bảng trung tâm của cả hệ thống. Mọi phát sinh từ
-- 3 nguồn doanh thu và mọi khoản thu đều là một dòng ở đây.
-- APPEND-ONLY: sửa sai bằng dòng đối ứng (reversal_of_id), không UPDATE.
-- Số dư = SUM(signed_amount); DEBIT (+) là ghi nợ khách, CREDIT (-) là thu.
-- ---------------------------------------------------------------------
CREATE TABLE giao_dich_so_khach (
                                    id               CHAR(36)      NOT NULL DEFAULT (UUID()),
                                    so_khach_id      CHAR(36)      NOT NULL,
                                    transaction_type ENUM('ROOM','FNB','TOUR','SERVICE_CHARGE','VAT','PAYMENT','REFUND','ADJUSTMENT')
                                                                   NOT NULL,
                                    direction        ENUM('DEBIT','CREDIT') NOT NULL,
                                    amount           DECIMAL(15,2) NOT NULL,
                                    signed_amount    DECIMAL(15,2) GENERATED ALWAYS AS
                                        (IF(direction = 'DEBIT', amount, -amount)) STORED,
                                    description      VARCHAR(255)  NOT NULL,
                                    source_ref_type  ENUM('ROOM_NIGHT','FOOD_ORDER','TOUR_BOOKING','PAYMENT','MANUAL')
                                        NOT NULL,
                                    source_ref_id    CHAR(36)          NULL,
                                    business_date    DATE          NOT NULL,
                                    posted_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    posted_by        CHAR(36)          NULL,
                                    reversal_of_id   CHAR(36)          NULL,
                                    CONSTRAINT pk_giao_dich_so_khach PRIMARY KEY (id),
                                    CONSTRAINT fk_gdsk_so_khach FOREIGN KEY (so_khach_id)
                                        REFERENCES so_khach (id) ON DELETE RESTRICT,
                                    CONSTRAINT fk_gdsk_posted_by FOREIGN KEY (posted_by)
                                        REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                                    CONSTRAINT fk_gdsk_reversal FOREIGN KEY (reversal_of_id)
                                        REFERENCES giao_dich_so_khach (id) ON DELETE RESTRICT,
                                    CONSTRAINT ck_gdsk_amount CHECK (amount > 0)
) ENGINE = InnoDB;

CREATE INDEX ix_gdsk_so_khach ON giao_dich_so_khach (so_khach_id, posted_at);
CREATE INDEX ix_gdsk_bao_cao  ON giao_dich_so_khach (business_date, transaction_type);
CREATE INDEX ix_gdsk_source   ON giao_dich_so_khach (source_ref_type, source_ref_id);

-- ---------------------------------------------------------------------
-- Hóa đơn hợp nhất (UC20). Chỉ được phát hành khi folio đã đủ dòng.
-- ---------------------------------------------------------------------
CREATE TABLE hoa_don (
                         id                  CHAR(36)      NOT NULL DEFAULT (UUID()),
                         invoice_number      VARCHAR(30)   NOT NULL,
                         so_khach_id         CHAR(36)      NOT NULL,
                         room_subtotal       DECIMAL(15,2) NOT NULL DEFAULT 0,
                         fnb_subtotal        DECIMAL(15,2) NOT NULL DEFAULT 0,
                         tour_subtotal       DECIMAL(15,2) NOT NULL DEFAULT 0,
                         service_charge_rate DECIMAL(5,2)  NOT NULL DEFAULT 5.00,
                         service_charge      DECIMAL(15,2) NOT NULL DEFAULT 0,
                         vat_rate            DECIMAL(5,2)  NOT NULL DEFAULT 8.00,
                         vat_amount          DECIMAL(15,2) NOT NULL DEFAULT 0,
                         deposit_applied     DECIMAL(15,2) NOT NULL DEFAULT 0,
                         total_amount        DECIMAL(15,2) NOT NULL DEFAULT 0,
                         status              ENUM('DRAFT','ISSUED','PAID','VOID') NOT NULL DEFAULT 'DRAFT',
                         issued_at           DATETIME          NULL,
                         paid_at             DATETIME          NULL,
                         issued_by           CHAR(36)          NULL,
                         CONSTRAINT pk_hoa_don PRIMARY KEY (id),
                         CONSTRAINT uq_hoa_don_number UNIQUE (invoice_number),
                         CONSTRAINT fk_hd_so_khach FOREIGN KEY (so_khach_id)
                             REFERENCES so_khach (id) ON DELETE RESTRICT,
                         CONSTRAINT fk_hd_issued_by FOREIGN KEY (issued_by)
                             REFERENCES nguoi_dung (id) ON DELETE SET NULL
) ENGINE = InnoDB;

CREATE TABLE chi_tiet_hoa_don (
                                  id          CHAR(36)      NOT NULL DEFAULT (UUID()),
                                  hoa_don_id  CHAR(36)      NOT NULL,
                                  line_group  ENUM('ROOM','FNB','TOUR','OTHER') NOT NULL,
                                  description VARCHAR(255)  NOT NULL,
                                  quantity    DECIMAL(10,2) NOT NULL DEFAULT 1,
                                  unit_price  DECIMAL(15,2) NOT NULL,
                                  line_total  DECIMAL(15,2) NOT NULL,
                                  sort_order  SMALLINT      NOT NULL DEFAULT 0,
                                  CONSTRAINT pk_chi_tiet_hoa_don PRIMARY KEY (id),
                                  CONSTRAINT fk_cthd_hoa_don FOREIGN KEY (hoa_don_id)
                                      REFERENCES hoa_don (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Thanh toán — trả trước 100% khi đặt phòng (ROOM_PREPAID) / đặt tour
-- (TOUR_DIRECT) qua SePay, và thanh toán cuối lúc check-out (UC21).
-- Dự án KHÔNG nhận cọc. payment_code = nội dung chuyển khoản (PN + 8 ký tự).
-- ---------------------------------------------------------------------
CREATE TABLE thanh_toan (
                            id               CHAR(36)      NOT NULL DEFAULT (UUID()),
                            payment_code     VARCHAR(30)   NOT NULL,
                            payment_scope    ENUM('ROOM_PREPAID','FINAL_INVOICE','TOUR_DIRECT','FNB_DIRECT','REFUND')
                                                           NOT NULL,
                            dat_phong_id     CHAR(36)          NULL,
                            hoa_don_id       CHAR(36)          NULL,
                            dat_tour_id      CHAR(36)          NULL,
                            don_mon_id       CHAR(36)          NULL,
                            method           ENUM('CASH','CARD','VNPAY','STRIPE','BANK_TRANSFER') NOT NULL,
                            amount           DECIMAL(15,2) NOT NULL,
                            currency         CHAR(3)       NOT NULL DEFAULT 'VND',
                            status           ENUM('INITIATED','SUCCEEDED','FAILED','REFUNDED','CANCELLED') NOT NULL DEFAULT 'INITIATED',
                            gateway_txn_id   VARCHAR(100)      NULL,
                            gateway_response JSON              NULL,
                            refund_of_id     CHAR(36)          NULL,
                            paid_at          DATETIME          NULL,
                            created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            CONSTRAINT pk_thanh_toan PRIMARY KEY (id),
                            CONSTRAINT uq_thanh_toan_code UNIQUE (payment_code),
                            CONSTRAINT fk_tt_dat_phong FOREIGN KEY (dat_phong_id)
                                REFERENCES dat_phong (id) ON DELETE RESTRICT,
                            CONSTRAINT fk_tt_hoa_don FOREIGN KEY (hoa_don_id)
                                REFERENCES hoa_don (id) ON DELETE RESTRICT,
                            CONSTRAINT fk_tt_dat_tour FOREIGN KEY (dat_tour_id)
                                REFERENCES dat_tour (id) ON DELETE RESTRICT,
                            CONSTRAINT fk_tt_don_mon FOREIGN KEY (don_mon_id)
                                REFERENCES don_mon (id) ON DELETE RESTRICT,
                            CONSTRAINT fk_tt_refund_of FOREIGN KEY (refund_of_id)
                                REFERENCES thanh_toan (id) ON DELETE RESTRICT,
                            CONSTRAINT ck_tt_amount CHECK (amount > 0)
) ENGINE = InnoDB;

CREATE INDEX ix_thanh_toan_gateway ON thanh_toan (gateway_txn_id);


-- =====================================================================
-- HẠ TẦNG DÙNG CHUNG — nhật ký gửi Email/SMS
-- =====================================================================

CREATE TABLE nhat_ky_thong_bao (
                                   id           CHAR(36)  NOT NULL DEFAULT (UUID()),
                                   channel      ENUM('EMAIL','SMS') NOT NULL,
                                   template_code VARCHAR(50) NOT NULL,   -- BOOKING_CONFIRM, TOUR_QR, INVOICE...
                                   recipient    VARCHAR(190) NOT NULL,
                                   subject      VARCHAR(200)     NULL,
                                   payload      JSON             NULL,
                                   status       ENUM('QUEUED','SENT','FAILED') NOT NULL DEFAULT 'QUEUED',
                                   provider_id  VARCHAR(100)     NULL,
                                   error_message VARCHAR(500)    NULL,
                                   created_at   DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   sent_at      DATETIME      NULL,
                                   CONSTRAINT pk_nhat_ky_thong_bao PRIMARY KEY (id)
) ENGINE = InnoDB;

CREATE INDEX ix_nktb_status ON nhat_ky_thong_bao (status, created_at);


-- =====================================================================
-- QUYỀN RIÊNG TƯ — hàng chờ tự động xóa dữ liệu cá nhân theo đơn
-- (04_Implement/08_Data_Erasure_Request_Design.md). Đơn ở trạng thái kết thúc
-- (CHECKED_OUT / COMPLETED / NO_SHOW / CANCELLED) được job đưa vào hàng chờ;
-- tới due_at thì xóa liên hệ, CCCD, ghi chú của ĐƠN đó (không đụng tài khoản).
-- Mỗi đơn tối đa 1 dòng (uq_hcxdl_target). Không FK tới đơn vì target đa hình.
-- =====================================================================

CREATE TABLE hang_cho_xoa_du_lieu (
                                      id             CHAR(36)     NOT NULL DEFAULT (UUID()),
                                      target_type    ENUM('DAT_PHONG','DAT_TOUR','DAT_BAN') NOT NULL,
                                      target_id      CHAR(36)     NOT NULL,
                                      trigger_status VARCHAR(20)  NOT NULL,   -- trạng thái đơn lúc vào hàng chờ
                                      enqueued_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                      due_at         DATETIME     NOT NULL,   -- enqueued_at + app.privacy.purge-after-hours
                                      status         ENUM('SCHEDULED','ON_HOLD','PURGED') NOT NULL DEFAULT 'SCHEDULED',
                                      hold_reason    VARCHAR(255)     NULL,
                                      held_by        CHAR(36)         NULL,
                                      held_at        DATETIME         NULL,
                                      purged_at      DATETIME         NULL,
                                      purged_by      CHAR(36)         NULL,   -- NULL = job tự động
                                      -- Khách yêu cầu xóa ngay: lễ tân xác minh rồi đánh dấu, ADMIN bấm xóa. Vẫn đếm ngược bình thường.
                                      purge_requested_at DATETIME     NULL,
                                      purge_requested_by CHAR(36)     NULL,
                                      purge_request_note VARCHAR(255) NULL,   -- cách đã xác minh khách
                                      attempts       TINYINT      NOT NULL DEFAULT 0,
                                      last_error     VARCHAR(255)     NULL,
                                      CONSTRAINT pk_hang_cho_xoa_du_lieu PRIMARY KEY (id),
                                      CONSTRAINT uq_hcxdl_target UNIQUE (target_type, target_id),
                                      CONSTRAINT fk_hcxdl_held_by FOREIGN KEY (held_by)
                                          REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                                      CONSTRAINT fk_hcxdl_purged_by FOREIGN KEY (purged_by)
                                          REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                                      CONSTRAINT fk_hcxdl_requested_by FOREIGN KEY (purge_requested_by)
                                          REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                                      CONSTRAINT ck_hcxdl_hold CHECK (status <> 'ON_HOLD' OR hold_reason IS NOT NULL)
) ENGINE = InnoDB;

CREATE INDEX ix_hcxdl_due ON hang_cho_xoa_du_lieu (status, due_at);


-- =====================================================================
-- TRIGGER — bảo vệ tính bất biến của sổ folio
-- =====================================================================

DELIMITER $$

CREATE TRIGGER trg_gdsk_no_update
    BEFORE UPDATE ON giao_dich_so_khach
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Folio la append-only: hay ghi dong doi ung thay vi sua.';
END$$

CREATE TRIGGER trg_gdsk_no_delete
    BEFORE DELETE ON giao_dich_so_khach
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Folio la append-only: khong duoc xoa giao dich.';
END$$

DELIMITER ;


-- =====================================================================
-- VIEW — số dư folio, tồn phòng, doanh thu
-- =====================================================================

-- Số dư hiện tại của từng folio. Business Rule 2 (chặn check-out khi
-- còn nợ) chỉ cần kiểm balance = 0 trên view này.
CREATE OR REPLACE VIEW v_so_du_folio AS
SELECT  sk.id                                   AS so_khach_id,
        sk.folio_number,
        sk.dat_phong_id,
        sk.status,
        COALESCE(SUM(g.signed_amount), 0)       AS balance,
        COALESCE(SUM(CASE WHEN g.direction = 'DEBIT'  THEN g.amount END), 0) AS total_charges,
        COALESCE(SUM(CASE WHEN g.direction = 'CREDIT' THEN g.amount END), 0) AS total_payments
FROM    so_khach sk
            LEFT JOIN giao_dich_so_khach g ON g.so_khach_id = sk.id
GROUP BY sk.id, sk.folio_number, sk.dat_phong_id, sk.status;

-- Số phòng còn trống theo hạng và theo ngày (UC06).
CREATE OR REPLACE VIEW v_phong_trong AS
SELECT  t.hang_phong_id,
        h.code            AS room_type_code,
        h.name            AS room_type_name,
        t.stay_date,
        t.allotment,
        t.sold,
        (t.allotment - t.sold) AS available,
        COALESCE(g.price, h.base_price) AS price
FROM    ton_kho_phong t
            JOIN    hang_phong h ON h.id = t.hang_phong_id
            LEFT JOIN gia_phong_theo_ngay g
                      ON g.hang_phong_id = t.hang_phong_id AND g.rate_date = t.stay_date
WHERE   h.is_active = 1;

-- Doanh thu theo nguồn (UC23) — phân loại theo nhóm USALI.
CREATE OR REPLACE VIEW v_doanh_thu_theo_nguon AS
SELECT  g.business_date,
        CASE g.transaction_type
            WHEN 'ROOM' THEN 'Rooms'
            WHEN 'FNB'  THEN 'Food & Beverage'
            WHEN 'TOUR' THEN 'Minor Operated Departments'
            ELSE 'Other'
            END                       AS revenue_center,
        SUM(g.signed_amount)      AS revenue
FROM    giao_dich_so_khach g
WHERE   g.transaction_type IN ('ROOM','FNB','TOUR')
GROUP BY g.business_date, revenue_center;

-- Manifest tour cho hướng dẫn viên (UC17).
CREATE OR REPLACE VIEW v_manifest_tour AS
SELECT  l.id              AS lich_khoi_hanh_id,
        t.name            AS tour_name,
        l.departure_date,
        l.departure_time,
        l.guide_id,
        d.booking_code,
        d.contact_name,
        d.contact_phone,
        d.num_participants,
        d.status
FROM    lich_khoi_hanh_tour l
            JOIN    tour t     ON t.id = l.tour_id
            JOIN    dat_tour d ON d.lich_khoi_hanh_id = l.id
WHERE   d.status IN ('CONFIRMED','COMPLETED');


-- =====================================================================
-- STORED PROCEDURE — nghiệp vụ có ràng buộc đồng thời
-- =====================================================================

DELIMITER $$

-- ---------------------------------------------------------------------
-- Khởi tạo tồn kho phòng cho một khoảng ngày. allotment mặc định =
-- số phòng vật lý đang IN_SERVICE của hạng đó.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_khoi_tao_ton_kho(
    IN p_from DATE,
    IN p_to   DATE
)
BEGIN
    INSERT INTO ton_kho_phong (hang_phong_id, stay_date, allotment, sold)
    SELECT h.id, d.dt, COUNT(p.id), 0
    FROM   hang_phong h
               JOIN   phong p ON p.hang_phong_id = h.id AND p.service_status = 'IN_SERVICE'
               JOIN (
        WITH RECURSIVE seq AS (
            SELECT p_from AS dt
            UNION ALL
            SELECT dt + INTERVAL 1 DAY FROM seq WHERE dt < p_to
        )
        SELECT dt FROM seq
    ) d
    WHERE  h.is_active = 1
    GROUP BY h.id, d.dt
    ON DUPLICATE KEY UPDATE allotment = VALUES(allotment);
END$$

-- ---------------------------------------------------------------------
-- Giữ chỗ phòng — chống double-booking bằng một UPDATE nguyên tử.
-- Nếu số dòng cập nhật khác số đêm cần đặt thì có ngày hết phòng.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_giu_cho_phong(
    IN p_hang_phong_id CHAR(36),
    IN p_check_in      DATE,
    IN p_check_out     DATE,
    IN p_rooms         SMALLINT
)
BEGIN
    DECLARE v_nights INT;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
        BEGIN
            ROLLBACK;
            RESIGNAL;
        END;

    SET v_nights = DATEDIFF(p_check_out, p_check_in);

    START TRANSACTION;

    UPDATE ton_kho_phong
    SET    sold = sold + p_rooms
    WHERE  hang_phong_id = p_hang_phong_id
      AND  stay_date >= p_check_in
      AND  stay_date <  p_check_out
      AND  sold + p_rooms <= allotment;

    IF ROW_COUNT() <> v_nights THEN
        ROLLBACK;
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Het phong cho mot hoac nhieu dem trong khoang da chon.';
    ELSE
        COMMIT;
    END IF;
END$$

-- ---------------------------------------------------------------------
-- Giữ chỗ tour — cùng nguyên lý, nhưng trên capacity chỗ ngồi.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_giu_cho_tour(
    IN p_lich_khoi_hanh_id CHAR(36),
    IN p_seats             SMALLINT
)
BEGIN
    UPDATE lich_khoi_hanh_tour
    SET    booked_seats = booked_seats + p_seats,
           status = IF(booked_seats + p_seats >= capacity, 'FULL', status)
    WHERE  id = p_lich_khoi_hanh_id
      AND  status IN ('SCHEDULED','FULL')
      AND  booked_seats + p_seats <= capacity;

    IF ROW_COUNT() = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Khong du cho trong cho lich khoi hanh nay.';
    END IF;
END$$

-- ---------------------------------------------------------------------
-- Đẩy đơn ăn vào folio (Charge-to-Room). Gọi khi đơn chuyển SERVED.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_post_don_mon_vao_folio(
    IN p_don_mon_id  CHAR(36),
    IN p_business_date DATE,
    IN p_posted_by   CHAR(36)
)
BEGIN
    DECLARE v_so_khach_id CHAR(36);
    DECLARE v_amount      DECIMAL(15,2);
    DECLARE v_code        VARCHAR(20);

    SELECT sk.id, dm.total_amount, dm.order_code
    INTO v_so_khach_id, v_amount, v_code
    FROM   don_mon dm
               JOIN   so_khach sk ON sk.dat_phong_id = dm.dat_phong_id
    WHERE  dm.id = p_don_mon_id
      AND  dm.charge_to_room = 1
      AND  sk.status = 'OPEN';

    IF v_so_khach_id IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Khong tim thay folio dang mo cho don mon nay.';
    END IF;

    INSERT INTO giao_dich_so_khach
    (so_khach_id, transaction_type, direction, amount, description,
     source_ref_type, source_ref_id, business_date, posted_by)
    VALUES
        (v_so_khach_id, 'FNB', 'DEBIT', v_amount,
         CONCAT('Dich vu an uong - don ', v_code),
         'FOOD_ORDER', p_don_mon_id, p_business_date, p_posted_by);
END$$

-- ---------------------------------------------------------------------
-- NIGHT AUDIT — post tiền phòng từng đêm cho mọi khách đang lưu trú,
-- chốt công suất và doanh thu, đóng ngày làm việc.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_night_audit(
    IN p_business_date DATE,
    IN p_user_id       CHAR(36)
)
BEGIN
    DECLARE v_status VARCHAR(10);

    SELECT status INTO v_status
    FROM   ngay_lam_viec WHERE business_date = p_business_date;

    IF v_status = 'CLOSED' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Ngay lam viec da duoc dong truoc do.';
    END IF;

    INSERT IGNORE INTO ngay_lam_viec (business_date) VALUES (p_business_date);

    -- 1. Post tiền phòng cho từng phòng đang có khách
    INSERT INTO giao_dich_so_khach
    (so_khach_id, transaction_type, direction, amount, description,
     source_ref_type, source_ref_id, business_date, posted_by)
    SELECT sk.id, 'ROOM', 'DEBIT', ct.rate_per_night,
           CONCAT('Tien phong dem ', DATE_FORMAT(p_business_date, '%d/%m/%Y'),
                  ' - phong ', COALESCE(p.room_number, '')),
           'ROOM_NIGHT', ct.id, p_business_date, p_user_id
    FROM   chi_tiet_dat_phong ct
               JOIN   dat_phong dp ON dp.id = ct.dat_phong_id
               JOIN   so_khach  sk ON sk.dat_phong_id = dp.id AND sk.status = 'OPEN'
               LEFT JOIN phong  p  ON p.id = ct.phong_id
    WHERE  ct.actual_check_in IS NOT NULL
      AND  ct.actual_check_out IS NULL
      AND  NOT EXISTS (
        SELECT 1 FROM giao_dich_so_khach g
        WHERE g.source_ref_type = 'ROOM_NIGHT'
          AND g.source_ref_id   = ct.id
          AND g.business_date   = p_business_date
    );

    -- 2. Chốt số liệu ngày
    UPDATE ngay_lam_viec n
    SET n.rooms_available = (SELECT COUNT(*) FROM phong WHERE service_status = 'IN_SERVICE'),
        n.rooms_sold      = (SELECT COUNT(*) FROM chi_tiet_dat_phong ct
                             WHERE ct.actual_check_in IS NOT NULL
                               AND ct.actual_check_out IS NULL),
        n.room_revenue    = (SELECT COALESCE(SUM(signed_amount),0) FROM giao_dich_so_khach
                             WHERE business_date = p_business_date AND transaction_type = 'ROOM'),
        n.fnb_revenue     = (SELECT COALESCE(SUM(signed_amount),0) FROM giao_dich_so_khach
                             WHERE business_date = p_business_date AND transaction_type = 'FNB'),
        n.tour_revenue    = (SELECT COALESCE(SUM(signed_amount),0) FROM giao_dich_so_khach
                             WHERE business_date = p_business_date AND transaction_type = 'TOUR'),
        n.status          = 'CLOSED',
        n.closed_at       = NOW(),
        n.closed_by       = p_user_id
    WHERE n.business_date = p_business_date;

    UPDATE ngay_lam_viec
    SET occupancy_rate = IF(rooms_available = 0, 0,
                            ROUND(rooms_sold * 100.0 / rooms_available, 2))
    WHERE business_date = p_business_date;

    -- 3. Mở ngày làm việc kế tiếp
    INSERT IGNORE INTO ngay_lam_viec (business_date)
    VALUES (p_business_date + INTERVAL 1 DAY);
END$$

-- ---------------------------------------------------------------------
-- Ẩn danh hóa khách (UC05) — công cụ DBA, cùng quy tắc với
-- DataAnonymizationService (Java, luồng chính). BR-LEGAL-04:
--   Tên -> Anon_<8 ký tự hex cuối id>, Email -> anon_<8 ký tự hex cuối id>@anonymized.local,
--   SĐT -> NULL. Giữ nguyên bản ghi tài chính (hóa đơn, thanh toán) — BR05-2.
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_an_danh_hoa_khach(
    IN p_nguoi_dung_id CHAR(36)
)
BEGIN
    DECLARE v_open_balance DECIMAL(15,2);

    SELECT COALESCE(SUM(v.balance), 0) INTO v_open_balance
    FROM   v_so_du_folio v
               JOIN   dat_phong dp ON dp.id = v.dat_phong_id
    WHERE  dp.nguoi_dung_id = p_nguoi_dung_id AND v.status = 'OPEN';

    IF v_open_balance <> 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Khong the an danh hoa khi con folio chua tat toan.';
    END IF;

    DELETE FROM ho_so_khach WHERE nguoi_dung_id = p_nguoi_dung_id;   -- file ảnh .enc do ứng dụng xóa

    -- Nhật ký Email/SMS: che người nhận theo email / SĐT của tài khoản và liên hệ ghi trên đơn (chạy TRƯỚC khi xóa liên hệ)
    UPDATE nhat_ky_thong_bao n
    SET n.recipient = '[đã xóa]'
    WHERE n.recipient IN (
        SELECT email FROM nguoi_dung WHERE id = p_nguoi_dung_id
        UNION SELECT phone FROM nguoi_dung WHERE id = p_nguoi_dung_id AND phone IS NOT NULL
        UNION SELECT contact_email FROM dat_phong WHERE nguoi_dung_id = p_nguoi_dung_id AND contact_email IS NOT NULL
        UNION SELECT contact_phone FROM dat_phong WHERE nguoi_dung_id = p_nguoi_dung_id AND contact_phone IS NOT NULL
        UNION SELECT contact_email FROM dat_tour  WHERE nguoi_dung_id = p_nguoi_dung_id AND contact_email IS NOT NULL
        UNION SELECT contact_phone FROM dat_tour  WHERE nguoi_dung_id = p_nguoi_dung_id AND contact_phone IS NOT NULL
        UNION SELECT contact_email FROM dat_ban   WHERE nguoi_dung_id = p_nguoi_dung_id AND contact_email IS NOT NULL
        UNION SELECT contact_phone FROM dat_ban   WHERE nguoi_dung_id = p_nguoi_dung_id AND contact_phone IS NOT NULL)
       OR JSON_UNQUOTE(JSON_EXTRACT(n.payload, '$.bookingCode')) IN (
        SELECT booking_code FROM dat_phong WHERE nguoi_dung_id = p_nguoi_dung_id
        UNION SELECT booking_code FROM dat_tour WHERE nguoi_dung_id = p_nguoi_dung_id);

    UPDATE dong_y_du_lieu
    SET granted = 0, revoked_at = NOW()
    WHERE nguoi_dung_id = p_nguoi_dung_id AND revoked_at IS NULL;

    UPDATE refresh_token
    SET revoked_at = NOW()
    WHERE nguoi_dung_id = p_nguoi_dung_id AND revoked_at IS NULL;

    UPDATE dat_phong
    SET contact_name        = CONCAT('Anon_', RIGHT(REPLACE(p_nguoi_dung_id, '-', ''), 8)),
        contact_email       = NULL,
        contact_phone       = NULL,
        id_number_raw       = NULL,
        id_number_encrypted = NULL,
        id_number_hash      = NULL,
        special_request     = NULL                       -- m7: ghi chú tự do có thể chứa PII
    WHERE nguoi_dung_id = p_nguoi_dung_id;

    -- Đơn PENDING không còn liên lạc được khách -> hủy (giữ số tiền)
    UPDATE dat_phong SET status = 'CANCELLED', cancelled_at = NOW()
    WHERE nguoi_dung_id = p_nguoi_dung_id AND status = 'PENDING';

    -- UC05 bước 7: JSON cổng thanh toán có thể chứa thông tin thẻ -> xóa; GIỮ số tiền / mã giao dịch
    UPDATE thanh_toan t
    SET t.gateway_response = NULL
    WHERE t.gateway_response IS NOT NULL
      AND (t.dat_phong_id IN (SELECT id FROM dat_phong WHERE nguoi_dung_id = p_nguoi_dung_id)
        OR t.don_mon_id   IN (SELECT id FROM don_mon   WHERE nguoi_dung_id = p_nguoi_dung_id)
        OR t.dat_tour_id  IN (SELECT id FROM dat_tour  WHERE nguoi_dung_id = p_nguoi_dung_id));

    -- W2-M1: đặt tour / đặt bàn / đơn món
    UPDATE dat_tour
    SET contact_name  = CONCAT('Anon_', RIGHT(REPLACE(p_nguoi_dung_id, '-', ''), 8)),
        contact_phone = NULL
    WHERE nguoi_dung_id = p_nguoi_dung_id;

    UPDATE dat_ban
    SET contact_name  = CONCAT('Anon_', RIGHT(REPLACE(p_nguoi_dung_id, '-', ''), 8)),
        contact_phone = NULL,
        contact_email = NULL,
        note          = NULL
    WHERE nguoi_dung_id = p_nguoi_dung_id;

    -- Đánh giá: xóa nội dung khách tự viết, GIỮ số sao (điểm trung bình tour)
    UPDATE danh_gia SET comment = NULL
    WHERE nguoi_dung_id = p_nguoi_dung_id AND comment IS NOT NULL;

    UPDATE don_mon d
    SET d.note = NULL
    WHERE d.nguoi_dung_id = p_nguoi_dung_id
       OR d.dat_phong_id IN (SELECT id FROM dat_phong WHERE nguoi_dung_id = p_nguoi_dung_id);

    -- W2-M2: khai báo lưu trú đã gửi công an của booking đã trả phòng -> xóa;
    -- chưa gửi (exported_at NULL) -> giữ theo nghĩa vụ Luật Cư trú.
    DELETE k FROM khai_bao_luu_tru k
        JOIN chi_tiet_dat_phong ct ON ct.id = k.chi_tiet_dat_phong_id
        JOIN dat_phong dp ON dp.id = ct.dat_phong_id
    WHERE dp.nguoi_dung_id = p_nguoi_dung_id
      AND dp.status = 'CHECKED_OUT'
      AND k.exported_at IS NOT NULL;

    UPDATE nguoi_dung
    SET email              = CONCAT('anon_', RIGHT(REPLACE(id, '-', ''), 8), '@anonymized.local'),
        password_hash      = '!',
        full_name          = CONCAT('Anon_', RIGHT(REPLACE(id, '-', ''), 8)),
        phone              = NULL,
        verification_token = NULL,
        temp_password_hash = NULL,
        temp_password_expires_at = NULL,
        status             = 'ANONYMIZED',
        anonymized_at      = NOW(),
        deleted_at         = NOW()
    WHERE id = p_nguoi_dung_id;
END$$

DELIMITER ;


-- =====================================================================
-- DỮ LIỆU NỀN
-- =====================================================================

INSERT INTO vai_tro (code, name, description) VALUES
('GUEST', 'Khách hàng', 'Vai trò dành cho khách sử dụng dịch vụ nghỉ dưỡng. Người dùng có thể quản lý hồ sơ cá nhân, tìm kiếm hạng phòng, tạo và theo dõi đơn đặt phòng, thanh toán trực tuyến qua SePay, đặt bàn nhà hàng, đăng ký tour, xem hóa đơn và gửi đánh giá sau khi hoàn thành trải nghiệm. Quyền này không được truy cập khu vực vận hành nội bộ, dữ liệu của khách khác, báo cáo doanh thu hoặc chức năng quản trị hệ thống.'),
('RECEPTIONIST', 'Lễ tân', 'Vai trò vận hành quầy lễ tân, chịu trách nhiệm tiếp nhận và xác nhận đơn đặt phòng, tạo booking cho khách vãng lai, phân phòng thực tế, thực hiện check-in và check-out, cập nhật tình trạng lưu trú, ghi nhận thông tin khách đi cùng và hỗ trợ lập hóa đơn hợp nhất. Nhân viên lễ tân chỉ được xem dữ liệu cần thiết cho nghiệp vụ, không được sửa cấu hình hạng phòng, phân quyền tài khoản hoặc xem đầy đủ giấy tờ tùy thân ngoài phạm vi cho phép.'),
('FNB_STAFF', 'Nhân viên nhà hàng', 'Vai trò dành cho bộ phận ẩm thực và nhà hàng. Nhân viên có thể tiếp nhận đặt bàn, sắp xếp bàn, tạo phiếu gọi món, theo dõi hàng đợi bếp, chuyển trạng thái món từ chờ xử lý sang đang chế biến và đã phục vụ, đồng thời ghi nhận thanh toán trực tiếp hoặc chuyển chi phí vào phòng khách. Vai trò này không được thao tác booking khách sạn, cấu hình phòng, quản lý tài khoản hay truy cập các báo cáo tài chính ngoài phạm vi F&B.'),
('TOUR_GUIDE', 'Hướng dẫn viên', 'Vai trò dành cho hướng dẫn viên phụ trách các lịch khởi hành đã được phân công. Người dùng có thể xem thông tin tour, thời gian và điểm tập trung, danh sách khách tham gia, số điện thoại liên hệ cần thiết, cảnh báo an toàn và trạng thái chuyến đi. Hướng dẫn viên cập nhật tiến độ khởi hành theo quy trình vận hành nhưng không được thay đổi giá bán, tồn chỗ, dữ liệu phòng, hóa đơn hoặc thông tin quản trị của khách sạn.'),
('MANAGER', 'Quản lý', 'Vai trò quản lý vận hành có quyền theo dõi tổng quan công suất phòng, doanh thu theo bộ phận, tình trạng phòng, hoạt động nhà hàng, tour và các ngày kinh doanh. Quản lý được cấu hình hạng phòng, phòng vật lý, giá bán, kiểm tra giao dịch, duyệt các tình huống nghiệp vụ và xem dữ liệu phục vụ báo cáo. Quyền này vẫn tách biệt với quản trị hệ thống cấp cao; việc thay đổi tài khoản, phân quyền đặc biệt và một số thao tác dữ liệu nền nhạy cảm thuộc trách nhiệm của ADMIN.'),
('ADMIN', 'Quản trị hệ thống', 'Vai trò có phạm vi cao nhất để quản trị tài khoản, gán nhiều vai trò, khóa hoặc kích hoạt người dùng, duy trì dữ liệu nền và xử lý các yêu cầu bảo vệ dữ liệu cá nhân. Quản trị viên có thể truy cập các màn hình vận hành cần thiết để hỗ trợ kiểm tra sự cố, nhưng mọi thao tác phải tuân thủ nguyên tắc tối thiểu hóa dữ liệu và được ghi nhận rõ ràng. Tài khoản ADMIN chỉ dùng cho quản trị, không nên dùng thay tài khoản nghiệp vụ trong hoạt động hằng ngày.');

INSERT INTO nhom_mon_an (name, sort_order) VALUES
('Khai vị', 1), ('Món chính', 2), ('Tráng miệng', 3), ('Đồ uống', 4);

-- Ví dụ khởi tạo tồn kho 90 ngày kể từ hôm nay:
-- CALL sp_khoi_tao_ton_kho(CURDATE(), CURDATE() + INTERVAL 90 DAY);

-- =====================================================================
-- GOLDEN DEMO DATASET
-- Tài khoản demo dùng chung mật khẩu: 123456 — CHỈ DÙNG CHO DEV/DEMO, production phải xóa bộ dữ liệu này.
-- (Mật khẩu demo không đạt chính sách mới BR-BIZ-01 nhưng vẫn đăng nhập được; hash cost 10 tự nâng lên 12 khi đăng nhập.)
-- Ngày nghiệp vụ được neo theo CURDATE() để bộ dữ liệu luôn dùng được.
-- =====================================================================

SET @demo_password = '$2a$10$IBoN5eXEZpoTW9eDDcXLo.6OXLGlwpXG6CtfYKitSl8JI8I7hDNvi';

INSERT INTO nguoi_dung (id, email, password_hash, full_name, phone, status, email_verified_at) VALUES
('10000000-0000-0000-0000-000000000001', 'admin@phucnguyenresort.vn',      @demo_password, 'Nguyễn Minh Quản', '0901000001', 'ACTIVE', NOW()),
('10000000-0000-0000-0000-000000000002', 'manager@phucnguyenresort.vn',    @demo_password, 'Trần Hoài An',     '0901000002', 'ACTIVE', NOW()),
('10000000-0000-0000-0000-000000000003', 'reception@phucnguyenresort.vn',  @demo_password, 'Lê Thu Hà',        '0901000003', 'ACTIVE', NOW()),
('10000000-0000-0000-0000-000000000004', 'restaurant@phucnguyenresort.vn', @demo_password, 'Phạm Quốc Bảo',    '0901000004', 'ACTIVE', NOW()),
('10000000-0000-0000-0000-000000000005', 'tourguide@phucnguyenresort.vn',  @demo_password, 'Võ Minh Khôi',      '0901000005', 'ACTIVE', NOW()),
('10000000-0000-0000-0000-000000000006', 'giahan@phucnguyen.vn',@demo_password, 'Nguyễn Gia Hân',    '0912000001', 'ACTIVE', NOW()),
('10000000-0000-0000-0000-000000000007', 'david@phucnguyen.vn', @demo_password, 'David Wilson',      '0912000002', 'ACTIVE', NOW()),
('10000000-0000-0000-0000-000000000008', 'operations@phucnguyenresort.vn', @demo_password, 'Đặng Anh Tuấn',     '0901000008', 'ACTIVE', NOW()),
-- BR-BIZ-06: luôn duy trì >= 2 ADMIN ACTIVE -> thêm ADMIN thứ hai cho bộ dữ liệu demo
('10000000-0000-0000-0000-000000000009', 'admin2@phucnguyenresort.vn',     @demo_password, 'Hoàng Gia Bảo',     '0901000009', 'ACTIVE', NOW());

INSERT INTO nguoi_dung_vai_tro (nguoi_dung_id, vai_tro_id)
SELECT '10000000-0000-0000-0000-000000000001', id FROM vai_tro WHERE code = 'ADMIN'
UNION ALL SELECT '10000000-0000-0000-0000-000000000002', id FROM vai_tro WHERE code = 'MANAGER'
UNION ALL SELECT '10000000-0000-0000-0000-000000000003', id FROM vai_tro WHERE code = 'RECEPTIONIST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000004', id FROM vai_tro WHERE code = 'FNB_STAFF'
UNION ALL SELECT '10000000-0000-0000-0000-000000000005', id FROM vai_tro WHERE code = 'TOUR_GUIDE'
UNION ALL SELECT '10000000-0000-0000-0000-000000000006', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000007', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000008', id FROM vai_tro WHERE code = 'RECEPTIONIST'
-- BR-BIZ-05: mỗi tài khoản đúng 1 vai trò (UNIQUE uq_ndvt_one_role) — operations@ chỉ giữ RECEPTIONIST
UNION ALL SELECT '10000000-0000-0000-0000-000000000009', id FROM vai_tro WHERE code = 'ADMIN';

-- ---------------------------------------------------------------------
-- Khách hàng để TEST "Xóa tài khoản" (UC05) — 04_Implement/09_Data_Erasure_Test_Plan.md
--   ...11 xoa.ok        : có yêu cầu RECEIVED, mọi đơn đã kết thúc -> Admin duyệt -> ẩn danh thành công
--   ...12 xoa.chan.phong: còn đơn phòng CONFIRMED sắp tới          -> gửi yêu cầu bị chặn (409)
--   ...13 xoa.chan.tour : còn đơn tour CONFIRMED sắp khởi hành     -> gửi yêu cầu bị chặn (409)
--   ...14 xoa.tuchoi    : đã có 1 yêu cầu REJECTED                  -> được gửi lại yêu cầu mới
--   ...15 (đã ẩn danh)  : kết quả sau khi xóa, xem ở bộ lọc "Đã ẩn danh"
-- Mật khẩu 123456 (@demo_password). Email ẩn danh = 'anon_' + 8 ký tự hex cuối id + '@anonymized.local' như DataAnonymizationService.
-- ---------------------------------------------------------------------
INSERT INTO nguoi_dung (id, email, password_hash, full_name, phone, status, email_verified_at, anonymized_at, deleted_at, created_at) VALUES
('10000000-0000-0000-0000-000000000011', 'xoa.ok@demo.phucnguyen.vn',         @demo_password, 'Trương Thanh Bình', '0912000011', 'ACTIVE', NOW() - INTERVAL 40 DAY, NULL, NULL, NOW() - INTERVAL 40 DAY),
('10000000-0000-0000-0000-000000000012', 'xoa.chan.phong@demo.phucnguyen.vn', @demo_password, 'Lý Hải Yến',        '0912000012', 'ACTIVE', NOW() - INTERVAL 30 DAY, NULL, NULL, NOW() - INTERVAL 30 DAY),
('10000000-0000-0000-0000-000000000013', 'xoa.chan.tour@demo.phucnguyen.vn',  @demo_password, 'Mai Quốc Việt',     '0912000013', 'ACTIVE', NOW() - INTERVAL 25 DAY, NULL, NULL, NOW() - INTERVAL 25 DAY),
('10000000-0000-0000-0000-000000000014', 'xoa.tuchoi@demo.phucnguyen.vn',     @demo_password, 'Đinh Thu Trang',    '0912000014', 'ACTIVE', NOW() - INTERVAL 20 DAY, NULL, NULL, NOW() - INTERVAL 20 DAY),
('10000000-0000-0000-0000-000000000015', 'anon_00000015@anonymized.local',
                                                                              @demo_password, 'Anon_00000015', NULL,        'ANONYMIZED', NOW() - INTERVAL 60 DAY, NOW() - INTERVAL 10 DAY, NOW() - INTERVAL 10 DAY, NOW() - INTERVAL 60 DAY);

INSERT INTO nguoi_dung_vai_tro (nguoi_dung_id, vai_tro_id)
SELECT '10000000-0000-0000-0000-000000000011', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000012', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000013', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000014', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000015', id FROM vai_tro WHERE code = 'GUEST';

-- Tiện nghi lưu theo mã (code) — label/icon map ở FE: frontend/src/constants/amenity.constant.ts
-- Chỉ dùng mã có trong AMENITY_GROUPS; mã lạ sẽ hiện nguyên văn với icon mặc định.
-- @amen_base: tiện nghi chung mọi hạng (nhóm Trong phòng / Phòng tắm / Dịch vụ).
SET @amen_base = JSON_ARRAY(
    'air_conditioning', 'free_wifi', 'flat_tv', 'cable_tv', 'telephone', 'safe_box', 'minibar', 'fridge',
    'kettle', 'free_water', 'slippers', 'bathrobe', 'wardrobe', 'blackout_curtains', 'soundproof_window',
    'private_bathroom', 'shower', 'hair_dryer', 'vanity_mirror', 'towels', 'free_toiletries', 'razor', 'bath_slippers',
    'daily_housekeeping', 'reception_24h', 'laundry', 'dry_cleaning', 'luggage_storage', 'wake_up_call');

INSERT INTO hang_phong (id, code, name, description, base_price, vat_rate, max_adults, max_children, bed_type, area_sqm, amenities) VALUES
('20000000-0000-0000-0000-000000000001', 'DGV', 'Deluxe Garden View',
 'Deluxe Garden View là lựa chọn nhẹ nhàng cho những ai muốn thức dậy giữa màu xanh của khu vườn nhiệt đới. Căn phòng rộng 38 m², thiết kế theo phong cách Đông Dương hiện đại với sàn gỗ ấm, trần cao và tông màu kem dịu mắt; cửa kính lớn mở ra ban công riêng nhìn thẳng xuống vườn hoa sứ và hàng dừa của resort.\n\nKhách có thể chọn 1 giường King 1m8 hoặc 2 giường Twin 1m2, phù hợp cho cặp đôi, bạn bè hoặc khách công tác. Góc làm việc có bàn gỗ, đèn đọc sách và ổ cắm đa năng; rèm cản sáng cùng cửa sổ cách âm giúp giấc ngủ trọn vẹn. Phòng tắm riêng ốp đá có bồn tắm và vòi sen tách biệt, trang bị áo choàng, dép và bộ amenities thảo mộc.\n\nPhòng có thể bố trí thông nhau với phòng bên cạnh cho gia đình đi cùng. Hạng phòng phù hợp tối đa 2 người lớn và 1 trẻ em.',
 5000000, 8.00, 2, 1, '1 King hoặc 2 Twin', 38,
 JSON_MERGE_PRESERVE(@amen_base, JSON_ARRAY('work_desk', 'balcony', 'bathtub', 'garden_view', 'connecting_room'))),
('20000000-0000-0000-0000-000000000002', 'DOV', 'Deluxe Ocean View',
 'Deluxe Ocean View mang biển Đà Nẵng vào tận phòng nghỉ: mỗi sáng, ánh bình minh trên mặt biển Mỹ Khê là thứ đầu tiên khách nhìn thấy qua khung cửa kính kịch trần. Phòng rộng 42 m² nằm ở các tầng cao, nội thất tông xanh – trắng gợi cảm giác thoáng đãng, ban công riêng đặt sẵn đôi ghế thư giãn để ngắm biển hoặc thưởng thức cà phê buổi chiều.\n\nPhòng có 1 giường King 1m8 hoặc 2 giường Twin 1m2, bàn làm việc, Smart TV màn hình phẳng và máy pha cà phê viên nén miễn phí. Phòng tắm có bồn tắm đặt cạnh cửa sổ, vòi sen tách biệt và bộ đồ dùng cao cấp.\n\nĐây là hạng phòng được các cặp đôi và khách lần đầu đến Đà Nẵng yêu thích nhất. Phù hợp tối đa 2 người lớn và 1 trẻ em.',
 6500000, 8.00, 2, 1, '1 King hoặc 2 Twin', 42,
 JSON_MERGE_PRESERVE(@amen_base, JSON_ARRAY('work_desk', 'balcony', 'bathtub', 'ocean_view', 'coffee_machine'))),
('20000000-0000-0000-0000-000000000003', 'SGV', 'Suite Garden View',
 'Suite Garden View rộng 86 m², chia thành hai không gian riêng biệt: phòng khách và phòng ngủ ngăn bằng cửa trượt gỗ. Phòng khách có sofa lớn, bàn tiếp khách và bàn làm việc rộng, thuận tiện cho khách công tác cần họp trực tuyến hoặc gia đình muốn có góc sinh hoạt chung. Phòng ngủ đặt 1 giường King cỡ lớn, nhìn ra ban công dài hướng về khu vườn nhiệt đới và hồ bơi chính.\n\nPhòng tắm rộng có bồn tắm ngâm, vòi sen mưa, bàn trang điểm đôi và gương trang điểm có đèn. Suite trang bị máy pha cà phê, minibar và bộ tiện ích trẻ em (theo yêu cầu). Khách lưu trú được sử dụng miễn phí phòng gym và phòng xông hơi của resort.\n\nHạng phòng lý tưởng cho kỳ trăng mật hoặc kỳ nghỉ dài ngày, phù hợp tối đa 2 người lớn và 1 trẻ em.',
 8000000, 8.00, 2, 1, '1 King', 86,
 JSON_MERGE_PRESERVE(@amen_base, JSON_ARRAY('work_desk', 'balcony', 'bathtub', 'garden_view', 'living_room', 'coffee_machine', 'kids_kit', 'gym', 'sauna'))),
('20000000-0000-0000-0000-000000000005', 'VGV', 'Pool Villa Garden View',
 'Pool Villa Garden View là biệt thự 2 tầng rộng 340 m² nằm biệt lập giữa vườn cây xanh, có cổng và lối đi riêng. Tầng trệt gồm phòng khách lớn, phòng ăn 8 chỗ, bếp riêng đầy đủ dụng cụ và sân hiên mở ra hồ bơi riêng dài 10 m, bao quanh là ghế tắm nắng và chòi nghỉ.\n\nTầng trên có 3 phòng ngủ: 1 phòng Master với phòng tắm có bồn ngâm và 2 phòng giường King, phòng nào cũng có phòng tắm riêng và ban công nhìn xuống hồ bơi. Villa có bộ tiện ích trẻ em, máy pha cà phê và minibar. Khách được đưa đón sân bay miễn phí, sử dụng phòng gym và phòng xông hơi của resort.\n\nVilla phù hợp cho đại gia đình hoặc nhóm bạn tối đa 6 người lớn và 3 trẻ em muốn có không gian riêng tư tuyệt đối.',
 18000000, 8.00, 6, 3, '1 Master + 2 King', 340,
 JSON_MERGE_PRESERVE(@amen_base, JSON_ARRAY('balcony', 'bathtub', 'garden_view', 'private_pool', 'living_room', 'kitchenette', 'coffee_machine', 'kids_kit', 'gym', 'sauna', 'airport_shuttle'))),
('20000000-0000-0000-0000-000000000010', 'VBF', 'Pool Villa Beachfront',
 'Pool Villa Beachfront là hạng nghỉ dưỡng cao nhất của Phúc Nguyên Resort: biệt thự 2 tầng rộng 340 m² nằm sát bãi biển, chỉ vài bước chân từ sân vườn là chạm cát. Hồ bơi tràn bờ riêng hướng thẳng ra biển, nơi khách có thể ngâm mình ngắm bình minh hoặc tổ chức tiệc nướng BBQ buổi tối trên sân cỏ.\n\nTầng trệt có phòng khách với cửa kính trượt toàn phần, phòng ăn độc lập và bếp riêng. Tầng trên gồm 1 phòng Master hướng biển có bồn tắm ngâm cạnh cửa sổ, cùng 2 phòng ngủ giường King, mỗi phòng đều có phòng tắm và ban công riêng. Villa có bộ tiện ích trẻ em, máy pha cà phê, minibar; khách được đưa đón sân bay, sử dụng phòng gym và phòng xông hơi.\n\nPhù hợp cho gia đình hoặc nhóm tối đa 6 người lớn và 3 trẻ em muốn kỳ nghỉ sát biển trọn vẹn và riêng tư.',
 24000000, 8.00, 6, 3, '1 Master + 2 King', 340,
 JSON_MERGE_PRESERVE(@amen_base, JSON_ARRAY('balcony', 'bathtub', 'beachfront', 'ocean_view', 'private_pool', 'living_room', 'kitchenette', 'coffee_machine', 'kids_kit', 'gym', 'sauna', 'airport_shuttle')));

INSERT INTO anh_hang_phong (hang_phong_id, image_url, caption, sort_order) VALUES
('20000000-0000-0000-0000-000000000001', 'https://images.unsplash.com/photo-1611892440504-42a792e24d32?auto=format&fit=crop&w=1400&q=80', 'Deluxe Garden View – phòng ngủ', 1),
('20000000-0000-0000-0000-000000000001', 'https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=1400&q=80', 'Deluxe Garden View – khu vực thư giãn', 2),
('20000000-0000-0000-0000-000000000002', 'https://images.unsplash.com/photo-1578683010236-d716f9a3f461?auto=format&fit=crop&w=1400&q=80', 'Deluxe Ocean View – hướng biển', 1),
('20000000-0000-0000-0000-000000000003', 'https://images.unsplash.com/photo-1566665797739-1674de7a421a?auto=format&fit=crop&w=1400&q=80', 'Suite Garden View – không gian gia đình', 1),
('20000000-0000-0000-0000-000000000005', 'https://images.unsplash.com/photo-1600607687939-ce8a6c25118c?auto=format&fit=crop&w=1400&q=80', 'Pool Villa Garden View – hồ bơi riêng', 1),
('20000000-0000-0000-0000-000000000010', 'https://images.unsplash.com/photo-1600607687939-ce8a6c25118c?auto=format&fit=crop&w=1400&q=80', 'Pool Villa Beachfront – sát biển', 1);

INSERT INTO phong (id, hang_phong_id, room_number, floor_no, bed_type, occupancy_status, housekeeping_status, service_status, note) VALUES
-- 1. Deluxe Garden View (DGV) - 20 phòng: 10 Twin (DGV-T1..10) & 10 King (DGV-K1..10)
('21000000-0000-0000-0000-000000000001','20000000-0000-0000-0000-000000000001','DGV-T1',1,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000002','20000000-0000-0000-0000-000000000001','DGV-T2',1,'TWIN','OCCUPIED','CLEAN','IN_SERVICE','Khách đang lưu trú'),
('21000000-0000-0000-0000-000000000003','20000000-0000-0000-0000-000000000001','DGV-T3',1,'TWIN','VACANT','DIRTY','IN_SERVICE','Chờ housekeeping'),
('21000000-0000-0000-0000-000000000004','20000000-0000-0000-0000-000000000001','DGV-T4',1,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000005','20000000-0000-0000-0000-000000000001','DGV-T5',1,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000006','20000000-0000-0000-0000-000000000001','DGV-T6',2,'TWIN','VACANT','CLEAN','OUT_OF_ORDER','Bảo trì điều hòa'),
('21000000-0000-0000-0000-000000000007','20000000-0000-0000-0000-000000000001','DGV-T7',2,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000008','20000000-0000-0000-0000-000000000001','DGV-T8',2,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000009','20000000-0000-0000-0000-000000000001','DGV-T9',2,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000010','20000000-0000-0000-0000-000000000001','DGV-T10',2,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000011','20000000-0000-0000-0000-000000000001','DGV-K1',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000012','20000000-0000-0000-0000-000000000001','DGV-K2',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000013','20000000-0000-0000-0000-000000000001','DGV-K3',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000014','20000000-0000-0000-0000-000000000001','DGV-K4',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000015','20000000-0000-0000-0000-000000000001','DGV-K5',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000016','20000000-0000-0000-0000-000000000001','DGV-K6',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000017','20000000-0000-0000-0000-000000000001','DGV-K7',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000018','20000000-0000-0000-0000-000000000001','DGV-K8',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000019','20000000-0000-0000-0000-000000000001','DGV-K9',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000020','20000000-0000-0000-0000-000000000001','DGV-K10',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
-- 2. Deluxe Ocean View (DOV) - 20 phòng: 10 Twin (DOV-T1..10) & 10 King (DOV-K1..10)
('21000000-0000-0000-0000-000000000021','20000000-0000-0000-0000-000000000002','DOV-T1',3,'TWIN','VACANT','INSPECTED','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000022','20000000-0000-0000-0000-000000000002','DOV-T2',3,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000023','20000000-0000-0000-0000-000000000002','DOV-T3',3,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000024','20000000-0000-0000-0000-000000000002','DOV-T4',3,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000025','20000000-0000-0000-0000-000000000002','DOV-T5',3,'TWIN','OCCUPIED','CLEAN','IN_SERVICE','Khách VIP'),
('21000000-0000-0000-0000-000000000026','20000000-0000-0000-0000-000000000002','DOV-T6',4,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000027','20000000-0000-0000-0000-000000000002','DOV-T7',4,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000028','20000000-0000-0000-0000-000000000002','DOV-T8',4,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000029','20000000-0000-0000-0000-000000000002','DOV-T9',4,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000030','20000000-0000-0000-0000-000000000002','DOV-T10',4,'TWIN','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000031','20000000-0000-0000-0000-000000000002','DOV-K1',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000032','20000000-0000-0000-0000-000000000002','DOV-K2',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000033','20000000-0000-0000-0000-000000000002','DOV-K3',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000034','20000000-0000-0000-0000-000000000002','DOV-K4',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000035','20000000-0000-0000-0000-000000000002','DOV-K5',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000036','20000000-0000-0000-0000-000000000002','DOV-K6',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000037','20000000-0000-0000-0000-000000000002','DOV-K7',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000038','20000000-0000-0000-0000-000000000002','DOV-K8',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000039','20000000-0000-0000-0000-000000000002','DOV-K9',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000040','20000000-0000-0000-0000-000000000002','DOV-K10',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
-- 3. Suite Garden View (SGV) - 20 phòng King (SGV-K1..20)
('21000000-0000-0000-0000-000000000041','20000000-0000-0000-0000-000000000003','SGV-K1',1,'KING','VACANT','CLEAN','IN_SERVICE','Phòng trăng mật VIP'),
('21000000-0000-0000-0000-000000000042','20000000-0000-0000-0000-000000000003','SGV-K2',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000043','20000000-0000-0000-0000-000000000003','SGV-K3',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000044','20000000-0000-0000-0000-000000000003','SGV-K4',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000045','20000000-0000-0000-0000-000000000003','SGV-K5',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000046','20000000-0000-0000-0000-000000000003','SGV-K6',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000047','20000000-0000-0000-0000-000000000003','SGV-K7',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000048','20000000-0000-0000-0000-000000000003','SGV-K8',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000049','20000000-0000-0000-0000-000000000003','SGV-K9',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000050','20000000-0000-0000-0000-000000000003','SGV-K10',2,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000051','20000000-0000-0000-0000-000000000003','SGV-K11',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000052','20000000-0000-0000-0000-000000000003','SGV-K12',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000053','20000000-0000-0000-0000-000000000003','SGV-K13',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000054','20000000-0000-0000-0000-000000000003','SGV-K14',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000055','20000000-0000-0000-0000-000000000003','SGV-K15',3,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000056','20000000-0000-0000-0000-000000000003','SGV-K16',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000057','20000000-0000-0000-0000-000000000003','SGV-K17',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000058','20000000-0000-0000-0000-000000000003','SGV-K18',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000059','20000000-0000-0000-0000-000000000003','SGV-K19',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000060','20000000-0000-0000-0000-000000000003','SGV-K20',4,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
-- 4. Pool Villa Garden View (VGV) - 20 villa (VGV-1..20)
('21000000-0000-0000-0000-000000000061','20000000-0000-0000-0000-000000000005','VGV-1',1,'KING','VACANT','CLEAN','IN_SERVICE','Villa Hồ bơi Hướng Vườn 1'),
('21000000-0000-0000-0000-000000000062','20000000-0000-0000-0000-000000000005','VGV-2',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000063','20000000-0000-0000-0000-000000000005','VGV-3',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000064','20000000-0000-0000-0000-000000000005','VGV-4',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000065','20000000-0000-0000-0000-000000000005','VGV-5',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000066','20000000-0000-0000-0000-000000000005','VGV-6',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000067','20000000-0000-0000-0000-000000000005','VGV-7',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000068','20000000-0000-0000-0000-000000000005','VGV-8',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000069','20000000-0000-0000-0000-000000000005','VGV-9',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000070','20000000-0000-0000-0000-000000000005','VGV-10',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000071','20000000-0000-0000-0000-000000000005','VGV-11',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000072','20000000-0000-0000-0000-000000000005','VGV-12',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000073','20000000-0000-0000-0000-000000000005','VGV-13',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000074','20000000-0000-0000-0000-000000000005','VGV-14',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000075','20000000-0000-0000-0000-000000000005','VGV-15',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000076','20000000-0000-0000-0000-000000000005','VGV-16',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000077','20000000-0000-0000-0000-000000000005','VGV-17',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000078','20000000-0000-0000-0000-000000000005','VGV-18',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000079','20000000-0000-0000-0000-000000000005','VGV-19',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000080','20000000-0000-0000-0000-000000000005','VGV-20',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
-- 5. Pool Villa Beachfront (VBF) - 20 villa (VBF-1..20)
('21000000-0000-0000-0000-000000000081','20000000-0000-0000-0000-000000000010','VBF-1',1,'KING','VACANT','CLEAN','IN_SERVICE','Villa Hồ bơi Sát Biển 1'),
('21000000-0000-0000-0000-000000000082','20000000-0000-0000-0000-000000000010','VBF-2',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000083','20000000-0000-0000-0000-000000000010','VBF-3',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000084','20000000-0000-0000-0000-000000000010','VBF-4',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000085','20000000-0000-0000-0000-000000000010','VBF-5',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000086','20000000-0000-0000-0000-000000000010','VBF-6',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000087','20000000-0000-0000-0000-000000000010','VBF-7',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000088','20000000-0000-0000-0000-000000000010','VBF-8',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000089','20000000-0000-0000-0000-000000000010','VBF-9',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000090','20000000-0000-0000-0000-000000000010','VBF-10',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000091','20000000-0000-0000-0000-000000000010','VBF-11',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000092','20000000-0000-0000-0000-000000000010','VBF-12',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000093','20000000-0000-0000-0000-000000000010','VBF-13',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000094','20000000-0000-0000-0000-000000000010','VBF-14',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000095','20000000-0000-0000-0000-000000000010','VBF-15',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000096','20000000-0000-0000-0000-000000000010','VBF-16',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000097','20000000-0000-0000-0000-000000000010','VBF-17',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000098','20000000-0000-0000-0000-000000000010','VBF-18',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000099','20000000-0000-0000-0000-000000000010','VBF-19',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000100','20000000-0000-0000-0000-000000000010','VBF-20',1,'KING','VACANT','CLEAN','IN_SERVICE',NULL);

CALL sp_khoi_tao_ton_kho(CURDATE() - INTERVAL 30 DAY, CURDATE() + INTERVAL 90 DAY);

INSERT INTO gia_phong_theo_ngay (hang_phong_id, rate_date, price)
SELECT id, CURDATE() + INTERVAL 5 DAY, ROUND(base_price * 1.20, -3) FROM hang_phong
UNION ALL SELECT id, CURDATE() + INTERVAL 6 DAY, ROUND(base_price * 1.20, -3) FROM hang_phong
UNION ALL SELECT id, CURDATE() + INTERVAL 30 DAY, ROUND(base_price * 1.35, -3) FROM hang_phong;

INSERT INTO dat_phong (id, booking_code, nguoi_dung_id, contact_name, contact_email, contact_phone, id_number_raw, check_in_date, check_out_date, num_adults, num_children, status, deposit_amount, estimated_total, special_request, cancelled_at, refund_amount, created_by, created_at) VALUES
('30000000-0000-0000-0000-000000000001','BK-DEMO-001','10000000-0000-0000-0000-000000000006','Nguyễn Gia Hân','giahan@phucnguyen.vn','0912000001','079203001234',CURDATE()+INTERVAL 10 DAY,CURDATE()+INTERVAL 13 DAY,2,1,'PENDING',0,16200000,'Cần nôi em bé và phòng yên tĩnh',NULL,NULL,NULL,NOW()-INTERVAL 2 HOUR),
('30000000-0000-0000-0000-000000000002','BK-DEMO-002','10000000-0000-0000-0000-000000000007','David Wilson','david@phucnguyen.vn','0912000002','P12345678',CURDATE()+INTERVAL 3 DAY,CURDATE()+INTERVAL 6 DAY,2,0,'CONFIRMED',21060000,21060000,'Airport pickup at 14:30',NULL,NULL,NULL,NOW()-INTERVAL 2 DAY),
('30000000-0000-0000-0000-000000000003','BK-DEMO-003','10000000-0000-0000-0000-000000000006','Nguyễn Gia Hân','giahan@phucnguyen.vn','0912000001','079203001234',CURDATE()-INTERVAL 1 DAY,CURDATE()+INTERVAL 2 DAY,2,0,'CHECKED_IN',16200000,16200000,'Kỷ niệm ngày cưới',NULL,NULL,NULL,NOW()-INTERVAL 7 DAY),
('30000000-0000-0000-0000-000000000004','BK-DEMO-004',NULL,'Trần Bảo Ngọc',NULL,'0935004004',NULL,CURDATE(),CURDATE()+INTERVAL 1 DAY,1,0,'CHECKED_IN',7020000,7020000,'Khách walk-in, thanh toán tiền mặt tại quầy',NULL,NULL,'10000000-0000-0000-0000-000000000003',NOW()-INTERVAL 4 HOUR),
('30000000-0000-0000-0000-000000000005','BK-DEMO-005','10000000-0000-0000-0000-000000000007','David Wilson','david@phucnguyen.vn','0912000002','P12345678',CURDATE()-INTERVAL 8 DAY,CURDATE()-INTERVAL 5 DAY,2,0,'CHECKED_OUT',21060000,21060000,NULL,NULL,NULL,NULL,NOW()-INTERVAL 20 DAY),
-- BK-DEMO-006: hệ thống tự hủy vì quá hạn thanh toán, 8 ngày trước -> đã qua 7 ngày nên dữ liệu cá nhân ĐÃ bị xóa (hang_cho_xoa_du_lieu PURGED)
('30000000-0000-0000-0000-000000000006','BK-DEMO-006',NULL,'Khách đã ẩn danh',NULL,NULL,NULL,CURDATE()+INTERVAL 15 DAY,CURDATE()+INTERVAL 17 DAY,4,2,'CANCELLED',0,17280000,NULL,NOW()-INTERVAL 8 DAY+INTERVAL 8 MINUTE,NULL,NULL,NOW()-INTERVAL 8 DAY),
('30000000-0000-0000-0000-000000000007','BK-DEMO-007',NULL,'Hoàng Minh Anh','minhanh@example.test','0905777007',NULL,CURDATE()-INTERVAL 2 DAY,CURDATE()+INTERVAL 1 DAY,2,0,'NO_SHOW',16200000,16200000,NULL,NULL,NULL,NULL,NOW()-INTERVAL 12 DAY);

INSERT INTO chi_tiet_dat_phong (id, dat_phong_id, hang_phong_id, phong_id, rate_per_night, actual_check_in, actual_check_out, checked_in_by, checked_out_by) VALUES
('31000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','20000000-0000-0000-0000-000000000001',NULL,5000000,NULL,NULL,NULL,NULL),
('31000000-0000-0000-0000-000000000002','30000000-0000-0000-0000-000000000002','20000000-0000-0000-0000-000000000002',NULL,6500000,NULL,NULL,NULL,NULL),
('31000000-0000-0000-0000-000000000003','30000000-0000-0000-0000-000000000003','20000000-0000-0000-0000-000000000001','21000000-0000-0000-0000-000000000002',5000000,NOW()-INTERVAL 1 DAY,NULL,'10000000-0000-0000-0000-000000000003',NULL),
('31000000-0000-0000-0000-000000000004','30000000-0000-0000-0000-000000000004','20000000-0000-0000-0000-000000000002','21000000-0000-0000-0000-000000000025',6500000,NOW()-INTERVAL 3 HOUR,NULL,'10000000-0000-0000-0000-000000000003',NULL),
('31000000-0000-0000-0000-000000000005','30000000-0000-0000-0000-000000000005','20000000-0000-0000-0000-000000000002','21000000-0000-0000-0000-000000000024',6500000,NOW()-INTERVAL 8 DAY,NOW()-INTERVAL 5 DAY,'10000000-0000-0000-0000-000000000003','10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000006','30000000-0000-0000-0000-000000000006','20000000-0000-0000-0000-000000000003',NULL,8000000,NULL,NULL,NULL,NULL),
('31000000-0000-0000-0000-000000000007','30000000-0000-0000-0000-000000000007','20000000-0000-0000-0000-000000000001',NULL,5000000,NULL,NULL,NULL,NULL);

-- Đơn phòng của khách test UC05 (chèn TRƯỚC khi tính lại ton_kho_phong bên dưới)
--   BK-DEMO-011: xoa.ok — đã trả phòng 12 ngày trước, folio đóng; có CCCD (cột cũ id_number_raw) + ghi chú dị ứng để kiểm ẩn danh
--   BK-DEMO-012: xoa.chan.phong — CONFIRMED, nhận phòng sau 20 ngày -> chặn xóa tài khoản
INSERT INTO dat_phong (id, booking_code, nguoi_dung_id, contact_name, contact_email, contact_phone, id_number_raw, check_in_date, check_out_date, num_adults, num_children, status, deposit_amount, estimated_total, special_request, cancelled_at, refund_amount, created_by, created_at) VALUES
('30000000-0000-0000-0000-000000000011','BK-DEMO-011','10000000-0000-0000-0000-000000000011','Trương Thanh Bình','xoa.ok@demo.phucnguyen.vn','0912000011','079200011011',CURDATE()-INTERVAL 15 DAY,CURDATE()-INTERVAL 12 DAY,2,0,'CHECKED_OUT',16200000,16200000,'Dị ứng hải sản, cần phòng tầng thấp',NULL,NULL,NULL,NOW()-INTERVAL 30 DAY),
('30000000-0000-0000-0000-000000000012','BK-DEMO-012','10000000-0000-0000-0000-000000000012','Lý Hải Yến','xoa.chan.phong@demo.phucnguyen.vn','0912000012',NULL,CURDATE()+INTERVAL 20 DAY,CURDATE()+INTERVAL 22 DAY,2,0,'CONFIRMED',10800000,10800000,NULL,NULL,NULL,NULL,NOW()-INTERVAL 3 DAY);

INSERT INTO chi_tiet_dat_phong (id, dat_phong_id, hang_phong_id, phong_id, rate_per_night, actual_check_in, actual_check_out, checked_in_by, checked_out_by) VALUES
('31000000-0000-0000-0000-000000000011','30000000-0000-0000-0000-000000000011','20000000-0000-0000-0000-000000000001','21000000-0000-0000-0000-000000000002',5000000,NOW()-INTERVAL 15 DAY,NOW()-INTERVAL 12 DAY,'10000000-0000-0000-0000-000000000003','10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000012','30000000-0000-0000-0000-000000000012','20000000-0000-0000-0000-000000000001',NULL,5000000,NULL,NULL,NULL,NULL);

UPDATE ton_kho_phong tk
SET sold = (
    SELECT COUNT(*)
    FROM chi_tiet_dat_phong ct
    JOIN dat_phong dp ON dp.id = ct.dat_phong_id
    WHERE ct.hang_phong_id = tk.hang_phong_id
      AND dp.status IN ('PENDING','CONFIRMED','CHECKED_IN')
      AND tk.stay_date >= dp.check_in_date
      AND tk.stay_date < dp.check_out_date
);

INSERT INTO mon_an (id, nhom_mon_an_id, code, name, description, price, image_url, prep_minutes, is_available)
SELECT '40000000-0000-0000-0000-000000000001', id, 'APP-001', 'Gỏi cuốn tôm', 'Gỏi cuốn được chuẩn bị ngay khi khách gọi để bánh tráng giữ độ mềm và phần rau luôn tươi. Mỗi cuốn gồm tôm hấp ngọt tự nhiên, bún gạo, xà lách, hẹ, rau thơm và một lát xoài xanh tạo vị thanh nhẹ. Món ăn được phục vụ cùng sốt đậu phộng rang xay, pha theo công thức riêng với độ béo vừa phải, thêm chút mè và ớt riêng bên ngoài để khách chủ động điều chỉnh. Đây là món khai vị nhẹ, ít dầu, phù hợp dùng chung hoặc bắt đầu bữa ăn trong ngày nóng. Khách có dị ứng đậu phộng, hải sản hoặc cần phiên bản không cay nên thông báo trước để bếp chuẩn bị loại sốt và nguyên liệu thay thế phù hợp.', 125000, 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRfJzJF6_LPFklT4qV4zOyxr7Rn9ZZto_BtQ2S7fOZOTg&s=10', 12, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000002', id, 'MAIN-001', 'Cá chẽm nướng lá chuối', 'Cá chẽm tươi được sơ chế trong ngày, ướp nhẹ với sả, nghệ, gừng và các loại gia vị địa phương trước khi gói trong lá chuối rồi nướng chậm. Phương pháp này giúp thịt cá giữ độ ẩm, vị ngọt và mùi thơm tự nhiên mà không cần sử dụng quá nhiều dầu. Món chính được phục vụ cùng rau củ theo mùa, cơm thơm và chén nước mắm chua ngọt pha riêng. Nhân viên sẽ mở lớp lá chuối tại bàn để giữ trọn hương thơm khi thưởng thức. Khẩu phần phù hợp cho một người dùng no hoặc hai người dùng chung cùng món phụ. Cá có thể còn xương nhỏ; khách có dị ứng hải sản hoặc cần điều chỉnh độ mặn vui lòng báo trước cho nhà hàng.', 385000, 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRQmqpIzTmINUuGhHBOSA_wYplvdYw5gx6T753bvX-9gg&s=10', 25, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000003', id, 'MAIN-002', 'Mì Quảng Phúc Nguyên', 'Mì Quảng Phúc Nguyên được xây dựng từ hương vị miền Trung truyền thống với sợi mì gạo bản rộng, thịt gà ta mềm, tôm tươi và phần nước dùng cô đặc nấu từ xương cùng gia vị rang. Tô mì được hoàn thiện bằng đậu phộng, bánh tráng mè nướng, hành lá, rau thơm và đĩa rau sống ăn kèm. Lượng nước dùng vừa đủ bao quanh sợi mì, đậm đà nhưng không quá mặn, phù hợp cho cả bữa trưa và bữa tối. Khách có thể yêu cầu giảm cay, bỏ đậu phộng hoặc tách bánh tráng riêng. Phiên bản tiêu chuẩn có sử dụng hải sản, đậu phộng và nước mắm; vui lòng thông báo tình trạng dị ứng để bếp tư vấn phương án thay thế an toàn trước khi xác nhận món.', 185000, 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcQrDM-Rjox_b8sn024Ly_e583VJ3QKyctfqMVGAzIRdwQ&s=10', 18, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000004', id, 'DES-001', 'Chè xoài trân châu', 'Món tráng miệng kết hợp xoài chín xay mịn, những miếng xoài tươi cắt nhỏ, nước cốt dừa và trân châu nấu trong ngày. Vị ngọt được điều chỉnh vừa phải để giữ hương thơm tự nhiên của trái cây, trong khi nước cốt dừa tạo độ béo nhẹ và kết cấu mềm mượt. Chè được phục vụ lạnh trong ly thủy tinh, trang trí bằng lá bạc hà và một ít dừa sấy. Đây là lựa chọn phù hợp để kết thúc bữa ăn nhiều gia vị hoặc dùng như món giải nhiệt buổi chiều. Sản phẩm có thành phần từ dừa và sữa; khách ăn thuần chay, không sử dụng sữa hoặc cần giảm đường có thể yêu cầu nhân viên kiểm tra phiên bản phù hợp tại thời điểm gọi món.', 95000, 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcSnc8VwsJ7Rf5-soD3QSC6ZC9GNXemkRv2u2buXaEMpnw&s=10', 8, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000005', id, 'DRK-001', 'Nước ép nhiệt đới', 'Nước ép nhiệt đới được pha từ dứa chín, cam tươi và chanh dây, ép theo từng lượt gọi để giữ màu sắc, hương thơm và vị chua ngọt tự nhiên. Công thức tiêu chuẩn không dùng hương liệu nhân tạo; một lượng nhỏ syrup chỉ được thêm khi trái cây có độ chua cao và có thể bỏ hoàn toàn theo yêu cầu. Thức uống được phục vụ lạnh cùng đá riêng, trang trí bằng lát cam và lá bạc hà. Sự kết hợp giữa dứa, cam và chanh dây tạo cảm giác sảng khoái, phù hợp dùng tại hồ bơi, trong bữa sáng hoặc kèm các món nướng. Khách cần kiểm soát đường, không dùng đá hoặc muốn điều chỉnh tỷ lệ từng loại trái cây có thể ghi chú khi gọi món.', 85000, 'https://images.unsplash.com/photo-1621263764928-df1444c5e859?auto=format&fit=crop&w=900&q=80', 5, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000006', id, 'DRK-002', 'Cà phê muối', 'Cà phê muối sử dụng hạt Robusta rang vừa, pha đậm theo kiểu phin Việt Nam rồi phủ một lớp kem sữa có vị mặn nhẹ. Sự cân bằng giữa vị đắng của cà phê, vị béo của kem và một chút muối giúp hậu vị tròn hơn mà không làm mất mùi hạt rang. Thức uống có thể phục vụ nóng hoặc lạnh, kèm đường riêng để khách tự điều chỉnh. Đây là lựa chọn phù hợp cho buổi sáng hoặc đầu giờ chiều, tuy nhiên hàm lượng caffeine tương đối cao. Món tiêu chuẩn có sữa và sản phẩm từ sữa; khách không dung nạp lactose hoặc muốn dùng sữa thực vật nên hỏi nhân viên về nguyên liệu thay thế. Trạng thái tạm hết trong dữ liệu demo dùng để kiểm thử giao diện món không khả dụng.', 75000, NULL, 7, 0 FROM nhom_mon_an WHERE name='Đồ uống';

-- Bổ sung thực đơn để Golden Demo Dataset có đúng 30 món, phân bổ theo 4 nhóm.
INSERT INTO mon_an (id, nhom_mon_an_id, code, name, description, price, image_url, prep_minutes, is_available)
SELECT '40000000-0000-0000-0000-000000000007', id, 'APP-002', 'Chả giò hải sản', 'Chả giò được cuốn thủ công với tôm, mực, thịt cua, củ sắn và nấm mèo, chiên khi khách gọi để lớp vỏ giòn nhưng phần nhân vẫn mọng. Món dùng cùng xà lách, rau thơm và nước mắm chua ngọt. Khách dị ứng hải sản nên chọn món khai vị khác.', 165000, 'https://storage.googleapis.com/onelife-public/blog.onelife.vn/2026/01/601d02ee-cha-gio-hai-san-5.jpg', 15, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000008', id, 'APP-003', 'Salad bưởi tôm nướng', 'Bưởi tươi được tách múi, kết hợp tôm nướng, rau mầm, cà rốt, hành phi và sốt chanh dây có vị chua ngọt nhẹ. Món salad thanh mát, giàu màu sắc và phù hợp để mở đầu bữa ăn. Có thể yêu cầu tách sốt hoặc bỏ hành phi khi gọi món.', 195000, 'https://images.unsplash.com/photo-1540420773420-3366772f4999?auto=format&fit=crop&w=900&q=80', 14, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000009', id, 'APP-004', 'Súp bí đỏ hạt rang', 'Bí đỏ được nướng trước khi xay cùng hành tây và nước dùng rau củ, tạo kết cấu sánh mịn cùng vị ngọt tự nhiên. Súp dùng nóng với hạt bí rang, bánh mì giòn và một lớp kem mỏng. Khách ăn thuần chay có thể yêu cầu bỏ kem và bơ.', 115000, 'https://images.unsplash.com/photo-1547592166-23ac45744acd?auto=format&fit=crop&w=900&q=80', 12, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000010', id, 'APP-005', 'Bò tái chanh kiểu Việt', 'Thăn bò thái mỏng được làm chín nhẹ bằng nước cốt chanh, trộn cùng hành tây, rau răm, đậu phộng và hành phi. Vị chua thanh, cay nhẹ và mùi thơm của rau giúp món ăn cân bằng, phù hợp dùng chung. Khách có dị ứng đậu phộng cần báo trước.', 225000, 'https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=900&q=80', 16, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000011', id, 'APP-006', 'Đậu hũ non sốt nấm', 'Đậu hũ non hấp nóng được phủ sốt nấm đông cô, nấm đùi gà và rau củ cắt nhỏ, nêm bằng nước tương thanh nhẹ. Món có kết cấu mềm, vị umami tự nhiên và phù hợp cho khách muốn một món khai vị không thịt. Có thể chuẩn bị phiên bản thuần chay theo yêu cầu.', 145000, 'https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=900&q=80', 15, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000012', id, 'MAIN-003', 'Bò lúc lắc khoai tây', 'Thăn bò cắt khối được áp chảo nhanh với tỏi, hành tây và ớt chuông để giữ độ mềm mọng. Món ăn kèm khoai tây chiên, salad cà chua cùng sốt tiêu đen đậm vừa. Khách có thể chọn mức chín của bò và yêu cầu sốt để riêng.', 365000, 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcTgLkXbqEj2k_wO7KQBHUZCeI5e8vToiLQOL8xYK1JPWw&s=10', 22, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000013', id, 'MAIN-004', 'Cơm gà Hội An', 'Cơm được nấu bằng nước luộc gà và nghệ cho màu vàng tự nhiên, dùng cùng gà xé, rau răm, hành tây, đu đủ ngâm và chén súp nóng. Nước mắm gừng phục vụ riêng giúp khách tự điều chỉnh. Món phù hợp cho bữa trưa nhanh nhưng vẫn đầy đủ hương vị địa phương.', 175000, 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRxMjcde4KUVadIXIn-Ie0tEPmuPNTxAY6-lYwtyhLzrw&s=10', 18, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000014', id, 'MAIN-005', 'Tôm sú sốt bơ tỏi', 'Tôm sú được nướng vừa chín rồi áo sốt bơ tỏi, chanh vàng và mùi tây. Món dùng cùng cơm thảo mộc, rau củ nướng và lát chanh tươi, tạo vị béo nhưng không nặng. Tôm còn nguyên vỏ một phần để giữ độ ngọt; món có hải sản và sản phẩm từ sữa.', 425000, 'https://images.unsplash.com/photo-1565680018434-b513d5e5fd47?auto=format&fit=crop&w=900&q=80', 24, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000015', id, 'MAIN-006', 'Ức vịt sốt cam', 'Ức vịt được áp chảo phần da đến khi vàng giòn, giữ thịt bên trong mềm và dùng với sốt cam cô đặc có vị chua ngọt. Khoai nghiền, cà rốt baby và rau theo mùa hoàn thiện khẩu phần. Khách có thể chọn mức chín và yêu cầu giảm độ ngọt của sốt.', 395000, 'https://images.unsplash.com/photo-1569058242253-92a9c755a0ec?auto=format&fit=crop&w=900&q=80', 28, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000016', id, 'MAIN-007', 'Sườn heo nướng ngũ vị', 'Sườn heo được ướp ngũ vị, mật ong và tỏi trong nhiều giờ trước khi nướng chậm để thịt mềm, thơm và dễ tách xương. Món dùng với khoai lang nướng, bắp cải trộn và sốt riêng. Khẩu phần lớn, phù hợp cho một khách dùng no hoặc hai khách dùng chung.', 345000, 'https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=900&q=80', 30, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000017', id, 'MAIN-008', 'Phở bò Phúc Nguyên', 'Nước dùng được ninh chậm từ xương bò, hành, gừng và gia vị rang để tạo vị trong, thơm và ngọt tự nhiên. Tô phở gồm bánh phở mềm, thịt bò tái, nạm, hành lá cùng rau thơm ăn kèm. Khách có thể yêu cầu chỉ dùng thịt chín hoặc giảm hành.', 195000, 'https://images.unsplash.com/photo-1582878826629-29b7ad1cdc43?auto=format&fit=crop&w=900&q=80', 16, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000018', id, 'MAIN-009', 'Cá hồi áp chảo', 'Phi lê cá hồi được áp chảo giòn mặt da, dùng cùng sốt chanh bơ, măng tây và khoai tây nghiền. Bếp kiểm soát nhiệt để phần giữa cá giữ độ ẩm và vị béo tự nhiên. Khách có thể yêu cầu cá chín kỹ; món có cá và sản phẩm từ sữa.', 455000, 'https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=900&q=80', 25, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000019', id, 'MAIN-010', 'Cà ri rau củ nước dừa', 'Khoai lang, bí đỏ, cà tím, đậu gà và rau theo mùa được nấu trong sốt cà ri nước dừa thơm sả. Món có vị cay nhẹ, dùng cùng cơm Jasmine và rau thơm. Đây là lựa chọn thuần chay giàu dinh dưỡng; khách có thể yêu cầu không cay khi đặt món.', 245000, 'https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=900&q=80', 22, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000020', id, 'MAIN-011', 'Mì Ý hải sản', 'Mì Ý được trộn với tôm, mực, nghêu và sốt cà chua nấu chậm cùng tỏi, dầu ô liu và thảo mộc. Sợi mì giữ độ dai vừa, sốt có vị chua dịu và hương biển rõ ràng. Có thể điều chỉnh cay; món không phù hợp với khách dị ứng hải sản hoặc gluten.', 325000, 'https://images.unsplash.com/photo-1551892374-ecf8754cf8b0?auto=format&fit=crop&w=900&q=80', 24, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000021', id, 'MAIN-012', 'Gà nướng sả mật ong', 'Đùi gà rút xương được ướp sả, mật ong, tỏi và nước mắm rồi nướng đến khi bề mặt vàng thơm. Món ăn kèm cơm gạo lứt, rau củ hấp và nước sốt riêng. Vị ngọt mặn cân bằng, phù hợp với cả người lớn và trẻ em khi yêu cầu bỏ ớt.', 265000, 'https://images.unsplash.com/photo-1598103442097-8b74394b95c6?auto=format&fit=crop&w=900&q=80', 25, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000022', id, 'DES-002', 'Bánh flan cà phê', 'Bánh flan mềm mịn được làm từ trứng, sữa và vanilla, phủ caramel có vị đắng nhẹ cùng một lớp sốt cà phê Việt Nam. Món phục vụ lạnh, trang trí bằng hạt cà phê rang và kem tươi. Sản phẩm có trứng, sữa và caffeine; khách nhỏ tuổi có thể chọn phiên bản không cà phê.', 95000, 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRMaErRzUhIBQCOvRJeYOk3C6tSn4gKPmxy1xrkW_N8OA&s=10', 8, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000023', id, 'DES-003', 'Bánh chocolate nóng', 'Bánh chocolate được nướng theo từng lượt gọi để phần ngoài vừa chín trong khi nhân giữa còn mềm chảy. Món dùng nóng với kem vanilla, dâu tươi và sốt cacao. Thời gian chờ khoảng mười lăm phút; sản phẩm có gluten, trứng và sữa nên khách dị ứng cần cân nhắc.', 145000, 'https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=900&q=80', 16, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000024', id, 'DES-004', 'Trái cây nhiệt đới', 'Đĩa trái cây thay đổi theo mùa, thường gồm xoài, dứa, thanh long, dưa hấu và chanh dây được sơ chế ngay trước khi phục vụ. Món không thêm đường, phù hợp cho khách muốn kết thúc bữa ăn nhẹ nhàng. Có thể yêu cầu loại bỏ một loại trái cây theo sở thích hoặc dị ứng.', 125000, 'https://images.unsplash.com/photo-1490474418585-ba9bad8fd0ea?auto=format&fit=crop&w=900&q=80', 7, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000025', id, 'DES-005', 'Kem dừa Hội An', 'Kem dừa có kết cấu mịn, vị ngọt vừa và hương dừa tự nhiên, dùng trong trái dừa nhỏ cùng dừa sấy, đậu phộng và sốt caramel. Món mang phong cách nhiệt đới, phù hợp dùng sau bữa tối hoặc cạnh hồ bơi. Có thể yêu cầu bỏ đậu phộng khi phục vụ.', 115000, 'https://images.unsplash.com/photo-1560008581-09826d1de69e?auto=format&fit=crop&w=900&q=80', 6, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000026', id, 'DES-006', 'Tiramisu trà Việt', 'Phiên bản tiramisu của resort kết hợp lớp bánh mềm thấm trà đen Việt Nam, kem mascarpone và bột cacao. Hương trà tạo hậu vị thơm, giảm cảm giác ngọt và làm món cân bằng hơn. Món được phục vụ lạnh, có gluten, trứng và sữa; không sử dụng đồ uống có cồn.', 135000, 'https://images.unsplash.com/photo-1571877227200-a0d98ea607e9?auto=format&fit=crop&w=900&q=80', 8, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000027', id, 'DRK-003', 'Trà đào cam sả', 'Trà đen ủ mới được kết hợp với đào, cam tươi và sả, tạo thức uống thơm nhẹ, chua ngọt cân bằng. Syrup được phục vụ ở mức vừa và có thể giảm hoặc bỏ theo yêu cầu. Món dùng lạnh, phù hợp trong thời tiết nóng và không chứa sản phẩm từ sữa.', 85000, 'https://images.unsplash.com/photo-1556679343-c7306c1976bc?auto=format&fit=crop&w=900&q=80', 6, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000028', id, 'DRK-004', 'Sinh tố xoài dừa', 'Xoài chín được xay cùng nước dừa và một lượng nhỏ sữa chua để tạo kết cấu mượt, vị ngọt tự nhiên. Thức uống không dùng màu nhân tạo và có thể chuẩn bị phiên bản thuần chay bằng cách bỏ sữa chua. Phù hợp cho bữa sáng hoặc sau hoạt động ngoài trời.', 95000, 'https://images.unsplash.com/photo-1623065422902-30a2d299bbe4?auto=format&fit=crop&w=900&q=80', 7, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000029', id, 'DRK-005', 'Mocktail Sunset Beach', 'Mocktail không cồn kết hợp nước cam, dứa, chanh dây và syrup lựu, tạo ba lớp màu lấy cảm hứng từ hoàng hôn trên biển. Thức uống được lắc lạnh, trang trí bằng trái cây tươi và lá bạc hà. Khách có thể yêu cầu giảm ngọt hoặc phục vụ không đá.', 125000, 'https://images.unsplash.com/photo-1544145945-f90425340c7e?auto=format&fit=crop&w=900&q=80', 8, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000030', id, 'DRK-006', 'Trà thảo mộc wellness', 'Hỗn hợp hoa cúc, gừng, sả và lá dứa được ủ ở nhiệt độ phù hợp để tạo hương thơm dịu cùng vị ấm nhẹ. Trà có thể dùng nóng hoặc lạnh, mật ong phục vụ riêng để khách tự điều chỉnh. Đây là lựa chọn không caffeine, phù hợp trước giờ nghỉ hoặc sau liệu trình spa.', 75000, 'https://images.unsplash.com/photo-1594631252845-29fc4cc8cde9?auto=format&fit=crop&w=900&q=80', 7, 1 FROM nhom_mon_an WHERE name='Đồ uống';

-- 100 phòng x sức chứa tối đa theo hạng phòng = 540 khách.
-- 96 bàn, 540 ghế.
INSERT INTO ban_an (id, table_number, capacity, zone, is_active) VALUES
('41000000-0000-0000-0000-000000000001','SC-01',2,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000002','SC-02',4,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000003','SC-03',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000004','HB-01',2,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000005','HB-02',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000006','SH-01',4,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000007','SH-02',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000008','VIP-01',10,'Phòng VIP',1),

('41000000-0000-0000-0000-000000000009','SC-04',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000010','SC-05',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000011','SC-06',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000012','SC-07',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000013','SC-08',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000014','SC-09',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000015','SC-10',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000016','SC-11',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000017','SC-12',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000018','SC-13',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000019','SC-14',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000020','SC-15',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000021','SC-16',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000022','SC-17',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000023','SC-18',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000024','SC-19',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000025','SC-20',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000026','SC-21',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000027','SC-22',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000028','SC-23',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000029','SC-24',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000030','SC-25',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000031','SC-26',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000032','SC-27',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000033','SC-28',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000034','SC-29',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000035','SC-30',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000036','SC-31',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000037','SC-32',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000038','SC-33',6,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000039','SC-34',4,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000040','SC-35',4,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000041','SC-36',4,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000042','SC-37',4,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000043','SC-38',4,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000044','SC-39',4,'Sảnh Chính',1),
('41000000-0000-0000-0000-000000000045','HB-03',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000046','HB-04',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000047','HB-05',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000048','HB-06',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000049','HB-07',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000050','HB-08',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000051','HB-09',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000052','HB-10',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000053','HB-11',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000054','HB-12',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000055','HB-13',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000056','HB-14',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000057','HB-15',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000058','HB-16',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000059','HB-17',6,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000060','HB-18',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000061','HB-19',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000062','HB-20',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000063','HB-21',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000064','HB-22',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000065','HB-23',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000066','HB-24',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000067','HB-25',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000068','HB-26',4,'Hồ Bơi',1),
('41000000-0000-0000-0000-000000000069','SH-03',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000070','SH-04',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000071','SH-05',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000072','SH-06',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000073','SH-07',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000074','SH-08',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000075','SH-09',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000076','SH-10',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000077','SH-11',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000078','SH-12',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000079','SH-13',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000080','SH-14',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000081','SH-15',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000082','SH-16',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000083','SH-17',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000084','SH-18',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000085','SH-19',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000086','SH-20',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000087','SH-21',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000088','SH-22',6,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000089','SH-23',4,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000090','SH-24',4,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000091','SH-25',4,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000092','SH-26',4,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000093','SH-27',4,'Sân Hiên',1),
('41000000-0000-0000-0000-000000000094','VIP-02',6,'Phòng VIP',1),
('41000000-0000-0000-0000-000000000095','VIP-03',12,'Phòng VIP',1),
('41000000-0000-0000-0000-000000000096','VIP-04',14,'Phòng VIP',1);

INSERT INTO dat_ban (id, nguoi_dung_id, dat_phong_id, ban_an_id, reservation_date, slot_start, slot_end, party_size, contact_name, contact_phone, contact_email, preferred_zone, status, note) VALUES
('42000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000003', '41000000-0000-0000-0000-000000000002', CURDATE(), '18:00', '20:00', 3, 'Nguyễn Gia Hân', '0912000001', 'giahan@phucnguyen.vn', 'Sảnh Chính', 'CONFIRMED', 'Ghế trẻ em'),
('42000000-0000-0000-0000-000000000002', NULL, '30000000-0000-0000-0000-000000000004', '41000000-0000-0000-0000-000000000004', CURDATE(), '19:00', '21:00', 2, 'Trần Bảo Ngọc', '0935004004', NULL, 'Hồ Bơi', 'SEATED', 'Kỷ niệm sinh nhật'),
('42000000-0000-0000-0000-000000000003', NULL, NULL, '41000000-0000-0000-0000-000000000006', CURDATE() - INTERVAL 1 DAY, '18:30', '20:30', 4, 'Lâm Mỹ Duyên', '0905888008', NULL, 'Sân Hiên', 'COMPLETED', NULL),
('42000000-0000-0000-0000-000000000004', NULL, NULL, '41000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL 1 DAY, '19:30', '21:30', 5, 'Đỗ Hoàng Nam', '0905999009', 'hoangnam.demo@example.com', 'Sân Hiên', 'CONFIRMED', 'Bàn ngoài trời'),
('42000000-0000-0000-0000-000000000005', NULL, NULL, '41000000-0000-0000-0000-000000000001', CURDATE() - INTERVAL 1 DAY, '12:00', '13:30', 2, 'Demo No Show', '0905000010', NULL, 'Sảnh Chính', 'NO_SHOW', NULL),
('42000000-0000-0000-0000-000000000006', NULL, NULL, '41000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL 1 DAY, '18:00', '20:00', 4, 'Nguyễn Minh Anh', '0912345678', 'minhanh.demo@example.com', 'Sảnh Chính', 'CONFIRMED', 'Ưu tiên bàn gần cửa sổ'),
('42000000-0000-0000-0000-000000000007', NULL, NULL, '41000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL 2 DAY, '19:00', '21:00', 2, 'Trần Hoàng Long', '0987654321', NULL, 'Phòng VIP', 'CONFIRMED', 'Đặt bàn kỷ niệm'),
('42000000-0000-0000-0000-000000000008', NULL, NULL, '41000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL 1 DAY, '17:00', '19:00', 3, 'Lê Ngọc Hà', '0901234567', 'ngocha.demo@example.com', 'Sân Hiên', 'CONFIRMED', 'Không có yêu cầu đặc biệt');

INSERT INTO don_mon (id, order_code, order_type, dat_phong_id, ban_an_id, nguoi_dung_id, status, charge_to_room, total_amount, note, ordered_at, served_at, handled_by) VALUES
('43000000-0000-0000-0000-000000000001','KOT-DEMO-001','ROOM_SERVICE','30000000-0000-0000-0000-000000000004',NULL,NULL,'SERVED',1,645000,'Không cay — giao phòng DOV-T5',NOW()-INTERVAL 2 HOUR,NOW()-INTERVAL 90 MINUTE,'10000000-0000-0000-0000-000000000004'),
('43000000-0000-0000-0000-000000000002','KOT-DEMO-002','ROOM_SERVICE','30000000-0000-0000-0000-000000000003',NULL,'10000000-0000-0000-0000-000000000006','SERVED',1,270000,'Giao phòng DGV-T2',NOW()-INTERVAL 3 HOUR,NOW()-INTERVAL 150 MINUTE,'10000000-0000-0000-0000-000000000004'),
('43000000-0000-0000-0000-000000000003','KOT-DEMO-003','DINE_IN',NULL,'41000000-0000-0000-0000-000000000006',NULL,'SERVED',0,655000,NULL,NOW()-INTERVAL 1 DAY - INTERVAL 40 MINUTE,NOW()-INTERVAL 1 DAY,'10000000-0000-0000-0000-000000000004');

INSERT INTO chi_tiet_don_mon (don_mon_id, mon_an_id, quantity, unit_price, note) VALUES
('43000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001',1,125000,NULL),
('43000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000002',1,385000,'Ít muối'),
('43000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000026',1,135000,NULL),
('43000000-0000-0000-0000-000000000002','40000000-0000-0000-0000-000000000003',1,185000,NULL),
('43000000-0000-0000-0000-000000000002','40000000-0000-0000-0000-000000000005',1,85000,NULL),
('43000000-0000-0000-0000-000000000003','40000000-0000-0000-0000-000000000002',1,385000,NULL),
('43000000-0000-0000-0000-000000000003','40000000-0000-0000-0000-000000000003',1,185000,NULL),
('43000000-0000-0000-0000-000000000003','40000000-0000-0000-0000-000000000005',1,85000,NULL);

INSERT INTO lich_su_trang_thai_don (don_mon_id, from_status, to_status, changed_by, changed_at) VALUES
('43000000-0000-0000-0000-000000000001',NULL,'PENDING',NULL,NOW()-INTERVAL 2 HOUR),
('43000000-0000-0000-0000-000000000001','PENDING','PREPARING','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 110 MINUTE),
('43000000-0000-0000-0000-000000000001','PREPARING','SERVED','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 90 MINUTE),
('43000000-0000-0000-0000-000000000002',NULL,'PENDING',NULL,NOW()-INTERVAL 3 HOUR),
('43000000-0000-0000-0000-000000000002','PENDING','PREPARING','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 170 MINUTE),
('43000000-0000-0000-0000-000000000002','PREPARING','SERVED','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 150 MINUTE),
('43000000-0000-0000-0000-000000000003',NULL,'PENDING',NULL,NOW()-INTERVAL 1 DAY - INTERVAL 40 MINUTE),
('43000000-0000-0000-0000-000000000003','PENDING','PREPARING','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 1 DAY - INTERVAL 30 MINUTE),
('43000000-0000-0000-0000-000000000003','PREPARING','SERVED','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 1 DAY);

INSERT INTO tour (id, code, name, description, itinerary, duration_hours, price_per_person, min_participants, meeting_point, latitude, longitude, safety_warning, insurance_info) VALUES
('50000000-0000-0000-0000-000000000001','HOIAN-NIGHT','Hội An về đêm','Hành trình Hội An về đêm đưa khách khám phá vẻ đẹp chuyển mình từ chiều muộn đến khi phố cổ lên đèn. Xe đón tại sảnh resort, dừng tham quan ngắn tại Ngũ Hành Sơn trước khi tiếp tục đến trung tâm Hội An. Hướng dẫn viên giới thiệu lịch sử thương cảng, kiến trúc nhà cổ, Chùa Cầu và các hội quán tiêu biểu, đồng thời dành thời gian để khách tự do chụp ảnh, mua sắm hoặc thưởng thức đặc sản địa phương. Trải nghiệm kết thúc bằng hoạt động thả hoa đăng trên sông Hoài trong điều kiện thời tiết cho phép. Tour phù hợp cho gia đình, cặp đôi và khách quốc tế muốn tìm hiểu văn hóa miền Trung với nhịp độ thoải mái. Giá bao gồm xe đưa đón, hướng dẫn viên, vé tham quan theo lịch trình và nước uống; chi phí ăn tối, mua sắm cá nhân không nằm trong giá niêm yết.','15:00 Đón tại resort\n15:30 Tham quan Ngũ Hành Sơn\n17:00 Đến phố cổ Hội An\n18:00 Dùng bữa tối tự túc\n19:00 Dạo phố và thả hoa đăng\n21:00 Khởi hành về resort',6,1290000,1,'Sảnh chính resort',15.880058,108.338047,'Mang giày thoải mái; trẻ em phải đi cùng người lớn.','Bảo hiểm du lịch nội địa tối đa 100.000.000 VNĐ/người.'),
('50000000-0000-0000-0000-000000000002','BANA-DAY','Bà Nà Hills trọn ngày','Tour Bà Nà Hills trọn ngày mang đến trải nghiệm kết hợp cảnh quan núi cao, kiến trúc giải trí và hệ thống cáp treo nổi tiếng. Khách khởi hành từ resort vào buổi sáng, làm thủ tục cáp treo và tham quan Cầu Vàng trước thời điểm đông khách nhất có thể. Lịch trình tiếp tục qua vườn hoa, hầm rượu, khu làng Pháp và các điểm ngắm cảnh theo điều kiện vận hành thực tế. Bữa trưa buffet được bố trí tại nhà hàng trong khu du lịch, sau đó khách có thời gian tự do trải nghiệm trò chơi hoặc chụp ảnh. Hướng dẫn viên sẽ thông báo rõ điểm tập trung và giờ quay lại để bảo đảm đoàn khởi hành đúng kế hoạch. Giá tour bao gồm xe đưa đón, vé cáp treo, buffet trưa, hướng dẫn viên và nước uống. Một số trò chơi đặc biệt, bảo tàng sáp và chi phí cá nhân có thể không nằm trong gói.','07:30 Đón tại resort\n08:45 Đi cáp treo lên Bà Nà\n09:30 Tham quan Cầu Vàng\n11:00 Khám phá vườn hoa và làng Pháp\n12:30 Ăn buffet trưa\n14:00 Vui chơi tại Fantasy Park\n16:30 Khởi hành về resort',9,2450000,1,'Sảnh chính resort',15.995300,107.996200,'Chuẩn bị áo khoác nhẹ và thuốc cá nhân.','Bảo hiểm tour theo quy định của nhà tổ chức.'),
('50000000-0000-0000-0000-000000000003','SONTRA','Bình minh Sơn Trà','Chuyến Bình minh Sơn Trà khởi hành sớm để khách đón những tia nắng đầu ngày trên bán đảo và quan sát thành phố từ độ cao thoáng đãng. Xe đưa đoàn từ resort đến khu vực Đỉnh Bàn Cờ hoặc điểm ngắm cảnh thay thế tùy tình hình thời tiết và quy định giao thông. Sau thời gian chụp ảnh, hướng dẫn viên dẫn đoàn tham quan chùa Linh Ứng, giới thiệu cảnh quan tự nhiên, đời sống văn hóa địa phương và những nguyên tắc bảo vệ hệ sinh thái Sơn Trà. Khách được phục vụ bữa sáng nhẹ và nước uống trước khi trở về resort. Tour có thời lượng vừa phải nhưng đi qua đường dốc và một số khu vực nhiều gió, phù hợp với khách có sức khỏe ổn định. Giá gồm xe đưa đón, hướng dẫn viên, bữa sáng nhẹ và bảo hiểm. Lịch trình có thể thay đổi để bảo đảm an toàn khi mưa lớn, sương mù hoặc có cảnh báo từ cơ quan chức năng.','04:45 Đón tại resort\n05:30 Đón bình minh tại Đỉnh Bàn Cờ\n06:30 Dùng bữa sáng nhẹ\n07:30 Tham quan chùa Linh Ứng\n09:00 Ngắm cảnh bán đảo Sơn Trà\n10:00 Về resort',5,1200000,1,'Sảnh chính resort',16.106000,108.277000,'Tuân thủ hướng dẫn tại khu vực có động vật hoang dã.','Bảo hiểm tai nạn du lịch cơ bản.');

-- Ảnh tour lấy từ Wikimedia Commons (giấy phép mở, đúng địa danh), bản thumbnail 1280px.
INSERT INTO anh_tour (tour_id, image_url, caption, sort_order) VALUES
('50000000-0000-0000-0000-000000000001','https://thumb.wikimedia.org/wikipedia/commons/thumb/7/73/Lanterns_in_Hoi_An_%2840542858941%29.jpg/1280px-Lanterns_in_Hoi_An_%2840542858941%29.jpg','Đèn lồng phố cổ Hội An về đêm',0),
('50000000-0000-0000-0000-000000000001','https://thumb.wikimedia.org/wikipedia/commons/thumb/0/02/H%E1%BB%99i_An%2C_Ch%C3%B9a_C%E1%BA%A7u%2C_2020-01_CN-01.jpg/1280px-H%E1%BB%99i_An%2C_Ch%C3%B9a_C%E1%BA%A7u%2C_2020-01_CN-01.jpg','Chùa Cầu – biểu tượng phố cổ Hội An',1),
('50000000-0000-0000-0000-000000000002','https://thumb.wikimedia.org/wikipedia/commons/thumb/a/a5/The_Golden_Bridge%2C_Ba_Na_Hills%2C_Vietnam.jpg/1280px-The_Golden_Bridge%2C_Ba_Na_Hills%2C_Vietnam.jpg','Cầu Vàng Bà Nà Hills',0),
('50000000-0000-0000-0000-000000000002','https://thumb.wikimedia.org/wikipedia/commons/thumb/2/2e/Ba_Na_Hills_French_Village.jpg/1280px-Ba_Na_Hills_French_Village.jpg','Làng Pháp trên đỉnh Bà Nà',1),
('50000000-0000-0000-0000-000000000003','https://thumb.wikimedia.org/wikipedia/commons/thumb/f/fe/Son-Tra-Peninsula_Da-Nang_Vietnam_Linh-Ung-Pagoda-01.jpg/1280px-Son-Tra-Peninsula_Da-Nang_Vietnam_Linh-Ung-Pagoda-01.jpg','Chùa Linh Ứng trên bán đảo Sơn Trà',0),
('50000000-0000-0000-0000-000000000003','https://thumb.wikimedia.org/wikipedia/commons/thumb/d/dd/Son-Tra-Peninsula_Da-Nang_Vietnam_Statue-of-the-Bodhisattva-of-Mercy-01.jpg/1280px-Son-Tra-Peninsula_Da-Nang_Vietnam_Statue-of-the-Bodhisattva-of-Mercy-01.jpg','Tượng Quán Thế Âm hướng ra biển Sơn Trà',1);


INSERT INTO tour (id, code, name, description, itinerary, duration_hours, price_per_person, min_participants, meeting_point, latitude, longitude, safety_warning, insurance_info) VALUES
('50000000-0000-0000-0000-000000000004','CULAOCHAM-DAY','Cù Lao Chàm và trải nghiệm lặn ngắm san hô','Hành trình Cù Lao Chàm đưa du khách rời phố biển để khám phá khu dự trữ sinh quyển thế giới với làn nước trong, bãi cát yên bình và hệ sinh thái biển phong phú. Xe đón đoàn tại resort, di chuyển đến bến Cửa Đại rồi đi ca nô cao tốc ra đảo. Sau phần hướng dẫn an toàn, khách được trang bị áo phao, kính lặn và tham gia ngắm san hô tại khu vực được cấp phép. Buổi trưa phục vụ thực đơn hải sản địa phương, có lựa chọn món chay khi đăng ký trước. Buổi chiều, đoàn tham quan làng chài, giếng cổ và chùa Hải Tạng trước khi trở về đất liền. Giá đã gồm xe, ca nô, vé tham quan, thiết bị lặn, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm chi phí cá nhân.','06:30 Đón tại resort\n08:00 Ca nô ra đảo\n09:30 Lặn ngắm san hô\n12:00 Ăn trưa\n13:30 Tham quan làng chài\n16:30 Về resort',10,1950000,1,'Sảnh chính resort',15.970000,108.517500,'Bắt buộc mặc áo phao, không chạm hoặc giẫm lên san hô; tour có thể đổi lịch khi biển động.','Bảo hiểm du lịch và hoạt động trên biển tối đa 150.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000005','MYSON-HERITAGE','Thánh địa Mỹ Sơn và văn hóa Chăm Pa','Tour Thánh địa Mỹ Sơn là chuyến đi dành cho du khách muốn tìm hiểu chiều sâu lịch sử và nghệ thuật kiến trúc Chăm Pa tại miền Trung. Từ resort, đoàn di chuyển qua vùng quê Quảng Nam, nghe hướng dẫn viên giới thiệu về vương quốc Chăm Pa, tín ngưỡng Ấn Độ giáo và kỹ thuật xây tháp bằng gạch nung. Tại khu di sản, khách tham quan các nhóm đền tháp tiêu biểu, bảo tàng trưng bày hiện vật và xem chương trình múa Chăm theo lịch biểu diễn. Bữa trưa được phục vụ tại nhà hàng địa phương với món ăn đặc trưng xứ Quảng. Trên đường về, đoàn dừng tại làng nghề truyền thống để tìm hiểu đời sống cư dân. Giá gồm xe, vé vào cổng, xe điện nội khu, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm mua sắm cá nhân.','07:00 Đón tại resort → 08:45 Đến Mỹ Sơn → 09:00 Tham quan đền tháp → 11:00 Xem múa Chăm → 12:00 Ăn trưa → 15:00 Về resort',8,1450000,2,'Sảnh chính resort',15.776400,108.124200,'Khu di tích nắng và ít bóng râm; mang mũ, nước uống, giày mềm và không trèo lên công trình cổ.','Bảo hiểm du lịch nội địa tối đa 70.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000006','HUE-IMPERIAL','Cố đô Huế và di sản bên sông Hương','Chuyến tham quan Cố đô Huế đưa khách đi qua đèo Hải Vân để cảm nhận sự chuyển tiếp giữa Đà Nẵng và vùng đất kinh kỳ. Điểm dừng đầu tiên là Đại Nội, nơi hướng dẫn viên kể câu chuyện triều Nguyễn qua Ngọ Môn, điện Thái Hòa và các công trình còn được bảo tồn. Sau bữa trưa với thực đơn món Huế, đoàn ghé chùa Thiên Mụ bên sông Hương, tiếp tục tham quan lăng Khải Định với nghệ thuật khảm sành đặc sắc. Lịch trình được bố trí cân bằng giữa thuyết minh và thời gian chụp ảnh, phù hợp với gia đình và khách yêu lịch sử. Giá gồm xe máy lạnh, vé tham quan theo chương trình, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm đồ uống riêng, trang phục cung đình và chi phí cá nhân.','06:30 Đón tại resort → 08:30 Qua đèo Hải Vân → 10:00 Đại Nội → 12:30 Ăn trưa → 14:00 Chùa Thiên Mụ → 15:30 Lăng Khải Định → 19:00 Về resort',12,2250000,2,'Sảnh chính resort',16.463700,107.590900,'Mặc trang phục lịch sự tại di tích và nơi thờ tự; chuẩn bị thuốc chống say xe nếu cần.','Bảo hiểm du lịch nội địa tối đa 100.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000007','CAMTHANH-ECO','Rừng dừa Cẩm Thanh và làng quê Hội An','Tour sinh thái Cẩm Thanh mang đến một ngày nhẹ nhàng giữa miền sông nước, phù hợp cho gia đình có trẻ nhỏ và nhóm bạn muốn trải nghiệm văn hóa địa phương. Sau khi rời resort, đoàn đến làng dừa ven Hội An, nghe giới thiệu về lịch sử vùng đất và cách người dân sử dụng cây dừa nước trong đời sống. Khách lên thuyền thúng cùng người chèo bản địa, len qua những lạch dừa xanh, xem biểu diễn quay thúng ở khu vực an toàn và thử giăng lưới bắt cá. Tiếp đó, đoàn tham gia lớp nấu ăn ngắn với các món Quảng Nam, dùng bữa trưa từ thành phẩm và nghỉ ngơi trong khu vườn. Giá bao gồm xe đưa đón, thuyền thúng, lớp nấu ăn, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm tiền thưởng tự nguyện.','08:00 Đón tại resort → 09:00 Đến Cẩm Thanh → 09:30 Đi thuyền thúng → 11:00 Lớp nấu ăn → 12:30 Ăn trưa → 14:30 Về resort',7,1250000,2,'Sảnh chính resort',15.880100,108.367500,'Luôn mặc áo phao trên thuyền thúng; trẻ em phải ngồi cùng người lớn và không đứng lên khi thuyền di chuyển.','Bảo hiểm du lịch nội địa tối đa 50.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000008','THANTAI-SPRING','Công viên suối khoáng nóng Núi Thần Tài','Hành trình Núi Thần Tài dành cho du khách muốn thư giãn giữa không gian núi rừng Bà Nà mà vẫn có nhiều hoạt động phù hợp cho mọi lứa tuổi. Xe đón tại resort vào buổi sáng và đưa đoàn đến khu công viên suối khoáng. Khách được hướng dẫn thay trang phục, bảo quản tư trang rồi trải nghiệm hồ khoáng nóng tự nhiên, dòng sông lười và khu vui chơi dưới nước. Sau bữa trưa buffet, đoàn có thời gian tham quan đền Thần Tài, vườn cây nhiệt đới hoặc đăng ký thêm dịch vụ tắm bùn tại chỗ. Hướng dẫn viên bố trí giờ tập trung rõ ràng để cả đoàn trở về đúng kế hoạch. Giá gồm xe, vé vào cổng tiêu chuẩn, buffet trưa, nước uống, hướng dẫn viên và bảo hiểm; các gói spa, tắm bùn riêng và thuê đồ không nằm trong giá.','08:00 Đón tại resort → 09:15 Đến Núi Thần Tài → 09:30 Tắm khoáng và vui chơi → 12:00 Buffet → 14:00 Tham quan tự do → 16:30 Về resort',9,1650000,2,'Sảnh chính resort',15.967800,107.998700,'Tuân thủ quy định hồ bơi; người có bệnh tim mạch hoặc huyết áp cần hỏi ý kiến bác sĩ trước khi tắm nóng.','Bảo hiểm du lịch nội địa tối đa 70.000.000 VNĐ/người/vụ.');

-- Mọi tour đều nhận khách đi một mình. Lịch trình lưu mỗi chặng trên một dòng.
UPDATE tour
SET min_participants = 1,
    itinerary = CASE id
        WHEN '50000000-0000-0000-0000-000000000004' THEN '06:30 Đón tại resort\n08:00 Ca nô ra đảo\n09:30 Lặn ngắm san hô\n12:00 Ăn trưa\n13:30 Tham quan làng chài\n16:30 Về resort'
        WHEN '50000000-0000-0000-0000-000000000005' THEN '07:00 Đón tại resort\n08:45 Đến Mỹ Sơn\n09:00 Tham quan đền tháp\n11:00 Xem múa Chăm\n12:00 Ăn trưa\n15:00 Về resort'
        WHEN '50000000-0000-0000-0000-000000000006' THEN '06:30 Đón tại resort\n08:30 Qua đèo Hải Vân\n10:00 Tham quan Đại Nội\n12:30 Ăn trưa\n14:00 Tham quan chùa Thiên Mụ\n15:30 Tham quan lăng Khải Định\n19:00 Về resort'
        WHEN '50000000-0000-0000-0000-000000000007' THEN '08:00 Đón tại resort\n09:00 Đến Cẩm Thanh\n09:30 Đi thuyền thúng\n11:00 Tham gia lớp nấu ăn\n12:30 Ăn trưa\n14:30 Về resort'
        WHEN '50000000-0000-0000-0000-000000000008' THEN '08:00 Đón tại resort\n09:15 Đến Núi Thần Tài\n09:30 Tắm khoáng và vui chơi\n12:00 Ăn buffet trưa\n14:00 Tham quan tự do\n16:30 Về resort'
        ELSE itinerary
    END;

INSERT INTO anh_tour (tour_id, image_url, caption, sort_order) VALUES
('50000000-0000-0000-0000-000000000004','https://thumb.wikimedia.org/wikipedia/commons/thumb/5/58/Cu_Lao_Cham_Marine_Park%2C_Vietnam.jpg/1280px-Cu_Lao_Cham_Marine_Park%2C_Vietnam.jpg','Khu bảo tồn biển Cù Lao Chàm',0),
('50000000-0000-0000-0000-000000000004','https://thumb.wikimedia.org/wikipedia/commons/thumb/f/fd/Cham_Island_Vietnam.jpg/1280px-Cham_Island_Vietnam.jpg','Bãi biển trên đảo Cù Lao Chàm',1),
('50000000-0000-0000-0000-000000000005','https://thumb.wikimedia.org/wikipedia/commons/thumb/8/89/M%E1%BB%B9_S%C6%A1n_sanctuary_group_A.jpg/1280px-M%E1%BB%B9_S%C6%A1n_sanctuary_group_A.jpg','Khu đền tháp nhóm A – Thánh địa Mỹ Sơn',0),
('50000000-0000-0000-0000-000000000005','https://thumb.wikimedia.org/wikipedia/commons/thumb/7/7d/My_Son_Sanctuary_Vietnam_06.jpg/1280px-My_Son_Sanctuary_Vietnam_06.jpg','Kiến trúc gạch nung Chăm Pa tại Mỹ Sơn',1),
('50000000-0000-0000-0000-000000000006','https://thumb.wikimedia.org/wikipedia/commons/thumb/7/7b/Vietnam%2C_Hue%2C_Imperial_City_of_Hue%2C_Gate.jpg/1280px-Vietnam%2C_Hue%2C_Imperial_City_of_Hue%2C_Gate.jpg','Cổng Đại Nội – Hoàng thành Huế',0),
('50000000-0000-0000-0000-000000000006','https://thumb.wikimedia.org/wikipedia/commons/thumb/e/e7/Hue_Vietnam_Thien-Mu-Temple-and-Pagoda-01.jpg/1280px-Hue_Vietnam_Thien-Mu-Temple-and-Pagoda-01.jpg','Chùa Thiên Mụ bên sông Hương',1),
('50000000-0000-0000-0000-000000000006','https://thumb.wikimedia.org/wikipedia/commons/thumb/6/6b/Hu%E1%BA%BF_%282024%29_-_Mausoleum_of_Emperor_Kh%E1%BA%A3i_%C4%90%E1%BB%8Bnh_-_exterior_-_img_01.jpg/1280px-Hu%E1%BA%BF_%282024%29_-_Mausoleum_of_Emperor_Kh%E1%BA%A3i_%C4%90%E1%BB%8Bnh_-_exterior_-_img_01.jpg','Lăng Khải Định',2),
('50000000-0000-0000-0000-000000000007','https://thumb.wikimedia.org/wikipedia/commons/thumb/7/72/Thuy%E1%BB%81n_th%C3%BAng%2C_Hoi_An.jpg/1280px-Thuy%E1%BB%81n_th%C3%BAng%2C_Hoi_An.jpg','Thuyền thúng trên sông nước Hội An',0),
('50000000-0000-0000-0000-000000000007','https://thumb.wikimedia.org/wikipedia/commons/thumb/8/82/Basket_Boat_and_the_Bamboo_forest_%28Unsplash%29.jpg/1280px-Basket_Boat_and_the_Bamboo_forest_%28Unsplash%29.jpg','Trải nghiệm chèo thuyền thúng',1),
('50000000-0000-0000-0000-000000000008','https://thumb.wikimedia.org/wikipedia/commons/thumb/f/f8/CVKSN_N%C3%BAi_Th%E1%BA%A7n_T%C3%A0i.jpg/1280px-CVKSN_N%C3%BAi_Th%E1%BA%A7n_T%C3%A0i.jpg','Công viên suối khoáng nóng Núi Thần Tài',0);


-- Bổ sung 5 tour vùng Đà Nẵng – Quảng Nam – Thừa Thiên Huế, mỗi tour 2 ảnh và 2 lịch khởi hành.
INSERT INTO tour (id, code, name, description, itinerary, duration_hours, price_per_person, min_participants, meeting_point, latitude, longitude, safety_warning, insurance_info) VALUES
('50000000-0000-0000-0000-000000000009','DANANG-CITY','Khám phá thành phố Đà Nẵng','Tour khám phá thành phố Đà Nẵng là lựa chọn nhẹ nhàng cho buổi chiều, phù hợp với khách muốn nắm được diện mạo đô thị bên sông Hàn mà không phải di chuyển xa. Xe đón đoàn tại sảnh resort và đưa khách đến Bảo tàng Điêu khắc Chăm, nơi lưu giữ bộ sưu tập hiện vật Chăm Pa lớn nhất Việt Nam. Hướng dẫn viên giới thiệu quá trình hình thành thành phố, câu chuyện của những cây cầu bắc qua sông Hàn và nếp sống của cư dân địa phương. Đoàn tiếp tục ghé chợ Hàn để khách tìm hiểu đặc sản miền Trung và mua quà lưu niệm với thời gian tự do hợp lý. Buổi tối, khách dạo bộ khu vực Cầu Tình Yêu, tượng Cá chép hóa rồng và ngắm hệ thống chiếu sáng dọc hai bờ sông. Giá tour bao gồm xe đưa đón, hướng dẫn viên, vé vào bảo tàng, nước uống và bảo hiểm; bữa tối, đồ uống riêng và chi phí mua sắm không nằm trong giá niêm yết.','15:00 Đón tại resort\n15:30 Tham quan Bảo tàng Điêu khắc Chăm\n16:30 Dạo chợ Hàn\n18:00 Cầu Tình Yêu và tượng Cá chép hóa rồng\n19:00 Dùng bữa tối tự túc\n20:30 Về resort',6,550000,1,'Sảnh chính resort',16.061100,108.227700,'Giữ gìn tư trang nơi đông người; không tách đoàn khi chưa báo hướng dẫn viên.','Bảo hiểm du lịch nội địa tối đa 50.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000010','HAIVAN-LANGCO','Đèo Hải Vân và làng chài Lăng Cô','Hành trình Hải Vân – Lăng Cô đưa khách đi trên một trong những cung đường ven biển đẹp nhất Việt Nam, nơi núi đổ thẳng xuống biển và tầm nhìn thay đổi liên tục theo từng khúc cua. Xe khởi hành từ resort vào buổi sáng, lên đỉnh đèo Hải Vân để khách dừng chân chụp ảnh và nghe giới thiệu về Hải Vân Quan cùng vai trò phòng thủ của cửa ải này trong lịch sử. Rời đèo, đoàn xuống phía bắc để ngắm đầm Lập An với khung cảnh núi nước yên bình vào thời điểm thủy triều thấp. Bữa trưa được phục vụ tại nhà hàng hải sản ven đầm với thực đơn địa phương. Buổi chiều, khách dạo làng chài Lăng Cô, tìm hiểu nghề nuôi hàu, đánh bắt gần bờ và có thời gian tắm biển tại bãi cát dài. Giá tour gồm xe máy lạnh, hướng dẫn viên, vé tham quan Hải Vân Quan, bữa trưa, nước uống và bảo hiểm; không gồm chi phí cá nhân và đồ uống riêng.','07:30 Đón tại resort\n08:30 Dừng chân đỉnh đèo Hải Vân\n09:30 Tham quan Hải Vân Quan\n11:00 Ngắm đầm Lập An\n12:00 Ăn trưa hải sản tại Lăng Cô\n14:00 Dạo làng chài và bãi biển\n15:30 Về resort',8,850000,1,'Sảnh chính resort',16.198600,108.129700,'Đường đèo nhiều khúc cua gấp, khách say xe nên chuẩn bị thuốc; không đứng sát mép vực khi chụp ảnh.','Bảo hiểm du lịch nội địa tối đa 100.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000011','TRAQUE-BIKE','Đạp xe làng rau Trà Quế và làng gốm Thanh Hà','Tour đạp xe làng quê Hội An dành cho khách muốn vận động nhẹ và tiếp xúc trực tiếp với đời sống nông nghiệp, thủ công của vùng đất Quảng Nam. Sau khi rời resort, đoàn nhận xe đạp tại làng rau Trà Quế, nơi người dân canh tác hữu cơ với rong vớt từ sông làm phân bón suốt hàng trăm năm. Khách được mặc áo nông dân, học cuốc đất, gieo hạt và tưới rau bằng đôi thùng gánh truyền thống dưới sự hướng dẫn của chủ vườn. Chặng tiếp theo là quãng đạp xe thong thả men theo đường làng sang làng gốm Thanh Hà, nơi khách tự tay nặn gốm trên bàn xoay và mang sản phẩm về làm kỷ niệm. Bữa trưa phục vụ món Quảng nấu từ rau Trà Quế ngay tại vườn. Giá tour gồm xe đưa đón, xe đạp và mũ bảo hiểm, phí trải nghiệm tại hai làng nghề, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm.','07:30 Đón tại resort\n08:15 Nhận xe đạp tại làng rau Trà Quế\n08:45 Trải nghiệm làm vườn cùng nông dân\n10:00 Đạp xe sang làng gốm Thanh Hà\n11:00 Tự tay nặn gốm trên bàn xoay\n12:00 Ăn trưa món Quảng tại vườn\n13:30 Về resort',6,690000,1,'Sảnh chính resort',15.906700,108.316900,'Đội mũ bảo hiểm toàn chặng; trẻ dưới 12 tuổi đi cùng người lớn và luôn giữ đúng đội hình đoàn.','Bảo hiểm du lịch nội địa tối đa 50.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000012','BACHMA-TREK','Trekking Vườn quốc gia Bạch Mã','Chuyến trekking Bạch Mã là lựa chọn dành cho khách ưa vận động, muốn đổi không khí biển lấy rừng nguyên sinh mát lạnh ở độ cao hơn một nghìn mét. Đoàn rời resort từ sớm, làm thủ tục tại cổng vườn quốc gia rồi theo xe chuyên dụng lên các điểm xuất phát đường mòn. Hướng dẫn viên dẫn khách đi tuyến Trĩ Sao, giới thiệu hệ động thực vật đặc hữu, cách nhận biết dấu vết thú rừng và nguyên tắc không để lại rác trong vườn quốc gia. Điểm nhấn của hành trình là thác Đỗ Quyên đổ từ vách đá cao, nơi đoàn nghỉ chân, chụp ảnh và dùng bữa trưa dã ngoại. Buổi chiều, khách lên Hải Vọng Đài để nhìn bao quát đầm Cầu Hai, dãy Trường Sơn và vùng ven biển phía nam Huế trước khi xuống núi. Giá tour gồm xe, vé vào vườn quốc gia, xe trung chuyển nội khu, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm.','05:30 Đón tại resort\n07:30 Làm thủ tục tại cổng vườn quốc gia\n08:00 Trekking đường mòn Trĩ Sao\n10:00 Chinh phục thác Đỗ Quyên\n12:00 Ăn trưa dã ngoại\n13:30 Lên Hải Vọng Đài ngắm toàn cảnh\n15:00 Xuống núi\n16:30 Về resort',11,1250000,1,'Sảnh chính resort',16.197800,107.850600,'Đường mòn trơn và nhiều bậc đá; bắt buộc đi giày thể thao có độ bám, không tự tách đoàn. Khách có bệnh tim mạch, xương khớp hoặc phụ nữ mang thai không nên tham gia.','Bảo hiểm du lịch và hoạt động dã ngoại tối đa 150.000.000 VNĐ/người/vụ.'),
('50000000-0000-0000-0000-000000000013','TAMTHANH-MURAL','Làng bích họa Tam Thanh và biển Tam Thanh','Tour làng bích họa Tam Thanh đưa khách về vùng biển phía nam Quảng Nam, nơi một làng chài bình thường trở thành điểm đến nhờ dự án nghệ thuật cộng đồng. Xe đón đoàn tại resort và di chuyển dọc tuyến đường ven biển, hướng dẫn viên giới thiệu bối cảnh ra đời của làng bích họa cùng sự thay đổi trong sinh kế người dân sau khi du lịch phát triển. Tại làng, khách đi bộ qua những con hẻm nhỏ với hàng trăm bức tranh tường vẽ chân dung ngư dân, thuyền thúng và sinh hoạt thường ngày. Điểm dừng tiếp theo là Con đường thuyền thúng, nơi hàng trăm chiếc thúng được trang trí thành tác phẩm sắp đặt ngoài trời. Sau bữa trưa hải sản ven biển, khách có thời gian nghỉ ngơi và tắm tại bãi Tam Thanh còn khá hoang sơ, rồi ghé chợ quê mua đặc sản trước khi về. Giá tour gồm xe, hướng dẫn viên, bữa trưa, nước uống và bảo hiểm; không gồm ghế tắm nắng, đồ uống riêng và chi phí mua sắm.','08:00 Đón tại resort\n09:30 Tham quan làng bích họa Tam Thanh\n10:30 Dạo Con đường thuyền thúng\n11:30 Ăn trưa hải sản ven biển\n13:30 Nghỉ ngơi và tắm biển Tam Thanh\n15:00 Ghé chợ quê mua đặc sản\n16:30 Về resort',8,760000,1,'Sảnh chính resort',15.503900,108.502800,'Bãi biển chưa có đội cứu hộ thường trực; chỉ tắm trong khu vực hướng dẫn viên chỉ định và không bơi ra xa bờ.','Bảo hiểm du lịch nội địa tối đa 70.000.000 VNĐ/người/vụ.');

INSERT INTO anh_tour (tour_id, image_url, caption, sort_order) VALUES
('50000000-0000-0000-0000-000000000009','https://images.unsplash.com/photo-1540611025311-01df3cef54b5?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — thành phố bên sông lên đèn',0),
('50000000-0000-0000-0000-000000000009','https://images.unsplash.com/photo-1602526212974-0a85a0c1ca9c?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — không gian ven sông về đêm',1),
('50000000-0000-0000-0000-000000000010','https://images.unsplash.com/photo-1559592413-7cec4d0cae2b?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — cung đường ven biển miền Trung',0),
('50000000-0000-0000-0000-000000000010','https://images.unsplash.com/photo-1530053969600-caed2596d242?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — vịnh biển nhìn từ trên cao',1),
('50000000-0000-0000-0000-000000000011','https://images.unsplash.com/photo-1510414842594-a61c69b5ae57?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — đường làng xanh mát',0),
('50000000-0000-0000-0000-000000000011','https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — khung cảnh làng quê',1),
('50000000-0000-0000-0000-000000000012','https://images.unsplash.com/photo-1569511166187-97eb6e387e19?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — thiên nhiên núi rừng',0),
('50000000-0000-0000-0000-000000000012','https://images.unsplash.com/photo-1528181304800-259b08848526?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — điểm dừng chân giữa thiên nhiên',1),
('50000000-0000-0000-0000-000000000013','https://images.unsplash.com/photo-1544551763-46a013bb70d5?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — bãi biển miền Trung',0),
('50000000-0000-0000-0000-000000000013','https://images.unsplash.com/photo-1563492065599-3520f775eeed?auto=format&fit=crop&w=1200&q=80','Ảnh minh hoạ — nghệ thuật trang trí ngoài trời',1);


-- =====================================================================
-- DEMO MỞ RỘNG — PHẦN 1: tài khoản hướng dẫn viên / khách, lịch khởi hành tour
-- Sinh bằng script; mọi số liệu tự đối soát ở khối "KIỂM TRA" cuối file (cột invalid_* phải = 0).
-- Mỗi tour có đủ trạng thái: COMPLETED ×2 (có đánh giá), DEPARTED, SCHEDULED có khách, FULL,
-- SCHEDULED còn trống, CANCELLED. Lịch quá khứ không để SCHEDULED/FULL để job tự đóng điểm danh không sửa dữ liệu.
-- =====================================================================
INSERT INTO nguoi_dung (id, email, password_hash, full_name, phone, status, email_verified_at, created_at) VALUES
('10000000-0000-0000-0000-000000000021', 'guide.lan@phucnguyenresort.vn', @demo_password, 'Trần Thị Lan', '0901000021', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000022', 'guide.phong@phucnguyenresort.vn', @demo_password, 'Nguyễn Văn Phong', '0901000022', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000023', 'guide.mai@phucnguyenresort.vn', @demo_password, 'Lê Hoàng Mai', '0901000023', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000024', 'guide.son@phucnguyenresort.vn', @demo_password, 'Phạm Thanh Sơn', '0901000024', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000025', 'guide.nhu@phucnguyenresort.vn', @demo_password, 'Đỗ Quỳnh Như', '0901000025', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000031', 'ducminh@phucnguyen.vn', @demo_password, 'Phạm Đức Minh', '0912000031', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000032', 'thutrang@phucnguyen.vn', @demo_password, 'Lê Thu Trang', '0912000032', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000033', 'quochuy@phucnguyen.vn', @demo_password, 'Hoàng Quốc Huy', '0912000033', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000034', 'ngocanh@phucnguyen.vn', @demo_password, 'Vũ Ngọc Ánh', '0912000034', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000035', 'thanhtam@phucnguyen.vn', @demo_password, 'Bùi Thanh Tâm', '0912000035', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000036', 'khanhlinh@phucnguyen.vn', @demo_password, 'Đặng Khánh Linh', '0912000036', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000037', 'giabao@phucnguyen.vn', @demo_password, 'Ngô Gia Bảo', '0912000037', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000038', 'sarah@phucnguyen.vn', @demo_password, 'Sarah Johnson', '0912000038', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000039', 'minjun@phucnguyen.vn', @demo_password, 'Kim Min-jun', '0912000039', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000040', 'myduyen@phucnguyen.vn', @demo_password, 'Trịnh Mỹ Duyên', '0912000040', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000041', 'hainam@phucnguyen.vn', @demo_password, 'Đoàn Hải Nam', '0912000041', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY),
('10000000-0000-0000-0000-000000000042', 'baochau@phucnguyen.vn', @demo_password, 'Lương Bảo Châu', '0912000042', 'ACTIVE', NOW() - INTERVAL 90 DAY, NOW() - INTERVAL 90 DAY);

INSERT INTO nguoi_dung_vai_tro (nguoi_dung_id, vai_tro_id)
SELECT '10000000-0000-0000-0000-000000000021', id FROM vai_tro WHERE code = 'TOUR_GUIDE'
UNION ALL SELECT '10000000-0000-0000-0000-000000000022', id FROM vai_tro WHERE code = 'TOUR_GUIDE'
UNION ALL SELECT '10000000-0000-0000-0000-000000000023', id FROM vai_tro WHERE code = 'TOUR_GUIDE'
UNION ALL SELECT '10000000-0000-0000-0000-000000000024', id FROM vai_tro WHERE code = 'TOUR_GUIDE'
UNION ALL SELECT '10000000-0000-0000-0000-000000000025', id FROM vai_tro WHERE code = 'TOUR_GUIDE'
UNION ALL SELECT '10000000-0000-0000-0000-000000000031', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000032', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000033', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000034', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000035', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000036', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000037', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000038', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000039', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000040', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000041', id FROM vai_tro WHERE code = 'GUEST'
UNION ALL SELECT '10000000-0000-0000-0000-000000000042', id FROM vai_tro WHERE code = 'GUEST';

INSERT INTO lich_khoi_hanh_tour (id, tour_id, departure_date, departure_time, capacity, booked_seats, guide_id, status, actual_departure_at, actual_completion_at) VALUES
('51000000-0000-0000-0001-000000000001', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL -19 DAY, '15:00', 16, 8, '10000000-0000-0000-0000-000000000021', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '15:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0001-000000000002', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL -5 DAY, '15:00', 14, 5, '10000000-0000-0000-0000-000000000022', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '15:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0001-000000000003', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL -2 DAY, '15:00', 12, 6, '10000000-0000-0000-0000-000000000023', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '15:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL 2 DAY, '15:00', 18, 0, '10000000-0000-0000-0000-000000000005', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0001-000000000005', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL 7 DAY, '15:00', 8, 8, '10000000-0000-0000-0000-000000000005', 'FULL', NULL, NULL),
('51000000-0000-0000-0001-000000000006', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL 11 DAY, '15:00', 15, 0, NULL, 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0001-000000000007', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL -11 DAY, '15:00', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0001-000000000008', '50000000-0000-0000-0000-000000000001', CURDATE() + INTERVAL -41 DAY, '15:00', 12, 3, '10000000-0000-0000-0000-000000000023', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -41 DAY, '15:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0002-000000000001', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL -20 DAY, '07:30', 16, 8, '10000000-0000-0000-0000-000000000022', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -20 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0002-000000000002', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL -6 DAY, '07:30', 14, 5, '10000000-0000-0000-0000-000000000023', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0002-000000000003', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL -3 DAY, '07:30', 12, 6, '10000000-0000-0000-0000-000000000024', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0002-000000000004', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL 3 DAY, '07:30', 16, 4, '10000000-0000-0000-0000-000000000005', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0002-000000000005', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL 8 DAY, '07:30', 8, 8, '10000000-0000-0000-0000-000000000021', 'FULL', NULL, NULL),
('51000000-0000-0000-0002-000000000006', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL 12 DAY, '07:30', 15, 0, '10000000-0000-0000-0000-000000000022', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0002-000000000007', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL -12 DAY, '07:30', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0002-000000000008', '50000000-0000-0000-0000-000000000002', CURDATE() + INTERVAL -42 DAY, '07:30', 12, 3, '10000000-0000-0000-0000-000000000024', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -42 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0003-000000000001', '50000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL -21 DAY, '04:45', 16, 8, '10000000-0000-0000-0000-000000000023', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '04:45:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0003-000000000002', '50000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL -7 DAY, '04:45', 14, 5, '10000000-0000-0000-0000-000000000024', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '04:45:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0003-000000000003', '50000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL -1 DAY, '04:45', 12, 6, '10000000-0000-0000-0000-000000000005', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '04:45:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0000-000000000003', '50000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL 1 DAY, '04:45', 12, 0, '10000000-0000-0000-0000-000000000005', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0003-000000000005', '50000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL 6 DAY, '04:45', 8, 8, '10000000-0000-0000-0000-000000000022', 'FULL', NULL, NULL),
('51000000-0000-0000-0003-000000000006', '50000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL 13 DAY, '04:45', 15, 0, NULL, 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0003-000000000007', '50000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL -10 DAY, '04:45', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0004-000000000001', '50000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL -22 DAY, '06:30', 16, 8, '10000000-0000-0000-0000-000000000024', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '06:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0004-000000000002', '50000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL -4 DAY, '06:30', 14, 5, '10000000-0000-0000-0000-000000000005', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '06:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0004-000000000003', '50000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL -2 DAY, '06:30', 12, 6, '10000000-0000-0000-0000-000000000021', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '06:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0004-000000000004', '50000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL 1 DAY, '06:30', 16, 4, '10000000-0000-0000-0000-000000000022', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0004-000000000005', '50000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL 7 DAY, '06:30', 8, 8, '10000000-0000-0000-0000-000000000023', 'FULL', NULL, NULL),
('51000000-0000-0000-0004-000000000006', '50000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL 10 DAY, '06:30', 15, 0, '10000000-0000-0000-0000-000000000024', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0004-000000000007', '50000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL -11 DAY, '06:30', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0005-000000000001', '50000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL -23 DAY, '07:00', 16, 8, '10000000-0000-0000-0000-000000000005', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '07:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0005-000000000002', '50000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL -5 DAY, '07:00', 14, 5, '10000000-0000-0000-0000-000000000021', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '07:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0005-000000000003', '50000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL -3 DAY, '07:00', 12, 6, '10000000-0000-0000-0000-000000000022', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '07:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0000-000000000005', '50000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL 5 DAY, '07:00', 20, 0, '10000000-0000-0000-0000-000000000005', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0005-000000000005', '50000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL 8 DAY, '07:00', 8, 8, '10000000-0000-0000-0000-000000000024', 'FULL', NULL, NULL),
('51000000-0000-0000-0005-000000000006', '50000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL 11 DAY, '07:00', 15, 0, NULL, 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0005-000000000007', '50000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL -12 DAY, '07:00', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0006-000000000001', '50000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL -18 DAY, '06:30', 16, 8, '10000000-0000-0000-0000-000000000021', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '06:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0006-000000000002', '50000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL -6 DAY, '06:30', 14, 5, '10000000-0000-0000-0000-000000000022', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '06:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0006-000000000003', '50000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL -1 DAY, '06:30', 12, 6, '10000000-0000-0000-0000-000000000023', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '06:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0006-000000000004', '50000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL 3 DAY, '06:30', 16, 4, '10000000-0000-0000-0000-000000000024', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0006-000000000005', '50000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL 6 DAY, '06:30', 8, 8, '10000000-0000-0000-0000-000000000005', 'FULL', NULL, NULL),
('51000000-0000-0000-0006-000000000006', '50000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL 12 DAY, '06:30', 15, 0, '10000000-0000-0000-0000-000000000021', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0006-000000000007', '50000000-0000-0000-0000-000000000006', CURDATE() + INTERVAL -10 DAY, '06:30', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0007-000000000001', '50000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL -19 DAY, '08:00', 16, 8, '10000000-0000-0000-0000-000000000022', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0007-000000000002', '50000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL -7 DAY, '08:00', 14, 5, '10000000-0000-0000-0000-000000000023', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0007-000000000003', '50000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL -2 DAY, '08:00', 12, 6, '10000000-0000-0000-0000-000000000024', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0007-000000000004', '50000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL 4 DAY, '08:00', 16, 4, '10000000-0000-0000-0000-000000000005', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0007-000000000005', '50000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL 7 DAY, '08:00', 8, 8, '10000000-0000-0000-0000-000000000021', 'FULL', NULL, NULL),
('51000000-0000-0000-0007-000000000006', '50000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL 13 DAY, '08:00', 15, 0, NULL, 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0007-000000000007', '50000000-0000-0000-0000-000000000007', CURDATE() + INTERVAL -11 DAY, '08:00', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0008-000000000001', '50000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL -20 DAY, '08:00', 16, 8, '10000000-0000-0000-0000-000000000023', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -20 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0008-000000000002', '50000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL -4 DAY, '08:00', 14, 5, '10000000-0000-0000-0000-000000000024', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0008-000000000003', '50000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL -3 DAY, '08:00', 12, 6, '10000000-0000-0000-0000-000000000005', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0008-000000000004', '50000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL 1 DAY, '08:00', 16, 4, '10000000-0000-0000-0000-000000000021', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0008-000000000005', '50000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL 8 DAY, '08:00', 8, 8, '10000000-0000-0000-0000-000000000022', 'FULL', NULL, NULL),
('51000000-0000-0000-0008-000000000006', '50000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL 10 DAY, '08:00', 15, 0, '10000000-0000-0000-0000-000000000023', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0008-000000000007', '50000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL -12 DAY, '08:00', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0009-000000000001', '50000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL -21 DAY, '15:00', 16, 8, '10000000-0000-0000-0000-000000000024', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '15:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0009-000000000002', '50000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL -5 DAY, '15:00', 14, 5, '10000000-0000-0000-0000-000000000005', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '15:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0009-000000000003', '50000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL -1 DAY, '15:00', 12, 5, '10000000-0000-0000-0000-000000000021', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0009-000000000004', '50000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL 2 DAY, '15:00', 16, 4, '10000000-0000-0000-0000-000000000022', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0009-000000000005', '50000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL 6 DAY, '15:00', 8, 8, '10000000-0000-0000-0000-000000000023', 'FULL', NULL, NULL),
('51000000-0000-0000-0009-000000000006', '50000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL 11 DAY, '15:00', 15, 0, NULL, 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0009-000000000007', '50000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL -10 DAY, '15:00', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0010-000000000001', '50000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL -22 DAY, '07:30', 16, 8, '10000000-0000-0000-0000-000000000005', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0010-000000000002', '50000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL -6 DAY, '07:30', 14, 5, '10000000-0000-0000-0000-000000000021', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0010-000000000003', '50000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL -2 DAY, '07:30', 12, 6, '10000000-0000-0000-0000-000000000022', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0010-000000000004', '50000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL 3 DAY, '07:30', 16, 4, '10000000-0000-0000-0000-000000000023', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0010-000000000005', '50000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL 7 DAY, '07:30', 8, 8, '10000000-0000-0000-0000-000000000024', 'FULL', NULL, NULL),
('51000000-0000-0000-0010-000000000006', '50000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL 12 DAY, '07:30', 15, 0, '10000000-0000-0000-0000-000000000005', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0010-000000000007', '50000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL -11 DAY, '07:30', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0011-000000000001', '50000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL -23 DAY, '07:30', 16, 8, '10000000-0000-0000-0000-000000000021', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0011-000000000002', '50000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL -7 DAY, '07:30', 14, 5, '10000000-0000-0000-0000-000000000022', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0011-000000000003', '50000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL -3 DAY, '07:30', 12, 6, '10000000-0000-0000-0000-000000000023', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '07:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0011-000000000004', '50000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL 4 DAY, '07:30', 16, 4, '10000000-0000-0000-0000-000000000024', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0011-000000000005', '50000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL 8 DAY, '07:30', 8, 8, '10000000-0000-0000-0000-000000000005', 'FULL', NULL, NULL),
('51000000-0000-0000-0011-000000000006', '50000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL 13 DAY, '07:30', 15, 0, NULL, 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0011-000000000007', '50000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL -12 DAY, '07:30', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0012-000000000001', '50000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL -18 DAY, '05:30', 16, 8, '10000000-0000-0000-0000-000000000022', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '05:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0012-000000000002', '50000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL -4 DAY, '05:30', 14, 5, '10000000-0000-0000-0000-000000000023', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '05:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0012-000000000003', '50000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL -1 DAY, '05:30', 12, 6, '10000000-0000-0000-0000-000000000024', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '05:30:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0012-000000000004', '50000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL 1 DAY, '05:30', 16, 4, '10000000-0000-0000-0000-000000000023', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0012-000000000005', '50000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL 6 DAY, '05:30', 8, 8, '10000000-0000-0000-0000-000000000021', 'FULL', NULL, NULL),
('51000000-0000-0000-0012-000000000006', '50000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL 10 DAY, '05:30', 15, 0, '10000000-0000-0000-0000-000000000022', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0012-000000000007', '50000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL -10 DAY, '05:30', 16, 0, NULL, 'CANCELLED', NULL, NULL),
('51000000-0000-0000-0013-000000000001', '50000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL -19 DAY, '08:00', 16, 8, '10000000-0000-0000-0000-000000000023', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0013-000000000002', '50000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL -5 DAY, '08:00', 14, 5, '10000000-0000-0000-0000-000000000024', 'COMPLETED', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0013-000000000003', '50000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL -2 DAY, '08:00', 12, 6, '10000000-0000-0000-0000-000000000005', 'DEPARTED', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '08:00:00') + INTERVAL 10 MINUTE, NULL),
('51000000-0000-0000-0013-000000000004', '50000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL 2 DAY, '08:00', 16, 4, '10000000-0000-0000-0000-000000000021', 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0013-000000000005', '50000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL 7 DAY, '08:00', 8, 8, '10000000-0000-0000-0000-000000000022', 'FULL', NULL, NULL),
('51000000-0000-0000-0013-000000000006', '50000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL 11 DAY, '08:00', 15, 0, NULL, 'SCHEDULED', NULL, NULL),
('51000000-0000-0000-0013-000000000007', '50000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL -11 DAY, '08:00', 16, 0, NULL, 'CANCELLED', NULL, NULL);

-- Giờ kết thúc thực tế = giờ khởi hành + thời lượng tour
UPDATE lich_khoi_hanh_tour l JOIN tour t ON t.id = l.tour_id
SET l.actual_completion_at = TIMESTAMP(l.departure_date, l.departure_time) + INTERVAL t.duration_hours HOUR
WHERE l.status = 'COMPLETED';

INSERT INTO dat_tour (id, booking_code, lich_khoi_hanh_id, nguoi_dung_id, dat_phong_id, contact_name, contact_email, contact_phone, num_participants, unit_price, charge_to_room, status, special_requests) VALUES
-- TOUR-DEMO-001: khách đang lưu trú ghi vào folio phòng (Charge to Room) — đã xác nhận, phí nằm trong folio.
-- TOUR-DEMO-002: thanh toán trước 100% qua SePay (thanh_toan PNDEMO0005).
('52000000-0000-0000-0000-000000000001','TOUR-DEMO-001','51000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-000000000006','30000000-0000-0000-0000-000000000003','Nguyễn Gia Hân','giahan@phucnguyen.vn','0912000001',2,1290000,1,'CONFIRMED','Có một khách ăn chay và cần suất ăn không có hải sản.'),
('52000000-0000-0000-0000-000000000002','TOUR-DEMO-002','51000000-0000-0000-0000-000000000003','10000000-0000-0000-0000-000000000007',NULL,'David Wilson','david@phucnguyen.vn','0912000002',2,1200000,0,'CONFIRMED','Cần hướng dẫn viên hỗ trợ giao tiếp bằng tiếng Anh.');

INSERT INTO so_khach (id, folio_number, dat_phong_id, status, opened_at, closed_at) VALUES
-- Mã folio = mã đơn đổi tiền tố BK- thành FO- (giống FolioServiceImpl.autoCreateFolioForCheckedInBooking)
('60000000-0000-0000-0000-000000000001','FO-DEMO-003','30000000-0000-0000-0000-000000000003','OPEN',NOW()-INTERVAL 1 DAY,NULL),
('60000000-0000-0000-0000-000000000002','FO-DEMO-004','30000000-0000-0000-0000-000000000004','OPEN',NOW()-INTERVAL 3 HOUR,NULL),
('60000000-0000-0000-0000-000000000003','FO-DEMO-005','30000000-0000-0000-0000-000000000005','CLOSED',NOW()-INTERVAL 8 DAY,NOW()-INTERVAL 5 DAY);

INSERT INTO giao_dich_so_khach (id, so_khach_id, transaction_type, direction, amount, description, source_ref_type, source_ref_id, business_date, posted_by) VALUES
-- FO-DEMO-003 (Gia Hân, DGV-T2): đã trả trước 100% tiền phòng; còn nợ room service + tour ghi vào phòng = 2.850.000
('62000000-0000-0000-0000-000000000001','60000000-0000-0000-0000-000000000001','ROOM','DEBIT',16200000,'Tiền phòng & Dịch vụ lưu trú','ROOM_NIGHT','30000000-0000-0000-0000-000000000003',CURDATE()-INTERVAL 1 DAY,'10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000002','60000000-0000-0000-0000-000000000001','PAYMENT','CREDIT',16200000,'Tiền cọc trước Check-in','PAYMENT','30000000-0000-0000-0000-000000000003',CURDATE()-INTERVAL 1 DAY,'10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000003','60000000-0000-0000-0000-000000000001','FNB','DEBIT',270000,'Dịch vụ ăn uống tại phòng (Room Service) - đơn KOT-DEMO-002','FOOD_ORDER','43000000-0000-0000-0000-000000000002',CURDATE(),'10000000-0000-0000-0000-000000000004'),
('62000000-0000-0000-0000-000000000004','60000000-0000-0000-0000-000000000001','TOUR','DEBIT',2580000,'Tour Hội An về đêm','TOUR_BOOKING','52000000-0000-0000-0000-000000000001',CURDATE()-INTERVAL 1 DAY,NULL),
-- FO-DEMO-004 (Trần Bảo Ngọc, DOV-T5): trả tiền phòng tại quầy; còn nợ room service KOT-DEMO-001 = 645.000
('62000000-0000-0000-0000-000000000005','60000000-0000-0000-0000-000000000002','ROOM','DEBIT',7020000,'Tiền phòng & Dịch vụ lưu trú','ROOM_NIGHT','30000000-0000-0000-0000-000000000004',CURDATE(),'10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000006','60000000-0000-0000-0000-000000000002','PAYMENT','CREDIT',7020000,'Tiền cọc trước Check-in','PAYMENT','30000000-0000-0000-0000-000000000004',CURDATE(),'10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000007','60000000-0000-0000-0000-000000000002','FNB','DEBIT',645000,'Dịch vụ ăn uống tại phòng (Room Service) - đơn KOT-DEMO-001','FOOD_ORDER','43000000-0000-0000-0000-000000000001',CURDATE(),'10000000-0000-0000-0000-000000000004'),
-- FO-DEMO-005 (David, đã trả phòng): dư nợ 0, đã đóng
('62000000-0000-0000-0000-000000000008','60000000-0000-0000-0000-000000000003','ROOM','DEBIT',21060000,'Tiền phòng & Dịch vụ lưu trú','ROOM_NIGHT','30000000-0000-0000-0000-000000000005',CURDATE()-INTERVAL 8 DAY,'10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000009','60000000-0000-0000-0000-000000000003','PAYMENT','CREDIT',21060000,'Tiền cọc trước Check-in','PAYMENT','30000000-0000-0000-0000-000000000005',CURDATE()-INTERVAL 8 DAY,'10000000-0000-0000-0000-000000000003');

-- Thanh toán trước 100% (không nhận cọc). payment_code = nội dung chuyển khoản SePay (PN + 8 ký tự).
-- BK-DEMO-001 (PENDING) cố ý chưa có thanh toán: khách bấm "Thanh toán" trong "Đặt chỗ của tôi" để demo QR SePay.
INSERT INTO thanh_toan (id, payment_code, payment_scope, dat_phong_id, dat_tour_id, method, amount, status, gateway_txn_id, paid_at) VALUES
('61000000-0000-0000-0000-000000000001','PNDEMO0001','ROOM_PREPAID','30000000-0000-0000-0000-000000000002',NULL,'BANK_TRANSFER',21060000,'SUCCEEDED','SEPAY-DEMO-001',NOW()-INTERVAL 2 DAY),
('61000000-0000-0000-0000-000000000002','PNDEMO0002','ROOM_PREPAID','30000000-0000-0000-0000-000000000003',NULL,'BANK_TRANSFER',16200000,'SUCCEEDED','SEPAY-DEMO-002',NOW()-INTERVAL 7 DAY),
('61000000-0000-0000-0000-000000000003','PNDEMO0003','ROOM_PREPAID','30000000-0000-0000-0000-000000000005',NULL,'BANK_TRANSFER',21060000,'SUCCEEDED','SEPAY-DEMO-003',NOW()-INTERVAL 20 DAY),
('61000000-0000-0000-0000-000000000004','PNDEMO0004','ROOM_PREPAID','30000000-0000-0000-0000-000000000004',NULL,'CASH',7020000,'SUCCEEDED',NULL,NOW()-INTERVAL 4 HOUR),
('61000000-0000-0000-0000-000000000005','PNDEMO0005','TOUR_DIRECT',NULL,'52000000-0000-0000-0000-000000000002','BANK_TRANSFER',2400000,'SUCCEEDED','SEPAY-DEMO-005',NOW()-INTERVAL 1 DAY),
('61000000-0000-0000-0000-000000000006','PNDEMO0006','ROOM_PREPAID','30000000-0000-0000-0000-000000000007',NULL,'BANK_TRANSFER',16200000,'SUCCEEDED','SEPAY-DEMO-006',NOW()-INTERVAL 12 DAY),
('61000000-0000-0000-0000-000000000007','PNDEMO0007','ROOM_PREPAID','30000000-0000-0000-0000-000000000006',NULL,'BANK_TRANSFER',17280000,'FAILED',NULL,NULL);

-- ---------------------------------------------------------------------
-- Dữ liệu kèm theo của khách test UC05 (xem khối tài khoản ...11 – ...15 ở trên)
-- ---------------------------------------------------------------------
-- xoa.ok: hồ sơ định danh (không seed số CCCD mã hóa / ảnh vì cần khóa AES của ứng dụng) + 2 đồng ý đang hiệu lực
INSERT INTO ho_so_khach (id, nguoi_dung_id, id_type, date_of_birth, gender, nationality, permanent_address) VALUES
('64000000-0000-0000-0000-000000000011','10000000-0000-0000-0000-000000000011','CCCD','1990-05-12','MALE','Việt Nam','12 Lê Duẩn, Hải Châu, Đà Nẵng');

INSERT INTO dong_y_du_lieu (nguoi_dung_id, consent_type, policy_version, granted, granted_at, revoked_at) VALUES
('10000000-0000-0000-0000-000000000011','IDENTITY_DOCUMENT','2026.10',1,NOW()-INTERVAL 30 DAY,NULL),
('10000000-0000-0000-0000-000000000011','MARKETING','2026.10',1,NOW()-INTERVAL 30 DAY,NULL);

-- xoa.ok: folio đã quyết toán, thanh toán SePay còn JSON ngân hàng, đặt bàn + gọi món có ghi chú sức khỏe
INSERT INTO so_khach (id, folio_number, dat_phong_id, status, opened_at, closed_at) VALUES
('60000000-0000-0000-0000-000000000011','FO-DEMO-011','30000000-0000-0000-0000-000000000011','CLOSED',NOW()-INTERVAL 15 DAY,NOW()-INTERVAL 12 DAY);

INSERT INTO dat_ban (id, nguoi_dung_id, dat_phong_id, ban_an_id, reservation_date, slot_start, slot_end, party_size, contact_name, contact_phone, preferred_zone, status, note) VALUES
('42000000-0000-0000-0000-000000000011','10000000-0000-0000-0000-000000000011','30000000-0000-0000-0000-000000000011','41000000-0000-0000-0000-000000000002',CURDATE()-INTERVAL 14 DAY,'18:00','20:00',2,'Trương Thanh Bình','0912000011','Sảnh Chính','COMPLETED','Khách dị ứng đậu phộng');

INSERT INTO don_mon (id, order_code, order_type, dat_phong_id, ban_an_id, nguoi_dung_id, status, charge_to_room, total_amount, note, ordered_at, served_at, handled_by) VALUES
('43000000-0000-0000-0000-000000000011','KOT-DEMO-011','ROOM_SERVICE','30000000-0000-0000-0000-000000000011',NULL,'10000000-0000-0000-0000-000000000011','SERVED',0,180000,'Không hành, dị ứng tôm',NOW()-INTERVAL 13 DAY,NOW()-INTERVAL 13 DAY,'10000000-0000-0000-0000-000000000004');

-- xoa.chan.tour: tour CONFIRMED sắp khởi hành (2 người tham gia) -> giữ 2 ghế trên lịch khởi hành
INSERT INTO dat_tour (id, booking_code, lich_khoi_hanh_id, nguoi_dung_id, dat_phong_id, contact_name, contact_email, contact_phone, num_participants, unit_price, charge_to_room, status, special_requests)
SELECT '52000000-0000-0000-0000-000000000013','TOUR-DEMO-013','51000000-0000-0000-0000-000000000005','10000000-0000-0000-0000-000000000013',NULL,
       'Mai Quốc Việt','xoa.chan.tour@demo.phucnguyen.vn','0912000013',2,t.price_per_person,0,'CONFIRMED','Một khách bị say xe, xin ngồi ghế đầu'
FROM tour t WHERE t.id = '50000000-0000-0000-0000-000000000005';

INSERT INTO khach_tham_gia_tour (dat_tour_id, sort_order, full_name, phone, date_of_birth, is_booker) VALUES
('52000000-0000-0000-0000-000000000013',1,'Mai Quốc Việt','0912000013','1988-03-02',1),
('52000000-0000-0000-0000-000000000013',2,'Phan Ngọc Hà','0912000023','1991-11-20',0);

UPDATE lich_khoi_hanh_tour SET booked_seats = booked_seats + 2 WHERE id = '51000000-0000-0000-0000-000000000005';

INSERT INTO thanh_toan (id, payment_code, payment_scope, dat_phong_id, dat_tour_id, method, amount, status, gateway_txn_id, gateway_response, paid_at) VALUES
('61000000-0000-0000-0000-000000000011','PNDEMO0011','ROOM_PREPAID','30000000-0000-0000-0000-000000000011',NULL,'BANK_TRANSFER',16200000,'SUCCEEDED','SEPAY-DEMO-011',
 JSON_OBJECT('content','PNDEMO0011 TRUONG THANH BINH chuyen tien','accountNumber','0071000123456'),NOW()-INTERVAL 30 DAY),
('61000000-0000-0000-0000-000000000012','PNDEMO0012','ROOM_PREPAID','30000000-0000-0000-0000-000000000012',NULL,'BANK_TRANSFER',10800000,'SUCCEEDED','SEPAY-DEMO-012',NULL,NOW()-INTERVAL 3 DAY);

INSERT INTO thanh_toan (id, payment_code, payment_scope, dat_phong_id, dat_tour_id, method, amount, status, gateway_txn_id, paid_at)
SELECT '61000000-0000-0000-0000-000000000013','PNDEMO0013','TOUR_DIRECT',NULL,'52000000-0000-0000-0000-000000000013','BANK_TRANSFER',
       2 * t.price_per_person,'SUCCEEDED','SEPAY-DEMO-013',NOW()-INTERVAL 2 DAY
FROM tour t WHERE t.id = '50000000-0000-0000-0000-000000000005';

-- Yêu cầu xóa tài khoản (UC05)
INSERT INTO yeu_cau_du_lieu (id, nguoi_dung_id, request_type, status, reason, requested_at, approved_at, due_at, reject_reason, processed_at, processed_by) VALUES
('65000000-0000-0000-0000-000000000011','10000000-0000-0000-0000-000000000011','ERASURE','RECEIVED','Không còn nhu cầu sử dụng dịch vụ',NOW()-INTERVAL 1 DAY,NULL,NULL,NULL,NULL,NULL),
('65000000-0000-0000-0000-000000000014','10000000-0000-0000-0000-000000000014','ERASURE','REJECTED','Muốn xóa tài khoản',NOW()-INTERVAL 5 DAY,NULL,NULL,'Khách đang có khiếu nại chưa giải quyết xong, cần giữ thông tin liên hệ',NOW()-INTERVAL 4 DAY,'10000000-0000-0000-0000-000000000001'),
('65000000-0000-0000-0000-000000000015','10000000-0000-0000-0000-000000000015','ERASURE','COMPLETED',NULL,NOW()-INTERVAL 11 DAY,NOW()-INTERVAL 10 DAY,NOW()-INTERVAL 7 DAY,NULL,NOW()-INTERVAL 10 DAY,'10000000-0000-0000-0000-000000000001');

-- Hàng chờ xóa dữ liệu cá nhân (demo 3 trạng thái). Các đơn kết thúc khác job tự đưa vào ở lần chạy đầu.
INSERT INTO hang_cho_xoa_du_lieu (id, target_type, target_id, trigger_status, enqueued_at, due_at, status, hold_reason, held_by, held_at, purged_at) VALUES
-- BK-DEMO-005: check-out 5 ngày trước, folio đã đóng -> còn 2 ngày nữa thì xóa
('63000000-0000-0000-0000-000000000001','DAT_PHONG','30000000-0000-0000-0000-000000000005','CHECKED_OUT',NOW()-INTERVAL 5 DAY,NOW()+INTERVAL 2 DAY,'SCHEDULED',NULL,NULL,NULL,NULL),
-- BK-DEMO-006: đã xóa đúng hạn 7 ngày sau khi hủy
('63000000-0000-0000-0000-000000000002','DAT_PHONG','30000000-0000-0000-0000-000000000006','CANCELLED',NOW()-INTERVAL 8 DAY,NOW()-INTERVAL 1 DAY,'PURGED',NULL,NULL,NULL,NOW()-INTERVAL 1 DAY),
-- BK-DEMO-007: lễ tân tạm hoãn vì khách khiếu nại việc bị đánh dấu không đến
('63000000-0000-0000-0000-000000000003','DAT_PHONG','30000000-0000-0000-0000-000000000007','NO_SHOW',NOW()-INTERVAL 2 DAY,NOW()+INTERVAL 5 DAY,'ON_HOLD','Khách khiếu nại việc bị đánh dấu không đến — chờ đối soát với ngân hàng','10000000-0000-0000-0000-000000000003',NOW()-INTERVAL 1 DAY,NULL);

INSERT INTO ngay_lam_viec (business_date, status, rooms_available, rooms_sold, occupancy_rate, room_revenue, fnb_revenue, tour_revenue, closed_at, closed_by) VALUES
(CURDATE()-INTERVAL 2 DAY,'CLOSED',13,8,61.54,52800000,2850000,1780000,NOW()-INTERVAL 2 DAY,'10000000-0000-0000-0000-000000000002'),
(CURDATE()-INTERVAL 1 DAY,'CLOSED',13,7,53.85,46200000,1980000,1300000,NOW()-INTERVAL 1 DAY,'10000000-0000-0000-0000-000000000002'),
(CURDATE(),'OPEN',13,2,15.38,0,0,0,NULL,NULL);

INSERT INTO nhat_ky_thong_bao (channel, template_code, recipient, subject, payload, status, provider_id, sent_at) VALUES
('EMAIL','BOOKING_CONFIRM','david@phucnguyen.vn','Xác nhận đơn BK-DEMO-002',JSON_OBJECT('bookingCode','BK-DEMO-002'),'SENT','DEMO-MAIL-001',NOW()-INTERVAL 2 DAY),
('SMS','CHECKIN_REMINDER','0912000002',NULL,JSON_OBJECT('bookingCode','BK-DEMO-002'),'QUEUED',NULL,NULL),
('EMAIL','PAYMENT_FAILED','minhanh@example.test','Thanh toán chưa hoàn tất',JSON_OBJECT('bookingCode','BK-DEMO-007'),'FAILED',NULL,NULL);

-- =====================================================================
-- DEMO MỞ RỘNG — PHẦN 2: đơn phòng / folio / nhà hàng / khai báo lưu trú / đơn tour / đánh giá
-- =====================================================================

-- Đơn phòng bổ sung (tổng tiền = Σ round(giá × 1,08) × số đêm)
--   BK-DEMO-008: Phạm Đức Minh — villa VGV-1, trả phòng HÔM NAY, folio dư nợ 0 -> demo check-out thẳng
--   BK-DEMO-009: Lê Thu Trang  — SGV-K1, folio còn nợ room service + tour ghi vào phòng -> demo quyết toán rồi check-out
--   BK-DEMO-010: Hoàng Quốc Huy — DOV, nhận phòng HÔM NAY, đã trả trước -> demo check-in
INSERT INTO dat_phong (id, booking_code, nguoi_dung_id, contact_name, contact_email, contact_phone, id_number_encrypted, id_number_hash, check_in_date, check_out_date, num_adults, num_children, status, deposit_amount, estimated_total, special_request, created_by, created_at) VALUES
('30000000-0000-0000-0000-000000000008', 'BK-DEMO-008', '10000000-0000-0000-0000-000000000031', 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 0x011DBB18DAFBC1AC20D69F1459CCA519343ED118C2C82A8CA21DBFD77C1C131FF1F300025F5A95F303, '4d121ad6bb06b55259651d6ed023807c6ccf5e86729cf257b8a9f93945ae5ebb', CURDATE() + INTERVAL -2 DAY, CURDATE(), 2, 2, 'CHECKED_IN', 38880000, 38880000, 'Gia đình có 2 bé, cần thêm 1 giường phụ', NULL, NOW() - INTERVAL 10 DAY),
('30000000-0000-0000-0000-000000000009', 'BK-DEMO-009', '10000000-0000-0000-0000-000000000032', 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 0x0139CE292E83ED4A418CA0D451337949854024EB613780AB9D40F15B9CEEDF831B2904DF31361F582E, 'ae9743c2114bf7b5c1cb3b4b2621e53a861b09a4ca92ba9257ee0c3c87a93ad4', CURDATE() + INTERVAL -1 DAY, CURDATE() + INTERVAL 1 DAY, 2, 0, 'CHECKED_IN', 17280000, 17280000, 'Phòng yên tĩnh, đi công tác cùng đồng nghiệp', NULL, NOW() - INTERVAL 5 DAY),
('30000000-0000-0000-0000-000000000010', 'BK-DEMO-010', '10000000-0000-0000-0000-000000000033', 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', NULL, NULL, CURDATE(), CURDATE() + INTERVAL 2 DAY, 2, 0, 'CONFIRMED', 14040000, 14040000, 'Nhận phòng sớm nếu có thể', NULL, NOW() - INTERVAL 2 DAY);

INSERT INTO chi_tiet_dat_phong (id, dat_phong_id, hang_phong_id, phong_id, rate_per_night, actual_check_in, actual_check_out, checked_in_by, checked_out_by) VALUES
('31000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000008', '20000000-0000-0000-0000-000000000005', '21000000-0000-0000-0000-000000000061', 18000000, NOW() - INTERVAL 2 DAY, NULL, '10000000-0000-0000-0000-000000000003', NULL),
('31000000-0000-0000-0000-000000000009', '30000000-0000-0000-0000-000000000009', '20000000-0000-0000-0000-000000000003', '21000000-0000-0000-0000-000000000041', 8000000, NOW() - INTERVAL 1 DAY, NULL, '10000000-0000-0000-0000-000000000003', NULL),
('31000000-0000-0000-0000-000000000010', '30000000-0000-0000-0000-000000000010', '20000000-0000-0000-0000-000000000002', NULL, 6500000, NULL, NULL, NULL, NULL);

-- Số CCCD/hộ chiếu người đặt của các đơn đã nhận phòng: mã hóa AES-256-GCM bằng khóa dev (application-dev.yml).
-- Đổi APP_CRYPTO_AES_KEY thì các giá trị này không giải mã được nữa.
UPDATE dat_phong SET id_number_encrypted = 0x010B03D3E4173F372BFAE08DB59F51B4FDE0AB0DF4161F3A723AF40FBBE4569F3CC7217B55864A34F5, id_number_hash = '4984e101a9a463b27f030c7300828da16bba003f63fad14f5d0c7ea4b16639d9' WHERE id = '30000000-0000-0000-0000-000000000003';
UPDATE dat_phong SET id_number_encrypted = 0x011574BA5AE2ECE06DFF8A4EA301530B97B1224A90D57C753217CB9C0C25522160CC988FE5226C4747, id_number_hash = '4921bd4efa9e8ef85d5dd85a84ac6f4285bcd8dca868e50a60bcf2d00bd50523' WHERE id = '30000000-0000-0000-0000-000000000004';
UPDATE dat_phong SET id_number_encrypted = 0x01AC58512EAAC4278AD690C220C6B080502760DA17ACA34F694D07915F89BB63F07F134756C3, id_number_hash = '1d64775c4c234a1616e1a03950ddd4d4390931c87588b5dca97148d6fc613ed3' WHERE id = '30000000-0000-0000-0000-000000000005';

INSERT INTO thanh_toan (id, payment_code, payment_scope, dat_phong_id, dat_tour_id, method, amount, status, gateway_txn_id, paid_at, created_at) VALUES
('61000000-0000-0000-0000-000000000008', 'PNDEMO0008', 'ROOM_PREPAID', '30000000-0000-0000-0000-000000000008', NULL, 'BANK_TRANSFER', 38880000, 'SUCCEEDED', 'SEPAY-DEMO-008', NOW() - INTERVAL 10 DAY + INTERVAL 5 MINUTE, NOW() - INTERVAL 10 DAY),
('61000000-0000-0000-0000-000000000009', 'PNDEMO0009', 'ROOM_PREPAID', '30000000-0000-0000-0000-000000000009', NULL, 'BANK_TRANSFER', 17280000, 'SUCCEEDED', 'SEPAY-DEMO-009', NOW() - INTERVAL 5 DAY + INTERVAL 5 MINUTE, NOW() - INTERVAL 5 DAY),
('61000000-0000-0000-0000-000000000010', 'PNDEMO0010', 'ROOM_PREPAID', '30000000-0000-0000-0000-000000000010', NULL, 'BANK_TRANSFER', 14040000, 'SUCCEEDED', 'SEPAY-DEMO-010', NOW() - INTERVAL 2 DAY + INTERVAL 5 MINUTE, NOW() - INTERVAL 2 DAY);

-- Trạng thái phòng khớp với đơn đang lưu trú: OCCUPIED đúng 5 phòng có khách CHECKED_IN
UPDATE phong SET note = 'Khách lưu trú BK-DEMO-003' WHERE id = '21000000-0000-0000-0000-000000000002';
UPDATE phong SET occupancy_status = 'OCCUPIED', note = 'Khách walk-in BK-DEMO-004' WHERE id = '21000000-0000-0000-0000-000000000025';
UPDATE phong SET occupancy_status = 'OCCUPIED', note = 'Khách lưu trú BK-DEMO-008' WHERE id = '21000000-0000-0000-0000-000000000061';
UPDATE phong SET occupancy_status = 'OCCUPIED', note = 'Khách lưu trú BK-DEMO-009' WHERE id = '21000000-0000-0000-0000-000000000041';
UPDATE phong SET note = 'Chờ dọn sau khi khách trả phòng' WHERE id = '21000000-0000-0000-0000-000000000003';

-- Folio các đơn bổ sung + giao dịch của FO-DEMO-011 (đơn đã trả phòng)
INSERT INTO so_khach (id, folio_number, dat_phong_id, status, opened_at, closed_at) VALUES
('60000000-0000-0000-0000-000000000008', 'FO-DEMO-008', '30000000-0000-0000-0000-000000000008', 'OPEN', NOW() - INTERVAL 2 DAY, NULL),
('60000000-0000-0000-0000-000000000009', 'FO-DEMO-009', '30000000-0000-0000-0000-000000000009', 'OPEN', NOW() - INTERVAL 1 DAY, NULL);

-- Đặt bàn nhà hàng: đủ trạng thái CONFIRMED / SEATED / COMPLETED / CANCELLED / NO_SHOW, khách lưu trú + khách vãng lai
INSERT INTO dat_ban (id, nguoi_dung_id, dat_phong_id, ban_an_id, reservation_date, slot_start, slot_end, party_size, contact_name, contact_phone, contact_email, preferred_zone, status, note) VALUES
('42000000-0000-0000-0000-000000000021', '10000000-0000-0000-0000-000000000031', '30000000-0000-0000-0000-000000000008', '41000000-0000-0000-0000-000000000007', CURDATE(), '18:30', '20:30', 4, 'Phạm Đức Minh', '0912000031', 'ducminh@phucnguyen.vn', 'Sân Hiên', 'CONFIRMED', 'Gia đình có 2 trẻ nhỏ, cần ghế em bé'),
('42000000-0000-0000-0000-000000000022', '10000000-0000-0000-0000-000000000032', '30000000-0000-0000-0000-000000000009', '41000000-0000-0000-0000-000000000003', CURDATE() + INTERVAL -1 DAY, '12:00', '13:30', 2, 'Lê Thu Trang', '0912000032', 'thutrang@phucnguyen.vn', 'Sảnh Chính', 'COMPLETED', NULL),
('42000000-0000-0000-0000-000000000023', '10000000-0000-0000-0000-000000000034', NULL, '41000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL 3 DAY, '19:00', '21:00', 8, 'Vũ Ngọc Ánh', '0912000034', 'ngocanh@phucnguyen.vn', 'Phòng VIP', 'CONFIRMED', 'Tiệc sinh nhật, cần bánh kem'),
('42000000-0000-0000-0000-000000000024', '10000000-0000-0000-0000-000000000035', NULL, '41000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL -2 DAY, '18:00', '20:00', 5, 'Bùi Thanh Tâm', '0912000035', 'thanhtam@phucnguyen.vn', 'Sảnh Chính', 'COMPLETED', NULL),
('42000000-0000-0000-0000-000000000025', NULL, NULL, '41000000-0000-0000-0000-000000000005', CURDATE() + INTERVAL 1 DAY, '11:30', '13:00', 3, 'Phan Văn Đức', '0905123456', NULL, 'Hồ Bơi', 'CANCELLED', 'Khách gọi điện báo hủy'),
('42000000-0000-0000-0000-000000000026', '10000000-0000-0000-0000-000000000036', NULL, '41000000-0000-0000-0000-000000000010', CURDATE() + INTERVAL -1 DAY, '19:00', '21:00', 4, 'Đặng Khánh Linh', '0912000036', 'khanhlinh@phucnguyen.vn', 'Sảnh Chính', 'NO_SHOW', NULL),
('42000000-0000-0000-0000-000000000027', '10000000-0000-0000-0000-000000000038', NULL, '41000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL 2 DAY, '18:30', '20:30', 2, 'Sarah Johnson', '0912000038', 'sarah@phucnguyen.vn', 'Hồ Bơi', 'CONFIRMED', 'Table by the pool, please'),
('42000000-0000-0000-0000-000000000028', '10000000-0000-0000-0000-000000000040', NULL, '41000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL 1 DAY, '19:30', '21:30', 6, 'Trịnh Mỹ Duyên', '0912000040', 'myduyen@phucnguyen.vn', 'Sảnh Chính', 'CONFIRMED', NULL),
('42000000-0000-0000-0000-000000000029', NULL, NULL, '41000000-0000-0000-0000-000000000012', CURDATE() + INTERVAL -1 DAY, '11:00', '12:30', 4, 'Võ Thị Hồng', '0905234567', NULL, 'Sảnh Chính', 'COMPLETED', NULL),
('42000000-0000-0000-0000-000000000030', '10000000-0000-0000-0000-000000000041', NULL, '41000000-0000-0000-0000-000000000013', CURDATE() + INTERVAL 5 DAY, '18:00', '20:00', 6, 'Đoàn Hải Nam', '0912000041', 'hainam@phucnguyen.vn', 'Sảnh Chính', 'CONFIRMED', 'Có 2 khách ăn chay');

INSERT INTO don_mon (id, order_code, order_type, dat_phong_id, ban_an_id, dat_ban_id, nguoi_dung_id, status, charge_to_room, total_amount, note, ordered_at, served_at, handled_by) VALUES
('43000000-0000-0000-0000-000000000004', 'KOT-DEMO-004', 'ROOM_SERVICE', '30000000-0000-0000-0000-000000000009', NULL, NULL, '10000000-0000-0000-0000-000000000032', 'SERVED', 1, 280000, 'Giao phòng SGV-K1', NOW() - INTERVAL 1 DAY + INTERVAL 5 HOUR, NOW() - INTERVAL 1 DAY + INTERVAL 5 HOUR + INTERVAL 25 MINUTE, '10000000-0000-0000-0000-000000000004'),
('43000000-0000-0000-0000-000000000005', 'KOT-DEMO-005', 'DINE_IN', '30000000-0000-0000-0000-000000000004', '41000000-0000-0000-0000-000000000004', '42000000-0000-0000-0000-000000000002', NULL, 'PREPARING', 0, 210000, 'Bàn kỷ niệm sinh nhật', NOW() - INTERVAL 15 MINUTE, NULL, '10000000-0000-0000-0000-000000000004'),
('43000000-0000-0000-0000-000000000006', 'KOT-DEMO-006', 'ROOM_SERVICE', '30000000-0000-0000-0000-000000000003', NULL, NULL, '10000000-0000-0000-0000-000000000006', 'PENDING', 1, 280000, 'Giao phòng DGV-T2', NOW() - INTERVAL 5 MINUTE, NULL, NULL),
('43000000-0000-0000-0000-000000000007', 'KOT-DEMO-007', 'DINE_IN', NULL, '41000000-0000-0000-0000-000000000009', '42000000-0000-0000-0000-000000000024', '10000000-0000-0000-0000-000000000035', 'SERVED', 0, 625000, NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '18:15:00'), TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '18:45:00'), '10000000-0000-0000-0000-000000000004'),
('43000000-0000-0000-0000-000000000008', 'KOT-DEMO-008', 'DINE_IN', NULL, '41000000-0000-0000-0000-000000000012', '42000000-0000-0000-0000-000000000029', NULL, 'SERVED', 0, 560000, NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '11:10:00'), TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '11:35:00'), '10000000-0000-0000-0000-000000000004'),
('43000000-0000-0000-0000-000000000009', 'KOT-DEMO-009', 'DINE_IN', '30000000-0000-0000-0000-000000000009', '41000000-0000-0000-0000-000000000003', '42000000-0000-0000-0000-000000000022', '10000000-0000-0000-0000-000000000032', 'SERVED', 0, 260000, NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:10:00'), TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:30:00'), '10000000-0000-0000-0000-000000000004');
UPDATE don_mon SET dat_ban_id = '42000000-0000-0000-0000-000000000003' WHERE id = '43000000-0000-0000-0000-000000000003';

INSERT INTO chi_tiet_don_mon (don_mon_id, mon_an_id, quantity, unit_price, note) VALUES
('43000000-0000-0000-0000-000000000004', '40000000-0000-0000-0000-000000000017', 1, 195000, NULL),
('43000000-0000-0000-0000-000000000004', '40000000-0000-0000-0000-000000000027', 1, 85000, NULL),
('43000000-0000-0000-0000-000000000005', '40000000-0000-0000-0000-000000000001', 1, 125000, NULL),
('43000000-0000-0000-0000-000000000005', '40000000-0000-0000-0000-000000000005', 1, 85000, NULL),
('43000000-0000-0000-0000-000000000006', '40000000-0000-0000-0000-000000000003', 1, 185000, NULL),
('43000000-0000-0000-0000-000000000006', '40000000-0000-0000-0000-000000000004', 1, 95000, NULL),
('43000000-0000-0000-0000-000000000007', '40000000-0000-0000-0000-000000000012', 1, 365000, NULL),
('43000000-0000-0000-0000-000000000007', '40000000-0000-0000-0000-000000000013', 1, 175000, NULL),
('43000000-0000-0000-0000-000000000007', '40000000-0000-0000-0000-000000000027', 1, 85000, NULL),
('43000000-0000-0000-0000-000000000008', '40000000-0000-0000-0000-000000000017', 2, 195000, NULL),
('43000000-0000-0000-0000-000000000008', '40000000-0000-0000-0000-000000000005', 2, 85000, NULL),
('43000000-0000-0000-0000-000000000009', '40000000-0000-0000-0000-000000000013', 1, 175000, NULL),
('43000000-0000-0000-0000-000000000009', '40000000-0000-0000-0000-000000000027', 1, 85000, NULL),
-- KOT-DEMO-011 (khách test UC05) trước đây không có món: bổ sung để tổng 180.000 = Σ món
('43000000-0000-0000-0000-000000000011', '40000000-0000-0000-0000-000000000022', 1, 95000, NULL),
('43000000-0000-0000-0000-000000000011', '40000000-0000-0000-0000-000000000005', 1, 85000, 'Không đá');

INSERT INTO lich_su_trang_thai_don (don_mon_id, from_status, to_status, changed_by, changed_at) VALUES
('43000000-0000-0000-0000-000000000004', NULL, 'PENDING', NULL, NOW() - INTERVAL 1 DAY + INTERVAL 5 HOUR),
('43000000-0000-0000-0000-000000000004', 'PENDING', 'PREPARING', '10000000-0000-0000-0000-000000000004', NOW() - INTERVAL 1 DAY + INTERVAL 5 HOUR + INTERVAL 5 MINUTE),
('43000000-0000-0000-0000-000000000004', 'PREPARING', 'SERVED', '10000000-0000-0000-0000-000000000004', NOW() - INTERVAL 1 DAY + INTERVAL 5 HOUR + INTERVAL 25 MINUTE),
('43000000-0000-0000-0000-000000000005', NULL, 'PENDING', NULL, NOW() - INTERVAL 15 MINUTE),
('43000000-0000-0000-0000-000000000005', 'PENDING', 'PREPARING', '10000000-0000-0000-0000-000000000004', NOW() - INTERVAL 15 MINUTE + INTERVAL 5 MINUTE),
('43000000-0000-0000-0000-000000000006', NULL, 'PENDING', NULL, NOW() - INTERVAL 5 MINUTE),
('43000000-0000-0000-0000-000000000007', NULL, 'PENDING', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '18:15:00')),
('43000000-0000-0000-0000-000000000007', 'PENDING', 'PREPARING', '10000000-0000-0000-0000-000000000004', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '18:15:00') + INTERVAL 5 MINUTE),
('43000000-0000-0000-0000-000000000007', 'PREPARING', 'SERVED', '10000000-0000-0000-0000-000000000004', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '18:45:00')),
('43000000-0000-0000-0000-000000000008', NULL, 'PENDING', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '11:10:00')),
('43000000-0000-0000-0000-000000000008', 'PENDING', 'PREPARING', '10000000-0000-0000-0000-000000000004', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '11:10:00') + INTERVAL 5 MINUTE),
('43000000-0000-0000-0000-000000000008', 'PREPARING', 'SERVED', '10000000-0000-0000-0000-000000000004', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '11:35:00')),
('43000000-0000-0000-0000-000000000009', NULL, 'PENDING', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:10:00')),
('43000000-0000-0000-0000-000000000009', 'PENDING', 'PREPARING', '10000000-0000-0000-0000-000000000004', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:10:00') + INTERVAL 5 MINUTE),
('43000000-0000-0000-0000-000000000009', 'PREPARING', 'SERVED', '10000000-0000-0000-0000-000000000004', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:30:00'));

-- Thanh toán trực tiếp tại nhà hàng cho các phiên bàn đã hoàn tất (FNB_DIRECT, neo vào KOT của phiên)
INSERT INTO thanh_toan (id, payment_code, payment_scope, don_mon_id, method, amount, status, paid_at, created_at) VALUES
('61000000-0000-0000-0000-000000000021', 'PNDEMO0021', 'FNB_DIRECT', '43000000-0000-0000-0000-000000000003', 'CASH', 655000, 'SUCCEEDED', NOW() - INTERVAL 1 DAY + INTERVAL 30 MINUTE, NOW() - INTERVAL 1 DAY + INTERVAL 30 MINUTE),
('61000000-0000-0000-0000-000000000022', 'PNDEMO0022', 'FNB_DIRECT', '43000000-0000-0000-0000-000000000007', 'CARD', 625000, 'SUCCEEDED', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '19:50:00'), TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '19:50:00')),
('61000000-0000-0000-0000-000000000023', 'PNDEMO0023', 'FNB_DIRECT', '43000000-0000-0000-0000-000000000008', 'CASH', 560000, 'SUCCEEDED', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:20:00'), TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:20:00')),
('61000000-0000-0000-0000-000000000024', 'PNDEMO0024', 'FNB_DIRECT', '43000000-0000-0000-0000-000000000009', 'CARD', 260000, 'SUCCEEDED', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '13:20:00'), TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '13:20:00'));

-- Đơn tour: khách có tài khoản (thanh toán SePay) + khách đặt tại quầy (tiền mặt, không email) + 1 đơn ghi vào phòng.
-- Đơn PENDING cố ý chưa có dòng thanh_toan (khách mở "Đặt chỗ của tôi" để lấy QR), nên job hết hạn không hủy.
INSERT INTO dat_tour (id, booking_code, lich_khoi_hanh_id, nguoi_dung_id, dat_phong_id, contact_name, contact_email, contact_phone, num_participants, unit_price, charge_to_room, status, special_requests, created_at, cancelled_at, attendance_note) VALUES
('52000000-0000-0000-0001-000000000101', 'TOUR-DEMO-101', '51000000-0000-0000-0001-000000000001', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '11:41:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000102', 'TOUR-DEMO-102', '51000000-0000-0000-0001-000000000001', NULL, NULL, 'Chen Wei', NULL, '0983859940', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '12:42:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000103', 'TOUR-DEMO-103', '51000000-0000-0000-0001-000000000001', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '13:43:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0001-000000000104', 'TOUR-DEMO-104', '51000000-0000-0000-0001-000000000001', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '14:44:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000105', 'TOUR-DEMO-105', '51000000-0000-0000-0001-000000000001', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0001-000000000106', 'TOUR-DEMO-106', '51000000-0000-0000-0001-000000000002', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '16:46:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000107', 'TOUR-DEMO-107', '51000000-0000-0000-0001-000000000002', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '17:47:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000108', 'TOUR-DEMO-108', '51000000-0000-0000-0001-000000000002', NULL, NULL, 'Trần Tuấn Phong', NULL, '0976079559', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '09:48:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000109', 'TOUR-DEMO-109', '51000000-0000-0000-0001-000000000003', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '10:49:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000110', 'TOUR-DEMO-110', '51000000-0000-0000-0001-000000000003', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '11:50:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000111', 'TOUR-DEMO-111', '51000000-0000-0000-0001-000000000003', NULL, NULL, 'Olivia Taylor', NULL, '0976640503', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:51:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0001-000000000112', 'TOUR-DEMO-112', '51000000-0000-0000-0001-000000000005', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'CONFIRMED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:52:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000113', 'TOUR-DEMO-113', '51000000-0000-0000-0001-000000000005', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:53:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000114', 'TOUR-DEMO-114', '51000000-0000-0000-0001-000000000005', NULL, NULL, 'Phan Hoài Yến', NULL, '0988837116', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:54:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000115', 'TOUR-DEMO-115', '51000000-0000-0000-0001-000000000005', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:55:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000116', 'TOUR-DEMO-116', '51000000-0000-0000-0001-000000000008', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -46 DAY, '17:56:00'), NULL, NULL),
('52000000-0000-0000-0001-000000000117', 'TOUR-DEMO-117', '51000000-0000-0000-0001-000000000008', NULL, NULL, 'Phan Công Vinh', NULL, '0905075057', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -47 DAY, '09:57:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000118', 'TOUR-DEMO-118', '51000000-0000-0000-0002-000000000001', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '10:58:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000119', 'TOUR-DEMO-119', '51000000-0000-0000-0002-000000000001', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '11:59:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000120', 'TOUR-DEMO-120', '51000000-0000-0000-0002-000000000001', NULL, NULL, 'Hoàng Hoài Yến', NULL, '0983706530', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '12:00:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0002-000000000121', 'TOUR-DEMO-121', '51000000-0000-0000-0002-000000000001', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '13:01:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000122', 'TOUR-DEMO-122', '51000000-0000-0000-0002-000000000001', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0002-000000000123', 'TOUR-DEMO-123', '51000000-0000-0000-0002-000000000002', NULL, NULL, 'Bùi Bảo Ngọc', NULL, '0905125815', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '15:03:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000124', 'TOUR-DEMO-124', '51000000-0000-0000-0002-000000000002', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '16:04:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000125', 'TOUR-DEMO-125', '51000000-0000-0000-0002-000000000002', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '17:05:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000126', 'TOUR-DEMO-126', '51000000-0000-0000-0002-000000000003', NULL, NULL, 'Lê Tuấn Phong', NULL, '0988898584', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '09:06:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000127', 'TOUR-DEMO-127', '51000000-0000-0000-0002-000000000003', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '10:07:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000128', 'TOUR-DEMO-128', '51000000-0000-0000-0002-000000000003', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '11:08:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0002-000000000129', 'TOUR-DEMO-129', '51000000-0000-0000-0002-000000000004', NULL, NULL, 'Phan Quốc Dũng', NULL, '0935234716', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '12:09:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000130', 'TOUR-DEMO-130', '51000000-0000-0000-0002-000000000004', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '13:10:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000131', 'TOUR-DEMO-131', '51000000-0000-0000-0002-000000000004', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0002-000000000132', 'TOUR-DEMO-132', '51000000-0000-0000-0002-000000000005', NULL, NULL, 'Võ Hữu Tài', NULL, '0905639291', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'CONFIRMED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:12:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000133', 'TOUR-DEMO-133', '51000000-0000-0000-0002-000000000005', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:13:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000134', 'TOUR-DEMO-134', '51000000-0000-0000-0002-000000000005', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:14:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000135', 'TOUR-DEMO-135', '51000000-0000-0000-0002-000000000005', NULL, NULL, 'Lý Hữu Tài', NULL, '0983048588', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:15:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000136', 'TOUR-DEMO-136', '51000000-0000-0000-0002-000000000008', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -49 DAY, '10:16:00'), NULL, NULL),
('52000000-0000-0000-0002-000000000137', 'TOUR-DEMO-137', '51000000-0000-0000-0002-000000000008', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -50 DAY, '11:17:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000138', 'TOUR-DEMO-138', '51000000-0000-0000-0003-000000000001', NULL, NULL, 'Anna Petrova', NULL, '0983948670', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '12:18:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000139', 'TOUR-DEMO-139', '51000000-0000-0000-0003-000000000001', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '13:19:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000140', 'TOUR-DEMO-140', '51000000-0000-0000-0003-000000000001', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '14:20:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0003-000000000141', 'TOUR-DEMO-141', '51000000-0000-0000-0003-000000000001', NULL, NULL, 'Vũ Gia Huy', NULL, '0983455716', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '15:21:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000142', 'TOUR-DEMO-142', '51000000-0000-0000-0003-000000000001', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0003-000000000143', 'TOUR-DEMO-143', '51000000-0000-0000-0003-000000000002', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '17:23:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000144', 'TOUR-DEMO-144', '51000000-0000-0000-0003-000000000002', NULL, NULL, 'Vũ Công Vinh', NULL, '0983536703', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '09:24:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000145', 'TOUR-DEMO-145', '51000000-0000-0000-0003-000000000002', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '10:25:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000146', 'TOUR-DEMO-146', '51000000-0000-0000-0003-000000000003', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '11:26:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000147', 'TOUR-DEMO-147', '51000000-0000-0000-0003-000000000003', NULL, NULL, 'Đặng Văn An', NULL, '0983308127', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:27:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000148', 'TOUR-DEMO-148', '51000000-0000-0000-0003-000000000003', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:28:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0003-000000000149', 'TOUR-DEMO-149', '51000000-0000-0000-0003-000000000005', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:29:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000150', 'TOUR-DEMO-150', '51000000-0000-0000-0003-000000000005', NULL, NULL, 'Nguyễn Mỹ Linh', NULL, '0976911598', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:30:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000151', 'TOUR-DEMO-151', '51000000-0000-0000-0003-000000000005', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:31:00'), NULL, NULL),
('52000000-0000-0000-0003-000000000152', 'TOUR-DEMO-152', '51000000-0000-0000-0003-000000000005', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:32:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000153', 'TOUR-DEMO-153', '51000000-0000-0000-0004-000000000001', NULL, NULL, 'Phan Hải Nam', NULL, '0983290950', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '09:33:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000154', 'TOUR-DEMO-154', '51000000-0000-0000-0004-000000000001', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '10:34:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000155', 'TOUR-DEMO-155', '51000000-0000-0000-0004-000000000001', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '11:35:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0004-000000000156', 'TOUR-DEMO-156', '51000000-0000-0000-0004-000000000001', NULL, NULL, 'Phạm Kim Quyên', NULL, '0905034472', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '12:36:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000157', 'TOUR-DEMO-157', '51000000-0000-0000-0004-000000000001', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0004-000000000158', 'TOUR-DEMO-158', '51000000-0000-0000-0004-000000000002', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '14:38:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000159', 'TOUR-DEMO-159', '51000000-0000-0000-0004-000000000002', NULL, NULL, 'Emma Brown', NULL, '0988755066', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '15:39:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000160', 'TOUR-DEMO-160', '51000000-0000-0000-0004-000000000002', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '16:40:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000161', 'TOUR-DEMO-161', '51000000-0000-0000-0004-000000000003', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '17:41:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000162', 'TOUR-DEMO-162', '51000000-0000-0000-0004-000000000003', NULL, NULL, 'Đỗ Công Vinh', NULL, '0983556975', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '09:42:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000163', 'TOUR-DEMO-163', '51000000-0000-0000-0004-000000000003', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '10:43:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0004-000000000164', 'TOUR-DEMO-164', '51000000-0000-0000-0004-000000000004', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'CONFIRMED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '11:44:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000165', 'TOUR-DEMO-165', '51000000-0000-0000-0004-000000000004', NULL, NULL, 'Đặng Công Vinh', NULL, '0988072805', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '12:45:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000166', 'TOUR-DEMO-166', '51000000-0000-0000-0004-000000000004', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0004-000000000167', 'TOUR-DEMO-167', '51000000-0000-0000-0004-000000000005', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:47:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000168', 'TOUR-DEMO-168', '51000000-0000-0000-0004-000000000005', NULL, NULL, 'Lê Văn An', NULL, '0976557154', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:48:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000169', 'TOUR-DEMO-169', '51000000-0000-0000-0004-000000000005', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:49:00'), NULL, NULL),
('52000000-0000-0000-0004-000000000170', 'TOUR-DEMO-170', '51000000-0000-0000-0004-000000000005', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:50:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000171', 'TOUR-DEMO-171', '51000000-0000-0000-0005-000000000001', NULL, NULL, 'Bùi Thu Hà', NULL, '0988781381', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '09:51:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000172', 'TOUR-DEMO-172', '51000000-0000-0000-0005-000000000001', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '10:52:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000173', 'TOUR-DEMO-173', '51000000-0000-0000-0005-000000000001', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -31 DAY, '11:53:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0005-000000000174', 'TOUR-DEMO-174', '51000000-0000-0000-0005-000000000001', NULL, NULL, 'Nguyễn Thị Bình', NULL, '0983160882', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '12:54:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000175', 'TOUR-DEMO-175', '51000000-0000-0000-0005-000000000001', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0005-000000000176', 'TOUR-DEMO-176', '51000000-0000-0000-0005-000000000002', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '14:56:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000177', 'TOUR-DEMO-177', '51000000-0000-0000-0005-000000000002', NULL, NULL, 'Lê Hoài Yến', NULL, '0905470436', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '15:57:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000178', 'TOUR-DEMO-178', '51000000-0000-0000-0005-000000000002', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '16:58:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000179', 'TOUR-DEMO-179', '51000000-0000-0000-0005-000000000003', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '17:59:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000180', 'TOUR-DEMO-180', '51000000-0000-0000-0005-000000000003', NULL, NULL, 'Yuki Tanaka', NULL, '0905819751', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '09:00:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000181', 'TOUR-DEMO-181', '51000000-0000-0000-0005-000000000003', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '10:01:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0005-000000000182', 'TOUR-DEMO-182', '51000000-0000-0000-0005-000000000005', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:02:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000183', 'TOUR-DEMO-183', '51000000-0000-0000-0005-000000000005', NULL, NULL, 'Hồ Phương Thảo', NULL, '0988205834', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:03:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000184', 'TOUR-DEMO-184', '51000000-0000-0000-0005-000000000005', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:04:00'), NULL, NULL),
('52000000-0000-0000-0005-000000000185', 'TOUR-DEMO-185', '51000000-0000-0000-0005-000000000005', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:05:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000186', 'TOUR-DEMO-186', '51000000-0000-0000-0006-000000000001', NULL, NULL, 'Noah Martin', NULL, '0905373686', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '15:06:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000187', 'TOUR-DEMO-187', '51000000-0000-0000-0006-000000000001', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '16:07:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000188', 'TOUR-DEMO-188', '51000000-0000-0000-0006-000000000001', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '17:08:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0006-000000000189', 'TOUR-DEMO-189', '51000000-0000-0000-0006-000000000001', NULL, NULL, 'Nguyễn Hữu Tài', NULL, '0905299696', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '09:09:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000190', 'TOUR-DEMO-190', '51000000-0000-0000-0006-000000000001', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0006-000000000191', 'TOUR-DEMO-191', '51000000-0000-0000-0006-000000000002', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '11:11:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000192', 'TOUR-DEMO-192', '51000000-0000-0000-0006-000000000002', NULL, NULL, 'Ngô Ngọc Lan', NULL, '0976539997', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '12:12:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000193', 'TOUR-DEMO-193', '51000000-0000-0000-0006-000000000002', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '13:13:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000194', 'TOUR-DEMO-194', '51000000-0000-0000-0006-000000000003', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '14:14:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000195', 'TOUR-DEMO-195', '51000000-0000-0000-0006-000000000003', NULL, NULL, 'Nguyễn Gia Huy', NULL, '0988362039', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:15:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000196', 'TOUR-DEMO-196', '51000000-0000-0000-0006-000000000003', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:16:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0006-000000000197', 'TOUR-DEMO-197', '51000000-0000-0000-0006-000000000004', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '17:17:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000198', 'TOUR-DEMO-198', '51000000-0000-0000-0006-000000000004', NULL, NULL, 'Đặng Mỹ Linh', NULL, '0905978508', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:18:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000199', 'TOUR-DEMO-199', '51000000-0000-0000-0006-000000000004', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0006-000000000200', 'TOUR-DEMO-200', '51000000-0000-0000-0006-000000000005', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'CONFIRMED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:20:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000201', 'TOUR-DEMO-201', '51000000-0000-0000-0006-000000000005', NULL, NULL, 'Hồ Hữu Tài', NULL, '0935047620', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:21:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000202', 'TOUR-DEMO-202', '51000000-0000-0000-0006-000000000005', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:22:00'), NULL, NULL),
('52000000-0000-0000-0006-000000000203', 'TOUR-DEMO-203', '51000000-0000-0000-0006-000000000005', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:23:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000204', 'TOUR-DEMO-204', '51000000-0000-0000-0007-000000000001', NULL, NULL, 'Hoàng Ngọc Lan', NULL, '0976190201', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '15:24:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000205', 'TOUR-DEMO-205', '51000000-0000-0000-0007-000000000001', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '16:25:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000206', 'TOUR-DEMO-206', '51000000-0000-0000-0007-000000000001', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '17:26:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0007-000000000207', 'TOUR-DEMO-207', '51000000-0000-0000-0007-000000000001', NULL, NULL, 'Nguyễn Ngọc Lan', NULL, '0983360259', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '09:27:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000208', 'TOUR-DEMO-208', '51000000-0000-0000-0007-000000000001', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0007-000000000209', 'TOUR-DEMO-209', '51000000-0000-0000-0007-000000000002', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '11:29:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000210', 'TOUR-DEMO-210', '51000000-0000-0000-0007-000000000002', NULL, NULL, 'Lucas Müller', NULL, '0983767761', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '12:30:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000211', 'TOUR-DEMO-211', '51000000-0000-0000-0007-000000000002', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '13:31:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000212', 'TOUR-DEMO-212', '51000000-0000-0000-0007-000000000003', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:32:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000213', 'TOUR-DEMO-213', '51000000-0000-0000-0007-000000000003', NULL, NULL, 'Trần Minh Châu', NULL, '0976935757', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:33:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000214', 'TOUR-DEMO-214', '51000000-0000-0000-0007-000000000003', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:34:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0007-000000000215', 'TOUR-DEMO-215', '51000000-0000-0000-0007-000000000004', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '17:35:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000216', 'TOUR-DEMO-216', '51000000-0000-0000-0007-000000000004', NULL, NULL, 'Phạm Đức Long', NULL, '0983093688', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:36:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000217', 'TOUR-DEMO-217', '51000000-0000-0000-0007-000000000004', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0007-000000000218', 'TOUR-DEMO-218', '51000000-0000-0000-0007-000000000005', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:38:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000219', 'TOUR-DEMO-219', '51000000-0000-0000-0007-000000000005', NULL, NULL, 'Sophie Laurent', NULL, '0935381273', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:39:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000220', 'TOUR-DEMO-220', '51000000-0000-0000-0007-000000000005', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:40:00'), NULL, NULL),
('52000000-0000-0000-0007-000000000221', 'TOUR-DEMO-221', '51000000-0000-0000-0007-000000000005', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:41:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000222', 'TOUR-DEMO-222', '51000000-0000-0000-0008-000000000001', NULL, NULL, 'Phạm Quốc Dũng', NULL, '0905683379', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '15:42:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000223', 'TOUR-DEMO-223', '51000000-0000-0000-0008-000000000001', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '16:43:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000224', 'TOUR-DEMO-224', '51000000-0000-0000-0008-000000000001', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '17:44:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0008-000000000225', 'TOUR-DEMO-225', '51000000-0000-0000-0008-000000000001', NULL, NULL, 'Lý Thanh Mai', NULL, '0905382407', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '09:45:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000226', 'TOUR-DEMO-226', '51000000-0000-0000-0008-000000000001', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0008-000000000227', 'TOUR-DEMO-227', '51000000-0000-0000-0008-000000000002', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '11:47:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000228', 'TOUR-DEMO-228', '51000000-0000-0000-0008-000000000002', NULL, NULL, 'Ngô Tuấn Phong', NULL, '0988935866', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:48:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000229', 'TOUR-DEMO-229', '51000000-0000-0000-0008-000000000002', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:49:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000230', 'TOUR-DEMO-230', '51000000-0000-0000-0008-000000000003', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:50:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000231', 'TOUR-DEMO-231', '51000000-0000-0000-0008-000000000003', NULL, NULL, 'Ngô Kim Quyên', NULL, '0976134388', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '15:51:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000232', 'TOUR-DEMO-232', '51000000-0000-0000-0008-000000000003', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '16:52:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0008-000000000233', 'TOUR-DEMO-233', '51000000-0000-0000-0008-000000000004', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '17:53:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000234', 'TOUR-DEMO-234', '51000000-0000-0000-0008-000000000004', NULL, NULL, 'Lê Minh Châu', NULL, '0988123234', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:54:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000235', 'TOUR-DEMO-235', '51000000-0000-0000-0008-000000000004', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0008-000000000236', 'TOUR-DEMO-236', '51000000-0000-0000-0008-000000000005', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'CONFIRMED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:56:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000237', 'TOUR-DEMO-237', '51000000-0000-0000-0008-000000000005', NULL, NULL, 'Trần Mỹ Linh', NULL, '0983394843', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:57:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000238', 'TOUR-DEMO-238', '51000000-0000-0000-0008-000000000005', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:58:00'), NULL, NULL),
('52000000-0000-0000-0008-000000000239', 'TOUR-DEMO-239', '51000000-0000-0000-0008-000000000005', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:59:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000240', 'TOUR-DEMO-240', '51000000-0000-0000-0009-000000000001', NULL, NULL, 'Phan Thu Hà', NULL, '0988614627', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '15:00:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000241', 'TOUR-DEMO-241', '51000000-0000-0000-0009-000000000001', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '16:01:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000242', 'TOUR-DEMO-242', '51000000-0000-0000-0009-000000000001', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '17:02:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0009-000000000243', 'TOUR-DEMO-243', '51000000-0000-0000-0009-000000000001', NULL, NULL, 'Phan Thị Bình', NULL, '0988872114', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '09:03:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000244', 'TOUR-DEMO-244', '51000000-0000-0000-0009-000000000001', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0009-000000000245', 'TOUR-DEMO-245', '51000000-0000-0000-0009-000000000002', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '11:05:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000246', 'TOUR-DEMO-246', '51000000-0000-0000-0009-000000000002', NULL, NULL, 'Lý Hữu Tài', NULL, '0976399847', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:06:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000247', 'TOUR-DEMO-247', '51000000-0000-0000-0009-000000000002', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '13:07:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000248', 'TOUR-DEMO-248', '51000000-0000-0000-0009-000000000003', '10000000-0000-0000-0000-000000000032', '30000000-0000-0000-0000-000000000009', 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 1, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:15:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000249', 'TOUR-DEMO-249', '51000000-0000-0000-0009-000000000003', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:09:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000250', 'TOUR-DEMO-250', '51000000-0000-0000-0009-000000000003', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:10:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0009-000000000251', 'TOUR-DEMO-251', '51000000-0000-0000-0009-000000000004', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '17:11:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000252', 'TOUR-DEMO-252', '51000000-0000-0000-0009-000000000004', NULL, NULL, 'Võ Hoài Yến', NULL, '0988739398', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:12:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000253', 'TOUR-DEMO-253', '51000000-0000-0000-0009-000000000004', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0009-000000000254', 'TOUR-DEMO-254', '51000000-0000-0000-0009-000000000005', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:14:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000255', 'TOUR-DEMO-255', '51000000-0000-0000-0009-000000000005', NULL, NULL, 'Vũ Hoài Yến', NULL, '0988699936', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:15:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000256', 'TOUR-DEMO-256', '51000000-0000-0000-0009-000000000005', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:16:00'), NULL, NULL),
('52000000-0000-0000-0009-000000000257', 'TOUR-DEMO-257', '51000000-0000-0000-0009-000000000005', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:17:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000258', 'TOUR-DEMO-258', '51000000-0000-0000-0010-000000000001', NULL, NULL, 'Nguyễn Mỹ Linh', NULL, '0905533718', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '15:18:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000259', 'TOUR-DEMO-259', '51000000-0000-0000-0010-000000000001', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '16:19:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000260', 'TOUR-DEMO-260', '51000000-0000-0000-0010-000000000001', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '17:20:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0010-000000000261', 'TOUR-DEMO-261', '51000000-0000-0000-0010-000000000001', NULL, NULL, 'Võ Thu Hà', NULL, '0935920615', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '09:21:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000262', 'TOUR-DEMO-262', '51000000-0000-0000-0010-000000000001', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0010-000000000263', 'TOUR-DEMO-263', '51000000-0000-0000-0010-000000000002', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '11:23:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000264', 'TOUR-DEMO-264', '51000000-0000-0000-0010-000000000002', NULL, NULL, 'Huỳnh Văn An', NULL, '0905894014', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '12:24:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000265', 'TOUR-DEMO-265', '51000000-0000-0000-0010-000000000002', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '13:25:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000266', 'TOUR-DEMO-266', '51000000-0000-0000-0010-000000000003', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:26:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000267', 'TOUR-DEMO-267', '51000000-0000-0000-0010-000000000003', NULL, NULL, 'Vũ Kim Quyên', NULL, '0935443929', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:27:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000268', 'TOUR-DEMO-268', '51000000-0000-0000-0010-000000000003', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:28:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0010-000000000269', 'TOUR-DEMO-269', '51000000-0000-0000-0010-000000000004', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '17:29:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000270', 'TOUR-DEMO-270', '51000000-0000-0000-0010-000000000004', NULL, NULL, 'Sophie Laurent', NULL, '0983796926', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:30:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000271', 'TOUR-DEMO-271', '51000000-0000-0000-0010-000000000004', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0010-000000000272', 'TOUR-DEMO-272', '51000000-0000-0000-0010-000000000005', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'CONFIRMED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:32:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000273', 'TOUR-DEMO-273', '51000000-0000-0000-0010-000000000005', NULL, NULL, 'Vũ Thanh Mai', NULL, '0935420921', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:33:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000274', 'TOUR-DEMO-274', '51000000-0000-0000-0010-000000000005', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:34:00'), NULL, NULL),
('52000000-0000-0000-0010-000000000275', 'TOUR-DEMO-275', '51000000-0000-0000-0010-000000000005', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:35:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000276', 'TOUR-DEMO-276', '51000000-0000-0000-0011-000000000001', NULL, NULL, 'Đỗ Hoài Yến', NULL, '0976346491', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '15:36:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000277', 'TOUR-DEMO-277', '51000000-0000-0000-0011-000000000001', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '16:37:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000278', 'TOUR-DEMO-278', '51000000-0000-0000-0011-000000000001', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '17:38:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0011-000000000279', 'TOUR-DEMO-279', '51000000-0000-0000-0011-000000000001', NULL, NULL, 'Hoàng Thị Bình', NULL, '0976654823', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '09:39:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000280', 'TOUR-DEMO-280', '51000000-0000-0000-0011-000000000001', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0011-000000000281', 'TOUR-DEMO-281', '51000000-0000-0000-0011-000000000002', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '11:41:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000282', 'TOUR-DEMO-282', '51000000-0000-0000-0011-000000000002', NULL, NULL, 'Liam Smith', NULL, '0905749779', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '12:42:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000283', 'TOUR-DEMO-283', '51000000-0000-0000-0011-000000000002', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '13:43:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000284', 'TOUR-DEMO-284', '51000000-0000-0000-0011-000000000003', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:44:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000285', 'TOUR-DEMO-285', '51000000-0000-0000-0011-000000000003', NULL, NULL, 'Trần Anh Tú', NULL, '0935330292', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '15:45:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000286', 'TOUR-DEMO-286', '51000000-0000-0000-0011-000000000003', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '16:46:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0011-000000000287', 'TOUR-DEMO-287', '51000000-0000-0000-0011-000000000004', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '17:47:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000288', 'TOUR-DEMO-288', '51000000-0000-0000-0011-000000000004', NULL, NULL, 'Vũ Khánh Vy', NULL, '0935882999', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:48:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000289', 'TOUR-DEMO-289', '51000000-0000-0000-0011-000000000004', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0011-000000000290', 'TOUR-DEMO-290', '51000000-0000-0000-0011-000000000005', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:50:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000291', 'TOUR-DEMO-291', '51000000-0000-0000-0011-000000000005', NULL, NULL, 'Phan Anh Tú', NULL, '0976349849', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:51:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000292', 'TOUR-DEMO-292', '51000000-0000-0000-0011-000000000005', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:52:00'), NULL, NULL),
('52000000-0000-0000-0011-000000000293', 'TOUR-DEMO-293', '51000000-0000-0000-0011-000000000005', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:53:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000294', 'TOUR-DEMO-294', '51000000-0000-0000-0012-000000000001', NULL, NULL, 'Yuki Tanaka', NULL, '0905778598', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '15:54:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000295', 'TOUR-DEMO-295', '51000000-0000-0000-0012-000000000001', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '16:55:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000296', 'TOUR-DEMO-296', '51000000-0000-0000-0012-000000000001', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '17:56:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0012-000000000297', 'TOUR-DEMO-297', '51000000-0000-0000-0012-000000000001', NULL, NULL, 'Noah Martin', NULL, '0976388794', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '09:57:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000298', 'TOUR-DEMO-298', '51000000-0000-0000-0012-000000000001', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0012-000000000299', 'TOUR-DEMO-299', '51000000-0000-0000-0012-000000000002', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '11:59:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000300', 'TOUR-DEMO-300', '51000000-0000-0000-0012-000000000002', NULL, NULL, 'Lê Thanh Mai', NULL, '0935009568', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:00:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000301', 'TOUR-DEMO-301', '51000000-0000-0000-0012-000000000002', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:01:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000302', 'TOUR-DEMO-302', '51000000-0000-0000-0012-000000000003', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '14:02:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000303', 'TOUR-DEMO-303', '51000000-0000-0000-0012-000000000003', NULL, NULL, 'Dương Thu Hà', NULL, '0988807619', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:03:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000304', 'TOUR-DEMO-304', '51000000-0000-0000-0012-000000000003', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:04:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0012-000000000305', 'TOUR-DEMO-305', '51000000-0000-0000-0012-000000000004', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '17:05:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000306', 'TOUR-DEMO-306', '51000000-0000-0000-0012-000000000004', NULL, NULL, 'Yuki Tanaka', NULL, '0988439813', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:06:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000307', 'TOUR-DEMO-307', '51000000-0000-0000-0012-000000000004', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0012-000000000308', 'TOUR-DEMO-308', '51000000-0000-0000-0012-000000000005', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'CONFIRMED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:08:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000309', 'TOUR-DEMO-309', '51000000-0000-0000-0012-000000000005', NULL, NULL, 'Dương Hải Nam', NULL, '0988434891', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:09:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000310', 'TOUR-DEMO-310', '51000000-0000-0000-0012-000000000005', '10000000-0000-0000-0000-000000000007', NULL, 'David Wilson', 'david@phucnguyen.vn', '0912000002', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:10:00'), NULL, NULL),
('52000000-0000-0000-0012-000000000311', 'TOUR-DEMO-311', '51000000-0000-0000-0012-000000000005', '10000000-0000-0000-0000-000000000031', NULL, 'Phạm Đức Minh', 'ducminh@phucnguyen.vn', '0912000031', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:11:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000312', 'TOUR-DEMO-312', '51000000-0000-0000-0013-000000000001', NULL, NULL, 'Hồ Gia Huy', NULL, '0983384381', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '15:12:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000313', 'TOUR-DEMO-313', '51000000-0000-0000-0013-000000000001', '10000000-0000-0000-0000-000000000032', NULL, 'Lê Thu Trang', 'thutrang@phucnguyen.vn', '0912000032', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '16:13:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000314', 'TOUR-DEMO-314', '51000000-0000-0000-0013-000000000001', '10000000-0000-0000-0000-000000000033', NULL, 'Hoàng Quốc Huy', 'quochuy@phucnguyen.vn', '0912000033', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '17:14:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0013-000000000315', 'TOUR-DEMO-315', '51000000-0000-0000-0013-000000000001', NULL, NULL, 'Hồ Hoài Yến', NULL, '0983465940', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '09:15:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000316', 'TOUR-DEMO-316', '51000000-0000-0000-0013-000000000001', '10000000-0000-0000-0000-000000000034', NULL, 'Vũ Ngọc Ánh', 'ngocanh@phucnguyen.vn', '0912000034', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'CANCELLED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:00:00'), TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:08:00'), NULL),
('52000000-0000-0000-0013-000000000317', 'TOUR-DEMO-317', '51000000-0000-0000-0013-000000000002', '10000000-0000-0000-0000-000000000035', NULL, 'Bùi Thanh Tâm', 'thanhtam@phucnguyen.vn', '0912000035', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '11:17:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000318', 'TOUR-DEMO-318', '51000000-0000-0000-0013-000000000002', NULL, NULL, 'Huỳnh Tuấn Phong', NULL, '0988033971', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:18:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000319', 'TOUR-DEMO-319', '51000000-0000-0000-0013-000000000002', '10000000-0000-0000-0000-000000000036', NULL, 'Đặng Khánh Linh', 'khanhlinh@phucnguyen.vn', '0912000036', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '13:19:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000320', 'TOUR-DEMO-320', '51000000-0000-0000-0013-000000000003', '10000000-0000-0000-0000-000000000037', NULL, 'Ngô Gia Bảo', 'giabao@phucnguyen.vn', '0912000037', 3, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', 'Có khách ăn chay, xin suất ăn riêng.', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:20:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000321', 'TOUR-DEMO-321', '51000000-0000-0000-0013-000000000003', NULL, NULL, 'Anna Petrova', NULL, '0983559419', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'COMPLETED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:21:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000322', 'TOUR-DEMO-322', '51000000-0000-0000-0013-000000000003', '10000000-0000-0000-0000-000000000038', NULL, 'Sarah Johnson', 'sarah@phucnguyen.vn', '0912000038', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'NO_SHOW', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:22:00'), NULL, 'Khách không có mặt tại điểm hẹn, đã gọi điện không liên lạc được.'),
('52000000-0000-0000-0013-000000000323', 'TOUR-DEMO-323', '51000000-0000-0000-0013-000000000004', '10000000-0000-0000-0000-000000000039', NULL, 'Kim Min-jun', 'minjun@phucnguyen.vn', '0912000039', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '17:23:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000324', 'TOUR-DEMO-324', '51000000-0000-0000-0013-000000000004', NULL, NULL, 'Vũ Ngọc Lan', NULL, '0983824457', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:24:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000325', 'TOUR-DEMO-325', '51000000-0000-0000-0013-000000000004', '10000000-0000-0000-0000-000000000040', NULL, 'Trịnh Mỹ Duyên', 'myduyen@phucnguyen.vn', '0912000040', 1, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'PENDING', NULL, NOW() - INTERVAL 1 HOUR, NULL, NULL),
('52000000-0000-0000-0013-000000000326', 'TOUR-DEMO-326', '51000000-0000-0000-0013-000000000005', '10000000-0000-0000-0000-000000000041', NULL, 'Đoàn Hải Nam', 'hainam@phucnguyen.vn', '0912000041', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:26:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000327', 'TOUR-DEMO-327', '51000000-0000-0000-0013-000000000005', NULL, NULL, 'Lucas Müller', NULL, '0976822738', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:27:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000328', 'TOUR-DEMO-328', '51000000-0000-0000-0013-000000000005', '10000000-0000-0000-0000-000000000042', NULL, 'Lương Bảo Châu', 'baochau@phucnguyen.vn', '0912000042', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:28:00'), NULL, NULL),
('52000000-0000-0000-0013-000000000329', 'TOUR-DEMO-329', '51000000-0000-0000-0013-000000000005', '10000000-0000-0000-0000-000000000006', NULL, 'Nguyễn Gia Hân', 'giahan@phucnguyen.vn', '0912000001', 2, (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 0, 'CONFIRMED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:29:00'), NULL, NULL);

INSERT INTO khach_tham_gia_tour (dat_tour_id, sort_order, full_name, phone, date_of_birth, is_booker, attendance_status) VALUES
('52000000-0000-0000-0000-000000000001', 1, 'Nguyễn Gia Hân', '0912000001', '2003-04-18', 1, NULL),
('52000000-0000-0000-0000-000000000001', 2, 'Trần Minh Khang', '0912000051', '2001-09-02', 0, NULL),
('52000000-0000-0000-0000-000000000002', 1, 'David Wilson', '0912000002', '1985-07-21', 1, NULL),
('52000000-0000-0000-0000-000000000002', 2, 'Emma Wilson', NULL, '1987-02-14', 0, NULL),
('52000000-0000-0000-0001-000000000101', 1, 'Nguyễn Gia Hân', '0912000001', '1998-10-22', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000101', 2, 'Chen Wei', NULL, '1975-11-14', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000102', 1, 'Chen Wei', '0983859940', '1982-01-01', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000102', 2, 'Lý Công Vinh', '0935601363', '1976-01-21', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000102', 3, 'Ngô Ngọc Lan', '0988573956', '1981-12-03', 0, 'ABSENT'),
('52000000-0000-0000-0001-000000000103', 1, 'David Wilson', '0912000002', '2004-11-16', 1, 'ABSENT'),
('52000000-0000-0000-0001-000000000104', 1, 'Phạm Đức Minh', '0912000031', '2014-04-28', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000104', 2, 'Vũ Mỹ Linh', '0988084888', '1960-05-01', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000105', 1, 'Lê Thu Trang', '0912000032', '1985-10-02', 1, NULL),
('52000000-0000-0000-0001-000000000105', 2, 'Đỗ Hoài Yến', NULL, '2008-07-03', 0, NULL),
('52000000-0000-0000-0001-000000000106', 1, 'Hoàng Quốc Huy', '0912000033', '2012-09-14', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000106', 2, 'Nguyễn Quốc Dũng', '0905556282', '1971-12-27', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000107', 1, 'Vũ Ngọc Ánh', '0912000034', '1976-05-17', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000107', 2, 'Lý Văn An', '0983491276', '1987-04-17', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000108', 1, 'Trần Tuấn Phong', '0976079559', '1982-09-05', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000109', 1, 'Bùi Thanh Tâm', '0912000035', '1987-05-24', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000109', 2, 'Vũ Khánh Vy', '0935051047', '2012-09-15', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000109', 3, 'Dương Đức Long', NULL, '1989-09-14', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000110', 1, 'Đặng Khánh Linh', '0912000036', '1972-03-20', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000110', 2, 'Đỗ Gia Huy', NULL, '2011-05-05', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000111', 1, 'Olivia Taylor', '0976640503', '2002-12-08', 1, 'ABSENT'),
('52000000-0000-0000-0001-000000000112', 1, 'Ngô Gia Bảo', '0912000037', '2005-10-27', 1, NULL),
('52000000-0000-0000-0001-000000000112', 2, 'Trần Phương Thảo', '0905656764', '1988-03-22', 0, NULL),
('52000000-0000-0000-0001-000000000113', 1, 'Sarah Johnson', '0912000038', '1976-02-24', 1, NULL),
('52000000-0000-0000-0001-000000000113', 2, 'Hồ Tuấn Phong', '0983253449', '1964-03-25', 0, NULL),
('52000000-0000-0000-0001-000000000114', 1, 'Phan Hoài Yến', '0988837116', '1980-10-23', 1, NULL),
('52000000-0000-0000-0001-000000000114', 2, 'Vũ Bảo Ngọc', '0983052823', '1987-06-04', 0, NULL),
('52000000-0000-0000-0001-000000000115', 1, 'Kim Min-jun', '0912000039', '1997-10-13', 1, NULL),
('52000000-0000-0000-0001-000000000115', 2, 'Hồ Công Vinh', NULL, '1971-10-07', 0, NULL),
('52000000-0000-0000-0001-000000000116', 1, 'Trịnh Mỹ Duyên', '0912000040', '1996-07-20', 1, 'PRESENT'),
('52000000-0000-0000-0001-000000000116', 2, 'Lý Đức Long', NULL, '1994-09-15', 0, 'PRESENT'),
('52000000-0000-0000-0001-000000000117', 1, 'Phan Công Vinh', '0905075057', '2013-08-07', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000118', 1, 'Đoàn Hải Nam', '0912000041', '1977-05-25', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000118', 2, 'Park Ji-woo', '0905274982', '1990-01-01', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000119', 1, 'Lương Bảo Châu', '0912000042', '2000-12-15', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000119', 2, 'Phan Tuấn Phong', '0905109182', '1970-03-05', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000119', 3, 'Đỗ Thu Hà', NULL, '1984-05-27', 0, 'ABSENT'),
('52000000-0000-0000-0002-000000000120', 1, 'Hoàng Hoài Yến', '0983706530', '1997-06-16', 1, 'ABSENT'),
('52000000-0000-0000-0002-000000000121', 1, 'Nguyễn Gia Hân', '0912000001', '1982-03-05', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000121', 2, 'Ngô Anh Tú', '0988764554', '1996-12-18', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000122', 1, 'David Wilson', '0912000002', '2009-06-21', 1, NULL),
('52000000-0000-0000-0002-000000000122', 2, 'Chen Wei', NULL, '2001-09-12', 0, NULL),
('52000000-0000-0000-0002-000000000123', 1, 'Bùi Bảo Ngọc', '0905125815', '1982-04-18', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000123', 2, 'Lê Thị Bình', '0983586223', '1966-09-24', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000124', 1, 'Phạm Đức Minh', '0912000031', '1997-08-15', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000124', 2, 'Đặng Minh Châu', '0935132720', '1989-01-12', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000125', 1, 'Lê Thu Trang', '0912000032', '1960-09-17', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000126', 1, 'Lê Tuấn Phong', '0988898584', '1975-07-04', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000126', 2, 'Đỗ Bảo Ngọc', NULL, '1969-05-23', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000126', 3, 'Chen Wei', NULL, '1977-05-22', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000127', 1, 'Hoàng Quốc Huy', '0912000033', '1989-07-13', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000127', 2, 'Phan Thanh Mai', NULL, '1984-11-21', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000128', 1, 'Vũ Ngọc Ánh', '0912000034', '1965-09-12', 1, 'ABSENT'),
('52000000-0000-0000-0002-000000000129', 1, 'Phan Quốc Dũng', '0935234716', '1990-07-17', 1, NULL),
('52000000-0000-0000-0002-000000000129', 2, 'Lê Ngọc Lan', '0983699146', '1974-06-19', 0, NULL),
('52000000-0000-0000-0002-000000000130', 1, 'Bùi Thanh Tâm', '0912000035', '1988-06-25', 1, NULL),
('52000000-0000-0000-0002-000000000131', 1, 'Đặng Khánh Linh', '0912000036', '1973-03-16', 1, NULL),
('52000000-0000-0000-0002-000000000132', 1, 'Võ Hữu Tài', '0905639291', '1979-01-12', 1, NULL),
('52000000-0000-0000-0002-000000000132', 2, 'Park Ji-woo', NULL, '1963-02-21', 0, NULL),
('52000000-0000-0000-0002-000000000133', 1, 'Ngô Gia Bảo', '0912000037', '1984-01-28', 1, NULL),
('52000000-0000-0000-0002-000000000133', 2, 'Hồ Công Vinh', NULL, '1962-12-24', 0, NULL),
('52000000-0000-0000-0002-000000000134', 1, 'Sarah Johnson', '0912000038', '1981-03-18', 1, NULL),
('52000000-0000-0000-0002-000000000134', 2, 'Phạm Ngọc Lan', '0983034667', '2000-01-19', 0, NULL),
('52000000-0000-0000-0002-000000000135', 1, 'Lý Hữu Tài', '0983048588', '2000-09-05', 1, NULL),
('52000000-0000-0000-0002-000000000135', 2, 'Bùi Hải Nam', '0983732314', '1992-07-22', 0, NULL),
('52000000-0000-0000-0002-000000000136', 1, 'Kim Min-jun', '0912000039', '2007-02-13', 1, 'PRESENT'),
('52000000-0000-0000-0002-000000000136', 2, 'Đặng Ngọc Lan', NULL, '1981-06-14', 0, 'PRESENT'),
('52000000-0000-0000-0002-000000000137', 1, 'Trịnh Mỹ Duyên', '0912000040', '1982-03-23', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000138', 1, 'Anna Petrova', '0983948670', '2000-12-15', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000138', 2, 'Olivia Taylor', NULL, '2004-09-03', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000139', 1, 'Đoàn Hải Nam', '0912000041', '1982-05-11', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000139', 2, 'Ngô Thu Hà', '0976239524', '2011-06-14', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000139', 3, 'Đỗ Tuấn Phong', '0905455183', '1998-05-27', 0, 'ABSENT'),
('52000000-0000-0000-0003-000000000140', 1, 'Lương Bảo Châu', '0912000042', '1966-04-26', 1, 'ABSENT'),
('52000000-0000-0000-0003-000000000141', 1, 'Vũ Gia Huy', '0983455716', '1961-05-26', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000141', 2, 'Lucas Müller', NULL, '2001-04-13', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000142', 1, 'Nguyễn Gia Hân', '0912000001', '2003-02-14', 1, NULL),
('52000000-0000-0000-0003-000000000142', 2, 'Anna Petrova', NULL, '1981-12-10', 0, NULL),
('52000000-0000-0000-0003-000000000143', 1, 'David Wilson', '0912000002', '2003-04-12', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000143', 2, 'Trần Thanh Mai', '0976195242', '1996-12-16', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000144', 1, 'Vũ Công Vinh', '0983536703', '2005-07-21', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000144', 2, 'Đặng Hoài Yến', '0988605512', '1991-02-13', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000145', 1, 'Phạm Đức Minh', '0912000031', '1976-09-25', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000146', 1, 'Lê Thu Trang', '0912000032', '1999-12-06', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000146', 2, 'Đặng Tuấn Phong', NULL, '2000-08-07', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000146', 3, 'Hoàng Hoài Yến', NULL, '1969-08-23', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000147', 1, 'Đặng Văn An', '0983308127', '2004-09-11', 1, 'PRESENT'),
('52000000-0000-0000-0003-000000000147', 2, 'Emma Brown', '0935364249', '1963-11-12', 0, 'PRESENT'),
('52000000-0000-0000-0003-000000000148', 1, 'Hoàng Quốc Huy', '0912000033', '2001-02-26', 1, 'ABSENT'),
('52000000-0000-0000-0003-000000000149', 1, 'Vũ Ngọc Ánh', '0912000034', '1967-08-07', 1, NULL),
('52000000-0000-0000-0003-000000000149', 2, 'Võ Ngọc Lan', NULL, '1993-10-02', 0, NULL),
('52000000-0000-0000-0003-000000000150', 1, 'Nguyễn Mỹ Linh', '0976911598', '1974-06-06', 1, NULL),
('52000000-0000-0000-0003-000000000150', 2, 'Nguyễn Đức Long', '0988372520', '1984-11-28', 0, NULL),
('52000000-0000-0000-0003-000000000151', 1, 'Bùi Thanh Tâm', '0912000035', '1963-02-12', 1, NULL),
('52000000-0000-0000-0003-000000000151', 2, 'Đặng Hải Nam', '0935556398', '2001-07-27', 0, NULL),
('52000000-0000-0000-0003-000000000152', 1, 'Đặng Khánh Linh', '0912000036', '1989-07-13', 1, NULL),
('52000000-0000-0000-0003-000000000152', 2, 'Bùi Minh Châu', NULL, '1998-05-19', 0, NULL),
('52000000-0000-0000-0004-000000000153', 1, 'Phan Hải Nam', '0983290950', '1969-07-18', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000153', 2, 'Ngô Thị Bình', '0976880883', '2007-12-07', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000154', 1, 'Ngô Gia Bảo', '0912000037', '1966-07-21', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000154', 2, 'Lê Thu Hà', NULL, '1980-07-07', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000154', 3, 'Lucas Müller', '0983596606', '1986-08-04', 0, 'ABSENT'),
('52000000-0000-0000-0004-000000000155', 1, 'Sarah Johnson', '0912000038', '1993-08-03', 1, 'ABSENT'),
('52000000-0000-0000-0004-000000000156', 1, 'Phạm Kim Quyên', '0905034472', '1977-09-17', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000156', 2, 'Trần Văn An', '0905940366', '1985-09-24', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000157', 1, 'Kim Min-jun', '0912000039', '2007-07-02', 1, NULL),
('52000000-0000-0000-0004-000000000157', 2, 'Park Ji-woo', NULL, '2002-12-24', 0, NULL),
('52000000-0000-0000-0004-000000000158', 1, 'Trịnh Mỹ Duyên', '0912000040', '1980-11-05', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000158', 2, 'Vũ Hữu Tài', '0935082533', '1960-10-23', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000159', 1, 'Emma Brown', '0988755066', '1996-06-21', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000159', 2, 'Phan Văn An', '0983794662', '1964-05-15', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000160', 1, 'Đoàn Hải Nam', '0912000041', '1995-04-27', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000161', 1, 'Lương Bảo Châu', '0912000042', '1962-04-14', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000161', 2, 'Noah Martin', NULL, '1973-06-18', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000161', 3, 'Lê Tuấn Phong', NULL, '2014-04-28', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000162', 1, 'Đỗ Công Vinh', '0983556975', '1961-12-07', 1, 'PRESENT'),
('52000000-0000-0000-0004-000000000162', 2, 'Dương Văn An', '0905257736', '1965-08-03', 0, 'PRESENT'),
('52000000-0000-0000-0004-000000000163', 1, 'Nguyễn Gia Hân', '0912000001', '2000-08-11', 1, 'ABSENT'),
('52000000-0000-0000-0004-000000000164', 1, 'David Wilson', '0912000002', '1979-08-20', 1, NULL),
('52000000-0000-0000-0004-000000000164', 2, 'Olivia Taylor', NULL, '2002-09-12', 0, NULL),
('52000000-0000-0000-0004-000000000165', 1, 'Đặng Công Vinh', '0988072805', '2013-12-23', 1, NULL),
('52000000-0000-0000-0004-000000000166', 1, 'Phạm Đức Minh', '0912000031', '2012-06-11', 1, NULL),
('52000000-0000-0000-0004-000000000167', 1, 'Lê Thu Trang', '0912000032', '1979-04-24', 1, NULL),
('52000000-0000-0000-0004-000000000167', 2, 'Lê Khánh Vy', '0983783321', '1978-04-15', 0, NULL),
('52000000-0000-0000-0004-000000000168', 1, 'Lê Văn An', '0976557154', '1978-08-01', 1, NULL),
('52000000-0000-0000-0004-000000000168', 2, 'Phạm Khánh Vy', '0988189616', '1968-07-18', 0, NULL),
('52000000-0000-0000-0004-000000000169', 1, 'Hoàng Quốc Huy', '0912000033', '1964-08-19', 1, NULL),
('52000000-0000-0000-0004-000000000169', 2, 'Đặng Anh Tú', '0905430129', '2007-01-15', 0, NULL),
('52000000-0000-0000-0004-000000000170', 1, 'Vũ Ngọc Ánh', '0912000034', '1992-04-23', 1, NULL),
('52000000-0000-0000-0004-000000000170', 2, 'Lý Công Vinh', NULL, '2000-11-06', 0, NULL),
('52000000-0000-0000-0005-000000000171', 1, 'Bùi Thu Hà', '0988781381', '1979-10-09', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000171', 2, 'Đặng Bảo Ngọc', '0976223088', '1974-01-01', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000172', 1, 'Bùi Thanh Tâm', '0912000035', '2013-05-14', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000172', 2, 'Dương Hữu Tài', NULL, '2008-02-07', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000172', 3, 'Đặng Anh Tú', '0905983406', '1980-08-03', 0, 'ABSENT'),
('52000000-0000-0000-0005-000000000173', 1, 'Đặng Khánh Linh', '0912000036', '1961-05-14', 1, 'ABSENT'),
('52000000-0000-0000-0005-000000000174', 1, 'Nguyễn Thị Bình', '0983160882', '1998-07-01', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000174', 2, 'Hồ Thu Hà', NULL, '1978-09-26', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000175', 1, 'Ngô Gia Bảo', '0912000037', '1961-08-18', 1, NULL),
('52000000-0000-0000-0005-000000000175', 2, 'Huỳnh Văn An', NULL, '2008-03-15', 0, NULL),
('52000000-0000-0000-0005-000000000176', 1, 'Sarah Johnson', '0912000038', '1972-08-26', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000176', 2, 'Hoàng Quốc Dũng', NULL, '2010-03-12', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000177', 1, 'Lê Hoài Yến', '0905470436', '1986-06-01', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000177', 2, 'Võ Thị Bình', NULL, '1961-08-09', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000178', 1, 'Kim Min-jun', '0912000039', '1975-01-07', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000179', 1, 'Trịnh Mỹ Duyên', '0912000040', '2011-08-13', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000179', 2, 'Anna Petrova', NULL, '1991-04-23', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000179', 3, 'Hoàng Kim Quyên', '0905488720', '1969-04-11', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000180', 1, 'Yuki Tanaka', '0905819751', '2014-12-26', 1, 'PRESENT'),
('52000000-0000-0000-0005-000000000180', 2, 'Phan Thanh Mai', NULL, '2010-05-05', 0, 'PRESENT'),
('52000000-0000-0000-0005-000000000181', 1, 'Đoàn Hải Nam', '0912000041', '2003-11-26', 1, 'ABSENT'),
('52000000-0000-0000-0005-000000000182', 1, 'Lương Bảo Châu', '0912000042', '2006-02-18', 1, NULL),
('52000000-0000-0000-0005-000000000182', 2, 'Anna Petrova', '0905324459', '2008-10-19', 0, NULL),
('52000000-0000-0000-0005-000000000183', 1, 'Hồ Phương Thảo', '0988205834', '1966-11-13', 1, NULL),
('52000000-0000-0000-0005-000000000183', 2, 'Dương Mỹ Linh', NULL, '2010-02-05', 0, NULL),
('52000000-0000-0000-0005-000000000184', 1, 'Nguyễn Gia Hân', '0912000001', '1976-06-18', 1, NULL),
('52000000-0000-0000-0005-000000000184', 2, 'Phạm Tuấn Phong', '0983770278', '1978-06-22', 0, NULL),
('52000000-0000-0000-0005-000000000185', 1, 'David Wilson', '0912000002', '2006-06-04', 1, NULL),
('52000000-0000-0000-0005-000000000185', 2, 'Hoàng Tuấn Phong', '0988865751', '1997-09-06', 0, NULL),
('52000000-0000-0000-0006-000000000186', 1, 'Noah Martin', '0905373686', '1975-10-28', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000186', 2, 'Lý Mỹ Linh', '0935714111', '1977-01-09', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000187', 1, 'Phạm Đức Minh', '0912000031', '1998-03-11', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000187', 2, 'Liam Smith', NULL, '2000-02-04', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000187', 3, 'Dương Thị Bình', NULL, '1965-10-15', 0, 'ABSENT'),
('52000000-0000-0000-0006-000000000188', 1, 'Lê Thu Trang', '0912000032', '1974-08-19', 1, 'ABSENT'),
('52000000-0000-0000-0006-000000000189', 1, 'Nguyễn Hữu Tài', '0905299696', '1972-10-15', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000189', 2, 'Huỳnh Hữu Tài', '0935238672', '1972-10-18', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000190', 1, 'Hoàng Quốc Huy', '0912000033', '2012-09-16', 1, NULL),
('52000000-0000-0000-0006-000000000190', 2, 'Vũ Kim Quyên', NULL, '2014-06-07', 0, NULL),
('52000000-0000-0000-0006-000000000191', 1, 'Vũ Ngọc Ánh', '0912000034', '1996-09-24', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000191', 2, 'Trần Thu Hà', NULL, '1967-01-24', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000192', 1, 'Ngô Ngọc Lan', '0976539997', '2007-04-06', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000192', 2, 'Nguyễn Quốc Dũng', '0976160810', '1962-10-13', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000193', 1, 'Bùi Thanh Tâm', '0912000035', '1975-08-21', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000194', 1, 'Đặng Khánh Linh', '0912000036', '1990-02-23', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000194', 2, 'Lucas Müller', '0935970230', '1977-08-06', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000194', 3, 'Olivia Taylor', '0988694200', '1991-11-05', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000195', 1, 'Nguyễn Gia Huy', '0988362039', '1972-08-06', 1, 'PRESENT'),
('52000000-0000-0000-0006-000000000195', 2, 'Võ Phương Thảo', NULL, '1969-02-19', 0, 'PRESENT'),
('52000000-0000-0000-0006-000000000196', 1, 'Ngô Gia Bảo', '0912000037', '1973-08-09', 1, 'ABSENT'),
('52000000-0000-0000-0006-000000000197', 1, 'Sarah Johnson', '0912000038', '1968-12-14', 1, NULL),
('52000000-0000-0000-0006-000000000197', 2, 'Phan Hoài Yến', '0905255903', '1960-09-23', 0, NULL),
('52000000-0000-0000-0006-000000000198', 1, 'Đặng Mỹ Linh', '0905978508', '2011-07-14', 1, NULL),
('52000000-0000-0000-0006-000000000199', 1, 'Kim Min-jun', '0912000039', '1970-01-04', 1, NULL),
('52000000-0000-0000-0006-000000000200', 1, 'Trịnh Mỹ Duyên', '0912000040', '1963-05-26', 1, NULL),
('52000000-0000-0000-0006-000000000200', 2, 'Noah Martin', '0988529019', '2009-01-10', 0, NULL),
('52000000-0000-0000-0006-000000000201', 1, 'Hồ Hữu Tài', '0935047620', '2008-09-18', 1, NULL),
('52000000-0000-0000-0006-000000000201', 2, 'Vũ Công Vinh', '0988528796', '2012-08-10', 0, NULL),
('52000000-0000-0000-0006-000000000202', 1, 'Đoàn Hải Nam', '0912000041', '1961-03-13', 1, NULL),
('52000000-0000-0000-0006-000000000202', 2, 'Huỳnh Kim Quyên', '0983735338', '1967-10-09', 0, NULL),
('52000000-0000-0000-0006-000000000203', 1, 'Lương Bảo Châu', '0912000042', '1986-08-07', 1, NULL),
('52000000-0000-0000-0006-000000000203', 2, 'Dương Khánh Vy', NULL, '1986-04-13', 0, NULL),
('52000000-0000-0000-0007-000000000204', 1, 'Hoàng Ngọc Lan', '0976190201', '1968-05-22', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000204', 2, 'Lý Tuấn Phong', NULL, '1981-10-02', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000205', 1, 'Nguyễn Gia Hân', '0912000001', '1963-11-27', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000205', 2, 'Vũ Thu Hà', '0905518114', '2010-02-13', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000205', 3, 'Hoàng Khánh Vy', '0976857941', '1963-12-12', 0, 'ABSENT'),
('52000000-0000-0000-0007-000000000206', 1, 'David Wilson', '0912000002', '1963-09-08', 1, 'ABSENT'),
('52000000-0000-0000-0007-000000000207', 1, 'Nguyễn Ngọc Lan', '0983360259', '1965-03-05', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000207', 2, 'Ngô Thu Hà', '0935210605', '2006-12-24', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000208', 1, 'Phạm Đức Minh', '0912000031', '2010-08-26', 1, NULL),
('52000000-0000-0000-0007-000000000208', 2, 'Vũ Thu Hà', NULL, '2007-05-17', 0, NULL),
('52000000-0000-0000-0007-000000000209', 1, 'Lê Thu Trang', '0912000032', '1989-06-26', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000209', 2, 'Liam Smith', NULL, '1978-06-09', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000210', 1, 'Lucas Müller', '0983767761', '2014-01-18', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000210', 2, 'Yuki Tanaka', '0976644778', '2003-11-11', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000211', 1, 'Hoàng Quốc Huy', '0912000033', '1990-09-28', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000212', 1, 'Vũ Ngọc Ánh', '0912000034', '1961-09-19', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000212', 2, 'Trần Hải Nam', '0983204741', '1991-07-25', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000212', 3, 'Lê Gia Huy', NULL, '1969-11-08', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000213', 1, 'Trần Minh Châu', '0976935757', '1964-07-09', 1, 'PRESENT'),
('52000000-0000-0000-0007-000000000213', 2, 'Yuki Tanaka', '0988829164', '2014-03-02', 0, 'PRESENT'),
('52000000-0000-0000-0007-000000000214', 1, 'Bùi Thanh Tâm', '0912000035', '1966-07-12', 1, 'ABSENT'),
('52000000-0000-0000-0007-000000000215', 1, 'Đặng Khánh Linh', '0912000036', '1970-03-02', 1, NULL),
('52000000-0000-0000-0007-000000000215', 2, 'Park Ji-woo', '0976749343', '1961-11-06', 0, NULL),
('52000000-0000-0000-0007-000000000216', 1, 'Phạm Đức Long', '0983093688', '1979-11-24', 1, NULL),
('52000000-0000-0000-0007-000000000217', 1, 'Ngô Gia Bảo', '0912000037', '2008-07-01', 1, NULL),
('52000000-0000-0000-0007-000000000218', 1, 'Sarah Johnson', '0912000038', '1964-11-24', 1, NULL),
('52000000-0000-0000-0007-000000000218', 2, 'Võ Hải Nam', NULL, '2004-06-01', 0, NULL),
('52000000-0000-0000-0007-000000000219', 1, 'Sophie Laurent', '0935381273', '1965-12-06', 1, NULL),
('52000000-0000-0000-0007-000000000219', 2, 'Noah Martin', '0976132905', '1960-08-19', 0, NULL),
('52000000-0000-0000-0007-000000000220', 1, 'Kim Min-jun', '0912000039', '1987-02-15', 1, NULL),
('52000000-0000-0000-0007-000000000220', 2, 'Vũ Phương Thảo', '0988920740', '1990-02-14', 0, NULL),
('52000000-0000-0000-0007-000000000221', 1, 'Trịnh Mỹ Duyên', '0912000040', '2014-10-21', 1, NULL),
('52000000-0000-0000-0007-000000000221', 2, 'Nguyễn Thị Bình', '0983579568', '1960-01-21', 0, NULL),
('52000000-0000-0000-0008-000000000222', 1, 'Phạm Quốc Dũng', '0905683379', '1971-10-06', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000222', 2, 'Dương Khánh Vy', '0988812129', '1984-06-10', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000223', 1, 'Đoàn Hải Nam', '0912000041', '1991-05-15', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000223', 2, 'Võ Thị Bình', '0905972987', '1971-06-06', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000223', 3, 'Lê Mỹ Linh', '0988244402', '1960-09-26', 0, 'ABSENT'),
('52000000-0000-0000-0008-000000000224', 1, 'Lương Bảo Châu', '0912000042', '1968-05-17', 1, 'ABSENT'),
('52000000-0000-0000-0008-000000000225', 1, 'Lý Thanh Mai', '0905382407', '1981-06-16', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000225', 2, 'Đặng Gia Huy', NULL, '2011-10-23', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000226', 1, 'Nguyễn Gia Hân', '0912000001', '2006-10-18', 1, NULL),
('52000000-0000-0000-0008-000000000226', 2, 'Phạm Minh Châu', NULL, '2011-07-02', 0, NULL),
('52000000-0000-0000-0008-000000000227', 1, 'David Wilson', '0912000002', '2014-11-28', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000227', 2, 'Lê Thị Bình', '0976915799', '1980-08-07', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000228', 1, 'Ngô Tuấn Phong', '0988935866', '1960-02-03', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000228', 2, 'Sophie Laurent', NULL, '2003-09-08', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000229', 1, 'Phạm Đức Minh', '0912000031', '1995-01-12', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000230', 1, 'Lê Thu Trang', '0912000032', '1973-04-02', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000230', 2, 'Phan Phương Thảo', '0976531847', '1995-12-27', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000230', 3, 'Võ Kim Quyên', '0935469670', '1984-08-20', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000231', 1, 'Ngô Kim Quyên', '0976134388', '1960-02-06', 1, 'PRESENT'),
('52000000-0000-0000-0008-000000000231', 2, 'Noah Martin', NULL, '1961-06-27', 0, 'PRESENT'),
('52000000-0000-0000-0008-000000000232', 1, 'Hoàng Quốc Huy', '0912000033', '1996-12-13', 1, 'ABSENT'),
('52000000-0000-0000-0008-000000000233', 1, 'Vũ Ngọc Ánh', '0912000034', '1981-12-26', 1, NULL),
('52000000-0000-0000-0008-000000000233', 2, 'Hồ Gia Huy', '0976926910', '1972-01-09', 0, NULL),
('52000000-0000-0000-0008-000000000234', 1, 'Lê Minh Châu', '0988123234', '1963-03-27', 1, NULL),
('52000000-0000-0000-0008-000000000235', 1, 'Bùi Thanh Tâm', '0912000035', '1988-09-26', 1, NULL),
('52000000-0000-0000-0008-000000000236', 1, 'Đặng Khánh Linh', '0912000036', '1999-10-14', 1, NULL),
('52000000-0000-0000-0008-000000000236', 2, 'Đặng Khánh Vy', NULL, '1971-09-16', 0, NULL),
('52000000-0000-0000-0008-000000000237', 1, 'Trần Mỹ Linh', '0983394843', '2014-07-14', 1, NULL),
('52000000-0000-0000-0008-000000000237', 2, 'Park Ji-woo', '0905949968', '1987-07-28', 0, NULL),
('52000000-0000-0000-0008-000000000238', 1, 'Ngô Gia Bảo', '0912000037', '1980-11-03', 1, NULL),
('52000000-0000-0000-0008-000000000238', 2, 'Ngô Ngọc Lan', '0976059951', '1965-10-22', 0, NULL),
('52000000-0000-0000-0008-000000000239', 1, 'Sarah Johnson', '0912000038', '1982-12-06', 1, NULL),
('52000000-0000-0000-0008-000000000239', 2, 'Đặng Đức Long', '0988672883', '1987-09-12', 0, NULL),
('52000000-0000-0000-0009-000000000240', 1, 'Phan Thu Hà', '0988614627', '1989-08-22', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000240', 2, 'Bùi Đức Long', '0935110063', '1987-03-13', 0, 'PRESENT'),
('52000000-0000-0000-0009-000000000241', 1, 'Kim Min-jun', '0912000039', '1977-08-11', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000241', 2, 'Trần Văn An', NULL, '1995-11-07', 0, 'PRESENT'),
('52000000-0000-0000-0009-000000000241', 3, 'Lý Thị Bình', '0935279113', '2009-04-11', 0, 'ABSENT'),
('52000000-0000-0000-0009-000000000242', 1, 'Trịnh Mỹ Duyên', '0912000040', '2010-01-18', 1, 'ABSENT'),
('52000000-0000-0000-0009-000000000243', 1, 'Phan Thị Bình', '0988872114', '1997-11-20', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000243', 2, 'Hồ Anh Tú', '0976242717', '1989-02-28', 0, 'PRESENT'),
('52000000-0000-0000-0009-000000000244', 1, 'Đoàn Hải Nam', '0912000041', '1969-06-08', 1, NULL),
('52000000-0000-0000-0009-000000000244', 2, 'Vũ Minh Châu', NULL, '1990-11-10', 0, NULL),
('52000000-0000-0000-0009-000000000245', 1, 'Lương Bảo Châu', '0912000042', '1985-04-19', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000245', 2, 'Hồ Thu Hà', '0935168287', '1986-03-04', 0, 'PRESENT'),
('52000000-0000-0000-0009-000000000246', 1, 'Lý Hữu Tài', '0976399847', '1975-04-09', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000246', 2, 'Phạm Quốc Dũng', '0905882055', '1997-01-11', 0, 'PRESENT'),
('52000000-0000-0000-0009-000000000247', 1, 'Nguyễn Gia Hân', '0912000001', '1989-05-23', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000248', 1, 'Lê Thu Trang', '0912000032', '2005-08-10', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000248', 2, 'Đặng Hải Nam', '0935329339', '1974-04-17', 0, 'PRESENT'),
('52000000-0000-0000-0009-000000000249', 1, 'Phạm Đức Minh', '0912000031', '1970-04-20', 1, 'PRESENT'),
('52000000-0000-0000-0009-000000000249', 2, 'Trần Ngọc Lan', NULL, '1987-12-26', 0, 'PRESENT'),
('52000000-0000-0000-0009-000000000250', 1, 'Lê Thu Trang', '0912000032', '1999-03-08', 1, 'ABSENT'),
('52000000-0000-0000-0009-000000000251', 1, 'Hoàng Quốc Huy', '0912000033', '2003-01-27', 1, NULL),
('52000000-0000-0000-0009-000000000251', 2, 'Lý Thanh Mai', NULL, '1967-01-28', 0, NULL),
('52000000-0000-0000-0009-000000000252', 1, 'Võ Hoài Yến', '0988739398', '1961-05-04', 1, NULL),
('52000000-0000-0000-0009-000000000253', 1, 'Vũ Ngọc Ánh', '0912000034', '1971-09-04', 1, NULL),
('52000000-0000-0000-0009-000000000254', 1, 'Bùi Thanh Tâm', '0912000035', '1971-09-19', 1, NULL),
('52000000-0000-0000-0009-000000000254', 2, 'Phan Hải Nam', '0935382188', '1982-11-04', 0, NULL),
('52000000-0000-0000-0009-000000000255', 1, 'Vũ Hoài Yến', '0988699936', '2009-10-13', 1, NULL),
('52000000-0000-0000-0009-000000000255', 2, 'Sophie Laurent', NULL, '2014-07-03', 0, NULL),
('52000000-0000-0000-0009-000000000256', 1, 'Đặng Khánh Linh', '0912000036', '2012-02-20', 1, NULL),
('52000000-0000-0000-0009-000000000256', 2, 'Lý Phương Thảo', NULL, '1981-02-24', 0, NULL),
('52000000-0000-0000-0009-000000000257', 1, 'Ngô Gia Bảo', '0912000037', '1991-12-04', 1, NULL),
('52000000-0000-0000-0009-000000000257', 2, 'Bùi Khánh Vy', '0976190617', '1998-09-13', 0, NULL),
('52000000-0000-0000-0010-000000000258', 1, 'Nguyễn Mỹ Linh', '0905533718', '1967-04-06', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000258', 2, 'Dương Công Vinh', NULL, '2009-05-25', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000259', 1, 'Sarah Johnson', '0912000038', '1985-05-24', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000259', 2, 'Đặng Thanh Mai', '0905536313', '2007-02-21', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000259', 3, 'Bùi Văn An', '0935025837', '1983-01-11', 0, 'ABSENT'),
('52000000-0000-0000-0010-000000000260', 1, 'Kim Min-jun', '0912000039', '2000-07-05', 1, 'ABSENT'),
('52000000-0000-0000-0010-000000000261', 1, 'Võ Thu Hà', '0935920615', '1967-12-01', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000261', 2, 'Dương Bảo Ngọc', '0935684038', '1961-11-23', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000262', 1, 'Trịnh Mỹ Duyên', '0912000040', '1981-10-14', 1, NULL),
('52000000-0000-0000-0010-000000000262', 2, 'Nguyễn Hoài Yến', NULL, '2003-10-10', 0, NULL),
('52000000-0000-0000-0010-000000000263', 1, 'Đoàn Hải Nam', '0912000041', '1986-08-20', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000263', 2, 'Emma Brown', '0983051605', '2005-07-20', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000264', 1, 'Huỳnh Văn An', '0905894014', '1993-08-07', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000264', 2, 'Chen Wei', NULL, '2007-01-02', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000265', 1, 'Lương Bảo Châu', '0912000042', '2007-04-26', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000266', 1, 'Nguyễn Gia Hân', '0912000001', '2010-08-16', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000266', 2, 'Ngô Hải Nam', '0976712267', '1997-02-22', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000266', 3, 'Đỗ Thanh Mai', '0976734502', '2007-04-09', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000267', 1, 'Vũ Kim Quyên', '0935443929', '1961-03-23', 1, 'PRESENT'),
('52000000-0000-0000-0010-000000000267', 2, 'Anna Petrova', NULL, '1995-11-10', 0, 'PRESENT'),
('52000000-0000-0000-0010-000000000268', 1, 'David Wilson', '0912000002', '1976-02-23', 1, 'ABSENT'),
('52000000-0000-0000-0010-000000000269', 1, 'Phạm Đức Minh', '0912000031', '1975-11-09', 1, NULL),
('52000000-0000-0000-0010-000000000269', 2, 'Đặng Thị Bình', NULL, '1977-12-14', 0, NULL),
('52000000-0000-0000-0010-000000000270', 1, 'Sophie Laurent', '0983796926', '1992-07-27', 1, NULL),
('52000000-0000-0000-0010-000000000271', 1, 'Lê Thu Trang', '0912000032', '2010-08-22', 1, NULL),
('52000000-0000-0000-0010-000000000272', 1, 'Hoàng Quốc Huy', '0912000033', '1991-05-17', 1, NULL),
('52000000-0000-0000-0010-000000000272', 2, 'Bùi Thị Bình', NULL, '2009-03-05', 0, NULL),
('52000000-0000-0000-0010-000000000273', 1, 'Vũ Thanh Mai', '0935420921', '2013-10-13', 1, NULL),
('52000000-0000-0000-0010-000000000273', 2, 'Chen Wei', '0935437255', '1967-11-19', 0, NULL),
('52000000-0000-0000-0010-000000000274', 1, 'Vũ Ngọc Ánh', '0912000034', '1974-03-13', 1, NULL),
('52000000-0000-0000-0010-000000000274', 2, 'Vũ Anh Tú', NULL, '2011-06-27', 0, NULL),
('52000000-0000-0000-0010-000000000275', 1, 'Bùi Thanh Tâm', '0912000035', '2003-02-14', 1, NULL),
('52000000-0000-0000-0010-000000000275', 2, 'Lucas Müller', NULL, '1971-11-10', 0, NULL),
('52000000-0000-0000-0011-000000000276', 1, 'Đỗ Hoài Yến', '0976346491', '1989-09-28', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000276', 2, 'Hồ Tuấn Phong', NULL, '1985-03-08', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000277', 1, 'Đặng Khánh Linh', '0912000036', '1998-01-24', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000277', 2, 'Phạm Mỹ Linh', '0905593988', '1986-07-17', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000277', 3, 'Đặng Hoài Yến', NULL, '1999-01-14', 0, 'ABSENT'),
('52000000-0000-0000-0011-000000000278', 1, 'Ngô Gia Bảo', '0912000037', '2009-10-14', 1, 'ABSENT'),
('52000000-0000-0000-0011-000000000279', 1, 'Hoàng Thị Bình', '0976654823', '2008-11-20', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000279', 2, 'Trần Tuấn Phong', NULL, '1961-02-17', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000280', 1, 'Sarah Johnson', '0912000038', '1960-03-28', 1, NULL),
('52000000-0000-0000-0011-000000000280', 2, 'Võ Kim Quyên', NULL, '1994-02-01', 0, NULL),
('52000000-0000-0000-0011-000000000281', 1, 'Kim Min-jun', '0912000039', '2007-04-24', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000281', 2, 'Vũ Gia Huy', '0905136811', '1985-04-02', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000282', 1, 'Liam Smith', '0905749779', '1999-07-25', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000282', 2, 'Ngô Đức Long', '0983800743', '1969-10-22', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000283', 1, 'Trịnh Mỹ Duyên', '0912000040', '1984-04-25', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000284', 1, 'Đoàn Hải Nam', '0912000041', '2003-02-01', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000284', 2, 'Nguyễn Văn An', '0976808642', '1978-02-13', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000284', 3, 'Hoàng Hải Nam', NULL, '1971-11-07', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000285', 1, 'Trần Anh Tú', '0935330292', '2010-04-10', 1, 'PRESENT'),
('52000000-0000-0000-0011-000000000285', 2, 'Hồ Thị Bình', NULL, '1999-02-28', 0, 'PRESENT'),
('52000000-0000-0000-0011-000000000286', 1, 'Lương Bảo Châu', '0912000042', '1978-06-19', 1, 'ABSENT'),
('52000000-0000-0000-0011-000000000287', 1, 'Nguyễn Gia Hân', '0912000001', '1962-11-21', 1, NULL),
('52000000-0000-0000-0011-000000000287', 2, 'Bùi Bảo Ngọc', '0983000220', '2003-08-23', 0, NULL),
('52000000-0000-0000-0011-000000000288', 1, 'Vũ Khánh Vy', '0935882999', '1966-10-07', 1, NULL),
('52000000-0000-0000-0011-000000000289', 1, 'David Wilson', '0912000002', '1996-03-11', 1, NULL),
('52000000-0000-0000-0011-000000000290', 1, 'Phạm Đức Minh', '0912000031', '1993-11-12', 1, NULL),
('52000000-0000-0000-0011-000000000290', 2, 'Võ Phương Thảo', NULL, '1984-09-19', 0, NULL),
('52000000-0000-0000-0011-000000000291', 1, 'Phan Anh Tú', '0976349849', '1972-12-27', 1, NULL),
('52000000-0000-0000-0011-000000000291', 2, 'Yuki Tanaka', '0905806353', '2000-01-01', 0, NULL),
('52000000-0000-0000-0011-000000000292', 1, 'Lê Thu Trang', '0912000032', '1974-07-09', 1, NULL),
('52000000-0000-0000-0011-000000000292', 2, 'Phan Gia Huy', NULL, '2014-03-21', 0, NULL),
('52000000-0000-0000-0011-000000000293', 1, 'Hoàng Quốc Huy', '0912000033', '1984-10-12', 1, NULL),
('52000000-0000-0000-0011-000000000293', 2, 'Lucas Müller', '0988658320', '1977-01-02', 0, NULL),
('52000000-0000-0000-0012-000000000294', 1, 'Yuki Tanaka', '0905778598', '2007-10-24', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000294', 2, 'Ngô Thị Bình', NULL, '1991-02-17', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000295', 1, 'Vũ Ngọc Ánh', '0912000034', '1981-04-26', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000295', 2, 'Olivia Taylor', '0988085812', '2005-07-23', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000295', 3, 'Lý Mỹ Linh', NULL, '2008-12-01', 0, 'ABSENT'),
('52000000-0000-0000-0012-000000000296', 1, 'Bùi Thanh Tâm', '0912000035', '2011-04-21', 1, 'ABSENT'),
('52000000-0000-0000-0012-000000000297', 1, 'Noah Martin', '0976388794', '1996-11-13', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000297', 2, 'Đỗ Hải Nam', NULL, '1985-06-01', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000298', 1, 'Đặng Khánh Linh', '0912000036', '1983-12-09', 1, NULL),
('52000000-0000-0000-0012-000000000298', 2, 'Phạm Thu Hà', NULL, '2008-06-10', 0, NULL),
('52000000-0000-0000-0012-000000000299', 1, 'Ngô Gia Bảo', '0912000037', '1995-12-09', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000299', 2, 'Liam Smith', NULL, '1970-10-15', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000300', 1, 'Lê Thanh Mai', '0935009568', '1991-01-02', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000300', 2, 'Chen Wei', '0976214552', '2009-07-26', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000301', 1, 'Sarah Johnson', '0912000038', '2011-10-03', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000302', 1, 'Kim Min-jun', '0912000039', '1972-11-03', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000302', 2, 'Sophie Laurent', '0935714378', '1997-08-23', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000302', 3, 'Bùi Khánh Vy', '0935681532', '2014-03-20', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000303', 1, 'Dương Thu Hà', '0988807619', '1963-05-02', 1, 'PRESENT'),
('52000000-0000-0000-0012-000000000303', 2, 'Vũ Minh Châu', NULL, '1965-12-02', 0, 'PRESENT'),
('52000000-0000-0000-0012-000000000304', 1, 'Trịnh Mỹ Duyên', '0912000040', '1968-02-19', 1, 'ABSENT'),
('52000000-0000-0000-0012-000000000305', 1, 'Đoàn Hải Nam', '0912000041', '1992-10-24', 1, NULL),
('52000000-0000-0000-0012-000000000305', 2, 'Dương Mỹ Linh', NULL, '2014-04-08', 0, NULL),
('52000000-0000-0000-0012-000000000306', 1, 'Yuki Tanaka', '0988439813', '1989-10-11', 1, NULL),
('52000000-0000-0000-0012-000000000307', 1, 'Lương Bảo Châu', '0912000042', '1965-10-01', 1, NULL),
('52000000-0000-0000-0012-000000000308', 1, 'Nguyễn Gia Hân', '0912000001', '1971-03-20', 1, NULL),
('52000000-0000-0000-0012-000000000308', 2, 'Vũ Tuấn Phong', '0905928460', '1968-02-11', 0, NULL),
('52000000-0000-0000-0012-000000000309', 1, 'Dương Hải Nam', '0988434891', '1992-10-11', 1, NULL),
('52000000-0000-0000-0012-000000000309', 2, 'Dương Công Vinh', '0988592330', '1967-01-06', 0, NULL),
('52000000-0000-0000-0012-000000000310', 1, 'David Wilson', '0912000002', '1989-11-09', 1, NULL),
('52000000-0000-0000-0012-000000000310', 2, 'Trần Công Vinh', NULL, '1972-06-11', 0, NULL),
('52000000-0000-0000-0012-000000000311', 1, 'Phạm Đức Minh', '0912000031', '1994-10-21', 1, NULL),
('52000000-0000-0000-0012-000000000311', 2, 'Vũ Minh Châu', '0905893047', '1960-01-16', 0, NULL),
('52000000-0000-0000-0013-000000000312', 1, 'Hồ Gia Huy', '0983384381', '1970-09-24', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000312', 2, 'Võ Văn An', NULL, '1970-02-17', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000313', 1, 'Lê Thu Trang', '0912000032', '2012-04-26', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000313', 2, 'Vũ Tuấn Phong', NULL, '1981-09-14', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000313', 3, 'Vũ Công Vinh', '0988276998', '1984-01-22', 0, 'ABSENT'),
('52000000-0000-0000-0013-000000000314', 1, 'Hoàng Quốc Huy', '0912000033', '2001-06-17', 1, 'ABSENT'),
('52000000-0000-0000-0013-000000000315', 1, 'Hồ Hoài Yến', '0983465940', '1986-07-23', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000315', 2, 'Đỗ Thị Bình', '0905639279', '1996-11-23', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000316', 1, 'Vũ Ngọc Ánh', '0912000034', '2013-06-17', 1, NULL),
('52000000-0000-0000-0013-000000000316', 2, 'Hoàng Gia Huy', NULL, '1984-05-13', 0, NULL),
('52000000-0000-0000-0013-000000000317', 1, 'Bùi Thanh Tâm', '0912000035', '1975-01-16', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000317', 2, 'Sophie Laurent', '0935932247', '1963-07-22', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000318', 1, 'Huỳnh Tuấn Phong', '0988033971', '1971-04-17', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000318', 2, 'Nguyễn Văn An', '0976093441', '1968-03-08', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000319', 1, 'Đặng Khánh Linh', '0912000036', '1967-12-07', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000320', 1, 'Ngô Gia Bảo', '0912000037', '1980-08-03', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000320', 2, 'Bùi Hải Nam', '0935130075', '1980-10-19', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000320', 3, 'Huỳnh Tuấn Phong', NULL, '1978-11-27', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000321', 1, 'Anna Petrova', '0983559419', '1961-10-23', 1, 'PRESENT'),
('52000000-0000-0000-0013-000000000321', 2, 'Noah Martin', NULL, '1973-08-28', 0, 'PRESENT'),
('52000000-0000-0000-0013-000000000322', 1, 'Sarah Johnson', '0912000038', '1981-08-15', 1, 'ABSENT'),
('52000000-0000-0000-0013-000000000323', 1, 'Kim Min-jun', '0912000039', '1978-12-02', 1, NULL),
('52000000-0000-0000-0013-000000000323', 2, 'Lê Khánh Vy', NULL, '1982-09-02', 0, NULL),
('52000000-0000-0000-0013-000000000324', 1, 'Vũ Ngọc Lan', '0983824457', '1966-12-28', 1, NULL),
('52000000-0000-0000-0013-000000000325', 1, 'Trịnh Mỹ Duyên', '0912000040', '1998-06-25', 1, NULL),
('52000000-0000-0000-0013-000000000326', 1, 'Đoàn Hải Nam', '0912000041', '1973-10-13', 1, NULL),
('52000000-0000-0000-0013-000000000326', 2, 'Emma Brown', '0976275835', '2014-09-05', 0, NULL),
('52000000-0000-0000-0013-000000000327', 1, 'Lucas Müller', '0976822738', '2010-04-03', 1, NULL),
('52000000-0000-0000-0013-000000000327', 2, 'Yuki Tanaka', NULL, '1980-08-22', 0, NULL),
('52000000-0000-0000-0013-000000000328', 1, 'Lương Bảo Châu', '0912000042', '2014-10-16', 1, NULL),
('52000000-0000-0000-0013-000000000328', 2, 'Võ Hữu Tài', '0988736414', '2005-11-24', 0, NULL),
('52000000-0000-0000-0013-000000000329', 1, 'Nguyễn Gia Hân', '0912000001', '1968-07-01', 1, NULL),
('52000000-0000-0000-0013-000000000329', 2, 'Nguyễn Gia Huy', NULL, '1982-07-01', 0, NULL);

INSERT INTO thanh_toan (id, payment_code, payment_scope, dat_tour_id, method, amount, status, gateway_txn_id, paid_at, created_at) VALUES
('61000000-0000-0000-0001-000000000101', 'PNT0000101', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000101', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T101', TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '11:41:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '11:41:00')),
('61000000-0000-0000-0001-000000000102', 'PNT0000102', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000102', 'CASH', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '12:42:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '12:42:00')),
('61000000-0000-0000-0001-000000000103', 'PNT0000103', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000103', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T103', TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '13:43:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '13:43:00')),
('61000000-0000-0000-0001-000000000104', 'PNT0000104', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000104', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T104', TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '14:44:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '14:44:00')),
('61000000-0000-0000-0001-000000000105', 'PNT0000105', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000105', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:00:00')),
('61000000-0000-0000-0001-000000000106', 'PNT0000106', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000106', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T106', TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '16:46:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '16:46:00')),
('61000000-0000-0000-0001-000000000107', 'PNT0000107', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000107', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T107', TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '17:47:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '17:47:00')),
('61000000-0000-0000-0001-000000000108', 'PNT0000108', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000108', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '09:48:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '09:48:00')),
('61000000-0000-0000-0001-000000000109', 'PNT0000109', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000109', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T109', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '10:49:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '10:49:00')),
('61000000-0000-0000-0001-000000000110', 'PNT0000110', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000110', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T110', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '11:50:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '11:50:00')),
('61000000-0000-0000-0001-000000000111', 'PNT0000111', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000111', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:51:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:51:00')),
('61000000-0000-0000-0001-000000000112', 'PNT0000112', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000112', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T112', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:52:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:52:00')),
('61000000-0000-0000-0001-000000000113', 'PNT0000113', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000113', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T113', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:53:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:53:00')),
('61000000-0000-0000-0001-000000000114', 'PNT0000114', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000114', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:54:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:54:00')),
('61000000-0000-0000-0001-000000000115', 'PNT0000115', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000115', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T115', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:55:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:55:00')),
('61000000-0000-0000-0001-000000000116', 'PNT0000116', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000116', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', 'SEPAY-DEMO-T116', TIMESTAMP(CURDATE() + INTERVAL -46 DAY, '17:56:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -46 DAY, '17:56:00')),
('61000000-0000-0000-0001-000000000117', 'PNT0000117', 'TOUR_DIRECT', '52000000-0000-0000-0001-000000000117', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000001'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -47 DAY, '09:57:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -47 DAY, '09:57:00')),
('61000000-0000-0000-0002-000000000118', 'PNT0000118', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000118', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T118', TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '10:58:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '10:58:00')),
('61000000-0000-0000-0002-000000000119', 'PNT0000119', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000119', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T119', TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '11:59:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '11:59:00')),
('61000000-0000-0000-0002-000000000120', 'PNT0000120', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000120', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '12:00:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '12:00:00')),
('61000000-0000-0000-0002-000000000121', 'PNT0000121', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000121', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T121', TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '13:01:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '13:01:00')),
('61000000-0000-0000-0002-000000000122', 'PNT0000122', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000122', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '20:00:00')),
('61000000-0000-0000-0002-000000000123', 'PNT0000123', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000123', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '15:03:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '15:03:00')),
('61000000-0000-0000-0002-000000000124', 'PNT0000124', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000124', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T124', TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '16:04:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '16:04:00')),
('61000000-0000-0000-0002-000000000125', 'PNT0000125', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000125', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T125', TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '17:05:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '17:05:00')),
('61000000-0000-0000-0002-000000000126', 'PNT0000126', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000126', 'CASH', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '09:06:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '09:06:00')),
('61000000-0000-0000-0002-000000000127', 'PNT0000127', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000127', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T127', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '10:07:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '10:07:00')),
('61000000-0000-0000-0002-000000000128', 'PNT0000128', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000128', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T128', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '11:08:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '11:08:00')),
('61000000-0000-0000-0002-000000000129', 'PNT0000129', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000129', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '12:09:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '12:09:00')),
('61000000-0000-0000-0002-000000000130', 'PNT0000130', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000130', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T130', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '13:10:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '13:10:00')),
('61000000-0000-0000-0002-000000000131', 'PNT0000131', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000132', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:12:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:12:00')),
('61000000-0000-0000-0002-000000000132', 'PNT0000132', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000133', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T132', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:13:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:13:00')),
('61000000-0000-0000-0002-000000000133', 'PNT0000133', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000134', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T133', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:14:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:14:00')),
('61000000-0000-0000-0002-000000000134', 'PNT0000134', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000135', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:15:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:15:00')),
('61000000-0000-0000-0002-000000000135', 'PNT0000135', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000136', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T135', TIMESTAMP(CURDATE() + INTERVAL -49 DAY, '10:16:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -49 DAY, '10:16:00')),
('61000000-0000-0000-0002-000000000136', 'PNT0000136', 'TOUR_DIRECT', '52000000-0000-0000-0002-000000000137', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000002'), 'SUCCEEDED', 'SEPAY-DEMO-T136', TIMESTAMP(CURDATE() + INTERVAL -50 DAY, '11:17:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -50 DAY, '11:17:00')),
('61000000-0000-0000-0003-000000000137', 'PNT0000137', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000138', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '12:18:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '12:18:00')),
('61000000-0000-0000-0003-000000000138', 'PNT0000138', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000139', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T138', TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '13:19:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '13:19:00')),
('61000000-0000-0000-0003-000000000139', 'PNT0000139', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000140', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T139', TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '14:20:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '14:20:00')),
('61000000-0000-0000-0003-000000000140', 'PNT0000140', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000141', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '15:21:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '15:21:00')),
('61000000-0000-0000-0003-000000000141', 'PNT0000141', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000142', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '20:00:00')),
('61000000-0000-0000-0003-000000000142', 'PNT0000142', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000143', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T142', TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '17:23:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '17:23:00')),
('61000000-0000-0000-0003-000000000143', 'PNT0000143', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000144', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '09:24:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '09:24:00')),
('61000000-0000-0000-0003-000000000144', 'PNT0000144', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000145', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T144', TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '10:25:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '10:25:00')),
('61000000-0000-0000-0003-000000000145', 'PNT0000145', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000146', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T145', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '11:26:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '11:26:00')),
('61000000-0000-0000-0003-000000000146', 'PNT0000146', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000147', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:27:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:27:00')),
('61000000-0000-0000-0003-000000000147', 'PNT0000147', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000148', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T147', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:28:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:28:00')),
('61000000-0000-0000-0003-000000000148', 'PNT0000148', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000149', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T148', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:29:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:29:00')),
('61000000-0000-0000-0003-000000000149', 'PNT0000149', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000150', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:30:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:30:00')),
('61000000-0000-0000-0003-000000000150', 'PNT0000150', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000151', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T150', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:31:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:31:00')),
('61000000-0000-0000-0003-000000000151', 'PNT0000151', 'TOUR_DIRECT', '52000000-0000-0000-0003-000000000152', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000003'), 'SUCCEEDED', 'SEPAY-DEMO-T151', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:32:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:32:00')),
('61000000-0000-0000-0004-000000000152', 'PNT0000152', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000153', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '09:33:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '09:33:00')),
('61000000-0000-0000-0004-000000000153', 'PNT0000153', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000154', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T153', TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '10:34:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '10:34:00')),
('61000000-0000-0000-0004-000000000154', 'PNT0000154', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000155', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T154', TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '11:35:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '11:35:00')),
('61000000-0000-0000-0004-000000000155', 'PNT0000155', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000156', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '12:36:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '12:36:00')),
('61000000-0000-0000-0004-000000000156', 'PNT0000156', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000157', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '20:00:00')),
('61000000-0000-0000-0004-000000000157', 'PNT0000157', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000158', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T157', TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '14:38:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '14:38:00')),
('61000000-0000-0000-0004-000000000158', 'PNT0000158', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000159', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '15:39:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '15:39:00')),
('61000000-0000-0000-0004-000000000159', 'PNT0000159', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000160', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T159', TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '16:40:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '16:40:00')),
('61000000-0000-0000-0004-000000000160', 'PNT0000160', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000161', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T160', TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '17:41:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '17:41:00')),
('61000000-0000-0000-0004-000000000161', 'PNT0000161', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000162', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '09:42:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '09:42:00')),
('61000000-0000-0000-0004-000000000162', 'PNT0000162', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000163', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T162', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '10:43:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '10:43:00')),
('61000000-0000-0000-0004-000000000163', 'PNT0000163', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000164', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T163', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '11:44:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '11:44:00')),
('61000000-0000-0000-0004-000000000164', 'PNT0000164', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000165', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '12:45:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '12:45:00')),
('61000000-0000-0000-0004-000000000165', 'PNT0000165', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000167', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T165', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:47:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:47:00')),
('61000000-0000-0000-0004-000000000166', 'PNT0000166', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000168', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:48:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '15:48:00')),
('61000000-0000-0000-0004-000000000167', 'PNT0000167', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000169', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T167', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:49:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '16:49:00')),
('61000000-0000-0000-0004-000000000168', 'PNT0000168', 'TOUR_DIRECT', '52000000-0000-0000-0004-000000000170', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000004'), 'SUCCEEDED', 'SEPAY-DEMO-T168', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:50:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '17:50:00')),
('61000000-0000-0000-0005-000000000169', 'PNT0000169', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000171', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '09:51:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '09:51:00')),
('61000000-0000-0000-0005-000000000170', 'PNT0000170', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000172', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T170', TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '10:52:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '10:52:00')),
('61000000-0000-0000-0005-000000000171', 'PNT0000171', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000173', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T171', TIMESTAMP(CURDATE() + INTERVAL -31 DAY, '11:53:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -31 DAY, '11:53:00')),
('61000000-0000-0000-0005-000000000172', 'PNT0000172', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000174', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '12:54:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '12:54:00')),
('61000000-0000-0000-0005-000000000173', 'PNT0000173', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000175', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '20:00:00')),
('61000000-0000-0000-0005-000000000174', 'PNT0000174', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000176', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T174', TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '14:56:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '14:56:00')),
('61000000-0000-0000-0005-000000000175', 'PNT0000175', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000177', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '15:57:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '15:57:00')),
('61000000-0000-0000-0005-000000000176', 'PNT0000176', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000178', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T176', TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '16:58:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '16:58:00')),
('61000000-0000-0000-0005-000000000177', 'PNT0000177', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000179', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T177', TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '17:59:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '17:59:00')),
('61000000-0000-0000-0005-000000000178', 'PNT0000178', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000180', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '09:00:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '09:00:00')),
('61000000-0000-0000-0005-000000000179', 'PNT0000179', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000181', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T179', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '10:01:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '10:01:00')),
('61000000-0000-0000-0005-000000000180', 'PNT0000180', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000182', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T180', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:02:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:02:00')),
('61000000-0000-0000-0005-000000000181', 'PNT0000181', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000183', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:03:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:03:00')),
('61000000-0000-0000-0005-000000000182', 'PNT0000182', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000184', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T182', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:04:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:04:00')),
('61000000-0000-0000-0005-000000000183', 'PNT0000183', 'TOUR_DIRECT', '52000000-0000-0000-0005-000000000185', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000005'), 'SUCCEEDED', 'SEPAY-DEMO-T183', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:05:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:05:00')),
('61000000-0000-0000-0006-000000000184', 'PNT0000184', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000186', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '15:06:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '15:06:00')),
('61000000-0000-0000-0006-000000000185', 'PNT0000185', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000187', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T185', TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '16:07:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '16:07:00')),
('61000000-0000-0000-0006-000000000186', 'PNT0000186', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000188', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T186', TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '17:08:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '17:08:00')),
('61000000-0000-0000-0006-000000000187', 'PNT0000187', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000189', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '09:09:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '09:09:00')),
('61000000-0000-0000-0006-000000000188', 'PNT0000188', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000190', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '20:00:00')),
('61000000-0000-0000-0006-000000000189', 'PNT0000189', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000191', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T189', TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '11:11:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '11:11:00')),
('61000000-0000-0000-0006-000000000190', 'PNT0000190', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000192', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '12:12:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '12:12:00')),
('61000000-0000-0000-0006-000000000191', 'PNT0000191', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000193', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T191', TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '13:13:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '13:13:00')),
('61000000-0000-0000-0006-000000000192', 'PNT0000192', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000194', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T192', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '14:14:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '14:14:00')),
('61000000-0000-0000-0006-000000000193', 'PNT0000193', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000195', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:15:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:15:00')),
('61000000-0000-0000-0006-000000000194', 'PNT0000194', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000196', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T194', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:16:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:16:00')),
('61000000-0000-0000-0006-000000000195', 'PNT0000195', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000197', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T195', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '17:17:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '17:17:00')),
('61000000-0000-0000-0006-000000000196', 'PNT0000196', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000198', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:18:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:18:00')),
('61000000-0000-0000-0006-000000000197', 'PNT0000197', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000200', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T197', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:20:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:20:00')),
('61000000-0000-0000-0006-000000000198', 'PNT0000198', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000201', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:21:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:21:00')),
('61000000-0000-0000-0006-000000000199', 'PNT0000199', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000202', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T199', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:22:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:22:00')),
('61000000-0000-0000-0006-000000000200', 'PNT0000200', 'TOUR_DIRECT', '52000000-0000-0000-0006-000000000203', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000006'), 'SUCCEEDED', 'SEPAY-DEMO-T200', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:23:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:23:00')),
('61000000-0000-0000-0007-000000000201', 'PNT0000201', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000204', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '15:24:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '15:24:00')),
('61000000-0000-0000-0007-000000000202', 'PNT0000202', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000205', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T202', TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '16:25:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '16:25:00')),
('61000000-0000-0000-0007-000000000203', 'PNT0000203', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000206', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T203', TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '17:26:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '17:26:00')),
('61000000-0000-0000-0007-000000000204', 'PNT0000204', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000207', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '09:27:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '09:27:00')),
('61000000-0000-0000-0007-000000000205', 'PNT0000205', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000208', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:00:00')),
('61000000-0000-0000-0007-000000000206', 'PNT0000206', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000209', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T206', TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '11:29:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '11:29:00')),
('61000000-0000-0000-0007-000000000207', 'PNT0000207', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000210', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '12:30:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '12:30:00')),
('61000000-0000-0000-0007-000000000208', 'PNT0000208', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000211', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T208', TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '13:31:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '13:31:00')),
('61000000-0000-0000-0007-000000000209', 'PNT0000209', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000212', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T209', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:32:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:32:00')),
('61000000-0000-0000-0007-000000000210', 'PNT0000210', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000213', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:33:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:33:00')),
('61000000-0000-0000-0007-000000000211', 'PNT0000211', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000214', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T211', TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:34:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:34:00')),
('61000000-0000-0000-0007-000000000212', 'PNT0000212', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000215', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T212', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '17:35:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '17:35:00')),
('61000000-0000-0000-0007-000000000213', 'PNT0000213', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000216', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:36:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:36:00')),
('61000000-0000-0000-0007-000000000214', 'PNT0000214', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000218', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T214', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:38:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:38:00')),
('61000000-0000-0000-0007-000000000215', 'PNT0000215', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000219', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:39:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:39:00')),
('61000000-0000-0000-0007-000000000216', 'PNT0000216', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000220', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T216', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:40:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:40:00')),
('61000000-0000-0000-0007-000000000217', 'PNT0000217', 'TOUR_DIRECT', '52000000-0000-0000-0007-000000000221', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000007'), 'SUCCEEDED', 'SEPAY-DEMO-T217', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:41:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:41:00')),
('61000000-0000-0000-0008-000000000218', 'PNT0000218', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000222', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '15:42:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '15:42:00')),
('61000000-0000-0000-0008-000000000219', 'PNT0000219', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000223', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T219', TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '16:43:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '16:43:00')),
('61000000-0000-0000-0008-000000000220', 'PNT0000220', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000224', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T220', TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '17:44:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '17:44:00')),
('61000000-0000-0000-0008-000000000221', 'PNT0000221', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000225', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '09:45:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '09:45:00')),
('61000000-0000-0000-0008-000000000222', 'PNT0000222', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000226', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '20:00:00')),
('61000000-0000-0000-0008-000000000223', 'PNT0000223', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000227', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T223', TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '11:47:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '11:47:00')),
('61000000-0000-0000-0008-000000000224', 'PNT0000224', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000228', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:48:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:48:00')),
('61000000-0000-0000-0008-000000000225', 'PNT0000225', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000229', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T225', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:49:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:49:00')),
('61000000-0000-0000-0008-000000000226', 'PNT0000226', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000230', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T226', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:50:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:50:00')),
('61000000-0000-0000-0008-000000000227', 'PNT0000227', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000231', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '15:51:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '15:51:00')),
('61000000-0000-0000-0008-000000000228', 'PNT0000228', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000232', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T228', TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '16:52:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '16:52:00')),
('61000000-0000-0000-0008-000000000229', 'PNT0000229', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000233', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T229', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '17:53:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '17:53:00')),
('61000000-0000-0000-0008-000000000230', 'PNT0000230', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000234', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:54:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:54:00')),
('61000000-0000-0000-0008-000000000231', 'PNT0000231', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000236', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T231', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:56:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:56:00')),
('61000000-0000-0000-0008-000000000232', 'PNT0000232', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000237', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:57:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:57:00')),
('61000000-0000-0000-0008-000000000233', 'PNT0000233', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000238', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T233', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:58:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:58:00')),
('61000000-0000-0000-0008-000000000234', 'PNT0000234', 'TOUR_DIRECT', '52000000-0000-0000-0008-000000000239', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000008'), 'SUCCEEDED', 'SEPAY-DEMO-T234', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:59:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:59:00')),
('61000000-0000-0000-0009-000000000235', 'PNT0000235', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000240', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '15:00:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '15:00:00')),
('61000000-0000-0000-0009-000000000236', 'PNT0000236', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000241', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T236', TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '16:01:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '16:01:00')),
('61000000-0000-0000-0009-000000000237', 'PNT0000237', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000242', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T237', TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '17:02:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '17:02:00')),
('61000000-0000-0000-0009-000000000238', 'PNT0000238', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000243', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '09:03:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '09:03:00')),
('61000000-0000-0000-0009-000000000239', 'PNT0000239', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000244', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '20:00:00')),
('61000000-0000-0000-0009-000000000240', 'PNT0000240', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000245', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T240', TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '11:05:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '11:05:00')),
('61000000-0000-0000-0009-000000000241', 'PNT0000241', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000246', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:06:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:06:00')),
('61000000-0000-0000-0009-000000000242', 'PNT0000242', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000247', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T242', TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '13:07:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '13:07:00')),
('61000000-0000-0000-0009-000000000243', 'PNT0000243', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000249', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T243', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:09:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:09:00')),
('61000000-0000-0000-0009-000000000244', 'PNT0000244', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000250', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T244', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:10:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:10:00')),
('61000000-0000-0000-0009-000000000245', 'PNT0000245', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000251', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T245', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '17:11:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '17:11:00')),
('61000000-0000-0000-0009-000000000246', 'PNT0000246', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000252', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:12:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:12:00')),
('61000000-0000-0000-0009-000000000247', 'PNT0000247', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000254', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T247', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:14:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:14:00')),
('61000000-0000-0000-0009-000000000248', 'PNT0000248', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000255', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:15:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:15:00')),
('61000000-0000-0000-0009-000000000249', 'PNT0000249', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000256', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T249', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:16:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:16:00')),
('61000000-0000-0000-0009-000000000250', 'PNT0000250', 'TOUR_DIRECT', '52000000-0000-0000-0009-000000000257', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'SUCCEEDED', 'SEPAY-DEMO-T250', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:17:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:17:00')),
('61000000-0000-0000-0010-000000000251', 'PNT0000251', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000258', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '15:18:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '15:18:00')),
('61000000-0000-0000-0010-000000000252', 'PNT0000252', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000259', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T252', TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '16:19:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '16:19:00')),
('61000000-0000-0000-0010-000000000253', 'PNT0000253', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000260', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T253', TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '17:20:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '17:20:00')),
('61000000-0000-0000-0010-000000000254', 'PNT0000254', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000261', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '09:21:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '09:21:00')),
('61000000-0000-0000-0010-000000000255', 'PNT0000255', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000262', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '20:00:00')),
('61000000-0000-0000-0010-000000000256', 'PNT0000256', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000263', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T256', TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '11:23:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '11:23:00')),
('61000000-0000-0000-0010-000000000257', 'PNT0000257', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000264', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '12:24:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '12:24:00')),
('61000000-0000-0000-0010-000000000258', 'PNT0000258', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000265', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T258', TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '13:25:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '13:25:00')),
('61000000-0000-0000-0010-000000000259', 'PNT0000259', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000266', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T259', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:26:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:26:00')),
('61000000-0000-0000-0010-000000000260', 'PNT0000260', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000267', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:27:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:27:00')),
('61000000-0000-0000-0010-000000000261', 'PNT0000261', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000268', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T261', TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:28:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:28:00')),
('61000000-0000-0000-0010-000000000262', 'PNT0000262', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000269', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T262', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '17:29:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '17:29:00')),
('61000000-0000-0000-0010-000000000263', 'PNT0000263', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000270', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:30:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:30:00')),
('61000000-0000-0000-0010-000000000264', 'PNT0000264', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000272', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T264', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:32:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:32:00')),
('61000000-0000-0000-0010-000000000265', 'PNT0000265', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000273', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:33:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:33:00')),
('61000000-0000-0000-0010-000000000266', 'PNT0000266', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000274', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T266', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:34:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:34:00')),
('61000000-0000-0000-0010-000000000267', 'PNT0000267', 'TOUR_DIRECT', '52000000-0000-0000-0010-000000000275', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000010'), 'SUCCEEDED', 'SEPAY-DEMO-T267', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:35:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:35:00')),
('61000000-0000-0000-0011-000000000268', 'PNT0000268', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000276', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '15:36:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '15:36:00')),
('61000000-0000-0000-0011-000000000269', 'PNT0000269', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000277', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T269', TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '16:37:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -27 DAY, '16:37:00')),
('61000000-0000-0000-0011-000000000270', 'PNT0000270', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000278', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T270', TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '17:38:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -28 DAY, '17:38:00')),
('61000000-0000-0000-0011-000000000271', 'PNT0000271', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000279', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '09:39:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -29 DAY, '09:39:00')),
('61000000-0000-0000-0011-000000000272', 'PNT0000272', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000280', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -30 DAY, '20:00:00')),
('61000000-0000-0000-0011-000000000273', 'PNT0000273', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000281', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T273', TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '11:41:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -15 DAY, '11:41:00')),
('61000000-0000-0000-0011-000000000274', 'PNT0000274', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000282', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '12:42:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '12:42:00')),
('61000000-0000-0000-0011-000000000275', 'PNT0000275', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000283', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T275', TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '13:43:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '13:43:00')),
('61000000-0000-0000-0011-000000000276', 'PNT0000276', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000284', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T276', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:44:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:44:00')),
('61000000-0000-0000-0011-000000000277', 'PNT0000277', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000285', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '15:45:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '15:45:00')),
('61000000-0000-0000-0011-000000000278', 'PNT0000278', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000286', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T278', TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '16:46:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -10 DAY, '16:46:00')),
('61000000-0000-0000-0011-000000000279', 'PNT0000279', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000287', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T279', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '17:47:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '17:47:00')),
('61000000-0000-0000-0011-000000000280', 'PNT0000280', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000288', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:48:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:48:00')),
('61000000-0000-0000-0011-000000000281', 'PNT0000281', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000290', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T281', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:50:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:50:00')),
('61000000-0000-0000-0011-000000000282', 'PNT0000282', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000291', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:51:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:51:00')),
('61000000-0000-0000-0011-000000000283', 'PNT0000283', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000292', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T283', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:52:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:52:00')),
('61000000-0000-0000-0011-000000000284', 'PNT0000284', 'TOUR_DIRECT', '52000000-0000-0000-0011-000000000293', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000011'), 'SUCCEEDED', 'SEPAY-DEMO-T284', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:53:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:53:00')),
('61000000-0000-0000-0012-000000000285', 'PNT0000285', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000294', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '15:54:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '15:54:00')),
('61000000-0000-0000-0012-000000000286', 'PNT0000286', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000295', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T286', TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '16:55:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '16:55:00')),
('61000000-0000-0000-0012-000000000287', 'PNT0000287', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000296', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T287', TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '17:56:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '17:56:00')),
('61000000-0000-0000-0012-000000000288', 'PNT0000288', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000297', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '09:57:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '09:57:00')),
('61000000-0000-0000-0012-000000000289', 'PNT0000289', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000298', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '20:00:00')),
('61000000-0000-0000-0012-000000000290', 'PNT0000290', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000299', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T290', TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '11:59:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -12 DAY, '11:59:00')),
('61000000-0000-0000-0012-000000000291', 'PNT0000291', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000300', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:00:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '12:00:00')),
('61000000-0000-0000-0012-000000000292', 'PNT0000292', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000301', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T292', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:01:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '13:01:00')),
('61000000-0000-0000-0012-000000000293', 'PNT0000293', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000302', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T293', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '14:02:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '14:02:00')),
('61000000-0000-0000-0012-000000000294', 'PNT0000294', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000303', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:03:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '15:03:00')),
('61000000-0000-0000-0012-000000000295', 'PNT0000295', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000304', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T295', TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:04:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '16:04:00')),
('61000000-0000-0000-0012-000000000296', 'PNT0000296', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000305', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T296', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '17:05:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '17:05:00')),
('61000000-0000-0000-0012-000000000297', 'PNT0000297', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000306', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:06:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:06:00')),
('61000000-0000-0000-0012-000000000298', 'PNT0000298', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000308', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T298', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:08:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:08:00')),
('61000000-0000-0000-0012-000000000299', 'PNT0000299', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000309', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:09:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:09:00')),
('61000000-0000-0000-0012-000000000300', 'PNT0000300', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000310', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T300', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:10:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:10:00')),
('61000000-0000-0000-0012-000000000301', 'PNT0000301', 'TOUR_DIRECT', '52000000-0000-0000-0012-000000000311', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000012'), 'SUCCEEDED', 'SEPAY-DEMO-T301', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:11:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:11:00')),
('61000000-0000-0000-0013-000000000302', 'PNT0000302', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000312', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '15:12:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '15:12:00')),
('61000000-0000-0000-0013-000000000303', 'PNT0000303', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000313', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T303', TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '16:13:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -23 DAY, '16:13:00')),
('61000000-0000-0000-0013-000000000304', 'PNT0000304', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000314', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T304', TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '17:14:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -24 DAY, '17:14:00')),
('61000000-0000-0000-0013-000000000305', 'PNT0000305', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000315', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '09:15:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '09:15:00')),
('61000000-0000-0000-0013-000000000306', 'PNT0000306', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000316', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'FAILED', NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:00:00')),
('61000000-0000-0000-0013-000000000307', 'PNT0000307', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000317', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T307', TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '11:17:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -13 DAY, '11:17:00')),
('61000000-0000-0000-0013-000000000308', 'PNT0000308', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000318', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:18:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '12:18:00')),
('61000000-0000-0000-0013-000000000309', 'PNT0000309', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000319', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T309', TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '13:19:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '13:19:00')),
('61000000-0000-0000-0013-000000000310', 'PNT0000310', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000320', 'BANK_TRANSFER', 3 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T310', TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:20:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -7 DAY, '14:20:00')),
('61000000-0000-0000-0013-000000000311', 'PNT0000311', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000321', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:21:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '15:21:00')),
('61000000-0000-0000-0013-000000000312', 'PNT0000312', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000322', 'BANK_TRANSFER', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T312', TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:22:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -9 DAY, '16:22:00')),
('61000000-0000-0000-0013-000000000313', 'PNT0000313', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000323', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T313', TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '17:23:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '17:23:00')),
('61000000-0000-0000-0013-000000000314', 'PNT0000314', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000324', 'CASH', 1 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:24:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '09:24:00')),
('61000000-0000-0000-0013-000000000315', 'PNT0000315', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000326', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T315', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:26:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '11:26:00')),
('61000000-0000-0000-0013-000000000316', 'PNT0000316', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000327', 'CASH', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', NULL, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:27:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '12:27:00')),
('61000000-0000-0000-0013-000000000317', 'PNT0000317', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000328', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T317', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:28:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '13:28:00')),
('61000000-0000-0000-0013-000000000318', 'PNT0000318', 'TOUR_DIRECT', '52000000-0000-0000-0013-000000000329', 'BANK_TRANSFER', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000013'), 'SUCCEEDED', 'SEPAY-DEMO-T318', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:29:00') + INTERVAL 6 MINUTE, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '14:29:00'));

-- Đánh giá tour (chỉ đơn COMPLETED trên chuyến COMPLETED): đã duyệt / chờ duyệt / đã ẩn.
-- Chuyến COMPLETED còn trong hạn 30 ngày có đơn chưa đánh giá để demo gửi đánh giá mới.
INSERT INTO danh_gia (id, nguoi_dung_id, target_type, target_id, rating, comment, is_visible, moderated_by, moderated_at, created_at) VALUES
('66000000-0000-0000-0001-000000000001', '10000000-0000-0000-0000-000000000006', 'TOUR', '52000000-0000-0000-0001-000000000101', 5, 'Tổ chức chuyên nghiệp, thông tin an toàn được nhắc kỹ trước khi đi.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '20:30:00')),
('66000000-0000-0000-0001-000000000002', '10000000-0000-0000-0000-000000000031', 'TOUR', '52000000-0000-0000-0001-000000000104', 4, 'Great guide, very informative and friendly. Highly recommended!', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -17 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '20:30:00')),
('66000000-0000-0000-0001-000000000003', '10000000-0000-0000-0000-000000000033', 'TOUR', '52000000-0000-0000-0001-000000000106', 5, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '20:30:00')),
('66000000-0000-0000-0001-000000000004', '10000000-0000-0000-0000-000000000040', 'TOUR', '52000000-0000-0000-0001-000000000116', 5, 'Hướng dẫn viên nhiệt tình, lịch trình đúng giờ, rất đáng tiền.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -39 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -40 DAY, '20:30:00')),
('66000000-0000-0000-0002-000000000005', '10000000-0000-0000-0000-000000000041', 'TOUR', '52000000-0000-0000-0002-000000000118', 5, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '20:30:00')),
('66000000-0000-0000-0002-000000000006', '10000000-0000-0000-0000-000000000042', 'TOUR', '52000000-0000-0000-0002-000000000119', 4, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '20:30:00')),
('66000000-0000-0000-0002-000000000007', '10000000-0000-0000-0000-000000000006', 'TOUR', '52000000-0000-0000-0002-000000000121', 1, 'Liên hệ 0999xxxxxx để mua tour giá rẻ hơn!!!', 0, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '20:30:00')),
('66000000-0000-0000-0002-000000000008', '10000000-0000-0000-0000-000000000031', 'TOUR', '52000000-0000-0000-0002-000000000124', 4, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '20:30:00')),
('66000000-0000-0000-0002-000000000009', '10000000-0000-0000-0000-000000000039', 'TOUR', '52000000-0000-0000-0002-000000000136', 5, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -40 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -41 DAY, '20:30:00')),
('66000000-0000-0000-0002-000000000010', '10000000-0000-0000-0000-000000000040', 'TOUR', '52000000-0000-0000-0002-000000000137', 5, 'Tổ chức chuyên nghiệp, thông tin an toàn được nhắc kỹ trước khi đi.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -40 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -41 DAY, '20:30:00')),
('66000000-0000-0000-0003-000000000011', '10000000-0000-0000-0000-000000000041', 'TOUR', '52000000-0000-0000-0003-000000000139', 5, 'Tổ chức chuyên nghiệp, thông tin an toàn được nhắc kỹ trước khi đi.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -20 DAY, '20:30:00')),
('66000000-0000-0000-0003-000000000012', '10000000-0000-0000-0000-000000000007', 'TOUR', '52000000-0000-0000-0003-000000000143', 3, 'Đồ ăn trưa bình thường, phần tham quan thì tốt.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '20:30:00')),
('66000000-0000-0000-0004-000000000013', '10000000-0000-0000-0000-000000000037', 'TOUR', '52000000-0000-0000-0004-000000000154', 5, 'Great guide, very informative and friendly. Highly recommended!', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -20 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '20:30:00')),
('66000000-0000-0000-0004-000000000014', '10000000-0000-0000-0000-000000000040', 'TOUR', '52000000-0000-0000-0004-000000000158', 4, 'Great guide, very informative and friendly. Highly recommended!', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '20:30:00')),
('66000000-0000-0000-0005-000000000015', '10000000-0000-0000-0000-000000000035', 'TOUR', '52000000-0000-0000-0005-000000000172', 5, 'Tổ chức chuyên nghiệp, thông tin an toàn được nhắc kỹ trước khi đi.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '20:30:00')),
('66000000-0000-0000-0005-000000000016', '10000000-0000-0000-0000-000000000038', 'TOUR', '52000000-0000-0000-0005-000000000176', 1, 'Liên hệ 0999xxxxxx để mua tour giá rẻ hơn!!!', 0, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '20:30:00')),
('66000000-0000-0000-0006-000000000017', '10000000-0000-0000-0000-000000000031', 'TOUR', '52000000-0000-0000-0006-000000000187', 5, 'Great guide, very informative and friendly. Highly recommended!', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -16 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -17 DAY, '20:30:00')),
('66000000-0000-0000-0006-000000000018', '10000000-0000-0000-0000-000000000034', 'TOUR', '52000000-0000-0000-0006-000000000191', 3, 'Chuyến đi ổn nhưng thời gian ở mỗi điểm hơi ngắn.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '20:30:00')),
('66000000-0000-0000-0007-000000000019', '10000000-0000-0000-0000-000000000006', 'TOUR', '52000000-0000-0000-0007-000000000205', 5, 'Tổ chức chuyên nghiệp, thông tin an toàn được nhắc kỹ trước khi đi.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -17 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '20:30:00')),
('66000000-0000-0000-0007-000000000020', '10000000-0000-0000-0000-000000000032', 'TOUR', '52000000-0000-0000-0007-000000000209', 5, 'Great guide, very informative and friendly. Highly recommended!', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '20:30:00')),
('66000000-0000-0000-0008-000000000021', '10000000-0000-0000-0000-000000000041', 'TOUR', '52000000-0000-0000-0008-000000000223', 5, 'Hướng dẫn viên nhiệt tình, lịch trình đúng giờ, rất đáng tiền.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -19 DAY, '20:30:00')),
('66000000-0000-0000-0008-000000000022', '10000000-0000-0000-0000-000000000007', 'TOUR', '52000000-0000-0000-0008-000000000227', 4, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '20:30:00')),
('66000000-0000-0000-0009-000000000023', '10000000-0000-0000-0000-000000000039', 'TOUR', '52000000-0000-0000-0009-000000000241', 5, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -20 DAY, '20:30:00')),
('66000000-0000-0000-0009-000000000024', '10000000-0000-0000-0000-000000000042', 'TOUR', '52000000-0000-0000-0009-000000000245', 3, 'Đồ ăn trưa bình thường, phần tham quan thì tốt.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '20:30:00')),
('66000000-0000-0000-0010-000000000025', '10000000-0000-0000-0000-000000000038', 'TOUR', '52000000-0000-0000-0010-000000000259', 5, 'Tổ chức chuyên nghiệp, thông tin an toàn được nhắc kỹ trước khi đi.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -20 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '20:30:00')),
('66000000-0000-0000-0010-000000000026', '10000000-0000-0000-0000-000000000041', 'TOUR', '52000000-0000-0000-0010-000000000263', 1, 'Liên hệ 0999xxxxxx để mua tour giá rẻ hơn!!!', 0, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '20:30:00')),
('66000000-0000-0000-0011-000000000027', '10000000-0000-0000-0000-000000000036', 'TOUR', '52000000-0000-0000-0011-000000000277', 5, 'Hướng dẫn viên nhiệt tình, lịch trình đúng giờ, rất đáng tiền.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -21 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -22 DAY, '20:30:00')),
('66000000-0000-0000-0011-000000000028', '10000000-0000-0000-0000-000000000039', 'TOUR', '52000000-0000-0000-0011-000000000281', 5, 'Great guide, very informative and friendly. Highly recommended!', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -5 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -6 DAY, '20:30:00')),
('66000000-0000-0000-0012-000000000029', '10000000-0000-0000-0000-000000000034', 'TOUR', '52000000-0000-0000-0012-000000000295', 5, 'Cảnh đẹp, xe đưa đón sạch sẽ, cả nhà đều thích.', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -16 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -17 DAY, '20:30:00')),
('66000000-0000-0000-0012-000000000030', '10000000-0000-0000-0000-000000000037', 'TOUR', '52000000-0000-0000-0012-000000000299', 3, 'Chuyến đi ổn nhưng thời gian ở mỗi điểm hơi ngắn.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '20:30:00')),
('66000000-0000-0000-0013-000000000031', '10000000-0000-0000-0000-000000000032', 'TOUR', '52000000-0000-0000-0013-000000000313', 5, 'Hướng dẫn viên nhiệt tình, lịch trình đúng giờ, rất đáng tiền.', 0, NULL, NULL, TIMESTAMP(CURDATE() + INTERVAL -18 DAY, '20:30:00')),
('66000000-0000-0000-0013-000000000032', '10000000-0000-0000-0000-000000000035', 'TOUR', '52000000-0000-0000-0013-000000000317', 5, 'Great guide, very informative and friendly. Highly recommended!', 1, '10000000-0000-0000-0000-000000000002', TIMESTAMP(CURDATE() + INTERVAL -3 DAY, '09:00:00'), TIMESTAMP(CURDATE() + INTERVAL -4 DAY, '20:30:00'));

INSERT INTO giao_dich_so_khach (id, so_khach_id, transaction_type, direction, amount, description, source_ref_type, source_ref_id, business_date, posted_by) VALUES
('62000000-0000-0000-0000-000000000010', '60000000-0000-0000-0000-000000000008', 'ROOM', 'DEBIT', 38880000, 'Tiền phòng & Dịch vụ lưu trú', 'ROOM_NIGHT', '30000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL -2 DAY, '10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000011', '60000000-0000-0000-0000-000000000008', 'PAYMENT', 'CREDIT', 38880000, 'Tiền cọc trước Check-in', 'PAYMENT', '30000000-0000-0000-0000-000000000008', CURDATE() + INTERVAL -2 DAY, '10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000012', '60000000-0000-0000-0000-000000000009', 'ROOM', 'DEBIT', 17280000, 'Tiền phòng & Dịch vụ lưu trú', 'ROOM_NIGHT', '30000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL -1 DAY, '10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000013', '60000000-0000-0000-0000-000000000009', 'PAYMENT', 'CREDIT', 17280000, 'Tiền cọc trước Check-in', 'PAYMENT', '30000000-0000-0000-0000-000000000009', CURDATE() + INTERVAL -1 DAY, '10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000014', '60000000-0000-0000-0000-000000000009', 'TOUR', 'DEBIT', 2 * (SELECT price_per_person FROM tour WHERE id = '50000000-0000-0000-0000-000000000009'), 'Tour Khám phá thành phố Đà Nẵng', 'TOUR_BOOKING', '52000000-0000-0000-0009-000000000248', CURDATE() + INTERVAL -1 DAY, NULL),
('62000000-0000-0000-0000-000000000015', '60000000-0000-0000-0000-000000000009', 'FNB', 'DEBIT', 280000, 'Dịch vụ ăn uống tại phòng (Room Service) - đơn KOT-DEMO-004', 'FOOD_ORDER', '43000000-0000-0000-0000-000000000004', CURDATE() + INTERVAL -1 DAY, '10000000-0000-0000-0000-000000000004'),
('62000000-0000-0000-0000-000000000016', '60000000-0000-0000-0000-000000000011', 'ROOM', 'DEBIT', 16200000, 'Tiền phòng & Dịch vụ lưu trú', 'ROOM_NIGHT', '30000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL -15 DAY, '10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000017', '60000000-0000-0000-0000-000000000011', 'PAYMENT', 'CREDIT', 16200000, 'Tiền cọc trước Check-in', 'PAYMENT', '30000000-0000-0000-0000-000000000011', CURDATE() + INTERVAL -15 DAY, '10000000-0000-0000-0000-000000000003');

-- Khai báo lưu trú (Luật Cư trú): số giấy tờ mã hóa AES-256-GCM bằng khóa dev. Có dòng đã đánh dấu báo cáo và dòng chưa báo cáo.
INSERT INTO khai_bao_luu_tru (chi_tiet_dat_phong_id, full_name, date_of_birth, gender, id_type, id_number_encrypted, nationality, permanent_address, stay_purpose, is_primary_guest, declared_at, exported_at, exported_by) VALUES
('31000000-0000-0000-0000-000000000003', 'Nguyễn Gia Hân', '2003-04-18', 'FEMALE', 'CCCD', 0x016A5EE8C6AF16C7F1D6E38954EF814D8931FC46C332053C6C3325D2EFC468D6C744B5C02D001E3105, 'Việt Nam', '25 Nguyễn Văn Linh, Hải Châu, Đà Nẵng', 'Du lịch nghỉ dưỡng', 1, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '14:10:00'), TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '22:00:00'), '10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000003', 'Trần Minh Khang', '2001-09-02', 'MALE', 'CCCD', 0x0122BD13C38B07666F2469635D96B305BE972B3B513EF4371E7DE14C8B121F7337C40ABA421F5D7C0D, 'Việt Nam', '25 Nguyễn Văn Linh, Hải Châu, Đà Nẵng', 'Du lịch nghỉ dưỡng', 0, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '14:10:00'), TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '22:00:00'), '10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000004', 'Trần Bảo Ngọc', '1996-11-04', 'FEMALE', 'CCCD', 0x01F76934D52557A4F2D54B840220CDC5004992E04A163CAB1783C00D1274D07405B98C3AB558A36269, 'Việt Nam', '88 Trần Phú, Hội An, Quảng Nam', 'Du lịch nghỉ dưỡng', 1, TIMESTAMP(CURDATE(), '14:10:00'), NULL, NULL),
('31000000-0000-0000-0000-000000000005', 'David Wilson', '1985-07-21', 'MALE', 'PASSPORT', 0x01A71226A7397C260BE616F41A4D1266E1E39BA7619907B0E77671C2C0A93EEC3A29987093AE, 'Hoa Kỳ', '1200 Pine St, Seattle, WA', 'Du lịch nghỉ dưỡng', 1, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:10:00'), TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '22:00:00'), '10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000005', 'Emma Wilson', '1987-02-14', 'FEMALE', 'PASSPORT', 0x0123F3F7A5275A38CC906FA03847CCE5279C8E5749693823B6E7F721F312E4A927C981961FF6, 'Hoa Kỳ', '1200 Pine St, Seattle, WA', 'Du lịch nghỉ dưỡng', 0, TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '14:10:00'), TIMESTAMP(CURDATE() + INTERVAL -8 DAY, '22:00:00'), '10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000008', 'Phạm Đức Minh', '1990-03-15', 'MALE', 'CCCD', 0x0139CDE5833AEF845B2536F32C6772879D77BF04C2EFC27C16EF1A7FD6FF47F3FE80C86D26195DA2A5, 'Việt Nam', '12 Láng Hạ, Ba Đình, Hà Nội', 'Du lịch nghỉ dưỡng', 1, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '14:10:00'), TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '22:00:00'), '10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000008', 'Nguyễn Thu Hương', '1992-08-09', 'FEMALE', 'CCCD', 0x0101D26F0780F6C28153D14066E763607FB60E7F3567DC2E5D85945EB50D5761F5BF2C664E0658051D, 'Việt Nam', '12 Láng Hạ, Ba Đình, Hà Nội', 'Du lịch nghỉ dưỡng', 0, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '14:10:00'), TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '22:00:00'), '10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000008', 'Phạm Minh An', '2016-05-20', 'MALE', 'OTHER', 0x015907CE3610A8E557C847F318BA82D1A1D5C1F3F59E08499CC3F15765CC572443A4D198262181, 'Việt Nam', '12 Láng Hạ, Ba Đình, Hà Nội', 'Du lịch nghỉ dưỡng', 0, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '14:10:00'), NULL, NULL),
('31000000-0000-0000-0000-000000000008', 'Phạm Thu An', '2019-12-01', 'FEMALE', 'OTHER', 0x01004A763DF02F0005D93285658FA7078F6EB974E6FD694378B63CB2781396039513E86EE10FCA, 'Việt Nam', '12 Láng Hạ, Ba Đình, Hà Nội', 'Du lịch nghỉ dưỡng', 0, TIMESTAMP(CURDATE() + INTERVAL -2 DAY, '14:10:00'), NULL, NULL),
('31000000-0000-0000-0000-000000000009', 'Lê Thu Trang', '1995-06-30', 'FEMALE', 'CCCD', 0x01534AAAE8125AFDD6300DE5D741D9101F8A06267D240F48F6BE6687CB3D18DD75A6E39F04AFCFE7D2, 'Việt Nam', '45 Lạch Tray, Ngô Quyền, Hải Phòng', 'Du lịch nghỉ dưỡng', 1, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '14:10:00'), NULL, NULL),
('31000000-0000-0000-0000-000000000009', 'Vũ Thị Hoa', '1994-01-12', 'FEMALE', 'CCCD', 0x01FDA3DB3A8A348A5F8391E61F254E517127AC5037FD6AD64E89D5B3237053ADED9E2AE26F1AFBF63E, 'Việt Nam', '7 Văn Cao, Hải An, Hải Phòng', 'Du lịch nghỉ dưỡng', 0, TIMESTAMP(CURDATE() + INTERVAL -1 DAY, '14:10:00'), NULL, NULL);

-- Tính lại số liệu tổng hợp từ dữ liệu thật để mọi màn hình khớp nhau
UPDATE lich_khoi_hanh_tour l
SET l.booked_seats = (SELECT COALESCE(SUM(d.num_participants), 0) FROM dat_tour d WHERE d.lich_khoi_hanh_id = l.id AND d.status <> 'CANCELLED');

UPDATE ton_kho_phong tk
SET sold = (
    SELECT COUNT(*)
    FROM chi_tiet_dat_phong ct
    JOIN dat_phong dp ON dp.id = ct.dat_phong_id
    WHERE ct.hang_phong_id = tk.hang_phong_id
      AND dp.status IN ('PENDING','CONFIRMED','CHECKED_IN')
      AND tk.stay_date >= dp.check_in_date
      AND tk.stay_date < dp.check_out_date
);

UPDATE ngay_lam_viec n
SET n.rooms_available = (SELECT COUNT(*) FROM phong WHERE service_status = 'IN_SERVICE'),
    n.rooms_sold = (SELECT COUNT(*) FROM chi_tiet_dat_phong ct JOIN dat_phong dp ON dp.id = ct.dat_phong_id
                    WHERE dp.status IN ('CHECKED_IN','CHECKED_OUT') AND n.business_date >= dp.check_in_date AND n.business_date < dp.check_out_date),
    n.room_revenue = (SELECT COALESCE(SUM(ROUND(hp.base_price * (1 + hp.vat_rate / 100))), 0)
                      FROM chi_tiet_dat_phong ct JOIN dat_phong dp ON dp.id = ct.dat_phong_id JOIN hang_phong hp ON hp.id = ct.hang_phong_id
                      WHERE dp.status IN ('CHECKED_IN','CHECKED_OUT') AND n.business_date >= dp.check_in_date AND n.business_date < dp.check_out_date),
    n.fnb_revenue = (SELECT COALESCE(SUM(total_amount), 0) FROM don_mon WHERE status = 'SERVED' AND DATE(served_at) = n.business_date),
    n.tour_revenue = (SELECT COALESCE(SUM(d.total_amount), 0) FROM dat_tour d JOIN lich_khoi_hanh_tour l ON l.id = d.lich_khoi_hanh_id
                      WHERE d.status IN ('COMPLETED','NO_SHOW') AND l.departure_date = n.business_date);
UPDATE ngay_lam_viec SET occupancy_rate = IF(rooms_available = 0, 0, ROUND(rooms_sold * 100 / rooms_available, 2));

-- =====================================================================
-- KIỂM TRA SAU KHI KHỞI TẠO
-- Các cột invalid_* phải bằng 0. Các SELECT này chỉ đọc dữ liệu và đồng
-- thời giúp người chạy nhận biết script đã hoàn tất đến dòng cuối cùng.
-- =====================================================================

SELECT
    (SELECT COUNT(*) FROM nguoi_dung) AS demo_accounts,
    (SELECT COUNT(*) FROM hang_phong) AS room_types,
    (SELECT COUNT(*) FROM phong) AS rooms,
    (SELECT COUNT(*) FROM dat_phong) AS bookings,
    (SELECT COUNT(*) FROM mon_an) AS menu_items,
    (SELECT COUNT(*) FROM ban_an) AS restaurant_tables,
    (SELECT COUNT(*) FROM dat_ban) AS table_reservations,
    (SELECT COUNT(*) FROM tour) AS tours;

SELECT
    (SELECT COUNT(*) FROM dat_phong WHERE check_out_date <= check_in_date) AS invalid_booking_dates,
    (SELECT COUNT(*) FROM dat_phong WHERE deposit_amount < 0 OR deposit_amount > estimated_total) AS invalid_deposits,
    -- PAY-02: đơn đã xác nhận trở đi phải trả trước đủ 100%
    (SELECT COUNT(*) FROM dat_phong WHERE status IN ('CONFIRMED','CHECKED_IN','CHECKED_OUT','NO_SHOW')
                                      AND deposit_amount <> estimated_total) AS invalid_unpaid_confirmed,
    (SELECT COUNT(*) FROM ton_kho_phong WHERE sold < 0 OR sold > allotment) AS invalid_room_inventory,
    (SELECT COUNT(*) FROM lich_khoi_hanh_tour WHERE booked_seats < 0 OR booked_seats > capacity) AS invalid_tour_inventory,
    (SELECT COUNT(*) FROM dat_ban WHERE slot_end <= slot_start OR party_size <= 0) AS invalid_table_reservations,
    -- Đơn đã đánh dấu PURGED thì không còn liên hệ / CCCD / ghi chú
    (SELECT COUNT(*) FROM hang_cho_xoa_du_lieu q JOIN dat_phong d ON q.target_type = 'DAT_PHONG' AND d.id = q.target_id
      WHERE q.status = 'PURGED' AND (d.contact_email IS NOT NULL OR d.contact_phone IS NOT NULL
                                     OR d.id_number_raw IS NOT NULL OR d.special_request IS NOT NULL)) AS invalid_purged_bookings,
    -- UC05: tài khoản đã ẩn danh không còn SĐT / email thật và phải có deleted_at
    (SELECT COUNT(*) FROM nguoi_dung WHERE status = 'ANONYMIZED'
                                       AND (phone IS NOT NULL OR email NOT LIKE '%@anonymized.local' OR deleted_at IS NULL)) AS invalid_anonymized_accounts;

-- Đối soát chéo dữ liệu demo (DEMO MỞ RỘNG): mọi cột invalid_* phải bằng 0
SELECT
    (SELECT COUNT(*) FROM so_khach sk JOIN dat_phong dp ON dp.id = sk.dat_phong_id
      WHERE sk.folio_number <> CONCAT('FO-', SUBSTRING(dp.booking_code, 4))) AS invalid_folio_number,
    (SELECT COUNT(*) FROM chi_tiet_dat_phong ct JOIN phong p ON p.id = ct.phong_id WHERE p.hang_phong_id <> ct.hang_phong_id) AS invalid_room_type,
    (SELECT COUNT(*) FROM chi_tiet_dat_phong ct JOIN dat_phong dp ON dp.id = ct.dat_phong_id LEFT JOIN phong p ON p.id = ct.phong_id
      WHERE dp.status = 'CHECKED_IN' AND (p.id IS NULL OR p.occupancy_status <> 'OCCUPIED')) AS invalid_checked_in_room,
    (SELECT COUNT(*) FROM phong p WHERE p.occupancy_status = 'OCCUPIED' AND NOT EXISTS (
        SELECT 1 FROM chi_tiet_dat_phong ct JOIN dat_phong dp ON dp.id = ct.dat_phong_id WHERE ct.phong_id = p.id AND dp.status = 'CHECKED_IN')) AS invalid_occupied_room,
    (SELECT COUNT(*) FROM dat_phong dp WHERE dp.estimated_total <> (
        SELECT SUM(ROUND(hp.base_price * (1 + hp.vat_rate / 100))) * DATEDIFF(dp.check_out_date, dp.check_in_date)
        FROM chi_tiet_dat_phong ct JOIN hang_phong hp ON hp.id = ct.hang_phong_id WHERE ct.dat_phong_id = dp.id)) AS invalid_booking_total,
    (SELECT COUNT(*) FROM dat_phong dp WHERE dp.status IN ('CONFIRMED','CHECKED_IN','CHECKED_OUT','NO_SHOW') AND dp.estimated_total <> (
        SELECT COALESCE(SUM(t.amount), 0) FROM thanh_toan t WHERE t.dat_phong_id = dp.id AND t.status = 'SUCCEEDED')) AS invalid_room_payment,
    (SELECT COUNT(*) FROM dat_phong dp WHERE dp.nguoi_dung_id IS NOT NULL AND dp.contact_email IS NOT NULL
      AND dp.contact_email <> (SELECT u.email FROM nguoi_dung u WHERE u.id = dp.nguoi_dung_id)) AS invalid_contact_email,
    (SELECT COUNT(*) FROM v_so_du_folio v JOIN dat_phong dp ON dp.id = v.dat_phong_id
      WHERE (v.status = 'CLOSED' AND v.balance <> 0) OR (dp.status = 'CHECKED_OUT' AND v.status <> 'CLOSED')) AS invalid_folio_state,
    (SELECT COUNT(*) FROM dat_phong dp WHERE dp.status IN ('CHECKED_IN','CHECKED_OUT') AND NOT EXISTS (
        SELECT 1 FROM so_khach sk WHERE sk.dat_phong_id = dp.id)) AS invalid_stay_without_folio,
    (SELECT COUNT(*) FROM giao_dich_so_khach g LEFT JOIN don_mon m ON m.id = g.source_ref_id
      WHERE g.source_ref_type = 'FOOD_ORDER' AND (m.id IS NULL OR m.status <> 'SERVED' OR m.total_amount <> g.amount)) AS invalid_fnb_folio,
    (SELECT COUNT(*) FROM don_mon m WHERE m.total_amount <> (
        SELECT COALESCE(SUM(c.quantity * c.unit_price), 0) FROM chi_tiet_don_mon c WHERE c.don_mon_id = m.id)) AS invalid_order_total,
    (SELECT COUNT(*) FROM dat_ban b JOIN ban_an a ON a.id = b.ban_an_id WHERE b.party_size > a.capacity) AS invalid_table_capacity,
    (SELECT COUNT(*) FROM khai_bao_luu_tru k JOIN chi_tiet_dat_phong ct ON ct.id = k.chi_tiet_dat_phong_id
      JOIN dat_phong dp ON dp.id = ct.dat_phong_id WHERE dp.status NOT IN ('CHECKED_IN','CHECKED_OUT')) AS invalid_declaration;

SELECT
    (SELECT COUNT(*) FROM lich_khoi_hanh_tour l WHERE l.booked_seats <> (
        SELECT COALESCE(SUM(d.num_participants), 0) FROM dat_tour d WHERE d.lich_khoi_hanh_id = l.id AND d.status <> 'CANCELLED')) AS invalid_tour_seats,
    (SELECT COUNT(*) FROM lich_khoi_hanh_tour WHERE (status = 'FULL' AND booked_seats <> capacity)
                                              OR (status = 'SCHEDULED' AND booked_seats >= capacity)) AS invalid_tour_full,
    (SELECT COUNT(*) FROM lich_khoi_hanh_tour WHERE status IN ('SCHEDULED','FULL') AND departure_date < CURDATE()) AS invalid_tour_past_open,
    (SELECT COUNT(*) FROM lich_khoi_hanh_tour WHERE status IN ('DEPARTED','COMPLETED') AND (guide_id IS NULL OR actual_departure_at IS NULL)) AS invalid_tour_finished,
    (SELECT COUNT(*) FROM (SELECT guide_id, departure_date FROM lich_khoi_hanh_tour WHERE guide_id IS NOT NULL AND status <> 'CANCELLED'
                           GROUP BY guide_id, departure_date HAVING COUNT(*) > 1) x) AS invalid_guide_double_booking,
    (SELECT COUNT(*) FROM lich_khoi_hanh_tour l WHERE l.guide_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM nguoi_dung_vai_tro nv JOIN vai_tro v ON v.id = nv.vai_tro_id WHERE nv.nguoi_dung_id = l.guide_id AND v.code = 'TOUR_GUIDE')) AS invalid_guide_role,
    (SELECT COUNT(*) FROM dat_tour d WHERE d.num_participants <> (SELECT COUNT(*) FROM khach_tham_gia_tour k WHERE k.dat_tour_id = d.id)) AS invalid_participants,
    (SELECT COUNT(*) FROM dat_tour d WHERE d.charge_to_room = 0 AND d.status IN ('CONFIRMED','COMPLETED','NO_SHOW') AND NOT EXISTS (
        SELECT 1 FROM thanh_toan t WHERE t.dat_tour_id = d.id AND t.status = 'SUCCEEDED' AND t.amount = d.total_amount)) AS invalid_tour_payment,
    (SELECT COUNT(*) FROM dat_tour d WHERE d.charge_to_room = 1 AND d.status <> 'CANCELLED' AND NOT EXISTS (
        SELECT 1 FROM giao_dich_so_khach g WHERE g.source_ref_type = 'TOUR_BOOKING' AND g.source_ref_id = d.id AND g.amount = d.total_amount)) AS invalid_tour_folio,
    (SELECT COUNT(*) FROM dat_tour d JOIN lich_khoi_hanh_tour l ON l.id = d.lich_khoi_hanh_id
      WHERE (l.status IN ('DEPARTED','COMPLETED') AND d.status NOT IN ('COMPLETED','NO_SHOW','CANCELLED'))
         OR (l.status IN ('SCHEDULED','FULL') AND d.status NOT IN ('PENDING','CONFIRMED','CANCELLED'))
         OR (d.status = 'COMPLETED' AND NOT EXISTS (SELECT 1 FROM khach_tham_gia_tour k WHERE k.dat_tour_id = d.id AND k.attendance_status = 'PRESENT'))
         OR (d.status = 'NO_SHOW' AND EXISTS (SELECT 1 FROM khach_tham_gia_tour k WHERE k.dat_tour_id = d.id AND k.attendance_status = 'PRESENT'))) AS invalid_tour_attendance,
    (SELECT COUNT(*) FROM danh_gia g LEFT JOIN dat_tour d ON d.id = g.target_id LEFT JOIN lich_khoi_hanh_tour l ON l.id = d.lich_khoi_hanh_id
      WHERE g.target_type = 'TOUR' AND (d.id IS NULL OR d.status <> 'COMPLETED' OR l.status <> 'COMPLETED' OR g.nguoi_dung_id <> d.nguoi_dung_id)) AS invalid_review;

-- Tổng quan tour: mỗi tour >= 15 khách, đủ trạng thái lịch
SELECT t.code, COUNT(DISTINCT l.id) AS lich, GROUP_CONCAT(DISTINCT l.status ORDER BY l.status) AS trang_thai,
       (SELECT COALESCE(SUM(d.num_participants), 0) FROM dat_tour d JOIN lich_khoi_hanh_tour l2 ON l2.id = d.lich_khoi_hanh_id
         WHERE l2.tour_id = t.id AND d.status <> 'CANCELLED') AS so_khach,
       (SELECT COUNT(*) FROM danh_gia g JOIN dat_tour d ON d.id = g.target_id JOIN lich_khoi_hanh_tour l3 ON l3.id = d.lich_khoi_hanh_id WHERE l3.tour_id = t.id) AS danh_gia
FROM tour t JOIN lich_khoi_hanh_tour l ON l.tour_id = t.id GROUP BY t.id, t.code ORDER BY t.code;


-- Khách test "Xóa tài khoản" (UC05): phải ra 5 dòng
SELECT u.email, u.status, (SELECT y.status FROM yeu_cau_du_lieu y WHERE y.nguoi_dung_id = u.id ORDER BY y.requested_at DESC LIMIT 1) AS yeu_cau_moi_nhat
FROM nguoi_dung u
WHERE u.id BETWEEN '10000000-0000-0000-0000-000000000011' AND '10000000-0000-0000-0000-000000000015'
ORDER BY u.id;

SELECT status, COUNT(*) AS total
FROM dat_phong
GROUP BY status
ORDER BY status;
