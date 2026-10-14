import Badge from '@/components/common/Badge';
import Pagination from '@/components/common/Pagination';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '../../../components/ui/table';
import { formatDate, formatDateTime, formatVnd } from '../../../lib/format';
import type { BookingStatus, DatTourResponse } from '../../../types';
import { formatTime } from '@/lib/tourFormat';
import { TOUR_BOOKING_STATUS, type TourBookingTone } from '../../../constants/datTour.constants';

interface TourBookingTableProps {
  rows: DatTourResponse[];
  page: number;
  pageSize: number;
  total: number;
  canManage: boolean;
  updatingId: string | null;
  onPageChange: (page: number) => void;
  onView: (booking: DatTourResponse) => void;
  onStatusChange: (booking: DatTourResponse, status: BookingStatus) => void;
}

/**
 * PAY-02: booking online tự xác nhận khi SePay báo nhận đủ tiền — admin chỉ xác nhận tay booking ghi vào phòng.
 * Chỉ hủy được booking chưa thanh toán (PENDING); booking đã xác nhận không hủy / hoàn tiền.
 */
function actionsFor(booking: DatTourResponse, canManage: boolean) {
  if (!canManage || booking.status !== 'PENDING') return [] as const;
  if (booking.chargeToRoom) return [['CONFIRMED', 'Xác nhận'], ['CANCELLED', 'Hủy']] as const;
  return [['CANCELLED', 'Hủy']] as const;
}

export default function TourBookingTable({
  rows,
  page,
  pageSize,
  total,
  canManage,
  updatingId,
  onPageChange,
  onView,
  onStatusChange,
}: TourBookingTableProps) {
  return (
    <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
      <Table className="text-left w-full">
        <TableHeader className="text-[11px] uppercase tracking-wider text-ink-400">
          <TableRow>
            <TableHead>Booking</TableHead>
            <TableHead>Khách hàng (tài khoản)</TableHead>
            <TableHead>Người liên hệ</TableHead>
            <TableHead>Tour & lịch khởi hành</TableHead>
            <TableHead>Số khách</TableHead>
            <TableHead>Thanh toán</TableHead>
            <TableHead>Trạng thái</TableHead>
            <TableHead className="text-right">Thao tác</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {rows.map((booking) => {
            const status = TOUR_BOOKING_STATUS[booking.status] ?? { text: booking.status, tone: 'slate' as TourBookingTone };
            return (
              <TableRow key={booking.id} className="align-top">
                <TableCell className="whitespace-normal min-w-[120px] text-ink-600">
                  <button type="button" onClick={() => onView(booking)} className="font-mono text-xs font-black text-navy-900 underline-offset-2 hover:text-gold-700 hover:underline" title="Bấm để xem booking">
                    {booking.bookingCode}
                  </button>
                  <p className="mt-0.5 text-xs text-ink-400">{formatDateTime(booking.createdAt)}</p>
                </TableCell>
                <TableCell className="whitespace-normal min-w-[150px] text-ink-600">
                  <p className="font-bold text-navy-900" title={booking.customerName ?? undefined}>{booking.customerName ?? '—'}</p>
                  <p className="text-xs text-ink-400 break-all" title={booking.customerEmail ?? undefined}>{booking.customerEmail ?? '—'}</p>
                </TableCell>
                <TableCell className="whitespace-normal min-w-[140px] text-ink-600">
                  <p className="font-semibold text-navy-900" title={booking.contactName}>{booking.contactName}</p>
                  <p className="text-xs text-ink-400">{booking.contactPhone ?? '—'}</p>
                </TableCell>
                <TableCell className="whitespace-normal min-w-[200px] text-ink-600">
                  <p className="font-bold text-navy-900" title={booking.tourName}>{booking.tourName}</p>
                  <p className="text-xs text-ink-400 mt-1">
                    {formatDate(booking.departureDate)} {formatTime(booking.departureTime)}
                    {booking.guideName ? <span className="block text-indigo-600 font-medium mt-0.5">HDV: {booking.guideName}</span> : ''}
                  </p>
                </TableCell>
                <TableCell className="whitespace-normal min-w-[100px] text-ink-600"><span className="font-bold text-navy-900">{booking.numParticipants}</span> người</TableCell>
                <TableCell className="whitespace-normal min-w-[120px] text-ink-600">
                  <p className="font-bold text-gold-700">{formatVnd(booking.totalAmount)}</p>
                  <p className="text-xs text-ink-400 mt-0.5">{booking.chargeToRoom ? `Nợ P.${booking.datPhongBookingCode ?? ''}` : 'Trực tuyến'}</p>
                </TableCell>
                <TableCell className="whitespace-normal min-w-[120px]"><Badge tone={status.tone}>{status.text}</Badge></TableCell>
                <TableCell className="whitespace-normal min-w-[150px] text-right text-ink-600">
                  <div className="flex flex-wrap justify-end gap-1.5">
                    {actionsFor(booking, canManage).map(([next, label]) => (
                      <ActionButton key={next} danger={next === 'CANCELLED'} disabled={updatingId === booking.id} onClick={() => onStatusChange(booking, next)}>
                        {label}
                      </ActionButton>
                    ))}
                    {booking.status === 'CONFIRMED' ? <span className="block mt-1 w-full text-right text-[10px] italic text-ink-400">HDV cập nhật sau chuyến đi</span> : null}
                  </div>
                </TableCell>
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
      <div className="px-4 pb-4">
        <Pagination page={page} size={pageSize} total={total} onChange={onPageChange} />
      </div>
    </div>
  );
}

function ActionButton({ children, onClick, disabled, danger = false }: { children: React.ReactNode; onClick: () => void; disabled: boolean; danger?: boolean }) {
  const colors = danger
    ? 'border-red-200 text-red-600 hover:bg-red-50'
    : 'border-cream-300 text-ink-600 hover:border-gold-400 hover:text-navy-900';
  return <button type="button" onClick={onClick} disabled={disabled} className={`rounded-lg border px-2.5 py-1.5 text-xs font-bold transition disabled:opacity-50 ${colors}`}>{children}</button>;
}
