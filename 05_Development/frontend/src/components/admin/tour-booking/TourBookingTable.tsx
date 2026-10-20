import type { MouseEvent, ReactNode } from 'react';
import { Phone, UserRound, Users } from 'lucide-react';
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
 * Màn danh sách không hủy booking (booking online quá hạn giữ chỗ tự hủy).
 */
function actionsFor(booking: DatTourResponse, canManage: boolean) {
  if (!canManage || booking.status !== 'PENDING' || !booking.chargeToRoom) return [] as const;
  return [['CONFIRMED', 'Xác nhận']] as const;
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
      <div className="overflow-x-auto">
        <Table className="w-full text-left">
          <TableHeader className="bg-cream-50 text-[11px] uppercase tracking-wider text-ink-400">
            <TableRow>
              <TableHead>Booking</TableHead>
              <TableHead>Khách</TableHead>
              <TableHead>Tour & khởi hành</TableHead>
              <TableHead className="text-center">Số khách</TableHead>
              <TableHead className="text-right">Thanh toán</TableHead>
              <TableHead>Trạng thái</TableHead>
              <TableHead className="text-right">Thao tác</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {rows.map((booking) => {
              const status = TOUR_BOOKING_STATUS[booking.status] ?? { text: booking.status, tone: 'slate' as TourBookingTone };
              const daHuy = booking.status === 'CANCELLED';
              const coTaiKhoan = Boolean(booking.customerEmail);
              const actions = actionsFor(booking, canManage);
              return (
                <TableRow
                  key={booking.id}
                  onClick={() => onView(booking)}
                  className={`cursor-pointer transition hover:bg-cream-50 ${daHuy ? 'text-ink-400 [&_p]:opacity-70' : ''}`}
                >
                  {/* Booking */}
                  <TableCell className="whitespace-nowrap">
                    <p className="font-mono text-xs font-black text-navy-900">{booking.bookingCode}</p>
                    <p className="mt-0.5 text-xs text-ink-400">Đặt {formatDateTime(booking.createdAt)}</p>
                  </TableCell>

                  {/* Khách: người liên hệ + tài khoản đặt (nếu có) */}
                  <TableCell className="min-w-[190px] whitespace-normal">
                    <p className="font-bold text-navy-900">{booking.contactName}</p>
                    <div className="mt-0.5 flex flex-wrap items-center gap-x-3 gap-y-0.5 text-xs text-ink-400">
                      {booking.contactPhone && (
                        <span className="inline-flex items-center gap-1"><Phone size={11} /> {booking.contactPhone}</span>
                      )}
                      {coTaiKhoan ? (
                        <span className="inline-flex min-w-0 items-center gap-1" title={`Tài khoản: ${booking.customerName ?? ''} — ${booking.customerEmail}`}>
                          <UserRound size={11} />
                          <span className="truncate">
                            {booking.customerName && booking.customerName !== booking.contactName ? `${booking.customerName} · ` : ''}
                            {booking.customerEmail}
                          </span>
                        </span>
                      ) : (
                        <span className="rounded bg-cream-100 px-1.5 py-px text-[10px] font-bold uppercase tracking-wide text-ink-600">Khách vãng lai</span>
                      )}
                    </div>
                  </TableCell>

                  {/* Tour & khởi hành */}
                  <TableCell className="min-w-[210px] whitespace-normal">
                    <p className="font-bold leading-snug text-navy-900">{booking.tourName}</p>
                    <p className="mt-0.5 text-xs text-ink-600">
                      {formatDate(booking.departureDate)} · {formatTime(booking.departureTime) || '--:--'}
                    </p>
                    <p className="text-xs text-ink-400">HDV: {booking.guideName ?? <i>chưa phân công</i>}</p>
                  </TableCell>

                  {/* Số khách */}
                  <TableCell className="whitespace-nowrap text-center">
                    <span
                      className="inline-flex items-center gap-1 rounded-full bg-cream-100 px-2.5 py-1 text-xs font-bold text-navy-900"
                      title={booking.participants?.map((k) => k.fullName).join(', ') || undefined}
                    >
                      <Users size={12} /> {booking.numParticipants}
                    </span>
                  </TableCell>

                  {/* Thanh toán */}
                  <TableCell className="whitespace-nowrap text-right">
                    <p className={`font-black ${daHuy ? 'text-ink-400 line-through' : 'text-gold-700'}`}>{formatVnd(booking.totalAmount)}</p>
                    <p className="mt-0.5 text-xs text-ink-400">{booking.chargeToRoom ? `Ghi phòng ${booking.datPhongBookingCode ?? ''}` : 'Chuyển khoản'}</p>
                  </TableCell>

                  {/* Trạng thái */}
                  <TableCell className="whitespace-nowrap">
                    <Badge tone={status.tone}>{status.text}</Badge>
                  </TableCell>

                  {/* Thao tác */}
                  <TableCell className="whitespace-nowrap text-right" onClick={(event: MouseEvent) => event.stopPropagation()}>
                    <div className="ml-auto flex w-28 flex-col items-stretch gap-1.5">
                      {actions.map(([next, label]) => (
                        <ActionButton key={next} disabled={updatingId === booking.id} onClick={() => onStatusChange(booking, next)}>
                          {label}
                        </ActionButton>
                      ))}
                    </div>
                  </TableCell>
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      </div>
      <div className="border-t border-cream-100 px-4 pb-4">
        <Pagination page={page} size={pageSize} total={total} onChange={onPageChange} />
      </div>
    </div>
  );
}

function ActionButton({ children, onClick, disabled, title }: { children: ReactNode; onClick: () => void; disabled: boolean; title?: string }) {
  const colors = 'border-cream-300 text-ink-600 hover:border-gold-400 hover:text-navy-900';
  return (
    <button type="button" title={title} onClick={onClick} disabled={disabled}
      className={`inline-flex items-center justify-center gap-1 rounded-lg border bg-white px-2.5 py-1.5 text-xs font-bold transition disabled:opacity-50 ${colors}`}>
      {children}
    </button>
  );
}
