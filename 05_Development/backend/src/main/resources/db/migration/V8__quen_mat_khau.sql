-- =====================================================================
-- V8 — UC01: Quên mật khẩu — hệ thống gửi MẬT KHẨU TẠM ngẫu nhiên qua email.
--   temp_password_hash       : BCrypt của mật khẩu tạm (không lưu bản rõ)
--   temp_password_expires_at : hạn mật khẩu tạm (mặc định 30 phút)
-- Mật khẩu cũ vẫn dùng được cho tới khi người dùng đăng nhập bằng mật khẩu tạm.
-- Chạy trên DB đã có. DB tạo mới từ hotel_management.sql hiện tại ĐÃ có các thay đổi này.
-- Chạy lại nhiều lần vẫn an toàn. Nên backup DB trước khi chạy.
-- =====================================================================
USE hotel_management;

DROP PROCEDURE IF EXISTS _v8_add_column;
DROP PROCEDURE IF EXISTS _v8_drop_column;
DELIMITER $$
CREATE PROCEDURE _v8_add_column(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_ddl VARCHAR(500))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
        SET @v8_sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_ddl);
        PREPARE stmt FROM @v8_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
CREATE PROCEDURE _v8_drop_column(IN p_table VARCHAR(64), IN p_column VARCHAR(64))
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
        SET @v8_sql = CONCAT('ALTER TABLE `', p_table, '` DROP COLUMN `', p_column, '`');
        PREPARE stmt FROM @v8_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL _v8_add_column('nguoi_dung', 'temp_password_hash', 'VARCHAR(100) NULL AFTER verification_expires_at');
CALL _v8_add_column('nguoi_dung', 'temp_password_expires_at', 'DATETIME NULL AFTER temp_password_hash');

-- Dọn cột của bản nháp trước (link đặt lại mật khẩu) nếu DB đã lỡ chạy bản đó
SET @v8_ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'nguoi_dung'
                 AND INDEX_NAME = 'ix_nguoi_dung_reset_token');
SET @v8_sql := IF(@v8_ix > 0, 'DROP INDEX ix_nguoi_dung_reset_token ON nguoi_dung', 'SELECT 1');
PREPARE stmt FROM @v8_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
CALL _v8_drop_column('nguoi_dung', 'password_reset_token');
CALL _v8_drop_column('nguoi_dung', 'password_reset_expires_at');

DROP PROCEDURE IF EXISTS _v8_add_column;
DROP PROCEDURE IF EXISTS _v8_drop_column;
