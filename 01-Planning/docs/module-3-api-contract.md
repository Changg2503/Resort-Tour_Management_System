# Module 3 API Contract

## Common

- Response body: `BaseResponse<T>` with `code`, `msg`, `data`.
- Frontend should use HTTP status first, then show `msg`.
- Do not parse SQL/constraint names. Backend maps known reservation slot conflicts to friendly 409.
- KOT status labels for UI:
  - `PENDING` = Cho xu ly
  - `PREPARING` = Dang che bien
  - `SERVED` = Da phuc vu
  - `CANCELLED` = Da huy

## Menu

- `GET /api/mon-an/nhom`
  - Role: public/authenticated.
  - Response: active category list.

- `GET /api/mon-an?nhomMonAnId={id}`
  - Role: public/authenticated.
  - Response: available menu item list.
  - Validation: unavailable item/category is not returned.

- `GET /api/mon-an/{id}`
  - Role: public/authenticated.
  - Response: available item detail.
  - Errors: `404` if item unavailable or not found.

## Order

- `POST /api/don-mon`
  - Role: authenticated customer/staff/admin.
  - Request: `orderType`, `items[{monAnId, quantity, note?}]`, optional `banAnId`, `datPhongId`, `bookingCode`, `chargeToRoom`, `note`.
  - Required: `orderType`, at least one item, each `quantity > 0`.
  - `ROOM_SERVICE`: backend resolves the current user's `CHECKED_IN` booking; frontend does not need to send booking id/code. If sent, backend verifies ownership.
  - `DINE_IN`: requires `banAnId`; table must have a `SEATED` reservation at current date/time. Walk-in must be created/seat first.
  - Response: `DonMonResponse`; initial status is `PENDING`.
  - Errors: `400` invalid data/unavailable item/no checked-in booking, `404` table/item not found, `409` dine-in table not seated.

## Reservation

- `GET /api/ban-an/kha-dung?reservationDate=YYYY-MM-DD&slotStart=HH:mm&slotEnd=HH:mm&partySize=n`
  - Role: public/authenticated.
  - Response: active tables with enough capacity and no overlap with occupying reservations.
  - Occupying statuses: `CONFIRMED`, `SEATED`.

- `POST /api/dat-ban`
  - Role: authenticated.
  - Request: `banAnId`, `reservationDate`, `slotStart`, `slotEnd`, `partySize`, `contactName`, optional `contactPhone`, `note`.
  - Response: `DatBanResponse`, status `CONFIRMED`.
  - Errors: `400` invalid time/capacity/input, `404` table not found, `409` overlap/duplicate slot.

- `PATCH /api/dat-ban/{id}/cancel`
  - Role: authenticated owner/staff/admin by current backend checks.
  - Valid from: `CONFIRMED` only.
  - Response: `DatBanResponse`, status `CANCELLED`.
  - Errors: `403` not owner, `400/404`.

## Kitchen

- `GET /api/don-mon/kitchen?status={OrderStatus}`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Response: order list sorted newest first.

- `PATCH /api/don-mon/{id}/status`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Request: `{ "status": "PENDING|PREPARING|SERVED|CANCELLED" }`.
  - Allowed transitions: `PENDING -> PREPARING`, `PREPARING -> SERVED`, `PENDING -> CANCELLED`.
  - History: writes `LichSuTrangThaiDon` in the same transaction; `SERVED` sets `servedAt`.
  - Errors: `400` missing status, `404` order not found, `422` invalid transition.

## Staff Reservation

- `GET /api/dat-ban/staff?reservationDate=YYYY-MM-DD&status={TableReservationStatus}`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Default date: today when omitted.
  - Response: reservations sorted by `slotStart`.

- `PATCH /api/dat-ban/{id}/status`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Request: `{ "status": "CONFIRMED|SEATED|COMPLETED|CANCELLED|NO_SHOW" }`.
  - Allowed transitions: `CONFIRMED -> SEATED`, `SEATED -> COMPLETED`, `CONFIRMED -> CANCELLED`, `CONFIRMED -> NO_SHOW`.
  - No-show: allowed only when server time is at or after `reservationDate + slotStart + 30 minutes`.
  - Errors: `400` missing status, `404`, `422` invalid transition/no-show too early.

- `PATCH /api/dat-ban/{id}/table`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Request: `{ "banAnId": "..." }`.
  - Valid statuses: `CONFIRMED`, `SEATED`.
  - Validation: target table exists, active, enough capacity, available in same slot.
  - Errors: `400`, `404`, `409`, `422`.

- `POST /api/dat-ban/staff/walk-in`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Request: same as create reservation: `banAnId`, `reservationDate`, `slotStart`, `slotEnd`, `partySize`, `contactName`, optional `contactPhone`, `note`.
  - Response: `DatBanResponse`, status `SEATED`.
  - Next step: use returned table/reservation context to create `DINE_IN` order.

## Billing

- `POST /api/don-mon/{id}/charge-to-room`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Conditions: order exists, `ROOM_SERVICE`, status `SERVED`, linked booking `CHECKED_IN`, folio `OPEN`, not already charged by `FOOD_ORDER + source_ref_id`.
  - Amount: always `DonMon.totalAmount` from backend.
  - Response: refreshed `DonMonResponse` with `folioCharged = true` after charge.
  - Errors: `400` invalid state/no folio/duplicate charge, `404` order not found.

- Pay-now/direct payment:
  - No complete Module 3 backend endpoint yet.
  - Frontend must not fake successful payment. UI may show disabled/pending integration state until Module 5 payment API is available.

## SSE

- `GET /api/don-mon/kitchen/stream`
  - Role: `FNB_STAFF`, `MANAGER`, `ADMIN`.
  - Auth: required through existing JWT security.
  - Content-Type: `text/event-stream`.
  - Events:
    - `connected`: initial connection message.
    - `kot-created`: payload `DonMonResponse`.
    - `kot-updated`: payload `DonMonResponse`.
  - Timeout: backend emitter timeout is 30 minutes. Frontend should reconnect.
  - Failure behavior: failed emitters are cleaned up; order create/update should not depend on frontend subscribers.

## Known Limitations

- DB `dat_ban.active_slot` currently releases only `CANCELLED` and `NO_SHOW`; `COMPLETED` still conflicts for exact same slot until schema is changed later.
- Extended KOT statuses `RECEIVED/READY/DELIVERED/BILLED` are not supported by current DB enum, so backend contract remains `PENDING/PREPARING/SERVED/CANCELLED`.
