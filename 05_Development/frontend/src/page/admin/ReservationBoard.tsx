import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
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
import { formatDate, formatDateTime } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { BanAnResponse, DatBanResponse, PageResponse, TableReservationStatus } from '../../types';
import { toast } from 'sonner';

const PAGE_SIZE = 9;
const SERVER_FETCH_SIZE = 50;
const STAFF_PHONE_PATTERN = /^[0-9+()\s.-]{8,20}$/;
type ReservationView = 'manage' | 'pending';
type CancellationReasonOption = '' | 'Hết bàn' | 'OTHER';

const STATUS_OPTIONS: Array<{ value: '' | TableReservationStatus; label: string }> = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Đang chờ xác nhận' },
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
  PENDING: { text: 'Đang chờ xác nhận', tone: 'gold' },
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
  start.setSeconds(59, 999);
  return !Number.isNaN(start.getTime()) && start <= new Date();
}

function reservationTime(reservationDate: string, time: string) {
  return new Date(`${reservationDate}T${normalizeTime(time)}:00`);
}

function reservationStartTimestamp(reservation: DatBanResponse) {
  const value = reservationTime(reservation.reservationDate, reservation.slotStart).getTime();
  return Number.isNaN(value) ? Number.MAX_SAFE_INTEGER : value;
}

function createdTimestamp(reservation: DatBanResponse) {
  if (!reservation.createdAt) return Number.MAX_SAFE_INTEGER;
  const value = new Date(reservation.createdAt).getTime();
  return Number.isNaN(value) ? Number.MAX_SAFE_INTEGER : value;
}

function reservationPriority(status: TableReservationStatus) {
  if (status === 'PENDING') return 1;
  if (status === 'CONFIRMED' || status === 'SEATED') return 2;
  return 3;
}

function sortReservationsByPriority(reservations: DatBanResponse[], now: number) {
  return [...reservations].sort((left, right) => {
    const priorityDifference = reservationPriority(left.status) - reservationPriority(right.status);
    if (priorityDifference !== 0) return priorityDifference;

    if (left.status === 'PENDING' && right.status === 'PENDING') {
      const createdDifference = createdTimestamp(left) - createdTimestamp(right);
      return createdDifference || left.id.localeCompare(right.id);
    }

    const leftStart = reservationStartTimestamp(left);
    const rightStart = reservationStartTimestamp(right);
    if (reservationPriority(left.status) === 2) {
      const distanceDifference = Math.abs(leftStart - now) - Math.abs(rightStart - now);
      return distanceDifference || leftStart - rightStart || left.id.localeCompare(right.id);
    }

    const leftTerminalStart = leftStart === Number.MAX_SAFE_INTEGER ? Number.MIN_SAFE_INTEGER : leftStart;
    const rightTerminalStart = rightStart === Number.MAX_SAFE_INTEGER ? Number.MIN_SAFE_INTEGER : rightStart;
    return rightTerminalStart - leftTerminalStart || left.id.localeCompare(right.id);
  });
}

function isNoShowWindowReached(reservation: DatBanResponse, now: number) {
  const start = reservationTime(reservation.reservationDate, reservation.slotStart);
  return !Number.isNaN(start.getTime()) && now >= start.getTime() + 30 * 60 * 1000;
}

function getTimeWarning(reservation: DatBanResponse, now: number) {
  const start = reservationTime(reservation.reservationDate, reservation.slotStart).getTime();
  const end = reservationTime(reservation.reservationDate, reservation.slotEnd).getTime();
  if (Number.isNaN(start) || Number.isNaN(end)) return null;
  if (reservation.status === 'CONFIRMED' && now >= start + 30 * 60 * 1000) {
    return { text: 'Khách chưa đến sau 30 phút.', tone: 'red' as const, action: 'NO_SHOW' as const };
  }
  if (reservation.status === 'SEATED' && now >= end) {
    return { text: 'Bàn đã quá thời gian phục vụ.', tone: 'red' as const, action: 'COMPLETED' as const };
  }
  if (reservation.status === 'SEATED' && now >= end - 15 * 60 * 1000) {
    return { text: 'Bàn sắp hết thời gian phục vụ.', tone: 'amber' as const, action: 'COMPLETED' as const };
  }
  return null;
}

