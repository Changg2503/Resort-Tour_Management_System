# Module 3 Progress

## Current step

- Step 1 - Planning.

## Checked

- Policy/rule file: `00-Policy/p1.txt`.
- Requirement files: `02-Requirement/SWP391-HOS-02.md`, `02-Requirement/SWP391-HOS-02-UCS.md`.
- Target use cases: UC11, UC12, UC13, UC14, UC25.
- Related business rules: table double-booking/concurrency, KOT workflow, charge-to-room/folio, consolidated billing constraint.
- Backend source structure and existing F&B/folio entities/enums.
- Frontend routes, layouts, shared UI/services, and existing homepage Dining section.
- Database schema references for Module 3 tables/procedure.

## Not implemented

- No Module 3 backend API/controller/service/repository/DTO has been created.
- No Module 3 frontend page/component/service has been created.
- No database migration or schema change has been made.
- No dependency has been added.

## History

- Planning initialized. Chua co chuc nang Module 3 nao duoc code.
- Step 2 - Backend nen Menu va Table completed:
  - Tao backend doc menu categories, available menu items, menu item detail.
  - Tao backend doc active restaurant tables.
  - Tao availability check cho table theo `reservationDate`, `slotStart`, `slotEnd`, `partySize`.
  - Availability dung rule overlap: `newStart < existingEnd && newEnd > existingStart`.
  - Chi tinh reservation status `CONFIRMED`, `SEATED` la dang chiem ban; `COMPLETED`, `CANCELLED`, `NO_SHOW` khong chiem ban.
  - File moi: `MonAnController`, `BanAnController`, `MonAnService`, `BanAnService`, `MonAnServiceImpl`, `BanAnServiceImpl`, repositories `NhomMonAnRepository`, `MonAnRepository`, `BanAnRepository`, `DatBanRepository`, mappers va DTO response/request lien quan.
  - API da co: `GET /api/mon-an/nhom`, `GET /api/mon-an`, `GET /api/mon-an/{id}`, `GET /api/ban-an`, `GET /api/ban-an/kha-dung`.
  - Khong tao cart, order, reservation, KOT, charge-to-room, frontend, dependency, migration.
  - Build/test: `./mvnw.cmd test` pass. Lan dau bi sandbox chan ghi/tai Maven Surefire vao `.m2`, chay lai voi approval thi pass.
  - Limitation: chua co automated test rieng cho Module 3 vi project chua co test structure noi bo phu hop; hien moi xac thuc bang Maven test/build.
- Step 3 - UC11 Browse Menu & Place Food Order completed:
  - Ke thua backend Step 2: `MonAnController`, `MonAnService`, `MonAnServiceImpl`, `MonAnRepository`, DTO/mapper menu.
  - Tao moi backend order vi chua co component tao `DonMon`: `DonMonController`, `DonMonService`, `DonMonServiceImpl`, `DonMonRepository`, `DatPhongRepository`, `DonMonRequest`, `DonMonItemRequest`, `DonMonResponse`, `DonMonItemResponse`.
  - API moi: `POST /api/don-mon` de place food order theo UC11.
  - Validation: items khong rong, quantity > 0, mon ton tai va available, order type chi ho tro `ROOM_SERVICE`/`DINE_IN`, room service can booking dang `CHECKED_IN`, dine-in can ban active.
  - Transaction: tao `DonMon` va toan bo `ChiTietDonMon` trong cung `@Transactional`; gia lay lai tu `MonAn.price`, `totalAmount` tinh backend, status ban dau `PENDING`.
  - Ke thua frontend hien co: mo rong truc tiep `components/home/DiningSection.tsx` lam entry point F&B, khong tao route/man hinh Restaurant moi.
  - Tao moi `restaurantService.ts` vi chua co service F&B; cap nhat `types/index.ts` va `services/index.ts` toi thieu de dung DTO/service chung.
  - Frontend flow da co: menu tu API -> chon mon -> cart -> thong tin Room Service/Dine-in -> Place Order -> success/error; khong fake success.
  - Khong trien khai UC12 create/cancel reservation, UC13 dashboard/KOT transition, realtime, UC14 charge to room posting, UC25, payment, invoice, admin menu management.
  - Build/test: backend `./mvnw.cmd test` pass; frontend `npm run build` pass.
  - Lint: `npm run lint` van fail do 14 loi co san ngoai Module 3 (`SearchBar`, `Badge`, `AuthContext`, profile/room/admin pages). Loi trong `DiningSection` da sua va khong con xuat hien.
  - Limitation: chua co automated backend test rieng cho create order/rollback; hien moi xac thuc bang Maven test/build. Room Service UI nhap `bookingCode` de validate booking `CHECKED_IN`; chua co man hinh chon booking/phong vi thuoc module booking/check-in.
