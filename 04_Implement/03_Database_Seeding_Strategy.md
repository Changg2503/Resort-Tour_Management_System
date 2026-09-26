# CHIẾN LƯỢC SEED DATA & MIGRATION CSDL (DATABASE SEEDING STRATEGY)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

---

## 1. THỨ TỰ THỰC THI SCRIPT CƠ SỞ DỮ LIỆU (33 BẢNG)

Do ràng buộc khóa ngoại (Foreign Key Constraints), thứ tự import file SQL và nạp dữ liệu mẫu ban đầu phải tuân thủ nghiêm ngặt các tầng sau:

```mermaid
graph TD
    TANG_1["Tầng 1: Master Data Độc Lập<br/>(vai_tro, nguoi_dung, loai_phong, nhom_mon_an, danh_muc_tour)"]
    TANG_2["Tầng 2: Thực Thể Nghiệp Vụ Cơ Sở<br/>(hang_phong, phong_vat_ly, mon_an, ban_an, tour)"]
    TANG_3["Tầng 3: Giao Dịch Lưu Trú & Sổ Phòng<br/>(dat_phong, chi_tiet_dat_phong, master_folio)"]
    TANG_4["Tầng 4: Giao Dịch Phụ Trợ & Ghi Nợ<br/>(don_mon_fnb, chi_tiet_don_mon, dat_tour, chi_tiet_dat_tour)"]
    TANG_5["Tầng 5: Quyết Toán & Nhật Ký Kiểm Toán<br/>(hoa_don_vat, giao_dich_thanh_toan, nhat_ky_kiem_toan, yeu_cau_xoa_du_lieu)"]

    TANG_1 --> TANG_2
    TANG_2 --> TANG_3
    TANG_3 --> TANG_4
    TANG_4 --> TANG_5
```

---

## 2. DANH SÁCH TÀI KHOẢN MẪU DEMO (PRE-SEEDED ACCOUNTS)

Mọi tài khoản mặc định đều có mật khẩu khởi tạo là: `123456`

| Vai Trò | Email Đăng Nhập | Họ Tên Hiển Thị | Phân Quyền & Phạm Vi Truy Cập |
| :--- | :--- | :--- | :--- |
| **Quản Trị Viên (Admin)** | `admin@phucnguyenresort.vn` | Nguyễn Hoàng Nam (Admin) | Toàn quyền cấu hình hệ thống, xem USALI, Night Audit, xét duyệt xóa dữ liệu NĐ 356. |
| **Lễ Tân (Receptionist)** | `reception@phucnguyenresort.vn` | Trần Thị Mai (Lễ Tân Quầy) | Quản lý đặt phòng, Check-in gán phòng sạch, mở Master Folio, quyết toán Checkout. |
| **Bếp & F&B Staff** | `restaurant@phucnguyenresort.vn` | Lê Minh Trí (Bếp Trưởng) | Màn hình KDS Bếp, đổi trạng thái món ăn, xác nhận đơn Room Service. |
| **Hướng Dẫn Viên (Guide)** | `tourguide@phucnguyenresort.vn` | Phạm Quốc Tuấn (HDV Biển) | Xem danh sách tour, mở Tour Manifest, quét QR điểm danh khách. |
| **Khách Hàng Mẫu 1** | `guest.giahan@demo.phucnguyen.vn` | Vũ Gia Hân | Đặt phòng lưu trú, gọi món Room Service giao tận phòng. |
| **Khách Hàng Mẫu 2** | `guest.david@demo.phucnguyen.vn` | David Miller | Khách quốc tế, đặt tour biển đảo Sơn Trà. |