export default function ReservationBoard() {
  const [reservationDate, setReservationDate] = useState(todayString);
  const [status, setStatus] = useState<'' | TableReservationStatus>('');
  const [search, setSearch] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [page, setPage] = useState(0);
  const [allReservations, setAllReservations] = useState<DatBanResponse[]>([]);
  const [activeView, setActiveView] = useState<ReservationView>('manage');
  const [pendingPage, setPendingPage] = useState<PageResponse<DatBanResponse>>(emptyPage);
  const pendingReservations = pendingPage.content;
  const [pendingLoading, setPendingLoading] = useState(false);
  const [pendingRefreshing, setPendingRefreshing] = useState(false);
  const [currentTime, setCurrentTime] = useState(() => Date.now());
  const [renderedAt] = useState(() => Date.now());
  const pendingRequestInFlight = useRef(false);
  const pendingPageNumberRef = useRef(0);
  const pendingCountRef = useRef<number | null>(null);
  const reservationRequestIdRef = useRef(0);

  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [updatingId, setUpdatingId] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [tableModalReservation, setTableModalReservation] = useState<DatBanResponse | null>(null);
  const [availableTables, setAvailableTables] = useState<BanAnResponse[]>([]);
  const [selectedTableId, setSelectedTableId] = useState('');
  const [tableLoading, setTableLoading] = useState(false);
  const [tableModalError, setTableModalError] = useState('');
  const [tableAction, setTableAction] = useState<'change' | 'confirm'>('change');
  const [tableZone, setTableZone] = useState('');
  const [reservationZones, setReservationZones] = useState<string[]>([]);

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
  const [createError, setCreateError] = useState('');
  const [createFieldErrors, setCreateFieldErrors] = useState<Record<string, string>>({});
  const [createSuccess, setCreateSuccess] = useState('');

  const [orderReservation, setOrderReservation] = useState<DatBanResponse | null>(null);
  const [seatingReservation, setSeatingReservation] = useState<DatBanResponse | null>(null);
  const [seatingError, setSeatingError] = useState('');
  const [seatingLoading, setSeatingLoading] = useState(false);
  const [cancellationReservation, setCancellationReservation] = useState<DatBanResponse | null>(null);
  const [cancellationReasonOption, setCancellationReasonOption] = useState<CancellationReasonOption>('');
  const [customCancellationReason, setCustomCancellationReason] = useState('');
  const [cancellationError, setCancellationError] = useState('');
  const [cancellationLoading, setCancellationLoading] = useState(false);
  const [noShowReservation, setNoShowReservation] = useState<DatBanResponse | null>(null);
  const [noShowError, setNoShowError] = useState('');
  const [noShowLoading, setNoShowLoading] = useState(false);

  const sortedReservations = useMemo(
    () => sortReservationsByPriority(allReservations, currentTime),
    [allReservations, currentTime],
  );
  const reservations = useMemo(
    () => sortedReservations.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE),
    [page, sortedReservations],
  );

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedSearch(search.trim());
      setPage(0);
    }, 350);
    return () => window.clearTimeout(timer);
  }, [search]);

  const loadReservations = useCallback(async (silent = false) => {
    const requestId = ++reservationRequestIdRef.current;
    if (silent) setRefreshing(true);
    setError('');
    try {
      const firstPage = await restaurantService.getStaffReservations({
        reservationDate,
        status: status || undefined,
        keyword: debouncedSearch || undefined,
        page: 0,
        size: SERVER_FETCH_SIZE,
      });
      const remainingPages = await Promise.all(
        Array.from({ length: Math.max(firstPage.totalPages - 1, 0) }, (_, index) => (
          restaurantService.getStaffReservations({
            reservationDate,
            status: status || undefined,
            keyword: debouncedSearch || undefined,
            page: index + 1,
            size: SERVER_FETCH_SIZE,
          })
        )),
      );
      if (requestId === reservationRequestIdRef.current) {
        const uniqueReservations = new Map<string, DatBanResponse>();
        [firstPage, ...remainingPages].forEach((response) => {
          response.content.forEach((reservation) => uniqueReservations.set(reservation.id, reservation));
        });
        const nextReservations = [...uniqueReservations.values()];
        const lastPage = Math.max(Math.ceil(nextReservations.length / PAGE_SIZE) - 1, 0);
        setAllReservations(nextReservations);
        setPage((currentPage) => Math.min(currentPage, lastPage));
      }
    } catch (err) {
      if (requestId === reservationRequestIdRef.current) {
        setError(getErrorMessage(err));
      }
    } finally {
      if (requestId === reservationRequestIdRef.current) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, [debouncedSearch, reservationDate, status]);

  const loadPendingReservations = useCallback(async (silent = false, notify = true) => {
    if (pendingRequestInFlight.current) return;
    pendingRequestInFlight.current = true;
    if (silent) setPendingRefreshing(true);
    else setPendingLoading(true);
    try {
      let response = await restaurantService.getPendingReservationsPage(pendingPageNumberRef.current, PAGE_SIZE);
      if (response.totalPages > 0 && pendingPageNumberRef.current >= response.totalPages) {
        response = await restaurantService.getPendingReservationsPage(response.totalPages - 1, PAGE_SIZE);
      }
      const previousCount = pendingCountRef.current;
      if (notify && previousCount !== null && response.totalElements > previousCount) {
        toast.info('Có yêu cầu đặt bàn mới đang chờ xác nhận.');
      }
      pendingCountRef.current = response.totalElements;
      pendingPageNumberRef.current = response.number;
      setPendingPage(response);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      pendingRequestInFlight.current = false;
      setPendingLoading(false);
      setPendingRefreshing(false);
    }
  }, []);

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
    const initialTimer = window.setTimeout(() => {
      void loadPendingReservations(false, false);
    }, 0);
    const timer = window.setInterval(() => {
      void loadPendingReservations(true, true);
    }, 20_000);
    return () => {
      window.clearTimeout(initialTimer);
      window.clearInterval(timer);
    };
  }, [loadPendingReservations]);

  useEffect(() => {
    const timer = window.setInterval(() => setCurrentTime(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);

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
      await loadPendingReservations(true, false);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setUpdatingId('');
    }
  };

  const loadReservationTables = async (reservation: DatBanResponse, zone: string) => {
    setTableLoading(true);
    setTableModalError('');
    try {
      const tables = await restaurantService.listAvailableTables({
        reservationDate: reservation.reservationDate,
        slotStart: normalizeTime(reservation.slotStart),
        slotEnd: normalizeTime(reservation.slotEnd),
        partySize: reservation.partySize,
        ...(zone ? { preferredZone: zone } : {}),
      });
      setAvailableTables(tables);
      setSelectedTableId(tables[0]?.id ?? '');
    } catch (err) {
      setTableModalError(getErrorMessage(err));
      setAvailableTables([]);
      setSelectedTableId('');
    } finally {
      setTableLoading(false);
    }
  };

  const openTableSelection = async (reservation: DatBanResponse, action: 'change' | 'confirm') => {
    setTableModalReservation(reservation);
    setTableAction(action);
    setTableZone(action === 'confirm' ? reservation.preferredZone ?? '' : '');
    setSelectedTableId('');
    setAvailableTables([]);
    setTableLoading(true);
    setTableModalError('');
    try {
      if (action === 'confirm') {
        const tables = await restaurantService.listTables();
        setReservationZones([...new Set(tables.map((table) => table.zone?.trim()).filter((zone): zone is string => Boolean(zone)))].sort());
      } else {
        setReservationZones([]);
      }
    } catch (err) {
      setTableModalError(getErrorMessage(err));
    } finally {
      setTableLoading(false);
    }
    await loadReservationTables(reservation, action === 'confirm' ? reservation.preferredZone ?? '' : '');
  };

  const submitChangeTable = async () => {
    if (!tableModalReservation || !selectedTableId) return;
    setTableLoading(true);
    setTableModalError('');
    setSuccess('');
    try {
      if (tableAction === 'confirm') {
        await restaurantService.confirmReservation(tableModalReservation.id, selectedTableId);
      } else {
        await restaurantService.changeReservationTable(tableModalReservation.id, selectedTableId);
      }
      setTableModalReservation(null);
      await loadReservations();
      await loadPendingReservations(true, false);
    } catch (err) {
      setTableModalError(getErrorMessage(err));
    } finally {
      setTableLoading(false);
    }
  };

  const openSeatingConfirmation = (reservation: DatBanResponse) => {
    setSeatingReservation(reservation);
    setSeatingError('');
  };

  const submitSeating = async () => {
    if (!seatingReservation) return;
    setSeatingLoading(true);
    setSeatingError('');
    try {
      await restaurantService.updateReservationStatus(seatingReservation.id, 'SEATED');
      setSeatingReservation(null);
      await loadReservations();
      await loadPendingReservations(true, false);
    } catch (err) {
      setSeatingError(getErrorMessage(err));
    } finally {
      setSeatingLoading(false);
    }
  };

  const openCancellation = (reservation: DatBanResponse) => {
    setCancellationReservation(reservation);
    setCancellationReasonOption('');
    setCustomCancellationReason('');
    setCancellationError('');
  };

  const submitCancellation = async () => {
    if (!cancellationReservation) return;
    const cancellationReason = cancellationReasonOption === 'OTHER'
      ? customCancellationReason.trim()
      : cancellationReasonOption;
    if (!cancellationReason) {
      setCancellationError('Vui lòng chọn hoặc nhập lý do hủy đặt bàn.');
      return;
    }
    setCancellationLoading(true);
    setCancellationError('');
    setError('');
    try {
      await restaurantService.updateReservationStatus(
        cancellationReservation.id,
        'CANCELLED',
        cancellationReason,
      );
      setCancellationReservation(null);
      setSuccess('Đã hủy yêu cầu đặt bàn và lưu lý do hủy.');
      await loadReservations();
      await loadPendingReservations(true, false);
    } catch (err) {
      setCancellationError(getErrorMessage(err));
    } finally {
      setCancellationLoading(false);
    }
  };

  const openNoShowConfirmation = (reservation: DatBanResponse) => {
    if (!isNoShowWindowReached(reservation, Date.now())) {
      toast.error('Chỉ được đánh dấu khách không đến sau 30 phút kể từ giờ bắt đầu đặt bàn.');
      return;
    }
    setNoShowReservation(reservation);
    setNoShowError('');
  };

  const submitNoShow = async () => {
    if (!noShowReservation) return;
    setNoShowLoading(true);
    setNoShowError('');
    setError('');
    try {
      await restaurantService.updateReservationStatus(noShowReservation.id, 'NO_SHOW');
      setNoShowReservation(null);
      setSuccess('Đã đánh dấu khách không đến. Bàn đã được giải phóng.');
      await loadReservations();
      await loadPendingReservations(true, false);
    } catch (err) {
      setNoShowError(getErrorMessage(err));
    } finally {
      setNoShowLoading(false);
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
    setCreateError('');
    setCreateFieldErrors({});
    setCreateSuccess('');
    setError('');
  };

  const createReservationFromTable = async () => {
    if (!createTable) return;
    const partySize = Number(createForm.partySize);
    const fieldErrors: Record<string, string> = {};
    if (!createForm.contactName.trim()) {
      fieldErrors.contactName = 'Vui lòng nhập tên khách hàng.';
    }
    const phone = createForm.contactPhone.trim();
    if (phone && !STAFF_PHONE_PATTERN.test(phone)) {
      fieldErrors.contactPhone = 'Số điện thoại không hợp lệ. Vui lòng kiểm tra lại.';
    }
    if (!Number.isFinite(partySize) || partySize <= 0) {
      fieldErrors.partySize = 'Số khách phải lớn hơn 0.';
    }
    if (partySize > createTable.capacity) {
      fieldErrors.partySize = 'Số khách vượt quá sức chứa của bàn đã chọn.';
    }
    if (isPastStart(createForm.reservationDate, createForm.slotStart)) {
      fieldErrors.slotStart = 'Thời gian bắt đầu phải lớn hơn thời gian hiện tại.';
    }
    setCreateFieldErrors(fieldErrors);
    setCreateError('');
    setCreateSuccess('');
    if (Object.keys(fieldErrors).length > 0) {
      return;
    }

    setCreating(true);
    try {
      await restaurantService.createReservation({
        banAnId: createTable.id,
        reservationDate: createForm.reservationDate,
        slotStart: createForm.slotStart,
        partySize,
        contactName: createForm.contactName.trim(),
        contactPhone: phone || undefined,
        note: createForm.note.trim() || undefined,
      });
      setCreateSuccess('Tạo đặt bàn thành công.');
      await loadManagerTables(true);
      await loadReservations(true);
    } catch (err) {
      const message = getErrorMessage(err);
      if (message.toLowerCase().includes('số điện thoại')) {
        setCreateFieldErrors({ contactPhone: 'Số điện thoại không hợp lệ. Vui lòng kiểm tra lại.' });
        setCreateError('');
      } else {
        setCreateError(message);
      }
    } finally {
      setCreating(false);
    }
  };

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

      <div className="flex flex-wrap items-center gap-2 border-b border-cream-200">
        <button
          type="button"
          onClick={() => setActiveView('manage')}
          className={`border-b-2 px-3 py-2 text-sm font-bold ${activeView === 'manage' ? 'border-gold-500 text-navy-900' : 'border-transparent text-ink-400'}`}
        >
          Quản lý đặt bàn
        </button>
        <button
          type="button"
          onClick={() => setActiveView('pending')}
          className={`inline-flex items-center gap-2 border-b-2 px-3 py-2 text-sm font-bold ${activeView === 'pending' ? 'border-gold-500 text-navy-900' : 'border-transparent text-ink-400'}`}
        >
          Chờ xác nhận
          <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-black text-amber-800">{pendingPage.totalElements}</span>
        </button>
        {pendingRefreshing && <span className="text-xs font-semibold text-ink-400">Đang cập nhật...</span>}
      </div>

      {error && <Alert onClose={() => setError('')}>{error}</Alert>}
      {success && (
        <Alert tone="success" onClose={() => setSuccess('')}>
          {success}
        </Alert>
      )}

      {activeView === 'manage' && (
        loading ? (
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
                reservations.map((reservation) => {
                  const timeWarning = getTimeWarning(reservation, currentTime);
                  return (
                  <TableRow key={reservation.id} className={timeWarning?.tone === 'red' ? 'bg-red-50/50' : timeWarning ? 'bg-amber-50/70' : undefined}>
                    <TableCell>
                      <div className="font-bold text-navy-900">{reservation.contactName}</div>
                      <div className="text-xs font-semibold text-ink-400">{reservation.contactPhone || '-'}</div>
                    </TableCell>
                    <TableCell>
                      <div className="text-sm font-semibold text-navy-900">{formatDate(reservation.reservationDate)}</div>
                      <div className="text-xs font-semibold text-ink-500">
                        {normalizeTime(reservation.slotStart)} - {normalizeTime(reservation.slotEnd)}
                      </div>
                      {timeWarning && <Badge tone={timeWarning.tone}>{timeWarning.text}</Badge>}
                    </TableCell>
                    <TableCell className="font-semibold text-ink-700">{reservation.partySize} khách</TableCell>
                    <TableCell>
                      <div className="font-bold text-navy-900">
                        {reservation.tableNumber ? `Bàn ${reservation.tableNumber}` : 'Chưa gán bàn'}
                      </div>
                      <div className="text-xs font-semibold text-ink-400">{reservation.zone || reservation.preferredZone || 'Chưa có khu vực'}</div>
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
                        {reservation.status === 'PENDING' && (
                          <>
                            <Button
                              type="button"
                              size="sm"
                              title="Xác nhận đặt bàn"
                              aria-label="Xác nhận đặt bàn"
                              loading={tableLoading && tableModalReservation?.id === reservation.id}
                              onClick={() => openTableSelection(reservation, 'confirm')}
                            >
                              <CheckCircle2 className="h-4 w-4" />
                              Xác nhận
                            </Button>
                            <Button type="button" size="sm" variant="danger" onClick={() => openCancellation(reservation)}>
                              <XCircle className="h-4 w-4" />
                              Hủy
                            </Button>
                          </>
                        )}
                        {reservation.status === 'CONFIRMED' && (
                          <>
                            <Button
                              type="button"
                              size="sm"
                              title="Xếp vào bàn"
                              aria-label="Xếp vào bàn"
                              loading={updatingId === reservation.id}
                              onClick={() => openSeatingConfirmation(reservation)}
                            >
                              <CheckCircle2 className="h-4 w-4" />
                              Ngồi bàn
                            </Button>
                            <Button type="button" size="sm" variant="outline" title="Đổi bàn" aria-label="Đổi bàn" onClick={() => openTableSelection(reservation, 'change')}>
                              <ArrowLeftRight className="h-4 w-4" />
                              Đổi bàn
                            </Button>
                            <Button
                              type="button"
                              size="sm"
                              variant="outline"
                              title="Đánh dấu khách không đến"
                              aria-label="Đánh dấu khách không đến"
                              onClick={() => openNoShowConfirmation(reservation)}
                            >
                              <UserX className="h-4 w-4" />
                              Không đến
                            </Button>
                          </>
                        )}
                        {reservation.status === 'SEATED' && (
                          <>
                            <Button type="button" size="sm" title="Gọi món tại bàn" aria-label="Gọi món tại bàn" onClick={() => setOrderReservation(reservation)}>
                              <UtensilsCrossed className="h-4 w-4" />
                              Gọi món
                            </Button>
                            <Button type="button" size="sm" variant="outline" title="Đổi bàn" aria-label="Đổi bàn" onClick={() => openTableSelection(reservation, 'change')}>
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
                  );
                })
              )}
            </TableBody>
          </Table>
          <div className="px-4 pb-4">
            <Pagination page={page} size={PAGE_SIZE} total={sortedReservations.length} onChange={setPage} />
          </div>
        </section>
        )
      )}

      {activeView === 'pending' && (
        pendingLoading ? (
          <Loading label="Đang tải yêu cầu chờ xác nhận..." />
        ) : (
          <section className="overflow-hidden rounded-xl bg-white shadow-soft">
            <Table>
              <TableHeader className="bg-cream-50">
                <TableRow>
                  <TableHead>Khách hàng</TableHead>
                  <TableHead>Ngày/giờ đặt</TableHead>
                  <TableHead>Số khách</TableHead>
                  <TableHead>Khu vực mong muốn</TableHead>
                  <TableHead>Ghi chú của khách</TableHead>
                  <TableHead>Gửi lúc</TableHead>
                  <TableHead className="text-right">Thao tác</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {pendingReservations.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={7} className="py-10 text-center text-sm font-semibold text-ink-400">
                      Không có yêu cầu chờ xác nhận.
                    </TableCell>
                  </TableRow>
                ) : (
                  pendingReservations.map((reservation) => {
                    const reservationStart = new Date(`${reservation.reservationDate}T${normalizeTime(reservation.slotStart)}:00`);
                    const isOverdue = !Number.isNaN(reservationStart.getTime()) && reservationStart.getTime() < renderedAt;
                    const nearArrival = !isOverdue
                      && !Number.isNaN(reservationStart.getTime())
                      && reservationStart.getTime() - renderedAt <= 30 * 60 * 1000;
                    return (
                      <TableRow key={reservation.id} className={isOverdue ? 'bg-red-50/70' : nearArrival ? 'bg-amber-50/70' : undefined}>
                        <TableCell>
                          <div className="font-bold text-navy-900">{reservation.contactName}</div>
                          <div className="text-xs font-semibold text-ink-400">{reservation.contactPhone || '-'}</div>
                        </TableCell>
                        <TableCell>
                          <div className="font-semibold text-navy-900">{formatDate(reservation.reservationDate)}</div>
                          <div className="text-xs font-semibold text-ink-500">{normalizeTime(reservation.slotStart)} - {normalizeTime(reservation.slotEnd)}</div>
                          {isOverdue && <Badge tone="red">Đã quá giờ</Badge>}
                          {nearArrival && <Badge tone="amber">Sắp đến giờ</Badge>}
                        </TableCell>
                        <TableCell className="font-semibold text-ink-700">{reservation.partySize} khách</TableCell>
                        <TableCell className="font-semibold text-ink-700">{reservation.preferredZone || 'Không yêu cầu'}</TableCell>
                        <TableCell className="max-w-64">
                          <p className="line-clamp-2 whitespace-normal text-sm text-ink-600" title={reservation.note ?? undefined}>
                            {reservation.note || 'Không có'}
                          </p>
                        </TableCell>
                        <TableCell className="text-sm font-semibold text-ink-500">{formatDateTime(reservation.createdAt)}</TableCell>
                        <TableCell>
                          <div className="flex flex-wrap justify-end gap-2">
                            <Button type="button" size="sm" loading={tableLoading && tableModalReservation?.id === reservation.id} onClick={() => openTableSelection(reservation, 'confirm')}>
                              <CheckCircle2 className="h-4 w-4" />
                              Xác nhận
                            </Button>
                            <Button type="button" size="sm" variant="danger" onClick={() => openCancellation(reservation)}>
                              <XCircle className="h-4 w-4" />
                              Hủy
                            </Button>
                          </div>
                        </TableCell>
                      </TableRow>
                    );
                  })
                )}
              </TableBody>
            </Table>
            <div className="px-4 pb-4">
              <Pagination
                page={pendingPage.number}
                size={pendingPage.size}
                total={pendingPage.totalElements}
                onChange={(nextPage) => {
                  pendingPageNumberRef.current = nextPage;
                  setPendingPage((current) => ({ ...current, number: nextPage }));
                  void loadPendingReservations(true, false);
                }}
              />
            </div>
          </section>
        )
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
            <Button disabled={Boolean(createSuccess)} loading={creating} onClick={createReservationFromTable}>
              {createSuccess ? 'Đã tạo đặt bàn' : 'Tạo đặt bàn'}
            </Button>
          </>
        }
      >
        {createError && <Alert onClose={() => setCreateError('')}>{createError}</Alert>}
        {createSuccess && <div className="mb-4"><Alert tone="success">{createSuccess}</Alert></div>}
        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Tên khách hàng"
            value={createForm.contactName}
            error={createFieldErrors.contactName}
            onChange={(event) => {
              setCreateForm((value) => ({ ...value, contactName: event.target.value }));
              setCreateFieldErrors((value) => ({ ...value, contactName: '' }));
            }}
          />
          <Input
            label="Số điện thoại"
            type="tel"
            inputMode="tel"
            value={createForm.contactPhone}
            error={createFieldErrors.contactPhone}
            onChange={(event) => {
              setCreateForm((value) => ({ ...value, contactPhone: event.target.value }));
              setCreateFieldErrors((value) => ({ ...value, contactPhone: '' }));
            }}
          />
          <Input
            label="Số khách"
            type="number"
            min={1}
            max={createTable?.capacity}
            value={createForm.partySize}
            error={createFieldErrors.partySize}
            onChange={(event) => {
              setCreateForm((value) => ({ ...value, partySize: event.target.value }));
              setCreateFieldErrors((value) => ({ ...value, partySize: '' }));
            }}
          />
          <Input
            label="Thời gian bắt đầu"
            type="time"
            value={createForm.slotStart}
            error={createFieldErrors.slotStart}
            onChange={(event) => {
              setCreateForm((value) => ({ ...value, slotStart: event.target.value }));
              setCreateFieldErrors((value) => ({ ...value, slotStart: '' }));
            }}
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
        title={tableAction === 'confirm' ? 'Xác nhận đặt bàn' : 'Đổi bàn phục vụ'}
        subtitle={tableModalReservation ? `${tableModalReservation.contactName} - ${formatReservationTime(tableModalReservation)}` : undefined}
        onClose={() => setTableModalReservation(null)}
        footer={
          <>
            <Button variant="outline" onClick={() => setTableModalReservation(null)}>
              Hủy
            </Button>
            <Button loading={tableLoading} disabled={!selectedTableId} onClick={submitChangeTable}>
              {tableAction === 'confirm' ? 'Xác nhận và gán bàn' : 'Lưu bàn mới'}
            </Button>
          </>
        }
      >
        {tableModalError && <Alert onClose={() => setTableModalError('')}>{tableModalError}</Alert>}
        {tableModalReservation && tableAction === 'confirm' && (
          <div className="mb-4 grid gap-3 rounded-xl bg-cream-50 p-4 text-sm sm:grid-cols-2">
            <div><p className="text-xs font-bold uppercase tracking-wider text-ink-400">Khách hàng</p><p className="mt-1 font-semibold text-navy-900">{tableModalReservation.contactName} · {tableModalReservation.contactPhone || 'Không có số điện thoại'}</p></div>
            <div><p className="text-xs font-bold uppercase tracking-wider text-ink-400">Số khách</p><p className="mt-1 font-semibold text-navy-900">{tableModalReservation.partySize} khách</p></div>
            <div><p className="text-xs font-bold uppercase tracking-wider text-ink-400">Dự kiến đến</p><p className="mt-1 font-semibold text-navy-900">{formatDate(tableModalReservation.reservationDate)} · {normalizeTime(tableModalReservation.slotStart)} - {normalizeTime(tableModalReservation.slotEnd)}</p></div>
            <div><p className="text-xs font-bold uppercase tracking-wider text-ink-400">Ghi chú của khách</p><p className="mt-1 whitespace-pre-wrap font-semibold text-navy-900">{tableModalReservation.note || 'Không có'}</p></div>
          </div>
        )}
        {tableAction === 'confirm' && reservationZones.length > 0 && (
          <Select
            label="Khu vực mong muốn"
            value={tableZone}
            onChange={(event) => {
              const zone = event.target.value;
              setTableZone(zone);
              if (tableModalReservation) void loadReservationTables(tableModalReservation, zone);
            }}
          >
            {reservationZones.map((zone) => <option key={zone} value={zone}>{zone}</option>)}
          </Select>
        )}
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
        open={Boolean(cancellationReservation)}
        title="Hủy yêu cầu đặt bàn"
        subtitle={cancellationReservation ? `${cancellationReservation.contactName} - ${formatReservationTime(cancellationReservation)}` : undefined}
        onClose={() => setCancellationReservation(null)}
        footer={
          <>
            <Button variant="outline" onClick={() => setCancellationReservation(null)}>
              Đóng
            </Button>
            <Button variant="danger" loading={cancellationLoading} onClick={submitCancellation}>
              <XCircle className="h-4 w-4" />
              Xác nhận hủy
            </Button>
          </>
        }
      >
        {cancellationError && <Alert onClose={() => setCancellationError('')}>{cancellationError}</Alert>}
        <div className="space-y-4">
          <Select
            label="Lý do hủy"
            value={cancellationReasonOption}
            onChange={(event) => {
              setCancellationReasonOption(event.target.value as CancellationReasonOption);
              setCancellationError('');
            }}
          >
            <option value="">Chọn lý do hủy</option>
            <option value="Hết bàn">Hết bàn</option>
            <option value="OTHER">Lý do khác</option>
          </Select>
          {cancellationReasonOption === 'OTHER' && (
            <Textarea
              label="Lý do khác"
              value={customCancellationReason}
              maxLength={200}
              onChange={(event) => {
                setCustomCancellationReason(event.target.value);
                setCancellationError('');
              }}
            />
          )}
          <p className="text-sm text-ink-500">Lý do hủy sẽ được lưu trong ghi chú của đặt bàn.</p>
        </div>
      </Modal>

      <Modal
        open={Boolean(noShowReservation)}
        title="Xác nhận khách không đến"
        subtitle={noShowReservation ? `${noShowReservation.contactName} - ${formatReservationTime(noShowReservation)}` : undefined}
        onClose={() => setNoShowReservation(null)}
        footer={
          <>
            <Button variant="outline" onClick={() => setNoShowReservation(null)}>
              Quay lại
            </Button>
            <Button loading={noShowLoading} onClick={submitNoShow}>
              <UserX className="h-4 w-4" />
              Xác nhận không đến
            </Button>
          </>
        }
      >
        {noShowError && <Alert onClose={() => setNoShowError('')}>{noShowError}</Alert>}
        <p className="text-sm text-ink-600">
          Chỉ xác nhận khi khách chưa đến sau 30 phút kể từ giờ bắt đầu. Sau thao tác này, bàn sẽ được giải phóng.
        </p>
      </Modal>

      <Modal
        open={Boolean(seatingReservation)}
        title="Nhận khách vào bàn"
        subtitle={seatingReservation ? `${seatingReservation.contactName} - ${formatReservationTime(seatingReservation)}` : undefined}
        onClose={() => setSeatingReservation(null)}
        footer={
          <>
            <Button variant="outline" onClick={() => setSeatingReservation(null)}>
              Hủy
            </Button>
            <Button loading={seatingLoading} onClick={submitSeating}>
              <CheckCircle2 className="h-4 w-4" />
              Xác nhận nhận khách
            </Button>
          </>
        }
      >
        {seatingError && <Alert onClose={() => setSeatingError('')}>{seatingError}</Alert>}
        <div className="space-y-3 text-sm text-ink-600">
          <p>Kiểm tra bàn và xác nhận khách đã đến trước khi nhận khách.</p>
          <p className="font-semibold text-navy-900">
            {seatingReservation?.tableNumber ? `Bàn ${seatingReservation.tableNumber}` : 'Chưa có bàn'}
            {seatingReservation?.zone ? ` · ${seatingReservation.zone}` : ''}
          </p>
        </div>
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
            banAnId={orderReservation.banAnId ?? undefined}
            datBanId={orderReservation.id}
            tableLabel={`Bàn ${orderReservation.tableNumber}`}
          />
        )}
      </Modal>
    </div>
  );
}
