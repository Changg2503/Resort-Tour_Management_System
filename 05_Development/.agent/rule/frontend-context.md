# Frontend context và kế hoạch tổ chức lại mã nguồn

> Phạm vi: `05_Development/frontend` tại ngày 27/09/2026. Tài liệu này là nguồn ngữ cảnh kiến trúc cho các lần sửa frontend tiếp theo. Phải cập nhật tài liệu khi thêm, xóa, đổi tên hoặc chuyển trách nhiệm của file/folder.

## 1. Mục tiêu kiến trúc

- `src/page`: chỉ chứa route-level component. Page chịu trách nhiệm đọc route/search params, ghép các component, gọi hook/use-case cấp trang và quản lý state điều phối.
- `src/components`: chứa toàn bộ React component không phải route, phân theo domain hoặc vai trò.
- `src/components/common`: component dùng chung do dự án tự xây và được sử dụng ở nhiều page/domain, ví dụ button theo design system, modal wrapper, feedback, pagination và confirm modal.
- `src/components/ui`: chỉ chứa component/primitive được tải hoặc sinh từ thư viện bên ngoài như shadcn. Không đặt component nghiệp vụ hoặc component common tự xây tại đây.
- `src/services`: lớp gọi HTTP/API; không chứa JSX hoặc state giao diện.
- `src/types`: DTO, union type và interface dùng chung với API/domain.
- `src/constants`: giá trị tĩnh, label, option và cấu hình nghiệp vụ không có JSX.
- `src/context`: React context và hook truy cập context.
- `src/hooks`: custom hook dùng lại được.
- `src/lib`: helper nền tảng, format, JWT và utility không gắn riêng một page.
- `src/utils`: utility nghiệp vụ thuần; sẽ được rà để hợp nhất ranh giới với `lib`.
- `src/validations`: schema/hàm validation thuần.
- Không tạo `page/**/components`. Component của page phải nằm trong `components/<domain>` hoặc `components/admin/<domain>`.
- Không tạo primitive Table/Dialog riêng trong page. Dùng primitive thư viện tại `components/ui`; dùng wrapper dùng chung của dự án tại `components/common`.
- Ưu tiên import trực tiếp từ file nguồn. Chỉ dùng barrel `types/index.ts` và `services/index.ts` khi barrel thực sự ổn định, tránh barrel lớn làm khó truy vết dependency.

## 2. Công nghệ và entry point

- React 19 + TypeScript 6 + Vite 8.
- React Router quản lý route tại `src/App.tsx`.
- Tailwind CSS 4 quản lý style; `src/index.css` chứa global styles/token.
- shadcn được cấu hình bởi `components.json`; primitive nằm tại `src/components/ui`.
- Axios được bọc tại `src/services/http.ts`.
- Sonner dùng cho toast; `src/components/ui/sonner.tsx` là component được sinh từ shadcn.
- Context xác thực nằm tại `src/context`; route protection nằm tại `src/components/RequireAuth.tsx`.

Luồng phụ thuộc mong muốn:

```text
page -> components/domain -> components/common -> components/ui
  |            |                    |                 |
  +--------> services <-------------+-----------------+
  +--------> hooks/context
  +--------> types/constants/lib/validations
```

`components/ui` không được import `components/common`, page hoặc component nghiệp vụ. `components/common` có thể ghép primitive từ `components/ui` nhưng không được phụ thuộc page/domain cụ thể. Service không được import React component.

## 3. Inventory toàn bộ frontend

Các thư mục sinh tự động `node_modules/` và `dist/` không thuộc inventory mã nguồn, không chỉnh sửa trực tiếp và không dùng làm nguồn ngữ cảnh.

### 3.1 File cấu hình ở root

- `package.json`: dependency và script `dev`, `build`, `lint`, `preview`.
- `package-lock.json`: khóa phiên bản npm.
- `vite.config.ts`: cấu hình Vite và alias.
- `tsconfig.json`: cấu hình TypeScript gốc.
- `tsconfig.app.json`: TypeScript cho ứng dụng browser.
- `tsconfig.node.json`: TypeScript cho công cụ Node/Vite.
- `eslint.config.js`: quy tắc lint.
- `components.json`: cấu hình shadcn và alias component.
- `index.html`: HTML entry của Vite.
- `README.md`: hướng dẫn mặc định của frontend.
- `README-FE.md`: tài liệu frontend của dự án.

