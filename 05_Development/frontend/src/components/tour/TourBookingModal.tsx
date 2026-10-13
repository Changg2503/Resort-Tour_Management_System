/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { ErrorText, Input, Label, Textarea } from '@/components/common/Field';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { useAuth } from '../../context/useAuth';
import { tourService } from '../../services/tourService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import { formatDate, formatVnd } from '../../lib/format';
import type { DatTourResponse, PhongLuuTruResponse, TourResponse } from '../../types';
import { formatTime } from '@/lib/tourFormat';

type Step = 'schedule' | 'contact' | 'payment' | 'review' | 'success';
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

export default function TourBookingModal({ open, tour, initialDepartureId, onClose, onBooked }: Props) {
  const { user, isAuthenticated } = useAuth();
  const [step, setStep] = useState<Step>('schedule');
  const [departureId, setDepartureId] = useState('');
  /** Giữ nguyên chuỗi đang gõ: nếu ép về number, "0010" vẫn hiện vì giá trị số không đổi nên React không ghi lại DOM. */
  const [soKhachText, setSoKhachText] = useState('1');
  const [contactName, setContactName] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [specialRequests, setSpecialRequests] = useState('');
  const [payment, setPayment] = useState<PaymentMethod>('ONLINE');
  const [acknowledged, setAcknowledged] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [room, setRoom] = useState<PhongLuuTruResponse | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [booking, setBooking] = useState<DatTourResponse | null>(null);

  useEffect(() => {
    if (!open) return;
    setStep('schedule');
    setDepartureId(initialDepartureId ?? tour.departures[0]?.id ?? '');
    setSoKhachText(String(Math.max(1, tour.minParticipants ?? 1)));
    setContactName(user?.fullName ?? '');
    setContactEmail(user?.email ?? '');
    setContactPhone(user?.phone ?? '');
    setSpecialRequests('');
    setPayment('ONLINE');
    setAcknowledged(false);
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
  const minKhach = Math.max(1, tour.minParticipants ?? 1);
  const maxKhach = departure?.availableSlots ?? 100;
  const participants = Math.floor(Number(soKhachText)) || 0;
  const total = Number(tour.pricePerPerson) * participants;

  /** Chỉ nhận chữ số và bỏ số 0 ở đầu ngay khi gõ. */
  const nhapSoKhach = (value: string) => setSoKhachText(value.replace(/\D/g, '').replace(/^0+(?=\d)/, '').slice(0, 3));
  /** Rời ô nhập hoặc bấm +/− thì đưa về khoảng hợp lệ. */
  const chotSoKhach = (value: number) => setSoKhachText(String(Math.min(Math.max(value, minKhach), maxKhach)));
  const stepIndex = step === 'success' ? STEPS.length : STEPS.indexOf(step);

  const validateStep = () => {
    const next: Record<string, string> = {};
    if (step === 'schedule') {
      if (!departure) next.lichKhoiHanhId = 'Vui lòng chọn lịch khởi hành';
      if (participants < minKhach) next.numParticipants = `Tối thiểu ${minKhach} người`;
      else if (departure && participants > departure.availableSlots) next.numParticipants = `Chỉ còn ${departure.availableSlots} chỗ`;
    }
    if (step === 'contact') {
      if (!contactName.trim()) next.contactName = 'Tên liên hệ là bắt buộc';
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(contactEmail.trim())) next.contactEmail = 'Email không hợp lệ';
      if (!/^0[0-9]{9,10}$/.test(contactPhone.trim())) next.contactPhone = 'Số điện thoại VN hợp lệ gồm 10–11 số';
      if (specialRequests.length > 500) next.specialRequests = 'Ghi chú tối đa 500 ký tự';
    }
    if (step === 'payment' && !acknowledged) next.refundPolicyAcknowledged = 'Bạn cần đồng ý với chính sách hoàn tiền';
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

  const submit = async () => {
    if (!departure || !validateStep()) return;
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
        refundPolicyAcknowledged: acknowledged,
      });
      setBooking(result);
      setStep('success');
      toast.success('Đã gửi yêu cầu đặt tour!');
      onBooked?.(result);
    } catch (error) {
      const fieldErrors = getFieldErrors(error);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      toast.error(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  };

  const footer = step === 'success' ? <Button onClick={onClose}>Hoàn tất</Button> : (
    <>
      <Button variant="ghost" onClick={stepIndex === 0 ? onClose : back} disabled={submitting}>
        {stepIndex === 0 ? 'Hủy' : 'Quay lại'}
      </Button>
      {step === 'payment'
        ? <Button onClick={submit} loading={submitting}>
          {payment === 'ROOM' ? 'Xác nhận ghi vào phòng' : 'Tôi đã chuyển khoản'}
        </Button>
        : <Button onClick={next}>Tiếp tục</Button>}
    </>
  );

  return (
    <Modal open={open} onClose={submitting ? () => undefined : onClose} size="lg"
      title={step === 'success' ? 'Đã gửi yêu cầu đặt tour' : `Đặt tour: ${tour.name}`}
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
        <div className="space-y-5">
          <div>
            <Label required>Lịch khởi hành</Label>
            {tour.departures.length === 0 ? (
              <Alert tone="warning">Tour chưa có lịch khởi hành nào đang mở bán.</Alert>
            ) : (
              <div role="radiogroup" aria-label="Lịch khởi hành" className="grid max-h-64 gap-2 overflow-y-auto sm:grid-cols-2">
                {tour.departures.map((item) => {
                  const dangChon = item.id === departureId;
                  const duCho = item.availableSlots >= minKhach;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      role="radio"
                      aria-checked={dangChon}
                      disabled={!duCho}
                      onClick={() => setDepartureId(item.id)}
                      className={`rounded-xl p-3 text-left ring-2 transition disabled:cursor-not-allowed disabled:opacity-60 ${dangChon ? 'bg-gold-500/10 ring-gold-500' : 'bg-white ring-cream-200 hover:ring-cream-300'
                        }`}
                    >
                      <p className="text-sm font-bold text-navy-900">{formatDate(item.departureDate)}</p>
                      <p className="mt-0.5 text-xs text-ink-600">Khởi hành {formatTime(item.departureTime) || '--:--'}</p>
                      <p className={`mt-1 text-xs font-semibold ${!duCho ? 'text-red-600' : item.availableSlots <= 5 ? 'text-amber-700' : 'text-emerald-700'
                        }`}>
                        {duCho ? `Còn ${item.availableSlots} chỗ` : `Còn ${item.availableSlots} chỗ — dưới mức tối thiểu ${minKhach} khách`}
                      </p>
                    </button>
                  );
                })}
              </div>
            )}
            <ErrorText>{errors.lichKhoiHanhId}</ErrorText>
          </div>

          <div>
            <Label required>Số người tham gia</Label>
            <div className="flex flex-wrap items-center gap-3">
              <div className="inline-flex items-center rounded-xl border border-cream-300 bg-white">
                <StepButton label="Giảm số người" disabled={participants <= minKhach} onClick={() => chotSoKhach(participants - 1)}>−</StepButton>
                <input
                  type="text"
                  inputMode="numeric"
                  aria-label="Số người tham gia"
                  value={soKhachText}
                  onChange={(e) => nhapSoKhach(e.target.value)}
                  onBlur={() => chotSoKhach(participants)}
                  className="w-14 border-x border-cream-300 py-2.5 text-center text-sm font-bold text-navy-900 focus:outline-none"
                />
                <StepButton label="Tăng số người" disabled={participants >= maxKhach} onClick={() => chotSoKhach(participants + 1)}>+</StepButton>
              </div>
              <p className="text-xs text-ink-400">
                Tối thiểu {minKhach} khách{departure && ` · lịch này còn ${departure.availableSlots} chỗ`}
              </p>
            </div>
            <ErrorText>{errors.numParticipants}</ErrorText>
          </div>

          <div className="flex items-center justify-end gap-2 border-t border-cream-200 pt-4 text-sm">
            Tạm tính: <strong className="text-lg text-gold-500">{formatVnd(total)}</strong>
          </div>
        </div>
      )}

      {step === 'contact' && (
        <div className="space-y-4">
          <Input label="Họ và tên người liên hệ" required autoComplete="name" value={contactName} onChange={(e) => setContactName(e.target.value)} error={errors.contactName} />
          <div className="grid gap-4 sm:grid-cols-2">
            <Input label="Email nhận vé" required type="email" autoComplete="email" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} error={errors.contactEmail} />
            <Input label="Số điện thoại" required inputMode="tel" autoComplete="tel" value={contactPhone} onChange={(e) => setContactPhone(e.target.value)} error={errors.contactPhone} />
          </div>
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
            <ReviewRow label="Email">{contactEmail}</ReviewRow>
            <ReviewRow label="Điện thoại">{contactPhone}</ReviewRow>
            {specialRequests && <ReviewRow label="Yêu cầu đặc biệt">{specialRequests}</ReviewRow>}
            <div className="flex justify-between border-t border-cream-200 pt-3"><dt className="font-bold">Tổng cộng</dt><dd className="text-xl font-black text-gold-700">{formatVnd(total)}</dd></div>
          </dl>
          <Alert tone="info">Vé QR được phát hành và gửi tới {contactEmail} sau khi nhân viên xác nhận.</Alert>
        </div>
      )}

      {step === 'payment' && (
        <div className="space-y-4">
          <PaymentOption checked={payment === 'ONLINE'} onSelect={() => setPayment('ONLINE')} title="Chuyển khoản ngân hàng" desc="Quét VietQR hoặc chuyển khoản thủ công theo thông tin bên dưới" />
          {isAuthenticated && <PaymentOption checked={payment === 'ROOM'} disabled={!room} onSelect={() => setPayment('ROOM')} title="Ghi vào hóa đơn phòng"
            desc={room ? `Phòng ${room.roomNumber ?? ''} — ${room.bookingCode}` : 'Chỉ áp dụng khi đang CHECKED_IN tại resort'} />}
          {payment === 'ONLINE' ? (
            <BankTransferDetails
              amount={total}
              transferContent={`DAT TOUR ${contactPhone}`}
              amountLabel="Tổng tiền tour cần chuyển khoản"
            />
          ) : null}
          <div className="rounded-xl bg-amber-50 p-4 ring-1 ring-amber-200">
            <p className="text-xs font-bold uppercase tracking-wider text-amber-800">Chính sách hoàn tiền</p>
            <p className="mt-1 whitespace-pre-line text-sm text-amber-900">{tour.refundPolicy}</p>
          </div>
          <label className="mt-3 flex cursor-pointer items-start gap-2 text-sm font-semibold text-navy-900">
            <input type="checkbox" className="mt-0.5 h-4 w-4 accent-gold-500" checked={acknowledged} onChange={(e) => setAcknowledged(e.target.checked)} />
            Tôi đã đọc và đồng ý với chính sách hoàn tiền.
          </label>
          {errors.refundPolicyAcknowledged && <p className="mt-1.5 text-xs text-red-600">{errors.refundPolicyAcknowledged}</p>}
        </div>
      )}


      {step === 'success' && booking && (
        <div className="space-y-4 text-center">
          <div className="rounded-2xl bg-amber-50 p-6 ring-1 ring-amber-200">
            <p className="text-xs font-bold uppercase tracking-wider text-amber-700">Mã booking</p>
            <p className="mt-2 font-mono text-xl font-black text-navy-900">{booking.bookingCode}</p>
            <p className="mt-3 text-sm leading-relaxed text-amber-900">
              Yêu cầu đang chờ nhân viên xác nhận. Hệ thống sẽ phát hành vé QR sau khi booking chuyển sang trạng thái Đã xác nhận.
            </p>
          </div>
          <p className="text-sm text-ink-400">Bạn có thể theo dõi trạng thái tại mục Dịch vụ đã đặt của tôi.</p>
        </div>
      )}
    </Modal>
  );
}

function StepButton({ label, disabled, onClick, children }: { label: string; disabled?: boolean; onClick: () => void; children: ReactNode }) {
  return (
    <button
      type="button"
      aria-label={label}
      disabled={disabled}
      onClick={onClick}
      className="px-3.5 py-2.5 text-lg font-bold leading-none text-navy-900 transition hover:bg-cream-100 disabled:cursor-not-allowed disabled:text-ink-400/50 disabled:hover:bg-transparent"
    >
      {children}
    </button>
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
