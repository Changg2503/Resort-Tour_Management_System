# Kế hoạch Kiến trúc & Tối ưu Toàn diện: Quản trị Tồn kho Phòng & Đồng bộ Vòng đời Thanh toán

> **Mã tài liệu:** `EIS-G2-ARCH-PLAN-OPT-001`  
> **Traceability (Truy vết chuẩn RTM):**  
> - Use Cases: `UC06` (Tra cứu phòng), `UC07` (Đặt phòng trực tuyến), `UC08` (Đặt phòng tại quầy), `UC09` (Check-in/Gán phòng)  
> - Business Rules: `BR-BIZ-11` (Ngày lưu trú), `BR-BIZ-12` (STRICT CONCURRENCY - Chống Double Booking), `BR-BIZ-13` (Lock phòng thanh toán), `BR-BIZ-21` (Phòng Maintenance), `BR-BIZ-22` (Gán phòng vật lý khi Check-in), `PAY-01`, `PAY-02`, `PAY-07`

---

## 1. Đánh giá Khuyết tật Kiến trúc Cũ (Why the Naive Approach Fails)

Kế hoạch sơ bộ ban đầu dựa trên việc bổ sung câu query `countVacantByHangPhong_Id` với điều kiện `occupancyStatus = 'VACANT'` mắc phải **3 sai lầm chí mạng** về cả logic nghiệp vụ khách sạn lẫn hiệu năng hệ thống:

```
❌ KIẾN TRÚC CŨ (ANTI-PATTERN):
Khách xem/đặt phòng ────► Query Phong: occupancyStatus = 'VACANT' 
                          ├── SAI NGHIỆP VỤ: Phòng trống hôm nay KHÔNG CÓ NGHĨA trống tuần sau!
                          ├── SAI KIẾN TRÚC: Đặt phòng quản lý theo HẠNG PHÒNG, check-in mới gán PHÒNG VẬT LÝ (BR-BIZ-22).
                          ├── N+1 QUERY: Loop count từng hạng phòng & loop count khi đặt nhiều phòng.
                          └── RACE CONDITION: Đếm xong mới giữ -> 2 khách cùng thấy trống và cùng book -> Oversell!
```

| Tiêu chí | Tiếp cận ngây thơ cũ (Naive Query) | Giải pháp Kiến trúc Tối ưu (Engineered Flow) |
|---|---|---|
| **Bản chất nghiệp vụ** | Đếm phòng vật lý đang `VACANT` tại thời điểm hiện tại (Sai hoàn toàn với nghiệp vụ đặt trước theo ngày lưu trú). | Dựa trên ma trận tồn kho `ton_kho_phong (allotment - sold)` theo từng đêm `[checkIn, checkOut)`. |
| **Bảo vệ Concurrency** | Check trước (`SELECT COUNT`) rồi mới Insert/Update -> Concurrency Gap (Race condition). | **Atomic Conditional Mutation** (`UPDATE ... SET sold = sold + K WHERE sold + K <= allotment`). Zero gap! |
| **Hiệu năng Database** | N+1 queries khi hiển thị danh sách phòng + N queries lặp trong `for-loop` đặt phòng. | **1 Single Aggregate Query** lấy tồn kho cho cả danh sách; **1 Single Batch SQL** giữ toàn bộ số phòng. |
| **Vòng đời Thanh toán** | Popup polling mù quáng, payment `INITIATED` cũ bị bỏ quên khi lễ tân thu quầy -> popup hiện sai. | **Cascade State Invalidation** + **Dual-Check Protocol** (server) + **Cross-Tab Lifecycle Sync** (client). |

---

## 2. Kiến trúc Tối ưu Tổng thể (The Target Architecture)