### 3.2 `public/`

- `favicon.svg`: favicon public.
- `icons.svg`: sprite/tài nguyên icon public.

### 3.3 `src/` — entry và global

- `main.tsx`: mount React app, provider cấp ứng dụng và global CSS.
- `App.tsx`: route tree, layout và phân quyền route.
- `index.css`: Tailwind/global style, token màu và style dùng chung.

### 3.4 `src/assets/`

- `hero.png`: ảnh hero nội bộ.
- `react.svg`, `vite.svg`: asset mẫu; cần xác minh usage và xóa nếu không còn dùng trong phase cleanup.

### 3.5 `src/components/ui/` — component lấy từ thư viện

Folder này chỉ dành cho component được download/generate từ thư viện như shadcn. Không thêm component tự thiết kế của dự án vào đây.

- `dialog.tsx`: primitive Dialog của shadcn.
- `sonner.tsx`: toast renderer được sinh từ shadcn.
- `table.tsx`: primitive Table của shadcn (`Table`, `TableHeader`, `TableBody`, `TableRow`, `TableHead`, `TableCell`, ...).
- `Badge.tsx`, `Button.tsx`, `Feedback.tsx`, `Field.tsx`, `Modal.tsx`, `Pagination.tsx`: hiện vẫn nằm trong `ui` nhưng là component/wrapper do dự án tự xây; phải chuyển sang `components/common` trong đợt refactor.

### 3.6 `src/components/common/` — component dùng chung của dự án

- `ConfirmModal.tsx`: confirm dialog và hook `useConfirm`; đã được chuyển vào `common`.
- Cấu trúc đích của folder này sẽ nhận thêm `Badge.tsx`, `Button.tsx`, `Feedback.tsx`, `Field.tsx`, `Modal.tsx` và `Pagination.tsx` từ `components/ui`.
- Component trong `common` phải có tính dùng lại ở nhiều page/domain và không chứa nghiệp vụ riêng của phòng, tour hoặc nhà hàng.

### 3.7 `src/components/layout/`

- `AdminLayout.tsx`: shell admin, sidebar và vùng content.
- `PublicLayout.tsx`: shell trang public.
- `AuthShell.tsx`: shell cho login/register.
- `Header.tsx`: header public desktop.
- `MobileHeaderMenu.tsx`: menu header mobile.
- `UserDropdownMenu.tsx`: menu tài khoản đăng nhập.
- `WeatherWidget.tsx`: thời tiết hiển thị tại header.
- `Footer.tsx`: footer public.
- `Logo.tsx`: logo dùng lại.

### 3.8 `src/components/home/`

- `Hero.tsx`: hero trang chủ.
- `SearchBar.tsx`: thanh tìm kiếm chính.
- `EcosystemSection.tsx`: giới thiệu hệ sinh thái dịch vụ.
- `RoomsSection.tsx`: preview hạng phòng.
- `ToursSection.tsx`: preview tour.
- `DiningSection.tsx`: preview nhà hàng.
- `FeaturesSection.tsx`: tiện ích/điểm nổi bật.
- `TestimonialsSection.tsx`: đánh giá nổi bật.
- `CtaSection.tsx`: call-to-action cuối trang.
- `Stats.tsx`: số liệu giới thiệu.
- `SectionHeading.tsx`: heading dùng chung trong các section.
- `TableReservationPanel.tsx`: form/panel đặt bàn, hiện được dùng cả trang home và trang đặt bàn.

### 3.9 `src/components/booking/`

`accommodation/` — luồng booking lưu trú:

- `AccommodationBookingCard.tsx`: thẻ booking phòng của khách.
- `BookingModal.tsx`: modal điều phối đặt phòng.
- `BookingForm.tsx`: form thông tin đặt phòng.
- `BookingReviewStep.tsx`: bước kiểm tra booking.
- `BookingDepositStep.tsx`: bước đặt cọc.
- `BookingSuccessView.tsx`: kết quả đặt phòng thành công.
- `BookingDetailModal.tsx`: chi tiết booking phòng.
- `DepositPaymentModal.tsx`: thanh toán tiền cọc.
- `MaskedIdNumber.tsx`: hiển thị giấy tờ đã che dữ liệu.

`restaurant/`:

- `DiningBookingsTab.tsx`: tab booking nhà hàng trong trang booking của tôi.

`tour/`:

- `TourBookingsTab.tsx`: tab booking tour trong trang booking của tôi.

