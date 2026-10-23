-- =====================================================================
-- V5 — Lễ tân đặt tour hộ khách tại quầy: email liên hệ không bắt buộc (chỉ bắt buộc SĐT).
-- Chạy sau V4. DB tạo mới từ hotel_management.sql hiện tại ĐÃ bao gồm thay đổi này.
-- =====================================================================
USE hotel_management;

ALTER TABLE dat_tour MODIFY contact_email VARCHAR(190) NULL;
