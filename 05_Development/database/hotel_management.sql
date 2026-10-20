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
                            CONSTRAINT ck_hang_phong_price CHECK (base_price >= 0)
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
                           contact_name        VARCHAR(150)  NOT NULL,   -- snapshot; UC05 thay bằng Anonymous_<id> khi ẩn danh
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
                           deposit_amount      DECIMAL(15,2) NOT NULL DEFAULT 0,
                           estimated_total     DECIMAL(15,2) NOT NULL DEFAULT 0,
                           special_request     VARCHAR(500)      NULL,
                           cancelled_at        DATETIME          NULL,
                           refund_amount       DECIMAL(15,2)     NULL,   -- Business Rule 3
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
                                  is_primary_guest       TINYINT(1)   NOT NULL DEFAULT 0,
                                  declared_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                  exported_at            DATETIME         NULL,   -- thời điểm đưa vào báo cáo
                                  CONSTRAINT pk_khai_bao_luu_tru PRIMARY KEY (id),
                                  CONSTRAINT fk_kblt_ctdp FOREIGN KEY (chi_tiet_dat_phong_id)
                                      REFERENCES chi_tiet_dat_phong (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE INDEX ix_kblt_declared ON khai_bao_luu_tru (declared_at);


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
                         id               CHAR(36)  NOT NULL DEFAULT (UUID()),
                         nguoi_dung_id    CHAR(36)      NULL,
                         dat_phong_id     CHAR(36)      NULL,   -- khách đang lưu trú
                         ban_an_id        CHAR(36)  NOT NULL,
                         reservation_date DATE      NOT NULL,
                         slot_start       TIME      NOT NULL,
                         slot_end         TIME      NOT NULL,
                         party_size       TINYINT   NOT NULL,
                         contact_name     VARCHAR(150) NOT NULL,
                         contact_phone    VARCHAR(20)  NULL,
                         status           ENUM('CONFIRMED','SEATED','COMPLETED','CANCELLED','NO_SHOW')
                             NOT NULL DEFAULT 'CONFIRMED',
                         note             VARCHAR(300) NULL,
                         created_at       DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         active_slot      CHAR(1) GENERATED ALWAYS AS
                             (IF(status IN ('CANCELLED','NO_SHOW'), NULL, 'Y')) STORED,
                         CONSTRAINT pk_dat_ban PRIMARY KEY (id),
                         CONSTRAINT uq_dat_ban_slot UNIQUE (ban_an_id, reservation_date, slot_start, active_slot),
                         CONSTRAINT fk_db_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                             REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                         CONSTRAINT fk_db_dat_phong FOREIGN KEY (dat_phong_id)
                             REFERENCES dat_phong (id) ON DELETE SET NULL,
                         CONSTRAINT fk_db_ban_an FOREIGN KEY (ban_an_id)
                             REFERENCES ban_an (id) ON DELETE RESTRICT,
                         CONSTRAINT ck_db_slot CHECK (slot_end > slot_start),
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
                         CONSTRAINT fk_dm_nguoi_dung FOREIGN KEY (nguoi_dung_id)
                             REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                         CONSTRAINT fk_dm_handled_by FOREIGN KEY (handled_by)
                             REFERENCES nguoi_dung (id) ON DELETE SET NULL,
                         CONSTRAINT ck_dm_charge_to_room CHECK (charge_to_room = 0 OR dat_phong_id IS NOT NULL)
) ENGINE = InnoDB;

