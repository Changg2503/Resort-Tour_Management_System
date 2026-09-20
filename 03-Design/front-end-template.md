# FRONT-END TEMPLATE — PhucNguyen Resort & Tour Hub

> Tài liệu đặc tả thiết kế (design spec) dành cho **AI / dev khác** khi viết thêm màn hình mới.
> Mọi con số bên dưới được trích **trực tiếp từ code hiện có** trong `frontend/src` (template gốc: Figma
> `join-truce-32939589.figma.site`). Khi tạo trang mới, **chỉ dùng token & pattern trong file này**,
> không tự thêm màu, font, bo góc hay khoảng cách khác.

---

## 0. Quy tắc bắt buộc cho AI (đọc trước)

1. Stack: **React 19 + TypeScript + Vite + Tailwind CSS v4** (token khai báo bằng `@theme` trong `src/index.css`, KHÔNG có `tailwind.config.js`).
2. Router: `react-router-dom` v7. Đường dẫn lấy từ `src/configs/path.ts` (`PATH.*`), không hard-code chuỗi.
3. Toast: `import { toast } from 'sonner'` → `toast.success(...)` / `toast.error(getErrorMessage(err))`.
4. Gọi API **chỉ** qua `src/services/*Service.ts` (dùng `http.ts` + `unwrap()`); không gọi axios trực tiếp trong page.
5. Ghép class bằng `classNames(...)` từ `src/lib/format.ts`.
6. Tái sử dụng component có sẵn: `Button`, `Badge`, `Input/Select/Textarea/Label`, `Modal`, `Pagination`, `Loading/EmptyState/Spinner`, `SectionHeading`, `RoomCard`.
7. Không dùng `antd` (đã bỏ), không dùng inline style, không dùng màu Tailwind mặc định ngoài danh sách ở mục 1.3.
8. Toàn bộ text hiển thị bằng **tiếng Việt**; tiền dùng `formatVnd()` → `"2.800.000 ₫"`; ngày dùng `formatDate()` / `formatDateTime()` (locale `vi-VN`).
9. Font chỉ có **Inter** (300–900), load từ Google Fonts trong `index.html`.

---

## 1. Design tokens

### 1.1 Bảng màu thương hiệu (khai báo trong `@theme`)

| Nhóm | Token Tailwind | HEX | Vai trò |
|---|---|---|---|
| Navy | `navy-950` | `#07111D` | Footer, overlay modal (`/60`), gradient hero |
| | `navy-900` | `#0D1B2A` | **Màu chữ chính**, nền section tối, sidebar admin, button `dark` |
| | `navy-800` | `#14263A` | Hover của `navy-900` |
| | `navy-700` | `#1C3349` | Dự phòng |
| Ink | `ink-900` | `#1A1A2E` | Nền card trên section tối (Dining) |
| | `ink-800` | `#2C2C4A` | Dự phòng |
| | `ink-600` | `#4A4A6A` | Chữ phụ đậm, label form, nav chưa active |
| | `ink-400` | `#6B6B8A` | **Chữ mô tả / muted**, header bảng, placeholder (`/70`) |
| Gold | `gold-700` | `#8D7226` | Giá tiền trên nền sáng, link active, hover text |
| | `gold-600` | `#A8892F` | Eyebrow (`.eyebrow`), subtitle logo |
| | `gold-500` | `#C9A84C` | **Màu nhấn chính**: button primary, active menu, ring focus, sao đánh giá |
| | `gold-400` | `#D9BC68` | Hover button primary, text vàng trên nền tối |
| | `gold-300` | `#E6D19A` | Dự phòng |
| Cream | `cream-50` | `#FAF7F2` | **Nền trang (body)**, header, footer modal |
| | `cream-100` | `#F5F2EC` | Nền section xen kẽ, nền admin, thead bảng, chip tiện nghi |
| | `cream-200` | `#F0EBE2` | Ring card, border chia dòng, divider |
| | `cream-300` | `#E2DBCD` | Border input, border nút phụ, ring testimonial |

Màu trạng thái (dùng mặc định Tailwind, CHỈ các màu này): `emerald` (thành công), `red` (lỗi/xoá), `amber` (cảnh báo), `sky` (thông tin), cộng `white`.

### 1.2 Tỉ lệ sử dụng màu (60 – 30 – 10)

| Tỉ lệ | Màu | Áp dụng |
|---|---|---|
| **~60%** | Cream (`cream-50/100`) + `white` | Nền trang, nền card, nền form |
| **~30%** | Navy (`navy-900/950`) + Ink | Chữ, section tối (Dining, CTA, Footer, banner trang), sidebar admin |
| **~10%** | Gold (`gold-500/600/700`) | CTA chính, giá tiền, eyebrow, trạng thái active, focus ring |

