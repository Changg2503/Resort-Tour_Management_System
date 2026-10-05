export const BOOKING_STATUS_CONFIG: Record<
  string,
  { label: string; color: string; description: string }
> = {
  PENDING: {
    label: "Chờ xác nhận",
    color: "bg-amber-100 text-amber-800 border-amber-300",
    description:
      "Đơn mới khởi tạo, khách đã khai đã chuyển khoản cọc, chờ lễ tân đối chiếu và xác nhận.",
  },
  CONFIRMED: {
    label: "Đã xác nhận",
    color: "bg-blue-100 text-blue-800 border-blue-300",
    description: "Đã cọc/xác nhận thành công, đang giữ phòng chờ khách đến.",
  },
  CHECKED_IN: {
    label: "Đang lưu trú",
    color: "bg-emerald-100 text-emerald-800 border-emerald-300",
    description: "Khách đã nhận phòng và đang ở tại khách sạn.",
  },
  CHECKED_OUT: {
    label: "Đã trả phòng",
    color: "bg-purple-100 text-purple-800 border-purple-300",
    description: "Khách đã thanh toán đủ và trả phòng hoàn tất.",
  },
  CANCELLED: {
    label: "Đã hủy",
    color: "bg-rose-100 text-rose-800 border-rose-300",
    description: "Đơn đặt phòng đã bị hủy.",
  },
  NO_SHOW: {
    label: "Khách không đến",
    color: "bg-slate-100 text-slate-800 border-slate-300",
    description: "Khách quá giờ check-in mà không đến và không báo trước.",
  },
};

export const DEPOSIT_RATIO = 0.3; // 30% tiền cọc
export const CANCELLATION_FREE_HOURS = 48; // Hủy trước 48h được hoàn 100% cọc

// Dữ liệu mẫu quét CCCD / Passport nhanh cho Lễ tân
export const SAMPLE_OCR_DATA = [
  {
    name: 'Trần Minh Hoàng',
    phone: '0988123456',
    email: 'hoang.tran@gmail.com',
    idNumber: '001094008899',
    note: 'Đoàn gia đình 3 phòng - Yêu cầu tầng cao, các phòng nằm cạnh nhau',
  },
  {
    name: 'Nguyễn Thị Phương Thảo',
    phone: '0912345678',
    email: 'thao.nguyen@phucnguyen.vn',
    idNumber: '038195001234',
    note: 'Kỷ niệm ngày cưới - Cần setup hoa hồng & rượu vang',
  },
  {
    name: 'David Harrison',
    phone: '0903112233',
    email: 'david.harrison@resort.com',
    idNumber: 'PASSPORT-C982341',
    note: 'Khách đoàn quốc tế - Cần hướng dẫn viên nói tiếng Anh',
  },
];

// Gói dịch vụ 5 sao đi kèm tại quầy (Up-sell)
export interface WalkInUpsellPackage {
  id: string;
  name: string;
  price: number;
  iconName: 'BedDouble' | 'Utensils' | 'Coffee' | 'Sparkles' | 'Car';
  desc: string;
}

export const UPSELL_PACKAGES: WalkInUpsellPackage[] = [
  {
    id: 'extra_bed',
    name: 'Kê thêm giường phụ (Extra Bed)',
    price: 450000,
    iconName: 'BedDouble',
    desc: 'Giường đơn phụ nệm lò xo cao cấp kèm chăn gối tiêu chuẩn 5 sao',
  },
  {
    id: 'floating_bf',
    name: 'Bữa sáng Floating Breakfast',
    price: 650000,
    iconName: 'Utensils',
    desc: 'Khay điểm tâm nổi xa hoa tại bể bơi riêng villa',
  },
  {
    id: 'welcome_drink',
    name: 'Welcome Drink & Fruit Basket VIP',
    price: 350000,
    iconName: 'Coffee',
    desc: 'Rượu Champagne ướp lạnh & giỏ trái cây cao cấp tại phòng',
  },
  {
    id: 'spa_treatment',
    name: 'Combo Spa & Massage Thư Giãn (60p)',
    price: 950000,
    iconName: 'Sparkles',
    desc: 'Liệu trình bấm huyệt tinh dầu hoa nhài cho 2 người',
  },
  {
    id: 'airport_shuttle',
    name: 'Đưa đón Airport limousine',
    price: 1200000,
    iconName: 'Car',
    desc: 'Xe riêng Maybach / Mercedes đón tận sảnh sân bay',
  },
];

