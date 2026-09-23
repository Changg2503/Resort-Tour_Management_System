-- =====================================================================
-- DỮ LIỆU MẪU MODULE 4 — TOUR (dùng để test UC15 / UC16)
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
    (@t1, 'TOUR-HALONG', 'Du thuyền Vịnh Hạ Long',
     'Du ngoạn Vịnh Hạ Long trên du thuyền 5 sao, chèo kayak hang Luồn và ngắm hoàng hôn trên vịnh.',
     '08:00 Đón khách tại sảnh resort\n09:30 Lên du thuyền, tham quan hang Sửng Sốt\n12:00 Ăn trưa hải sản trên tàu\n14:00 Chèo kayak hang Luồn\n16:30 Về bến, đưa khách về resort',
     9.00, 1200000.00, 1, 'Bến tàu du lịch Bãi Cháy, Hạ Long', 20.9519000, 107.0463000,
     'Bắt buộc mặc áo phao khi lên kayak và khi tàu di chuyển. Không tự ý bơi ngoài khu vực cho phép. Tour có thể hủy khi có cảnh báo bão/gió cấp 6 trở lên. Trẻ em dưới 12 tuổi phải có người lớn đi kèm.',
     'Bảo hiểm du lịch trọn gói Bảo Việt, mức bồi thường tối đa 100.000.000 VNĐ/người/vụ, đã bao gồm trong giá tour.',
     'VI: Hủy trước 48 giờ hoàn 100%; từ 24–48 giờ hoàn 50%; dưới 24 giờ không hoàn tiền. Tour bị hủy do thời tiết được hoàn 100%.\nEN: Cancel 48h+ before departure: 100% refund; 24–48h: 50%; under 24h: no refund. Weather cancellations are fully refunded.',
     1),
    (@t2, 'TOUR-SAPA', 'Trekking bản làng Sapa',
     'Hành trình đi bộ xuyên ruộng bậc thang Mường Hoa, thăm bản Lao Chải – Tả Van của người H''Mông và Dao đỏ.',
     '07:30 Xuất phát từ trung tâm Sapa\n09:00 Trekking thung lũng Mường Hoa\n12:00 Ăn trưa tại nhà dân bản Lao Chải\n14:00 Thăm bản Tả Van\n16:00 Xe đón về khách sạn',
     8.50, 650000.00, 2, 'Nhà thờ đá Sapa', 22.3364000, 103.8438000,
     'Đường trekking dốc và trơn khi mưa: mang giày bám tốt, không đi tách đoàn. Không phù hợp với người có bệnh tim mạch, phụ nữ mang thai. Mang đủ nước uống.',
     'Bảo hiểm tai nạn PVI, mức bồi thường tối đa 50.000.000 VNĐ/người, đã bao gồm trong giá tour.',
     'VI: Hủy trước 24 giờ hoàn 100%; dưới 24 giờ hoàn 30%. Không hoàn tiền khi khách không có mặt.\nEN: Cancel 24h+ before departure: 100% refund; under 24h: 30% refund. No refund for no-shows.',
     1),
    (@t3, 'TOUR-MEKONG', 'Khám phá Chợ nổi Cái Răng',
     'Đi thuyền tham quan chợ nổi Cái Răng lúc bình minh, vườn trái cây và lò hủ tiếu truyền thống.',
     '05:30 Đón khách tại bến Ninh Kiều\n06:00 Tham quan chợ nổi Cái Răng\n08:00 Thăm lò hủ tiếu\n09:30 Vườn trái cây miệt vườn\n11:00 Về bến',
     5.50, 450000.00, 1, 'Bến Ninh Kiều, Cần Thơ', 10.0341000, 105.7880000,
     'Luôn mặc áo phao trên thuyền. Không đứng hoặc di chuyển khi thuyền đang chạy. Giữ trẻ em trong tầm mắt.',
     'Bảo hiểm du lịch Bảo Minh, mức bồi thường tối đa 50.000.000 VNĐ/người, đã bao gồm trong giá tour.',
     'VI: Hủy trước 24 giờ hoàn 100%; dưới 24 giờ không hoàn tiền.\nEN: Cancel 24h+ before departure: 100% refund; under 24h: no refund.',
     1);

INSERT INTO anh_tour (tour_id, image_url, caption, sort_order) VALUES
    (@t1, 'https://images.unsplash.com/photo-1528127269322-539801943592?auto=format&fit=crop&w=1200&q=70', 'Vịnh Hạ Long', 0),
    (@t2, 'https://images.unsplash.com/photo-1528181304800-259b08848526?auto=format&fit=crop&w=1200&q=70', 'Ruộng bậc thang Sapa', 0),
    (@t3, 'https://images.unsplash.com/photo-1509233725247-49e657c54213?auto=format&fit=crop&w=1200&q=70', 'Chợ nổi miền Tây', 0);

-- Lịch khởi hành: 1, 3, 7 ngày tới. Guide để NULL — Admin phân công sau (UC04/UC17).
INSERT INTO lich_khoi_hanh_tour (tour_id, departure_date, departure_time, capacity, booked_seats, status) VALUES
    (@t1, CURDATE() + INTERVAL 1 DAY, '08:00:00', 20, 0, 'SCHEDULED'),
    (@t1, CURDATE() + INTERVAL 3 DAY, '08:00:00', 20, 18, 'SCHEDULED'),
    (@t1, CURDATE() + INTERVAL 7 DAY, '08:00:00', 20, 0, 'SCHEDULED'),
    (@t2, CURDATE() + INTERVAL 2 DAY, '07:30:00', 12, 0, 'SCHEDULED'),
    (@t2, CURDATE() + INTERVAL 5 DAY, '07:30:00', 12, 0, 'SCHEDULED'),
    (@t3, CURDATE() + INTERVAL 1 DAY, '05:30:00', 15, 0, 'SCHEDULED'),
    (@t3, CURDATE() + INTERVAL 4 DAY, '05:30:00', 15, 0, 'SCHEDULED');