### 3.10 `src/components/admin/booking/`

- `BookingFilterBar.tsx`: bộ lọc booking phòng cho admin.
- `BookingTable.tsx`: bảng booking phòng admin.
- `CheckInDrawer.tsx`: thao tác check-in.
- `CheckOutInvoiceModal.tsx`: hóa đơn/check-out.
- `RoomTransferModal.tsx`: chuyển phòng.

Ghi chú: tên folder `booking` hiện chỉ đại diện booking lưu trú, dễ nhầm với tour/restaurant. Cấu trúc đích đổi thành `components/admin/accommodation-booking/`.

### 3.11 Component theo domain public

`src/components/room/`:

- `RoomCard.tsx`: thẻ hạng phòng/phòng public.

`src/components/restaurant/`:

- `FloatingCart.tsx`: giỏ món nổi.
- `MenuItemCard.tsx`: thẻ món ăn.
- `MenuItemDetailModal.tsx`: chi tiết món ăn.
- `MenuOrderPanel.tsx`: chọn món và tạo đơn.

`src/components/tour/`:

- `TourCard.tsx`: thẻ tour.
- `TourBookingModal.tsx`: flow đặt tour nhiều bước.
- `TourTicketModal.tsx`: vé tour/QR.
- `TourMap.tsx`: bản đồ điểm tour.
- `ReviewSection.tsx`: danh sách và tổng quan đánh giá.
- `ReviewModal.tsx`: gửi/chỉnh sửa đánh giá.
- `StarRating.tsx`: input/display sao.
- `tourFormat.ts`: helper format và fallback image; đây không phải component, cần chuyển sang `lib/tourFormat.ts` hoặc `utils/tourFormat.ts`.

`src/components/guide/`:

- `TourManifestModal.tsx`: danh sách khách/chuyến cho hướng dẫn viên.

`src/components/RequireAuth.tsx`: route guard theo trạng thái đăng nhập/role; nên chuyển vào `components/auth/RequireAuth.tsx`.

### 3.12 `src/page/` — route-level component

Public/user pages:

- `Home.tsx`: trang chủ, ghép các home section và tải dữ liệu hạng phòng.
- `AboutMe.tsx`: trang giới thiệu resort.
- `Rooms.tsx`: danh sách phòng/hạng phòng.
- `RoomDetail.tsx`: chi tiết hạng phòng và mở flow đặt phòng.
- `Tours.tsx`: danh sách/tìm kiếm tour.
- `TourDetail.tsx`: chi tiết tour, booking, map và review.
- `RestaurantMenuPage.tsx`: menu nhà hàng và order panel.
- `RestaurantReservationPage.tsx`: route đặt bàn.
- `MyBookings.tsx`: booking của tôi theo 3 service lưu trú/tour/nhà hàng.
- `Profile.tsx`: hồ sơ tài khoản.
- `Forbidden.tsx`: trang 403.
- `NotFound.tsx`: trang 404.

`src/page/auth/`:

- `Login.tsx`: đăng nhập.
- `Register.tsx`: đăng ký.

`src/page/guide/`:

- `MyAssignedTours.tsx`: chuyến được phân công cho hướng dẫn viên.

`src/page/admin/`:

- `Dashboard.tsx`: dashboard admin.
- `DatPhongPage.tsx`: quản lý booking lưu trú.
- `HangPhongPage.tsx`: quản lý hạng phòng.
- `PhongPage.tsx`: quản lý phòng.
- `TaiKhoanPage.tsx`: quản lý tài khoản.
- `KitchenDashboard.tsx`: bảng vận hành bếp.
- `ReservationBoard.tsx`: quản lý đặt bàn.
- `RestaurantBillingPage.tsx`: thanh toán nhà hàng.
- `TourPage.tsx`: quản lý tour và lịch khởi hành.
- `TourBookingPage.tsx`: quản lý booking tour.
- `TourReviewPage.tsx`: duyệt/quản lý đánh giá tour.
- `YeuCauDuLieuPage.tsx`: quản lý yêu cầu dữ liệu cá nhân.

`src/page/admin/components/` — vị trí sai kiến trúc, phải được xóa sau refactor:

