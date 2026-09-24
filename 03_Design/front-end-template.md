# HƯỚNG DẪN THIẾT KẾ FRONT-END — PhucNguyen Luxury Resort & Tour Hub
*(Hệ thống thiết kế phong cách nghỉ dưỡng thượng lưu Vinpearl)*

> **Tài liệu hướng dẫn đặc tả giao diện và chuẩn lập trình UI dành cho AI và Lập trình viên.**
> Mọi thông số, bảng màu token, quy tắc font chữ và cấu trúc layout bên dưới được trích xuất trực tiếp từ mã nguồn thực tế tại `05_Development/frontend/src/index.css` và hệ thống component hiện có.
> Khi lập trình giao diện mới hoặc chỉnh sửa giao diện cũ, **bắt buộc tuân thủ 100% các quy định trong tài liệu này**. Tuyệt đối không tự ý thêm mã màu tùy tiện, không dùng font chữ ngoài hệ thống, không dùng bo góc tròn trịa kiểu ứng dụng di động và không viết tiếng Việt không dấu.

---

## 0. Quy Tắc Bắt Buộc (Đọc Kỹ Trước Khi Code)

1. **Công Nghệ Cốt Lõi**:
   - **React 19 + TypeScript + Vite + Tailwind CSS v4**.
   - Design tokens được khai báo tập trung trong khối `@theme` của file `src/index.css` (Dự án **KHÔNG** sử dụng `tailwind.config.js`).
2. **Hệ Thống Phông Chữ Kép (Dual Typography)**:
   - **Serif Tiêu Đề**: `"EB Garamond", Georgia, "Times New Roman", serif` (`--font-serif`).
     - Tự động áp dụng cho mọi thẻ tiêu đề công cộng `h1`, `h2`, `h3` (thông qua selector `.site-public :is(h1, h2, h3)`).
     - Áp dụng cho các class: `.font-display`, `.btn-cta`, `.btn-ghost-light`, `.link-explore` và tên người dùng trong menu.
   - **Sans Thân Bài & Điều Khiển**: `"Google Sans Flex", "Be Vietnam Pro", ui-sans-serif, system-ui, sans-serif` (`--font-sans`).
     - Áp dụng cho nội dung văn bản, ô nhập liệu form, nhãn thuộc tính, bảng biểu quản trị, số liệu thống kê.
3. **Góc Bo Kiến Trúc Tối Giản (Vinpearl Minimal Radius)**:
   - Toàn bộ website sử dụng phong cách góc bo gần như vuông, thanh lịch và sắc cạnh:
     - `--radius-sm: 2px`
     - `--radius-md: 2px`
     - `--radius-lg: 3px`
     - `--radius-xl: 4px`
     - `--radius-2xl: 4px`
     - `--radius-3xl: 6px`
   - **Nghiêm cấm** sử dụng bo góc lớn tròn ủng (`rounded-2xl`, `rounded-3xl` cũ) cho các khối card nghỉ dưỡng cao cấp. Chỉ dùng `rounded-full` cho ảnh đại diện hình tròn hoặc chấm trạng thái.
4. **Quy Định 100% Tiếng Việt Có Dấu**:
   - Toàn bộ giao diện người dùng (từ trang chủ, danh sách phòng, đặt bàn nhà hàng, đến bảng điều khiển admin) bắt buộc phải hiển thị **tiếng Việt có dấu chính xác 100%**.
   - Nghiêm cấm viết tiếng Việt không dấu (ví dụ: cấm `Dang nhap`, `Dat ban`, `Xac nhan`, `So luong` -> bắt buộc phải là `Đăng nhập`, `Đặt bàn`, `Xác nhận`, `Số lượng`).
5. **Header Hai Tầng & UserDropdownMenu**:
   - Header có 2 tầng: tầng trên chứa hotline `1900 232389` và tài khoản; tầng dưới chứa menu điều hướng chính và nút đặt phòng nhanh.
   - Khi ở đầu trang bìa (Hero): nền trong suốt (`transparent`), chữ trắng.
   - Khi cuộn trang (`scrollY > 30`): chuyển sang nền trắng đục mờ ảo (`bg-white/95 backdrop-blur-md shadow-sm`), chữ chuyển sang màu xanh navy và đen mực.
   - `UserDropdownMenu` phải nhận prop `transparent?: boolean` để hiển thị tương thích hoàn hảo.
6. **Chuẩn Gọi API**:
   - Chỉ gọi API thông qua các service trong `src/services/*Service.ts` (kết hợp `http.ts` và hàm `unwrap()`). Không gọi `axios` trực tiếp trong component hoặc page.
7. **Thông Báo Người Dùng**:
   - Sử dụng thư viện `sonner`: `import { toast } from 'sonner'` → `toast.success(...)`, `toast.error(getErrorMessage(err))`.

---

## 1. Bảng Màu & Tokens Chuẩn (Declared in `index.css`)

