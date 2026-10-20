import type { ReactNode } from 'react';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';
import { formatDate, formatDateTime, formatVnd } from '../../../lib/format';
import type { DatTourResponse } from '../../../types';
import { formatTime } from '@/lib/tourFormat';
import { TOUR_BOOKING_STATUS } from '../../../constants/datTour.constants';

export default function TourBookingDetailModal({ booking, onClose }: { booking: DatTourResponse | null; onClose: () => void }) {
  if (!booking) return null;

  return (
    <Modal open size="lg" title={`Booking ${booking.bookingCode}`} subtitle={booking.tourName} onClose={onClose} footer={<Button variant="ghost" onClick={onClose}>Đóng</Button>}>
      <div className="grid min-w-0 gap-5 md:grid-cols-2">
        <DetailGroup title="Khách hàng">
          <DetailRow label="Họ tên">{booking.customerName ?? '—'}</DetailRow>
          <DetailRow label="Email">{booking.customerEmail ?? '—'}</DetailRow>
          <DetailRow label="SĐT tài khoản">{booking.customerPhone ?? '—'}</DetailRow>
          <DetailRow label="Người liên hệ">{booking.contactName}</DetailRow>
          <DetailRow label="SĐT liên hệ">{booking.contactPhone ?? '—'}</DetailRow>
        </DetailGroup>
        <DetailGroup title="Thông tin đặt tour">
          <DetailRow label="Tour">{booking.tourName} ({booking.tourCode})</DetailRow>
          <DetailRow label="Khởi hành">{formatDate(booking.departureDate)} {formatTime(booking.departureTime)}</DetailRow>
          <DetailRow label="Điểm hẹn">{booking.meetingPoint ?? '—'}</DetailRow>
          <DetailRow label="HDV">{booking.guideName ?? 'Chưa phân công'}</DetailRow>
          {booking.guidePhone || booking.guideEmail ? (
            <DetailRow label="Liên hệ HDV">
              <span className="break-all">{[booking.guidePhone, booking.guideEmail].filter(Boolean).join(' · ')}</span>
            </DetailRow>
          ) : null}
          <DetailRow label="Số khách">{booking.numParticipants} × {formatVnd(booking.unitPrice)}</DetailRow>
          <DetailRow label="Tổng tiền"><span className="font-black text-gold-700">{formatVnd(booking.totalAmount)}</span></DetailRow>
          <DetailRow label="Thanh toán">{booking.chargeToRoom ? `Ghi nợ phòng ${booking.datPhongBookingCode ?? ''}` : 'Trực tuyến'}</DetailRow>
          <DetailRow label="Trạng thái"><Badge tone={TOUR_BOOKING_STATUS[booking.status]?.tone ?? 'slate'}>{TOUR_BOOKING_STATUS[booking.status]?.text ?? booking.status}</Badge></DetailRow>
          <DetailRow label="Ngày đặt">{formatDateTime(booking.createdAt)}</DetailRow>
          {booking.cancelledAt ? <DetailRow label="Ngày hủy">{formatDateTime(booking.cancelledAt)}</DetailRow> : null}
          {booking.specialRequests ? <DetailRow label="Ghi chú của khách">{booking.specialRequests}</DetailRow> : null}
          {booking.attendanceNote ? <DetailRow label="Ghi chú điểm danh (HDV)">{booking.attendanceNote}</DetailRow> : null}
        </DetailGroup>
      </div>
      {booking.participants?.length ? (
        <div className="mt-5 min-w-0">
          <p className="mb-2 text-xs font-bold uppercase tracking-wider text-ink-400">Danh sách người tham gia ({booking.participants.length})</p>
          <ol className="divide-y divide-cream-200 rounded-xl bg-cream-50 text-sm ring-1 ring-cream-200">
            {booking.participants.map((k) => (
              <li key={k.sortOrder} className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 px-4 py-2.5">
                <span className="font-semibold text-navy-900">
                  {k.sortOrder}. {k.fullName}
                  {k.isBooker ? <Badge tone="blue" className="ml-2">Người đặt tour</Badge> : null}
                </span>
                <span className="text-xs text-ink-600">
                  {[k.phone, k.dateOfBirth ? `Sinh ${formatDate(k.dateOfBirth)}` : null].filter(Boolean).join(' · ') || '—'}
                </span>
              </li>
            ))}
          </ol>
        </div>
      ) : null}
    </Modal>
  );
}

function DetailGroup({ title, children }: { title: string; children: ReactNode }) {
  return <div className="min-w-0"><p className="mb-2 text-xs font-bold uppercase tracking-wider text-ink-400">{title}</p><dl className="space-y-2 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">{children}</dl></div>;
}

function DetailRow({ label, children }: { label: string; children: ReactNode }) {
  return <div className="grid min-w-0 grid-cols-[minmax(7rem,auto)_minmax(0,1fr)] gap-3"><dt className="shrink-0 text-ink-400">{label}</dt><dd className="min-w-0 wrap-break-word text-right font-semibold text-navy-900">{children}</dd></div>;
}
