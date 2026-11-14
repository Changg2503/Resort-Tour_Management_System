import { useEffect, useState } from 'react';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { Input, Select, Textarea } from '@/components/common/Field';
import { useAuth } from '@/context/useAuth';
import { toApiError } from '@/services/http';
import { restaurantService } from '@/services/restaurantService';
import type { DatBanResponse } from '@/types';
import {
  validateRestaurantReservation,
  type RestaurantReservationFormErrors,
} from '@/validations/restaurantReservation.validation';

const NO_TABLE_MESSAGE = 'Không còn bàn phù hợp trong khung giờ đã chọn. Vui lòng đổi ngày, giờ, số khách hoặc khu vực.';

function todayIso() {
  const today = new Date();
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
}

function nextStartTime() {
  const next = new Date();
  next.setMinutes(next.getMinutes() + 1, 0, 0);
  return `${String(next.getHours()).padStart(2, '0')}:${String(next.getMinutes()).padStart(2, '0')}`;
}

function isPastStart(reservationDate: string, slotStart: string) {
  const start = new Date(`${reservationDate}T${slotStart}:00`);
  return !Number.isNaN(start.getTime()) && start <= new Date();
}

/** @trace UC12 - Form đặt bàn công khai, backend tự gán bàn và trả về CONFIRMED. */
export default function TableReservationPanel() {
  const { user } = useAuth();
  const [reservationDate, setReservationDate] = useState(todayIso);
  const [slotStart, setSlotStart] = useState(nextStartTime);
  const [partySize, setPartySize] = useState('2');
  const [preferredZone, setPreferredZone] = useState('');
  const [reservationZones, setReservationZones] = useState<string[]>([]);
  const [zonesLoading, setZonesLoading] = useState(true);
  const [zonesError, setZonesError] = useState('');
  const [contactName, setContactName] = useState(user?.fullName ?? '');
  const [contactPhone, setContactPhone] = useState(user?.phone ?? '');
  const [contactEmail, setContactEmail] = useState(user?.email ?? '');
  const [note, setNote] = useState('');
  const [fieldErrors, setFieldErrors] = useState<RestaurantReservationFormErrors>({});
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<DatBanResponse | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      if (user?.fullName) setContactName(user.fullName);
      if (user?.phone) setContactPhone(user.phone);
      if (user?.email) setContactEmail(user.email);
    });
    return () => window.clearTimeout(timer);
  }, [user?.email, user?.fullName, user?.phone]);

  useEffect(() => {
    let mounted = true;
    const timer = window.setTimeout(() => {
      setZonesLoading(true);
      restaurantService.listReservationZones()
        .then((zones) => {
          if (!mounted) return;
          setReservationZones(zones);
          setZonesError('');
        })
        .catch(() => mounted && setZonesError('Không thể tải danh sách khu vực. Bạn vẫn có thể để hệ thống tự chọn bàn phù hợp.'))
        .finally(() => mounted && setZonesLoading(false));
    });
    return () => {
      mounted = false;
      window.clearTimeout(timer);
    };
  }, []);

  useEffect(() => {
    const refreshCurrentTime = () => {
      if (reservationDate === todayIso() && isPastStart(reservationDate, slotStart)) {
        setSlotStart(nextStartTime());
      }
    };
    refreshCurrentTime();
    const timer = window.setInterval(refreshCurrentTime, 60_000);
    return () => window.clearInterval(timer);
  }, [reservationDate, slotStart]);

  const clearFieldError = (field: keyof RestaurantReservationFormErrors) => {
    setFieldErrors((current) => ({ ...current, [field]: undefined }));
    setError('');
    setResult(null);
  };

  const createReservation = async () => {
    if (submitting) return;

    const values = {
      reservationDate,
      slotStart,
      partySize,
      preferredZone,
      contactName,
      contactPhone,
      contactEmail,
      note,
    };
    const validationErrors = validateRestaurantReservation(values);
    if (reservationDate && slotStart && isPastStart(reservationDate, slotStart)) {
      validationErrors.slotStart = 'Thời gian bắt đầu phải lớn hơn thời gian hiện tại.';
    }
    setFieldErrors(validationErrors);
    setError('');
    setResult(null);
    if (Object.keys(validationErrors).length > 0) return;

    setSubmitting(true);
    try {
      const created = await restaurantService.createReservation({
        preferredZone: preferredZone.trim() || undefined,
        reservationDate,
        slotStart,
        partySize: Number(partySize),
        contactName: contactName.trim(),
        contactPhone: contactPhone.trim(),
        contactEmail: contactEmail.trim() || undefined,
        note: note.trim() || undefined,
      });
      setResult(created);
    } catch (err) {
      const apiError = toApiError(err);
      setFieldErrors(apiError.fieldErrors as RestaurantReservationFormErrors);
      if (apiError.code === 409) setError(NO_TABLE_MESSAGE);
      else if (apiError.code === 429) setError('Bạn đã gửi quá nhiều yêu cầu. Vui lòng chờ một chút rồi thử lại.');
      else if (apiError.code === 0) setError('Không thể kết nối đến hệ thống đặt bàn. Vui lòng kiểm tra mạng và thử lại.');
      else setError(apiError.message || 'Không thể đặt bàn lúc này. Vui lòng thử lại sau.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form noValidate onSubmit={(event) => { event.preventDefault(); void createReservation(); }}>
      <div className="mt-10 rounded-2xl bg-white p-5 text-navy-900 shadow-soft">
        <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Đặt bàn ẩm thực</p>
        <h3 className="text-xl font-black">Đặt bàn trải nghiệm ẩm thực</h3>

        {error && <div className="mt-4"><Alert tone="warning" onClose={() => setError('')}>{error}</Alert></div>}
        {result && (
          <div className="mt-4 rounded-xl border border-green-200 bg-green-50 p-4">
            <p className="font-black text-green-800">Đặt bàn đã được xác nhận</p>
            <div className="mt-2 space-y-1 text-sm font-semibold text-green-900">
              <p>Bàn {result.tableNumber} · {result.zone} · sức chứa {result.capacity} khách</p>
              <p>{result.reservationDate}, {result.slotStart.slice(0, 5)} - {result.slotEnd.slice(0, 5)} · {result.partySize} khách</p>
              <p>Liên hệ: {result.contactName} · {result.contactPhone}{result.contactEmail ? ` · ${result.contactEmail}` : ''}</p>
              {result.contactEmail && <p>Thông tin xác nhận có thể được gửi đến email bạn đã cung cấp.</p>}
            </div>
          </div>
        )}

        <div className="mt-5 grid gap-4 md:grid-cols-4">
          <Input label="Ngày đặt bàn" type="date" min={todayIso()} required value={reservationDate} error={fieldErrors.reservationDate} onChange={(event) => { setReservationDate(event.target.value); clearFieldError('reservationDate'); }} />
          <Input label="Giờ bắt đầu" type="time" required value={slotStart} error={fieldErrors.slotStart} onChange={(event) => { setSlotStart(event.target.value); clearFieldError('slotStart'); }} />
          <Input label="Số lượng khách" type="number" min={1} required value={partySize} error={fieldErrors.partySize} onChange={(event) => { setPartySize(event.target.value); clearFieldError('partySize'); }} />
          <Select label="Khu vực mong muốn" value={preferredZone} error={fieldErrors.preferredZone} disabled={zonesLoading} onChange={(event) => { setPreferredZone(event.target.value); clearFieldError('preferredZone'); }}>
            <option value="">{zonesLoading ? 'Đang tải khu vực...' : 'Không có'}</option>
            {reservationZones.map((zone) => <option key={zone} value={zone}>{zone}</option>)}
          </Select>
        </div>

        {zonesError && <p className="mt-2 text-xs font-semibold text-amber-700">{zonesError}</p>}

        <p className="mt-3 text-xs font-semibold text-ink-500">Thời lượng đặt bàn là 2 giờ. Hệ thống sẽ tự động chọn bàn phù hợp và xác nhận ngay nếu còn bàn.</p>

        <div className="mt-4 grid gap-4 md:grid-cols-3">
          <Input label="Họ tên người liên hệ" maxLength={150} required value={contactName} error={fieldErrors.contactName} onChange={(event) => { setContactName(event.target.value); clearFieldError('contactName'); }} />
          <Input label="Số điện thoại" type="tel" inputMode="numeric" maxLength={20} required value={contactPhone} error={fieldErrors.contactPhone} onChange={(event) => { setContactPhone(event.target.value); clearFieldError('contactPhone'); }} />
          <Input label="Email" type="email" maxLength={190} value={contactEmail} error={fieldErrors.contactEmail} onChange={(event) => { setContactEmail(event.target.value); clearFieldError('contactEmail'); }} />
        </div>
        <div className="mt-4">
          <Textarea label="Ghi chú thêm" maxLength={300} value={note} error={fieldErrors.note} onChange={(event) => { setNote(event.target.value); clearFieldError('note'); }} placeholder="Ghế trẻ em, dị ứng món..." />
        </div>

        <div className="mt-5">
          <Button type="submit" loading={submitting} disabled={submitting}>Xác nhận đặt bàn</Button>
        </div>
      </div>
    </form>
  );
}
