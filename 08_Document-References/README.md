# TÀI LIỆU THAM KHẢO & CƠ SỞ KHOA HỌC / PHÁP LÝ (DOCUMENTS & REFERENCES)

## HỆ THỐNG QUẢN LÝ NGHỈ DƯỠNG & TOUR DU LỊCH SINH THÁI — PHUCNGUYEN RESORT & TOUR HUB

- **Môn học:** ISP392 / IS2005 — Khóa Fall 2026  
- **Nhóm thực hiện:** IS2005-EIS_G2  
- **Thư mục:** `08_Documents-References/`  
- **Mục đích:** Lưu trữ toàn bộ các tài liệu học thuật, tiêu chuẩn ngành lưu trú quốc tế, văn bản pháp lý hiện hành tại Việt Nam, đặc tả API bên thứ ba và tài liệu thuyết trình phục vụ nghiên cứu và bảo vệ đồ án.

---

## 📌 1. TỔNG QUAN 4 TRỤ CỘT TÀI LIỆU THAM KHẢO

Hệ thống **PhucNguyen Resort & Tour Hub** được xây dựng dựa trên sự giao thoa giữa **Tiêu chuẩn vận hành khách sạn 5 sao quốc tế**, **Tính tuân thủ pháp lý nghiêm ngặt tại Việt Nam** và **Công nghệ phần mềm hiện đại**:

```
08_Documents-References/
├── 1. TIÊU CHUẨN LƯU TRÚ QUỐC TẾ (HOSPITALITY STANDARDS)
│   ├── Chu kỳ khách hàng chuẩn AHLEI (American Hotel & Lodging Educational Institute)
│   ├── Hệ thống tài khoản đồng bộ ngành lưu trú USALI (11th Edition)
│   └── Các chỉ số đo lường hiệu suất kinh doanh khách sạn (ADR, RevPAR, Occupancy Rate)
│
├── 2. CƠ SỞ PHÁP LÝ & QUY CHUẨN VIỆT NAM (LEGAL & COMPLIANCE)
│   ├── Nghị định 356/2025/NĐ-CP & Luật Căn cước (Bảo vệ dữ liệu & Xóa dữ liệu trong 72h)
│   ├── Luật Cư trú 2020 & Thông tư Bộ Công An (Quy trình khai báo tạm trú cho khách)
│   └── Luật Du lịch 2017 (Quy định an toàn du lịch sinh thái & Tour Manifest)
│
├── 3. TÀI LIỆU KIẾN TRÚC KỸ THUẬT & API (TECHNICAL & API SPECS)
│   ├── Cổng thanh toán VietQR SePay API & Webhook Specifications
│   ├── OpenWeatherMap API & Cơ chế Adaptive Caching theo khung giờ
│   └── Kiến trúc Spring Boot 4 (Java 21 Virtual Threads) & React 19 / Tailwind v4
│
└── 4. HỒ SƠ BẢO VỆ ĐỒ ÁN & THUYẾT TRÌNH (PRESENTATIONS & RUBRIC)
    ├── Slide thuyết trình các kỳ Milestone M1, M2, M3, M4 (Final Defense)
    └── Bảng tiêu chí đánh giá môn học ISP392 / IS2005
```

---

## 📚 2. CHI TIẾT TỪNG NHÓM TÀI LIỆU THAM KHẢO

### 2.1. Tiêu Chuẩn Vận Hành Khách Sạn Quốc Tế (Hospitality Standards)

1. **Chu kỳ khách hàng AHLEI (Guest Cycle):**
   - Nghiên cứu từ *American Hotel & Lodging Educational Institute*.
   - Áp dụng vào 4 giai đoạn cốt lõi:
     - **Pre-arrival:** Tìm kiếm phòng, so sánh giá, đặt cọc 50% qua SePay.
     - **Arrival:** Tiếp đón tại sảnh, đối chiếu CCCD, mở sổ phòng Master Folio.
     - **Occupancy:** Lưu trú, gọi món Room Service F&B, đặt tour biển đảo, ghi nợ vào phòng.
     - **Departure:** Rà soát Folio, cấn trừ cọc, thanh toán số dư dứt điểm, xuất hóa đơn VAT.
