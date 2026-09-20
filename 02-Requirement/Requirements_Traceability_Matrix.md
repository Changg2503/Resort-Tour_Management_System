# REQUIREMENTS TRACEABILITY MATRIX (RTM)
## PhucNguyen Resort & Tour Hub — SWP391-HOS-02

| Thuoc tinh | Noi dung |
| :--- | :--- |
| **Du an** | SWP391-HOS-02 — PhucNguyen Resort & Tour Hub |
| **Phuong phap** | Use Case Modeling — UML 2.5.1 |
| **Tai lieu nguon** | SWP391-HOS-02.md · SWP391-HOS-02_Business_Rules.md · PhucNguyen_UseCase_Diagram.drawio |
| **Ngay lap** | 16/09/2026 |
| **Version** | 1.0 |
| **Tac gia** | BA Agent + SA — PhucNguyen Team |

> RTM la **"soi chi vang"** ket noi: BR -> Use Case -> Test Case -> Implementation.
> Moi thay doi phai cap nhat dong bo tren toan RTM.

---

## PHAN 1 — QUY UOC & DANH SACH ARTIFACTS

### 1.1 Danh sach 25 Use Cases

| UC ID | Ten Use Case | Module | Actor Chinh | Priority |
| :--- | :--- | :--- | :--- | :---: |
| **UC01** | Dang ky & Dang nhap bao mat | M1 Auth | Guest | 🔴 |
| **UC02** | Quan ly Profile & Upload ID/Passport | M1 Auth | Guest | 🔴 |
| **UC03** | Quan ly Tai khoan & Phan quyen Staff | M1 Auth | Admin | 🔴 |
| **UC04** | Quan ly Master Data | M1 Auth | Admin | 🟠 |
| **UC05** | Right to Deletion ND356/2025 | M1 Auth | Guest/Admin | 🔴 |
| **UC06** | Tim kiem Phong Trong | M2 Room | Guest | 🟠 |
| **UC07** | Dat Phong & Thanh Toan Coc | M2 Room | Guest | 🔴 |
| **UC08** | Dashboard Den/Di Hang Ngay | M2 Room | Receptionist | 🟠 |
| **UC09** | Check-In & Check-Out | M2 Room | Receptionist | 🔴 |
| **UC10** | Cap nhat Trang thai Phong Vat ly | M2 Room | Receptionist | 🟡 |
| **UC11** | Dat Mon An Room Service | M3 POS | Guest CHECKED_IN | 🟠 |
| **UC12** | Dat Ban Nha Hang | M3 POS | Guest | 🟡 |
| **UC13** | Quan ly KOT Kitchen Order Ticket | M3 POS | Service Staff | 🔴 |
| **UC14** | Charge to Room Folio Integration | M3 POS | Service Staff | 🔴 |
| **UC25** | Quan ly Dat Ban & Seating | M3 POS | Service Staff (F&B) | 🟠 |
| **UC15** | Duyet Tour & Xem Thoi tiet/Ban do | M4 Tour | Guest | 🟡 |
| **UC16** | Dat Tour Du Lich | M4 Tour | Guest | 🟠 |
| **UC17** | Xem Manifest Danh sach Tour | M4 Tour | Tour Guide | 🟡 |
| **UC18** | Gui Danh gia & Rating 5 Sao | M4 Tour | Guest | 🟡 |
| **UC19** | Kiem duyet Danh gia | M4 Tour | Admin | 🟡 |
| **UC20** | Tao Hoa don Tong hop | M5 Billing | Receptionist | 🔴 |
| **UC21** | Xu ly Thanh toan Hoa don Tong hop | M5 Billing | Receptionist | 🔴 |
| **UC22** | Dashboard Ty le Lap day Phong | M5 Billing | Admin/Manager | 🟡 |
| **UC23** | Dashboard Doanh thu theo Nguon USALI | M5 Billing | Admin/Manager | 🟡 |
| **UC24** | Xuat Bao cao Tai chinh Excel/PDF | M5 Billing | Admin/Manager | 🟡 |

### 1.2 Tom tat Business Rules (65 rules + UC25 supplemental rules)

| Nhom | Pham vi | So luong |
| :--- | :--- | :---: |
| BR-LEGAL 01-19 | ND 356/2025, Luat Cu tru 2020, Luat Du lich 2017 | 19 |
| BR-BIZ 01-48 | Nghiep vu kinh doanh theo 5 module | 48 |
| BR-DATA 01-08 | Toan ven du lieu DB Schema | 8 |
| BR-TECH 01-08 | Ky thuat mang tinh nghiep vu | 8 |
| UC25 supplemental | BR-BIZ-26A..26E, BR-DATA-05A | 6 |
| **Tong** | | **65 + 6 supplemental** |

---

## PHAN 2 — RTM TONG THE: UC x BR x ACTOR

