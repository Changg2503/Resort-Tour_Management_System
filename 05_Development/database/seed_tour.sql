-- =====================================================================
-- DỮ LIỆU MẪU MODULE 4 — TOUR (dùng để test UC15 / UC16)
-- Resort: PhucNguyen Resort & Tour Hub
--   ▶ Vị trí: Đường Võ Nguyên Giáp, Phường Mỹ An, Quận Ngũ Hành Sơn, Đà Nẵng
--   ▶ Tọa độ: 16.0544°N, 108.2022°E
--
-- Tọa độ điểm đến tour (dùng cho API thời tiết & bản đồ):
--   TOUR-BANA      : Đỉnh Bà Nà / Núi Chúa  → 15.9985°N, 107.9878°E
--   TOUR-HOIAN     : Chùa Cầu, Hội An        → 15.8773°N, 108.3260°E
--   TOUR-CULAOCHAM : Bãi Chồng, Cù Lao Chàm → 15.9700°N, 108.5175°E
--
-- Chạy SAU hotel_management.sql:  mysql -u root -p hotel_management < seed_tour.sql
-- Lịch khởi hành tính theo CURDATE() nên chạy lại lúc nào cũng có lịch tương lai.
-- =====================================================================

SET @t1 = '7f1c0a10-0000-4000-8000-000000000001';
SET @t2 = '7f1c0a10-0000-4000-8000-000000000002';
SET @t3 = '7f1c0a10-0000-4000-8000-000000000003';

INSERT INTO tour (id, code, name, description, itinerary, duration_hours, price_per_person,
                  min_participants, meeting_point, latitude, longitude,
                  safety_warning, insurance_info, refund_policy, is_active)
