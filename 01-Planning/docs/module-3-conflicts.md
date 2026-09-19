# Module 3 Conflicts

## Shared files with conflict risk

- Backend routing/security: `SecurityConfig.java` may need F&B route permissions later.
- Backend common response/error/filter DTOs: `BaseResponse`, `BaseResponsePaging`, `BaseFilterRequest`, `FilterCriteria`, `SortCriteria`, `GlobalExceptionHandler`.
- Backend shared entities: `DatPhong`, `ChiTietDatPhong`, `NguoiDung`, `HoSoKhach`, `SoKhach`, `GiaoDichSoKhach`, `HoaDon`, `ChiTietHoaDon`, `ThanhToan`.
- Frontend routing/layout: `src/App.tsx`, `AdminLayout.tsx`, `PublicLayout.tsx`, `Header.tsx`, `Footer.tsx`.
- Frontend shared API/auth/UI: `src/services/http.ts`, `src/services/index.ts`, `src/context/AuthContext.tsx`, `RequireAuth.tsx`, `src/components/ui/*`, `src/types/index.ts`.
- Database schema: existing F&B/folio tables and `sp_post_don_mon_vao_folio`; do not change without explicit conflict note and approval.

## Potential duplicate frontend screens

- `components/home/DiningSection.tsx` already presents F&B/Room Service marketing cards and disabled ordering entry point.
- `Footer.tsx` already links `Room Service` to `/#dining`.
- Future UC11/UC12 guest pages should reuse/extend existing public layout/navigation and avoid duplicating the homepage dining section.
- Future UC13/UC25 staff pages should extend the current admin/staff layout instead of creating a separate admin shell.

## Dependency on other modules

- UC14 depends on room booking/check-in status from Module 2 and folio/consolidated billing from Module 5.
- UC11 depends on checked-in guest/room booking validation from Module 2.
- UC12/UC25 depend on table concurrency rule in database and may overlap admin master data from UC04.
- UC20/UC21 must consume F&B charges; Module 3 should not implement final invoice/payment ownership.
- UC23 revenue dashboard may depend on F&B revenue categorization; Module 3 should only preserve correct source data.

## Current conflict status

- Chua co thay doi code chuc nang nen chua co conflict thuc te do Module 3 gay ra.
- Repo da co thay doi san o ngoai `01-Planning` truoc buoc nay; khong phai thay doi cua Module 3 planning.
- Step 3 da sua shared frontend toi thieu:
  - `src/types/index.ts`: them type/DTO Restaurant/F&B de frontend UC11 dung chung contract backend.
  - `src/services/index.ts`: export `restaurantService` theo pattern service hien co.
  - Ly do: can tich hop UC11 vao HTTP/type system hien tai, tranh tao HTTP client hoac type file song song.
- Step 3 mo rong `components/home/DiningSection.tsx` thay vi tao man hinh Restaurant moi, nen khong tao duplicate screen cho UC11.
- Step 4 tiep tuc sua shared frontend toi thieu:
  - `src/types/index.ts`: them type/DTO `DatBan` va `TableReservationStatus`.
  - `src/services/restaurantService.ts`: them function availability/create/cancel reservation trong service F&B hien co.
  - `components/home/DiningSection.tsx`: chi import/render component con UC12, khong nhung toan bo logic reservation vao file nay.
- Step 4 tao `components/home/TableReservationPanel.tsx` la component con cho Dining hien co, khong phai man hinh Restaurant/Reservation moi.
- Step 5 can sua shared frontend routing/layout toi thieu:
  - `src/App.tsx`: them role `FNB_STAFF` vao khu staff/admin hien co de nhan vien F&B vao Kitchen Dashboard.
  - `src/components/layout/AdminLayout.tsx`: them menu item Kitchen trong sidebar hien co, khong tao layout moi.
  - `src/types/index.ts`/auth-related staff role list: them `FNB_STAFF` vi database da seed role nay.
  - Ly do: UC13 la staff flow va project chi co mot staff/admin shell hien tai; sua toi thieu de tranh dashboard/layout song song.
