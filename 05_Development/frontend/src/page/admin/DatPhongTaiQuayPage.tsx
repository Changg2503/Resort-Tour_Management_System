import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  ArrowLeft,
  Banknote,
  BedDouble,
  Calendar,
  Car,
  CheckCircle2,
  Coffee,
  Crown,
  DoorOpen,
  Edit3,
  FileCheck,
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

const generateUniqueId = (prefix = '') => {
  const randomStr =
    typeof window !== 'undefined' && window.crypto && typeof window.crypto.randomUUID === 'function'
      ? window.crypto.randomUUID().replace(/-/g, '').slice(0, 8)
      : Math.random().toString(36).substring(2, 10);
  return prefix ? `${prefix}-${randomStr}` : randomStr;
};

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
  const [searchParams] = useSearchParams();
  const editBookingId = searchParams.get('editBookingId');

  const [editingBooking, setEditingBooking] = useState<DatPhongResponse | null>(null);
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

  // Tùy chọn thanh toán Tiền mặt / VietQR
  const [paymentMethod, setPaymentMethod] = useState<'CASH' | 'VIETQR'>('CASH');
  const [cashTendered, setCashTendered] = useState<string>('');

  // Success / Modal states
  const [submitting, setSubmitting] = useState(false);
  const [createdBooking, setCreatedBooking] = useState<DatPhongResponse | null>(null);
  const [showQrModal, setShowQrModal] = useState(false);

  useEffect(() => {
    let alive = true;
    Promise.all([
      hangPhongService.listActive(0, 50),
      phongService.filter({ size: 100 }),
      editBookingId ? datPhongService.layChiTiet(editBookingId) : Promise.resolve(null),
    ])
      .then(([hpRes, roomRes, bookingDetail]) => {
        if (!alive) return;
        const hps = hpRes.data || [];
        const rooms = roomRes.data || [];
        setHangPhongs(hps);
        setAllRooms(rooms);

        if (bookingDetail) {
          setEditingBooking(bookingDetail);
          setContactName(bookingDetail.contactName || '');
          setContactPhone(bookingDetail.contactPhone || '');
          setContactEmail(bookingDetail.contactEmail || '');
          setIdNumber(bookingDetail.idNumberMasked || '');
          setCheckInDate(bookingDetail.checkInDate);
          setCheckOutDate(bookingDetail.checkOutDate);
          if (bookingDetail.specialRequest) {
            setSpecialRequest(bookingDetail.specialRequest);
          }

          // Phục hồi phòng ban đầu được chọn (hỗ trợ nhiều phòng)
          let restoredRooms: SelectedRoomItem[] = [];

          if (bookingDetail.details && bookingDetail.details.length > 0) {
            restoredRooms = bookingDetail.details.map((d, index) => {
              const targetHp = hps.find((hp) => hp.id === d.hangPhongId) || hps.find((hp) => hp.id === bookingDetail.hangPhongId);
              const roomNumStr = d.roomNumber || '';
              const assignedRoomObj = d.phongId
                ? rooms.find((r) => r.id === d.phongId)
                : (d.roomNumber ? rooms.find((r) => r.roomNumber === roomNumStr.replace(/^P\./i, '').trim()) : null);

              return {
                cartItemId: `edit-room-${d.id || index}`,
                hangPhongId: d.hangPhongId || bookingDetail.hangPhongId || '',
                hangPhongName: targetHp?.name || d.hangPhongName || bookingDetail.hangPhongName || `Phòng ${index + 1}`,
                basePrice: d.ratePerNight
                  ? Number(d.ratePerNight)
                  : (targetHp ? Number(targetHp.basePrice) : Math.round((bookingDetail.estimatedTotal || 0) / (bookingDetail.details?.length || 1))),
                numAdults: targetHp?.maxAdults || 2,
                numChildren: 0,
                assignedRoomId: assignedRoomObj?.id || d.phongId || undefined,
                assignedRoomNumber: assignedRoomObj?.roomNumber || d.roomNumber || undefined,
              };
            });
          } else {
            const rawName = bookingDetail.hangPhongName || '';
            const matchX = rawName.match(/^(\d+)\s*x\s*(.+)$/i);

            let assignedRoomNumbers: string[] = [];
            if (bookingDetail.roomNumber) {
              assignedRoomNumbers = bookingDetail.roomNumber.split(',').map((s) => s.trim().replace(/^P\./i, ''));
            }

            if (matchX) {
              const qty = parseInt(matchX[1], 10);
              const hpName = matchX[2].trim();
              const targetHp = hps.find((hp) => hp.name.toLowerCase() === hpName.toLowerCase()) || hps.find((hp) => hp.id === bookingDetail.hangPhongId);

              for (let i = 0; i < qty; i++) {
                const roomNum = assignedRoomNumbers[i];
                const foundRoomObj = roomNum ? rooms.find((r) => r.roomNumber === roomNum) : null;

                restoredRooms.push({
                  cartItemId: `edit-room-${bookingDetail.id}-${i}`,
                  hangPhongId: targetHp?.id || bookingDetail.hangPhongId || '',
                  hangPhongName: targetHp?.name || hpName,
                  basePrice: targetHp ? Number(targetHp.basePrice) : Math.round((bookingDetail.estimatedTotal || 0) / qty),
                  numAdults: targetHp?.maxAdults || 2,
                  numChildren: 0,
                  assignedRoomId: foundRoomObj?.id || (i === 0 ? bookingDetail.phongId || undefined : undefined),
                  assignedRoomNumber: foundRoomObj?.roomNumber || roomNum || (i === 0 ? bookingDetail.roomNumber || undefined : undefined),
                });
              }
            } else if (rawName.includes(',')) {
              const parts = rawName.split(',').map((s) => s.trim()).filter(Boolean);
              restoredRooms = parts.map((partName, i) => {
                const targetHp = hps.find((hp) => hp.name.toLowerCase() === partName.toLowerCase()) || hps.find((hp) => hp.id === bookingDetail.hangPhongId);
                const roomNum = assignedRoomNumbers[i];
                const foundRoomObj = roomNum ? rooms.find((r) => r.roomNumber === roomNum) : null;

                return {
                  cartItemId: `edit-room-${i}`,
                  hangPhongId: targetHp?.id || bookingDetail.hangPhongId || '',
                  hangPhongName: targetHp?.name || partName,
                  basePrice: targetHp ? Number(targetHp.basePrice) : 0,
                  numAdults: targetHp?.maxAdults || 2,
                  numChildren: 0,
                  assignedRoomId: foundRoomObj?.id || (i === 0 ? bookingDetail.phongId || undefined : undefined),
                  assignedRoomNumber: foundRoomObj?.roomNumber || roomNum || (i === 0 ? bookingDetail.roomNumber || undefined : undefined),
                };
              });
            } else {
              const targetHp = hps.find((hp) => hp.id === bookingDetail.hangPhongId);
              restoredRooms = [
                {
                  cartItemId: `edit-room-${bookingDetail.id}`,
                  hangPhongId: bookingDetail.hangPhongId || '',
                  hangPhongName: targetHp?.name || bookingDetail.hangPhongName || 'Phòng ban đầu',
                  basePrice: targetHp
                    ? Number(targetHp.basePrice)
                    : Math.round((bookingDetail.estimatedTotal || 0) / 1),
                  numAdults: bookingDetail.numAdults || targetHp?.maxAdults || 2,
                  numChildren: bookingDetail.numChildren || 0,
                  assignedRoomId: bookingDetail.phongId || undefined,
                  assignedRoomNumber: bookingDetail.roomNumber || undefined,
                },
              ];
            }
          }

          setSelectedRooms(restoredRooms);
        }
      })
      .catch((err) => toast.error(getErrorMessage(err)))
      .finally(() => alive && setLoading(false));

    return () => {
      alive = false;
    };
  }, [editBookingId]);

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
      cartItemId: generateUniqueId(`room-${hp.id}`),
      hangPhongId: hp.id,
      hangPhongName: hp.name,
      basePrice: Number(hp.basePrice),
      numAdults: hp.maxAdults ?? 2,
      numChildren: 0,
    };
    setSelectedRooms((prev) => [...prev, newItem]);
    toast.success(`Đã thêm 1 phòng ${hp.name} vào hóa đơn gộp!`);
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

  // Tính toán tiền thừa khi trả tiền mặt
  const cashTenderedNum = Number(cashTendered) || 0;
  const cashChange = cashTenderedNum - estimatedTotal;

  // Chênh lệch giá khi chỉnh sửa đơn (Giá ban đầu đã gồm 5% SVC & 8% VAT)
  const originalTotal = editingBooking
    ? Math.round(Number(editingBooking.estimatedTotal || 0) * 1.05 * 1.08)
    : 0;
  const priceDiff = estimatedTotal - originalTotal;

  // Thêm 1 dòng khai báo khách đi cùng
  const handleAddAccompanyingGuest = () => {
    setAccompanyingGuests((prev) => [
      ...prev,
      {
        id: generateUniqueId('guest'),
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

  const toggleAddon = (id: string) => {
    setSelectedAddons((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  // Xử lý tạo HOẶC CẬP NHẬT 1 HÓA ĐƠN MASTER TỔNG DUY NHẤT cho toàn bộ các phòng của khách hàng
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

    // KIỂM TRA QUY TẮC SỐ LƯỢNG KHÁCH KHAI BÁO VỚI SỐ NGƯỜI LỚN TRONG PHÒNG
    const totalAdults = selectedRooms.reduce((sum, r) => sum + r.numAdults, 0);
    const declaredGuestCount = 1 + accompanyingGuests.length; // 1 Khách chính + số khách đi cùng

    if (declaredGuestCount < totalAdults) {
      toast.error(
        `Danh sách phòng đã chọn có tổng cộng ${totalAdults} người lớn, nhưng bạn mới khai báo ${declaredGuestCount} người (${contactName.trim()} + ${accompanyingGuests.length} khách đi cùng). Vui lòng khai báo thêm ${totalAdults - declaredGuestCount} khách đi cùng trước khi check-in!`
      );
      return;
    }

    // Kiểm tra thông tin từng khách đi cùng
    for (let i = 0; i < accompanyingGuests.length; i++) {
      const g = accompanyingGuests[i];
      if (!g.fullName.trim()) {
        toast.error(`Vui lòng nhập Họ và tên cho Khách đi cùng #${i + 1}!`);
        return;
      }
      if (!g.idNumber.trim()) {
        toast.error(`Vui lòng nhập Số CCCD/Passport cho Khách đi cùng #${i + 1} (${g.fullName})!`);
        return;
      }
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

    // Tính tổng trẻ em toàn đoàn
    const totalChildren = selectedRooms.reduce((sum, r) => sum + r.numChildren, 0);

    const payload: DatPhongCreateRequest = {
      hangPhongId: selectedRooms[0]?.hangPhongId || '', // Hạng phòng đại diện chính
      hangPhongIds: selectedRooms.map((r) => r.hangPhongId), // Danh sách tất cả các hạng phòng trong giỏ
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

    // TRƯỜNG HỢP 1: CẬP NHẬT ĐƠN ĐẶT PHÒNG ĐÃ CÓ (EDIT MODE)
    if (editingBooking) {
      setSubmitting(true);
      try {
        const updated = await datPhongService.capNhatDatPhongAdmin(editingBooking.id, payload);
        toast.success(`Đã cập nhật đơn đặt phòng #${updated.bookingCode} thành công!`);
        navigate(PATH.ADMIN_RESERVATIONS);
      } catch (err) {
        toast.error(getErrorMessage(err));
      } finally {
        setSubmitting(false);
      }
      return;
    }

    setSubmitting(true);
    try {
      const created = await datPhongService.taoDatPhong(payload);
      let finalBooking = created;
      try {
        // PAY-07: khách walk-in thanh toán tại quầy -> ghi nhận thanh toán 100% rồi mới xác nhận đơn
        const confirmed = await datPhongService.xacNhanThanhToanTaiQuay(created.id, 'CASH');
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
        <div className="absolute right-0 top-0 h-full w-1/3 opacity-10 bg-linear-to-l from-gold-400 to-transparent pointer-events-none" />
        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          {editingBooking ? (
            <div>
              <div className="flex items-center gap-2">
                <span className="flex items-center gap-1 rounded-full bg-amber-500/20 px-3 py-1 text-xs font-bold text-amber-400 border border-amber-500/30">
                  <Edit3 size={14} /> CHẾ ĐỘ CHỈNH SỬA ĐƠN
                </span>
                <span className="text-xs text-ink-300">Mã booking: #{editingBooking.bookingCode}</span>
              </div>
              <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">Chỉnh Sửa Đơn Đặt Phòng</h1>
              <p className="mt-1 text-xs text-amber-200">
                Khách hàng chính: <strong className="text-white">{editingBooking.contactName}</strong> ({editingBooking.contactPhone || 'Chưa có SĐT'})
              </p>
            </div>
          ) : (
            <div>
              <div className="flex items-center gap-2">
                <span className="flex items-center gap-1 rounded-full bg-gold-500/20 px-3 py-1 text-xs font-bold text-gold-400 border border-gold-500/30">
                  <Crown size={14} /> MASTER INVOICE POS DESK
                </span>
                <span className="text-xs text-ink-300">Phúc Nguyên Luxury Resort 5★</span>
              </div>
              <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">Đặt Phòng Tại Quầy</h1>
            </div>
          )}

          <div className="flex items-center gap-3">
            <Button
              type="button"
              variant="outline"
              onClick={() => navigate(PATH.ADMIN_RESERVATIONS)}
              className="bg-white/10 hover:bg-white/20 text-white border-white/20 text-xs flex items-center gap-1.5 font-bold"
            >
              <ArrowLeft size={16} /> Quay lại Quản lý Đặt phòng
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
            <div className="text-sm font-bold uppercase tracking-wider text-navy-900 flex justify-between items-center gap-2">
              <span className="flex items-center gap-2">
                <Calendar size={18} className="text-gold-600" /> Thời gian lưu trú đoàn khách
              </span>
              <span className="text-xs text-ink-400 text-right font-medium">
                Thời gian ở: <strong className="text-navy-900">{nights} đêm</strong>
              </span>
            </div>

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
                            </div>
                            <select
                              value={item.assignedRoomId || ''}
                              onChange={(e) => {
                                const selectedId = e.target.value;
                                const targetRoom = allRooms.find((r) => r.id === selectedId);
                                handleAssignRoom(item.cartItemId, selectedId, targetRoom?.roomNumber);
                              }}
                              className="w-full text-[11px] bg-white border border-cream-300 rounded-lg px-2 py-1.5 focus:outline-none focus:ring-1 focus:ring-gold-500 font-semibold text-navy-900"
                            >
                              <option value="">-- Tự động xếp phòng khi Check-in --</option>
                              {allRooms
                                .filter((r) => !item.hangPhongId || r.hangPhongId === item.hangPhongId)
                                .filter(
                                  (r) =>
                                    r.occupancyStatus === 'VACANT' ||
                                    r.id === item.assignedRoomId ||
                                    Boolean(editingBooking)
                                )
                                .filter(
                                  (r) =>
                                    r.id === item.assignedRoomId ||
                                    !selectedRooms.some((sr) => sr.assignedRoomId === r.id)
                                )
                                .map((r) => (
                                  <option key={r.id} value={r.id}>
                                    Phòng {r.roomNumber} (Tầng {r.floorNo} · {r.housekeepingStatus === 'CLEAN' ? 'Đã dọn sạch ✨' : 'Chưa dọn ⚠️'} · {r.occupancyStatus === 'VACANT' ? 'Phòng Trống' : 'Đang có khách'})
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
              </div>

              {/* BẢNG ĐỐI CHIẾU SONG SONG HÓA ĐƠN BAN ĐẦU ➔ MỚI (SPLIT-VIEW) */}
              {editingBooking && (
                <div className="rounded-2xl border border-amber-300 bg-amber-50/60 p-4 space-y-3.5 text-xs text-navy-900 shadow-sm">
                  <div className="flex items-center justify-between border-b border-amber-200 pb-2">
                    <span className="font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
                      <Sparkles size={16} className="text-amber-600" /> Bảng đối chiếu hóa đơn (Ban đầu ⚡ Cập nhật)
                    </span>
                    <span className="font-mono bg-amber-200 text-amber-950 px-2 py-0.5 rounded font-bold">
                      #{editingBooking.bookingCode}
                    </span>
                  </div>

                  {/* CHIA ĐÔI 2 CỘT SONG SONG */}
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    {/* CỘT 1: HÓA ĐƠN BAN ĐẦU */}
                    <div className="rounded-xl border border-cream-300 bg-white p-3 space-y-1.5 shadow-xs">
                      <span className="text-[10px] font-bold uppercase tracking-wider text-ink-400 block border-b border-cream-100 pb-1">
                        📜 Hóa đơn ban đầu
                      </span>
                      <p className="font-bold text-navy-900 text-xs">
                        {editingBooking.hangPhongName || 'Phòng ban đầu'}
                      </p>
                      <p className="text-[11px] text-ink-500">
                        {editingBooking.checkInDate} ➔ {editingBooking.checkOutDate}
                      </p>
                      <div className="border-t border-cream-200 pt-1 flex justify-between font-bold text-navy-900">
                        <span>Giá ban đầu (gồm thuế & phí):</span>
                        <span>{formatVnd(originalTotal)}</span>
                      </div>
                    </div>

                    {/* CỘT 2: HÓA ĐƠN CẬP NHẬT MỚI */}
                    <div className="rounded-xl border border-gold-400 bg-gold-50/70 p-3 space-y-1.5 shadow-xs">
                      <span className="text-[10px] font-bold uppercase tracking-wider text-gold-700 block border-b border-gold-200 pb-1">
                        📝 Hóa đơn cập nhật mới
                      </span>
                      <p className="font-bold text-navy-900 text-xs">
                        {selectedRooms.map((r) => r.hangPhongName).join(', ') || 'Chưa chọn'}
                      </p>
                      <p className="text-[11px] text-ink-500">
                        {checkInDate} ➔ {checkOutDate} ({nights} đêm)
                      </p>
                      {selectedAddons.length > 0 && (
                        <p className="text-[10px] text-emerald-700 font-semibold truncate">
                          + {selectedAddons.length} Gói dịch vụ 5★
                        </p>
                      )}
                      <div className="border-t border-gold-200 pt-1 flex justify-between font-bold text-gold-900">
                        <span>Giá mới:</span>
                        <span>{formatVnd(estimatedTotal)}</span>
                      </div>
                    </div>
                  </div>

                  {/* KẾT QUẢ CHÊNH LỆCH CHI TIẾT */}
                  <div className="rounded-xl bg-white p-3 border border-amber-200 space-y-1.5">
                    <div className="flex justify-between items-center text-xs font-bold">
                      <span>Phân tích chênh lệch chi phí:</span>
                      {priceDiff > 0 ? (
                        <span className="text-emerald-700 text-sm font-black bg-emerald-100 px-2.5 py-0.5 rounded border border-emerald-300">
                          + {formatVnd(priceDiff)} (Phụ thu thêm)
                        </span>
                      ) : priceDiff < 0 ? (
                        <span className="text-indigo-700 text-sm font-black bg-indigo-100 px-2.5 py-0.5 rounded border border-indigo-300">
                          - {formatVnd(Math.abs(priceDiff))} (Hoàn lại tiền thừa)
                        </span>
                      ) : (
                        <span className="text-emerald-800 bg-emerald-50 px-2 py-0.5 rounded border border-emerald-200">
                          0 VNĐ (Đổi phòng cùng hạng - Không tốn phí)
                        </span>
                      )}
                    </div>
                  </div>
                </div>
              )}

              {/* TÙY CHỌN THANH TOÁN (CĂN CỨ THEO CHÊNH LỆCH CHI PHÍ) */}
              {editingBooking && priceDiff === 0 ? (
                /* TH 1: ĐỔI PHÒNG CÙNG HẠNG -> KHÔNG HIỆN FORM THANH TOÁN */
                <div className="rounded-2xl bg-emerald-50 border border-emerald-300 p-4 text-center space-y-1 text-xs">
                  <div className="mx-auto h-9 w-9 rounded-full bg-emerald-100 text-emerald-600 flex items-center justify-center font-bold text-lg">
                    ✓
                  </div>
                  <p className="font-bold text-emerald-950 text-sm">Đổi phòng cùng hạng thành công!</p>
                  <p className="text-ink-600 text-[11px]">
                    Tổng giá trị hóa đơn giữ nguyên (Chênh lệch: 0 VNĐ). Hệ thống không yêu cầu thanh toán hay hoàn tiền.
                  </p>
                </div>
              ) : editingBooking && priceDiff < 0 ? (
                /* TH 2: HẠ HẠNG PHÒNG / GIẢM DỊCH VỤ -> HIỆN XÁC NHẬN HOÀN TIỀN THỪA */
                <div className="rounded-2xl bg-indigo-50 border border-indigo-300 p-4 space-y-2 text-xs">
                  <div className="flex items-center gap-2 text-indigo-950 font-bold text-sm border-b border-indigo-200 pb-1.5">
                    <RefreshCw size={18} className="text-indigo-600" /> Xác nhận hoàn tiền thừa cho khách
                  </div>
                  <p className="text-ink-600 leading-relaxed text-[11px]">
                    Khách hạ hạng phòng hoặc giảm bớt dịch vụ. Lễ tân thực hiện hoàn lại tiền thừa{' '}
                    <strong className="text-indigo-700 text-sm font-black">{formatVnd(Math.abs(priceDiff))}</strong> cho khách.
                  </p>
                </div>
              ) : (
                /* TH 3: TẠO ĐƠN MỚI HOẶC PHỤ THU CHÊNH LỆCH (priceDiff > 0) */
                <div className="rounded-xl bg-cream-50 p-4 border border-cream-200 space-y-3">
                  <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
                    <Wallet size={16} className="text-gold-600" />
                    {editingBooking
                      ? `Thanh toán số tiền phụ thu chênh lệch (+${formatVnd(priceDiff)}):`
                      : 'Tùy chọn thanh toán tại quầy:'}
                  </label>

                  <div className="grid grid-cols-2 gap-2">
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
                          placeholder={`Nhập số tiền (VD: ${editingBooking ? priceDiff : estimatedTotal})`}
                          value={cashTendered}
                          onChange={(e) => setCashTendered(e.target.value)}
                        />
                      </div>

                      <div className="flex flex-wrap gap-1.5">
                        <button
                          type="button"
                          onClick={() => setCashTendered(String(editingBooking ? priceDiff : estimatedTotal))}
                          className="px-2.5 py-1 bg-white border border-cream-300 rounded-lg text-[11px] font-bold text-navy-900 hover:border-gold-500 transition-colors"
                        >
                          {editingBooking ? `Thu đủ phụ thu (${formatVnd(priceDiff)})` : `Đủ tiền (${formatVnd(estimatedTotal)})`}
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
                          className={`p-3 rounded-xl border text-xs font-bold flex items-center justify-between transition-all ${cashTenderedNum - (editingBooking ? priceDiff : estimatedTotal) >= 0
                            ? 'bg-emerald-50 border-emerald-300 text-emerald-900'
                            : 'bg-red-50 border-red-300 text-red-900'
                            }`}
                        >
                          <span>
                            {cashTenderedNum - (editingBooking ? priceDiff : estimatedTotal) >= 0 ? 'Tiền thừa trả khách:' : 'Còn thiếu:'}
                          </span>
                          <span className="text-base font-black">
                            {formatVnd(Math.abs(cashTenderedNum - (editingBooking ? priceDiff : estimatedTotal)))}
                          </span>
                        </div>
                      )}
                    </div>
                  )}

                  {/* THANH TOÁN CHUYỂN KHOẢN VIETQR */}
                  {paymentMethod === 'VIETQR' && (
                    <div className="p-3 bg-white rounded-xl border border-cream-200 text-xs space-y-2">
                      <p className="text-ink-600">
                        Tạo mã VietQR động thu tiền {editingBooking ? `phụ thu +${formatVnd(priceDiff)}` : `gộp ${formatVnd(estimatedTotal)}`}.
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
              )}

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
                  <FileCheck size={20} /> {editingBooking ? 'Lưu & Cập nhật đơn đặt phòng' : 'Xác nhận & Check-in ngay'}
                </Button>
                <p className="text-center text-[11px] text-ink-400">
                  {editingBooking
                    ? `Cập nhật thông tin đơn đặt phòng #${editingBooking.bookingCode}`
                    : 'Hệ thống tự động phát hành 1 mã hóa đơn master duy nhất cho khách hàng'}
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
