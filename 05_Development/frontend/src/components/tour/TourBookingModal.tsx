/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2 } from 'lucide-react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { Input, Select, Textarea } from '@/components/common/Field';
import SepayPaymentPanel from '@/components/payment/SepayPaymentPanel';
import PendingPaymentNotice from '@/components/payment/PendingPaymentNotice';
import PATH from '@/configs/path';
import { PAYMENT_HOLD_MINUTES } from '@/constants/datPhong.constant';
import { useAuth } from '../../context/useAuth';
import { tourService } from '../../services/tourService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import { formatDate, formatVnd } from '../../lib/format';
import type { DatTourResponse, PhongLuuTruResponse, TourResponse } from '../../types';
import { formatTime } from '@/lib/tourFormat';

type Step = 'schedule' | 'contact' | 'review' | 'payment' | 'success';
type PaymentMethod = 'ONLINE' | 'ROOM';

interface Props {
  open: boolean;
  tour: TourResponse;
  initialDepartureId?: string;
  onClose: () => void;
  onBooked?: (booking: DatTourResponse) => void;
}

const STEPS: Exclude<Step, 'success'>[] = ['schedule', 'contact', 'review', 'payment'];
const STEP_LABELS = ['Lịch đi', 'Liên hệ', 'Xác nhận', 'Thanh toán'];
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/**
 * PAY-08: khách có hoặc không có tài khoản đều đặt được.
 * Thanh toán 100% qua SePay (PAY-01) — booking xác nhận và phát vé ngay khi nhận đủ tiền.
 * Khách đang lưu trú (đã đăng nhập) có thể ghi chi phí vào hóa đơn phòng (PAY-06).
 */
