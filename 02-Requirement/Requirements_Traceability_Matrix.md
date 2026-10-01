# MA TRẬN TRUY XUẤT YÊU CẦU (REQUIREMENTS TRACEABILITY MATRIX - RTM)

## Dự án: PhucNguyen Resort & Tour Hub — SWP391-HOS-02

| Thuộc tính         | Nội dung                                                                                                                    |
| :----------------- | :-------------------------------------------------------------------------------------------------------------------------- |
| **Dự án**          | SWP391-HOS-02 — PhucNguyen Resort & Tour Hub                                                                                |
| **Phương pháp**    | Use Case Modeling — UML 2.5.1                                                                                               |
| **Tài liệu nguồn** | `SWP391-HOS-02.md` · `Business_Rules.md` · `UseCase_Diagram.drawio` · `UseCase_Specifications.md`                           |
| **Ngày lập**       | 16/09/2026                                                                                                                  |
| **Cập nhật**       | 22/09/2026 (Chuẩn hóa tiếng Việt có dấu toàn diện & Đồng bộ hóa 6 Human Actors, 3 External Systems & 6 Main Business Flows) |
| **Phiên bản**      | 2.1                                                                                                                         |
| **Tác giả**        | Senior BA & Solution Architect — PhucNguyen Team                                                                            |

> 💡 **RTM là "sợi chỉ vàng" kết nối xuyên suốt:**
> **Quy định Pháp lý & Nghiệp vụ (BR) $\longleftrightarrow$ Use Case (UC) $\longleftrightarrow$ Kịch bản Kiểm thử (TC) $\longleftrightarrow$ Mã nguồn Triển khai (Code).**
> Mọi thay đổi trong yêu cầu nghiệp vụ đều phải được truy xuất và cập nhật đồng bộ trên toàn bộ RTM để chống sai lệch hệ thống.

---

## PHẦN 1 — QUY ƯỚC & DANH SÁCH THÀNH PHẦN (ARTIFACTS)

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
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
=======
### 1.1 Danh sách 24 Use Cases

| UC ID    | Tên Use Case                                             | Module     | Tác nhân chính (Actor)                 | Mức độ ưu tiên |
| :------- | :------------------------------------------------------- | :--------- | :------------------------------------- | :------------: |
| **UC01** | Đăng ký & Đăng nhập bảo mật                              | M1 Auth    | Guest (Đăng ký) / Customer (Đăng nhập) |  🔴 Cao nhất   |
| **UC02** | Quản lý Hồ sơ & Tải lên CCCD/Hộ chiếu                    | M1 Auth    | Customer                               |  🔴 Cao nhất   |
| **UC03** | Quản lý Tài khoản & Phân quyền Nhân viên                 | M1 Auth    | Admin                                  |  🔴 Cao nhất   |
| **UC04** | Quản lý Dữ liệu Danh mục (Master Data)                   | M1 Auth    | Admin                                  |     🟠 Cao     |
| **UC05** | Quyền Được Xóa Dữ liệu theo NĐ 356/2025                  | M1 Auth    | Customer / Admin                       |  🔴 Cao nhất   |
| **UC06** | Tìm kiếm Phòng Trống theo Thời gian thực                 | M2 Room    | Guest (Customer kế thừa)               |     🟠 Cao     |
| **UC07** | Đặt Phòng & Thanh toán Tiền cọc                          | M2 Room    | Customer                               |  🔴 Cao nhất   |
| **UC08** | Bảng Điều khiển Khách Đến/Đi Hàng ngày                   | M2 Room    | Receptionist                           |     🟠 Cao     |
| **UC09** | Thủ tục Nhận phòng (Check-In) & Trả phòng (Check-Out)    | M2 Room    | Receptionist                           |  🔴 Cao nhất   |
| **UC10** | Cập nhật Trạng thái Buồng phòng Vật lý                   | M2 Room    | Receptionist / Housekeeping            | 🟡 Trung bình  |
| **UC11** | Đặt Món Ăn Dịch vụ Phòng (Room Service)                  | M3 POS     | Customer (Đang lưu trú - CHECKED_IN)   |     🟠 Cao     |
| **UC12** | Đặt Bàn Nhà hàng Trực tuyến                              | M3 POS     | Customer / Guest                       | 🟡 Trung bình  |
| **UC13** | Quản lý Phiếu Bếp (Kitchen Order Ticket - KOT)           | M3 POS     | F&B Staff (Bếp/Nhà hàng)               |  🔴 Cao nhất   |
| **UC14** | Tích hợp Ghi nợ vào Hóa đơn Phòng (Charge to Room Folio) | M3 POS     | F&B Staff / Customer                   |  🔴 Cao nhất   |
| **UC15** | Duyệt Tour & Xem Thời tiết / Bản đồ Số                   | M4 Tour    | Guest (Customer kế thừa)               | 🟡 Trung bình  |
| **UC16** | Đặt Tour Du lịch & Mua Bảo hiểm                          | M4 Tour    | Customer                               |     🟠 Cao     |
| **UC17** | Xem Danh sách Đoàn Khách Đi Tour (Passenger Manifest)    | M4 Tour    | Tour Guide                             | 🟡 Trung bình  |
| **UC18** | Gửi Đánh giá & Chấm điểm Trải nghiệm 5 Sao               | M4 Tour    | Customer                               | 🟡 Trung bình  |
| **UC19** | Kiểm duyệt Đánh giá Khách hàng                           | M4 Tour    | Admin                                  | 🟡 Trung bình  |
| **UC20** | Tạo Hóa đơn Tổng hợp (Master Folio Invoicing)            | M5 Billing | Receptionist                           |  🔴 Cao nhất   |
| **UC21** | Xử lý Thanh toán Hóa đơn Tổng hợp                        | M5 Billing | Receptionist                           |  🔴 Cao nhất   |
| **UC22** | Bảng Điều khiển Tỷ lệ Lấp đầy Phòng (Occupancy & RevPAR) | M5 Billing | Admin / Giám đốc                       | 🟡 Trung bình  |
| **UC23** | Báo cáo Doanh thu theo Nguồn Chuẩn USALI & Night Audit   | M5 Billing | Admin / Night Auditor                  | 🟡 Trung bình  |
| **UC24** | Xuất Báo cáo Tài chính & Khai báo Tạm trú (Excel/PDF)    | M5 Billing | Admin / Kế toán                        | 🟡 Trung bình  |
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

---

### 1.2 Tóm tắt 65 Quy tắc Nghiệp vụ (Business Rules Register)

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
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
=======
| Nhóm Quy tắc       | Phạm vi điều chỉnh                                                          | Số lượng | Mức độ trọng yếu             |
| :----------------- | :-------------------------------------------------------------------------- | :------: | :--------------------------- |
| **BR-LEGAL 01–19** | Nghị định 356/2025/NĐ-CP, Luật Cư trú 2020, Luật Du lịch 2017, Luật Kế toán |    19    | Tuân thủ pháp luật bắt buộc  |
| **BR-BIZ 01–48**   | Quy tắc nghiệp vụ vận hành kinh doanh xuyên suốt 5 Module                   |    48    | Ràng buộc nghiệp vụ cốt lõi  |
| **BR-DATA 01–08**  | Ràng buộc toàn vẹn dữ liệu DB Schema & Tính nhất quán                       |    8     | Toàn vẹn cơ sở dữ liệu       |
| **BR-TECH 01–08**  | Yêu cầu kỹ thuật mang tính chất ràng buộc nghiệp vụ                         |    8     | Hiệu năng & Bảo mật hệ thống |
| **TỔNG CỘNG**      |                                                                             |  **65**  | **100% Đã được phân bổ**     |
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

---

## PHẦN 2 — MA TRẬN TỔNG THỂ: USE CASE x BUSINESS RULES x ACTORS

