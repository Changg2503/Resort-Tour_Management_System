import { useMemo, useState } from 'react';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { Input, Textarea } from '@/components/common/Field';
import { getErrorMessage, toApiError } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import { useAuth } from '../../context/useAuth';
import type { BanAnResponse, DatBanResponse } from '../../types';

const DEFAULT_START = '18:00';

function todayIso() {
  const today = new Date();
  const year = today.getFullYear();
  const month = String(today.getMonth() + 1).padStart(2, '0');
  const day = String(today.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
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

export default function TableReservationPanel() {
  const { user, isAuthenticated } = useAuth();
  const [reservationDate, setReservationDate] = useState(todayIso);
  const [slotStart, setSlotStart] = useState(DEFAULT_START);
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
    if (!isAuthenticated) return 'Vui lòng đăng nhập để đặt bàn.';
    if (!reservationDate) return 'Vui lòng chọn ngày đặt bàn.';
    if (!slotStart) return 'Vui lòng chọn thời gian bắt đầu.';
    if (isPastStart(reservationDate, slotStart)) return 'Thời gian bắt đầu phải lớn hơn thời gian hiện tại.';
    if (!Number.isFinite(parsedPartySize) || parsedPartySize <= 0) return 'Số khách phải lớn hơn 0.';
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
        slotEnd: addTwoHours(slotStart),
        partySize: parsedPartySize,
      });
      setTables(data);
      setSelectedTableId(data[0]?.id ?? '');
      if (data.length === 0) {
        setError('Không có bàn phù hợp cho khung giờ này.');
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
      setError('Vui lòng chọn bàn khả dụng.');
      return;
    }
    if (!contactName.trim()) {
      setError('Vui lòng nhập họ và tên liên hệ.');
      return;
    }

    setSubmitting(true);
    try {
      const created = await restaurantService.createReservation({
        banAnId: selectedTableId,
        reservationDate,
        slotStart,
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
            slotEnd: addTwoHours(slotStart),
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
    <form>
      <div className="mt-10 rounded-2xl bg-white p-5 text-navy-900 shadow-soft">
        <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Đặt bàn ẩm thực</p>
            <h3 className="text-xl font-black">Đặt bàn trải nghiệm ẩm thực</h3>
          </div>
        </div>

        {error && (
          <div className="mt-4">
            <Alert tone="warning" onClose={() => setError('')}>{error}</Alert>
          </div>
        )}

        {result && (
          <div className="mt-4">
            <Alert tone={result.status === 'CANCELLED' ? 'info' : 'success'}>
              Đơn đặt bàn #{result.id.slice(0, 8)} - Bàn {result.tableNumber}, ngày {result.reservationDate}{' '}
              khung {result.slotStart.slice(0, 5)} - {result.slotEnd.slice(0, 5)}, {result.partySize} khách. Trạng thái:{' '}
              {result.status === 'CONFIRMED' ? 'Đã xác nhận' : result.status === 'CANCELLED' ? 'Đã hủy' : result.status}.
            </Alert>
          </div>
        )}

        <div className="mt-5 grid gap-4 md:grid-cols-3">
          <Input label="Ngày đặt bàn" type="date" value={reservationDate} onChange={(event) => setReservationDate(event.target.value)} />
          <Input label="Giờ bắt đầu" type="time" value={slotStart} onChange={(event) => setSlotStart(event.target.value)} />
          <Input label="Số lượng khách" type="number" min={1} value={partySize} onChange={(event) => setPartySize(event.target.value)} />
        </div>

        <p className="mt-3 text-xs font-semibold text-ink-500">
          Bàn được giữ trong 2 giờ kể từ thời gian bắt đầu, dự kiến đến {addTwoHours(slotStart)}.
        </p>

        <div className="mt-4 grid gap-4 md:grid-cols-2">
          <Input label="Họ tên người liên hệ" value={contactName} onChange={(event) => setContactName(event.target.value)} />
          <Input label="Số điện thoại" value={contactPhone} onChange={(event) => setContactPhone(event.target.value)} />
        </div>

        <div className="mt-4">
          <Textarea
            label="Ghi chú thêm"
            value={note}
            onChange={(event) => setNote(event.target.value)}
            placeholder="Khu vực mong muốn, ghế trẻ em, dị ứng món..."
          />
        </div>

        <div className="mt-5 flex flex-col gap-3 sm:flex-row">
          <Button type="button" variant="dark" loading={checking} onClick={checkAvailability}>
            Kiểm tra bàn trống
          </Button>
          <Button type="button" loading={submitting} disabled={!selectedTableId} onClick={createReservation}>
            Xác nhận đặt bàn
          </Button>
          {result && result.status === 'CONFIRMED' && (
            <Button type="button" variant="danger" loading={cancelling} onClick={cancelReservation}>
              Hủy đặt bàn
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
                className={`rounded-xl border p-4 text-left transition ${selectedTableId === table.id
                  ? 'border-gold-500 bg-gold-500/10'
                  : 'border-cream-300 bg-cream-50 hover:border-gold-400'
                  }`}
              >
                <p className="text-sm font-black">Bàn {table.tableNumber}</p>
                <p className="mt-1 text-xs font-semibold text-ink-500">
                  {table.capacity} khách{table.zone ? ` - ${table.zone}` : ''}
                </p>
              </button>
            ))}
          </div>
        )}

        {selectedTable && (
          <p className="mt-3 text-xs font-semibold text-ink-500">
            Đã chọn bàn {selectedTable.tableNumber}. Hệ thống sẽ xác nhận lại tính khả dụng khi gửi yêu cầu.
          </p>
        )}
      </div>
    </form>
  );
}
