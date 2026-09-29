import type { ReactNode } from 'react';
import { QRCode } from 'antd';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import { formatDate, formatVnd } from '../../lib/format';
import type { DatTourResponse } from '../../types';
import { formatTime } from '@/lib/tourFormat';

/** BR-BIZ-33 — Vé tour dạng QR (TourBookingID, TourDate, ParticipantCount, chữ ký). */
export default function TourTicketModal({
  booking,
  onClose,
}: {
  booking: DatTourResponse | null;
  onClose: () => void;
}) {
  if (!booking) return null;

  return (
    <Modal
      open
      size="sm"
      title="Vé tour điện tử"
      subtitle={booking.bookingCode}
      onClose={onClose}
      footer={<Button onClick={onClose}>Đóng</Button>}
    >
      <TourTicket booking={booking} />
    </Modal>
  );
}

export function TourTicket({ booking }: { booking: DatTourResponse }) {
  return (
    <div className="space-y-4">
      <div className="flex justify-center">
        {booking.qrPayload ? (
          <QRCode value={booking.qrPayload} size={200} bordered={false} />
        ) : (
          <p className="py-8 text-sm text-ink-400">Booking không còn hiệu lực nên không có mã QR.</p>
        )}
      </div>
      {booking.qrPayload && (
        <p className="text-center text-xs text-ink-400">Xuất trình mã QR cho hướng dẫn viên khi điểm danh.</p>
      )}
      <dl className="space-y-2 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">
        <TicketRow label="Tour">{booking.tourName}</TicketRow>
        <TicketRow label="Khởi hành">
          {formatDate(booking.departureDate)} {formatTime(booking.departureTime)}
        </TicketRow>
        {booking.meetingPoint && <TicketRow label="Điểm hẹn">{booking.meetingPoint}</TicketRow>}
        <TicketRow label="Số khách">{booking.numParticipants} người</TicketRow>
        <TicketRow label="Hướng dẫn viên">{booking.guideName ?? 'Sẽ thông báo trước khởi hành'}</TicketRow>
        <TicketRow label="Tổng tiền">
          <span className="font-black text-gold-700">{formatVnd(booking.totalAmount)}</span>
        </TicketRow>
        <TicketRow label="Thanh toán">
          {booking.chargeToRoom ? (
            <Badge tone="blue">Ghi nợ phòng {booking.datPhongBookingCode}</Badge>
          ) : (
            <Badge tone="green">Thanh toán trực tuyến</Badge>
          )}
        </TicketRow>
      </dl>
    </div>
  );
}

function TicketRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex justify-between gap-4">
      <dt className="text-ink-400">{label}</dt>
      <dd className="text-right font-semibold text-navy-900">{children}</dd>
    </div>
  );
}