| UC ID    | Tên Use Case                      | Tác nhân chính (Primary Actor) | Quy tắc Nghiệp vụ Trực tiếp                                                                                                                              | Quy tắc Nghiệp vụ Gián tiếp | Mức ưu tiên |
| :------- | :-------------------------------- | :----------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------- | :-------------------------- | :---------: |
| **UC01** | Đăng ký & Đăng nhập               | Guest / Customer               | BR-LEGAL-07, BR-BIZ-01, BR-BIZ-02, BR-BIZ-03, BR-BIZ-04, BR-DATA-05, BR-DATA-07, BR-TECH-01                                                              | —                           |     🔴      |
| **UC02** | Quản lý Hồ sơ & CCCD/Hộ chiếu     | Customer                       | BR-LEGAL-01, BR-LEGAL-02, BR-LEGAL-05, BR-LEGAL-06, BR-LEGAL-07, BR-TECH-07                                                                              | BR-LEGAL-04 qua UC05        |     🔴      |
| **UC03** | Quản lý Tài khoản & Phân quyền    | Admin                          | BR-LEGAL-05, BR-LEGAL-06, BR-LEGAL-07, BR-BIZ-05, BR-BIZ-06, BR-DATA-07                                                                                  | BR-BIZ-01 qua UC01          |     🔴      |
| **UC04** | Quản lý Master Data               | Admin                          | BR-LEGAL-07, BR-LEGAL-16, BR-BIZ-07, BR-BIZ-08, BR-BIZ-09, BR-TECH-07                                                                                    | —                           |     🟠      |
| **UC05** | Quyền Được Xóa Dữ liệu            | Customer / Admin               | BR-LEGAL-03, BR-LEGAL-04, BR-LEGAL-05, BR-LEGAL-07, BR-LEGAL-08, BR-BIZ-10, BR-DATA-04                                                                   | BR-LEGAL-01, 02 qua UC02    |     🔴      |
| **UC06** | Tìm kiếm Phòng Trống              | Guest / Customer               | BR-LEGAL-07, BR-BIZ-11, BR-BIZ-21, BR-TECH-01                                                                                                            | —                           |     🟠      |
| **UC07** | Đặt Phòng & Thanh toán Cọc        | Customer                       | BR-LEGAL-07, BR-BIZ-11,**BR-BIZ-12**, BR-BIZ-13, BR-BIZ-14, BR-BIZ-15, BR-BIZ-16, BR-DATA-02, BR-DATA-05, BR-DATA-08, BR-TECH-02, BR-TECH-03, BR-TECH-05 | BR-BIZ-01 qua UC01          |     🔴      |
| **UC08** | Dashboard Khách Đến/Đi            | Receptionist                   | BR-LEGAL-06, BR-LEGAL-07                                                                                                                                 | —                           |     🟠      |
| **UC09** | Check-In & Check-Out              | Receptionist                   | BR-LEGAL-07, BR-LEGAL-11, BR-LEGAL-12, BR-LEGAL-13, BR-LEGAL-14, BR-LEGAL-15, BR-BIZ-17, BR-BIZ-18,**BR-BIZ-19**, BR-BIZ-22, BR-DATA-08                  | BR-BIZ-20, 21 qua UC10      |     🔴      |
| **UC10** | Trạng thái Phòng Vật lý           | Receptionist / Housekeeping    | BR-LEGAL-07, BR-BIZ-20, BR-BIZ-21                                                                                                                        | —                           |     🟡      |
| **UC11** | Đặt Món Room Service              | Customer (CHECKED_IN)          | BR-LEGAL-07,**BR-BIZ-23**, BR-BIZ-24, BR-BIZ-28, BR-BIZ-30, BR-TECH-04                                                                                   | BR-BIZ-27 qua UC14          |     🟠      |
| **UC12** | Đặt Bàn Nhà hàng                  | Customer / Guest               | BR-LEGAL-07,**BR-BIZ-26**, BR-DATA-05                                                                                                                    | —                           |     🟡      |
| **UC13** | Quản lý Phiếu Bếp KOT             | F&B Staff                      | BR-LEGAL-07, BR-BIZ-25, BR-BIZ-28, BR-BIZ-29, BR-TECH-04                                                                                                 | —                           |     🔴      |
| **UC14** | Charge to Room Folio              | F&B Staff / Customer           | BR-LEGAL-07,**BR-BIZ-27**, BR-DATA-06                                                                                                                    | BR-DATA-02                  |     🔴      |
| **UC15** | Duyệt Tour & Thời tiết / Bản đồ   | Guest / Customer               | BR-LEGAL-07, BR-LEGAL-16, BR-LEGAL-17, BR-TECH-05, BR-TECH-06                                                                                            | —                           |     🟡      |
| **UC16** | Đặt Tour Du lịch                  | Customer                       | BR-LEGAL-07, BR-LEGAL-18, BR-LEGAL-19,**BR-BIZ-31**, BR-BIZ-32, BR-BIZ-33, BR-DATA-02, BR-DATA-05, BR-TECH-02                                            | BR-LEGAL-16 qua UC15        |     🟠      |
| **UC17** | Xem Manifest Đoàn Tour            | Tour Guide                     | BR-LEGAL-07,**BR-BIZ-34**, BR-LEGAL-06                                                                                                                   | —                           |     🟡      |
| **UC18** | Gửi Đánh giá 5 Sao                | Customer                       | BR-LEGAL-07, BR-BIZ-35, BR-BIZ-36, BR-BIZ-37, BR-BIZ-38                                                                                                  | —                           |     🟡      |
| **UC19** | Kiểm duyệt Đánh giá               | Admin                          | BR-LEGAL-07, BR-BIZ-37                                                                                                                                   | —                           |     🟡      |
| **UC20** | Tạo Hóa đơn Tổng hợp              | Receptionist                   | BR-LEGAL-07,**BR-BIZ-39**, BR-BIZ-40, BR-BIZ-41, BR-DATA-02, BR-DATA-06                                                                                  | BR-BIZ-19 (Gate của UC09)   |     🔴      |
| **UC21** | Xử lý Thanh toán Hóa đơn          | Receptionist                   | BR-LEGAL-07,**BR-BIZ-42**, BR-BIZ-43, BR-DATA-02, BR-DATA-03, BR-TECH-02, BR-TECH-03, BR-TECH-05                                                         | —                           |     🔴      |
| **UC22** | Dashboard Tỷ lệ Lấp đầy           | Admin / Giám đốc               | BR-LEGAL-07, BR-BIZ-45, BR-BIZ-46                                                                                                                        | —                           |     🟡      |
| **UC23** | Dashboard Doanh thu USALI & Audit | Admin / Night Auditor          | BR-LEGAL-07, BR-BIZ-44, BR-BIZ-46                                                                                                                        | —                           |     🟡      |
| **UC24** | Xuất Báo cáo Tài chính & Tạm trú  | Admin / Kế toán                | BR-LEGAL-07, BR-LEGAL-12, BR-BIZ-47, BR-BIZ-48                                                                                                           | BR-BIZ-44 (UC23), 45 (UC22) |     🟡      |

_(Ghi chú: **In đậm** = Quy tắc cốt lõi mang tính chất Chốt chặn - Critical Gatekeeper của Use Case)_

---

## PHẦN 3 — CHI TIẾT TRUY XUẤT THEO MODULE (MODULE-LEVEL RTM)

### MODULE 1 — Xác thực, Hồ sơ Cá nhân & Dữ liệu Danh mục

#### UC01: Đăng ký & Đăng nhập bảo mật

- **Tác nhân:** Guest (Chính), Cổng Email/SMS API (Thứ cấp)
- **Quan hệ UC:** Được `include` bởi UC03, UC07, UC11, UC16.

| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                        | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| BR-BIZ-01   |   🔴    | Mật khẩu$\ge$ 8 ký tự, băm BCrypt cost $\ge$ 12, tuyệt đối không lưu plaintext                    | TC-UC01-01        | 🟢 Passed |
| BR-BIZ-02   |   🟠    | Khóa tài khoản tạm thời 15 phút sau 5 lần đăng nhập sai; sai 10 lần khóa vĩnh viễn cần Admin mở   | TC-UC01-02        | 🟢 Passed |
| BR-BIZ-03   |   🔴    | JWT: Access Token sống 15 phút, Refresh Token sống 7 ngày lưu HttpOnly Cookie, thu hồi khi logout | TC-UC01-03        | 🟢 Passed |
| BR-BIZ-04   |   🟠    | Tài khoản chưa xác thực Email/OTP không được phép thực hiện giao dịch tài chính (đặt phòng/tour)  | TC-UC01-04        | 🟡 Passed một phần |
| BR-DATA-05  |   🔴    | Khóa chính ID người dùng bắt buộc dùng UUID v4                                                    | TC-UC01-05        | 🟢 Passed |
| BR-DATA-07  |   🟠    | Email phải đánh UNIQUE INDEX — mỗi địa chỉ email chỉ thuộc về 1 tài khoản duy nhất                | TC-UC01-06        | 🟢 Passed |
| BR-LEGAL-07 |   🔴    | Bắt buộc kết nối an toàn HTTPS/TLS 1.3, nghiêm cấm fallback về HTTP thường                        | TC-UC01-07        | 🟡 Passed một phần |
| BR-TECH-01  |   🟠    | Giới hạn tần suất gọi API (Rate Limiting): tối đa 100 req/phút/IP trên endpoint đăng nhập         | TC-UC01-08        | 🟢 Passed |

---

#### UC02: Quản lý Hồ sơ & Tải lên CCCD/Hộ chiếu

- **Tác nhân:** Customer (Chính)
- **Quan hệ UC:** Mở rộng (`extend`) sang UC05 khi khách thực thi quyền xóa dữ liệu.

| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                              | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| BR-LEGAL-01 |   🔴    | Mã hóa AES-256-GCM đối với số CCCD/Hộ chiếu và file ảnh định danh trước khi lưu DB                      | TC-UC02-01        | 🟢 Passed |
| BR-LEGAL-02 |   🔴    | Thu thập Đồng ý Tường minh (Explicit Consent), ghi vết log Timestamp + IP trước khi lưu dữ liệu cá nhân | TC-UC02-02        | 🟢 Passed |
| BR-LEGAL-05 |   🔴    | Ghi vết Kiểm toán (Audit Log) toàn bộ thao tác CRUD trên dữ liệu định danh, thời gian lưu$\ge$ 5 năm    | TC-UC02-03        | 🟢 Passed |
| BR-LEGAL-06 |   🔴    | Áp dụng Nguyên tắc Đặc quyền Tối thiểu: Chỉ Lễ tân/Admin được xem CCCD dạng che mờ (`****1234`)         | TC-UC02-04        | 🟢 Passed |
| BR-LEGAL-07 |   🔴    | Toàn bộ đường truyền tải ảnh CCCD/Passport phải qua giao thức HTTPS/TLS 1.3                             | TC-UC02-05        | 🔵 Test thủ công |
| BR-TECH-07  |   🟠    | Xác thực định dạng file upload: Kiểm tra MIME type thực tế (JPG, PNG, WEBP, PDF), dung lượng$\le$ 5MB   | TC-UC02-06        | 🟢 Passed |

---

#### UC03: Quản lý Tài khoản & Phân quyền Nhân viên

- **Tác nhân:** Admin (Chính)

| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                          | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :------------------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| BR-BIZ-05   |   🟠    | Một tài khoản nhân viên chỉ được gán đúng 1 vai trò (Role) tại một thời điểm                                        | TC-UC03-01        | 🟢 Passed |
| BR-BIZ-06   |   🟡    | Quản trị viên (Admin) không được tự vô hiệu hóa tài khoản của chính mình; hệ thống phải duy trì$\ge$ 2 Admin active | TC-UC03-02        | 🟢 Passed |
| BR-LEGAL-05 |   🔴    | Ghi Audit Log toàn bộ thao tác thêm mới, đổi quyền hoặc vô hiệu hóa tài khoản nhân sự                               | TC-UC03-03        | 🟢 Passed |
| BR-LEGAL-06 |   🔴    | Kiểm soát quyền hạn (RBAC) chặt chẽ tại tầng Backend API, không phụ thuộc ẩn/hiện trên giao diện UI                 | TC-UC03-04        | 🟢 Passed |
| BR-DATA-07  |   🟠    | Ràng buộc duy nhất trên trường Email nội bộ nhân viên                                                               | TC-UC03-05        | 🟢 Passed |
| BR-BIZ-01   |   🔴    | Mật khẩu cấp phát lần đầu cho nhân viên phải được băm an toàn theo chuẩn BCrypt                                     | TC-UC03-06        | 🟢 Passed |

