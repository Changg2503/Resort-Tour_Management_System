/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { toast } from 'sonner';
import Modal from '../ui/Modal';
import Button from '../ui/Button';
import { Alert } from '../ui/Feedback';
import { Input, Select } from '../ui/Field';
import { useAuth } from '../../context/useAuth';
import { tourService } from '../../services/tourService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import { formatDate, formatVnd } from '../../lib/format';
import type { DatTourResponse, PhongLuuTruResponse, TourResponse } from '../../types';
import { formatTime } from './tourFormat';
import { TourTicket } from './TourTicketModal';

type Step = 'form' | 'review' | 'success';
type PaymentMethod = 'ONLINE' | 'ROOM';

interface Props {
  open: boolean;
  tour: TourResponse;
  initialDepartureId?: string;
  onClose: () => void;
  /** Gọi sau khi đặt thành công để trang cha tải lại số chỗ */
  onBooked?: (booking: DatTourResponse) => void;
}

/** UC16 — Đặt tour: chọn lịch & số người → tóm tắt → xác nhận/thanh toán → vé QR. */
export default function TourBookingModal({ open, tour, initialDepartureId, onClose, onBooked }: Props) {
  const { user } = useAuth();

  const [step, setStep] = useState<Step>('form');
  const [departureId, setDepartureId] = useState('');
  const [participants, setParticipants] = useState(1);
  const [contactName, setContactName] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [payment, setPayment] = useState<PaymentMethod>('ONLINE');
  const [acknowledged, setAcknowledged] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [room, setRoom] = useState<PhongLuuTruResponse | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [booking, setBooking] = useState<DatTourResponse | null>(null);

  // Reset form mỗi lần mở
  useEffect(() => {
    if (!open) return;
    setStep('form');
    setDepartureId(initialDepartureId ?? tour.departures[0]?.id ?? '');
    setParticipants(Math.max(1, tour.minParticipants ?? 1));
    setContactName(user?.fullName ?? '');
    setContactPhone(user?.phone ?? '');
    setPayment('ONLINE');
    setAcknowledged(false);
    setErrors({});
    setBooking(null);
    setRoom(null);

    let alive = true;
    tourService
      .getPhongDangLuuTru()
      .then((r) => alive && setRoom(r))
      .catch(() => alive && setRoom(null));
    return () => {
      alive = false;
    };
  }, [open, initialDepartureId, tour, user]);

  const departure = useMemo(
    () => tour.departures.find((d) => d.id === departureId),
    [tour.departures, departureId]
  );
  const total = Number(tour.pricePerPerson) * participants;

  const validate = (): boolean => {
    const next: Record<string, string> = {};
    const min = tour.minParticipants ?? 1;
    if (!departure) next.lichKhoiHanhId = 'Vui lòng chọn lịch khởi hành';
    if (!Number.isInteger(participants) || participants < min) {
      next.numParticipants = `Tối thiểu ${min} người`;
    } else if (departure && participants > departure.availableSlots) {
      next.numParticipants = `Chỉ còn ${departure.availableSlots} chỗ`;
    }
    if (!contactName.trim()) next.contactName = 'Tên liên hệ là bắt buộc';
    if (!/^0[0-9]{9,10}$/.test(contactPhone.trim())) {
      next.contactPhone = 'Số điện thoại VN hợp lệ (10-11 số, bắt đầu bằng 0)';
    }
    if (!acknowledged) next.refundPolicyAcknowledged = 'Bạn phải xác nhận đã đọc chính sách hoàn tiền';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const submit = async () => {
    if (!departure) return;
    setSubmitting(true);
    try {
      const res = await tourService.datTour({
        lichKhoiHanhId: departure.id,
        numParticipants: participants,
        contactName: contactName.trim(),
        contactPhone: contactPhone.trim(),
        chargeToRoom: payment === 'ROOM',
        datPhongId: payment === 'ROOM' ? room?.datPhongId : undefined,
        refundPolicyAcknowledged: acknowledged,
      });
      setBooking(res);
      setStep('success');
      toast.success('Đặt tour thành công!');
      onBooked?.(res);
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length > 0) {
        setErrors(fieldErrors);
        setStep('form');
      }
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const footer =
    step === 'form' ? (
      <>
        <Button variant="ghost" onClick={onClose}>Hủy</Button>
        <Button onClick={() => validate() && setStep('review')}>Tiếp tục</Button>
      </>
    ) : step === 'review' ? (
      <>
        <Button variant="ghost" onClick={() => setStep('form')} disabled={submitting}>Quay lại</Button>
        <Button onClick={submit} loading={submitting}>
          {payment === 'ROOM' ? 'Xác nhận & ghi nợ vào phòng' : 'Xác nhận & thanh toán'}
        </Button>
      </>
    ) : (
      <Button onClick={onClose}>Hoàn tất</Button>
    );

  return (
    <Modal
      open={open}
      onClose={submitting ? () => undefined : onClose}
      title={step === 'success' ? 'Đặt tour thành công' : `Đặt tour: ${tour.name}`}
      subtitle={
        step === 'form' ? 'Bước 1/2 — Chọn lịch & thông tin' : step === 'review' ? 'Bước 2/2 — Xác nhận đơn' : undefined
      }
      footer={footer}
    >
      {step === 'form' && (
        <div className="space-y-4">
          <Select
            label="Lịch khởi hành"
            required
            value={departureId}
            onChange={(e) => setDepartureId(e.target.value)}
            error={errors.lichKhoiHanhId}
          >
            {tour.departures.length === 0 && <option value="">Chưa có lịch còn chỗ</option>}
            {tour.departures.map((d) => (
              <option key={d.id} value={d.id}>
                {formatDate(d.departureDate)} {formatTime(d.departureTime)} — còn {d.availableSlots} chỗ
                {d.guideName ? ` — HDV ${d.guideName}` : ''}
              </option>
            ))}
          </Select>

          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              label="Số người tham gia"
              required
              type="number"
              min={tour.minParticipants ?? 1}
              max={departure?.availableSlots ?? 100}
              value={participants}
              onChange={(e) => setParticipants(Math.floor(Number(e.target.value) || 0))}
              error={errors.numParticipants}
            />
            <div className="flex flex-col justify-end rounded-xl bg-cream-50 px-4 py-2.5 ring-1 ring-cream-200">
              <p className="text-[11px] font-bold uppercase tracking-wider text-ink-400">Tạm tính</p>
              <p className="text-lg font-black text-gold-700">{formatVnd(total)}</p>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              label="Tên người liên hệ"
              required
              value={contactName}
              onChange={(e) => setContactName(e.target.value)}
              error={errors.contactName}
            />
            <Input
              label="Số điện thoại"
              required
              value={contactPhone}
              onChange={(e) => setContactPhone(e.target.value)}
              error={errors.contactPhone}
            />
          </div>

          <div>
            <p className="mb-1.5 text-xs font-bold uppercase tracking-wider text-ink-600">Hình thức thanh toán</p>
            <div className="grid gap-2 sm:grid-cols-2">
              <PaymentOption
                checked={payment === 'ONLINE'}
                onSelect={() => setPayment('ONLINE')}
                title="Thanh toán trực tuyến"
                desc="Thanh toán ngay khi xác nhận"
              />
              <PaymentOption
                checked={payment === 'ROOM'}
                disabled={!room}
                onSelect={() => setPayment('ROOM')}
                title="Ghi nợ vào phòng"
                desc={
                  room
                    ? `Cộng vào hóa đơn phòng ${room.roomNumber ?? ''} (${room.bookingCode})`
                    : 'Chỉ áp dụng khi bạn đang lưu trú (CHECKED_IN)'
                }
              />
            </div>
          </div>

          {/* BR-LEGAL-18: chính sách hoàn tiền + xác nhận bắt buộc */}
          <div className="rounded-xl bg-amber-50 p-4 ring-1 ring-amber-200">
            <p className="text-xs font-bold uppercase tracking-wider text-amber-800">Chính sách hoàn tiền</p>
            <p className="mt-1 whitespace-pre-line text-sm text-amber-900">{tour.refundPolicy}</p>
            <label className="mt-3 flex cursor-pointer items-start gap-2 text-sm font-semibold text-navy-900">
              <input
                type="checkbox"
                className="mt-0.5 h-4 w-4 accent-gold-500"
                checked={acknowledged}
                onChange={(e) => setAcknowledged(e.target.checked)}
              />
              Tôi đã đọc và đồng ý với chính sách hoàn tiền / I have read and agree to the refund policy
            </label>
            {errors.refundPolicyAcknowledged && (
              <p className="mt-1.5 text-xs font-medium text-red-600">{errors.refundPolicyAcknowledged}</p>
            )}
          </div>
        </div>
      )}

      {step === 'review' && departure && (
        <div className="space-y-4">
          <dl className="space-y-2.5 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">
            <ReviewRow label="Tour">{tour.name}</ReviewRow>
            <ReviewRow label="Ngày khởi hành">
              {formatDate(departure.departureDate)} {formatTime(departure.departureTime)}
            </ReviewRow>
            <ReviewRow label="Hướng dẫn viên">{departure.guideName ?? 'Sẽ thông báo trước khởi hành'}</ReviewRow>
            <ReviewRow label="Số người">{participants} × {formatVnd(tour.pricePerPerson)}</ReviewRow>
            <ReviewRow label="Liên hệ">{contactName} · {contactPhone}</ReviewRow>
            <ReviewRow label="Thanh toán">
              {payment === 'ROOM' ? `Ghi nợ vào phòng (${room?.bookingCode})` : 'Thanh toán trực tuyến'}
            </ReviewRow>
            <div className="flex justify-between border-t border-cream-200 pt-3">
              <dt className="font-bold text-navy-900">Tổng cộng</dt>
              <dd className="text-xl font-black text-gold-700">{formatVnd(total)}</dd>
            </div>
          </dl>
          <Alert tone="info">
            Sau khi xác nhận, mã QR vé tour sẽ hiển thị ngay và được gửi tới email {user?.email}.
          </Alert>
        </div>
      )}

      {step === 'success' && booking && <TourTicket booking={booking} />}
    </Modal>
  );
}

function PaymentOption({
  checked,
  disabled,
  onSelect,
  title,
  desc,
}: {
  checked: boolean;
  disabled?: boolean;
  onSelect: () => void;
  title: string;
  desc: string;
}) {
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={onSelect}
      className={
        'rounded-xl p-3 text-left ring-2 transition disabled:cursor-not-allowed disabled:opacity-50 ' +
        (checked ? 'bg-gold-500/10 ring-gold-500' : 'bg-white ring-cream-200 hover:ring-cream-300')
      }
    >
      <p className="text-sm font-bold text-navy-900">{title}</p>
      <p className="mt-0.5 text-xs text-ink-400">{desc}</p>
    </button>
  );
}

function ReviewRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex justify-between gap-4">
      <dt className="text-ink-400">{label}</dt>
      <dd className="text-right font-semibold text-navy-900">{children}</dd>
    </div>
  );
}
