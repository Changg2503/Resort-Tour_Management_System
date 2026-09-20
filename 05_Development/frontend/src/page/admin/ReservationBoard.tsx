import { useCallback, useEffect, useMemo, useState } from 'react';
import MenuOrderPanel from '../../components/restaurant/MenuOrderPanel';
import Badge from '../../components/ui/Badge';
import Button from '../../components/ui/Button';
import { Alert, Loading } from '../../components/ui/Feedback';
import { Input, Textarea } from '../../components/ui/Field';
import Modal from '../../components/ui/Modal';
import { formatDateTime } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { BanAnResponse, DatBanResponse, TableReservationStatus } from '../../types';

const STATUS_OPTIONS: Array<{ value: '' | TableReservationStatus; label: string }> = [
  { value: '', label: 'Tat ca' },
  { value: 'CONFIRMED', label: 'Da xac nhan' },
  { value: 'SEATED', label: 'Da vao ban' },
  { value: 'COMPLETED', label: 'Hoan tat' },
  { value: 'CANCELLED', label: 'Da huy' },
  { value: 'NO_SHOW', label: 'Khong den' },
];

const STATUS_LABEL: Record<
  TableReservationStatus,
  { text: string; tone: 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue' }
> = {
  CONFIRMED: { text: 'Da xac nhan', tone: 'amber' },
  SEATED: { text: 'Da vao ban', tone: 'blue' },
  COMPLETED: { text: 'Hoan tat', tone: 'green' },
  CANCELLED: { text: 'Da huy', tone: 'red' },
  NO_SHOW: { text: 'Khong den', tone: 'slate' },
};

function todayString() {
  return new Date().toISOString().slice(0, 10);
}

function timePlusHours(hours: number) {
  const date = new Date();
  date.setHours(date.getHours() + hours, 0, 0, 0);
  return date.toTimeString().slice(0, 5);
}

export default function ReservationBoard() {
  const [reservationDate, setReservationDate] = useState(todayString);
  const [status, setStatus] = useState<'' | TableReservationStatus>('');
  const [search, setSearch] = useState('');
  const [reservations, setReservations] = useState<DatBanResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [updatingId, setUpdatingId] = useState('');
  const [error, setError] = useState('');

  const [tableModalReservation, setTableModalReservation] = useState<DatBanResponse | null>(null);
  const [availableTables, setAvailableTables] = useState<BanAnResponse[]>([]);
  const [selectedTableId, setSelectedTableId] = useState('');
  const [tableLoading, setTableLoading] = useState(false);

  const [orderReservation, setOrderReservation] = useState<DatBanResponse | null>(null);

  const [walkInOpen, setWalkInOpen] = useState(false);
  const [walkIn, setWalkIn] = useState({
    reservationDate: todayString(),
    slotStart: timePlusHours(0),
    slotEnd: timePlusHours(2),
    partySize: '2',
    contactName: 'Walk-in guest',
    contactPhone: '',
    note: '',
  });
  const [walkInTables, setWalkInTables] = useState<BanAnResponse[]>([]);
  const [walkInTableId, setWalkInTableId] = useState('');
  const [walkInLoading, setWalkInLoading] = useState(false);

  const loadReservations = useCallback(async (silent = false) => {
    if (silent) setRefreshing(true);
    setError('');
    try {
      setReservations(await restaurantService.getStaffReservations({ reservationDate, status: status || undefined }));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [reservationDate, status]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadReservations();
    }, 0);
    return () => window.clearTimeout(timer);
  }, [loadReservations]);

  const filteredReservations = useMemo(() => {
    const keyword = search.trim().toLowerCase();
    if (!keyword) return reservations;
    return reservations.filter((reservation) =>
      [
        reservation.id,
        reservation.contactName,
        reservation.contactPhone ?? '',
        reservation.tableNumber,
        reservation.zone ?? '',
      ].some((value) => value.toLowerCase().includes(keyword))
    );
  }, [reservations, search]);

  const grouped = useMemo(() => {
    const result: Record<TableReservationStatus, DatBanResponse[]> = {
      CONFIRMED: [],
      SEATED: [],
      COMPLETED: [],
      CANCELLED: [],
      NO_SHOW: [],
    };
    filteredReservations.forEach((reservation) => result[reservation.status].push(reservation));
    return result;
  }, [filteredReservations]);

  const updateStatus = async (id: string, nextStatus: TableReservationStatus) => {
    setUpdatingId(id);
    setError('');
    try {
      await restaurantService.updateReservationStatus(id, nextStatus);
      await loadReservations();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setUpdatingId('');
    }
  };

  const openChangeTable = async (reservation: DatBanResponse) => {
    setTableModalReservation(reservation);
    setSelectedTableId('');
    setAvailableTables([]);
    setTableLoading(true);
    setError('');
    try {
      const tables = await restaurantService.listAvailableTables({
        reservationDate: reservation.reservationDate,
        slotStart: reservation.slotStart.slice(0, 5),
        slotEnd: reservation.slotEnd.slice(0, 5),
        partySize: reservation.partySize,
      });
      setAvailableTables(tables);
      setSelectedTableId(tables[0]?.id ?? '');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setTableLoading(false);
    }
  };

  const submitChangeTable = async () => {
    if (!tableModalReservation || !selectedTableId) return;
    setTableLoading(true);
    setError('');
    try {
      await restaurantService.changeReservationTable(tableModalReservation.id, selectedTableId);
      setTableModalReservation(null);
      await loadReservations();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setTableLoading(false);
    }
  };

  const loadWalkInTables = async () => {
    const partySize = Number(walkIn.partySize);
    if (!walkIn.reservationDate || !walkIn.slotStart || !walkIn.slotEnd || !Number.isFinite(partySize) || partySize <= 0) {
      setError('Vui long nhap ngay, gio va so khach hop le.');
      return;
    }
    if (walkIn.slotStart >= walkIn.slotEnd) {
      setError('Gio bat dau phai nho hon gio ket thuc.');
      return;
    }

    setWalkInLoading(true);
    setError('');
    try {
      const tables = await restaurantService.listAvailableTables({
        reservationDate: walkIn.reservationDate,
        slotStart: walkIn.slotStart,
        slotEnd: walkIn.slotEnd,
        partySize,
      });
      setWalkInTables(tables);
      setWalkInTableId(tables[0]?.id ?? '');
      if (tables.length === 0) setError('Khong co ban phu hop cho walk-in.');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setWalkInLoading(false);
    }
  };

  const createWalkIn = async () => {
    const partySize = Number(walkIn.partySize);
    if (!walkInTableId) {
      setError('Vui long chon ban walk-in.');
      return;
    }
    if (!walkIn.contactName.trim()) {
      setError('Vui long nhap ten khach.');
      return;
    }

    setWalkInLoading(true);
    setError('');
    try {
      const created = await restaurantService.createWalkInReservation({
        banAnId: walkInTableId,
        reservationDate: walkIn.reservationDate,
        slotStart: walkIn.slotStart,
        slotEnd: walkIn.slotEnd,
        partySize,
        contactName: walkIn.contactName.trim(),
        contactPhone: walkIn.contactPhone.trim() || undefined,
        note: walkIn.note.trim() || undefined,
      });
      setWalkInOpen(false);
      setOrderReservation(created);
      await loadReservations();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setWalkInLoading(false);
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
          <p className="mt-1 text-sm text-ink-500">Quan ly khach den, doi ban, walk-in va order tai ban.</p>
        </div>
        <div className="grid gap-3 sm:grid-cols-[170px_170px_220px_auto_auto]">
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
          <Input label="Search" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Ten, SDT, ban..." />
          <div className="flex items-end">
            <Button variant="dark" loading={refreshing} onClick={() => loadReservations(true)}>
              Refresh
            </Button>
          </div>
          <div className="flex items-end">
            <Button onClick={() => setWalkInOpen(true)}>Walk-in</Button>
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
                    Khong co reservation o trang thai nay.
                  </p>
                ) : (
                  grouped[group].map((reservation) => (
                    <article key={reservation.id} className="rounded-xl border border-cream-300 p-4">
                      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                        <div>
                          <p className="font-mono text-xs font-bold text-gold-700">{reservation.id.slice(0, 8)}</p>
                          <h3 className="mt-1 text-lg font-black text-navy-900">{reservation.contactName}</h3>
                          <p className="mt-1 text-xs font-semibold text-ink-400">
                            {reservation.slotStart.slice(0, 5)} - {reservation.slotEnd.slice(0, 5)} | {reservation.partySize} khach
                          </p>
                        </div>
                        <div className="text-left sm:text-right">
                          <Badge tone={STATUS_LABEL[reservation.status].tone}>
                            {STATUS_LABEL[reservation.status].text}
                          </Badge>
                          <p className="mt-2 text-sm font-black text-gold-700">
                            Ban {reservation.tableNumber}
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
                            <Button size="sm" variant="outline" onClick={() => openChangeTable(reservation)}>
                              Change Table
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
                          <>
                            <Button size="sm" onClick={() => setOrderReservation(reservation)}>
                              Tao DINE_IN order
                            </Button>
                            <Button size="sm" variant="outline" onClick={() => openChangeTable(reservation)}>
                              Change Table
                            </Button>
                            <Button size="sm" loading={updatingId === reservation.id} onClick={() => updateStatus(reservation.id, 'COMPLETED')}>
                              Complete
                            </Button>
                          </>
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

      <Modal
        open={Boolean(tableModalReservation)}
        title="Change Table"
        subtitle={tableModalReservation ? `${tableModalReservation.contactName} - ${tableModalReservation.partySize} khach` : undefined}
        onClose={() => setTableModalReservation(null)}
        footer={
          <>
            <Button variant="outline" onClick={() => setTableModalReservation(null)}>
              Huy
            </Button>
            <Button loading={tableLoading} disabled={!selectedTableId} onClick={submitChangeTable}>
              Luu ban moi
            </Button>
          </>
        }
      >
        {tableLoading ? (
          <Loading label="Dang tai ban kha dung..." />
        ) : (
          <div className="grid gap-3 sm:grid-cols-2">
            {availableTables.map((table) => (
              <button
                key={table.id}
                type="button"
                onClick={() => setSelectedTableId(table.id)}
                className={`rounded-xl border p-4 text-left transition ${
                  selectedTableId === table.id ? 'border-gold-500 bg-gold-500/10' : 'border-cream-300 bg-cream-50 hover:border-gold-400'
                }`}
              >
                <p className="font-black text-navy-900">Ban {table.tableNumber}</p>
                <p className="mt-1 text-xs font-semibold text-ink-500">
                  {table.capacity} khach{table.zone ? ` - ${table.zone}` : ''}
                </p>
              </button>
            ))}
          </div>
        )}
      </Modal>

      <Modal
        open={walkInOpen}
        title="Tao Walk-in"
        subtitle="Backend se tao reservation status SEATED"
        onClose={() => setWalkInOpen(false)}
        footer={
          <>
            <Button variant="outline" onClick={() => setWalkInOpen(false)}>
              Huy
            </Button>
            <Button variant="dark" loading={walkInLoading} onClick={loadWalkInTables}>
              Check ban
            </Button>
            <Button loading={walkInLoading} disabled={!walkInTableId} onClick={createWalkIn}>
              Tao walk-in
            </Button>
          </>
        }
      >
        <div className="grid gap-4 sm:grid-cols-2">
          <Input label="Ngay" type="date" value={walkIn.reservationDate} onChange={(event) => setWalkIn((v) => ({ ...v, reservationDate: event.target.value }))} />
          <Input label="So khach" type="number" min={1} value={walkIn.partySize} onChange={(event) => setWalkIn((v) => ({ ...v, partySize: event.target.value }))} />
          <Input label="Bat dau" type="time" value={walkIn.slotStart} onChange={(event) => setWalkIn((v) => ({ ...v, slotStart: event.target.value }))} />
          <Input label="Ket thuc" type="time" value={walkIn.slotEnd} onChange={(event) => setWalkIn((v) => ({ ...v, slotEnd: event.target.value }))} />
          <Input label="Ten khach" value={walkIn.contactName} onChange={(event) => setWalkIn((v) => ({ ...v, contactName: event.target.value }))} />
          <Input label="So dien thoai" value={walkIn.contactPhone} onChange={(event) => setWalkIn((v) => ({ ...v, contactPhone: event.target.value }))} />
        </div>
        <Textarea className="mt-4" label="Ghi chu" value={walkIn.note} onChange={(event) => setWalkIn((v) => ({ ...v, note: event.target.value }))} />

        {walkInTables.length > 0 && (
          <div className="mt-5 grid gap-3 sm:grid-cols-2">
            {walkInTables.map((table) => (
              <button
                key={table.id}
                type="button"
                onClick={() => setWalkInTableId(table.id)}
                className={`rounded-xl border p-4 text-left transition ${
                  walkInTableId === table.id ? 'border-gold-500 bg-gold-500/10' : 'border-cream-300 bg-cream-50 hover:border-gold-400'
                }`}
              >
                <p className="font-black text-navy-900">Ban {table.tableNumber}</p>
                <p className="mt-1 text-xs font-semibold text-ink-500">
                  {table.capacity} khach{table.zone ? ` - ${table.zone}` : ''}
                </p>
              </button>
            ))}
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(orderReservation)}
        title="Tao DINE_IN order"
        subtitle={orderReservation ? `Ban ${orderReservation.tableNumber} - ${orderReservation.contactName}` : undefined}
        onClose={() => setOrderReservation(null)}
        size="lg"
      >
        {orderReservation && (
          <MenuOrderPanel
            mode="DINE_IN"
            banAnId={orderReservation.banAnId}
            tableLabel={`Ban ${orderReservation.tableNumber}`}
            onSuccess={() => setOrderReservation(null)}
          />
        )}
      </Modal>
    </div>
  );
}
