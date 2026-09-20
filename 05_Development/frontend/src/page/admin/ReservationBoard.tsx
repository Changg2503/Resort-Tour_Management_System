import { useEffect, useMemo, useState } from 'react';
import Badge from '../../components/ui/Badge';
import Button from '../../components/ui/Button';
import { Alert, Loading } from '../../components/ui/Feedback';
import { Input } from '../../components/ui/Field';
import { formatDateTime } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { DatBanResponse, TableReservationStatus } from '../../types';

const STATUS_OPTIONS: Array<{ value: '' | TableReservationStatus; label: string }> = [
  { value: '', label: 'All status' },
  { value: 'CONFIRMED', label: 'Confirmed' },
  { value: 'SEATED', label: 'Seated' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'CANCELLED', label: 'Cancelled' },
  { value: 'NO_SHOW', label: 'No-show' },
];

const STATUS_LABEL: Record<
  TableReservationStatus,
  { text: string; tone: 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue' }
> = {
  CONFIRMED: { text: 'Confirmed', tone: 'amber' },
  SEATED: { text: 'Seated', tone: 'blue' },
  COMPLETED: { text: 'Completed', tone: 'green' },
  CANCELLED: { text: 'Cancelled', tone: 'red' },
  NO_SHOW: { text: 'No-show', tone: 'slate' },
};

function todayString() {
  return new Date().toISOString().slice(0, 10);
}

export default function ReservationBoard() {
  const [reservationDate, setReservationDate] = useState(todayString);
  const [status, setStatus] = useState<'' | TableReservationStatus>('');
  const [reservations, setReservations] = useState<DatBanResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [updatingId, setUpdatingId] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    restaurantService
      .getStaffReservations({ reservationDate, status: status || undefined })
      .then((data) => active && setReservations(data))
      .catch((err) => active && setError(getErrorMessage(err)))
      .finally(() => active && setLoading(false));
    return () => {
      active = false;
    };
  }, [reservationDate, status]);

  const grouped = useMemo(() => {
    const result: Record<TableReservationStatus, DatBanResponse[]> = {
      CONFIRMED: [],
      SEATED: [],
      COMPLETED: [],
      CANCELLED: [],
      NO_SHOW: [],
    };
    reservations.forEach((reservation) => result[reservation.status].push(reservation));
    return result;
  }, [reservations]);

  const refresh = async () => {
    setRefreshing(true);
    setError('');
    try {
      setReservations(await restaurantService.getStaffReservations({ reservationDate, status: status || undefined }));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setRefreshing(false);
    }
  };

  const updateStatus = async (id: string, nextStatus: TableReservationStatus) => {
    setUpdatingId(id);
    setError('');
    try {
      await restaurantService.updateReservationStatus(id, nextStatus);
      setReservations(await restaurantService.getStaffReservations({ reservationDate, status: status || undefined }));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setUpdatingId('');
    }
  };

  const visibleGroups = status
    ? [status]
    : (['CONFIRMED', 'SEATED', 'COMPLETED', 'CANCELLED', 'NO_SHOW'] as TableReservationStatus[]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 xl:flex-row xl:items-end xl:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Restaurant POS</p>
          <h1 className="text-2xl font-black text-navy-900">Table Reservation Board</h1>
          <p className="mt-1 text-sm text-ink-500">Manage arrivals, seating, completion, cancellations, and no-shows.</p>
        </div>
        <div className="grid gap-3 sm:grid-cols-[180px_180px_auto]">
          <Input label="Date" type="date" value={reservationDate} onChange={(event) => setReservationDate(event.target.value)} />
          <label className="block">
            <span className="mb-1.5 block text-xs font-bold uppercase tracking-wide text-ink-500">Status</span>
            <select
              value={status}
              onChange={(event) => setStatus(event.target.value as '' | TableReservationStatus)}
              className="w-full rounded-xl border border-cream-300 bg-white px-4 py-2.5 text-sm font-semibold text-navy-900 focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15"
            >
              {STATUS_OPTIONS.map((option) => (
                <option key={option.value || 'ALL'} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
          <div className="flex items-end">
            <Button variant="dark" loading={refreshing} onClick={refresh}>
              Refresh
            </Button>
          </div>
        </div>
      </div>

      {error && <Alert onClose={() => setError('')}>{error}</Alert>}

      {loading ? (
        <Loading label="Loading reservations..." />
      ) : (
        <div className="grid gap-5 xl:grid-cols-2">
          {visibleGroups.map((group) => (
            <section key={group} className="rounded-xl bg-white p-4 shadow-soft">
              <div className="mb-4 flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Badge tone={STATUS_LABEL[group].tone}>{STATUS_LABEL[group].text}</Badge>
                  <span className="text-xs font-bold text-ink-400">{grouped[group].length} reservations</span>
                </div>
              </div>

              <div className="space-y-4">
                {grouped[group].length === 0 ? (
                  <p className="rounded-xl border border-dashed border-cream-300 bg-cream-50 p-6 text-center text-sm font-semibold text-ink-400">
                    No reservations in this status.
                  </p>
                ) : (
                  grouped[group].map((reservation) => (
                    <article key={reservation.id} className="rounded-xl border border-cream-300 p-4">
                      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                        <div>
                          <p className="font-mono text-xs font-bold text-gold-700">{reservation.id.slice(0, 8)}</p>
                          <h3 className="mt-1 text-lg font-black text-navy-900">{reservation.contactName}</h3>
                          <p className="mt-1 text-xs font-semibold text-ink-400">
                            {reservation.slotStart} - {reservation.slotEnd} | {reservation.partySize} guests
                          </p>
                        </div>
                        <div className="text-left sm:text-right">
                          <Badge tone={STATUS_LABEL[reservation.status].tone}>
                            {STATUS_LABEL[reservation.status].text}
                          </Badge>
                          <p className="mt-2 text-sm font-black text-gold-700">
                            Table {reservation.tableNumber}
                            {reservation.zone ? ` - ${reservation.zone}` : ''}
                          </p>
                        </div>
                      </div>

                      <div className="mt-3 grid gap-2 text-sm text-ink-600 sm:grid-cols-2">
                        <p>Phone: {reservation.contactPhone || '-'}</p>
                        <p>Created: {formatDateTime(reservation.createdAt)}</p>
                      </div>
                      {reservation.note && (
                        <p className="mt-3 rounded-lg bg-cream-100 p-3 text-sm text-ink-600">{reservation.note}</p>
                      )}

                      <div className="mt-4 flex flex-wrap gap-2">
                        {reservation.status === 'CONFIRMED' && (
                          <>
                            <Button size="sm" loading={updatingId === reservation.id} onClick={() => updateStatus(reservation.id, 'SEATED')}>
                              Seat Guest
                            </Button>
                            <Button size="sm" variant="outline" loading={updatingId === reservation.id} onClick={() => updateStatus(reservation.id, 'NO_SHOW')}>
                              No-show
                            </Button>
                            <Button size="sm" variant="danger" loading={updatingId === reservation.id} onClick={() => updateStatus(reservation.id, 'CANCELLED')}>
                              Cancel
                            </Button>
                          </>
                        )}
                        {reservation.status === 'SEATED' && (
                          <Button size="sm" loading={updatingId === reservation.id} onClick={() => updateStatus(reservation.id, 'COMPLETED')}>
                            Complete
                          </Button>
                        )}
                      </div>
                    </article>
                  ))
                )}
              </div>
            </section>
          ))}
        </div>
      )}
    </div>
  );
}
