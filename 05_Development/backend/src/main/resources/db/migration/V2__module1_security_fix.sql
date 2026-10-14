-- =====================================================================
-- V2 — Module 1 security & compliance fix (UC01, UC02, UC03, UC05)
-- Chạy trên DB đã tạo bằng hotel_management.sql (bản V1).
-- DB tạo mới từ hotel_management.sql hiện tại ĐÃ bao gồm các thay đổi này,
-- không cần chạy lại file này.
--
-- Truy xuất RTM:
--   BR-BIZ-02  : failed_login_count, locked_until, status LOCKED
--   BR-BIZ-03  : bảng refresh_token (thu hồi khi logout / xóa dữ liệu)
--   BR-BIZ-04  : verification_expires_at (xác thực email 24h)
--   BR-BIZ-05  : UNIQUE(nguoi_dung_id) trên nguoi_dung_vai_tro -> 1 role/tài khoản
--   UC03       : must_change_password, status DISABLED (Admin vô hiệu hóa)
--   BR-LEGAL-01: dat_phong.id_number_encrypted/hash thay cho id_number_raw
--   BR-LEGAL-05: bảng nhat_ky_kiem_toan (audit log, lưu >= 5 năm)
--   BR-LEGAL-03: yeu_cau_du_lieu.approved_at/due_at/escalated_at (SLA 72h)
--   BR-DATA-04 : nguoi_dung.deleted_at (soft delete)
-- =====================================================================
USE hotel_management;
-- File này IDEMPOTENT: chạy lại nhiều lần / chạy trên DB đã có một phần thay đổi đều an toàn
-- (mỗi cột / index / constraint / bảng chỉ được thêm nếu chưa tồn tại). Nên backup DB trước khi chạy.

-- ---------- Thủ tục hỗ trợ (xóa ở cuối file) ----------
DROP PROCEDURE IF EXISTS _v2_add_column;
DROP PROCEDURE IF EXISTS _v2_add_index;
DROP PROCEDURE IF EXISTS _v2_add_unique;
DELIMITER $$
CREATE PROCEDURE _v2_add_column(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_ddl VARCHAR(500))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
        SET @v2_sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_ddl);
        PREPARE stmt FROM @v2_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
CREATE PROCEDURE _v2_add_index(IN p_table VARCHAR(64), IN p_index VARCHAR(64), IN p_cols VARCHAR(255))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND INDEX_NAME = p_index) THEN
        SET @v2_sql = CONCAT('CREATE INDEX `', p_index, '` ON `', p_table, '` (', p_cols, ')');
        PREPARE stmt FROM @v2_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
CREATE PROCEDURE _v2_add_unique(IN p_table VARCHAR(64), IN p_name VARCHAR(64), IN p_cols VARCHAR(255))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND CONSTRAINT_NAME = p_name) THEN
        SET @v2_sql = CONCAT('ALTER TABLE `', p_table, '` ADD CONSTRAINT `', p_name, '` UNIQUE (', p_cols, ')');
        PREPARE stmt FROM @v2_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- ---------- nguoi_dung ----------
ALTER TABLE nguoi_dung
    MODIFY status ENUM ('PENDING_VERIFICATION','ACTIVE','LOCKED','DISABLED','ANONYMIZED')
        NOT NULL DEFAULT 'PENDING_VERIFICATION';
CALL _v2_add_column('nguoi_dung', 'failed_login_count',      'INT NOT NULL DEFAULT 0 AFTER last_login_at');
CALL _v2_add_column('nguoi_dung', 'locked_until',            'DATETIME NULL AFTER failed_login_count');
CALL _v2_add_column('nguoi_dung', 'must_change_password',    'TINYINT(1) NOT NULL DEFAULT 0 AFTER locked_until');
CALL _v2_add_column('nguoi_dung', 'verification_expires_at', 'DATETIME NULL AFTER verification_token');
CALL _v2_add_column('nguoi_dung', 'deleted_at',              'DATETIME NULL AFTER anonymized_at');

