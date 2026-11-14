# M3 Change Tracking

## A. Thông tin bước triển khai

- Mã bước: M3-01
- Mục tiêu: Đồng bộ backend đặt bàn với schema `dat_ban` mới, hỗ trợ đọc reservation `PENDING` chưa gán bàn và `preferred_zone`.
- Trạng thái thực hiện: Hoàn tất phần nền tảng; chưa triển khai quy trình khách tạo PENDING hoặc nhân viên xác nhận PENDING.

## B. File tạo mới

- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`
- `01_Planning/M3_Change_Tracking.md`

## C. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/constant/enums/TableReservationStatus.java`
- `05_Development/backend/src/main/java/com/dev/backend/entity/DatBan.java`
- `05_Development/backend/src/main/java/com/dev/backend/dto/request/DatBanRequest.java`
- `05_Development/backend/src/main/java/com/dev/backend/dto/response/DatBanResponse.java`
- `05_Development/backend/src/main/java/com/dev/backend/repository/DatBanRepository.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`

## D. File có conflict hoặc nguy cơ conflict

- `05_Development/database/hotel_management.sql` và database runtime: schema đã có `PENDING`, `ban_an_id NULL` và `preferred_zone`, nhưng không sửa trong bước này. Cần giữ đồng bộ schema runtime với source SQL khi triển khai các bước sau.
- `05_Development/frontend/src/types/restaurant.interface.ts`: response backend có thêm `preferredZone`; frontend chưa sửa theo giới hạn bước này. Field mới là tùy chọn nên không phá response cũ.
- Quy trình trạng thái PENDING: enum đã đọc được PENDING, nhưng transition/service xác nhận chưa triển khai theo phạm vi bước này.

## E. Database

- Không sửa database.
- Không sửa SQL.
- Không tạo migration.
- Đối chiếu source SQL: `dat_ban.status` có `PENDING`; `ban_an_id` nullable; có `preferred_zone`.
- Không xác minh được database runtime bằng MySQL CLI vì máy hiện không có lệnh `mysql` trong PATH.

## F. Kiểm thử

- `.\mvnw.cmd test`: PASS — 2 test, 0 failure, 0 error.
- Backend compile: PASS — Maven compile và testCompile hoàn tất.
- `git diff --check`: PASS — chỉ có cảnh báo LF/CRLF của Git, không có whitespace error.
- Smoke API runtime: N/A — backend không chạy sẵn và không khởi động backend mới.

Test bổ sung:

- `getStaffReservations_mapsPendingReservationWithoutTable`: PASS.
- `createReservation_keepsConfirmedFlowAndPreferredZone`: PASS.

## M3-02 — Hoàn thiện đặt bàn phía khách

### A. Thông tin bước triển khai

- Mã bước: M3-02
- Mục tiêu: Cho phép khách gửi yêu cầu đặt bàn theo khu vực với trạng thái PENDING, không tự chọn bàn; tự động kiểm tra khả dụng và giữ nguyên luồng staff CONFIRMED.
- Trạng thái thực hiện: Hoàn tất phần code trong phạm vi bước; smoke API/UI runtime chưa thực hiện vì không có backend/frontend đang chạy.

### B. File tạo mới

- Không có file mới.

### C. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/controller/BanAnController.java`
- `05_Development/backend/src/main/java/com/dev/backend/controller/DatBanController.java`
- `05_Development/backend/src/main/java/com/dev/backend/dto/request/BanAnAvailabilityRequest.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/DatBanService.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/BanAnServiceImpl.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`
- `05_Development/frontend/src/components/restaurant/TableReservationPanel.tsx`
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`
- `05_Development/frontend/src/services/restaurantService.ts`
- `05_Development/frontend/src/types/restaurant.interface.ts`

### D. File có conflict hoặc nguy cơ conflict

- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`: cần bổ sung trạng thái PENDING và xử lý `banAnId` nullable để tương thích response reservation chưa gán bàn; không thay đổi luồng staff chọn bàn.
- `05_Development/frontend/src/types/restaurant.interface.ts`: `DatBanResponse` phản ánh đúng bàn nullable của PENDING; các caller cũ cần dùng giá trị nullable an toàn.
- `05_Development/backend/src/main/java/com/dev/backend/controller/DatBanController.java`: phân biệt guest/staff bằng authority hiện có; không sửa SecurityConfig, vì vậy khách chưa đăng nhập vẫn có thể bị global authentication chặn.

### E. Database

- Không sửa database, SQL hoặc migration.
- Không thêm bảng, cột hoặc khóa ngoại.
- Sử dụng `ban_an.zone` thực tế để tạo danh sách khu vực; PENDING không gán `ban_an` và không chiếm bàn trong availability.

### F. Kiểm thử

- `.\mvnw.cmd test`: PASS — 3 test, 0 failure, 0 error.
- `npx eslint src/components/restaurant/TableReservationPanel.tsx src/services/restaurantService.ts src/types/restaurant.interface.ts src/page/admin/ReservationBoard.tsx`: PASS.
- `npx tsc -b`: FAIL — chỉ còn lỗi có sẵn ngoài phạm vi M3 tại `components/admin/accommodation-booking/CheckInDrawer.tsx` và các file `WalkIn*` (thiếu `Dialog`/`DialogContent`, import `React` không dùng); không còn lỗi từ các file M3 đã chỉnh.
- `git diff --check`: PASS — chỉ có cảnh báo chuyển đổi LF/CRLF của Git, không có whitespace error.
- Smoke API/UI runtime: N/A — không có backend/frontend instance đang chạy và không khởi động instance mới.

## M3-03 — Hoàn thiện quản lý đặt bàn phía nhân viên

### A. Thông tin bước triển khai

- Mã bước: M3-03
- Mục tiêu: Nhân viên xác nhận PENDING bằng cách chọn bàn khả dụng, duy trì các luồng trạng thái hiện có và áp dụng giới hạn thời gian nhận khách.
- Trạng thái thực hiện: Hoàn tất phần code và kiểm thử tĩnh/unit; smoke runtime chưa thực hiện vì không có backend/frontend instance đang chạy.

### B. File tạo mới

- Không có file mới.

### C. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/controller/DatBanController.java`
- `05_Development/backend/src/main/java/com/dev/backend/repository/BanAnRepository.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/DatBanService.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`
- `05_Development/frontend/src/services/restaurantService.ts`

### D. File có conflict hoặc nguy cơ conflict

- `DatBanServiceImpl.java`: xác nhận PENDING phải giữ cùng transaction; đã khóa pessimistic trên bàn được chọn trước khi kiểm tra availability và lưu trạng thái.
- `ReservationBoard.tsx`: trạng thái PENDING không có bàn nên không được render UUID/null như tên bàn; thao tác xác nhận mở popup chọn bàn và cho phép đổi khu vực khi nhân viên chủ động chọn.
- `SecurityConfig`: không sửa; endpoint xác nhận vẫn giới hạn FNB/MANAGER/ADMIN theo convention hiện có.

### E. Database

- Không sửa database, SQL, migration hoặc schema.
- Sử dụng khóa pessimistic trên entity `BanAn` hiện có để giảm rủi ro hai nhân viên xác nhận cùng một bàn đồng thời.

### F. Kiểm thử

- `.\mvnw.cmd test`: PASS — 6 test, 0 failure, 0 error.
- `npx eslint src/page/admin/ReservationBoard.tsx src/services/restaurantService.ts`: PASS.
- `npx tsc -b`: FAIL — lỗi có sẵn ngoài Module 3 tại `components/admin/accommodation-booking/CheckInDrawer.tsx` và các file `WalkIn*`; không ghi nhận lỗi M3 mới.
- `git diff --check`: PASS — chỉ có cảnh báo LF/CRLF của Git, không có whitespace error.
- Smoke API/UI runtime: N/A — không có backend/frontend instance đang chạy.

## M3-04 — Sửa lỗi đặt món tại bàn

### A. Thông tin bước triển khai

- Mã bước: M3-04
- Mục tiêu: Giữ popup đặt món tại bàn mở sau khi tạo KOT thành công để nhân viên nhìn thấy thông báo và tiếp tục đặt món nhiều lần cho reservation SEATED.
- Trạng thái thực hiện: Hoàn tất phần sửa lỗi trực tiếp; smoke runtime chưa thực hiện vì không có backend/frontend instance đang chạy.

### B. File tạo mới

- Không có file mới.

### C. File đã sửa

- `05_Development/frontend/src/components/restaurant/MenuOrderPanel.tsx`
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`

### D. File có conflict hoặc nguy cơ conflict

- `MenuOrderPanel.tsx`: trước đây gọi callback `onSuccess` ngay sau khi API thành công; `ReservationBoard` dùng callback này để đóng popup, làm thông báo thành công bị che/mất. Đã bỏ callback đóng popup; vẫn xóa giỏ hàng sau thành công, giữ thông báo trong popup và chặn gửi lặp khi đang loading.
- `DonMonServiceImpl.java`: đã rà soát, validation DINE_IN hiện có kiểm tra bàn active, reservation SEATED, món đang bán, số lượng và tính tổng theo giá hiện tại; không phát hiện lỗi backend trực tiếp nên không sửa.

### E. Database

- Không sửa database, SQL, migration hoặc quan hệ `DonMon` — `DatBan`.

### F. Kiểm thử

- `.\mvnw.cmd test`: PASS — 6 test, 0 failure, 0 error.
- `npx eslint src/components/restaurant/MenuOrderPanel.tsx src/page/admin/ReservationBoard.tsx src/services/restaurantService.ts`: PASS.
- `npx tsc -b`: FAIL — lỗi có sẵn ngoài Module 3 tại `components/admin/accommodation-booking/CheckInDrawer.tsx` và các file `WalkIn*`; không ghi nhận lỗi mới ở M3.
- `git diff --check`: PASS — chỉ có cảnh báo LF/CRLF của Git, không có whitespace error.
- Smoke API/UI/Kitchen SSE: N/A — không có backend/frontend instance đang chạy.

## M3-04.1 — Quản lý yêu cầu đặt bàn chờ xác nhận

### A. Thông tin bước triển khai

- Mã bước: M3-04.1
- Mục tiêu: Bổ sung danh sách PENDING toàn ngày, badge tổng số yêu cầu và polling tự động cho ReservationBoard.
- Trạng thái thực hiện: Hoàn tất phần code và kiểm thử tĩnh/unit; smoke runtime chưa thực hiện vì không có backend/frontend instance đang chạy.

### B. File tạo mới

- Không có file mới.

### C. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/controller/DatBanController.java`
- `05_Development/backend/src/main/java/com/dev/backend/repository/DatBanRepository.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/DatBanService.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`
- `05_Development/frontend/src/services/restaurantService.ts`

### D. File có conflict hoặc nguy cơ conflict

- `DatBanRepository.java`: API staff hiện tại lọc theo ngày; đã bổ sung query riêng cho PENDING toàn ngày, phân trang và sort `createdAt ASC, id ASC`, không thay query quản lý cũ.
- `DatBanServiceImpl.java`: cho phép chuyển PENDING sang CANCELLED qua API trạng thái để thao tác Hủy trong tab chờ xác nhận hoạt động; vẫn không cho chuyển trực tiếp PENDING sang SEATED/COMPLETED.
- `ReservationBoard.tsx`: giữ state/filter/page của bảng quản lý riêng với state/page PENDING; polling dùng request guard để tránh chồng request và không reset popup đang mở.
- `SecurityConfig`: không sửa; endpoint mới dùng `@PreAuthorize` với FNB/MANAGER/ADMIN theo convention hiện có.

### E. Database

- Không sửa database, SQL, migration hoặc seed.

### F. Kiểm thử

- `.\mvnw.cmd test`: PASS — 6 test, 0 failure, 0 error.
- `npx eslint src/page/admin/ReservationBoard.tsx src/services/restaurantService.ts`: PASS.
- `npx tsc -b`: FAIL — lỗi có sẵn ngoài Module 3 tại `components/admin/accommodation-booking/CheckInDrawer.tsx` và các file `WalkIn*`; không ghi nhận lỗi mới ở M3.
- `git diff --check`: PASS — chỉ có cảnh báo LF/CRLF của Git, không có whitespace error.
- Smoke API/UI: N/A — không có backend/frontend instance đang chạy.

## M3-05C.2 — Chỉnh giao diện thanh toán F&B và hiển thị hóa đơn đã hoàn tất

