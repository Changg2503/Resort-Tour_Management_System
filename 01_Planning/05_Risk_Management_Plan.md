# KẾ HOẠCH QUẢN TRỊ RỦI RO (RISK MANAGEMENT PLAN)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

Tài liệu này nhận diện các rủi ro tiềm ẩn trong quá trình phát triển dự án và đề xuất chiến lược phòng ngừa (Mitigation) cùng kế hoạch dự phòng (Contingency Plan).

---

## 1. BẢNG MA TRẬN ĐÁNH GIÁ RỦI RO

| ID | Nhận Diện Rủi Ro | Mức Độ (Severity) | Khả Năng (Likelihood) | Chiến Lược Phòng Ngừa (Mitigation) | Kế Hoạch Dự Phòng Khi Xảy Ra (Contingency) |
| :---: | :--- | :---: | :---: | :--- | :--- |
| **R01** | **Webhook SePay bị trễ hoặc rớt gói tin do mạng ngân hàng** | Cao | Trung bình | - Thiết kế Webhook Idempotency (kiểm tra mã giao dịch trùng lặp).<br/>- Ghi log toàn bộ payload nhận từ SePay. | Bổ sung cơ chế Polling định kỳ từ phía Frontend (sau mỗi 3 giây kiểm tra lại trạng thái đơn) + Nút "Tôi đã chuyển khoản" để re-check thủ công. |
| **R02** | **Quá hạn mức (Quota Limit) của OpenWeatherMap API** | Trung bình | Cao | - Triển khai cơ chế Adaptive Caching tại Backend Spring Boot.<br/>- Đổi tần suất gọi theo khung giờ (20m, 30m, 60m, 120m). | Nếu API bên thứ ba lỗi (HTTP 429/500), Backend tự động trả về dữ liệu thời tiết của lần cache thành công gần nhất, không làm vỡ UI trang chủ. |
| **R03** | **Lộ lọt thông tin CCCD/Hộ chiếu của khách vi phạm pháp lý** | Cực Cao | Thấp | - Tuyệt đối không lưu CCCD dạng văn bản thô (Plain Text).<br/>- Mã hóa AES-256 đối xứng với khóa bí mật lưu trong biến môi trường `.env`. | Thiết lập log truy vết audit: Ai, vào lúc nào đã giải mã xem CCCD. Phân quyền chỉ `RECEPTIONIST` và `ADMIN` được phép xem khi Check-in. |
| **R04** | **Xung đột đặt trùng phòng (Double Booking) khi nhiều khách cùng đặt** | Cao | Trung bình | - Sử dụng cơ chế Khóa giữ phòng tạm thời (Temporary Lock) trong vòng 10 phút ngay khi bấm đặt cọc.<br/>- Sử dụng Database Transaction Isolation Level chuẩn. | Nếu thanh toán cọc thành công nhưng phòng vừa bị người khác lấy trước, hệ thống tự động đánh dấu cọc dư và thông báo lễ tân nâng cấp hạng phòng tương đương. |
| **R05** | **Thành viên trong nhóm bị trễ tiến độ làm trễ Sprint** | Cao | Trung bình | - Họp Daily Standup ngắn hàng ngày.<br/>- Bẻ nhỏ các task trong WBS xuống dưới 8 giờ làm việc. | Leader phân bổ lại các task có độ ưu tiên thấp (P2/P3) sang Sprint sau, tập trung nguồn lực làm các tính năng cốt lõi (P0/P1) để kịp demo Milestone. |
| **R06** | **Chênh lệch số dư Master Folio lúc Checkout do đơn F&B ghi nợ chậm** | Cao | Thấp | - Trạng thái đơn món F&B phải được cập nhật dứt điểm trên KDS bếp trước khi đóng sổ phòng.<br/>- Ràng buộc khóa kiểm tra số dư = 0. | Màn hình Checkout cảnh báo lễ tân nếu phòng vẫn còn đơn món đang ở trạng thái `ĐANG NẤU` hoặc `CHỜ PHỤC VỤ`. |
