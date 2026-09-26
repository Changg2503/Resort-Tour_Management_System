# TÀI LIỆU HƯỚNG DẪN SỬ DỤNG & VẬN HÀNH (USER MANUAL & OPERATIONAL GUIDE)

## HỆ THỐNG QUẢN LÝ NGHỈ DƯỠNG & TOUR DU LỊCH SINH THÁI — PHUCNGUYEN RESORT & TOUR HUB

- **Môn học:** ISP392 / IS2005 — Khóa Fall 2026  
- **Nhóm thực hiện:** IS2005-EIS_G2  
- **Thư mục:** `06_Manual-Guide/`  
- **Đối tượng độc giả:** Khách hàng nghỉ dưỡng, Nhân viên Lễ tân, Nhân viên Bếp/F&B, Hướng dẫn viên du lịch, Quản trị viên hệ thống (Admin) và Ban Giám đốc.

---

## 📌 1. MỤC TIÊU CỦA THƯ MỤC `06_Manual-Guide`

Thư mục này đóng vai trò là **"Bộ cẩm nang vận hành thực tế"** của toàn bộ giải pháp phần mềm PhucNguyen Resort. Nó chuyển hóa các đặc tả kỹ thuật thành các hướng dẫn thao tác cụ thể từng bước (Step-by-Step), giúp mọi đối tượng người dùng nhanh chóng làm chủ hệ thống mà không cần đào tạo phức tạp.

---

## 🏗️ 2. DANH MỤC TÀI LIỆU HƯỚNG DẪN CHI TIẾT THEO VAI TRÒ

Dưới đây là cấu trúc các tài liệu hướng dẫn được phân chia theo từng vai trò nghiệp vụ (Role-Based Documentation):

| STT | Tài Liệu Hướng Dẫn | Tên File Quy Chuẩn | Đối Tượng Áp Dụng | Phạm Vi Thao Tác Nghiệp Vụ |
| :---: | :--- | :--- | :--- | :--- |
| **01** | **Cẩm nang Du khách** | [`01_User_Manual_Guest.md`](./01_User_Manual_Guest.md) | Khách vãng lai, Khách lưu trú, Thành viên | Tra cứu phòng, đặt cọc VietQR SePay, gọi món Room Service, xem vé tour QR, quản lý hồ sơ cá nhân và gửi yêu cầu xóa dữ liệu theo Nghị định 356. |
| **02** | **Cẩm nang Lễ tân Quầy (Front Desk)** | [`02_User_Manual_Receptionist.md`](./02_User_Manual_Receptionist.md) | Nhân viên Lễ tân (`RECEPTIONIST`) | Bảng điều hành đón khách hôm nay, Check-in gán phòng sạch, mã hóa CCCD, xuất file tạm trú Bộ Công An, quản lý sổ nợ Master Folio và quyết toán Checkout. |
| **03** | **Cẩm nang Vận hành Bếp & F&B** | [`03_User_Manual_Kitchen_KDS.md`](./03_User_Manual_Kitchen_KDS.md) | Bếp trưởng, Nhân viên Bếp, Phục vụ F&B (`FNB_STAFF`) | Màn hình điều phối bếp KDS (Chờ nấu $\rightarrow$ Đang nấu $\rightarrow$ Đã phục vụ), tiếp nhận đơn Room Service và bán hàng ăn uống tại bàn. |
| **04** | **Cẩm nang Hướng dẫn viên Tour** | [`04_User_Manual_Tour_Guide.md`](./04_User_Manual_Tour_Guide.md) | Hướng dẫn viên du lịch (`TOUR_GUIDE`) | Xem lịch trình tour trong ngày, xuất danh sách đoàn khách (Tour Manifest), quét mã QR vé tour điện tử để điểm danh hành khách. |
| **05** | **Cẩm nang Quản trị & Vận hành (Admin)** | [`05_Admin_Operations_Guide.md`](./05_Admin_Operations_Guide.md) | Giám đốc, Quản lý Resort, IT Admin (`MANAGER`, `ADMIN`) | Bảng tổng quan Occupancy %, USALI, kiểm toán đêm (Night Audit 23:59), quản trị tài khoản & phân quyền RBAC, xét duyệt yêu cầu xóa dữ liệu NĐ 356. |
| **06** | **Xử lý sự cố & Hỏi đáp (FAQ)** | [`06_Troubleshooting_&_FAQ.md`](./06_Troubleshooting_&_FAQ.md) | Toàn bộ người dùng & Đội hỗ trợ kỹ thuật | Xử lý lỗi chuyển khoản cọc SePay bị trễ, lỗi mạng KDS bếp, quên mật khẩu, giải quyết tranh chấp phòng trùng ngày. |

