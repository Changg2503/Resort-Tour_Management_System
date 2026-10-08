import type { LegalDocument } from '@/types/legal.interface';
import { RESORT_NAME } from '@/constants/system.constant';
import { CANCELLATION_FREE_HOURS, DEPOSIT_RATIO } from '@/constants/datPhong.constant';

/** Slot hiển thị danh mục hạng phòng lấy trực tiếp từ DB (xem page/TermsOfUse.tsx) */
export const ROOM_CATALOG_SLOT = 'room-catalog';

const DEPOSIT_PERCENT = Math.round(DEPOSIT_RATIO * 100);

/**
 * Điều khoản chung — biên soạn theo mẫu Điều khoản chung của Vinpearl
 * (https://vinpearl.com/vi/terms-of-use), đã điều chỉnh cho PhucNguyen Resort.
 */
export const TERMS_OF_USE: LegalDocument = {
  title: 'Điều khoản chung',
  updatedAt: '07/10/2026',
  intro: [
    `Điều Khoản Chung (“ĐKC”) này áp dụng cho các Khách và Đối Tác sử dụng hoặc đặt dịch vụ tại khu nghỉ dưỡng mang thương hiệu PhucNguyen và các cơ sở lưu trú khác thuộc quyền sở hữu, quản lý và/hoặc khai thác của PhucNguyen (nếu có) trong tương lai (“Khách Sạn”). Khách, Đối Tác và PhucNguyen được gọi riêng là “Bên” và gọi chung là “Các Bên”.`,
    `Khách/Đối Tác đồng ý và thừa nhận rằng bằng việc gửi cho PhucNguyen yêu cầu đặt phòng, yêu cầu sự kiện và/hoặc các dịch vụ bổ sung (gọi chung là “Yêu Cầu Dịch Vụ”) và được PhucNguyen xác nhận dịch vụ là Khách và Đối Tác đã đọc và chấp nhận ĐKC, Quy Định Chung (“QĐC”) và những thay đổi ĐKC, QĐC tại từng thời điểm được đăng tải trên Trang Web chính thức của ${RESORT_NAME} (“Trang Web”) cũng như các chính sách cung cấp dịch vụ, báo giá dịch vụ được PhucNguyen thông báo, cung cấp.`,
    `ĐKC là một phần không thể tách rời của hợp đồng, thỏa thuận cung cấp, sử dụng dịch vụ hoặc Yêu Cầu Dịch Vụ được xác nhận giữa PhucNguyen và Khách/Đối Tác (“Hợp Đồng”).`,
  ],
  sections: [
    {
      id: 'dinh-nghia',
      title: 'Điều 1. Định nghĩa',
      blocks: [
        {
          type: 'list',
          ordered: true,
          items: [
            `“PhucNguyen” có nghĩa là ${RESORT_NAME}, các đơn vị liên kết và các chi nhánh, văn phòng đại diện, địa điểm kinh doanh của PhucNguyen được thành lập tại từng thời điểm.`,
            '“Đối Tác” là đại lý du lịch/hãng lữ hành/doanh nghiệp/tổ chức, cá nhân giao kết Hợp Đồng với PhucNguyen.',
            '“Khách” là cá nhân sử dụng dịch vụ của PhucNguyen với mục đích tiêu dùng trực tiếp, không dùng để bán lại cho cá nhân, tổ chức khác.',
            '“A” được hiểu là Người lớn. “C” được hiểu là Trẻ em.',
            '“B2B” là giao dịch thương mại giữa Doanh nghiệp và Doanh nghiệp (không có sự tham gia của Khách hàng là cá nhân).',
            '“B2C” là các giao dịch thương mại diễn ra giữa Doanh nghiệp với Khách hàng là cá nhân.',
            '“Giá Công Bố” là giá phòng, giá dịch vụ được niêm yết tại Khách Sạn và tại Trang Web của PhucNguyen. Giá phòng có thể thay đổi từng ngày.',
            '“Giá Phòng Tĩnh – Static” là giá không thay đổi theo sự thay đổi của Giá Công Bố.',
            '“Giá Gói Phòng” là giá dành cho đêm nghỉ kèm theo các dịch vụ được liệt kê trong Gói Phòng tương ứng.',
            '“Gói Phòng” là tên gọi chung của các Yêu Cầu Đặt Phòng theo bảng dưới đây và/hoặc bất kỳ gói dịch vụ mới nào được PhucNguyen thông báo vào từng thời điểm.',
          ],
        },
        {
          type: 'table',
          head: ['STT', 'Gói phòng', 'Diễn giải', 'Mô tả'],
          rows: [
            ['1', 'RO', 'Room Only', 'Chỉ gồm đêm nghỉ'],
            ['2', 'BB', 'Bed & Breakfast', 'Gồm đêm nghỉ kèm theo 01 bữa ăn sáng'],
            ['3', 'HB', 'Half-board', 'Gồm đêm nghỉ kèm theo 02 bữa ăn: ăn sáng và ăn trưa hoặc ăn tối theo lựa chọn của Khách'],
            ['4', 'FB', 'Full-board', 'Gồm đêm nghỉ kèm theo 03 bữa ăn: ăn tối ngày đến, ăn sáng và trưa ngày trả phòng'],
          ],
        },
        {
          type: 'list',
          ordered: true,
          items: [
            '“Dịch Vụ” bao gồm dịch vụ lưu trú, ẩm thực, tour trải nghiệm, tiệc sự kiện, Voucher hoặc dịch vụ bổ sung khác mà PhucNguyen cung cấp tại từng thời điểm như vận chuyển, dịch vụ vui chơi giải trí…',
            '“Hạng Phòng” là các loại phòng/biệt thự PhucNguyen đang khai thác, kèm sức chứa tối đa, được liệt kê tại Phụ lục 01 và cập nhật trực tiếp từ hệ thống đặt phòng.',
            '“Khách Lẻ” là Khách hoặc nhóm Khách có số lượng đặt phòng tại Yêu Cầu Dịch Vụ tối đa 09 phòng/đêm hoặc 04 biệt thự/đêm.',
            '“Khách Đoàn” là 01 nhóm Khách có số lượng đặt phòng tại Yêu Cầu Đặt Phòng từ 10 phòng/đêm trở lên hoặc từ 05 biệt thự/đêm trở lên và/hoặc các dịch vụ (tiệc, sự kiện và các dịch vụ khác).',
            '“Đoàn Series” là Khách Đoàn được đặt hàng loạt ít nhất từ 03 đoàn trở lên theo lịch trình giống nhau.',
            '“Ngày Làm Việc” là ngày từ thứ 2 đến thứ 6 hàng tuần, trừ ngày nghỉ, ngày lễ theo quy định pháp luật.',
            '“No-Show” là trường hợp Khách không đến nhận phòng cho đến 23 giờ 59 phút ngày nhận phòng hoặc thời điểm khác trong thời gian lưu trú theo thông báo của Khách/Đối Tác. PhucNguyen sẽ trả phòng về quỹ phòng trống để bán sau thời hạn này mà không cần thông báo cho Khách/Đối Tác nếu Khách không có mặt và làm thủ tục nhận phòng.',
            '“QĐC” là các quy định mà Khách cần phải tuân thủ trong thời gian lưu trú và sử dụng Dịch Vụ tại Khách Sạn và có thể được sửa đổi, bổ sung theo quyết định của PhucNguyen tại từng thời điểm và đăng tải trên Trang Web.',
            '“Tổng Phí Dịch Vụ” bao gồm tổng Giá Gói Phòng cho toàn bộ thời gian lưu trú và các dịch vụ bổ sung khác ngoài các dịch vụ liệt kê trong Gói Phòng.',
            '“Voucher” là thẻ/phiếu mua Dịch Vụ trả tiền trước tồn tại dưới dạng vật lý hoặc dữ liệu điện tử do PhucNguyen phát hành để ghi nhận quyền sử dụng Gói Phòng cho người sở hữu Voucher. Việc sử dụng Voucher phải tuân thủ QĐC, ĐKC và quy định chi tiết tại mỗi Voucher.',
            '“Xác Nhận Dịch Vụ Khách Đoàn” là xác nhận của PhucNguyen về Yêu Cầu Dịch Vụ của Khách/Đối Tác về việc đặt dịch vụ lưu trú, tổ chức các sự kiện tại Khách Sạn, voucher hoặc dịch vụ bổ sung khác của Khách Đoàn.',
            '“Xác Nhận Dịch Vụ Khách Lẻ” là xác nhận của PhucNguyen về Yêu Cầu Dịch Vụ của Khách/Đối Tác về việc đặt dịch vụ lưu trú, voucher hoặc dịch vụ bổ sung khác của Khách Lẻ.',
          ],
        },
      ],
    },
    {
      id: 'voucher',
      title: 'Điều 2. Voucher',
      blocks: [
        {
          type: 'p',
          text: 'Trừ khi có thỏa thuận khác hoặc PhucNguyen có chính sách khác, Khách sử dụng Voucher phải tuân thủ các quy định tại ĐKC, QĐC, các điều kiện khác quy định trên Voucher và/hoặc chính sách cung cấp Dịch Vụ tương ứng với loại Voucher được PhucNguyen phát hành tại thời điểm mà Khách sử dụng. Voucher gốc phải được xuất trình và thu hồi tại thời điểm nhận phòng. Trong trường hợp không xuất trình được Voucher đủ điều kiện sử dụng thì Khách phải thanh toán trực tiếp theo Giá Công Bố tại thời điểm nhận phòng.',
        },
      ],
    },
    {
      id: 'nhan-tra-phong',
      title: 'Điều 3. Quy định nhận và trả phòng',
      blocks: [
        { type: 'p', text: '1. Thời gian nhận phòng và trả phòng. Trừ khi có thông báo và/hoặc xác nhận khác từ Khách Sạn, quy định về nhận và trả phòng được áp dụng như sau:' },
        {
          type: 'table',
          head: ['Hạng mục', 'Quy định', 'Ghi chú'],
          rows: [
            ['Thời gian nhận phòng', '14:00 giờ ngày Khách đến', ''],
            ['Thời gian trả phòng', 'Không quá 12:00 giờ trưa ngày trả phòng', ''],
            ['Phí nhận phòng sớm trước 6:00 giờ sáng', '100% Giá 1 đêm phòng', 'Tùy thuộc vào tình trạng phòng sẵn có và xác nhận đồng ý của PhucNguyen. Các khoản phí sẽ phải thanh toán ngay tại thời điểm PhucNguyen xác nhận.'],
            ['Phí nhận phòng sớm từ 6:00 giờ sáng đến 12:00 giờ trưa', '50% Giá Gói Phòng bao gồm bữa sáng', 'Các bữa ăn và dịch vụ khác (nếu có nhu cầu sử dụng) sẽ thanh toán theo Giá Công Bố tại Khách Sạn.'],
            ['Phí trả phòng muộn từ sau 12:00 giờ đến 18:00 giờ', '50% Giá Phòng không bao gồm bữa ăn & các dịch vụ khác', 'Các bữa ăn và dịch vụ phát sinh (nếu có nhu cầu sử dụng) sẽ thanh toán theo Giá Công Bố tại Khách Sạn.'],
            ['Phí trả phòng muộn sau 18:00 giờ', '100% Giá 1 đêm phòng', ''],
          ],
        },
        { type: 'p', text: 'Sau khi hoàn thành các thủ tục nhận phòng, Khách sẽ phải thanh toán tiền Giá Gói Phòng cho toàn bộ khoảng thời gian lưu trú như đã đăng ký với Khách Sạn, không phụ thuộc vào việc Khách trả phòng trước thời gian trả phòng.' },
        { type: 'p', text: '2. Các khoản phí nhận phòng sớm/trả phòng muộn nêu trên sẽ được tính theo (i) Giá Công Bố của PhucNguyen (bao gồm giá chương trình khuyến mại nếu đang áp dụng tại thời điểm thanh toán) khi Khách trực tiếp thanh toán cho PhucNguyen hoặc (ii) giá theo hợp đồng/thỏa thuận (bao gồm giá chương trình khuyến mại nếu đang áp dụng tại thời điểm thanh toán) giữa PhucNguyen và Đối Tác nếu Đối Tác là bên thanh toán.' },
        { type: 'p', text: '3. Khi làm thủ tục nhận phòng, PhucNguyen thu thập thông tin giấy tờ tùy thân của Khách để thực hiện khai báo lưu trú theo Luật Cư trú. Việc xử lý dữ liệu cá nhân của Khách tuân thủ Chính sách bảo mật thông tin khách hàng và quy định tại Điều 9.' },
      ],
    },
    {
      id: 'dat-phong',
      title: 'Điều 4. Chính sách đặt phòng',
      blocks: [
        {
          type: 'list',
          ordered: true,
          items: [
            'Tất cả các Yêu Cầu Dịch Vụ, Danh Sách Xếp Phòng của Khách/Đối Tác phải được gửi cho PhucNguyen qua Trang Web, email hoặc văn bản trước khi Khách làm thủ tục nhận phòng.',
            `Đặt cọc khi đặt phòng: Khách thanh toán trước ${DEPOSIT_PERCENT}% Tổng Phí Dịch Vụ lưu trú để giữ phòng. Yêu Cầu Dịch Vụ chỉ được xác nhận sau khi PhucNguyen nhận đủ tiền cọc.`,
            `Hủy đặt phòng: Khách hủy trước thời điểm nhận phòng tối thiểu ${CANCELLATION_FREE_HOURS} giờ được hoàn 100% tiền cọc. Hủy sau thời hạn này hoặc No-Show sẽ không được hoàn tiền cọc, trừ khi có thỏa thuận khác.`,
          ],
        },
        { type: 'p', text: '4. Trong trường hợp Đối Tác đặt biệt thự (Villa) cho 1 nhóm hoặc nhiều nhóm Khách khác nhau, Đối Tác phải đảm bảo:' },
        {
          type: 'list',
          items: [
            'a) Giá Gói Phòng dựa trên mặc định 02 người lớn trong 1 phòng khách sạn hoặc 01 phòng ngủ biệt thự nếu không được đề cập đến trong các Phụ lục liên quan đến giá phòng.',
            'b) Đối Tác cần thông báo đến toàn bộ Khách về việc: (i) Khách sẽ ở chung biệt thự với các khách hàng khác đặt phòng qua Đối Tác; (ii) Khách tự bảo quản tài sản cá nhân khi ở chung biệt thự với các khách hàng khác. Đối Tác chịu mọi trách nhiệm liên quan nếu phát sinh khiếu nại, tranh chấp.',
            'c) PhucNguyen được miễn trừ trách nhiệm trong việc giải quyết các mâu thuẫn/tranh chấp giữa các Khách ở chung biệt thự.',
          ],
        },
        { type: 'p', text: '5. Quy định về lưu trú: Số lượng Khách tối đa trên mỗi phòng/biệt thự được áp dụng theo sức chứa của từng Hạng Phòng tại Phụ lục 01. Áp dụng phụ thu trẻ em từ 4 tuổi đến dưới 12 tuổi và phụ thu người lớn đối với khách từ 12 tuổi khi vượt tiêu chuẩn. Mỗi phòng chỉ được đặt thêm tối đa 01 giường phụ tùy theo chính sách áp dụng của từng Hạng Phòng; không kê giường phụ trong biệt thự.' },
        { type: 'p', text: '6. Trường hợp đặc biệt: trong một số trường hợp đặc biệt (bao gồm nhưng không giới hạn: sự kiện bất khả kháng, hoạt động nâng cấp, sửa chữa Khách Sạn v.v...), PhucNguyen có quyền di dời Khách sang Hạng Phòng khác có tiêu chuẩn tương đương Hạng Phòng mà Khách/Đối Tác đã đặt và được PhucNguyen xác nhận.' },
        { type: 'p', text: '7. Thông tin cung cấp trước ngày đến. Để Khách nhận được chất lượng dịch vụ tốt nhất và đảm bảo an ninh cho Khách, Khách/Đối Tác cần cung cấp cho bộ phận đặt phòng của Khách Sạn:' },
        {
          type: 'list',
          items: [
            '(i) Danh sách tất cả các Khách (họ và tên, ngày tháng năm sinh, giới tính, căn cước công dân, số hộ chiếu, quốc tịch, bản sao thẻ tạm trú). Với Khách Lẻ, danh sách phải được gửi trong thời hạn kể từ ngày nhận được xác nhận đặt phòng nhưng không muộn hơn hạn hủy phòng không tính phí: mùa thấp điểm 7 ngày; mùa cao điểm 21 ngày; mùa đỉnh điểm lễ Tết tại thời điểm đặt phòng. Với Khách Đoàn: chi tiết theo hợp đồng khách đoàn.',
            '(ii) Thông tin chuyến bay và thời gian tới Khách Sạn dự kiến cần được cung cấp ít nhất 05 ngày trước ngày Khách đến trong trường hợp Khách yêu cầu dịch vụ đón, tiễn.',
            '(iii) Nếu Khách/Đối Tác không cung cấp danh sách đặt phòng đúng hạn, PhucNguyen có quyền hủy đặt phòng khỏi hệ thống, từ chối áp dụng giá ưu đãi theo Voucher, xác nhận Yêu Cầu Dịch Vụ, thỏa thuận, hợp đồng đã ký kết. Khi đó, PhucNguyen sẽ áp dụng Giá Công Bố vào ngày Khách làm thủ tục nhận phòng nếu còn phòng trống, và Đối Tác chịu hoàn toàn trách nhiệm giải quyết các khiếu nại của Khách phát sinh do việc cung cấp thông tin muộn.',
            '(iv) Nếu dịch vụ là Full-board thì trình tự các bữa ăn bao gồm: bữa tối vào ngày đến, bữa sáng, bữa trưa và các bữa tối vào các ngày tiếp theo cho tới bữa sáng và bữa trưa ngày Khách trả phòng. Nếu Khách muốn đổi bữa trưa ngày trả phòng thành bữa trưa ngày đến, Khách/Đối Tác phải thông báo ít nhất 05 ngày trước ngày đến; việc thay đổi chỉ áp dụng khi Khách nhận phòng trước 13:00 giờ ngày đến và trả phòng trước bữa trưa ngày trả phòng.',
            '(v) Các yêu cầu đặc biệt khác như phòng ở tầng cao, phòng liền kề… sẽ được cung cấp tùy thuộc vào khả năng sẵn có của Khách Sạn tại thời điểm nhận phòng.',
          ],
        },
        { type: 'p', text: '8. Thay đổi thông tin: Bất cứ sự thay đổi nào về thông tin bữa ăn, dịch vụ phát sinh so với Yêu Cầu Dịch Vụ ban đầu cần được gửi và được bộ phận đặt phòng xác nhận ít nhất 05 ngày trước ngày Khách nhận phòng. Nếu không được xác nhận trước, PhucNguyen có quyền áp dụng Giá Công Bố tại ngày nhận phòng; trường hợp có thêm Khách (bao gồm cả trẻ em) không có xác nhận trước, Khách/Đối Tác phải trả khoản phụ thu tương ứng theo Giá Công Bố. Nếu đặt phòng qua Đối Tác, Đối Tác trực tiếp thanh toán khoản phụ thu hoặc PhucNguyen có quyền khấu trừ vào bất cứ khoản thanh toán nào của Đối Tác.' },
        { type: 'p', text: '9. Thủ tục nhận phòng:' },
        {
          type: 'list',
          items: [
            'a) Khách cần xuất trình căn cước công dân hoặc hộ chiếu và/hoặc Giấy khai sinh đối với trẻ em khi làm thủ tục nhận phòng để phục vụ mục đích đăng ký và khai báo lưu trú. Trong trường hợp Khách không xuất trình được giấy khai sinh của trẻ em, Khách/Đối Tác đồng ý dùng chiều cao để xác định độ tuổi: dưới 1m — dưới 4 tuổi; 1m–1m40 — từ 4 đến dưới 12 tuổi; trên 1m40 — từ 12 tuổi.',
            'b) PhucNguyen cam kết không sử dụng/cung cấp thông tin, hình ảnh của Khách cho bên thứ ba vì mục đích khác, trừ trường hợp thực hiện theo yêu cầu của cơ quan nhà nước có thẩm quyền hoặc được sự đồng ý trước của Khách.',
            'c) Khách phải thực hiện đặt cọc tại thời điểm làm thủ tục nhận phòng để đảm bảo cho các dịch vụ phát sinh thêm và/hoặc các thiệt hại (nếu có) do Khách gây ra trong thời gian lưu trú: phòng khách sạn 1.000.000 VNĐ/phòng/đêm; biệt thự 3.000.000 VNĐ/villa/đêm. Khoản đặt cọc được hoàn trả tại thời điểm trả phòng nếu không phát sinh dịch vụ và/hoặc thiệt hại. PhucNguyen có quyền từ chối cung cấp Dịch Vụ nếu Khách không đặt cọc theo quy định.',
          ],
        },
        { type: 'p', text: '10. Dịch vụ đón, tiễn tại sân bay: thông tin chi tiết về loại xe, phí sử dụng, phí hủy được cung cấp trong xác nhận đặt phòng. Số hiệu và thời gian chuyến bay phải được cung cấp ít nhất 05 ngày trước ngày nhận phòng; mọi thay đổi hoặc hủy yêu cầu đón, tiễn cần thông báo chậm nhất 03 ngày (72 giờ) trước ngày nhận phòng, sau thời hạn này sẽ bị áp dụng phí hủy. Với xe tiễn miễn phí, Khách cần có mặt tại sảnh sớm 15 phút trước giờ khởi hành; trường hợp chậm trễ, Khách tự chịu chi phí vận chuyển ra sân bay.' },
      ],
    },
    {
      id: 'thanh-toan',
      title: 'Điều 5. Phương thức thanh toán',
      blocks: [
        {
          type: 'list',
          ordered: true,
          items: [
            'Khách/Đối Tác thanh toán qua cổng thanh toán trực tuyến (VNPay), chuyển khoản ngân hàng theo thông tin hiển thị khi đặt dịch vụ, thẻ ngân hàng hoặc tiền mặt tại quầy lễ tân, trừ khi có thỏa thuận khác bằng văn bản.',
            'Nội dung chuyển khoản: (i) Tên Khách/Đối Tác; (ii) Mã đặt phòng/Mã Yêu Cầu Sự Kiện; (iii) Loại thanh toán (đặt cọc, thanh toán…).',
            'PhucNguyen có quyền (i) thay đổi, bổ sung tài khoản nhận thanh toán; và/hoặc (ii) thay đổi, bổ sung quy trình thanh toán và thông báo trước cho Khách/Đối Tác bằng văn bản hoặc đăng tải trên Trang Web.',
          ],
        },
      ],
    },
    {
      id: 'sua-chua',
      title: 'Điều 6. Sửa chữa, cải tạo',
      blocks: [
        {
          type: 'list',
          ordered: true,
          items: [
            'PhucNguyen có quyền tiến hành sửa chữa, cải tạo hoặc nâng cấp/thực hiện các chương trình bảo dưỡng định kỳ nhằm duy trì điều kiện tốt nhất cho Khách Sạn, nhưng phải thông báo bằng email đến Đối Tác và/hoặc Khách trước khi bắt đầu các công trình nâng cấp lớn và kéo dài có thể ảnh hưởng đến sự hài lòng của Khách.',
            'PhucNguyen không chịu trách nhiệm với bất kỳ khiếu nại, yêu cầu đối với các tổn thất và/hoặc thiệt hại mà Đối Tác và/hoặc Khách gặp phải do cải tạo/nâng cấp sau khi đã thông báo trước.',
          ],
        },
      ],
    },
    {
      id: 'bat-kha-khang',
      title: 'Điều 7. Bất khả kháng',
      blocks: [
        { type: 'p', text: 'PhucNguyen, Khách hoặc Đối Tác sẽ không phải chịu trách nhiệm về việc chậm trễ, không thực hiện hợp đồng/thỏa thuận cung cấp và sử dụng dịch vụ (trừ nghĩa vụ thanh toán) hoặc các quyền và nghĩa vụ của mỗi Bên quy định tại ĐKC, QĐC nếu việc chậm trễ, không thực hiện đó có nguyên nhân là do sự kiện Bất Khả Kháng. Sự kiện Bất Khả Kháng bao gồm nhưng không hạn chế: bão lụt, động đất, chiến tranh, hỏa hoạn, sự thay đổi của chính sách, pháp luật của nhà nước hoặc các sự kiện khách quan khác. Với điều kiện:' },
        {
          type: 'list',
          items: [
            'Sự kiện đó hoàn toàn nằm ngoài sự kiểm soát hợp lý hoặc không do lỗi hoặc sơ suất của Bên bị ảnh hưởng, mặc dù Bên đó đã áp dụng mọi biện pháp cần thiết và trong khả năng cho phép để đề phòng, khắc phục hoặc giảm bớt thiệt hại;',
            'Trong thời hạn 03 ngày kể từ ngày xảy ra sự kiện Bất Khả Kháng, Bên bị ảnh hưởng phải thông báo bằng văn bản cho Bên kia, nêu chi tiết về sự kiện, các biện pháp đã tiến hành để đề phòng, khắc phục thiệt hại, kế hoạch khắc phục và biện pháp giải quyết;',
            'Trừ khi có ý kiến khác của PhucNguyen bằng văn bản, Khách hoặc Đối Tác vẫn phải thực hiện các nghĩa vụ của mình theo Hợp Đồng phù hợp với hoàn cảnh thực tế cho phép và tiến hành mọi biện pháp hợp lý để thực hiện các phần việc không bị sự kiện Bất Khả Kháng gây trở ngại.',
          ],
        },
      ],
    },
    {
      id: 'bao-mat',
      title: 'Điều 8. Bảo mật thông tin',
      blocks: [
        {
          type: 'list',
          ordered: true,
          items: [
            'Đối Tác và PhucNguyen cam kết rằng, trong thời gian hiệu lực của Hợp Đồng và sau khi Hợp Đồng chấm dứt, Bên được tiết lộ sẽ tuyệt đối bảo mật các thông tin mật (“Thông Tin Mật”) của Bên tiết lộ và không tiết lộ cho bất kỳ bên thứ ba nào, dù trực tiếp hay gián tiếp, khi không có sự đồng ý bằng văn bản của Bên tiết lộ. Thông Tin Mật bao gồm nhưng không giới hạn các điều khoản của Hợp Đồng, các thông tin, dữ liệu, văn bản được tạo ra hoặc được cung cấp để thực hiện Hợp Đồng, cũng như bí mật kinh doanh, bí mật công nghệ, bí quyết thương mại của Bên tiết lộ.',
            'Nghĩa vụ bảo mật được loại trừ nếu Thông Tin Mật: (a) đã được Bên tiết lộ phổ biến rộng rãi trong công chúng; (b) được cung cấp cho nhân viên, chuyên gia tư vấn tài chính, pháp lý hoặc nhà thầu của Bên được tiết lộ vì mục đích thực hiện Hợp Đồng, với điều kiện các đối tượng này tuân thủ quy định bảo mật; (c) nhận được từ một bên thứ ba độc lập mà không chịu nghĩa vụ bảo mật; hoặc (d) được yêu cầu tiết lộ bởi cơ quan có thẩm quyền hoặc tòa án có thẩm quyền.',
            'Bên được tiết lộ đồng ý rằng bất cứ vi phạm nào đối với nghĩa vụ bảo mật này có thể gây ra tổn hại không thể khôi phục với Bên tiết lộ; theo đó Bên tiết lộ có quyền yêu cầu Bên được tiết lộ bồi thường toàn bộ thiệt hại là một khoản tiền không thấp hơn Giá trị Hợp Đồng.',
          ],
        },
      ],
    },
    {
      id: 'du-lieu-ca-nhan',
      title: 'Điều 9. Dữ liệu cá nhân và hình ảnh của Khách',
      blocks: [
        {
          type: 'list',
          ordered: true,
          items: [
            'PhucNguyen thu thập và xử lý dữ liệu cá nhân của Khách (bao gồm thông tin giấy tờ tùy thân) để quản lý lưu trú, khai báo tạm trú theo quy định pháp luật và bảo đảm an ninh, an toàn cho Khách khi sử dụng dịch vụ.',
            'Thông tin giấy tờ tùy thân được lưu trữ ở dạng che/mã hóa và chỉ nhân viên có thẩm quyền mới được truy cập trong phạm vi công việc.',
            'Khách có quyền yêu cầu xem, chỉnh sửa hoặc xóa dữ liệu cá nhân của mình theo Chính sách bảo mật thông tin khách hàng, trừ trường hợp pháp luật yêu cầu lưu trữ.',
            'PhucNguyen cam kết dữ liệu và hình ảnh của Khách được bảo mật và chỉ sử dụng cho mục đích được nêu tại Điều khoản chung này.',
          ],
        },
      ],
    },
    {
      id: 'tranh-chap',
      title: 'Điều 10. Giải quyết tranh chấp',
      blocks: [
        { type: 'p', text: 'Các quy định tại ĐKC, QĐC được điều chỉnh bởi pháp luật Việt Nam. Tất cả các tranh chấp phát sinh liên quan đến việc yêu cầu, sử dụng Dịch Vụ của Khách/Đối Tác theo Hợp Đồng và ĐKC, QĐC sẽ được cố gắng giải quyết thông qua thương lượng. Trường hợp thương lượng không thành công trong vòng 30 ngày kể từ ngày phát sinh tranh chấp, Các Bên có quyền đưa tranh chấp ra giải quyết tại Tòa án có thẩm quyền tại Việt Nam theo quy định của pháp luật.' },
      ],
    },
    {
      id: 'loi-ky-thuat',
      title: 'Điều 11. Lỗi kỹ thuật',
      blocks: [
        {
          type: 'list',
          ordered: true,
          items: [
            'PhucNguyen sẽ nỗ lực trong phạm vi hợp lý để duy trì hoạt động bình thường của Trang Web. Tuy nhiên, PhucNguyen không bảo đảm rằng (i) các chức năng, công cụ hỗ trợ trên Trang Web sẽ không bị gián đoạn hoặc lỗi, (ii) Trang Web không bị nhiễm virus, phần mềm độc hại hoặc các thành phần gây hại khác, và/hoặc (iii) mọi dữ liệu trên Trang Web đều chính xác và không có sai sót kỹ thuật.',
            'Trong trường hợp phát sinh sự cố kỹ thuật như sự cố máy móc, lỗi phần mềm, lỗi đường truyền internet, Trang Web bị nhiễm virus (“Lỗi Kỹ Thuật”) hoặc sai sót về dữ liệu đăng tải như sai sót về giá (“Lỗi Dữ Liệu”), PhucNguyen sẽ nỗ lực khắc phục trong thời gian sớm nhất.',
            'PhucNguyen có quyền từ chối thực hiện các giao dịch được xác lập (i) do Lỗi Kỹ Thuật, (ii) trên cơ sở Lỗi Dữ Liệu, và/hoặc (iii) bị ảnh hưởng bởi Lỗi Kỹ Thuật và/hoặc Lỗi Dữ Liệu. Lỗi dữ liệu là lỗi trên Trang Web (ví dụ về giá cả, điều kiện) mà một người lý trí sẽ không coi là bình thường. Khi từ chối giao dịch, PhucNguyen sẽ thông báo qua email Khách đã cung cấp và hoàn lại khoản thanh toán liên quan trong vòng tối đa 45 ngày làm việc.',
            'Ngoài nghĩa vụ hoàn lại khoản thanh toán đã nhận theo khoản 3 Điều này, PhucNguyen không chịu trách nhiệm cho bất cứ tổn thất hoặc thiệt hại nào, dù trực tiếp hoặc gián tiếp, phát sinh từ hoặc liên quan đến Lỗi Kỹ Thuật và/hoặc Lỗi Dữ Liệu.',
          ],
        },
      ],
    },
    {
      id: 'phu-luc-01',
      title: 'Phụ lục 01: Danh mục hạng phòng',
      blocks: [
        { type: 'p', text: 'Danh mục dưới đây được cập nhật trực tiếp từ hệ thống đặt phòng của PhucNguyen. Sức chứa tối đa là căn cứ áp dụng Điều 4 khoản 5. Giá hiển thị là giá công bố cơ bản mỗi đêm; giá thực tế có thể thay đổi theo ngày.' },
        { type: 'slot', name: ROOM_CATALOG_SLOT },
      ],
    },
  ],
};