- Trang public: xen kẽ nền section theo nhịp **sáng → cream-100 → navy → sáng → cream-100 → navy** (xem mục 4.1).
- Mỗi màn hình chỉ nên có **1 button gold (primary)** nổi bật nhất; hành động phụ dùng `outline` / `dark` / `ghost`.

### 1.3 Độ trong suốt (opacity) chuẩn

| Mục đích | Giá trị |
|---|---|
| Chữ phụ trên nền tối | `text-cream-200/70` (mô tả), `/60` (footer text), `/50` (copyright), `/45` (sub nhỏ) |
| Chữ hero trên ảnh | `text-cream-200/85` |
| Gradient phủ ảnh hero | `from-navy-950/70 via-navy-950/45 to-navy-950/85` (trên → giữa → dưới) |
| Gradient phủ ảnh card tour | `from-navy-950/85 via-navy-950/10 to-transparent` (từ dưới lên) |
| Gradient AuthShell | `bg-gradient-to-br from-navy-950/85 to-navy-900/60` |
| Overlay modal | `bg-navy-950/60 backdrop-blur-sm` |
| Overlay sidebar mobile | `bg-navy-950/50` |
| Header khi cuộn | `bg-cream-50/95 backdrop-blur-md` |
| Ảnh nền banner trang con | `opacity-25` trên nền `navy-900` |
| Badge nền | `bg-{màu}-500/12` (hoặc `/15`) + `ring-{màu}-500/25` (hoặc `/30`) |
| Focus ring input | `ring-4 ring-gold-500/15` |
| Border trắng trên nền tối | `border-white/10` (divider), `/15` (nút), `/30`–`/40` (nút outline lớn) |
| Nút disabled | `opacity-55` |

### 1.4 Typography

Font: `Inter`. Thang cỡ chữ (Tailwind v4, 1rem = 16px):

| Class | px | Line-height | Dùng cho |
|---|---|---|---|
| `text-[10px]` | 10 | — | Subtitle logo sidebar |
| `text-[11px]` | 11 | — | Badge, tag ảnh, label bộ lọc, thead bảng |
| `text-xs` | 12 | 16 | Eyebrow, hint, label form, nút `sm` |
| `text-sm` | 14 | 20 | **Body mặc định của UI**, nav, input, ô bảng, nút `md` |
| `text-base` | 16 | 24 | Mô tả section, nút `lg` |
| `text-lg` | 18 | 28 | Tiêu đề card, tiêu đề modal, giá trên card tour |
| `text-xl` | 20 | 28 | Giá trên RoomCard |
| `text-2xl` | 24 | 32 | **H1 trang admin** |
| `text-3xl` | 30 | 36 | H2 section (mobile), H1 auth, số liệu StatCard, giá chi tiết |
| `text-4xl` | 36 | 40 | H2 section (≥640), H1 hero (mobile) |
| `text-[2.75rem]` | 44 | — | H2 section (≥1024) |
| `text-5xl` | 48 | 1 | H1 hero (≥640), H1 banner trang con |
| `text-7xl` | 72 | 1 | H1 hero (≥1024), `leading-[1.08]` |

Tỉ lệ phóng đại heading theo breakpoint:
- **H1 Hero**: `text-4xl sm:text-5xl lg:text-7xl` → 36 → 48 → 72px (≈ ×1.33 rồi ×1.5).
- **H2 Section**: `text-3xl sm:text-4xl lg:text-[2.75rem]` → 30 → 36 → 44px.
- **H1 trang admin**: cố định `text-2xl` (24px).

Độ đậm (weight):

| Weight | Class | Dùng cho |
|---|---|---|
| 900 | `font-black` | H1, H2, số liệu, **giá tiền**, chữ "P" logo, tag ảnh |
| 800 | `font-extrabold` | Tiêu đề card, modal, panel, tên logo |
| 700 | `font-bold` | Button, badge, label, eyebrow, thead |
| 600 | `font-semibold` | Nav link, chip, input của SearchBar, số trong bảng |
| 400 | (mặc định) | Đoạn văn mô tả |

Letter-spacing (giãn chữ in hoa):

| Class | Dùng cho |
|---|---|
| `tracking-[0.45em]` | Tagline hero `✦ LUXURY · HOSPITALITY · EXPERIENCE ✦` |
| `tracking-[0.35em]` | Tagline AuthShell |
| `tracking-[0.28em]` | Eyebrow CTA |
| `tracking-[0.25em]` | **Eyebrow chuẩn** (`.eyebrow`, `SectionHeading`) |
| `tracking-[0.2em]` | Tiêu đề cột footer |
| `tracking-[0.18em]` | Label bộ lọc / SearchBar |
| `tracking-wider` | Label form, thead, tên vai trò |
| `tracking-wide` | Badge |

