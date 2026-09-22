# ĐẶC TẢ MÔ HÌNH DỮ LIỆU TOÀN DIỆN (DATA MODEL SPECIFICATION)

## Dự án: PhucNguyen Resort & Tour Hub (SWP391-HOS-02)

| Thuộc tính                         | Chi tiết                                                                                                  |
| :--------------------------------- | :-------------------------------------------------------------------------------------------------------- |
| **Dự án**                          | SWP391-HOS-02 — PhucNguyen Resort & Tour Hub Enterprise Information System                                |
| **Thư mục tài liệu**               | `02_Requirements/Data_Model/`                                                                             |
| **Mô hình Quan niệm (Conceptual)** | UML 2.5.1 Entity-Relationship Notation qua **PlantUML** (`Conceptual_ERD.puml`)                           |
| **Nguồn CSDL vật lý (Physical)**   | `05_Development/database/hotel_management.sql` (MySQL 8.0.16+ InnoDB — 33 bảng dữ liệu chuẩn hóa 3NF)     |
| **Nguồn Quy tắc nghiệp vụ (BRs)**  | `02_Requirements/Context/Business_Rules.md` (65 Rules: 19 Legal, 48 Biz, 8 Data, 8 Tech)                  |
| **Ngày cập nhật**                  | 22/09/2026                                                                                                |
| **Trạng thái**                     | Đã đồng bộ hoàn toàn giữa Bản vẽ UML PlantUML, Data Dictionary, Entity Descriptions & Data Business Rules |

---

## 1. CẤU TRÚC THƯ MỤC DATA_MODEL

Thư mục `Data_Model` được phân tầng rõ ràng theo 2 cấp độ thiết kế cơ sở dữ liệu chuyên nghiệp: **Mô hình Quan niệm (Conceptual Level)** và **Mô hình Chi tiết / Vật lý (Logical & Physical Level)**:

```
02_Requirements/Data_Model/
│
├── Conceptual_ERD.puml               <-- [PHẦN 1A] Bản vẽ ERD mức quan niệm bằng PlantUML (UML 2.5.1 notation)
├── Conceptual_ERD_DataDictionary.md   <-- [PHẦN 1B] Từ điển dữ liệu nghiệp vụ tương ứng cho Conceptual ERD
│
├── Entity_Descriptions.md            <-- [PHẦN 2] Đặc tả chi tiết 33 thực thể CSDL vật lý (Bảng chuẩn 5 tiêu chí)
│
├── Data_Business_Rules.md            <-- [PHẦN 3] Bảng ánh xạ 65 quy tắc nghiệp vụ dữ liệu (Rule | Description | Enforced on)
│
└── README.md                         <-- [TỔNG QUAN] Bản đồ điều hướng & hướng dẫn sử dụng mô hình dữ liệu
```

---

## 2. LIÊN KẾT NHANH TỚI CÁC TÀI LIỆU CHI TIẾT

### 📌 [PHẦN 1A: BẢN VẼ CONCEPTUAL ERD BẰNG PLANTUML (Conceptual_ERD.puml)](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Conceptual_ERD.puml)

- **Chuẩn biểu diễn:** Vẽ theo chuẩn **UML 2.5.1 / ER-notation** trên nền tảng **PlantUML**.
- **Mức độ mô hình:** **Conceptual (Mức Quan niệm)** — Tập trung vào thực thể nghiệp vụ cốt lõi và các thuộc tính kinh doanh (Business Attributes), không bao gồm kiểu dữ liệu công nghệ (`INT`, `VARCHAR`, `DECIMAL`...) để độc lập hoàn toàn với hệ quản trị CSDL vật lý.
- **Phạm vi phân hệ:** Bao quát 19 thực thể nghiệp vụ chủ chốt trải dài qua 5 Modules:
  - **Module 1 (Auth, Profiles & Master Data):** `USER`, `GUEST_PROFILE`, `DELETION_REQUEST`, `ROOM_CATEGORY`, `PHYSICAL_ROOM`, `MENU_ITEM`, `TOUR_CATALOG`, `AUDIT_LOG`.
  - **Module 2 (Room Reservation & Front Desk):** `ROOM_BOOKING`, `PAYMENT_TRANSACTION`.
  - **Module 3 (Restaurant POS & Room Service):** `KOT`, `KOT_LINE_ITEM`, `TABLE_RESERVATION`, `RESTAURANT_TABLE`.
  - **Module 4 (Tour Booking & Feedback):** `TOUR_BOOKING`, `TOUR_MANIFEST`, `REVIEW`.
  - **Module 5 (Consolidated Billing & Dashboard):** `GUEST_FOLIO`, `CONSOLIDATED_INVOICE`.
