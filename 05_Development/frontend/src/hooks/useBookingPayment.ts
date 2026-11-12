import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { useAuth } from '@/context/useAuth';
import { datPhongService } from '@/services/datPhongService';
import { getErrorMessage } from '@/services/http';
import { readPendingPayment } from '@/components/payment/pendingPayment';
import type { DatPhongCreateRequest, DatPhongResponse, HangPhongResponse, ThanhToanResponse } from '@/types';
import PATH from '@/configs/path';
import { PAYMENT_HOLD_MINUTES } from '@/constants/datPhong.constant';

/** Thời gian đếm ngược giữ chỗ (giây), theo VITE_HOLD_BOOKING_MINUTES — phải khớp HOLD_BOOKING_MINUTES ở backend */
export const BOOKING_TIMEOUT_SECONDS = PAYMENT_HOLD_MINUTES * 60;
export const STORAGE_EXPIRES_KEY = 'phucnguyen_booking_expires_at';
export const STORAGE_CHECKOUT_DATA_KEY = 'phucnguyen_booking_checkout_data';

export interface BookingLocationState {
  selectedRooms: HangPhongResponse[];
  checkInDate: string;
  checkOutDate: string;
  numAdults: number;
  numChildren: number;
  numInfants: number;
  totalPrice: number;
}

/**
 * Custom hook quản lý logic thanh toán / checkout nhiều phòng tại frontend.
 *
 * @trace UC07 | POST /api/dat-phong
 */
