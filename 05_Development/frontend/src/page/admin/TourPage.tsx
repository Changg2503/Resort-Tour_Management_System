/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import Pagination from '@/components/common/Pagination';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { TOUR_FALLBACK_IMAGE, formatDuration } from '@/lib/tourFormat';
import TourFormModal from '@/components/admin/tour/TourFormModal';
import TourDepartureModal from '@/components/admin/tour/TourDepartureModal';
import TourBookingModal from '@/components/tour/TourBookingModal';
import { tourService } from '../../services/tourService';
import { adminTourService } from '../../services/adminTourService';
import { getErrorMessage } from '../../services/http';
import { formatNumber, formatVnd } from '../../lib/format';
import PATH from '../../configs/path';
import type { TourResponse } from '../../types';
import { Table, TableBody, TableHeader } from '../../components/ui/table';
import { useAuth } from '../../context/useAuth';
import { useConfirm } from '@/components/common/ConfirmModal';

const PAGE_SIZE = 10;

/** UC04 — Tour Catalog Management (Admin / Manager). */
export default function TourPage() {
  const { hasRole } = useAuth();
  const canManage = hasRole('ADMIN', 'MANAGER');
  /** Lễ tân / quản lý đặt tour hộ khách đến quầy (cùng quy trình khách tự đặt). */
  const canBookForGuest = hasRole('RECEPTIONIST', 'MANAGER', 'ADMIN');
  const [rows, setRows] = useState<TourResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [appliedKeyword, setAppliedKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');
  const [loading, setLoading] = useState(true);

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<TourResponse | null>(null);
  const [departureTour, setDepartureTour] = useState<TourResponse | null>(null);
  /** Tour đang đặt hộ — lấy từ API công khai để chỉ có các lịch còn nhận khách như khách tự đặt. */
  const [bookingTour, setBookingTour] = useState<TourResponse | null>(null);
  const [openingBookingId, setOpeningBookingId] = useState<string | null>(null);
  const { confirm, confirmModal } = useConfirm();

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await adminTourService.getDanhSachTour({
        keyword: appliedKeyword || undefined,
        active: statusFilter === 'ALL' ? undefined : statusFilter === 'ACTIVE',
        page,
        size: PAGE_SIZE,
      });
      setRows(res.data ?? []);
      setTotal(res.total ?? 0);
    } catch (err) {
      toast.error(getErrorMessage(err));
      setRows([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [appliedKeyword, statusFilter, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const moDatHo = async (row: TourResponse) => {
    setOpeningBookingId(row.id);
    try {
      const detail = await tourService.getChiTiet(row.id);
      if (detail.departures.length === 0) {
        toast.error('Tour chưa có lịch khởi hành nào còn nhận khách.');
        return;
      }
      setBookingTour(detail);
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setOpeningBookingId(null);
    }
  };

  const onSaved = (msg: string) => {
    toast.success(msg);
    void load();
  };

  const toggleActive = async (row: TourResponse) => {
    try {
      await adminTourService.capNhatTrangThaiBan(row.id, !row.isActive);
      toast.success(row.isActive ? 'Đã ngừng bán tour' : 'Đã mở bán tour');
      void load();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  const remove = async (row: TourResponse) => {
    const ok = await confirm({
      title: `Xóa tour ${row.code}?`,
      description:
        'Tour, ảnh và các lịch khởi hành sẽ bị xóa vĩnh viễn. Tour đã từng có booking không thể xóa — hãy dùng "Ngừng bán".',
      confirmLabel: 'Xóa tour',
      tone: 'danger',
    });
    if (!ok) return;
    try {
      await adminTourService.xoaTour(row.id);
      toast.success('Đã xóa tour');
      void load();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      {confirmModal}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Quản lý tour</h1>
          <p className="mt-1 text-sm text-ink-400">Danh mục tour · {formatNumber(total)} bản ghi</p>
        </div>
        <div className="flex gap-2">
          <Link to={PATH.ADMIN_TOUR_BOOKINGS}>
            <Button variant="outline">Khách đặt tour</Button>
          </Link>
          {canManage && <Button
            onClick={() => {
              setEditing(null);
              setFormOpen(true);
            }}
          >
            + Thêm tour
          </Button>}
        </div>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          setAppliedKeyword(keyword.trim());
          setPage(0);
        }}
        className="flex flex-wrap items-end gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200"
      >
        <div className="min-w-56 flex-1">
          <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
            Mã / tên tour
          </label>
          <input
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="TOUR-BANA, Hội An…"
            className="w-full rounded-xl border border-cream-300 px-4 py-2.5 text-sm focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15"
          />
        </div>
        <div>
          <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
            Trạng thái
          </label>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as typeof statusFilter);
              setPage(0);
            }}
            className="rounded-xl border border-cream-300 px-4 py-2.5 text-sm font-semibold focus:border-gold-500 focus:outline-none"
          >
            <option value="ALL">Tất cả</option>
            <option value="ACTIVE">Đang mở bán</option>
            <option value="INACTIVE">Ngừng bán</option>
          </select>
        </div>
        <Button type="submit" variant="dark">Lọc</Button>
      </form>

      {loading ? (
        <Loading />
      ) : rows.length === 0 ? (
        <EmptyState title="Chưa có tour nào" description="Nhấn “Thêm tour” để tạo mới." />
      ) : (
        <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
          <div>
            <Table className="min-w-5xl text-left">
              <TableHeader className="text-[11px] uppercase tracking-wider text-ink-400">
                <tr>
                  <Th>Tour</Th>
                  <Th>Giá / người</Th>
                  <Th>Thời lượng</Th>
                  <Th>Lịch sắp tới</Th>
                  <Th>Booking hiệu lực</Th>
                  <Th>Trạng thái</Th>
                  <Th className="text-right">Thao tác</Th>
                </tr>
              </TableHeader>
              <TableBody className="divide-y divide-cream-200">
                {rows.map((row) => {
                  const today = new Date().toISOString().slice(0, 10);
                  const upcoming = row.departures.filter(
                    (d) => d.departureDate >= today && (d.status === 'SCHEDULED' || d.status === 'FULL')
                  ).length;
                  return (
                    <tr key={row.id} className="transition hover:bg-cream-50">
                      <Td className='max-w-70'>
                        <div className="flex items-center gap-3">
                          <img
                            src={row.images[0] ?? TOUR_FALLBACK_IMAGE}
                            alt=""
                            className="h-12 w-16 shrink-0 rounded-lg object-cover"
                          />
                          <div className="min-w-0">
                            <button type="button" disabled={!canManage} onClick={() => { setEditing(row); setFormOpen(true); }}
                              className="text-left font-bold text-navy-900 underline-offset-2 enabled:hover:text-gold-700 enabled:hover:underline disabled:cursor-default"
                              title={canManage ? 'Bấm để sửa tour' : undefined}>{row.name}</button>
                            <p className="text-xs font-black text-gold-700">{row.code}</p>
                          </div>
                        </div>
                      </Td>
                      <Td><span className="font-bold text-gold-700">{formatVnd(row.pricePerPerson)}</span></Td>
                      <Td>{formatDuration(row.durationHours)}</Td>
                      <Td>{upcoming} lịch</Td>
                      <Td>
                        <Link
                          to={`${PATH.ADMIN_TOUR_BOOKINGS}?tourId=${row.id}`}
                          className="font-bold text-navy-900 underline-offset-2 hover:text-gold-700 hover:underline"
                        >
                          {row.activeBookings ?? 0} booking
                        </Link>
                      </Td>
                      <Td>
                        {row.isActive ? <Badge tone="green">Đang bán</Badge> : <Badge tone="slate">Ngừng bán</Badge>}
                      </Td>
                      <Td className="text-right">
                        <div className="flex justify-end gap-1.5">
                          {canBookForGuest && row.isActive && (
                            <TableBtn tone="primary" disabled={openingBookingId === row.id} onClick={() => void moDatHo(row)}>
                              {openingBookingId === row.id ? 'Đang mở…' : 'Đặt hộ'}
                            </TableBtn>
                          )}
                          {canManage && <TableBtn onClick={() => setDepartureTour(row)}>Lịch & HDV</TableBtn>}
                          {canManage && <TableBtn tone={row.isActive ? 'danger' : 'success'} onClick={() => toggleActive(row)}>
                            {row.isActive ? 'Ngừng' : 'Mở bán'}
                          </TableBtn>}
                          {canManage && <TableBtn tone="danger" onClick={() => remove(row)}>Xóa</TableBtn>}
                        </div>
                      </Td>
                    </tr>
                  );
                })}
              </TableBody>
            </Table>
          </div>
          <div className="px-4 pb-4">
            <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
          </div>
        </div>
      )}

      <TourFormModal open={formOpen} editing={editing} onClose={() => setFormOpen(false)} onSaved={onSaved} />
      <TourDepartureModal tour={departureTour} onClose={() => setDepartureTour(null)} onChanged={() => void load()} />
      {bookingTour && (
        <TourBookingModal
          open
          counter
          tour={bookingTour}
          onClose={() => setBookingTour(null)}
          onBooked={() => void load()}
        />
      )}
    </div>
  );
}

function Th({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <th className={`whitespace-nowrap px-4 py-3 font-bold ${className}`}>{children}</th>;
}

function Td({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <td className={`px-4 py-3 align-middle text-ink-600 ${className}`}>{children}</td>;
}

function TableBtn({
  children,
  onClick,
  tone = 'default',
  disabled = false,
}: {
  children: ReactNode;
  onClick: () => void;
  tone?: 'default' | 'danger' | 'success' | 'primary';
  disabled?: boolean;
}) {
  const tones = {
    default: 'border-cream-300 text-ink-600 hover:border-gold-400 hover:text-navy-900',
    danger: 'border-red-200 text-red-600 hover:bg-red-50',
    success: 'border-emerald-200 text-emerald-700 hover:bg-emerald-50',
    primary: 'border-gold-500 bg-gold-500 text-white hover:bg-gold-600',
  };
  return (
    <button type="button" onClick={onClick} disabled={disabled}
      className={`whitespace-nowrap rounded-lg border px-2.5 py-1.5 text-xs font-bold transition disabled:opacity-60 ${tones[tone]}`}>
      {children}
    </button>
  );
}