CREATE INDEX ix_don_mon_kitchen ON don_mon (status, ordered_at);
CREATE INDEX ix_don_mon_dat_phong ON don_mon (dat_phong_id);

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
    -- Luật Du lịch 2017, Chương VI: 3 trường bắt buộc hiển thị
                      safety_warning    TEXT          NOT NULL,
                      insurance_info    TEXT          NOT NULL,
                      refund_policy     TEXT          NOT NULL,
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
                          contact_email      VARCHAR(190)  NOT NULL,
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
-- Thanh toán — dùng chung cho đặt cọc lúc booking (UC07) và thanh toán
-- cuối lúc check-out (UC21). refund_of_id phục vụ hoàn cọc (BR3).
-- ---------------------------------------------------------------------
CREATE TABLE thanh_toan (
                            id               CHAR(36)      NOT NULL DEFAULT (UUID()),
                            payment_code     VARCHAR(30)   NOT NULL,
                            payment_scope    ENUM('DEPOSIT','FINAL_INVOICE','TOUR_DIRECT','FNB_DIRECT','REFUND')
                                                           NOT NULL,
                            dat_phong_id     CHAR(36)          NULL,
                            hoa_don_id       CHAR(36)          NULL,
                            dat_tour_id      CHAR(36)          NULL,
                            don_mon_id       CHAR(36)          NULL,
                            method           ENUM('CASH','CARD','VNPAY','STRIPE','BANK_TRANSFER') NOT NULL,
                            amount           DECIMAL(15,2) NOT NULL,
                            currency         CHAR(3)       NOT NULL DEFAULT 'VND',
                            status           ENUM('INITIATED','SUCCEEDED','FAILED','REFUNDED') NOT NULL DEFAULT 'INITIATED',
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
--   Tên -> Anonymous_<8 ký tự đầu id>, Email -> SHA-256(email)@anonymized.local,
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

    UPDATE dong_y_du_lieu
    SET granted = 0, revoked_at = NOW()
    WHERE nguoi_dung_id = p_nguoi_dung_id AND revoked_at IS NULL;

    UPDATE refresh_token
    SET revoked_at = NOW()
    WHERE nguoi_dung_id = p_nguoi_dung_id AND revoked_at IS NULL;

    UPDATE dat_phong
    SET contact_name        = CONCAT('Anonymous_', LEFT(p_nguoi_dung_id, 8)),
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
    SET contact_name  = CONCAT('Anonymous_', LEFT(p_nguoi_dung_id, 8)),
        contact_phone = NULL
    WHERE nguoi_dung_id = p_nguoi_dung_id;

    UPDATE dat_ban
    SET contact_name  = CONCAT('Anonymous_', LEFT(p_nguoi_dung_id, 8)),
        contact_phone = NULL,
        note          = NULL
    WHERE nguoi_dung_id = p_nguoi_dung_id;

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
    SET email              = CONCAT(SHA2(LOWER(email), 256), '@anonymized.local'),
        password_hash      = '!',
        full_name          = CONCAT('Anonymous_', LEFT(id, 8)),
        phone              = NULL,
        verification_token = NULL,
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
('GUEST', 'Khách hàng', 'Vai trò dành cho khách sử dụng dịch vụ nghỉ dưỡng. Người dùng có thể quản lý hồ sơ cá nhân, tìm kiếm hạng phòng, tạo và theo dõi đơn đặt phòng, thanh toán tiền cọc, đặt bàn nhà hàng, đăng ký tour, xem hóa đơn và gửi đánh giá sau khi hoàn thành trải nghiệm. Quyền này không được truy cập khu vực vận hành nội bộ, dữ liệu của khách khác, báo cáo doanh thu hoặc chức năng quản trị hệ thống.'),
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

INSERT INTO hang_phong (id, code, name, description, base_price, max_adults, max_children, bed_type, area_sqm, amenities) VALUES
('20000000-0000-0000-0000-000000000001', 'DLX-GDN', 'Deluxe Garden', 'Deluxe Garden mang đến không gian nghỉ dưỡng thư thái nhìn ra khu vườn nhiệt đới xanh mát của resort. Căn phòng rộng 38 m² được hoàn thiện bằng gỗ tự nhiên, gam màu trung tính và hệ cửa kính lớn giúp tận dụng ánh sáng ban ngày nhưng vẫn giữ được sự riêng tư. Ban công riêng có bàn ghế nhỏ để khách dùng trà, đọc sách hoặc tận hưởng không khí buổi sáng. Bên trong bố trí giường King, khu vực làm việc, ghế thư giãn, minibar, Smart TV và Wi-Fi tốc độ cao. Phòng tắm có bồn tắm, vòi sen tách biệt, áo choàng và bộ tiện nghi chăm sóc cá nhân. Đây là lựa chọn phù hợp cho cặp đôi hoặc gia đình nhỏ muốn nghỉ ngơi trong không gian yên tĩnh, thuận tiện di chuyển đến hồ bơi, nhà hàng và khu vui chơi trung tâm.', 1800000, 2, 1, '1 King', 38, JSON_ARRAY('Wi-Fi', 'Smart TV', 'Ban công', 'Minibar', 'Bồn tắm')),
('20000000-0000-0000-0000-000000000002', 'DLX-OCN', 'Deluxe Ocean', 'Deluxe Ocean sở hữu tầm nhìn rộng hướng thẳng ra biển, nổi bật với ban công riêng đón ánh bình minh và tiếng sóng nhẹ vào mỗi buổi sáng. Không gian 42 m² được thiết kế theo phong cách nghỉ dưỡng hiện đại, sử dụng màu xanh biển, vật liệu gỗ sáng và các chi tiết trang trí lấy cảm hứng từ miền duyên hải. Khách có thể lựa chọn một giường King hoặc hai giường Twin tùy nhu cầu. Phòng được trang bị Smart TV, Wi-Fi tốc độ cao, minibar, bàn làm việc, két an toàn và khu vực ghế ngồi cạnh cửa sổ. Phòng tắm rộng có vòi sen, bồn tắm và đầy đủ vật dụng cao cấp. Hạng phòng phù hợp cho cặp đôi, bạn bè hoặc khách công tác muốn kết hợp tiện nghi, sự thoải mái và trải nghiệm ngắm biển ngay trong phòng.', 2400000, 2, 1, '1 King hoặc 2 Twin', 42, JSON_ARRAY('Hướng biển', 'Wi-Fi', 'Smart TV', 'Ban công', 'Minibar')),
('20000000-0000-0000-0000-000000000003', 'FAM-STE', 'Family Suite', 'Family Suite được thiết kế riêng cho gia đình nhiều thế hệ hoặc nhóm khách có trẻ nhỏ, với diện tích 68 m² và cách bố trí linh hoạt giữa khu vực nghỉ ngơi và sinh hoạt chung. Suite gồm một giường King, hai giường Twin, phòng khách có sofa lớn và bếp nhỏ để chuẩn bị đồ ăn nhẹ. Không gian sử dụng vật liệu an toàn, các góc nội thất bo tròn và có sẵn bộ tiện ích dành cho trẻ em theo yêu cầu. Phòng tắm trang bị bồn tắm, vòi sen riêng và hai khu vực lavabo, giúp gia đình chuẩn bị thuận tiện hơn. Máy pha cà phê, minibar, bàn ăn nhỏ, Smart TV và Wi-Fi tốc độ cao đều được cung cấp. Hạng phòng này phù hợp cho kỳ nghỉ dài ngày, bảo đảm cha mẹ có không gian thư giãn trong khi trẻ vẫn có khu vực sinh hoạt thoải mái và gần gũi.', 3600000, 4, 2, '1 King + 2 Twin', 68, JSON_ARRAY('Phòng khách', 'Bếp nhỏ', 'Bồn tắm', 'Máy pha cà phê', 'Kids kit')),
('20000000-0000-0000-0000-000000000004', 'EXE-STE', 'Executive Suite', 'Executive Suite là lựa chọn cao cấp dành cho khách doanh nhân, khách VIP hoặc cặp đôi mong muốn không gian riêng tư cùng dịch vụ ưu tiên. Suite rộng 82 m² gồm phòng ngủ giường King, phòng khách độc lập, bàn làm việc lớn và khu vực tiếp khách nhìn ra biển. Nội thất kết hợp đá tự nhiên, gỗ tối màu và ánh sáng ấm, tạo cảm giác sang trọng nhưng dễ chịu. Khách được sử dụng Executive Lounge, quầy đồ uống chọn lọc, máy pha cà phê, minibar cao cấp và dịch vụ hỗ trợ hành lý ưu tiên. Phòng tắm có bồn tắm sâu, vòi sen mưa, hai lavabo và bộ sản phẩm chăm sóc cao cấp. Tùy tình trạng phòng, khách có thể được hỗ trợ nhận phòng sớm hoặc trả phòng muộn. Đây là không gian phù hợp để nghỉ dưỡng, làm việc hoặc tiếp đón đối tác trong thời gian lưu trú.', 5200000, 3, 1, '1 King', 82, JSON_ARRAY('Executive lounge', 'Hướng biển', 'Máy pha cà phê', 'Bồn tắm', 'Late checkout')),
('20000000-0000-0000-0000-000000000005', 'PRE-VIL', 'Presidential Villa', 'Presidential Villa là biệt thự nghỉ dưỡng biệt lập rộng 220 m², được thiết kế cho gia đình lớn, nhóm khách cao cấp hoặc những dịp kỷ niệm đặc biệt cần sự riêng tư tuyệt đối. Biệt thự có ba phòng ngủ giường King, phòng khách rộng, khu bếp đầy đủ thiết bị, phòng ăn riêng và khu vực tổ chức tiệc nhỏ. Không gian ngoài trời gồm hồ bơi riêng, sân hiên, ghế tắm nắng và khu vườn được chăm sóc hằng ngày. Khách được phục vụ bởi quản gia theo khung giờ, hỗ trợ chuẩn bị bữa ăn, sắp xếp lịch trình và kết nối xe đưa đón trong resort. Mỗi phòng ngủ có phòng tắm riêng với bồn tắm, vòi sen và tiện nghi cao cấp. Hệ thống giải trí, Wi-Fi, minibar, máy pha cà phê và két an toàn được bố trí đầy đủ, tạo nên trải nghiệm nghỉ dưỡng trọn vẹn, kín đáo và sang trọng.', 12500000, 6, 2, '3 King', 220, JSON_ARRAY('Hồ bơi riêng', 'Quản gia', 'Bếp', 'Phòng ăn', 'Xe đưa đón')),
('20000000-0000-0000-0000-000000000006', 'SUP-GDN', 'Superior Garden', 'Superior Garden là lựa chọn cân bằng giữa chi phí và chất lượng cho khách muốn tận hưởng không gian xanh của resort. Phòng rộng 32 m², bố trí một giường Queen, bàn làm việc nhỏ, ghế thư giãn và cửa sổ lớn nhìn ra vườn cây. Thiết kế sử dụng màu sáng, vật liệu tự nhiên và ánh sáng dịu để tạo cảm giác thoải mái trong cả kỳ nghỉ ngắn lẫn chuyến công tác. Khách được sử dụng Wi-Fi tốc độ cao, Smart TV, minibar, két an toàn và bộ pha trà. Phòng tắm có vòi sen kính, khăn tắm, máy sấy tóc và tiện nghi cá nhân thiết yếu. Hạng phòng phù hợp cho khách đi một mình hoặc cặp đôi, nằm gần khu tiện ích trung tâm và có lối di chuyển thuận tiện đến nhà hàng, hồ bơi và sảnh chính.', 1450000, 2, 0, '1 Queen', 32, JSON_ARRAY('Hướng vườn', 'Wi-Fi', 'Smart TV', 'Minibar', 'Vòi sen')),
('20000000-0000-0000-0000-000000000007', 'OCN-BUN', 'Ocean Bungalow', 'Ocean Bungalow mang đến trải nghiệm nghỉ dưỡng gần biển trong một căn bungalow độc lập có hiên riêng và lối đi ngắn ra bãi cát. Không gian 58 m² gồm giường King, khu ghế ngồi, bàn ăn nhỏ và cửa kính mở rộng để đón gió biển. Nội thất sử dụng gỗ, mây đan và các tông màu cát, tạo cảm giác gần gũi với thiên nhiên nhưng vẫn bảo đảm tiện nghi hiện đại. Phòng tắm có bồn tắm, vòi sen ngoài trời được che chắn và bộ sản phẩm chăm sóc cao cấp. Khách được cung cấp Wi-Fi, Smart TV, máy pha cà phê, minibar và túi đi biển. Hạng phòng phù hợp cho cặp đôi muốn có không gian riêng tư, ngắm bình minh và dễ dàng tham gia các hoạt động biển của resort.', 4300000, 2, 1, '1 King', 58, JSON_ARRAY('Sát biển', 'Hiên riêng', 'Vòi sen ngoài trời', 'Máy pha cà phê', 'Túi đi biển')),
('20000000-0000-0000-0000-000000000008', 'FAM-CON', 'Family Connecting', 'Family Connecting gồm hai phòng ngủ có cửa kết nối bên trong, giúp gia đình ở gần nhau nhưng vẫn duy trì không gian riêng cho cha mẹ và trẻ em. Tổng diện tích 76 m², bố trí một giường King, hai giường Twin, hai phòng tắm và hai khu vực lưu trữ hành lý. Mỗi phòng đều có Smart TV, bàn làm việc, minibar và Wi-Fi tốc độ cao; cửa kết nối có thể khóa riêng khi khách không sử dụng. Resort có thể chuẩn bị nôi, thanh chắn giường và bộ vật dụng trẻ em nếu được yêu cầu trước. Hạng phòng phù hợp cho gia đình từ bốn đến sáu người hoặc hai cặp đôi đi cùng nhau, mang lại sự thuận tiện khi sinh hoạt chung mà không cần đặt hai phòng ở vị trí tách rời.', 4800000, 4, 2, '1 King + 2 Twin', 76, JSON_ARRAY('Phòng kết nối', '2 phòng tắm', '2 Smart TV', 'Kids kit', 'Wi-Fi')),
('20000000-0000-0000-0000-000000000009', 'WELL-STE', 'Wellness Spa Suite', 'Wellness Spa Suite được thiết kế cho kỳ nghỉ phục hồi sức khỏe, kết hợp không gian ngủ yên tĩnh với khu chăm sóc riêng trong phòng. Suite rộng 72 m² có giường King, góc thiền, thảm yoga, bồn tắm ngâm sâu và phòng xông hơi nhỏ. Ánh sáng có thể điều chỉnh theo nhiều chế độ, rèm cản sáng và danh mục gối giúp khách tối ưu giấc ngủ. Minibar ưu tiên đồ uống lành mạnh, trà thảo mộc và nước khoáng; bữa sáng có thể lựa chọn thực đơn cân bằng dinh dưỡng. Gói phòng bao gồm một lần tư vấn wellness ngắn và quyền ưu tiên đặt lịch spa, tùy tình trạng dịch vụ. Đây là lựa chọn phù hợp cho khách muốn nghỉ ngơi sâu, giảm căng thẳng hoặc kết hợp chuyến đi với các hoạt động chăm sóc thể chất nhẹ nhàng.', 6100000, 2, 1, '1 King', 72, JSON_ARRAY('Bồn ngâm', 'Phòng xông hơi', 'Yoga kit', 'Pillow menu', 'Trà thảo mộc'));

INSERT INTO anh_hang_phong (hang_phong_id, image_url, caption, sort_order) VALUES
('20000000-0000-0000-0000-000000000001', 'https://images.unsplash.com/photo-1611892440504-42a792e24d32?auto=format&fit=crop&w=1400&q=80', 'Deluxe Garden – phòng ngủ', 1),
('20000000-0000-0000-0000-000000000001', 'https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=1400&q=80', 'Deluxe Garden – khu vực thư giãn', 2),
('20000000-0000-0000-0000-000000000002', 'https://images.unsplash.com/photo-1578683010236-d716f9a3f461?auto=format&fit=crop&w=1400&q=80', 'Deluxe Ocean – hướng biển', 1),
('20000000-0000-0000-0000-000000000003', 'https://images.unsplash.com/photo-1566665797739-1674de7a421a?auto=format&fit=crop&w=1400&q=80', 'Family Suite – không gian gia đình', 1),
('20000000-0000-0000-0000-000000000004', 'https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=1400&q=80', 'Executive Suite – phòng khách', 1),
('20000000-0000-0000-0000-000000000005', 'https://images.unsplash.com/photo-1600607687939-ce8a6c25118c?auto=format&fit=crop&w=1400&q=80', 'Presidential Villa – hồ bơi riêng', 1),
('20000000-0000-0000-0000-000000000006', 'https://images.unsplash.com/photo-1560185008-b033106af5c3?auto=format&fit=crop&w=1400&q=80', 'Superior Garden – không gian xanh', 1),
('20000000-0000-0000-0000-000000000007', 'https://images.unsplash.com/photo-1499793983690-e29da59ef1c2?auto=format&fit=crop&w=1400&q=80', 'Ocean Bungalow – sát biển', 1),
('20000000-0000-0000-0000-000000000008', 'https://images.unsplash.com/photo-1598928506311-c55ded91a20c?auto=format&fit=crop&w=1400&q=80', 'Family Connecting – phòng gia đình', 1),
('20000000-0000-0000-0000-000000000009', 'https://images.unsplash.com/photo-1631049307264-da0ec9d70304?auto=format&fit=crop&w=1400&q=80', 'Wellness Spa Suite – thư giãn', 1);

INSERT INTO phong (id, hang_phong_id, room_number, floor_no, occupancy_status, housekeeping_status, service_status, note) VALUES
('21000000-0000-0000-0000-000000000001','20000000-0000-0000-0000-000000000001','101',1,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000002','20000000-0000-0000-0000-000000000001','102',1,'OCCUPIED','CLEAN','IN_SERVICE','Khách đang lưu trú'),
('21000000-0000-0000-0000-000000000003','20000000-0000-0000-0000-000000000001','103',1,'VACANT','DIRTY','IN_SERVICE','Chờ housekeeping'),
('21000000-0000-0000-0000-000000000004','20000000-0000-0000-0000-000000000002','201',2,'VACANT','INSPECTED','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000005','20000000-0000-0000-0000-000000000002','202',2,'OCCUPIED','CLEAN','IN_SERVICE','Khách VIP'),
('21000000-0000-0000-0000-000000000006','20000000-0000-0000-0000-000000000002','203',2,'VACANT','CLEAN','OUT_OF_ORDER','Bảo trì điều hòa'),
('21000000-0000-0000-0000-000000000007','20000000-0000-0000-0000-000000000003','301',3,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000008','20000000-0000-0000-0000-000000000003','302',3,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000009','20000000-0000-0000-0000-000000000003','303',3,'VACANT','DIRTY','OUT_OF_SERVICE','Cải tạo nội thất'),
('21000000-0000-0000-0000-000000000010','20000000-0000-0000-0000-000000000004','401',4,'VACANT','INSPECTED','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000011','20000000-0000-0000-0000-000000000004','402',4,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000012','20000000-0000-0000-0000-000000000005','V01',1,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000013','20000000-0000-0000-0000-000000000005','V02',1,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000014','20000000-0000-0000-0000-000000000006','104',1,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000015','20000000-0000-0000-0000-000000000006','105',1,'VACANT','INSPECTED','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000016','20000000-0000-0000-0000-000000000007','B01',1,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000017','20000000-0000-0000-0000-000000000007','B02',1,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000018','20000000-0000-0000-0000-000000000008','304',3,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000019','20000000-0000-0000-0000-000000000008','305',3,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000020','20000000-0000-0000-0000-000000000009','403',4,'VACANT','CLEAN','IN_SERVICE',NULL),
('21000000-0000-0000-0000-000000000021','20000000-0000-0000-0000-000000000009','404',4,'VACANT','CLEAN','IN_SERVICE',NULL);

CALL sp_khoi_tao_ton_kho(CURDATE() - INTERVAL 30 DAY, CURDATE() + INTERVAL 90 DAY);

INSERT INTO gia_phong_theo_ngay (hang_phong_id, rate_date, price)
SELECT id, CURDATE() + INTERVAL 5 DAY, ROUND(base_price * 1.20, -3) FROM hang_phong
UNION ALL SELECT id, CURDATE() + INTERVAL 6 DAY, ROUND(base_price * 1.20, -3) FROM hang_phong
UNION ALL SELECT id, CURDATE() + INTERVAL 30 DAY, ROUND(base_price * 1.35, -3) FROM hang_phong;

INSERT INTO dat_phong (id, booking_code, nguoi_dung_id, contact_name, contact_email, contact_phone, id_number_raw, check_in_date, check_out_date, num_adults, num_children, status, deposit_amount, estimated_total, special_request, cancelled_at, refund_amount, created_by, created_at) VALUES
('30000000-0000-0000-0000-000000000001','BK-DEMO-001','10000000-0000-0000-0000-000000000006','Nguyễn Gia Hân','guest.giahan@demo.phucnguyen.vn','0912000001','079203001234',CURDATE()+INTERVAL 10 DAY,CURDATE()+INTERVAL 13 DAY,2,1,'PENDING',0,5400000,'Cần nôi em bé và phòng yên tĩnh',NULL,NULL,NULL,NOW()-INTERVAL 2 HOUR),
('30000000-0000-0000-0000-000000000002','BK-DEMO-002','10000000-0000-0000-0000-000000000007','David Wilson','guest.david@demo.phucnguyen.vn','0912000002','P12345678',CURDATE()+INTERVAL 3 DAY,CURDATE()+INTERVAL 6 DAY,2,0,'CONFIRMED',2160000,7200000,'Airport pickup at 14:30',NULL,NULL,NULL,NOW()-INTERVAL 2 DAY),
('30000000-0000-0000-0000-000000000003','BK-DEMO-003','10000000-0000-0000-0000-000000000006','Nguyễn Gia Hân','guest.giahan@demo.phucnguyen.vn','0912000001','079203001234',CURDATE()-INTERVAL 1 DAY,CURDATE()+INTERVAL 2 DAY,2,0,'CHECKED_IN',1620000,5400000,'Kỷ niệm ngày cưới',NULL,NULL,NULL,NOW()-INTERVAL 7 DAY),
('30000000-0000-0000-0000-000000000004','BK-DEMO-004',NULL,'Trần Bảo Ngọc',NULL,'0935004004',NULL,CURDATE(),CURDATE()+INTERVAL 1 DAY,1,0,'CHECKED_IN',720000,2400000,'Khách walk-in',NULL,NULL,'10000000-0000-0000-0000-000000000003',NOW()-INTERVAL 4 HOUR),
('30000000-0000-0000-0000-000000000005','BK-DEMO-005','10000000-0000-0000-0000-000000000007','David Wilson','guest.david@demo.phucnguyen.vn','0912000002','P12345678',CURDATE()-INTERVAL 8 DAY,CURDATE()-INTERVAL 5 DAY,2,0,'CHECKED_OUT',2160000,7200000,NULL,NULL,NULL,NULL,NOW()-INTERVAL 20 DAY),
('30000000-0000-0000-0000-000000000006','BK-DEMO-006',NULL,'Phan Đức Long',NULL,'0905666006',NULL,CURDATE()+INTERVAL 15 DAY,CURDATE()+INTERVAL 17 DAY,4,2,'CANCELLED',2160000,7200000,'Gia đình 6 người',NOW()-INTERVAL 1 DAY,2160000,NULL,NOW()-INTERVAL 8 DAY),
('30000000-0000-0000-0000-000000000007','BK-DEMO-007',NULL,'Hoàng Minh Anh','minhanh@example.test','0905777007',NULL,CURDATE()-INTERVAL 2 DAY,CURDATE()+INTERVAL 1 DAY,2,0,'NO_SHOW',540000,1800000,NULL,NULL,0,NULL,NOW()-INTERVAL 12 DAY);

INSERT INTO chi_tiet_dat_phong (id, dat_phong_id, hang_phong_id, phong_id, rate_per_night, actual_check_in, actual_check_out, checked_in_by, checked_out_by) VALUES
('31000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','20000000-0000-0000-0000-000000000001',NULL,1800000,NULL,NULL,NULL,NULL),
('31000000-0000-0000-0000-000000000002','30000000-0000-0000-0000-000000000002','20000000-0000-0000-0000-000000000002',NULL,2400000,NULL,NULL,NULL,NULL),
('31000000-0000-0000-0000-000000000003','30000000-0000-0000-0000-000000000003','20000000-0000-0000-0000-000000000001','21000000-0000-0000-0000-000000000002',1800000,NOW()-INTERVAL 1 DAY,NULL,'10000000-0000-0000-0000-000000000003',NULL),
('31000000-0000-0000-0000-000000000004','30000000-0000-0000-0000-000000000004','20000000-0000-0000-0000-000000000002','21000000-0000-0000-0000-000000000005',2400000,NOW()-INTERVAL 3 HOUR,NULL,'10000000-0000-0000-0000-000000000003',NULL),
('31000000-0000-0000-0000-000000000005','30000000-0000-0000-0000-000000000005','20000000-0000-0000-0000-000000000002','21000000-0000-0000-0000-000000000004',2400000,NOW()-INTERVAL 8 DAY,NOW()-INTERVAL 5 DAY,'10000000-0000-0000-0000-000000000003','10000000-0000-0000-0000-000000000003'),
('31000000-0000-0000-0000-000000000006','30000000-0000-0000-0000-000000000006','20000000-0000-0000-0000-000000000003',NULL,3600000,NULL,NULL,NULL,NULL),
('31000000-0000-0000-0000-000000000007','30000000-0000-0000-0000-000000000007','20000000-0000-0000-0000-000000000001',NULL,1800000,NULL,NULL,NULL,NULL);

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
SELECT '40000000-0000-0000-0000-000000000001', id, 'APP-001', 'Gỏi cuốn tôm', 'Gỏi cuốn được chuẩn bị ngay khi khách gọi để bánh tráng giữ độ mềm và phần rau luôn tươi. Mỗi cuốn gồm tôm hấp ngọt tự nhiên, bún gạo, xà lách, hẹ, rau thơm và một lát xoài xanh tạo vị thanh nhẹ. Món ăn được phục vụ cùng sốt đậu phộng rang xay, pha theo công thức riêng với độ béo vừa phải, thêm chút mè và ớt riêng bên ngoài để khách chủ động điều chỉnh. Đây là món khai vị nhẹ, ít dầu, phù hợp dùng chung hoặc bắt đầu bữa ăn trong ngày nóng. Khách có dị ứng đậu phộng, hải sản hoặc cần phiên bản không cay nên thông báo trước để bếp chuẩn bị loại sốt và nguyên liệu thay thế phù hợp.', 125000, 'https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=900&q=80', 12, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000002', id, 'MAIN-001', 'Cá chẽm nướng lá chuối', 'Cá chẽm tươi được sơ chế trong ngày, ướp nhẹ với sả, nghệ, gừng và các loại gia vị địa phương trước khi gói trong lá chuối rồi nướng chậm. Phương pháp này giúp thịt cá giữ độ ẩm, vị ngọt và mùi thơm tự nhiên mà không cần sử dụng quá nhiều dầu. Món chính được phục vụ cùng rau củ theo mùa, cơm thơm và chén nước mắm chua ngọt pha riêng. Nhân viên sẽ mở lớp lá chuối tại bàn để giữ trọn hương thơm khi thưởng thức. Khẩu phần phù hợp cho một người dùng no hoặc hai người dùng chung cùng món phụ. Cá có thể còn xương nhỏ; khách có dị ứng hải sản hoặc cần điều chỉnh độ mặn vui lòng báo trước cho nhà hàng.', 385000, 'https://images.unsplash.com/photo-1519708227418-c8fd9a32b7a2?auto=format&fit=crop&w=900&q=80', 25, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000003', id, 'MAIN-002', 'Mì Quảng Phúc Nguyên', 'Mì Quảng Phúc Nguyên được xây dựng từ hương vị miền Trung truyền thống với sợi mì gạo bản rộng, thịt gà ta mềm, tôm tươi và phần nước dùng cô đặc nấu từ xương cùng gia vị rang. Tô mì được hoàn thiện bằng đậu phộng, bánh tráng mè nướng, hành lá, rau thơm và đĩa rau sống ăn kèm. Lượng nước dùng vừa đủ bao quanh sợi mì, đậm đà nhưng không quá mặn, phù hợp cho cả bữa trưa và bữa tối. Khách có thể yêu cầu giảm cay, bỏ đậu phộng hoặc tách bánh tráng riêng. Phiên bản tiêu chuẩn có sử dụng hải sản, đậu phộng và nước mắm; vui lòng thông báo tình trạng dị ứng để bếp tư vấn phương án thay thế an toàn trước khi xác nhận món.', 185000, 'https://images.unsplash.com/photo-1559314809-0d155014e29e?auto=format&fit=crop&w=900&q=80', 18, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000004', id, 'DES-001', 'Chè xoài trân châu', 'Món tráng miệng kết hợp xoài chín xay mịn, những miếng xoài tươi cắt nhỏ, nước cốt dừa và trân châu nấu trong ngày. Vị ngọt được điều chỉnh vừa phải để giữ hương thơm tự nhiên của trái cây, trong khi nước cốt dừa tạo độ béo nhẹ và kết cấu mềm mượt. Chè được phục vụ lạnh trong ly thủy tinh, trang trí bằng lá bạc hà và một ít dừa sấy. Đây là lựa chọn phù hợp để kết thúc bữa ăn nhiều gia vị hoặc dùng như món giải nhiệt buổi chiều. Sản phẩm có thành phần từ dừa và sữa; khách ăn thuần chay, không sử dụng sữa hoặc cần giảm đường có thể yêu cầu nhân viên kiểm tra phiên bản phù hợp tại thời điểm gọi món.', 95000, 'https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=900&q=80', 8, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000005', id, 'DRK-001', 'Nước ép nhiệt đới', 'Nước ép nhiệt đới được pha từ dứa chín, cam tươi và chanh dây, ép theo từng lượt gọi để giữ màu sắc, hương thơm và vị chua ngọt tự nhiên. Công thức tiêu chuẩn không dùng hương liệu nhân tạo; một lượng nhỏ syrup chỉ được thêm khi trái cây có độ chua cao và có thể bỏ hoàn toàn theo yêu cầu. Thức uống được phục vụ lạnh cùng đá riêng, trang trí bằng lát cam và lá bạc hà. Sự kết hợp giữa dứa, cam và chanh dây tạo cảm giác sảng khoái, phù hợp dùng tại hồ bơi, trong bữa sáng hoặc kèm các món nướng. Khách cần kiểm soát đường, không dùng đá hoặc muốn điều chỉnh tỷ lệ từng loại trái cây có thể ghi chú khi gọi món.', 85000, 'https://images.unsplash.com/photo-1621263764928-df1444c5e859?auto=format&fit=crop&w=900&q=80', 5, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000006', id, 'DRK-002', 'Cà phê muối', 'Cà phê muối sử dụng hạt Robusta rang vừa, pha đậm theo kiểu phin Việt Nam rồi phủ một lớp kem sữa có vị mặn nhẹ. Sự cân bằng giữa vị đắng của cà phê, vị béo của kem và một chút muối giúp hậu vị tròn hơn mà không làm mất mùi hạt rang. Thức uống có thể phục vụ nóng hoặc lạnh, kèm đường riêng để khách tự điều chỉnh. Đây là lựa chọn phù hợp cho buổi sáng hoặc đầu giờ chiều, tuy nhiên hàm lượng caffeine tương đối cao. Món tiêu chuẩn có sữa và sản phẩm từ sữa; khách không dung nạp lactose hoặc muốn dùng sữa thực vật nên hỏi nhân viên về nguyên liệu thay thế. Trạng thái tạm hết trong dữ liệu demo dùng để kiểm thử giao diện món không khả dụng.', 75000, NULL, 7, 0 FROM nhom_mon_an WHERE name='Đồ uống';

-- Bổ sung thực đơn để Golden Demo Dataset có đúng 30 món, phân bổ theo 4 nhóm.
INSERT INTO mon_an (id, nhom_mon_an_id, code, name, description, price, image_url, prep_minutes, is_available)
SELECT '40000000-0000-0000-0000-000000000007', id, 'APP-002', 'Chả giò hải sản', 'Chả giò được cuốn thủ công với tôm, mực, thịt cua, củ sắn và nấm mèo, chiên khi khách gọi để lớp vỏ giòn nhưng phần nhân vẫn mọng. Món dùng cùng xà lách, rau thơm và nước mắm chua ngọt. Khách dị ứng hải sản nên chọn món khai vị khác.', 165000, 'https://storage.googleapis.com/onelife-public/blog.onelife.vn/2026/01/601d02ee-cha-gio-hai-san-5.jpg', 15, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000008', id, 'APP-003', 'Salad bưởi tôm nướng', 'Bưởi tươi được tách múi, kết hợp tôm nướng, rau mầm, cà rốt, hành phi và sốt chanh dây có vị chua ngọt nhẹ. Món salad thanh mát, giàu màu sắc và phù hợp để mở đầu bữa ăn. Có thể yêu cầu tách sốt hoặc bỏ hành phi khi gọi món.', 195000, 'https://images.unsplash.com/photo-1540420773420-3366772f4999?auto=format&fit=crop&w=900&q=80', 14, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000009', id, 'APP-004', 'Súp bí đỏ hạt rang', 'Bí đỏ được nướng trước khi xay cùng hành tây và nước dùng rau củ, tạo kết cấu sánh mịn cùng vị ngọt tự nhiên. Súp dùng nóng với hạt bí rang, bánh mì giòn và một lớp kem mỏng. Khách ăn thuần chay có thể yêu cầu bỏ kem và bơ.', 115000, 'https://images.unsplash.com/photo-1547592166-23ac45744acd?auto=format&fit=crop&w=900&q=80', 12, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000010', id, 'APP-005', 'Bò tái chanh kiểu Việt', 'Thăn bò thái mỏng được làm chín nhẹ bằng nước cốt chanh, trộn cùng hành tây, rau răm, đậu phộng và hành phi. Vị chua thanh, cay nhẹ và mùi thơm của rau giúp món ăn cân bằng, phù hợp dùng chung. Khách có dị ứng đậu phộng cần báo trước.', 225000, 'https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=900&q=80', 16, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000011', id, 'APP-006', 'Đậu hũ non sốt nấm', 'Đậu hũ non hấp nóng được phủ sốt nấm đông cô, nấm đùi gà và rau củ cắt nhỏ, nêm bằng nước tương thanh nhẹ. Món có kết cấu mềm, vị umami tự nhiên và phù hợp cho khách muốn một món khai vị không thịt. Có thể chuẩn bị phiên bản thuần chay theo yêu cầu.', 145000, 'https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=900&q=80', 15, 1 FROM nhom_mon_an WHERE name='Khai vị'
UNION ALL SELECT '40000000-0000-0000-0000-000000000012', id, 'MAIN-003', 'Bò lúc lắc khoai tây', 'Thăn bò cắt khối được áp chảo nhanh với tỏi, hành tây và ớt chuông để giữ độ mềm mọng. Món ăn kèm khoai tây chiên, salad cà chua cùng sốt tiêu đen đậm vừa. Khách có thể chọn mức chín của bò và yêu cầu sốt để riêng.', 365000, 'https://images.unsplash.com/photo-1546833999-b9f581a1996d?auto=format&fit=crop&w=900&q=80', 22, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000013', id, 'MAIN-004', 'Cơm gà Hội An', 'Cơm được nấu bằng nước luộc gà và nghệ cho màu vàng tự nhiên, dùng cùng gà xé, rau răm, hành tây, đu đủ ngâm và chén súp nóng. Nước mắm gừng phục vụ riêng giúp khách tự điều chỉnh. Món phù hợp cho bữa trưa nhanh nhưng vẫn đầy đủ hương vị địa phương.', 175000, 'https://images.unsplash.com/photo-1603133872878-684f208fb84b?auto=format&fit=crop&w=900&q=80', 18, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000014', id, 'MAIN-005', 'Tôm sú sốt bơ tỏi', 'Tôm sú được nướng vừa chín rồi áo sốt bơ tỏi, chanh vàng và mùi tây. Món dùng cùng cơm thảo mộc, rau củ nướng và lát chanh tươi, tạo vị béo nhưng không nặng. Tôm còn nguyên vỏ một phần để giữ độ ngọt; món có hải sản và sản phẩm từ sữa.', 425000, 'https://images.unsplash.com/photo-1565680018434-b513d5e5fd47?auto=format&fit=crop&w=900&q=80', 24, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000015', id, 'MAIN-006', 'Ức vịt sốt cam', 'Ức vịt được áp chảo phần da đến khi vàng giòn, giữ thịt bên trong mềm và dùng với sốt cam cô đặc có vị chua ngọt. Khoai nghiền, cà rốt baby và rau theo mùa hoàn thiện khẩu phần. Khách có thể chọn mức chín và yêu cầu giảm độ ngọt của sốt.', 395000, 'https://images.unsplash.com/photo-1569058242253-92a9c755a0ec?auto=format&fit=crop&w=900&q=80', 28, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000016', id, 'MAIN-007', 'Sườn heo nướng ngũ vị', 'Sườn heo được ướp ngũ vị, mật ong và tỏi trong nhiều giờ trước khi nướng chậm để thịt mềm, thơm và dễ tách xương. Món dùng với khoai lang nướng, bắp cải trộn và sốt riêng. Khẩu phần lớn, phù hợp cho một khách dùng no hoặc hai khách dùng chung.', 345000, 'https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=900&q=80', 30, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000017', id, 'MAIN-008', 'Phở bò Phúc Nguyên', 'Nước dùng được ninh chậm từ xương bò, hành, gừng và gia vị rang để tạo vị trong, thơm và ngọt tự nhiên. Tô phở gồm bánh phở mềm, thịt bò tái, nạm, hành lá cùng rau thơm ăn kèm. Khách có thể yêu cầu chỉ dùng thịt chín hoặc giảm hành.', 195000, 'https://images.unsplash.com/photo-1582878826629-29b7ad1cdc43?auto=format&fit=crop&w=900&q=80', 16, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000018', id, 'MAIN-009', 'Cá hồi áp chảo', 'Phi lê cá hồi được áp chảo giòn mặt da, dùng cùng sốt chanh bơ, măng tây và khoai tây nghiền. Bếp kiểm soát nhiệt để phần giữa cá giữ độ ẩm và vị béo tự nhiên. Khách có thể yêu cầu cá chín kỹ; món có cá và sản phẩm từ sữa.', 455000, 'https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=900&q=80', 25, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000019', id, 'MAIN-010', 'Cà ri rau củ nước dừa', 'Khoai lang, bí đỏ, cà tím, đậu gà và rau theo mùa được nấu trong sốt cà ri nước dừa thơm sả. Món có vị cay nhẹ, dùng cùng cơm Jasmine và rau thơm. Đây là lựa chọn thuần chay giàu dinh dưỡng; khách có thể yêu cầu không cay khi đặt món.', 245000, 'https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=900&q=80', 22, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000020', id, 'MAIN-011', 'Mì Ý hải sản', 'Mì Ý được trộn với tôm, mực, nghêu và sốt cà chua nấu chậm cùng tỏi, dầu ô liu và thảo mộc. Sợi mì giữ độ dai vừa, sốt có vị chua dịu và hương biển rõ ràng. Có thể điều chỉnh cay; món không phù hợp với khách dị ứng hải sản hoặc gluten.', 325000, 'https://images.unsplash.com/photo-1551892374-ecf8754cf8b0?auto=format&fit=crop&w=900&q=80', 24, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000021', id, 'MAIN-012', 'Gà nướng sả mật ong', 'Đùi gà rút xương được ướp sả, mật ong, tỏi và nước mắm rồi nướng đến khi bề mặt vàng thơm. Món ăn kèm cơm gạo lứt, rau củ hấp và nước sốt riêng. Vị ngọt mặn cân bằng, phù hợp với cả người lớn và trẻ em khi yêu cầu bỏ ớt.', 265000, 'https://images.unsplash.com/photo-1598103442097-8b74394b95c6?auto=format&fit=crop&w=900&q=80', 25, 1 FROM nhom_mon_an WHERE name='Món chính'
UNION ALL SELECT '40000000-0000-0000-0000-000000000022', id, 'DES-002', 'Bánh flan cà phê', 'Bánh flan mềm mịn được làm từ trứng, sữa và vanilla, phủ caramel có vị đắng nhẹ cùng một lớp sốt cà phê Việt Nam. Món phục vụ lạnh, trang trí bằng hạt cà phê rang và kem tươi. Sản phẩm có trứng, sữa và caffeine; khách nhỏ tuổi có thể chọn phiên bản không cà phê.', 95000, 'https://images.unsplash.com/photo-1551024601-bec78aea704b?auto=format&fit=crop&w=900&q=80', 8, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000023', id, 'DES-003', 'Bánh chocolate nóng', 'Bánh chocolate được nướng theo từng lượt gọi để phần ngoài vừa chín trong khi nhân giữa còn mềm chảy. Món dùng nóng với kem vanilla, dâu tươi và sốt cacao. Thời gian chờ khoảng mười lăm phút; sản phẩm có gluten, trứng và sữa nên khách dị ứng cần cân nhắc.', 145000, 'https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=900&q=80', 16, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000024', id, 'DES-004', 'Trái cây nhiệt đới', 'Đĩa trái cây thay đổi theo mùa, thường gồm xoài, dứa, thanh long, dưa hấu và chanh dây được sơ chế ngay trước khi phục vụ. Món không thêm đường, phù hợp cho khách muốn kết thúc bữa ăn nhẹ nhàng. Có thể yêu cầu loại bỏ một loại trái cây theo sở thích hoặc dị ứng.', 125000, 'https://images.unsplash.com/photo-1490474418585-ba9bad8fd0ea?auto=format&fit=crop&w=900&q=80', 7, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000025', id, 'DES-005', 'Kem dừa Hội An', 'Kem dừa có kết cấu mịn, vị ngọt vừa và hương dừa tự nhiên, dùng trong trái dừa nhỏ cùng dừa sấy, đậu phộng và sốt caramel. Món mang phong cách nhiệt đới, phù hợp dùng sau bữa tối hoặc cạnh hồ bơi. Có thể yêu cầu bỏ đậu phộng khi phục vụ.', 115000, 'https://images.unsplash.com/photo-1560008581-09826d1de69e?auto=format&fit=crop&w=900&q=80', 6, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000026', id, 'DES-006', 'Tiramisu trà Việt', 'Phiên bản tiramisu của resort kết hợp lớp bánh mềm thấm trà đen Việt Nam, kem mascarpone và bột cacao. Hương trà tạo hậu vị thơm, giảm cảm giác ngọt và làm món cân bằng hơn. Món được phục vụ lạnh, có gluten, trứng và sữa; không sử dụng đồ uống có cồn.', 135000, 'https://images.unsplash.com/photo-1571877227200-a0d98ea607e9?auto=format&fit=crop&w=900&q=80', 8, 1 FROM nhom_mon_an WHERE name='Tráng miệng'
UNION ALL SELECT '40000000-0000-0000-0000-000000000027', id, 'DRK-003', 'Trà đào cam sả', 'Trà đen ủ mới được kết hợp với đào, cam tươi và sả, tạo thức uống thơm nhẹ, chua ngọt cân bằng. Syrup được phục vụ ở mức vừa và có thể giảm hoặc bỏ theo yêu cầu. Món dùng lạnh, phù hợp trong thời tiết nóng và không chứa sản phẩm từ sữa.', 85000, 'https://images.unsplash.com/photo-1556679343-c7306c1976bc?auto=format&fit=crop&w=900&q=80', 6, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000028', id, 'DRK-004', 'Sinh tố xoài dừa', 'Xoài chín được xay cùng nước dừa và một lượng nhỏ sữa chua để tạo kết cấu mượt, vị ngọt tự nhiên. Thức uống không dùng màu nhân tạo và có thể chuẩn bị phiên bản thuần chay bằng cách bỏ sữa chua. Phù hợp cho bữa sáng hoặc sau hoạt động ngoài trời.', 95000, 'https://images.unsplash.com/photo-1623065422902-30a2d299bbe4?auto=format&fit=crop&w=900&q=80', 7, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000029', id, 'DRK-005', 'Mocktail Sunset Beach', 'Mocktail không cồn kết hợp nước cam, dứa, chanh dây và syrup lựu, tạo ba lớp màu lấy cảm hứng từ hoàng hôn trên biển. Thức uống được lắc lạnh, trang trí bằng trái cây tươi và lá bạc hà. Khách có thể yêu cầu giảm ngọt hoặc phục vụ không đá.', 125000, 'https://images.unsplash.com/photo-1544145945-f90425340c7e?auto=format&fit=crop&w=900&q=80', 8, 1 FROM nhom_mon_an WHERE name='Đồ uống'
UNION ALL SELECT '40000000-0000-0000-0000-000000000030', id, 'DRK-006', 'Trà thảo mộc wellness', 'Hỗn hợp hoa cúc, gừng, sả và lá dứa được ủ ở nhiệt độ phù hợp để tạo hương thơm dịu cùng vị ấm nhẹ. Trà có thể dùng nóng hoặc lạnh, mật ong phục vụ riêng để khách tự điều chỉnh. Đây là lựa chọn không caffeine, phù hợp trước giờ nghỉ hoặc sau liệu trình spa.', 75000, 'https://images.unsplash.com/photo-1594631252845-29fc4cc8cde9?auto=format&fit=crop&w=900&q=80', 7, 1 FROM nhom_mon_an WHERE name='Đồ uống';

INSERT INTO ban_an (id, table_number, capacity, zone, is_active) VALUES
('41000000-0000-0000-0000-000000000001','A01',2,'Indoor',1),('41000000-0000-0000-0000-000000000002','A02',4,'Indoor',1),
('41000000-0000-0000-0000-000000000003','A03',6,'Indoor',1),('41000000-0000-0000-0000-000000000004','P01',2,'Poolside',1),
('41000000-0000-0000-0000-000000000005','P02',4,'Poolside',1),('41000000-0000-0000-0000-000000000006','T01',4,'Terrace',1),
('41000000-0000-0000-0000-000000000007','T02',6,'Terrace',1),('41000000-0000-0000-0000-000000000008','VIP1',10,'Private',1);

INSERT INTO dat_ban (id, nguoi_dung_id, dat_phong_id, ban_an_id, reservation_date, slot_start, slot_end, party_size, contact_name, contact_phone, status, note) VALUES
('42000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-000000000006','30000000-0000-0000-0000-000000000003','41000000-0000-0000-0000-000000000002',CURDATE(),'18:00','20:00',3,'Nguyễn Gia Hân','0912000001','CONFIRMED','Ghế trẻ em'),
('42000000-0000-0000-0000-000000000002',NULL,'30000000-0000-0000-0000-000000000004','41000000-0000-0000-0000-000000000004',CURDATE(),'19:00','21:00',2,'Trần Bảo Ngọc','0935004004','SEATED','Kỷ niệm sinh nhật'),
('42000000-0000-0000-0000-000000000003',NULL,NULL,'41000000-0000-0000-0000-000000000006',CURDATE()-INTERVAL 1 DAY,'18:30','20:30',4,'Lâm Mỹ Duyên','0905888008','COMPLETED',NULL),
('42000000-0000-0000-0000-000000000004',NULL,NULL,'41000000-0000-0000-0000-000000000007',CURDATE()+INTERVAL 1 DAY,'19:30','21:30',5,'Đỗ Hoàng Nam','0905999009','CONFIRMED','Bàn ngoài trời'),
('42000000-0000-0000-0000-000000000005',NULL,NULL,'41000000-0000-0000-0000-000000000001',CURDATE()-INTERVAL 1 DAY,'12:00','13:30',2,'Demo No Show','0905000010','NO_SHOW',NULL);

INSERT INTO don_mon (id, order_code, order_type, dat_phong_id, ban_an_id, nguoi_dung_id, status, charge_to_room, total_amount, note, ordered_at, served_at, handled_by) VALUES
('43000000-0000-0000-0000-000000000001','KOT-DEMO-001','DINE_IN','30000000-0000-0000-0000-000000000004','41000000-0000-0000-0000-000000000004',NULL,'PREPARING',1,645000,'Không cay',NOW()-INTERVAL 20 MINUTE,NULL,'10000000-0000-0000-0000-000000000004'),
('43000000-0000-0000-0000-000000000002','KOT-DEMO-002','ROOM_SERVICE','30000000-0000-0000-0000-000000000003',NULL,'10000000-0000-0000-0000-000000000006','PENDING',1,270000,'Giao phòng 102',NOW()-INTERVAL 5 MINUTE,NULL,NULL),
('43000000-0000-0000-0000-000000000003','KOT-DEMO-003','DINE_IN',NULL,'41000000-0000-0000-0000-000000000006',NULL,'SERVED',0,655000,NULL,NOW()-INTERVAL 1 DAY,NOW()-INTERVAL 1 DAY,'10000000-0000-0000-0000-000000000004');

INSERT INTO chi_tiet_don_mon (don_mon_id, mon_an_id, quantity, unit_price, note) VALUES
('43000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001',1,125000,NULL),
('43000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000002',1,385000,'Ít muối'),
('43000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000005',1,85000,NULL),
('43000000-0000-0000-0000-000000000002','40000000-0000-0000-0000-000000000003',1,185000,NULL),
('43000000-0000-0000-0000-000000000002','40000000-0000-0000-0000-000000000005',1,85000,NULL),
('43000000-0000-0000-0000-000000000003','40000000-0000-0000-0000-000000000002',1,385000,NULL),
('43000000-0000-0000-0000-000000000003','40000000-0000-0000-0000-000000000003',1,185000,NULL),
('43000000-0000-0000-0000-000000000003','40000000-0000-0000-0000-000000000005',1,85000,NULL);

INSERT INTO lich_su_trang_thai_don (don_mon_id, from_status, to_status, changed_by, changed_at) VALUES
('43000000-0000-0000-0000-000000000001',NULL,'PENDING',NULL,NOW()-INTERVAL 20 MINUTE),
('43000000-0000-0000-0000-000000000001','PENDING','PREPARING','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 15 MINUTE),
('43000000-0000-0000-0000-000000000002',NULL,'PENDING',NULL,NOW()-INTERVAL 5 MINUTE),
('43000000-0000-0000-0000-000000000003','PREPARING','SERVED','10000000-0000-0000-0000-000000000004',NOW()-INTERVAL 1 DAY);

INSERT INTO tour (id, code, name, description, itinerary, duration_hours, price_per_person, min_participants, meeting_point, latitude, longitude, safety_warning, insurance_info, refund_policy) VALUES
('50000000-0000-0000-0000-000000000001','HOIAN-NIGHT','Hội An về đêm','Hành trình Hội An về đêm đưa khách khám phá vẻ đẹp chuyển mình từ chiều muộn đến khi phố cổ lên đèn. Xe đón tại sảnh resort, dừng tham quan ngắn tại Ngũ Hành Sơn trước khi tiếp tục đến trung tâm Hội An. Hướng dẫn viên giới thiệu lịch sử thương cảng, kiến trúc nhà cổ, Chùa Cầu và các hội quán tiêu biểu, đồng thời dành thời gian để khách tự do chụp ảnh, mua sắm hoặc thưởng thức đặc sản địa phương. Trải nghiệm kết thúc bằng hoạt động thả hoa đăng trên sông Hoài trong điều kiện thời tiết cho phép. Tour phù hợp cho gia đình, cặp đôi và khách quốc tế muốn tìm hiểu văn hóa miền Trung với nhịp độ thoải mái. Giá bao gồm xe đưa đón, hướng dẫn viên, vé tham quan theo lịch trình và nước uống; chi phí ăn tối, mua sắm cá nhân không nằm trong giá niêm yết.','15:00 Đón tại resort\n15:30 Tham quan Ngũ Hành Sơn\n17:00 Đến phố cổ Hội An\n18:00 Dùng bữa tối tự túc\n19:00 Dạo phố và thả hoa đăng\n21:00 Khởi hành về resort',6,890000,1,'Sảnh chính resort',15.880058,108.338047,'Mang giày thoải mái; trẻ em phải đi cùng người lớn.','Bảo hiểm du lịch nội địa tối đa 100.000.000 VNĐ/người.','Hoàn 100% trước 48 giờ; 50% trước 24 giờ.'),
('50000000-0000-0000-0000-000000000002','BANA-DAY','Bà Nà Hills trọn ngày','Tour Bà Nà Hills trọn ngày mang đến trải nghiệm kết hợp cảnh quan núi cao, kiến trúc giải trí và hệ thống cáp treo nổi tiếng. Khách khởi hành từ resort vào buổi sáng, làm thủ tục cáp treo và tham quan Cầu Vàng trước thời điểm đông khách nhất có thể. Lịch trình tiếp tục qua vườn hoa, hầm rượu, khu làng Pháp và các điểm ngắm cảnh theo điều kiện vận hành thực tế. Bữa trưa buffet được bố trí tại nhà hàng trong khu du lịch, sau đó khách có thời gian tự do trải nghiệm trò chơi hoặc chụp ảnh. Hướng dẫn viên sẽ thông báo rõ điểm tập trung và giờ quay lại để bảo đảm đoàn khởi hành đúng kế hoạch. Giá tour bao gồm xe đưa đón, vé cáp treo, buffet trưa, hướng dẫn viên và nước uống. Một số trò chơi đặc biệt, bảo tàng sáp và chi phí cá nhân có thể không nằm trong gói.','07:30 Đón tại resort\n08:45 Đi cáp treo lên Bà Nà\n09:30 Tham quan Cầu Vàng\n11:00 Khám phá vườn hoa và làng Pháp\n12:30 Ăn buffet trưa\n14:00 Vui chơi tại Fantasy Park\n16:30 Khởi hành về resort',9,1650000,1,'Sảnh chính resort',15.995300,107.996200,'Chuẩn bị áo khoác nhẹ và thuốc cá nhân.','Bảo hiểm tour theo quy định của nhà tổ chức.','Không hoàn trong vòng 24 giờ trước khởi hành.'),
('50000000-0000-0000-0000-000000000003','SONTRA','Bình minh Sơn Trà','Chuyến Bình minh Sơn Trà khởi hành sớm để khách đón những tia nắng đầu ngày trên bán đảo và quan sát thành phố từ độ cao thoáng đãng. Xe đưa đoàn từ resort đến khu vực Đỉnh Bàn Cờ hoặc điểm ngắm cảnh thay thế tùy tình hình thời tiết và quy định giao thông. Sau thời gian chụp ảnh, hướng dẫn viên dẫn đoàn tham quan chùa Linh Ứng, giới thiệu cảnh quan tự nhiên, đời sống văn hóa địa phương và những nguyên tắc bảo vệ hệ sinh thái Sơn Trà. Khách được phục vụ bữa sáng nhẹ và nước uống trước khi trở về resort. Tour có thời lượng vừa phải nhưng đi qua đường dốc và một số khu vực nhiều gió, phù hợp với khách có sức khỏe ổn định. Giá gồm xe đưa đón, hướng dẫn viên, bữa sáng nhẹ và bảo hiểm. Lịch trình có thể thay đổi để bảo đảm an toàn khi mưa lớn, sương mù hoặc có cảnh báo từ cơ quan chức năng.','04:45 Đón tại resort\n05:30 Đón bình minh tại Đỉnh Bàn Cờ\n06:30 Dùng bữa sáng nhẹ\n07:30 Tham quan chùa Linh Ứng\n09:00 Ngắm cảnh bán đảo Sơn Trà\n10:00 Về resort',5,650000,1,'Sảnh chính resort',16.106000,108.277000,'Tuân thủ hướng dẫn tại khu vực có động vật hoang dã.','Bảo hiểm tai nạn du lịch cơ bản.','Hoàn 100% trước 24 giờ.');

INSERT INTO anh_tour (tour_id, image_url, caption, sort_order) VALUES
('50000000-0000-0000-0000-000000000001','https://images.unsplash.com/photo-1540611025311-01df3cef54b5?auto=format&fit=crop&w=1200&q=80','Phố cổ Hội An về đêm',0),
('50000000-0000-0000-0000-000000000001','https://images.unsplash.com/photo-1602526212974-0a85a0c1ca9c?auto=format&fit=crop&w=1200&q=80','Đèn lồng bên sông Hoài',1),
('50000000-0000-0000-0000-000000000002','https://images.unsplash.com/photo-1583417319070-4a69db38a482?auto=format&fit=crop&w=1200&q=80','Cầu Vàng Bà Nà Hills',0),
('50000000-0000-0000-0000-000000000002','https://images.unsplash.com/photo-1558618666-fcd25c85cd64?auto=format&fit=crop&w=1200&q=80','Làng Pháp trên đỉnh Bà Nà',1),
('50000000-0000-0000-0000-000000000003','https://images.unsplash.com/photo-1559592413-7cec4d0cae2b?auto=format&fit=crop&w=1200&q=80','Bình minh trên bán đảo Sơn Trà',0),
('50000000-0000-0000-0000-000000000003','https://images.unsplash.com/photo-1569511166187-97eb6e387e19?auto=format&fit=crop&w=1200&q=80','Chùa Linh Ứng Sơn Trà',1);

INSERT INTO lich_khoi_hanh_tour (id, tour_id, departure_date, departure_time, capacity, booked_seats, guide_id, status) VALUES
('51000000-0000-0000-0000-000000000001','50000000-0000-0000-0000-000000000001',CURDATE()+INTERVAL 2 DAY,'15:00',18,2,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000002','50000000-0000-0000-0000-000000000002',CURDATE()+INTERVAL 4 DAY,'07:30',24,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000003','50000000-0000-0000-0000-000000000003',CURDATE()+INTERVAL 1 DAY,'04:45',12,2,'10000000-0000-0000-0000-000000000005','SCHEDULED');

INSERT INTO tour (id, code, name, description, itinerary, duration_hours, price_per_person, min_participants, meeting_point, latitude, longitude, safety_warning, insurance_info, refund_policy) VALUES
('50000000-0000-0000-0000-000000000004','CULAOCHAM-DAY','Cù Lao Chàm và trải nghiệm lặn ngắm san hô','Hành trình Cù Lao Chàm đưa du khách rời phố biển để khám phá khu dự trữ sinh quyển thế giới với làn nước trong, bãi cát yên bình và hệ sinh thái biển phong phú. Xe đón đoàn tại resort, di chuyển đến bến Cửa Đại rồi đi ca nô cao tốc ra đảo. Sau phần hướng dẫn an toàn, khách được trang bị áo phao, kính lặn và tham gia ngắm san hô tại khu vực được cấp phép. Buổi trưa phục vụ thực đơn hải sản địa phương, có lựa chọn món chay khi đăng ký trước. Buổi chiều, đoàn tham quan làng chài, giếng cổ và chùa Hải Tạng trước khi trở về đất liền. Giá đã gồm xe, ca nô, vé tham quan, thiết bị lặn, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm chi phí cá nhân.','06:30 Đón tại resort\n08:00 Ca nô ra đảo\n09:30 Lặn ngắm san hô\n12:00 Ăn trưa\n13:30 Tham quan làng chài\n16:30 Về resort',10,1350000,1,'Sảnh chính resort',15.970000,108.517500,'Bắt buộc mặc áo phao, không chạm hoặc giẫm lên san hô; tour có thể đổi lịch khi biển động.','Bảo hiểm du lịch và hoạt động trên biển tối đa 150.000.000 VNĐ/người/vụ.','Hoàn 100% trước 48 giờ; 30% trong khoảng 24–48 giờ; dưới 24 giờ không hoàn tiền.'),
('50000000-0000-0000-0000-000000000005','MYSON-HERITAGE','Thánh địa Mỹ Sơn và văn hóa Chăm Pa','Tour Thánh địa Mỹ Sơn là chuyến đi dành cho du khách muốn tìm hiểu chiều sâu lịch sử và nghệ thuật kiến trúc Chăm Pa tại miền Trung. Từ resort, đoàn di chuyển qua vùng quê Quảng Nam, nghe hướng dẫn viên giới thiệu về vương quốc Chăm Pa, tín ngưỡng Ấn Độ giáo và kỹ thuật xây tháp bằng gạch nung. Tại khu di sản, khách tham quan các nhóm đền tháp tiêu biểu, bảo tàng trưng bày hiện vật và xem chương trình múa Chăm theo lịch biểu diễn. Bữa trưa được phục vụ tại nhà hàng địa phương với món ăn đặc trưng xứ Quảng. Trên đường về, đoàn dừng tại làng nghề truyền thống để tìm hiểu đời sống cư dân. Giá gồm xe, vé vào cổng, xe điện nội khu, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm mua sắm cá nhân.','07:00 Đón tại resort → 08:45 Đến Mỹ Sơn → 09:00 Tham quan đền tháp → 11:00 Xem múa Chăm → 12:00 Ăn trưa → 15:00 Về resort',8,780000,2,'Sảnh chính resort',15.776400,108.124200,'Khu di tích nắng và ít bóng râm; mang mũ, nước uống, giày mềm và không trèo lên công trình cổ.','Bảo hiểm du lịch nội địa tối đa 70.000.000 VNĐ/người/vụ.','Hoàn 100% trước 48 giờ; 50% trong khoảng 24–48 giờ; dưới 24 giờ không hoàn tiền.'),
('50000000-0000-0000-0000-000000000006','HUE-IMPERIAL','Cố đô Huế và di sản bên sông Hương','Chuyến tham quan Cố đô Huế đưa khách đi qua đèo Hải Vân để cảm nhận sự chuyển tiếp giữa Đà Nẵng và vùng đất kinh kỳ. Điểm dừng đầu tiên là Đại Nội, nơi hướng dẫn viên kể câu chuyện triều Nguyễn qua Ngọ Môn, điện Thái Hòa và các công trình còn được bảo tồn. Sau bữa trưa với thực đơn món Huế, đoàn ghé chùa Thiên Mụ bên sông Hương, tiếp tục tham quan lăng Khải Định với nghệ thuật khảm sành đặc sắc. Lịch trình được bố trí cân bằng giữa thuyết minh và thời gian chụp ảnh, phù hợp với gia đình và khách yêu lịch sử. Giá gồm xe máy lạnh, vé tham quan theo chương trình, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm đồ uống riêng, trang phục cung đình và chi phí cá nhân.','06:30 Đón tại resort → 08:30 Qua đèo Hải Vân → 10:00 Đại Nội → 12:30 Ăn trưa → 14:00 Chùa Thiên Mụ → 15:30 Lăng Khải Định → 19:00 Về resort',12,1450000,2,'Sảnh chính resort',16.463700,107.590900,'Mặc trang phục lịch sự tại di tích và nơi thờ tự; chuẩn bị thuốc chống say xe nếu cần.','Bảo hiểm du lịch nội địa tối đa 100.000.000 VNĐ/người/vụ.','Hoàn 100% trước 72 giờ; 50% trước 48 giờ; dưới 48 giờ không hoàn tiền.'),
('50000000-0000-0000-0000-000000000007','CAMTHANH-ECO','Rừng dừa Cẩm Thanh và làng quê Hội An','Tour sinh thái Cẩm Thanh mang đến một ngày nhẹ nhàng giữa miền sông nước, phù hợp cho gia đình có trẻ nhỏ và nhóm bạn muốn trải nghiệm văn hóa địa phương. Sau khi rời resort, đoàn đến làng dừa ven Hội An, nghe giới thiệu về lịch sử vùng đất và cách người dân sử dụng cây dừa nước trong đời sống. Khách lên thuyền thúng cùng người chèo bản địa, len qua những lạch dừa xanh, xem biểu diễn quay thúng ở khu vực an toàn và thử giăng lưới bắt cá. Tiếp đó, đoàn tham gia lớp nấu ăn ngắn với các món Quảng Nam, dùng bữa trưa từ thành phẩm và nghỉ ngơi trong khu vườn. Giá bao gồm xe đưa đón, thuyền thúng, lớp nấu ăn, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm; không gồm tiền thưởng tự nguyện.','08:00 Đón tại resort → 09:00 Đến Cẩm Thanh → 09:30 Đi thuyền thúng → 11:00 Lớp nấu ăn → 12:30 Ăn trưa → 14:30 Về resort',7,720000,2,'Sảnh chính resort',15.880100,108.367500,'Luôn mặc áo phao trên thuyền thúng; trẻ em phải ngồi cùng người lớn và không đứng lên khi thuyền di chuyển.','Bảo hiểm du lịch nội địa tối đa 50.000.000 VNĐ/người/vụ.','Hoàn 100% trước 24 giờ; dưới 24 giờ hoàn 50%; vắng mặt không hoàn tiền.'),
('50000000-0000-0000-0000-000000000008','THANTAI-SPRING','Công viên suối khoáng nóng Núi Thần Tài','Hành trình Núi Thần Tài dành cho du khách muốn thư giãn giữa không gian núi rừng Bà Nà mà vẫn có nhiều hoạt động phù hợp cho mọi lứa tuổi. Xe đón tại resort vào buổi sáng và đưa đoàn đến khu công viên suối khoáng. Khách được hướng dẫn thay trang phục, bảo quản tư trang rồi trải nghiệm hồ khoáng nóng tự nhiên, dòng sông lười và khu vui chơi dưới nước. Sau bữa trưa buffet, đoàn có thời gian tham quan đền Thần Tài, vườn cây nhiệt đới hoặc đăng ký thêm dịch vụ tắm bùn tại chỗ. Hướng dẫn viên bố trí giờ tập trung rõ ràng để cả đoàn trở về đúng kế hoạch. Giá gồm xe, vé vào cổng tiêu chuẩn, buffet trưa, nước uống, hướng dẫn viên và bảo hiểm; các gói spa, tắm bùn riêng và thuê đồ không nằm trong giá.','08:00 Đón tại resort → 09:15 Đến Núi Thần Tài → 09:30 Tắm khoáng và vui chơi → 12:00 Buffet → 14:00 Tham quan tự do → 16:30 Về resort',9,980000,2,'Sảnh chính resort',15.967800,107.998700,'Tuân thủ quy định hồ bơi; người có bệnh tim mạch hoặc huyết áp cần hỏi ý kiến bác sĩ trước khi tắm nóng.','Bảo hiểm du lịch nội địa tối đa 70.000.000 VNĐ/người/vụ.','Hoàn 100% trước 48 giờ; 50% trước 24 giờ; dưới 24 giờ không hoàn tiền.');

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
('50000000-0000-0000-0000-000000000004','https://images.unsplash.com/photo-1544551763-46a013bb70d5?auto=format&fit=crop&w=1200&q=80','Lặn ngắm san hô tại Cù Lao Chàm',0),
('50000000-0000-0000-0000-000000000004','https://images.unsplash.com/photo-1530053969600-caed2596d242?auto=format&fit=crop&w=1200&q=80','Biển xanh Cù Lao Chàm',1),
('50000000-0000-0000-0000-000000000005','https://images.unsplash.com/photo-1528181304800-259b08848526?auto=format&fit=crop&w=1200&q=80','Không gian di sản Mỹ Sơn',0),
('50000000-0000-0000-0000-000000000005','https://images.unsplash.com/photo-1563492065599-3520f775eeed?auto=format&fit=crop&w=1200&q=80','Kiến trúc Chăm Pa cổ',1),
('50000000-0000-0000-0000-000000000006','https://images.unsplash.com/photo-1528127269322-539801943592?auto=format&fit=crop&w=1200&q=80','Di sản kiến trúc Cố đô Huế',0),
('50000000-0000-0000-0000-000000000006','https://images.unsplash.com/photo-1583417319070-4a69db38a482?auto=format&fit=crop&w=1200&q=80','Cảnh quan bên sông Hương',1),
('50000000-0000-0000-0000-000000000007','https://images.unsplash.com/photo-1510414842594-a61c69b5ae57?auto=format&fit=crop&w=1200&q=80','Rừng dừa nước Cẩm Thanh',0),
('50000000-0000-0000-0000-000000000007','https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1200&q=80','Trải nghiệm thuyền thúng',1),
('50000000-0000-0000-0000-000000000008','https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=1200&q=80','Không gian nghỉ dưỡng suối khoáng',0),
('50000000-0000-0000-0000-000000000008','https://images.unsplash.com/photo-1560750588-73207b1ef5b8?auto=format&fit=crop&w=1200&q=80','Hồ khoáng nóng giữa thiên nhiên',1);

INSERT INTO lich_khoi_hanh_tour (id, tour_id, departure_date, departure_time, capacity, booked_seats, guide_id, status) VALUES
('51000000-0000-0000-0000-000000000004','50000000-0000-0000-0000-000000000004',CURDATE()+INTERVAL 3 DAY,'06:30',16,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000005','50000000-0000-0000-0000-000000000005',CURDATE()+INTERVAL 5 DAY,'07:00',20,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000006','50000000-0000-0000-0000-000000000006',CURDATE()+INTERVAL 6 DAY,'06:30',24,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000007','50000000-0000-0000-0000-000000000007',CURDATE()+INTERVAL 2 DAY,'08:00',18,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000008','50000000-0000-0000-0000-000000000008',CURDATE()+INTERVAL 4 DAY,'08:00',22,0,'10000000-0000-0000-0000-000000000005','SCHEDULED');

-- Bổ sung 5 tour vùng Đà Nẵng – Quảng Nam – Thừa Thiên Huế, mỗi tour 2 ảnh và 2 lịch khởi hành.
INSERT INTO tour (id, code, name, description, itinerary, duration_hours, price_per_person, min_participants, meeting_point, latitude, longitude, safety_warning, insurance_info, refund_policy) VALUES
('50000000-0000-0000-0000-000000000009','DANANG-CITY','Khám phá thành phố Đà Nẵng','Tour khám phá thành phố Đà Nẵng là lựa chọn nhẹ nhàng cho buổi chiều, phù hợp với khách muốn nắm được diện mạo đô thị bên sông Hàn mà không phải di chuyển xa. Xe đón đoàn tại sảnh resort và đưa khách đến Bảo tàng Điêu khắc Chăm, nơi lưu giữ bộ sưu tập hiện vật Chăm Pa lớn nhất Việt Nam. Hướng dẫn viên giới thiệu quá trình hình thành thành phố, câu chuyện của những cây cầu bắc qua sông Hàn và nếp sống của cư dân địa phương. Đoàn tiếp tục ghé chợ Hàn để khách tìm hiểu đặc sản miền Trung và mua quà lưu niệm với thời gian tự do hợp lý. Buổi tối, khách dạo bộ khu vực Cầu Tình Yêu, tượng Cá chép hóa rồng và ngắm hệ thống chiếu sáng dọc hai bờ sông. Giá tour bao gồm xe đưa đón, hướng dẫn viên, vé vào bảo tàng, nước uống và bảo hiểm; bữa tối, đồ uống riêng và chi phí mua sắm không nằm trong giá niêm yết.','15:00 Đón tại resort\n15:30 Tham quan Bảo tàng Điêu khắc Chăm\n16:30 Dạo chợ Hàn\n18:00 Cầu Tình Yêu và tượng Cá chép hóa rồng\n19:00 Dùng bữa tối tự túc\n20:30 Về resort',6,550000,1,'Sảnh chính resort',16.061100,108.227700,'Giữ gìn tư trang nơi đông người; không tách đoàn khi chưa báo hướng dẫn viên.','Bảo hiểm du lịch nội địa tối đa 50.000.000 VNĐ/người/vụ.','Hoàn 100% trước 24 giờ; dưới 24 giờ hoàn 50%; vắng mặt không hoàn tiền.'),
('50000000-0000-0000-0000-000000000010','HAIVAN-LANGCO','Đèo Hải Vân và làng chài Lăng Cô','Hành trình Hải Vân – Lăng Cô đưa khách đi trên một trong những cung đường ven biển đẹp nhất Việt Nam, nơi núi đổ thẳng xuống biển và tầm nhìn thay đổi liên tục theo từng khúc cua. Xe khởi hành từ resort vào buổi sáng, lên đỉnh đèo Hải Vân để khách dừng chân chụp ảnh và nghe giới thiệu về Hải Vân Quan cùng vai trò phòng thủ của cửa ải này trong lịch sử. Rời đèo, đoàn xuống phía bắc để ngắm đầm Lập An với khung cảnh núi nước yên bình vào thời điểm thủy triều thấp. Bữa trưa được phục vụ tại nhà hàng hải sản ven đầm với thực đơn địa phương. Buổi chiều, khách dạo làng chài Lăng Cô, tìm hiểu nghề nuôi hàu, đánh bắt gần bờ và có thời gian tắm biển tại bãi cát dài. Giá tour gồm xe máy lạnh, hướng dẫn viên, vé tham quan Hải Vân Quan, bữa trưa, nước uống và bảo hiểm; không gồm chi phí cá nhân và đồ uống riêng.','07:30 Đón tại resort\n08:30 Dừng chân đỉnh đèo Hải Vân\n09:30 Tham quan Hải Vân Quan\n11:00 Ngắm đầm Lập An\n12:00 Ăn trưa hải sản tại Lăng Cô\n14:00 Dạo làng chài và bãi biển\n15:30 Về resort',8,850000,1,'Sảnh chính resort',16.198600,108.129700,'Đường đèo nhiều khúc cua gấp, khách say xe nên chuẩn bị thuốc; không đứng sát mép vực khi chụp ảnh.','Bảo hiểm du lịch nội địa tối đa 100.000.000 VNĐ/người/vụ.','Hoàn 100% trước 48 giờ; 50% trong khoảng 24–48 giờ; dưới 24 giờ không hoàn tiền.'),
('50000000-0000-0000-0000-000000000011','TRAQUE-BIKE','Đạp xe làng rau Trà Quế và làng gốm Thanh Hà','Tour đạp xe làng quê Hội An dành cho khách muốn vận động nhẹ và tiếp xúc trực tiếp với đời sống nông nghiệp, thủ công của vùng đất Quảng Nam. Sau khi rời resort, đoàn nhận xe đạp tại làng rau Trà Quế, nơi người dân canh tác hữu cơ với rong vớt từ sông làm phân bón suốt hàng trăm năm. Khách được mặc áo nông dân, học cuốc đất, gieo hạt và tưới rau bằng đôi thùng gánh truyền thống dưới sự hướng dẫn của chủ vườn. Chặng tiếp theo là quãng đạp xe thong thả men theo đường làng sang làng gốm Thanh Hà, nơi khách tự tay nặn gốm trên bàn xoay và mang sản phẩm về làm kỷ niệm. Bữa trưa phục vụ món Quảng nấu từ rau Trà Quế ngay tại vườn. Giá tour gồm xe đưa đón, xe đạp và mũ bảo hiểm, phí trải nghiệm tại hai làng nghề, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm.','07:30 Đón tại resort\n08:15 Nhận xe đạp tại làng rau Trà Quế\n08:45 Trải nghiệm làm vườn cùng nông dân\n10:00 Đạp xe sang làng gốm Thanh Hà\n11:00 Tự tay nặn gốm trên bàn xoay\n12:00 Ăn trưa món Quảng tại vườn\n13:30 Về resort',6,690000,1,'Sảnh chính resort',15.906700,108.316900,'Đội mũ bảo hiểm toàn chặng; trẻ dưới 12 tuổi đi cùng người lớn và luôn giữ đúng đội hình đoàn.','Bảo hiểm du lịch nội địa tối đa 50.000.000 VNĐ/người/vụ.','Hoàn 100% trước 24 giờ; dưới 24 giờ hoàn 50%; vắng mặt không hoàn tiền.'),
('50000000-0000-0000-0000-000000000012','BACHMA-TREK','Trekking Vườn quốc gia Bạch Mã','Chuyến trekking Bạch Mã là lựa chọn dành cho khách ưa vận động, muốn đổi không khí biển lấy rừng nguyên sinh mát lạnh ở độ cao hơn một nghìn mét. Đoàn rời resort từ sớm, làm thủ tục tại cổng vườn quốc gia rồi theo xe chuyên dụng lên các điểm xuất phát đường mòn. Hướng dẫn viên dẫn khách đi tuyến Trĩ Sao, giới thiệu hệ động thực vật đặc hữu, cách nhận biết dấu vết thú rừng và nguyên tắc không để lại rác trong vườn quốc gia. Điểm nhấn của hành trình là thác Đỗ Quyên đổ từ vách đá cao, nơi đoàn nghỉ chân, chụp ảnh và dùng bữa trưa dã ngoại. Buổi chiều, khách lên Hải Vọng Đài để nhìn bao quát đầm Cầu Hai, dãy Trường Sơn và vùng ven biển phía nam Huế trước khi xuống núi. Giá tour gồm xe, vé vào vườn quốc gia, xe trung chuyển nội khu, bữa trưa, nước uống, hướng dẫn viên và bảo hiểm.','05:30 Đón tại resort\n07:30 Làm thủ tục tại cổng vườn quốc gia\n08:00 Trekking đường mòn Trĩ Sao\n10:00 Chinh phục thác Đỗ Quyên\n12:00 Ăn trưa dã ngoại\n13:30 Lên Hải Vọng Đài ngắm toàn cảnh\n15:00 Xuống núi\n16:30 Về resort',11,1250000,1,'Sảnh chính resort',16.197800,107.850600,'Đường mòn trơn và nhiều bậc đá; bắt buộc đi giày thể thao có độ bám, không tự tách đoàn. Khách có bệnh tim mạch, xương khớp hoặc phụ nữ mang thai không nên tham gia.','Bảo hiểm du lịch và hoạt động dã ngoại tối đa 150.000.000 VNĐ/người/vụ.','Hoàn 100% trước 72 giờ; 50% trước 48 giờ; dưới 48 giờ không hoàn tiền. Hủy do mưa bão theo cảnh báo của vườn quốc gia được hoàn 100%.'),
('50000000-0000-0000-0000-000000000013','TAMTHANH-MURAL','Làng bích họa Tam Thanh và biển Tam Thanh','Tour làng bích họa Tam Thanh đưa khách về vùng biển phía nam Quảng Nam, nơi một làng chài bình thường trở thành điểm đến nhờ dự án nghệ thuật cộng đồng. Xe đón đoàn tại resort và di chuyển dọc tuyến đường ven biển, hướng dẫn viên giới thiệu bối cảnh ra đời của làng bích họa cùng sự thay đổi trong sinh kế người dân sau khi du lịch phát triển. Tại làng, khách đi bộ qua những con hẻm nhỏ với hàng trăm bức tranh tường vẽ chân dung ngư dân, thuyền thúng và sinh hoạt thường ngày. Điểm dừng tiếp theo là Con đường thuyền thúng, nơi hàng trăm chiếc thúng được trang trí thành tác phẩm sắp đặt ngoài trời. Sau bữa trưa hải sản ven biển, khách có thời gian nghỉ ngơi và tắm tại bãi Tam Thanh còn khá hoang sơ, rồi ghé chợ quê mua đặc sản trước khi về. Giá tour gồm xe, hướng dẫn viên, bữa trưa, nước uống và bảo hiểm; không gồm ghế tắm nắng, đồ uống riêng và chi phí mua sắm.','08:00 Đón tại resort\n09:30 Tham quan làng bích họa Tam Thanh\n10:30 Dạo Con đường thuyền thúng\n11:30 Ăn trưa hải sản ven biển\n13:30 Nghỉ ngơi và tắm biển Tam Thanh\n15:00 Ghé chợ quê mua đặc sản\n16:30 Về resort',8,760000,1,'Sảnh chính resort',15.503900,108.502800,'Bãi biển chưa có đội cứu hộ thường trực; chỉ tắm trong khu vực hướng dẫn viên chỉ định và không bơi ra xa bờ.','Bảo hiểm du lịch nội địa tối đa 70.000.000 VNĐ/người/vụ.','Hoàn 100% trước 48 giờ; 50% trước 24 giờ; dưới 24 giờ không hoàn tiền.');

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

INSERT INTO lich_khoi_hanh_tour (id, tour_id, departure_date, departure_time, capacity, booked_seats, guide_id, status) VALUES
('51000000-0000-0000-0000-000000000009','50000000-0000-0000-0000-000000000009',CURDATE()+INTERVAL 1 DAY,'15:00',20,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000010','50000000-0000-0000-0000-000000000009',CURDATE()+INTERVAL 5 DAY,'15:00',20,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000011','50000000-0000-0000-0000-000000000010',CURDATE()+INTERVAL 3 DAY,'07:30',20,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000012','50000000-0000-0000-0000-000000000010',CURDATE()+INTERVAL 7 DAY,'07:30',20,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000013','50000000-0000-0000-0000-000000000011',CURDATE()+INTERVAL 2 DAY,'07:30',14,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000014','50000000-0000-0000-0000-000000000011',CURDATE()+INTERVAL 6 DAY,'07:30',14,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000015','50000000-0000-0000-0000-000000000012',CURDATE()+INTERVAL 5 DAY,'05:30',12,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000016','50000000-0000-0000-0000-000000000012',CURDATE()+INTERVAL 9 DAY,'05:30',12,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000017','50000000-0000-0000-0000-000000000013',CURDATE()+INTERVAL 4 DAY,'08:00',18,0,'10000000-0000-0000-0000-000000000005','SCHEDULED'),
('51000000-0000-0000-0000-000000000018','50000000-0000-0000-0000-000000000013',CURDATE()+INTERVAL 8 DAY,'08:00',18,0,'10000000-0000-0000-0000-000000000005','SCHEDULED');

INSERT INTO dat_tour (id, booking_code, lich_khoi_hanh_id, nguoi_dung_id, dat_phong_id, contact_name, contact_email, contact_phone, num_participants, unit_price, charge_to_room, status, special_requests) VALUES
('52000000-0000-0000-0000-000000000001','TOUR-DEMO-001','51000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-000000000006','30000000-0000-0000-0000-000000000003','Nguyễn Gia Hân','giahann@example.test','0912000001',2,890000,1,'PENDING','Có một khách ăn chay và cần suất ăn không có hải sản.'),
('52000000-0000-0000-0000-000000000002','TOUR-DEMO-002','51000000-0000-0000-0000-000000000003','10000000-0000-0000-0000-000000000007',NULL,'David Wilson','david.wilson@example.test','0912000002',2,650000,0,'CONFIRMED','Cần hướng dẫn viên hỗ trợ giao tiếp bằng tiếng Anh.');

INSERT INTO so_khach (id, folio_number, dat_phong_id, status, opened_at, closed_at) VALUES
('60000000-0000-0000-0000-000000000001','FOLIO-DEMO-001','30000000-0000-0000-0000-000000000003','OPEN',NOW()-INTERVAL 1 DAY,NULL),
('60000000-0000-0000-0000-000000000002','FOLIO-DEMO-002','30000000-0000-0000-0000-000000000004','OPEN',NOW()-INTERVAL 3 HOUR,NULL),
('60000000-0000-0000-0000-000000000003','FOLIO-DEMO-003','30000000-0000-0000-0000-000000000005','CLOSED',NOW()-INTERVAL 8 DAY,NOW()-INTERVAL 5 DAY);

INSERT INTO giao_dich_so_khach (id, so_khach_id, transaction_type, direction, amount, description, source_ref_type, source_ref_id, business_date, posted_by) VALUES
('62000000-0000-0000-0000-000000000001','60000000-0000-0000-0000-000000000001','ROOM','DEBIT',1800000,'Tiền phòng đêm đầu tiên','ROOM_NIGHT','31000000-0000-0000-0000-000000000003',CURDATE()-INTERVAL 1 DAY,'10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000002','60000000-0000-0000-0000-000000000001','FNB','DEBIT',270000,'Room service KOT-DEMO-002','FOOD_ORDER','43000000-0000-0000-0000-000000000002',CURDATE(),'10000000-0000-0000-0000-000000000004'),
('62000000-0000-0000-0000-000000000003','60000000-0000-0000-0000-000000000001','TOUR','DEBIT',1780000,'Tour Hội An về đêm','TOUR_BOOKING','52000000-0000-0000-0000-000000000001',CURDATE(),'10000000-0000-0000-0000-000000000005'),
('62000000-0000-0000-0000-000000000004','60000000-0000-0000-0000-000000000001','PAYMENT','CREDIT',1620000,'Tiền cọc booking','PAYMENT','61000000-0000-0000-0000-000000000002',CURDATE()-INTERVAL 7 DAY,NULL),
('62000000-0000-0000-0000-000000000005','60000000-0000-0000-0000-000000000002','ROOM','DEBIT',2400000,'Tiền phòng walk-in','ROOM_NIGHT','31000000-0000-0000-0000-000000000004',CURDATE(),'10000000-0000-0000-0000-000000000003'),
('62000000-0000-0000-0000-000000000006','60000000-0000-0000-0000-000000000002','FNB','DEBIT',645000,'Nhà hàng KOT-DEMO-001','FOOD_ORDER','43000000-0000-0000-0000-000000000001',CURDATE(),'10000000-0000-0000-0000-000000000004');

INSERT INTO thanh_toan (id, payment_code, payment_scope, dat_phong_id, method, amount, status, gateway_txn_id, paid_at) VALUES
('61000000-0000-0000-0000-000000000001','PAY-DEMO-001','DEPOSIT','30000000-0000-0000-0000-000000000002','BANK_TRANSFER',2160000,'SUCCEEDED','DEMO-BANK-001',NOW()-INTERVAL 2 DAY),
('61000000-0000-0000-0000-000000000002','PAY-DEMO-002','DEPOSIT','30000000-0000-0000-0000-000000000003','VNPAY',1620000,'SUCCEEDED','DEMO-VNPAY-002',NOW()-INTERVAL 7 DAY),
('61000000-0000-0000-0000-000000000003','PAY-DEMO-003','DEPOSIT','30000000-0000-0000-0000-000000000001','VNPAY',1620000,'INITIATED','DEMO-VNPAY-003',NULL);

INSERT INTO ngay_lam_viec (business_date, status, rooms_available, rooms_sold, occupancy_rate, room_revenue, fnb_revenue, tour_revenue, closed_at, closed_by) VALUES
(CURDATE()-INTERVAL 2 DAY,'CLOSED',13,8,61.54,14400000,2850000,1780000,NOW()-INTERVAL 2 DAY,'10000000-0000-0000-0000-000000000002'),
(CURDATE()-INTERVAL 1 DAY,'CLOSED',13,7,53.85,12600000,1980000,1300000,NOW()-INTERVAL 1 DAY,'10000000-0000-0000-0000-000000000002'),
(CURDATE(),'OPEN',13,2,15.38,0,0,0,NULL,NULL);

INSERT INTO nhat_ky_thong_bao (channel, template_code, recipient, subject, payload, status, provider_id, sent_at) VALUES
('EMAIL','BOOKING_CONFIRM','guest.david@demo.phucnguyen.vn','Xác nhận đơn BK-DEMO-002',JSON_OBJECT('bookingCode','BK-DEMO-002'),'SENT','DEMO-MAIL-001',NOW()-INTERVAL 2 DAY),
('SMS','CHECKIN_REMINDER','0912000002',NULL,JSON_OBJECT('bookingCode','BK-DEMO-002'),'QUEUED',NULL,NULL),
('EMAIL','PAYMENT_FAILED','minhanh@example.test','Thanh toán chưa hoàn tất',JSON_OBJECT('bookingCode','BK-DEMO-007'),'FAILED',NULL,NULL);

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
    (SELECT COUNT(*) FROM ton_kho_phong WHERE sold < 0 OR sold > allotment) AS invalid_room_inventory,
    (SELECT COUNT(*) FROM lich_khoi_hanh_tour WHERE booked_seats < 0 OR booked_seats > capacity) AS invalid_tour_inventory,
    (SELECT COUNT(*) FROM dat_ban WHERE slot_end <= slot_start OR party_size <= 0) AS invalid_table_reservations;

SELECT status, COUNT(*) AS total
FROM dat_phong
GROUP BY status
ORDER BY status;