export function useBookingPayment() {
  const location = useLocation();
  const navigate = useNavigate();
  const { user, isAuthenticated } = useAuth();

  const [bookingState] = useState<BookingLocationState | null>(() => {
    if (location.state && (location.state as BookingLocationState).selectedRooms?.length) {
      return location.state as BookingLocationState;
    }
    try {
      const saved = sessionStorage.getItem(STORAGE_CHECKOUT_DATA_KEY);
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
  const [confirmEmail, setConfirmEmail] = useState(user?.email || '');
  const [confirmEmailError, setConfirmEmailError] = useState('');
  const [phone, setPhone] = useState(user?.phone || '');
  const [isGuestStaying, setIsGuestStaying] = useState(true);
  // Yêu cầu đặc biệt -> DatPhongCreateRequest.specialRequest (tối đa 500 ký tự)
  const [specialRequest, setSpecialRequest] = useState('');

  // Điều khoản & Chính sách bảo mật
  const [acceptTerms, setAcceptTerms] = useState(false);
  const [acceptPrivacyPolicy, setAcceptPrivacyPolicy] = useState(false);

  // Payment Method State
  const [paymentMethod, setPaymentMethod] = useState<'ATM' | 'VISA' | 'VNPAY'>('VNPAY');
  const [submitting, setSubmitting] = useState(false);
  const [isSuccess, setIsSuccess] = useState(false);
  const [createdBookingCodes, setCreatedBookingCodes] = useState<string[]>([]);

  // Đơn hàng vừa tạo chờ quét QR thanh toán SePay
  const [pendingBooking, setPendingBooking] = useState<DatPhongResponse | null>(null);
  const [showPaymentModal, setShowPaymentModal] = useState(false);
  // Modal xác nhận thông tin trước khi thanh toán (Hình 2)
  const [showReviewModal, setShowReviewModal] = useState(false);
  const [reviewPayload, setReviewPayload] = useState<DatPhongCreateRequest | null>(null);

  // Countdown timer state with persistence across page refreshes
  const [timeLeft, setTimeLeft] = useState<number>(() => {
    try {
      const savedExpiresAt = sessionStorage.getItem(STORAGE_EXPIRES_KEY);
      if (savedExpiresAt) {
        const remaining = Math.max(0, Math.floor((parseInt(savedExpiresAt, 10) - Date.now()) / 1000));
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

  // Derived calculations
  const selectedRooms = bookingState?.selectedRooms || [];
  const checkInDate = bookingState?.checkInDate || '';
  const checkOutDate = bookingState?.checkOutDate || '';
  const numAdults = bookingState?.numAdults || 1;
  const numChildren = bookingState?.numChildren || 0;
  const numInfants = bookingState?.numInfants || 0;

  const checkIn = checkInDate ? new Date(checkInDate) : new Date();
  const checkOut = checkOutDate ? new Date(checkOutDate) : new Date();
  const nights = Math.max(1, Math.round((checkOut.getTime() - checkIn.getTime()) / (1000 * 3600 * 24)));

  // [BR-BIZ-40] Giá phòng mỗi đêm đã gồm % VAT của từng phòng
  const totalPerNightSum = selectedRooms.reduce((sum, room) => {
    const vatRate = room.vatRate != null ? Number(room.vatRate) : 8;
    return sum + Math.round(Number(room.basePrice || 0) * (1 + vatRate / 100));
  }, 0);
  const grandTotal = totalPerNightSum * nights;

  const searchParamsBack = new URLSearchParams({
    checkIn: checkInDate,
    checkOut: checkOutDate,
    rooms: selectedRooms.length.toString(),
    adults: numAdults.toString(),
    children: numChildren.toString(),
    infants: numInfants.toString(),
  }).toString();

  // Format timer minutes and seconds (e.g., 8:22)
  const formatTimer = (seconds: number) => {
    const mins = Math.floor(seconds / 60);
    const secs = seconds % 60;
    return `${mins}:${secs < 10 ? '0' : ''}${secs}`;
  };

  const handleReloadPage = () => {
    try {
      sessionStorage.removeItem(STORAGE_EXPIRES_KEY);
      sessionStorage.removeItem(STORAGE_CHECKOUT_DATA_KEY);
    } catch {
      // ignore
    }
    navigate(`${PATH.ROOMS}?${searchParamsBack}`, { state: { selectedRooms } });
  };

  const hangPhongName = (() => {
    if (!selectedRooms.length) return '';
    const counts = selectedRooms.reduce((acc, r) => {
      acc[r.name] = (acc[r.name] || 0) + 1;
      return acc;
    }, {} as Record<string, number>);
    return Object.entries(counts)
      .map(([name, count]) => (count > 1 ? `${count} x ${name}` : name))
      .join(', ');
  })();

  const handleEmailChange = (val: string) => {
    setEmail(val);
    if (confirmEmailError && val.trim().toLowerCase() === confirmEmail.trim().toLowerCase()) {
      setConfirmEmailError('');
    }
  };

  const handleConfirmEmailChange = (val: string) => {
    setConfirmEmail(val);
    if (confirmEmailError && val.trim().toLowerCase() === email.trim().toLowerCase()) {
      setConfirmEmailError('');
    }
  };

  const handleSubmitBooking = (e: React.FormEvent) => {
    e.preventDefault();

    const pending = readPendingPayment();
    if (pending) {
      toast.warning('Vui lòng thanh toán hoá đơn cũ');
      return;
    }

    if (!fullName.trim()) {
      toast.error('Vui lòng nhập Họ và tên');
      return;
    }
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!email.trim() || !emailRegex.test(email.trim())) {
      toast.error('Vui lòng nhập Email liên hệ hợp lệ');
      return;
    }
    if (!confirmEmail.trim()) {
      setConfirmEmailError('Email chưa trùng khớp');
      toast.error('Vui lòng nhập Xác nhận email');
      return;
    }
    if (email.trim().toLowerCase() !== confirmEmail.trim().toLowerCase()) {
      setConfirmEmailError('Email chưa trùng khớp');
      toast.error('Email chưa trùng khớp');
      return;
    }
    setConfirmEmailError('');
    if (!acceptTerms) {
      toast.error('Vui lòng đọc và đồng ý với Điều khoản chung của PhucNguyen Resort');
      return;
    }
    if (!acceptPrivacyPolicy) {
      toast.error('Vui lòng đồng ý với Chính sách bảo mật thông tin');
      return;
    }

    // Tạo payload xem lại trước khi gọi API tạo đơn
    const hangPhongIds = selectedRooms.map((r) => r.id);
    const payload: DatPhongCreateRequest = {
      hangPhongId: hangPhongIds[0],
      hangPhongIds,
      contactName: fullName.trim(),
      contactEmail: email.trim(),
      contactPhone: phone.trim() || undefined,
      checkInDate,
      checkOutDate,
      numAdults,
      numChildren,
      specialRequest: specialRequest.trim() || undefined,
      consentAccepted: true,
    };

    setReviewPayload(payload);
    setShowReviewModal(true);
  };

  /**
   * Gọi khi khách bấm "Thanh toán" trong Modal Xác nhận thông tin đặt phòng (Hình 2).
   * Tạo đơn giữ chỗ và mở Modal quét mã QR (Hình 1).
   */
  const handleProceedToPayment = async () => {
    if (!reviewPayload) return;

    setSubmitting(true);
    try {
      const res = await datPhongService.taoDatPhong(reviewPayload);
      setPendingBooking(res);
      setShowReviewModal(false);
      setShowPaymentModal(true);
      toast.success('Đã tạo đơn đặt phòng! Vui lòng quét mã QR để thanh toán.');
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handlePaymentPaid = (payment: ThanhToanResponse) => {
    const code = payment.bookingCode || pendingBooking?.bookingCode;
    if (code) {
      setCreatedBookingCodes([code]);
    }
    setShowPaymentModal(false);
    setIsSuccess(true);
    try {
      sessionStorage.removeItem(STORAGE_EXPIRES_KEY);
      sessionStorage.removeItem(STORAGE_CHECKOUT_DATA_KEY);
    } catch {
      // ignore
    }
    toast.success('Thanh toán thành công! Đơn đặt phòng đã được xác nhận.');
  };

  const handlePaymentExpired = () => {
    setShowPaymentModal(false);
    setPendingBooking(null);
    toast.error('Đơn đã hết thời gian giữ phòng và bị hủy tự động.');
  };

  const handlePaymentCancelled = () => {
    setShowPaymentModal(false);
    setPendingBooking(null);
    toast.info('Bạn đã hủy thanh toán đơn này.');
  };

  const handleClosePaymentModal = () => {
    setShowPaymentModal(false);
  };

  return {
    bookingState,
    selectedRooms,
    checkInDate,
    checkOutDate,
    numAdults,
    numChildren,
    numInfants,
    nights,
    totalPerNightSum,
    grandTotal,
    fullName,
    setFullName,
    email,
    setEmail: handleEmailChange,
    confirmEmail,
    setConfirmEmail: handleConfirmEmailChange,
    confirmEmailError,
    setConfirmEmailError,
    phone,
    setPhone,
    isGuestStaying,
    setIsGuestStaying,
    specialRequest,
    setSpecialRequest,
    acceptTerms,
    setAcceptTerms,
    acceptPrivacyPolicy,
    setAcceptPrivacyPolicy,
    paymentMethod,
    setPaymentMethod,
    submitting,
    isSuccess,
    createdBookingCodes,
    pendingBooking,
    showPaymentModal,
    setShowPaymentModal,
    showReviewModal,
    setShowReviewModal,
    reviewPayload,
    hangPhongName,
    handleProceedToPayment,
    timeLeft,
    showTimeoutModal,
    searchParamsBack,
    formatTimer,
    handleReloadPage,
    handleSubmitBooking,
    handlePaymentPaid,
    handlePaymentExpired,
    handlePaymentCancelled,
    handleClosePaymentModal,
    isAuthenticated,
  };
}
