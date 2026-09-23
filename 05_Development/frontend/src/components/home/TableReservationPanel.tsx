import { useMemo, useState } from 'react';
import Button from '../ui/Button';
import { Alert } from '../ui/Feedback';
import { Input, Textarea } from '../ui/Field';
import { getErrorMessage, toApiError } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import { useAuth } from '../../context/useAuth';
import type { BanAnResponse, DatBanResponse } from '../../types';

const DEFAULT_START = '18:00';
const DEFAULT_END = '20:00';

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

export default function TableReservationPanel() {
  const { user, isAuthenticated } = useAuth();
  const [reservationDate, setReservationDate] = useState(todayIso);
  const [slotStart, setSlotStart] = useState(DEFAULT_START);
  const [slotEnd, setSlotEnd] = useState(DEFAULT_END);
  const [partySize, setPartySize] = useState('2');
  const [contactName, setContactName] = useState(user?.fullName ?? '');
  const [contactPhone, setContactPhone] = useState(user?.phone ?? '');
  const [note, setNote] = useState('');
  const [tables, setTables] = useState<BanAnResponse[]>([]);
  const [selectedTableId, setSelectedTableId] = useState('');
  const [checking, setChecking] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<DatBanResponse | null>(null);
  const parsedPartySize = Number(partySize);

  const selectedTable = useMemo(
    () => tables.find((table) => table.id === selectedTableId),
    [tables, selectedTableId]
  );

  const validateSearch = () => {
    if (!isAuthenticated) return 'Vui long dang nhap de dat ban.';
    if (!reservationDate) return 'Vui long chon ngay dat ban.';
    if (!slotStart || !slotEnd) return 'Vui long chon thoi gian bat dau va ket thuc.';
    if (slotStart >= slotEnd) return 'Thoi gian bat dau phai nho hon thoi gian ket thuc.';
    if (!Number.isFinite(parsedPartySize) || parsedPartySize <= 0) return 'So khach phai lon hon 0.';
    return '';
  };

  const checkAvailability = async () => {
    setError('');
    setResult(null);
    const invalid = validateSearch();
    if (invalid) {
      setError(invalid);
      return;
    }

    setChecking(true);
    try {
      const data = await restaurantService.listAvailableTables({
        reservationDate,
        slotStart,
        slotEnd,
        partySize: parsedPartySize,
      });
      setTables(data);
      setSelectedTableId(data[0]?.id ?? '');
      if (data.length === 0) {
        setError('Khong co ban phu hop cho khung gio nay.');
      }
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setChecking(false);
    }
  };

  const createReservation = async () => {
    setError('');
    const invalid = validateSearch();
    if (invalid) {
      setError(invalid);
      return;
    }
    if (!selectedTableId) {
      setError('Vui long chon ban kha dung.');
      return;
    }
    if (!contactName.trim()) {
      setError('Vui long nhap ten lien he.');
      return;
    }

    setSubmitting(true);
    try {
      const created = await restaurantService.createReservation({
        banAnId: selectedTableId,
        reservationDate,
        slotStart,
        slotEnd,
        partySize: parsedPartySize,
        contactName: contactName.trim(),
        contactPhone: contactPhone.trim() || undefined,
        note: note.trim() || undefined,
      });
      setResult(created);
      setTables([]);
      setSelectedTableId('');
    } catch (err) {
      const apiError = toApiError(err);
      setError(apiError.message);
      if (apiError.code === 409) {
        setSelectedTableId('');
        try {
          const data = await restaurantService.listAvailableTables({
            reservationDate,
            slotStart,
            slotEnd,
            partySize: parsedPartySize,
          });
          setTables(data);
        } catch {
          setTables([]);
        }
      }
    } finally {
      setSubmitting(false);
    }
  };

  const cancelReservation = async () => {
    if (!result) return;
    setError('');
    setCancelling(true);
    try {
      const cancelled = await restaurantService.cancelReservation(result.id);
      setResult(cancelled);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setCancelling(false);
    }
  };

  return (
    <div className="mt-10 rounded-2xl bg-white p-5 text-navy-900 shadow-soft">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Dat ban nha hang</p>
          <h3 className="text-xl font-black">Reserve Dining Table</h3>
        </div>
        <span className="rounded-full bg-navy-900 px-3 py-1 text-xs font-bold text-gold-400">UC12</span>
      </div>

      {error && (
        <div className="mt-4">
          <Alert tone="warning" onClose={() => setError('')}>{error}</Alert>
        </div>
      )}

      {result && (
        <div className="mt-4">
          <Alert tone={result.status === 'CANCELLED' ? 'info' : 'success'}>
            Reservation #{result.id.slice(0, 8)} - ban {result.tableNumber}, {result.reservationDate}{' '}
            {result.slotStart.slice(0, 5)}-{result.slotEnd.slice(0, 5)}, {result.partySize} khach. Trang thai{' '}
            {result.status}.
          </Alert>
        </div>
      )}

      <div className="mt-5 grid gap-4 md:grid-cols-4">
        <Input label="Ngay" type="date" value={reservationDate} onChange={(event) => setReservationDate(event.target.value)} />
        <Input label="Bat dau" type="time" value={slotStart} onChange={(event) => setSlotStart(event.target.value)} />
        <Input label="Ket thuc" type="time" value={slotEnd} onChange={(event) => setSlotEnd(event.target.value)} />
        <Input label="So khach" type="number" min={1} value={partySize} onChange={(event) => setPartySize(event.target.value)} />
      </div>

      <div className="mt-4 grid gap-4 md:grid-cols-2">
        <Input label="Ten lien he" value={contactName} onChange={(event) => setContactName(event.target.value)} />
        <Input label="So dien thoai" value={contactPhone} onChange={(event) => setContactPhone(event.target.value)} />
      </div>

      <Textarea
        className="mt-4"
        label="Ghi chu"
        value={note}
        onChange={(event) => setNote(event.target.value)}
        placeholder="Khu vuc mong muon, ghe tre em..."
      />

      <div className="mt-5 flex flex-col gap-3 sm:flex-row">
        <Button type="button" variant="dark" loading={checking} onClick={checkAvailability}>
          Check Availability
        </Button>
        <Button type="button" loading={submitting} disabled={!selectedTableId} onClick={createReservation}>
          Confirm Reservation
        </Button>
        {result && result.status === 'CONFIRMED' && (
          <Button type="button" variant="danger" loading={cancelling} onClick={cancelReservation}>
            Cancel
          </Button>
        )}
      </div>

      {tables.length > 0 && (
        <div className="mt-5 grid gap-3 md:grid-cols-3">
          {tables.map((table) => (
            <button
              key={table.id}
              type="button"
              onClick={() => setSelectedTableId(table.id)}
              className={`rounded-xl border p-4 text-left transition ${
                selectedTableId === table.id
                  ? 'border-gold-500 bg-gold-500/10'
                  : 'border-cream-300 bg-cream-50 hover:border-gold-400'
              }`}
            >
              <p className="text-sm font-black">Ban {table.tableNumber}</p>
              <p className="mt-1 text-xs font-semibold text-ink-500">
                {table.capacity} khach{table.zone ? ` - ${table.zone}` : ''}
              </p>
            </button>
          ))}
        </div>
      )}

      {selectedTable && (
        <p className="mt-3 text-xs font-semibold text-ink-500">
          Da chon ban {selectedTable.tableNumber}. Backend se kiem tra availability lai khi xac nhan.
        </p>
      )}
    </div>
  );
}