- Step 4 - UC12 Reserve Dining Table completed:
  - Ke thua backend Step 2: `GET /api/ban-an/kha-dung`, `BanAnService`, `BanAnServiceImpl`, `BanAnRepository`, `DatBanRepository`, `BanAnAvailabilityRequest`.
  - Mo rong `BanAnService` bang `isTableAvailable(...)` de create reservation tai su dung cung overlap/status logic.
  - Tao moi backend reservation vi chua co create/cancel `DatBan`: `DatBanController`, `DatBanService`, `DatBanServiceImpl`, `DatBanRequest`, `DatBanResponse`.
  - API moi: `POST /api/dat-ban`, `PATCH /api/dat-ban/{id}/cancel`.
  - Validation create reservation: party size > 0, start < end, ban ton tai/active, capacity >= partySize, contactName required, backend kiem tra lai availability truoc khi save.
  - Status ban dau: `CONFIRMED`; cancel chuyen sang `CANCELLED`, chi cho cancel reservation dang `CONFIRMED`.
  - Transaction: create/cancel chay trong `@Transactional`; khong tao migration/locking moi.
  - Ke thua frontend Step 3: giu `DiningSection.tsx` la entry point F&B, tach UC12 thanh component con `TableReservationPanel.tsx` de tranh file qua lon va khong tao route/page Restaurant moi.
  - Mo rong `restaurantService.ts` cho available tables, create reservation, cancel reservation; mo rong `types/index.ts` cho `DatBan`/`TableReservationStatus`.
  - Frontend flow da co: nhap ngay/gio/so khach/lien he -> check availability -> hien thi ban phu hop -> chon ban -> confirm reservation -> success -> cancel toi thieu.
  - Khong trien khai UC13, UC14, UC25, staff board, seat guest, complete, no-show, admin table management, realtime, database migration.
  - Build/test: backend `./mvnw.cmd test` pass; frontend `npm run build` pass.
  - Lint: `npm run lint` van fail do 14 loi co san ngoai Module 3; file UC12 moi khong xuat hien trong danh sach loi.
  - Limitation: chua co automated backend test rieng cho UC12; DB hien co co unique exact slot (`uq_dat_ban_slot`) nhung chua co constraint cho moi overlap range, nen race condition song song khac khung exact van dua vao backend check trong transaction.
