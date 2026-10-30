/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, Check, CheckCircle2, Hotel, Search, ShieldCheck, Sparkles, X } from 'lucide-react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { ErrorText, Input, Label, Textarea } from '@/components/common/Field';
import SepayPaymentPanel from '@/components/payment/SepayPaymentPanel';
import PendingPaymentNotice from '@/components/payment/PendingPaymentNotice';
import PATH from '@/configs/path';
import { PAYMENT_HOLD_MINUTES } from '@/constants/datPhong.constant';
import { useAuth } from '../../context/useAuth';
import { tourService } from '../../services/tourService';
import { folioService } from '../../services/folioService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import { formatDate, formatVnd } from '../../lib/format';
import type { DatTourResponse, PhongLuuTruResponse, TourResponse } from '../../types';
import type { FolioItem } from '@/types/folio.interface';
import { formatTime } from '@/lib/tourFormat';

type Step = 'schedule' | 'contact' | 'participants' | 'payment' | 'review' | 'success';
type PaymentMethod = 'ONLINE' | 'ROOM';

interface Props {
  open: boolean;
  tour: TourResponse;
  initialDepartureId?: string;
  onClose: () => void;
  onBooked?: (booking: DatTourResponse) => void;
  /**
   * Lễ tân đặt hộ khách tại quầy: không lấy thông tin tài khoản nhân viên làm người đặt, email không bắt buộc,
   * "Ghi vào hóa đơn phòng" cho chọn bất kỳ lượt lưu trú đang CHECKED_IN (PAY-11).
   */
  counter?: boolean;
}

const STEPS: Exclude<Step, 'success'>[] = ['schedule', 'contact', 'participants', 'review', 'payment'];
const STEP_LABELS = ['Lịch đi', 'Người đặt', 'Người tham gia', 'Xác nhận', 'Thanh toán'];

interface KhachForm { fullName: string; phone: string; dateOfBirth: string }
const KHACH_TRONG: KhachForm = { fullName: '', phone: '', dateOfBirth: '' };
const PHONE_VN = /^0[0-9]{9,10}$/;
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/**
 * PAY-08: khách có hoặc không có tài khoản đều đặt được.
 * Thanh toán 100% qua SePay (PAY-01) — booking xác nhận và phát vé ngay khi nhận đủ tiền.
 * Khách đang lưu trú (đã đăng nhập) có thể ghi chi phí vào hóa đơn phòng (PAY-06).
 */
