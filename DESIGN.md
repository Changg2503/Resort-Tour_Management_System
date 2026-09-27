# FRONT-END DESIGN SPECIFICATION — PhucNguyen Luxury Resort & Tour Hub

_(Vinpearl-Inspired Luxury Editorial Design System)_

> **Design specification and UI engineering guidelines for AI agents and developers** when implementing new screens or modifying existing interfaces.
> All metrics, color tokens, typography scales, and layout patterns below reflect the production design system declared in `frontend/src/index.css` and existing components in `frontend/src/`.
> When generating or refactoring UI components, **strictly adhere to the design tokens and rules defined in this document**. Do not invent arbitrary colors, unapproved font families, large pill rounded corners, or untranslated UI copy.

---

## 0. Mandatory Rules for AI & Engineers (Read First)

1. **Tech Stack**: **React 19 + TypeScript + Vite + Tailwind CSS v4**
   - Design tokens are configured via `@theme` in `src/index.css`. There is **NO** `tailwind.config.js`.
2. **Dual Luxury Typography**:
   - **Serif Display & Headings**: `"EB Garamond", Georgia, "Times New Roman", serif` (`--font-serif`). Used for all public headings (`h1`, `h2`, `h3`), `.font-display`, `.btn-cta`, `.btn-ghost-light`, and `.link-explore`.
   - **Sans Body & UI Elements**: `"Google Sans Flex", "Be Vietnam Pro", ui-sans-serif, system-ui, sans-serif` (`--font-sans`). Used for body copy, form fields, badges, data tables, and admin controls.
3. **Architectural Minimal Border Radius (Vinpearl Aesthetic)**:
   - Near-square corners with subtle refinement: `--radius-sm: 2px`, `--radius-md: 2px`, `--radius-lg: 3px`, `--radius-xl: 4px`, `--radius-2xl: 4px`, `--radius-3xl: 6px`.
   - **DO NOT** use large bubbly corners like `rounded-2xl` or `rounded-3xl` for high-end resort presentation unless explicitly required for circular tags/avatars (`rounded-full`).
4. **Mandatory 100% Accented Vietnamese UI (Tiếng Việt có dấu)**:
   - **Every single user-facing string** must be grammatically correct, accented Vietnamese.
   - Strictly prohibit unaccented Vietnamese (e.g., `Dat ban`, `Dang nhap`, `Xac nhan` are FORBIDDEN; must be `Đặt bàn`, `Đăng nhập`, `Xác nhận`).
   - English is forbidden on public & admin UI unless it is an international proper noun (e.g., `Wi-Fi`, `SSE`, `QR Code`, `Michelin`).
5. **Two-Tiered Navigation & Transparent Hero Header**:
   - Top Tier: Hotline, direct booking trigger, and user account menu / auth trigger.
   - Bottom Tier: Main navigation links (Phòng nghỉ, Nhà hàng & Bếp, Tour & Hải trình, Về chúng tôi, Tra cứu...).
   - Transparent with white text overlaying the hero section; turns into frosted white background (`bg-white/95 backdrop-blur-md shadow-sm`) with dark text upon scrolling.
   - `UserDropdownMenu` must support `transparent?: boolean` prop to adapt contrast automatically.
6. **Strict Service Layering**:
   - API calls must go through `src/services/*Service.ts` via `http.ts` and `unwrap()`. Never invoke `axios` directly in pages or components.
7. **Routing & Constants**:
   - Use `react-router-dom` v7. Route paths MUST be imported from `src/configs/path.ts` (`PATH.*`). Never hard-code URL string literals.
   - Resort branding name: always import and use `RESORT_NAME` (`Phúc Nguyên Luxury Resort`) from `src/lib/constants.ts`.
8. **Toast Notifications**:
   - `import { toast } from 'sonner'` → `toast.success(...)`, `toast.error(getErrorMessage(err))`.

---

## 1. Design Tokens & Palette

### 1.1 Brand Color Palette (Declared in `@theme` of `index.css`)