Line-height đoạn văn: `leading-relaxed` (1.625) cho mọi mô tả dài; `leading-tight` cho khối tên + subtitle (logo, avatar).

### 1.5 Khoảng cách (spacing — bội số 4px)

| Token | px | Dùng cho |
|---|---|---|
| `gap-1` / `gap-1.5` | 4 / 6 | Nhóm badge, nút pagination, nút thao tác trong bảng |
| `gap-2` / `gap-3` | 8 / 12 | Icon + text, nhóm chip, nút trong modal footer |
| `gap-4` | 16 | Form grid, header flex, StatCard grid (admin) |
| `gap-5` | 20 | Grid card Features / Dining |
| `gap-6` | 24 | **Grid card chuẩn** (phòng, tour, review), grid 2 cột admin |
| `gap-8` | 32 | Menu nav desktop |
| `gap-10` | 40 | Grid trang chi tiết (ảnh ↔ thẻ đặt), grid footer |
| `space-y-6` | 24 | Khối dọc trang admin (list page) |
| `space-y-8` | 32 | Khối dọc Dashboard |

Nhịp dọc giữa các thành phần của 1 section:
`eyebrow` → **mt-3 (12px)** → `h2` → **mt-4 (16px)** → `mô tả` → **mt-12 (48px)** → `nội dung (grid)` → **mt-10 (40px)** → `nút "Xem tất cả"`.

Hero: `tagline` → mt-6 (24) → `h1` → mt-6 → `p` → mt-9 (36) → `nhóm CTA` → mt-16 (64) → `Cuộn xuống`.

### 1.6 Bo góc (border-radius)

| Class | px | Dùng cho |
|---|---|---|
| `rounded-md` | 6 | Chip tiện nghi nhỏ, tag món ăn |
| `rounded-lg` | 8 | Tag trên ảnh, nút pagination, nút thao tác trong bảng, icon button |
| `rounded-xl` | 12 | **Button, input, select**, thumbnail, menu sidebar |
| `rounded-2xl` | 16 | **Card, panel, form lọc, modal, bảng, EmptyState** |
| `rounded-full` | 9999 | Avatar, logo tròn, badge, spinner |

Quy tắc lồng: container ngoài `2xl` (16) → phần tử tương tác bên trong `xl` (12) → chip/tag `lg`/`md` (8/6). `--radius` gốc = `0.75rem`.

### 1.7 Đổ bóng & viền

| Token | Giá trị | Dùng cho |
|---|---|---|
| `shadow-soft` | `0 2px 10px -3px rgb(13 27 42 / .12)` | Card admin, form lọc, bảng, header khi cuộn, button primary |
| `shadow-card` | `0 10px 30px -12px rgb(13 27 42 / .18)` | Card public (phòng, tour), SearchBar, thẻ đặt phòng, ảnh chi tiết |
| `shadow-xl` | Tailwind | Trạng thái hover của card public |
| `shadow-2xl` | Tailwind | Modal |

Viền card luôn là **ring 1px** thay vì border: `ring-1 ring-cream-200` (hover → `ring-gold-400`; trên nền tối `ring-white/5` → hover `ring-gold-500/40`).

---

## 2. Layout & lưới

### 2.1 Breakpoints (Tailwind mặc định)

| Prefix | Min-width | Thay đổi chính |
|---|---|---|
| (none) | 0 | 1 cột, menu hamburger |
| `sm` | 640px | Grid card 2 cột, padding 24px |
| `md` | 768px | Hiện nav desktop, footer 2 cột |
| `lg` | 1024px | Grid card 3 cột, sidebar admin cố định, layout 2 cột chi tiết, padding 32px |
| `xl` | 1280px | StatCard 4 cột, panel admin 2 cột, bộ lọc 6 cột |

### 2.2 Container

```css
.container-page { @apply mx-auto w-full max-w-7xl px-4 sm:px-6 lg:px-8; }
```
- Chiều rộng tối đa **1280px**; padding ngang **16 → 24 → 32px**.
- Nội dung chữ căn giữa bị giới hạn: tiêu đề section `max-w-2xl` (672px), hero H1 `max-w-4xl` (896px), mô tả hero `max-w-2xl`, mô tả CTA/banner `max-w-xl` (576px), form auth `max-w-md` (448px).

### 2.3 Tỉ lệ cột (grid ratios)

