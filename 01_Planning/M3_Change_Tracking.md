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
