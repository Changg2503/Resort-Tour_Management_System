# Truy vết luồng code: Đặt phòng → Thanh toán → Lễ tân xác nhận → Check-in

> **Traceability:** UC06 (Tra cứu phòng), UC07 (Đặt phòng online), UC08 (Đặt phòng tại quầy), UC09 (Check-in)
> · BR-BIZ-11, BR-BIZ-12 (chống double booking), BR-BIZ-21 (phòng hỏng / ngừng hoạt động), BR-BIZ-22 (gán phòng vật lý khi check-in)
> · PAY-01, PAY-02, PAY-03, PAY-07
>
> Tài liệu ghi theo **tên hàm** (không ghi số dòng vì số dòng đổi liên tục). Muốn nhảy tới code: `Ctrl+Shift+F` tìm đúng tên hàm.

---

## 0. Quy ước chung: đọc 1 chức năng bất kỳ theo thứ tự này

```
FRONTEND                                                     BACKEND
Page (.tsx) → Hook (hooks/useXxx.ts) → Service FE ──HTTP──► Controller → ServiceImpl (logic) → Repository → MySQL
              (state + xử lý UI)      (services/xxxService.ts)  (chỉ nhận/trả)  (nghiệp vụ, transaction)  (query)
```

| Lớp | Thư mục | Vai trò | Khi review hỏi... |
|---|---|---|---|
| Page | `frontend/src/page/` | Giao diện, ghép component | "Màn hình này ở đâu?" |
| Hook | `frontend/src/hooks/` | State, validate phía client, gọi service | "Bấm nút thì chạy gì?" |
| Service FE | `frontend/src/services/` | Khai báo URL API | "Gọi API nào?" |
| `http.ts` | `frontend/src/services/http.ts` | Axios chung, interceptor gắn token, `baseURL=/api` (vite proxy sang `localhost:8080`) | "Token gắn ở đâu?" |
| Controller | `backend/.../controller/` | Map URL, phân quyền `@PreAuthorize` | "API này ai được gọi?" |
| ServiceImpl | `backend/.../service/impl/` | **Toàn bộ logic nghiệp vụ**, `@Transactional` | "Logic xử lý ở đâu?" |
| Repository | `backend/.../repository/` | Query DB (JPA / native SQL) | "Ghi vào bảng nào?" |

**Mẹo tìm nhanh:** biết URL → tìm URL trong `services/*.ts` (FE) và trong `controller/` (BE). Biết tên bảng → tìm trong `repository/` hoặc `entity/`.

---

## 1. Khách xem danh sách phòng (UC06)

| # | File | Hàm | Làm gì |
|---|---|---|---|
| 1 | `frontend/src/page/Rooms.tsx` (route `/rooms`) | — | Ô tìm kiếm + danh sách `RoomCard` |
| 2 | `frontend/src/hooks/useRooms.ts` | `load()` | Gom filter + khoảng ngày `checkIn/checkOut` |
| 3 | `frontend/src/services/hangPhongService.ts` | `filter()` | `POST /api/hang-phong/filter?checkIn=&checkOut=` |
| 4 | `backend/.../controller/HangPhongController.java` | `filter()` | Nhận request |
| 5 | `backend/.../service/impl/HangPhongServiceImpl.java` | `filterHangPhong()` → `enrichAvailability()` | Lọc, phân trang, gắn `soPhongTrong` cho từng hạng |
| 6 | `backend/.../repository/TonKhoPhongRepository.java` | `findAvailabilityByRange()` | **1 câu SQL** cho cả trang: `MIN(allotment - sold)` qua các đêm `[checkIn, checkOut)` |

→ `RoomCard` (`components/room/RoomCard.tsx`) dùng `soPhongTrong` để khóa nút "Chọn" khi hết phòng.
`useRooms.getRemainingRooms()` trừ đi số slot khác đã chọn cùng hạng → khách không chọn quá số phòng còn lại.

---

## 2. Khách tạo đơn (UC07) — bước quan trọng nhất

