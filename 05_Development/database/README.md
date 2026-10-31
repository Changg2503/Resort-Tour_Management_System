# Phúc Nguyên Resort — Database

Thư mục này chỉ có hai file cần thiết:

- `hotel_management.sql`: file chính duy nhất, chứa toàn bộ schema, index, khóa ngoại, view, trigger, stored procedure, dữ liệu nền, Golden Demo Dataset và truy vấn kiểm tra cuối cùng.
- `README.md`: hướng dẫn cài đặt, backup, khởi tạo và kết nối ứng dụng.

## Cảnh báo quan trọng

Ngay đầu `hotel_management.sql` có:

```sql
DROP DATABASE IF EXISTS hotel_management;
CREATE DATABASE hotel_management;
```

Vì vậy, mỗi lần chạy file này, database `hotel_management` hiện tại sẽ bị xóa hoàn toàn rồi tạo lại. Chỉ chạy trên máy local hoặc môi trường development. Nếu database đã có dữ liệu cần giữ, bắt buộc backup trước.

## 1. Yêu cầu môi trường

- MySQL Server từ `8.0.16` trở lên.
- MySQL CLI gồm lệnh `mysql` và `mysqldump` đã được thêm vào `PATH`.
- Tài khoản MySQL có quyền tạo và xóa database, tạo bảng, view, trigger và stored procedure.
- Repository đã được clone về máy.

Kiểm tra MySQL:

```powershell
mysql --version
mysqldump --version
```

Nếu Windows báo không nhận diện được lệnh, thêm thư mục `bin` của MySQL vào biến môi trường `PATH`. Vị trí thường gặp:

```text
C:\Program Files\MySQL\MySQL Server 8.0\bin
```

## 2. Mở terminal đúng thư mục

Từ thư mục gốc của repository:

```powershell
cd 05_Development\database
```

Các lệnh bên dưới giả định terminal đang đứng trong thư mục này.

## 3. Backup database đang có

Nếu đây là lần cài đầu và chưa có database `hotel_management`, có thể bỏ qua bước này.

PowerShell hoặc Command Prompt:

```powershell
New-Item -ItemType Directory -Force backups
mysqldump -u root -p --single-transaction --routines --triggers --events --no-tablespaces --default-character-set=utf8mb4 --result-file="backups/hotel_management-before-reset.sql" hotel_management
```

MySQL sẽ yêu cầu nhập mật khẩu. Chỉ tiếp tục nếu lệnh hoàn thành và file backup có dung lượng lớn hơn `0 byte`.

Trên macOS/Linux:

```bash
mkdir -p backups
mysqldump -u root -p --single-transaction --routines --triggers --events --no-tablespaces --default-character-set=utf8mb4 hotel_management > backups/hotel_management-before-reset.sql
```

Thư mục `backups/` đã được `.gitignore` loại trừ để tránh commit dữ liệu local hoặc thông tin nhạy cảm.

## 4. Tạo mới hoặc reset database

### PowerShell

PowerShell không hỗ trợ toán tử `<` giố	ng Bash. Dùng lệnh `source` của MySQL:

```powershell
mysql -u root -p --default-character-set=utf8mb4 --execute="source hotel_management.sql"
```

### Command Prompt

```bat
mysql -u root -p --default-character-set=utf8mb4 < hotel_management.sql
```

### macOS/Linux

```bash
mysql -u root -p --default-character-set=utf8mb4 < hotel_management.sql
```

Nếu tài khoản hoặc host khác mặc định, bổ sung tham số:

```powershell
mysql --host=localhost --port=3306 --user=<MYSQL_USER> -p --default-character-set=utf8mb4 --execute="source hotel_management.sql"
```

Không ghi trực tiếp mật khẩu vào câu lệnh hoặc commit mật khẩu vào repository. Tham số `-p` sẽ yêu cầu nhập mật khẩu an toàn hơn.

## 5. Đọc kết quả kiểm tra

Cuối quá trình, script tự chạy các truy vấn tổng hợp. Việc khởi tạo hợp lệ khi:

- Có số lượng tài khoản, hạng phòng, phòng, booking, món ăn, bàn và tour.
- Tất cả cột bắt đầu bằng `invalid_` đều bằng `0`.
- Danh sách trạng thái booking có nhiều kịch bản như `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED` và `NO_SHOW`.
- Terminal không xuất hiện dòng `ERROR`.

