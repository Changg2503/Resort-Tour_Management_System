// Metadata cho báo cáo System Test (mẫu 03_Design/Report5_System_Tests.xlsx).
// Mỗi sheet = 1 luồng nghiệp vụ; mỗi test case = 1 test Playwright có tiêu đề bắt đầu bằng mã TC.
// Procedure / Expected Results được sinh tự động từ test.step ("<thao tác> -> <kết quả mong đợi>");
// chỉ khai báo `procedure` / `expected` ở đây cho test không chia step.

const SHEETS = [
  {
    sheet: 'AccountAccessFlow',
    spec: '01-account-access.spec.ts',
    module: 'M1 · Account Onboarding & Access Control',
    feature: 'Account Onboarding & Access Control (Đăng ký -> Xác thực email -> Đăng nhập theo vai trò -> Phân quyền)',
    requirement: 'Khách tự đăng ký tài khoản, kích hoạt qua link email (BR-BIZ-04), đăng nhập/đăng xuất bằng JWT + refresh cookie (BR-BIZ-03); khóa tạm khi sai mật khẩu 5 lần (BR-BIZ-02); Admin tạo tài khoản nhân viên với mật khẩu tạm bắt buộc đổi (UC03); phân quyền được kiểm tra ở cả route giao diện và API (BR-LEGAL-06).',
    description: 'Vòng đời truy cập hệ thống: đăng ký & kích hoạt, đăng nhập/đăng xuất, điều hướng theo vai trò, khóa tạm, tạo tài khoản nhân viên, kiểm soát truy cập UI + API.',
    precondition: 'Môi trường e2e đã khởi tạo từ golden dataset; tài khoản demo (mật khẩu 123456) cho ADMIN, RECEPTIONIST, FNB_STAFF, TOUR_GUIDE, GUEST; mail mode = log.',
  },
  {
    sheet: 'RoomBookingFlow',
    spec: '02-room-booking.spec.ts',
    module: 'M2 · Room Booking & Online Payment',
    feature: 'Room Booking & Online Payment (Tìm phòng -> Đặt -> QR SePay -> Xác nhận / Bỏ đơn -> Tra cứu)',
    requirement: 'Khách (có hoặc không có tài khoản) tìm hạng phòng trống theo ngày, đặt phòng, được giữ chỗ 8 phút với QR chuyển khoản (PAY-03); đơn chỉ CONFIRMED khi nhận đủ 100% (webhook SePay có API key); chống đặt vượt tồn kho (BR-BIZ-12), kiểm tra ngày hợp lệ (BR-BIZ-11); tra cứu đơn bằng mã + email (PAY-10); bỏ đơn trả lại tồn kho.',
    description: 'Luồng đặt phòng trực tuyến end-to-end từ trang "Phòng & Villa" tới thanh toán SePay, tra cứu đơn và các quy tắc tồn kho / thanh toán.',
    precondition: 'Có hạng phòng đang kinh doanh với tồn kho trong 60 ngày tới (golden dataset); backend e2e dùng SEPAY_WEBHOOK_API_KEY của môi trường test.',
  },
  {
    sheet: 'FrontDeskFlow',
    spec: '03-front-desk.spec.ts',
    module: 'M2/M5 · Front Desk & Guest Folio',
    feature: 'Front Desk & Guest Folio (Tra cứu đơn -> Thu tiền tại quầy -> Folio -> Quyết toán -> Check-out)',
    requirement: 'Lễ tân tra cứu/lọc đơn, xác nhận đã thu tiền tại quầy; Folio ghi nợ khách lưu trú; KHÔNG cho check-out khi Folio còn dư nợ — chặn ở cả giao diện và API (BR-BIZ-19); quyết toán đóng Folio rồi mới check-out (BR-DATA-08).',
    description: 'Nghiệp vụ quầy lễ tân với đơn đặt phòng và sổ Folio, tập trung vào quy tắc chặn check-out khi còn nợ.',
    precondition: 'Đăng nhập RECEPTIONIST (reception@phucnguyenresort.vn); dữ liệu demo BK-DEMO-004 đang CHECKED_IN với FOLIO-DEMO-002 còn nợ 645.000 ₫.',
  },
  {
    sheet: 'RestaurantFlow',
    spec: '04-restaurant.spec.ts',
    module: 'M3 · Restaurant Reservation & Kitchen (POS)',
    feature: 'Restaurant Reservation & Kitchen Flow (Đặt bàn -> Nhận khách -> Gọi món -> KOT real-time -> Phục vụ)',
    requirement: 'Khách đặt bàn online, hệ thống tự chọn bàn phù hợp và xác nhận ngay (slot 2 giờ); nhân viên chỉ nhận khách trong ±30 phút quanh giờ đặt; gọi món tại bàn tạo phiếu bếp (KOT); màn hình bếp nhận KOT mới qua SSE < 3 giây (BR-TECH-04); KOT đi qua Chờ chế biến -> Đang chế biến -> Đã phục vụ.',
    description: 'Luồng nhà hàng từ đặt bàn của khách tới điều phối bếp và phân quyền màn hình vận hành.',
    precondition: 'Đăng nhập FNB_STAFF (restaurant@phucnguyenresort.vn); có bàn hoạt động ở các khu vực và thực đơn mẫu (golden dataset). Đơn đặt bàn cho luồng gọi món được tạo với giờ bắt đầu = hiện tại + 5 phút.',
  },
  {
    sheet: 'TourFlow',
    spec: '05-tour.spec.ts',
    module: 'M4 · Tour Booking & Operation',
    feature: 'Tour Booking & Operation (Tìm tour -> Đặt 5 bước -> QR -> Xác nhận -> Quản trị / HDV)',
    requirement: 'Khách tìm/lọc tour, đặt tour qua wizard 5 bước (lịch đi, người đặt, người tham gia, xác nhận, thanh toán); số chỗ được giữ nguyên tử khi đặt (reserveSeats) và không cho vượt sức chứa; booking CONFIRMED khi SePay báo đủ tiền; quản trị xem/lọc booking; hướng dẫn viên xem lịch được phân công.',
    description: 'Luồng tour trải nghiệm từ trang khách tới màn hình quản trị và hướng dẫn viên.',
    precondition: 'Tour "Khám phá thành phố Đà Nẵng" (DANANG-CITY) có lịch khởi hành SCHEDULED, HDV Võ Minh Khôi (tourguide@phucnguyenresort.vn).',
  },
  {
    sheet: 'PrivacyFlow',
    spec: '06-privacy.spec.ts',
    module: 'M6 · Personal Data Erasure (NĐ 356/2025)',
    feature: 'Personal Data Erasure Flow (Khách gửi yêu cầu xóa -> Admin duyệt -> Ẩn danh hóa)',
    requirement: 'Theo Luật BVDLCN 91/2025/QH15 & NĐ 356/2025: khách có tài khoản gửi yêu cầu xóa tài khoản (xác nhận bằng mật khẩu); bị chặn khi còn đơn sắp tới; Admin duyệt trong 72 giờ (BR-LEGAL-03) -> ẩn danh hóa dữ liệu, thu hồi đồng ý, khóa tài khoản; có ghi audit (BR-LEGAL-05).',
    description: 'Quyền xóa dữ liệu cá nhân của khách và quy trình duyệt của quản trị viên.',
    precondition: 'Tài khoản test UC05 trong golden dataset: xoa.ok@ (có yêu cầu CHỜ DUYỆT), xoa.chan.phong@ (còn đơn phòng CONFIRMED sắp tới), xoa.tuchoi@ (yêu cầu cũ đã bị từ chối); Admin admin@phucnguyenresort.vn.',
  },
];