---

#### UC04: Quản lý Dữ liệu Danh mục (Master Data)

- **Tác nhân:** Admin (Chính)

| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                              | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| BR-BIZ-07   |   🟠    | Đơn giá phòng, món ăn, tour phải$> 0$, lưu kiểu dữ liệu DECIMAL(15,2), nghiêm cấm giá trị âm            | TC-UC04-01        | ⬜ Chờ test |
| BR-BIZ-08   |   🟡    | Mọi danh mục hiển thị công khai (phòng, món ăn, tour) phải có ít nhất$\ge$ 1 hình ảnh trước khi publish | TC-UC04-02        | ⬜ Chờ test |
| BR-BIZ-09   |   🔴    | Nghiêm cấm xóa vật lý (Hard Delete) phòng, món, tour khi đang có booking`CONFIRMED` hoặc `CHECKED_IN`   | TC-UC04-03        | ⬜ Chờ test |
| BR-LEGAL-16 |   🔴    | Master data tour bắt buộc phải cấu hình: Cảnh báo an toàn, Hợp đồng bảo hiểm và Chính sách hoàn hủy     | TC-UC04-04        | ⬜ Chờ test |
| BR-TECH-07  |   🟠    | Tự động kiểm tra MIME và resize ảnh danh mục tối đa 2048x1536px để tối ưu dung lượng                    | TC-UC04-05        | ⬜ Chờ test |

---

#### UC05: Quyền Được Xóa Dữ liệu theo Nghị định 356/2025/NĐ-CP

- **Tác nhân:** Guest (Yêu cầu), Admin (Phê duyệt)

| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                            | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :------------------------------------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| BR-LEGAL-03 |   🔴    | Xử lý yêu cầu xóa dữ liệu cá nhân trong vòng tối đa**72 giờ** kể từ khi Admin phê duyệt hợp lệ                                        | TC-UC05-01        | 🟢 Passed |
| BR-LEGAL-04 |   🔴    | **Ẩn danh hóa (Anonymization):** Tên $\to$ `Anonymous_ID`, Email $\to$ Hash SHA-256, SĐT $\to$ NULL. Giữ lại chứng từ hóa đơn kế toán | TC-UC05-02        | 🟢 Passed |
| BR-LEGAL-05 |   🔴    | Ghi vết toàn bộ vòng đời của yêu cầu xóa dữ liệu (Tạo đơn$\to$ Duyệt $\to$ Thực thi $\to$ Báo cáo)                                    | TC-UC05-03        | 🟢 Passed |
| BR-LEGAL-08 |   🟠    | File scan hộ chiếu/CCCD tự động xóa vĩnh viễn sau 30 ngày kể từ lúc check-out; hồ sơ hóa đơn giữ$\ge$ 5 năm                           | TC-UC05-04        | 🟢 Passed |
| BR-BIZ-10   |   🔴    | Chỉ cho phép kích hoạt xóa dữ liệu khi khách không còn bất kỳ booking nào ở trạng thái`CONFIRMED`/`CHECKED_IN`                        | TC-UC05-05        | 🟢 Passed |
| BR-DATA-04  |   🟠    | Áp dụng cơ chế Soft Delete (`deleted_at IS NOT NULL`) cho dữ liệu hồ sơ để bảo toàn toàn vẹn tham chiếu                               | TC-UC05-06        | 🟢 Passed |

---

### MODULE 2 — Đặt Phòng Trực Tuyến & Tiền Sảnh (PMS)

#### UC06: Tìm kiếm Phòng Trống theo Thời gian thực

- **Tác nhân:** Guest (Chính)

| Mã BR      | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                 | Mã Test Case (TC) | Trạng thái  |
| :--------- | :-----: | :--------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-BIZ-11  |   🟠    | Ngày Check-in$\ge$ Hôm nay; Ngày Check-out $>$ Check-in; Số đêm lưu trú từ 1 đến 30 đêm                    | TC-UC06-01        | ⬜ Chờ test |
| BR-BIZ-21  |   🟠    | Các phòng đang ở trạng thái`MAINTENANCE` (bảo trì) hoặc `OUT_OF_SERVICE` bị loại trừ khỏi kết quả tìm kiếm | TC-UC06-02        | ⬜ Chờ test |
| BR-TECH-01 |   🟠    | Áp dụng giới hạn Rate Limiting 100 req/phút/IP trên API tìm kiếm để chống bot cào dữ liệu                  | TC-UC06-03        | ⬜ Chờ test |

---

#### UC07: Đặt Phòng & Thanh toán Tiền cọc (13 Quy tắc — Cực kỳ Phức tạp)

- **Tác nhân:** Customer (Chính), Cổng Thanh Toán API (Thứ cấp), Cổng Email/SMS API (Thứ cấp)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                  | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :-------------------------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| **BR-BIZ-12** |   🔴    | **STRICT CONCURRENCY LOCK:** Ngăn chặn tuyệt đối tình trạng Double-Booking bằng Optimistic Lock / `SELECT FOR UPDATE`       | TC-UC07-01        | ⬜ Chờ test |
| BR-BIZ-13     |   🔴    | Khóa giữ phòng tối đa**15 phút** (`PENDING_PAYMENT`); tự động giải phóng phòng về kho trống nếu hết thời gian               | TC-UC07-02        | ⬜ Chờ test |
| BR-BIZ-14     |   🟠    | Bắt buộc đặt cọc tối thiểu**50%** tổng giá trị đặt phòng; Booking chỉ chuyển sang `CONFIRMED` khi thanh toán cọc thành công | TC-UC07-03        | ⬜ Chờ test |
| BR-BIZ-15     |   🔴    | Chính sách hoàn cọc: Hoàn lại 100% tiền cọc nếu khách yêu cầu hủy trước giờ check-in$> 48$ giờ                              | TC-UC07-04        | ⬜ Chờ test |
| BR-BIZ-16     |   🔴    | Không hoàn tiền cọc nếu khách hủy phòng trong vòng$\le 48$ giờ trước ngày check-in; gửi email thông báo chi tiết            | TC-UC07-05        | ⬜ Chờ test |
| BR-DATA-02    |   🟠    | Số tiền cọc và tổng tiền phòng phải lưu trữ dưới định dạng số học chính xác DECIMAL(15,2), nghiêm cấm dùng FLOAT            | TC-UC07-06        | ⬜ Chờ test |
| BR-DATA-05    |   🔴    | Định danh đơn đặt phòng (`Booking.id`) bắt buộc sử dụng định dạng UUID v4                                                   | TC-UC07-07        | ⬜ Chờ test |
| BR-DATA-08    |   🟠    | Máy trạng thái Booking:`PENDING_PAYMENT` $\to$ `CONFIRMED` $\to$ `CHECKED_IN` $\to$ `COMPLETED` / `CANCELLED`               | TC-UC07-08        | ⬜ Chờ test |
| BR-TECH-02    |   🔴    | Bắt buộc sinh`Idempotency-Key` cho mỗi request thanh toán gửi sang Gateway để chống trừ tiền 2 lần                          | TC-UC07-09        | ⬜ Chờ test |
| BR-TECH-03    |   🔴    | Xác thực chữ ký số HMAC-SHA256 trên mọi gói tin IPN Webhook gửi về từ Cổng thanh toán                                       | TC-UC07-10        | ⬜ Chờ test |
| BR-TECH-05    |   🟠    | Cấu hình Timeout cho kết nối Cổng thanh toán tối đa 30 giây kèm cơ chế xử lý lỗi graceful                                   | TC-UC07-11        | ⬜ Chờ test |

---

#### UC08: Bảng Điều khiển Khách Đến/Đi Hàng ngày

- **Tác nhân:** Receptionist (Chính)

| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                               | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-LEGAL-06 |   🔴    | Chỉ Lễ tân và Quản trị viên mới có quyền xem danh sách khách và số định danh nhân thân trên màn hình này | TC-UC08-01        | ⬜ Chờ test |
| BR-LEGAL-07 |   🔴    | Kết nối mã hóa dữ liệu HTTPS/TLS 1.3 bắt buộc                                                            | TC-UC08-02        | ⬜ Chờ test |

---

#### UC09: Thủ tục Check-In & Check-Out (10 Quy tắc — Trọng yếu Vận hành)

- **Tác nhân:** Receptionist (Chính), Cơ quan Công an sở tại (Thứ cấp)

