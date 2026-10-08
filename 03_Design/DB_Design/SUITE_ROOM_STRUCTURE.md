# 👑 ĐẶC TẢ TỔNG QUAN CẤU TRÚC HẠNG PHÒNG SUITE MỚI
> **Dự án**: PhucNguyen Resort & Tour Hub — FA26 ISP392  
> **Tài liệu**: Thiết kế chi tiết chuẩn hóa Hạng phòng Suite (Suite Garden View)  
> **Ngày cập nhật**: 07/10/2026  

---

## 📌 I. TỔNG QUAN CẤU TRÚC HẠNG PHÒNG & PHÒNG VẬT LÝ

Toàn bộ phân khu **Suite** được chuẩn hóa thành đúng **1 Hạng phòng chính duy nhất** quản lý **20 Phòng vật lý** với cấu trúc như sau:

| Hạng phòng (Master Category) | Mã Hạng (Code) | Diện tích | Cấu trúc không gian | Loại giường mặc định | Ký hiệu | Danh sách Mã số phòng vật lý | Số lượng | Tầng bố trí |
| :--- | :---: | :---: | :--- | :--- | :---: | :--- | :---: | :---: |
| **Suite Garden View** | `SGV` | $86m^2$ | 2 Không gian riêng (1 Phòng khách + 1 Phòng ngủ) | 1 Giường đôi cỡ lớn (King Bed) | `-K` | `SGV-K1` $\rightarrow$ `SGV-K20` | 20 phòng | Tầng 1 - 4 |

---

## 🎯 II. ĐỐI TƯỢNG KHÁCH HÀNG & ĐẶC ĐIỂM NỔI BẬT

* **Đối tượng phục vụ mục tiêu**:
  * 💍 **Khách đi tuần trăng mật (Honeymoon Couples)**: Cần không gian lãng mạn, sang trọng, hướng vườn riêng tư.
  * 💼 **Người đi công tác / Doanh nhân**: Cần không gian phòng khách tách biệt để tiếp đối tác hoặc làm việc chuyên nghiệp.
  * 🌟 **Khách VIP yêu cầu đẳng cấp**: Muốn căn hộ Suite diện tích rộng $86m^2$ với đầy đủ tiện nghi cao cấp.
* **Cấu trúc không gian**:
  * **Phòng khách độc lập**: Bộ sofa lớn, bàn làm việc VIP, Smart TV 65", quầy minibar & máy pha cà phê.
  * **Phòng ngủ riêng biệt**: 1 Giường King cỡ lớn ($2.0m \times 2.2m$), phòng tắm kính bồn ngâm sâu tràn viền.

---

## 🏷️ III. QUY TẮC ĐẶT MÃ PHÒNG (NAMING CONVENTION)

Mã phòng vật lý được định dạng theo cú pháp chuẩn: **`SGV-K[Số Thứ Tự]`**

* **`SGV`**: Suite Garden View (Hướng vườn nhiệt đới).
* **`-K`**: King Bed (1 Giường đôi cỡ lớn mặc định).
* **`1` $\rightarrow$ `20`**: Số thứ tự từ 1 đến 20 cho 20 phòng Suite.

---

## 📋 IV. DANH MỤC CHI TIẾT 20 PHÒNG VẬT LÝ SUITE GARDEN VIEW

| STT | Mã phòng vật lý (Room Number) | Hạng phòng | Tầng | Trạng thái mặc định | Loại giường thực tế |
| :---: | :--- | :---: | :---: | :---: | :--- |
| 1 | `SGV-K1` | Suite Garden View (`SGV`) | Tầng 1 | VACANT / CLEAN | 1 King Bed |
| 2 | `SGV-K2` | Suite Garden View (`SGV`) | Tầng 1 | VACANT / CLEAN | 1 King Bed |
| 3 | `SGV-K3` | Suite Garden View (`SGV`) | Tầng 1 | VACANT / CLEAN | 1 King Bed |
| 4 | `SGV-K4` | Suite Garden View (`SGV`) | Tầng 1 | VACANT / CLEAN | 1 King Bed |
| 5 | `SGV-K5` | Suite Garden View (`SGV`) | Tầng 1 | VACANT / CLEAN | 1 King Bed |
| 6 | `SGV-K6` | Suite Garden View (`SGV`) | Tầng 2 | VACANT / CLEAN | 1 King Bed |
| 7 | `SGV-K7` | Suite Garden View (`SGV`) | Tầng 2 | VACANT / CLEAN | 1 King Bed |
| 8 | `SGV-K8` | Suite Garden View (`SGV`) | Tầng 2 | VACANT / CLEAN | 1 King Bed |
| 9 | `SGV-K9` | Suite Garden View (`SGV`) | Tầng 2 | VACANT / CLEAN | 1 King Bed |
| 10 | `SGV-K10` | Suite Garden View (`SGV`) | Tầng 2 | VACANT / CLEAN | 1 King Bed |
| 11 | `SGV-K11` | Suite Garden View (`SGV`) | Tầng 3 | VACANT / CLEAN | 1 King Bed |
| 12 | `SGV-K12` | Suite Garden View (`SGV`) | Tầng 3 | VACANT / CLEAN | 1 King Bed |
| 13 | `SGV-K13` | Suite Garden View (`SGV`) | Tầng 3 | VACANT / CLEAN | 1 King Bed |
| 14 | `SGV-K14` | Suite Garden View (`SGV`) | Tầng 3 | VACANT / CLEAN | 1 King Bed |
| 15 | `SGV-K15` | Suite Garden View (`SGV`) | Tầng 3 | VACANT / CLEAN | 1 King Bed |
| 16 | `SGV-K16` | Suite Garden View (`SGV`) | Tầng 4 | VACANT / CLEAN | 1 King Bed |
| 17 | `SGV-K17` | Suite Garden View (`SGV`) | Tầng 4 | VACANT / CLEAN | 1 King Bed |
| 18 | `SGV-K18` | Suite Garden View (`SGV`) | Tầng 4 | VACANT / CLEAN | 1 King Bed |
| 19 | `SGV-K19` | Suite Garden View (`SGV`) | Tầng 4 | VACANT / CLEAN | 1 King Bed |
| 20 | `SGV-K20` | Suite Garden View (`SGV`) | Tầng 4 | VACANT / CLEAN | 1 King Bed |

