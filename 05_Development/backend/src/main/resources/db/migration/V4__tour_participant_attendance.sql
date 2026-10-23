-- =====================================================================
-- V4 — UC17 điểm danh từng người tham gia tour (thay vì cả đơn).
-- Chạy sau V3. DB tạo mới từ hotel_management.sql hiện tại ĐÃ bao gồm cột này.
-- =====================================================================
USE hotel_management;

ALTER TABLE khach_tham_gia_tour
    ADD COLUMN attendance_status ENUM ('PRESENT','ABSENT') NULL AFTER is_booker; -- NULL = chưa điểm danh

-- Đơn đã điểm danh theo kiểu cũ (cả đơn): đồng bộ xuống từng người tham gia
UPDATE khach_tham_gia_tour k JOIN dat_tour t ON t.id = k.dat_tour_id
SET k.attendance_status = CASE t.status WHEN 'COMPLETED' THEN 'PRESENT' WHEN 'NO_SHOW' THEN 'ABSENT' END
WHERE t.status IN ('COMPLETED', 'NO_SHOW');