- `HangPhongFormModal.tsx`: form thêm/sửa hạng phòng.
- `HangPhongImageModal.tsx`: quản lý ảnh hạng phòng.
- `PhongFormModal.tsx`: form thêm/sửa phòng.
- `PhongStatusModal.tsx`: cập nhật trạng thái phòng.
- `TourFormModal.tsx`: form thêm/sửa tour và capacity lịch khởi hành.
- `TourDepartureModal.tsx`: quản lý lịch khởi hành tour.
- `TourBookingFilters.tsx`: bộ lọc booking tour.
- `TourBookingTable.tsx`: bảng booking tour dùng primitive shadcn.
- `TourBookingDetailModal.tsx`: chi tiết booking tour.
- `tourBooking.constants.ts`: label/màu trạng thái booking tour; đây không phải component.

### 3.13 `src/services/`

- `http.ts`: Axios client, token, chuẩn hóa lỗi và field errors.
- `authService.ts`: API đăng nhập/đăng ký/xác thực.
- `nguoiDungService.ts`: API tài khoản/người dùng.
- `hangPhongService.ts`: API hạng phòng và ảnh.
- `phongService.ts`: API phòng và trạng thái phòng.
- `datPhongService.ts`: API booking lưu trú, check-in/out, đặt cọc.
- `restaurantService.ts`: API bàn, đặt bàn, menu, đơn món và billing.
- `tourService.ts`: API tour phía khách và booking tour.
- `adminTourService.ts`: API quản trị tour, lịch khởi hành và booking tour.
- `tourGuideService.ts`: API chuyến được giao và kết quả chuyến.
- `danhGiaService.ts`: API đánh giá tour.
- `weatherService.ts`: API thời tiết OpenWeather qua backend.
- `yeuCauDuLieuService.ts`: API yêu cầu dữ liệu cá nhân.
- `index.ts`: barrel export service; cần giữ nhỏ và tránh tạo dependency vòng.

### 3.14 `src/types/`

- `auth.interface.ts`: auth payload, user và role.
- `booking.interface.ts`: booking lưu trú/check-in/check-out.
- `hang-phong.interface.ts`: hạng phòng và ảnh.
- `phong.interface.ts`: phòng và trạng thái phòng.
- `restaurant.interface.ts`: bàn, đặt bàn, món và đơn món.
- `tour.interface.ts`: tour, lịch khởi hành, booking tour, review và guide.
- `weather.interface.ts`: DTO thời tiết.
- `common.interface.ts`: response/pagination/type dùng chung.
- `index.ts`: barrel export type.

### 3.15 Config, constants, context, hooks, lib, utils, validations

`src/configs/`:

- `path.ts`: hằng số route/path toàn ứng dụng.

`src/constants/`:

- `bep.constant.ts`: trạng thái/option bếp.
- `datPhong.constant.ts`: hằng số booking phòng.
- `phong.constant.ts`: trạng thái/option phòng.
- `sidebar.constants.ts`: menu admin và role được phép thấy menu.
- `system.constant.ts`: tên/hằng số hệ thống.

`src/context/`:

- `AuthContext.tsx`: provider và state phiên đăng nhập.
- `useAuth.ts`: hook truy cập AuthContext.

`src/hooks/`:

- `useWeather.ts`: tải và quản lý state thời tiết.

`src/lib/`:

- `format.ts`: format ngày, số, tiền và amenities.
- `jwt.ts`: decode/đọc JWT.
- `utils.ts`: `cn` và helper nền tảng.

`src/utils/`:

- `bookingEstimate.ts`: tính ước lượng tiền booking lưu trú.

`src/validations/`:

- `datPhongValidation.ts`: validation form booking phòng.

## 4. Cấu trúc đích đề xuất

```text
src/
├─ assets/
├─ components/
│  ├─ common/
│  ├─ ui/
│  ├─ auth/
│  ├─ layout/
│  ├─ home/
│  ├─ room/
│  ├─ tour/
│  ├─ restaurant/
│  ├─ booking/
│  │  ├─ accommodation/
│  │  ├─ tour/
│  │  └─ restaurant/
│  ├─ guide/
│  └─ admin/
│     ├─ accommodation-booking/
│     ├─ room-type/
│     ├─ room/
│     ├─ tour/
│     └─ tour-booking/
├─ page/
│  ├─ admin/
│  ├─ auth/
│  └─ guide/
├─ configs/
├─ constants/
├─ context/
├─ hooks/
├─ lib/
├─ services/
├─ types/
└─ validations/
```

### Mapping cần di chuyển