---

## 🗄️ V. CHI TIẾT THAY ĐỔI CƠ SỞ DỮ LIỆU (DATABASE SCHEMA)

```sql
-- 1. Thêm Hạng phòng Suite Garden View vào bảng hang_phong
INSERT INTO hang_phong (id, code, name, description, base_price, max_adults, max_children, bed_type, area_sqm, amenities) VALUES
('20000000-0000-0000-0000-000000000003', 'SGV', 'Suite Garden View', 'Suite Garden View rộng 86 m² đẳng cấp, chia thành 2 không gian riêng biệt gồm 1 phòng khách sang trọng và 1 phòng ngủ ấm cúng với 1 giường King cỡ lớn. Phù hợp cho cặp đôi trăng mật, khách công tác hoặc người cần không gian làm việc/tiếp khách riêng tư.', 3800000, 2, 1, '1 King VIP', 86, JSON_ARRAY('Phòng khách riêng', 'Hướng vườn', 'Giường King VIP', 'Bồn tắm ngâm', 'Máy pha cà phê', 'Bàn làm việc VIP', 'Wi-Fi', 'Smart TV'))
ON DUPLICATE KEY UPDATE code=VALUES(code), name=VALUES(name), description=VALUES(description), base_price=VALUES(base_price), area_sqm=VALUES(area_sqm);

-- 2. Thêm 20 phòng vật lý SGV-K1 đến SGV-K20 vào bảng phong
INSERT INTO phong (id, hang_phong_id, room_number, floor_no, bed_type, occupancy_status, housekeeping_status, service_status, note) VALUES
('21000000-0000-0000-0000-000000000020', '20000000-0000-0000-0000-000000000003', 'SGV-K1', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', 'Phòng trăng mật VIP'),
('21000000-0000-0000-0000-000000000021', '20000000-0000-0000-0000-000000000003', 'SGV-K2', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', NULL),
('21000000-0000-0000-0000-000000000022', '20000000-0000-0000-0000-000000000003', 'SGV-K3', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', NULL),
('21000000-0000-0000-0000-000000000023', '20000000-0000-0000-0000-000000000003', 'SGV-K4', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', NULL),
('21000000-0000-0000-0000-000000000024', '20000000-0000-0000-0000-000000000003', 'SGV-K5', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', NULL);
-- ... Tiếp tục cho SGV-K6 đến SGV-K20
```

---

## 🛠️ VI. CÁC THAY ĐỔI TRÊN MÀN HÌNH QUẢN LÝ (ADMIN FRONTEND)

1. **Màn hình Quản lý Hạng phòng (`HangPhongModal.tsx`)**:
   * **Mã Hạng**: `SGV`.
   * **Tên Hạng**: `Suite Garden View`.
   * **Diện tích**: `86 m²`.
   * **Mô tả**: Ghi rõ cấu trúc *2 không gian riêng biệt (1 phòng khách + 1 phòng ngủ)*.
2. **Màn hình Quản lý Phòng vật lý (`PhongModal.tsx`)**:
   * **Số/Mã phòng**: Nhập định dạng `SGV-K1`, `SGV-K2`,...
   * **Loại giường**: Mặc định chọn `1 Giường Đôi Cỡ Lớn (King Bed)`.
3. **Màn hình Lễ tân Check-in (`CheckInDrawer.tsx` & `DatPhongTaiQuayPage.tsx`)**:
   * Khi chọn Hạng `Suite Garden View (SGV)`, danh sách số phòng gợi ý xếp phòng sẽ là `SGV-K1` $\rightarrow$ `SGV-K20`.