- Step 5 - UC13 Kitchen Dashboard / KOT status completed:
  - Ke thua backend UC11: mo rong `DonMonController`, `DonMonService`, `DonMonServiceImpl`, `DonMonRepository`; khong tao controller/service order thu hai.
  - Tao moi DTO toi thieu `DonMonStatusRequest`; mo rong `DonMonResponse` them `roomNumber` de hien thi location cho room service.
  - API moi: `GET /api/don-mon/kitchen?status=...`, `PATCH /api/don-mon/{id}/status`.
  - Workflow dung enum hien co: `PENDING -> PREPARING`, `PREPARING -> SERVED`, `PENDING -> CANCELLED`; transition khong hop le bi reject.
  - Status history: dung `LichSuTrangThaiDon` qua `DonMon.statusHistory` cascade, luu from/to status, actor va thoi diem trong cung transaction update status.
  - Frontend tao `page/admin/KitchenDashboard.tsx` va gan vao route `/admin/kitchen` trong staff/admin layout hien co.
  - Mo rong `restaurantService.ts`, `types/index.ts`, staff role list va menu sidebar toi thieu de ho tro `FNB_STAFF`/Kitchen.
  - Khong tao layout/dashboard trung lap; khong them realtime/WebSocket/SSE, UC14, UC25, migration hay dependency moi.
  - Build/test: backend `./mvnw.cmd test` pass; frontend `npm run build` pass.
  - Lint: `npm run lint` van fail do 14 loi co san ngoai Module 3 (`SearchBar`, `Badge`, `AuthContext`, profile/room/admin pages); file UC13 moi khong xuat hien trong danh sach loi.
  - Limitation: chua co automated test rieng cho KOT transition/history; sidebar admin hien tai la menu chung nen visibility theo tung role chua tach rieng.
- UC11 bugfix - navigation Dining va Room Service checked-in:
  - Fix navigation: `/#dining` da dung anchor va `DiningSection` co `id="dining"`, loi do React Router khong tu scroll toi hash sau khi navigation/render. Them hash scroll nho trong `PublicLayout`.
  - Nguyen nhan Room Service: frontend bat nhap `bookingCode` thu cong, backend chi lookup booking theo `datPhongId`/`bookingCode` tu request va chua resolve theo authenticated user.
  - Cach sua: backend uu tien resolve booking `CHECKED_IN` cua `nguoiDungId` hien tai khi Room Service khong gui booking id/code; neu co gui id/code thi lookup kem `nguoiDungId` de chan booking cua customer khac.
  - Frontend bo yeu cau nhap `bookingCode` thu cong cho Room Service, hien thong bao backend se dung booking `CHECKED_IN` cua tai khoan hien tai.
  - DINE_IN giu nguyen flow chon ban va `banAnId`.
  - Build/test: backend `./mvnw.cmd test` pass; frontend `npm run build` pass sau khi chay escalated vi sandbox chan native Vite/Tailwind (`spawn EPERM`).
  - Lint: `npm run lint` van fail do 14 loi co san ngoai Module 3; cac file vua sua khong xuat hien trong danh sach loi.
- Step 5 follow-up - UC13 verification/hardening:
  - Da ke thua code Step 5 co san: `KitchenDashboard.tsx`, route `/admin/kitchen`, menu Kitchen, `FNB_STAFF` staff role integration, `DonMonStatusRequest`, kitchen/status API trong `DonMonController/Service/Impl/Repository`.
  - Workflow thuc te cua project theo enum `OrderStatus`: `PENDING -> PREPARING -> SERVED`, va `PENDING -> CANCELLED`; UI hien thi PREPARING la Cooking va SERVED la Delivered.
  - Xac minh `FNB_STAFF` ton tai trong seed database `vai_tro` va backend map thanh `ROLE_FNB_STAFF` qua `CustomUserDetails`.
  - Hardening nho: controller update status chap nhan request null an toan de service tra loi validation thay vi NPE.
  - `LichSuTrangThaiDon` duoc dung lam status history trong cung transaction update status, luu from/to status va actor.
  - Build/test: backend `./mvnw.cmd test` pass; frontend `npm run build` pass khi chay escalated do sandbox chan native Vite/Tailwind.
  - Lint: `npm run lint` van fail do 14 loi co san ngoai UC13; `KitchenDashboard.tsx` khong xuat hien trong danh sach loi.
  - Limitation: chua them WebSocket/SSE, hien dung REST + manual refresh; chua co automated API tests rieng cho transition/history.
