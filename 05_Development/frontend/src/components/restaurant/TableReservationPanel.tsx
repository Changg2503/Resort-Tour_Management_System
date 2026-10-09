import { useEffect, useRef, useState } from 'react';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { Input, Select, Textarea } from '@/components/common/Field';
import { getErrorMessage, toApiError } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import { useAuth } from '../../context/useAuth';
import type { DatBanResponse } from '../../types';

const NO_TABLE_MESSAGE = 'Khu vực này hiện không còn bàn phù hợp trong khung giờ đã chọn. Vui lòng chọn khu vực khác.';

function todayIso() {
  const today = new Date();
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
}

function nextStartTime() {
  const next = new Date();
  next.setMinutes(next.getMinutes() + 1, 0, 0);
  return `${String(next.getHours()).padStart(2, '0')}:${String(next.getMinutes()).padStart(2, '0')}`;
}

function addTwoHours(time: string) {
  const [hour, minute] = time.split(':').map(Number);
  const date = new Date();
  date.setHours(hour, minute, 0, 0);
  date.setHours(date.getHours() + 2);
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`;
}

function isPastStart(reservationDate: string, slotStart: string) {
  const start = new Date(`${reservationDate}T${slotStart}:00`);
  return !Number.isNaN(start.getTime()) && start <= new Date();
}

function zoneLabel(zone: string) {
  const labels: Record<string, string> = {
    Indoor: 'Trong nhà',
    Poolside: 'Khu hồ bơi',
    Terrace: 'Sân hiên',
    Private: 'Khu riêng tư',
  };
  return labels[zone] ?? zone;
}

export default function TableReservationPanel() {
  const { user, isAuthenticated } = useAuth();
  const [reservationDate, setReservationDate] = useState(todayIso);
  const [slotStart, setSlotStart] = useState(nextStartTime);
  const [partySize, setPartySize] = useState('2');
  const [preferredZone, setPreferredZone] = useState('');
  const [zones, setZones] = useState<string[]>([]);
  const [zonesLoading, setZonesLoading] = useState(true);
  const [contactName, setContactName] = useState(user?.fullName ?? '');
  const [contactPhone, setContactPhone] = useState(user?.phone ?? '');
  const [note, setNote] = useState('');
  const [checking, setChecking] = useState(false);
  const [available, setAvailable] = useState<boolean | null>(null);
  const [checkedAvailabilityKey, setCheckedAvailabilityKey] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<DatBanResponse | null>(null);
  const requestSequence = useRef(0);
  const parsedPartySize = Number(partySize);
  const availabilityKey = `${reservationDate}|${slotStart}|${partySize}|${preferredZone}`;

  useEffect(() => {
    let mounted = true;
    restaurantService.listTables()
      .then((tables) => {
        if (!mounted) return;
        setZones([...new Set(tables.map((table) => table.zone?.trim()).filter((zone): zone is string => Boolean(zone)))].sort());
      })
      .catch((err) => {
        if (mounted) setError(getErrorMessage(err));
      })
      .finally(() => {
        if (mounted) setZonesLoading(false);
      });
    return () => { mounted = false; };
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

  useEffect(() => {
    const sequence = ++requestSequence.current;
    const party = Number(partySize);
    if (!isAuthenticated || !reservationDate || !slotStart || !preferredZone || !Number.isFinite(party) || party <= 0) {
      return undefined;
    }

    const timer = window.setTimeout(() => {
      setChecking(true);
      restaurantService.listAvailableTables({
        reservationDate,
        slotStart,
        slotEnd: addTwoHours(slotStart),
        partySize: party,
        preferredZone,
      }).then((tables) => {
        if (sequence !== requestSequence.current) return;
        setAvailable(tables.length > 0);
        setCheckedAvailabilityKey(availabilityKey);
        if (tables.length === 0) setError(NO_TABLE_MESSAGE);
        else setError('');
      }).catch((err) => {
        if (sequence !== requestSequence.current) return;
        setAvailable(null);
        setError(getErrorMessage(err));
      }).finally(() => {
        if (sequence === requestSequence.current) setChecking(false);
      });
    }, 350);

    return () => window.clearTimeout(timer);
  }, [availabilityKey, isAuthenticated, partySize, preferredZone, reservationDate, slotStart]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      if (user?.fullName) setContactName(user.fullName);
      if (user?.phone) setContactPhone(user.phone);
    });
    return () => window.clearTimeout(timer);
  }, [user?.fullName, user?.phone]);

  const validateForm = () => {
    if (!isAuthenticated) return 'Vui lòng đăng nhập để đặt bàn.';
    if (!reservationDate) return 'Vui lòng chọn ngày đặt bàn.';
    if (!slotStart || isPastStart(reservationDate, slotStart)) return 'Thời gian bắt đầu phải lớn hơn thời gian hiện tại.';
    if (!Number.isFinite(parsedPartySize) || parsedPartySize <= 0) return 'Số lượng khách phải lớn hơn 0.';
    if (!preferredZone) return 'Vui lòng chọn khu vực.';
    if (!contactName.trim()) return 'Vui lòng nhập họ và tên liên hệ.';
    if (!contactPhone.trim()) return 'Vui lòng nhập số điện thoại.';
    if (available !== true || checkedAvailabilityKey !== availabilityKey) return NO_TABLE_MESSAGE;
    return '';
  };

  const createReservation = async () => {
    setError('');
    const invalid = validateForm();
    if (invalid) {
      setError(invalid);
      return;
    }

    setSubmitting(true);
    try {
      const created = await restaurantService.createReservation({
        preferredZone,
        reservationDate,
        slotStart,
        partySize: parsedPartySize,
        contactName: contactName.trim(),
        contactPhone: contactPhone.trim(),
        note: note.trim() || undefined,
      });
      setResult(created);
      setAvailable(null);
      setCheckedAvailabilityKey('');
    } catch (err) {
      const apiError = toApiError(err);
      setError(apiError.code === 409 ? NO_TABLE_MESSAGE : apiError.message);
      setAvailable(apiError.code === 409 ? false : null);
    } finally {
      setSubmitting(false);
    }
  };

  const cancelReservation = async () => {
    if (!result) return;
    setError('');
    setCancelling(true);
    try {
      setResult(await restaurantService.cancelReservation(result.id));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setCancelling(false);
    }
  };

  return (
    <form>
      <div className="mt-10 rounded-2xl bg-white p-5 text-navy-900 shadow-soft">
        <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Đặt bàn ẩm thực</p>
        <h3 className="text-xl font-black">Đặt bàn trải nghiệm ẩm thực</h3>

        {error && <div className="mt-4"><Alert tone="warning" onClose={() => setError('')}>{error}</Alert></div>}
        {result && (
          <div className="mt-4">
            <Alert tone={result.status === 'CANCELLED' ? 'info' : 'success'}>
              Yêu cầu đặt bàn đã được gửi. Ngày {result.reservationDate}, khung {result.slotStart.slice(0, 5)} - {result.slotEnd.slice(0, 5)}, {result.partySize} khách, {zoneLabel(result.preferredZone ?? preferredZone)}. Trạng thái: {result.status === 'PENDING' ? 'Đang chờ xác nhận' : result.status === 'CANCELLED' ? 'Đã hủy' : 'Đã xác nhận'}.
            </Alert>
          </div>
        )}

        <div className="mt-5 grid gap-4 md:grid-cols-4">
          <Input label="Ngày đặt bàn" type="date" min={todayIso()} required value={reservationDate} onChange={(event) => setReservationDate(event.target.value)} />
          <Input label="Giờ bắt đầu" type="time" required value={slotStart} onChange={(event) => setSlotStart(event.target.value)} />
          <Input label="Số lượng khách" type="number" min={1} required value={partySize} onChange={(event) => setPartySize(event.target.value)} />
          <Select label="Khu vực" required value={preferredZone} disabled={zonesLoading} onChange={(event) => setPreferredZone(event.target.value)}>
            <option value="">Chọn khu vực</option>
            {zones.map((zone) => <option key={zone} value={zone}>{zoneLabel(zone)}</option>)}
          </Select>
        </div>

        <p className="mt-3 text-xs font-semibold text-ink-500">Thời lượng dự kiến: 2 giờ kể từ thời gian bắt đầu. Nhà hàng sẽ xác nhận bàn phù hợp sau khi nhận yêu cầu.</p>

        <div className="mt-4 grid gap-4 md:grid-cols-2">
          <Input label="Họ tên người liên hệ" required value={contactName} onChange={(event) => setContactName(event.target.value)} />
          <Input label="Số điện thoại" required value={contactPhone} onChange={(event) => setContactPhone(event.target.value)} />
        </div>
        <div className="mt-4">
          <Textarea label="Ghi chú thêm" value={note} onChange={(event) => setNote(event.target.value)} placeholder="Ghế trẻ em, dị ứng món..." />
        </div>

        <div className="mt-5 flex flex-col gap-3 sm:flex-row">
          <Button type="button" loading={submitting} disabled={checking || available !== true || checkedAvailabilityKey !== availabilityKey} onClick={createReservation}>
            Gửi yêu cầu đặt bàn
          </Button>
          {result && result.status === 'CONFIRMED' && (
            <Button type="button" variant="danger" loading={cancelling} onClick={cancelReservation}>Hủy đặt bàn</Button>
          )}
        </div>
        {checking && <p className="mt-3 text-xs font-semibold text-ink-500">Đang kiểm tra bàn phù hợp...</p>}
        {!checking && available === false && checkedAvailabilityKey === availabilityKey && <p className="mt-3 text-xs font-semibold text-red-600">{NO_TABLE_MESSAGE}</p>}
      </div>
    </form>
  );
}
