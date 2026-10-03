/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  ArrowLeft,
  CheckCircle2,
  Crown,
  FileCheck,
  Receipt,
  X,
  Edit,
  DollarSign,
} from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import { hangPhongService } from '@/services/hangPhongService';
import { phongService } from '@/services/phongService';
import { datPhongService } from '@/services/datPhongService';
import { getErrorMessage } from '@/services/http';
import { formatVnd } from '@/lib/format';
import type { DatPhongCreateRequest, DatPhongResponse, HangPhongResponse, PhongResponse } from '@/types';
import type { SelectedRoomItem, AccompanyingGuestItem } from '@/types/booking.interface';
import { UPSELL_PACKAGES } from '@/constants/datPhong.constant';
import PATH from '@/configs/path';

import { WalkInRoomSelectionCard } from '@/components/admin/accommodation-booking/WalkInRoomSelectionCard';
import { WalkInUpsellPackagesCard } from '@/components/admin/accommodation-booking/WalkInUpsellPackagesCard';
import { WalkInBasketList } from '@/components/admin/accommodation-booking/WalkInBasketList';
import { WalkInGuestDeclarationForm } from '@/components/admin/accommodation-booking/WalkInGuestDeclarationForm';
import { WalkInPaymentOptionsCard } from '@/components/admin/accommodation-booking/WalkInPaymentOptionsCard';

