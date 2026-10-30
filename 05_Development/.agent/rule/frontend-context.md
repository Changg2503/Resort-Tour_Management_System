# Frontend context

> Áp dụng cho `05_Development/frontend`. Đọc file này trước khi thêm hoặc di chuyển code frontend. Cập nhật khi cấu trúc hoặc trách nhiệm của folder thay đổi.

## 1. Stack và entry point

- React 19, TypeScript 6, Vite 8, React Router, Tailwind CSS 4.
- Axios client và chuẩn hóa lỗi: `src/services/http.ts`.
- Route, layout, phân quyền: `src/App.tsx`.
- Bootstrap/provider: `src/main.tsx`.
- Global styles/token: `src/index.css`.
- shadcn config: `components.json`.

Luồng dependency chuẩn:

```text
page -> components/domain -> components/common -> components/ui
  |            |                    |
  +--------> services, hooks, context, types, constants, lib, validations
```

Không được import theo chiều ngược lại. Service không import React component; `ui` không import `common`, domain hoặc page.

## 2. Quy tắc folder

| Folder                          | Trách nhiệm                                                                                                                                 |
| ------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| `src/page`                      | Chỉ chứa route-level component: đọc params, ghép component và điều phối state/API cấp trang. Không tạo `page/**/components`.                |
| `src/components/ui`             | Chỉ chứa component được download/generate từ thư viện như shadcn. Hiện có `dialog.tsx`, `table.tsx`, `sonner.tsx`.                          |
| `src/components/common`         | Component dùng chung do dự án tự xây: `Badge`, `BankTransferDetails`, `Button`, `ConfirmModal`, `Feedback`, `Field`, `Modal`, `Pagination`. |
| `src/components/<domain>`       | Component nghiệp vụ dùng ở public/user: `booking`, `home`, `layout`, `restaurant`, `room`, `tour`, `guide`, `auth`.                         |
| `src/components/admin/<domain>` | Component chỉ dùng trong màn admin.                                                                                                         |
| `src/services`                  | HTTP/API theo domain, không chứa JSX.                                                                                                       |
| `src/types`                     | DTO, interface, enum/union type dùng chung.                                                                                                 |
| `src/constants`                 | Label, option, config nghiệp vụ tĩnh, không JSX.                                                                                            |
| `src/context`                   | React context và hook truy cập context.                                                                                                     |
| `src/hooks`                     | Custom hook dùng lại được.                                                                                                                  |
| `src/lib`                       | Helper nền tảng/format dùng xuyên domain.                                                                                                   |
| `src/utils`                     | Utility nghiệp vụ thuần; cân nhắc hợp nhất vào `lib` ở phase cleanup.                                                                       |
| `src/validations`               | Validation/schema thuần.                                                                                                                    |

Quy tắc bắt buộc:

1. Component tự xây dùng ở nhiều page đặt trong `components/common`, không đặt trong `ui`.
2. Table/Dialog/Sonner dùng primitive tại `components/ui`; wrapper theo design system đặt trong `common`.
3. Component riêng domain đặt đúng domain; component chỉ dành cho admin đặt trong `components/admin/<domain>`.
4. Constant/helper/type không đặt trong folder component.
5. Import xuyên folder ưu tiên alias `@/`; relative import chỉ dùng giữa file cùng feature.
6. Không tạo custom Table/Dialog primitive trong page.
7. Không thay đổi nghiệp vụ trong cùng bước chỉ-di-chuyển file.
8. Sau mỗi nhóm thay đổi chạy build, lint file liên quan và `git diff --check`.

## 3. Cấu trúc hiện tại

```text
src/
├─ assets/
├─ components/
│  ├─ ui/                         # component thư viện
│  ├─ common/                     # component common của dự án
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
├─ page/{admin,auth,guide}/
├─ configs/
├─ constants/
├─ context/
├─ hooks/
├─ lib/
├─ services/
├─ types/
├─ utils/
└─ validations/
```

## 4. Inventory và ngữ cảnh domain

### Nền tảng

