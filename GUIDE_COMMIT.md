# 📖 HƯỚNG DẪN CHI TIẾT CÁCH COMMIT VÀ PUSH CODE (DÀNH CHO THÀNH VIÊN DỰ ÁN)

> **Lưu ý quan trọng**: Bạn chỉ làm việc trên nhánh cá nhân (ví dụ: `feature/nguyenhuyisp`). Việc gộp code vào nhánh `main` sẽ do Trưởng nhóm / Người phụ trách thực hiện qua Pull Request (PR).

---

## 📌 QUY TRÌNH 3 BƯỚC ĐƠN GIẢN NẾU DÙNG TERMINAL (DÒNG LỆNH)

### 🔹 Bước 1: Kiểm tra các file đã thay đổi
Mở Terminal / PowerShell tại thư mục gốc dự án và chạy:
```bash
git status
```
*Màn hình sẽ liệt kê các file bạn vừa chỉnh sửa (màu đỏ).*

---

### 🔹 Bước 2: Thêm các file cần lưu vào vùng chờ (Stage)
Để thêm **tất cả** các file đã sửa và tạo mới:
```bash
git add .
```
*(Nếu chỉ muốn add riêng 1 file cụ thể: `git add 05_Development/frontend/src/page/admin/DatPhongTaiQuayPage.tsx`)*

Kiểm tra lại bằng `git status`, các file sẽ chuyển sang **màu xanh** (đã sẵn sàng commit).

---

### 🔹 Bước 3: Tạo Commit (Lưu bản đóng gói code)
Chạy lệnh commit kèm nội dung mô tả công việc vừa làm:
```bash
git commit -m "feat: cap nhat giao dien split view doi phong va tinh nang folio"
```
> 💡 **Mẹo đặt tên commit chuẩn đẹp**:
> - `feat: ...` : Thêm tính năng mới (ví dụ: `feat: them trang quan ly folio`)
> - `fix: ...` : Sửa lỗi (ví dụ: `fix: sua loi trang man hinh khi xoa phong cu`)
> - `style: ...` : Chỉnh sửa giao diện UI/CSS

---

### 🔹 Bước 4: Đẩy (Push) code lên nhánh cá nhân trên GitHub
Đẩy code từ máy bạn lên nhánh `feature/nguyenhuyisp`:
```bash
git push origin feature/nguyenhuyisp
```
*(Nếu là lần đầu push nhánh này, có thể dùng: `git push -u origin feature/nguyenhuyisp`)*

---

## 🖥️ HƯỚNG DẪN THAO TÁC TRÊN GIAO DIỆN VS CODE (KHÔNG CẦN GÕ LỆNH)

1. Nhìn sang **thanh công cụ bên trái VS Code**, chọn biểu tượng **Source Control** (phím tắt `Ctrl + Shift + G`).
2. Tại mục **Changes**, rể chuột vào chữ **Changes** hoặc từng file rồi nhấn dấu **`+`** (**Stage All Changes**).
3. Nhập nội dung mô tả công việc vào ô **Message** ở phía trên.
4. Nhấn nút **Commit** (hoặc tổ hợp `Ctrl + Enter`).
5. Nhấn nút **Publish Branch** hoặc **Sync Changes** (mũi tên lên) để đẩy code lên GitHub.

---

## ⚠️ NHỮNG LƯU Ý BẮT BUỘC ĐỂ KHÔNG BỊ NẰM ĐÈ CODE LÊN MAIN

1. **KHÔNG BAO GIỜ** chạy lệnh `git checkout main` rồi commit trực tiếp trên `main`.
2. **LUÔN LUÔN** kiểm tra xem mình đang ở nhánh nào trước khi commit bằng lệnh `git branch`. (Tên nhánh hiện tại phải là `feature/nguyenhuyisp`).
3. Sau khi `git push` xong, bạn gửi link nhánh hoặc báo Trưởng nhóm mở Pull Request gộp code vào `main` là hoàn tất!
