-- =====================================================================
-- V3 — UC16 đặt tour cho nhiều người: lưu danh sách người tham gia.
-- Chạy trên DB đã có bảng dat_tour. DB tạo mới từ hotel_management.sql hiện tại
-- ĐÃ bao gồm bảng này, không cần chạy lại file này.
-- =====================================================================
USE hotel_management;

CREATE TABLE khach_tham_gia_tour (
                          id             CHAR(36)     NOT NULL DEFAULT (UUID()),
                          dat_tour_id    CHAR(36)     NOT NULL,
                          sort_order     SMALLINT     NOT NULL,   -- thứ tự Khách 1, Khách 2…
                          full_name      VARCHAR(150) NOT NULL,
                          phone          VARCHAR(20)      NULL,
                          date_of_birth  DATE             NULL,
                          is_booker      TINYINT(1)   NOT NULL DEFAULT 0, -- người đặt tour cũng tham gia
                          CONSTRAINT pk_khach_tham_gia_tour PRIMARY KEY (id),
                          CONSTRAINT fk_ktgt_dat_tour FOREIGN KEY (dat_tour_id)
                              REFERENCES dat_tour (id) ON DELETE CASCADE,
                          CONSTRAINT uq_ktgt_thu_tu UNIQUE (dat_tour_id, sort_order)
) ENGINE = InnoDB;
