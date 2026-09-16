# Business Rules Specification

**Document Code:** BR-SWP391-HOS-02  
**Project:** PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System)  
**Version:** 1.0  
**Date:** 2026-09-16  

---

## 1. Booking & Reservation Rules

### BR-01: Double-Booking Prevention (Room)
| Attribute | Detail |
|---|---|
| **Category** | Constraint |
| **Priority** | Critical |
| **Source** | Section 5 – Business Rule #1 |
| **Related UC** | UC06, UC07, UC09 |
| **Statement** | The system **MUST** guarantee that a specific physical room cannot be booked by two different guests for overlapping date ranges. |
| **Implementation** | Database-level UNIQUE constraint hoặc pessimistic locking trên bảng `Room_Booking` với điều kiện `(room_id, check_in_date, check_out_date)` không overlap. |

### BR-02: Double-Booking Prevention (Restaurant Table)
| Attribute | Detail |
|---|---|
| **Category** | Constraint |
| **Priority** | Critical |
| **Source** | Section 5 – Business Rule #1 |
| **Related UC** | UC12 |
| **Statement** | The system **MUST** guarantee that a specific restaurant table cannot be reserved by two different guests for overlapping date/time slots. |
| **Implementation** | Validation logic kiểm tra conflict trước khi xác nhận đặt bàn. |

### BR-03: Cancellation Policy – Room Deposit Refund
| Attribute | Detail |
|---|---|
| **Category** | Policy |
| **Priority** | High |
| **Source** | Section 5 – Business Rule #3 |
| **Related UC** | UC07 |
| **Statement** | Room deposits are **100% refundable** if canceled **> 48 hours** before the check-in date. **No refund** is issued if canceled **within 48 hours**. |
| **Implementation** | Hệ thống tự động tính thời gian chênh lệch giữa thời điểm hủy và ngày check-in để quyết định hoàn tiền. |

---

## 2. Billing & Payment Rules

### BR-04: Consolidated Billing Constraint
| Attribute | Detail |
|---|---|
| **Category** | Constraint |
| **Priority** | Critical |
| **Source** | Section 5 – Business Rule #2 |
| **Related UC** | UC09, UC14, UC16, UC20 |
| **Statement** | A guest **CANNOT** be checked out if they have unpaid food orders or tour bookings attached to their room. All outstanding charges must be settled into the Final Invoice (UC20). |
| **Implementation** | Trước khi thực hiện Check-out, hệ thống phải query tất cả `Food_Order` và `Tour_Booking` có status "Unpaid" liên kết với `Room_Booking_ID`. Nếu tồn tại → block check-out. |

### BR-05: Charge-to-Room (Folio Integration)
| Attribute | Detail |
|---|---|
| **Category** | Operation |
| **Priority** | High |
| **Source** | Section 6.C – Reference #7 |
| **Related UC** | UC14, UC20 |
| **Statement** | F&B Staff có thể gắn chi phí bữa ăn nhà hàng trực tiếp vào hóa đơn phòng của Guest đang checked-in. Hệ thống phải có bảng `Guest_Folio` liên kết `Food_Order_ID` với `Room_Booking_ID`. |
| **Implementation** | Khi F&B Staff chọn "Charge to Room", hệ thống validate room đang ở trạng thái Occupied và Guest đang checked-in, sau đó tạo record trong `Guest_Folio`. |

### BR-06: Consolidated Invoice Calculation
| Attribute | Detail |
|---|---|
| **Category** | Computation |
| **Priority** | High |
| **Source** | UC20 |
| **Related UC** | UC07, UC14, UC16, UC20, UC21 |
| **Statement** | Consolidated Invoice = Room Cost + Σ(Unpaid Food Orders) + Σ(Unpaid Tour Bookings) − Deposit Already Paid. |
| **Implementation** | Hệ thống tự động tổng hợp tất cả charges từ các module liên quan khi Receptionist khởi tạo check-out. |

### BR-07: Final Payment Processing
| Attribute | Detail |
|---|---|
| **Category** | Operation |
| **Priority** | High |
| **Source** | UC21 |
| **Related UC** | UC21 |
| **Statement** | Receptionist phải xử lý thanh toán cuối cùng (Cash hoặc Credit) và đánh dấu Consolidated Invoice là "Paid" trước khi hoàn tất check-out. |
| **Implementation** | Hệ thống chỉ chuyển trạng thái booking sang "Completed" khi Invoice status = "Paid". |

---

## 3. Room Status & Guest Cycle Rules

### BR-08: Room State Machine
| Attribute | Detail |
|---|---|
| **Category** | State Transition |
| **Priority** | High |
| **Source** | Section 6.B – Reference #4 (AHLEI Guest Cycle) |
| **Related UC** | UC09, UC10 |
| **Statement** | Room status phải tuân theo state machine: `Vacant/Clean` → `Occupied/Clean` → `Occupied/Dirty` → `Vacant/Dirty` → (Housekeeping) → `Vacant/Clean`. Không được phép chuyển trạng thái không hợp lệ (ví dụ: Occupied → Vacant/Clean mà bỏ qua Housekeeping). |
| **Implementation** | Enum-based state machine với validation trên mỗi transition. |