| Palette Group                     | Tailwind Token | HEX       | Role & Usage                                                                                |
| --------------------------------- | -------------- | --------- | ------------------------------------------------------------------------------------------- |
| **Navy** _(Chiều sâu nghỉ dưỡng)_ | `navy-950`     | `#0e1230` | Nền tối sâu nhất: Footer, hero gradient overlay, modal backdrop                             |
|                                   | `navy-900`     | `#151b40` | **Navy Vinpearl chủ đạo**: Nền section tối, sidebar admin, header phụ, nút `dark`           |
|                                   | `navy-800`     | `#1f2757` | Hover cho `navy-900`, card tối trong khu vực ẩm thực                                        |
|                                   | `navy-700`     | `#2b346c` | Đường phân cách nền tối, viền thứ cấp                                                       |
| **Ink** _(Mực & Chữ trung tính)_  | `ink-900`      | `#212529` | Tiêu đề tương phản cao trên nền sáng, văn bản quan trọng                                    |
|                                   | `ink-800`      | `#343a40` | **Màu chữ chính (Body Text)** cho toàn bộ website                                           |
|                                   | `ink-600`      | `#616971` | Chữ phụ, mô tả ngắn, nhãn form, link chưa active                                            |
|                                   | `ink-500`      | `#6c757d` | Văn bản bổ trợ, metadata ngày giờ                                                           |
|                                   | `ink-400`      | `#898994` | Văn bản mờ / muted text, placeholder input, icon thứ cấp                                    |
| **Gold** _(Cam nhấn Vinpearl)_    | `gold-800`     | `#8f5510` | Chữ cam đậm trên nền cực sáng, viền tương phản cao                                          |
|                                   | `gold-700`     | `#b86f16` | Giá tiền trên nền sáng, hover text liên kết                                                 |
|                                   | `gold-600`     | `#d07f22` | `.eyebrow` text, tiêu đề phụ, hover cho nút CTA                                             |
|                                   | `gold-500`     | `#e8952f` | **Màu cam thương hiệu (Signature Orange)**: Nút CTA chính, link `.link-explore`, focus ring |
|                                   | `gold-400`     | `#eeab57` | Hover nút phụ, text cam sáng trên nền tối                                                   |
|                                   | `gold-300`     | `#f5cb93` | Viền nhấn nhẹ, separator màu kim loại                                                       |
|                                   | `gold-100`     | `#fdf0de` | Nền badge vàng cam, chip lọc active, thông báo nhẹ                                          |
| **Cream** _(Nền kem nghỉ dưỡng)_  | `cream-50`     | `#fbf8f2` | **Nền trang nghỉ dưỡng (Body Background)**, section xen kẽ                                  |
|                                   | `cream-100`    | `#f6f1e7` | Nền section thứ hai, nền admin content, card nền sáng                                       |
|                                   | `cream-200`    | `#efe8da` | Viền card mềm, phân cách dòng nhẹ nhàng                                                     |
|                                   | `cream-300`    | `#e2d9c6` | **Viền input chuẩn**, viền dropdown menu, border thẻ card                                   |

**Semantic Status Colors**:

- Success: `emerald-500` / `emerald-600`
- Error / Destructive: `red-500` / `red-600`
- Warning: `amber-500` / `amber-600`
- Info: `sky-500` / `sky-600`
- Neutral: `white` (`#ffffff`)

---

### 1.2 Color Proportion Rule (60 – 30 – 10)

```
┌─────────────────────────────────────────────────────────────┐
│ 60% Nền: Nền kem tự nhiên (#FBF8F2) + Trắng tinh khiết      │
├──────────────────────────────────────────┬──────────────────┤
│ 30% Cấu trúc: Navy (#151B40) + Ink (#343A40)│ 10% Điểm nhấn:   │
│ (Tiêu đề, Footer, Admin Sidebar, Chữ chính)│ Cam (#E8952F)    │
└──────────────────────────────────────────┴──────────────────┘
```