### 2.1 Frontend

| # | File | Hàm | Làm gì |
|---|---|---|---|
| 1 | `hooks/useRooms.ts` | `handleContinue()` | Lưu phòng đã chọn, chuyển sang `/booking/payment` |
| 2 | `page/BookingPayment.tsx` + `hooks/useBookingPayment.ts` | `handleProceedToPayment()` | Form thông tin khách → bấm "Thanh toán" |
| 3 | `services/datPhongService.ts` | `taoDatPhong()` | `POST /api/dat-phong`, body có `hangPhongIds: [...]` — **mỗi phần tử = 1 phòng** |

### 2.2 Backend

| # | File | Hàm |
|---|---|---|
| 4 | `controller/DatPhongController.java` | `taoDatPhong()` |
| 5 | `service/impl/DatPhongServiceImpl.java` | `taoDatPhong()` → `taoDatPhongInternal()` |

Bên trong `taoDatPhongInternal()` — **1 transaction**, lỗi ở đâu rollback toàn bộ:

1. **Validate:** ngày, số người, SĐT, email, consent; giới hạn số đơn đang chờ thanh toán / email-SĐT (`assertPendingLimit`, PAY-12).
2. **Tính tiền:** giá × (1 + VAT%) × số đêm.
3. **Giữ phòng (BR-BIZ-12):** gom `hangPhongIds` thành `demandMap` (hạng → số lượng), mỗi hạng gọi `giuPhong()`:
   - `TonKhoPhongRepository.khoiTaoNeuThieu()` — tạo dòng tồn kho cho đêm chưa có (allotment = số phòng `IN_SERVICE`).
   - `TonKhoPhongRepository.giuChoSoLuong()` — `UPDATE ton_kho_phong SET sold = sold + K WHERE ... AND sold + K <= allotment`.
   - Số đêm giữ được ≠ số đêm cần → `CommonException(409 CONFLICT)` → rollback.
4. **Ghi DB:**
   - `datPhongRepository.save()` → bảng `dat_phong` (status `PENDING`)
   - `chiTietDatPhongRepository.save()` mỗi phòng → bảng `chi_tiet_dat_phong` (chưa gán phòng vật lý)
5. **Tạo QR:** `service/payment/ThanhToanFactory.java` → `taoHoacLayChoDatPhong()` → bảng `thanh_toan` (status `INITIATED`).

> **Vì sao không bị đặt trùng?** Câu `UPDATE ... WHERE sold + K <= allotment` là nguyên tử: 2 khách tranh phòng cuối thì MySQL khóa dòng, chỉ 1 UPDATE thỏa điều kiện. Không có bước "đếm trước rồi mới ghi" nên không có khe hở race condition.
> Bằng chứng: test `taoDatPhong_donSauKhiHetPhong_conflict` trong `DatPhongInventoryIntegrationTest`.

---

## 3. Khách thanh toán QR — hệ thống tự xác nhận (PAY-01)

| # | File | Hàm | Làm gì |
|---|---|---|---|
| 1 | `frontend/src/components/payment/SepayPaymentPanel.tsx` | polling `useEffect` | Hiện QR, 3s/lần gọi `GET /api/thanh-toan/{code}` |
| 2a | `controller/SepayWebhookController.java` | `POST /api/webhooks/sepay` | SePay báo tiền về |
| 2b | `controller/ThanhToanController.java` | `POST /api/thanh-toan/{code}/kiem-tra` | Khách bấm "Tôi đã chuyển khoản" → backend tự hỏi SePay |
| 3 | `service/payment/PaymentConfirmer.java` | `confirm()` | Khóa dòng `thanh_toan`, kiểm tra đủ tiền → `SUCCEEDED` |
| 4 | `service/impl/DatPhongServiceImpl.java` | `xacNhanDaThanhToan()` | `dat_phong` → `CONFIRMED`, gửi email |