### A. Nội dung thay đổi

- Khôi phục bảng danh sách phiên bàn, hiển thị phiên `SEATED` và `COMPLETED`.
- Bổ sung lọc phiên đang phục vụ/đã hoàn tất, popup chi tiết KOT, món, số lượng, giá snapshot và tổng tiền.
- Giữ `datBanId` khi tải hóa đơn; không cộng tổng trên frontend và không thay đổi API thanh toán.
- Nút Thanh toán được hiển thị để truy cập chi tiết; không giả lập thanh toán vì backend hiện chưa có API thanh toán hóa đơn tổng hợp.

### B. File đã sửa

- `05_Development/frontend/src/page/admin/RestaurantBillingPage.tsx`

### C. File có conflict hoặc nguy cơ conflict

- `RestaurantBillingPage.tsx`: thay panel chọn phiên bằng bảng phiên bàn, đồng thời giữ nguyên bảng đơn Room Service/KOT, bộ lọc và phân trang hiện có.
- Không sửa backend, database, SecurityConfig, Room Service, Folio hoặc ReservationBoard.

### D. Kiểm thử

- `npx eslint src/page/admin/RestaurantBillingPage.tsx`: PASS.
- `npx tsc -b`: FAIL — lỗi có sẵn ngoài Module 3 tại `CheckInDrawer.tsx` và các file `WalkIn*`; không ghi nhận lỗi mới ở màn F&B.
- `git diff --check`: PASS — chỉ có cảnh báo chuyển đổi LF/CRLF của Git.
- Smoke API/UI: N/A — không khởi động instance mới trong bước này.

## M3-05C.3 — Gộp hai bảng thanh toán F&B thành một

### A. Nội dung thay đổi

- Gộp hóa đơn phiên bàn và các đơn `ROOM_SERVICE` vào một bảng dữ liệu chính.
- Mỗi phiên `DatBan` chỉ có một dòng; KOT DINE_IN chỉ xuất hiện trong popup chi tiết.
- Giữ tổng phiên từ API invoice theo `datBanId`, giữ nguyên popup/ghi nợ Room Service và polling/SSE hiện có.

### B. File đã sửa

- `05_Development/frontend/src/page/admin/RestaurantBillingPage.tsx`

### C. File có conflict hoặc nguy cơ conflict

- `RestaurantBillingPage.tsx`: thay hai khu vực bảng/panel bằng một bảng hợp nhất; không thay đổi backend, database, API thanh toán, Folio, Room Service backend hoặc ReservationBoard.
- Nút Thanh toán phiên bàn chỉ mở chi tiết, không giả lập giao dịch vì backend chưa có API thanh toán hóa đơn tổng hợp.

### D. Kiểm thử

- `npx eslint src/page/admin/RestaurantBillingPage.tsx`: PASS.
- `npx tsc -b`: FAIL — lỗi có sẵn ngoài Module 3 tại `CheckInDrawer.tsx` và các file `WalkIn*`; không còn lỗi TypeScript tại màn F&B.
- `git diff --check`: PASS — chỉ có cảnh báo chuyển đổi LF/CRLF của Git.
- Maven: N/A — không sửa backend.

## M3-05C.1 — Loại bỏ phụ thuộc bảng hóa đơn và dọn dẹp Module 3

### A. Thông tin bước triển khai

- Mục tiêu: tổng hợp hóa đơn trực tiếp từ KOT DINE_IN và chi tiết món theo `datBanId`, không phụ thuộc bảng `hoa_don_phien_ban`.
- Trạng thái thực hiện: Hoàn tất phần code và kiểm thử tĩnh/unit; chưa thay đổi database runtime.

### B. File tạo mới

- `05_Development/backend/src/test/java/com/dev/backend/service/impl/HoaDonPhienBanServiceImplTest.java`

### C. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/repository/DonMonRepository.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/HoaDonPhienBanServiceImpl.java`

### D. File có conflict hoặc nguy cơ conflict

- Bốn file `HoaDonPhienBanKotResponse.java`, `HoaDonPhienBanResponse.java`, `HoaDonPhienBanService.java`, `HoaDonPhienBanServiceImpl.java`: giữ nguyên API DTO/service; implementation được đổi sang JPA aggregation để tránh phụ thuộc bảng hóa đơn phiên.
- Không phát hiện file Module 3 không còn tham chiếu cần xóa; không xóa hàng loạt.

### E. Database

- Không sửa database/schema/migration/seed. Không có cập nhật database runtime trong bước này.
- Không còn truy vấn phụ thuộc `hoa_don_phien_ban` trong luồng API hóa đơn phiên.

### F. Kiểm thử

- `.\mvnw.cmd test`: PASS — 17 test, 0 failure, 0 error.
- `npx tsc -b`: FAIL — lỗi có sẵn ngoài Module 3 tại `CheckInDrawer.tsx` và các file `WalkIn*`; không ghi nhận lỗi mới ở phần F&B.
- `npx eslint src/page/admin/RestaurantBillingPage.tsx src/services/restaurantService.ts src/types/restaurant.interface.ts`: PASS.
- `git diff --check`: PASS — chỉ có cảnh báo chuyển đổi LF/CRLF của Git.

## M3-05C — Tổng hợp KOT và hiển thị hóa đơn tại màn hình thanh toán F&B

### A. Nội dung thay đổi

- Tận dụng API `GET /api/dat-ban/{datBanId}/invoice`; không tạo bảng, migration, entity hoặc repository hóa đơn mới.
- Aggregate được đọc theo `DatBan.id`; chỉ lấy KOT DINE_IN đúng `dat_ban_id`, loại KOT CANCELLED, Room Service và KOT cũ thiếu liên kết.
- Cập nhật tổng từ dữ liệu KOT và snapshot `ChiTietDonMon`, không cộng tiền thủ công trên frontend.
- Bổ sung chọn phiên DINE_IN, hiển thị KOT/món/tổng tiền trên `RestaurantBillingPage`.
- SSE KOT và polling 20 giây tự tải lại hóa đơn phiên đang xem; giữ nguyên luồng thanh toán/ghi nợ Room Service.

### B. File tạo mới

- `05_Development/backend/src/main/java/com/dev/backend/dto/response/HoaDonPhienBanKotResponse.java`
- `05_Development/backend/src/main/java/com/dev/backend/dto/response/HoaDonPhienBanResponse.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/HoaDonPhienBanService.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/HoaDonPhienBanServiceImpl.java`

### C. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/controller/DatBanController.java`
- `05_Development/frontend/src/types/restaurant.interface.ts`
- `05_Development/frontend/src/services/restaurantService.ts`
- `05_Development/frontend/src/page/admin/RestaurantBillingPage.tsx`

### D. Database và conflict

- Không sửa database/schema/migration.
- Không sửa `HoaDon`, `ChiTietHoaDon`, `ThanhToan`, Folio, Kitchen hoặc SecurityConfig.
- `HoaDonPhienBanServiceImpl` dùng `JdbcTemplate` đọc bảng `hoa_don_phien_ban` runtime đã được người dùng xác nhận, tránh tạo entity/repository mới.

### E. Kiểm thử

- `..\mvnw.cmd test`: PASS - 14 test, 0 failure, 0 error.
- ESLint các file frontend sửa: PASS.
- `npx tsc -b`: FAIL do lỗi có sẵn ngoài Module 3 tại `CheckInDrawer.tsx` và các file `WalkIn*`; không có lỗi mới ở file thanh toán F&B.
- `git diff --check`: PASS; chỉ có cảnh báo LF/CRLF của Git.

## M3-05B — Liên kết KOT với phiên đặt bàn

### A. Thông tin bước triển khai

- Mã bước: M3-05B.
- Mục tiêu: Liên kết KOT DINE_IN với đúng phiên DatBan đang SEATED, giữ tương thích KOT cũ và không thay đổi ROOM_SERVICE.
- Trạng thái thực hiện: Hoàn tất phần code và kiểm thử tĩnh/unit; database runtime chưa cập nhật.

### B. File tạo mới

- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DonMonServiceImplTest.java`

### C. File đã sửa

- `05_Development/database/hotel_management.sql`
- `05_Development/backend/src/main/java/com/dev/backend/entity/DonMon.java`
- `05_Development/backend/src/main/java/com/dev/backend/repository/DatBanRepository.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`
- `05_Development/backend/src/main/java/com/dev/backend/dto/request/DonMonRequest.java`
- `05_Development/backend/src/main/java/com/dev/backend/dto/response/DonMonResponse.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DonMonServiceImpl.java`
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`
- `05_Development/frontend/src/types/restaurant.interface.ts`
- `05_Development/frontend/src/components/restaurant/MenuOrderPanel.tsx`
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`

### D. File có conflict hoặc nguy cơ conflict

- `DonMonServiceImpl.java`: thay kiểm tra tồn tại bàn đang phục vụ bằng khóa và xác thực đúng phiên/bàn/thời gian; giữ nguyên nhánh ROOM_SERVICE.
- `DatBanServiceImpl.java`: dùng khóa khi cập nhật trạng thái phiên để đồng bộ với tạo KOT; không thay đổi state transition.
- `hotel_management.sql`: bổ sung đúng cột, FK và index đã được phê duyệt; không backfill KOT cũ.
- `MenuOrderPanel.tsx` và `ReservationBoard.tsx`: bổ sung `datBanId` trong luồng đặt món tại bàn, không thay đổi Kitchen/Billing.

### E. Database

- Đã cập nhật file SQL nguồn với `dat_ban_id`, `fk_dm_dat_ban` `ON DELETE RESTRICT` và `ix_don_mon_dat_ban`.
- Database runtime chưa được cập nhật: không có MySQL CLI và không có listener trên cổng 3306 để xác minh/kết nối an toàn.
- Không tự động backfill dữ liệu KOT cũ; `dat_ban_id` của KOT cũ tiếp tục là `NULL`.

### F. Kiểm thử

- `..\mvnw.cmd test`: PASS - 14 test, 0 failure, 0 error (6 test đặt bàn và 8 test liên kết KOT).
- Test liên kết KOT: PASS cho thiếu/sai phiên, sai bàn, phiên `COMPLETED`/`CANCELLED`/`NO_SHOW`, nhiều KOT cùng phiên, ROOM_SERVICE và tạo KOT DINE_IN hợp lệ.
- `npx tsc -b`: FAIL do lỗi có sẵn ngoài Module 3 tại `CheckInDrawer.tsx` và các file `WalkIn*`; không còn lỗi TypeScript trong file nhà hàng đã sửa.
- `npx eslint src/types/restaurant.interface.ts src/components/restaurant/MenuOrderPanel.tsx src/page/admin/ReservationBoard.tsx`: PASS.
- `git diff --check`: PASS; chỉ có cảnh báo chuyển đổi LF/CRLF của Git.

## M3-04.2 — Sửa thông báo và cảnh báo thời gian phục vụ

### A. Thông tin bước triển khai

- Mã bước: M3-04.2
- Mục tiêu: Hiển thị lỗi đúng trong popup thao tác đặt bàn/nhận khách, giữ thông báo KOT trong popup và cảnh báo thời gian phục vụ theo thời gian thực.
- Trạng thái thực hiện: Hoàn tất phần code và kiểm thử tĩnh/unit; smoke runtime chưa thực hiện vì không có backend/frontend instance đang chạy.

### G. Hotfix validation Walk-in

- Nguyên nhân: form Walk-in dùng state `error` chung của `ReservationBoard`, nên lỗi API hiển thị ngoài popup; thành công lại đóng popup ngay. Frontend còn bắt buộc số điện thoại trong khi backend cho phép staff bỏ trống.
- Cách khắc phục: tách lỗi chung/lỗi từng trường/thành công cho popup tạo Walk-in; dùng cùng regex số điện thoại hiện có của backend; giữ nguyên dữ liệu và popup khi lỗi hoặc thành công; ánh xạ lỗi chứa số điện thoại về đúng ô nhập.
- File sửa thêm: `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.
- Backend validation: không cần sửa; `DatBanServiceImpl` đã cho phép số điện thoại staff tùy chọn và trả thông báo lỗi nghiệp vụ tiếng Việt.
- `npx eslint src/page/admin/ReservationBoard.tsx`: PASS.
- `npx tsc -b`: FAIL — chỉ lỗi có sẵn ngoài Module 3 tại `components/admin/accommodation-booking/CheckInDrawer.tsx` và các file `WalkIn*` của accommodation; không có lỗi mới từ hotfix Walk-in nhà hàng.
- `.\mvnw.cmd test`: PASS — 6 test, 0 failure, 0 error.
- `git diff --check`: PASS — chỉ có cảnh báo LF/CRLF của Git, không có whitespace error.