- **Rhythm trang công cộng**:
  `Hero (Ảnh tối + Navy overlay)` → `Tìm kiếm (Trắng/Kem nổi)` → `Section Phòng (Nền trắng/Cream-50)` → `Ẩm thực & Bếp (Nền Cream-100 hoặc Navy-900)` → `Tour biển (Nền Cream-50)` → `Cam kết pháp lý & Đánh giá (Nền trắng)` → `Footer (Navy-950)`.
- **CTA Restraint**: Mỗi vùng nhìn chỉ có **duy nhất 1 nút CTA chính màu cam (`.btn-cta` hoặc `bg-gold-500`)**; hành động phụ phải dùng `.btn-ghost-light`, `variant="outline"`, hoặc `variant="dark"`.

---

### 1.3 Typography System

#### Phân chia vai trò 2 bộ font:

1. **EB Garamond (`--font-serif`)**:
   - Toàn bộ tiêu đề công cộng `h1`, `h2`, `h3` (thông qua `.site-public :is(h1,h2,h3)`).
   - Nút đặt chỗ mang tính biên tập `.btn-cta`, `.btn-ghost-light`.
   - Link điều hướng khám phá `.link-explore`.
   - Tên khách hàng / user name trong `UserDropdownMenu`.
2. **Google Sans Flex / Be Vietnam Pro (`--font-sans`)**:
   - Thân bài, đoạn văn miêu tả (`text-sm`, `text-base`).
   - Nhãn form, ô input, nút lọc, thông tin phụ, badge.
   - Bảng điều khiển quản trị (Admin Dashboard & Data Tables).

#### Thang cỡ chữ chuẩn:

| Token Tailwind | Kích thước | Line Height | Ứng dụng                                                  |
| -------------- | ---------- | ----------- | --------------------------------------------------------- |
| `text-[10px]`  | 10px       | 14px        | Subtitle logo, nhãn phụ cực nhỏ                           |
| `text-[11px]`  | 11px       | 16px        | Badges, tags ảnh, tiêu đề cột bảng (`thead`)              |
| `text-xs`      | 12px       | 16px        | `.eyebrow`, nhãn input form, gợi ý phụ                    |
| `text-sm`      | 14px       | 20px        | **Mặc định toàn bộ UI body**, link navbar, ô bảng dữ liệu |
| `text-base`    | 16px       | 24px        | Đoạn văn mở đầu section, nút bấm kích thước lớn           |
| `text-lg`      | 18px       | 28px        | Tiêu đề card, tiêu đề modal, liên kết `.link-explore`     |
| `text-xl`      | 20px       | 28px        | Giá phòng trên RoomCard, tiêu đề card lớn                 |
| `text-2xl`     | 24px       | 32px        | Tiêu đề màn hình Admin, H2 trong modal                    |
| `text-3xl`     | 30px       | 36px        | H2 section trên mobile, tiêu đề AuthShell                 |
| `text-4xl`     | 36px       | 40px        | H2 section trên tablet/desktop, H1 hero trên mobile       |
| `text-5xl`     | 48px       | 1.15        | H1 hero trên tablet, H1 banner trang danh mục             |
| `text-7xl`     | 72px       | 1.08        | H1 hero trên desktop (`lg:text-7xl`)                      |

---

### 1.4 Border Radius & Shadows (Architectural Aesthetic)

Khác biệt cốt lõi của phong cách Vinpearl là **góc bo tối giản, sắc cạnh kiến trúc**, không dùng bo tròn bóng bóng kiểu ứng dụng di động:

```css
/* Khai báo trong index.css */
--radius-sm: 2px;
--radius-md: 2px;
--radius-lg: 3px;
--radius-xl: 4px;
--radius-2xl: 4px;
--radius-3xl: 6px;
```

| Class Tailwind               | Giá trị thực tế | Ứng dụng chuẩn                                                   |
| ---------------------------- | --------------- | ---------------------------------------------------------------- |
| `rounded-xs` / `rounded-sm`  | 2px             | Badge, tag tiện nghi, viền ô nhập liệu                           |
| `rounded-md` / `rounded-lg`  | 3px             | Nút bấm, dropdown menu, avatar nhỏ                               |
| `rounded-xl` / `rounded-2xl` | 4px             | Thẻ Card phòng, modal popup, thanh tìm kiếm                      |
| `rounded-3xl`                | 6px             | Container lớn, banner nổi bật                                    |
| `rounded-full`               | 9999px          | Ảnh đại diện tròn (Avatar), chấm chỉ báo trạng thái (Status dot) |

