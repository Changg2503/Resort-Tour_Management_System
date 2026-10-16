/**
 * Trang Checkout / Thanh toán Đặt phòng theo chuẩn Vinpearl UI.
 *
 * @trace UC07 | POST /api/dat-phong
 */
import { useEffect, useState } from 'react';
import { useLocation, useNavigate, Link } from 'react-router-dom';
import { toast } from 'sonner';
import { Check, ShieldCheck, CreditCard, ChevronRight, User } from 'lucide-react';
import { useAuth } from '@/context/useAuth';
import { formatVnd } from '@/lib/format';
import { datPhongService } from '@/services/datPhongService';
import { getErrorMessage } from '@/services/http';
import type { HangPhongResponse } from '@/types';
import { RESORT_NAME } from '@/constants/system.constant';
import PATH from '@/configs/path';

/** Thời gian đếm ngược giữ chỗ (8 phút = 480 giây) */
const BOOKING_TIMEOUT_SECONDS = 480;
const STORAGE_EXPIRES_KEY = 'phucnguyen_booking_expires_at';

interface BookingLocationState {
  selectedRooms: HangPhongResponse[];
  checkInDate: string;
  checkOutDate: string;
  numAdults: number;
  numChildren: number;
  numInfants: number;
  totalPrice: number;
}