```
┌──────────────────────────────────────────────────────────────────────────────────────────────────┐
│                                 MODULE 1: ROOM INVENTORY ENGINE                                 │
└──────────────────────────────────────────────────────────────────────────────────────────────────┘

   [Client: Rooms.tsx / DatPhongPage.tsx]
           │ (checkIn, checkOut, hangPhongIds)
           ▼
   [HangPhongController] ──► [HangPhongServiceImpl]
                                    │
                                    ▼ (1 Single Query Batch)
                         [TonKhoPhongRepository]
                                    │
    ┌───────────────────────────────┴───────────────────────────────┐
    │ SELECT hang_phong_id, MIN(allotment - sold) AS so_phong_trong  │
    │ FROM ton_kho_phong                                            │
    │ WHERE stay_date >= :checkIn AND stay_date < :checkOut         │
    │ GROUP BY hang_phong_id                                        │
    └───────────────────────────────────────────────────────────────┘
                                    │
                                    ▼ O(1) Map Lookup
   [HangPhongResponse]: Trả về tồn kho thực tế theo khoảng ngày, giới hạn picker UI ngay lập tức!


   Khi Đặt Phòng (1 hay nhiều phòng / nhiều hạng cùng lúc):
   [DatPhongServiceImpl.taoDatPhongInternal()]
           │
           ▼ (Atomic Batch Reservation - Không SELECT trước)
    ┌───────────────────────────────────────────────────────────────┐
    │ UPDATE ton_kho_phong                                          │
    │ SET sold = sold + :soLuong                                    │
    │ WHERE hang_phong_id = :hId                                    │
    │   AND stay_date >= :checkIn AND stay_date < :checkOut         │
    │   AND (sold + :soLuong) <= allotment                          │
    └───────────────────────────────────────────────────────────────┘
           ├── Updated Rows == nights  ──► Giữ phòng THÀNH CÔNG (Không cần lock bi quan)
           └── Updated Rows <  nights  ──► HẾT PHÒNG! Rollback ngay lập tức! (Zero Overhead)


┌──────────────────────────────────────────────────────────────────────────────────────────────────┐
│                             MODULE 2: PAYMENT LIFECYCLE & SYNC FLOW                             │
└──────────────────────────────────────────────────────────────────────────────────────────────────┘

   [Lễ tân thu tiền tại quầy / Webhook SePay thành công]
           │
           ▼
   [DatPhongServiceImpl.xacNhanThanhToanTaiQuay()]
           │
           ├── 1. datPhong.setStatus(CONFIRMED)
           ├── 2. thanhToanFactory.ghiNhanThuTaiQuay(...)
           └── 3. thanhToanRepository.cancelPendingPaymentsOfBooking(datPhongId) ◄── [TỰ ĐỘNG DỌN DẸP]
                                                                                      (Hủy mọi session QR cũ)

   [Client phía Khách hàng (Đang mở tab cũ / Reload lại)]:
           │
           ├── Hook [usePendingPayment]: Lắng nghe StorageEvent + window.visibilitychange (Tab Active)
           │                                 │
           │                                 ▼
           ├── Gọi [layTrangThai(paymentCode)]
           │           │
           │           ▼
           │     Backend [ThanhToanServiceImpl]: Dual-Check
           │     Nếu payment = INITIATED nhưng datPhong.status == CONFIRMED
           │     ──► Tự động đổi payment = CANCELLED và trả về status mới!
           │
           ▼
   [PendingPaymentBanner]: Nhận status !== INITIATED 
           ├── clearPendingPayment() (Xóa LocalStorage tức thì)
           ├── Đóng Modal QR SePay
           └── Kích hoạt [PaymentSuccessModal] báo khách đã thanh toán thành công!
```

---

## 3. Kế hoạch Triển khai Chi tiết

### PHẦN 1: Tối ưu Tồn kho & Đặt phòng Hiệu năng cao (Room Inventory Engine)