### B. File tạo mới

- Không có file mới.

### C. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`
- `05_Development/frontend/src/components/restaurant/FloatingCart.tsx`
- `05_Development/frontend/src/components/restaurant/MenuOrderPanel.tsx`
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`

### D. File có conflict hoặc nguy cơ conflict

- `ReservationBoard.tsx`: lỗi tải/gán bàn được tách vào popup; nút nhận khách dùng popup riêng và chỉ hiển thị `NO_SHOW` sau khi đủ 30 phút. Timer chỉ cập nhật cảnh báo, không tự đổi trạng thái.
- `MenuOrderPanel.tsx`/`FloatingCart.tsx`: giữ giỏ hàng và popup mở khi request lỗi; sau thành công xóa giỏ, giữ giỏ mở và hiển thị thông báo gửi bếp.
- `DatBanServiceImpl.java`: chỉ chuẩn hóa thông báo lỗi trạng thái/nhận khách/xác nhận; không thay đổi cửa sổ ±30 phút hoặc thời lượng phục vụ 2 giờ.

### E. Database

- Không sửa database, SQL, migration hoặc seed.

### F. Kiểm thử

- `.\mvnw.cmd test`: PASS — 6 test, 0 failure, 0 error.
- `npx eslint src/page/admin/ReservationBoard.tsx src/components/restaurant/MenuOrderPanel.tsx src/components/restaurant/FloatingCart.tsx`: PASS.
- `npx tsc -b`: FAIL — lỗi có sẵn ngoài Module 3 tại `components/admin/accommodation-booking/CheckInDrawer.tsx` và các file `WalkIn*`; không ghi nhận lỗi mới ở file M3.
- `git diff --check`: PASS — chỉ có cảnh báo LF/CRLF của Git, không có whitespace error.
- Smoke API/UI: N/A — không có backend/frontend instance đang chạy.

## HOTFIX M3 — Sửa logic trùng bàn qua nửa đêm

### A. Nguyên nhân và cách khắc phục

- Query cũ so sánh riêng `reservation_date` và `TIME`, nên phần sau 00:00 của reservation qua đêm bị xem như vẫn thuộc ngày bắt đầu. Vì vậy phiên `16/10 23:35–17/10 01:35` bị đánh dấu nhầm là trùng với `16/10 00:35–02:35`.
- `DatBanRepository.findOccupiedTableIds()` đã được đổi sang native query MySQL, quy đổi mỗi reservation thành `existingStart` và `existingEnd` đầy đủ ngày giờ. Khi `slot_end <= slot_start`, `existingEnd` dùng ngày kế tiếp.
- Điều kiện overlap dùng đúng `existingStart < requestedEnd AND existingEnd > requestedStart`; candidate được giới hạn từ ngày hôm trước đến ngày kết thúc request.
- Chỉ `CONFIRMED` và `SEATED` chiếm bàn như nghiệp vụ hiện có. `PENDING` chưa gán bàn, `CANCELLED` và `NO_SHOW` không chiếm bàn.
- `BanAnServiceImpl` tiếp tục là điểm dùng chung cho API availability, khách tạo PENDING, staff tạo CONFIRMED, xác nhận/gán bàn và đổi bàn; không thay đổi locking/transaction.

### B. File đã sửa/tạo

- Sửa `05_Development/backend/src/main/java/com/dev/backend/repository/DatBanRepository.java`.
- Tạo `05_Development/backend/src/test/java/com/dev/backend/repository/DatBanRepositoryIntegrationTest.java`.
- Cập nhật `01_Planning/M3_Change_Tracking.md`.

### C. Database

- Không sửa database, schema, constraint hoặc migration trong hotfix này.
- Integration test chạy trên MySQL 8.0.46 với schema hiện có `CHECK (slot_end <> slot_start)` và rollback toàn bộ fixture sau mỗi test.

### D. Kiểm thử

- `.\mvnw.cmd -Dtest=DatBanRepositoryIntegrationTest test`: PASS — 8 test, 0 failure, 0 error.
- `.\mvnw.cmd test`: PASS — 29 test, 0 failure, 0 error.
- `16/10 23:35–17/10 01:35` với `16/10 00:35–02:35`: PASS — không trùng, cùng bàn vẫn khả dụng.
- `16/10 23:35–17/10 01:35` với `17/10 00:35–02:35`: PASS — có trùng, cùng bàn không khả dụng.
- `16/10 22:30–17/10 00:30` với `17/10 00:30–02:30`: PASS — hai khung tiếp giáp không trùng.
- PASS các trường hợp cùng giờ cùng ngày, cùng giờ khác ngày, PENDING chưa gán bàn, CANCELLED/NO_SHOW và tính nhất quán availability với xác nhận/gán bàn.
- Smoke API MySQL runtime: PASS — tạo A trả `201 CONFIRMED`; availability B cùng ngày còn bàn; B ngày kế tiếp loại đúng bàn; xác nhận B vào bàn đang trùng trả `409`; PENDING không gán bàn. Hai bản ghi smoke đã được xóa sau kiểm thử.

## HOTFIX M3 — Cập nhật hủy đặt bàn và NO_SHOW

### A. Quy tắc trạng thái sau cập nhật

- `PENDING → CONFIRMED`: giữ nguyên luồng xác nhận và gán bàn có locking/kiểm tra availability.
- `PENDING → CANCELLED`: nhân viên phải chọn lý do; hỗ trợ lý do `Hết bàn` hoặc nhập lý do khác. Lý do được nối vào trường `note` hiện có dưới dạng `Lý do hủy: ...` và hiển thị tại cột ghi chú/chi tiết xác nhận.
- `CONFIRMED → CANCELLED`: bị loại khỏi state machine; cả API trạng thái của nhân viên và API hủy đặt bàn đều trả lỗi nghiệp vụ `422`.
- `CONFIRMED → SEATED`: giữ nguyên giới hạn nhận khách ±30 phút.
- `CONFIRMED → NO_SHOW`: giữ nguyên điều kiện chỉ được thao tác sau 30 phút kể từ giờ bắt đầu; frontend bổ sung popup xác nhận. `NO_SHOW` tiếp tục không chiếm bàn theo query availability hiện có.
- `SEATED → COMPLETED`: giữ nguyên. `CANCELLED`, `NO_SHOW`, `COMPLETED` không có chuyển trạng thái tiếp theo.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/dto/request/DatBanStatusRequest.java`
- `05_Development/backend/src/main/java/com/dev/backend/controller/DatBanController.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/DatBanService.java`
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`
- `05_Development/frontend/src/services/restaurantService.ts`
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`
- `01_Planning/M3_Change_Tracking.md`

### C. Thông báo khách và database

- Không sửa database/schema/migration, SecurityConfig, query overlap, locking hoặc transaction.
- Dự án chỉ có log email chuyên biệt cho tour/đánh giá; không có template/dispatcher thông báo đặt bàn, và đặt bàn không lưu email liên hệ. Vì vậy hotfix không tự tạo email/SMS mới. Lý do hủy được lưu và hiển thị bằng trường `note` hiện có.

### D. Kiểm thử

- `.\mvnw.cmd compile`: PASS.
- `.\mvnw.cmd test`: PASS — 36 test, 0 failure, 0 error; gồm 13 test `DatBanServiceImplTest` và 8 integration test repository trên MySQL 8.0.46.
- PASS: PENDING xác nhận/gán bàn; PENDING hủy với `Hết bàn` và lưu lý do; thiếu lý do bị từ chối; CONFIRMED bị từ chối hủy qua cả hai service path; CONFIRMED chuyển NO_SHOW đúng/sai mốc 30 phút; CONFIRMED chuyển SEATED; chuyển trạng thái trái quy tắc bị từ chối.
- PASS: `CANCELLED`/`NO_SHOW` không chiếm bàn và toàn bộ test overlap qua nửa đêm hiện có.
- `npx eslint src/page/admin/ReservationBoard.tsx src/services/restaurantService.ts`: PASS.
- `npm run build`: FAIL do 3 lỗi TypeScript có sẵn ngoài Module 3 tại `PhongPage.tsx`, `VerifyEmail.tsx`, `ChangePassword.tsx`; không ghi nhận lỗi mới trong hai file frontend của hotfix.
- Smoke API/UI thủ công: chưa thực hiện.

## HOTFIX M3 — Khôi phục nút Không đến (NO_SHOW)

### A. Nguyên nhân và cách khắc phục

- Nút `Không đến` trước đây nằm trong điều kiện render `timeWarning?.action === 'NO_SHOW'`. Trước giờ bắt đầu +30 phút, `timeWarning` là `null`, nên nút bị loại hoàn toàn khỏi DOM thay vì được hiển thị ở trạng thái vô hiệu hóa.
- Tách điều kiện hiển thị khỏi điều kiện thực hiện: mọi dòng `CONFIRMED` trong bảng quản lý luôn render nút `Không đến`.
- Trước mốc +30 phút, nút bị vô hiệu hóa và hiển thị rõ ngày giờ được phép thao tác. Từ mốc +30 phút, nút được bật và tiếp tục mở popup xác nhận trước khi gọi API cập nhật `NO_SHOW`.
- Mốc được tính từ `reservationDate + slotStart` thành thời điểm đầy đủ rồi cộng 30 phút. Trường hợp `16/10/2026 23:35` cho kết quả `17/10/2026 00:05`, không so sánh riêng `LocalTime`.
- Nút không nằm trong menu ẩn và không có điều kiện quyền riêng tại component. Bản ghi vẫn chịu bộ lọc ngày, trạng thái, từ khóa và phân trang chung. API danh sách/cập nhật tiếp tục giới hạn `FNB_STAFF`, `MANAGER`, `ADMIN`.

### B. File đã sửa

- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

### C. Phạm vi giữ nguyên

- Không sửa backend state machine: `CONFIRMED → NO_SHOW` vẫn chỉ hợp lệ sau 30 phút; `CONFIRMED → SEATED` vẫn dùng cửa sổ ±30 phút; `CONFIRMED → CANCELLED` vẫn bị từ chối.
- Không sửa database/schema/migration, query overlap qua nửa đêm, locking hoặc transaction.

### D. Kiểm tra

- `.\mvnw.cmd test`: PASS — 36 test, 0 failure, 0 error; gồm test cho phép/từ chối NO_SHOW theo mốc 30 phút và 8 integration test overlap/availability trên MySQL 8.0.46.
- `npx eslint src/page/admin/ReservationBoard.tsx`: PASS.
- Kiểm tra phép tính runtime JavaScript: PASS — `16/10/2026 23:35 + 30 phút = 17/10/2026 00:05`; trước mốc bị khóa, đúng mốc được phép.
- `git diff --check`: PASS — chỉ có cảnh báo LF/CRLF của Git.
- `npm run build`: FAIL do 3 lỗi TypeScript có sẵn ngoài Module 3 tại `PhongPage.tsx`, `VerifyEmail.tsx`, `ChangePassword.tsx`; không ghi nhận lỗi mới tại `ReservationBoard.tsx`.
- Smoke UI/API bằng trình duyệt: chưa thực hiện vì không có backend/frontend instance local đang chạy tại thời điểm kiểm tra.

## HOTFIX M3 — Đồng bộ nút Không đến với Ngồi bàn

### A. Nội dung thay đổi

- Nút `Không đến` tiếp tục hiển thị với mọi đơn `CONFIRMED`, không bị vô hiệu hóa theo thời gian.
- Xóa dòng ghi chú `Chỉ có thể đánh dấu không đến từ ...` khỏi khu vực thao tác.
- Khi nhân viên nhấn nút, frontend kiểm tra thời điểm hiện tại với `reservationDate + slotStart + 30 phút`. Nếu chưa đủ điều kiện, hiển thị toast `Chỉ được đánh dấu khách không đến sau 30 phút kể từ giờ bắt đầu đặt bàn.` và không mở popup.
- Khi đủ điều kiện, frontend mở popup xác nhận như trước rồi gọi API chuyển sang `NO_SHOW`. Backend vẫn kiểm tra lại cùng quy tắc để ngăn request không hợp lệ.
- Phép tính sử dụng đầy đủ ngày và giờ; ca bắt đầu `16/10/2026 23:35` đạt mốc NO_SHOW vào `17/10/2026 00:05`.