VALUES
    -- ── TOUR 1: Bà Nà Hills & Golden Bridge ────────────────────────────────────
    -- Điểm đến: Đỉnh Núi Chúa / Bà Nà Hills (15.9985°N, 107.9878°E)
    (@t1, 'TOUR-BANA', 'Bà Nà Hills & Golden Bridge',
     'Trải nghiệm kỳ quan Cầu Vàng trên mây tại Bà Nà Hills — khu du lịch nghỉ dưỡng 5 sao nằm ở độ cao 1.487m, mang phong cách làng quê Pháp giữa lòng núi Chúa, Đà Nẵng.',
     '07:30 Xe đón khách tại sảnh PhucNguyen Resort (Võ Nguyên Giáp, Mỹ An, Đà Nẵng)\n08:30 Khởi hành lên Bà Nà Hills bằng cáp treo (dài nhất Đông Nam Á)\n09:15 Tham quan Golden Bridge — Cầu Vàng biểu tượng\n10:30 Khám phá Làng Pháp: Nhà thờ, vườn hoa Le Jardin D''Amour\n12:00 Ăn trưa buffet tại nhà hàng trên đỉnh núi\n13:30 Vui chơi Fantasy Park & các trò chơi cảm giác mạnh\n15:00 Cáp treo xuống núi\n16:00 Xe đưa khách về resort',
     8.50, 950000.00, 2,
     'Sảnh PhucNguyen Resort, Đường Võ Nguyên Giáp, Phường Mỹ An, Quận Ngũ Hành Sơn, Đà Nẵng',
     15.9985, 107.9878,
     'Thời tiết trên núi có thể thay đổi đột ngột — mang áo khoác dù trời nắng ở Đà Nẵng. Trẻ em dưới 1m không được lên một số trò chơi cảm giác mạnh. Không leo trèo qua rào chắn tại Cầu Vàng. Người có bệnh tim mạch, huyết áp cao cần tham khảo ý kiến bác sĩ trước khi tham gia.',
     'Bảo hiểm du lịch Bảo Việt, mức bồi thường tối đa 100.000.000 VNĐ/người/vụ, đã bao gồm trong giá tour.',
     'VI: Hủy trước 48 giờ hoàn 100%; từ 24–48 giờ hoàn 50%; dưới 24 giờ không hoàn tiền. Tour bị hủy do thời tiết/sự cố kỹ thuật cáp treo được hoàn 100%.\nEN: Cancel 48h+ before departure: 100% refund; 24–48h: 50%; under 24h: no refund. Weather/cable car cancellations are fully refunded.',
     1),

    -- ── TOUR 2: Phố Cổ Hội An Về Đêm ──────────────────────────────────────────
    -- Điểm đến: Chùa Cầu Hội An (15.8773°N, 108.3260°E)  ~30 km từ resort
    (@t2, 'TOUR-HOIAN', 'Phố Cổ Hội An Về Đêm',
     'Hành trình khám phá Phố cổ Hội An — Di sản văn hóa thế giới UNESCO, nổi tiếng với những chiếc đèn lồng rực rỡ sắc màu, kiến trúc cổ kính và ẩm thực đặc sắc miền Trung.',
     '15:30 Xe đón khách tại sảnh PhucNguyen Resort (Võ Nguyên Giáp, Mỹ An, Đà Nẵng)\n16:30 Đến Hội An, tham quan Chùa Cầu — biểu tượng phố cổ\n17:00 Dạo bộ phố cổ, thăm Nhà cổ Tấn Ký, Hội quán Phúc Kiến\n18:00 Thả đèn hoa đăng trên sông Hoài\n18:30 Ăn tối với các món đặc sản: Cao Lầu, Mì Quảng, Bánh Mì Hội An\n20:00 Ngắm phố đèn lồng về đêm, tự do mua sắm\n21:30 Xe đưa khách về resort',
     6.00, 650000.00, 2,
     'Sảnh PhucNguyen Resort, Đường Võ Nguyên Giáp, Phường Mỹ An, Quận Ngũ Hành Sơn, Đà Nẵng',
     15.8773, 108.3260,
     'Đường phố cổ lát đá có thể trơn trượt khi mưa — mang giày đế bằng, không đi dép cao gót. Giữ gìn tài sản cá nhân ở nơi đông người. Không tự ý đụng chạm hiện vật trong nhà cổ. Thả đèn lồng đúng khu vực quy định, không thả gần mái nhà.',
     'Bảo hiểm tai nạn PVI, mức bồi thường tối đa 50.000.000 VNĐ/người, đã bao gồm trong giá tour.',
     'VI: Hủy trước 24 giờ hoàn 100%; dưới 24 giờ hoàn 50%. Không hoàn tiền khi khách không có mặt đúng giờ.\nEN: Cancel 24h+ before departure: 100% refund; under 24h: 50% refund. No refund for no-shows.',
     1),

    -- ── TOUR 3: Lặn Ngắm San Hô Cù Lao Chàm ───────────────────────────────────
    -- Điểm đến: Bãi Chồng, Cù Lao Chàm (15.9700°N, 108.5175°E)  ~65 km từ resort
    -- Xuất phát từ Đà Nẵng → Bến tàu Cửa Đại (Hội An)
    (@t3, 'TOUR-CULAOCHAM', 'Lặn Ngắm San Hô Cù Lao Chàm',
     'Khám phá vẻ đẹp hoang sơ của Khu dự trữ sinh quyển thế giới Cù Lao Chàm — nơi có hệ sinh thái san hô phong phú bậc nhất Việt Nam, làn nước trong xanh tuyệt đẹp.',
     '06:30 Xe đón khách tại sảnh PhucNguyen Resort (Võ Nguyên Giáp, Mỹ An, Đà Nẵng)\n07:30 Ra bến tàu Cửa Đại, Hội An (cách resort ~30 km)\n08:00 Tàu cao tốc ra đảo Cù Lao Chàm (45 phút)\n09:00 Tập huấn kỹ thuật lặn ngắm san hô (snorkeling)\n09:30 Lặn ngắm san hô tại Bãi Ông, Bãi Bìm\n11:30 Tắm biển và nghỉ ngơi tại bãi cát trắng\n12:00 Ăn trưa hải sản tươi sống tại nhà hàng trên đảo\n13:30 Tham quan làng chài, Chùa Hải Tạng, rừng nguyên sinh\n15:30 Tàu về đất liền (Bến Cửa Đại)\n17:00 Xe đưa khách về resort',
     10.50, 1350000.00, 4,
     'Sảnh PhucNguyen Resort, Đường Võ Nguyên Giáp, Phường Mỹ An, Quận Ngũ Hành Sơn, Đà Nẵng',
     15.9700, 108.5175,
     'BẮT BUỘC biết bơi hoặc mặc áo phao khi tham gia lặn snorkeling. Không lặn một mình — luôn đi theo cặp và hướng dẫn viên. Không dẫm lên san hô, không lấy sinh vật biển. Tour sẽ bị hủy khi sóng cấp 4 trở lên hoặc có cảnh báo thời tiết xấu từ cơ quan khí tượng. Không phù hợp với người có bệnh tai, tim mạch, phụ nữ mang thai.',
     'Bảo hiểm thể thao dưới nước Liberty, mức bồi thường tối đa 150.000.000 VNĐ/người/vụ, đã bao gồm trong giá tour.',
     'VI: Hủy trước 48 giờ hoàn 100%; từ 24–48 giờ hoàn 30%; dưới 24 giờ không hoàn tiền. Tour bị hủy do thời tiết xấu hoặc cảnh báo biển động được hoàn 100%.\nEN: Cancel 48h+ before departure: 100% refund; 24–48h: 30%; under 24h: no refund. Weather/sea condition cancellations are fully refunded.',
     1)