#### 🔧 BƯỚC 1: Nâng cấp `TonKhoPhongRepository.java` — Xử lý Giữ chỗ Đa phòng & Batch Aggregate
**File:** [`TonKhoPhongRepository.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/repository/TonKhoPhongRepository.java)

- **Vấn đề cũ:** `giuCho` chỉ cộng 1 phòng (`sold = sold + 1`), không hỗ trợ khách đặt số lượng $K$ phòng; `HangPhongService` không có hàm lấy tồn kho theo dải ngày.
- **Giải pháp tối ưu:**
  1. Thêm method `giuChoSoLuong`: Cho phép cộng nguyên tử `:soLuong` phòng với điều kiện `sold + :soLuong <= allotment`.
  2. Thêm method `traChoSoLuong`: Hoàn trả nguyên tử `:soLuong` phòng khi huỷ/đổi đơn.
  3. Thêm Projection Query `findAvailabilityByRange`: Gom toàn bộ tồn kho của danh sách hạng phòng trong dải ngày thành **1 câu SQL duy nhất**.

```java
package com.dev.backend.repository;

import com.dev.backend.dto.response.HangPhongAvailabilityProjection;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;

public interface TonKhoPhongRepository extends JpaRepository<TonKhoPhong, HangPhongNgayId> {

    /**
     * @trace UC06, UC07 | BR-BIZ-11, BR-BIZ-12
     * Lấy số phòng trống khả dụng nhỏ nhất trong khoảng [checkIn, checkOut) cho một tập hạng phòng.
     * 1 câu query duy nhất, triệt tiêu hoàn toàn N+1 query.
     */
    @Query(value = """
            SELECT tk.hang_phong_id AS hangPhongId,
                   MIN(tk.allotment - tk.sold) AS soPhongTrong
            FROM ton_kho_phong tk
            WHERE tk.hang_phong_id IN (:hangPhongIds)
              AND tk.stay_date >= :checkIn
              AND tk.stay_date < :checkOut
            GROUP BY tk.hang_phong_id
            """, nativeQuery = true)
    List<HangPhongAvailabilityProjection> findAvailabilityByRange(
            @Param("hangPhongIds") List<String> hangPhongIds,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut);

    /**
     * @trace UC07, UC08 | BR-BIZ-12, BR-BIZ-13
     * Giữ nguyên tử K phòng cho mỗi đêm trong dải ngày.
     * Trả về số dòng cập nhật. Nếu != số đêm -> Hết phòng ở ít nhất 1 đêm.
     */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong
            SET sold = sold + :soLuong
            WHERE hang_phong_id = :hangPhongId
              AND stay_date >= :checkIn
              AND stay_date < :checkOut
              AND (sold + :soLuong) <= allotment
            """, nativeQuery = true)
    int giuChoSoLuong(@Param("hangPhongId") String hangPhongId,
                      @Param("checkIn") LocalDate checkIn,
                      @Param("checkOut") LocalDate checkOut,
                      @Param("soLuong") int soLuong);

    /**
     * @trace UC07, UC08 | BR-BIZ-12
     * Hoàn trả K phòng khi huỷ đơn hoặc đổi lịch.
     */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong
            SET sold = GREATEST(0, sold - :soLuong)
            WHERE hang_phong_id = :hangPhongId
              AND stay_date >= :checkIn
              AND stay_date < :checkOut
            """, nativeQuery = true)
    int traChoSoLuong(@Param("hangPhongId") String hangPhongId,
                      @Param("checkIn") LocalDate checkIn,
                      @Param("checkOut") LocalDate checkOut,
                      @Param("soLuong") int soLuong);
}
```

---

#### 🔧 BƯỚC 2: Tạo DTO Projection `HangPhongAvailabilityProjection.java`
**File:** `05_Development/backend/src/main/java/com/dev/backend/dto/response/HangPhongAvailabilityProjection.java`

```java
package com.dev.backend.dto.response;

/**
 * @trace UC06 | BR-BIZ-11
 * Spring Data JPA Projection hứng kết quả aggregate tồn kho dải ngày.
 */
public interface HangPhongAvailabilityProjection {
    String getHangPhongId();
    Integer getSoPhongTrong();
}
```

---

#### 🔧 BƯỚC 3: Tối ưu `HangPhongServiceImpl.java` — Batch Enrichment thay vì N+1
**File:** [`HangPhongServiceImpl.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/service/impl/HangPhongServiceImpl.java)

- Cung cấp overload method lấy danh sách kèm ngày: `getAll(LocalDate checkIn, LocalDate checkOut)`.
- Thực hiện:
  1. Lấy danh sách hạng phòng.
  2. Gom tất cả `hangPhongIds`.
  3. Gọi `tonKhoPhongRepository.findAvailabilityByRange(ids, checkIn, checkOut)` đúng **1 lần**.
  4. Map kết quả vào DTO bằng HashMap $O(1)$.
  5. Nếu không truyền ngày, mặc định tính cho đêm hôm nay (`today` -> `today + 1`).

---

