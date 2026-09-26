# HƯỚNG DẪN CẤU HÌNH MÔI TRƯỜNG & TRIỂN KHAI (DEPLOYMENT GUIDE)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

---

## 1. YÊU CẦU TIỀN ĐỀ MÔI TRƯỜNG (PREREQUISITES)

- **Java Development Kit (JDK):** Version 21 LTS (Eclipse Temurin hoặc Oracle JDK).
- **Node.js:** Version 20 LTS trở lên (đi kèm `npm` v10+).
- **Database Engine:** MySQL Server 8.0+ (Port mặc định: `3306`).
- **Build Tool:** Apache Maven 3.9+ (hoặc dùng wrapper `./mvnw` có sẵn trong source).

---

## 2. CẤU HÌNH BIẾN MÔI TRƯỜNG (`.env` / `application.yml`)

### 2.1. Backend (`05_Development/backend/src/main/resources/application.yml`):
```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/hotel_management?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true
    username: root
    password: your_mysql_password
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false

jwt:
  secret: 404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
  expiration-ms: 86400000 # 24 giờ

sepay:
  api-key: your_sepay_api_token
  webhook-token: your_sepay_webhook_secret

openweather:
  api-key: your_openweather_api_key
  city: "Da Nang"
```

### 2.2. Frontend (`05_Development/frontend/.env`):
```env
VITE_API_URL=http://localhost:8080/api
VITE_HOTLINE=1900 8888
VITE_RESORT_NAME="PhucNguyen Resort & Tour Hub"
```

---

## 3. LỆNH CHẠY HỆ THỐNG Ở MÔI TRƯỜNG DEVELOPMENT

### Bước 1: Khởi động Cơ sở dữ liệu
```bash
# Mở MySQL và chạy script DDL
mysql -u root -p < 05_Development/database/hotel_management.sql
```

### Bước 2: Chạy Backend Spring Boot
```bash
cd 05_Development/backend
./mvnw spring-boot:run
# Server lắng nghe tại: http://localhost:8080
# Tài liệu Swagger API: http://localhost:8080/swagger-ui.html
```

### Bước 3: Chạy Frontend React Vite
```bash
cd 05_Development/frontend
npm install
npm run dev
# Giao diện chạy tại: http://localhost:5173
```

---

## 4. ĐÓNG GÓI SẢN PHẨM PRODUCTION

```bash
# Build Backend thành file .jar
cd 05_Development/backend
./mvnw clean package -DskipTests
# File thực thi tạo tại: target/hotel-management-0.0.1-SNAPSHOT.jar

# Build Frontend thành static bundle
cd 05_Development/frontend
npm run build
# Thư mục phân phối tĩnh tạo tại: dist/
```