2. **Chuẩn kế toán khách sạn USALI (Uniform System of Accounts for the Lodging Industry):**
   - Áp dụng chuẩn USALI phiên bản 11 để phân loại dòng doanh thu trên Dashboard:
     - **Rooms Department:** Doanh thu từ tiền thuê phòng vật lý.
     - **Food & Beverage (F&B) Department:** Doanh thu nhà hàng, quầy bar và dịch vụ phòng.
     - **Other Operated Departments (Tours):** Doanh thu từ các tour trải nghiệm sinh thái biển đảo.
3. **Các chỉ số KPI vận hành khách sạn:**
   - **Tỷ lệ lấp đầy phòng (Occupancy Rate %):** $\frac{\text{Số phòng đang ở}}{\text{Tổng số phòng kinh doanh}} \times 100\%$
   - **Giá phòng trung bình (ADR - Average Daily Rate):** $\frac{\text{Tổng doanh thu phòng}}{\text{Số phòng có khách ở}}$
   - **Doanh thu trên mỗi phòng sẵn có (RevPAR):** $\text{ADR} \times \text{Occupancy Rate}$

---

### 2.2. Cơ Sở Pháp Lý & Quy Định Việt Nam (Legal Framework)

1. **Nghị định 356/2025/NĐ-CP & Quyền bảo vệ dữ liệu cá nhân:**
   - Bắt buộc mã hóa thông tin nhạy cảm (Số CCCD, Hộ chiếu) bằng chuẩn mã hóa đối xứng AES-256 trước khi ghi vào database.
   - Thiết lập chức năng cho phép du khách gửi yêu cầu xóa dữ liệu cá nhân sau khi trả phòng; hệ thống cam kết xử lý ẩn danh hóa (Anonymization) trong vòng tối đa **72 giờ**.
2. **Luật Cư trú 2020 & Khai báo tạm trú:**
   - Cơ sở lưu trú du lịch có trách nhiệm thông báo lưu trú với Công an xã/phường trước 23 giờ trong ngày.
   - Hệ thống hỗ trợ lễ tân kết xuất danh sách khách lưu trú trong ngày định dạng chuẩn để phục vụ khai báo trực tuyến qua Cổng dịch vụ công Bộ Công An.
3. **Luật Du lịch 2017:**
   - Quy định về an toàn cho du khách tham gia du lịch mạo hiểm/biển đảo.
   - Bắt buộc lập danh sách hành khách đoàn (Tour Manifest) và điểm danh chặt chẽ qua mã QR vé điện tử.

---

### 2.3. Tài Liệu Kỹ Thuật & Cổng Tích Hợp Bên Thứ Ba (Technical References)

| Dịch Vụ / Công Nghệ | Nguồn Tài Liệu Chính Thức | Ứng Dụng Trong Dự Án PhucNguyen |
| :--- | :--- | :--- |
| **SePay Payment API** | [SePay Developer Docs](https://sepay.vn/docs/) | Xử lý sinh mã VietQR động, tiếp nhận Webhook IPN biến động số dư và gạch nợ tiền cọc 50%. |
| **OpenWeatherMap API** | [OpenWeather Current & Forecast API](https://openweathermap.org/api) | Tích hợp widget dự báo thời tiết Đà Nẵng, áp dụng cơ chế Adaptive Cache TTL (20m, 30m, 60m, 120m). |
| **Spring Boot 4 / Java 21** | [Spring Framework Documentation](https://spring.io/projects/spring-boot) | Xây dựng RESTful API bảo mật Stateless JWT, hỗ trợ Virtual Threads xử lý đồng thời cao. |
| **Tailwind CSS v4** | [Tailwind CSS v4 Documentation](https://tailwindcss.com/docs) | Hệ thống biến CSS Tokens, thiết kế phong cách kiến trúc resort với viền sắc nét (`--radius: 0`). |

---

### 2.4. Hồ Sơ Slide & Thuyết Trình Đồ Án (Presentation Deliverables)

Thư mục này cũng là nơi lưu trữ các file trình chiếu (.pptx / .pdf) cho các đợt chấm tiến độ:
- `Milestone_1_Project_Proposal.pptx`: Đề xuất ý tưởng, phân tích bối cảnh và mô hình yêu cầu ban đầu.
- `Milestone_2_Midterm_Demo.pptx`: Báo cáo tiến độ giữa kỳ, demo luồng Đặt phòng & SePay.
- `Milestone_3_Integrated_System.pptx`: Demo liên kết Master Folio, KDS Bếp và Tour Manifest.
- `Final_Defense_IS2005_EIS_G2.pptx`: Slide thuyết trình bảo vệ đồ án tốt nghiệp / đồ án kết thúc môn.