#### Shadows:

- `--shadow-card: 0 12px 32px -16px rgb(21 27 64 / 0.22)` → Dành cho card phòng, card tour, form nổi trên hero.
- `--shadow-soft: 0 2px 12px -4px rgb(21 27 64 / 0.12)` → Dành cho thanh điều hướng, bảng quản trị, input focus.

---

## 2. Component Utilities & Design Patterns

### 2.1 Utility Classes trong `src/index.css`

```css
/* 1. Nhãn định danh nhỏ in hoa giãn chữ */
.eyebrow {
  @apply text-gold-600 text-xs font-semibold tracking-[0.22em] uppercase;
}

/* 2. Container chiều rộng trang chuẩn tạp chí nghỉ dưỡng */
.container-page {
  @apply mx-auto w-full max-w-[1200px] px-4 sm:px-6 lg:px-8;
}

/* 3. Liên kết kiểu "Khám phá →" màu cam font serif */
.link-explore {
  @apply inline-flex items-center gap-2 font-serif text-lg font-semibold text-gold-500 transition-all hover:gap-3 hover:text-gold-600;
}

/* 4. Nút bấm CTA phong cách Vinpearl */
.btn-cta {
  @apply inline-flex items-center justify-center gap-2 bg-gold-500 px-7 py-3 font-serif text-base font-semibold text-white transition hover:bg-gold-600;
}

/* 5. Nút bấm viền trắng trên nền ảnh tối */
.btn-ghost-light {
  @apply inline-flex items-center justify-center gap-2 border border-white px-7 py-3 font-serif text-lg font-semibold text-white transition hover:bg-white hover:text-navy-900;
}
```

---

### 2.2 Header Hai Tầng & UserDropdownMenu

Header của hệ thống tuân thủ cấu trúc 2 tầng đặc trưng của các tập đoàn resort 5 sao:

1. **Tầng trên (Utility Bar)**:
   - Hotline hỗ trợ: `1900 232389` kèm icon điện thoại mạ kim loại.
   - Nút hành động nhanh (Đăng nhập / Đăng ký hoặc `UserDropdownMenu`).
2. **Tầng dưới (Primary Navigation)**:
   - Logo thương hiệu `Phúc Nguyên Luxury Resort` (chữ lồng vàng cam + tên font serif).
   - Menu chính: Phòng nghỉ, Nhà hàng & Ẩm thực, Tour & Trải nghiệm, Về chúng tôi, Tra cứu đơn.
   - Nút "Đặt Ngay" (`.btn-cta`).
3. **Cơ chế Trong suốt (Transparent) & Cuộn**:
   - Khi ở đỉnh trang Hero: Nền trong suốt (`transparent`), chữ trắng, viền phân cách mờ `border-white/15`.
   - Khi cuộn xuống (`scrollY > 30`): Chuyển thành `bg-white/95 backdrop-blur-md shadow-sm`, chữ chuyển sang `navy-900` / `ink-800`.
4. **UserDropdownMenu Specification**:
   - Nhận prop `transparent?: boolean` để hiển thị nút mở menu hài hòa với trạng thái header.
   - Menu dropdown: Nền trắng `bg-white`, viền `border border-cream-300`, bóng `--shadow-card`, bo góc `rounded-xs` (2px).
   - Phần header dropdown hiển thị: Họ tên font serif `font-serif font-bold text-navy-900`, email `text-xs text-ink-500`, badge nhân viên nếu có (`border border-gold-300 bg-gold-100 text-gold-800`).
   - Các mục hành động: Thông tin cá nhân, Lịch sử đặt phòng, Quản trị hệ thống (nếu là Staff), Đăng xuất.
   - Bắt sự kiện bàn phím phím `Escape` và click bên ngoài để đóng menu an toàn.

