-- =====================================================================
-- V7 — Khai báo lưu trú (Luật Cư trú Điều 30): bổ sung cột phục vụ trang quản lý & xuất danh sách.
--   stay_purpose : lý do lưu trú (nội dung bắt buộc của thông báo lưu trú)
--   exported_by  : nhân viên đánh dấu đã khai báo / xuất danh sách
--   updated_at   : lần sửa gần nhất
-- Chạy trên DB đã có. DB tạo mới từ hotel_management.sql hiện tại ĐÃ có các thay đổi này.
-- Chạy lại nhiều lần vẫn an toàn. Nên backup DB trước khi chạy.
-- =====================================================================
USE hotel_management;

DROP PROCEDURE IF EXISTS _v7_add_column;
DELIMITER $$
CREATE PROCEDURE _v7_add_column(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_ddl VARCHAR(500))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
        SET @v7_sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_ddl);
        PREPARE stmt FROM @v7_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL _v7_add_column('khai_bao_luu_tru', 'stay_purpose', 'VARCHAR(150) NULL AFTER permanent_address');
CALL _v7_add_column('khai_bao_luu_tru', 'exported_by', 'CHAR(36) NULL AFTER exported_at');
CALL _v7_add_column('khai_bao_luu_tru', 'updated_at', 'DATETIME NULL AFTER exported_by');

UPDATE khai_bao_luu_tru SET stay_purpose = 'Du lịch, nghỉ dưỡng' WHERE stay_purpose IS NULL;

-- FK người xuất (nhân viên bị xóa -> giữ bản ghi, để NULL)
SET @v7_fk := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'khai_bao_luu_tru'
                 AND CONSTRAINT_NAME = 'fk_kblt_exported_by');
SET @v7_sql := IF(@v7_fk = 0,
    'ALTER TABLE khai_bao_luu_tru ADD CONSTRAINT fk_kblt_exported_by FOREIGN KEY (exported_by) REFERENCES nguoi_dung (id) ON DELETE SET NULL',
    'SELECT 1');
PREPARE stmt FROM @v7_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Index lọc theo trạng thái đã/chưa khai báo
SET @v7_ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'khai_bao_luu_tru'
                 AND INDEX_NAME = 'ix_kblt_exported');
SET @v7_sql := IF(@v7_ix = 0,
    'CREATE INDEX ix_kblt_exported ON khai_bao_luu_tru (exported_at, declared_at)',
    'SELECT 1');
PREPARE stmt FROM @v7_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

DROP PROCEDURE IF EXISTS _v7_add_column;