- Root config: `package.json`, `package-lock.json`, `vite.config.ts`, `tsconfig*.json`, `eslint.config.js`, `components.json`, `index.html`, `README.md`, `README-FE.md`.
- Public/assets: `public/favicon.svg`, `public/icons.svg`, `src/assets/hero.png`, `react.svg`, `vite.svg`.
- Entry: `src/main.tsx`, `src/App.tsx`, `src/index.css`.
- UI thư viện: `components/ui/dialog.tsx`, `table.tsx`, `sonner.tsx`.
- Common: `components/common/Badge.tsx`, `BankTransferDetails.tsx`, `Button.tsx`, `ConfirmModal.tsx`, `Feedback.tsx`, `Field.tsx`, `Modal.tsx`, `Pagination.tsx`.
- Auth/layout: `components/auth/RequireAuth.tsx`; `components/layout/{AdminLayout,AuthShell,Footer,Header,Logo,MobileHeaderMenu,PublicLayout,UserDropdownMenu,WeatherWidget}.tsx`.

### Public/user domain

- Home: `components/home/{CtaSection,DiningSection,EcosystemSection,FeaturesSection,Hero,RoomsSection,SearchBar,SectionHeading,Stats,TestimonialsSection,ToursSection}.tsx`.
- Room: `components/room/{RoomCard,AmenityList}.tsx`.
- Legal: `components/legal/LegalDocumentView.tsx` (render văn bản pháp lý data-driven từ `constants/legal/*`, hỗ trợ slot nội dung động).
- Restaurant: `components/restaurant/{FloatingCart,MenuItemCard,MenuItemDetailModal,MenuOrderPanel,TableReservationPanel}.tsx`.
- Tour: `components/tour/{ReviewModal,ReviewSection,StarRating,TourBookingModal,TourCard,TourMap,TourTicketModal}.tsx`; helper tour ở `lib/tourFormat.ts`.
- Booking lưu trú: `components/booking/accommodation/{AccommodationBookingCard,BookingDepositStep,BookingDetailModal,BookingForm,BookingModal,BookingReviewStep,BookingSuccessView,DepositPaymentModal,MaskedIdNumber}.tsx`.
- Booking khác: `components/booking/tour/TourBookingsTab.tsx`, `components/booking/restaurant/DiningBookingsTab.tsx`.
- Guide: `components/guide/TourManifestModal.tsx`.

### Admin domain

- Booking lưu trú: `components/admin/accommodation-booking/{BookingFilterBar,BookingTable}.tsx`; đặt phòng tại quầy: `WalkIn{RoomSelectionCard,BasketList,GuestDeclarationForm,PaymentOptionsCard,UpsellPackagesCard}.tsx`. Check-in làm ở trang `page/admin/CheckInBookingOnlinePage.tsx`.
- Hạng phòng: `components/admin/room-type/{AmenityChecklist,HangPhongFormModal,HangPhongImageModal}.tsx`. Tiện nghi lưu DB dạng mảng mã (`["free_wifi",...]`); label + icon lucide map tại `constants/amenity.constant.ts`.
- Phòng: `components/admin/room/{PhongFormModal,PhongStatusModal}.tsx`.
- Tour: `components/admin/tour/{TourFormModal,TourDepartureModal}.tsx`.
- Booking tour: `components/admin/tour-booking/{TourBookingFilters,TourBookingTable,TourBookingDetailModal}.tsx`.

### Pages

- Public/user: `page/{AboutMe,Forbidden,Home,MyBookings,NotFound,PrivacyPolicy,Profile,RestaurantMenuPage,RestaurantReservationPage,RoomDetail,Rooms,TermsOfUse,TourDetail,Tours}.tsx`.
- Auth: `page/auth/{Login,Register}.tsx`.
- Guide: `page/guide/MyAssignedTours.tsx`.
- Admin: `page/admin/{AdminHome,Dashboard,DatPhongPage,HangPhongPage,KitchenDashboard,PhongPage,ReservationBoard,RestaurantBillingPage,TaiKhoanPage,TourBookingPage,TourPage,TourReviewPage,YeuCauDuLieuPage}.tsx`.

### Data và helper

- Services: `services/{adminTourService,authService,danhGiaService,datPhongService,hangPhongService,http,index,nguoiDungService,phongService,restaurantService,tourGuideService,tourService,weatherService,yeuCauDuLieuService}.ts`.
- Types: `types/{auth.interface,booking.interface,common.interface,hang-phong.interface,index,legal.interface,phong.interface,restaurant.interface,sidebar.interface,tour.interface,weather.interface}.ts`.
- Constants: `constants/{amenity.constant,bep.constant,datPhong.constant,datTour.constants,payment.constants,phong.constant,roomStatus.constants,sidebar.constants,system.constant}.ts`, `constants/legal/{termsOfUse,privacyPolicy}.constant.ts`.
- Context/hooks: `context/{AuthContext,useAuth}.tsx|ts`, `hooks/useWeather.ts`.
- Lib/utils/validation: `lib/{format,jwt,tourFormat,utils}.ts`, `utils/bookingEstimate.ts`, `validations/datPhongValidation.ts`.
- Config route: `configs/path.ts`.