export default function TourBookingModal({ open, tour, initialDepartureId, onClose, onBooked, counter = false }: Props) {
  const { user, isAuthenticated } = useAuth();

  const [step, setStep] = useState<Step>('schedule');
  const [departureId, setDepartureId] = useState('');
  /** Giữ nguyên chuỗi đang gõ: nếu ép về number, "0010" vẫn hiện vì giá trị số không đổi nên React không ghi lại DOM. */
  const [soKhachText, setSoKhachText] = useState('1');
  const [contactName, setContactName] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [confirmEmail, setConfirmEmail] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [specialRequests, setSpecialRequests] = useState('');
  /** Có thể dài hơn số khách: giảm rồi tăng lại vẫn giữ thông tin đã nhập. */
  const [khach, setKhach] = useState<KhachForm[]>([]);
  const [bookerJoins, setBookerJoins] = useState(true);
  const [payment, setPayment] = useState<PaymentMethod>('ONLINE');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [room, setRoom] = useState<PhongLuuTruResponse | null>(null);
  /** Chế độ tại quầy: các sổ Folio đang OPEN để ghi chi phí tour vào phòng. */
  const [dsFolio, setDsFolio] = useState<FolioItem[]>([]);
  const [luuTruId, setLuuTruId] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [booking, setBooking] = useState<DatTourResponse | null>(null);

  /** Bộ lọc và tìm kiếm phòng / Sổ Folio khi ghi vào hóa đơn phòng (chế độ tại quầy) */
  const [roomSearchQuery, setRoomSearchQuery] = useState('');
  const [onlyMatchingRooms, setOnlyMatchingRooms] = useState(false);
  const [confirmMismatch, setConfirmMismatch] = useState(false);

  useEffect(() => {
    if (!open) return;
    setStep('schedule');
    setDepartureId(initialDepartureId ?? tour.departures[0]?.id ?? '');
    setSoKhachText(String(Math.max(1, tour.minParticipants ?? 1)));
    // Đặt hộ tại quầy: người đặt là khách, không phải nhân viên đang đăng nhập
    const nguoiDat = counter ? null : user;
    setContactName(nguoiDat?.fullName ?? '');
    setContactEmail(nguoiDat?.email ?? '');
    setConfirmEmail(nguoiDat?.email ?? '');
    setContactPhone(nguoiDat?.phone ?? '');
    setSpecialRequests('');
    setKhach([]);
    setBookerJoins(true);
    setPayment('ONLINE');
    setErrors({});
    setBooking(null);
    setRoom(null);
    setDsFolio([]);
    setLuuTruId('');
    setRoomSearchQuery('');
    setOnlyMatchingRooms(false);
    setConfirmMismatch(false);

    if (!isAuthenticated) return;
    let alive = true;
    if (counter) {
      folioService.layTatCaFolioAdmin()
        .then((items) => {
          if (alive) {
            const activeFolios = items.filter((f) => f.status === 'OPEN');
            setDsFolio(activeFolios);
          }
        })
        .catch(() => alive && setDsFolio([]));
    } else {
      tourService.getPhongDangLuuTru()
        .then((value) => alive && setRoom(value))
        .catch(() => alive && setRoom(null));
    }
    return () => { alive = false; };
  }, [open, initialDepartureId, tour.departures, tour.minParticipants, user, isAuthenticated, counter]);

  const departure = useMemo(
    () => tour.departures.find((item) => item.id === departureId),
    [tour.departures, departureId]
  );
  const minKhach = Math.max(1, tour.minParticipants ?? 1);
  const maxKhach = departure?.availableSlots ?? 100;
  const participants = Math.floor(Number(soKhachText)) || 0;
  const total = Number(tour.pricePerPerson) * participants;
  /** Danh sách đúng bằng số khách; Khách 1 là người đặt nếu họ cũng tham gia. */
  const dsKhach: KhachForm[] = Array.from({ length: Math.min(participants, maxKhach) }, (_, i) => {
    const k = khach[i] ?? KHACH_TRONG;
    return i === 0 && bookerJoins ? { ...k, fullName: contactName.trim(), phone: contactPhone.trim() } : k;
  });
  const suaKhach = (index: number, field: keyof KhachForm, value: string) => setKhach((prev) => {
    const nextList = [...prev];
    while (nextList.length <= index) nextList.push(KHACH_TRONG);
    nextList[index] = { ...nextList[index], [field]: value };
    return nextList;
  });
  const homNay = new Date().toISOString().slice(0, 10);

  /** Đối soát thông tin khách đặt tour và Sổ Folio phòng lưu trú */
  const normalizeText = (text?: string | null) =>
    (text ?? '')
      .toLowerCase()
      .trim()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '');

  const cleanPhoneNumber = (phone?: string | null) => (phone ?? '').replace(/\D/g, '');

  const checkRoomMatch = useCallback(
    (item: FolioItem) => {
      const bookerPhone = cleanPhoneNumber(contactPhone);
      const roomPhone = cleanPhoneNumber(item.contactPhone);
      const isPhoneMatch =
        bookerPhone.length >= 7 &&
        roomPhone.length >= 7 &&
        (bookerPhone === roomPhone || bookerPhone.endsWith(roomPhone) || roomPhone.endsWith(bookerPhone));

      const bookerName = normalizeText(contactName);
      const roomName = normalizeText(item.contactName);
      const isNameMatch =
        bookerName.length > 0 &&
        (bookerName === roomName || roomName.includes(bookerName) || bookerName.includes(roomName));

      return {
        isPhoneMatch,
        isNameMatch,
        isFullMatch: isPhoneMatch && isNameMatch,
        isAnyMatch: isPhoneMatch || isNameMatch,
      };
    },
    [contactPhone, contactName]
  );

  const selectedFolio = useMemo(
    () => dsFolio.find((item) => item.datPhongId === luuTruId),
    [dsFolio, luuTruId]
  );

  const selectedRoomMatch = useMemo(
    () => (selectedFolio ? checkRoomMatch(selectedFolio) : null),
    [selectedFolio, checkRoomMatch]
  );

  const isMismatch = selectedRoomMatch ? !selectedRoomMatch.isAnyMatch : false;

  const matchingFoliosCount = useMemo(
    () => dsFolio.filter((item) => checkRoomMatch(item).isAnyMatch).length,
    [dsFolio, checkRoomMatch]
  );

  // Tự động gán phòng nếu có đúng 1 phòng/Folio khớp chính xác SĐT hoặc cả SĐT & Tên
  useEffect(() => {
    if (counter && payment === 'ROOM' && !luuTruId && dsFolio.length > 0) {
      const fullMatches = dsFolio.filter((item) => checkRoomMatch(item).isFullMatch);
      if (fullMatches.length === 1) {
        setLuuTruId(fullMatches[0].datPhongId);
        return;
      }
      const phoneMatches = dsFolio.filter((item) => checkRoomMatch(item).isPhoneMatch);
      if (phoneMatches.length === 1) {
        setLuuTruId(phoneMatches[0].datPhongId);
      }
    }
  }, [counter, payment, luuTruId, dsFolio, checkRoomMatch]);

  const filteredDsFolio = useMemo(() => {
    const query = normalizeText(roomSearchQuery);
    return dsFolio
      .map((item) => ({
        folio: item,
        match: checkRoomMatch(item),
      }))
      .filter(({ folio: item, match }) => {
        if (onlyMatchingRooms && !match.isAnyMatch) return false;
        if (!query) return true;

        const roomNum = normalizeText(item.roomNumber);
        const name = normalizeText(item.contactName);
        const phone = cleanPhoneNumber(item.contactPhone);
        const code = normalizeText(item.bookingCode);
        const hangPhong = normalizeText(item.hangPhongName);
        const folioNum = normalizeText(item.folioNumber);

        return (
          roomNum.includes(query) ||
          name.includes(query) ||
          phone.includes(query) ||
          code.includes(query) ||
          hangPhong.includes(query) ||
          folioNum.includes(query)
        );
      })
      .sort((itemA, itemB) => {
        if (itemA.match.isFullMatch && !itemB.match.isFullMatch) return -1;
        if (!itemA.match.isFullMatch && itemB.match.isFullMatch) return 1;
        if (itemA.match.isAnyMatch && !itemB.match.isAnyMatch) return -1;
        if (!itemA.match.isAnyMatch && itemB.match.isAnyMatch) return 1;
        return (itemA.folio.roomNumber ?? '').localeCompare(itemB.folio.roomNumber ?? '', undefined, { numeric: true });
      });
  }, [dsFolio, roomSearchQuery, onlyMatchingRooms, checkRoomMatch]);

  const handleSelectRoom = (newId: string) => {
    setLuuTruId(newId);
    setConfirmMismatch(false);
    setErrors((previousState) => {
      const nextErrors = { ...previousState };
      delete nextErrors.datPhongId;
      return nextErrors;
    });
  };

  /** Chỉ nhận chữ số và bỏ số 0 ở đầu ngay khi gõ. */
  const nhapSoKhach = (value: string) => setSoKhachText(value.replace(/\D/g, '').replace(/^0+(?=\d)/, '').slice(0, 3));
  /** Rời ô nhập hoặc bấm +/− thì đưa về khoảng hợp lệ. */
  const chotSoKhach = (value: number) => setSoKhachText(String(Math.min(Math.max(value, minKhach), maxKhach)));
  const stepIndex = step === 'success' ? STEPS.length : STEPS.indexOf(step);

  const validateStep = () => {
    const next: Record<string, string> = {};
    if (step === 'schedule') {
      if (!departure) next.lichKhoiHanhId = 'Vui lòng chọn lịch khởi hành';
    }
    if (step === 'contact') {
      if (!contactName.trim()) next.contactName = 'Tên liên hệ là bắt buộc';
      if (counter) {
        // Tại quầy: email không bắt buộc, có nhập thì phải đúng định dạng
        if (contactEmail.trim() && !EMAIL_RE.test(contactEmail.trim())) next.contactEmail = 'Email không hợp lệ';
      } else if (!EMAIL_RE.test(contactEmail.trim())) next.contactEmail = 'Email không hợp lệ';
      else if (confirmEmail.trim().toLowerCase() !== contactEmail.trim().toLowerCase()) next.confirmEmail = 'Email nhập lại không khớp';
      if (!PHONE_VN.test(contactPhone.trim())) next.contactPhone = 'Số điện thoại VN hợp lệ gồm 10–11 số';
      if (specialRequests.length > 500) next.specialRequests = 'Ghi chú tối đa 500 ký tự';
    }
    if (step === 'participants') {
      if (participants < minKhach) next.numParticipants = `Tối thiểu ${minKhach} người`;
      else if (departure && participants > departure.availableSlots) next.numParticipants = `Chỉ còn ${departure.availableSlots} chỗ`;
      dsKhach.forEach((k, i) => {
        if (!k.fullName.trim()) next[`participants[${i}].fullName`] = 'Họ tên là bắt buộc';
        else if (k.fullName.trim().length > 150) next[`participants[${i}].fullName`] = 'Họ tên tối đa 150 ký tự';
        if (k.phone.trim() && !PHONE_VN.test(k.phone.trim())) next[`participants[${i}].phone`] = 'Số điện thoại không hợp lệ';
        if (k.dateOfBirth && k.dateOfBirth >= homNay) next[`participants[${i}].dateOfBirth`] = 'Ngày sinh phải trước hôm nay';
      });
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
    if (counter && payment === 'ROOM') {
      if (!luuTruId) {
        setErrors({ datPhongId: 'Vui lòng chọn Sổ Folio phòng đang lưu trú để ghi chi phí tour' });
        return;
      }
      if (isMismatch && !confirmMismatch) {
        setErrors({ datPhongId: 'Vui lòng tích xác nhận đã đối chiếu thông tin chủ phòng trước khi ghi nợ' });
        toast.error('Thông tin người đặt không trùng khớp với chủ phòng. Vui lòng đối chiếu và xác nhận.');
        return;
      }
    }
    setSubmitting(true);
    try {
      const result = await tourService.datTour({
        lichKhoiHanhId: departure.id,
        numParticipants: participants,
        participants: dsKhach.map((k, i) => ({
          fullName: k.fullName.trim(),
          phone: k.phone.trim() || undefined,
          dateOfBirth: k.dateOfBirth || undefined,
          isBooker: i === 0 && bookerJoins,
        })),
        contactName: contactName.trim(),
        contactEmail: contactEmail.trim() || undefined,
        contactPhone: contactPhone.trim(),
        specialRequests: specialRequests.trim() || undefined,
        chargeToRoom: payment === 'ROOM',
        datPhongId: payment !== 'ROOM' ? undefined : counter ? luuTruId : room?.datPhongId,
      });
      setBooking(result);
      if (result.payment) {
        setStep('payment');
      } else {
        // Charge to Room: chi phí ghi vào folio, thanh toán khi trả phòng
        setStep('success');
        toast.success(result.chargeToRoom ? 'Đã ghi nhận chi phí tour vào sổ Folio phòng!' : 'Đã gửi yêu cầu đặt tour!');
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
            ? <Button
                onClick={submit}
                loading={submitting}
                disabled={submitting || (counter && payment === 'ROOM' && (!luuTruId || (isMismatch && !confirmMismatch)))}
              >
              {payment === 'ROOM' ? 'Xác nhận ghi vào Sổ Folio' : 'Thanh toán'}
            </Button>
            : <Button onClick={next}>Tiếp tục</Button>}
        </>
      );

  return (
    <Modal open={open} onClose={submitting ? () => undefined : onClose} size="lg"
      title={step === 'success' ? (paid ? 'Đặt tour thành công' : 'Đã gửi yêu cầu đặt tour') : `${counter ? 'Đặt hộ khách' : 'Đặt tour'}: ${tour.name}`}
      subtitle={step === 'success' ? undefined : `Bước ${stepIndex + 1}/${STEPS.length} — ${STEP_LABELS[stepIndex]}`}
      footer={footer}>
      {step !== 'success' && (
        <ol className="mb-6 flex items-start" aria-label="Tiến trình đặt tour">
          {STEP_LABELS.map((label, index) => {
            const daXong = index < stepIndex;
            const dangO = index === stepIndex;
            return (
              <li key={label} className="flex flex-1 flex-col items-center" aria-current={dangO ? 'step' : undefined}>
                <div className="flex w-full items-center">
                  <span className={`h-0.5 flex-1 rounded-full ${index === 0 ? 'bg-transparent' : index <= stepIndex ? 'bg-gold-500' : 'bg-cream-200'}`} />
                  <span
                    className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-xs font-black ring-2 transition ${dangO
                      ? 'bg-gold-500 text-white ring-gold-500 ring-offset-2 ring-offset-white'
                      : daXong
                        ? 'bg-gold-100 text-gold-700 ring-gold-500'
                        : 'bg-white text-ink-400 ring-cream-200'
                      }`}
                  >
                    {daXong ? <Check size={15} strokeWidth={3} aria-hidden /> : index + 1}
                  </span>
                  <span className={`h-0.5 flex-1 rounded-full ${index === STEP_LABELS.length - 1 ? 'bg-transparent' : index < stepIndex ? 'bg-gold-500' : 'bg-cream-200'}`} />
                </div>
                <p className={`mt-1.5 text-center text-[11px] ${dangO ? 'font-bold text-navy-900' : daXong ? 'font-semibold text-ink-600' : 'text-ink-400'}`}>
                  <span className="sr-only">{`Bước ${index + 1}: `}</span>{label}
                </p>
              </li>
            );
          })}
        </ol>
      )}

      {step === 'schedule' && (
        <div className="space-y-5">
          {!counter && <PendingPaymentNotice onResume={onClose} />}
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

          <div className="flex items-center justify-end gap-2 border-t border-cream-200 pt-4 text-sm">
            Giá tour: <strong className="text-lg text-gold-500">{formatVnd(tour.pricePerPerson)}</strong> / người
          </div>
        </div>
      )}

      {step === 'contact' && (
        <div className="space-y-4">
          {counter && (
            <Alert tone="info">Nhập thông tin của khách đặt tour tại quầy. Email không bắt buộc — có email thì khách nhận được lịch trình tour.</Alert>
          )}
          {!isAuthenticated && (
            <p className="text-xs text-ink-400">
              Không cần tài khoản — dùng mã booking và email để tra cứu.{' '}
              <Link to={PATH.LOGIN} onClick={onClose} className="font-semibold text-gold-700 underline">Đăng nhập</Link>{' '}
              để theo dõi booking trong "Dịch vụ đã đặt của tôi".
            </p>
          )}
          <Input label="Họ và tên người đặt tour" required autoComplete="name" value={contactName} onChange={(e) => setContactName(e.target.value)} error={errors.contactName} />
          {counter ? (
            <div className="grid gap-4 sm:grid-cols-2">
              <Input label="Số điện thoại" required inputMode="tel" autoComplete="off" value={contactPhone} onChange={(e) => setContactPhone(e.target.value)} error={errors.contactPhone} />
              <Input label="Email (không bắt buộc)" type="email" autoComplete="off" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} error={errors.contactEmail} />
            </div>
          ) : (
            <>
              <div className="grid gap-4 sm:grid-cols-2">
                <Input label="Email nhận vé" required type="email" autoComplete="email" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} error={errors.contactEmail} />
                <Input label="Nhập lại email" required type="email" autoComplete="off" value={confirmEmail} onChange={(e) => setConfirmEmail(e.target.value)} error={errors.confirmEmail} />
              </div>
              <Input label="Số điện thoại" required inputMode="tel" autoComplete="tel" value={contactPhone} onChange={(e) => setContactPhone(e.target.value)} error={errors.contactPhone} />
            </>
          )}
          <Textarea label="Yêu cầu đặc biệt (không bắt buộc)" maxLength={500} value={specialRequests}
            placeholder="Ví dụ: dị ứng thực phẩm, có trẻ nhỏ, người cao tuổi hoặc cần hỗ trợ di chuyển…"
            onChange={(e) => setSpecialRequests(e.target.value)} error={errors.specialRequests} />
          <p className="text-right text-xs text-ink-400">{specialRequests.length}/500</p>
        </div>
      )}

      {step === 'participants' && (
        <div className="space-y-5">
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

          <label className="flex cursor-pointer items-center gap-2 text-sm font-semibold text-navy-900">
            <input type="checkbox" className="h-4 w-4 accent-gold-500" checked={bookerJoins} onChange={(e) => setBookerJoins(e.target.checked)} />
            Người đặt tour ({contactName.trim() || 'chưa nhập tên'}) cũng tham gia
          </label>

          <div>
            <div className="mb-2 flex items-center justify-between">
              <p className="text-sm font-bold text-navy-900">Danh sách người tham gia</p>
              <p className="text-xs text-ink-400">{dsKhach.length} khách</p>
            </div>
            <ol className="max-h-[22rem] space-y-3 overflow-y-auto pr-1">
              {dsKhach.map((k, i) => {
                const laNguoiDat = i === 0 && bookerJoins;
                return (
                  <li key={i} className="rounded-xl bg-white p-3 ring-1 ring-cream-200">
                    <div className="mb-2 flex items-center gap-2">
                      <p className="text-sm font-bold text-navy-900">Khách {i + 1}</p>
                      {laNguoiDat && <span className="rounded-full bg-sky-500/12 px-2 py-0.5 text-[11px] font-bold text-sky-700">Người đặt tour</span>}
                    </div>
                    <div className="grid gap-3 sm:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_minmax(0,1fr)]">
                      <Input label="Họ và tên" required autoComplete="off" value={k.fullName} disabled={laNguoiDat}
                        onChange={(e) => suaKhach(i, 'fullName', e.target.value)} error={errors[`participants[${i}].fullName`]} />
                      <Input label="Số điện thoại" inputMode="tel" value={k.phone} disabled={laNguoiDat}
                        onChange={(e) => suaKhach(i, 'phone', e.target.value)} error={errors[`participants[${i}].phone`]} />
                      <Input label="Ngày sinh" type="date" max={homNay} value={k.dateOfBirth}
                        onChange={(e) => suaKhach(i, 'dateOfBirth', e.target.value)} error={errors[`participants[${i}].dateOfBirth`]} />
                    </div>
                  </li>
                );
              })}
            </ol>
            {bookerJoins && <p className="mt-2 text-xs text-ink-400">Thông tin Khách 1 lấy từ bước Người đặt — quay lại bước trước để sửa.</p>}
          </div>

          <div className="flex items-center justify-end gap-2 border-t border-cream-200 pt-4 text-sm">
            Tạm tính: <strong className="text-lg text-gold-500">{formatVnd(total)}</strong>
          </div>
        </div>
      )}

      {step === 'review' && departure && (
        <div className="space-y-4">
          <dl className="space-y-2.5 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">
            <ReviewRow label="Tour">{tour.name}</ReviewRow>
            <ReviewRow label="Khởi hành">{formatDate(departure.departureDate)} {formatTime(departure.departureTime)}</ReviewRow>
            <ReviewRow label="Số khách">{participants} × {formatVnd(tour.pricePerPerson)}</ReviewRow>
            <ReviewRow label="Người đặt tour">{contactName}</ReviewRow>
            <ReviewRow label="Email nhận vé">{contactEmail.trim() || '—'}</ReviewRow>
            <ReviewRow label="Điện thoại">{contactPhone}</ReviewRow>
            {specialRequests && <ReviewRow label="Yêu cầu đặc biệt">{specialRequests}</ReviewRow>}
            <div className="border-t border-cream-200 pt-3">
              <dt className="mb-1.5 text-ink-400">Người tham gia ({dsKhach.length})</dt>
              <dd>
                <ol className="space-y-1">
                  {dsKhach.map((k, i) => (
                    <li key={i} className="flex justify-between gap-4">
                      <span className="font-semibold text-navy-900">{i + 1}. {k.fullName}{i === 0 && bookerJoins ? ' (người đặt)' : ''}</span>
                      <span className="text-xs text-ink-600">{[k.phone, k.dateOfBirth && formatDate(k.dateOfBirth)].filter(Boolean).join(' · ')}</span>
                    </li>
                  ))}
                </ol>
              </dd>
            </div>
            <div className="flex justify-between border-t border-cream-200 pt-3"><dt className="font-bold">Tổng thanh toán</dt><dd className="text-xl font-black text-gold-700">{formatVnd(total)}</dd></div>
          </dl>

          {isAuthenticated && (
            <div className="space-y-2">
              <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Hình thức thanh toán</p>
              <PaymentOption checked={payment === 'ONLINE'} onSelect={() => setPayment('ONLINE')} title="Chuyển khoản ngân hàng (VietQR)"
                desc="Thanh toán 100% ngay — booking được xác nhận và phát vé tự động" />
              {counter ? (
                <>
                  <PaymentOption checked={payment === 'ROOM'} disabled={dsFolio.length === 0} onSelect={() => setPayment('ROOM')} title="Ghi vào Sổ Folio phòng"
                    desc={dsFolio.length ? 'Khách đang lưu trú — thanh toán cùng Sổ Folio khi trả phòng' : 'Hiện không có Sổ Folio nào đang mở'} />
                  {payment === 'ROOM' && (
                    <div className="space-y-3 rounded-2xl border border-cream-300 bg-cream-50/50 p-4">
                      <div className="flex items-center justify-between gap-2">
                        <Label required>Sổ Folio / Khách đang lưu trú</Label>
                        {matchingFoliosCount > 0 && (
                          <button
                            type="button"
                            onClick={() => setOnlyMatchingRooms((previousState) => !previousState)}
                            className={`flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-bold transition ${
                              onlyMatchingRooms
                                ? 'bg-emerald-600 text-white shadow-sm'
                                : 'bg-emerald-100 text-emerald-800 hover:bg-emerald-200 ring-1 ring-emerald-300'
                            }`}
                          >
                            <Sparkles size={12} />
                            {onlyMatchingRooms ? 'Hiện tất cả' : `Gợi ý: ${matchingFoliosCount} sổ khớp khách`}
                          </button>
                        )}
                      </div>

                      {/* Bộ lọc tìm kiếm nhanh nhiều trường */}
                      <div className="relative">
                        <Search className="absolute left-3 top-1/2 -translate-y-1/2 text-ink-400" size={16} />
                        <input
                          type="text"
                          value={roomSearchQuery}
                          onChange={(event) => setRoomSearchQuery(event.target.value)}
                          placeholder="Tìm theo số phòng, tên khách, SĐT, mã booking hoặc mã Folio..."
                          className="w-full rounded-xl border border-cream-300 bg-white py-2 pl-9 pr-8 text-sm text-navy-900 placeholder:text-ink-400 focus:border-gold-500 focus:outline-none"
                        />
                        {roomSearchQuery && (
                          <button
                            type="button"
                            onClick={() => setRoomSearchQuery('')}
                            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-ink-400 hover:text-navy-900"
                            aria-label="Xóa tìm kiếm"
                          >
                            <X size={15} />
                          </button>
                        )}
                      </div>

                      {/* Danh sách Sổ Folio đã lọc */}
                      <div>
                        <select
                          value={luuTruId}
                          onChange={(event) => handleSelectRoom(event.target.value)}
                          className="w-full rounded-xl border border-cream-300 bg-white px-3 py-2.5 text-sm font-semibold text-navy-900 focus:border-gold-500 focus:outline-none"
                        >
                          <option value="">— Chọn Sổ Folio ({filteredDsFolio.length} sổ khả dụng) —</option>
                          {filteredDsFolio.map(({ folio: dp }) => (
                            <option key={dp.id} value={dp.datPhongId}>
                              Phòng {dp.roomNumber || 'Chưa gán'} · {dp.contactName} — Sổ Folio #{dp.folioNumber}
                            </option>
                          ))}
                        </select>
                        <ErrorText>{errors.datPhongId}</ErrorText>
                      </div>

                      {/* Thẻ đối soát chi tiết khi đã chọn Folio */}
                      {selectedFolio && (
                        <div className="space-y-2.5 pt-1">
                          <div className="rounded-xl border border-cream-300 bg-white p-3.5 text-xs text-navy-900 shadow-xs space-y-2">
                            <div className="flex items-center justify-between border-b border-cream-200 pb-2">
                              <span className="flex items-center gap-1.5 font-bold text-navy-900">
                                <Hotel size={14} className="text-gold-600" />
                                Phòng {selectedFolio.roomNumber || 'Chưa gán'} {selectedFolio.hangPhongName ? `· ${selectedFolio.hangPhongName}` : ''}
                              </span>
                              <span className="rounded-full bg-emerald-100 px-2 py-0.5 text-[11px] font-bold text-emerald-800">
                                Sổ Folio đang mở
                              </span>
                            </div>

                            <div className="grid grid-cols-2 gap-x-4 gap-y-1.5">
                              <div>
                                <p className="text-ink-400">Chủ phòng lưu trú:</p>
                                <p className="font-bold text-navy-900">{selectedFolio.contactName}</p>
                              </div>
                              <div>
                                <p className="text-ink-400">Số điện thoại chủ phòng:</p>
                                <p className="font-bold text-navy-900">{selectedFolio.contactPhone || '—'}</p>
                              </div>
                              <div>
                                <p className="text-ink-400">Mã đơn đặt phòng:</p>
                                <p className="font-mono font-semibold text-gold-700">#{selectedFolio.bookingCode}</p>
                              </div>
                              <div>
                                <p className="text-ink-400">Mã sổ Folio:</p>
                                <p className="font-mono font-semibold text-navy-900">#{selectedFolio.folioNumber}</p>
                              </div>
                              <div>
                                <p className="text-ink-400">Dư nợ Folio hiện tại:</p>
                                <p className="font-bold text-amber-700">{formatVnd(selectedFolio.balance)}</p>
                              </div>
                            </div>
                          </div>

                          {/* Đánh giá khớp / lệch thông tin */}
                          {selectedRoomMatch?.isAnyMatch ? (
                            <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-xs text-emerald-900">
                              <ShieldCheck size={18} className="mt-0.5 shrink-0 text-emerald-600" />
                              <div className="leading-relaxed">
                                <p className="font-bold">Thông tin trùng khớp an toàn</p>
                                <p className="text-emerald-800">
                                  Khách đặt tour trùng khớp{' '}
                                  {selectedRoomMatch.isFullMatch
                                    ? 'cả Họ tên và Số điện thoại'
                                    : selectedRoomMatch.isPhoneMatch
                                      ? 'Số điện thoại'
                                      : 'Họ tên'}{' '}
                                  với khách đại diện phòng {selectedFolio.roomNumber || 'Chưa gán'}.
                                </p>
                              </div>
                            </div>
                          ) : (
                            <div className="space-y-2.5 rounded-xl border border-amber-300 bg-amber-50 p-3.5 text-xs">
                              <div className="flex items-start gap-2">
                                <AlertTriangle className="mt-0.5 shrink-0 text-amber-600" size={18} />
                                <div className="space-y-1">
                                  <p className="font-bold text-amber-950">Cảnh báo: Thông tin không trùng khớp</p>
                                  <p className="leading-relaxed text-amber-900">
                                    • Người đặt tour: <b>{contactName}</b> ({contactPhone || 'Không có SĐT'})<br />
                                    • Chủ sổ Folio (Phòng <b>{selectedFolio.roomNumber || '?'}</b>): <b>{selectedFolio.contactName}</b> ({selectedFolio.contactPhone || 'Không có SĐT'})
                                  </p>
                                  <p className="text-[11px] text-amber-800 italic">
                                    Khách đặt tour có thể là người lưu trú cùng phòng hoặc được chủ phòng ủy quyền.
                                  </p>
                                </div>
                              </div>
                              <label className="flex cursor-pointer items-start gap-2.5 border-t border-amber-200/90 pt-2.5">
                                <input
                                  type="checkbox"
                                  className="mt-0.5 h-4 w-4 rounded accent-gold-500 cursor-pointer"
                                  checked={confirmMismatch}
                                  onChange={(event) => {
                                    setConfirmMismatch(event.target.checked);
                                    setErrors((previousState) => {
                                      const nextErrors = { ...previousState };
                                      delete nextErrors.datPhongId;
                                      return nextErrors;
                                    });
                                  }}
                                />
                                <span className="font-semibold leading-relaxed text-amber-950">
                                  Tôi (Lễ tân) xác nhận đã kiểm tra đối chiếu thẻ phòng/CCCD và khách này được chủ phòng đồng ý ghi nợ chi phí tour vào Sổ Folio.
                                </span>
                              </label>
                            </div>
                          )}
                        </div>
                      )}
                    </div>
                  )}
                </>
              ) : (
                <PaymentOption checked={payment === 'ROOM'} disabled={!room} onSelect={() => setPayment('ROOM')} title="Ghi vào hóa đơn phòng"
                  desc={room ? `Phòng ${room.roomNumber ?? ''} — ${room.bookingCode}, thanh toán khi trả phòng` : 'Chỉ áp dụng khi đang lưu trú tại resort'} />
              )}
            </div>
          )}

          <Alert tone="info">
            {payment === 'ROOM'
              ? 'Chi phí tour được ghi vào hóa đơn phòng. Vé QR được phát hành sau khi lễ tân xác nhận.'
              : counter
                ? `Bấm Thanh toán để giữ chỗ ${PAYMENT_HOLD_MINUTES} phút và hiện mã QR cho khách quét. Booking được xác nhận ngay khi nhận đủ tiền.`
                : `Bấm Thanh toán để giữ chỗ ${PAYMENT_HOLD_MINUTES} phút và nhận mã QR. Booking được xác nhận và phát vé ngay khi nhận đủ tiền.`}
          </Alert>
        </div>
      )}

      {step === 'payment' && booking && (
        <div className="space-y-3">
          <SepayPaymentPanel initialPayment={booking.payment} onPaid={handlePaid} onExpired={handleExpired} rememberPending={!counter} />
          {counter ? (
            <p className="text-center text-xs text-ink-400">
              Đưa mã QR cho khách quét. Mã booking <b>{booking.bookingCode}</b> — theo dõi tại mục Khách đặt tour.
            </p>
          ) : <p className="text-center text-xs text-ink-400">
            Lỡ đóng cửa sổ? Vào <Link to={PATH.BOOKING_LOOKUP} onClick={onClose} className="font-semibold text-gold-700 underline">Tra cứu đơn</Link>{' '}
            với mã <b>{booking.bookingCode}</b> và email đã nhập để quét QR tiếp.
          </p>}
        </div>
      )}

      {step === 'success' && booking && (
        <div className="space-y-4 text-center">
          {paid && <CheckCircle2 size={44} className="mx-auto text-emerald-600" />}
          <div className="rounded-2xl bg-amber-50 p-6 ring-1 ring-amber-200">
            <p className="text-xs font-bold uppercase tracking-wider text-amber-700">Mã booking</p>
            <p className="mt-2 font-mono text-xl font-black text-navy-900">{booking.bookingCode}</p>
            <p className="mt-3 text-sm leading-relaxed text-amber-900">
              {booking.chargeToRoom
                ? 'Chi phí tour đã được ghi nợ vào sổ Folio của phòng thành công. Khách sẽ thanh toán khi làm thủ tục trả phòng (Check-out).'
                : paid
                  ? 'Đã nhận đủ thanh toán. Booking đã được xác nhận và phát vé QR — vui lòng lưu lại mã booking.'
                  : 'Chi phí tour sẽ ghi vào hóa đơn phòng. Vé QR được phát hành sau khi lễ tân xác nhận.'}
            </p>
          </div>
          {counter ? (
            <p className="text-sm text-ink-400">
              Booking đã có trong <Link to={PATH.ADMIN_TOUR_BOOKINGS} onClick={onClose} className="font-semibold text-gold-700 underline">Khách đặt tour</Link>.
            </p>
          ) : <p className="text-sm text-ink-400">
            Xem lại booking tại <Link to={PATH.BOOKING_LOOKUP} onClick={onClose} className="font-semibold text-gold-700 underline">Tra cứu đơn</Link>
            {isAuthenticated ? ' hoặc mục Dịch vụ đã đặt của tôi.' : '.'}
          </p>}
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
