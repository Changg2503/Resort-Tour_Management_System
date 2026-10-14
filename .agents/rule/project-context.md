# Project Context — PhucNguyen Resort & Tour Hub (ISP392 FA26 – IS2005 EIS G2)

> File này mô tả **bối cảnh toàn diện của dự án** để AI agent (và thành viên mới trong team) nắm bắt nhanh hệ thống đang làm gì, cấu trúc thư mục ra sao, stack công nghệ và quy chuẩn kỹ thuật trước khi sờ vào code.
> **Quy tắc vàng**: Chưa rõ phần nào thì hỏi hoặc để `TODO`, tuyệt đối không đoán mò API hay chém bừa cấu trúc.

## 1. Dự án là gì

- Đồ án môn **ISP392** (Kỳ Fall 2026 – Nhóm IS2005 EIS G2).
- Tên hệ thống: **PhucNguyen Resort & Tour Hub** (Hệ thống quản lý khách sạn, nghỉ dưỡng & phân hệ tour/nhà hàng sinh thái).
- Điểm đặc thù quan trọng: Hệ thống không chỉ quản lý nghiệp vụ khách sạn (phòng, đặt phòng, dịch vụ, hoá đơn) mà còn tích hợp chặt chẽ việc tuân thủ pháp lý theo **Luật Bảo vệ Dữ liệu Cá nhân (PDPA/GDPR style)**, **Luật Cư trú** (khai báo lưu trú) và **Luật Du lịch** của Việt Nam (tài liệu quy chuẩn nằm trong `00_Policy/`).

---

## 2. Cấu trúc thư mục dự án (Hoàn chỉnh & Chi tiết)

> ⚠️ **Lưu ý cốt lõi**: **Git repository nằm ngay tại thư mục GỐC (`FA26_ISP392_IS2005-EIS_G2/`)**, KHÔNG PHẢI nằm trong `05_Development/` như một số tài liệu cũ ghi nhầm. Mọi thao tác git (`git status`, `git add`, `git commit`, `git push`) đều thực hiện từ root workspace.

Toàn bộ dự án được tổ chức theo chuẩn 9 thư mục chuyên nghiệp kết hợp cấu trúc rules cho AI:

```
FA26_ISP392_IS2005-EIS_G2/
├── .agents/                               # Cấu hình & context cho các AI coding agent (Claude, Antigravity, Cursor...)
│   └── rule/
│       ├── project-context.md              # File này: bối cảnh toàn diện, kiến trúc & cấu trúc project
│       ├── coding-rule.md                  # Quy tắc lập trình chi tiết (Backend + Frontend conventions)
│       └── mvc-architecture-rules.md       # ⭐ CHECKPOINT MVC: 10 ràng buộc enforce ADR-001, luôn áp dụng
├── 00_Policy/                              # Văn bản pháp lý, căn cứ luật & chính sách tuân thủ của hệ thống
│   ├── Luat_Bao_ve_du_lieu_ca_nhan.md      # Luật bảo vệ dữ liệu cá nhân (căn cứ cho Consent, Data Request)
│   ├── Luat_Cu_Tru.md                      # Căn cứ pháp lý cho module Khai báo lưu trú của khách
│   ├── Luat_Du_Lich.md                     # Căn cứ pháp lý cho quản lý lữ hành, tour du lịch
│   └── Nghi_dinh_Bao_ve_du_lieu_ca_nhan.md # Quy định kỹ thuật về quyền rút đồng ý, xóa & trích xuất dữ liệu
├── 01_Planning/                            # Kế hoạch phát triển, phân rã công việc (WBS), Sprint Planning, Timeline
├── 02_Requirements/                        # Đặc tả yêu cầu phần mềm chi tiết (SRS, RTM, Use Cases, Models)
│   ├── Business_Flow/                      # Sơ đồ & tài liệu luồng quy trình nghiệp vụ (BPMN / Activity)
│   ├── Context/                            # Phân tích ngữ cảnh hệ thống, actor & external systems
│   ├── Data_Model/                         # Đặc tả mô hình dữ liệu (33 bảng DB, Data Business Rules)
│   ├── UseCase/                            # Use Case Diagram & tài liệu đặc tả Use Case chi tiết (UCS)
│   ├── Requirements_Traceability_Matrix.md # Ma trận truy vết yêu cầu phần mềm (RTM)
│   └── RTM_Main_Flows_Analysis.md          # Phân tích luồng chính khớp theo RTM
├── 03_Design/                              # Tài liệu thiết kế kiến trúc & giao diện (UI/UX)
│   ├── ADR/                                # ⭐ Quyết định kiến trúc (Architecture Decision Records)
│   │   ├── ADR-001_MVC-Architecture.md     # ADR-001: Lựa chọn MVC Layered Pattern (nguồn gốc của mvc-architecture-rules.md)
│   │   └── CODING-CONVENTION_MVC.md        # Coding convention đầy đủ với code truy vết thực tế
│   ├── front-end-template.md               # Template gốc tiếng Việt từ Figma design token
│   └── DESIGN.md                           # Design specification chuẩn tiếng Anh (Colors, Typography, Components, Templates)
├── 04_Implement/                           # Kế hoạch triển khai, tracking tích hợp, checklist kiểm thử (Test Plan)
├── 05_Development/                         # SOURCE CODE THỰC TẾ CỦA HỆ THỐNG
│   ├── backend/                            # Spring Boot 4.0.6 (Java 21) RESTful API, Spring Security (JWT), Spring Data JPA, MySQL
│   ├── frontend/                           # React 19 + TypeScript + Vite, Tailwind CSS v4 (@theme), react-router-dom v7, sonner, axios
│   └── database/                           # Script MySQL DDL & data mẫu (hotel_management.sql - 33 bảng)
├── 06_Manual-Guide/                        # Tài liệu hướng dẫn sử dụng cho người dùng cuối, lễ tân, quản trị viên
├── 07_Reports/                             # Báo cáo tiến độ tuần, biên bản họp nhóm (Meeting Minutes), báo cáo Sprint
├── 08_Document-References/                 # Tài liệu tham khảo đồ án, slide thuyết trình, tài liệu liên quan
└── README.md                               # Tổng quan nhanh về dự án
```

---

## 3. Stack công nghệ chi tiết

### **Backend** (`05_Development/backend`)

- **Runtime & Framework**: Java 21, Spring Boot 4.0.6 (quản lý dependency bằng Maven).
- **Security & Auth**: Spring Security 6, Stateless session, xác thực qua JSON Web Token (JJWT `io.jsonwebtoken`), mã hóa mật khẩu bằng BCrypt (`PasswordEncoder`).
- **Data Access & ORM**: Spring Data JPA + Hibernate, `ddl-auto: none` (**schema hoàn toàn không tự sinh**, bắt buộc import file `05_Development/database/hotel_management.sql`). Hỗ trợ tìm kiếm, lọc động mạnh mẽ qua `JpaSpecificationExecutor`.
- **Mapping & Utilities**: MapStruct (chuyển đổi Entity ↔ DTO tự động, compile-time), Lombok.
- **Tài liệu API**: Springdoc OpenAPI (Swagger UI khả dụng tại `http://localhost:8080/swagger-ui.html`).

### **Frontend** (`05_Development/frontend`)

- **Core**: React 19 + TypeScript + Vite.
- **Routing**: `react-router-dom` v7 (tập trung tại `src/configs/path.ts`, dùng hằng số `PATH.*`).
- **Styling**: **Tailwind CSS v4** với design tokens khai báo trực tiếp trong `@theme` ở `src/index.css`.
- **UI Kit & Thư viện bổ trợ**:
  - Tự xây dựng components reusable cao cấp (`Button`, `Badge`, `Field`, `Modal`, `Pagination`, `SectionHeading`...) tuân thủ bảng màu độc quyền Navy - Gold - Cream.
  - Thông báo: `sonner` (`toast.success`, `toast.error`).
  - Icons: `lucide-react` + SVG inline chuẩn.
  - Validation: `zod`.
  - ⚠️ **LƯU Ý**: **ĐÃ LOẠI BỎ `antd`** trong toàn bộ thiết kế mới. Không được import hay sử dụng component của Ant Design nữa.
