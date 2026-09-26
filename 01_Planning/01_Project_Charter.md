# ĐIỀU LỆ DỰ ÁN (PROJECT CHARTER)

## DỰ ÁN: HỆ THỐNG QUẢN LÝ NGHỈ DƯỠNG & TOUR DU LỊCH SINH THÁI — PHUCNGUYEN RESORT & TOUR HUB

- **Mã dự án:** SWP391-HOS-02 / ISP392
- **Nhóm thực hiện:** IS2005-EIS_G2
- **Học kỳ:** Fall 2026

---

## 1. MỤC TIÊU DỰ ÁN (PROJECT OBJECTIVES & OKRs)

1. **Số hóa toàn diện nghiệp vụ lưu trú 5 sao (PMS):**
   - Rút ngắn thời gian tiếp nhận Check-in của lễ tân xuống dưới 2 phút/khách nhờ tính năng tự động gán phòng sạch và hỗ trợ xuất file khai báo tạm trú chuẩn Công an (BCA).
   - Tối ưu hóa công suất phòng (`Occupancy Rate %`), tự động hóa tính toán chỉ số khách sạn chuẩn quốc tế: ADR (Average Daily Rate) và RevPAR (Revenue Per Available Room).
2. **Hợp nhất trải nghiệm F&B và Tour biển đảo vào Sổ phòng (Master Folio):**
   - Xóa bỏ việc thanh toán rời rạc giữa các phân hệ: Khách đang lưu trú chỉ cần gọi món tại nhà hàng hoặc đặt tour biển đảo, toàn bộ chi phí được tự động ghi nợ vào phòng (`Charge to Room`) thông qua trục Master Folio.
   - Tại quầy lễ tân lúc Checkout, chỉ cần một thao tác xuất Hóa đơn tổng hợp (Consolidated Invoice) minh bạch số dư dứt điểm (`Folio Balance = 0`).
3. **Tiên phong tuân thủ pháp lý công nghệ tại Việt Nam:**
   - **Nghị định 356/2025/NĐ-CP & Luật Căn cước:** Mã hóa số CCCD/Hộ chiếu bằng thuật toán đối xứng AES-256 trước khi lưu database; cung cấp màn hình tiếp nhận và thực thi quyền yêu cầu xóa dữ liệu cá nhân trong vòng 72 giờ.
   - **Luật Du lịch 2017:** Tích hợp cảnh báo an toàn biển đảo bắt buộc, lập danh sách đoàn khách (Tour Manifest) và điểm danh theo mã QR điện tử.

---

## 2. PHẠM VI DỰ ÁN (PROJECT SCOPE)

### 2.1. Phân hệ trong phạm vi (In-Scope):
- **Cổng Khách Hàng (Customer Portal):** Tìm kiếm phòng theo bộ lọc, xem chi tiết, đặt phòng trực tuyến, thanh toán cọc 50% qua cổng VietQR SePay, tra cứu thực đơn và đặt bàn ăn, đặt tour du lịch biển đảo, widget dự báo thời tiết Đà Nẵng theo cơ chế Adaptive Cache, xem lịch sử đặt và vé tour điện tử QR.
- **Cổng Quản Trị & Vận Hành (Staff & Manager Portal):**
  - **Lễ tân (Front Desk):** Quản lý đặt phòng, tiếp nhận Check-in, đổi phòng, mở và theo dõi Master Folio, quyết toán Checkout.
  - **Nhà hàng & Bếp (F&B POS & KDS):** Bảng hiển thị đơn bếp KDS theo thời gian thực, quản lý sơ đồ bàn, tiếp nhận đơn Room Service.
  - **Hướng dẫn viên (Tour Guide):** Xem lịch trình tour trong ngày, xuất danh sách hành khách (Manifest), quét mã QR vé tour điểm danh.
  - **Ban Quản Lý & Admin (Management):** Dashboard báo cáo doanh thu theo chuẩn USALI, kiểm toán đêm (Night Audit), quản lý tài khoản & phân quyền RBAC, xét duyệt yêu cầu xóa dữ liệu NĐ 356.

### 2.2. Phân hệ ngoài phạm vi (Out-of-Scope):
- Hệ thống thanh toán quốc tế trực tiếp thẻ tín dụng qua máy POS quẹt thẻ vật lý (sử dụng chuyển khoản VietQR tự động qua SePay).
- Quản lý kho hàng nguyên liệu F&B nâng cao (Supply Chain / Warehouse FIFO) — chỉ quản lý trạng thái còn/hết món trên menu.

---

## 3. CÁC BÊN LIÊN QUAN (STAKEHOLDERS)

| Bên Liên Quan | Vai Trò | Mối Quan Tâm Hàng Đầu |
| :--- | :--- | :--- |
| **Giảng Viên Hướng Dẫn / Hội Đồng** | Người đánh giá & Nghiệm thu | Đúng tiến độ, kiến trúc phần mềm sạch (Clean Architecture), mô hình dữ liệu chuẩn, tính hoàn thiện nghiệp vụ. |
| **Ban Giám Đốc Resort** | Khách hàng doanh nghiệp mục tiêu | Doanh thu, tỷ lệ lấp đầy phòng, báo cáo USALI chuẩn xác, không thất thoát hóa đơn. |
| **Bộ Phận Lễ Tân & Bếp & HDV** | Người dùng nội bộ trực tiếp | Thao tác nhanh, giao diện tiếng Việt dễ dùng, không giật lag, kết chuyển đơn tự động. |
| **Du Khách Nghỉ Dưỡng** | Khách hàng cuối | Trải nghiệm đặt dịch vụ mượt mà, giao diện sang trọng 5 sao, bảo mật thông tin CCCD. |
