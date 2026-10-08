# 🏊‍♂️ ĐẶC TẢ TỔNG QUAN CẤU TRÚC POOL VILLA MỚI
> **Dự án**: PhucNguyen Resort & Tour Hub — FA26 ISP392  
> **Tài liệu**: Thiết kế chi tiết chuẩn hóa phân khu Pool Villa (Garden View & Beachfront)  
> **Ngày cập nhật**: 07/10/2026  

---

## 📌 I. TỔNG QUAN CẤU TRÚC HẠNG VILLA & CĂN VẬT LÝ

Toàn bộ phân khu **Pool Villa** cao cấp được tái cấu trúc thành **2 Hạng Villa chính** quản lý tổng cộng **40 Biệt thự vật lý** với thông số kỹ thuật chuẩn hóa như sau:

| Hạng Villa (Master Category) | Mã Hạng (Code) | Diện tích | Số tầng | Hồ bơi riêng | Cấu trúc phòng ngủ & sinh hoạt | Mã căn vật lý (Villa Number) | Số lượng | Vị trí phân bổ |
| :--- | :---: | :---: | :---: | :---: | :--- | :--- | :---: | :--- |
| **Pool Villa Garden View** | `VGV` | $340m^2$ | 2 Tầng | Có (Riêng) | 1 Phòng khách + 1 Phòng ăn + 3 Phòng ngủ (1 Master + 2 King) | `VGV-1` $\rightarrow$ `VGV-20` | 20 căn | Khu vườn sinh thái |
| **Pool Villa Beachfront** | `VBF` | $340m^2$ | 2 Tầng | Có (Riêng) | 1 Phòng khách + 1 Phòng ăn + 3 Phòng ngủ (1 Master + 2 King) | `VBF-1` $\rightarrow$ `VBF-20` | 20 căn | Sát bãi biển |

---

## 🏛️ II. CHI TIẾT CẤU TRÚC KHÔNG GIAN VILLA ($340m^2$ - 2 TẦNG)