| Màn hình | Class | Tỉ lệ | % xấp xỉ |
|---|---|---|---|
| Chi tiết phòng (ảnh+mô tả : thẻ đặt) | `lg:grid-cols-[1.5fr_1fr]` | **3 : 2** | 60% / 40% |
| Profile (thẻ info : form) | `lg:grid-cols-[1fr_1.4fr]` | **5 : 7** | ~42% / 58% |
| Tài khoản admin (tra cứu : form) | `lg:grid-cols-[1fr_1.3fr]` | **10 : 13** | ~43% / 57% |
| SearchBar homepage | `lg:grid-cols-[1fr_1fr_1fr_auto]` | 3 ô bằng nhau + nút tự co | — |
| Form thêm ảnh | `sm:grid-cols-[2fr_1fr_auto]` | 2 : 1 + nút | — |
| Auth (ảnh : form) | `lg:grid-cols-2` | **1 : 1** | 50/50 (ảnh ẩn < lg) |
| Card phòng / tour | `sm:grid-cols-2 lg:grid-cols-3` | 1 → 2 → 3 cột | — |
| Testimonials | `md:grid-cols-3` | 1 → 3 | — |
| Features | `sm:grid-cols-2` | 1 → 2 | — |
| Dining món | `md:grid-cols-2`; dịch vụ `sm:grid-cols-3` | — | — |
| Stats | `grid-cols-2 lg:grid-cols-4` | 2 → 4 | — |
| Footer | `md:grid-cols-2 lg:grid-cols-4` | brand + 3 cột link | — |
| Admin StatCard | `sm:grid-cols-2 xl:grid-cols-4` | — | — |
| Admin Panel | `xl:grid-cols-2` | 1 : 1 | — |
| Bộ lọc admin | `md:grid-cols-3 xl:grid-cols-6` | — | — |

Quy tắc chung: cột **nội dung chính luôn rộng hơn** (1.3–1.5fr), cột **hành động/tóm tắt** hẹp (1fr) và `lg:sticky lg:top-24 lg:self-start`.

### 2.4 Tỉ lệ khung ảnh (aspect ratio)

| Vị trí | Class | Tỉ lệ |
|---|---|---|
| Ảnh RoomCard / Tour card | `aspect-[4/3]` | **4 : 3** |
| Ảnh lớn trang chi tiết | `aspect-16/10` | **16 : 10** |
| Thumbnail gallery | `h-20 w-28` | 112×80px = **7 : 5** |
| Hero homepage | `min-h-[86vh]` | 86% chiều cao màn hình |
| Trang lỗi (403/404) | `min-h-[60vh]` | 60% chiều cao màn hình |
| Ảnh luôn | `object-cover w-full h-full` | — |

Ảnh card có hiệu ứng `transition duration-500 group-hover:scale-105` (phóng 5%).

### 2.5 Kích thước cố định

| Phần tử | Kích thước |
|---|---|
| Header public / header admin | `h-16` = **64px**, `sticky top-0 z-40` (admin `z-20`) |
| Sidebar admin | `w-64` = **256px**, nền `navy-900`; < lg trượt ra (`-translate-x-full`) |
| Logo tròn | `h-10 w-10` (40px); sidebar `h-9 w-9` (36px) |
| Avatar | `h-9 w-9` (36px) |
| Icon SVG | 16 (nhỏ), 20 (modal close), 22–24 (hamburger) |
| Spinner | `h-5 w-5` (mặc định), `h-7 w-7` (Loading), `h-4 w-4` (trong button) |
| Nút pagination | `min-w-9` (36px) |
| Bảng admin | `min-w-4xl` (896px) + `overflow-x-auto scroll-thin` |
| SearchBar đè lên hero | `-mt-16` (kéo lên **64px**) `relative z-10` |
| Thẻ sticky | `lg:top-24` (96px = header 64 + 32) |

### 2.6 Z-index

`z-10` SearchBar · `z-20` header admin · `z-30` overlay sidebar · `z-40` header public / sidebar · `z-50` modal.

---

## 3. Component chuẩn (copy đúng class)

### 3.1 Button — `components/ui/Button.tsx`

Base: `inline-flex items-center justify-center gap-2 rounded-xl font-bold transition-all duration-200 disabled:opacity-55 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-gold-500`

| Variant | Class | Khi nào dùng |
|---|---|---|
| `primary` (mặc định) | `bg-gold-500 text-navy-900 hover:bg-gold-400 shadow-soft` | CTA chính (Đặt phòng, Lưu, Thêm) |
| `dark` | `bg-navy-900 text-white hover:bg-navy-800` | Lọc, Đặt ngay trên header, hành động phụ mạnh |
| `outline` | `border-2 border-navy-900/20 text-navy-900 hover:border-gold-500 hover:text-gold-700 bg-white/70` | Hủy, Đăng nhập, hành động phụ |
| `ghost` | `text-navy-900 hover:bg-navy-900/5` | Hành động rất nhẹ |
| `danger` | `bg-red-600 text-white hover:bg-red-700` | Xoá (chỉ trong modal xác nhận) |