- Step 6 - UC25 Reservation Board va UC14 Charge to Room completed:
  - UC25 ke thua `DatBanController/Service/Impl/Repository`, `DatBan`, `BanAn`, `TableReservationStatus`; khong tao reservation controller/service thu hai.
  - Workflow reservation thuc te: `CONFIRMED -> SEATED -> COMPLETED`, va `CONFIRMED -> CANCELLED/NO_SHOW`; invalid transition bi reject theo current status DB.
  - API UC25: `GET /api/dat-ban/staff?reservationDate=&status=`, `PATCH /api/dat-ban/{id}/status`.
  - Tao moi DTO toi thieu `DatBanStatusRequest`; mo rong `DatBanResponse` them `activeSlot` doc tu DB generated column.
  - Frontend tao `page/admin/ReservationBoard.tsx` vi chua co man hinh staff tuong duong; gan route `/admin/reservations` va menu trong `AdminLayout`.
  - UC14 ke thua `DonMonController/Service/Impl`, `DonMon`, `DatPhong`, `SoKhach`, `GiaoDichSoKhach`; khong tao billing controller/payment/invoice flow moi.
  - API UC14: `POST /api/don-mon/{id}/charge-to-room`; chi cho `ROOM_SERVICE` order da `SERVED`, co booking `CHECKED_IN`, co folio `OPEN`, amount lay tu `DonMon.totalAmount`.
  - Chong charge hai lan bang check transaction `source_ref_type = FOOD_ORDER` va `source_ref_id = donMon.id` trong `giao_dich_so_khach`.
  - Tao moi repository toi thieu `SoKhachRepository`, `GiaoDichSoKhachRepository`; mo rong `DonMonResponse` them `folioCharged`.
  - Frontend mo rong Kitchen Dashboard them action Charge to Room cho order du dieu kien; sau charge refresh lai order list.
  - Build/test: backend `./mvnw.cmd test` pass; frontend `npm run build` pass khi chay escalated do sandbox chan native Vite/Tailwind.
  - Lint: `npm run lint` van fail do 14 loi co san ngoai Module 3; file Step 6 moi/sua khong xuat hien trong danh sach loi.
  - Limitation: chua dung stored procedure `sp_post_don_mon_vao_folio`, thay vao do insert transaction bang entity hien co; schema chua co unique constraint cho FOOD_ORDER idempotency nen backend check truoc khi insert la bao ve tot nhat hien co.
- Step 6 bugfix - UC14 read-only entity va UC12 duplicate slot:
  - Root cause UC14: `GiaoDichSoKhach` co `@Immutable` de bao ve folio append-only, nhung charge flow dang goi `GiaoDichSoKhachRepository.save(...)` nen Hibernate can write lock tren entity read-only va loi `Lock mode WRITE not supported for read-only entity`.
  - Cach fix UC14: giu `@Immutable`, khong bien entity thanh writable; thay `save(...)` bang native insert `insertFolioTransaction(...)` trong repository, van nam trong transaction cua `DonMonServiceImpl.chargeToRoom`.
  - Giữ validation UC14: order ton tai, `ROOM_SERVICE`, `SERVED`, co booking, booking `CHECKED_IN`, folio `OPEN`, amount tu `DonMon.totalAmount`, chong double charge bang `FOOD_ORDER` + `donMon.id`.
  - Friendly error UC14: doi cac loi nghiep vu charge-to-room sang message de hieu, khong lo SQL/Hibernate ra UI.
  - Root cause duplicate reservation: pre-check availability co the stale/race condition; DB unique `uq_dat_ban_slot` la lop bao ve cuoi cung va co the nem raw duplicate entry luc insert.
  - Cach fix UC12: giu pre-check `BanAnService.isTableAvailable(...)`, dung `saveAndFlush(...)` de bat constraint trong service, chi map rieng `uq_dat_ban_slot` thanh `BaseResponse` code `409` voi message nghiep vu.
  - Frontend UC12: khi nhan 409 thi hien message backend, bo selected table cu va refresh availability de table vua bi dat khong con hien thi.
  - Build/test: backend `./mvnw.cmd test` pass; frontend `npm run build` pass khi chay escalated do sandbox chan native Vite/Tailwind.
  - Lint: `npm run lint` van fail do 14 loi co san ngoai Module 3; file vua sua khong xuat hien trong danh sach loi.
  - Limitation: schema van chua co unique constraint cho folio transaction `FOOD_ORDER` idempotency, nen backend check trong transaction la muc bao ve tot nhat hien co neu khong migration.