| Mã BR           | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                      | Mã Test Case (TC) | Trạng thái  |
| :-------------- | :-----: | :------------------------------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| **BR-LEGAL-11** |   🔴    | **KHAI BÁO TẠM TRÚ PHÁP ĐỊNH:** Thu thập đủ 6 trường: Họ tên, Ngày sinh, Giới tính, Số CCCD/Passport, Quốc tịch, Đ/c thường trú | TC-UC09-01        | ⬜ Chờ test |
| BR-LEGAL-12     |   🔴    | Xuất danh sách khai báo tạm trú hàng ngày theo mẫu chuẩn quy định của cơ quan Công an trước 23h                                 | TC-UC09-02        | ⬜ Chờ test |
| BR-LEGAL-13     |   🟠    | Lưu trữ toàn bộ dữ liệu khai báo tạm trú trong hệ thống tối thiểu$\ge$ 2 năm theo Luật Cư trú 2020                              | TC-UC09-03        | ⬜ Chờ test |
| BR-LEGAL-14     |   🟠    | Khách quốc tế bắt buộc phải xác thực bằng Hộ chiếu (Passport) còn hạn, không chấp nhận giấy tờ thay thế                         | TC-UC09-04        | ⬜ Chờ test |
| BR-LEGAL-15     |   🟡    | Đẩy dữ liệu lên cổng dịch vụ công trực tuyến của Bộ Công An trong vòng 24 giờ sau khi khách check-in                            | TC-UC09-05        | ⬜ Chờ test |
| BR-BIZ-17       |   🟡    | Khung giờ Check-in tiêu chuẩn từ 14:00. Check-in sớm: trước 06:00 tính 100% tiền ngày; 06:00–12:00 phụ thu 50%                  | TC-UC09-06        | ⬜ Chờ test |
| BR-BIZ-18       |   🟡    | Giờ Check-out tiêu chuẩn là trước 12:00 trưa. Trả muộn từ 12:00–18:00 phụ thu 50%; sau 18:00 tính 100%                          | TC-UC09-07        | ⬜ Chờ test |
| **BR-BIZ-19**   |   🔴    | **CHỐT CHẶN CHECK-OUT (GATEKEEPER):** Chặn hoàn tất trả phòng nếu Master Folio có số dư khác 0 ($\text{Balance} \neq 0$)        | TC-UC09-08        | ⬜ Chờ test |
| BR-BIZ-22       |   🔴    | Bắt buộc phải gán số phòng vật lý thực tế (ví dụ: Villa V201) khi hoàn tất thủ tục Check-in                                     | TC-UC09-09        | ⬜ Chờ test |
| BR-DATA-08      |   🟠    | Chuyển đổi trạng thái booking:`CONFIRMED` $\to$ `CHECKED_IN` (Check-in) và `CHECKED_IN` $\to$ `COMPLETED` (Check-out)           | TC-UC09-10        | ⬜ Chờ test |

---

#### UC10: Cập nhật Trạng thái Buồng phòng Vật lý

- **Tác nhân:** Receptionist / Housekeeping (Chính)

| Mã BR     | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                      | Mã Test Case (TC) | Trạng thái  |
| :-------- | :-----: | :------------------------------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| BR-BIZ-20 |   🟠    | Vòng đời trạng thái phòng:`VACANT_CLEAN` $\to$ `OCCUPIED` $\to$ `DIRTY` $\to$ `CLEANING` $\to$ `INSPECTED` $\to$ `VACANT_CLEAN` | TC-UC10-01        | ⬜ Chờ test |
| BR-BIZ-21 |   🟠    | Phòng đang`MAINTENANCE` không được gán cho khách check-in và không được tính vào số phòng khả dụng                              | TC-UC10-02        | ⬜ Chờ test |

---

### MODULE 3 — Nhà Hàng POS & Dịch Vụ Phòng (Room Service)

#### UC11: Đặt Món Ăn Dịch vụ Phòng (Room Service)

- **Tác nhân:** Customer đang lưu trú (`CHECKED_IN`)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                              | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| **BR-BIZ-23** |   🔴    | **CHỐT CHẶN TRUY CẬP:** Chỉ khách có phòng đang ở trạng thái `CHECKED_IN` mới được đặt món Room Service | TC-UC11-01        | ⬜ Chờ test |
| BR-BIZ-24     |   🟡    | Dịch vụ phục vụ ẩm thực tại phòng hoạt động 24/7 theo tiêu chuẩn khách sạn cao cấp TCVN 4391:2015       | TC-UC11-02        | ⬜ Chờ test |
| BR-BIZ-28     |   🟡    | Phiếu đặt món (KOT) bắt buộc phải có ít nhất$\ge$ 1 món ăn hợp lệ, không cho phép gửi order rỗng        | TC-UC11-03        | ⬜ Chờ test |
| BR-BIZ-30     |   🟡    | Món ăn hết nguyên liệu (`SOLD_OUT`) phải tự động ẩn hoặc vô hiệu hóa trên menu điện tử của khách        | TC-UC11-04        | ⬜ Chờ test |
| BR-TECH-04    |   🟠    | Thông báo đơn đặt món mới phải đẩy xuống màn hình Bếp trong thời gian$< 3$ giây qua WebSocket / STOMP   | TC-UC11-05        | ⬜ Chờ test |

---

#### UC12: Đặt Bàn Nhà hàng Trực tuyến

- **Tác nhân:** Customer / Guest (Chính), F&B Staff (Thứ cấp)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                             | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :----------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| **BR-BIZ-26** |   🔴    | **KHÓA ĐỒNG THỜI ĐẶT BÀN:** Ngăn chặn double-booking cùng 1 bàn trong cùng 1 khung giờ bằng DB Locking | TC-UC12-01        | ⬜ Chờ test |
| BR-DATA-05    |   🔴    | Mã định danh đơn đặt bàn (`TableBooking.id`) bắt buộc dùng UUID v4                                     | TC-UC12-02        | ⬜ Chờ test |

---

#### UC13: Quản lý Phiếu Bếp (Kitchen Order Ticket - KOT)

- **Tác nhân:** F&B Staff (Bếp/Nhà hàng - Chính)

| Mã BR      | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                        | Mã Test Case (TC) | Trạng thái  |
| :--------- | :-----: | :-------------------------------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-BIZ-25  |   🟠    | Quy trình KOT một chiều:`RECEIVED` $\to$ `PREPARING` $\to$ `READY` $\to$ `DELIVERED` $\to$ `BILLED`. Không được hoàn tác về trước | TC-UC13-01        | ⬜ Chờ test |
| BR-BIZ-28  |   🟡    | Mỗi KOT phải chứa$\ge$ 1 món ăn, xác thực cả ở Frontend lẫn Backend                                                               | TC-UC13-02        | ⬜ Chờ test |
| BR-BIZ-29  |   🟡    | Ghi nhận chính xác mốc thời gian:`created_at`, `cooking_started_at`, `delivered_at` để giám sát SLA phục vụ                       | TC-UC13-03        | ⬜ Chờ test |
| BR-TECH-04 |   🟠    | Cập nhật realtime trạng thái món ăn giữa Bếp và Phục vụ dưới 3 giây qua WebSocket                                                 | TC-UC13-04        | ⬜ Chờ test |

---

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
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
=======
#### UC14: Tích hợp Ghi nợ vào Hóa đơn Phòng (Charge to Room Folio)
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

- **Tác nhân:** F&B Staff (Chính), Customer (Trigger)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :-------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| **BR-BIZ-27** |   🔴    | **HẠN MỨC TÍN DỤNG PHÒNG:** Chỉ phòng `CHECKED_IN` mới được ghi nợ; hạn mức mặc định tối đa 5,000,000 VNĐ | TC-UC14-01        | ⬜ Chờ test |
| BR-DATA-06    |   🟠    | Mọi dòng chi tiêu Folio bắt buộc phải có`booking_id` hợp lệ liên kết, tuyệt đối cấm orphan record         | TC-UC14-02        | ⬜ Chờ test |
| BR-DATA-02    |   🟠    | Số tiền ghi nợ Folio lưu trữ kiểu DECIMAL(15,2)                                                           | TC-UC14-03        | ⬜ Chờ test |

---

### MODULE 4 — Quản Lý Tour Du Lịch & Đánh Giá

#### UC15: Duyệt Tour & Xem Thời tiết / Bản đồ Số

- **Tác nhân:** Guest (Chính)

| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                           | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :----------------------------------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-LEGAL-16 |   🔴    | Hiển thị đầy đủ 3 thông tin pháp lý bắt buộc: Cảnh báo an toàn sức khỏe + Gói bảo hiểm lữ hành + Chính sách hoàn hủy                 | TC-UC15-01        | ⬜ Chờ test |
| BR-LEGAL-17 |   🟠    | Công khai họ tên và mã số thẻ Hướng dẫn viên du lịch được phân công phụ trách đoàn tour                                              | TC-UC15-02        | ⬜ Chờ test |
| BR-TECH-05  |   🟠    | Cấu hình Timeout kết nối API Thời tiết (3s) và Bản đồ số (5s)                                                                        | TC-UC15-03        | ⬜ Chờ test |
| BR-TECH-06  |   🟠    | Cơ chế chịu lỗi mềm (Graceful Degradation): Trang thông tin tour vẫn hiển thị tốt ngay cả khi dịch vụ thời tiết bên thứ ba gặp sự cố | TC-UC15-04        | ⬜ Chờ test |

---

#### UC16: Đặt Tour Du lịch & Mua Bảo hiểm

- **Tác nhân:** Customer (Chính), Cổng Thanh Toán API, Email/SMS API (Thứ cấp)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                          | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :------------------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| **BR-BIZ-31** |   🔴    | **CHỐNG OVER-BOOKING TOUR:** Concurrency Lock cập nhật số chỗ: `UPDATE Tour SET slots = slots - N WHERE slots >= N` | TC-UC16-01        | ⬜ Chờ test |
| BR-BIZ-32     |   🟠    | Nghiêm cấm đặt tour trong quá khứ hoặc tour có giờ khởi hành trong vòng$< 2$ giờ tới                                | TC-UC16-02        | ⬜ Chờ test |
| BR-BIZ-33     |   🟠    | Tự động sinh vé điện tử có mã QR Code và gửi email xác nhận ngay sau khi thanh toán tour thành công                 | TC-UC16-03        | ⬜ Chờ test |
| BR-LEGAL-18   |   🔴    | Bắt buộc khách phải bấm xác nhận đã đọc điều khoản chính sách hoàn hủy tour song ngữ trước khi thanh toán           | TC-UC16-04        | ⬜ Chờ test |
| BR-LEGAL-19   |   🟠    | Giới hạn sĩ số đoàn tour: không vượt quá sức chứa tối đa quy định (ví dụ: 25 khách/HDV cho tour mạo hiểm)           | TC-UC16-05        | ⬜ Chờ test |
| BR-DATA-02    |   🟠    | Giá vé tour lưu kiểu DECIMAL(15,2)                                                                                  | TC-UC16-06        | ⬜ Chờ test |
| BR-DATA-05    |   🔴    | Mã đặt tour (`TourBooking.id`) bắt buộc dùng UUID v4                                                                | TC-UC16-07        | ⬜ Chờ test |
| BR-TECH-02    |   🔴    | Áp dụng`Idempotency-Key` cho giao dịch thanh toán tour                                                              | TC-UC16-08        | ⬜ Chờ test |