### 1.1 Bảng Màu Nhận Diện Thương Hiệu

| Nhóm Màu | Token Tailwind | Mã HEX | Mục Đích Sử Dụng |
|---|---|---|---|
| **Navy** *(Xanh biển sâu thượng lưu)* | `navy-950` | `#0e1230` | Nền chân trang (Footer), gradient phủ ảnh bìa Hero, lớp phủ nền modal |
| | `navy-900` | `#151b40` | **Màu xanh biểu tượng Vinpearl**: Nền thanh quản trị admin, tiêu đề lớn, nút `dark` |
| | `navy-800` | `#1f2757` | Trạng thái hover cho `navy-900`, nền card trong section ẩm thực tối |
| | `navy-700` | `#2b346c` | Đường phân cách nền tối, viền thứ cấp |
| **Ink** *(Mực & Chữ sắc nét)* | `ink-900` | `#212529` | Tiêu đề tương phản cao trên nền sáng |
| | `ink-800` | `#343a40` | **Màu chữ chính của toàn bộ giao diện (Body)** |
| | `ink-600` | `#616971` | Chữ phụ, đoạn văn mô tả ngắn, nhãn trường nhập liệu |
| | `ink-500` | `#6c757d` | Văn bản bổ trợ, thông số ngày tháng |
| | `ink-400` | `#898994` | Văn bản mờ, placeholder trong ô input, icon thứ cấp |
| **Gold** *(Cam nhấn Vinpearl)* | `gold-800` | `#8f5510` | Chữ cam đậm nét trên nền cực sáng, viền nhấn mạnh |
| | `gold-700` | `#b86f16` | Hiển thị giá tiền trên nền sáng, hover text liên kết |
| | `gold-600` | `#d07f22` | Nhãn `.eyebrow`, hover cho nút bấm cam chính |
| | `gold-500` | `#e8952f` | **Màu cam thương hiệu (Signature Orange)**: Nút CTA chính `.btn-cta`, link `.link-explore`, focus ring |
| | `gold-400` | `#eeab57` | Hover cho nút phụ, màu chữ cam nổi bật trên nền xanh tối |
| | `gold-300` | `#f5cb93` | Viền nhấn trang trí nhẹ |
| | `gold-100` | `#fdf0de` | Nền badge vàng cam, chip phân loại trạng thái |
| **Cream** *(Nền kem nghỉ dưỡng)* | `cream-50` | `#fbf8f2` | **Màu nền trang chủ đạo**, xen kẽ giữa các khối nội dung |
| | `cream-100` | `#f6f1e7` | Nền khối dịch vụ thứ cấp, nền nội dung admin, thead bảng |
| | `cream-200` | `#efe8da` | Viền thẻ mềm mại, vách ngăn cách hàng |
| | `cream-300` | `#e2d9c6` | **Viền ô nhập liệu chuẩn**, viền menu thả xuống |

### 1.2 Tỉ Lệ Phân Phối Màu (60 – 30 – 10)
- **60% Nền**: Trắng sáng (`white`) kết hợp Nền kem nghỉ dưỡng (`cream-50` / `cream-100`).
- **30% Khung sườn & Văn bản**: Xanh biển sâu (`navy-900` / `navy-950`) cho các khu vực trang trọng (Header, Footer, Admin, Tiêu đề) và Đen mực (`ink-800`) cho chữ chính.
- **10% Điểm nhấn**: Cam nhận diện (`gold-500: #e8952f`) dành riêng cho các hành động quan trọng nhất (Nút đặt phòng ngay, giá phòng, ngôi sao đánh giá, link khám phá).

---

## 2. Các Class Tiện Ích Đã Khai Báo (Components Utilities)

Khi dựng trang, hãy tận dụng các class tiện ích có sẵn trong `index.css`:

```css
/* 1. Nhãn định danh chữ in hoa giãn cách sang trọng */
.eyebrow {
  @apply text-gold-600 text-xs font-semibold tracking-[0.22em] uppercase;
}

/* 2. Container chiều rộng trang chuẩn tạp chí nghỉ dưỡng 1200px */
.container-page {
  @apply mx-auto w-full max-w-[1200px] px-4 sm:px-6 lg:px-8;
}

/* 3. Liên kết dạng "Khám phá →" màu cam font serif */
.link-explore {
  @apply inline-flex items-center gap-2 font-serif text-lg font-semibold text-gold-500 transition-all hover:gap-3 hover:text-gold-600;
}

/* 4. Nút bấm Đặt chỗ phong cách Vinpearl */
.btn-cta {
  @apply inline-flex items-center justify-center gap-2 bg-gold-500 px-7 py-3 font-serif text-base font-semibold text-white transition hover:bg-gold-600;
}

/* 5. Nút bấm viền trắng tinh tế trên nền ảnh tối */
.btn-ghost-light {
  @apply inline-flex items-center justify-center gap-2 border border-white px-7 py-3 font-serif text-lg font-semibold text-white transition hover:bg-white hover:text-navy-900;
}
```