- Reservation duplicate-slot follow-up - rollback-only handling:
  - `SHOW CREATE TABLE dat_ban` tren DB live xac nhan: `active_slot CHAR(1) GENERATED ALWAYS AS (IF(status IN ('CANCELLED','NO_SHOW'), NULL, 'Y')) STORED`.
  - Unique constraint `uq_dat_ban_slot`: `(ban_an_id, reservation_date, slot_start, active_slot)`.
  - Phan `Y` trong duplicate key den tu generated column `active_slot`.
  - Nguyen nhan `COMPLETED` van conflict: schema chi set `active_slot = NULL` cho `CANCELLED`/`NO_SHOW`, nen `COMPLETED` van sinh `Y` va van nam trong unique active slot; dieu nay mau thuan UC25/BR mong muon `COMPLETED` giai phong ban.
  - Khong thuc hien ALTER/migration/schema change theo yeu cau; source khong the set truc tiep `active_slot` vi day la generated/read-only column.
  - Nguyen nhan rollback-only: service bat `DataIntegrityViolationException` sau `saveAndFlush(...)` trong transaction, lam transaction da rollback-only nhung van tra response thuong, cuoi cung Spring nem `UnexpectedRollbackException`.
  - Cach sua source: `DatBanServiceImpl.createReservation(...)` giu validate/capacity/availability pre-check va `saveAndFlush(...)`, nhung de DB exception propagate ra khoi transaction; `GlobalExceptionHandler` chi map rieng constraint `uq_dat_ban_slot` thanh HTTP 409 voi message nghiep vu.
  - UC14 quick check: charge-to-room hien van dung native insert `insertFolioTransaction(...)`, co check duplicate `FOOD_ORDER + source_ref_id`, khong quay lai `repository.save()` tren entity `@Immutable`.
  - Test/build: backend `./mvnw.cmd test` pass; frontend `npm run build` pass khi chay escalated do sandbox chan native Vite/Tailwind.
  - Lint: `npm run lint` van fail 14 loi co san ngoai file vua sua.
  - Runtime limitation: khong the pass case `COMPLETED -> reuse same slot` voi schema hien tai neu khong migration vi DB van sinh `active_slot = 'Y'` cho `COMPLETED`; `CANCELLED`/`NO_SHOW -> reuse` phu hop schema vi `active_slot = NULL`.
- Step 7 - Integration Test + Merge Review completed:
  - Da review UC11, UC12, UC13, UC14, UC25 tren source Module 3 va cac shared file da sua.
  - UC11: menu/cart/ROOM_SERVICE/DINE_IN/navigation dung flow hien co; Room Service tu resolve booking `CHECKED_IN` theo authenticated user, khong yeu cau `bookingCode` thu cong.
  - UC12: availability/capacity/active table/overlap/create/cancel/409 duplicate active slot dung flow; frontend 409 se hien message backend, clear selected table va refresh availability.
  - UC13: Kitchen Dashboard dung REST/manual refresh, filter status, transition `PENDING -> PREPARING -> SERVED` va `PENDING -> CANCELLED`, invalid transition bi service reject, history ghi `LichSuTrangThaiDon`.
  - UC14: chi charge `ROOM_SERVICE` da `SERVED`, booking `CHECKED_IN`, folio `OPEN`, amount tu `DonMon.totalAmount`; folio ghi bang native insert va check duplicate `FOOD_ORDER + source_ref_id`.
  - UC25: Reservation Board list/filter/update `CONFIRMED -> SEATED`, `SEATED -> COMPLETED`, `CONFIRMED -> NO_SHOW/CANCELLED`, invalid transition bi reject.
  - Duplicate review: khong thay controller/service/repository/page/layout/HTTP client trung lap trong Module 3; frontend dung `restaurantService` va admin/public layout hien co.
  - Shared file review: thay doi shared la toi thieu cho route/menu/role/type/export/hash-scroll/error mapping; khong revert phan nao vi deu con can cho Module 3.
  - Build/test: backend `./mvnw.cmd test` pass; backend `./mvnw.cmd -DskipTests package` pass khi chay escalated do sandbox chan ghi/tai Maven artifact vao `.m2`.
  - Frontend: `npm run build` pass khi chay escalated do sandbox chan native Vite/Tailwind; `npm run lint` van fail 14 loi co san ngoai file Module 3 moi/sua.
  - Khong sua DB/schema/migration/seed/dependency trong Step 7.
  - Limitation con lai: `COMPLETED -> reuse same slot` bi DB chan do `active_slot` generated van la `Y`; chua co automated test rieng Module 3; UC13 chua co realtime WebSocket/SSE theo NFR.

