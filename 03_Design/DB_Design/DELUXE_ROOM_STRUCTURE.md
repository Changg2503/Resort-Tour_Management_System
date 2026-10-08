# 🏢 ĐẶC TẢ TỔNG QUAN CẤU TRÚC HẠNG PHÒNG DELUXE MỚI

> **Dự án**: PhucNguyen Resort & Tour Hub — FA26 ISP392
> **Tài liệu**: Thiết kế chi tiết tái cấu trúc Hạng phòng Deluxe (Garden View & Ocean View)
> **Ngày cập nhật**: 07/10/2026

---

## 📌 I. TỔNG QUAN CẤU TRÚC HẠNG PHÒNG & PHÒNG VẬT LÝ

Toàn bộ phân khu **Deluxe** được chuẩn hóa thành 2 Hạng phòng chính (Master Categories) quản lý tổng cộng **40 Phòng vật lý DIỆN TÍCH 46M2** với cấu trúc mã như sau:

| Hạng phòng (Master Category) | Mã Hạng (Code) | Loại giường thực tế     | Ký hiệu phân loại | Danh sách Mã số phòng (Room Number) | Số lượng | Tầng bố trí |
| :----------------------------- | :--------------: | :--------------------------- | :-------------------: | :-------------------------------------- | :---------: | :------------: |
| **Deluxe Garden View**   |     `DGV`     | 2 Giường đơn (Twin Beds) |        `-T`        | `DGV-T1` $\rightarrow$ `DGV-T10`  |  10 phòng  |  Tầng 1 - 2  |
| **Deluxe Garden View**   |     `DGV`     | 1 Giường đôi (King Bed)  |        `-K`        | `DGV-K1` $\rightarrow$ `DGV-K10`  |  10 phòng  |  Tầng 1 - 2  |
| **Deluxe Ocean View**    |     `DOV`     | 2 Giường đơn (Twin Beds) |        `-T`        | `DOV-T1` $\rightarrow$ `DOV-T10`  |  10 phòng  |  Tầng 3 - 4  |
| **Deluxe Ocean View**    |     `DOV`     | 1 Giường đôi (King Bed)  |        `-K`        | `DOV-K1` $\rightarrow$ `DOV-K10`  |  10 phòng  |  Tầng 3 - 4  |

---

## 🏷️ II. QUY TẮC ĐẶT MÃ PHÒNG (NAMING CONVENTION)

Mã phòng vật lý được định dạng theo cú pháp chuẩn: **`[Mã Hạng Phòng]-[Loại Giường][Số Thứ Tự]`**

* **Tiền tố Hạng phòng**:
  * `DGV`: Deluxe Garden View (Hướng vườn nhiệt đới).
  * `DOV`: Deluxe Ocean View (Hướng thẳng ra biển).
* **Ký hiệu Loại giường**:
  * `-T` (*Twin Beds*): Phòng 2 giường đơn rời.
  * `-K` (*King Bed*): Phòng 1 giường đôi khổ lớn.
* **Số thứ tự**: Từ `1` đến `10` cho từng loại phòng.

---

## 📋 III. DANH MỤC CHI TIẾT 40 PHÒNG VẬT LÝ

### 🌿 1. Hạng phòng Deluxe Garden View (`DGV`) - 20 Phòng

#### A. Loại 2 Giường đơn (Twin Beds) - 10 Phòng:

`DGV-T1`, `DGV-T2`, `DGV-T3`, `DGV-T4`, `DGV-T5`, `DGV-T6`, `DGV-T7`, `DGV-T8`, `DGV-T9`, `DGV-T10`

#### B. Loại 1 Giường đôi (King Bed) - 10 Phòng:

`DGV-K1`, `DGV-K2`, `DGV-K3`, `DGV-K4`, `DGV-K5`, `DGV-K6`, `DGV-K7`, `DGV-K8`, `DGV-K9`, `DGV-K10`

---

### 🌊 2. Hạng phòng Deluxe Ocean View (`DOV`) - 20 Phòng

#### A. Loại 2 Giường đơn (Twin Beds) - 10 Phòng:

`DOV-T1`, `DOV-T2`, `DOV-T3`, `DOV-T4`, `DOV-T5`, `DOV-T6`, `DOV-T7`, `DOV-T8`, `DOV-T9`, `DOV-T10`

#### B. Loại 1 Giường đôi (King Bed) - 10 Phòng:

`DOV-K1`, `DOV-K2`, `DOV-K3`, `DOV-K4`, `DOV-K5`, `DOV-K6`, `DOV-K7`, `DOV-K8`, `DOV-K9`, `DOV-K10`

---

## 🗄️ IV. CHI TIẾT THAY ĐỔI CƠ SỞ DỮ LIỆU (DATABASE SCHEMA)

### 1. Thêm cột lưu loại giường thực tế vào bảng `phong`

```sql
-- Bổ sung cột bed_type vào bảng phòng vật lý
ALTER TABLE phong 
ADD COLUMN bed_type ENUM('KING', 'TWIN') NOT NULL DEFAULT 'KING' AFTER floor_no;
```

### 2. Cập nhật dữ liệu bảng `hang_phong`

```sql
-- Thêm/Cập nhật 2 Hạng phòng Deluxe chuẩn
INSERT INTO hang_phong (id, code, name, description, base_price, max_adults, max_children, bed_type, area_sqm, amenities) VALUES
('20000000-0000-0000-0000-000000000001', 'DGV', 'Deluxe Garden View', 'Phòng Deluxe hướng vườn nhiệt đới xanh mát, diện tích 38 m², trang bị 1 giường King hoặc 2 giường Twin tùy chọn.', 1800000, 2, 1, '1 King hoặc 2 Twin', 38, JSON_ARRAY('Wi-Fi', 'Smart TV', 'Ban công', 'Minibar', 'Bồn tắm')),
('20000000-0000-0000-0000-000000000002', 'DOV', 'Deluxe Ocean View', 'Phòng Deluxe hướng biển đón bình minh, diện tích 42 m², trang bị ban công ngắm biển, 1 giường King hoặc 2 giường Twin.', 2400000, 2, 1, '1 King hoặc 2 Twin', 42, JSON_ARRAY('Hướng biển', 'Wi-Fi', 'Smart TV', 'Ban công', 'Minibar'))
ON DUPLICATE KEY UPDATE code=VALUES(code), name=VALUES(name), base_price=VALUES(base_price);
```

---

## 🛠️ V. THAY ĐỔI TRONG MÃ NGUỒN (BACKEND & FRONTEND)

### 1. Backend (Spring Boot Java)

* **Entity `Phong.java`**: Bổ sung `@Column(name = "bed_type") @Enumerated(EnumType.STRING) private BedType bedType;`.
* **DTO `PhongRequest.java` / `PhongResponse.java`**: Bổ sung thuộc tính `bedType`.
* **Mapper `PhongMapper.java`**: Đồng bộ ánh xạ giữa Entity và Response DTO.

### 2. Frontend (React + TypeScript)

* **Interface `PhongResponse` / `PhongRequest`**: Cập nhật `bedType?: 'KING' | 'TWIN';`.
* **Form tạo/sửa phòng (`PhongModal.tsx`)**: Bổ sung thẻ chọn loại giường thực tế (`1 Giường Đôi` / `2 Giường Đơn`).
* **Bảng danh sách phòng (`PhongPage.tsx`)**: Hiển thị thẻ Badge phân biệt loại giường rõ ràng cho Lễ tân thao tác.

---

## 📝 VI. CHECKLIST TIẾN ĐỘ THỰC HIỆN

- [X] Đã hoàn thành bản đặc tả thiết kế cấu trúc Deluxe mới.
- [ ] Cập nhật file SQL Seed Data `05_Development/database/hotel_management.sql`.
- [ ] Nâng cấp Java Entity & DTO Backend.
- [ ] Nâng cấp Form nhập dữ liệu & Giao diện Admin Frontend.
- [ ] Kiểm thử đồng bộ màn hình Đặt phòng & Check-in Lễ tân.
