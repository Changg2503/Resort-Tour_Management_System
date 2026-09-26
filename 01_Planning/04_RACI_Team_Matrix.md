# MA TRẬN TRÁCH NHIỆM NHÓM (RACI MATRIX)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB — NHÓM IS2005-EIS_G2

Ma trận RACI định nghĩa rõ vai trò của từng thành viên trong nhóm đối với các gói công việc cốt lõi của dự án:
- **R (Responsible):** Người trực tiếp làm và thực thi công việc.
- **A (Accountable):** Người chịu trách nhiệm cuối cùng về chất lượng và duyệt kết quả (thường là Leader hoặc Module Lead).
- **C (Consulted):** Người được tham vấn chuyên môn, đóng góp ý kiến kỹ thuật.
- **I (Informed):** Người được thông báo kết quả sau khi công việc hoàn tất.

---

## 1. MA TRẬN PHÂN CÔNG THEO PHÂN HỆ NGHIỆP VỤ

| Phân Hệ & Gói Công Việc | Team Leader | Backend Lead | Frontend Lead | Database & QA Lead | Business Analyst |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Quản trị Kế hoạch & Sprint Tracking** | **A / R** | C | C | C | R |
| **Thiết kế CSDL & Mô hình 33 bảng** | A | R | I | **R** | C |
| **Kiến trúc Bảo mật JWT & Phân quyền RBAC** | A | **R** | R | C | I |
| **Cổng Khách hàng (Home, Rooms, Booking)** | A | C | **R** | C | R |
| **Tích hợp Cổng thanh toán SePay Webhook** | A | **R** | R | C | I |
| **Trục Kế toán Master Folio & Checkout** | **A** | **R** | R | R | C |
| **Phân hệ F&B Nhà hàng & Bảng KDS Bếp** | A | R | **R** | C | C |
| **Phân hệ Tour biển đảo & Quét QR HDV** | A | R | **R** | C | C |
| **Widget Thời tiết Đà Nẵng (OpenWeather)** | A | R | **R** | I | I |
| **Báo cáo USALI, ADR, RevPAR & Night Audit** | **A** | **R** | R | C | C |
| **Tuân thủ Nghị định 356 (Mã hóa CCCD)** | **A** | **R** | C | R | C |
| **Kiểm thử hệ thống (Test Cases & QA)** | A | C | C | **R** | R |
| **Tài liệu Hướng dẫn sử dụng & Báo cáo** | **A** | C | C | C | **R** |

---

## 2. QUY ƯỚC LÀM VIỆC & PHÊ DUYỆT (TEAM WORKING RULES)

1. **Quy tắc Code Review trên GitHub:**
   - Không được phép push trực tiếp vào nhánh `main`.
   - Mọi tính năng phải tạo nhánh riêng: `feature/<ten-tinh-nang>`.
   - Mỗi Pull Request (PR) phải có ít nhất **1 thành viên review và approve** trước khi merge.
2. **Quy tắc xử lý Blocker:**
   - Nếu một thành viên bị kẹt (stuck) ở một bug quá 2 giờ làm việc, phải thông báo ngay lên kênh chat chung của nhóm để Leader hoặc các bạn khác hỗ trợ giải quyết.
3. **Quy tắc cập nhật Task:**
   - Kết thúc mỗi ngày, thành viên có trách nhiệm cập nhật trạng thái các task mình phụ trách trên **Bảng tiến độ Google Sheets**.
