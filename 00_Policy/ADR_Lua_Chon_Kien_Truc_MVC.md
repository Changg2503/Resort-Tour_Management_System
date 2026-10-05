# Quyết định Kiến trúc & Hướng dẫn Lựa chọn Kiến trúc MVC (Model-View-Controller)
## Architecture Decision Record & Traceable Execution Guide

| Field | Value |
|-------|-------|
| **Document ID** | `POLICY-ARCH-ADR-001` |
| **Version** | `2.0` |
| **Date** | `2026-09-30` |
| **Status** | `Approved` |
| **Document Owner** | `Ban Kiến trúc & Phát triển Phần mềm` |
| **Author** | `Senior Solutions Architect` |
| **Reviewed by** | `Tech Lead & DPO` |
| **Based on Standard** | `Engineering Documentation Standard (EDS) v2.0 — PrivacyOps CASE 2.0` |

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | Solution Architect | Khởi tạo tài liệu ADR lựa chọn Kiến trúc MVC kèm phương pháp Code Truy Vết cho người không chuyên code |

---

## MỤC LỤC

1. [Bối cảnh & Vấn đề Cần Giải quyết](#1-bối-cảnh--vấn-đề-cần-giải-quyết)
2. [Giải thích Mô hình MVC cho Người Không Chuyên Code](#2-giải-thích-mô-hình-mvc-cho-người-không-chuyên-code)
3. [So sánh Các Phương án Kiến trúc](#3-so-sánh-các-phương-án-kiến-trúc)
4. [Quyết định Kiến trúc & Lý do Lựa chọn](#4-quyết-định-kiến-trúc--lý-do-lựa-chọn)
5. [Ma trận Truy vết Kiến trúc (Architecture Traceability Matrix)](#5-ma-trận-truy-vết-kiến-trúc-architecture-traceability-matrix)
6. [Kịch bản Code Truy Vết Thực Tế (Traceable Code Flow Example)](#6-kịch-bản-code-truy-vết-thực-tế-traceable-code-flow-example)
7. [Đánh giá Hệ quả & Tuân thủ Pháp lý (CASE 2.0)](#7-đánh-giá-hệ-quả--tuân-thủ-pháp-lý-case-20)
8. [AI Prompt Constraint (CASE 2.0)](#8-ai-prompt-constraint-case-20)

---

## 1. Bối cảnh & Vấn đề Cần Giải quyết

Trong quá trình phát triển hệ thống Quản lý Khách sạn (Hotel Management System), dự án đặt ra các yêu cầu khắt khe:
- Hệ thống cần xử lý nhiều nghiệp vụ quan trọng: Đặt phòng quầy, quản lý phòng, thanh toán, quản lý thông tin cư trú khách hàng (PII).
- Đội ngũ dự án bao gồm cả nhân sự kỹ thuật và các bên liên quan phi kỹ thuật (Business Analyst, Tester, Manager, DPO - Nhân viên bảo vệ dữ liệu).
- Cần một kiến trúc **rõ ràng, tách biệt trách nhiệm**, dễ dàng kiểm tra, bảo trì và quan trọng nhất là **có khả năng truy vết dữ liệu (Data Traceability)** từ Giao diện người dùng tới Cơ sở dữ liệu.

---

## 2. Giải thích Mô hình MVC cho Người Không Chuyên Code

Đối với người không chuyên viết code, hãy tưởng tượng mô hình **MVC** giống như **Quy trình Hoạt động của một Nhà hàng / Khách sạn Hạng sang**:

```
 [ KHÁCH HÀNG / USER ]
         │
         ▼ (Yêu cầu gọi món / bấm nút)
 ┌─────────────────────────────────────────────────────────┐
 │  1. VIEW (Giao diện / Thực đơn)                         │
 │     - Nơi hiển thị thông tin đẹp mắt cho người dùng.     │
 └─────────────────────────┬───────────────────────────────┘
                           │ (Truyền đơn hàng)
                           ▼
 ┌─────────────────────────────────────────────────────────┐
 │  2. CONTROLLER (Lễ tân / Nhân viên phục vụ)             │
 │     - Tiếp nhận yêu cầu, kiểm tra tính hợp lệ ban đầu.  │
 │     - Chuyển yêu cầu xuống bộ phận xử lý.               │
 └─────────────────────────┬───────────────────────────────┘
                           │ (Yêu cầu chế biến / lấy dữ liệu)
                           ▼
 ┌─────────────────────────────────────────────────────────┐
 │  3. MODEL / SERVICE (Bếp trưởng & Kho tài liệu)         │
 │     - Tính toán logic nghiệp vụ (tính tiền, check phòng)│
 │     - Lấy/lưu dữ liệu từ Cơ sở dữ liệu (Kho).          │
 └─────────────────────────────────────────────────────────┘
```

### Chi tiết 3 thành phần MVC:
1. **View (Tầng Giao Diện - Frontend React):**
   - Giống như **Màn hình cảm ứng hoặc Cửa sổ Lễ tân**. Đây là những gì người dùng nhìn thấy (nút bấm, ô nhập tên khách hàng, danh sách phòng). View không tự ý tính toán tiền hay lưu dữ liệu, nó chỉ làm nhiệm vụ hiển thị và nhận lệnh.
2. **Controller (Tầng Điều Phối - Spring Boot REST Controller):**
   - Giống như **Nhân viên Lễ tân**. Tiếp nhận đơn đặt phòng từ View, kiểm tra xem khách đã điền đủ thông tin chưa. Nếu đủ, Lễ tân gửi thông tin xuống Bếp / Bộ phận quản lý.
3. **Model (Tầng Dữ Liệu & Nghiệp Vụ - Service, Repository, Entity):**
   - Giống như **Bếp trưởng và Sổ sách lưu trữ Khách sạn**. Nơi thực hiện các tính toán nghiệp vụ thực sự (Ví dụ: Tính tổng tiền phòng = Số đêm x Đơn giá - Giảm giá) và truy cập vào Database (Sổ lưu trữ) để ghi nhận thông tin.

---

## 3. So sánh Các Phương án Kiến trúc

| Phương án | Mô tả | Ưu điểm (Pros) | Nhược điểm (Cons) | Kết luận |
|-----------|-------|----------------|-------------------|----------|
| **Option A: Monolith Không Phân Lớp (Spaghetti Code)** | Tất cả code giao diện, tính toán, lưu database viết chung trong 1 file. | Dễ viết nhanh ở 1-2 ngày đầu. | Cực kỳ khó bảo trì, khi xảy ra lỗi không biết lỗi ở đâu. Không thể truy vết. | ❌ **Loại** |
| **Option B: Kiến trúc MVC (Model-View-Controller) Layered** | Phân chia rõ ràng thành View (React), Controller (API Router), Model/Service (Business Logic & Database). | Độc lập giữa các tầng, cực kỳ dễ đọc, dễ truy vết luồng dữ liệu, phù hợp kiểm thử & bảo mật. | Cần tuân thủ quy chuẩn đặt tên và luồng đi nghiêm ngặt. | ✅ **ĐƯỢC CHỌN** |
| **Option C: Microservices Architecture** | Tách hệ thống thành hàng chục service độc lập chạy riêng biệt. | Mở rộng quy mô rất lớn. | Quá phức tạp, chi phí hạ tầng cao, khó truy vết dòng tiền/dữ liệu đối với đội ngũ vừa và nhỏ. | ❌ **Loại** |

---

## 4. Quyết định Kiến trúc & Lý do Lựa chọn

### **QUYẾT ĐỊNH:** Chọn **Option B — Kiến trúc MVC Layered (Tách biệt Frontend React & Backend Spring Boot REST MVC)**.

### **LÝ DO LỰA CHỌN:**
1. **Khả năng Truy vết Cực Cao (Traceability):** Nhờ phân chia theo chuẩn MVC, mỗi yêu cầu nghiệp vụ (ví dụ: `BR-BOOK-001: Đặt phòng tại quầy`) đều có thể dò vết (trace) theo tuyến đường cố định:
   `[UI Page: DatPhongTaiQuayPage.tsx]` $\rightarrow$ `[API Controller: BookingController.java]` $\rightarrow$ `[Logic Service: BookingService.java]` $\rightarrow$ `[Database Repository: BookingRepository.java]`.
2. **Thân thiện với Người Phi Kỹ Thuật:** Khi hệ thống báo lỗi hoặc cần kiểm tra chính sách bảo mật, Tester/DPO/PM chỉ cần nhìn vào Mã Truy Vết `[TRACE-ID]` là biết chính xác đoạn code nào đang xử lý nghiệp vụ đó.
3. **Tuân thủ Bảo vệ Dữ liệu Cá nhân (GDPR & Luật Cư trú):** Các dữ liệu nhạy cảm (PII như CCCD, Tên khách hàng) được cô lập tại Tầng Model (Entity/Service) để mã hóa/giải mã trước khi hiển thị ra View.

---

## 5. Ma trận Truy vết Kiến trúc (Architecture Traceability Matrix)

Ma trận này giúp người không chuyên code đối chiếu trực tiếp từ **Yêu cầu Nghiệp vụ** đến **Thành phần Code MVC** tương ứng:

| Mã Yêu Cầu (Req ID) | Nghiệp Vụ Thực Tế | Thành phần VIEW (Frontend) | Thành phần CONTROLLER (API) | Thành phần MODEL / SERVICE (Backend Logic) | Lưu trữ DATABASE (Entity) |
|---------------------|-------------------|----------------------------|-----------------------------|--------------------------------------------|---------------------------|
| **BR-BOOK-001** | Đặt phòng trực tiếp tại quầy | `DatPhongTaiQuayPage.tsx` | `POST /api/v1/bookings/counter` | `BookingService.createCounterBooking()` | Bảng `bookings`, `booking_details` |
| **BR-CHECKIN-002** | Xử lý Check-in khách hàng | `CheckInModal.tsx` | `PUT /api/v1/bookings/{id}/checkin` | `CheckInService.processCheckIn()` | Bảng `checkin_records`, `customers` |
| **BR-ROOM-003** | Tra cứu phòng trống real-time | `RoomStatusGrid.tsx` | `GET /api/v1/rooms/available` | `RoomService.findAvailableRooms()` | Bảng `rooms`, `room_types` |

---

## 6. Kịch bản Code Truy Vết Thực Tế (Traceable Code Flow Example)

Để người không chuyên viết code dễ hình dung, dưới đây là minh họa luồng đi của mã nguồn xử lý nghiệp vụ **"Đặt phòng tại quầy (BR-BOOK-001)"**. 

Mỗi dòng code đều được đánh số **[STEP X.Y]** và gắn nhãn **[TRACE-ID]** để truy vết từng bước execution.

### ─── BƯỚC 1: VIEW (Frontend - Giao diện nhập thông tin) ───
File: [DatPhongTaiQuayPage.tsx](file:///c:/Users/ADmin/fal26-isp392-is2005-g2/05_Development/frontend/src/page/admin/DatPhongTaiQuayPage.tsx)

```typescript
// [TRACE-ID: BR-BOOK-001] [LAYER: VIEW]
// [BƯỚC 1.1] Người dùng nhập thông tin trên giao diện và bấm nút "Xác Nhận Đặt Phòng"
const handleDatPhongAtCounter = async (formData: BookingFormInput) => {
    console.log("[TRACE-ID: BR-BOOK-001] [STEP 1.1] User clicked Confirm Booking", formData);
    
    // [BƯỚC 1.2] View gọi API Controller phía Backend thông qua HTTP POST Request
    const response = await bookingService.createCounterBooking({
        roomId: formData.roomId,
        customerName: formData.customerName,
        idCardNumber: formData.idCardNumber, // PII Data
        checkInDate: formData.checkInDate,
        checkOutDate: formData.checkOutDate
    });

    // [BƯỚC 1.3] Nhận kết quả từ Backend và hiển thị thông báo cho Lễ tân
    if (response.success) {
        alert("Đặt phòng thành công! Mã đặt phòng: " + response.data.bookingCode);
    }
};
```

---

### ─── BƯỚC 2: CONTROLLER (Backend - Tiếp nhận Yêu cầu & Điều phối) ───
File: `com.dev.backend.controller.BookingController.java`

```java
// [TRACE-ID: BR-BOOK-001] [LAYER: CONTROLLER]
@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    @Autowired
    private BookingService bookingService;

    // [BƯỚC 2.1] Controller đón nhận Yêu cầu POST từ View gửi lên
    @PostMapping("/counter")
    public ResponseEntity<ApiResponse<BookingResponseDTO>> createCounterBooking(
            @Valid @RequestBody CounterBookingRequestDTO request) {
        
        log.info("[TRACE-ID: BR-BOOK-001] [STEP 2.1] Received counter booking request for Room ID: {}", request.getRoomId());
        
        // [BƯỚC 2.2] Controller chuyển giao toàn bộ dữ liệu xuống tầng Service (Model Logic)
        BookingResponseDTO result = bookingService.createCounterBooking(request);
        
        // [BƯỚC 2.3] Đóng gói kết quả thành chuẩn HTTP 201 Created trả về cho View
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tạo đặt phòng thành công", result));
    }
}
```

---

### ─── BƯỚC 3: MODEL / SERVICE (Backend - Xử lý Logic Nghiệp vụ & Tính Toán) ───
File: `com.dev.backend.service.BookingService.java`

```java
// [TRACE-ID: BR-BOOK-001] [LAYER: MODEL-SERVICE]
@Service
public class BookingService {

    @Autowired private RoomRepository roomRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private CustomerRepository customerRepository;

    @Transactional
    public BookingResponseDTO createCounterBooking(CounterBookingRequestDTO request) {
        
        // [BƯỚC 3.1] Truy vết kiểm tra: Phòng có tồn tại và đang TRỐNG hay không?
        Room room = roomRepository.findById(request.getRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phòng id: " + request.getRoomId()));
        
        if (room.getStatus() != RoomStatus.AVAILABLE) {
            throw new BusinessException("Phòng hiện không có sẵn để đặt!");
        }

        // [BƯỚC 3.2] Kiểm tra/Tạo mới thông tin Khách hàng (Xử lý dữ liệu PII)
        Customer customer = customerRepository.findByIdCardNumber(request.getIdCardNumber())
                .orElseGet(() -> customerRepository.save(new Customer(request.getCustomerName(), request.getIdCardNumber())));

        // [BƯỚC 3.3] Tính toán tổng chi phí phòng = Số đêm x Đơn giá
        long totalNights = ChronoUnit.DAYS.between(request.getCheckInDate(), request.getCheckOutDate());
        BigDecimal totalPrice = room.getPricePerNight().multiply(BigDecimal.valueOf(totalNights));

        // [BƯỚC 3.4] Tạo đối tượng Booking và Lưu xuống Database qua Repository
        Booking booking = new Booking();
        booking.setBookingCode("BK-" + System.currentTimeMillis());
        booking.setCustomer(customer);
        booking.setRoom(room);
        booking.setTotalPrice(totalPrice);
        booking.setStatus(BookingStatus.CONFIRMED);

        Booking savedBooking = bookingRepository.save(booking);

        // [BƯỚC 3.5] Cập nhật trạng thái phòng sang OCCUPIED (Đã có khách)
        room.setStatus(RoomStatus.OCCUPIED);
        roomRepository.save(room);

        log.info("[TRACE-ID: BR-BOOK-001] [STEP 3.5] Successfully saved booking {} to database", savedBooking.getBookingCode());

        // [BƯỚC 3.6] Trả dữ liệu DTO sạch (không lộ thông tin nhạy cảm thừa) về cho Controller
        return new BookingResponseDTO(savedBooking);
    }
}
```

---

### ─── BƯỚC 4: MODEL / REPOSITORY & DATABASE (Lưu trữ Dữ liệu Vĩnh viễn) ───
File: `com.dev.backend.repository.BookingRepository.java`

```java
// [TRACE-ID: BR-BOOK-001] [LAYER: MODEL-REPOSITORY]
@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    // [BƯỚC 4.1] Tầng này trực tiếp giao tiếp với Database MySQL/PostgreSQL 
    // để thực thi lệnh SQL INSERT INTO bookings ...
    Optional<Booking> findByBookingCode(String bookingCode);
}
```

---

## 7. Đánh giá Hệ quả & Tuân thủ Pháp lý (CASE 2.0)

**Tác động Tích cực (Positive Consequences):**
- **Dễ dàng kiểm thử & nghiệm thu:** Tester chỉ cần tra cứu theo `Ma trận Truy vết` là kiểm tra được đúng tính năng từ Giao diện xuống Database.
- **Dễ đào tạo nhân sự mới:** Người không chuyên code hoặc lập trình viên mới gia nhập đội ngũ có thể nắm bắt luồng đi của dự án chỉ trong 30 phút.
- **An toàn Bảo mật & An ninh mạng:** Tách biệt rõ tầng xử lý PII (Model Service) giúp ngăn ngừa nguy cơ rò rỉ dữ liệu qua màn hình View.

**Hệ quả Chấp nhận (Trade-offs Accepted):**
- Số lượng file trong dự án tăng lên (mỗi chức năng cần file View, Controller, Service, DTO, Repository). Tuy nhiên đây là sự đánh đổi hoàn toàn xứng đáng để đạt tính minh bạch.

---

## 8. AI Prompt Constraint (CASE 2.0) ⭐ BẮT BUỘC

> Đoạn constraint dưới đây được inject trực tiếp vào prompt sinh mã nguồn của AI để bảo đảm tính tuân thủ tuyệt đối:

```text
Theo ADR-POLICY-ARCH-ADR-001:
1. BẮT BUỘC tuân thủ kiến trúc MVC phân lớp: Frontend React (View) -> Spring Boot Controller -> Service (Model Logic) -> Repository (Database).
2. KHÔNG ĐƯỢC phép viết trực tiếp SQL hoặc logic truy vấn database tại Controller hoặc View.
3. MỌI phương thức xử lý trong Controller, Service, Repository PHẢI chứa comment ghi rõ [TRACE-ID: <Mã_Yêu_Cầu>] và đánh dấu [STEP X.Y] theo thứ tự luồng chạy.
4. Mọi dữ liệu nhạy cảm (PII: CCCD, SĐT, Email, Tên) phải được DTO lọc sạch trước khi trả ra tầng View.
```

---
*Document Version 2.0 — PrivacyOps Architecture Team — Tích hợp CASE 2.0 & EDS Standard*