| UC ID | Ten Use Case | Primary Actor | Business Rules Truc tiep | Business Rules Gian tiep | Priority |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UC01** | Dang ky & Dang nhap | Guest | BR-LEGAL-07, BR-BIZ-01, BR-BIZ-02, BR-BIZ-03, BR-BIZ-04, BR-DATA-05, BR-DATA-07, BR-TECH-01 | — | 🔴 |
| **UC02** | Quan ly Profile & ID | Guest | BR-LEGAL-01, BR-LEGAL-02, BR-LEGAL-05, BR-LEGAL-06, BR-LEGAL-07, BR-TECH-07 | BR-LEGAL-04 via UC05 | 🔴 |
| **UC03** | Quan ly TK & Phan quyen | Admin | BR-LEGAL-05, BR-LEGAL-06, BR-LEGAL-07, BR-BIZ-05, BR-BIZ-06, BR-DATA-07 | BR-BIZ-01 via UC01 | 🔴 |
| **UC04** | Quan ly Master Data | Admin | BR-LEGAL-07, BR-LEGAL-16, BR-BIZ-07, BR-BIZ-08, BR-BIZ-09, BR-TECH-07 | — | 🟠 |
| **UC05** | Right to Deletion | Guest/Admin | BR-LEGAL-03, BR-LEGAL-04, BR-LEGAL-05, BR-LEGAL-07, BR-LEGAL-08, BR-BIZ-10, BR-DATA-04 | BR-LEGAL-01 BR-LEGAL-02 via UC02 | 🔴 |
| **UC06** | Tim kiem Phong | Guest | BR-LEGAL-07, BR-BIZ-11, BR-BIZ-21, BR-TECH-01 | — | 🟠 |
| **UC07** | Dat Phong & Coc | Guest | BR-LEGAL-07, BR-BIZ-11, **BR-BIZ-12**, BR-BIZ-13, BR-BIZ-14, BR-BIZ-15, BR-BIZ-16, BR-DATA-02, BR-DATA-05, BR-DATA-08, BR-TECH-02, BR-TECH-03, BR-TECH-05 | BR-BIZ-01 via UC01 | 🔴 |
| **UC08** | Dashboard Den/Di | Receptionist | BR-LEGAL-06, BR-LEGAL-07 | — | 🟠 |
| **UC09** | Check-In & Check-Out | Receptionist | BR-LEGAL-07, BR-LEGAL-11, BR-LEGAL-12, BR-LEGAL-13, BR-LEGAL-14, BR-LEGAL-15, BR-BIZ-17, BR-BIZ-18, **BR-BIZ-19**, BR-BIZ-22, BR-DATA-08 | BR-BIZ-20 BR-BIZ-21 via UC10 | 🔴 |
| **UC10** | Trang thai Phong | Receptionist | BR-LEGAL-07, BR-BIZ-20, BR-BIZ-21 | — | 🟡 |
| **UC11** | Room Service | Guest CHECKED_IN | BR-LEGAL-07, **BR-BIZ-23**, BR-BIZ-24, BR-BIZ-28, BR-BIZ-30, BR-TECH-04 | BR-BIZ-27 via UC14 | 🟠 |
| **UC12** | Dat Ban | Guest | BR-LEGAL-07, **BR-BIZ-26**, BR-DATA-05 | — | 🟡 |
| **UC13** | Quan ly KOT | Service Staff | BR-LEGAL-07, BR-BIZ-25, BR-BIZ-28, BR-BIZ-29, BR-TECH-04 | — | 🔴 |
| **UC14** | Charge to Room | Service Staff | BR-LEGAL-07, **BR-BIZ-27**, BR-DATA-06 | BR-DATA-02 | 🔴 |
| **UC25** | Quan ly Dat Ban & Seating | Service Staff (F&B) | BR-LEGAL-07, **BR-BIZ-26**, BR-BIZ-26A, **BR-BIZ-26B**, BR-BIZ-26C, BR-BIZ-26D, BR-BIZ-26E, BR-DATA-05A | UC12 table reservation source | 🟠 |
| **UC15** | Duyet Tour | Guest | BR-LEGAL-07, BR-LEGAL-16, BR-LEGAL-17, BR-TECH-05, BR-TECH-06 | — | 🟡 |
| **UC16** | Dat Tour | Guest | BR-LEGAL-07, BR-LEGAL-18, BR-LEGAL-19, **BR-BIZ-31**, BR-BIZ-32, BR-BIZ-33, BR-DATA-02, BR-DATA-05, BR-TECH-02 | BR-LEGAL-16 via UC15 | 🟠 |
| **UC17** | Xem Manifest | Tour Guide | BR-LEGAL-07, **BR-BIZ-34**, BR-LEGAL-06 | — | 🟡 |
| **UC18** | Gui Danh gia | Guest | BR-LEGAL-07, BR-BIZ-35, BR-BIZ-36, BR-BIZ-37, BR-BIZ-38 | — | 🟡 |
| **UC19** | Kiem duyet Danh gia | Admin | BR-LEGAL-07, BR-BIZ-37 | — | 🟡 |
| **UC20** | Tao Hoa don TH | Receptionist | BR-LEGAL-07, **BR-BIZ-39**, BR-BIZ-40, BR-BIZ-41, BR-DATA-02, BR-DATA-06 | BR-BIZ-19 Gate UC09 | 🔴 |
| **UC21** | Xu ly Thanh toan | Receptionist | BR-LEGAL-07, **BR-BIZ-42**, BR-BIZ-43, BR-DATA-02, BR-DATA-03, BR-TECH-02, BR-TECH-03, BR-TECH-05 | — | 🔴 |
| **UC22** | Dashboard Occupancy | Admin/Manager | BR-LEGAL-07, BR-BIZ-45, BR-BIZ-46 | — | 🟡 |
| **UC23** | Dashboard Revenue USALI | Admin/Manager | BR-LEGAL-07, BR-BIZ-44, BR-BIZ-46 | — | 🟡 |
| **UC24** | Xuat Bao cao | Admin/Manager | BR-LEGAL-07, BR-LEGAL-12, BR-BIZ-47, BR-BIZ-48 | BR-BIZ-45 UC22 BR-BIZ-44 UC23 | 🟡 |

*NOTE: **Bold** = Critical Business Rule chinh cua Use Case do*

---

## PHAN 3 — RTM CHI TIET THEO MODULE

### MODULE 1 — Auth, Profiles & Master Data

#### UC01: Dang ky & Dang nhap bao mat

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-01 | 🔴 | Mat khau >= 8 ky tu, bcrypt cost >= 12, khong luu plaintext | TC-UC01-01 | ⬜ |
| BR-BIZ-02 | 🟠 | Khoa TK sau 5 lan sai 15 phut; lan 10 khoa vinh vien can Admin mo | TC-UC01-02 | ⬜ |
| BR-BIZ-03 | 🔴 | JWT: Access 15ph, Refresh 7 ngay HttpOnly Cookie, invalidate sau logout | TC-UC01-03 | ⬜ |
| BR-BIZ-04 | 🟠 | TK chua verify Email khong duoc dat phong/tour/thanh toan | TC-UC01-04 | ⬜ |
| BR-DATA-05 | 🔴 | UUID v4 lam PK cho bang Users | TC-UC01-05 | ⬜ |
| BR-DATA-07 | 🟠 | Email UNIQUE INDEX — 1 email = 1 tai khoan | TC-UC01-06 | ⬜ |
| BR-LEGAL-07 | 🔴 | Chi HTTPS/TLS 1.3, khong HTTP fallback | TC-UC01-07 | ⬜ |
| BR-TECH-01 | 🟠 | Rate limit: 100 req/min/IP tren login endpoint | TC-UC01-08 | ⬜ |

Actors: Guest Primary, Email/SMS API Secondary OTP
UC Relations: UC03 UC07 UC11 UC16 deu include UC01

---