## Recovery Audit - 2026-09-20

- Source hien tai: project moi dung `05_Development`; Module 3 code da duoc khoi phuc vao backend/frontend hien tai.
- Requirement/design moi da doc: `SWP391-HOS-02.md`, `SWP391-HOS-02-UCS.md`, `Business_Rules.md`, `Requirements_Traceability_Matrix.md`, `RTM_Main_Flows_Analysis.md`, `03-Design/front-end-template.md`.
- Module 3 requirement moi/nhan manh them: UC25 can table change, walk-in quick reservation, no-show chi sau `slot_start + 30 phut`; UC13/UC11 can realtime KOT; Flow 3 nhac credit limit/pay-now cho Charge to Room.
- Backend con dung duoc: menu/table read API, create food order, checked-in gate cho Room Service, availability pre-check, reservation create/cancel/staff list/status update, KOT list/status update, folio native insert cho Charge to Room, mapping hep `uq_dat_ban_slot` -> 409.
- Backend conflict/le ch requirement: enum/status KOT hien la `PENDING/PREPARING/SERVED/CANCELLED` trong khi main flow moi nhac `RECEIVED/PREPARING/READY/DELIVERED/BILLED`; chua co WebSocket/SSE realtime; chua co no-show 30 phut guard; chua co doi ban; chua co walk-in create-and-seat; chua co credit limit/pay-now; schema `active_slot` van khong release `COMPLETED`.
- Frontend con dung duoc: `DiningSection`, `TableReservationPanel`, `KitchenDashboard`, `ReservationBoard`, `restaurantService`, shared types/routes/admin layout/auth role integration.
- Frontend can tach/sua sau: `DiningSection` dang gom menu/cart/order lon; Kitchen Dashboard dung manual refresh, chua realtime; Reservation Board chua co search ten/SDT/id, table change, walk-in, no-show time guard; UI text con nhieu chuoi khong dau/English so voi design yeu cau tieng Viet.
- Conflict marker: khong thay marker `<<<<<<<`, `=======`, `>>>>>>>` o dau dong trong `05_Development`, planning, requirement, design.
- Build hien trang: backend `./mvnw.cmd test` pass, no tests to run; frontend `npm run build` fail do loi ngoai Module 3: `RoomTransferModal.tsx` dung `hangPhongId` khong co trong `BaseFilterRequest`, va `phong.constant.ts` enum syntax bi `erasableSyntaxOnly` chan.
- Chua sua source code chuc nang, DB/schema/migration/seed, dependency trong Recovery Audit.

## Step 2 - Full Backend Module 3 - 2026-09-20