#### 🔧 BƯỚC 4: Tái cấu trúc `DatPhongServiceImpl.java` — Atomic Batch Reservation
**File:** [`DatPhongServiceImpl.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/service/impl/DatPhongServiceImpl.java)

- **Khắc phục lỗi logic:** Hiện tại `DatPhongServiceImpl` chỉ gọi `giuPhong` 1 lần cho `hangPhong.getId()` dù khách đặt nhiều phòng hoặc nhiều hạng.
- **Quy trình mới:**
  1. Thống kê số lượng phòng cần đặt theo từng `hangPhongId`:
     `Map<String, Long> demandMap = hangPhongIdList.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));`
  2. Khởi tạo tồn kho nếu thiếu (`khoiTaoNeuThieu`).
  3. Lặp qua từng hạng phòng trong `demandMap`, thực thi `giuChoSoLuong(hId, checkIn, checkOut, count.intValue())`.
  4. Nếu số đêm giữ được `!= nights` -> Ném ngay `CommonException(HttpStatus.CONFLICT, "Hạng phòng ... không đủ phòng trống...")`.
  5. Transaction tự động rollback toàn bộ, không có bất kỳ trạng thái dở dang nào được lưu lại.

---

### PHẦN 2: Khép kín Vòng đời Thanh toán & Đồng bộ Realtime (Payment Lifecycle Engine)

#### 🔧 BƯỚC 5: Xóa bỏ Session Thanh toán Rác khi Lễ tân Thu Quầy
**File:** [`ThanhToanRepository.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/repository/ThanhToanRepository.java) & [`DatPhongServiceImpl.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/service/impl/DatPhongServiceImpl.java)

- Trong `ThanhToanRepository.java`, thêm query huỷ session chờ:
```java
/**
 * @trace UC08 | PAY-02, PAY-07
 * Khi đơn đã thanh toán tại quầy hoặc huỷ, chuyển toàn bộ payment INITIATED trước đó sang CANCELLED
 */
@Modifying
@Query("UPDATE ThanhToan t SET t.status = 'CANCELLED' WHERE t.datPhong.id = :datPhongId AND t.status = 'INITIATED'")
int cancelPendingPaymentsOfBooking(@Param("datPhongId") String datPhongId);
```
- Trong `DatPhongServiceImpl.xacNhanThanhToanTaiQuay()`:
  Sau khi gọi `thanhToanFactory.ghiNhanThuTaiQuay(...)`, gọi ngay:
  `thanhToanRepository.cancelPendingPaymentsOfBooking(datPhong.getId());`
  -> **Triệt tiêu tận gốc** mã QR chuyển khoản đang trôi nổi trên trình duyệt của khách!

---

#### 🔧 BƯỚC 6: Dual-Check Protocol tại `ThanhToanServiceImpl.java`
**File:** [`ThanhToanServiceImpl.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/service/impl/ThanhToanServiceImpl.java)

Khi client gọi API polling `GET /api/thanh-toan/{paymentCode}/status`:
```java
// Nếu bản ghi thanh toán vẫn là INITIATED nhưng đơn phòng cha đã CONFIRMED (do quầy thu tiền)
if (thanhToan.getStatus() == PaymentStatus.INITIATED && thanhToan.getDatPhong() != null) {
    if (thanhToan.getDatPhong().getStatus() == BookingStatus.CONFIRMED) {
        thanhToan.setStatus(PaymentStatus.CANCELLED);
        thanhToanRepository.save(thanhToan);
    }
}
```
Đồng thời, thêm trường `bookingStatus` vào `ThanhToanResponse.java` để client có căn cứ kép (Dual Evidence).

---

#### 🔧 BƯỚC 7: Nâng cấp Client Storage & Tab Sync (`pendingPayment.ts` & `PendingPaymentBanner.tsx`)
**Files:** 
- [`pendingPayment.ts`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/components/payment/pendingPayment.ts)
- [`PendingPaymentBanner.tsx`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/components/payment/PendingPaymentBanner.tsx)

1. **Visibility Change Revalidation:**
   Khi khách chuyển tab và quay lại (`document.addEventListener('visibilitychange')`), nếu tab active (`!document.hidden`), kích hoạt re-check trạng thái payment ngay lập tức.
2. **Dual Condition Cleanup:**
   Khi gọi `thanhToanService.layTrangThai(paymentCode)`:
   Nếu `p.status !== 'INITIATED'` HOẶC `p.bookingStatus === 'CONFIRMED'`:
   - Lập tức gọi `clearPendingPayment()`.
   - Nếu `p.bookingStatus === 'CONFIRMED'` -> Bật `PaymentSuccessModal` thông báo cho khách: *"Đơn đặt phòng của bạn đã được xác nhận thanh toán thành công!"*
   - Tự động đóng hoàn toàn popup QR SePay.

---

### PHẦN 3: Giao diện Khách hàng & Lễ tân (Frontend Reactive UI)