- **Cách xem & render:**
  - Cài đặt extension **PlantUML** trên VS Code / IDE và bấm tổ hợp phím `Alt + D` để preview trực tiếp.
  - Hoặc dùng PlantUML CLI: `plantuml Conceptual_ERD.puml` để xuất ra file ảnh `.png` / `.svg`.

---

### 📌 [PHẦN 1B: TỪ ĐIỂN DỮ LIỆU NGHIỆP VỤ (Conceptual_ERD_DataDictionary.md)](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Conceptual_ERD_DataDictionary.md)

- **Mục đích:** Là cầu nối ngữ nghĩa trực tiếp của bản vẽ `Conceptual_ERD.puml`, phục vụ Business Analyst, Product Owner, Dev và QA thống nhất thuật ngữ "WHAT" (Hệ thống quản lý những đối tượng gì).
- **Nội dung đặc tả:**
  - Danh mục 19 Entity theo từng Module.
  - Bảng Data Dictionary chi tiết cho từng thực thể: giải thích ý nghĩa nghiệp vụ (Business Description) và các ràng buộc/giá trị hợp lệ (Value Constraints / Allowed Statuses).

---

### 📌 [PHẦN 2: ĐẶC TẢ CHI TIẾT 33 THỰC THỂ CSDL VẬT LÝ (Entity_Descriptions.md)](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Entity_Descriptions.md)

- **Mục đích:** Cung cấp đặc tả chuyên sâu toàn bộ **33 bảng thực thể** được hiện thực hóa trong CSDL vật lý `hotel_management.sql` (bao gồm các bảng liên kết n-n, bảng log kiểm toán, bảng lịch sử giá...).
- **Cấu trúc bảng chuẩn 5 tiêu chí doanh nghiệp:**
  - `Purpose`: Lý do tồn tại và mục đích nghiệp vụ của thực thể.
  - `Key business attributes`: Các thuộc tính kinh doanh then chốt.
  - `Business identity`: Khóa đại diện kỹ thuật (Surrogate Key - UUID v4) và khóa tự nhiên/nghiệp vụ (Natural/Business Key).
  - `Status / lifecycle`: Sơ đồ chuyển dịch trạng thái và vòng đời dữ liệu.
  - `Relationships & Constraints`: Ràng buộc toàn vẹn khóa ngoại, hành vi `ON DELETE CASCADE` vs `ON DELETE RESTRICT` bảo toàn sổ sách tài chính 5 năm.

---

### 📌 [PHẦN 3: BẢNG QUY TẮC NGHIỆP VỤ DỮ LIỆU (Data_Business_Rules.md)](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Data_Business_Rules.md)

- **Mục đích:** Bảng ma trận đối chiếu toàn bộ **65 Quy tắc nghiệp vụ (Business Rules)** từ tài liệu gốc sang các cơ chế cưỡng chế trực tiếp trên Database Schema theo định dạng chuẩn:

  $$\text{| Rule | Description | Enforced on |}$$