---

## 🗺️ 3. MA TRẬN PHÂN QUYỀN TRUY CẬP TÍNH NĂNG (FEATURE MATRIX)

```mermaid
graph TD
    classDef guest fill:#D5E8D4,stroke:#82B366,color:#274E13;
    classDef staff fill:#DAE8FC,stroke:#6C8EBF,color:#1C4587;
    classDef admin fill:#F8CECC,stroke:#B85450,color:#660000;

    subgraph PORTAL_KHACH["CỔNG KHÁCH HÀNG (PUBLIC & GUEST)"]
        G1["Tìm kiếm phòng & Tour"]:::guest
        G2["Đặt phòng & Cọc VietQR SePay"]:::guest
        G3["Gọi món Room Service"]:::guest
        G4["Xem vé điện tử QR Code"]:::guest
        G5["Gửi yêu cầu xóa dữ liệu NĐ 356"]:::guest
    end

    subgraph PORTAL_NOI_BO["CỔNG VẬN HÀNH NỘI BỘ (STAFF PMS & POS)"]
        S1["Lễ tân: Check-in & Xuất file tạm trú"]:::staff
        S2["Lễ tân: Master Folio & Checkout"]:::staff
        S3["Bếp: Bảng KDS đổi trạng thái món"]:::staff
        S4["HDV: Quét QR điểm danh Tour"]:::staff
    end

    subgraph PORTAL_QUAN_TRI["CỔNG QUẢN TRỊ & BÁO CÁO (ADMIN & MANAGER)"]
        A1["Dashboard USALI & Tỷ lệ lấp đầy"]:::admin
        A2["Kiểm toán đêm (Night Audit)"]:::admin
        A3["Quản trị phân quyền RBAC"]:::admin
        A4["Phê duyệt ẩn danh dữ liệu NĐ 356"]:::admin
    end
```

---

## 📝 4. QUY CHUẨN KHI BIÊN SOẠN TÀI LIỆU HƯỚNG DẪN

Để đảm bảo tài liệu đồng nhất, chuyên nghiệp và đạt điểm tối đa khi nghiệm thu đồ án, mỗi file hướng dẫn cần tuân theo cấu trúc chuẩn:

1. **Mục đích & Điều kiện tiên quyết (Prerequisites):** Người dùng cần có tài khoản gì, ở trạng thái nào để thao tác.
2. **Quy trình từng bước (Step-by-Step Instructions):**
   - Bước 1: Điều hướng đến màn hình nào.
   - Bước 2: Nhập thông tin gì, các trường bắt buộc (`*`).
   - Bước 3: Xác nhận và nhận thông báo kết quả.
3. **Ảnh chụp màn hình minh họa (Screenshots / Mockups):** Đặt ảnh tại thư mục media tương ứng để minh họa trực quan.
4. **Các lưu ý quan trọng & Cảnh báo an toàn (Notes & Warnings):**
   - Sử dụng alert `[!IMPORTANT]` cho các thao tác ảnh hưởng tài chính (Folio, cọc tiền).
   - Sử dụng alert `[!WARNING]` cho các thao tác không thể hoàn tác (Xóa dữ liệu NĐ 356, Hủy đơn).