export default function TourBookingModal({ open, tour, initialDepartureId, onClose, onBooked }: Props) {
  const { user, isAuthenticated } = useAuth();

  const [step, setStep] = useState<Step>('schedule');
  const [departureId, setDepartureId] = useState('');
  const [participants, setParticipants] = useState(1);
  const [contactName, setContactName] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [confirmEmail, setConfirmEmail] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [specialRequests, setSpecialRequests] = useState('');
  const [payment, setPayment] = useState<PaymentMethod>('ONLINE');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [room, setRoom] = useState<PhongLuuTruResponse | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [booking, setBooking] = useState<DatTourResponse | null>(null);

  useEffect(() => {
    if (!open) return;
    setStep('schedule');
    setDepartureId(initialDepartureId ?? tour.departures[0]?.id ?? '');
    setParticipants(Math.max(1, tour.minParticipants ?? 1));
    setContactName(user?.fullName ?? '');
    setContactEmail(user?.email ?? '');
    setConfirmEmail(user?.email ?? '');
    setContactPhone(user?.phone ?? '');
    setSpecialRequests('');
    setPayment('ONLINE');
    setErrors({});
    setBooking(null);
    setRoom(null);

    if (!isAuthenticated) return;
    let alive = true;
    tourService.getPhongDangLuuTru()
      .then((value) => alive && setRoom(value))
      .catch(() => alive && setRoom(null));
    return () => { alive = false; };
  }, [open, initialDepartureId, tour.departures, tour.minParticipants, user, isAuthenticated]);

  const departure = useMemo(
    () => tour.departures.find((item) => item.id === departureId),
    [tour.departures, departureId]
  );
  const total = Number(tour.pricePerPerson) * participants;
  const stepIndex = step === 'success' ? STEPS.length : STEPS.indexOf(step);

  const validateStep = () => {
    const next: Record<string, string> = {};
    if (step === 'schedule') {
      if (!departure) next.lichKhoiHanhId = 'Vui lòng chọn lịch khởi hành';
      const min = tour.minParticipants ?? 1;
      if (!Number.isInteger(participants) || participants < min) next.numParticipants = `Tối thiểu ${min} người`;
      else if (departure && participants > departure.availableSlots) next.numParticipants = `Chỉ còn ${departure.availableSlots} chỗ`;
    }
    if (step === 'contact') {
      if (!contactName.trim()) next.contactName = 'Tên liên hệ là bắt buộc';
      if (!EMAIL_RE.test(contactEmail.trim())) next.contactEmail = 'Email không hợp lệ';
      else if (confirmEmail.trim().toLowerCase() !== contactEmail.trim().toLowerCase()) next.confirmEmail = 'Email nhập lại không khớp';
      if (!/^0[0-9]{9,10}$/.test(contactPhone.trim())) next.contactPhone = 'Số điện thoại VN hợp lệ gồm 10–11 số';
      if (specialRequests.length > 500) next.specialRequests = 'Ghi chú tối đa 500 ký tự';
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const next = () => {
    if (!validateStep()) return;
    setErrors({});
    setStep(STEPS[Math.min(stepIndex + 1, STEPS.length - 1)]);
  };

  const back = () => {
    setErrors({});
    setStep(STEPS[Math.max(stepIndex - 1, 0)]);
  };

  // Tạo booking PENDING (giữ chỗ) — online thì nhận luôn QR SePay trong response
  const submit = async () => {
    if (!departure) return;
    setSubmitting(true);
    try {
      const result = await tourService.datTour({
        lichKhoiHanhId: departure.id,
        numParticipants: participants,
        contactName: contactName.trim(),
        contactEmail: contactEmail.trim(),
        contactPhone: contactPhone.trim(),
        specialRequests: specialRequests.trim() || undefined,
        chargeToRoom: payment === 'ROOM',
        datPhongId: payment === 'ROOM' ? room?.datPhongId : undefined,
      });
      setBooking(result);
      if (result.payment) {
        setStep('payment');
      } else {
        // Charge to Room: chi phí ghi vào folio, thanh toán khi trả phòng
        setStep('success');
        toast.success('Đã gửi yêu cầu đặt tour!');
        onBooked?.(result);
      }
    } catch (error) {
      const fieldErrors = getFieldErrors(error);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      toast.error(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  };

  const handlePaid = useCallback(() => {
    toast.success('Thanh toán thành công — booking tour đã được xác nhận!');
    setBooking((prev) => {
      if (prev) onBooked?.({ ...prev, status: 'CONFIRMED' });
      return prev ? { ...prev, status: 'CONFIRMED' } : prev;
    });
    setStep('success');
  }, [onBooked]);

  const handleExpired = useCallback(() => {
    toast.error('Booking đã hết thời gian giữ chỗ và bị hủy tự động. Vui lòng đặt lại.');
    onClose();
  }, [onClose]);

  const paid = booking?.status === 'CONFIRMED';

  const footer = step === 'success'
    ? <Button onClick={onClose}>Hoàn tất</Button>
    : step === 'payment'
      ? <Button variant="ghost" onClick={onClose}>Đóng</Button>
      : (
        <>
          <Button variant="ghost" onClick={stepIndex === 0 ? onClose : back} disabled={submitting}>
            {stepIndex === 0 ? 'Hủy' : 'Quay lại'}
          </Button>
          {step === 'review'
            ? <Button onClick={submit} loading={submitting}>
              {payment === 'ROOM' ? 'Xác nhận ghi vào phòng' : 'Thanh toán'}
            </Button>
            : <Button onClick={next}>Tiếp tục</Button>}
        </>
      );

  return (
    <Modal open={open} onClose={submitting ? () => undefined : onClose} size="lg"
      title={step === 'success' ? (paid ? 'Đặt tour thành công' : 'Đã gửi yêu cầu đặt tour') : `Đặt tour: ${tour.name}`}
      subtitle={step === 'success' ? undefined : `Bước ${stepIndex + 1}/${STEPS.length} — ${STEP_LABELS[stepIndex]}`}
      footer={footer}>
      {step !== 'success' && (
        <div className="mb-6 grid grid-cols-4 gap-2" aria-label="Tiến trình đặt tour">
          {STEP_LABELS.map((label, index) => (
            <div key={label} className="text-center">
              <div className={`h-1.5 rounded-full ${index <= stepIndex ? 'bg-gold-500' : 'bg-cream-200'}`} />
              <p className={`mt-1.5 text-[11px] ${index === stepIndex ? 'font-bold text-navy-900' : 'text-ink-400'}`}>{label}</p>
            </div>
          ))}
        </div>
      )}

      {step === 'schedule' && (
        <div className="space-y-4">
          <PendingPaymentNotice onResume={onClose} />
          <Select label="Lịch khởi hành" required value={departureId} onChange={(e) => setDepartureId(e.target.value)} error={errors.lichKhoiHanhId}>
            {tour.departures.map((item) => <option key={item.id} value={item.id}>{formatDate(item.departureDate)} {formatTime(item.departureTime)} — còn {item.availableSlots} chỗ</option>)}
          </Select>
          <Input label="Số người tham gia" required type="number" min={tour.minParticipants ?? 1} max={departure?.availableSlots ?? 100}
            value={participants} onChange={(e) => setParticipants(Math.floor(Number(e.target.value) || 0))} error={errors.numParticipants} />
          <div className="flex justify-end items-center gap-2 text-sm">Tạm tính: <strong className="text-gold-500 text-lg">{formatVnd(total)}</strong></div>
        </div>
      )}

      {step === 'contact' && (
        <div className="space-y-4">
          {!isAuthenticated && (
            <p className="text-xs text-ink-400">
              Không cần tài khoản — dùng mã booking và email để tra cứu.{' '}
              <Link to={PATH.LOGIN} onClick={onClose} className="font-semibold text-gold-700 underline">Đăng nhập</Link>{' '}
              để theo dõi booking trong "Dịch vụ đã đặt của tôi".
            </p>
          )}
          <Input label="Họ và tên người liên hệ" required autoComplete="name" value={contactName} onChange={(e) => setContactName(e.target.value)} error={errors.contactName} />
          <div className="grid gap-4 sm:grid-cols-2">
            <Input label="Email nhận vé" required type="email" autoComplete="email" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} error={errors.contactEmail} />
            <Input label="Nhập lại email" required type="email" autoComplete="off" value={confirmEmail} onChange={(e) => setConfirmEmail(e.target.value)} error={errors.confirmEmail} />
          </div>
          <Input label="Số điện thoại" required inputMode="tel" autoComplete="tel" value={contactPhone} onChange={(e) => setContactPhone(e.target.value)} error={errors.contactPhone} />
          <Textarea label="Yêu cầu đặc biệt (không bắt buộc)" maxLength={500} value={specialRequests}
            placeholder="Ví dụ: dị ứng thực phẩm, có trẻ nhỏ, người cao tuổi hoặc cần hỗ trợ di chuyển…"
            onChange={(e) => setSpecialRequests(e.target.value)} error={errors.specialRequests} />
          <p className="text-right text-xs text-ink-400">{specialRequests.length}/500</p>
        </div>
      )}

      {step === 'review' && departure && (
        <div className="space-y-4">
          <dl className="space-y-2.5 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">
            <ReviewRow label="Tour">{tour.name}</ReviewRow>
            <ReviewRow label="Khởi hành">{formatDate(departure.departureDate)} {formatTime(departure.departureTime)}</ReviewRow>
            <ReviewRow label="Số khách">{participants} × {formatVnd(tour.pricePerPerson)}</ReviewRow>
            <ReviewRow label="Người liên hệ">{contactName}</ReviewRow>
            <ReviewRow label="Email nhận vé">{contactEmail}</ReviewRow>
            <ReviewRow label="Điện thoại">{contactPhone}</ReviewRow>
            {specialRequests && <ReviewRow label="Yêu cầu đặc biệt">{specialRequests}</ReviewRow>}
            <div className="flex justify-between border-t border-cream-200 pt-3"><dt className="font-bold">Tổng thanh toán</dt><dd className="text-xl font-black text-gold-700">{formatVnd(total)}</dd></div>
          </dl>

          {isAuthenticated && (
            <div className="space-y-2">
              <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Hình thức thanh toán</p>
              <PaymentOption checked={payment === 'ONLINE'} onSelect={() => setPayment('ONLINE')} title="Chuyển khoản ngân hàng (VietQR)"
                desc="Thanh toán 100% ngay — booking được xác nhận và phát vé tự động" />
              <PaymentOption checked={payment === 'ROOM'} disabled={!room} onSelect={() => setPayment('ROOM')} title="Ghi vào hóa đơn phòng"
                desc={room ? `Phòng ${room.roomNumber ?? ''} — ${room.bookingCode}, thanh toán khi trả phòng` : 'Chỉ áp dụng khi đang lưu trú tại resort'} />
            </div>
          )}

          <Alert tone="info">
            {payment === 'ROOM'
              ? 'Chi phí tour được ghi vào hóa đơn phòng. Vé QR được phát hành sau khi lễ tân xác nhận.'
              : `Bấm Thanh toán để giữ chỗ ${PAYMENT_HOLD_MINUTES} phút và nhận mã QR. Booking được xác nhận và phát vé ngay khi nhận đủ tiền.`}
          </Alert>
        </div>
      )}

      {step === 'payment' && booking && (
        <div className="space-y-3">
          <SepayPaymentPanel initialPayment={booking.payment} onPaid={handlePaid} onExpired={handleExpired} />
          <p className="text-center text-xs text-ink-400">
            Lỡ đóng cửa sổ? Vào <Link to={PATH.BOOKING_LOOKUP} onClick={onClose} className="font-semibold text-gold-700 underline">Tra cứu đơn</Link>{' '}
            với mã <b>{booking.bookingCode}</b> và email đã nhập để quét QR tiếp.
          </p>
        </div>
      )}

      {step === 'success' && booking && (
        <div className="space-y-4 text-center">
          {paid && <CheckCircle2 size={44} className="mx-auto text-emerald-600" />}
          <div className="rounded-2xl bg-amber-50 p-6 ring-1 ring-amber-200">
            <p className="text-xs font-bold uppercase tracking-wider text-amber-700">Mã booking</p>
            <p className="mt-2 font-mono text-xl font-black text-navy-900">{booking.bookingCode}</p>
            <p className="mt-3 text-sm leading-relaxed text-amber-900">
              {paid
                ? 'Đã nhận đủ thanh toán. Booking đã được xác nhận và phát vé QR — vui lòng lưu lại mã booking.'
                : 'Chi phí tour sẽ ghi vào hóa đơn phòng. Vé QR được phát hành sau khi lễ tân xác nhận.'}
            </p>
          </div>
          <p className="text-sm text-ink-400">
            Xem lại booking tại <Link to={PATH.BOOKING_LOOKUP} onClick={onClose} className="font-semibold text-gold-700 underline">Tra cứu đơn</Link>
            {isAuthenticated ? ' hoặc mục Dịch vụ đã đặt của tôi.' : '.'}
          </p>
        </div>
      )}
    </Modal>
  );
}

function PaymentOption({ checked, disabled, onSelect, title, desc }: { checked: boolean; disabled?: boolean; onSelect: () => void; title: string; desc: string }) {
  return <button type="button" disabled={disabled} onClick={onSelect} className={`w-full rounded-xl p-3 text-left ring-2 transition disabled:cursor-not-allowed disabled:opacity-50 ${checked ? 'bg-gold-500/10 ring-gold-500' : 'bg-white ring-cream-200 hover:ring-cream-300'}`}>
    <p className="text-sm font-bold text-navy-900">{title}</p><p className="mt-0.5 text-xs text-ink-400">{desc}</p>
  </button>;
}

function ReviewRow({ label, children }: { label: string; children: ReactNode }) {
  return <div className="flex justify-between gap-4"><dt className="shrink-0 text-ink-400">{label}</dt><dd className="text-right font-semibold text-navy-900">{children}</dd></div>;
}
