# QUY CHUẨN LẬP TRÌNH & TRUY VẾT MÃ NGUỒN (CODING CONVENTION & TRACEABILITY STANDARD)
## Hệ thống Quản lý Khách sạn — Standard Version 2.0

| Field | Value |
|-------|-------|
| **Document ID** | `POLICY-CODING-STD-002` |
| **Version** | `2.0` |
| **Date** | `2026-09-30` |
| **Status** | `Approved` |
| **Document Owner** | `Ban Công nghệ & Kiểm soát Chất lượng Code` |
| **Author** | `Lead Software Architect` |
| **Reviewed by** | `Tech Lead & QA Manager` |
| **Based on Standard** | `Engineering Documentation Standard (EDS) v2.0` |

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | Lead Architect | Khởi tạo Quy chuẩn Lập trình tích hợp Phương pháp Mã hóa Truy vết (Traceability Coding) cho MVC Pattern |

---

## MỤC LỤC

1. [Tổng quan & Triết lý Code Truy Vết](#1-tổng-quan--triết-lý-code-truy-vết)
2. [Quy tắc Gắn Mã Truy Vết (Traceability Annotation Rules)](#2-quy-tắc-gắn-mã-truy-vết-traceability-annotation-rules)
3. [Quy chuẩn Đặt tên (Naming Conventions)](#3-quy-chuẩn-đặt-tên-naming-conventions)
4. [Quy chuẩn Cấu trúc Phân tầng MVC](#4-quy-chuẩn-cấu-trúc-phân-tầng-mvc)
5. [Quy chuẩn Log Truy vết & Xử lý Lỗi (Traceable Logging & Exception)](#5-quy-chuẩn-log-truy-vết--xử-lý-lỗi-traceable-logging--exception)
6. [Quy chuẩn Bảo vệ Dữ liệu Nhạy cảm (PII Security Standard)](#6-quy-chuẩn-bảo-vệ-dữ-liệu-nhạy-cảm-pii-security-standard)
7. [Mẫu Code Chuẩn Cho Cả Hệ Thống (Standard Templates)](#7-mẫu-code-chuẩn-cho-cả-hệ-thống-standard-templates)
8. [Checklist Kiểm duyệt Mã nguồn (Code Review Checklist)](#8-checklist-kiểm-duyệt-mã-nguồn-code-review-checklist)

---

## 1. Tổng quan & Triết lý Code Truy Vết

Triết lý cốt lõi của dự án: **"No Anonymous Code" (Không viết code vô danh)**.

Mọi dòng code viết ra trong hệ thống đều phải:
1. Trả lời được câu hỏi: **"Đoạn code này phục vụ Yêu cầu Nghiệp vụ (Requirement ID) nào?"**.
2. Cho phép người không chuyên về lập trình (QA, Tester, Manager, DPO) có thể nhìn vào comment hoặc log để **dò vết (trace)** được chính xác luồng dữ liệu chạy từ đâu qua đâu.

---

## 2. Quy tắc Gắn Mã Truy Vết (Traceability Annotation Rules)

Tất cả các file mã nguồn (View, Controller, Service, Repository) bắt buộc phải tuân thủ cú pháp comment truy vết sau:

### 2.1. Tag Truy vết Đầu File (File Header Tag)
Được đặt ở dòng đầu tiên của file class hoặc component.

```java
// [TRACE-ID: BR-XXX-YYY] [LAYER: CONTROLLER/SERVICE/MODEL/VIEW]
// Mô tả: [Tóm tắt ngắn gọn chức năng của file này bằng tiếng Việt]
```

### 2.2. Tag Truy vết Hàm/Phương thức (Method Level Tag)
Đặt ngay trên đầu phương thức:

```java
// [TRACE-ID: BR-BOOK-001] [METHOD: createCounterBooking]
// Mục tiêu: Xử lý đặt phòng tại quầy cho lễ tân
// Input: CounterBookingRequestDTO
// Output: BookingResponseDTO
```

### 2.3. Tag Đánh Số Bước Thực Thi (Step-by-Step Execution Comments)
Trong ruột hàm, mọi hành động xử lý quan trọng phải đánh số thứ tự `[STEP X.Y]`:

```java
// [STEP 1.1] Validate dữ liệu đầu vào
// [STEP 1.2] Truy vấn dữ liệu phòng từ Database
// [STEP 1.3] Tính toán tổng tiền phòng
// [STEP 1.4] Lưu dữ liệu vào DB và ghi Log audit
```

---

## 3. Quy chuẩn Đặt tên (Naming Conventions)

### 3.1. Backend Java Spring Boot

| Quy tắc | Chuẩn Đặt Tên | Ví dụ Chuẩn | Ví dụ Sai (Cấm) |
|---------|---------------|-------------|------------------|
| **Package** | Viết chữ thường, liền nhau | `com.dev.backend.service` | `com.dev.backend.MyService` |
| **Class Controller** | PascalCase + `Controller` | `BookingController.java` | `BookingAPI.java`, `Booking.java` |
| **Class Service** | PascalCase + `Service` | `BookingService.java` | `BookingLogic.java` |
| **Class Repository** | PascalCase + `Repository` | `BookingRepository.java` | `BookingDAO.java` |
| **Class Entity** | PascalCase (Danh từ số ít) | `Booking.java`, `Room.java` | `Bookings.java`, `tbl_room.java` |
| **Class DTO (Request)** | PascalCase + `RequestDTO` | `CounterBookingRequestDTO.java` | `BookingInput.java` |
| **Class DTO (Response)**| PascalCase + `ResponseDTO` | `BookingResponseDTO.java` | `BookingData.java` |
| **Method (Hàm)** | camelCase (Động từ) | `createBooking()`, `findAvailableRooms()` | `Booking()`, `do_stuff()` |
| **Hằng số (Constant)**| UPPER_SNAKE_CASE | `MAX_ROOM_CAPACITY = 5` | `maxRoomCapacity` |

### 3.2. Frontend React & TypeScript

| Quy tắc | Chuẩn Đặt Tên | Ví dụ Chuẩn | Ví dụ Sai (Cấm) |
|---------|---------------|-------------|------------------|
| **File Trang (Page)** | PascalCase + `Page.tsx` | `DatPhongTaiQuayPage.tsx` | `datphong.tsx`, `DatPhong.jsx` |
| **File Component** | PascalCase + `.tsx` | `RoomStatusGrid.tsx` | `roomGrid.tsx` |
| **File Service API** | camelCase + `Service.ts` | `bookingService.ts` | `BookingAPI.ts` |
| **State / Props** | camelCase | `isSubmitting`, `selectedRoomId` | `IsSubmitting`, `room_id` |

---

## 4. Quy chuẩn Cấu trúc Phân tầng MVC

Mã nguồn phải tuân thủ đúng cấu trúc thư mục phân lớp tuyệt đối:

```text
backend/src/main/java/com/dev/backend/
├── controller/        <-- Tầng Controller: Đón nhận HTTP Request & Validate
├── service/           <-- Tầng Model (Logic): Tính toán nghiệp vụ & Xử lý chính
├── repository/        <-- Tầng Model (Database): Thao tác với SQL Database
├── entity/            <-- Tầng Model (Data Shape): Định dạng bảng dữ liệu
├── dto/               <-- Tầng Data Transfer: Chứa dữ liệu gửi/nhận sạch
├── exception/         <-- Quản lý lỗi hệ thống tập trung
└── config/            <-- Cấu hình hệ thống (Security, CORS, Swagger)
```

**Ràng buộc Truy cập (Strict Access Rule):**
1. **View (React)** CHỈ ĐƯỢC gọi đến **Controller (REST API)**.
2. **Controller** CHỈ ĐƯỢC gọi đến **Service**. Không được inject Repository vào Controller!
3. **Service** gọi đến **Repository** và các **Service** khác.
4. **Repository** trực tiếp làm việc với **Database**.

---

## 5. Quy chuẩn Log Truy vết & Xử lý Lỗi (Traceable Logging & Exception)

### 5.1. Định dạng Log Chuẩn (Standard Log Format)
Mọi dòng log được ghi ra hệ thống bắt buộc theo định dạng:

```text
[TRACE-ID: <Mã_Yêu_Cầu>] [<Mức_Log>] [<Mã_Bước>] <Nội dung mô tả bằng tiếng Việt hoặc tiếng Anh>
```

**Ví dụ:**
```java
log.info("[TRACE-ID: BR-BOOK-001] [INFO] [STEP 2.1] Lễ tân thực hiện đặt phòng cho khách: {}", customerName);
log.error("[TRACE-ID: BR-BOOK-001] [ERROR] [STEP 3.1] Phòng ID {} đã bị trùng lịch đặt!", roomId);
```

### 5.2. Quy chuẩn Xử lý Lỗi Tập Trung (Global Exception Handler)
Không dùng `try-catch` bừa bãi rồi nuốt lỗi (`catch(Exception e) {}`). Mọi ngoại lệ phải được đẩy về `GlobalExceptionHandler` để trả về định dạng JSON thống nhất:

```json
{
  "success": false,
  "traceId": "BR-BOOK-001",
  "errorCode": "ROOM_ALREADY_BOOKED",
  "message": "Phòng đã có người đặt trong thời gian này!",
  "timestamp": "2026-09-30T08:50:00Z"
}
```

---

## 6. Quy chuẩn Bảo vệ Dữ liệu Nhạy cảm (PII Security Standard)

Theo Luật Bảo vệ Dữ liệu Cá nhân (NĐ 13/2023/NĐ-CP):

1. **Che giấu thông tin trên Log (Log Masking):**
   - KHÔNG ĐƯỢC in nguyên văn Số CCCD, Mật khẩu, Số thẻ ngân hàng ra file Log.
   - BẮT BUỘC mã hóa/che giấu: `CCCD: 038199******12`, `SĐT: 098****123`.
2. **Dọn sạch dữ liệu DTO trước khi trả về View:**
   - DTO Response trả về Frontend KHÔNG ĐƯỢC chứa `password_hash`, `secret_key`, hoặc các thông tin nội bộ không cần thiết.

---

## 7. Mẫu Code Chuẩn Cho Cả Hệ Thống (Standard Templates)

### 7.1. Mẫu Code Backend Service (Model Logic Chuẩn Truy Vết)

```java
package com.dev.backend.service;

import com.dev.backend.dto.BookingResponseDTO;
import com.dev.backend.dto.CounterBookingRequestDTO;
import com.dev.backend.entity.Booking;
import com.dev.backend.entity.Room;
import com.dev.backend.exception.BusinessException;
import com.dev.backend.repository.BookingRepository;
import com.dev.backend.repository.RoomRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// [TRACE-ID: BR-BOOK-001] [LAYER: MODEL-SERVICE]
// Mô tả: Xử lý nghiệp vụ Đặt phòng tại quầy cho Lễ tân
@Slf4j
@Service
public class BookingService {

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private BookingRepository bookingRepository;

    // [TRACE-ID: BR-BOOK-001] [METHOD: createCounterBooking]
    @Transactional
    public BookingResponseDTO createCounterBooking(CounterBookingRequestDTO request) {
        log.info("[TRACE-ID: BR-BOOK-001] [START] [STEP 3.0] Bắt đầu xử lý đặt phòng quầy");

        // [STEP 3.1] Kiểm tra sự tồn tại của phòng
        Room room = roomRepository.findById(request.getRoomId())
                .orElseThrow(() -> new BusinessException("NOT_FOUND", "Không tìm thấy thông tin phòng ID: " + request.getRoomId()));

        // [STEP 3.2] Kiểm tra trạng thái phòng khả dụng
        if (!room.isAvailable()) {
            log.warn("[TRACE-ID: BR-BOOK-001] [WARN] [STEP 3.2] Phòng {} đang bận!", room.getRoomNumber());
            throw new BusinessException("ROOM_BUSY", "Phòng hiện tại không thể đặt!");
        }

        // [STEP 3.3] Khởi tạo đơn đặt phòng mới
        Booking booking = new Booking();
        booking.setRoom(room);
        booking.setCustomerName(request.getCustomerName());
        booking.setTotalAmount(request.getTotalAmount());

        // [STEP 3.4] Lưu thông tin xuống Database qua Repository
        Booking savedBooking = bookingRepository.save(booking);
        log.info("[TRACE-ID: BR-BOOK-001] [SUCCESS] [STEP 3.4] Đã lưu đơn đặt phòng thành công ID: {}", savedBooking.getId());

        // [STEP 3.5] Chuyển đổi sang Response DTO sạch trả về
        return new BookingResponseDTO(savedBooking);
    }
}
```

---

## 8. Checklist Kiểm duyệt Mã nguồn (Code Review Checklist)

Mọi Pull Request (PR) trước khi hợp nhất code vào nhánh chính bắt buộc phải tích chọn đủ các ô sau:

- [ ] **[Check 1]** Tất cả file đều có header `[TRACE-ID: ...] [LAYER: ...]`.
- [ ] **[Check 2]** Các hàm xử lý có comment đánh số bước `[STEP X.Y]`.
- [ ] **[Check 3]** Đúng kiến trúc MVC (Controller không gọi trực tiếp Repository).
- [ ] **[Check 4]** Đặt tên Class, Method, Variable tuân thủ CamelCase / PascalCase.
- [ ] **[Check 5]** Không in dữ liệu cá nhân nhạy cảm (CCCD, SĐT) dạng thô ra Log.
- [ ] **[Check 6]** Đã chạy test nghiệm thu đạt 100% không báo lỗi compile.

---
*Document Version 2.0 — PrivacyOps Engineering Standard — Policy 00_Policy*
