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
      <div>
        <h1 className="text-2xl font-black text-navy-900">Khách đặt tour</h1>
        <p className="mt-1 text-sm text-ink-400">
          {formatNumber(total)} booking · trang này {formatNumber(pageGuests)} khách (không tính booking đã hủy)
        </p>
      </div>

      <TourBookingFilters
        keywordInput={keywordInput}
        tourId={tourId}
        status={status}
        fromDate={fromDate}
        toDate={toDate}
        tours={tours}
        onKeywordChange={setKeywordInput}
        onFilterChange={setFilter}
      />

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
