import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ArrowLeftRight,
  CheckCircle2,
  RefreshCw,
  Search,
  TableProperties,
  UserX,
  UtensilsCrossed,
  XCircle,
} from 'lucide-react';
import MenuOrderPanel from '../../components/restaurant/MenuOrderPanel';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { Alert, Loading } from '@/components/common/Feedback';
import { Input, Select, Textarea } from '@/components/common/Field';
import Modal from '@/components/common/Modal';
import Pagination from '@/components/common/Pagination';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { formatDate } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { BanAnResponse, DatBanResponse, PageResponse, TableReservationStatus } from '../../types';

const PAGE_SIZE = 9;

const STATUS_OPTIONS: Array<{ value: '' | TableReservationStatus; label: string }> = [
  { value: '', label: 'Tất cả' },
  { value: 'CONFIRMED', label: 'Đã xác nhận' },
  { value: 'SEATED', label: 'Đã vào bàn' },
  { value: 'COMPLETED', label: 'Hoàn tất' },
  { value: 'CANCELLED', label: 'Đã hủy' },
  { value: 'NO_SHOW', label: 'Không đến' },
];

const STATUS_LABEL: Record<
  TableReservationStatus,
  { text: string; tone: 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue' }
> = {
  CONFIRMED: { text: 'Đã xác nhận', tone: 'amber' },
  SEATED: { text: 'Đã vào bàn', tone: 'blue' },
  COMPLETED: { text: 'Hoàn tất', tone: 'green' },
  CANCELLED: { text: 'Đã hủy', tone: 'red' },
  NO_SHOW: { text: 'Không đến', tone: 'slate' },
};

type AvailabilityWindow = {
  reservationDate: string;
  slotStart: string;
  slotEnd: string;
};

function formatLocalDate(value: Date) {
  const year = value.getFullYear();
  const month = String(value.getMonth() + 1).padStart(2, '0');
  const day = String(value.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function todayString() {
  return formatLocalDate(new Date());
}

function formatLocalTime(value: Date) {
  return `${String(value.getHours()).padStart(2, '0')}:${String(value.getMinutes()).padStart(2, '0')}`;
}

function nowToTwoHoursWindow(): AvailabilityWindow {
  const start = new Date();
  start.setSeconds(0, 0);
  const end = new Date(start);
  end.setHours(end.getHours() + 2);
  return {
    reservationDate: formatLocalDate(start),
    slotStart: formatLocalTime(start),
    slotEnd: formatLocalTime(end),
  };
}

function addTwoHours(time: string) {
  const [hour, minute] = time.split(':').map(Number);
  const date = new Date();
  date.setHours(hour, minute, 0, 0);
  date.setHours(date.getHours() + 2);
  return formatLocalTime(date);
}

function normalizeTime(value: string) {
  return value.slice(0, 5);
}

function formatReservationTime(reservation: DatBanResponse) {
  return `${formatDate(reservation.reservationDate)} - ${normalizeTime(reservation.slotStart)} đến ${normalizeTime(reservation.slotEnd)}`;
}

function emptyPage(): PageResponse<DatBanResponse> {
  return {
    content: [],
    number: 0,
    size: PAGE_SIZE,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true,
    empty: true,
  };
}

function isPastStart(reservationDate: string, slotStart: string) {
  const start = new Date(`${reservationDate}T${slotStart}:00`);
  return !Number.isNaN(start.getTime()) && start <= new Date();
}

export default function ReservationBoard() {
  const [reservationDate, setReservationDate] = useState(todayString);
  const [status, setStatus] = useState<'' | TableReservationStatus>('');
  const [search, setSearch] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [page, setPage] = useState(0);
  const [reservationPage, setReservationPage] = useState<PageResponse<DatBanResponse>>(emptyPage);
  const reservations = reservationPage.content;

  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [updatingId, setUpdatingId] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [tableModalReservation, setTableModalReservation] = useState<DatBanResponse | null>(null);
  const [availableTables, setAvailableTables] = useState<BanAnResponse[]>([]);
  const [selectedTableId, setSelectedTableId] = useState('');
  const [tableLoading, setTableLoading] = useState(false);

  const [managerOpen, setManagerOpen] = useState(false);
  const [managerTables, setManagerTables] = useState<BanAnResponse[]>([]);
  const [managerWindow, setManagerWindow] = useState<AvailabilityWindow>(nowToTwoHoursWindow);
  const [managerLoading, setManagerLoading] = useState(false);
  const [createTable, setCreateTable] = useState<BanAnResponse | null>(null);
  const [createForm, setCreateForm] = useState({
    reservationDate: todayString(),
    slotStart: normalizeTime(nowToTwoHoursWindow().slotStart),
    partySize: '2',
    contactName: '',
    contactPhone: '',
    note: '',
  });
  const [creating, setCreating] = useState(false);

  const [orderReservation, setOrderReservation] = useState<DatBanResponse | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedSearch(search.trim());
      setPage(0);
    }, 350);
    return () => window.clearTimeout(timer);
  }, [search]);

  const loadReservations = useCallback(async (silent = false) => {
    if (silent) setRefreshing(true);
    setError('');
    try {
      const response = await restaurantService.getStaffReservations({
        reservationDate,
        status: status || undefined,
        keyword: debouncedSearch || undefined,
        page,
        size: PAGE_SIZE,
      });
      if (response.totalPages > 0 && page >= response.totalPages) {
        setPage(response.totalPages - 1);
        return;
      }
      setReservationPage(response);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [debouncedSearch, page, reservationDate, status]);

  const loadManagerTables = useCallback(async (silent = false) => {
    const windowValue = nowToTwoHoursWindow();
    setManagerWindow(windowValue);
    if (!silent) setManagerLoading(true);
    setError('');
    try {
      const tables = await restaurantService.listAvailableTables({
        ...windowValue,
        partySize: 1,
      });
      setManagerTables(tables);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setManagerLoading(false);
    }
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadReservations();
    }, 0);
    return () => window.clearTimeout(timer);
  }, [loadReservations]);

  useEffect(() => {
    if (!managerOpen) return undefined;
    const timer = window.setInterval(() => {
      void loadManagerTables(true);
    }, 60_000);
    return () => window.clearInterval(timer);
  }, [loadManagerTables, managerOpen]);

  const changeDate = (value: string) => {
    setReservationDate(value);
    setPage(0);
  };

  const changeStatus = (value: '' | TableReservationStatus) => {
    setStatus(value);
    setPage(0);
  };

  const updateStatus = async (id: string, nextStatus: TableReservationStatus) => {
    setUpdatingId(id);
    setError('');
    setSuccess('');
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
        slotStart: normalizeTime(reservation.slotStart),
        slotEnd: normalizeTime(reservation.slotEnd),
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
    setSuccess('');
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

  const openTableManager = () => {
    setManagerOpen(true);
    void loadManagerTables();
  };

  const openCreateReservation = (table: BanAnResponse) => {
    const windowValue = nowToTwoHoursWindow();
    setManagerWindow(windowValue);
    setCreateTable(table);
    setCreateForm({
      reservationDate: windowValue.reservationDate,
      slotStart: normalizeTime(windowValue.slotStart),
      partySize: String(Math.min(2, table.capacity)),
      contactName: '',
      contactPhone: '',
      note: '',
    });
    setError('');
    setSuccess('');
  };

  const createReservationFromTable = async () => {
    if (!createTable) return;
    const partySize = Number(createForm.partySize);
    if (!createForm.contactName.trim()) {
      setError('Vui lòng nhập tên khách hàng.');
      return;
    }
    if (!Number.isFinite(partySize) || partySize <= 0) {
      setError('Số khách phải lớn hơn 0.');
      return;
    }
    if (partySize > createTable.capacity) {
      setError('Số khách vượt quá sức chứa của bàn đã chọn.');
      return;
    }
    if (isPastStart(createForm.reservationDate, createForm.slotStart)) {
      setError('Thời gian bắt đầu phải lớn hơn thời gian hiện tại.');
      return;
    }

    setCreating(true);
    setError('');
    setSuccess('');
    try {
      await restaurantService.createReservation({
        banAnId: createTable.id,
        reservationDate: createForm.reservationDate,
        slotStart: createForm.slotStart,
        partySize,
        contactName: createForm.contactName.trim(),
        contactPhone: createForm.contactPhone.trim() || undefined,
        note: createForm.note.trim() || undefined,
      });
      setCreateTable(null);
      setSuccess('Tạo đặt bàn thành công.');
      await loadManagerTables(true);
      await loadReservations(true);
    } catch (err) {
      setError(getErrorMessage(err));
      await loadManagerTables(true);
    } finally {
      setCreating(false);
    }
  };

  const pageTotal = useMemo(() => reservationPage.totalElements, [reservationPage.totalElements]);

  return (
    <div className="space-y-6">
      <div className="space-y-4">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Dịch vụ Nhà hàng POS</p>
          <h1 className="text-2xl font-black text-navy-900">Quản lý đặt bàn Nhà hàng</h1>
        </div>
        <div className="flex flex-wrap items-end gap-3">
          <Input label="Ngày" type="date" value={reservationDate} onChange={(event) => changeDate(event.target.value)} className="min-w-40" />
          <Input
            label="Tìm kiếm"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Tên khách, SĐT, số bàn..."
            icon={<Search className="h-4 w-4" />}
            className="min-w-64"
          />
          <Select
            label="Trạng thái"
            value={status}
            onChange={(event) => changeStatus(event.target.value as '' | TableReservationStatus)}
            className="min-w-44"
          >
            {STATUS_OPTIONS.map((option) => (
              <option key={option.value || 'ALL'} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
          <div className="ml-auto flex flex-wrap items-center justify-end gap-2">
            <Button type="button" variant="outline" onClick={openTableManager}>
              <TableProperties className="h-4 w-4" />
              Quản lý bàn
            </Button>
            <Button type="button" variant="dark" loading={refreshing} onClick={() => loadReservations(true)}>
              <RefreshCw className="h-4 w-4" />
              Tải lại
            </Button>
          </div>
        </div>
      </div>

      {error && <Alert onClose={() => setError('')}>{error}</Alert>}
      {success && (
        <Alert tone="success" onClose={() => setSuccess('')}>
          {success}
        </Alert>
      )}

      {loading ? (
        <Loading label="Đang tải danh sách đặt bàn..." />
      ) : (
        <section className="overflow-hidden rounded-xl bg-white shadow-soft">
          <Table>
            <TableHeader className="bg-cream-50">
              <TableRow>
                <TableHead>Khách hàng</TableHead>
                <TableHead>Thời gian</TableHead>
                <TableHead>Số khách</TableHead>
                <TableHead>Bàn/Khu vực</TableHead>
                <TableHead>Trạng thái</TableHead>
                <TableHead>Ghi chú</TableHead>
                <TableHead className="text-right">Thao tác</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {reservations.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={7} className="py-10 text-center text-sm font-semibold text-ink-400">
                    Không có lượt đặt bàn phù hợp.
                  </TableCell>
                </TableRow>
              ) : (
                reservations.map((reservation) => (
                  <TableRow key={reservation.id}>
                    <TableCell>
                      <div className="font-bold text-navy-900">{reservation.contactName}</div>
                      <div className="text-xs font-semibold text-ink-400">{reservation.contactPhone || '-'}</div>
                    </TableCell>
                    <TableCell>
                      <div className="text-sm font-semibold text-navy-900">{formatDate(reservation.reservationDate)}</div>
                      <div className="text-xs font-semibold text-ink-500">
                        {normalizeTime(reservation.slotStart)} - {normalizeTime(reservation.slotEnd)}
                      </div>
                    </TableCell>
                    <TableCell className="font-semibold text-ink-700">{reservation.partySize} khách</TableCell>
                    <TableCell>
                      <div className="font-bold text-navy-900">Bàn {reservation.tableNumber}</div>
                      <div className="text-xs font-semibold text-ink-400">{reservation.zone || 'Chưa có khu vực'}</div>
                    </TableCell>
                    <TableCell>
                      <Badge tone={STATUS_LABEL[reservation.status].tone}>{STATUS_LABEL[reservation.status].text}</Badge>
                    </TableCell>
                    <TableCell className="max-w-56">
                      <p className="line-clamp-2 whitespace-normal text-sm text-ink-600" title={reservation.note ?? undefined}>
                        {reservation.note || '-'}
                      </p>
                    </TableCell>
                    <TableCell>
                      <div className="flex flex-wrap justify-end gap-2">
                        {reservation.status === 'CONFIRMED' && (
                          <>
                            <Button
                              type="button"
                              size="sm"
                              title="Xếp vào bàn"
                              aria-label="Xếp vào bàn"
                              loading={updatingId === reservation.id}
                              onClick={() => updateStatus(reservation.id, 'SEATED')}
                            >
                              <CheckCircle2 className="h-4 w-4" />
                              Ngồi bàn
                            </Button>
                            <Button type="button" size="sm" variant="outline" title="Đổi bàn" aria-label="Đổi bàn" onClick={() => openChangeTable(reservation)}>
                              <ArrowLeftRight className="h-4 w-4" />
                              Đổi bàn
                            </Button>
                            <Button
                              type="button"
                              size="sm"
                              variant="outline"
                              title="Đánh dấu không đến"
                              aria-label="Đánh dấu không đến"
                              loading={updatingId === reservation.id}
                              onClick={() => updateStatus(reservation.id, 'NO_SHOW')}
                            >
                              <UserX className="h-4 w-4" />
                              Không đến
                            </Button>
                            <Button
                              type="button"
                              size="sm"
                              variant="danger"
                              title="Hủy đặt bàn"
                              aria-label="Hủy đặt bàn"
                              loading={updatingId === reservation.id}
                              onClick={() => updateStatus(reservation.id, 'CANCELLED')}
                            >
                              <XCircle className="h-4 w-4" />
                              Hủy
                            </Button>
                          </>
                        )}
                        {reservation.status === 'SEATED' && (
                          <>
                            <Button type="button" size="sm" title="Gọi món tại bàn" aria-label="Gọi món tại bàn" onClick={() => setOrderReservation(reservation)}>
                              <UtensilsCrossed className="h-4 w-4" />
                              Gọi món
                            </Button>
                            <Button type="button" size="sm" variant="outline" title="Đổi bàn" aria-label="Đổi bàn" onClick={() => openChangeTable(reservation)}>
                              <ArrowLeftRight className="h-4 w-4" />
                              Đổi bàn
                            </Button>
                            <Button
                              type="button"
                              size="sm"
                              title="Hoàn tất"
                              aria-label="Hoàn tất"
                              loading={updatingId === reservation.id}
                              onClick={() => updateStatus(reservation.id, 'COMPLETED')}
                            >
                              <CheckCircle2 className="h-4 w-4" />
                              Hoàn tất
                            </Button>
                          </>
                        )}
                      </div>
                    </TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
          <div className="px-4 pb-4">
            <Pagination page={reservationPage.number} size={reservationPage.size} total={pageTotal} onChange={setPage} />
          </div>
        </section>
      )}

      <Modal
        open={managerOpen}
        title="Quản lý bàn"
        subtitle={`Bàn khả dụng trong 2 giờ tới: ${managerWindow.slotStart} - ${managerWindow.slotEnd}`}
        onClose={() => setManagerOpen(false)}
        footer={
          <>
            <Button variant="outline" onClick={() => setManagerOpen(false)}>
              Đóng
            </Button>
            <Button variant="dark" loading={managerLoading} onClick={() => loadManagerTables()}>
              <RefreshCw className="h-4 w-4" />
              Làm mới
            </Button>
          </>
        }
      >
        {managerLoading ? (
          <Loading label="Đang kiểm tra bàn khả dụng..." />
        ) : (
          <div className="grid gap-3 sm:grid-cols-2">
            {managerTables.length === 0 ? (
              <p className="rounded-xl border border-dashed border-cream-300 bg-cream-50 p-6 text-center text-sm font-semibold text-ink-400 sm:col-span-2">
                Không có bàn khả dụng trong khung giờ này.
              </p>
            ) : (
              managerTables.map((table) => (
                <button
                  key={table.id}
                  type="button"
                  onClick={() => openCreateReservation(table)}
                  className="rounded-xl border border-cream-300 bg-cream-50 p-4 text-left transition hover:border-gold-400"
                >
                  <p className="font-black text-navy-900">Bàn {table.tableNumber}</p>
                  <p className="mt-1 text-xs font-semibold text-ink-500">
                    {table.zone || 'Chưa có khu vực'} · {table.capacity} khách
                  </p>
                  <div className="mt-3 flex items-center justify-between gap-2">
                    <Badge tone="green">Khả dụng</Badge>
                    <span className="text-xs font-bold text-gold-700">Chọn bàn</span>
                  </div>
                </button>
              ))
            )}
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(createTable)}
        title="Tạo đặt bàn"
        subtitle={
          createTable
            ? `Bàn ${createTable.tableNumber} · ${createTable.zone || 'Chưa có khu vực'} · ${createTable.capacity} khách`
            : undefined
        }
        onClose={() => setCreateTable(null)}
        footer={
          <>
            <Button variant="outline" onClick={() => setCreateTable(null)}>
              Hủy
            </Button>
            <Button loading={creating} onClick={createReservationFromTable}>
              Tạo đặt bàn
            </Button>
          </>
        }
      >
        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Tên khách hàng"
            value={createForm.contactName}
            onChange={(event) => setCreateForm((value) => ({ ...value, contactName: event.target.value }))}
          />
          <Input
            label="Số điện thoại"
            value={createForm.contactPhone}
            onChange={(event) => setCreateForm((value) => ({ ...value, contactPhone: event.target.value }))}
          />
          <Input
            label="Số khách"
            type="number"
            min={1}
            max={createTable?.capacity}
            value={createForm.partySize}
            onChange={(event) => setCreateForm((value) => ({ ...value, partySize: event.target.value }))}
          />
          <Input
            label="Thời gian bắt đầu"
            type="time"
            value={createForm.slotStart}
            onChange={(event) => setCreateForm((value) => ({ ...value, slotStart: event.target.value }))}
          />
        </div>
        <p className="mt-3 text-xs font-semibold text-ink-500">
          Bàn được giữ trong 2 giờ kể từ thời gian bắt đầu, dự kiến đến {addTwoHours(createForm.slotStart)}.
        </p>
        <Textarea
          className="mt-4"
          label="Ghi chú"
          value={createForm.note}
          onChange={(event) => setCreateForm((value) => ({ ...value, note: event.target.value }))}
        />
      </Modal>

      <Modal
        open={Boolean(tableModalReservation)}
        title="Đổi bàn phục vụ"
        subtitle={tableModalReservation ? `${tableModalReservation.contactName} - ${formatReservationTime(tableModalReservation)}` : undefined}
        onClose={() => setTableModalReservation(null)}
        footer={
          <>
            <Button variant="outline" onClick={() => setTableModalReservation(null)}>
              Hủy
            </Button>
            <Button loading={tableLoading} disabled={!selectedTableId} onClick={submitChangeTable}>
              Lưu bàn mới
            </Button>
          </>
        }
      >
        {tableLoading ? (
          <Loading label="Đang tải danh sách bàn trống..." />
        ) : (
          <div className="grid gap-3 sm:grid-cols-2">
            {availableTables.length === 0 ? (
              <p className="rounded-xl border border-dashed border-cream-300 bg-cream-50 p-6 text-center text-sm font-semibold text-ink-400 sm:col-span-2">
                Không có bàn khả dụng cho khung giờ của đặt bàn này.
              </p>
            ) : (
              availableTables.map((table) => (
                <button
                  key={table.id}
                  type="button"
                  onClick={() => setSelectedTableId(table.id)}
                  className={`rounded-xl border p-4 text-left transition ${selectedTableId === table.id ? 'border-gold-500 bg-gold-500/10' : 'border-cream-300 bg-cream-50 hover:border-gold-400'}`}
                >
                  <p className="font-black text-navy-900">Bàn {table.tableNumber}</p>
                  <p className="mt-1 text-xs font-semibold text-ink-500">
                    {table.capacity} khách{table.zone ? ` - ${table.zone}` : ''}
                  </p>
                </button>
              ))
            )}
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(orderReservation)}
        title="Gọi món tại bàn"
        subtitle={orderReservation ? `Bàn ${orderReservation.tableNumber} - ${orderReservation.contactName}` : undefined}
        onClose={() => setOrderReservation(null)}
        size="lg"
      >
        {orderReservation && (
          <MenuOrderPanel
            mode="DINE_IN"
            banAnId={orderReservation.banAnId}
            tableLabel={`Bàn ${orderReservation.tableNumber}`}
            onSuccess={() => setOrderReservation(null)}
          />
        )}
      </Modal>
    </div>
  );
}
