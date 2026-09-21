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

## Recovery Audit - 2026-09-20

- Requirement conflict: UC13/Flow 3 moi co KOT lifecycle `RECEIVED -> PREPARING -> READY -> DELIVERED -> BILLED`, nhung source/schema hien co chi co `PENDING -> PREPARING -> SERVED` va `CANCELLED`.
- Requirement conflict: `BR-TECH-04` yeu cau realtime KOT bang WebSocket/SSE, nhung source hien tai chi dung REST/manual refresh trong `KitchenDashboard.tsx`.
- Requirement conflict: UC25 yeu cau no-show sau 30 phut, doi ban trong cung slot, walk-in tao nhanh reservation record; source hien tai moi co status update co ban.
- Requirement conflict: Flow 3 moi nhac credit limit 5,000,000 VND va pay-now/direct payment khi Charge to Room khong hop le; UC14 source hien tai moi post folio cho order `ROOM_SERVICE`/`SERVED`/booking `CHECKED_IN`/folio `OPEN`, chua co credit-limit/pay-now.
- Schema conflict con ton tai: `dat_ban.active_slot` generated bang `IF(status IN ('CANCELLED','NO_SHOW'), NULL, 'Y')`, nen `COMPLETED` van giu `Y` va conflict voi BR-DATA-05A yeu cau `COMPLETED` giai phong slot. Khong sua SQL/migration trong Step 1.
- Frontend contract risk: `restaurant.interface.ts` va `restaurantService.ts` dang match backend hien tai, nhung se lech requirement moi neu backend doi enum/status KOT sang `RECEIVED/READY/DELIVERED/BILLED`.
- Build conflict ngoai Module 3: frontend build dang fail tai `components/admin/booking/RoomTransferModal.tsx` va `constants/phong.constant.ts`; chua sua trong Step 1.
- Conflict marker: khong thay marker git conflict that su trong source/planning/requirement/design da quet.

## Step 2 - Full Backend - 2026-09-20

- Shared backend changed: `DonMonController`, `DonMonService`, `DonMonServiceImpl` de them SSE stream va phat event KOT; day la F&B flow, khong them dependency.
- Shared backend changed: `DatBanController`, `DatBanService`, `DatBanServiceImpl`, `DatBanRepository` de ho tro no-show window, doi ban, walk-in va dine-in table validation.
- Contract risk: frontend hien tai chua goi SSE, `PATCH /api/dat-ban/{id}/table`, `POST /api/dat-ban/staff/walk-in`; Step frontend sau can cap nhat `restaurantService`/screens.
- Runtime behavior risk: `DINE_IN` order gio yeu cau ban co reservation `SEATED`; flow frontend cu neu chi chon ban active ma chua seat se nhan 409.
- Schema limitation giu nguyen: khong doi `active_slot`; `COMPLETED` van khong the reuse same exact slot neu DB generated column con coi la `Y`.
- Pay-now/direct payment limitation: backend hien chua co payment service rieng de Module 3 tich hop ma khong cham Module 5, nen khong tao duplicate payment flow.

## Step 3 - Backend Contract - 2026-09-20

- Shared backend changed: `GlobalExceptionHandler` doi DataIntegrity fallback thanh message generic de khong lo raw SQL/Hibernate. Mapping rieng `uq_dat_ban_slot` van giu 409.
- Frontend Step sau phai theo `module-3-api-contract.md`; dac biet DINE_IN order khong con duoc tao chi bang active table neu chua co reservation `SEATED`.

## Step 4 - Full Frontend - 2026-09-20

- Shared frontend changed: `src/App.tsx`, `src/configs/path.ts`, `src/components/layout/Header.tsx`, `src/components/layout/AdminLayout.tsx` de them route/nav Module 3: `/restaurant/menu`, `/restaurant/reservation`, `/admin/restaurant-billing`.
- Shared frontend changed: `src/services/restaurantService.ts`, `src/types/restaurant.interface.ts` de them contract change-table, walk-in va SSE; khong tao service/type song song.
- Potential conflict: `AdminLayout.tsx` menu chung co the conflict neu module khac cung sua sidebar; thay doi hien tai chi gan them Module 3 billing va chuyen route sang `PATH`.
- Potential duplicate screen resolved: khong tao Kitchen/Reservation dashboard moi; da mo rong `KitchenDashboard.tsx` va `ReservationBoard.tsx` hien co.
- Khong co conflict thuc te moi voi backend, DB/schema/migration/seed/dependency trong Step 4.

## Step 4 runtime fix - DatPhong schema mismatch - 2026-09-20

- Runtime DB hien tai khong co `dat_phong.id_number_raw`, trong khi entity `DatPhong.java` co mapping column nay.
- Conflict voi Module 2/booking duoc tranh bang cach khong sua `DatPhong.java`, khong them `@Transient`, khong doi schema va khong sua migration/seed.
- Module 3 them native projection trong `DatPhongRepository` chi select `id`, `booking_code`, `status`, `nguoi_dung_id`, va query room number qua `chi_tiet_dat_phong -> phong`.
- Risk con lai: neu module khac van hydrate full `DatPhong` tren DB runtime nay thi van co the gap loi `id_number_raw`; fix hien tai chi bao ve Room Service/Kitchen/Billing cua Module 3.
- Shared frontend changed toi thieu: `Header.tsx` tra `Nha hang` ve `/#dining`, `App.tsx` cho public truy cap `/restaurant/menu`.