#### UC02: Quan ly Profile & Upload ID/Passport

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-LEGAL-01 | 🔴 | Ma hoa AES-256-GCM cho Passport/CCCD truoc khi luu DB | TC-UC02-01 | ⬜ |
| BR-LEGAL-02 | 🔴 | Thu thap Explicit Consent, ghi log timestamp+IP truoc khi xu ly | TC-UC02-02 | ⬜ |
| BR-LEGAL-05 | 🔴 | Audit Log moi CRUD tren du lieu nhay cam, luu >= 5 nam | TC-UC02-03 | ⬜ |
| BR-LEGAL-06 | 🔴 | Chi Admin/Receptionist xem CCCD masked ****1234, enforce tai API | TC-UC02-04 | ⬜ |
| BR-LEGAL-07 | 🔴 | HTTPS/TLS 1.3 bat buoc | TC-UC02-05 | ⬜ |
| BR-TECH-07 | 🟠 | Validate MIME type thuc te, <= 5MB, chi JPG/PNG/WEBP/PDF | TC-UC02-06 | ⬜ |

UC Relations: UC05 extend UC02

---

#### UC03: Quan ly Tai khoan & Phan quyen Staff

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-05 | 🟠 | 1 TK Staff = 1 Role tai bat ky thoi diem | TC-UC03-01 | ⬜ |
| BR-BIZ-06 | 🟡 | Admin khong tu deactivate; can >= 2 Admin active | TC-UC03-02 | ⬜ |
| BR-LEGAL-05 | 🔴 | Audit Log moi thao tac tao/sua/xoa TK | TC-UC03-03 | ⬜ |
| BR-LEGAL-06 | 🔴 | Least Privilege enforce tai API layer | TC-UC03-04 | ⬜ |
| BR-DATA-07 | 🟠 | Email unique — khong tao 2 TK cung email | TC-UC03-05 | ⬜ |
| BR-BIZ-01 | 🔴 | via include UC01 — Password bcrypt bat buoc khi tao TK Staff | TC-UC03-06 | ⬜ |

---

#### UC04: Quan ly Master Data

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-07 | 🟠 | Gia phong/mon/tour > 0, DECIMAL 15-2, khong am | TC-UC04-01 | ⬜ |
| BR-BIZ-08 | 🟡 | Moi listing phai co >= 1 anh truoc khi publish | TC-UC04-02 | ⬜ |
| BR-BIZ-09 | 🔴 | Khong xoa phong/mon/tour dang co booking CONFIRMED/CHECKED_IN | TC-UC04-03 | ⬜ |
| BR-LEGAL-16 | 🔴 | Tour bat buoc: canh bao an toan + bao hiem + chinh sach hoan | TC-UC04-04 | ⬜ |
| BR-TECH-07 | 🟠 | Anh upload: validate MIME thuc te, <= 5MB, resize max 2048x1536 | TC-UC04-05 | ⬜ |

---

#### UC05: Right to Deletion

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-LEGAL-03 | 🔴 | Xu ly yeu cau xoa trong 72h sau khi Admin phe duyet | TC-UC05-01 | ⬜ |
| BR-LEGAL-04 | 🔴 | Anonymize: ten->Anonymous_ID, email->SHA256, SDT->NULL | TC-UC05-02 | ⬜ |
| BR-LEGAL-05 | 🔴 | Audit Log toan bo deletion request lifecycle | TC-UC05-03 | ⬜ |
| BR-LEGAL-08 | 🟠 | Passport scan xoa sau 30 ngay; invoice/folio giu >= 5 nam | TC-UC05-04 | ⬜ |
| BR-BIZ-10 | 🔴 | Chi xoa khi khong con booking CONFIRMED/CHECKED_IN | TC-UC05-05 | ⬜ |
| BR-DATA-04 | 🟠 | Soft delete deleted_at, khong hard delete nghiep vu | TC-UC05-06 | ⬜ |

UC Relations: UC05 extend UC02

---

### MODULE 2 — Room Reservation & Front Desk

CRITICAL RULES: BR-BIZ-12 Double-Booking, BR-BIZ-19 Check-out Gate

#### UC06: Tim kiem Phong Trong

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-11 | 🟠 | Check-in >= hom nay; check-out > check-in; 1 <= dem <= 30 | TC-UC06-01 | ⬜ |
| BR-BIZ-21 | 🟠 | Phong MAINTENANCE khong hien thi ket qua tim kiem | TC-UC06-02 | ⬜ |
| BR-TECH-01 | 🟠 | Rate limit 100 req/min/IP cho search endpoint | TC-UC06-03 | ⬜ |

UC Relations: UC07 include UC06

---

#### UC07: Dat Phong & Thanh Toan Coc — 13 BRs — PHUC TAP NHAT

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-12** | 🔴 | **STRICT CONCURRENCY: SELECT FOR UPDATE chong double-booking** | TC-UC07-01 | ⬜ |
| BR-BIZ-13 | 🔴 | Lock phong 10 phut khi thanh toan, auto-release neu timeout | TC-UC07-02 | ⬜ |
| BR-BIZ-14 | 🟠 | Tien coc bat buoc = 30%; CONFIRMED chi sau coc thanh cong | TC-UC07-03 | ⬜ |
| BR-BIZ-15 | 🔴 | Hoan 100% coc neu huy > 48h truoc check-in UTC+7 | TC-UC07-04 | ⬜ |
| BR-BIZ-16 | 🔴 | Khong hoan coc neu huy <= 48h; email xac nhan chinh sach | TC-UC07-05 | ⬜ |
| BR-DATA-02 | 🟠 | Tien coc luu DECIMAL 15-2, khong FLOAT/DOUBLE | TC-UC07-06 | ⬜ |
| BR-DATA-05 | 🔴 | UUID v4 cho Booking.id | TC-UC07-07 | ⬜ |
| BR-DATA-08 | 🟠 | Status: PENDING_PAYMENT -> CONFIRMED -> CHECKED_IN | TC-UC07-08 | ⬜ |
| BR-TECH-02 | 🔴 | Idempotency key bat buoc cho moi payment request | TC-UC07-09 | ⬜ |
| BR-TECH-03 | 🔴 | Xac thuc HMAC-SHA256 Webhook tu Payment Gateway | TC-UC07-10 | ⬜ |
| BR-TECH-05 | 🟠 | Payment Gateway timeout = 30 giay; graceful error | TC-UC07-11 | ⬜ |

Actors: Guest Primary, Payment Gateway API, Email/SMS API
UC Relations: UC07 include UC01, UC07 include UC06

---

#### UC08: Dashboard Den/Di Hang Ngay

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-LEGAL-06 | 🔴 | Chi Receptionist/Admin xem thong tin dinh danh khach | TC-UC08-01 | ⬜ |
| BR-LEGAL-07 | 🔴 | HTTPS/TLS 1.3 | TC-UC08-02 | ⬜ |

---