| Size | Padding | Font | Chiều cao ≈ |
|---|---|---|---|
| `sm` | `px-3 py-1.5` (12/6) | 12px | 30px |
| `md` | `px-5 py-2.5` (20/10) | 14px | 40px |
| `lg` | `px-7 py-3.5` (28/14) | 16px | 52px |

CTA lớn dạng `<Link>` trên hero/CTA: `rounded-xl px-8 py-3.5 text-sm font-bold` (32/14px).
Nút thao tác trong bảng: `rounded-lg border border-cream-300 px-2.5 py-1.5 text-xs font-bold text-ink-600 hover:border-gold-400 hover:text-navy-900` (nút xoá: `border-red-200 text-red-600 hover:bg-red-50`).

### 3.2 Input / Select / Textarea — `components/ui/Field.tsx`

```
w-full rounded-xl border border-cream-300 bg-white px-4 py-2.5 text-sm text-navy-900
placeholder:text-ink-400/70 transition focus:border-gold-500 focus:outline-none
focus:ring-4 focus:ring-gold-500/15 disabled:bg-cream-100 disabled:text-ink-400
```
- Chiều cao ≈ 42px (khớp button `md`).
- Có icon: icon `absolute left-3.5`, input `pl-10`.
- Lỗi: `border-red-400 focus:border-red-500 focus:ring-red-500/15` + `ErrorText` = `mt-1.5 text-xs font-medium text-red-600`.
- Label form: `mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink-600` (dấu `*` `text-red-500`).
- Label bộ lọc/SearchBar: `mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400`.
- Textarea: thêm `min-h-24 resize-y`.

### 3.3 Badge — `components/ui/Badge.tsx`

Base: `inline-flex items-center rounded-full px-2.5 py-1 text-[11px] font-bold uppercase tracking-wide ring-1 ring-inset`

| Tone | Class | Nghĩa |
|---|---|---|
| `gold` | `bg-gold-500/15 text-gold-700 ring-gold-500/30` | Mã, nổi bật, đã kiểm tra |
| `green` | `bg-emerald-500/12 text-emerald-700 ring-emerald-500/25` | Trống, đã dọn, đang hoạt động |
| `red` | `bg-red-500/12 text-red-700 ring-red-500/25` | Hỏng hóc, lỗi |
| `amber` | `bg-amber-500/15 text-amber-700 ring-amber-500/30` | Chưa dọn, chờ xử lý |
| `slate` | `bg-ink-400/12 text-ink-600 ring-ink-400/25` | Ngừng, không xác định |
| `blue` | `bg-sky-500/12 text-sky-700 ring-sky-500/25` | Đang ở, thông tin |

Enum mới → khai báo map `{ ENUM: { text, tone } }` giống `OCCUPANCY_LABEL`.

Tag trên ảnh (khác badge): `rounded-lg px-2.5 py-1 text-[11px] font-black uppercase` — vàng `bg-gold-500 text-navy-900` hoặc tối `bg-navy-900/85 text-gold-400 backdrop-blur-sm`; đặt `absolute left-3 top-3` / `right-3 top-3`.

### 3.4 Card

**Card public (RoomCard / Tour)**
```
article: group flex flex-col overflow-hidden rounded-2xl bg-white shadow-card ring-1 ring-cream-200
         transition-all duration-300 hover:-translate-y-1 hover:shadow-xl
ảnh:     relative aspect-[4/3] overflow-hidden bg-cream-200
thân:    flex flex-1 flex-col gap-3 p-5
footer:  mt-auto flex items-end justify-between gap-3 border-t border-cream-200 pt-4
         giá: text-xl font-black text-gold-700  +  "/đêm": text-xs text-ink-400
```
Hover nhấc lên **4px** (`-translate-y-1`), ảnh phóng **105%**.

**Card thông tin (Features)**: `rounded-2xl bg-white p-6 shadow-soft ring-1 ring-cream-200 transition hover:ring-gold-400` — icon `text-3xl` → mt-4 tiêu đề `text-base font-extrabold` → mt-2 mô tả `text-sm leading-relaxed text-ink-400`.

**Card trên nền tối (Dining)**: `rounded-2xl bg-ink-900 p-6 ring-1 ring-white/5 hover:ring-gold-500/40`.

**StatCard admin**: `rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200` (cảnh báo `ring-amber-200`, nguy hiểm `ring-red-200`) — label `text-xs font-bold uppercase tracking-wider text-ink-400` + icon `text-xl` → mt-3 số `text-3xl font-black text-navy-900` → mt-1 hint `text-xs text-ink-400`.

**Panel admin**: `rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200`; tiêu đề `text-base font-extrabold`, link phải `text-xs font-bold text-gold-700 hover:underline` "Xem tất cả →"; danh sách `divide-y divide-cream-200`, mỗi dòng `py-3`.

