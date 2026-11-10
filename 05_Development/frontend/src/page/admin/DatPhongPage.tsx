/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { UserCheck, RefreshCw, PlusCircle } from 'lucide-react';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import Pagination from '@/components/common/Pagination';
import { toast } from 'sonner';
import BookingFilterBar from '@/components/admin/accommodation-booking/BookingFilterBar';
import BookingTable from '@/components/admin/accommodation-booking/BookingTable';
import BookingDetailModal from '../../components/booking/accommodation/BookingDetailModal';
import { datPhongService } from '../../services';
import { folioService } from '@/services/folioService';
import { getErrorMessage } from '../../services/http';
import type { DatPhongResponse } from '../../types';
import PATH from '@/configs/path';
import { formatVnd } from '@/lib/format';


/**
 * Màn hình quản lý đặt phòng cho lễ tân.
 *
 * @trace UC08, UC09
 */
const PAGE_SIZE = 10;

export default function DatPhongPage() {
  const navigate = useNavigate();
  const { confirm, confirmModal } = useConfirm();
  const [bookings, setBookings] = useState<DatPhongResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [loaded, setLoaded] = useState(false); // đã tải xong lần đầu -> các lần sau giữ bảng, không nháy spinner
  const latestRequestId = useRef(0);

  // Pagination & Filter
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');

  // Modals state
  const [detailBooking, setDetailBooking] = useState<DatPhongResponse | null>(null);

  // Debounce search input 400ms
  useEffect(() => {
    const timer = setTimeout(() => {
      setSearch(searchInput.trim());
      setPage(0);
    }, 400);
    return () => clearTimeout(timer);
  }, [searchInput]);

  const handleStatusFilterChange = (value: string) => {
    setStatusFilter(value);
    setPage(0);
  };

  const loadData = useCallback(async () => {
    // Chỉ nhận kết quả của request mới nhất (đổi trang/lọc nhanh -> bỏ response cũ về muộn)
    const requestId = ++latestRequestId.current;
    try {
      setLoading(true);
      const response = await datPhongService.layTatCaDatPhongAdmin({
        page,
        size: PAGE_SIZE,
        search: search || undefined,
        status: statusFilter === 'ALL' ? undefined : statusFilter,
      });
      if (requestId !== latestRequestId.current) return;
      // Trang hiện tại rỗng sau thao tác (VD: xác nhận đơn cuối của trang khi đang lọc PENDING) -> lùi về trang cuối còn dữ liệu
      if (response.data.length === 0 && page > 0) {
        setPage(Math.max(0, Math.ceil(response.total / PAGE_SIZE) - 1));
        return;
      }
      setBookings(response.data);
      setTotal(response.total);
      setLoaded(true);
    } catch (error: unknown) {
      if (requestId === latestRequestId.current) toast.error(getErrorMessage(error));
    } finally {
      if (requestId === latestRequestId.current) setLoading(false);
    }
  }, [page, search, statusFilter]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  // PAY-07: lễ tân xác nhận đã thu đủ 100% tại quầy -> hệ thống ghi thanh toán và chuyển CONFIRMED
  const handleConfirmBooking = async (id: string) => {
    const booking = bookings.find((bookingItem) => bookingItem.id === id);
    const ok = await confirm({
      title: 'Xác nhận đã thu tiền tại quầy?',
      description: `Xác nhận đã thu đủ ${booking ? formatVnd(booking.estimatedTotal) : '100% tiền phòng'} (tiền mặt) cho đơn ${booking?.bookingCode ?? ''}. Đơn sẽ chuyển sang Đã xác nhận.`,
      confirmLabel: 'Đã thu tiền',
    });
    if (!ok) return;
    try {
      await datPhongService.xacNhanThanhToanTaiQuay(id, 'CASH');
      toast.success('Đã ghi nhận thanh toán và xác nhận đơn');
      await loadData();
    } catch (error: unknown) {
      toast.error(getErrorMessage(error));
    }
  };

  // [BR-BIZ-19] Folio phải được quyết toán (CLOSED) trước khi check-out — kể cả khi dư nợ = 0.
  // Kiểm tra ở đây chỉ để báo sớm; backend chặn lại cùng điều kiện.
  const handleCheckOutBooking = async (id: string) => {
    try {
      const folio = await folioService.layChiTietFolioTheoBookingId(id);
      if ((folio?.balance ?? 0) > 0) {
        toast.error('Chưa thể Check-out: Khách còn dư nợ Folio');
        return;
      }
      if (folio?.status === 'OPEN') {
        toast.error(`Chưa thể Check-out: Folio chưa được quyết toán. Vui lòng quyết toán Folio trước khi Check-out.`);
        return;
      }
    } catch {
      // Không đọc được folio -> để backend quyết định (backend vẫn chặn nếu folio chưa quyết toán)
    }

    const booking = bookings.find((bookingItem) => bookingItem.id === id);
    const ok = await confirm({
      title: 'Xác nhận Check-out?',
      description: `Hoàn tất trả phòng cho đơn ${booking?.bookingCode ?? ''}. Phòng sẽ chuyển sang trống và chờ dọn dẹp.`,
      confirmLabel: 'Check-out',
    });
    if (!ok) return;
    try {
      await datPhongService.checkOutAdmin(id);
      toast.success('Đã hoàn tất Check-out thành công');
      await loadData();
    } catch (error: unknown) {
      toast.error(getErrorMessage(error));
    }
  };


  const handleNoShowBooking = async (id: string) => {
    const ok = await confirm({
      title: 'Đánh dấu khách không đến (No Show)?',
      description: 'Đơn chuyển sang NO_SHOW và phòng được trả lại để bán. Tiền đã trả không được hoàn.',
      confirmLabel: 'Đánh dấu No Show',
      tone: 'danger',
    });
    if (!ok) return;
    try {
      await datPhongService.danhDauNoShow(id);
      toast.success('Đã đánh dấu No Show');
      await loadData();
    } catch (error: unknown) {
      toast.error(getErrorMessage(error));
    }
  };

  return (
    <div className="space-y-6">
      {confirmModal}
      {/* Header & Title */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2">
            <UserCheck className="text-emerald-600" size={28} /> Quản lý Đặt phòng & Check-in Lễ tân
          </h1>
          <p className="text-sm text-gray-500 mt-1">
            Tiếp nhận đơn từ khách hàng, gán phòng thực tế và lưu khai báo lưu trú theo Luật Cư trú & Nghị định 356/2025.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <Button onClick={loadData} variant="outline" className="flex items-center gap-2">
            <RefreshCw size={14} /> Tải lại
          </Button>
          <Button
            onClick={() => navigate(PATH.ADMIN_WALK_IN_BOOKING)}
            className="bg-gold-600 hover:bg-gold-700 text-navy-950 font-bold flex items-center gap-2 shadow-md"
          >
            <PlusCircle size={18} /> Đặt phòng tại quầy
          </Button>
        </div>
      </div>

      {/* Filter Bar Component */}
      <BookingFilterBar
        search={searchInput}
        onSearchChange={setSearchInput}
        statusFilter={statusFilter}
        onStatusFilterChange={handleStatusFilterChange}
      />

      {/* Table Component */}
      {!loaded ? (
        <Loading label="Đang tải danh sách đặt phòng…" />
      ) : (
        <div aria-busy={loading} className={loading ? 'pointer-events-none opacity-60 transition-opacity' : 'transition-opacity'}>
          <BookingTable
            bookings={bookings}
            onOpenCheckIn={(booking) => navigate(`${PATH.ADMIN_CHECK_IN_ONLINE}?bookingId=${booking.id}`)}
            onConfirmBooking={handleConfirmBooking}
            onEditBooking={(booking) => navigate(`${PATH.ADMIN_WALK_IN_BOOKING}?editBookingId=${booking.id}`)}
            onCheckOutBooking={handleCheckOutBooking}
            onNoShowBooking={handleNoShowBooking}
            onViewDetail={(booking) => setDetailBooking(booking)}
          />

          {/* Phân trang */}
          <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
        </div>
      )}

      {/* Detail Modal */}
      {detailBooking && (
        <BookingDetailModal
          booking={detailBooking}
          onClose={() => setDetailBooking(null)}
        />
      )}
    </div>
  );
}