### B. File đã sửa

- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

### C. Phạm vi giữ nguyên

- Không sửa nút `Ngồi bàn`, state machine backend, phân quyền, database/schema/migration, locking hoặc logic overlap.
- Không tạo file test mới.

### D. Kiểm tra

- `.\mvnw.cmd -Dtest=DatBanServiceImplTest test`: PASS — 13 test, 0 failure, 0 error; quy tắc backend NO_SHOW trước/sau +30 phút tiếp tục PASS.
- `npx eslint src/page/admin/ReservationBoard.tsx`: PASS.
- Kiểm tra runtime JavaScript ca qua nửa đêm: PASS — trước `17/10/2026 00:05` trả `false`, đúng mốc trả `true`.
- `npm run build`: FAIL do 3 lỗi TypeScript có sẵn ngoài Module 3 tại `PhongPage.tsx`, `VerifyEmail.tsx`, `ChangePassword.tsx`; không ghi nhận lỗi mới tại `ReservationBoard.tsx`.
- Smoke UI/API bằng trình duyệt: chưa thực hiện vì không có backend/frontend instance local đang chạy.

## HOTFIX M3 — Bỏ hover chi tiết món ăn trên Menu khách

### A. Nội dung thay đổi

- Trang Thực đơn khách dùng `MenuOrderPanel` ở chế độ `ROOM_SERVICE`; card món ăn ở chế độ này không còn overlay `Xem chi tiết` trên ảnh và không còn khối thời gian chuẩn bị/trạng thái/mô tả tự mở rộng khi hover hoặc focus.
- Giữ nguyên ảnh, nhóm món, tên món, mô tả ngắn, giá, nút `Thêm món`, nút `Xem chi tiết` cố định và modal chi tiết khi người dùng nhấn.
- Giữ các hiệu ứng trang trí không làm xuất hiện nội dung mới: nâng card, đổi shadow/ring và phóng nhẹ ảnh.
- `DINE_IN` của nhân viên tiếp tục giữ hành vi cũ nhằm không thay đổi giao diện ngoài trang Menu khách.

### B. File đã sửa

- `05_Development/frontend/src/components/restaurant/MenuItemCard.tsx`.
- `05_Development/frontend/src/components/restaurant/MenuOrderPanel.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

### C. Phạm vi giữ nguyên

- Không sửa API, backend, database/schema/migration, giỏ món hoặc luồng mở modal chi tiết.
- Không tạo file test mới.

### D. Kiểm tra

- `npx eslint src/components/restaurant/MenuItemCard.tsx src/components/restaurant/MenuOrderPanel.tsx`: PASS.
- `npm run build`: FAIL do 3 lỗi TypeScript có sẵn ngoài phạm vi tại `PhongPage.tsx`, `VerifyEmail.tsx`, `ChangePassword.tsx`; không ghi nhận lỗi mới trong hai component thực đơn đã sửa.
- Smoke UI trên desktop/mobile: chưa thực hiện vì frontend local không chạy.

## HOTFIX M3 — Bỏ hover chi tiết món ăn khi nhân viên gọi món

### A. Nguyên nhân và cách khắc phục

- Hotfix Menu khách trước đó thêm prop `showHoverDetails` và truyền `true` riêng khi `MenuOrderPanel` chạy ở chế độ `DINE_IN`. Vì vậy popup `Gọi món tại bàn` của nhân viên vẫn hiển thị overlay và khối chi tiết mở rộng khi hover/focus.
- Xóa prop và toàn bộ nhánh render hover chi tiết khỏi component dùng chung `MenuItemCard`; cả `ROOM_SERVICE` và `DINE_IN` nay dùng cùng một hành vi, không viết trùng card.
- Giữ nguyên nút `Xem chi tiết`, modal chi tiết, ảnh, tên, mô tả ngắn, giá, nút `Thêm món` và các hiệu ứng trang trí nâng card/shadow/phóng nhẹ ảnh.
- Không thay đổi state giỏ hàng, số lượng, ghi chú món, payload `orderType`, `banAnId`, `datBanId` hoặc thao tác gửi đơn DINE_IN.

### B. File đã sửa

- `05_Development/frontend/src/components/restaurant/MenuItemCard.tsx`.
- `05_Development/frontend/src/components/restaurant/MenuOrderPanel.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

### C. Phạm vi giữ nguyên

- Không sửa backend, API, database/schema/migration hoặc chức năng ngoài card món ăn.
- Không tạo file test mới.

### D. Kiểm tra

- `npx eslint src/components/restaurant/MenuItemCard.tsx src/components/restaurant/MenuOrderPanel.tsx`: PASS.
- Rà soát tĩnh: PASS — không còn `showHoverDetails`, overlay opacity hoặc khối `max-height` mở rộng; vẫn còn hiệu ứng nâng card, shadow, phóng ảnh, nút `Xem chi tiết`, `Thêm món` và payload DINE_IN.
- `npm run build`: FAIL do 3 lỗi TypeScript có sẵn ngoài phạm vi tại `PhongPage.tsx`, `VerifyEmail.tsx`, `ChangePassword.tsx`; không ghi nhận lỗi mới trong hai component thực đơn.
- Smoke popup Gọi món tại bàn: chưa thực hiện vì frontend local không chạy.

## PROMPT M3 — Sắp xếp danh sách đặt bàn theo thời gian thực

### A. Phân tích phân trang và giải pháp

- API `/api/dat-ban/staff` phân trang trước khi trả dữ liệu; sắp xếp riêng 9 bản ghi của trang hiện tại sẽ không bảo đảm thứ tự toàn danh sách.
- Frontend nay tải toàn bộ tập kết quả đã áp dụng ngày/trạng thái/từ khóa bằng các trang server tối đa 50 bản ghi, khử trùng theo `id`, sau đó sắp xếp và phân trang cục bộ 9 bản ghi/trang.
- Đổi trang không gọi lại API. Timer 30 giây có sẵn chỉ cập nhật đồng hồ và tính lại thứ tự, không tạo polling API mới. Mỗi lần tải có request id để response cũ không ghi đè bộ lọc mới.

### B. Quy tắc sắp xếp

- Nhóm 1 `PENDING`: trên cùng, `createdAt` tăng dần, sau đó `id` tăng dần.
- Nhóm 2 `CONFIRMED`/`SEATED`: dùng đầy đủ `reservationDate + slotStart`, sắp theo khoảng cách tuyệt đối đến thời điểm hiện tại; không ưu tiên theo trạng thái. Nếu bằng khoảng cách, giờ bắt đầu sớm hơn đứng trước, sau đó theo `id`.
- Nhóm 3 `COMPLETED`/`CANCELLED`/`NO_SHOW`: cuối danh sách, giờ bắt đầu gần nhất đứng trước theo thứ tự thời gian giảm dần, sau đó theo `id`.
- Khi cập nhật trạng thái, luồng tải lại hiện có cập nhật toàn bộ tập dữ liệu và thứ tự ngay; bộ lọc, tìm kiếm và số trang hiện tại được giữ hoặc co về trang cuối hợp lệ.

### C. File đã sửa

- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

### D. Phạm vi giữ nguyên

- Không sửa backend, API, database/schema/migration hoặc các thao tác xác nhận, Ngồi bàn, Không đến, Hủy, Hoàn tất.
- Không tạo file test mới và không thêm timer/polling API.

### E. Kiểm tra

- `npx eslint src/page/admin/ReservationBoard.tsx src/services/restaurantService.ts`: PASS.
- Mô phỏng 13:00: PASS — PENDING cũ/mới, `13:19 SEATED`, `14:00 CONFIRMED`, trạng thái kết thúc mới/cũ.
- Mô phỏng 14:00: PASS — PENDING cũ/mới, `14:00 CONFIRMED`, `13:19 SEATED`, trạng thái kết thúc mới/cũ.
- Mô phỏng qua nửa đêm: PASS — so sánh đúng `16/10 23:50` và `17/10 00:20` tại `17/10 00:00` bằng timestamp đầy đủ.
- `npm run build`: FAIL do 3 lỗi TypeScript có sẵn ngoài phạm vi tại `PhongPage.tsx`, `VerifyEmail.tsx`, `ChangePassword.tsx`; không ghi nhận lỗi mới tại `ReservationBoard.tsx`.
- Smoke UI với dữ liệu nhiều hơn một trang: chưa thực hiện vì frontend local không chạy.

## M3-06 — Triển khai backend đặt bàn xác nhận trực tiếp

### A. Nội dung thay đổi

- Đồng bộ entity và contract đặt bàn với schema mới: `ban_an_id` bắt buộc, bổ sung `contactEmail` tùy chọn tối đa 190 ký tự và loại bỏ `PENDING` riêng khỏi `TableReservationStatus`.
- `POST /api/dat-ban` được mở công khai cho khách chưa đăng nhập, có Bean Validation, rate limit theo IP và vẫn liên kết đúng tài khoản khi request có JWT hợp lệ.
- Mọi đặt bàn mới được tạo trực tiếp ở trạng thái `CONFIRMED`; backend tự khóa danh sách bàn ứng viên đang hoạt động theo thứ tự sức chứa tăng dần, lọc khu vực, loại các bàn trùng khoảng thời gian và gán bàn best-fit trong cùng transaction.
- Giữ thời lượng phục vụ 2 giờ và logic overlap theo timestamp đầy đủ qua ranh giới ngày. UNIQUE theo giờ bắt đầu chỉ là lớp bảo vệ bổ sung, không thay cho kiểm tra overlap.
- Loại bỏ API khách tự hủy `PATCH /api/dat-ban/{id}/cancel`, API `/staff/pending`, API `PATCH /api/dat-ban/{id}/confirm` cùng service/repository tương ứng.
- Cho phép nhân viên chuyển `CONFIRMED -> CANCELLED` khi có lý do; giữ `CONFIRMED -> SEATED/NO_SHOW`, `SEATED -> COMPLETED`. Endpoint trạng thái và đổi bàn tiếp tục giới hạn `FNB_STAFF`, `MANAGER`, `ADMIN`.
- Đổi bàn khóa bản ghi đặt bàn và bàn đích, sau đó kiểm tra bàn hoạt động, sức chứa và overlap trước khi lưu.
- Tái sử dụng `BookingEmailService`: ưu tiên `contactEmail`, fallback email tài khoản; email chỉ gửi sau commit và lỗi SMTP chỉ ghi log, không rollback đặt bàn.
- `TongQuanServiceImpl` giữ contract `datBanChoXacNhan` nhưng trả `0` vì đặt bàn không còn trạng thái chờ; không thay đổi `PENDING` của KOT, đặt phòng hoặc tour.

### B. File đã sửa/tạo

- Backend đặt bàn: `TableReservationStatus.java`, `DatBan.java`, `DatBanRequest.java`, `DatBanStatusRequest.java`, `DatBanChangeTableRequest.java`, `DatBanResponse.java`, `BanAnRepository.java`, `DatBanRepository.java`, `DatBanService.java`, `DatBanServiceImpl.java`, `DatBanController.java`.
- Phụ thuộc tối thiểu: `SecurityConfig.java`, `RateLimitFilter.java`, `BookingEmailServiceImpl.java`, `TongQuanServiceImpl.java`, `05_Development/.agent/rule/backend-context.md`.
- Kiểm thử: cập nhật `DatBanServiceImplTest.java`, `DatBanRepositoryIntegrationTest.java`; tạo `DatBanControllerContractTest.java`, `RateLimitFilterDatBanTest.java`.
- Không sửa frontend. Không sửa hoặc chạy `05_Development/database/hotel_management.sql`; thay đổi đang có trong file SQL thuộc người dùng và được giữ nguyên.

### C. API và phân quyền

- Công khai đúng `POST /api/dat-ban`; các API quản lý khác vẫn yêu cầu xác thực và các thao tác staff vẫn có `@PreAuthorize`.
- Đã loại bỏ: `PATCH /api/dat-ban/{id}/cancel`, `GET /api/dat-ban/staff/pending`, `PATCH /api/dat-ban/{id}/confirm`.
- Giữ và cập nhật: `GET /api/dat-ban/staff`, `PATCH /api/dat-ban/{id}/status`, `PATCH /api/dat-ban/{id}/table`.

### D. Kiểm thử