- Step 5 da thuc hien cac thay doi shared tren va mo rong `src/services/restaurantService.ts` cho KOT; khong phat sinh dashboard/layout trung lap.
- UC11 bugfix can sua shared/frontend-backend integration toi thieu:
  - `src/components/layout/PublicLayout.tsx`: them hash scroll cho cac link `/#dining`, `/#tours`, `/#about` vi React Router khong tu scroll anchor sau navigation.
  - `src/components/home/DiningSection.tsx`: bo bat nhap `bookingCode` thu cong cho Room Service khi backend co the resolve booking tu authenticated user.
  - `DatPhongRepository`/`DonMonServiceImpl`: resolve booking `CHECKED_IN` theo `nguoiDungId` va kiem tra ownership khi client gui booking id/code.
  - Ly do: fix dung 2 loi UC11, khong tao page/route/auth flow moi.
- Step 6 can sua shared/integration toi thieu:
  - `src/App.tsx` va `src/components/layout/AdminLayout.tsx`: them route/menu Table Reservations trong admin shell hien co cho UC25, khong tao F&B layout rieng.
  - `DonMonServiceImpl`: tao folio transaction F&B vao `giao_dich_so_khach` bang entity billing hien co `SoKhach`/`GiaoDichSoKhach`; khong tao invoice/payment flow moi.
  - Ly do: UC25 la staff flow trong admin shell; UC14 phai tich hop guest folio Module 5 bang data model hien co.
- Step 6 bugfix thay doi billing integration toi thieu:
  - `GiaoDichSoKhachRepository`: them native insert de ghi folio transaction vi entity `GiaoDichSoKhach` la `@Immutable`.
  - Ly do: giu thiet ke folio append-only/read-only entity, tranh loi write lock, khong sua core Module 5 hay migration.
- Reservation duplicate-slot follow-up:
  - `GlobalExceptionHandler`: can them mapping hep cho `DataIntegrityViolationException` cua constraint `uq_dat_ban_slot` thanh HTTP 409, giu cac database error khac la loi he thong.
  - Ly do: tranh service bat constraint violation ben trong transaction da bi rollback-only va tranh lo SQL/Hibernate ra frontend.
  - Schema conflict: DDL hien tai tao `active_slot` bang `IF(status IN ('CANCELLED','NO_SHOW'), NULL, 'Y')`, nen `COMPLETED` van la `Y` va mau thuan UC25/BR mong muon giai phong slot sau `COMPLETED`.
  - Khong thuc hien migration/schema change trong luot nay theo yeu cau; thay doi schema toi thieu sau nay la cho `active_slot` chi bang `Y` voi `CONFIRMED`/`SEATED`.
- Step 7 merge review:
  - Shared files can merge separately but have conflict risk if routing/auth/layout/type files changed by other modules: `App.tsx`, `AdminLayout.tsx`, `PublicLayout.tsx`, `AuthContext.tsx`, `Login.tsx`, `Forbidden.tsx`, `services/index.ts`, `types/index.ts`, `GlobalExceptionHandler.java`.
  - `App.tsx`: chi them route `/admin/kitchen`, `/admin/reservations` va role `FNB_STAFF`.
  - `AdminLayout.tsx`: chi them menu Kitchen/Reservations.
  - `PublicLayout.tsx`: chi them hash-scroll cho anchor public.
  - `AuthContext.tsx`, `Login.tsx`, `Forbidden.tsx`: chi them role integration `FNB_STAFF`.
  - `types/index.ts`, `services/index.ts`: chi them contract/export Module 3.
  - `GlobalExceptionHandler.java`: chi map hep `uq_dat_ban_slot` sang 409; khong them exception framework moi.
  - Existing dirty root files `00-Policy/p1.txt` va `02-Requirement/ContextDiagram-SWP391-HOS-02.drawio` khong thuoc Step 7 va khong bi sua trong luot review.