Có thể kiểm tra nhanh sau đó:

```powershell
mysql -u root -p --database=hotel_management --execute="SHOW TABLES; SELECT COUNT(*) AS users FROM nguoi_dung; SELECT COUNT(*) AS bookings FROM dat_phong;"
```

## 6. Cấu hình backend

Backend đọc kết nối trong `05_Development/backend/src/main/resources/application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/hotel_management
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:123456}
```

Khuyến nghị đặt biến môi trường thay vì sửa và commit mật khẩu.

PowerShell:

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="<MYSQL_PASSWORD>"
cd ..\backend
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
export DB_USERNAME=root
export DB_PASSWORD='<MYSQL_PASSWORD>'
cd ../backend
./mvnw spring-boot:run
```

Backend mặc định chạy tại `http://localhost:8080`. Sau khi backend khởi động thành công, frontend có thể gọi API bằng cấu hình hiện tại.

## 7. Tài khoản demo

Tất cả tài khoản sau dùng mật khẩu `123456`:

| Email                              | Vai trò                 |
| ---------------------------------- | ------------------------ |
| `admin@phucnguyenresort.vn`      | ADMIN                    |
| `manager@phucnguyenresort.vn`    | MANAGER                  |
| `reception@phucnguyenresort.vn`  | RECEPTIONIST             |
| `restaurant@phucnguyenresort.vn` | FNB_STAFF                |
| `tourguide@phucnguyenresort.vn`  | TOUR_GUIDE               |
| `giahan@phucnguyen.vn`           | GUEST                    |
| `david@phucnguyen.vn`            | GUEST                    |
| `operations@phucnguyenresort.vn` | RECEPTIONIST + FNB_STAFF |

Mật khẩu được lưu trong SQL dưới dạng BCrypt, không phải chuỗi thuần.

## 8. Dữ liệu được tạo

Golden Demo Dataset bao gồm:

- Tài khoản đơn role và multi-role.
- 9 hạng phòng có mô tả chi tiết, tiện nghi, ảnh và giá cơ bản.
- Phòng vật lý với nhiều trạng thái vệ sinh, chiếm dụng và kỹ thuật.
- Giá theo ngày cùng tồn kho từ 30 ngày trước đến 90 ngày sau ngày chạy.
- Booking ở nhiều trạng thái, check-in, check-out và khách vãng lai.
- 30 món ăn/đồ uống phân bổ theo nhóm, cùng bàn nhà hàng, đặt bàn, KOT và lịch sử xử lý món.
- Tour, lịch khởi hành, đơn tour và hướng dẫn viên.
- Sổ khách, giao dịch, thanh toán, ngày kinh doanh và nhật ký thông báo.

Các ngày nghiệp vụ dùng `CURDATE()` nên vẫn phù hợp khi một người khác pull repository và chạy vào thời điểm sau.

## 9. Khi thêm dữ liệu trong lúc test

Việc thêm, sửa hoặc xóa dữ liệu qua frontend, API hoặc MySQL chỉ thay đổi database đang chạy trên máy. File `hotel_management.sql` trong repository không tự thay đổi.

Hệ quả cần nhớ:

1. Dữ liệu test nhập thủ công sẽ tồn tại trong DB local cho đến khi bị sửa hoặc xóa.
2. Khi chạy lại `hotel_management.sql`, toàn bộ DB bị xóa và dữ liệu nhập thêm sẽ mất; DB quay về đúng Golden Demo Dataset trong file.
3. Muốn dữ liệu mới xuất hiện trên máy của người khác sau khi pull code, phải thêm câu `INSERT` tương ứng vào `hotel_management.sql` rồi commit thay đổi.
4. Không xuất ngược toàn bộ DB local vào file chính nếu trong đó có dữ liệu cá nhân, token, email thật hoặc dữ liệu thử nghiệm không còn cần thiết.

## 10. Khôi phục backup

Nếu cần quay lại dữ liệu trước reset:

PowerShell:

```powershell
mysql -u root -p --default-character-set=utf8mb4 --execute="source backups/hotel_management-before-reset.sql"
```

Command Prompt hoặc macOS/Linux:

```bash
mysql -u root -p --default-character-set=utf8mb4 < backups/hotel_management-before-reset.sql
```

File dump được tạo với trigger, event và stored procedure, do đó có thể khôi phục đầy đủ cấu trúc và dữ liệu tại thời điểm backup.