---

#### UC17: Xem Danh sách Đoàn Khách Đi Tour (Passenger Manifest)

- **Tác nhân:** Tour Guide (Chính)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                     | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :------------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| **BR-BIZ-34** |   🔴    | **CÔ LẬP DỮ LIỆU MANIFEST:** Hướng dẫn viên chỉ được xem danh sách hành khách thuộc các tour do mình phụ trách | TC-UC17-01        | ⬜ Chờ test |
| BR-LEGAL-06   |   🔴    | Che mờ dữ liệu nhạy cảm trên manifest hiển thị cho HDV (chỉ hiển thị Tên, Năm sinh, SĐT liên lạc khẩn cấp)     | TC-UC17-02        | ⬜ Chờ test |

---

#### UC18: Gửi Đánh giá & Chấm điểm Trải nghiệm 5 Sao

- **Tác nhân:** Customer (Chính)

| Mã BR     | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                 | Mã Test Case (TC) | Trạng thái  |
| :-------- | :-----: | :--------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-BIZ-35 |   🟠    | Chỉ cho phép đánh giá sau khi đã hoàn tất Check-out phòng HOẶC sau khi tour đã kết thúc (`TOUR_COMPLETED`) | TC-UC18-01        | ⬜ Chờ test |
| BR-BIZ-36 |   🟡    | Quy tắc 1-1: Mỗi mã booking chỉ được gửi tối đa đúng 1 bài đánh giá, chống spam                            | TC-UC18-02        | ⬜ Chờ test |
| BR-BIZ-37 |   🟠    | Trạng thái ban đầu của đánh giá là`PENDING_MODERATION`, chỉ hiển thị công khai khi được Admin duyệt        | TC-UC18-03        | ⬜ Chờ test |
| BR-BIZ-38 |   🟡    | Thời hạn gửi đánh giá tối đa là trong vòng 30 ngày kể từ ngày kết thúc dịch vụ                             | TC-UC18-04        | ⬜ Chờ test |

---

#### UC19: Kiểm duyệt Đánh giá Khách hàng

- **Tác nhân:** Admin (Chính)

| Mã BR     | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                           | Mã Test Case (TC) | Trạng thái  |
| :-------- | :-----: | :--------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-BIZ-37 |   🟠    | Quản trị viên duyệt: Chọn`APPROVE` để hiển thị công khai lên website hoặc `REJECT` kèm lý do vi phạm | TC-UC19-01        | ⬜ Chờ test |

---

### MODULE 5 — Hóa Đơn Tổng Hợp & Báo Cáo Quản Trị

#### UC20: Tạo Hóa đơn Tổng hợp (Master Folio)

- **Tác nhân:** Receptionist (Chính)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                     | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :----------------------------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| **BR-BIZ-39** |   🔴    | **TÍNH TOÀN VẸN HÓA ĐƠN:** Tập hợp 100% các khoản phát sinh trong kỳ lưu trú: Tiền phòng + Nhà hàng + Tour + Dịch vụ khác      | TC-UC20-01        | ⬜ Chờ test |
| BR-BIZ-40     |   🔴    | Áp dụng chính xác thuế GTGT (VAT 8% hoặc 10%) và phí phục vụ 5% theo quy định tài chính hiện hành                              | TC-UC20-02        | ⬜ Chờ test |
| BR-BIZ-41     |   🔴    | Tự động cấn trừ số tiền cọc đã đóng tại UC07 vào hóa đơn tổng:$\text{Số tiền còn lại} = \text{Tổng chi phí} - \text{Tiền cọc}$ | TC-UC20-03        | ⬜ Chờ test |
| BR-DATA-02    |   🟠    | Mọi số liệu tính toán tài chính trên hóa đơn phải dùng DECIMAL(15,2)                                                           | TC-UC20-04        | ⬜ Chờ test |
| BR-DATA-06    |   🟠    | Ràng buộc toàn bộ dòng chi tiêu trong Folio phải có chứng từ gốc và booking hợp lệ                                             | TC-UC20-05        | ⬜ Chờ test |

---

#### UC21: Xử lý Thanh toán Hóa đơn Tổng hợp

- **Tác nhân:** Receptionist (Chính), Cổng Thanh Toán API (Thứ cấp)

| Mã BR         | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                    | Mã Test Case (TC) | Trạng thái  |
| :------------ | :-----: | :---------------------------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| **BR-BIZ-42** |   🔴    | **TÍNH BẤT BIẾN CỦA HÓA ĐƠN (IMMUTABLE):** Hóa đơn khi đã `PAID` cấm sửa/xóa; nếu sai sót bắt buộc lập Credit Note điều chỉnh | TC-UC21-01        | ⬜ Chờ test |
| BR-BIZ-43     |   🟠    | Hỗ trợ đa phương thức thanh toán: Tiền mặt, Thẻ ngân hàng quẹt POS, Chuyển khoản QR tĩnh/động                                 | TC-UC21-02        | ⬜ Chờ test |
| BR-DATA-02    |   🟠    | Số tiền giao dịch lưu DECIMAL(15,2)                                                                                           | TC-UC21-03        | ⬜ Chờ test |
| BR-DATA-03    |   🟠    | Ghi nhận chính xác nhãn thời gian thanh toán`payment_timestamp` phục vụ đối soát ca                                           | TC-UC21-04        | ⬜ Chờ test |
| BR-TECH-02    |   🔴    | Bắt buộc sinh`Idempotency-Key` cho mọi giao dịch thanh toán quầy hoặc trực tuyến                                              | TC-UC21-05        | ⬜ Chờ test |
| BR-TECH-03    |   🔴    | Xác thực chữ ký số HMAC-SHA256 phản hồi từ cổng thanh toán                                                                    | TC-UC21-06        | ⬜ Chờ test |
| BR-TECH-05    |   🟠    | Thời gian chờ kết nối cổng thanh toán tối đa 30 giây                                                                          | TC-UC21-07        | ⬜ Chờ test |

---

#### UC22: Bảng Điều khiển Tỷ lệ Lấp đầy Phòng (Occupancy & RevPAR)

- **Tác nhân:** Admin / Giám đốc Resort (Chính)

| Mã BR     | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                                                              | Mã Test Case (TC) | Trạng thái  |
| :-------- | :-----: | :------------------------------------------------------------------------------------------------------------------------------------------------------ | :---------------- | :---------: |
| BR-BIZ-45 |   🟡    | Công thức tỷ lệ lấp đầy:$\text{Occupancy Rate} = \frac{\text{Số phòng CHECKED\_IN}}{\text{Tổng phòng hoạt động}} \times 100\%$ (loại trừ phòng bảo trì) | TC-UC22-01        | ⬜ Chờ test |
| BR-BIZ-46 |   🟡    | Quy trình Khóa sổ Cuối ngày (Night Audit): Chốt số liệu doanh thu trong ngày, tự động tính tiền phòng đêm vào Folio                                     | TC-UC22-02        | ⬜ Chờ test |

---

#### UC23: Báo cáo Doanh thu theo Nguồn Chuẩn USALI & Night Audit

- **Tác nhân:** Admin / Night Auditor (Chính)

| Mã BR     | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                  | Mã Test Case (TC) | Trạng thái  |
| :-------- | :-----: | :---------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-BIZ-44 |   🟠    | Phân loại doanh thu chuẩn quốc tế USALI: Tách biệt rõ ràng Doanh thu Phòng, Doanh thu F&B và Doanh thu Tour | TC-UC23-01        | ⬜ Chờ test |
| BR-BIZ-46 |   🟡    | Dữ liệu dashboard USALI được chốt và đồng bộ tự động sau mỗi chu kỳ Night Audit hàng đêm                    | TC-UC23-02        | ⬜ Chờ test |

---

#### UC24: Xuất Báo cáo Tài chính & Khai báo Tạm trú (Excel/PDF)

- **Tác nhân:** Admin / Kế toán (Chính)

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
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
=======
| Mã BR       | Ưu tiên | Nội dung Yêu cầu Nghiệp vụ                                                                                     | Mã Test Case (TC) | Trạng thái  |
| :---------- | :-----: | :------------------------------------------------------------------------------------------------------------- | :---------------- | :---------: |
| BR-LEGAL-12 |   🔴    | Trích xuất báo cáo khai báo tạm trú hàng ngày đầy đủ thông tin nhân thân gửi Công an sở tại theo quy định      | TC-UC24-01        | ⬜ Chờ test |
| BR-BIZ-47   |   🟡    | Báo cáo Excel tài chính phải có đầy đủ các Sheet: Tổng quan (Summary), Phòng, F&B, Tour và Danh sách hóa đơn   | TC-UC24-02        | ⬜ Chờ test |
| BR-BIZ-48   |   🟡    | Báo cáo PDF xuất bản phải có biểu trưng logo Resort, họ tên chữ ký điện tử của Giám đốc và timestamp xuất file | TC-UC24-03        | ⬜ Chờ test |
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

---

## PHẦN 4 — TRUY XUẤT NGƯỢC (BACKWARD TRACEABILITY: BR $\longrightarrow$ UC)