-- Chạy lại seed (hoặc DB còn dữ liệu mẫu cũ) → ghi đè
ON DUPLICATE KEY UPDATE
    code = VALUES(code), name = VALUES(name), description = VALUES(description),
    itinerary = VALUES(itinerary), duration_hours = VALUES(duration_hours),
    price_per_person = VALUES(price_per_person), min_participants = VALUES(min_participants),
    meeting_point = VALUES(meeting_point), latitude = VALUES(latitude), longitude = VALUES(longitude),
    safety_warning = VALUES(safety_warning), insurance_info = VALUES(insurance_info),
    refund_policy = VALUES(refund_policy), is_active = VALUES(is_active);

-- ── Ảnh tour (cột theo schema anh_tour: image_url, caption, sort_order) ──
DELETE FROM anh_tour WHERE tour_id IN (@t1, @t2, @t3);
INSERT INTO anh_tour (tour_id, image_url, caption, sort_order) VALUES
    (@t1, 'https://images.unsplash.com/photo-1583417319070-4a69db38a482?auto=format&fit=crop&w=1200&q=80', 'Cầu Vàng — Bà Nà Hills, Đà Nẵng', 0),
    (@t1, 'https://images.unsplash.com/photo-1558618666-fcd25c85cd64?auto=format&fit=crop&w=1200&q=80', 'Làng Pháp trên đỉnh Bà Nà (1.487m)', 1),
    (@t2, 'https://images.unsplash.com/photo-1540611025311-01df3cef54b5?auto=format&fit=crop&w=1200&q=80', 'Phố cổ Hội An về đêm — UNESCO', 0),
    (@t2, 'https://images.unsplash.com/photo-1602526212974-0a85a0c1ca9c?auto=format&fit=crop&w=1200&q=80', 'Đèn lồng Hội An trên sông Hoài', 1),
    (@t3, 'https://images.unsplash.com/photo-1544551763-46a013bb70d5?auto=format&fit=crop&w=1200&q=80', 'San hô Cù Lao Chàm — Khu dự trữ sinh quyển', 0),
    (@t3, 'https://images.unsplash.com/photo-1530053969600-caed2596d242?auto=format&fit=crop&w=1200&q=80', 'Biển đảo Cù Lao Chàm, Hội An', 1);

-- ── Lịch khởi hành (từ ngày mai, chạy lại lúc nào cũng có lịch tương lai) ──
INSERT IGNORE INTO lich_khoi_hanh_tour
    (id, tour_id, departure_date, departure_time, capacity, booked_seats, status)
