import React, { useState } from 'react';
import {
  Banknote,
  CheckCircle2,
  CreditCard,
  DoorOpen,
  IdCard,
  LogIn,
  QrCode,
  ShieldCheck,
  Trash2,
  UserPlus,
  Wallet,
  X,
} from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Input, Select } from '@/components/common/Field';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import { datPhongService } from '../../../services';
import { formatVnd } from '@/lib/format';
import type { DatPhongResponse, PhongResponse, CheckInRequest, GuestDeclarationDto } from '../../../types';

interface CheckInDrawerProps {
  booking: DatPhongResponse;
  rooms: PhongResponse[];
  onClose: () => void;
  onSuccess: () => void;
}

const ID_NUMBER_REGEX = /^[0-9A-Za-z]{8,20}$/;

const SAMPLE_OCR_GUESTS = [
  {
    fullName: 'Trần Minh Hoàng',
    idNumber: '001094008899',
    dateOfBirth: '1994-08-12',
    gender: 'MALE' as const,
    nationality: 'Việt Nam',
  },
  {
    fullName: 'Nguyễn Thị Phương Thảo',
    idNumber: '038195001234',
    dateOfBirth: '1995-03-24',
    gender: 'FEMALE' as const,
    nationality: 'Việt Nam',
  },
  {
    fullName: 'David Harrison',
    idNumber: 'PASSPORT-C982341',
    dateOfBirth: '1988-11-05',
    gender: 'MALE' as const,
    nationality: 'Mỹ (USA)',
  },
];