`node_modules` và `dist` là dependency/build output, không sửa trực tiếp và không đưa vào inventory.

## 5. Trạng thái refactor

Đã hoàn thành:

- Tách `components/common` và `components/ui`; `ui` chỉ còn component thư viện.
- Xóa `page/admin/components`; component admin đã về đúng domain.
- Đổi `components/admin/booking` thành `components/admin/accommodation-booking`.
- Chuyển `RequireAuth` vào `components/auth`.
- Chuyển `tourFormat` vào `lib`.
- Chuyển `TableReservationPanel` từ `home` sang `restaurant`.
- Booking của khách đã chia theo `accommodation`, `tour`, `restaurant`.
- `TourBookingPage` đã tách filters, table và detail modal.

Technical debt đã biết:

- Full lint đã sạch (0 lỗi). `HangPhongPage`, `PhongPage` đã chuyển sang pattern `queryKey` + `result` (loading suy ra, giống `TaiKhoanPage`); `HangPhongImageModal`, `PhongStatusModal` reset state bằng `key` ở parent thay vì effect.
- Còn khoảng 20 file đang tắt `react-hooks/set-state-in-effect` bằng `/* eslint-disable */` đầu file (VD: `DatPhongPage`, `FolioPage`, `TourPage`, `Rooms`, các modal tour) — cần refactor dần theo 2 pattern trên rồi bỏ dòng disable.
- `react.svg`, `vite.svg` cần kiểm tra usage trước khi xóa.
- Một số page vẫn dài và đang chứa nhiều UI/state nghiệp vụ.

## 6. Các phase tiếp theo

### Phase A — Ổn định lint

- Tiếp tục giữ constant/config ngoài component; label trạng thái phòng đã được chuyển sang `constants/roomStatus.constants.ts`.
- Refactor state initialization trong modal/page đang vi phạm `set-state-in-effect`, giữ nguyên hành vi.
- Chạy full `npm run lint` và ghi nhận lỗi còn lại.

### Phase B — Tách page lớn

- Đo line count/dependency và ưu tiên: `ReservationBoard`, `KitchenDashboard`, `RestaurantBillingPage`, `TaiKhoanPage`, `TourPage`, `TourReviewPage`, `DatPhongPage`, `PhongPage`, `HangPhongPage`, `MyBookings`, `TourDetail`.
- UI độc lập chuyển vào đúng `components/<domain>` hoặc `components/admin/<domain>`.
- Data/state dùng lại hoặc quá dài mới tách thành hook trong `hooks`; không tách chỉ để giảm số dòng.

### Phase C — Chuẩn hóa import và naming

- Đổi import xuyên layer sang alias `@/`.
- Thống nhất hậu tố `Page`, `Modal`, `Table`, `Filters`/`FilterBar`.
- Rà barrel `services/index.ts`, `types/index.ts` để tránh dependency vòng/import dư.
- Quyết định hợp nhất `utils/bookingEstimate.ts` vào `lib` nếu không mở rộng `utils`.

### Phase D — Cleanup và kiểm chứng

- Xóa asset/file/folder không dùng sau khi kiểm tra bằng `rg`.
- Kiểm tra import chết, component/helper trùng và circular dependency.
- Chạy `npm run build`, `npm run lint`, `git diff --check`.
- Smoke test route, role và luồng chính: auth, phòng, booking phòng, tour, booking tour, nhà hàng, guide/admin.
- Cập nhật file context này theo trạng thái cuối.

## 7. Definition of done

- `page` chỉ chứa route-level component và không có folder `components`.
- `ui` chỉ chứa code lấy từ thư viện; code dùng chung do dự án tự xây nằm trong `common`.
- Component admin/public nằm đúng domain, không còn đường dẫn legacy.
- Không có import hỏng, circular dependency mới hoặc file không dùng.
- Build và lint thành công; route, role, API request và hành vi nghiệp vụ không đổi ngoài yêu cầu riêng.