VALUES
    -- Bà Nà Hills (xuất phát 07:30 từ PhucNguyen Resort, Đà Nẵng)
    (UUID(), @t1, DATE_ADD(CURDATE(), INTERVAL 1 DAY),  '07:30:00', 20, 0, 'SCHEDULED'),
    (UUID(), @t1, DATE_ADD(CURDATE(), INTERVAL 3 DAY),  '07:30:00', 20, 0, 'SCHEDULED'),
    (UUID(), @t1, DATE_ADD(CURDATE(), INTERVAL 7 DAY),  '07:30:00', 20, 0, 'SCHEDULED'),
    (UUID(), @t1, DATE_ADD(CURDATE(), INTERVAL 10 DAY), '07:30:00', 20, 0, 'SCHEDULED'),
    -- Hội An về đêm (xuất phát 15:30 từ Đà Nẵng ~30 km)
    (UUID(), @t2, DATE_ADD(CURDATE(), INTERVAL 1 DAY),  '15:30:00', 25, 0, 'SCHEDULED'),
    (UUID(), @t2, DATE_ADD(CURDATE(), INTERVAL 2 DAY),  '15:30:00', 25, 0, 'SCHEDULED'),
    (UUID(), @t2, DATE_ADD(CURDATE(), INTERVAL 5 DAY),  '15:30:00', 25, 0, 'SCHEDULED'),
    (UUID(), @t2, DATE_ADD(CURDATE(), INTERVAL 8 DAY),  '15:30:00', 25, 0, 'SCHEDULED'),
    -- Cù Lao Chàm (xuất phát sớm 06:30, tàu từ Bến Cửa Đại, Hội An ~65 km từ resort)
    (UUID(), @t3, DATE_ADD(CURDATE(), INTERVAL 2 DAY),  '06:30:00', 15, 0, 'SCHEDULED'),
    (UUID(), @t3, DATE_ADD(CURDATE(), INTERVAL 5 DAY),  '06:30:00', 15, 0, 'SCHEDULED'),
    (UUID(), @t3, DATE_ADD(CURDATE(), INTERVAL 9 DAY),  '06:30:00', 15, 0, 'SCHEDULED');

-- =====================================================================
-- SCRIPT TẠO DỮ LIỆU ĐỂ TEST TOUR GUIDE (Mô đun 4)
-- =====================================================================

-- Sử dụng tài khoản có sẵn trong datatest.txt:
-- Email: guide@phucnguyen.vn
-- Mật khẩu: 123456

-- 1. Cập nhật lịch khởi hành TOUR 1 thành HÔM NAY và gán cho Guide này (tránh lỗi Duplicate Key)
INSERT IGNORE INTO lich_khoi_hanh_tour (id, tour_id, departure_date, departure_time, capacity, booked_seats, status) 
VALUES (UUID(), @t1, CURDATE(), '08:00:00', 20, 0, 'SCHEDULED');

UPDATE lich_khoi_hanh_tour 
SET guide_id = (SELECT id FROM nguoi_dung WHERE email = 'guide@phucnguyen.vn' LIMIT 1)
WHERE tour_id = @t1 AND departure_date = CURDATE() AND departure_time = '08:00:00' LIMIT 1;

-- 2. Tạo vài Booking (đã CONFIRMED) cho chuyến đi này để test điểm danh
INSERT IGNORE INTO dat_tour (id, booking_code, lich_khoi_hanh_id, contact_name, contact_phone, num_participants, unit_price, status, charge_to_room, created_at)
SELECT UUID(), 'BK-TEST-001', id, 'Nguyễn Văn A', '0911111111', 2, 950000, 'CONFIRMED', 0, NOW()
FROM lich_khoi_hanh_tour WHERE guide_id = (SELECT id FROM nguoi_dung WHERE email = 'guide@phucnguyen.vn' LIMIT 1) LIMIT 1;

INSERT IGNORE INTO dat_tour (id, booking_code, lich_khoi_hanh_id, contact_name, contact_phone, num_participants, unit_price, status, charge_to_room, created_at, special_requests)
SELECT UUID(), 'BK-TEST-002', id, 'Trần Thị B', '0922222222', 3, 950000, 'CONFIRMED', 0, NOW(), 'Gia đình có trẻ em'
FROM lich_khoi_hanh_tour WHERE guide_id = (SELECT id FROM nguoi_dung WHERE email = 'guide@phucnguyen.vn' LIMIT 1) LIMIT 1;

-- 3. Cập nhật lại số lượng khách đã đặt (booked_seats) cho đúng
UPDATE lich_khoi_hanh_tour l
SET booked_seats = (SELECT COALESCE(SUM(num_participants), 0) FROM dat_tour WHERE lich_khoi_hanh_id = l.id AND status IN ('CONFIRMED', 'COMPLETED', 'NO_SHOW'))
WHERE guide_id = (SELECT id FROM nguoi_dung WHERE email = 'guide@phucnguyen.vn' LIMIT 1);