#### UC09: Check-In & Check-Out — 10 BRs — PHUC TAP THU HAI

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-LEGAL-11** | 🔴 | **Thu thap du: Ho ten + Ngay sinh + Gioi tinh + CCCD/Passport + Quoc tich + Dia chi** | TC-UC09-01 | ⬜ |
| BR-LEGAL-12 | 🔴 | Xuat bao cao tam tru hang ngay theo dinh dang Cong an | TC-UC09-02 | ⬜ |
| BR-LEGAL-13 | 🟠 | Luu du lieu tam tru >= 2 nam | TC-UC09-03 | ⬜ |
| BR-LEGAL-14 | 🟠 | Khach nuoc ngoai chi chap nhan Passport | TC-UC09-04 | ⬜ |
| BR-LEGAL-15 | 🟡 | Day tam tru online trong 24h neu tich hop Bo CA | TC-UC09-05 | ⬜ |
| BR-BIZ-17 | 🟡 | Check-in tieu chuan tu 14:00 UTC+7 | TC-UC09-06 | ⬜ |
| BR-BIZ-18 | 🟡 | Check-out tieu chuan truoc 12:00 | TC-UC09-07 | ⬜ |
| **BR-BIZ-19** | 🔴 | **BLOCKING GATE: Chan check-out khi con no Guest_Folio, validate UI va API** | TC-UC09-08 | ⬜ |
| BR-BIZ-22 | 🔴 | Bat buoc gan so phong vat ly 201 302 khi check-in | TC-UC09-09 | ⬜ |
| BR-DATA-08 | 🟠 | CONFIRMED->CHECKED_IN check-in; CHECKED_IN->CHECKED_OUT check-out | TC-UC09-10 | ⬜ |

Actors: Receptionist Primary, Co quan Cong an Secondary
UC Relations: UC09 include UC08, UC09 include UC20

---

#### UC10: Cap nhat Trang thai Phong

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-20 | 🟠 | State machine: VACANT_CLEAN->OCCUPIED->DIRTY->VACANT_DIRTY->VACANT_CLEAN | TC-UC10-01 | ⬜ |
| BR-BIZ-21 | 🟠 | Phong MAINTENANCE khong hien thi Guest, khong assign Check-in | TC-UC10-02 | ⬜ |

---

### MODULE 3 — Restaurant POS & Room Service

CRITICAL RULES: BR-BIZ-23 CHECKED_IN gate, BR-BIZ-26 double-booking ban, BR-BIZ-27 Charge to Room

#### UC11: Dat Mon An Room Service

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-23** | 🔴 | **Chi Guest CHECKED_IN duoc dat Room Service, kiem tra tai API** | TC-UC11-01 | ⬜ |
| BR-BIZ-24 | 🟡 | Room Service 24/7 chuan TCVN 4391:2015 | TC-UC11-02 | ⬜ |
| BR-BIZ-28 | 🟡 | Khong tao KOT rong, validate FE va BE | TC-UC11-03 | ⬜ |
| BR-BIZ-30 | 🟡 | Mon SOLD_OUT tu an khoi menu Guest | TC-UC11-04 | ⬜ |
| BR-TECH-04 | 🟠 | Kitchen nhan KOT trong < 3 giay qua WebSocket/SSE | TC-UC11-05 | ⬜ |

---

#### UC12: Dat Ban Nha Hang

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-26** | 🔴 | **STRICT CONCURRENCY: chong double-booking ban cung time slot, DB lock** | TC-UC12-01 | ⬜ |
| BR-DATA-05 | 🔴 | UUID v4 cho TableBooking.id | TC-UC12-02 | ⬜ |

---

#### UC13: Quan ly KOT

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-25 | 🟠 | KOT COOKING khong rollback PENDING; DELIVERED khong chinh sua | TC-UC13-01 | ⬜ |
| BR-BIZ-28 | 🟡 | KOT phai co >= 1 item | TC-UC13-02 | ⬜ |
| BR-BIZ-29 | 🟡 | Ghi timestamp: created_at, cooking_started_at, delivered_at | TC-UC13-03 | ⬜ |
| BR-TECH-04 | 🟠 | Real-time update < 3 giay qua WebSocket | TC-UC13-04 | ⬜ |

UC Relations: UC14 extend UC13

---

#### UC14: Charge to Room Folio Integration

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-27** | 🔴 | **Chi Guest CHECKED_IN duoc Charge to Room; vang lai phai tra truc tiep** | TC-UC14-01 | ⬜ |
| BR-DATA-06 | 🟠 | Moi Folio item PHAI co booking_id hop le, khong orphan records | TC-UC14-02 | ⬜ |
| BR-DATA-02 | 🟠 | So tien Folio luu DECIMAL 15-2 | TC-UC14-03 | ⬜ |

---

#### UC25: Quan ly Dat Ban & Seating

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-26** | 🔴 | Ke thua strict concurrency chong double-booking ban cung time slot | TC-UC25-01 | ⬜ |
| BR-BIZ-26A | 🟠 | Hostess Board mac dinh loc `reservation_date = today`, sap xep theo `slot_start` | TC-UC25-02 | ⬜ |
| **BR-BIZ-26B** | 🔴 | State machine: `CONFIRMED` -> `SEATED` -> `COMPLETED`; hoac `CONFIRMED` -> `CANCELLED` / `NO_SHOW` | TC-UC25-03 | ⬜ |
| BR-BIZ-26C | 🟠 | Qua 30 phut sau `slot_start` moi duoc danh dau `NO_SHOW` va giai phong slot | TC-UC25-04 | ⬜ |
| BR-BIZ-26D | 🟠 | Doi ban phai chon ban trong cung slot va `capacity >= party_size` | TC-UC25-05 | ⬜ |
| BR-BIZ-26E | 🟡 | Khach walk-in phai tao nhanh reservation record truoc khi `SEATED` | TC-UC25-06 | ⬜ |
| BR-DATA-05A | 🔴 | Unique active slot `uq_dat_ban_slot` voi `active_slot = Y`; release khi `CANCELLED`/`NO_SHOW`/`COMPLETED` | TC-UC25-07 | ⬜ |

Actors: Service Staff (F&B/Hostess) Primary, Guest Secondary
UC Relations: UC25 extends operational management for UC12; supports UC14 when table reservation links to room booking/folio

---

### MODULE 4 — Tour Booking & Feedback

CRITICAL RULES: BR-BIZ-31 over-booking tour, BR-BIZ-34 guide manifest isolation