/** Bổ sung cho từng test case (precondition riêng; procedure/expected khi test không có step) */
const CASES = {
  'AUTH-FLOW-01': { precondition: 'Email chưa tồn tại trong hệ thống (sinh ngẫu nhiên mỗi lần chạy).' },
  'AUTH-FLOW-02': { precondition: 'Tài khoản demo giahan@ (GUEST), reception@ (RECEPTIONIST), admin@ (ADMIN).' },
  'AUTH-NEG-02': {
    precondition: 'Tài khoản vừa đăng ký nhưng CHƯA mở link xác thực email.',
    procedure: '1. Đăng ký tài khoản mới (không mở link xác thực).\n2. Mở /login, nhập email + mật khẩu đúng, bấm "Đăng nhập".',
    expected: 'Hiển thị cảnh báo "Tài khoản chưa xác thực email..." kèm nút "Gửi lại email xác thực"; vẫn ở trang /login, không cấp phiên.',
  },
  'AUTH-NEG-03': { precondition: 'Tài khoản khách đã kích hoạt, chưa có lần đăng nhập sai nào.' },
  'AUTH-FLOW-03': { precondition: 'Đăng nhập ADMIN; mail mode = log nên mật khẩu tạm hiển thị trên giao diện thay vì chỉ gửi email.' },
  'ROOM-FLOW-03': { precondition: 'Đăng nhập GUEST giahan@phucnguyen.vn.' },
  'ROOM-FLOW-04': { precondition: 'Một đơn phòng PENDING (tạo qua API) cho hạng Deluxe Garden View, ngày +30.' },
  'FD-FLOW-02': { precondition: 'Một đơn phòng PENDING mới (tạo qua API).' },
  'FD-FLOW-03': { precondition: 'FD-NEG-01 đã chạy (folio vẫn còn nợ 645.000 ₫).' },
  'FNB-NEG-02': {
    precondition: 'Một đơn đặt bàn CONFIRMED có giờ bắt đầu sau thời điểm hiện tại 3 giờ.',
    procedure: '1. FNB_STAFF mở "Quản lý đặt bàn", tìm đơn của khách.\n2. Bấm "Ngồi bàn" -> "Xác nhận nhận khách".',
    expected: 'Popup báo "Chỉ có thể nhận khách trong khoảng 30 phút trước hoặc sau giờ đặt bàn."; trạng thái đơn vẫn "Đã xác nhận".',
  },
  'FNB-FLOW-03': {
    precondition: 'Đơn đặt bàn đã SEATED; FNB_STAFF đang mở màn hình "Điều phối Bếp (KOT)".',
    procedure: '1. FNB_STAFF mở "Điều phối Bếp (KOT)" và giữ nguyên trang (không tải lại).\n2. Một phiếu gọi món mới được tạo cho bàn đang phục vụ (POST /api/don-mon).',
    expected: 'Phiếu KOT mới xuất hiện trên màn hình bếp trong vòng 3 giây mà không cần tải lại trang (SSE /api/don-mon/kitchen/stream).',
  },
  'FNB-SEC-01': {
    precondition: 'Đăng nhập GUEST giahan@phucnguyen.vn.',
    procedure: '1. Khách mở /admin/kitchen.\n2. Gọi GET /api/don-mon/kitchen bằng JWT của khách.\n3. Gọi GET /api/dat-ban/staff không kèm JWT.',
    expected: 'Bước 1: chuyển sang trang 403.\nBước 2: 403 Forbidden.\nBước 3: 401 Unauthorized.',
  },
  'TOUR-FLOW-03': { precondition: 'Một booking tour PENDING (tạo qua API); đăng nhập ADMIN.' },
  'TOUR-FLOW-04': {
    precondition: 'Đăng nhập TOUR_GUIDE tourguide@phucnguyenresort.vn; HDV được phân công lịch DANANG-CITY trong 30 ngày tới.',
    procedure: '1. HDV mở "Lịch tour được phân công".\n2. Bấm "30 ngày tới".',
    expected: 'Hiển thị các chuyến được phân công, có "Khám phá thành phố Đà Nẵng"; không hiện "Không có lịch trình".',
  },
  'PRIV-NEG-01': {
    procedure: '1. Đăng nhập xoa.chan.phong@, mở Hồ sơ -> "Quyền riêng tư & xóa dữ liệu".\n2. Bấm "Yêu cầu xóa dữ liệu", nhập đúng mật khẩu, bấm "Gửi yêu cầu xóa".',
    expected: 'API trả 409; giao diện báo còn đơn đặt chưa kết thúc; lịch sử vẫn "Bạn chưa gửi yêu cầu nào.".',
  },
  'PRIV-NEG-02': {
    precondition: 'Đăng nhập xoa.tuchoi@demo.phucnguyen.vn.',
    procedure: '1. Mở Hồ sơ -> "Quyền riêng tư & xóa dữ liệu" -> "Yêu cầu xóa dữ liệu".\n2. Nhập mật khẩu SAI, bấm "Gửi yêu cầu xóa".',
    expected: 'Yêu cầu bị từ chối (4xx), popup vẫn mở để nhập lại; không tạo yêu cầu mới.',
  },
};

module.exports = { SHEETS, CASES };