Padding card: **p-5 (20px)** cho card dày thông tin / admin, **p-6 (24px)** cho card thoáng / nền tối / thẻ đặt phòng.

### 3.5 Modal — `components/ui/Modal.tsx`

- Overlay: `fixed inset-0 z-50 flex items-start justify-center overflow-y-auto bg-navy-950/60 p-4 backdrop-blur-sm sm:p-8`
- Hộp: `animate-fade-up my-auto w-full rounded-2xl bg-white shadow-2xl`
- Size: `sm` = `max-w-md` (448px, xác nhận xoá) · `md` = `max-w-2xl` (672px, form) · `lg` = `max-w-4xl` (896px, bảng/ảnh)
- Header: `border-b border-cream-200 px-6 py-4`; title `text-lg font-extrabold`; subtitle `mt-0.5 text-sm text-ink-400`
- Body: `px-6 py-5`
- Footer: `flex justify-end gap-3 border-t border-cream-200 bg-cream-50 px-6 py-4 rounded-b-2xl` — thứ tự **[Hủy (outline)] [Hành động (primary/danger)]**
- Đóng bằng phím `Escape`, khoá scroll body.

### 3.6 Bảng dữ liệu admin

```
wrapper: overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200
scroll:  scroll-thin overflow-x-auto
table:   w-full min-w-4xl text-left text-sm
thead:   bg-cream-100 text-[11px] uppercase tracking-wider text-ink-400   (th: px-4 py-3 font-bold)
tbody:   divide-y divide-cream-200 ; tr: transition hover:bg-cream-50 ; td: px-4 py-3
cột chính: font-black text-navy-900 + dòng phụ text-xs text-ink-400 truncate
cột ngày:  whitespace-nowrap text-xs text-ink-400
cột thao tác: text-right, nhóm nút flex justify-end gap-1.5
phân trang: <div className="px-4 pb-4"><Pagination .../></div>
```

### 3.7 Pagination

- `page` **0-based** (khớp backend). Hiển thị tối đa **5 số trang**.
- Nút: `min-w-9 rounded-lg border px-3 py-1.5 text-sm font-semibold`; active `border-gold-500 bg-gold-500 text-navy-900`; thường `border-cream-300 bg-white text-ink-600 hover:border-gold-400`.
- Bên trái: "Hiển thị **a**–**b** trên **n** bản ghi".
- PAGE_SIZE: public grid = **9** (3×3), bảng admin = **10**, homepage = **3**.

### 3.8 Feedback

- `Loading`: `flex flex-col items-center gap-3 py-16 text-ink-400` + spinner `h-7 w-7 border-2 border-gold-500 border-t-transparent`.
- `EmptyState`: `rounded-2xl border border-dashed border-cream-300 bg-cream-50 py-16 text-center`, emoji `text-4xl` 🏝️, tiêu đề `text-base font-bold`, mô tả `max-w-sm text-sm text-ink-400`.
- Thứ tự render: `loading ? <Loading/> : rows.length === 0 ? <EmptyState/> : <nội dung/>`.

### 3.9 SectionHeading — `components/home/SectionHeading.tsx`

```
<div class="mx-auto max-w-2xl text-center">
  eyebrow: text-xs font-bold uppercase tracking-[0.25em] text-gold-500
  h2:      mt-3 text-3xl font-black sm:text-4xl lg:text-[2.75rem]  (text-navy-900 | light: text-white)
  p:       mt-4 text-base leading-relaxed  (text-ink-400 | light: text-cream-200/70)
</div>
```
Title viết **Hoa Chữ Cái Đầu Mỗi Từ** ("Phòng & Villa Cao Cấp"); eyebrow viết thường, CSS tự uppercase.

### 3.10 Logo

Vòng tròn `h-10 w-10 rounded-full` chữ "P" `text-lg font-black`:
- Trên nền sáng: `bg-navy-900 text-gold-500 ring-2 ring-gold-500/40`
- Trên nền tối: `bg-gold-500 text-navy-900`
Bên cạnh: "PhucNguyen" `text-base font-extrabold` + "Resort & Tour Hub" `text-[11px] font-semibold tracking-wide text-gold-600`. Tên resort lấy từ `RESORT_NAME` trong `constants/system.constant.ts`.

---

## 4. Bố cục trang (page templates)

### 4.1 Trang public — `PublicLayout` (Header sticky + `<main flex-1>` + Footer)

Homepage theo thứ tự, kèm nền và padding dọc:

| # | Section | Nền | Padding dọc | Grid |
|---|---|---|---|---|
| 1 | Hero | Ảnh + gradient navy | `min-h-[86vh]`, nội dung `py-24` | căn giữa |
| 2 | SearchBar | card trắng đè hero (`-mt-16`) | `p-5 sm:p-6` | `[1fr_1fr_1fr_auto]` |
| 3 | Stats | cream-50 | `py-16` (64px) | 2 → 4 |
| 4 | Rooms | cream-50 | `py-20` (80px) | 1 → 2 → 3 |
| 5 | Tours | `cream-100` | `py-20` | 1 → 2 → 3 |
| 6 | Dining | `navy-900` | `py-20` | 2 + 3 |
| 7 | Features | cream-50 | `py-20` | 1 → 2 |
| 8 | Testimonials | `cream-100` | `py-20` | 1 → 3 |
| 9 | CTA | `navy-900` | `py-20` | căn giữa |
| 10 | Footer | `navy-950` | `py-14` + thanh bản quyền `py-5` | 1 → 2 → 4 |

- Section chuẩn = **80px** trên/dưới (`py-20`). Section phụ (Stats) = **64px**.
- Section có `id` để nav anchor: `#search`, `#rooms`, `#tours`, `#dining`, `#about`.

**Trang con public (vd `/rooms`)**
1. Banner: `relative isolate overflow-hidden bg-navy-900 py-20` + ảnh `absolute inset-0 -z-10 object-cover opacity-25`; nội dung căn giữa: `.eyebrow` → `h1 mt-3 text-4xl sm:text-5xl font-black text-white` → `p mx-auto mt-4 max-w-xl text-cream-200/70`.
2. Nội dung: `container-page py-12` → form lọc (`mb-8 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 flex flex-wrap items-end gap-3`) → grid card → Pagination.

**Trang chi tiết (vd `/rooms/:id`)**
`container-page py-10` → breadcrumb `mb-6 text-sm text-ink-400` (dấu `/` `mx-2`, mục cuối `font-semibold text-navy-900`) → grid `gap-10 lg:grid-cols-[1.5fr_1fr]`:
- Trái: ảnh 16:10 `rounded-2xl shadow-card` → thumbnails `mt-3 flex gap-3` (active `ring-2 ring-gold-500`) → `mt-8` H1 `text-3xl sm:text-4xl font-black` → badge `mt-3 gap-2` → mô tả `mt-6 text-base leading-relaxed text-ink-600` → tiện nghi `mt-8`.
- Phải: `aside lg:sticky lg:top-24 lg:self-start` → card `rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200`: "Giá từ" → giá `text-3xl font-black text-gold-700` → `dl mt-6 space-y-3 border-t pt-5` (dòng `flex justify-between`, dt `text-ink-400`, dd `font-semibold text-navy-900`) → `Button size="lg" w-full` → ghi chú `mt-3 text-center text-xs text-ink-400`.

**Auth (`/login`, `/register`)** — `AuthShell`, không có Header/Footer:
`grid min-h-screen lg:grid-cols-2` → trái: ảnh + gradient, `p-12`, logo trên / slogan dưới (`justify-between`) → phải: `bg-cream-50 px-4 py-12 sm:px-8`, khối `max-w-md`: H1 `text-3xl font-black` → `mt-2 text-sm text-ink-400` → form `mt-8` → footer link `mt-8 text-center text-sm`.

### 4.2 Trang quản trị — `AdminLayout`

```
[Sidebar 256px navy-900] | [Header 64px trắng, border-b cream-300]
                         | [main: p-4 sm:p-6 lg:p-8, nền cream-100]
```
- Menu item: `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-semibold`; active `bg-gold-500 text-navy-900`; thường `text-cream-200/70 hover:bg-white/5 hover:text-white`. Icon là emoji.
- Sidebar: logo `h-16 px-5` → nav `mt-4 space-y-1 px-3` → đáy `absolute bottom-0 border-t border-white/10 p-4` "← Về trang khách".
- Header phải: tên `text-sm font-bold` + vai trò `text-[11px] uppercase tracking-wider text-gold-600` → avatar → nút Đăng xuất (`border-cream-300 hover:border-red-300 hover:text-red-600`).
- Thêm menu: bổ sung vào mảng `MENU` (`{ to, label, icon, adminOnly? }`) + route trong `App.tsx` + hằng số trong `PATH`.

**Khung một trang danh sách admin (CRUD) — dùng cho mọi màn mới**
```tsx
<div className="space-y-6">
  {/* 1. Tiêu đề */}
  <div className="flex flex-wrap items-end justify-between gap-4">
    <div>
      <h1 className="text-2xl font-black text-navy-900">Tên màn hình</h1>
      <p className="mt-1 text-sm text-ink-400">Mô tả · {formatNumber(total)} bản ghi</p>
    </div>
    {canEdit && <Button>+ Thêm mới</Button>}
  </div>

  {/* 2. Bộ lọc */}
  <form className="grid gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 md:grid-cols-3 xl:grid-cols-6">
    {/* FilterField ... */}
    <div className="flex items-end"><Button type="submit" variant="dark" className="w-full">Lọc</Button></div>
  </form>

  {/* 3. Nội dung */}
  {loading ? <Loading /> : rows.length === 0 ? <EmptyState title="..." /> : (/* bảng mục 3.6 */)}

  {/* 4. Modal form / xác nhận xoá */}
</div>
```
Phân quyền: `const { hasRole } = useAuth(); const canEdit = hasRole('MANAGER', 'ADMIN');` — ẩn nút sửa/xoá khi không có quyền.