---

## 3. Mẫu Cấu Trúc Khối Giao Diện Điển Hình

### 3.1 Khối Tiêu Đề Section (Section Heading)

```tsx
<div className="text-center max-w-2xl mx-auto mb-12">
  <p className="eyebrow mb-2">Đẳng Cấp Thượng Lưu</p>
  <h2 className="text-3xl sm:text-4xl font-serif text-navy-900 leading-tight">
    Không Gian Nghỉ Dưỡng Sang Trọng
  </h2>
  <p className="mt-3 text-sm text-ink-600 leading-relaxed">
    Mỗi phòng nghỉ đều là một tác phẩm kiến trúc hòa mình cùng thiên nhiên biển cả.
  </p>
</div>
```

### 3.2 Khối Thẻ Phòng Nghỉ (Room Card)

```tsx
<div className="group rounded-xs border border-cream-200 bg-white overflow-hidden shadow-soft hover:shadow-card transition-all duration-300">
  <div className="relative aspect-[4/3] overflow-hidden">
    <img
      src={roomImage}
      alt={roomName}
      className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-105"
    />
    <span className="absolute top-3 left-3 rounded-xs bg-navy-900/80 px-2.5 py-1 text-[11px] font-semibold text-gold-400 backdrop-blur-xs">
      Hướng Biển
    </span>
  </div>

  <div className="p-5">
    <h3 className="font-serif text-xl font-bold text-navy-900 hover:text-gold-600 transition-colors">
      {roomName}
    </h3>
    <p className="mt-2 text-xs text-ink-500 line-clamp-2 leading-relaxed">
      {roomDescription}
    </p>

    <div className="mt-4 flex items-center justify-between border-t border-cream-200 pt-4">
      <div>
        <span className="text-xs text-ink-400">Giá chỉ từ</span>
        <div className="text-lg font-bold text-gold-700">
          {formatVnd(price)} <span className="text-xs font-normal text-ink-400">/ đêm</span>
        </div>
      </div>
      <Link to={`/rooms/${roomId}`} className="link-explore text-sm font-semibold">
        Xem chi tiết →
      </Link>
    </div>
  </div>
</div>
```

### 3.3 Menu Người Dùng Đồng Bộ (UserDropdownMenu)

```tsx
<UserDropdownMenu transparent={isHeroHeader} />
```
- Khi mở, dropdown có nền trắng `bg-white`, góc bo nhẹ `rounded-xs` (2px), bóng `--shadow-card`, viền `border-cream-300`.
- Hiển thị tên người dùng font serif `font-serif font-bold text-navy-900`, vai trò bằng tiếng Việt (`Quản trị viên`, `Lễ tân`, `Bếp & Nhà hàng`, `Khách hàng`), và hỗ trợ phím bấm Escape để đóng menu nhanh.

---

## 4. Từ Điển Thuật Ngữ Nghiệp Vụ (Bắt Buộc Dùng Tiếng Việt Có Dấu)

| Thuật ngữ tiếng Anh | Tiếng Việt chuẩn của dự án | Ví dụ câu hiển thị |
|---|---|---|
| Dashboard | Bảng Điều Khiển Tổng Quan | Bảng điều khiển vận hành resort |
| Room Categories | Hạng Phòng Nghỉ | Quản lý danh sách hạng phòng |
| Physical Rooms | Danh Sách Phòng Vật Lý | Cập nhật số phòng và tầng |
| Reservation / Booking | Đặt Phòng / Đơn Đặt Phòng | Xác nhận đơn đặt phòng thành công |
| Table Reservation | Đặt Bàn Nhà Hàng / Ẩm Thực | Đặt bàn trải nghiệm ẩm thực |
| Kitchen Orders | Phiếu Gọi Món Bếp & Nhà Hàng | Bếp tiếp nhận đơn chế biến |
| F&B Billing / Folio | Thanh Toán Hóa Đơn F&B | Lập hóa đơn và tính vào tiền phòng |
| Check-in / Check-out | Nhận Phòng / Trả Phòng | Thực hiện thủ tục nhận phòng |
| Walk-in Customer | Khách Vãng Lai | Xếp bàn cho khách vãng lai |
| Account Management | Quản Lý Tài Khoản Người Dùng | Tra cứu và phân quyền nhân viên |
| Data Deletion (NĐ 356) | Yêu Cầu Xóa Dữ Liệu (NĐ 356) | Tiếp nhận yêu cầu quyền riêng tư |
| Status: ACTIVE | Đang hoạt động | Trạng thái: Đang hoạt động |
| Status: CONFIRMED | Đã xác nhận | Đơn đặt bàn đã được xác nhận |
| Status: COMPLETED | Đã hoàn tất | Thủ tục trả phòng đã hoàn tất |
| Status: CANCELLED | Đã hủy | Yêu cầu đã hủy thành công |