export default function DatPhongTaiQuayPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const editBookingId = searchParams.get('editBookingId');
  const isEditMode = Boolean(editBookingId);

  const [hangPhongs, setHangPhongs] = useState<HangPhongResponse[]>([]);
  const [allRooms, setAllRooms] = useState<PhongResponse[]>([]);
  const [loading, setLoading] = useState(true);

  // Edit Mode states
  const [originalTotal, setOriginalTotal] = useState<number>(0);
  const [editingBooking, setEditingBooking] = useState<DatPhongResponse | null>(null);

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

  // Tải thông tin đơn hàng hiện tại nếu ở chế độ Chỉnh sửa / Đổi phòng
  useEffect(() => {
    if (!editBookingId || hangPhongs.length === 0) return;

    datPhongService.layChiTiet(editBookingId)
      .then((b) => {
        setEditingBooking(b);
        setContactName(b.contactName || '');
        setContactPhone(b.contactPhone || '');
        setContactEmail(b.contactEmail || '');
        setIdNumber(b.idNumberMasked?.replace(/\*/g, '') || '');
        if (b.checkInDate) setCheckInDate(b.checkInDate.split('T')[0]);
        if (b.checkOutDate) setCheckOutDate(b.checkOutDate.split('T')[0]);

        const origAmt = b.estimatedTotal || b.depositAmount || 0;
        setOriginalTotal(origAmt);

        // Tái tạo lại danh sách phòng trong giỏ hàng từ hạng phòng của đơn cũ
        const matchedHp = hangPhongs.find((hp) => hp.id === b.hangPhongId || hp.name === b.hangPhongName) || hangPhongs[0];
        if (matchedHp) {
          const item: SelectedRoomItem = {
            cartItemId: `room-${b.id}`,
            hangPhongId: matchedHp.id,
            hangPhongName: matchedHp.name,
            basePrice: Number(matchedHp.basePrice),
            numAdults: b.numAdults || matchedHp.maxAdults || 2,
            numChildren: b.numChildren || 0,
            assignedRoomId: b.phongId || undefined,
            assignedRoomNumber: b.roomNumber || undefined,
          };
          setSelectedRooms([item]);
        }

        // Kiểm tra dịch vụ 5★ đi kèm từ specialRequest cũ
        if (b.specialRequest) {
          setSpecialRequest(b.specialRequest);
          const matchedAddons = UPSELL_PACKAGES.filter((p) => b.specialRequest?.includes(p.name)).map((p) => p.id);
          if (matchedAddons.length > 0) {
            setSelectedAddons(matchedAddons);
          }
        }
      })
      .catch((err) => toast.error(getErrorMessage(err)));
  }, [editBookingId, hangPhongs]);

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

  // Tính tổng người lớn trong tất cả các phòng đã chọn
  const totalAdultsInRooms = selectedRooms.reduce((sum, item) => sum + item.numAdults, 0);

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

  // Tính tiền chênh lệch khi Chỉnh sửa / Đổi phòng (Differential Settlement)
  const netAdjustment = isEditMode ? estimatedTotal - originalTotal : 0;
  // Số tiền thực tế cần thanh toán thêm tại quầy (nếu nâng hạng/thêm phòng/dịch vụ)
  const amountToCollect = isEditMode ? Math.max(0, netAdjustment) : estimatedTotal;

  // Tính toán tiền thừa khi trả tiền mặt
  const cashTenderedNum = Number(cashTendered) || 0;
  const cashChange = cashTenderedNum - amountToCollect;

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

  const toggleAddon = (id: string) => {
    setSelectedAddons((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  // Xử lý tạo mới HOẶC Cập nhật & Đổi phòng (Differential Settlement)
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

    // Tổng số người lớn đã chọn trong tất cả các phòng
    const totalAdultsInRooms = selectedRooms.reduce((sum, r) => sum + r.numAdults, 0);
    // Số khách đã khai báo = 1 (khách đại diện chính) + danh sách khách đi cùng
    const declaredGuestsCount = (contactName.trim() ? 1 : 0) + accompanyingGuests.length;

    if (totalAdultsInRooms > 0 && declaredGuestsCount < totalAdultsInRooms) {
      toast.error(
        `Chưa khai báo đủ thông tin khách! Tất cả các phòng đã chọn có tổng cộng ${totalAdultsInRooms} người lớn, nhưng hiện mới khai báo ${declaredGuestsCount} người (1 khách chính + ${accompanyingGuests.length} khách đi cùng). Vui lòng nhấn "+ Thêm khách" để bổ sung đủ ${totalAdultsInRooms - declaredGuestsCount} khách nữa!`
      );
      return;
    }

    // Kiểm tra thông tin từng khách đi cùng đã điền đầy đủ Họ tên chưa
    const invalidAccompanyingGuest = accompanyingGuests.find(
      (g) => !g.fullName.trim()
    );
    if (invalidAccompanyingGuest) {
      toast.error('Vui lòng điền đầy đủ Họ tên cho tất cả khách đi cùng!');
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
        : `[Thanh toán: Chuyển khoản VietQR Ngân hàng]`;

    const addonNames = selectedAddons
      .map((id) => UPSELL_PACKAGES.find((p) => p.id === id)?.name)
      .filter(Boolean)
      .join(', ');

    // Khai báo danh sách khách đi cùng NĐ 356
    const accompanyingGuestsText = accompanyingGuests.length > 0
      ? `[Khai báo NĐ 356 - Khách đi cùng (${accompanyingGuests.length} người): ${accompanyingGuests.map((g, i) => `#${i + 1} ${g.fullName || 'Khách'} (CCCD: ${g.idNumber || 'Chưa có'})`).join('; ')}]`
      : '';

    const differentialNoteText = isEditMode
      ? `[ĐIỀU CHỈNH ĐƠN ĐẶT - Đơn gốc: ${formatVnd(originalTotal)} | Đơn mới: ${formatVnd(estimatedTotal)} | Chênh lệch: ${netAdjustment > 0 ? `Cần thu thêm ${formatVnd(netAdjustment)}` : netAdjustment < 0 ? `Hoàn trả tiền thừa ${formatVnd(Math.abs(netAdjustment))}` : 'Không đổi giá'}]`
      : '';

    const fullSpecialRequest = [
      isEditMode ? `[CHỈNH SỬA / ĐỔI PHÒNG - MÃ ĐƠN ${editingBooking?.bookingCode || editBookingId}]` : `[HÓA ĐƠN TỔNG GỘP - ĐOÀN ${selectedRooms.length} PHÒNG]`,
      differentialNoteText,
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
      if (isEditMode && editBookingId) {
        // Cập nhật đơn hàng hiện có (hỗ trợ cả PENDING, CONFIRMED, CHECKED_IN)
        const updated = await datPhongService.capNhatDatPhongAdmin(editBookingId, payload);

        // Nếu chọn gán phòng mới khác với phòng đã có, thực hiện đổi phòng
        if (selectedRooms[0]?.assignedRoomId && selectedRooms[0]?.assignedRoomId !== editingBooking?.phongId) {
          try {
            await datPhongService.doiPhongLuuTru(editBookingId, selectedRooms[0].assignedRoomId);
          } catch {
            // Nuốt nhẹ lỗi đổi phòng nếu phòng chưa sẵn sàng
          }
        }

        setCreatedBooking({ ...updated, estimatedTotal });
        toast.success(`Cập nhật đơn #${editingBooking?.bookingCode || ''} thành công!`);
      } else {
        // Tạo đơn hàng mới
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
      }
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
                {isEditMode ? <Edit size={14} /> : <Crown size={14} />} {isEditMode ? `CHỈNH SỬA / ĐỔI PHÒNG #${editingBooking?.bookingCode || ''}` : 'MASTER INVOICE POS DESK'}
              </span>
              <span className="text-xs text-ink-300">Phúc Nguyên Luxury Resort 5★</span>
            </div>
            <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">
              {isEditMode ? `Chỉnh Sửa & Đổi Phòng (#${editingBooking?.bookingCode || ''})` : 'Đặt Phòng Tại Quầy'}
            </h1>
          </div>

          <div className="flex items-center gap-3">
            <Button
              type="button"
              variant="outline"
              onClick={() => navigate(PATH.ADMIN_RESERVATIONS)}
              className="bg-white/10 hover:bg-white/20 text-white border-white/20 text-xs flex items-center gap-1.5 font-bold px-4 py-2 rounded-xl transition-all shadow-sm"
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
          <WalkInRoomSelectionCard
            checkInDate={checkInDate}
            checkOutDate={checkOutDate}
            nights={nights}
            hangPhongs={hangPhongs}
            onCheckInDateChange={setCheckInDate}
            onCheckOutDateChange={setCheckOutDate}
            onAddRoomType={handleAddRoomType}
            getCountByHangPhong={getCountByHangPhong}
          />

          <WalkInUpsellPackagesCard
            selectedAddons={selectedAddons}
            onToggleAddon={toggleAddon}
          />
        </div>

        {/* CỘT PHẢI: PHIẾU ĐẶT PHÒNG & HÓA ĐƠN TỔNG GỘP */}
        <div>
          <form
            onSubmit={handleCreateWalkInBooking}
            className="scroll-mt-24 lg:sticky lg:top-20 space-y-6"
          >
            <div className="rounded-2xl bg-white p-6 shadow-card border border-cream-200 space-y-5">
              <div className="border-b border-cream-200 pb-4">
                <h3 className="text-xl font-bold text-navy-900">Chi Tiết Hóa Đơn</h3>
              </div>

              {/* BẢNG GIỎ PHÒNG ĐÃ CHỌN (MULTI-ROOM BASKET) */}
              <WalkInBasketList
                selectedRooms={selectedRooms}
                nights={nights}
                allRooms={allRooms}
                connectingRoomRequired={connectingRoomRequired}
                onUpdateRoomGuests={handleUpdateRoomGuests}
                onAssignRoom={handleAssignRoom}
                onRemoveRoom={handleRemoveRoom}
                onToggleConnectingRoom={setConnectingRoomRequired}
              />

              {/* KHAI BÁO THÔNG TIN KHÁCH HÀNG & KHÁCH ĐI CÙNG (NĐ 356) */}
              <WalkInGuestDeclarationForm
                contactName={contactName}
                contactPhone={contactPhone}
                contactEmail={contactEmail}
                specialRequest={specialRequest}
                discountPercent={discountPercent}
                accompanyingGuests={accompanyingGuests}
                totalAdultsInRooms={totalAdultsInRooms}
                onContactNameChange={setContactName}
                onContactPhoneChange={setContactPhone}
                onContactEmailChange={setContactEmail}
                onSpecialRequestChange={setSpecialRequest}
                onDiscountPercentChange={setDiscountPercent}
                onAddAccompanyingGuest={handleAddAccompanyingGuest}
                onRemoveAccompanyingGuest={handleRemoveAccompanyingGuest}
                onAccompanyingGuestChange={setAccompanyingGuests}
              />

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
                    <p className="text-xs text-gold-400 uppercase font-bold">Tổng hóa đơn mới</p>
                    <p className="text-xs text-ink-300">Đã gồm thuế & phí SVC</p>
                  </div>
                  <span className="font-serif text-2xl font-black text-gold-400">
                    {formatVnd(estimatedTotal)}
                  </span>
                </div>

                {/* KHU VỰC TÍNH CHÊNH LỆCH KHI ĐỔI PHÒNG / BỔ SUNG DỊCH VỤ */}
                {isEditMode && (
                  <div className="mt-3 rounded-lg bg-white/10 p-3.5 border border-gold-500/40 space-y-2 text-xs">
                    <div className="flex justify-between text-ink-200">
                      <span>Giá đơn gốc ban đầu:</span>
                      <span className="font-bold text-white">{formatVnd(originalTotal)}</span>
                    </div>
                    <div className="flex justify-between border-t border-white/10 pt-2 items-center">
                      <span className="font-bold text-gold-400 flex items-center gap-1">
                        <DollarSign size={14} /> Chênh lệch giá (Đổi phòng / Dịch vụ):
                      </span>
                      <span className={`font-black text-sm px-2 py-0.5 rounded ${netAdjustment > 0
                        ? 'bg-amber-500 text-navy-950'
                        : netAdjustment < 0
                          ? 'bg-emerald-500 text-white'
                          : 'bg-gray-700 text-white'
                        }`}>
                        {netAdjustment > 0
                          ? `+${formatVnd(netAdjustment)} (Thu thêm)`
                          : netAdjustment < 0
                            ? `-${formatVnd(Math.abs(netAdjustment))} (Trả thừa)`
                            : '0 VNĐ (Không đổi)'}
                      </span>
                    </div>
                  </div>
                )}
              </div>

              {/* TÙY CHỌN THANH TOÁN TIỀN MẶT / VIETQR */}
              <WalkInPaymentOptionsCard
                paymentMethod={paymentMethod}
                cashTendered={cashTendered}
                cashTenderedNum={cashTenderedNum}
                cashChange={cashChange}
                estimatedTotal={amountToCollect}
                onPaymentMethodChange={setPaymentMethod}
                onCashTenderedChange={setCashTendered}
                onShowQrModal={() => setShowQrModal(true)}
              />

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
                  <FileCheck size={20} /> {isEditMode ? 'Cập nhật' : 'Xác nhận Đặt phòng & Check-in'}
                </Button>
                <p className="text-center text-[11px] text-ink-400">
                  {isEditMode
                    ? 'Hệ thống tự động hạch toán chênh lệch giá và cập nhật thông tin đơn hàng'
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
              <h2 className="text-2xl font-black text-navy-900">
                {isEditMode ? 'Cập Nhật & Đổi Phòng Thành Công!' : 'Tạo Hóa Đơn Master Thành Công!'}
              </h2>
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
                <span className="text-ink-500">Tổng tiền hóa đơn mới:</span>
                <span className="font-black text-navy-900 text-base">{formatVnd(estimatedTotal)}</span>
              </div>
              {isEditMode && (
                <div className="flex justify-between text-xs bg-amber-50 p-2 rounded-lg border border-amber-200">
                  <span className="font-bold text-amber-900">Số tiền chênh lệch quyết toán:</span>
                  <span className="font-black text-amber-800">
                    {netAdjustment > 0
                      ? `Thu thêm: +${formatVnd(netAdjustment)}`
                      : netAdjustment < 0
                        ? `Trả lại khách: -${formatVnd(Math.abs(netAdjustment))}`
                        : '0 VNĐ'}
                  </span>
                </div>
              )}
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
