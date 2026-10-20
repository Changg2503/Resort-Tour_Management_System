/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import Badge from '@/components/common/Badge';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { formatTime } from '@/lib/tourFormat';
import { useAuth } from '../../context/useAuth';
import { formatDate, formatNumber } from '../../lib/format';
import { adminTourService } from '../../services/adminTourService';
import { getErrorMessage } from '../../services/http';
import type { BookingStatus, DatTourResponse, TourResponse } from '../../types';
import TourBookingDetailModal from '@/components/admin/tour-booking/TourBookingDetailModal';
import TourBookingFilters from '@/components/admin/tour-booking/TourBookingFilters';
import TourBookingTable from '@/components/admin/tour-booking/TourBookingTable';
import { TOUR_BOOKING_STATUS } from '../../constants/datTour.constants';
import { useConfirm } from '@/components/common/ConfirmModal';

const PAGE_SIZE = 20;
const STATUS_TABS: [BookingStatus | '', string][] = [
  ['', 'Tất cả'],
  ...Object.entries(TOUR_BOOKING_STATUS).map(([key, value]) => [key as BookingStatus, value.text] as [BookingStatus, string]),
];

export default function TourBookingPage() {
  const { hasRole } = useAuth();
  const canManage = hasRole('ADMIN', 'MANAGER');
  const [params, setParams] = useSearchParams();
  const tourId = params.get('tourId') ?? '';
  const lichId = params.get('lichId') ?? '';
  const status = (params.get('status') ?? '') as BookingStatus | '';
  const fromDate = params.get('fromDate') ?? '';
  const toDate = params.get('toDate') ?? '';
  const keyword = params.get('q') ?? '';

  const [keywordInput, setKeywordInput] = useState(keyword);
  const [tours, setTours] = useState<TourResponse[]>([]);
  const [rows, setRows] = useState<DatTourResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [detail, setDetail] = useState<DatTourResponse | null>(null);
  const [updating, setUpdating] = useState<string | null>(null);
  const { confirm, confirmModal } = useConfirm();

  useEffect(() => {
    adminTourService.getDanhSachTour({ page: 0, size: 100 }).then((response) => setTours(response.data ?? [])).catch(() => setTours([]));
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const response = await adminTourService.getKhachDatTour({
        tourId: tourId || undefined,
        lichId: lichId || undefined,
        status: status || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
        keyword: keyword || undefined,
        page,
        size: PAGE_SIZE,
      });
      setRows(response.data ?? []);
      setTotal(response.total ?? 0);
    } catch (error) {
      toast.error(getErrorMessage(error));
      setRows([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [tourId, lichId, status, fromDate, toDate, keyword, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const setFilter = useCallback((key: string, value: string) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key === 'tourId') next.delete('lichId');
    setParams(next);
    setPage(0);
  }, [params, setParams]);

  const selectedTour = tours.find((tour) => tour.id === tourId);
  const selectedDeparture = selectedTour?.departures.find((departure) => departure.id === lichId);
  const pageGuests = useMemo(
    () => rows.filter((row) => row.status !== 'CANCELLED').reduce((sum, row) => sum + row.numParticipants, 0),
    [rows],
  );

  const changeStatus = async (booking: DatTourResponse, next: BookingStatus) => {
    const label = TOUR_BOOKING_STATUS[next]?.text ?? next;
    const accepted = await confirm({
      title: `Chuyển booking ${booking.bookingCode} sang "${label}"?`,
      description: next === 'CANCELLED'
        ? 'Chỉ hủy được booking chưa thanh toán. Số chỗ sẽ được trả lại cho lịch khởi hành.'
        : 'Chỉ áp dụng cho booking ghi vào hóa đơn phòng — booking online được xác nhận tự động khi nhận đủ tiền.',
      confirmLabel: label,
      tone: next === 'CANCELLED' ? 'danger' : 'primary',
    });
    if (!accepted) return;

    setUpdating(booking.id);
    try {
      const updated = await adminTourService.adminCapNhatTrangThai(booking.id, next);
      toast.success('Đã cập nhật trạng thái booking');
      setDetail((current) => current?.id === booking.id ? updated : current);
      void load();
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setUpdating(null);
    }
  };

  return (
    <div className="space-y-6">
      {confirmModal}
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Khách đặt tour</h1>
          <p className="mt-1 text-sm text-ink-400">Theo dõi booking, người tham gia và thanh toán của các chuyến tour.</p>
        </div>
        <div className="flex gap-2 text-sm">
          <SummaryPill label="Booking" value={formatNumber(total)} />
          <SummaryPill label="Khách trên trang" value={formatNumber(pageGuests)} hint="Không tính booking đã hủy" />
        </div>
      </div>

      <TourBookingFilters
        keywordInput={keywordInput}
        tourId={tourId}
        fromDate={fromDate}
        toDate={toDate}
        tours={tours}
        onKeywordChange={setKeywordInput}
        onFilterChange={setFilter}
      />

      {/* Lọc nhanh theo trạng thái */}
      <div className="flex flex-wrap items-center gap-1.5" role="tablist" aria-label="Lọc theo trạng thái">
        {STATUS_TABS.map(([key, label]) => {
          const active = status === key;
          return (
            <button
              key={key || 'ALL'}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setFilter('status', key)}
              className={`rounded-full px-3.5 py-1.5 text-xs font-bold transition ${active ? 'bg-navy-900 text-white' : 'bg-white text-ink-600 ring-1 ring-cream-200 hover:bg-cream-100'}`}
            >
              {label}
            </button>
          );
        })}
      </div>

      {lichId ? (
        <div className="flex items-center gap-2 text-sm">
          <Badge tone="gold">Lịch {selectedDeparture ? `${formatDate(selectedDeparture.departureDate)} ${formatTime(selectedDeparture.departureTime)}` : 'đã chọn'}</Badge>
          <button type="button" className="text-xs font-bold text-ink-400 hover:text-red-600" onClick={() => setFilter('lichId', '')}>Bỏ lọc lịch ×</button>
        </div>
      ) : null}

      {loading ? <Loading /> : rows.length === 0 ? (
        <EmptyState title="Chưa có booking phù hợp" description="Thử đổi bộ lọc hoặc chọn tour khác." />
      ) : (
        <TourBookingTable
          rows={rows}
          page={page}
          pageSize={PAGE_SIZE}
          total={total}
          canManage={canManage}
          updatingId={updating}
          onPageChange={setPage}
          onView={setDetail}
          onStatusChange={changeStatus}
        />
      )}

      <TourBookingDetailModal booking={detail} onClose={() => setDetail(null)} />
    </div>
  );
}

function SummaryPill({ label, value, hint }: { label: string; value: string; hint?: string }) {
  return (
    <div className="rounded-xl bg-white px-4 py-2 shadow-soft ring-1 ring-cream-200" title={hint}>
      <p className="text-[10px] font-bold uppercase tracking-wider text-ink-400">{label}</p>
      <p className="text-lg font-black leading-tight text-navy-900">{value}</p>
    </div>
  );
}
