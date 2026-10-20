-- =====================================================================
-- V3 — UC17 điểm danh & trạng thái chuyến đi tour (nhánh thu/feature)
-- Chạy trên DB đã có (đã chạy V2). DB tạo mới từ hotel_management.sql hiện tại
-- ĐÃ có các cột này, không cần chạy file này.
-- File IDEMPOTENT: chạy lại nhiều lần vẫn an toàn.
-- =====================================================================
USE hotel_management;

DROP PROCEDURE IF EXISTS _v3_add_column;
DELIMITER $$
CREATE PROCEDURE _v3_add_column(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_ddl VARCHAR(500))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
        SET @v3_sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_ddl);
        PREPARE stmt FROM @v3_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- UC17: thời gian thực tế bắt đầu khởi hành (HDV đóng danh sách điểm danh) / kết thúc tour
CALL _v3_add_column('lich_khoi_hanh_tour', 'actual_departure_at',  'DATETIME NULL');
CALL _v3_add_column('lich_khoi_hanh_tour', 'actual_completion_at', 'DATETIME NULL AFTER actual_departure_at');
-- UC17: ghi chú của HDV khi điểm danh (trường hợp đặc biệt)
CALL _v3_add_column('dat_tour', 'attendance_note', 'VARCHAR(500) NULL');

DROP PROCEDURE IF EXISTS _v3_add_column;