- Backend giu lai: menu API, sold-out/unavailable bang `MonAn.isAvailable`, create order lay gia DB, Room Service resolve booking `CHECKED_IN`, reservation availability overlap, charge-to-room native insert va duplicate check `FOOD_ORDER + source_ref_id`.
- KOT lifecycle: requirement UC/BR chinh xac hoa `Pending/Cooking/Delivered`; DB/source hien chi ho tro `PENDING -> PREPARING -> SERVED` va `PENDING -> CANCELLED`, nen giu enum hien co. Flow mo rong `RECEIVED/READY/DELIVERED/BILLED` bi gioi han boi DB enum, khong sua schema.
- UC13 backend sua: them SSE endpoint `GET /api/don-mon/kitchen/stream`, publish event khi tao order va khi doi status; REST kitchen API van giu.
- UC13 transition/history: invalid transition tra code 422; history van ghi `LichSuTrangThaiDon`, timestamp transition dung `changed_at`; `served_at` set khi `SERVED`.
- UC25 backend sua: `NO_SHOW` chi duoc set sau `reservation_date + slot_start + 30 phut`; them doi ban `PATCH /api/dat-ban/{id}/table`; them walk-in `POST /api/dat-ban/staff/walk-in` tao `DatBan` status `SEATED`.
- Dine-in order tai ban: `DINE_IN` order chi duoc tao khi ban co reservation `SEATED` tai thoi diem hien tai; staff phai tao/seat walk-in truoc neu khach vang lai.
- UC14 backend giu: chi charge `ROOM_SERVICE` da `SERVED`, booking `CHECKED_IN`, folio `OPEN`, amount tu backend; khong dung `.save()` tren `@Immutable`.
- Pay-now/direct payment: chua co payment service/API phu hop trong backend hien tai; khong tao payment gateway hay invoice flow moi. Dine-in/no-room order duoc de `chargeToRoom=false`, thanh toan truc tiep la limitation cho Step frontend/Module billing sau.
- Limitations: khong co credit-limit vi yeu cau Step 2 noi khong trien khai credit limit; `COMPLETED -> reuse same slot` van bi schema `active_slot` chan; KOT realtime chi backend SSE, frontend chua tich hop trong Step 2.
- Build/test: backend `./mvnw.cmd test` pass; backend `./mvnw.cmd -DskipTests package` pass.
- Khong sua frontend, DB/schema/migration/seed, dependency.

## Step 3 - Backend Integration & API Contract - 2026-09-20

- API contract da chot trong `01-Planning/docs/module-3-api-contract.md` cho Menu, Order, Reservation, Kitchen, Staff Reservation, Billing va SSE.
- UC11 contract: menu chi tra mon available; create order reject unavailable; Room Service tu resolve booking `CHECKED_IN`; DINE_IN can `banAnId` va ban phai co reservation `SEATED`.
- UC12 contract: availability/create/cancel reservation giu status/error ro rang, duplicate slot/overlap tra friendly 409.
- UC13 contract: lifecycle backend giu `PENDING -> PREPARING -> SERVED` va `PENDING -> CANCELLED`; invalid transition tra 422; history ghi cung transaction.
- SSE contract: `GET /api/don-mon/kitchen/stream`, roles `FNB_STAFF/MANAGER/ADMIN`, events `connected`, `kot-created`, `kot-updated`, payload `DonMonResponse`, timeout 30 phut.
- UC25 contract: staff list, no-show sau `reservationDate + slotStart + 30 phut`, doi ban, walk-in tao `DatBan` status `SEATED`.
- UC14 contract: charge-to-room giu rule `ROOM_SERVICE + SERVED + CHECKED_IN + OPEN folio`, amount tu backend, native insert, duplicate check `FOOD_ORDER + source_ref_id`.
- Error contract: database integrity loi khac `uq_dat_ban_slot` khong con tra raw SQL/Hibernate message.
- Integration code-path reviewed: Availability -> Create -> Cancel, Walk-in -> SEATED -> DINE_IN order, KOT transition/SSE, staff reservation state, no-show guard, change table, charge-to-room.
- Build/test: backend `./mvnw.cmd test` pass; backend `./mvnw.cmd -DskipTests package` pass.
- Khong sua frontend, DB/schema/migration/seed, dependency.

## Step 4 - Full Frontend Module 3 - 2026-09-20

