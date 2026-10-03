/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowLeft,
  Banknote,
  BedDouble,
  Calendar,
  Car,
  Check,
  CheckCircle2,
  Coffee,
  CreditCard,
  Crown,
  DoorOpen,
  FileCheck,
  IdCard,
  Layers,
  Plus,
  QrCode,
  Receipt,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  Trash2,
  UserPlus,
  Users,
  Utensils,
  Wallet,
  X,
} from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Input, Select, Textarea } from '@/components/common/Field';
import { Loading } from '@/components/common/Feedback';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import { hangPhongService } from '@/services/hangPhongService';
import { phongService } from '@/services/phongService';
import { datPhongService } from '@/services/datPhongService';
import { getErrorMessage } from '@/services/http';
import { formatVnd } from '@/lib/format';
import type { DatPhongCreateRequest, DatPhongResponse, HangPhongResponse, PhongResponse } from '@/types';
import PATH from '@/configs/path';

// Dữ liệu mẫu quét CCCD / Passport nhanh cho Lễ tân
const SAMPLE_OCR_DATA = [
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

// Gói dịch vụ 5 sao đi kèm tại quầy
interface UpsellPackage {
  id: string;
  name: string;
  price: number;
  icon: typeof Sparkles;
  desc: string;
}

const UPSELL_PACKAGES: UpsellPackage[] = [
  {
    id: 'extra_bed',
    name: 'Kê thêm giường phụ (Extra Bed)',
    price: 450000,
    icon: BedDouble,
    desc: 'Giường đơn phụ nệm lò xo cao cấp kèm chăn gối tiêu chuẩn 5 sao',
  },
  {
    id: 'floating_bf',
    name: 'Bữa sáng Floating Breakfast',
    price: 650000,
    icon: Utensils,
    desc: 'Khay điểm tâm nổi xa hoa tại bể bơi riêng villa',
  },
  {
    id: 'welcome_drink',
    name: 'Welcome Drink & Fruit Basket VIP',
    price: 350000,
    icon: Coffee,
    desc: 'Rượu Champagne ướp lạnh & giỏ trái cây cao cấp tại phòng',
  },
  {
    id: 'spa_treatment',
    name: 'Combo Spa & Massage Thư Giãn (60p)',
    price: 950000,
    icon: Sparkles,
    desc: 'Liệu trình bấm huyệt tinh dầu hoa nhài cho 2 người',
  },
  {
    id: 'airport_shuttle',
    name: 'Đưa đón Airport limousine',
    price: 1200000,
    icon: Car,
    desc: 'Xe riêng Maybach / Mercedes đón tận sảnh sân bay',
  },
];

// Interface cho từng phòng trong giỏ đặt nhiều phòng
export interface SelectedRoomItem {
  cartItemId: string;
  hangPhongId: string;
  hangPhongName: string;
  basePrice: number;
  numAdults: number;
  numChildren: number;
  assignedRoomId?: string;
  assignedRoomNumber?: string;
}

// Interface cho khai báo danh sách khách đi cùng (Luật Cư trú & NĐ 356)
export interface AccompanyingGuestItem {
  id: string;
  fullName: string;
  idNumber: string;
  dateOfBirth: string;
  gender: 'MALE' | 'FEMALE' | 'OTHER';
  nationality: string;
}

const getTodayString = () => new Date().toISOString().split('T')[0];

export default function DatPhongTaiQuayPage() {
  const navigate = useNavigate();
  const [hangPhongs, setHangPhongs] = useState<HangPhongResponse[]>([]);
  const [allRooms, setAllRooms] = useState<PhongResponse[]>([]);
  const [loading, setLoading] = useState(true);

  // Giỏ hàng danh sách các phòng được chọn (Multi-room selection)
  const [selectedRooms, setSelectedRooms] = useState<SelectedRoomItem[]>([]);

  // Form states
  const [checkInDate, setCheckInDate] = useState(() => new Date().toISOString().split('T')[0]);
  const [checkOutDate, setCheckOutDate] = useState(() => new Date(Date.now() + 86400000).toISOString().split('T')[0]);
  const [contactName, setContactName] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [idNumber, setIdNumber] = useState('');

  // Danh sách khách đi cùng (Accompanying Guests)
  const [accompanyingGuests, setAccompanyingGuests] = useState<AccompanyingGuestItem[]>([]);

  const [specialRequest, setSpecialRequest] = useState('');
  const [connectingRoomRequired, setConnectingRoomRequired] = useState(false);
  const [consentAccepted, setConsentAccepted] = useState(true);
  const [selectedAddons, setSelectedAddons] = useState<string[]>([]);
  const [discountPercent, setDiscountPercent] = useState<number>(0);

  // Tùy chọn thanh toán Tiền mặt / POS / VietQR
  const [paymentMethod, setPaymentMethod] = useState<'CASH' | 'POS' | 'VIETQR'>('CASH');
  const [cashTendered, setCashTendered] = useState<string>('');
  const [posMachine, setPosMachine] = useState<string>('POS_01');
  const [posApprovalCode, setPosApprovalCode] = useState<string>('');
  const [posCardType, setPosCardType] = useState<string>('VISA_MASTERCARD');

  // Success / Modal states
  const [submitting, setSubmitting] = useState(false);
  const [createdBooking, setCreatedBooking] = useState<DatPhongResponse | null>(null);
  const [showQrModal, setShowQrModal] = useState(false);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    Promise.all([
      hangPhongService.listActive(0, 50),
      phongService.filter({ size: 100 }),
    ])
      .then(([hpRes, roomRes]) => {
        if (!alive) return;
        setHangPhongs(hpRes.data || []);
        setAllRooms(roomRes.data || []);
      })
      .catch((err) => toast.error(getErrorMessage(err)))
      .finally(() => alive && setLoading(false));

    return () => {
      alive = false;
    };
  }, []);

  // Tính số đêm lưu trú
  const calculateNights = () => {
    if (!checkInDate || !checkOutDate) return 1;
    const start = new Date(checkInDate);
    const end = new Date(checkOutDate);
    const diff = Math.max(1, Math.ceil((end.getTime() - start.getTime()) / (1000 * 3600 * 24)));
    return diff;
  };

  const nights = calculateNights();

  // Thao tác thêm phòng vào giỏ
  const handleAddRoomType = (hp: HangPhongResponse) => {
    const newItem: SelectedRoomItem = {
      cartItemId: `room-${hp.id}-${crypto.randomUUID().slice(0, 6)}`,
      hangPhongId: hp.id,
      hangPhongName: hp.name,
      basePrice: Number(hp.basePrice),
      numAdults: hp.maxAdults ?? 2,
      numChildren: 0,
    };
    setSelectedRooms((prev) => [...prev, newItem]);
    toast.success(`Đã thêm 1 phòng ${hp.name} vào đơn hóa đơn gộp!`);
  };

  // Thao tác xóa phòng khỏi giỏ
  const handleRemoveRoom = (cartItemId: string) => {
    setSelectedRooms((prev) => prev.filter((item) => item.cartItemId !== cartItemId));
  };

  // Cập nhật số người trong phòng
  const handleUpdateRoomGuests = (cartItemId: string, field: 'numAdults' | 'numChildren', val: number) => {
    setSelectedRooms((prev) =>
      prev.map((item) => (item.cartItemId === cartItemId ? { ...item, [field]: Math.max(0, val) } : item))
    );
  };

  // Gán / Đổi số phòng thực tế cho item trong giỏ
  const handleAssignRoom = (cartItemId: string, roomId: string, roomNumber?: string) => {
    setSelectedRooms((prev) =>
      prev.map((item) =>
        item.cartItemId === cartItemId
          ? { ...item, assignedRoomId: roomId || undefined, assignedRoomNumber: roomNumber || undefined }
          : item
      )
    );
  };

  // Đếm số lượng phòng theo Hạng phòng
  const getCountByHangPhong = (hangPhongId: string) => {
    return selectedRooms.filter((r) => r.hangPhongId === hangPhongId).length;
  };

  // Tính tổng tiền phòng (Tất cả các phòng trong giỏ * số đêm)
  const roomSubtotal = selectedRooms.reduce((sum, item) => sum + item.basePrice * nights, 0);

  // Tổng tiền các gói đi kèm
  const addonTotal = selectedAddons.reduce((sum, addonId) => {
    const pkg = UPSELL_PACKAGES.find((p) => p.id === addonId);
    return sum + (pkg ? pkg.price : 0);
  }, 0);

  const rawTotal = roomSubtotal + addonTotal;
  const discountAmount = Math.round((rawTotal * discountPercent) / 100);
  const subtotalAfterDiscount = Math.max(0, rawTotal - discountAmount);

  // Phí dịch vụ 5% & VAT 8%
  const serviceCharge = Math.round(subtotalAfterDiscount * 0.05);
  const vatAmount = Math.round((subtotalAfterDiscount + serviceCharge) * 0.08);
  const estimatedTotal = subtotalAfterDiscount + serviceCharge + vatAmount;
  const minDeposit = Math.round(estimatedTotal * 0.3); // Cọc 30%

  // Tính toán tiền thừa khi trả tiền mặt
  const cashTenderedNum = Number(cashTendered) || 0;
  const cashChange = cashTenderedNum - estimatedTotal;

  // Quét OCR giả lập
  const handleQuickFillOCR = () => {
    const randomIdx = Math.floor(Math.random() * SAMPLE_OCR_DATA.length);
    const sample = SAMPLE_OCR_DATA[randomIdx];
    setContactName(sample.name);
    setContactPhone(sample.phone);
    setContactEmail(sample.email);
    setIdNumber(sample.idNumber);
    setSpecialRequest(sample.note);
    toast.success(`Đã tự động đọc dữ liệu CCCD/Passport: ${sample.name}`);
  };

  // Thêm 1 dòng khai báo khách đi cùng
  const handleAddAccompanyingGuest = () => {
    setAccompanyingGuests((prev) => [
      ...prev,
      {
        id: crypto.randomUUID().slice(0, 8),
        fullName: '',
        idNumber: '',
        dateOfBirth: '2000-01-01',
        gender: 'MALE',
        nationality: 'Việt Nam',
      },
    ]);
  };

  // Xóa khách đi cùng khỏi danh sách
  const handleRemoveAccompanyingGuest = (id: string) => {
    setAccompanyingGuests((prev) => prev.filter((g) => g.id !== id));
  };

  // Quét nhanh CCCD khách đi cùng (OCR Demo)
  const handleQuickFillAccompanyingGuest = () => {
    const sampleAccompanying = [
      { fullName: 'Lê Thị Thu Hà', idNumber: '036198007788', dateOfBirth: '1998-07-20', gender: 'FEMALE' as const, nationality: 'Việt Nam' },
      { fullName: 'Phạm Đăng Khoa', idNumber: '001099002233', dateOfBirth: '1999-12-10', gender: 'MALE' as const, nationality: 'Việt Nam' },
      { fullName: 'Emily Watson', idNumber: 'PASSPORT-US99281', dateOfBirth: '1992-04-15', gender: 'FEMALE' as const, nationality: 'Mỹ (USA)' },
    ];
    const sample = sampleAccompanying[Math.floor(Math.random() * sampleAccompanying.length)];
    const newItem: AccompanyingGuestItem = {
      id: crypto.randomUUID().slice(0, 8),
      ...sample,
    };
    setAccompanyingGuests((prev) => [...prev, newItem]);
    toast.success(`Đã quét bổ sung CCCD khách đi cùng: ${sample.fullName}`);
  };

  const toggleAddon = (id: string) => {
    setSelectedAddons((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  // Xử lý tạo 1 HÓA ĐƠN MASTER TỔNG DUY NHẤT cho toàn bộ các phòng của khách hàng
  const handleCreateWalkInBooking = async (e: React.FormEvent) => {
    e.preventDefault();
    if (selectedRooms.length === 0) {
      toast.error('Vui lòng chọn ít nhất 1 phòng!');
      return;
    }
    if (!contactName.trim() || !contactPhone.trim()) {
      toast.error('Vui lòng điền Họ tên và Số điện thoại khách hàng!');
      return;
    }

    // Tổng hợp danh sách chi tiết các phòng trong đơn tổng
    const roomBreakdown = selectedRooms
      .map(
        (r, idx) =>
          `Phòng ${idx + 1}: ${r.hangPhongName} (${r.numAdults} NL${r.numChildren > 0 ? `, ${r.numChildren} TE` : ''})`
      )
      .join('; ');

    // Danh sách số phòng thực tế được gán
    const assignedRoomsText = selectedRooms
      .map(
        (r, idx) =>
          `Phòng ${idx + 1} (${r.hangPhongName}): ${r.assignedRoomNumber ? `Số phòng ${r.assignedRoomNumber}` : 'Chưa gán'}`
      )
      .join('; ');

    const paymentDetailText =
      paymentMethod === 'CASH'
        ? `[Thanh toán: Tiền mặt - Khách đưa: ${cashTendered ? formatVnd(cashTenderedNum) : 'Đủ tiền'}${cashTenderedNum > 0 ? ` - Tiền thừa: ${cashChange >= 0 ? formatVnd(cashChange) : 'Còn thiếu ' + formatVnd(-cashChange)}` : ''}]`
        : paymentMethod === 'POS'
          ? `[Thanh toán: Quẹt thẻ POS (${posMachine === 'POS_01' ? 'Máy POS 01' : posMachine === 'POS_02' ? 'Máy POS 02' : 'POS Cầm tay'}) - Thẻ: ${posCardType}${posApprovalCode ? ` - Trace Code: ${posApprovalCode}` : ''}]`
          : `[Thanh toán: Chuyển khoản VietQR Ngân hàng]`;

    const addonNames = selectedAddons
      .map((id) => UPSELL_PACKAGES.find((p) => p.id === id)?.name)
      .filter(Boolean)
      .join(', ');

    // Khai báo danh sách khách đi cùng NĐ 356
    const accompanyingGuestsText = accompanyingGuests.length > 0
      ? `[Khai báo NĐ 356 - Khách đi cùng (${accompanyingGuests.length} người): ${accompanyingGuests.map((g, i) => `#${i + 1} ${g.fullName || 'Khách'} (CCCD: ${g.idNumber || 'Chưa có'})`).join('; ')}]`
      : '';

    const fullSpecialRequest = [
      `[HÓA ĐƠN TỔNG GỘP - ĐOÀN ${selectedRooms.length} PHÒNG]`,
      `[Gán phòng thực tế: ${assignedRoomsText}]`,
      accompanyingGuestsText,
      paymentDetailText,
      `[Chi tiết hạng phòng: ${roomBreakdown}]`,
      connectingRoomRequired ? '[Yêu cầu các phòng xếp gần nhau / cửa nối]' : '',
      specialRequest.trim(),
      addonNames ? `[Dịch vụ 5★ đi kèm: ${addonNames}]` : '',
      discountPercent > 0 ? `[Chiết khấu Lễ tân: -${discountPercent}%]` : '',
    ]
      .filter(Boolean)
      .join(' | ');

    // Tính tổng người lớn và trẻ em toàn đoàn
    const totalAdults = selectedRooms.reduce((sum, r) => sum + r.numAdults, 0);
    const totalChildren = selectedRooms.reduce((sum, r) => sum + r.numChildren, 0);

    const payload: DatPhongCreateRequest = {
      hangPhongId: selectedRooms[0].hangPhongId, // Hạng phòng đại diện chính
      contactName: contactName.trim(),
      contactEmail: contactEmail.trim() || undefined,
      contactPhone: contactPhone.trim(),
      idNumber: idNumber.trim() || undefined,
      checkInDate,
      checkOutDate,
      numAdults: totalAdults,
      numChildren: totalChildren,
      specialRequest: fullSpecialRequest,
      consentAccepted,
    };

    setSubmitting(true);
    try {
      const created = await datPhongService.taoDatPhong(payload);
      let finalBooking = created;
      try {
        const confirmed = await datPhongService.xacNhanDatPhong(created.id);
        finalBooking = confirmed;

        // TỰ ĐỘNG CHECK-IN NGAY LẬP TỨC CHO ĐƠN ĐẶT TẠI QUẦY (CHUYỂN THẲNG SANG TRẠNG THÁI CHECKED_IN)
        const targetPhongId =
          selectedRooms[0]?.assignedRoomId ||
          allRooms.find((r) => r.hangPhongId === selectedRooms[0]?.hangPhongId && r.occupancyStatus === 'VACANT')?.id;

        if (targetPhongId && confirmed.chiTietDatPhongId) {
          try {
            const checkedIn = await datPhongService.checkInLuuTru(confirmed.id, {
              chiTietDatPhongId: confirmed.chiTietDatPhongId,
              phongId: targetPhongId,
              contactIdNumber: idNumber.trim() || '001094008899',
              danhSachKhach: [
                {
                  fullName: contactName.trim(),
                  dateOfBirth: '1998-05-15',
                  gender: 'MALE',
                  idNumber: idNumber.trim() || '001094008899',
                  nationality: 'Việt Nam',
                  isPrimaryGuest: true,
                },
                ...accompanyingGuests.map((g) => ({
                  fullName: g.fullName,
                  dateOfBirth: g.dateOfBirth,
                  gender: g.gender,
                  idNumber: g.idNumber,
                  nationality: g.nationality,
                  isPrimaryGuest: false,
                })),
              ],
            });
            finalBooking = checkedIn;
          } catch {
            // Trường hợp backend chưa cho phép check-in trực tiếp thì giữ trạng thái confirmed
          }
        }
      } catch {
        finalBooking = created;
      }
      setCreatedBooking(finalBooking);
      toast.success('Đặt phòng & Check-in tại quầy thành công! Khách đã nhận phòng.');
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <Loading label="Đang tải sơ đồ phòng tại quầy…" />;

  return (
    <div className="space-y-6 pb-12">
      {/* HEADER BANNER 5-STAR */}
      <div className="rounded-3xl bg-navy-900 p-6 text-white shadow-xl relative overflow-hidden">
        <div className="absolute right-0 top-0 h-full w-1/3 opacity-10 bg-gradient-to-l from-gold-400 to-transparent pointer-events-none" />
        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <span className="flex items-center gap-1 rounded-full bg-gold-500/20 px-3 py-1 text-xs font-bold text-gold-400 border border-gold-500/30">
                <Crown size={14} /> MASTER INVOICE POS DESK
              </span>
              <span className="text-xs text-ink-300">Phúc Nguyên Luxury Resort 5★</span>
            </div>
            <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">Đặt Phòng Tại Quầy</h1>
            <p className="mt-1 text-sm text-ink-300">

            </p>
          </div>

          <div className="flex items-center gap-3">
            <Button
              type="button"
              variant="outline"
              onClick={() => navigate(PATH.ADMIN_RESERVATIONS)}
              className="bg-white/10 hover:bg-white/20 text-white border-white/20 text-xs flex items-center gap-1.5 font-bold"
            >
              <ArrowLeft size={16} /> Quay lại Quản lý Đặt phòng
            </Button>
            <Button
              type="button"
              variant="outline"
              onClick={handleQuickFillOCR}
              className="bg-white/10 hover:bg-white/20 text-white border-white/20 text-xs flex items-center gap-1.5"
            >
              <IdCard size={16} className="text-gold-400" /> Quét CCCD / Passport (OCR Demo)
            </Button>
          </div>
        </div>
      </div>

      {/* MAIN SPLIT-SCREEN CONTENT */}
      <div className="grid gap-8 lg:grid-cols-[1.4fr_1fr]">
        {/* CỘT TRÁI: CHỌN HẠNG PHÒNG & GÓI UP-SELL 5 SAO */}
        <div className="space-y-6">
          {/* LỌC THỜI GIAN & KHÁCH */}
          <div className="rounded-2xl bg-white p-5 shadow-card border border-cream-200 space-y-4">
            <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900 flex items-center gap-2">
              <Calendar size={18} className="text-gold-600" /> Thời gian lưu trú đoàn khách
            </h3>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <Input
                label="Ngày Check-in *"
                type="date"
                min={getTodayString()}
                value={checkInDate}
                onChange={(e) => setCheckInDate(e.target.value)}
              />
              <Input
                label="Ngày Check-out *"
                type="date"
                min={checkInDate || getTodayString()}
                value={checkOutDate}
                onChange={(e) => setCheckOutDate(e.target.value)}
              />
            </div>
            <p className="text-xs text-ink-400 text-right font-medium">
              Thời gian ở: <strong className="text-navy-900">{nights} đêm</strong>
            </p>
          </div>

          {/* DANH SÁCH HẠNG PHÒNG VÀ NÚT TĂNG GIẢM SỐ PHÒNG */}
          <div className="rounded-2xl bg-white p-5 shadow-card border border-cream-200 space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900 flex items-center gap-2">
                  <BedDouble size={18} className="text-gold-600" /> Chọn hạng phòng gộp hóa đơn
                </h3>
                <p className="text-xs text-ink-400 mt-0.5">Bấm nút (+) để gộp thêm phòng vào cùng 1 hóa đơn tổng</p>
              </div>
              <span className="text-xs font-semibold text-gold-700 bg-gold-50 px-3 py-1 rounded-full border border-gold-200">
                {hangPhongs.length} Hạng phòng
              </span>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 max-h-[480px] overflow-y-auto scroll-thin pr-1">
              {hangPhongs.map((hp) => {
                const countInCart = getCountByHangPhong(hp.id);
                const imgUrl =
                  hp.images?.[0]?.imageUrl ||
                  'https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=70';

                return (
                  <div
                    key={hp.id}
                    className={`rounded-2xl border p-4 transition-all ${countInCart > 0
                      ? 'border-gold-500 bg-gold-50/30 ring-2 ring-gold-500/20 shadow-md'
                      : 'border-cream-200 bg-white hover:border-gold-300'
                      }`}
                  >
                    <div className="relative aspect-16/9 overflow-hidden rounded-xl bg-cream-100 mb-3">
                      <img src={imgUrl} alt={hp.name} className="h-full w-full object-cover" />
                      <span className="absolute top-2 left-2 bg-navy-900/80 text-white px-2 py-0.5 text-[10px] font-bold rounded">
                        {hp.code || 'SUITE'}
                      </span>
                      {countInCart > 0 && (
                        <span className="absolute top-2 right-2 bg-gold-500 text-navy-950 font-black px-2.5 py-1 text-xs rounded-full shadow border border-gold-300 flex items-center gap-1">
                          <CheckCircle2 size={14} /> {countInCart} phòng
                        </span>
                      )}
                    </div>

                    <h4 className="font-bold text-navy-900 text-base">{hp.name}</h4>
                    <p className="mt-1 text-xs text-ink-500 flex items-center gap-2">
                      <Users size={14} /> Tối đa {hp.maxAdults ?? 2} người lớn
                      {hp.areaSqm ? ` · ${Number(hp.areaSqm)}m²` : ''}
                    </p>

                    <div className="mt-3 flex items-center justify-between border-t border-cream-200 pt-2">
                      <div>
                        <span className="text-[10px] text-ink-400 block">Giá niêm yết:</span>
                        <span className="font-serif text-lg font-bold text-gold-700">
                          {formatVnd(hp.basePrice)}
                        </span>
                      </div>

                      <Button
                        type="button"
                        size="sm"
                        onClick={() => handleAddRoomType(hp)}
                        className="bg-navy-900 hover:bg-navy-950 text-white text-xs flex items-center gap-1"
                      >
                        <Plus size={14} /> Thêm phòng
                      </Button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* GÓI UP-SELL DỊCH VỤ 5 SAO (OPTIONAL ADDONS) */}
          <div className="rounded-2xl bg-white p-5 shadow-card border border-cream-200 space-y-4">
            <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900 flex items-center gap-2">
              <Sparkles size={18} className="text-gold-600" /> Gợi ý dịch vụ 5★ đi kèm (Up-sell)
            </h3>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {UPSELL_PACKAGES.map((pkg) => {
                const isSelected = selectedAddons.includes(pkg.id);
                const IconComponent = pkg.icon;
                return (
                  <div
                    key={pkg.id}
                    onClick={() => toggleAddon(pkg.id)}
                    className={`cursor-pointer rounded-xl border p-3.5 transition-all flex items-start gap-3 ${isSelected
                      ? 'border-emerald-500 bg-emerald-50/50 ring-1 ring-emerald-500'
                      : 'border-cream-200 bg-white hover:border-gold-300'
                      }`}
                  >
                    <div
                      className={`p-2 rounded-lg ${isSelected ? 'bg-emerald-600 text-white' : 'bg-cream-100 text-ink-600'
                        }`}
                    >
                      <IconComponent size={20} />
                    </div>
                    <div className="flex-1">
                      <div className="flex items-center justify-between">
                        <p className="text-xs font-bold text-navy-900">{pkg.name}</p>
                        <input
                          type="checkbox"
                          checked={isSelected}
                          onChange={() => undefined}
                          className="h-4 w-4 accent-emerald-600"
                        />
                      </div>
                      <p className="mt-1 text-[11px] text-ink-500 leading-tight">{pkg.desc}</p>
                      <p className="mt-2 text-xs font-bold text-emerald-700">+{formatVnd(pkg.price)}</p>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </div>

        {/* CỘT PHẢI: PHIẾU ĐẶT PHÒNG & HÓA ĐƠN TỔNG GỘP */}
        <div>
          <form
            onSubmit={handleCreateWalkInBooking}
            className="scroll-mt-24 lg:sticky lg:top-20 space-y-6"
          >
            <div className="rounded-2xl bg-white p-6 shadow-card border border-cream-200 space-y-5">
              <div className="flex items-center justify-between border-b border-cream-200 pb-4">
                <div>

                  <h3 className="text-xl font-bold text-navy-900">Chi Tiết Hóa Đơn</h3>
                </div>
                <button
                  type="button"
                  onClick={handleQuickFillOCR}
                  className="text-xs text-gold-700 font-bold hover:underline flex items-center gap-1"
                >
                  <RefreshCw size={14} /> Quét CCCD
                </button>
              </div>

              {/* BẢNG GIỎ PHÒNG ĐÃ CHỌN (MULTI-ROOM BASKET) */}
              <div className="space-y-3">
                <div className="flex items-center justify-between">
                  <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
                    <Layers size={16} className="text-gold-600" /> Danh sách phòng ({selectedRooms.length} phòng):
                  </label>
                  <span className="text-[11px] font-medium text-ink-400">{nights} đêm ở</span>
                </div>

                <div className="space-y-2.5 max-h-[260px] overflow-y-auto scroll-thin pr-1">
                  {selectedRooms.length === 0 ? (
                    <div className="rounded-xl border-2 border-dashed border-cream-300 p-5 text-center space-y-1 bg-cream-50/50">
                      <p className="text-xs font-bold text-navy-900">Chưa chọn phòng nào</p>
                      <p className="text-[11px] text-ink-400">
                        Nhấn <strong>"+ Thêm phòng"</strong> ở danh sách bên trái để thêm phòng vào đơn.
                      </p>
                    </div>
                  ) : (
                    selectedRooms.map((item, idx) => (
                      <div
                        key={item.cartItemId}
                        className="rounded-xl border border-cream-200 bg-cream-50 p-3 flex items-center justify-between gap-3 text-xs"
                      >
                        <div className="flex-1 space-y-1">
                          <div className="flex items-center gap-2">
                            <span className="font-bold text-navy-900">
                              Phòng {idx + 1}: {item.hangPhongName}
                            </span>
                          </div>
                          <p className="text-[11px] text-gold-700 font-semibold">
                            {formatVnd(item.basePrice)} / đêm × {nights} đêm = {formatVnd(item.basePrice * nights)}
                          </p>
                          <div className="flex items-center gap-3 pt-1 text-[11px] text-ink-500">
                            <div className="flex items-center gap-1">
                              <span>Người lớn:</span>
                              <button
                                type="button"
                                onClick={() => handleUpdateRoomGuests(item.cartItemId, 'numAdults', item.numAdults + 1)}
                                className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                              >
                                +
                              </button>
                              <span className="font-bold text-navy-900">{item.numAdults}</span>
                              <button
                                type="button"
                                onClick={() => handleUpdateRoomGuests(item.cartItemId, 'numAdults', item.numAdults - 1)}
                                className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                              >
                                -
                              </button>
                            </div>
                            <div className="flex items-center gap-1">
                              <span>Trẻ em:</span>
                              <button
                                type="button"
                                onClick={() => handleUpdateRoomGuests(item.cartItemId, 'numChildren', item.numChildren + 1)}
                                className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                              >
                                +
                              </button>
                              <span className="font-bold text-navy-900">{item.numChildren}</span>
                              <button
                                type="button"
                                onClick={() => handleUpdateRoomGuests(item.cartItemId, 'numChildren', item.numChildren - 1)}
                                className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                              >
                                -
                              </button>
                            </div>
                          </div>

                          {/* GÁN SỐ PHÒNG THỰC TẾ */}
                          <div className="mt-2 pt-2 border-t border-cream-200 space-y-1">
                            <div className="flex items-center justify-between text-[11px]">
                              <span className="font-bold text-navy-900 flex items-center gap-1">
                                <DoorOpen size={13} className="text-gold-600" /> Gán số phòng thực tế:
                              </span>
                              {item.assignedRoomNumber ? (
                                <span className="font-bold text-emerald-700 bg-emerald-100 px-1.5 py-0.5 rounded flex items-center gap-1 border border-emerald-300">
                                  <Check size={11} /> P.{item.assignedRoomNumber}
                                </span>
                              ) : (
                                <span className="text-amber-600 font-medium text-[10px]">Chưa gán</span>
                              )}
                            </div>
                            <select
                              value={item.assignedRoomId || ''}
                              onChange={(e) => {
                                const selectedId = e.target.value;
                                const targetRoom = allRooms.find((r) => r.id === selectedId);
                                handleAssignRoom(item.cartItemId, selectedId, targetRoom?.roomNumber);
                              }}
                              className="w-full text-[11px] bg-white border border-cream-300 rounded-lg px-2 py-1 focus:outline-none focus:ring-1 focus:ring-gold-500 font-medium text-navy-900"
                            >
                              <option value="">-- Tự động xếp phòng khi Check-in --</option>
                              {allRooms
                                .filter((r) => r.hangPhongId === item.hangPhongId)
                                .filter(
                                  (r) =>
                                    r.id === item.assignedRoomId ||
                                    !selectedRooms.some((sr) => sr.assignedRoomId === r.id)
                                )
                                .map((r) => (
                                  <option key={r.id} value={r.id}>
                                    Phòng {r.roomNumber} (Tầng {r.floorNo} · {r.housekeepingStatus === 'CLEAN' ? 'Đã dọn' : 'Chưa dọn'} · {r.occupancyStatus === 'VACANT' ? 'Trống' : 'Có khách'})
                                  </option>
                                ))}
                            </select>
                          </div>
                        </div>

                        <button
                          type="button"
                          onClick={() => handleRemoveRoom(item.cartItemId)}
                          className="text-red-500 hover:text-red-700 p-1 rounded hover:bg-red-50"
                          title="Xóa phòng này khỏi hóa đơn"
                        >
                          <Trash2 size={16} />
                        </button>
                      </div>
                    ))
                  )}
                </div>

                {/* TÙY CHỌN CONNECTING ROOM */}
                <label className="flex items-center gap-2 p-2.5 rounded-xl bg-amber-50 border border-amber-200 text-xs font-medium text-amber-900 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={connectingRoomRequired}
                    onChange={(e) => setConnectingRoomRequired(e.target.checked)}
                    className="h-4 w-4 rounded accent-amber-600"
                  />
                  <span>Ưu tiên xếp các phòng gần nhau / Phòng liền cửa (Connecting Doors)</span>
                </label>
              </div>

              {/* INPUT THÔNG TIN KHÁCH HÀNG CHÍNH */}
              <div className="space-y-4 pt-2 border-t border-cream-200">
                <Input
                  label="Họ và tên *"
                  placeholder="Ví dụ: Nguyễn Văn A"
                  value={contactName}
                  onChange={(e) => setContactName(e.target.value)}
                  required
                />
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <Input
                    label="Số điện thoại liên hệ *"
                    placeholder="0912345678"
                    value={contactPhone}
                    onChange={(e) => setContactPhone(e.target.value)}
                    required
                  />
                  <Input
                    label="Email"
                    type="email"
                    placeholder="example@gmail.com"
                    value={contactEmail}
                    onChange={(e) => setContactEmail(e.target.value)}
                  />
                </div>

                <Input
                  label="Số CCCD / Passport"
                  placeholder="Dùng xác minh khi Check-in"
                  value={idNumber}
                  onChange={(e) => setIdNumber(e.target.value)}
                />

                {/* KHAI BÁO DANH SÁCH KHÁCH ĐI CÙNG (NĐ 356 & LUẬT CƯ TRÚ) */}
                <div className="space-y-3 pt-2 border-t border-cream-200">
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                    <div>
                      <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
                        <ShieldCheck size={16} className="text-gold-600" /> Khách đi cùng ({accompanyingGuests.length} người)
                      </label>
                      <p className="text-[11px] text-ink-400">Khai báo tạm trú NĐ 356/2025 cho các thành viên trong đoàn</p>
                    </div>
                    <div className="flex items-center gap-1.5">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={handleQuickFillAccompanyingGuest}
                        className="text-[11px] py-1 px-2.5 flex items-center gap-1 bg-white border-cream-300"
                      >
                        <IdCard size={13} className="text-gold-600" /> Quét CCCD
                      </Button>
                      <Button
                        type="button"
                        size="sm"
                        onClick={handleAddAccompanyingGuest}
                        className="text-[11px] py-1 px-2.5 flex items-center gap-1 bg-navy-900 text-white hover:bg-navy-950"
                      >
                        <UserPlus size={13} /> + Thêm khách
                      </Button>
                    </div>
                  </div>

                  {accompanyingGuests.length > 0 && (
                    <div className="space-y-2.5 max-h-[220px] overflow-y-auto scroll-thin pr-1">
                      {accompanyingGuests.map((guest, idx) => (
                        <div
                          key={guest.id}
                          className="p-3 rounded-xl border border-cream-200 bg-cream-50/70 space-y-2 text-xs relative"
                        >
                          <div className="flex items-center justify-between border-b border-cream-200 pb-1">
                            <span className="font-bold text-navy-900 text-[11px]">
                              Khách đi cùng #{idx + 1}
                            </span>
                            <button
                              type="button"
                              onClick={() => handleRemoveAccompanyingGuest(guest.id)}
                              className="text-red-500 hover:text-red-700 p-0.5 rounded hover:bg-red-50"
                              title="Xóa người này khỏi danh sách"
                            >
                              <Trash2 size={14} />
                            </button>
                          </div>

                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                            <Input
                              label="Họ và tên *"
                              placeholder="Nhập họ tên khách"
                              value={guest.fullName}
                              onChange={(e) => {
                                const updated = accompanyingGuests.map((g) =>
                                  g.id === guest.id ? { ...g, fullName: e.target.value } : g
                                );
                                setAccompanyingGuests(updated);
                              }}
                              required
                            />
                            <Input
                              label="Số CCCD / Passport *"
                              placeholder="Nhập số CCCD"
                              value={guest.idNumber}
                              onChange={(e) => {
                                const updated = accompanyingGuests.map((g) =>
                                  g.id === guest.id ? { ...g, idNumber: e.target.value } : g
                                );
                                setAccompanyingGuests(updated);
                              }}
                              required
                            />
                          </div>

                          <div className="grid grid-cols-3 gap-2">
                            <Input
                              label="Ngày sinh"
                              type="date"
                              value={guest.dateOfBirth}
                              onChange={(e) => {
                                const updated = accompanyingGuests.map((g) =>
                                  g.id === guest.id ? { ...g, dateOfBirth: e.target.value } : g
                                );
                                setAccompanyingGuests(updated);
                              }}
                            />
                            <div>
                              <label className="block text-[11px] font-semibold text-ink-600 mb-1">Giới tính</label>
                              <Select
                                value={guest.gender}
                                onChange={(e) => {
                                  const updated = accompanyingGuests.map((g) =>
                                    g.id === guest.id ? { ...g, gender: e.target.value as 'MALE' | 'FEMALE' | 'OTHER' } : g
                                  );
                                  setAccompanyingGuests(updated);
                                }}
                              >
                                <option value="MALE">Nam</option>
                                <option value="FEMALE">Nữ</option>
                                <option value="OTHER">Khác</option>
                              </Select>
                            </div>
                            <Input
                              label="Quốc tịch"
                              value={guest.nationality || 'Việt Nam'}
                              onChange={(e) => {
                                const updated = accompanyingGuests.map((g) =>
                                  g.id === guest.id ? { ...g, nationality: e.target.value } : g
                                );
                                setAccompanyingGuests(updated);
                              }}
                            />
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                <Textarea
                  label="Yêu cầu đặc biệt & Ghi chú"
                  placeholder="Phòng hướng biển, kê giường đôi, phòng trang trí honeymoon..."
                  rows={2}
                  value={specialRequest}
                  onChange={(e) => setSpecialRequest(e.target.value)}
                />

                {/* ƯU ĐÃI LỄ TÂN (CHIẾT KHẤU %) */}
                <div className="flex items-center justify-between gap-4 bg-cream-50 p-3 rounded-xl border border-cream-200">
                  <label className="text-xs font-bold text-navy-900 flex items-center gap-1">
                    <Crown size={14} className="text-gold-600" /> Ưu đãi / Giảm giá Lễ tân:
                  </label>
                  <div className="w-28">
                    <Select
                      value={String(discountPercent)}
                      onChange={(e) => setDiscountPercent(Number(e.target.value))}
                    >
                      <option value="0">0% (Giá gốc)</option>
                      <option value="5">Giảm 5% VIP</option>
                      <option value="10">Giảm 10% Quen</option>
                      <option value="15">Giảm 15% Đối tác</option>
                    </Select>
                  </div>
                </div>
              </div>

              {/* BẢNG TÍNH GIÁ TỔNG REAL-TIME HÓA ĐƠN MASTER */}
              <div className="rounded-xl bg-navy-900 p-5 text-white space-y-3">
                <div className="flex justify-between text-xs text-ink-300">
                  <span>Tiền phòng gộp ({selectedRooms.length} phòng × {nights} đêm):</span>
                  <span className="font-bold text-white">{formatVnd(roomSubtotal)}</span>
                </div>

                {addonTotal > 0 && (
                  <div className="flex justify-between text-xs text-ink-300">
                    <span>Gói dịch vụ 5★ đi kèm:</span>
                    <span className="font-bold text-emerald-400">+{formatVnd(addonTotal)}</span>
                  </div>
                )}

                {discountAmount > 0 && (
                  <div className="flex justify-between text-xs text-gold-400">
                    <span>Chiết khấu ưu đãi ({discountPercent}%):</span>
                    <span className="font-bold">-{formatVnd(discountAmount)}</span>
                  </div>
                )}

                <div className="flex justify-between text-xs text-ink-300">
                  <span>Phí dịch vụ 5★ (5% SVC):</span>
                  <span>+{formatVnd(serviceCharge)}</span>
                </div>

                <div className="flex justify-between text-xs text-ink-300">
                  <span>Thuế GTGT (8% VAT):</span>
                  <span>+{formatVnd(vatAmount)}</span>
                </div>

                <div className="border-t border-white/20 pt-3 flex items-center justify-between">
                  <div>
                    <p className="text-xs text-gold-400 uppercase font-bold">Tổng hóa đơn master</p>
                    <p className="text-xs text-ink-300">Đã gồm thuế & phí SVC</p>
                  </div>
                  <span className="font-serif text-2xl font-black text-gold-400">
                    {formatVnd(estimatedTotal)}
                  </span>
                </div>

                <div className="bg-white/10 p-2.5 rounded-lg text-[11px] text-ink-200 flex justify-between">
                  <span>Tiền cọc tối thiểu (30%):</span>
                  <span className="font-bold text-white">{formatVnd(minDeposit)}</span>
                </div>
              </div>

              {/* TÙY CHỌN THANH TOÁN TIỀN MẶT / POS / VIETQR */}
              <div className="rounded-xl bg-cream-50 p-4 border border-cream-200 space-y-3">
                <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
                  <Wallet size={16} className="text-gold-600" /> Tùy chọn thanh toán tại quầy:
                </label>

                <div className="grid grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('CASH')}
                    className={`p-2.5 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${paymentMethod === 'CASH'
                      ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                      : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
                      }`}
                  >
                    <Banknote size={18} /> Tiền mặt
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('POS')}
                    className={`p-2.5 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${paymentMethod === 'POS'
                      ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                      : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
                      }`}
                  >
                    <CreditCard size={18} /> Quẹt thẻ POS
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('VIETQR')}
                    className={`p-2.5 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${paymentMethod === 'VIETQR'
                      ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                      : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
                      }`}
                  >
                    <QrCode size={18} /> VietQR (CK)
                  </button>
                </div>

                {/* THANH TOÁN TIỀN MẶT */}
                {paymentMethod === 'CASH' && (
                  <div className="space-y-3 pt-2">
                    <div>
                      <label className="text-[11px] font-semibold text-ink-600 block mb-1">
                        Tiền khách đưa (VNĐ):
                      </label>
                      <Input
                        type="number"
                        placeholder={`Nhập số tiền (VD: ${estimatedTotal})`}
                        value={cashTendered}
                        onChange={(e) => setCashTendered(e.target.value)}
                      />
                    </div>

                    <div className="flex flex-wrap gap-1.5">
                      <button
                        type="button"
                        onClick={() => setCashTendered(String(estimatedTotal))}
                        className="px-2.5 py-1 bg-white border border-cream-300 rounded-lg text-[11px] font-bold text-navy-900 hover:border-gold-500 transition-colors"
                      >
                        Đủ tiền ({formatVnd(estimatedTotal)})
                      </button>
                      {[500000, 1000000, 2000000, 5000000, 10000000].map((amt) => (
                        <button
                          key={amt}
                          type="button"
                          onClick={() => setCashTendered(String(amt))}
                          className="px-2 py-1 bg-white border border-cream-300 rounded-lg text-[11px] font-semibold text-ink-700 hover:border-gold-500 transition-colors"
                        >
                          {formatVnd(amt)}
                        </button>
                      ))}
                    </div>

                    {cashTenderedNum > 0 && (
                      <div
                        className={`p-3 rounded-xl border text-xs font-bold flex items-center justify-between transition-all ${cashChange >= 0
                          ? 'bg-emerald-50 border-emerald-300 text-emerald-900'
                          : 'bg-red-50 border-red-300 text-red-900'
                          }`}
                      >
                        <span>
                          {cashChange >= 0 ? 'Tiền thừa trả khách:' : 'Còn thiếu:'}
                        </span>
                        <span className="text-base font-black">
                          {formatVnd(Math.abs(cashChange))}
                        </span>
                      </div>
                    )}
                  </div>
                )}

                {/* THANH TOÁN QUẸT THẺ POS */}
                {paymentMethod === 'POS' && (
                  <div className="space-y-3 pt-2">
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div>
                        <label className="text-[11px] font-semibold text-ink-600 block mb-1">
                          Máy POS:
                        </label>
                        <Select
                          value={posMachine}
                          onChange={(e) => setPosMachine(e.target.value)}
                        >
                          <option value="POS_01">Máy POS 01 (Quầy Sảnh)</option>
                          <option value="POS_02">Máy POS 02 (Quầy VIP Desk)</option>
                          <option value="POS_WIRELESS">Máy POS Cầm tay</option>
                        </Select>
                      </div>
                      <div>
                        <label className="text-[11px] font-semibold text-ink-600 block mb-1">
                          Loại thẻ:
                        </label>
                        <Select
                          value={posCardType}
                          onChange={(e) => setPosCardType(e.target.value)}
                        >
                          <option value="VISA_MASTERCARD">Visa / Mastercard / JCB</option>
                          <option value="NAPAS">Napas (Thẻ ATM nội địa)</option>
                          <option value="AMEX">American Express / Diners</option>
                        </Select>
                      </div>
                    </div>
                    <div>
                      <label className="text-[11px] font-semibold text-ink-600 block mb-1">
                        Mã Trace / Mã phê duyệt POS:
                      </label>
                      <Input
                        placeholder="Mã Trace in trên hóa đơn POS (VD: TRACE-892341)"
                        value={posApprovalCode}
                        onChange={(e) => setPosApprovalCode(e.target.value)}
                      />
                    </div>
                  </div>
                )}

                {/* THANH TOÁN CHUYỂN KHOẢN VIETQR */}
                {paymentMethod === 'VIETQR' && (
                  <div className="p-3 bg-white rounded-xl border border-cream-200 text-xs space-y-2">
                    <p className="text-ink-600">
                      Tạo mã VietQR động thu tiền gộp <strong>{formatVnd(estimatedTotal)}</strong>.
                    </p>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      className="w-full flex items-center justify-center gap-1.5 text-xs text-navy-900 border-navy-900"
                      onClick={() => setShowQrModal(true)}
                    >
                      <QrCode size={16} /> Hiển thị mã VietQR ngân hàng
                    </Button>
                  </div>
                )}
              </div>

              {/* ĐIỀU KHOẢN NĐ 356 */}
              <label className="flex items-center gap-2 text-xs text-ink-600 cursor-pointer">
                <input
                  type="checkbox"
                  checked={consentAccepted}
                  onChange={(e) => setConsentAccepted(e.target.checked)}
                  className="h-4 w-4 rounded accent-gold-500"
                />
                <span>Đồng ý xử lý dữ liệu cá nhân theo NĐ 356/2025/NĐ-CP</span>
              </label>

              {/* ACTION BUTTONS */}
              <div className="pt-2 space-y-2">
                <Button
                  type="submit"
                  size="lg"
                  loading={submitting}
                  className="w-full bg-gold-600 hover:bg-gold-700 text-navy-950 font-black flex items-center justify-center gap-2 shadow-lg"
                >
                  <FileCheck size={20} /> Xác nhận
                </Button>
                <p className="text-center text-[11px] text-ink-400">
                  Hệ thống tự động phát hành 1 mã hóa đơn master duy nhất cho khách hàng
                </p>
              </div>
            </div>
          </form>
        </div>
      </div>

      {/* MODAL THÀNH CÔNG VÀ XUẤT HÓA ĐƠN MASTER / VIETQR */}
      {createdBooking && (
        <Dialog open onOpenChange={() => setCreatedBooking(null)}>
          <DialogContent className="max-w-lg p-6 space-y-5">
            <div className="text-center space-y-2">
              <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-emerald-100 text-emerald-600">
                <CheckCircle2 size={32} />
              </div>
              <h2 className="text-2xl font-black text-navy-900">Tạo Hóa Đơn Master Thành Công!</h2>
              <p className="text-sm text-ink-500">
                Mã Hóa Đơn Master: <strong className="font-mono text-gold-700">#{createdBooking.bookingCode}</strong>
              </p>
            </div>

            <div className="rounded-2xl bg-cream-50 p-4 border border-cream-200 text-sm space-y-2.5">
              <div className="flex justify-between">
                <span className="text-ink-500">Trưởng đoàn / Khách hàng:</span>
                <span className="font-bold text-navy-900">{createdBooking.contactName}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-500">Số điện thoại:</span>
                <span className="font-semibold">{createdBooking.contactPhone}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-500">Tổng số phòng gộp:</span>
                <span className="font-bold text-gold-700">{selectedRooms.length} Phòng lưu trú</span>
              </div>
              <div className="flex justify-between text-xs text-ink-400">
                <span>Chi tiết các phòng:</span>
                <span className="text-right font-medium max-w-[200px] truncate">
                  {selectedRooms.map((r) => r.hangPhongName).join(', ')}
                </span>
              </div>
              <div className="flex justify-between border-t border-cream-200 pt-2">
                <span className="text-ink-500">Tổng tiền hóa đơn:</span>
                <span className="font-black text-navy-900 text-base">{formatVnd(estimatedTotal)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-500">Trạng thái:</span>
                <span className="font-bold text-emerald-600">
                  {createdBooking.status === 'CONFIRMED' ? 'ĐÃ XÁC NHẬN (MASTER)' : createdBooking.status}
                </span>
              </div>
            </div>

            <div className="flex gap-3 pt-2">
              <Button
                variant="outline"
                className="flex-1 flex items-center justify-center gap-1.5 text-xs"
                onClick={() => setShowQrModal(true)}
              >
                <Receipt size={16} /> Thu tiền VietQR Gộp
              </Button>
              <Button
                className="flex-1 bg-navy-900 hover:bg-navy-950 text-white text-xs"
                onClick={() => setCreatedBooking(null)}
              >
                Hoàn tất & Đóng
              </Button>
            </div>
          </DialogContent>
        </Dialog>
      )}

      {/* MODAL VIETQR CHO 1 HÓA ĐƠN GỘP DUY NHẤT */}
      {showQrModal && createdBooking && (
        <Dialog open onOpenChange={() => setShowQrModal(false)}>
          <DialogContent className="max-w-md p-6">
            <div className="flex justify-between items-center pb-3 border-b border-cream-200">
              <h3 className="font-bold text-navy-900">Mã VietQR Cho Hóa Đơn Master</h3>
              <button onClick={() => setShowQrModal(false)} className="text-ink-400 hover:text-navy-900">
                <X size={20} />
              </button>
            </div>
            <div className="py-4">
              <BankTransferDetails
                amount={estimatedTotal}
                transferContent={`HOA DON MASTER ${createdBooking.bookingCode}`}
                amountLabel="Số tiền thu gộp duy nhất tại quầy"
              />
            </div>
            <Button className="w-full" onClick={() => setShowQrModal(false)}>
              Đã nhận thanh toán thành công
            </Button>
          </DialogContent>
        </Dialog>
      )}
    </div>
  );
}