| Hiện tại | Đích |
|---|---|
| `page/admin/components/HangPhongFormModal.tsx` | `components/admin/room-type/HangPhongFormModal.tsx` |
| `page/admin/components/HangPhongImageModal.tsx` | `components/admin/room-type/HangPhongImageModal.tsx` |
| `page/admin/components/PhongFormModal.tsx` | `components/admin/room/PhongFormModal.tsx` |
| `page/admin/components/PhongStatusModal.tsx` | `components/admin/room/PhongStatusModal.tsx` |
| `page/admin/components/TourFormModal.tsx` | `components/admin/tour/TourFormModal.tsx` |
| `page/admin/components/TourDepartureModal.tsx` | `components/admin/tour/TourDepartureModal.tsx` |
| `page/admin/components/TourBookingFilters.tsx` | `components/admin/tour-booking/TourBookingFilters.tsx` |
| `page/admin/components/TourBookingTable.tsx` | `components/admin/tour-booking/TourBookingTable.tsx` |
| `page/admin/components/TourBookingDetailModal.tsx` | `components/admin/tour-booking/TourBookingDetailModal.tsx` |
| `page/admin/components/tourBooking.constants.ts` | `constants/tourBooking.constant.ts` |
| `components/admin/booking/*` | `components/admin/accommodation-booking/*` |
| `components/RequireAuth.tsx` | `components/auth/RequireAuth.tsx` |
| `components/tour/tourFormat.ts` | `lib/tourFormat.ts` |
| `components/ui/Badge.tsx` | `components/common/Badge.tsx` |
| `components/ui/Button.tsx` | `components/common/Button.tsx` |
| `components/ui/Feedback.tsx` | `components/common/Feedback.tsx` |
| `components/ui/Field.tsx` | `components/common/Field.tsx` |
| `components/ui/Modal.tsx` | `components/common/Modal.tsx` |
| `components/ui/Pagination.tsx` | `components/common/Pagination.tsx` |

## 5. Quy tắc áp dụng từ các lần code sau

1. Trước khi tạo file mới, tra inventory và cấu trúc đích trong tài liệu này.
2. Page mới chỉ được tạo trong `page`; component con phải vào `components/<domain>`.
3. Component chỉ dùng trong admin phải vào `components/admin/<domain>`; component dùng cả public/admin vào `components/<domain>`.
4. Constant/helper/type không được đặt trong folder component chỉ vì nó được component sử dụng.
5. Table/Dialog/Sonner tải từ shadcn nằm trong `components/ui`. Các wrapper hoặc component dùng chung do dự án tự xây như `Modal`, `ConfirmModal`, `Button`, `Badge`, `Field`, `Feedback`, `Pagination` nằm trong `components/common`.
6. Không chỉnh sửa hoặc mở rộng component thư viện trong `components/ui` bằng logic nghiệp vụ. Nếu cần API/style thống nhất riêng của dự án, tạo wrapper trong `components/common`.
7. Không định nghĩa component lớn bên trong page. Component nhỏ chỉ được giữ inline khi không có state, không tái sử dụng và không làm page khó đọc.
8. Một file nên có một trách nhiệm chính. Page trên khoảng 250–300 dòng hoặc chứa nhiều khối UI độc lập phải được đánh giá tách component/hook.
9. Sau mỗi lần di chuyển: sửa toàn bộ import bằng `rg`, chạy `npm run build`, lint file thay đổi và kiểm tra `git diff --check`.
10. Không thay đổi hành vi nghiệp vụ trong cùng commit chỉ-di-chuyển; refactor cấu trúc và refactor logic nên tách phase để dễ review.
11. Không đưa `dist`, `node_modules`, secret hoặc `.env` vào tài liệu/inventory.

## 6. Plan refactor

### Phase 0 — Baseline và bảo vệ hành vi

- Ghi nhận build/lint hiện tại và các warning đã tồn tại.
- Dùng `rg` lập danh sách import của từng file sẽ di chuyển.
- Không sửa UI/logic/API trong phase di chuyển.
- Sau mỗi nhóm domain, build lại ngay thay vì đợi đến cuối.

### Phase 1 — Xóa `page/admin/components`