- **HTTP Client**: `axios` được bọc qua `src/services/http.ts`, tự động đính kèm Bearer Token qua interceptor và unwrap data qua helper `unwrap()`.

### **Database** (`05_Development/database`)

- **DBMS**: MySQL 8.x.
- **Quy ước đặt tên**: Tên bảng và tên cột dùng **tiếng Việt không dấu, snake_case** (`nguoi_dung`, `hang_phong`, `dat_phong`, `yeu_cau_du_lieu`...).
- **Khóa chính**: `CHAR(36)` UUID v4 sinh từ tầng ứng dụng (thông qua `@UuidGenerator` kế thừa từ `BaseEntity`), không dùng auto-increment ID nhằm đảm bảo an toàn dữ liệu và tính mở rộng.

---

## 4. Domain nghiệp vụ & Tình trạng triển khai

Hệ thống bao quát toàn bộ chu trình vận hành của một khu nghỉ dưỡng cao cấp:

| Nhóm nghiệp vụ                        | Các Entity chính trong DB                                                       | Tình trạng code hiện tại                                                            |
| ---------------------------------------- | --------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------- |
| **Xác thực & Người dùng**     | `NguoiDung`, `VaiTro`, `HoSoKhach`                                          | ✅ Hoàn thiện Auth (Register, Login, Logout) & CRUD Người dùng                     |
| **Phòng & Lưu trú**             | `HangPhong`, `AnhHangPhong`, `Phong`, `GiaPhongTheoNgay`, `TonKhoPhong` | ✅ Đã có Controller, Service, Repository cho`HangPhong` & `Phong`                |
| **Đặt phòng & Lễ tân**        | `DatPhong`, `ChiTietDatPhong`, `SoKhach`, `GiaoDichSoKhach`               | ✅ Đã hoàn thiện luồng`DatPhongController`, `DatPhongService`                  |
| **Bảo vệ dữ liệu & Pháp lý** | `YeuCauDuLieu` (GDPR/PDPA data request), `DongYDuLieu`, `KhaiBaoLuuTru`     | ✅ Đã có`YeuCauDuLieuController`, Service quản lý yêu cầu xuất/xóa dữ liệu |
| **Tour du lịch sinh thái**       | `Tour`, `AnhTour`, `LichKhoiHanhTour`, `DatTour`                          | 🟡 Đã có Entity & DB Schema, đang phát triển API & màn hình                     |
| **Ẩm thực & Nhà hàng**         | `MonAn`, `NhomMonAn`, `BanAn`, `DatBan`, `DonMon`, `ChiTietDonMon`    | 🟡 Đã có Entity & DB Schema, chuẩn bị phát triển                                 |
| **Hoá đơn & Thanh toán**       | `HoaDon`, `ChiTietHoaDon`, `ThanhToan`                                      | 🟡 Đã có Entity, tích hợp thanh toán theo luồng đặt phòng                     |
| **Đánh giá & Vận hành**       | `DanhGia`, `NgayLamViec`, `LichSuTrangThaiDon`, `NhatKyThongBao`          | 🟡 Đã có Entity & schema phục vụ audit log                                         |

---

## 5. Luồng xử lý Request & Kiến trúc phân tầng