#### UC15: Duyet Tour & Xem Thoi tiet/Ban do

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-LEGAL-16 | 🔴 | Hien thi du 3 bat buoc: canh bao an toan + bao hiem + hoan tien | TC-UC15-01 | ⬜ |
| BR-LEGAL-17 | 🟠 | Hien thi ten + so the HDV duoc phan cong | TC-UC15-02 | ⬜ |
| BR-TECH-05 | 🟠 | Weather API timeout 3s, Maps timeout 5s | TC-UC15-03 | ⬜ |
| BR-TECH-06 | 🟠 | Graceful degradation: trang tour van hien thi khi external API loi | TC-UC15-04 | ⬜ |

UC Relations: UC16 include UC15

---

#### UC16: Dat Tour Du Lich

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-31** | 🔴 | **STRICT CONCURRENCY: UPDATE WHERE available_slots >= count, chong over-booking** | TC-UC16-01 | ⬜ |
| BR-BIZ-32 | 🟠 | Khong dat tour qua khu hoac khoi hanh trong < 2 gio | TC-UC16-02 | ⬜ |
| BR-BIZ-33 | 🟠 | Tao QR Code ve + gui Email/SMS sau booking thanh cong | TC-UC16-03 | ⬜ |
| BR-LEGAL-18 | 🔴 | Chinh sach hoan tien song ngu; Guest confirm da doc truoc thanh toan | TC-UC16-04 | ⬜ |
| BR-LEGAL-19 | 🟠 | Enforce participants <= max_capacity; chi Admin tang capacity | TC-UC16-05 | ⬜ |
| BR-DATA-02 | 🟠 | Tien tour luu DECIMAL 15-2 | TC-UC16-06 | ⬜ |
| BR-DATA-05 | 🔴 | UUID v4 cho TourBooking.id | TC-UC16-07 | ⬜ |
| BR-TECH-02 | 🔴 | Idempotency key cho payment tour | TC-UC16-08 | ⬜ |

UC Relations: UC16 include UC01, UC16 include UC15

---

#### UC17: Xem Manifest Danh sach Tour

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-34** | 🔴 | **Tour Guide chi xem manifest tour duoc phan cong cho minh, enforce tai API** | TC-UC17-01 | ⬜ |
| BR-LEGAL-06 | 🔴 | Gioi han du lieu nhay cam trong manifest hien thi cho Guide | TC-UC17-02 | ⬜ |

---

#### UC18: Gui Danh gia & Rating 5 Sao

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-35 | 🟠 | Chi review sau check-out HOAC sau ket thuc tour | TC-UC18-01 | ⬜ |
| BR-BIZ-36 | 🟡 | 1 booking = 1 review, khong duplicate | TC-UC18-02 | ⬜ |
| BR-BIZ-37 | 🟠 | Review status = PENDING_MODERATION truoc khi public | TC-UC18-03 | ⬜ |
| BR-BIZ-38 | 🟡 | Thoi han gui review = 30 ngay sau check-out/tour | TC-UC18-04 | ⬜ |

---

#### UC19: Kiem duyet Danh gia

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-37 | 🟠 | Admin APPROVE -> APPROVED public hoac REJECT -> REJECTED an | TC-UC19-01 | ⬜ |

---

### MODULE 5 — Consolidated Billing & Dashboards

CRITICAL RULES: BR-BIZ-39 100% Folio, BR-BIZ-42 Invoice Immutable

#### UC20: Tao Hoa don Tong hop

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-39** | 🔴 | **100% Guest_Folio items: Room + F&B + Tour + VAT, khong bo sot** | TC-UC20-01 | ⬜ |
| BR-BIZ-40 | 🔴 | Tinh VAT 8% ND 15/2022; Admin cau hinh duoc ty le | TC-UC20-02 | ⬜ |
| BR-BIZ-41 | 🔴 | Tien coc UC07 tu dong khau tru vao Invoice; Guest tra phan con lai | TC-UC20-03 | ⬜ |
| BR-DATA-02 | 🟠 | Moi gia tri Invoice luu DECIMAL 15-2 | TC-UC20-04 | ⬜ |
| BR-DATA-06 | 🟠 | Tat ca Folio items co booking_id hop le truoc khi gop Invoice | TC-UC20-05 | ⬜ |

UC Relations: UC20 include UC21; Gate tu BR-BIZ-19 UC09

---

#### UC21: Xu ly Thanh toan Hoa don

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| **BR-BIZ-42** | 🔴 | **Invoice PAID = Immutable; chi tao Credit Note de dieu chinh, chi Admin** | TC-UC21-01 | ⬜ |
| BR-BIZ-43 | 🟠 | Chap nhan: Tien mat, The Payment GW, Chuyen khoan | TC-UC21-02 | ⬜ |
| BR-DATA-02 | 🟠 | So tien thanh toan luu DECIMAL 15-2 | TC-UC21-03 | ⬜ |
| BR-DATA-03 | 🟠 | Ghi payment_timestamp chinh xac | TC-UC21-04 | ⬜ |
| BR-TECH-02 | 🔴 | Idempotency key cho moi payment request | TC-UC21-05 | ⬜ |
| BR-TECH-03 | 🔴 | Xac thuc HMAC-SHA256 Webhook Payment Gateway | TC-UC21-06 | ⬜ |
| BR-TECH-05 | 🟠 | Payment Gateway timeout = 30 giay | TC-UC21-07 | ⬜ |

---

#### UC22: Dashboard Ty le Lap day Phong

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-45 | 🟡 | Occupancy = Phong CHECKED_IN / Tong phong active x 100%; MAINTENANCE khong tinh | TC-UC22-01 | ⬜ |
| BR-BIZ-46 | 🟡 | Night Audit: dong so ngay, roll-over, auto-post room charges vao Folio | TC-UC22-02 | ⬜ |

---

#### UC23: Dashboard Doanh thu USALI

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-BIZ-44 | 🟠 | USALI: Rooms Revenue / F&B Revenue / Minor Operated Depts, khong gop chung | TC-UC23-01 | ⬜ |
| BR-BIZ-46 | 🟡 | Du lieu duoc tong ket sau Night Audit | TC-UC23-02 | ⬜ |

---

#### UC24: Xuat Bao cao Tai chinh Excel/PDF

| BR ID | Priority | Noi dung Yeu cau | TC ID | Status |
| :--- | :---: | :--- | :--- | :---: |
| BR-LEGAL-12 | 🔴 | Xuat duoc bao cao tam tru hang ngay theo dinh dang Cong an | TC-UC24-01 | ⬜ |
| BR-BIZ-47 | 🟡 | Excel: du Sheet Summary + Rooms + F&B + Tour + Invoice List | TC-UC24-02 | ⬜ |
| BR-BIZ-48 | 🟡 | PDF: Logo resort + Ten Manager ky + Timestamp xuat | TC-UC24-03 | ⬜ |