### 4.1 Truy xuất Quy tắc Pháp lý (BR-LEGAL $\longrightarrow$ Use Cases)

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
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
=======
| Mã BR       | Tên Quy tắc Pháp lý                                     | Căn cứ Luật pháp           | UC Trực tiếp       | UC Gián tiếp | Mức ưu tiên |
| :---------- | :------------------------------------------------------ | :------------------------- | :----------------- | :----------- | :---------: |
| BR-LEGAL-01 | Mã hóa AES-256-GCM dữ liệu CCCD/Hộ chiếu                | NĐ 356/2025 Điều 4         | UC02               | UC05         |     🔴      |
| BR-LEGAL-02 | Thu thập Đồng ý Tường minh (Explicit Consent)           | NĐ 356/2025 Điều 6         | UC02               | UC05         |     🔴      |
| BR-LEGAL-03 | Xử lý quyền xóa dữ liệu trong vòng 72 giờ               | NĐ 356/2025 Điều 5         | UC05               | —            |     🔴      |
| BR-LEGAL-04 | Ẩn danh hóa (Anonymization) chứng từ tài chính          | NĐ 356/2025 + Luật Kế toán | UC05               | UC20, UC21   |     🔴      |
| BR-LEGAL-05 | Ghi vết Kiểm toán (Audit Log)$\ge$ 5 năm                | NĐ 356/2025 Điều 24        | UC02, UC03, UC05   | UC01         |     🔴      |
| BR-LEGAL-06 | Nguyên tắc Đặc quyền Tối thiểu (Least Privilege)        | NĐ 356/2025                | UC02, UC03         | UC08, UC17   |     🔴      |
| BR-LEGAL-07 | Bắt buộc đường truyền bảo mật HTTPS/TLS 1.3             | NĐ 356/2025                | Toàn bộ UC01–UC24  | —            |     🔴      |
| BR-LEGAL-08 | Thời hạn lưu trữ dữ liệu (5 năm hóa đơn, 2 năm log)     | Luật Kế toán 2015          | UC05               | UC21, UC24   |     🟠      |
| BR-LEGAL-09 | Thông báo sự cố rò rỉ dữ liệu trong 72 giờ              | NĐ 356/2025 Điều 24        | Toàn hệ thống      | —            |     🔴      |
| BR-LEGAL-10 | Lưu trữ dữ liệu công dân trong lãnh thổ Việt Nam        | NĐ 356/2025 Điều 25        | Tầng Hạ tầng Cloud | —            |     🟠      |
| BR-LEGAL-11 | Bắt buộc thu thập đủ 6 trường thông tin tạm trú         | Luật Cư trú 2020 + TT 55   | UC09               | —            |     🔴      |
| BR-LEGAL-12 | Xuất báo cáo khai báo tạm trú hàng ngày trước 23h       | Luật Cư trú 2020           | UC09, UC24         | —            |     🔴      |
| BR-LEGAL-13 | Lưu trữ hồ sơ tạm trú tối thiểu 2 năm                   | Luật Cư trú 2020           | UC09               | —            |     🟠      |
| BR-LEGAL-14 | Phân loại khách trong nước (CCCD) và quốc tế (Passport) | Luật Cư trú 2020           | UC09               | —            |     🟠      |
| BR-LEGAL-15 | Khai báo tạm trú trực tuyến qua cổng CA trong 24h       | TT 55/2021/TT-BCA          | UC09               | —            |     🟡      |
| BR-LEGAL-16 | Cảnh báo an toàn, bảo hiểm và chính sách tour bắt buộc  | Luật Du lịch 2017 Ch.VI    | UC04, UC15         | UC16         |     🔴      |
| BR-LEGAL-17 | Bắt buộc công khai thông tin thẻ Hướng dẫn viên         | Luật Du lịch 2017          | UC15, UC16         | UC17         |     🟠      |
| BR-LEGAL-18 | Chính sách hoàn hủy tour song ngữ minh bạch             | Luật Du lịch 2017          | UC16               | —            |     🔴      |
| BR-LEGAL-19 | Đảm bảo tỷ lệ an toàn khách/HDV theo quy định           | Luật Du lịch 2017          | UC16               | UC04         |     🟠      |
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

---

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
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
=======
### 4.2 Truy xuất Quy tắc Nghiệp vụ Kinh doanh (BR-BIZ $\longrightarrow$ Use Cases)
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

| Mã BR         | Tên Quy tắc Nghiệp vụ                                              | UC Phụ trách Trực tiếp | Mức ưu tiên |
| :------------ | :----------------------------------------------------------------- | :--------------------- | :---------: |
| BR-BIZ-01     | Mật khẩu chuẩn BCrypt cost$\ge$ 12                                 | UC01                   |     🔴      |
| BR-BIZ-02     | Khóa tài khoản sau 5 lần sai pass                                  | UC01                   |     🟠      |
| BR-BIZ-03     | Chu kỳ sống của JWT Token (15m/7d)                                 | UC01                   |     🔴      |
| BR-BIZ-04     | Bắt buộc xác thực email trước khi thanh toán                       | UC01                   |     🟠      |
| BR-BIZ-05     | Mỗi nhân viên chỉ giữ 1 vai trò (Role) tại một thời điểm           | UC03                   |     🟠      |
| BR-BIZ-06     | Cấm Admin tự vô hiệu hóa tài khoản của mình                        | UC03                   |     🟡      |
| BR-BIZ-07     | Đơn giá phải$> 0$, lưu kiểu DECIMAL                                | UC04                   |     🟠      |
| BR-BIZ-08     | Bắt buộc có hình ảnh trước khi publish dịch vụ                     | UC04                   |     🟡      |
| BR-BIZ-09     | Cấm xóa danh mục khi đang có booking hoạt động                     | UC04                   |     🔴      |
| BR-BIZ-10     | Quyền xóa dữ liệu chỉ xử lý sau khi đã checkout                    | UC05                   |     🔴      |
| BR-BIZ-11     | Ngày check-in hợp lệ và thời gian lưu trú 1–30 đêm                 | UC06, UC07             |     🟠      |
| **BR-BIZ-12** | **Strict Concurrency Lock chống Double-Booking phòng**             | **UC07**               |     🔴      |
| BR-BIZ-13     | Tạm khóa giữ phòng 15 phút khi thanh toán                          | UC07                   |     🔴      |
| BR-BIZ-14     | Bắt buộc đặt cọc tối thiểu 50% tổng giá trị                        | UC07                   |     🟠      |
| BR-BIZ-15     | Miễn phí hủy phòng và hoàn 100% cọc trước 48 giờ                   | UC07                   |     🔴      |
| BR-BIZ-16     | Không hoàn tiền cọc nếu hủy phòng trong vòng$\le 48$ giờ           | UC07                   |     🔴      |
| BR-BIZ-17     | Quy định giờ check-in từ 14:00 và phụ thu check-in sớm             | UC09                   |     🟡      |
| BR-BIZ-18     | Quy định giờ check-out trước 12:00 và phụ thu check-out muộn       | UC09                   |     🟡      |
| **BR-BIZ-19** | **Chốt chặn không cho phép check-out khi Folio còn dư nợ**         | **UC09, UC20**         |     🔴      |
| BR-BIZ-20     | Máy trạng thái chu kỳ buồng phòng (Clean/Dirty/Occupied)           | UC10                   |     🟠      |
| BR-BIZ-21     | Phòng bảo trì (Maintenance) không cho phép đặt                     | UC06, UC10             |     🟠      |
| BR-BIZ-22     | Bắt buộc gán số phòng vật lý khi check-in                          | UC09                   |     🔴      |
| **BR-BIZ-23** | **Chỉ phòng trạng thái CHECKED_IN mới được đặt Room Service**      | **UC11**               |     🔴      |
| BR-BIZ-24     | Tiêu chuẩn phục vụ ăn uống tại phòng 24/7                          | UC11                   |     🟡      |
| BR-BIZ-25     | Quy trình trạng thái KOT một chiều, cấm rollback                   | UC13                   |     🟠      |
| **BR-BIZ-26** | **Chống Double-Booking bàn ăn tại nhà hàng**                       | **UC12**               |     🔴      |
| **BR-BIZ-27** | **Hạn mức tín dụng ghi nợ phòng (Credit Limit) tối đa 5 triệu**    | **UC14**               |     🔴      |
| BR-BIZ-28     | Phiếu KOT phải có ít nhất 1 món ăn, cấm order rỗng                 | UC11, UC13             |     🟡      |
| BR-BIZ-29     | Ghi nhận chính xác mốc thời gian xử lý KOT                         | UC13                   |     🟡      |
| BR-BIZ-30     | Tự động ẩn món hết hàng khỏi thực đơn                              | UC11                   |     🟡      |
| **BR-BIZ-31** | **Chống Over-Booking số lượng chỗ (slot) tour du lịch**            | **UC16**               |     🔴      |
| BR-BIZ-32     | Cấm đặt tour trong quá khứ hoặc trước giờ chạy$< 2$ giờ            | UC16                   |     🟠      |
| BR-BIZ-33     | Tự động sinh QR Code vé tour điện tử                               | UC16                   |     🟠      |
| **BR-BIZ-34** | **Hướng dẫn viên chỉ xem manifest tour được phân công**            | **UC17**               |     🔴      |
| BR-BIZ-35     | Chỉ cho phép đánh giá sau khi đã hoàn tất dịch vụ                  | UC18                   |     🟠      |
| BR-BIZ-36     | Mỗi booking chỉ được gửi đúng 1 đánh giá                           | UC18                   |     🟡      |
| BR-BIZ-37     | Đánh giá mới phải qua kiểm duyệt của Admin trước khi công khai     | UC18, UC19             |     🟠      |
| BR-BIZ-38     | Thời hạn gửi đánh giá trong vòng 30 ngày                           | UC18                   |     🟡      |
| **BR-BIZ-39** | **Hóa đơn tổng hợp phải bao gồm 100% khoản phát sinh trong Folio** | **UC20**               |     🔴      |
| BR-BIZ-40     | Cấu hình thuế GTGT (VAT 8% hoặc 10%) và phí dịch vụ 5%             | UC20                   |     🔴      |
| BR-BIZ-41     | Tự động cấn trừ tiền cọc đã trả khi quyết toán hóa đơn             | UC20                   |     🔴      |
| **BR-BIZ-42** | **Hóa đơn đã PAID là bất biến (Immutable), cấm xóa sửa**           | **UC21**               |     🔴      |
| BR-BIZ-43     | Hỗ trợ đa dạng phương thức thanh toán tiền mặt/thẻ/chuyển khoản    | UC21                   |     🟠      |
| BR-BIZ-44     | Bóc tách cơ cấu doanh thu theo chuẩn kế toán khách sạn USALI       | UC23                   |     🟠      |
| BR-BIZ-45     | Công thức tính tỷ lệ lấp đầy phòng (Occupancy Rate %)              | UC22                   |     🟡      |
| BR-BIZ-46     | Quy trình khóa sổ kế toán cuối ngày (Night Audit)                  | UC22, UC23             |     🟡      |
| BR-BIZ-47     | Báo cáo Excel tài chính phải phân tách đầy đủ các Sheet            | UC24                   |     🟡      |
| BR-BIZ-48     | Báo cáo PDF phải có logo, chữ ký Giám đốc và timestamp xuất file   | UC24                   |     🟡      |