export default function BookingPayment() {
  const location = useLocation();
  const navigate = useNavigate();
  const { user, isAuthenticated } = useAuth();

  const [bookingState] = useState<BookingLocationState | null>(() => {
    if (location.state && (location.state as BookingLocationState).selectedRooms?.length) {
      return location.state as BookingLocationState;
    }
    try {
      const saved = sessionStorage.getItem('phucnguyen_booking_checkout_data');
      if (saved) {
        return JSON.parse(saved) as BookingLocationState;
      }
    } catch {
      // ignore
    }
    return null;
  });

  // Form State
  const [fullName, setFullName] = useState(() => user?.fullName || '');
  const [email, setEmail] = useState(user?.email || '');
  const [phone, setPhone] = useState(user?.phone || '');
  const [isGuestStaying, setIsGuestStaying] = useState(true);
  const [consentAccepted, setConsentAccepted] = useState(true);

  // Payment Method State
  const [paymentMethod, setPaymentMethod] = useState<'ATM' | 'VISA' | 'VNPAY'>('VNPAY');
  const [submitting, setSubmitting] = useState(false);
  const [isSuccess, setIsSuccess] = useState(false);
  const [createdBookingCodes, setCreatedBookingCodes] = useState<string[]>([]);

  // Countdown timer state with persistence across page refreshes
  const [timeLeft, setTimeLeft] = useState<number>(() => {
    try {
      const savedExpiresAt = sessionStorage.getItem(STORAGE_EXPIRES_KEY);
      if (savedExpiresAt) {
        const remaining = Math.max(0, Math.floor((parseInt(savedExpiresAt, 10) - Date.now()) / 1000));
        // Nếu mốc cũ còn hợp lệ và không vượt quá cấu hình BOOKING_TIMEOUT_SECONDS hiện tại
        if (remaining > 0 && remaining <= BOOKING_TIMEOUT_SECONDS) {
          return remaining;
        }
      }
    } catch {
      // ignore
    }
    const newExpiresAt = Date.now() + BOOKING_TIMEOUT_SECONDS * 1000;
    try {
      sessionStorage.setItem(STORAGE_EXPIRES_KEY, String(newExpiresAt));
    } catch {
      // ignore
    }
    return BOOKING_TIMEOUT_SECONDS;
  });

  const [showTimeoutModal, setShowTimeoutModal] = useState<boolean>(() => {
    try {
      const savedExpiresAt = sessionStorage.getItem(STORAGE_EXPIRES_KEY);
      if (savedExpiresAt) {
        const remaining = Math.floor((parseInt(savedExpiresAt, 10) - Date.now()) / 1000);
        return remaining <= 0;
      }
    } catch {
      // ignore
    }
    return false;
  });

  // Countdown timer effect
  useEffect(() => {
    if (isSuccess || showTimeoutModal) return;

    const tick = () => {
      try {
        const savedExpiresAt = sessionStorage.getItem(STORAGE_EXPIRES_KEY);
        if (savedExpiresAt) {
          const expiresAt = parseInt(savedExpiresAt, 10);
          const remaining = Math.max(0, Math.floor((expiresAt - Date.now()) / 1000));
          if (remaining <= 0) {
            setTimeLeft(0);
            setShowTimeoutModal(true);
            return;
          }
          if (remaining <= BOOKING_TIMEOUT_SECONDS) {
            setTimeLeft(remaining);
            return;
          } else {
            // Trường hợp vừa đổi BOOKING_TIMEOUT_SECONDS trong code nhỏ hơn giá trị cũ trong storage
            const resetExpiresAt = Date.now() + BOOKING_TIMEOUT_SECONDS * 1000;
            sessionStorage.setItem(STORAGE_EXPIRES_KEY, String(resetExpiresAt));
            setTimeLeft(BOOKING_TIMEOUT_SECONDS);
            return;
          }
        }
      } catch {
        // ignore
      }

      setTimeLeft((prev) => {
        if (prev <= 1) {
          setShowTimeoutModal(true);
          return 0;
        }
        return prev - 1;
      });
    };

    tick();
    const timer = setInterval(tick, 1000);

    return () => clearInterval(timer);
  }, [isSuccess, showTimeoutModal]);

  if (!bookingState || !bookingState.selectedRooms || bookingState.selectedRooms.length === 0) {
    return (
      <div className="container-page py-20 text-center">
        <h2 className="text-2xl font-bold text-ink-900">Không tìm thấy thông tin phòng đã chọn</h2>
        <p className="mt-2 text-ink-600">Vui lòng quay lại danh sách phòng để chọn phòng trước khi thanh toán.</p>
        <Link to={PATH.ROOMS} className="btn-cta mt-6 inline-block">
          Quay lại danh sách phòng
        </Link>
      </div>
    );
  }

  const { selectedRooms, checkInDate, checkOutDate, numAdults, numChildren, numInfants } = bookingState;

  // Calculate nights
  const checkIn = new Date(checkInDate);
  const checkOut = new Date(checkOutDate);
  const nights = Math.max(1, Math.round((checkOut.getTime() - checkIn.getTime()) / (1000 * 3600 * 24)));

  // Calculate price sums
  const totalPerNightSum = selectedRooms.reduce((sum, r) => sum + Number(r.basePrice || 0), 0);
  const grandTotal = totalPerNightSum * nights;

  const handleSubmitBooking = async (e: React.FormEvent) => {
    e.preventDefault();

    if (!fullName.trim()) {
      toast.error('Vui lòng nhập Họ và tên');
      return;
    }
    if (!phone.trim() || !/^0[0-9]{9,10}$/.test(phone)) {
      toast.error('Vui lòng nhập Số điện thoại liên hệ hợp lệ');
      return;
    }
    if (!consentAccepted) {
      toast.error('Bạn cần đồng ý với Điều khoản xử lý dữ liệu cá nhân');
      return;
    }

    setSubmitting(true);

    try {
      const generatedCodes: string[] = [];

      // Create single merged booking for all selected rooms
      const hangPhongIds = selectedRooms.map((r) => r.id);
      const res = await datPhongService.taoDatPhong({
        hangPhongId: hangPhongIds[0],
        hangPhongIds,
        contactName: fullName.trim(),
        contactEmail: email.trim() || undefined,
        contactPhone: phone.trim(),
        checkInDate,
        checkOutDate,
        numAdults,
        numChildren,
        consentAccepted: true,
      });

      if (res.bookingCode) {
        generatedCodes.push(res.bookingCode);
      }

      setCreatedBookingCodes(generatedCodes);
      setIsSuccess(true);
      try {
        sessionStorage.removeItem(STORAGE_EXPIRES_KEY);
        sessionStorage.removeItem('phucnguyen_booking_checkout_data');
      } catch {
        // ignore
      }
      toast.success('Đặt phòng & Thanh toán 100% thành công!');
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  // Format timer minutes and seconds (e.g., 8:22)
  const formatTimer = (seconds: number) => {
    const mins = Math.floor(seconds / 60);
    const secs = seconds % 60;
    return `${mins}:${secs < 10 ? '0' : ''}${secs}`;
  };

  const searchParamsBack = new URLSearchParams({
    checkIn: checkInDate,
    checkOut: checkOutDate,
    rooms: selectedRooms.length.toString(),
    adults: numAdults.toString(),
    children: numChildren.toString(),
    infants: numInfants.toString(),
  }).toString();

  const handleReloadPage = () => {
    try {
      sessionStorage.removeItem(STORAGE_EXPIRES_KEY);
      sessionStorage.removeItem('phucnguyen_booking_checkout_data');
    } catch {
      // ignore
    }
    navigate(`${PATH.ROOMS}?${searchParamsBack}`, { state: { selectedRooms } });
  };

  if (isSuccess) {
    return (
      <div className="container-page py-16">
        <div className="mx-auto max-w-xl rounded-2xl border border-cream-200 bg-white p-8 text-center shadow-lg sm:p-10">
          <div className="mx-auto flex h-20 w-20 items-center justify-center rounded-full bg-emerald-50 text-emerald-600 ring-8 ring-emerald-50/50 shadow-xs mb-4">
            <Check size={40} strokeWidth={2.5} />
          </div>

          <h2 className="text-2xl font-bold font-serif text-ink-900 sm:text-3xl">Đặt phòng thành công!</h2>
          <p className="mt-2 text-sm text-ink-600">
            Cảm ơn bạn đã lựa chọn lưu trú tại <span className="font-semibold text-ink-800">{RESORT_NAME}</span>.
          </p>

          <div className="my-6 rounded-xl border border-gold-200 bg-cream-50/80 p-5 text-left shadow-2xs">
            <p className="text-xs font-bold text-gold-700 uppercase tracking-wider">Mã đơn đặt phòng của bạn:</p>
            <div className="mt-2.5 flex flex-wrap gap-2">
              {createdBookingCodes.map((code) => (
                <span key={code} className="rounded-md bg-white px-3.5 py-1.5 font-mono text-sm font-bold text-ink-900 border border-gold-300 shadow-2xs">
                  {code}
                </span>
              ))}
            </div>
            <p className="mt-3.5 text-xs text-ink-500 leading-relaxed border-t border-cream-200 pt-3">
              Thông tin xác nhận &amp; hóa đơn chi tiết đã được gửi tới email <span className="font-semibold text-ink-800">{email}</span>.
            </p>
          </div>

          <div className="mt-8 flex flex-col sm:flex-row items-center justify-center gap-3">
            {isAuthenticated && (
              <Link
                to={PATH.MY_BOOKINGS}
                className="inline-flex h-12 w-full sm:w-auto min-w-[200px] items-center justify-center rounded-full bg-gold-500 px-6 text-sm font-bold text-white shadow-md transition hover:bg-gold-600 active:scale-95"
              >
                Xem đơn hàng của tôi
              </Link>
            )}
            <Link
              to={PATH.HOME}
              className="inline-flex h-12 w-full sm:w-auto min-w-[160px] items-center justify-center rounded-full border border-ink-300 bg-white px-6 text-sm font-semibold text-ink-700 shadow-2xs transition hover:border-gold-500 hover:text-gold-600 active:scale-95"
            >
              Về trang chủ
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <>
      {/* Timeout Modal overlay matching Vinpearl Image 3 */}
      {showTimeoutModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-xs p-4 animate-in fade-in duration-200">
          <div className="mx-auto max-w-lg w-full rounded-2xl bg-white p-8 text-center shadow-2xl animate-in zoom-in-95 duration-200">
            {/* Logo / Brand Icon */}
            <div className="flex justify-center mb-4">
              <div className="flex flex-col items-center">
                <svg className="w-12 h-12 text-gold-500" viewBox="0 0 24 24" fill="currentColor">
                  <path d="M12 2L15 9H22L16.5 13.5L18.5 21L12 16.5L5.5 21L7.5 13.5L2 9H9L12 2Z" />
                </svg>
                <span className="mt-2 text-lg font-serif font-bold tracking-widest text-gold-600 uppercase">
                  PHUCNGUYEN
                </span>
              </div>
            </div>

            <h2 className="text-2xl font-bold text-ink-900 sm:text-3xl">Chào mừng bạn đã quay lại!</h2>
            <p className="mt-3 text-sm text-ink-600 leading-relaxed max-w-md mx-auto">
              Giá phòng có thể đã thay đổi, vui lòng tải lại trang để có cập nhật giá mới nhất
            </p>

            <button
              type="button"
              onClick={handleReloadPage}
              className="mt-8 w-full sm:w-auto px-10 py-3.5 rounded-lg bg-gold-500 hover:bg-gold-600 text-white font-bold text-sm tracking-wider uppercase transition shadow-md active:scale-95 cursor-pointer"
            >
              TẢI LẠI TRANG
            </button>
          </div>
        </div>
      )}

      {/* Header Stepper Bar matching Vinpearl Image 2 */}
      <div className="border-b border-cream-200 bg-white py-4 shadow-2xs">
        <div className="container-page flex items-center justify-between">
          <div className="flex items-center gap-2 text-sm font-medium">
            <Link
              to={`${PATH.ROOMS}?${searchParamsBack}`}
              state={{ selectedRooms }}
              className="flex items-center gap-1.5 text-emerald-600 hover:underline"
            >
              <span className="flex h-5 w-5 items-center justify-center rounded-full bg-emerald-600 text-[10px] text-white">✓</span>
              <span>1. Chọn phòng</span>
            </Link>
            <ChevronRight size={16} className="text-ink-300" />
            <span className="flex items-center gap-1.5 font-bold text-gold-600">
              <span className="flex h-5 w-5 items-center justify-center rounded-full bg-gold-500 text-[10px] text-white">2</span>
              <span>Thanh toán</span>
            </span>
          </div>

        </div>
      </div>

      <div className="container-page py-8">
        <div className="grid grid-cols-1 gap-8 lg:grid-cols-12 lg:items-start">
          {/* Main Content Column (65% width) */}
          <div className="lg:col-span-8 space-y-6">
            <form onSubmit={handleSubmitBooking} className="space-y-6">
              {/* Section 1: Thông tin người đặt chỗ */}
              <div className="rounded-xl border border-cream-200 bg-white p-6 shadow-xs">
                <div className="flex items-center justify-between border-b border-cream-200 pb-3">
                  <h3 className="text-base font-bold text-ink-900 flex items-center gap-2">
                    <User size={18} className="text-gold-600" /> Thông tin người đặt chỗ
                  </h3>
                  <span className="text-xs text-ink-400 italic"></span>
                </div>

                <div className="mt-5 space-y-4">
                  {/* Họ và tên */}
                  <div>
                    <label className="block text-xs font-semibold text-ink-700 mb-1.5">
                      Họ và tên *
                    </label>
                    <input
                      type="text"
                      placeholder="Ví dụ: Nguyễn Văn A"
                      value={fullName}
                      onChange={(e) => setFullName(e.target.value)}
                      className="w-full rounded-lg border border-cream-300 px-3.5 py-2.5 text-sm outline-none transition focus:border-gold-500 focus:ring-1 focus:ring-gold-500/20"
                      required
                    />
                  </div>

                  {/* Email & Điện thoại */}
                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <div>
                      <label className="block text-xs font-semibold text-ink-700 mb-1.5">
                        Email nhận thông tin đơn hàng *
                      </label>
                      <input
                        type="email"
                        placeholder="example@gmail.com"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        className="w-full rounded-lg border border-cream-300 px-3.5 py-2.5 text-sm outline-none transition focus:border-gold-500 focus:ring-1 focus:ring-gold-500/20"
                        required
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-semibold text-ink-700 mb-1.5">
                        Điện thoại *
                      </label>
                      <div className="flex">
                        <span className="flex items-center rounded-l-lg border border-r-0 border-cream-300 bg-cream-100 px-3.5 text-xs font-semibold text-ink-600">
                          +84
                        </span>
                        <input
                          type="tel"
                          placeholder="0912345678"
                          value={phone}
                          onChange={(e) => setPhone(e.target.value)}
                          className="w-full rounded-r-lg border border-cream-300 px-3.5 py-2.5 text-sm outline-none transition focus:border-gold-500 focus:ring-1 focus:ring-gold-500/20"
                          required
                        />
                      </div>
                    </div>
                  </div>

                  {/* Checkbox: Tôi là khách lưu trú */}
                  <label className="flex items-center gap-2.5 text-xs font-medium text-ink-800 cursor-pointer pt-1">
                    <input
                      type="checkbox"
                      checked={isGuestStaying}
                      onChange={(e) => setIsGuestStaying(e.target.checked)}
                      className="h-4 w-4 rounded border-cream-300 text-gold-500 focus:ring-gold-500"
                    />
                    <span>Tôi là khách lưu trú trực tiếp</span>
                  </label>

                  {/* Consent NĐ 356/2025 */}
                  <div className="rounded-lg bg-cream-50/80 border border-gold-200/80 p-3.5 text-xs text-ink-700">
                    <label className="flex items-start gap-2.5 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={consentAccepted}
                        onChange={(e) => setConsentAccepted(e.target.checked)}
                        className="h-4 w-4 rounded border-cream-300 text-gold-500 focus:ring-gold-500 shrink-0 mt-0.5"
                      />
                      <ShieldCheck size={18} className="text-gold-600 shrink-0 mt-0.5" />
                      <span className="leading-relaxed">
                        Tôi đồng ý cho phép Khách sạn xử lý và bảo vệ dữ liệu cá nhân theo quy định tại Nghị định 356/2025/NĐ-CP &amp; Luật Cư trú.
                      </span>
                    </label>
                  </div>
                </div>
              </div>

              {/* Section 2: Phương thức thanh toán (Thanh toán 100%) */}
              <div className="rounded-xl border border-cream-200 bg-white p-6 shadow-xs">
                <div className="flex items-center justify-between border-b border-cream-200 pb-3">
                  <h3 className="text-base font-bold text-ink-900 flex items-center gap-2">
                    <CreditCard size={18} className="text-gold-600" /> Phương thức thanh toán
                  </h3>
                  <span className="text-xs font-semibold text-emerald-600 flex items-center gap-1">
                    <ShieldCheck size={14} /> An toàn &amp; Bảo mật
                  </span>
                </div>

                <div className="mt-4 space-y-3">
                  <label className="flex items-center justify-between rounded-lg border border-cream-200 p-4 cursor-pointer transition hover:border-gold-400">
                    <div className="flex items-center gap-3">
                      <input
                        type="radio"
                        name="payment"
                        value="VNPAY"
                        checked={paymentMethod === 'VNPAY'}
                        onChange={() => setPaymentMethod('VNPAY')}
                        className="text-gold-500 focus:ring-gold-500"
                      />
                      <div>
                        <p className="text-sm font-semibold text-ink-800">Chuyển khoản ngân hàng</p>
                        <p className="text-xs text-ink-500">Quét mã QR thanh toán 100% giá trị đơn hàng</p>
                      </div>
                    </div>
                    <CreditCard size={24} className="text-gold-600" />
                  </label>

                  <label
                    onClick={(e) => {
                      e.preventDefault();
                      toast.info('Phương thức thanh toán đang phát triển!');
                    }}
                    className="flex items-center justify-between rounded-lg border border-cream-200 p-4 cursor-pointer transition hover:border-gold-400"
                  >
                    <div className="flex items-center gap-3">
                      <input
                        type="radio"
                        name="payment"
                        value="ATM"
                        checked={paymentMethod === 'ATM'}
                        onChange={() => { }}
                        className="text-gold-500 focus:ring-gold-500"
                      />
                      <div>
                        <p className="text-sm font-semibold text-ink-800">Thẻ/Tài khoản ngân hàng nội địa</p>
                        <p className="text-xs text-ink-500">Thanh toán qua cổng ATM nội địa (NapAS)</p>
                      </div>
                    </div>
                  </label>

                  <label
                    onClick={(e) => {
                      e.preventDefault();
                      toast.info('Phương thức thanh toán đang phát triển!');
                    }}
                    className="flex items-center justify-between rounded-lg border border-cream-200 p-4 cursor-pointer transition hover:border-gold-400"
                  >
                    <div className="flex items-center gap-3">
                      <input
                        type="radio"
                        name="payment"
                        value="VISA"
                        checked={paymentMethod === 'VISA'}
                        onChange={() => { }}
                        className="text-gold-500 focus:ring-gold-500"
                      />
                      <div>
                        <p className="text-sm font-semibold text-ink-800">Thẻ tín dụng / ghi nợ quốc tế</p>
                        <p className="text-xs text-ink-500">Visa, MasterCard, JCB</p>
                      </div>
                    </div>
                  </label>
                </div>

                <div className="mt-6">
                  <button
                    type="submit"
                    disabled={submitting}
                    className="w-full rounded-lg bg-gold-500 py-3.5 text-sm font-bold text-white shadow-md transition hover:bg-gold-600 active:scale-95 disabled:opacity-50 disabled:cursor-not-allowed"
                  >
                    {submitting ? 'Đang xử lý thanh toán…' : `Xác nhận & Thanh toán ${formatVnd(grandTotal)}`}
                  </button>
                </div>
              </div>
            </form>
          </div>

          {/* Right Column: Sticky Sidebar "Chuyến đi" (35% width) with Vinpearl Image 2 Countdown Timer */}
          <div className="lg:col-span-4">
            <div className="sticky top-6 rounded-xl border border-cream-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between border-b border-cream-200 pb-3">
                <h3 className="text-base font-bold text-ink-900">
                  Chuyến đi
                </h3>
                {/* 10-Minute Countdown Timer matching Image 2 */}
                <span className="text-sm font-bold text-gold-600 font-mono tracking-wider">
                  {formatTimer(timeLeft)}
                </span>
              </div>

              <div className="mt-4 space-y-4">
                <div>
                  <h4 className="text-sm font-bold text-ink-800">{RESORT_NAME} Phú Quốc</h4>
                  <p className="mt-1 text-xs text-ink-600 font-medium">
                    {checkInDate} → {checkOutDate} ({nights} Đêm)
                  </p>
                  <p className="mt-0.5 text-xs text-ink-500">
                    {selectedRooms.length} Phòng · {numAdults} Người lớn
                    {numChildren > 0 ? `, ${numChildren} Trẻ em` : ''}
                    {numInfants > 0 ? `, ${numInfants} Em bé` : ''}
                  </p>
                </div>

                <div className="border-t border-cream-200 pt-3">
                  <p className="mb-2 text-xs font-semibold text-gold-700">Chi tiết phòng đã chọn:</p>
                  <div className="space-y-2.5">
                    {selectedRooms.map((room, idx) => {
                      const roomPriceForNights = Number(room.basePrice || 0) * nights;
                      return (
                        <div key={idx} className="rounded-lg border border-cream-200 bg-cream-50/70 p-3 text-xs">
                          <div className="flex items-center justify-between font-semibold text-ink-800">
                            <span>Phòng {idx + 1}: {room.name}</span>
                            <span className="text-gold-700">{formatVnd(roomPriceForNights)}</span>
                          </div>
                          <div className="mt-1 flex items-center justify-between text-[11px] text-ink-500">
                            <span>{formatVnd(room.basePrice)} /đêm x {nights} đêm</span>
                            <span>{room.bedType || 'Tiêu chuẩn'}</span>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>

                <div className="border-t border-cream-200 pt-3">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold text-ink-800">Tổng cộng:</span>
                    <span className="font-serif text-xl font-bold text-gold-700">
                      {formatVnd(grandTotal)}
                    </span>
                  </div>
                  <p className="mt-1 text-[11px] text-ink-400 italic text-right">(Bao gồm thuế &amp; phí dịch vụ)</p>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