---

## PHAN 4 — BACKWARD TRACEABILITY: BR -> UC

### 4.1 BR-LEGAL -> UC Mapping

| BR ID | Ten Business Rule | Nguon Phap ly | UC Truc tiep | UC Gian tiep | Priority |
| :--- | :--- | :--- | :--- | :--- | :---: |
| BR-LEGAL-01 | Ma hoa AES-256-GCM | ND 356/2025 D.4 | UC02 | UC05 | 🔴 |
| BR-LEGAL-02 | Explicit Consent | ND 356/2025 D.6 | UC02 | UC05 | 🔴 |
| BR-LEGAL-03 | Xu ly xoa trong 72h | ND 356/2025 D.5 | UC05 | — | 🔴 |
| BR-LEGAL-04 | Anonymization tai chinh | ND 356/2025 + Luat KT | UC05 | UC20 UC21 | 🔴 |
| BR-LEGAL-05 | Audit Log >= 5 nam | ND 356/2025 D.24 | UC02 UC03 UC05 | UC01 | 🔴 |
| BR-LEGAL-06 | Least Privilege tai API | ND 356/2025 | UC02 UC03 | UC08 UC17 | 🔴 |
| BR-LEGAL-07 | HTTPS/TLS 1.3 | ND 356/2025 | UC01 den UC24 TAT CA | — | 🔴 |
| BR-LEGAL-08 | Retention 5 nam / 2 nam | Luat Ke toan 2015 | UC05 | UC21 UC24 | 🟠 |
| BR-LEGAL-09 | Data breach 72h | ND 356/2025 D.24 | System-wide | — | 🔴 |
| BR-LEGAL-10 | Khong dua data ra nuoc ngoai | ND 356/2025 D.25 | Infrastructure | — | 🟠 |
| BR-LEGAL-11 | Thu thap du thong tin tam tru | Luat Cu tru 2020 + TT55 | UC09 | — | 🔴 |
| BR-LEGAL-12 | Xuat bao cao tam tru hang ngay | Luat Cu tru 2020 | UC09 UC24 | — | 🔴 |
| BR-LEGAL-13 | Luu tam tru >= 2 nam | Luat Cu tru 2020 | UC09 | — | 🟠 |
| BR-LEGAL-14 | VN/Quoc te Passport vs CCCD | Luat Cu tru 2020 | UC09 | — | 🟠 |
| BR-LEGAL-15 | Online khai bao trong 24h | TT 55/2021/TT-BCA | UC09 | — | 🟡 |
| BR-LEGAL-16 | Canh bao an toan tour | Luat Du lich 2017 Ch.VI | UC04 UC15 | UC16 | 🔴 |
| BR-LEGAL-17 | Thong tin HDV bat buoc | Luat Du lich 2017 | UC15 UC16 | UC17 | 🟠 |
| BR-LEGAL-18 | Hoan tien tour song ngu | Luat Du lich 2017 | UC16 | — | 🔴 |
| BR-LEGAL-19 | participants <= max_capacity | Luat Du lich 2017 | UC16 | UC04 | 🟠 |

### 4.2 BR-BIZ -> UC Mapping Module 1-3

| BR ID | Ten Business Rule | UC Truc tiep | Priority |
| :--- | :--- | :--- | :---: |
| BR-BIZ-01 | Mat khau bcrypt cost >= 12 | UC01 | 🔴 |
| BR-BIZ-02 | Khoa TK sau 5 lan sai | UC01 | 🟠 |
| BR-BIZ-03 | JWT lifecycle | UC01 | 🔴 |
| BR-BIZ-04 | Email verify bat buoc | UC01 | 🟠 |
| BR-BIZ-05 | 1 TK = 1 Role | UC03 | 🟠 |
| BR-BIZ-06 | Admin khong tu xoa | UC03 | 🟡 |
| BR-BIZ-07 | Gia > 0, DECIMAL | UC04 | 🟠 |
| BR-BIZ-08 | Anh bat buoc | UC04 | 🟡 |
| BR-BIZ-09 | Khong xoa Master Data active | UC04 | 🔴 |
| BR-BIZ-10 | Right to Deletion chi sau checkout | UC05 | 🔴 |
| BR-BIZ-11 | Ngay check-in hop le | UC06 UC07 | 🟠 |
| **BR-BIZ-12** | **STRICT CONCURRENCY chong double-booking** | **UC07** | 🔴 |
| BR-BIZ-13 | Lock phong 10 phut | UC07 | 🔴 |
| BR-BIZ-14 | Coc 30% | UC07 | 🟠 |
| BR-BIZ-15 | Hoan coc 100% > 48h | UC07 | 🔴 |
| BR-BIZ-16 | Khong hoan coc <= 48h | UC07 | 🔴 |
| BR-BIZ-17 | Check-in tu 14:00 | UC09 | 🟡 |
| BR-BIZ-18 | Check-out truoc 12:00 | UC09 | 🟡 |
| **BR-BIZ-19** | **Billing Gate chan check-out** | **UC09 UC20** | 🔴 |
| BR-BIZ-20 | Room State Machine | UC10 | 🟠 |
| BR-BIZ-21 | MAINTENANCE khong dat | UC06 UC10 | 🟠 |
| BR-BIZ-22 | Gan so phong vat ly | UC09 | 🔴 |
| **BR-BIZ-23** | **Room Service chi CHECKED_IN** | **UC11** | 🔴 |
| BR-BIZ-24 | Room Service 24/7 | UC11 | 🟡 |
| BR-BIZ-25 | KOT khong rollback | UC13 | 🟠 |
| **BR-BIZ-26** | **Chong double-booking ban** | **UC12** | 🔴 |
| BR-BIZ-26A | Hostess Board theo ngay hien tai | UC25 | 🟠 |
| **BR-BIZ-26B** | **Table Reservation State Machine** | **UC25** | 🔴 |
| BR-BIZ-26C | No-show 30 phut giai phong ban | UC25 | 🟠 |
| BR-BIZ-26D | Doi ban kiem tra capacity va slot | UC25 | 🟠 |
| BR-BIZ-26E | Walk-in phai tao reservation record | UC25 | 🟡 |
| **BR-BIZ-27** | **Charge to Room chi CHECKED_IN** | **UC14** | 🔴 |
| BR-BIZ-28 | KOT >= 1 item | UC11 UC13 | 🟡 |
| BR-BIZ-29 | Timestamp KOT | UC13 | 🟡 |
| BR-BIZ-30 | SOLD_OUT tu an | UC11 | 🟡 |