- `.\mvnw.cmd -DskipTests compile`: PASS.
- `.\mvnw.cmd -DskipTests test`: PASS — compile toàn bộ source test.
- Chạy chọn lọc 6 lớp test không kết nối database thật: PASS — 44 test, 0 failure, 0 error.
- Các case đã cover: tạo anonymous `CONFIRMED` có bàn; best-fit; email trống/sai định dạng; hết bàn/phần bàn bị overlap; ca 2 giờ qua nửa đêm; hủy `CONFIRMED`; đổi bàn inactive/thiếu sức chứa/trùng lịch/hợp lệ; khóa pessimistic; không còn enum/API `PENDING`; role staff; rate limit; regression KOT, hóa đơn F&B và món ăn.
- `DatBanRepositoryIntegrationTest` đã được đồng bộ để không tạo `PENDING` hoặc `ban_an_id NULL`, nhưng không chạy vì hạ tầng test hiện trỏ MySQL thật và có thao tác ghi fixture. Không có SQL, migration, seed hoặc reset database nào được thực hiện.

### E. Vấn đề còn tồn tại

- Chưa có môi trường database test cô lập để chạy kiểm thử cạnh tranh thật bằng nhiều transaction và kiểm thử native query overlap sau khi schema runtime được cập nhật. Hiện concurrency được bảo vệ bằng transaction + `PESSIMISTIC_WRITE` và được kiểm chứng bằng unit/contract test cấu hình khóa.
- Frontend hiện vẫn còn caller/UI của quy trình `PENDING`, `/staff/pending`, `/confirm` và hủy cũ; chưa sửa theo đúng giới hạn của bước backend này và cần đồng bộ ở bước frontend tiếp theo.

## M3-07 — Đồng bộ frontend đặt bàn xác nhận trực tiếp

### A. Form đặt bàn khách

- Form công khai không còn yêu cầu đăng nhập và không gọi API bàn/khả dụng cần xác thực trước khi gửi; cả khách vãng lai và người dùng đã đăng nhập đều gửi trực tiếp `POST /api/dat-ban` để backend tự chọn, khóa và gán bàn.
- Bổ sung email tùy chọn, kiểm tra định dạng và giới hạn 190 ký tự; đồng bộ các giới hạn họ tên, số điện thoại, khu vực, số khách và ghi chú theo request DTO backend.
- Hiển thị lỗi theo từng trường, thông báo riêng cho hết bàn (`409`), giới hạn tần suất (`429`) và lỗi kết nối; giữ nguyên dữ liệu form khi thất bại và khóa gửi lặp trong lúc request đang xử lý.
- Khi thành công, hiển thị trạng thái đã xác nhận, mã đặt bàn, bàn/khu vực được gán, thời gian, số khách và thông tin liên hệ. Không còn trạng thái chờ xác nhận hoặc nút khách tự hủy.
- Danh sách khu vực dùng đúng dữ liệu Module 3 hiện có: `Sảnh Chính`, `Hồ Bơi`, `Sân Hiên`, `Phòng VIP`; backend vẫn quyết định cuối cùng về bàn khả dụng.

### B. Màn hình quản lý nhân viên

- Chỉ còn các trạng thái `CONFIRMED`, `SEATED`, `COMPLETED`, `CANCELLED`, `NO_SHOW`; bỏ tab chờ xác nhận, bộ lọc `PENDING`, polling pending và nút xác nhận.
- Nhân viên có thể hủy bản ghi `CONFIRMED` qua popup nhập lý do và `PATCH /api/dat-ban/{id}/status`; các thao tác ngồi bàn, không đến, hoàn tất và tìm kiếm/lọc ngày/phân trang/làm mới được giữ.
- Đổi bàn tiếp tục dùng danh sách bàn khả dụng và `PATCH /api/dat-ban/{id}/table`; chỉ tải lại danh sách sau khi API thành công nên dữ liệu bàn cũ không bị thay đổi trên giao diện nếu request thất bại.
- Luồng tạo đặt bàn của nhân viên được đồng bộ với contract tự gán bàn: gửi khu vực mong muốn thay cho `banAnId`, bắt buộc số điện thoại và hỗ trợ email tùy chọn.

### C. API client và kiểu dữ liệu

- Loại bỏ caller của `PATCH /api/dat-ban/{id}/cancel`, `GET /api/dat-ban/staff/pending`, `PATCH /api/dat-ban/{id}/confirm`.
- `DatBanRequest`, `DatBanResponse` và `TableReservationStatus` được đồng bộ với DTO backend mới; không thay đổi `PENDING` của KOT hoặc trạng thái thanh toán chuyển khoản.

### D. File đã sửa/tạo

- Sửa: `TableReservationPanel.tsx`, `ReservationBoard.tsx`, `restaurantService.ts`, `restaurant.interface.ts`, `restaurant.constant.ts`.
- Tạo: `restaurantReservation.validation.ts`.
- Cập nhật tracking: `01_Planning/M3_Change_Tracking.md`.
- Không sửa backend, SQL, migration, seed, KOT, Room Service, Billing hoặc Dining trong My Bookings ở bước này.

### E. Kiểm tra

- `npx tsc -b --pretty false`: PASS.
- `npm run lint`: PASS.
- `npm run build`: PASS; Vite chỉ cảnh báo bundle chính lớn hơn 500 kB.
- Rà soát tĩnh trong frontend: không còn caller đặt bàn cũ `/staff/pending`, `/confirm`, `/cancel`, so sánh `reservation.status === 'PENDING'` hoặc logic bắt buộc đăng nhập trong form đặt bàn.
- Không có test frontend tự động trong `package.json` để chạy.
- Chưa smoke test trên trình duyệt với backend/database thật; chưa xác nhận thực tế các nhánh anonymous/authenticated, `409`, `429`, hủy và đổi bàn để tránh ghi dữ liệu vào môi trường database hiện tại.

## M3-08 — Bước 4: Dropdown KOT và rà soát phụ thuộc schema

### A. Đã thực hiện

- Thay dải tab lọc trạng thái ở Kitchen Dashboard bằng một dropdown duy nhất: `Tất cả`, `PENDING`, `PREPARING`, `SERVED`, `CANCELLED`.
- Giữ nguyên state machine KOT theo đơn (`PENDING → PREPARING → SERVED`, `PENDING → CANCELLED`), cơ chế SSE/làm mới, lọc loại đơn, tìm kiếm và phân trang.
- Không thay đổi `PENDING` của KOT và không tạo trạng thái theo từng món.

### B. Phần dừng chờ thay đổi database

- Mã đặt bàn ngắn, ổn định và an toàn khi đồng thời chưa thể tạo đúng với schema hiện tại vì `dat_ban` chỉ có UUID `id`, không có cột mã nghiệp vụ duy nhất. Không dùng UUID cắt ngắn làm mã hiển thị.
- Room Service theo từng phòng chưa thể hoàn thiện an toàn vì `don_mon` chỉ liên kết `dat_phong_id`, không có `phong_id` để lưu chính xác phòng đã gọi món của một booking nhiều phòng; bảng `giao_dich_so_khach` chỉ có index thường trên nguồn, chưa có unique constraint chặn tuyệt đối giao dịch folio `FOOD_ORDER` trùng.
- Không sửa SQL, migration, seed hoặc backend/frontend phụ thuộc hai thay đổi trên trong bước này.

### C. Thay đổi database đề xuất để người dùng xem xét/chạy thủ công

```sql
-- Mã hiển thị đặt bàn, theo phong cách KOT nhưng độc lập với UUID nội bộ.
ALTER TABLE dat_ban
    ADD COLUMN reservation_code VARCHAR(20) NULL AFTER id,
    ADD CONSTRAINT uq_dat_ban_reservation_code UNIQUE (reservation_code);

-- Liên kết chính xác Room Service với phòng đã check-in trong một booking nhiều phòng.
ALTER TABLE don_mon
    ADD COLUMN phong_id CHAR(36) NULL AFTER dat_phong_id,
    ADD CONSTRAINT fk_dm_phong FOREIGN KEY (phong_id)
        REFERENCES phong (id) ON DELETE RESTRICT;
CREATE INDEX ix_don_mon_phong ON don_mon (phong_id);

-- Chặn tuyệt đối một nguồn nghiệp vụ được post nhiều lần vào folio.
ALTER TABLE giao_dich_so_khach
    ADD CONSTRAINT uq_gdsk_source UNIQUE (source_ref_type, source_ref_id);
```

- Trước khi thêm `uq_gdsk_source`, cần kiểm tra và xử lý thủ công các cặp `source_ref_type/source_ref_id` trùng trong dữ liệu hiện hữu để lệnh không thất bại.
- Sau khi schema được xác nhận, backend sẽ sinh `DB-yyMMdd-xxx` dưới named lock tương tự KOT, trả thêm mã tương thích ngược, cập nhật email/UI; Room Service sẽ chọn bản ghi phòng CHECKED_IN thật và post folio tự động khi `SERVED` dưới transaction + khóa.

### D. File đã sửa