---

### 2.3 RoomCard & Content Cards Specification

Mỗi thẻ hiển thị phòng nghỉ (`RoomCard.tsx`) phải toát lên sự sang trọng và thông tin mạch lạc:

- **Tỉ lệ ảnh**: `aspect-[4/3]` hoặc `aspect-[16/10]`, phủ ảnh chụp thực tế có độ phân giải cao.
- **Hiệu ứng hover**: `group-hover:scale-105 transition-transform duration-500 ease-out`.
- **Hộp nội dung**: Nền trắng, viền `border border-cream-200`, bo góc kiến trúc `rounded-sm`.
- **Tiêu đề**: Font serif `font-serif text-xl font-bold text-navy-900 hover:text-gold-600 transition-colors`.
- **Thông số tiện ích**: Diện tích (`m²`), số khách tối đa, hướng nhìn (Hướng biển, Hướng vườn).
- **Giá niêm yết**: Định dạng `formatVnd(price)` + kèm hậu tố `/ đêm`, màu cam `text-gold-700 font-extrabold`.

---

## 3. Strict Localization Rules (100% Tiếng Việt có dấu)

Mọi văn bản hiển thị trên giao diện người dùng bắt buộc phải dùng **tiếng Việt có dấu chính xác 100%**. Dưới đây là từ điển thuật ngữ chuẩn của dự án:

| Thuật ngữ nghiệp vụ   | Tiếng Việt có dấu chuẩn          | Cấm sử dụng                      |
| --------------------- | -------------------------------- | -------------------------------- |
| Reservation / Booking | Đặt phòng / Đơn đặt phòng        | Dat phong / Book phong           |
| Table Reservation     | Đặt bàn nhà hàng / ẩm thực       | Dat ban / Book ban               |
| Walk-in Guest         | Khách vãng lai                   | Walk in / Khach vang lai         |
| Check-in / Check-out  | Nhận phòng / Trả phòng           | Check in / Check out (ở nút bấm) |
| Room Type / Category  | Hạng phòng                       | Hang phong                       |
| Physical Room         | Phòng vật lý                     | Phong vat ly                     |
| Kitchen & Restaurant  | Bếp & Nhà hàng                   | Bep / Kitchen                    |
| Billing / Folio       | Thanh toán F&B / Hóa đơn dịch vụ | Billing / Folio                  |
| Active Status         | Đang hoạt động                   | Active / Hoat dong               |
| Cancelled Status      | Đã hủy                           | Cancelled / Da huy               |
| Pending Status        | Chờ xác nhận                     | Pending / Cho                    |
| Admin / Receptionist  | Quản trị viên / Lễ tân           | Admin / Letan                    |
| Tour / Cruise         | Tour du lịch & Hải trình         | Tour / Cruise                    |
| Price per night       | Giá mỗi đêm                      | Price/night                      |

---

## 4. Verification & Testing Checklist

Trước khi hoàn thành bất kỳ tính năng UI nào, AI và Developer phải tự kiểm tra danh sách này:

- [ ] Đã kiểm tra không còn từ ngữ tiếng Anh chưa dịch hoặc tiếng Việt không dấu.
- [ ] Tiêu đề sử dụng đúng font Serif (`EB Garamond`) thông qua class hoặc thẻ chuẩn.
- [ ] Nút bấm và card dùng góc bo kiến trúc tối giản (2px - 4px), không dùng bo tròn bóng bóng.
- [ ] Màu cam nhấn dùng đúng token `gold-500: #e8952f` (Vinpearl orange).
- [ ] Chữ body dùng đúng token `ink-800: #343a40`.
- [ ] Header hỗ trợ cả 2 trạng thái: trong suốt trên ảnh bìa và trắng đục khi cuộn.
- [ ] UserDropdownMenu hiển thị ăn khớp với trạng thái header và đóng mở mượt mà.
- [ ] Chạy lệnh `npx tsc --noEmit` trong thư mục `05_Development/frontend` không sinh lỗi biên dịch.