### 4.3 BR-BIZ -> UC Mapping Module 4-5

| BR ID | Ten Business Rule | UC Truc tiep | Priority |
| :--- | :--- | :--- | :---: |
| **BR-BIZ-31** | **Chong over-booking tour** | **UC16** | 🔴 |
| BR-BIZ-32 | Khong dat tour qua khu | UC16 | 🟠 |
| BR-BIZ-33 | QR Code ve tour | UC16 | 🟠 |
| **BR-BIZ-34** | **Guide chi xem manifest minh** | **UC17** | 🔴 |
| BR-BIZ-35 | Review sau trai nghiem | UC18 | 🟠 |
| BR-BIZ-36 | 1 booking = 1 review | UC18 | 🟡 |
| BR-BIZ-37 | Review PENDING truoc public | UC18 UC19 | 🟠 |
| BR-BIZ-38 | Thoi han 30 ngay review | UC18 | 🟡 |
| **BR-BIZ-39** | **Invoice = 100% Folio items** | **UC20** | 🔴 |
| BR-BIZ-40 | VAT 8% | UC20 | 🔴 |
| BR-BIZ-41 | Khau tru coc tu dong | UC20 | 🔴 |
| **BR-BIZ-42** | **Invoice Immutable sau PAID** | **UC21** | 🔴 |
| BR-BIZ-43 | Phuong thuc thanh toan | UC21 | 🟠 |
| BR-BIZ-44 | USALI Revenue Classification | UC23 | 🟠 |
| BR-BIZ-45 | Occupancy Rate formula | UC22 | 🟡 |
| BR-BIZ-46 | Night Audit | UC22 UC23 | 🟡 |
| BR-BIZ-47 | Excel du Sheet | UC24 | 🟡 |
| BR-BIZ-48 | PDF chu ky dien tu | UC24 | 🟡 |

### 4.4 BR-DATA & BR-TECH -> UC Mapping

| BR ID | Ten Business Rule | UC Truc tiep | Priority |
| :--- | :--- | :--- | :---: |
| BR-DATA-01 | FK ON DELETE RESTRICT | UC07 UC14 UC20 | 🟠 |
| BR-DATA-02 | DECIMAL 15-2 tien te | UC07 UC14 UC16 UC20 UC21 | 🟠 |
| BR-DATA-03 | Timestamp created_at/updated_at | Tat ca UC co ghi DB | 🟠 |
| BR-DATA-04 | Soft Delete | UC05 UC13 | 🟠 |
| **BR-DATA-05** | UUID v4 PK | UC01 UC07 UC12 UC16 | 🔴 |
| **BR-DATA-05A** | Unique active table slot | UC12 UC25 | 🔴 |
| BR-DATA-06 | Folio phai co booking_id | UC14 UC20 | 🟠 |
| BR-DATA-07 | Email Unique Index | UC01 UC03 | 🟠 |
| BR-DATA-08 | Booking Status State Machine | UC07 UC09 | 🟠 |
| BR-TECH-01 | Rate Limiting 100/min | UC01 UC06 | 🟠 |
| **BR-TECH-02** | Idempotent Payment | UC07 UC16 UC21 | 🔴 |
| **BR-TECH-03** | Webhook HMAC-SHA256 | UC07 UC21 | 🔴 |
| BR-TECH-04 | Real-time KOT < 3s | UC11 UC13 | 🟠 |
| BR-TECH-05 | External API Timeout | UC07 UC15 UC21 | 🟠 |
| BR-TECH-06 | Graceful Degradation | UC15 | 🟠 |
| BR-TECH-07 | Image Validation | UC02 UC04 | 🟠 |
| BR-TECH-08 | Logging & Monitoring | System-wide | 🟠 |

---

## PHAN 5 — COVERAGE ANALYSIS & GAP REPORT

### 5.1 Coverage Summary

| Metric | Gia tri | Ty le |
| :--- | :---: | :---: |
| Tong Use Cases | 25 | 100% |
| UC co >= 1 BR | 25 | 100% PASS |
| Tong Business Rules | 65 + 6 supplemental | 100% |
| BR traced den >= 1 UC | 65 + 6 supplemental | 100% PASS |
| BR-LEGAL traced | 19/19 | 100% PASS |
| BR-BIZ traced | 48/48 + 5 supplemental | 100% PASS |
| BR-DATA traced | 8/8 + 1 supplemental | 100% PASS |
| BR-TECH traced | 8/8 | 100% PASS |
| Critical BRs can pass truoc launch | 30 | Xem Critical Path |
| Test Cases planned | 185 | 0% thuc thi |

### 5.2 Top 10 UC phuc tap nhat theo so BRs

| Rank | UC ID | Ten | # BRs | Complexity |
| :---: | :--- | :--- | :---: | :--- |
| 1 | UC07 | Dat Phong & Thanh Toan Coc | 13 | 🔴 Rat cao |
| 2 | UC09 | Check-In & Check-Out | 10 | 🔴 Rat cao |
| 3 | UC21 | Xu ly Thanh toan | 7 | 🔴 Cao |
| 4 | UC16 | Dat Tour | 8 | 🟠 Cao |
| 5 | UC01 | Dang ky & Dang nhap | 8 | 🟠 Cao |
| 6 | UC02 | Quan ly Profile & ID | 6 | 🔴 Cao |
| 7 | UC05 | Right to Deletion | 6 | 🔴 Cao |
| 8 | UC20 | Tao Hoa don TH | 5 | 🔴 Cao |
| 9 | UC03 | Quan ly Tai khoan | 6 | 🟠 Trung binh |
| 10 | UC25 | Quan ly Dat Ban & Seating | 7 | 🟠 Trung binh |

### 5.3 Critical Path — Thu tu Implementation

```
PHASE 1 — Foundation Sprint 1-2:
  UC01 -> UC02 -> UC03 -> UC04
  [Auth, Profile, Admin, Master Data]
  BR-LEGAL-07 HTTPS bat dau tu day

PHASE 2 — Core PMS Sprint 3-4:
  UC06 -> UC07 -> UC08 -> UC09 -> UC10
  [Search, Booking, Dashboard, Check-in/out, Room Status]
  CRITICAL: BR-BIZ-12 double-booking PHAI implement trong phase nay
  CRITICAL: BR-BIZ-19 checkout gate PHAI implement trong phase nay

PHASE 3 — POS Sprint 5:
  UC11 -> UC12 -> UC25 -> UC13 -> UC14
  [Room Service, Restaurant Reservation, Seating/No-Show, KOT, Charge to Room]

PHASE 4 — Tour Sprint 6:
  UC15 -> UC16 -> UC17 -> UC18 -> UC19
  [Browse, Book Tour, Manifest, Review, Moderation]

PHASE 5 — Billing & Reports Sprint 7:
  UC20 -> UC21 -> UC22 -> UC23 -> UC24
  [Invoice, Payment, Dashboards, Reports]

CROSS-CUTTING Throughout ALL phases:
  UC05 Right to Deletion — xu ly cuoi cung sau co user data
```