```
Client (FE React 19)
  │  [Axios request với Bearer token nếu đã login]
  ▼
[Vite Dev Server Proxy -> http://localhost:8080/api]
  │
  ▼
Backend (Spring Boot)
  ├── 1. CORS Filter (Cấu hình nguồn gốc hợp lệ)
  ├── 2. JwtAuthenticationFilter (Bóc tách JWT từ Authorization header, nạp Authentication vào SecurityContext)
  ├── 3. SecurityFilterChain (Kiểm tra phân quyền: Whitelist public endpoints vs Yêu cầu xác thực)
  ├── 4. Controller Layer (Nhận DTO với @Valid, gọi Service tương ứng, trả về ResponseEntity)
  ├── 5. Service Layer (Chứa business logic; các CRUD cơ bản kế thừa BaseServiceImpl<T, ID>)
  ├── 6. Repository Layer (Spring Data JPA + JpaSpecificationExecutor để query DB động)
  ├── 7. MySQL Database (Thực thi truy vấn trên 33 bảng)
  ├── 8. MapStruct Mapper (Map Entity sang Response DTO an toàn, tuyệt đối không lộ Entity ra ngoài)
  └── 9. BaseResponse Wrapper (`{ code, msg, data }` hoặc `BaseResponsePaging<T>`) -> Trả về Client
```

- Mọi lỗi phát sinh ở bất kỳ tầng nào đều được `GlobalExceptionHandler` bắt và chuyển hóa thành cấu trúc JSON chuẩn mực, không làm lộ stack trace nội bộ ra client.

---

## 6. Hướng dẫn khởi chạy nhanh dự án

1. **Cơ sở dữ liệu**:
   - Khởi động MySQL service (port `3306`).
   - Tạo database: `CREATE DATABASE hotel_management CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`.
   - Import file script: `05_Development/database/hotel_management.sql`.
2. **Khởi chạy Backend**:
   - Di chuyển vào: `cd 05_Development/backend`.
   - Chạy lệnh: `./mvnw spring-boot:run` (hoặc cấu hình Run Configuration trên IntelliJ/VS Code).
   - Backend sẽ lắng nghe tại cổng `8080`.
   - Kiểm tra Swagger API: `http://localhost:8080/swagger-ui.html`.
3. **Khởi chạy Frontend**:
   - Di chuyển vào: `cd 05_Development/frontend`.
   - Cài đặt thư viện: `npm install`.
   - Chạy dev server: `npm run dev`.
   - Ứng dụng web hiển thị tại: `http://localhost:5173`.

---

## 7. Các điểm lưu ý kỹ thuật quan trọng cho AI & Devs

1. **Cấu hình môi trường Backend**:
   - File `05_Development/backend/src/main/resources/application.yml` đọc biến môi trường:
     - `DB_HOST`, `DB_PORT`, `DB_NAME` (mặc định: `hotel_management`),
     - `DB_USERNAME` (mặc định: `root` hoặc `admin`),
     - `DB_PASSWORD`, `JWT_SECRET`.
   - Khi chạy local, hãy đảm bảo các biến môi trường này trùng khớp với user/password của MySQL trên máy.
2. **UI Design System**:
   - Mọi trang UI mới phải bám sát hướng dẫn trong [DESIGN.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/DESIGN.md) hoặc [03_Design/front-end-template.md](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/03_Design/front-end-template.md).
   - Bảng màu: Chỉ dùng `navy`, `ink`, `gold`, `cream` cùng các trạng thái `emerald`, `red`, `amber`, `sky`.
   - Định dạng tiền tệ bắt buộc dùng `formatVnd(price)` ra format `"2.800.000 ₫"`.
3. **Quy tắc Code Backend — BẮT BUỘC**:
   - ⭐ File `.agents/rule/mvc-architecture-rules.md` chứa **10 CHECKPOINT** được enforce tự động mọi phiên làm việc.
   - Tài liệu gốc đầy đủ: [ADR-001_MVC-Architecture.md](file:///e:/ISP392-SU26/03_Design/ADR/ADR-001_MVC-Architecture.md) và [CODING-CONVENTION_MVC.md](file:///e:/ISP392-SU26/03_Design/ADR/CODING-CONVENTION_MVC.md).
   - Đọc kỹ [coding-rule.md](file:///e:/ISP392-SU26/.agents/rule/coding-rule.md) trước khi tạo mới Entity/DTO/Service/Controller.
   - Luôn sử dụng `BaseServiceImpl` để kế thừa các hàm filter, phân trang và CRUD chuẩn.