### BR-09: Guest Cycle Compliance
| Attribute | Detail |
|---|---|
| **Category** | Workflow |
| **Priority** | High |
| **Source** | Section 6.B – Reference #4 |
| **Related UC** | UC06, UC07, UC08, UC09, UC10, UC20 |
| **Statement** | Tất cả Use Cases phải ánh xạ đúng theo 4 giai đoạn của Guest Cycle theo chuẩn AHLEI: **Pre-arrival** (UC06, UC07) → **Arrival / Check-in** (UC08, UC09) → **Occupancy** (UC11, UC12, UC15, UC16) → **Departure / Check-out** (UC09, UC20, UC21). |

### BR-10: Check-in Mandatory Fields (Temporary Residence)
| Attribute | Detail |
|---|---|
| **Category** | Legal Compliance |
| **Priority** | Critical |
| **Source** | Section 6.A – Reference #2 (Law on Residence 2020 & Circular 55/2021/TT-BCA) |
| **Related UC** | UC09 |
| **Statement** | Quá trình Check-in **PHẢI** thu thập đủ các trường bắt buộc: Full Name, Date of Birth, ID/Passport Number, Nationality. Dữ liệu này phải export được dạng báo cáo hàng ngày để nộp cho Công an phường/xã. |
| **Implementation** | Các trường trên là `NOT NULL` trong form check-in. Hệ thống hỗ trợ export daily report cho Manager. |

---

## 4. F&B / Kitchen Order Rules

### BR-11: KOT (Kitchen Order Ticket) State Tracking
| Attribute | Detail |
|---|---|
| **Category** | State Transition |
| **Priority** | High |
| **Source** | Section 6.C – Reference #6 |
| **Related UC** | UC11, UC13 |
| **Statement** | Khi Guest đặt món, hệ thống phải tạo ngay một KOT record với trạng thái `Pending`. Kitchen UI dashboard cập nhật sang `Preparing`, và Service Staff cập nhật sang `Served`. Không có state-tracking này thì module POS không hợp lệ. |
| **Implementation** | Status enum: `Pending` → `Cooking/Preparing` → `Delivered/Served`. Realtime update trên Kitchen Dashboard. |

### BR-12: Room Service Eligibility
| Attribute | Detail |
|---|---|
| **Category** | Constraint |
| **Priority** | High |
| **Source** | UC11 |
| **Related UC** | UC11 |
| **Statement** | Chỉ Guest đang ở trạng thái **checked-in** (room status = Occupied) mới được phép đặt món ăn giao tới phòng (Room Service). |
| **Implementation** | Validate `Booking.status = 'CheckedIn'` trước khi cho phép đặt food order kèm room delivery. |

---

## 5. Tour & Activity Rules

### BR-13: Tour Safety & Legal Information
| Attribute | Detail |
|---|---|
| **Category** | Legal Compliance |
| **Priority** | High |
| **Source** | Section 6.A – Reference #3 (Vietnam Law on Tourism 2017) |
| **Related UC** | UC15, UC16 |
| **Statement** | Tất cả Tour itineraries **PHẢI** hiển thị: cảnh báo an toàn bắt buộc, thông tin bảo hiểm đi kèm, và chính sách hoàn tiền rõ ràng. |
| **Implementation** | Các trường `safety_warnings`, `insurance_info`, `refund_policy` là `NOT NULL` trong bảng `Tour_Catalog`. |

---

## 6. Data Protection & Privacy Rules

### BR-14: Personal Data Encryption
| Attribute | Detail |
|---|---|
| **Category** | Security / Legal Compliance |
| **Priority** | Critical |
| **Source** | Section 6.A – Reference #1 (Decree 356/2025, Article 4) |
| **Related UC** | UC02 |
| **Statement** | Dữ liệu nhạy cảm của Guest (ID/Passport, thông tin thanh toán) **PHẢI** được mã hóa (encrypted at rest) trong database. |
| **Implementation** | AES-256 encryption cho các cột `passport_number`, `id_number`, `payment_info` trong bảng `Guest_Profile`. |

### BR-15: Explicit Consent Requirement
| Attribute | Detail |
|---|---|
| **Category** | Legal Compliance |
| **Priority** | Critical |
| **Source** | Section 6.A – Reference #1 (Decree 356/2025, Article 6) |
| **Related UC** | UC02 |
| **Statement** | Hệ thống **PHẢI** yêu cầu Guest đồng ý rõ ràng (explicit consent) trước khi thu thập và lưu trữ thông tin cá nhân (ID/Passport). Phải có checkbox consent trong UI upload. |
| **Implementation** | Trường `consent_given = true` và `consent_timestamp` phải được ghi nhận trước khi lưu dữ liệu nhạy cảm. |