- `05_Development/frontend/src/page/admin/KitchenDashboard.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

### E. Kiểm tra

- `npx eslint src/page/admin/KitchenDashboard.tsx`: PASS.
- `npx tsc -b --pretty false`: PASS.
- `npm run build`: PASS; Vite chỉ cảnh báo bundle chính lớn hơn 500 kB.
- Chưa smoke test KOT với backend thật để tránh ghi dữ liệu vào database.

## M3-09 — Bước 4B: Room Service theo phòng thực tế và ẩn UUID đặt bàn

### A. Đã thực hiện

- Nhân viên tạo Room Service từ Kitchen Dashboard qua popup riêng, chọn đúng phòng đang lưu trú thay vì tự nhập mã đặt phòng hoặc số phòng.
- API `GET /api/don-mon/room-service/stays` chỉ trả các bản ghi kết hợp `chi_tiet_dat_phong` và `dat_phong` thỏa `actual_check_in IS NOT NULL`, `actual_check_out IS NULL`, `dat_phong.status = CHECKED_IN`; response chỉ có `roomId` và số phòng, không công khai booking hoặc thông tin khách.
- API tạo đơn chỉ nhận `roomId` từ nhân viên. Backend tự xác minh lại lượt lưu trú, tự lấy `datPhongId` ở server và lưu thông tin giao chính xác vào `don_mon.note` theo dạng `Giao phòng {số phòng}` kèm ghi chú nhân viên. Không tin `datPhongId` từ client.
- Khi một booking có nhiều phòng, phòng giao hiển thị trên KOT được lấy ưu tiên từ ghi chú Room Service đã xác minh; dữ liệu đơn cũ vẫn fallback về phòng đầu tiên như trước.
- Ẩn UUID nội bộ khỏi màn hình khách đặt bàn thành công; UUID vẫn được giữ trong response để không làm vỡ luồng nội bộ hiện có.

### B. Folio và giới hạn chủ ý

- Đã rà soát: `FolioServiceImpl.autoCreateFolioForCheckedInBooking(DatPhong)` tạo folio mở theo `dat_phong_id` sau check-in. `DonMonServiceImpl.chargeToRoom` chỉ ghi phí thủ công khi đơn `SERVED`, booking còn `CHECKED_IN` và có folio mở.
- Không tự động ghi phí khi Room Service chuyển `SERVED`, không sửa KOT, Billing, checkout hoặc cơ chế giao dịch/folio.
- Lý do: kiểm tra tồn tại theo `source_ref_type/source_ref_id` hiện không có khóa duy nhất hoặc khóa đồng thời ở database; hai request ghi phí đồng thời chưa được đảm bảo chống trùng tuyệt đối. Giao diện vì thế thông báo `Chờ xử lý folio`, không khẳng định đã ghi phí.
- Không thêm `reservation_code`, `don_mon.phong_id`, unique index cho folio, SQL, migration hoặc seed.

### C. File đã sửa/tạo

- Backend: `DonMonRequest.java`, `RoomServiceStayResponse.java` (mới), `DatPhongRepository.java`, `DonMonService.java`, `DonMonServiceImpl.java`, `DonMonController.java`.
- Kiểm thử backend: `DonMonServiceImplTest.java`.
- Frontend: `MenuOrderPanel.tsx`, `FloatingCart.tsx`, `KitchenDashboard.tsx`, `TableReservationPanel.tsx`, `restaurantService.ts`, `restaurant.interface.ts`.
- Tracking: `01_Planning/M3_Change_Tracking.md`.

### D. Kiểm tra

- `./mvnw.cmd -Dtest=DonMonServiceImplTest test`: PASS — 10 test, 0 failure, 0 error; gồm chọn phòng lưu trú hợp lệ và từ chối phòng không có lượt lưu trú hợp lệ.
- `npx eslint` cho các tệp frontend thay đổi: PASS.
- `npx tsc -b --pretty false`: PASS.
- `npm run build`: PASS; chỉ còn cảnh báo bundle chính lớn hơn 500 kB có sẵn từ Vite.
- Chưa smoke test với backend/database thật để tránh tạo đơn hoặc giao dịch vào dữ liệu hiện có. Cần kiểm tra thủ công API phòng đang lưu trú, booking nhiều phòng, và thao tác ghi phí thủ công sau khi môi trường kiểm thử an toàn sẵn sàng.

### E. Cập nhật Bước 4C

- Popup Room Service chuyển sang tìm kiếm theo số phòng thực tế. Danh sách gợi ý chỉ lọc từ các phòng đang `CHECKED_IN`; nhân viên phải bấm chọn gợi ý. Mỗi lần đổi từ khóa sẽ xóa lựa chọn phòng cũ để không gửi nhầm đơn.
- KOT vẫn được tạo thành từng `DonMon` riêng cho từng lần gọi món, không bị gộp theo `dat_phong_id`. `dat_phong_id` chỉ là booking dùng chung; phòng giao đã xác minh được phân biệt bằng note trên chính đơn KOT. Note mới là `Giao phòng {số phòng}` hoặc `Giao phòng {số phòng} | {ghi chú nhân viên}`; parser vẫn đọc được prefix cũ để không đổi dữ liệu đã lưu.
- Bổ sung API công khai tối giản `GET /api/ban-an/zones`, chỉ trả tên khu vực hợp lệ, không rỗng, không trùng (không phân biệt hoa thường) từ bàn đang hoạt động. `SecurityConfig` chỉ mở đúng endpoint này, không mở CRUD `/api/ban-an/**`.
- Form đặt bàn lấy khu vực động khi tải; có lựa chọn không ưu tiên khu vực. Nếu API khu vực lỗi, form không fallback hardcode và vẫn gửi được đặt bàn không ưu tiên để backend tự gán best-fit.
- Bổ sung `BanAnServiceImplTest` kiểm tra lọc/sắp xếp khu vực. Kiểm thử chọn lọc `BanAnServiceImplTest` và `DonMonServiceImplTest`: PASS — 11 test, 0 failure, 0 error. ESLint, TypeScript và `npm run build`: PASS; Vite chỉ cảnh báo bundle chính lớn hơn 500 kB.
- Không chạy smoke/integration test ghi dữ liệu database thật. Chưa hiển thị phân biệt riêng “phòng tồn tại nhưng chưa check-in” vì API Room Service cố ý chỉ công khai danh sách phòng có lượt lưu trú hợp lệ; giao diện thông báo không có phòng đang nhận phòng phù hợp.

## M3-10 — Bước 5: Tích hợp Nhà hàng vào My Bookings

### A. Thay đổi mới

- Thay toàn bộ dữ liệu mẫu trong tab Nhà hàng của My Bookings bằng dữ liệu API thật. Tab có hai phần riêng: lịch sử đặt bàn và lịch sử đơn món/KOT; hỗ trợ tải lại, loading, lỗi, rỗng và phân trang.
- Thêm `GET /api/dat-ban/my`: chỉ trả đặt bàn có `dat_ban.nguoi_dung_id` trùng người dùng trong JWT. Không đối chiếu email hoặc số điện thoại, nên đặt bàn khách vãng lai không tự xuất hiện trong My Bookings.
- Thêm `GET /api/don-mon/my`: chỉ trả KOT có liên kết trực tiếp với tài khoản qua người tạo đơn, đặt bàn, hoặc booking phòng. Backend phân trang trước, rồi fetch món ăn và bàn theo danh sách ID để tránh N+1.
- Response My Bookings là DTO tối giản, không trả UUID nội bộ, `datPhongId`, `datBanId`, mã booking hoặc trạng thái folio. KOT dùng mã KOT hiện có; `SERVED` chỉ hiển thị “Đã phục vụ”, không được hiểu là đã thanh toán.
- Với Room Service nhiều phòng, từng `DonMon` vẫn được hiển thị riêng. Số phòng giao chỉ đọc từ note `Giao phòng ...` đã lưu (kể cả prefix legacy), không suy ra từ `dat_phong_id` và không sửa note cũ.

### B. File đã sửa/tạo

- Backend: `DatBanController.java`, `DonMonController.java`, `DatBanService.java`, `DonMonService.java`, `DatBanServiceImpl.java`, `DonMonServiceImpl.java`, `DatBanRepository.java`, `DonMonRepository.java`.
- DTO mới: `MyDiningReservationResponse.java`, `MyDiningOrderResponse.java`, `MyDiningOrderItemResponse.java`.
- Frontend: `DiningBookingsTab.tsx`, `restaurantService.ts`, `restaurant.interface.ts`.
- Kiểm thử: `DonMonServiceImplTest.java`.

### C. Kiểm tra và giới hạn

- `DatBanServiceImplTest` và `DonMonServiceImplTest`: PASS — 26 test, 0 failure, 0 error sau clean build.
- ESLint, TypeScript và production build frontend: PASS; Vite chỉ cảnh báo bundle chính lớn hơn 500 kB.
- Không chạy integration/smoke test với database thật. Cần kiểm tra thủ công hai tài khoản khác nhau, đặt bàn khách vãng lai, KOT DINE_IN do nhân viên tạo, Room Service booking nhiều phòng và tải lại trạng thái sau khi nhân viên/bếp cập nhật.
- Mô hình hiện tại chỉ xác định được chủ booking `dat_phong.nguoi_dung_id`; các người ở cùng phòng nhưng không phải chủ booking không có quan hệ quyền riêng để xem Room Service, nên không được suy diễn quyền cho họ.

## M3-11 — Bước 6: Hoàn thiện Điểm đến ẩm thực

### A. Thay đổi mới

- Cập nhật riêng section “Điểm đến ẩm thực” trên `RestaurantLandingPage` thành đúng hai nhà hàng: Hải Vân và Sơn Trà; đã loại toàn bộ nội dung quầy bar Phúc Nguyên khỏi section.
- Hai nhà hàng dùng cùng bố cục cũ của Hải Vân: một ảnh và khung giới thiệu đặt cạnh nhau trên desktop; màn hình nhỏ tự chuyển thành một cột.
- Nút Đặt bàn của cả hai nhà hàng vẫn điều hướng đến biểu mẫu đặt bàn chung hiện có, không thêm tham số nhà hàng hoặc thay đổi hành vi.
- Tái sử dụng hai ảnh nhà hàng đã có trong `RESTAURANT_PROFILE`; không tải thêm ảnh hay tạo asset mới. Chưa có asset cục bộ thể hiện rõ không gian ngoài trời sát biển cho Sơn Trà, cần bổ sung sau nếu muốn ảnh khớp hoàn toàn với mô tả.

### B. File đã sửa

- `05_Development/frontend/src/page/RestaurantLandingPage.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

## M3-11A — Thiết kế Điểm đến ẩm thực theo bố cục editorial

- Tái thiết kế riêng section “Điểm đến ẩm thực” trên `RestaurantLandingPage` theo hai hàng editorial: Hải Vân có ảnh bên trái, Sơn Trà đảo chiều ảnh sang bên phải ở desktop; mobile luôn giữ ảnh trước, nội dung sau.
- Bổ sung khung giới thiệu viền kép vàng champagne, số thứ tự, các đoạn giới thiệu, thông tin dạng dotted leader, phần Điểm nhấn và nút `XEM MENU` dùng chung đường dẫn thực đơn.
- Dùng lại asset có sẵn trong `RESTAURANT_PROFILE`, không tải ảnh hay thêm asset mới. Chưa có asset cục bộ thể hiện rõ khu ẩm thực ngoài trời sát biển cho Sơn Trà.
- Mở rộng riêng vùng nội dung trang Ẩm thực từ `1120px` lên `1280px`; hàng giới thiệu nhà hàng chuyển về tỷ lệ hai cột gần bằng nhau để khung Hải Vân rộng hơn, giảm chiều dài trang do xuống dòng.

## M3-12 — Room Service và bộ đếm My Bookings

### A. Thay đổi mới

- Không sửa source Module 2, SQL, migration hoặc dữ liệu check-in. Nguyên nhân Room Service bỏ sót phòng là `DatPhongServiceImpl.checkInLuuTru()` hiện chuyển booking sang `CHECKED_IN` và phòng vật lý sang `OCCUPIED` nhưng không luôn ghi `chi_tiet_dat_phong.actual_check_in`; truy vấn Module 3 cũ yêu cầu cột này khác `NULL`.
- Tiêu chí Room Service mới dùng nhất quán cho cả danh sách và bước xác minh trước tạo KOT: booking `CHECKED_IN`, chi tiết đã gán phòng, `actual_check_out IS NULL`, và có `actual_check_in` hoặc phòng vật lý `OCCUPIED`. Liên kết trùng/mơ hồ của cùng một phòng bị loại thay vì liên kết KOT với booking không xác định.
- Bổ sung test mô phỏng một booking có hai phòng đã xác minh `DGV-K5` và `DOV-K9`; API trả hai lựa chọn độc lập, hai KOT được tạo với note `Giao phòng ...` tương ứng.
- Tab `Ẩm thực & Nhà hàng` của My Bookings tải song song trang đầu kích thước một từ hai API My Dining và hiển thị badge bằng tổng `totalElements`; khi tải lỗi, badge được ẩn thay vì hiển thị `0`.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/repository/DatPhongRepository.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DonMonServiceImplTest.java`.
- `05_Development/frontend/src/page/MyBookings.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

## M3-13 — Chuẩn hóa thông báo giao diện Module 3

### A. Thay đổi mới

- Chuẩn hóa nhãn trạng thái KOT `PENDING` thành “Chờ chế biến” ở các bộ lọc và màn hình bếp; giữ nguyên giá trị enum và luồng chuyển trạng thái.
- Thống nhất thuật ngữ hiển thị: `ROOM_SERVICE` là “Dịch vụ tại phòng”, `DINE_IN` là “Dùng tại nhà hàng”; không đổi enum, API hoặc dữ liệu đã lưu.
- Việt hóa các phản hồi trực tiếp của backend cho đặt món, tạo/cập nhật KOT, ghi phí phòng, đổi trạng thái/đổi bàn và thao tác menu/bàn ăn. Các mã kỹ thuật như `CHECKED_IN`, `CONFIRMED`, `SEATED`, `ROOM_SERVICE`, `DINE_IN`, UUID món ăn và cờ `isActive` không còn xuất hiện trong thông báo gửi người dùng.
- Restaurant Billing hiển thị nhãn tiếng Việt cho trạng thái phiên bàn và KOT thay vì hiển thị trực tiếp enum; Landing Page đổi nhãn giới thiệu “HAI VAN · RESORT DINING” sang tiếng Việt.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/service/impl/BanAnServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DonMonServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/MonAnServiceImpl.java`.
- `05_Development/frontend/src/constants/bep.constant.ts`.
- `05_Development/frontend/src/constants/restaurant.constant.ts`.
- `05_Development/frontend/src/components/booking/restaurant/DiningBookingsTab.tsx`.
- `05_Development/frontend/src/components/restaurant/FloatingCart.tsx`.
- `05_Development/frontend/src/components/restaurant/MenuOrderPanel.tsx`.
- `05_Development/frontend/src/page/RestaurantLandingPage.tsx`.
- `05_Development/frontend/src/page/admin/KitchenDashboard.tsx`.
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.
- `05_Development/frontend/src/page/admin/RestaurantBillingPage.tsx`.
- `01_Planning/M3_Change_Tracking.md`.

### C. Kiểm chứng

- `DonMonServiceImplTest` và `DatBanServiceImplTest`: PASS — 28 test, 0 failure, 0 error.
- ESLint, TypeScript và `npm run build`: PASS; Vite chỉ cảnh báo bundle chính lớn hơn 500 kB.
- Không chạy SQL, migration, seed hoặc integration test có ghi dữ liệu database thật.

## M3-14 — Đặt bàn nhân viên, gọi món sớm và thời gian qua nửa đêm

### A. Thay đổi mới

- Nhân viên có thể tạo đặt bàn không cần số điện thoại; giá trị trống được chuẩn hóa thành `NULL`. Khách đặt bàn qua luồng công khai vẫn phải có số điện thoại hợp lệ.
- Form quản lý bàn cho phép chọn ngày và giờ bắt đầu theo múi giờ `Asia/Ho_Chi_Minh`; mỗi lần mở để tạo mới sẽ lấy thời điểm hiện tại tại khu nghỉ dưỡng, không tự đặt về `00:00` và không ghi đè giá trị khi nhân viên đang nhập.
- Cho phép chuyển lượt `CONFIRMED` sang `SEATED` sớm khi bàn đã sẵn sàng. Trước khi chuyển trạng thái, hệ thống khóa bàn được gán và chặn nếu đang có một lượt `SEATED` khác trên chính bàn đó; không tự tạo KOT.
- KOT tại bàn chỉ cần lượt đặt bàn đang `SEATED` và chưa qua thời điểm kết thúc thực tế. Khung giờ có `slot_end <= slot_start` được hiểu là kết thúc vào ngày kế tiếp, nên gọi món sớm sau khi nhận bàn và ca qua nửa đêm đều hoạt động đúng.
- Bảng quản lý đặt bàn hiển thị ngày kết thúc khi ca phục vụ qua nửa đêm; cảnh báo quá giờ dùng đúng thời điểm kết thúc thực tế.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/dto/request/DatBanRequest.java`.
- `05_Development/backend/src/main/java/com/dev/backend/repository/DatBanRepository.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DonMonServiceImpl.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DonMonServiceImplTest.java`.
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.

### C. Kiểm chứng

- Kiểm thử đơn vị `DatBanServiceImplTest` và `DonMonServiceImplTest`: PASS — 33 test, 0 failure, 0 error. Có kiểm thử cố định ca 27/10/2026 23:57–01:57: 23:55, 00:30 và 01:56 còn phục vụ; 02:00 hết hạn; đồng thời kiểm tra ca cùng ngày.
- Không chạy SQL, migration, seed hoặc integration test có ghi dữ liệu database thật.

## M3-15 — Đồng bộ bàn khả dụng với lượt đang phục vụ

### A. Thay đổi mới

- Xác định nguyên nhân lệch quy tắc: danh sách bàn/best-fit trước đây chỉ loại trừ lượt `SEATED` nếu khung giờ lịch ban đầu chồng lấn, trong khi bước nhận khách chặn mọi lượt `SEATED` khác trên cùng bàn. Khi nhận khách sớm, bàn có thể bị hiển thị khả dụng nhưng bị từ chối ở bước nhận khách.
- Chuẩn hóa tập bàn không khả dụng ở `DatBanRepository`: ngoài xung đột lịch `CONFIRMED`/`SEATED` theo thời gian, luôn thêm mọi bàn có lượt `SEATED` chưa được kết thúc hợp lệ. Danh sách bàn, tự gán và đổi bàn dùng chung helper hiện có nên nhận cùng kết quả.
- Giao diện quản lý bàn làm mới danh sách theo ngày, giờ bắt đầu và số khách trong form. Nếu bàn đã chọn không còn trong kết quả mới, không thể tạo đặt bàn; nhân viên được thông báo tiếng Việt và phải chọn lại bàn. Bộ làm mới tự động không ghi đè danh sách đang được kiểm tra theo form.
- Không tự động kết thúc hoặc thay đổi dữ liệu của lượt `SEATED`; lượt này tiếp tục chặn bàn cho tới khi nhân viên kết thúc đúng quy trình. Quy tắc qua nửa đêm và nhận khách sớm của M3-14 được giữ nguyên.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/repository/DatBanRepository.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/BanAnServiceImplTest.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`.
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.

### C. Kiểm chứng

- `BanAnServiceImplTest`, `DatBanServiceImplTest` và `DonMonServiceImplTest`: PASS — 35 test, 0 failure, 0 error. Có kiểm thử danh sách bàn loại trừ bàn đã có lượt đang phục vụ; best-fit vẫn bỏ qua bàn đó và dùng bàn kế tiếp.
- ESLint, TypeScript và `npm run build`: PASS; Vite chỉ cảnh báo bundle chính lớn hơn 500 kB.
- Không chạy SQL, migration, seed hoặc integration test có ghi dữ liệu database thật.

## M3-16 — Hóa đơn F&B qua ngày và bộ lọc ngày

### A. Thay đổi mới

- Sửa nguyên nhân hóa đơn phiên bàn biến mất qua ngày: API `GET /api/dat-ban/staff` trước đây thay ngày trống bằng ngày hiện tại. Khi trang Thanh toán F&B gọi API không truyền ngày, chỉ các phiên của hôm nay được trả về.
- API nhân viên hiện hỗ trợ `startDate` và `endDate` tùy chọn, đồng thời giữ tương thích `reservationDate` cũ. Không truyền ngày sẽ không tự giới hạn vào hôm nay; khoảng ngày sai trả lỗi tiếng Việt.
- Trang Thanh toán F&B có bộ lọc ngày bắt đầu/kết thúc và nút xóa lọc. Phiên bàn lọc theo `reservationDate`, là trường ngày đang dùng để xác định một hóa đơn phiên bàn; Room Service lọc theo `orderedAt`, là thời điểm tạo đơn thực tế.
- Hóa đơn phiên bàn tiếp tục nhóm toàn bộ KOT theo `datBanId`; không tách hóa đơn, không đổi tổng tiền hay trạng thái chỉ vì KOT/phiên kéo qua nửa đêm.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/controller/DatBanController.java`.
- `05_Development/backend/src/main/java/com/dev/backend/repository/DatBanRepository.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/DatBanService.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`.
- `05_Development/frontend/src/services/restaurantService.ts`.
- `05_Development/frontend/src/page/admin/RestaurantBillingPage.tsx`.

### C. Kiểm chứng

- `DatBanServiceImplTest`, `DonMonServiceImplTest` và `HoaDonPhienBanServiceImplTest`: PASS — 47 test, 0 failure, 0 error.
- ESLint, TypeScript và `npm run build`: PASS; Vite chỉ cảnh báo bundle chính lớn hơn 500 kB.
- Không chạy SQL, migration, seed hoặc integration test có ghi dữ liệu database thật.

## M3-17 — Một bộ lọc ngày Thanh toán F&B

- Thay cặp ngày bắt đầu/kết thúc bằng một trường `Ngày` và nút `Xóa lọc` trên Thanh toán F&B.
- Khi chọn ngày, phiên bàn dùng lại `reservationDate`; Room Service đối chiếu ngày `orderedAt`. Không chọn ngày vẫn tải dữ liệu nhiều ngày theo điều kiện trạng thái hiện có.
- Không sửa backend, cơ chế thanh toán, KOT hoặc dữ liệu hóa đơn.

## M3-18 — Giới hạn nhận khách sớm 30 phút

- Backend chỉ cho phép `CONFIRMED` chuyển sang `SEATED` từ 30 phút trước giờ bắt đầu đến trước giờ kết thúc thực tế; dùng `LocalDateTime` và cộng ngày kết thúc khi ca qua nửa đêm.
- Giao diện giữ nút và popup nhận khách như trước; backend vẫn là nơi xác minh cuối cùng và hiển thị lỗi khi thao tác ngoài khung. Sau khi nhận hợp lệ, luồng gọi KOT giữ nguyên.
- Bổ sung kiểm thử thời điểm cố định cho ca 23:57–01:57 qua nửa đêm.

## M3-19 — Phân trang và lọc khu vực tab Bàn ăn

- Tab **Bàn ăn** trong trang Quản lý nhà hàng bổ sung tìm kiếm theo số bàn, lọc khu vực và phân trang phía frontend cố định 10 bàn mỗi trang.
- Danh sách khu vực được tạo động từ `GET /api/ban-an/admin`, bao gồm cả bàn tạm tắt, đồng thời loại bỏ tên rỗng và trùng không phân biệt hoa thường. Không dùng API khu vực công khai vì API này chỉ trả khu vực của bàn đang hoạt động.
- Tìm kiếm, khu vực và phân trang dùng cùng một tập dữ liệu; đổi từ khóa, khu vực hoặc số bàn/trang đều trở về trang đầu. Dữ liệu được sắp xếp ổn định theo khu vực rồi số bàn.
- Sau thêm, sửa, bật/tắt hoặc xóa bàn, danh sách quản trị được tải lại; trang hiện tại tự co về trang hợp lệ nếu số kết quả giảm.
- Không sửa backend, API, SQL, migration, seed, logic bàn khả dụng, best-fit, KOT, Room Service hoặc thanh toán.

## M3-20 — Autocomplete Room Service và lý do hủy KOT

- Form tạo Room Service chỉ hiển thị ô tìm số phòng khi mở. `GET /api/don-mon/room-service/stays` vẫn là nguồn dữ liệu duy nhất; giao diện chỉ mở danh sách gợi ý sau khi có từ khóa, lọc không phân biệt hoa thường, đóng khi chọn phòng hoặc nhấp ra ngoài và không hiển thị lại danh sách cố định trong form.
- Hủy KOT từ trạng thái `PENDING` mở modal yêu cầu lý do. Backend trim và từ chối lý do rỗng; chỉ khi hợp lệ mới chuyển sang `CANCELLED`.
- Không thay đổi database: lý do được nối vào `don_mon.note` theo mẫu `Lý do hủy: ...`, giữ nguyên ghi chú trước đó (bao gồm `Giao phòng ...`). Backend từ chối nếu note sau khi nối vượt giới hạn thực tế 300 ký tự; cập nhật note, trạng thái và lịch sử trạng thái cùng transaction.
- Chi tiết KOT tách riêng phần lý do hủy khỏi ghi chú đơn để nhân viên đọc rõ; các KOT hủy cũ không có tiền tố vẫn hiển thị note như trước.
- Không sửa SQL, migration, seed, xác minh phòng M3-12, folio, thanh toán hoặc các trạng thái KOT khác.

## M3-FINAL-QA — Kiểm thử hồi quy an toàn trước nghiệm thu

### A. Phạm vi và kết quả đã thực hiện

- Chạy unit/contract test không kết nối MySQL thật: `BanAnServiceImplTest`, `DatBanServiceImplTest`, `DonMonServiceImplTest`, `HoaDonPhienBanServiceImplTest`, `DatBanControllerContractTest`, `RateLimitFilterDatBanTest`.
- Kết quả: PASS 56/56, 0 failure, 0 error, 0 skipped. Phủ đặt bàn/best-fit/đổi bàn/nhận khách sớm, KOT DINE_IN và Room Service, hủy KOT, My Dining, hóa đơn phiên bàn, quyền endpoint nhân viên và rate limit public booking.
- Cập nhật hai fixture nhận khách để dùng thời điểm hiện hành trong cửa sổ 30 phút; fixture cũ đặt lịch vào ngày mai nên kiểm thử sai điều kiện M3-18. Cập nhật contract test theo chữ ký mới của API staff có `startDate` và `endDate`.
- ESLint theo các file frontend Module 3 đã thay đổi: PASS. Chưa ghi PASS cho full build vì lệnh build không trả kết quả kết thúc xác nhận được trong phiên QA này.

### B. Lỗi/rủi ro phát hiện

- `M3-QA-001` — High: `DatBanServiceImpl` dùng `LocalDateTime.now()` không chỉ định múi giờ tại `validateRequest`, `isNoShowWindowReached` và khi nhận khách; trong khi Module 3 yêu cầu `Asia/Ho_Chi_Minh` và `DonMonServiceImpl` đã dùng zone này. Nếu JVM chạy UTC hoặc zone khác, kiểm tra quá khứ/cửa sổ nhận khách/no-show có thể lệch đến 7 giờ. Phương án sửa tối thiểu: inject `Clock` cấu hình `Asia/Ho_Chi_Minh` rồi dùng nhất quán, đồng thời bổ sung test UTC/Asia cố định. Không sửa production code trong đợt QA.

### C. Giới hạn còn lại

- Không chạy `DatBanRepositoryIntegrationTest`: test này đọc `.env` và ghi dữ liệu vào datasource MySQL, chưa xác minh được là database test độc lập/an toàn.
- Chưa có bằng chứng database thật cho pessimistic lock, rollback, hai request đặt/nhận/đổi bàn đồng thời, hoặc hai request thanh toán đồng thời.
- SSE reconnect, timeout/network error, IDOR qua API runtime, responsive browser/mobile và các lỗi HTTP thực tế chưa được browser/integration test xác minh.
- Không chạy SQL, migration, seed, hoặc test có nguy cơ ghi vào database thật; không sửa production code hay folio/checkout.

## M3-DEMO-QA — Rà soát phục vụ demo đồ án

### A. Kết quả rà soát

- Phân loại lại `M3-QA-001`: không phải lỗi trong bối cảnh demo. `DatBanServiceImpl` gọi thời gian hiện tại tại mỗi thao tác, không cache hay hardcode, nên phản ánh đồng hồ và múi giờ thực tế của máy chạy backend sau khi người demo thay đổi giờ hệ thống. Không inject `Clock` cố định và không sửa production code.
- Điều kiện thời gian của frontend dùng đồng hồ máy người dùng; khi frontend và backend chạy cùng máy demo, ngày/giờ mặc định và kiểm tra nghiệp vụ đồng nhất. Nếu chạy trên hai máy khác nhau, cần đồng bộ ngày giờ và múi giờ trước demo.
- Xác nhận lại các luồng tự động có dữ liệu mock: đặt bàn/best-fit/đổi bàn/nhận khách sớm, KOT tại bàn và Room Service, hủy KOT, My Dining, hóa đơn phiên bàn, phân quyền endpoint nhân viên và rate limit đặt bàn công khai.

### B. Kiểm chứng

- `BanAnServiceImplTest`, `DatBanServiceImplTest`, `DonMonServiceImplTest`, `HoaDonPhienBanServiceImplTest`, `DatBanControllerContractTest`, `RateLimitFilterDatBanTest`: PASS — 56 test, 0 failure, 0 error, 0 skipped.
- ESLint các file frontend Module 3 đã thay đổi: PASS.
- TypeScript `tsc -b`: PASS.
- Production build Vite: PASS; chỉ còn cảnh báo bundle chính sau minify lớn hơn 500 kB.
- Không chạy SQL, migration, seed, test ghi dữ liệu MySQL thật, không đổi đồng hồ Windows và không sửa production code.

### C. Chuẩn bị và giới hạn demo

- Cần chuẩn bị dữ liệu: ít nhất một bàn hoạt động theo từng sức chứa/khu vực, món còn bán, tài khoản FNB staff, một booking `CHECKED_IN` có phòng thực tế để Room Service, và một phiên `SEATED` có KOT để demo Kitchen/Billing.
- SSE reconnect, responsive browser, database concurrency/pessimistic lock và luồng thanh toán với cổng thực chưa được xác minh runtime; không chặn các demo giao diện/chức năng đơn luồng đã có dữ liệu chuẩn bị.

## M3-21 — Thanh toán trước khi kết thúc bàn, lọc khu vực và lọc ngày KOT

### A. Thay đổi mới

- Một lượt `SEATED` chỉ được chuyển sang `COMPLETED` khi hóa đơn phiên bàn có trạng thái `PAID` hoặc `CHARGED_TO_ROOM`. Backend xác minh trong cùng luồng khóa lượt đặt bàn; phiên không có KOT hoặc có số tiền bằng 0 vẫn là `UNPAID` và bị từ chối kết thúc.
- Ghi nhận thu tiền mặt/thẻ, ghi nợ phòng và xác nhận chuyển khoản không còn tự động kết thúc bàn. Các thao tác này chỉ cập nhật trạng thái hóa đơn; nhân viên hoàn thành bàn bằng thao tác riêng sau khi tất toán.
- Popup **Quản lý bàn** chỉ lọc theo khu vực trên tập bàn khả dụng do backend trả về cho ngày, giờ và số khách đang chọn. Đổi khu vực không tạo lại dữ liệu hay nới lỏng điều kiện khả dụng.
- Bếp có một trường `Ngày` và nút `Xóa lọc`. API Kitchen nhận `orderedDate` và lọc `orderedAt` từ đầu ngày đến trước đầu ngày kế tiếp theo thời gian Việt Nam; lọc được thực hiện cùng truy vấn phân trang. Làm mới SSE giữ nguyên ngày, trạng thái, loại đơn và từ khóa đang lọc.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/controller/DonMonController.java`.
- `05_Development/backend/src/main/java/com/dev/backend/repository/DonMonRepository.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/DonMonService.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/HoaDonPhienBanService.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DonMonServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/HoaDonPhienBanServiceImpl.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/HoaDonPhienBanServiceImplTest.java`.
- `05_Development/frontend/src/page/admin/KitchenDashboard.tsx`.
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.
- `05_Development/frontend/src/services/restaurantService.ts`.

### C. Kiểm chứng

- `DatBanServiceImplTest`, `DonMonServiceImplTest` và `HoaDonPhienBanServiceImplTest`: PASS — 54 test, 0 failure, 0 error.
- Không chạy SQL, migration, seed hoặc integration test có ghi dữ liệu database thật.

## M3-22 — Khóa gọi thêm món sau thanh toán và hoàn thành bàn 0 đồng

### A. Thay đổi mới

- `placeOrder` khóa phiên bàn `DINE_IN` bằng `datBanId` rồi dùng chung trạng thái hóa đơn phiên bàn. Khi trạng thái là `PAID` hoặc `CHARGED_TO_ROOM`, API từ chối trước khi tạo KOT với thông báo `Phiên bàn đã thanh toán, không thể gọi thêm món.` Room Service không dùng quy tắc này.
- Điều kiện `SEATED → COMPLETED` dùng cùng snapshot hóa đơn: cho phép nếu đã tất toán hoặc tổng KOT hợp lệ bằng 0. Vì KOT hủy bị loại khỏi snapshot, phiên chưa có KOT, chỉ có KOT hủy hoặc KOT hợp lệ 0 đồng được hoàn thành trực tiếp mà không tạo hóa đơn/giao dịch thanh toán 0 đồng.
- Trang Quản lý đặt bàn truy vấn trạng thái hóa đơn của các phiên đang phục vụ theo chu kỳ 30 giây, không tải lại toàn bộ trang. Nút **Gọi món** và modal gọi món bị khóa ngay khi nhận được `PAID` hoặc `CHARGED_TO_ROOM`; backend vẫn là lớp bảo vệ cuối cùng.
- Thanh toán thành công vẫn không tự động chuyển phiên sang `COMPLETED`; nhân viên chủ động bấm **Hoàn thành** sau đó.

### B. File đã sửa

- `05_Development/backend/src/main/java/com/dev/backend/service/HoaDonPhienBanService.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/HoaDonPhienBanServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DatBanServiceImpl.java`.
- `05_Development/backend/src/main/java/com/dev/backend/service/impl/DonMonServiceImpl.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DatBanServiceImplTest.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/DonMonServiceImplTest.java`.
- `05_Development/backend/src/test/java/com/dev/backend/service/impl/HoaDonPhienBanServiceImplTest.java`.
- `05_Development/frontend/src/page/admin/ReservationBoard.tsx`.
- `05_Development/frontend/src/components/restaurant/MenuOrderPanel.tsx`.

### C. Kiểm chứng

- `DatBanServiceImplTest`, `DonMonServiceImplTest` và `HoaDonPhienBanServiceImplTest`: PASS — 58 test, 0 failure, 0 error.
- ESLint, TypeScript và production build: PASS; Vite chỉ cảnh báo bundle sau minify lớn hơn 500 kB.
- Không chạy SQL, migration, seed hoặc integration test có ghi dữ liệu database thật.

## M3-23 — Xóa bộ lọc ngày trên Điều phối Bếp

- Xóa trường `Ngày`, nút xóa lọc ngày, state `orderedDate` và mọi tham số ngày khi `KitchenDashboard` tải hoặc làm mới danh sách KOT.
- Giữ nguyên API backend có tham số ngày tùy chọn để tương thích ngược; Kitchen Dashboard không truyền tham số này nên KOT các ngày trước vẫn theo bộ lọc trạng thái, loại đơn, tìm kiếm và phân trang hiện có.
- Hàng điều khiển chỉ còn tìm kiếm, dropdown trạng thái, dropdown loại đơn và các nút tạo Room Service/làm mới, tránh khoảng trống và tràn ngang do bộ lọc ngày.
- Không sửa Room Service, hủy KOT, SSE, API, SQL hoặc bộ lọc ngày trên Thanh toán F&B.

### Kiểm chứng

- ESLint, TypeScript và production build: PASS; Vite chỉ cảnh báo bundle sau minify lớn hơn 500 kB.
- Không chạy backend test vì không sửa backend; không chạy SQL, migration, seed hoặc integration test ghi dữ liệu database thật.

## M3-24 — Chuẩn hóa số điện thoại form đặt bàn

- Đồng bộ validation số điện thoại cho đặt bàn phía khách, màn nhân viên và backend: chỉ chấp nhận chuỗi gồm đúng 10 hoặc 11 chữ số; không nhận dấu `+`, khoảng trắng, ngoặc, dấu chấm hoặc dấu gạch nối.
- Giới hạn input của hai form ở 11 ký tự và dùng bàn phím số trên thiết bị di động.
- Cập nhật Bean Validation của `DatBanRequest` và validation dự phòng trong `DatBanServiceImpl` để API vẫn chặn dữ liệu sai khi bỏ qua frontend.
- Bổ sung test backend xác nhận chấp nhận 10/11 chữ số và từ chối số quá ngắn, quá dài hoặc có ký tự định dạng.
- Không sửa database, schema, migration, API contract hoặc file ngoài Module 3.

### Kiểm chứng

- `mvnw.cmd -Dtest=DatBanServiceImplTest test`: PASS — 22 test, 0 failure, 0 error.
- `npx eslint src/validations/restaurantReservation.validation.ts src/components/restaurant/TableReservationPanel.tsx src/page/admin/ReservationBoard.tsx`: PASS.
- `git diff --check`: PASS — không có lỗi whitespace.

## M3-26 — Xác minh khách lưu trú cho Room Service và ghi nợ phòng

- Sau khi nhân viên chọn phòng giao Room Service, hiển thị số phòng, người liên hệ đơn lưu trú, SĐT đã che, mã đặt phòng và ngày trả dự kiến để đối chiếu với khách.
- Popup xác nhận ghi nợ của đơn Room Service hiển thị cùng thông tin xác minh và tổng tiền trước khi ghi vào folio.
- Chỉ mở rộng khối UC11/Room Service trong `DatPhongRepository`: projection Room Service và query riêng lấy lại thông tin xác minh của KOT theo lượt lưu trú. Không thay đổi projection `Module3BookingInfo` dùng chung, schema, luồng đặt phòng hoặc popup “Gộp vào folio” của hóa đơn tại bàn.
- SĐT chỉ được trả về API dưới dạng đã che.

### Kiểm chứng

- `mvnw.cmd clean -Dtest=DonMonServiceImplTest test`: PASS — 19 test, 0 failure, 0 error.
- `npx eslint src/components/restaurant/MenuOrderPanel.tsx src/page/admin/RestaurantBillingPage.tsx src/types/restaurant.interface.ts`: PASS.
- `npx tsc -b --pretty false`: PASS.
- `mvnw.cmd test`: FAIL ở 11 test có sẵn ngoài phạm vi M3 (đặt phòng, tour và folio); test `DatBanServiceImplTest` đạt.

## M3-25 — Không gửi email đặt bàn vào tài khoản nhân viên

- Đơn đặt bàn do FNB_STAFF/MANAGER/ADMIN tạo hộ không còn gắn `dat_ban.nguoi_dung_id` với tài khoản nhân viên đang đăng nhập.
- Giữ nguyên email xác nhận khi nhân viên nhập `contactEmail` của khách; nếu bỏ trống, dịch vụ email không có người nhận và tự bỏ qua gửi thư, thay vì dùng email nhân viên làm dự phòng.
- Đơn khách tự đặt vẫn gắn với tài khoản khách để giữ nguyên luồng email dự phòng và mục “Đặt chỗ của tôi”.
- Bổ sung test hồi quy xác nhận đơn tạo hộ không lưu nhân viên là chủ đơn và không có email liên hệ khi trường này để trống.

### Kiểm chứng

- `mvnw.cmd -Dtest=DatBanServiceImplTest test`: PASS — 22 test, 0 failure, 0 error.
- `git diff --check`: PASS — không có lỗi whitespace.