- `DiningSection` da rut ve entry point/CTA, khong con om menu/cart/reservation logic.
- Man public moi: `/restaurant/menu` dung `MenuOrderPanel` cho Room Service; backend tu resolve booking `CHECKED_IN`, frontend khong nhap booking id/code.
- Man public moi: `/restaurant/reservation` reuse `TableReservationPanel` cho UC12 availability/create/cancel va friendly 409 refresh.
- Component dung chung moi/reuse: `components/restaurant/MenuOrderPanel.tsx` dung cho ca Room Service va DINE_IN order tai ban.
- `KitchenDashboard` ke thua man hien co, them label dung contract, REST refresh va SSE fetch-stream `GET /api/don-mon/kitchen/stream`; REST van la source of truth va UI khong crash khi SSE loi.
- `ReservationBoard` ke thua man hien co, them search, Change Table, Walk-in tao `SEATED`, va modal tao `DINE_IN` order cho ban `SEATED`.
- Man admin moi: `/admin/restaurant-billing` hien order `SERVED`, charge-to-room that qua API; Pay Now/direct payment bi disable va ghi chua tich hop do chua co backend endpoint.
- `restaurantService.ts` mo rong API Module 3: change table, walk-in, SSE helper; khong tao HTTP client moi.
- `PATH`, `App.tsx`, `Header`, `AdminLayout` duoc sua toi thieu de gan route/navigation Module 3 va dung layout hien co.
- Khong sua backend, DB/schema/migration/seed/dependency trong Step 4.
- `npm run build` fail do 2 loi co san ngoai Module 3: `RoomTransferModal.tsx` field `hangPhongId`, `phong.constant.ts` enum voi `erasableSyntaxOnly`.
- `npm run lint` fail 14 loi co san ngoai Module 3; sau fix effect scheduling, khong con loi lint trong file Step 4.
- Limitation: Pay Now chua tich hop; `COMPLETED -> reuse same slot` van la schema limitation da ghi truoc; SSE dung fetch stream de gui Authorization header thay vi browser `EventSource`.

## Step 4 runtime fix - navigation, public menu, DatPhong projection - 2026-09-20

- Navigation fix: Header link `Nha hang` tra ve `/#dining`; `DiningSection` van giu `id="dining"` va CTA rieng toi `/restaurant/menu`, `/restaurant/reservation`.
- Public menu fix: `/restaurant/menu` duoc dua ra ngoai `RequireAuth`; anonymous user xem menu/filter duoc, nhung `MenuOrderPanel.submitOrder` van chan dat mon neu chua dang nhap.
- Backend menu GET da public san trong `SecurityConfig` voi `GET /api/mon-an/**`, nen khong sua security.
- Root cause `id_number_raw`: entity `DatPhong` co mapping `id_number_raw`, nhung DB runtime khong co column; cac derived query/getter hydrate full `DatPhong` lam Hibernate SELECT column nay.
- Cach sua Module 3: khong sua `DatPhong.java`, khong sua DB; them native projection toi thieu trong `DatPhongRepository` chi select `id`, `booking_code`, `status`, `nguoi_dung_id`.
- Room Service resolve booking bang projection theo user + `CHECKED_IN`, sau do gan FK vao `DonMon` bang `EntityManager.getReference(DatPhong.class, id)` de khong load full `DatPhong`.
- Kitchen/Billing response khong doc `DatPhong.bookingCode/details`; lay booking info va room number bang native query rieng theo `dat_phong_id`.
- Charge-to-room validate booking `CHECKED_IN` bang projection theo `datPhongId`, giu nguyen rule `ROOM_SERVICE`, `SERVED`, folio `OPEN`, native insert va duplicate check.
- Backend `./mvnw.cmd test` pass; backend `./mvnw.cmd -DskipTests package` pass.
- Frontend `npm run build` van fail 2 loi cu ngoai Module 3: `RoomTransferModal.tsx` va `phong.constant.ts`.
- Frontend `npm run lint` van fail 14 loi cu ngoai Module 3; file vua sua khong sinh loi lint moi.