**Dashboard**: `space-y-8` → lời chào H1 `text-2xl` → StatCard `sm:grid-cols-2 xl:grid-cols-4 gap-4` → Panel `xl:grid-cols-2 gap-6`.

---

## 5. Chuyển động & tương tác

| Hiệu ứng | Giá trị |
|---|---|
| Transition mặc định | `transition` / `transition-all duration-200` (button) / `duration-300` (card, header) |
| Card hover | `-translate-y-1` (4px) + `shadow-xl` |
| Ảnh hover | `duration-500 group-hover:scale-105` |
| Mở modal / khối mới | `.animate-fade-up` = `fadeUp 0.5s ease-out` (opacity 0→1, translateY 12px→0) |
| Header khi cuộn > 8px | thêm `border-cream-200 bg-cream-50/95 backdrop-blur-md shadow-soft` |
| Mũi tên "Cuộn xuống" | `animate-bounce` |
| Loading | `animate-spin` |
| Scroll | `html { scroll-behavior: smooth }` |
| Focus bàn phím | `focus-visible:outline-2 outline-offset-2 outline-gold-500` (button); `ring-4 ring-gold-500/15` (input) |
| Toast | `sonner`, `position="top-right"`, `duration={1300}`, `richColors` |

---

## 6. Nội dung & ngôn ngữ

- Nhãn nút: động từ ngắn — "Đặt phòng", "Lọc", "Lưu", "Hủy", "Xoá", "+ Thêm phòng", "Xem tất cả →".
- Hàng chữ trạng thái loading: "Đang tải…" (dùng dấu `…` 1 ký tự).
- Tiền: `formatVnd(n)` → `2.800.000 ₫`; đơn vị phụ `/đêm`, `/người` cỡ `text-xs text-ink-400`.
- Số lớn: `formatNumber(n)` → `5.000`.
- Emoji được phép dùng làm icon trang trí (menu admin, features, meta card: 👥 ⏱ ⭐ 🔍). Icon kỹ thuật dùng SVG inline stroke `2` hoặc `lucide-react`.
- Tagline trang trí dạng: `✦ TỪ · TỪ · TỪ ✦`.

---

## 7. Cấu trúc thư mục khi thêm tính năng

```
src/
├─ configs/path.ts              ← thêm hằng route
├─ constants/<tenModule>.constant.ts
├─ types/<ten-module>.interface.ts   (export lại trong types/index.ts)
├─ services/<tenModule>Service.ts    (dùng http + unwrap, export trong services/index.ts)
├─ validations/<tenModule>Validation.ts (zod)
├─ components/<module>/...       ← component tái sử dụng của module
└─ page/                         ← trang public
   └─ admin/<TenPage>.tsx + admin/components/<Ten>FormModal.tsx
```
Quy ước tên: component `PascalCase.tsx`; entity theo tiếng Việt không dấu khớp backend (`HangPhong`, `DatPhong`, `Phong`).

---

## 8. Checklist trước khi giao code

- [ ] Chỉ dùng màu `navy / ink / gold / cream` (+ emerald/red/amber/sky cho trạng thái).
- [ ] Card = `rounded-2xl` + `ring-1 ring-cream-200` + `shadow-soft|card`; input/button = `rounded-xl`.
- [ ] Section public `py-20`, nội dung trong `.container-page`, heading dùng `SectionHeading`.
- [ ] Grid card `gap-6 sm:grid-cols-2 lg:grid-cols-3`; ảnh `aspect-[4/3]`.
- [ ] Layout 2 cột chi tiết `[1.5fr_1fr]`, cột phải sticky `top-24`.
- [ ] Trang admin theo khung mục 4.2 (`space-y-6` → tiêu đề → bộ lọc → bảng → Pagination).
- [ ] Có đủ 3 trạng thái: Loading / EmptyState / dữ liệu; lỗi API → `toast.error(getErrorMessage(err))`.
- [ ] Responsive kiểm tra ở 375px, 768px, 1024px, 1280px; không cuộn ngang (trừ bảng trong `overflow-x-auto`).
- [ ] Text tiếng Việt, tiền `formatVnd`, ngày `formatDate(Time)`.