---

### 4.3 Truy xuất Ràng buộc Dữ liệu & Kỹ thuật (BR-DATA & BR-TECH $\longrightarrow$ Use Cases)

| Mã BR          | Tên Ràng buộc Kỹ thuật & Dữ liệu                                         | Use Cases Liên quan Trực tiếp        | Mức ưu tiên |
| :------------- | :----------------------------------------------------------------------- | :----------------------------------- | :---------: |
| BR-DATA-01     | Khóa ngoại phải thiết lập`ON DELETE RESTRICT` để chống mồ côi            | UC07, UC14, UC20                     |     🟠      |
| BR-DATA-02     | Định dạng tiền tệ bắt buộc lưu DECIMAL(15,2) trong cơ sở dữ liệu         | UC07, UC14, UC16, UC20, UC21         |     🟠      |
| BR-DATA-03     | Tự động ghi nhận`created_at` và `updated_at` trên mọi bảng               | Toàn bộ Use Cases có thao tác ghi DB |     🟠      |
| BR-DATA-04     | Áp dụng Soft Delete (`deleted_at`) thay cho xóa vật lý dữ liệu           | UC05, UC13                           |     🟠      |
| **BR-DATA-05** | **Khóa chính bắt buộc sử dụng UUID v4**                                  | **UC01, UC07, UC12, UC16**           |     🔴      |
| BR-DATA-06     | Mọi dòng chi tiêu Folio bắt buộc phải có`booking_id` hợp lệ              | UC14, UC20                           |     🟠      |
| BR-DATA-07     | Đánh UNIQUE INDEX trên trường Email tài khoản                            | UC01, UC03                           |     🟠      |
| BR-DATA-08     | Chu kỳ máy trạng thái của Đơn đặt phòng (Booking State Machine)          | UC07, UC09                           |     🟠      |
| BR-TECH-01     | Rate Limiting tối đa 100 request/phút/IP                                 | UC01, UC06                           |     🟠      |
| **BR-TECH-02** | **Bắt buộc Idempotency-Key cho mọi giao dịch thanh toán**                | **UC07, UC16, UC21**                 |     🔴      |
| **BR-TECH-03** | **Xác thực chữ ký số HMAC-SHA256 trên webhook thanh toán**               | **UC07, UC21**                       |     🔴      |
| BR-TECH-04     | Cập nhật realtime KOT dưới 3 giây qua giao thức WebSocket                | UC11, UC13                           |     🟠      |
| BR-TECH-05     | Giới hạn thời gian chờ (Timeout) khi gọi External API (30s)              | UC07, UC15, UC21                     |     🟠      |
| BR-TECH-06     | Cơ chế chịu lỗi mềm (Graceful Degradation) khi API ngoài gặp sự cố       | UC15                                 |     🟠      |
| BR-TECH-07     | Kiểm tra MIME type thực tế và giới hạn kích thước upload$\le 5\text{MB}$ | UC02, UC04                           |     🟠      |
| BR-TECH-08     | Hệ thống ghi log tập trung và giám sát cảnh báo lỗi                      | Áp dụng xuyên suốt toàn hệ thống     |     🟠      |

---

## PHẦN 5 — PHÂN TÍCH ĐỘ BAO PHỦ & BÁO CÁO KHOẢNG TRỐNG (COVERAGE & GAPS)

### 5.1 Tóm tắt Tỷ lệ Bao phủ (Coverage Metrics)

| Chỉ số Đo lường                                               | Giá trị |  Tỷ lệ Đạt được   |         Đánh giá         |
| :------------------------------------------------------------ | :-----: | :---------------: | :----------------------: |
| **Tổng số Use Cases**                                         |   24    |       100%        |    Đạt chuẩn thiết kế    |
| **Use Cases có ít nhất $\ge$ 1 Business Rule gắn kèm**        |   24    |       100%        |    **PASS Tuyệt đối**    |
| **Tổng số Business Rules**                                    |   65    |       100%        |   Đạt chuẩn nghiệp vụ    |
| **Business Rules được truy xuất đến $\ge$ 1 Use Case**        |   65    |       100%        |    **PASS Tuyệt đối**    |
| **Tỷ lệ bao phủ nhóm Pháp lý (BR-LEGAL)**                     | 19 / 19 |       100%        |    **PASS Tuyệt đối**    |
| **Tỷ lệ bao phủ nhóm Nghiệp vụ (BR-BIZ)**                     | 48 / 48 |       100%        |    **PASS Tuyệt đối**    |
| **Tỷ lệ bao phủ nhóm Dữ liệu (BR-DATA)**                      |  8 / 8  |       100%        |    **PASS Tuyệt đối**    |
| **Tỷ lệ bao phủ nhóm Kỹ thuật (BR-TECH)**                     |  8 / 8  |       100%        |    **PASS Tuyệt đối**    |
| **Số quy tắc trọng yếu (Critical BRs) cần pass trước Launch** |   30    | Xem Critical Path |    Bắt buộc 100% PASS    |
| **Tổng số Kịch bản Kiểm thử đã lập kế hoạch (Test Cases)**    |   178   |  100% quy hoạch   | Sẵn sàng cho Sprint 8 QA |

---

### 5.2 Top 10 Use Cases Phức Tạp Nhất (Theo số lượng Business Rules)

| Thứ hạng | Mã UC    | Tên Use Case                      | Số lượng BRs | Mức độ phức tạp triển khai                    |
| :------: | :------- | :-------------------------------- | :----------: | :-------------------------------------------- |
|  **1**   | **UC07** | Đặt Phòng & Thanh Toán Tiền Cọc   |    **13**    | 🔴 Rất cao (Concurrency + Payment + Timeout)  |
|  **2**   | **UC09** | Thủ tục Check-In & Check-Out      |    **10**    | 🔴 Rất cao (Pháp lý cư trú + Billing Gate)    |
|  **3**   | **UC16** | Đặt Tour Du Lịch                  |    **8**     | 🟠 Cao (Slot Lock + Bảo hiểm + QR)            |
|  **4**   | **UC01** | Đăng Ký & Đăng Nhập Bảo Mật       |    **8**     | 🟠 Cao (Bảo mật JWT + BCrypt + Rate Limit)    |
|  **5**   | **UC21** | Xử Lý Thanh Toán Hóa Đơn          |    **7**     | 🔴 Cao (Tài chính + Immutable + Webhook)      |
|  **6**   | **UC02** | Quản Lý Hồ Sơ & CCCD/Hộ Chiếu     |    **6**     | 🔴 Cao (Mã hóa AES-256 + NĐ 356 + Audit)      |
|  **7**   | **UC05** | Quyền Được Xóa Dữ Liệu NĐ 356     |    **6**     | 🔴 Cao (Ẩn danh hóa + 72h SLA + Luật Kế toán) |
|  **8**   | **UC03** | Quản Lý Tài Khoản & Phân Quyền    |    **6**     | 🟠 Trung bình (RBAC + Audit Log)              |
|  **9**   | **UC20** | Tạo Hóa Đơn Tổng Hợp Master Folio |    **5**     | 🔴 Cao (Gom Folio + Cấn trừ cọc + Thuế VAT)   |
|  **10**  | **UC11** | Đặt Món Ăn Room Service           |    **5**     | 🟠 Trung bình (State check + WebSocket KDS)   |

---

### 5.3 Lộ trình Triển khai Cốt lõi (Critical Implementation Path)

```
GIAI ĐOẠN 1 — Nền tảng & Xác thực (Sprint 1–2):
  UC01 ──> UC02 ──> UC03 ──> UC04
  [Xác thực JWT, Mã hóa CCCD/Passport, Quân trị nhân sự, Master Data]
  Ràng buộc pháp lý BR-LEGAL-07 (HTTPS) áp dụng ngay từ bước này.

GIAI ĐOẠN 2 — Nghiệp vụ Khách sạn Cốt lõi (Sprint 3–4):
  UC06 ──> UC07 ──> UC08 ──> UC09 ──> UC10
  [Tìm phòng, Đặt phòng & Cọc, Dashboard đón tiễn, Check-in/out, Trạng thái phòng]
  * TRỌNG YẾU: BR-BIZ-12 (Chống double-booking) BẮT BUỘC hoàn thiện tại đây.
  * TRỌNG YẾU: BR-BIZ-19 (Chốt chặn thanh toán khi checkout) BẮT BUỘC có mặt.

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
PHASE 3 — POS Sprint 5:
  UC11 -> UC12 -> UC25 -> UC13 -> UC14
  [Room Service, Restaurant Reservation, Seating/No-Show, KOT, Charge to Room]
=======
GIAI ĐOẠN 3 — Điểm Bán Hàng & Dịch vụ Ẩm thực (Sprint 5):
  UC11 ──> UC12 ──> UC13 ──> UC14
  [Room Service, Đặt bàn, KOT Bếp realtime, Ghi nợ phòng Folio]
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

GIAI ĐOẠN 4 — Vận hành Tour Du lịch & Phản hồi (Sprint 6):
  UC15 ──> UC16 ──> UC17 ──> UC18 ──> UC19
  [Duyệt tour, Đặt tour & Bảo hiểm, Manifest HDV, Đánh giá 5 sao & Kiểm duyệt]

GIAI ĐOẠN 5 — Tài chính, Hóa đơn & Báo cáo Quản trị (Sprint 7):
  UC20 ──> UC21 ──> UC22 ──> UC23 ──> UC24
  [Hóa đơn Master Folio, Quyết toán thanh toán, Báo cáo USALI & Occupancy]

XUYÊN SUỐT TOÀN BỘ CÁC GIAI ĐOẠN:
  UC05 (Quyền được xóa dữ liệu theo NĐ 356) hoàn thiện sau khi đã có dữ liệu giao dịch thực.
```