**Nhánh hết hạn (PAY-03):**
`scheduler/PaymentExpiryScheduler.java` (60s/lần) → `service/payment/PaymentExpirer.java#expire()` → `DatPhongServiceImpl.huyDoQuaHanThanhToan()` → đơn `CANCELLED` + **trả lại toàn bộ phòng** (`traPhong()` → `TonKhoPhongRepository.traChoSoLuong()`).

**Popup nhắc thanh toán khi khách lỡ đóng tab:** `components/payment/PendingPaymentBanner.tsx` + `pendingPayment.ts` (localStorage, kiểm tra lại khi khách quay lại tab).

---

## 4. Lễ tân xem danh sách đơn (UC08)

| # | File | Hàm | Làm gì |
|---|---|---|---|
| 1 | `frontend/src/page/admin/DatPhongPage.tsx` (route `/admin/dat-phong`) | `loadData()` | |
| 2 | `services/datPhongService.ts` | `layTatCaDatPhongAdmin()` | `GET /api/dat-phong/admin/all?page=&size=&search=&status=` |
| 3 | `controller/DatPhongController.java` | `layTatCaDatPhongAdmin()` | `@PreAuthorize` RECEPTIONIST / MANAGER / ADMIN |
| 4 | `service/impl/DatPhongServiceImpl.java` | `layTatCaDatPhongAdmin()` | Dựng `Specification` lọc → `datPhongRepository.findAll(spec, pageable)` |

---

## 5. Lễ tân thu tiền tại quầy (PAY-07)

| # | File | Hàm | Làm gì |
|---|---|---|---|
| 1 | `page/admin/DatPhongPage.tsx` | `handleConfirmBooking()` | |
| 2 | `services/datPhongService.ts` | `xacNhanThanhToanTaiQuay()` | `POST /api/dat-phong/admin/{id}/xac-nhan?method=CASH` |
| 3 | `controller/DatPhongController.java` | `xacNhanThanhToanTaiQuay()` | |
| 4 | `service/impl/DatPhongServiceImpl.java` | `xacNhanThanhToanTaiQuay()` | ① `ThanhToanFactory.ghiNhanThuTaiQuay()` → 1 dòng `thanh_toan` `SUCCEEDED` ② `ThanhToanRepository.cancelPendingPaymentsOfBooking()` → QR cũ thành `CANCELLED` ③ `dat_phong` → `CONFIRMED` ④ audit log + email |
| 5 | Tab của khách: `PendingPaymentBanner.tsx` | | Lần poll sau thấy `bookingStatus = CONFIRMED` → đóng QR, hiện "Đặt phòng thành công" |

**Đặt phòng tại quầy (walk-in):** `page/admin/DatPhongTaiQuayPage.tsx` + `hooks/useDatPhongTaiQuay.ts` → `POST /api/dat-phong/admin/walk-in` → cùng hàm `taoDatPhongInternal()` ở mục 2 (tham số `donOnline = false`: không tạo QR, không bắt buộc email).

---

## 6. Check-in — gán phòng vật lý (UC09, BR-BIZ-22)

| # | File | Hàm | Làm gì |
|---|---|---|---|
| 1 | `page/admin/CheckInBookingOnlinePage.tsx` | dropdown chọn phòng | Chỉ liệt kê phòng **đang hoạt động + còn trống** (`lib/phong.ts#isPhongCoTheGan`) |
| 2 | `services/datPhongService.ts` | `checkInLuuTru()` | `POST /api/dat-phong/admin/{id}/check-in` |
| 3 | `controller/DatPhongController.java` | `checkIn()` | |
| 4 | `service/impl/DatPhongServiceImpl.java` | `checkInLuuTru()` | Kiểm tra ngày nhận phòng → `assertPhongCoTheGan()` (phòng phải `IN_SERVICE` + `VACANT`) → gán `chi_tiet_dat_phong.phong_id` → phòng `OCCUPIED` → lưu khai báo lưu trú (CCCD mã hóa) → đơn `CHECKED_IN` → tự tạo folio |

Đổi phòng khi đang ở: `doiPhongLuuTru()` — cũng gọi `assertPhongCoTheGan()`.

