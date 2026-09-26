# KẾ HOẠCH DỰ ÁN & TIẾN ĐỘ THỰC HIỆN (PROJECT PLANNING & MASTER SCHEDULE)

## HỆ THỐNG QUẢN LÝ NGHỈ DƯỠNG & TOUR DU LỊCH SINH THÁI — PHUCNGUYEN RESORT & TOUR HUB

- **Môn học:** ISP392 / IS2005 — Khóa Fall 2026
- **Nhóm thực hiện:** IS2005-EIS_G2
- **Đề tài:** Hệ thống Quản lý Khách sạn, Nghỉ dưỡng & Tour Du lịch Sinh thái tích hợp Master Folio & Tuân thủ Pháp lý (Nghị định 356/2025/NĐ-CP & Luật Cư trú).
- **Trạng thái:** Active Planning & Sprint Tracking

---

## 📌 1. NGUỒN THEO DÕI TIẾN ĐỘ TRỰC TUYẾN (SINGLE SOURCE OF TRUTH)

Toàn bộ tiến độ chi tiết của các Sprint, phân chia Task theo ngày, trạng thái Todo/In-Progress/Done và bảng chấm công thành viên được cập nhật **realtime** tại Google Sheets chính thức của dự án:

👉 **[BẢNG TIẾN ĐỘ MASTER PLAN TRỰC TUYẾN (GOOGLE SHEETS)](https://docs.google.com/spreadsheets/d/1D11YhgXEukmOLWNYjYDYRl1wjcdiLg8uEcN4C5nj13c/edit?usp=sharing)**

> [!NOTE]
> - **Google Sheets:** Là nguồn dữ liệu chuẩn duy nhất (*Single Source of Truth*) dùng để cập nhật công việc hàng ngày trong nhóm.
> - **File Offline:** Nhóm lưu trữ bản snapshot offline định dạng Excel tại file [`ISP392_IS2005-EIS_G2_Master Plan.xlsx`](./ISP392_IS2005-EIS_G2_Master%20Plan.xlsx) phục vụ nộp bài và kiểm tra độc lập.

---

## 🏗️ 2. CẤU TRÚC TÀI LIỆU QUẢN TRỊ TRONG FOLDER `01_Planning`

Folder này lưu trữ toàn bộ các văn bản, kế hoạch, ma trận trách nhiệm và phân tích rủi ro phục vụ giai đoạn khởi tạo và giám sát dự án:

| STT | Tài Liệu | Tên File | Vai Trò & Nội Dung Chính |
| :---: | :--- | :--- | :--- |
| **01** | **Điều lệ dự án** | [`01_Project_Charter.md`](./01_Project_Charter.md) | Mục tiêu OKRs, phạm vi (Scope), đối tượng người dùng, tuyên bố giá trị và các bên liên quan. |
| **02** | **Cấu trúc phân rã công việc** | [`02_Work_Breakdown_Structure_WBS.md`](./02_Work_Breakdown_Structure_WBS.md) | Phân tách dự án từ mục tiêu lớn thành các gói công việc chi tiết (WBS Level 1 $\rightarrow$ Level 3). |
| **03** | **Kế hoạch Sprint & Timeline** | [`03_Sprint_Plan_&_Timeline.md`](./03_Sprint_Plan_&_Timeline.md) | Lịch trình 4 Sprint phát triển, cột mốc Milestones và định nghĩa hoàn thành (Definition of Done). |
| **04** | **Ma trận trách nhiệm nhóm** | [`04_RACI_Team_Matrix.md`](./04_RACI_Team_Matrix.md) | Phân công vai trò RACI (Responsible, Accountable, Consulted, Informed) cho từng phân hệ. |
| **05** | **Kế hoạch quản trị rủi ro** | [`05_Risk_Management_Plan.md`](./05_Risk_Management_Plan.md) | Dự đoán các rủi ro kỹ thuật, tiến độ, tích hợp bên thứ ba và kế hoạch dự phòng (Contingency Plan). |
| **06** | **File Excel Master Plan gốc** | [`ISP392_IS2005-EIS_G2_Master Plan.xlsx`](./ISP392_IS2005-EIS_G2_Master%20Plan.xlsx) | Bảng tính phân rã công việc, biểu đồ tiến độ offline được xuất trực tiếp từ Google Sheets. |

---

## ⏱️ 3. TÓM TẮT LỊCH TRÌNH 4 SPRINT PHÁT TRIỂN

```mermaid
gantt
    title LỊCH TRÌNH PHÁT TRIỂN DỰ ÁN PHUCNGUYEN RESORT (4 SPRINTS)
    dateFormat  YYYY-MM-DD
    section Sprint 1: Nền tảng & Cơ sở
    Thiết kế DB & DDL 33 bảng        :done, s1_1, 2026-09-01, 2026-09-07
    Xác thực JWT & Phân quyền RBAC   :done, s1_2, 2026-09-08, 2026-09-14
    Cổng Khách hàng & Tìm kiếm phòng :done, s1_3, 2026-09-10, 2026-09-16
    section Sprint 2: Nghiệp vụ cốt lõi
    Đặt phòng & Cọc 50% qua SePay   :active, s2_1, 2026-09-17, 2026-09-24
    POS Nhà hàng & Bảng KDS Bếp      :active, s2_2, 2026-09-20, 2026-09-27
    Quản lý Tour & Manifest HDV      :s2_3, 2026-09-22, 2026-09-29
    section Sprint 3: Tích hợp & Master Folio
    Trục kết chuyển Master Folio     :s3_1, 2026-09-30, 2026-10-08
    Thanh toán dứt điểm & Checkout   :s3_2, 2026-10-05, 2026-10-12
    Widget Thời tiết Đà Nẵng Realtime:s3_3, 2026-10-02, 2026-10-09
    section Sprint 4: Kiểm toán & Hoàn thiện
    Báo cáo USALI, ADR, RevPAR, KĐ   :s4_1, 2026-10-13, 2026-10-20
    Thực thi quyền xóa dữ liệu NĐ 356:s4_2, 2026-10-15, 2026-10-22
    Kiểm thử E2E & Nghiệm thu đồ án  :s4_3, 2026-10-20, 2026-10-27
```

---

## 👥 4. QUY TRÌNH PHỐI HỢP & BÁO CÁO TIẾN ĐỘ

1. **Họp Daily Standup (15 phút mỗi ngày):**
   - Đã làm được gì hôm qua?
   - Hôm nay sẽ làm gì?
   - Có gặp blocker/khó khăn gì cần hỗ trợ không?
2. **Cập nhật Task trên Google Sheet:**
   - Khi bắt đầu làm task: Đổi trạng thái sang `In Progress`.
   - Khi hoàn thành code và tạo Pull Request: Đổi sang `Under Review`.
   - Sau khi test OK và merge vào nhánh `main`: Đổi sang `Done`.
3. **Snapshot định kỳ:**
   - Cuối mỗi Sprint (Sprint Review), Leader nhóm sẽ export file `.xlsx` mới nhất từ Google Sheets và ghi đè vào file `ISP392_IS2005-EIS_G2_Master Plan.xlsx` để đồng bộ lịch sử Git.
