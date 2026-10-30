-- =====================================================================
-- V6 — Đặt bàn: bỏ trạng thái PENDING, thêm email liên hệ (đồng bộ với commit b33caa2 "DB bo PENDING o dat ban").
-- Chạy trên DB đã có. DB tạo mới từ hotel_management.sql hiện tại ĐÃ có các thay đổi này.
-- Chạy lại nhiều lần vẫn an toàn. Nên backup DB trước khi chạy.
-- =====================================================================
USE hotel_management;

DROP PROCEDURE IF EXISTS _v6_add_column;
DELIMITER $$
CREATE PROCEDURE _v6_add_column(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_ddl VARCHAR(500))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
        SET @v6_sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_ddl);
        PREPARE stmt FROM @v6_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- Email liên hệ để gửi xác nhận đặt bàn
CALL _v6_add_column('dat_ban', 'contact_email', 'VARCHAR(190) NULL AFTER contact_phone');

-- Đơn đang chờ xếp bàn: đã có bàn -> xác nhận; chưa có bàn -> hủy (luồng mới tự gán bàn khi đặt, không còn bước chờ)
UPDATE dat_ban SET status = 'CONFIRMED'
WHERE status = 'PENDING' AND ban_an_id IS NOT NULL;

UPDATE dat_ban
SET status = 'CANCELLED',
    note = LEFT(CONCAT_WS(' | ', NULLIF(note, ''), '[V6] Hủy tự động: hệ thống bỏ bước chờ xếp bàn, vui lòng đặt lại'), 300)
WHERE status = 'PENDING';

ALTER TABLE dat_ban
    MODIFY status ENUM ('CONFIRMED','SEATED','COMPLETED','CANCELLED','NO_SHOW') NOT NULL DEFAULT 'CONFIRMED';

-- Lưu ý: hotel_management.sql khai báo ban_an_id NOT NULL. Migration này KHÔNG ép NOT NULL vì các đơn cũ đã hủy
-- ở trên có thể chưa từng được gán bàn (ép NOT NULL sẽ lỗi). Đơn mới luôn có bàn do service tự gán.

DROP PROCEDURE IF EXISTS _v6_add_column;