- Tạo `components/admin/room-type`, `room`, `tour`, `tour-booking`.
- Di chuyển 9 React component theo bảng mapping.
- Chuyển `tourBooking.constants.ts` sang `constants/tourBooking.constant.ts`.
- Cập nhật import tại `HangPhongPage`, `PhongPage`, `TourPage`, `TourBookingPage` và giữa các component.
- Xóa folder `page/admin/components` khi trống.
- Verify: TypeScript build, ESLint và smoke test 4 màn admin tương ứng.

### Phase 2 — Tách rõ `common` và `ui`

- Giữ trong `components/ui` duy nhất các component được download/generate từ thư viện: hiện tại là `dialog.tsx`, `table.tsx`, `sonner.tsx`.
- Giữ `ConfirmModal.tsx` trong `components/common` và cập nhật toàn bộ import hiện còn trỏ tới `components/ui/ConfirmModal`.
- Chuyển `Badge`, `Button`, `Feedback`, `Field`, `Modal`, `Pagination` từ `components/ui` sang `components/common`.
- Dùng `rg` cập nhật import theo từng file, không tạo file re-export tạm khiến hai đường dẫn cùng tồn tại lâu dài.
- Verify build/lint và kiểm tra không còn import project component từ `components/ui`.

### Phase 3 — Chuẩn hóa booking admin

- Đổi `components/admin/booking` thành `components/admin/accommodation-booking` để phân biệt rõ booking phòng với tour và nhà hàng.
- Cập nhật import ở `DatPhongPage` và các component liên quan.
- Giữ `components/booking/*` cho khu vực booking của khách.

### Phase 4 — Đưa file sai loại về đúng layer

- Chuyển `RequireAuth.tsx` vào `components/auth`.
- Chuyển `tourFormat.ts` ra `lib/tourFormat.ts`.
- Rà `utils/bookingEstimate.ts`: giữ ở `utils` nếu muốn tách domain utility, hoặc chuyển sang `lib/bookingEstimate.ts` rồi xóa `utils` nếu đây là file duy nhất.
- Rà `TableReservationPanel`: nếu dùng ngoài home lâu dài, chuyển từ `components/home` sang `components/restaurant`.

### Phase 5 — Tách các page lớn theo domain

- Đo số dòng/dependency của toàn bộ page.
- Ưu tiên `ReservationBoard`, `KitchenDashboard`, `RestaurantBillingPage`, `TaiKhoanPage`, `TourPage`, `TourReviewPage`, `DatPhongPage`, `PhongPage`, `HangPhongPage`, `MyBookings`, `TourDetail`.
- Tách UI độc lập vào `components/admin/<domain>` hoặc `components/<domain>`.
- Nếu page có data-fetch/state nghiệp vụ dài, tách custom hook vào `hooks` với tên rõ domain, ví dụ `useTourBookings`.
- Không tách component chỉ để giảm số dòng nếu component mới không có ranh giới trách nhiệm rõ.

### Phase 6 — Chuẩn hóa import và naming

- Thống nhất alias `@/` cho import xuyên layer; relative import chỉ dùng cho file cùng feature/folder.
- Thống nhất hậu tố: route dùng `Page`, modal dùng `Modal`, bảng dùng `Table`, filter dùng `Filters` hoặc `FilterBar`.
- Đổi tên tiếng Việt/tiếng Anh chỉ khi làm theo một domain trọn vẹn; không đổi rải rác gây khó tìm.
- Rà barrel exports để tránh vòng lặp và bundle import dư.

### Phase 7 — Cleanup và kiểm chứng cuối

- Xóa asset mẫu không sử dụng (`react.svg`, `vite.svg`) sau khi xác minh bằng `rg`.
- Kiểm tra folder rỗng, import chết, component trùng và helper trùng.
- Chạy `npm run build`, `npm run lint`, kiểm tra route/role và smoke test các luồng chính.
- Cập nhật lại inventory trong tài liệu này theo cấu trúc thực tế sau refactor.

## 7. Definition of done

- `src/page` không còn folder `components` và chỉ chứa route-level component.
- Mỗi component nghiệp vụ nằm đúng domain trong `src/components`.
- `components/ui` chỉ còn component được lấy từ thư viện; component dùng chung do dự án tự xây nằm trong `components/common`.
- Không còn custom table/dialog primitive bên trong page/domain.
- Không có import hỏng, circular dependency mới hoặc file không dùng.
- Build và lint thành công.
- Các route, role, API request và hành vi UI không thay đổi ngoài những thay đổi được yêu cầu riêng.
- `frontend-context.md` phản ánh đúng cây thư mục sau cùng.
