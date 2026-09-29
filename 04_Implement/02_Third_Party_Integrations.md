# ĐẶC TẢ TÍCH HỢP DỊCH VỤ BÊN THỨ BA (THIRD-PARTY INTEGRATIONS)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

---

## 1. CỔNG THANH TOÁN TỰ ĐỘNG VIETQR SEPAY

### 1.1. Luồng hoạt động (Workflow):
1. Khi khách hàng bấm "Thanh toán đặt cọc 50%", Frontend gọi Backend để sinh mã thanh toán duy nhất (`paymentReference`).
2. Frontend hiển thị mã VietQR động với thông tin:
   - Ngân hàng thụ hưởng & Số tài khoản của Resort.
   - Số tiền cọc chính xác (50% tổng đơn).
   - Nội dung chuyển khoản chứa mã đơn (Ví dụ: `BK10492`).
3. Khách quét mã chuyển tiền qua App Ngân hàng bất kỳ (NAPAS 24/7).
4. Hệ thống SePay nhận biến động số dư và bắn Webhook IPN (`POST /api/webhooks/sepay`) về Backend Resort.
5. Backend xác thực chữ ký (Signature/API Key), kiểm tra số tiền khớp với đơn, tự động cập nhật trạng thái đơn đặt phòng sang `CONFIRMED` và mở khóa phòng.

### 1.2. Đặc tả Webhook Payload (JSON Sample):
```json
{
  "id": 982145,
  "gateway": "VietinBank",
  "transactionDate": "2026-09-25 10:30:15",
  "accountNumber": "10887654321",
  "code": null,
  "content": "BK10492 THANH TOAN COC PHONG",
  "transferType": "in",
  "transferAmount": 2500000,
  "accumulated": 45000000,
  "subAccount": null,
  "referenceCode": "FT26268892182"
}
```

---

## 2. DỰ BÁO THỜI TIẾT ĐÀ NẴNG (OPENWEATHERMAP ADAPTIVE CACHE)

### 2.1. Yêu cầu & Tối ưu hóa:
Để tiết kiệm chi phí request API bên thứ ba và tối ưu hóa trải nghiệm người dùng, Backend xây dựng cơ chế **Adaptive Cache TTL (Time-To-Live)** tự động điều chỉnh tần suất gọi API tùy theo khung giờ sinh hoạt trong ngày:

| Khung Giờ Trong Ngày | Tần Suất Gọi API | Lý Do Nghiệp Vụ |
| :---: | :---: | :--- |
| **06:00 — 14:00** | **20 phút / lần** | Giờ cao điểm: Khách thức dậy, kiểm tra thời tiết để chuẩn bị đi tour biển đảo, tắm biển và ăn sáng. |
| **14:00 — 18:00** | **30 phút / lần** | Giờ chiều: Hoạt động thể thao bãi biển, check-in nhận phòng, thưởng thức trà chiều. |
| **18:00 — 00:00** | **60 phút / lần** | Buổi tối: Thời tiết ít biến động mạnh, khách chủ yếu ăn tối tại nhà hàng và nghỉ ngơi trong phòng. |
| **00:00 — 06:00** | **120 phút / lần** | Đêm khuya: Hầu như không có khách tra cứu, giãn cách tần suất để tiết kiệm tối đa quota API. |

### 2.2. Dữ liệu thời tiết trả về cho Client:
- Nhiệt độ hiện tại (°C), độ ẩm (%), tốc độ gió (m/s), mây che phủ.
- Khuyến nghị an toàn du lịch sinh thái: Đạt chuẩn tắm biển / Khuyến cáo sóng lớn / Cảnh báo tour cano biển đảo.