export default function CheckInDrawer({
  booking,
  rooms,
  onClose,
  onSuccess,
}: CheckInDrawerProps) {
  const [selectedPhongId, setSelectedPhongId] = useState<string>(booking.phongId || '');
  const contactIdNumberRequired = !booking.idNumberMasked;
  const [contactIdNumber, setContactIdNumber] = useState(booking.idNumberMasked ?? '');
  const [contactIdNumberError, setContactIdNumberError] = useState<string | null>(null);

  // Danh sách người lưu trú thực tế trong phòng
  const [guests, setGuests] = useState<GuestDeclarationDto[]>([
    {
      fullName: booking.contactName,
      dateOfBirth: '1998-05-15',
      gender: 'MALE',
      idType: 'CCCD',
      idNumber: '',
      nationality: 'Việt Nam',
      permanentAddress: '',
      isPrimaryGuest: true,
    },
  ]);

  // Thanh toán phần còn lại tại quầy
  const remainingAmount = Math.max(0, (booking.estimatedTotal || 0) - (booking.depositAmount || 0));
  const [paymentMethod, setPaymentMethod] = useState<'CASH' | 'POS' | 'VIETQR'>('CASH');
  const [cashTendered, setCashTendered] = useState<string>('');
  const [posMachine, setPosMachine] = useState<string>('POS_01');
  const [posApprovalCode, setPosApprovalCode] = useState<string>('');
  const [posCardType, setPosCardType] = useState<string>('VISA_MASTERCARD');
  const [showQrModal, setShowQrModal] = useState(false);

  const [loading, setLoading] = useState(false);

  const cashTenderedNum = Number(cashTendered) || 0;
  const cashChange = cashTenderedNum - remainingAmount;

  // Thao tác quét CCCD / Passport tự động điền (OCR Demo)
  const handleQuickFillOCR = () => {
    const randomGuest = SAMPLE_OCR_GUESTS[Math.floor(Math.random() * SAMPLE_OCR_GUESTS.length)];
    setContactIdNumber(randomGuest.idNumber);
    setGuests((prev) => {
      const copy = [...prev];
      if (copy.length > 0) {
        copy[0] = {
          ...copy[0],
          fullName: randomGuest.fullName,
          idNumber: randomGuest.idNumber,
          dateOfBirth: randomGuest.dateOfBirth,
          gender: randomGuest.gender,
          nationality: randomGuest.nationality,
        };
      }
      return copy;
    });
    toast.success(`Đã quét CCCD tự động: ${randomGuest.fullName} (${randomGuest.idNumber})`);
  };

  // Thêm khách lưu trú cùng phòng
  const handleAddGuest = () => {
    setGuests((prev) => [
      ...prev,
      {
        fullName: '',
        dateOfBirth: '2000-01-01',
        gender: 'FEMALE',
        idType: 'CCCD',
        idNumber: '',
        nationality: 'Việt Nam',
        isPrimaryGuest: false,
      },
    ]);
  };

  // Xóa khách khỏi danh sách
  const handleRemoveGuest = (index: number) => {
    if (guests.length <= 1) {
      toast.error('Phải giữ lại thông tin người đặt phòng chính!');
      return;
    }
    setGuests((prev) => prev.filter((_, i) => i !== index));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!booking.chiTietDatPhongId) {
      toast.error('Chi tiết đơn đặt phòng không hợp lệ');
      return;
    }
    if (!selectedPhongId) {
      toast.error('Vui lòng chọn số phòng thực tế để gán cho khách!');
      return;
    }

    const trimmedContactId = contactIdNumber.trim();
    if (contactIdNumberRequired && !ID_NUMBER_REGEX.test(trimmedContactId)) {
      setContactIdNumberError('Số CCCD/Hộ chiếu phải từ 8 đến 20 ký tự số/chữ');
      return;
    }
    setContactIdNumberError(null);

    try {
      setLoading(true);

      const request: CheckInRequest = {
        chiTietDatPhongId: booking.chiTietDatPhongId,
        phongId: selectedPhongId,
        contactIdNumber: trimmedContactId,
        danhSachKhach: guests,
      };

      await datPhongService.checkInLuuTru(booking.id, request);
      const assignedRoomObj = rooms.find((r) => r.id === selectedPhongId);
      toast.success(
        `Check-in thành công cho khách ${booking.contactName}! Gán phòng: P.${assignedRoomObj?.roomNumber || ''}`
      );
      onSuccess();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Không thể thực hiện check-in';
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  };

  const selectedRoomObj = rooms.find((r) => r.id === selectedPhongId);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm p-3 sm:p-4 overflow-y-auto">
      <div className="bg-white rounded-3xl max-w-2xl w-full shadow-2xl space-y-4 max-h-[92vh] overflow-y-auto border border-cream-200">
        {/* HEADER BAR 5-STAR */}
        <div className="bg-navy-900 p-5 rounded-t-3xl text-white flex items-center justify-between relative overflow-hidden">
          <div className="relative z-10 flex items-center gap-3">
            <div className="h-10 w-10 rounded-2xl bg-gold-500/20 border border-gold-400/30 flex items-center justify-center text-gold-400">
              <LogIn size={22} />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="text-xs font-mono font-bold text-gold-400 bg-gold-500/10 px-2 py-0.5 rounded border border-gold-500/20">
                  #{booking.bookingCode}
                </span>
                <span className="text-xs text-ink-300">
                  {booking.hangPhongName || 'Hạng phòng Luxury'}
                </span>
              </div>
              <h2 className="text-lg font-bold text-white mt-0.5">
                Check-In & Thu Tiền Tại Quầy
              </h2>
            </div>
          </div>

          <div className="flex items-center gap-2 relative z-10">
            <Button
              type="button"
              variant="outline"
              onClick={handleQuickFillOCR}
              className="bg-white/10 hover:bg-white/20 text-white border-white/20 text-xs flex items-center gap-1.5"
            >
              <IdCard size={15} className="text-gold-400" /> Quét CCCD (OCR)
            </Button>
            <button
              type="button"
              onClick={onClose}
              className="text-ink-300 hover:text-white p-1.5 rounded-full hover:bg-white/10 transition-colors"
            >
              <X size={20} />
            </button>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="p-5 space-y-5">
          {/* TỔNG QUAN ĐƠN ONLINE */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-cream-50 p-3.5 rounded-2xl border border-cream-200 text-xs">
            <div>
              <span className="text-ink-400 block text-[11px]">Trưởng đoàn / Người đặt:</span>
              <span className="font-bold text-navy-900">{booking.contactName}</span>
            </div>
            <div>
              <span className="text-ink-400 block text-[11px]">Số điện thoại:</span>
              <span className="font-semibold text-navy-900">{booking.contactPhone || '—'}</span>
            </div>
            <div>
              <span className="text-ink-400 block text-[11px]">Ngày ở:</span>
              <span className="font-semibold text-navy-900">{booking.checkInDate} ➔ {booking.checkOutDate}</span>
            </div>
            <div>
              <span className="text-ink-400 block text-[11px]">Số khách:</span>
              <span className="font-bold text-gold-700">{booking.numAdults} Người lớn {booking.numChildren > 0 ? `, ${booking.numChildren} Trẻ em` : ''}</span>
            </div>
          </div>

          {/* BƯỚC 1: GÁN SỐ PHÒNG THỰC TẾ */}
          <div className="bg-emerald-50/70 p-4 rounded-2xl border border-emerald-200 space-y-2">
            <div className="flex items-center justify-between">
              <label className="text-xs font-bold text-emerald-950 uppercase tracking-wider flex items-center gap-1.5">
                <DoorOpen size={16} className="text-emerald-700" /> 1. Chọn Số Phòng Thực Tế Để Gán Cho Khách *
              </label>
              {selectedRoomObj && (
                <span className="text-[11px] font-bold bg-emerald-600 text-white px-2.5 py-0.5 rounded-full flex items-center gap-1 shadow-sm">
                  <CheckCircle2 size={13} /> Đã chọn Phòng {selectedRoomObj.roomNumber}
                </span>
              )}
            </div>

            {(() => {
              const matchingRooms = rooms.filter(
                (r) =>
                  (!booking.hangPhongId || r.hangPhongId === booking.hangPhongId) &&
                  (r.occupancyStatus === 'VACANT' || r.id === selectedPhongId)
              );

              return (
                <div className="space-y-1.5">
                  <select
                    value={selectedPhongId}
                    onChange={(e) => setSelectedPhongId(e.target.value)}
                    className="w-full p-2.5 bg-white border border-emerald-300 rounded-xl text-xs font-semibold text-navy-900 focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                    required
                  >
                    <option value="">-- Chọn phòng thực tế thuộc hạng {booking.hangPhongName || 'phòng'} --</option>
                    {matchingRooms.map((r) => (
                      <option key={r.id} value={r.id}>
                        Phòng {r.roomNumber} (Tầng {r.floorNo} · {r.housekeepingStatus === 'CLEAN' ? 'Đã dọn sạch' : 'Chưa dọn'} · {r.occupancyStatus === 'VACANT' ? 'Phòng Trống' : 'Đang có khách'})
                      </option>
                    ))}
                  </select>

                  {matchingRooms.length === 0 && (
                    <p className="text-[11px] font-medium text-amber-800 bg-amber-50 p-2 rounded-lg border border-amber-200">
                      ⚠️ Hiện chưa có phòng trống sạch sẵn sàng thuộc hạng phòng{' '}
                      <strong>{booking.hangPhongName || 'này'}</strong>. Vui lòng kiểm tra lại sơ đồ phòng hoặc đổi phòng thích hợp.
                    </p>
                  )}
                </div>
              );
            })()}
          </div>

          {/* BƯỚC 2: CCCD & KHAI BÁO LƯU TRÚ THEO NĐ 356 */}
          <div className="space-y-3 pt-1">
            <div className="flex items-center justify-between border-b border-cream-200 pb-2">
              <h3 className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
                <ShieldCheck size={16} className="text-gold-600" /> 2. Khai Báo Lưu Trú Khách Hàng (Luật Cư Trú & NĐ 356)
              </h3>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={handleAddGuest}
                className="text-xs flex items-center gap-1 border-cream-300 hover:border-gold-500"
              >
                <UserPlus size={14} /> Thêm người ở cùng
              </Button>
            </div>

            {/* CCCD NGƯỜI ĐẶT CHÍNH */}
            <div className="bg-cream-50 p-3 rounded-xl border border-cream-200 space-y-2">
              <label className="text-xs font-bold text-navy-900 flex items-center gap-1">
                Số CCCD / Hộ chiếu người đặt chính {contactIdNumberRequired && '*'}
              </label>
              <Input
                placeholder={
                  contactIdNumberRequired
                    ? 'Nhập số CCCD/Passport đối chiếu từ giấy tờ gốc khách xuất trình'
                    : 'Số CCCD đã lưu — chỉ sửa khi phát hiện sai sót'
                }
                value={contactIdNumber}
                onChange={(e) => {
                  setContactIdNumber(e.target.value);
                  if (contactIdNumberError) setContactIdNumberError(null);
                }}
                error={contactIdNumberError ?? undefined}
                required={contactIdNumberRequired}
              />
            </div>

            {/* DANH SÁCH KHÁCH LƯU TRÚ THỰC TẾ */}
            <div className="space-y-2.5 max-h-[200px] overflow-y-auto scroll-thin pr-1">
              {guests.map((g, idx) => (
                <div key={idx} className="p-3 border border-cream-200 rounded-xl bg-white space-y-2 text-xs relative">
                  <div className="flex justify-between items-center pb-1">
                    <span className="font-bold text-navy-900 text-[11px] bg-cream-100 px-2 py-0.5 rounded">
                      Khách {idx + 1}: {g.isPrimaryGuest ? 'Trưởng đoàn (Người đặt chính)' : 'Thành viên ở cùng'}
                    </span>
                    {guests.length > 1 && (
                      <button
                        type="button"
                        onClick={() => handleRemoveGuest(idx)}
                        className="text-red-500 hover:text-red-700 p-0.5 rounded"
                        title="Xóa người này"
                      >
                        <Trash2 size={15} />
                      </button>
                    )}
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    <Input
                      label="Họ và tên *"
                      value={g.fullName}
                      onChange={(e) => {
                        const copy = [...guests];
                        copy[idx].fullName = e.target.value;
                        setGuests(copy);
                      }}
                      required
                    />
                    <Input
                      label="Số CCCD / Passport *"
                      placeholder="Dùng khai báo công an"
                      value={g.idNumber}
                      onChange={(e) => {
                        const copy = [...guests];
                        copy[idx].idNumber = e.target.value;
                        setGuests(copy);
                      }}
                      required
                    />
                  </div>

                  <div className="grid grid-cols-3 gap-2">
                    <Input
                      label="Ngày sinh"
                      type="date"
                      value={g.dateOfBirth}
                      onChange={(e) => {
                        const copy = [...guests];
                        copy[idx].dateOfBirth = e.target.value;
                        setGuests(copy);
                      }}
                    />
                    <div>
                      <label className="block text-[11px] font-semibold text-ink-600 mb-1">Giới tính</label>
                      <Select
                        value={g.gender}
                        onChange={(e) => {
                          const copy = [...guests];
                          copy[idx].gender = e.target.value as 'MALE' | 'FEMALE' | 'OTHER';
                          setGuests(copy);
                        }}
                      >
                        <option value="MALE">Nam</option>
                        <option value="FEMALE">Nữ</option>
                        <option value="OTHER">Khác</option>
                      </Select>
                    </div>
                    <Input
                      label="Quốc tịch"
                      value={g.nationality || 'Việt Nam'}
                      onChange={(e) => {
                        const copy = [...guests];
                        copy[idx].nationality = e.target.value;
                        setGuests(copy);
                      }}
                    />
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* BƯỚC 3: THANH TOÁN PHẦN CÒN LẠI TẠI QUẦY */}
          <div className="space-y-3 pt-1">
            <div className="border-t border-cream-200 pt-3">
              <h3 className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
                <Wallet size={16} className="text-gold-600" /> 3. Thanh Toán Số Tiền Còn Lại Tại Quầy Lễ Tân
              </h3>
            </div>

            {/* BẢNG TÍNH TIỀN CÒN LẠI */}
            <div className="rounded-2xl bg-navy-900 p-4 text-white space-y-2 text-xs">
              <div className="flex justify-between text-ink-300">
                <span>Tổng giá trị đơn đặt phòng:</span>
                <span className="font-bold text-white">{formatVnd(booking.estimatedTotal || 0)}</span>
              </div>
              <div className="flex justify-between text-emerald-400">
                <span>Đã cọc trực tuyến (Online Paid):</span>
                <span className="font-bold">-{formatVnd(booking.depositAmount || 0)}</span>
              </div>
              <div className="border-t border-white/20 pt-2 flex items-center justify-between">
                <div>
                  <p className="text-xs font-black uppercase text-gold-400">Số tiền cần thu còn lại tại quầy</p>
                </div>
                <span className="font-serif text-xl font-black text-gold-400">
                  {formatVnd(remainingAmount)}
                </span>
              </div>
            </div>

            {/* PHƯƠNG THỨC THU TIỀN CÒN LẠI */}
            {remainingAmount > 0 && (
              <div className="rounded-xl bg-cream-50 p-3.5 border border-cream-200 space-y-3">
                <div className="grid grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('CASH')}
                    className={`p-2 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${paymentMethod === 'CASH'
                      ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                      : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
                      }`}
                  >
                    <Banknote size={16} /> Tiền mặt
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('POS')}
                    className={`p-2 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${paymentMethod === 'POS'
                      ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                      : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
                      }`}
                  >
                    <CreditCard size={16} /> Quẹt thẻ POS
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('VIETQR')}
                    className={`p-2 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${paymentMethod === 'VIETQR'
                      ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                      : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
                      }`}
                  >
                    <QrCode size={16} /> VietQR (CK)
                  </button>
                </div>

                {/* CASH */}
                {paymentMethod === 'CASH' && (
                  <div className="space-y-2 pt-1 text-xs">
                    <Input
                      label="Tiền khách đưa tại quầy (VNĐ)"
                      type="number"
                      placeholder={`Ví dụ: ${remainingAmount}`}
                      value={cashTendered}
                      onChange={(e) => setCashTendered(e.target.value)}
                    />
                    <div className="flex flex-wrap gap-1">
                      <button
                        type="button"
                        onClick={() => setCashTendered(String(remainingAmount))}
                        className="px-2 py-0.5 bg-white border border-cream-300 rounded text-[11px] font-bold text-navy-900 hover:border-gold-500"
                      >
                        Đủ tiền ({formatVnd(remainingAmount)})
                      </button>
                      {[500000, 1000000, 2000000, 5000000].map((amt) => (
                        <button
                          key={amt}
                          type="button"
                          onClick={() => setCashTendered(String(amt))}
                          className="px-2 py-0.5 bg-white border border-cream-300 rounded text-[11px] font-medium text-ink-700 hover:border-gold-500"
                        >
                          {formatVnd(amt)}
                        </button>
                      ))}
                    </div>
                    {cashTenderedNum > 0 && (
                      <div
                        className={`p-2.5 rounded-lg border text-xs font-bold flex justify-between items-center ${cashChange >= 0
                          ? 'bg-emerald-50 border-emerald-300 text-emerald-900'
                          : 'bg-red-50 border-red-300 text-red-900'
                          }`}
                      >
                        <span>{cashChange >= 0 ? 'Tiền thừa trả lại khách:' : 'Còn thiếu:'}</span>
                        <span className="text-sm font-black">{formatVnd(Math.abs(cashChange))}</span>
                      </div>
                    )}
                  </div>
                )}

                {/* POS */}
                {paymentMethod === 'POS' && (
                  <div className="space-y-2 pt-1 text-xs">
                    <div className="grid grid-cols-2 gap-2">
                      <Select value={posMachine} onChange={(e) => setPosMachine(e.target.value)}>
                        <option value="POS_01">Máy POS 01 (Quầy Sảnh)</option>
                        <option value="POS_02">Máy POS 02 (VIP Desk)</option>
                        <option value="POS_WIRELESS">Máy POS Cầm tay</option>
                      </Select>
                      <Select value={posCardType} onChange={(e) => setPosCardType(e.target.value)}>
                        <option value="VISA_MASTERCARD">Visa / Mastercard / JCB</option>
                        <option value="NAPAS">Napas Thẻ ATM</option>
                      </Select>
                    </div>
                    <Input
                      placeholder="Nhập mã Trace Code (VD: TRACE-892341)"
                      value={posApprovalCode}
                      onChange={(e) => setPosApprovalCode(e.target.value)}
                    />
                  </div>
                )}

                {/* VIETQR */}
                {paymentMethod === 'VIETQR' && (
                  <div className="p-2.5 bg-white rounded-lg border border-cream-200 text-xs space-y-2">
                    <p className="text-ink-600">
                      Tạo mã QR Ngân hàng thu nốt số tiền còn lại <strong>{formatVnd(remainingAmount)}</strong>.
                    </p>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      className="w-full flex items-center justify-center gap-1.5 text-xs text-navy-900 border-navy-900"
                      onClick={() => setShowQrModal(true)}
                    >
                      <QrCode size={16} /> Quét VietQR Thu Tiền Còn Lại
                    </Button>
                  </div>
                )}
              </div>
            )}
          </div>

          {/* ACTION BUTTONS */}
          <div className="flex justify-end gap-3 pt-3 border-t border-cream-200">
            <Button type="button" variant="outline" onClick={onClose} className="text-xs">
              Đóng & Hủy
            </Button>
            <Button
              type="submit"
              loading={loading}
              className="bg-gold-600 hover:bg-gold-700 text-navy-950 font-black text-xs flex items-center gap-1.5 shadow-md"
            >
              <LogIn size={16} /> Xác Nhận Check-In & Bàn Giao Phòng
            </Button>
          </div>
        </form>
      </div>

      {/* MODAL VIETQR */}
      {showQrModal && (
        <Dialog open onOpenChange={() => setShowQrModal(false)}>
          <DialogContent className="max-w-md p-6">
            <div className="flex justify-between items-center pb-3 border-b border-cream-200">
              <h3 className="font-bold text-navy-900">Mã VietQR Thu Tiền Còn Lại</h3>
              <button onClick={() => setShowQrModal(false)} className="text-ink-400 hover:text-navy-900">
                <X size={20} />
              </button>
            </div>
            <div className="py-4">
              <BankTransferDetails
                amount={remainingAmount}
                transferContent={`THANH TOAN DON ${booking.bookingCode}`}
                amountLabel="Số tiền cần thu nốt tại quầy"
              />
            </div>
            <Button className="w-full" onClick={() => setShowQrModal(false)}>
              Đã thu tiền thành công
            </Button>
          </DialogContent>
        </Dialog>
      )}
    </div>
  );
}