- **Các nhóm quy tắc trọng yếu:**
  - **Quy tắc Pháp lý (BR-LEGAL 01–19):** Mã hóa AES-256-GCM giấy tờ nhân thân (`BR-LEGAL-01`), Explicit Consent (`BR-LEGAL-02`), Quyền xóa dữ liệu trong 72h & Ẩn danh hóa lưu trữ kế toán 5 năm (`BR-LEGAL-03`, `BR-LEGAL-04`), 6 trường khai báo tạm trú bắt buộc (`BR-LEGAL-11`)...
  - **Quy tắc Nghiệp vụ (BR-BIZ 01–48):** Giữ phòng tối đa 15 phút (`BR-BIZ-12`), Đặt cọc 50% (`BR-BIZ-13`), Chốt chặn trả phòng Zero-Balance $\text{Folio Balance} = 0$ (`BR-BIZ-19`), Hạn mức nợ phòng 5,000,000 VNĐ (`BR-BIZ-27`), Khóa sổ chốt chỗ Manifest trước 2 giờ (`BR-BIZ-34`), Tính bất biến của hóa đơn đã xuất (`BR-BIZ-42`), Chuẩn tài chính khách sạn USALI (`BR-BIZ-44`), Khóa sổ đêm Night Audit (`BR-BIZ-47`)...
  - **Ràng buộc Toàn vẹn & Kỹ thuật (BR-DATA & BR-TECH):** Kiểu số học chính xác tiền tệ `DECIMAL(15,2)` (`BR-DATA-02`), Khóa chính UUID v4 (`BR-DATA-05`), Khóa đồng thời Optimistic Locking `@Version` (`BR-TECH-01`), Chống charge tiền trùng lặp `Idempotency-Key` (`BR-TECH-02`), Xác thực Webhook HMAC-SHA256 (`BR-TECH-03`)...

---

## 3. MA TRẬN ĐỐI CHIẾU 2 CẤP ĐỘ MÔ HÌNH DỮ LIỆU

| Tiêu chí so sánh           | Cấp độ 1: Conceptual ERD (UML)                                                                                                                                                                                                                                                        | Cấp độ 2: Physical Data Model                                                                                                                                                                                                                                           |
| :------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **File đại diện**          | [Conceptual_ERD.puml](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Conceptual_ERD.puml) & [Conceptual_ERD_DataDictionary.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Conceptual_ERD_DataDictionary.md) | [Entity_Descriptions.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Entity_Descriptions.md) & [Data_Business_Rules.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Data_Business_Rules.md) |
| **Đối tượng tiếp cận**     | Business Analyst, Product Owner, Khách hàng, Stakeholders                                                                                                                                                                                                                             | Backend Developer, Database Administrator (DBA), QA/Tester                                                                                                                                                                                                              |
| **Trọng tâm câu hỏi**      | **WHAT** — Hệ thống quản lý những thông tin và thực thể kinh doanh nào?                                                                                                                                                                                                               | **HOW** — Dữ liệu được lưu trữ, đánh chỉ mục, mã hóa và cưỡng chế như thế nào trong RDBMS?                                                                                                                                                                              |
| **Mức độ phụ thuộc RDBMS** | Độc lập 100% với công nghệ CSDL (Không chứa datatype, index, engine)                                                                                                                                                                                                                  | Phụ thuộc chặt chẽ vào MySQL 8.0.16+ InnoDB (Data types, Foreign Keys, Triggers, Constraints)                                                                                                                                                                           |
| **Số lượng thực thể**      | 19 thực thể nghiệp vụ cốt lõi                                                                                                                                                                                                                                                         | 33 bảng CSDL vật lý (gồm cả bảng mapping n-n, bảng log, bảng cấu hình chi tiết)                                                                                                                                                                                         |

---

## 4. HƯỚNG DẪN DÀNH CHO CÁC THÀNH VIÊN TRONG DỰ ÁN

1. **Dành cho Business Analyst (BA):**
   - Sử dụng [Conceptual_ERD.puml](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Conceptual_ERD.puml) để đối chiếu luồng nghiệp vụ với các Actor và Use Case.
   - Tra cứu [Conceptual_ERD_DataDictionary.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Conceptual_ERD_DataDictionary.md) để giải thích tường minh ngữ nghĩa dữ liệu cho các bên liên quan.
2. **Dành cho Backend Developer:**
   - Căn cứ [Entity_Descriptions.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Entity_Descriptions.md) để map sang JPA / Hibernate Entities hoặc Prisma Schema.
   - Đọc kỹ [Data_Business_Rules.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Data_Business_Rules.md) để cài đặt đầy đủ validation, transaction boundaries, khóa đồng thời và encryption.
3. **Dành cho QA / Tester:**
   - Sử dụng các cột `Enforced on` trong [Data_Business_Rules.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Data_Model/Data_Business_Rules.md) để viết Test Cases kiểm thử tính toàn vẹn dữ liệu (Boundary value, Database constraint tests, Concurrency testing).
