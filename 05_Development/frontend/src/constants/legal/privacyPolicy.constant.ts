import type { LegalDocument } from "@/types/legal.interface";
import { HOTLINE, RESORT_NAME } from "@/constants/system.constant";

/**
 * Chính sách bảo mật thông tin khách hàng — biên soạn theo mẫu của Vinpearl
 * (https://vinpearl.com/vi/chinh-sach-bao-mat-thong-tin), đã điều chỉnh cho PhucNguyen Resort.
 */
export const PRIVACY_POLICY: LegalDocument = {
  title: "Chính sách bảo mật thông tin khách hàng",
  updatedAt: "20/10/2026",
  intro: [
    `${RESORT_NAME} "PhucNguyen", "chúng tôi" tôn trọng và cam kết bảo vệ thông tin cá nhân của Khách hàng khi truy cập Trang Web và sử dụng các dịch vụ lưu trú, ẩm thực, tour trải nghiệm của chúng tôi. Chính sách này giải thích PhucNguyen thu thập những thông tin nào, sử dụng vào mục đích gì, lưu trữ trong bao lâu và Khách hàng có những quyền gì đối với dữ liệu của mình.`,
    "Chính sách được xây dựng phù hợp với quy định pháp luật Việt Nam về bảo vệ dữ liệu cá nhân và Luật Cư trú.",
  ],
  sections: [
    {
      id: "muc-dich-pham-vi",
      title: "1. Mục đích và phạm vi thu thập thông tin",
      blocks: [
        { type: "p", text: "Thông tin thu thập từ Khách hàng:" },
        {
          type: "list",
          items: [
            "Thông tin định danh, chẳng hạn như họ tên, giới tính, hình ảnh cá nhân và ngày tháng năm sinh;",
            "Thông tin liên lạc, chẳng hạn như địa chỉ xuất hóa đơn, địa chỉ thư điện tử và số điện thoại;",
            "Thông tin tài khoản, chẳng hạn như chi tiết tài khoản ngân hàng, thông tin thẻ và thông tin thanh toán (những dữ liệu này có thể được thu thập trực tiếp bởi bên thứ ba cung cấp dịch vụ thanh toán);",
            "Thông tin giao dịch, chẳng hạn như thông tin về đặt phòng, đặt tour, đặt bàn, gọi món, thanh toán và các thông tin khác của Dịch Vụ liên quan đến Khách hàng;",
            "Thông tin kỹ thuật, chẳng hạn như địa chỉ giao thức Internet (IP), dữ liệu đăng nhập, loại và phiên bản trình duyệt, cài đặt múi giờ và địa điểm, hệ điều hành, mã định danh thiết bị và các thông tin khác trên thiết bị mà Khách hàng sử dụng để truy cập Trang Web;",
            "Thông tin trong hồ sơ, chẳng hạn như tên đăng nhập và mật khẩu (được lưu ở dạng mã hóa), lịch sử đặt dịch vụ, sở thích, lựa chọn ưu tiên, đánh giá và phản hồi khảo sát của Khách hàng;",
            "Thông tin sử dụng, chẳng hạn như cách thức Khách hàng sử dụng dịch vụ trên Trang Web bao gồm thời gian truy cập, các mục được tìm kiếm, số lần và ngày truy cập và các số liệu thống kê tương tự;",
            "Thông tin tiếp thị và truyền thông, chẳng hạn như lựa chọn của Khách hàng khi tiếp nhận thông tin tiếp thị, lịch sử trao đổi qua thư điện tử, tin nhắn và cuộc gọi với PhucNguyen;",
            "Thông tin lưu trú: PhucNguyen yêu cầu Khách hàng cung cấp giấy tờ tùy thân (căn cước công dân, hộ chiếu, thị thực…) khi nhận phòng để thực hiện khai báo lưu trú theo Luật Cư trú. Số giấy tờ được che/mã hóa khi lưu trữ và chỉ nhân viên có thẩm quyền mới được truy cập.",
          ],
        },
        {
          type: "p",
          text: "Thành viên tự chịu trách nhiệm về bảo mật và lưu giữ mọi hoạt động sử dụng dịch vụ dưới tên đăng ký, mật khẩu và hộp thư điện tử của mình. Thành viên có trách nhiệm thông báo kịp thời cho PhucNguyen về những hành vi sử dụng trái phép, lạm dụng, vi phạm bảo mật, lưu giữ tên đăng ký và mật khẩu của bên thứ ba để có biện pháp giải quyết phù hợp.",
        },
        {
          type: "p",
          text: "Khách hàng có trách nhiệm bảo vệ thông tin tài khoản của mình và không cung cấp bất kỳ thông tin nào liên quan đến tài khoản và mật khẩu truy cập trên các website khác ngoài Trang Web chính thức của PhucNguyen. PhucNguyen không chịu trách nhiệm về những vấn đề phát sinh khi Khách hàng truy cập từ các website giả mạo không phải là Trang Web chính thức.",
        },
      ],
    },
    {
      id: "pham-vi-su-dung",
      title: "2. Phạm vi sử dụng thông tin",
      blocks: [
        {
          type: "p",
          text: "PhucNguyen sử dụng thông tin Khách hàng cung cấp để:",
        },
        {
          type: "list",
          items: [
            "Cung cấp các dịch vụ lưu trú, ẩm thực, tour và dịch vụ bổ sung đến Khách hàng;",
            "Quản lý tài khoản của Khách hàng;",
            "Thực hiện khai báo lưu trú, tạm trú với cơ quan công an theo quy định pháp luật;",
            "Gửi các thông báo xác nhận đặt dịch vụ, thanh toán, nhắc lịch và các hoạt động trao đổi thông tin giữa Khách hàng và PhucNguyen;",
            "Ngăn ngừa các hoạt động phá hủy tài khoản của Khách hàng hoặc các hoạt động giả mạo Khách hàng;",
            "Trả lời các thắc mắc, phản hồi, khiếu nại hoặc tranh chấp của Khách hàng;",
            "Thống kê và nghiên cứu phục vụ báo cáo nội bộ, báo cáo theo yêu cầu pháp luật và/hoặc yêu cầu lưu trữ hồ sơ;",
            "Lưu trữ, lưu giữ trên máy chủ, sao lưu dữ liệu cá nhân của Khách hàng;",
            "Thực hiện các cuộc khảo sát; phân tích dữ liệu, giám sát và phân tích xu hướng sử dụng để cải tiến dịch vụ;",
            "Liên lạc và giải quyết với Khách hàng trong những trường hợp đặc biệt;",
            "Trong trường hợp có yêu cầu của pháp luật: PhucNguyen có trách nhiệm hợp tác cung cấp thông tin Khách hàng khi có yêu cầu từ cơ quan tư pháp bao gồm Viện kiểm sát, Tòa án, cơ quan công an điều tra liên quan đến hành vi vi phạm pháp luật của Khách hàng. Ngoài ra, không ai có quyền xâm phạm vào thông tin cá nhân của Khách hàng.",
          ],
        },
      ],
    },
    {
      id: "thoi-gian-luu-tru",
      title: "3. Thời gian lưu trữ thông tin",
      blocks: [
        {
          type: "p",
          text: "PhucNguyen chỉ lưu dữ liệu cá nhân trong thời gian cần thiết để cung cấp dịch vụ:",
        },
        {
          type: "list",
          items: [
            "Dữ liệu trên mỗi đơn đặt phòng / đặt tour (họ tên, email, số điện thoại người liên hệ, số giấy tờ tùy thân, ghi chú yêu cầu đặc biệt, danh sách người tham gia tour, thông tin người chuyển khoản) được tự động xóa 07 ngày sau khi đơn kết thúc — tức là khi trả phòng và quyết toán xong, khi tour hoàn tất, khi khách không đến hoặc khi đơn bị hủy. Quy định này áp dụng cho mọi khách, kể cả khách không có tài khoản và đơn đặt hộ người khác.",
            "Trường hợp đang có khiếu nại, tra soát giao dịch hoặc sự cố bảo hiểm liên quan tới một đơn, PhucNguyen có thể tạm hoãn việc xóa đơn đó cho tới khi giải quyết xong.",
            "Sau khi xóa, PhucNguyen chỉ giữ các thông tin không định danh được Khách hàng (mã đơn, ngày lưu trú, số khách, hạng phòng, số tiền, mã giao dịch) để phục vụ thống kê và chứng từ kế toán.",
            "Thông tin khai báo lưu trú được lưu theo Luật Cư trú và tự động xóa 30 ngày sau khi trả phòng, sau khi đã thông báo lưu trú với cơ quan công an. Ảnh giấy tờ tùy thân trong hồ sơ tài khoản cũng được xóa 30 ngày sau lần trả phòng gần nhất.",
            "Thông tin tài khoản (họ tên, email, số điện thoại đăng ký) được lưu cho đến khi Khách hàng yêu cầu xóa tài khoản (xem mục 5).",
          ],
        },
        {
          type: "p",
          text: "Trong thời gian lưu trữ, thông tin cá nhân của Khách hàng được bảo mật trên máy chủ của PhucNguyen. Các dữ liệu mà pháp luật bắt buộc phải lưu giữ (chứng từ kế toán, hóa đơn) được lưu trong thời hạn luật định và chỉ được sử dụng cho mục đích tuân thủ pháp luật.",
        },
      ],
    },
    {
      id: "tiep-can-thong-tin",
      title:
        "4. Những người hoặc tổ chức có thể được tiếp cận với thông tin Khách hàng",
      blocks: [
        {
          type: "p",
          text: "PhucNguyen không cung cấp thông tin Khách hàng cho bất kỳ bên thứ ba nào, trừ trường hợp phải thực hiện theo yêu cầu của cơ quan Nhà nước có thẩm quyền hoặc theo quy định của pháp luật, hoặc khi việc cung cấp thông tin đó là cần thiết để PhucNguyen cung cấp dịch vụ cho Khách hàng (ví dụ: cung cấp thông tin cần thiết cho đối tác thanh toán, đơn vị vận chuyển đưa đón), hoặc các trường hợp được nêu tại mục (*) dưới đây.",
        },
        {
          type: "p",
          text: "Ngoài các trường hợp nêu trên, PhucNguyen sẽ có thông báo cụ thể cho Khách hàng khi phải tiết lộ thông tin cho một bên thứ ba và chỉ tiết lộ khi được sự đồng ý của Khách hàng.",
        },
        {
          type: "p",
          text: "(*) PhucNguyen có thể chia sẻ thông tin Khách hàng cho các mục đích sau:",
        },
        {
          type: "list",
          items: [
            "Nghiên cứu thị trường và báo cáo phân tích: PhucNguyen có thể tổng hợp, phân tích thông tin chung của Khách hàng (ví dụ độ tuổi trung bình, khu vực địa lý); thông tin chi tiết sẽ được ẩn danh và chỉ dùng cho mục đích thống kê. Câu trả lời khảo sát mà Khách hàng cung cấp sẽ không được chuyển cho bất kỳ bên thứ ba nào.",
            "Trao đổi với các đối tác cung cấp dịch vụ cho Khách hàng: hướng dẫn viên, nhà cung cấp tour, đơn vị vận chuyển chỉ được tiếp cận những thông tin tối thiểu cần thiết để thực hiện dịch vụ Khách hàng đã đặt và phải tuân thủ nghiêm ngặt Chính sách này.",
            "Phòng chống gian lận: PhucNguyen có thể trao đổi thông tin với đối tác thanh toán cho mục đích chống gian lận và giảm rủi ro tín dụng.",
            "Sáp nhập hoặc chuyển giao: trong trường hợp PhucNguyen sáp nhập, được mua lại hoặc chuyển giao hoạt động kinh doanh, PhucNguyen sẽ yêu cầu bên nhận tuân thủ nghiêm ngặt Chính sách này.",
          ],
        },
      ],
    },
    {
      id: "quyen-cua-khach",
      title: "5. Phương thức tiếp cận và chỉnh sửa dữ liệu cá nhân",
      blocks: [
        {
          type: "p",
          text: "Thành viên có quyền tự kiểm tra, cập nhật, điều chỉnh hoặc hủy bỏ thông tin cá nhân của mình bằng cách:",
        },
        {
          type: "list",
          items: [
            "Đăng nhập và chỉnh sửa thông tin tại trang Hồ sơ cá nhân;",
            "Gửi yêu cầu xóa tài khoản và dữ liệu cá nhân tại trang Hồ sơ cá nhân, mục Quyền riêng tư — yêu cầu sẽ được bộ phận quản lý xem xét và phản hồi kết quả;",
            "Muốn xóa dữ liệu của một đơn sớm hơn thời hạn 07 ngày (kể cả khách không có tài khoản): liên hệ lễ tân, cung cấp mã đơn và giấy tờ tùy thân để xác minh;",
            `Hoặc liên hệ trực tiếp PhucNguyen qua email callcenter@phucnguyen-resort.vn hoặc hotline ${HOTLINE} để được hỗ trợ.`,
          ],
        },
      ],
    },
    {
      id: "khieu-nai",
      title: "6. Cơ chế tiếp nhận và giải quyết khiếu nại",
      blocks: [
        {
          type: "p",
          text: "Thành viên có quyền gửi khiếu nại về việc lộ thông tin cá nhân cho bên thứ ba đến Ban quản trị của PhucNguyen. Khi tiếp nhận những phản hồi này, PhucNguyen sẽ xác nhận lại thông tin, có trách nhiệm trả lời lý do và hướng dẫn Thành viên khôi phục và bảo mật lại thông tin.",
        },
      ],
    },
    {
      id: "lien-he",
      title: "7. Thông tin liên hệ",
      blocks: [
        {
          type: "list",
          items: [
            `Đơn vị thu thập và quản lý thông tin: ${RESORT_NAME}`,
            "Địa chỉ: Đường Võ Nguyên Giáp, P. Mỹ An, Q. Ngũ Hành Sơn, TP. Đà Nẵng, Việt Nam",
            "Email: callcenter@phucnguyen-resort.vn",
            `Hotline: ${HOTLINE}`,
          ],
        },
      ],
    },
  ],
};