### BR-16: Right to Deletion (Data Erasure)
| Attribute | Detail |
|---|---|
| **Category** | Legal Compliance |
| **Priority** | Critical |
| **Source** | Section 6.A – Reference #1 (Decree 356/2025, Article 5) |
| **Related UC** | UC05 |
| **Statement** | Guest **PHẢI** có quyền yêu cầu hệ thống xóa/ẩn danh hóa toàn bộ dữ liệu cá nhân sau khi kết thúc kỳ lưu trú. Hệ thống phải cung cấp nút UI để thực hiện việc này. |
| **Implementation** | Soft-delete hoặc anonymization (thay thế PII bằng hash) khi Guest gửi yêu cầu. Giữ lại transaction data cho mục đích kế toán nhưng gỡ bỏ PII. |

---

## 7. Reporting & Finance Rules

### BR-17: Revenue Categorization (USALI Standard)
| Attribute | Detail |
|---|---|
| **Category** | Financial Standard |
| **Priority** | High |
| **Source** | Section 6.D – Reference #8 |
| **Related UC** | UC22, UC23, UC24 |
| **Statement** | Dashboard doanh thu **PHẢI** phân loại thu nhập đúng theo chuẩn USALI: **Rooms Revenue**, **Food & Beverage Revenue**, và **Minor Operated Departments** (Tours/Activities). |
| **Implementation** | Mỗi transaction record phải gắn `revenue_category` enum. Dashboard query và group by category. |

### BR-18: Night Audit / Daily Closing
| Attribute | Detail |
|---|---|
| **Category** | Operation |
| **Priority** | Medium |
| **Source** | Section 6.D – Reference #9 |
| **Related UC** | UC22, UC24 |
| **Statement** | Hệ thống nên có chức năng "Daily Closing" để: tính tổng occupancy rate trong ngày, post room charges vào guest folios, và finalize các hóa đơn chưa thanh toán trong ngày. |
| **Implementation** | Scheduled job hoặc manual trigger bởi Manager vào cuối ngày. |

### BR-19: Resort Standard Compliance (TCVN 4391:2015)
| Attribute | Detail |
|---|---|
| **Category** | Domain Standard |
| **Priority** | Medium |
| **Source** | Section 6.B – Reference #5 |
| **Related UC** | All Modules |
| **Statement** | Hệ thống 5-star resort phải hỗ trợ: Room Service 24/7, Spa services, multiple F&B outlets, và Concierge tour services. Master data seeding phải phản ánh đúng tiêu chuẩn này. |

---

## 8. Review & Moderation Rules

### BR-20: Review Eligibility
| Attribute | Detail |
|---|---|
| **Category** | Constraint |
| **Priority** | Medium |
| **Source** | UC18 |
| **Related UC** | UC18 |
| **Statement** | Guest chỉ có thể submit review **SAU KHI** đã checked-out hoặc đã hoàn thành một tour. Không cho phép review khi chưa sử dụng dịch vụ. |

### BR-21: Review Moderation
| Attribute | Detail |
|---|---|
| **Category** | Operation |
| **Priority** | Medium |
| **Source** | UC19 |
| **Related UC** | UC19 |
| **Statement** | Admin có quyền Hide/Display các guest reviews trên public portal. Review bị ẩn không hiển thị cho Guest khác nhưng vẫn lưu trong database. |

---

## Appendix: Business Rules Traceability Matrix

| BR ID | Category | Priority | Related UC | Module |
|---|---|---|---|---|
| BR-01 | Constraint | Critical | UC06, UC07, UC09 | M2 |
| BR-02 | Constraint | Critical | UC12 | M3 |
| BR-03 | Policy | High | UC07 | M2 |
| BR-04 | Constraint | Critical | UC09, UC14, UC16, UC20 | M2, M3, M4, M5 |
| BR-05 | Operation | High | UC14, UC20 | M3, M5 |
| BR-06 | Computation | High | UC07, UC14, UC16, UC20, UC21 | M5 |
| BR-07 | Operation | High | UC21 | M5 |
| BR-08 | State Transition | High | UC09, UC10 | M2 |
| BR-09 | Workflow | High | UC06–UC12, UC15, UC16, UC20 | M2, M5 |
| BR-10 | Legal Compliance | Critical | UC09 | M2 |
| BR-11 | State Transition | High | UC11, UC13 | M3 |
| BR-12 | Constraint | High | UC11 | M3 |
| BR-13 | Legal Compliance | High | UC15, UC16 | M4 |
| BR-14 | Security | Critical | UC02 | M1 |
| BR-15 | Legal Compliance | Critical | UC02 | M1 |
| BR-16 | Legal Compliance | Critical | UC05 | M1 |
| BR-17 | Financial Standard | High | UC22, UC23, UC24 | M5 |
| BR-18 | Operation | Medium | UC22, UC24 | M5 |
| BR-19 | Domain Standard | Medium | All | All |
| BR-20 | Constraint | Medium | UC18 | M4 |
| BR-21 | Operation | Medium | UC19 | M4 |