### 5.4 Gap Analysis

| Gap ID | Mo ta Gap | Loai | Khuyen nghi |
| :--- | :--- | :--- | :--- |
| GAP-01 | BR-LEGAL-09 Data Breach 72h chua co UC implement | System-wide | Them UC26: System Monitoring & Incident Response |
| GAP-02 | BR-LEGAL-10 No data cross-border chua co UC kiem soat | Infrastructure | Can Infrastructure Requirements rieng |
| GAP-03 | BR-BIZ-46 Night Audit chua co UC rieng | Background Task | Xem xet UC26: Night Audit Scheduler |
| GAP-04 | BR-TECH-08 Logging & Monitoring chua co UC implement | Cross-cutting | Can Non-Functional Requirements document |
| GAP-05 | 185 Test Cases planning nhung chua viet | Testing | Can Test Plan document + Sprint 8 QA |

---

## PHAN 6 — TEST COVERAGE MATRIX

### 6.1 Planned Test Cases theo UC

| UC ID | Unit | Integration | Security | Total | Status |
| :--- | :---: | :---: | :---: | :---: | :---: |
| UC01 | 8 | 2 | 3 | 13 | ⬜ |
| UC02 | 6 | 1 | 4 | 11 | ⬜ |
| UC03 | 6 | 1 | 2 | 9 | ⬜ |
| UC04 | 5 | 1 | 1 | 7 | ⬜ |
| UC05 | 6 | 2 | 3 | 11 | ⬜ |
| UC06 | 3 | 1 | 0 | 4 | ⬜ |
| UC07 | 11 | 3 | 2 | 16 | ⬜ |
| UC08 | 2 | 1 | 1 | 4 | ⬜ |
| UC09 | 10 | 3 | 2 | 15 | ⬜ |
| UC10 | 2 | 1 | 0 | 3 | ⬜ |
| UC11 | 5 | 2 | 1 | 8 | ⬜ |
| UC12 | 2 | 1 | 0 | 3 | ⬜ |
| UC13 | 4 | 1 | 0 | 5 | ⬜ |
| UC14 | 3 | 2 | 0 | 5 | ⬜ |
| UC25 | 5 | 2 | 0 | 7 | ⬜ |
| UC15 | 4 | 1 | 0 | 5 | ⬜ |
| UC16 | 8 | 2 | 1 | 11 | ⬜ |
| UC17 | 2 | 1 | 1 | 4 | ⬜ |
| UC18 | 4 | 1 | 0 | 5 | ⬜ |
| UC19 | 1 | 1 | 0 | 2 | ⬜ |
| UC20 | 5 | 2 | 0 | 7 | ⬜ |
| UC21 | 7 | 2 | 1 | 10 | ⬜ |
| UC22 | 2 | 1 | 0 | 3 | ⬜ |
| UC23 | 2 | 1 | 0 | 3 | ⬜ |
| UC24 | 3 | 1 | 0 | 4 | ⬜ |
| **TOTAL** | **126** | **37** | **22** | **185** | **0%** |

### 6.2 Critical Test Cases Phai PASS truoc khi Launch

| TC ID | UC | BR | Ten Test | Expected Result | Status |
| :--- | :--- | :--- | :--- | :--- | :---: |
| TC-UC07-01 | UC07 | BR-BIZ-12 | 2 concurrent booking cung phong/thoi gian | 1 success 200, 1 tra 409 Conflict | ⬜ |
| TC-UC09-08 | UC09 | BR-BIZ-19 | Checkout khi Folio con no | HTTP 422 Outstanding balance X VND | ⬜ |
| TC-UC02-01 | UC02 | BR-LEGAL-01 | Passport luu DB | DB column = ciphertext AES-256-GCM khong plaintext | ⬜ |
| TC-UC02-02 | UC02 | BR-LEGAL-02 | Dang ky khong tich consent | HTTP 422 Consent required | ⬜ |
| TC-UC05-01 | UC05 | BR-LEGAL-03 | Deletion request phe duyet T=0 | deleted_at set truoc T+72h | ⬜ |
| TC-UC16-01 | UC16 | BR-BIZ-31 | 2 concurrent book slot cuoi tour | 1 success, 1 tra 409 No slots available | ⬜ |
| TC-UC14-01 | UC14 | BR-BIZ-27 | Guest khong CHECKED_IN goi Charge to Room | HTTP 403 Forbidden | ⬜ |
| TC-UC21-05 | UC21 | BR-TECH-02 | Gui 2 payment cung idempotency_key | Same result, khong double charge | ⬜ |
| TC-UC17-01 | UC17 | BR-BIZ-34 | Tour Guide A xem manifest Guide B | HTTP 403 Forbidden | ⬜ |
| TC-UC12-01 | UC12 | BR-BIZ-26 | 2 concurrent table booking cung ban/time | 1 success, 1 tra 409 Conflict | ⬜ |
| TC-UC25-03 | UC25 | BR-BIZ-26B | Chuyen trang thai CONFIRMED truc tiep sang COMPLETED | HTTP 422 Invalid transition | ⬜ |
| TC-UC25-04 | UC25 | BR-BIZ-26C | Mark NO_SHOW truoc `slot_start + 30 phut` | HTTP 422 No-show window not reached | ⬜ |

---

## PHU LUC — CHANGE LOG

| Version | Ngay | Tac gia | Thay doi |
| :--- | :--- | :--- | :--- |
| 1.0 | 16/09/2026 | BA Agent + SA Team | Tao moi — Full RTM: 65 BRs x 24 UCs |

---

RTM la living document. Moi Sprint Planning phai:
1. Cap nhat Test Status TODO -> DONE hoac FAIL
2. Them UC/BR moi phat sinh
3. Dieu chinh Priority neu co thay doi tu PO/Legal

**TONG KET RTM v1.0:**
- 25 Use Cases — 100% traced den Business Rules
- 65 Business Rules + 6 UC25 supplemental rules — 100% traced den Use Cases
- 185 Test Cases — Planned, cho Sprint 8 QA Phase
- 5 Gaps — Can bo sung NFR document va 2 UC moi
