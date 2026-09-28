import type { ReactNode } from 'react';
import Badge from '../../../components/ui/Badge';
import Button from '../../../components/ui/Button';
import Modal from '../../../components/ui/Modal';
import { formatDate, formatDateTime, formatVnd } from '../../../lib/format';
import type { DatTourResponse } from '../../../types';
import { formatTime } from '../../../components/tour/tourFormat';
import { TOUR_BOOKING_STATUS } from './tourBooking.constants';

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
          <DetailRow label="Số khách">{booking.numParticipants} × {formatVnd(booking.unitPrice)}</DetailRow>
          <DetailRow label="Tổng tiền"><span className="font-black text-gold-700">{formatVnd(booking.totalAmount)}</span></DetailRow>
          <DetailRow label="Thanh toán">{booking.chargeToRoom ? `Ghi nợ phòng ${booking.datPhongBookingCode ?? ''}` : 'Trực tuyến'}</DetailRow>
          <DetailRow label="Trạng thái"><Badge tone={TOUR_BOOKING_STATUS[booking.status]?.tone ?? 'slate'}>{TOUR_BOOKING_STATUS[booking.status]?.text ?? booking.status}</Badge></DetailRow>
          <DetailRow label="Ngày đặt">{formatDateTime(booking.createdAt)}</DetailRow>
          {booking.cancelledAt ? <DetailRow label="Ngày hủy">{formatDateTime(booking.cancelledAt)}</DetailRow> : null}
          {booking.qrTicketCode ? <DetailRow label="Mã vé"><span className="break-all font-mono text-xs">{booking.qrTicketCode}</span></DetailRow> : null}
        </DetailGroup>
      </div>
    </Modal>
  );
}

function DetailGroup({ title, children }: { title: string; children: ReactNode }) {
  return <div className="min-w-0"><p className="mb-2 text-xs font-bold uppercase tracking-wider text-ink-400">{title}</p><dl className="space-y-2 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">{children}</dl></div>;
}

function DetailRow({ label, children }: { label: string; children: ReactNode }) {
  return <div className="grid min-w-0 grid-cols-[minmax(7rem,auto)_minmax(0,1fr)] gap-3"><dt className="shrink-0 text-ink-400">{label}</dt><dd className="min-w-0 wrap-break-word text-right font-semibold text-navy-900">{children}</dd></div>;
}