---

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
| Gap ID | Mo ta Gap | Loai | Khuyen nghi |
| :--- | :--- | :--- | :--- |
| GAP-01 | BR-LEGAL-09 Data Breach 72h chua co UC implement | System-wide | Them UC26: System Monitoring & Incident Response |
| GAP-02 | BR-LEGAL-10 No data cross-border chua co UC kiem soat | Infrastructure | Can Infrastructure Requirements rieng |
| GAP-03 | BR-BIZ-46 Night Audit chua co UC rieng | Background Task | Xem xet UC26: Night Audit Scheduler |
| GAP-04 | BR-TECH-08 Logging & Monitoring chua co UC implement | Cross-cutting | Can Non-Functional Requirements document |
| GAP-05 | 185 Test Cases planning nhung chua viet | Testing | Can Test Plan document + Sprint 8 QA |
=======
## PHẦN 6 — MA TRẬN ĐỘ BAO PHỦ KIỂM THỬ (TEST COVERAGE MATRIX)

### 6.1 Kế hoạch Phân bổ Test Cases theo Use Case

| Mã UC         | Kiểm thử Đơn vị (Unit) | Kiểm thử Tích hợp (Integration) | Kiểm thử Bảo mật (Security) | Tổng số TC |    Trạng thái     |
| :------------ | :--------------------: | :-----------------------------: | :-------------------------: | :--------: | :---------------: |
| **UC01**      |           8            |                2                |              3              |     13     |    ⬜ Chờ test    |
| **UC02**      |           6            |                1                |              4              |     11     |    ⬜ Chờ test    |
| **UC03**      |           6            |                1                |              2              |     9      |    ⬜ Chờ test    |
| **UC04**      |           5            |                1                |              1              |     7      |    ⬜ Chờ test    |
| **UC05**      |           6            |                2                |              3              |     11     |    ⬜ Chờ test    |
| **UC06**      |           3            |                1                |              0              |     4      |    ⬜ Chờ test    |
| **UC07**      |           11           |                3                |              2              |     16     |    ⬜ Chờ test    |
| **UC08**      |           2            |                1                |              1              |     4      |    ⬜ Chờ test    |
| **UC09**      |           10           |                3                |              2              |     15     |    ⬜ Chờ test    |
| **UC10**      |           2            |                1                |              0              |     3      |    ⬜ Chờ test    |
| **UC11**      |           5            |                2                |              1              |     8      |    ⬜ Chờ test    |
| **UC12**      |           2            |                1                |              0              |     3      |    ⬜ Chờ test    |
| **UC13**      |           4            |                1                |              0              |     5      |    ⬜ Chờ test    |
| **UC14**      |           3            |                2                |              0              |     5      |    ⬜ Chờ test    |
| **UC15**      |           4            |                1                |              0              |     5      |    ⬜ Chờ test    |
| **UC16**      |           8            |                2                |              1              |     11     |    ⬜ Chờ test    |
| **UC17**      |           2            |                1                |              1              |     4      |    ⬜ Chờ test    |
| **UC18**      |           4            |                1                |              0              |     5      |    ⬜ Chờ test    |
| **UC19**      |           1            |                1                |              0              |     2      |    ⬜ Chờ test    |
| **UC20**      |           5            |                2                |              0              |     7      |    ⬜ Chờ test    |
| **UC21**      |           7            |                2                |              1              |     10     |    ⬜ Chờ test    |
| **UC22**      |           2            |                1                |              0              |     3      |    ⬜ Chờ test    |
| **UC23**      |           2            |                1                |              0              |     3      |    ⬜ Chờ test    |
| **UC24**      |           3            |                1                |              0              |     4      |    ⬜ Chờ test    |
| **TỔNG CỘNG** |        **121**         |             **35**              |           **22**            |  **178**   | **0% Hoàn thành** |
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

---

### 6.2 Top 10 Test Cases Trọng Yếu Bắt Buộc Phải PASS Trước Khi Go-Live

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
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
=======
| Mã TC          | UC   | Mã BR       | Tên Kịch bản Kiểm thử                                    | Kết quả Kỳ vọng (Expected Result)                                     | Trạng thái  |
| :------------- | :--- | :---------- | :------------------------------------------------------- | :-------------------------------------------------------------------- | :---------: |
| **TC-UC07-01** | UC07 | BR-BIZ-12   | 2 khách cùng đặt 1 phòng vào cùng 1 miligiây             | 1 giao dịch thành công (200 OK), 1 giao dịch nhận 409 Conflict        | ⬜ Chờ test |
| **TC-UC09-08** | UC09 | BR-BIZ-19   | Cố tình làm thủ tục check-out khi Folio còn dư nợ        | Chặn trả phòng, trả mã HTTP 422 Unprocessable kèm số dư nợ            | ⬜ Chờ test |
| **TC-UC02-01** | UC02 | BR-LEGAL-01 | Kiểm tra dữ liệu CCCD/Hộ chiếu lưu trong DB              | Cột DB chứa chuỗi mã hóa ciphertext AES-256-GCM, không có plaintext   | 🟢 Passed |
| **TC-UC02-02** | UC02 | BR-LEGAL-02 | Khách đăng ký không tích chọn đồng ý Explicit Consent    | Chặn đăng ký, trả mã HTTP 422 Consent required                        | 🟢 Passed |
| **TC-UC05-01** | UC05 | BR-LEGAL-03 | Thực thi quyền xóa dữ liệu sau khi Admin phê duyệt       | Hệ thống cập nhật`deleted_at` và ẩn danh hóa trước mốc $T+72\text{h}$ | 🟢 Passed |
| **TC-UC16-01** | UC16 | BR-BIZ-31   | 2 khách cùng bấm đặt chỗ cuối cùng của tour              | 1 khách thành công, 1 khách nhận lỗi 409 Hết chỗ khả dụng             | ⬜ Chờ test |
| **TC-UC14-01** | UC14 | BR-BIZ-27   | Khách chưa Check-in hoặc vãng lai gọi món ghi nợ phòng   | Trả mã HTTP 403 Forbidden, từ chối ghi nợ                             | ⬜ Chờ test |
| **TC-UC21-05** | UC21 | BR-TECH-02  | Gửi 2 request thanh toán cùng`Idempotency-Key`           | Hệ thống trả về cùng 1 kết quả, tuyệt đối không trừ tiền 2 lần        | ⬜ Chờ test |
| **TC-UC17-01** | UC17 | BR-BIZ-34   | Hướng dẫn viên A cố tình truy cập xem manifest của HDV B | Trả mã HTTP 403 Forbidden do vi phạm phân quyền dữ liệu               | ⬜ Chờ test |
| **TC-UC12-01** | UC12 | BR-BIZ-26   | 2 khách cùng đặt 1 bàn ăn trong cùng một khung giờ       | 1 khách thành công, 1 khách nhận thông báo bàn đã được đặt            | ⬜ Chờ test |
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md

---

## PHỤ LỤC — LỊCH SỬ THAY ĐỔI (CHANGE LOG)

| Phiên bản | Ngày cập nhật | Tác giả                        | Nội dung thay đổi                                                                                                         |
| :-------- | :------------ | :----------------------------- | :------------------------------------------------------------------------------------------------------------------------ |
| **1.0**   | 16/09/2026    | BA Agent + SA Team             | Khởi tạo ma trận RTM tổng thể: 65 Business Rules x 24 Use Cases                                                           |
| **2.0**   | 21/09/2026    | Senior BA & Solution Architect | Chuẩn hóa 100% tiếng Việt có dấu, đồng bộ hóa với 5 Main Business Flows tại thư mục`02_Requirements/Business_Flow/`       |
| **2.1**   | 22/09/2026    | Senior BA & Solution Architect | Đồng bộ hóa toàn diện 6 Human Actors (Customer extends Guest), 3 External Systems, và 6 Main Business Flows (BF01 - BF06) |
| **2.2**   | 01/10/2026    | Nhóm Module 1 (Dev A/B/C, Tester, Reviewer) | Cập nhật trạng thái TC Module 1 (UC01–UC03, UC05) sau đợt sửa bảo mật: 389 test tự động PASS — chi tiết `05_Development/docs/TEST_REPORT_Module1.md`, `MODULE1_FIX_REPORT.md`. UC04 chưa kiểm thử. |

---

<<<<<<< HEAD:02-Requirement/Requirements_Traceability_Matrix.md
RTM la living document. Moi Sprint Planning phai:
1. Cap nhat Test Status TODO -> DONE hoac FAIL
2. Them UC/BR moi phat sinh
3. Dieu chinh Priority neu co thay doi tu PO/Legal

**TONG KET RTM v1.0:**
- 25 Use Cases — 100% traced den Business Rules
- 65 Business Rules + 6 UC25 supplemental rules — 100% traced den Use Cases
- 185 Test Cases — Planned, cho Sprint 8 QA Phase
- 5 Gaps — Can bo sung NFR document va 2 UC moi
=======
> 📌 **NGUYÊN TẮC QUẢN TRỊ RTM TRONG DỰ ÁN:**RTM là tài liệu sống (Living Document). Tại mỗi buổi họp **Sprint Planning & Review**, toàn đội ngũ phải:
>
> 1. Cập nhật trạng thái Test Cases từ `⬜ Chờ test` $\to$ `🟢 Passed` hoặc `🔴 Failed`.
> 2. Đưa mọi Quy tắc Nghiệp vụ phát sinh (CR) vào ma trận trước khi tiến hành code.
> 3. Tuyệt đối không cho phép bất kỳ dòng code hoặc API nào tồn tại mà không truy xuất được ngược về một Use Case và Business Rule cụ thể trong tài liệu này.
>>>>>>> origin/main:02_Requirements/Requirements_Traceability_Matrix.md
