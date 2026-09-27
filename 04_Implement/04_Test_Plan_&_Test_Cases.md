# KẾ HOẠCH & KỊCH BẢN KIỂM THỬ HỆ THỐNG (TEST PLAN & TEST CASES)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

---

## 1. CHIẾN LƯỢC KIỂM THỬ CHẤT LƯỢNG (TESTING STRATEGY)

Hệ thống được kiểm thử theo 3 cấp độ:
1. **Kiểm thử đơn vị (Unit Testing):** Sử dụng JUnit 5 + Mockito cho Backend Service Logic (Tính toán tiền phòng, chiết khấu, phân bổ thuế VAT, cơ chế Adaptive Cache TTL).
2. **Kiểm thử tích hợp (Integration Testing):** Kiểm tra API RESTful với Spring Boot Test (`MockMvc`), kiểm tra giao dịch database và Webhook SePay IPN.
3. **Kiểm thử đầu - cuối (End-to-End Blackbox Testing):** Kiểm thử trải nghiệm thực tế từ giao diện người dùng cho toàn bộ 6 Business Flows cốt lõi.

---

## 2. KỊCH BẢN KIỂM THỬ ĐIỂN HÌNH (SAMPLE TEST CASES)

| Mã TC | Phân Hệ / Luồng | Tên Kịch Bản | Dữ Liệu Đầu Vào | Kết Quả Mong Đợi (Pass Criteria) |
| :---: | :--- | :--- | :--- | :--- |
| **TC-01** | **Đặt Phòng (BF-01)** | Khóa phòng tạm thời (Lock 10 phút) | Khách A bấm vào nút đặt phòng hạng Deluxe Ocean. | Hạng phòng bị khóa tạm trong 10 phút; nếu Khách B vào tìm cùng ngày sẽ thấy số phòng trống giảm 1. |
| **TC-02** | **Thanh Toán (BF-01)** | Thanh toán cọc SePay thành công | App ngân hàng chuyển đúng 2.500.000đ với nội dung `BK10492`. | Webhook nhận payload, trạng thái đổi sang `CONFIRMED`, hệ thống gửi email xác nhận. |
| **TC-03** | **Check-in (BF-02)** | Gán phòng sạch và mở Folio | Lễ tân chọn phòng 204 (trạng thái `VACANT/CLEAN`). | Đổi trạng thái sang `OCCUPIED`, mở sổ Master Folio với số dư nợ ban đầu = Tiền phòng. |
| **TC-04** | **Bảo Mật (BF-02)** | Mã hóa CCCD khách lưu trú | Khách cung cấp CCCD: `048198001234`. | Database lưu chuỗi mã hóa AES-256 (`q8Z...==`); Lễ tân xem trên giao diện thấy giải mã đúng. |
| **TC-05** | **Room Service (BF-03)** | Gọi món khi chưa Check-in | Tài khoản khách chưa có phòng nào trạng thái `CHECKED_IN`. | Hệ thống từ chối cho đặt món Room Service, hiển thị thông báo yêu cầu check-in trước. |
| **TC-06** | **Room Service (BF-03)** | Ghi nợ món ăn vào Master Folio | Khách phòng 302 đặt 2 phần bò bít tết (Tổng: 800.000đ). | Bếp KDS nhận đơn; khi bếp bấm hoàn tất, 800.000đ tự động cộng dồn vào Master Folio phòng 302. |
| **TC-07** | **Checkout (BF-05)** | Cấn trừ cọc và dứt điểm số dư | Tổng chi phí: 6.000.000đ; Đã cọc: 2.500.000đ. | Số dư cần thanh toán hiển thị: 3.500.000đ. Thanh toán xong số dư = 0, xuất hóa đơn VAT. |
| **TC-08** | **Quyền Riêng Tư (BF-06)**| Yêu cầu xóa dữ liệu cá nhân NĐ 356 | Khách gửi form yêu cầu xóa dữ liệu sau khi đã Checkout. | Admin nhận được yêu cầu trong danh sách; bấm duyệt sẽ ẩn danh hóa Họ tên, SĐT, CCCD của khách. |