-- ---------- nguoi_dung_vai_tro: 1 tài khoản = 1 vai trò (BR-BIZ-05) ----------
-- Dọn dữ liệu cũ: giữ lại vai trò CAO NHẤT của mỗi người dùng
-- (ADMIN > MANAGER > RECEPTIONIST > FNB_STAFF > TOUR_GUIDE > GUEST) — không bao giờ làm mất quyền ADMIN.
-- BƯỚC KIỂM TRA (chạy trước, xem ai bị ảnh hưởng):
--   SELECT ndvt.nguoi_dung_id, GROUP_CONCAT(vt.code) FROM nguoi_dung_vai_tro ndvt
--   JOIN vai_tro vt ON vt.id = ndvt.vai_tro_id GROUP BY ndvt.nguoi_dung_id HAVING COUNT(*) > 1;
DELETE ndvt
FROM nguoi_dung_vai_tro ndvt
         JOIN (SELECT x.nguoi_dung_id, x.vai_tro_id,
                      ROW_NUMBER() OVER (
                          PARTITION BY x.nguoi_dung_id
                          ORDER BY FIELD(vt.code, 'ADMIN', 'MANAGER', 'RECEPTIONIST', 'FNB_STAFF', 'TOUR_GUIDE', 'GUEST') = 0,
                                   FIELD(vt.code, 'ADMIN', 'MANAGER', 'RECEPTIONIST', 'FNB_STAFF', 'TOUR_GUIDE', 'GUEST'),
                                   x.assigned_at DESC) AS rn
               FROM nguoi_dung_vai_tro x
                        JOIN vai_tro vt ON vt.id = x.vai_tro_id) ranked
              ON ranked.nguoi_dung_id = ndvt.nguoi_dung_id AND ranked.vai_tro_id = ndvt.vai_tro_id
WHERE ranked.rn > 1;

CALL _v2_add_unique('nguoi_dung_vai_tro', 'uq_ndvt_one_role', 'nguoi_dung_id');

-- ---------- ho_so_khach: metadata file CCCD đã mã hóa ----------
CALL _v2_add_column('ho_so_khach', 'id_document_mime',        'VARCHAR(50) NULL AFTER id_document_image_url');
CALL _v2_add_column('ho_so_khach', 'id_document_uploaded_at', 'DATETIME NULL AFTER id_document_mime');

-- ---------- dat_phong: bỏ lưu CCCD dạng plaintext ----------
-- id_number_raw được giữ tạm để ứng dụng tự mã hóa dữ liệu cũ khi khởi động
-- (LegacyIdNumberMigrator), sau đó cột này luôn NULL. Có thể DROP ở V3.
CALL _v2_add_column('dat_phong', 'id_number_raw',       'VARCHAR(50) NULL AFTER contact_phone');
CALL _v2_add_column('dat_phong', 'id_number_encrypted', 'VARBINARY(512) NULL AFTER id_number_raw');
CALL _v2_add_column('dat_phong', 'id_number_hash',      'CHAR(64) NULL AFTER id_number_encrypted');

-- ---------- yeu_cau_du_lieu: SLA 72h + từ chối ----------
CALL _v2_add_column('yeu_cau_du_lieu', 'approved_at',   'DATETIME NULL AFTER requested_at');
CALL _v2_add_column('yeu_cau_du_lieu', 'due_at',        'DATETIME NULL AFTER approved_at');
CALL _v2_add_column('yeu_cau_du_lieu', 'escalated_at',  'DATETIME NULL AFTER due_at');
CALL _v2_add_column('yeu_cau_du_lieu', 'reject_reason', 'VARCHAR(500) NULL AFTER escalated_at');

-- ---------- refresh_token (BR-BIZ-03) ----------
CREATE TABLE IF NOT EXISTS refresh_token (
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

CALL _v2_add_index('refresh_token', 'ix_refresh_token_user', 'nguoi_dung_id, revoked_at');

-- ---------- nhat_ky_kiem_toan (BR-LEGAL-05) ----------
-- Append-only. KHÔNG có FK tới nguoi_dung để bản ghi tồn tại đủ 5 năm kể cả
-- khi tài khoản bị ẩn danh hóa. Cột detail KHÔNG được chứa dữ liệu cá nhân.
CREATE TABLE IF NOT EXISTS nhat_ky_kiem_toan (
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

CALL _v2_add_index('nhat_ky_kiem_toan', 'ix_nkkt_target', 'target_type, target_id, created_at');
CALL _v2_add_index('nhat_ky_kiem_toan', 'ix_nkkt_actor',  'actor_id, created_at');
CALL _v2_add_index('nhat_ky_kiem_toan', 'ix_nkkt_action', 'action, created_at');

-- ---------- Dọn thủ tục hỗ trợ ----------
DROP PROCEDURE IF EXISTS _v2_add_column;
DROP PROCEDURE IF EXISTS _v2_add_index;
DROP PROCEDURE IF EXISTS _v2_add_unique;

-- ---------- Cập nhật thủ tục ẩn danh hóa theo BR-LEGAL-04 ----------
DROP PROCEDURE IF EXISTS sp_an_danh_hoa_khach;
DELIMITER $$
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