> Frontend lọc chỉ để **hiển thị** cho tiện; chốt chặn thật là `assertPhongCoTheGan()` ở backend (gọi API trực tiếp vẫn bị chặn).

---

## 7. Quản lý trạng thái phòng → đồng bộ tồn kho (BR-BIZ-21)

Phòng **hỏng hóc** (`OUT_OF_ORDER`) hoặc **ngừng hoạt động** (`OUT_OF_SERVICE`) thì không bán được → số phòng có thể bán của hạng phải giảm theo.

| # | File | Hàm | Làm gì |
|---|---|---|---|
| 1 | `page/admin/PhongPage.tsx` → `components/admin/room/PhongStatusModal.tsx` | | Đổi trạng thái vận hành |
| 2 | `controller/PhongController.java` | | `PATCH /api/phong/{id}/trang-thai` |
| 3 | `service/impl/PhongServiceImpl.java` | `updateTrangThai()` (+ `createPhong`, `updatePhong` khi đổi hạng, `deletePhong`) | Lưu phòng → `dongBoTonKho()` |
| 4 | `repository/TonKhoPhongRepository.java` | `dongBoAllotment()` | Các đêm từ hôm nay: `allotment = GREATEST(sold, số phòng IN_SERVICE)` |
| 5 | | `countDemDaBanVuotSoPhong()` | Đã bán nhiều hơn số phòng còn hoạt động → trả kèm cảnh báo cho lễ tân sắp xếp lại đơn |

Khi backend khởi động: `config/TonKhoPhongSyncRunner.java` chạy `dongBoAllotmentTatCa()` 1 lần để sửa dữ liệu tồn kho đã lệch từ trước.

---

## 8. Bảng DB liên quan

| Bảng | Ý nghĩa | Ghi ở bước |
|---|---|---|
| `hang_phong` | Hạng phòng (giá, VAT, sức chứa) | — |
| `phong` | Phòng vật lý: `occupancy_status`, `housekeeping_status`, `service_status` | 6, 7 |
| `ton_kho_phong` | (hạng, ngày) → `allotment` (bán được), `sold` (đã bán) | 2, 3, 7 |
| `dat_phong` | Đơn đặt: status `PENDING → CONFIRMED → CHECKED_IN → CHECKED_OUT` (hoặc `CANCELLED` / `NO_SHOW`) | 2, 3, 5, 6 |
| `chi_tiet_dat_phong` | Mỗi dòng = 1 phòng của đơn; `phong_id` gán khi check-in | 2, 6 |
| `thanh_toan` | Giao dịch: `INITIATED → SUCCEEDED / FAILED / CANCELLED` | 2, 3, 5 |
| `khai_bao_luu_tru` | Khai báo lưu trú (CCCD mã hóa AES) | 6 |

---

## 9. Test chứng minh

`backend/src/test/java/com/dev/backend/service/impl/DatPhongInventoryIntegrationTest.java` (chạy trên MySQL local):

```
cd 05_Development/backend
.\mvnw.cmd test "-Dtest=DatPhongInventoryIntegrationTest"
```

| Nhóm | Test tiêu biểu |
|---|---|
| Đặt quá số lượng | `taoDatPhong_motDonVuotSoPhong_conflict`, `taoDatPhong_donSauKhiHetPhong_conflict`, `taoDatPhong_trungMotDemHetPhong_conflict` |
| Trả phòng | `huyDoQuaHanThanhToan_traLaiDuSoPhong`, `huyDoQuaHanThanhToan_xongDatLaiDuoc` |
| Phòng hỏng / ngừng hoạt động | `ngungHoatDongPhong_giamAllotment_chanDatQua`, `hongHocPhong_giamAllotment_suaXongTangLai`, `ngungHoatDongPhong_daBanHet_canhBaoVuotSoPhong` |
| Check-in | `checkIn_phongNgungHoatDong_biTuChoi`, `checkIn_phongDangCoKhach_biTuChoi` |