* **Tổng diện tích**: $340m^2$ (Bao gồm khuôn viên hồ bơi & sân hiên tắm nắng ngoài trời).
* **Cấu trúc 2 Tầng**:
  * **Tầng 1 (Khu vực Sinh hoạt chung & Giải trí)**:
    * Hồ bơi riêng ngoài trời + Ghế tắm nắng & Dù che.
    * 1 Phòng khách rộng lớn (Sofa da cao cấp, Smart TV 75", dàn âm thanh).
    * 1 Phòng ăn riêng biệt + Bếp nhỏ (bàn ăn 8-10 người, tủ lạnh Side-by-Side, quầy bar).
    * 1 Phòng ngủ King (có phòng tắm riêng).
  * **Tầng 2 (Khu vực Nghỉ dưỡng riêng tư)**:
    * 1 Phòng ngủ Master VIP (Giường King lớn, ban công hướng biển/vườn, bồn tắm ngâm Jacuzzi).
    * 1 Phòng ngủ King tiêu chuẩn (có phòng tắm vòi sen riêng).
* **Sức chứa tối đa**: 6 Người lớn + 3 Trẻ em (hoặc tối đa 8 khách).

---

## 🏷️ III. QUY TẮC ĐẶT MÃ BIỆT THỰ (NAMING CONVENTION)

Mã căn Villa vật lý được định dạng theo cú pháp chuẩn: **`[Mã Hạng]-[Số Thứ Tự]`**

* **`VGV`**: Villa Garden View (Biệt thự hồ bơi hướng vườn sinh thái).
* **`VBF`**: Villa Beachfront (Biệt thự hồ bơi sát bãi biển).
* **`1` $\rightarrow$ `20`**: Số thứ tự căn từ 1 đến 20 cho từng hạng Villa.

---

## 📋 IV. DANH MỤC CHI TIẾT 40 BIỆT THỰ VẬT LÝ

### 🌿 1. Phân khu Pool Villa Garden View (`VGV`) - 20 Căn
`VGV-1`, `VGV-2`, `VGV-3`, `VGV-4`, `VGV-5`, `VGV-6`, `VGV-7`, `VGV-8`, `VGV-9`, `VGV-10`,  
`VGV-11`, `VGV-12`, `VGV-13`, `VGV-14`, `VGV-15`, `VGV-16`, `VGV-17`, `VGV-18`, `VGV-19`, `VGV-20`

### 🌊 2. Phân khu Pool Villa Beachfront (`VBF`) - 20 Căn
`VBF-1`, `VBF-2`, `VBF-3`, `VBF-4`, `VBF-5`, `VBF-6`, `VBF-7`, `VBF-8`, `VBF-9`, `VBF-10`,  
`VBF-11`, `VBF-12`, `VBF-13`, `VBF-14`, `VBF-15`, `VBF-16`, `VBF-17`, `VBF-18`, `VBF-19`, `VBF-20`

---

## 🗄️ V. CHI TIẾT THAY ĐỔI CƠ SỞ DỮ LIỆU (DATABASE SCHEMA)

```sql
-- 1. Thêm 2 Hạng Villa vào bảng hang_phong
INSERT INTO hang_phong (id, code, name, description, base_price, max_adults, max_children, bed_type, area_sqm, amenities) VALUES
('20000000-0000-0000-0000-000000000005', 'VGV', 'Pool Villa Garden View', 'Biệt thự 2 tầng rộng 340 m² sở hữu hồ bơi riêng biệt lập giữa vườn cây xanh mát. Villa gồm 1 phòng khách lớn, 1 phòng ăn độc lập và 3 phòng ngủ sang trọng (1 Master + 2 King).', 8500000, 6, 3, '1 Master + 2 King', 340, JSON_ARRAY('Hồ bơi riêng', '2 Tầng', '3 Phòng ngủ', 'Phòng ăn riêng', 'Phòng khách lớn', 'Quản gia', 'Xe đưa đón')),
('20000000-0000-0000-0000-000000000010', 'VBF', 'Pool Villa Beachfront', 'Biệt thự 2 tầng rộng 340 m² sát bãi biển đón ánh bình minh tuyệt đẹp. Villa trang bị hồ bơi riêng tràn bờ, 1 phòng khách lớn, 1 phòng ăn độc lập và 3 phòng ngủ cao cấp (1 Master + 2 King).', 12000000, 6, 3, '1 Master + 2 King', 340, JSON_ARRAY('Sát biển', 'Hồ bơi riêng', '2 Tầng', '3 Phòng ngủ', 'Phòng ăn riêng', 'Quản gia VIP', 'BBQ sân vườn'))
ON DUPLICATE KEY UPDATE code=VALUES(code), name=VALUES(name), description=VALUES(description), base_price=VALUES(base_price), area_sqm=VALUES(area_sqm);

-- 2. Thêm 40 căn Villa vật lý VGV-1->20 và VBF-1->20 vào bảng phong
INSERT INTO phong (id, hang_phong_id, room_number, floor_no, bed_type, occupancy_status, housekeeping_status, service_status, note) VALUES
('21000000-0000-0000-0000-000000000040', '20000000-0000-0000-0000-000000000005', 'VGV-1', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', 'Villa Hồ bơi Hướng Vườn 1'),
('21000000-0000-0000-0000-000000000041', '20000000-0000-0000-0000-000000000005', 'VGV-2', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', NULL),
-- ... tiếp tục VGV-3 đến VGV-20
('21000000-0000-0000-0000-000000000060', '20000000-0000-0000-0000-000000000010', 'VBF-1', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', 'Villa Hồ bơi Sát Biển 1'),
('21000000-0000-0000-0000-000000000061', '20000000-0000-0000-0000-000000000010', 'VBF-2', 1, 'KING', 'VACANT', 'CLEAN', 'IN_SERVICE', NULL);
-- ... tiếp tục VBF-3 đến VBF-20
```

---

## 🛠️ VI. CÁC THAY ĐỔI TRÊN MÀN HÌNH QUẢN LÝ (ADMIN FRONTEND)

1. **Màn hình Quản lý Hạng phòng (`HangPhongModal.tsx`)**:
   * **Mã Hạng**: `VGV` và `VBF`.
   * **Tên Hạng**: `Pool Villa Garden View` và `Pool Villa Beachfront`.
   * **Diện tích**: `340 m²`.
   * **Sức chứa**: `6 Người lớn + 3 Trẻ em`.
   * **Mô tả cấu trúc**: `2 Tầng, Hồ bơi riêng, 1 Phòng khách, 1 Phòng ăn, 3 Phòng ngủ (1 Master + 2 King)`.
2. **Màn hình Quản lý Phòng vật lý (`PhongModal.tsx`)**:
   * **Số/Mã căn Villa**: Ô nhập dạng text chấp nhận mã `VGV-1` $\rightarrow$ `VGV-20` và `VBF-1` $\rightarrow$ `VBF-20`.
3. **Màn hình Booking & Lễ tân Check-in (`CheckInDrawer.tsx` & `DatPhongTaiQuayPage.tsx`)**:
   * Khi khách tìm phòng đoàn đông (6 người lớn), hệ thống sẽ lọc và hiển thị danh sách Villa `VGV` / `VBF` với danh sách căn gợi ý xếp Villa chính xác.