#### 🔧 BƯỚC 8: Đồng bộ Type & UI Selection Boundary
**Files:**
- [`hang-phong.interface.ts`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/types/hang-phong.interface.ts)
- `Rooms.tsx` & `DatPhongPage.tsx`

1. Thêm `soPhongTrong: number` vào `HangPhongResponse`.
2. Trên UI đặt phòng (cả Guest và Lễ tân):
   - Khi chọn ngày `checkIn` / `checkOut`, trigger reload tồn kho theo dải ngày.
   - Trường chọn số lượng phòng (Number Input / Counter): Set `max = room.soPhongTrong`.
   - Nếu `room.soPhongTrong === 0`: Disable nút "Đặt phòng", hiển thị nhãn `"Hết phòng cho ngày đã chọn"`.
   - Ngăn chặn triệt để trường hợp người dùng cố tình nhập số lượng vượt quá số phòng trống trước khi gửi request xuống backend.

---

## 4. Bảng So sánh Hiệu năng & Rủi ro (Benchmark & Matrix)

| Kịch bản | Thiết kế Cũ (Naive Query) | Thiết kế Mới Đề xuất (Optimized Engine) |
|---|---|---|
| **Hiển thị Catalog 10 hạng phòng** | **21 câu queries** (1 query lấy list + 10 query count tổng + 10 query count vacant). | **2 câu queries** (1 query lấy list + 1 batch query aggregate tồn kho). Giảm **90%** tải DB. |
| **Đặt 3 phòng cùng lúc** | Loop SELECT count 3 lần + cố giữ 1 phòng (sai sót). Dễ bị race condition khi 10 user book cùng mili-giây. | **1 câu Atomic UPDATE** có điều kiện. Nếu còn phòng thì giữ trọn vẹn, hết phòng rollback ngay. Concurrency an toàn 100%. |
| **Lễ tân xác nhận tại quầy** | Payment session cũ vẫn `INITIATED`, tab của khách tiếp tục polling vô nghĩa, popup nhảy liên tục. | Payment cũ bị huỷ ngay lập tức. Tab khách tự động lắng nghe, xoá storage và hiển thị Modal thành công mượt mà. |

---

## 5. Danh sách File Cần Thay đổi (Execution Checklist)

### Backend
- [ ] [`TonKhoPhongRepository.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/repository/TonKhoPhongRepository.java): Thêm `findAvailabilityByRange`, `giuChoSoLuong`, `traChoSoLuong`.
- [ ] `HangPhongAvailabilityProjection.java`: Tạo interface projection Spring Data.
- [ ] [`HangPhongServiceImpl.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/service/impl/HangPhongServiceImpl.java): Thêm enrichment dải ngày qua batch lookup.
- [ ] [`HangPhongResponse.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/dto/response/HangPhongResponse.java): Thêm trường `soPhongTrong: Long`.
- [ ] [`DatPhongServiceImpl.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/service/impl/DatPhongServiceImpl.java): Thay đổi giữ phòng theo demandMap + gọi huỷ payment session cũ khi quầy thu tiền.
- [ ] [`ThanhToanRepository.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/repository/ThanhToanRepository.java): Thêm `cancelPendingPaymentsOfBooking`.
- [ ] [`ThanhToanServiceImpl.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/service/impl/ThanhToanServiceImpl.java): Thêm Dual-Check logic trong `layTrangThai`.
- [ ] [`ThanhToanResponse.java`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/backend/src/main/java/com/dev/backend/dto/response/ThanhToanResponse.java): Thêm `bookingStatus: BookingStatus`.

### Frontend
- [ ] [`hang-phong.interface.ts`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/types/hang-phong.interface.ts): Khai báo `soPhongTrong: number`.
- [ ] [`thanh-toan.interface.ts`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/types/thanh-toan.interface.ts): Bổ sung `bookingStatus?: string`.
- [ ] [`PendingPaymentBanner.tsx`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/components/payment/PendingPaymentBanner.tsx): Lắng nghe `visibilitychange` + xử lý đóng popup và clear storage khi `bookingStatus === 'CONFIRMED'`.
- [ ] [`Rooms.tsx`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/page/Rooms.tsx): Giới hạn picker số lượng phòng theo `soPhongTrong`.
- [ ] [`DatPhongPage.tsx`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/05_Development/frontend/src/page/admin/DatPhongPage.tsx): Hiển thị và giới hạn số lượng phòng tại quầy theo dải ngày.
