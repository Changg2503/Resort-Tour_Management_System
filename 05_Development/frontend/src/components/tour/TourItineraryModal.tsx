import type { ReactNode } from 'react';
import { Mail, MapPin, Phone, UserRound } from 'lucide-react';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import { formatDate, formatVnd } from '../../lib/format';
import type { DatTourResponse } from '../../types';
import { formatDuration, formatTime } from '@/lib/tourFormat';

/**
 * UC16 (BR16-3) — Tour không phát hành vé QR. Sau khi booking được xác nhận, khách nhận
 * lịch trình tour và thông tin liên hệ của Hướng dẫn viên được phân công (BR-LEGAL-17).
 */
export default function TourItineraryModal({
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
      size="md"
      title="Lịch trình chuyến đi"
      subtitle={booking.bookingCode}
      onClose={onClose}
      footer={<Button onClick={onClose}>Đóng</Button>}
    >
      <TourItinerary booking={booking} />
    </Modal>
  );
}

export function TourItinerary({ booking }: { booking: DatTourResponse }) {
  return (
    <div className="space-y-4">
      <dl className="space-y-2 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">
        <InfoRow label="Tour">{booking.tourName}</InfoRow>
        <InfoRow label="Khởi hành">
          {formatDate(booking.departureDate)} {formatTime(booking.departureTime)}
        </InfoRow>
        {booking.durationHours ? <InfoRow label="Thời lượng">{formatDuration(booking.durationHours)}</InfoRow> : null}
        {booking.meetingPoint && (
          <InfoRow label="Điểm hẹn">
            <span className="inline-flex items-start gap-1.5">
              <MapPin size={14} className="mt-0.5 shrink-0 text-ink-400" />
              {booking.meetingPoint}
            </span>
          </InfoRow>
        )}
        <InfoRow label="Số khách">{booking.numParticipants} người</InfoRow>
        <InfoRow label="Tổng tiền">
          <span className="font-black text-gold-700">{formatVnd(booking.totalAmount)}</span>
        </InfoRow>
        <InfoRow label="Thanh toán">
          {booking.chargeToRoom ? (
            <Badge tone="blue">Ghi nợ phòng {booking.datPhongBookingCode}</Badge>
          ) : (
            <Badge tone="green">Thanh toán trực tuyến</Badge>
          )}
        </InfoRow>
      </dl>

      {/* BR-LEGAL-17: khách có quyền biết HDV của mình trước khi khởi hành */}
      <section className="rounded-xl bg-white p-4 ring-1 ring-cream-200">
        <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Hướng dẫn viên phụ trách</p>
        {booking.guideName ? (
          <div className="mt-2 space-y-1.5 text-sm">
            <p className="flex items-center gap-2 font-bold text-navy-900">
              <UserRound size={15} className="text-ink-400" />
              {booking.guideName}
            </p>
            {booking.guidePhone && (
              <p className="flex items-center gap-2 text-ink-600">
                <Phone size={14} className="text-ink-400" />
                <a href={`tel:${booking.guidePhone}`} className="font-semibold text-navy-900 hover:text-gold-700">
                  {booking.guidePhone}
                </a>
              </p>
            )}
            {booking.guideEmail && (
              <p className="flex items-center gap-2 break-all text-ink-600">
                <Mail size={14} className="shrink-0 text-ink-400" />
                <a href={`mailto:${booking.guideEmail}`} className="font-semibold text-navy-900 hover:text-gold-700">
                  {booking.guideEmail}
                </a>
              </p>
            )}
          </div>
        ) : (
          <p className="mt-2 text-sm text-ink-400">
            Chưa phân công hướng dẫn viên — thông tin sẽ được gửi cho bạn trước ngày khởi hành.
          </p>
        )}
      </section>

      {booking.itinerary && (
        <section className="rounded-xl bg-white p-4 ring-1 ring-cream-200">
          <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Lịch trình</p>
          <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-ink-600">{booking.itinerary}</p>
        </section>
      )}

      {booking.insuranceInfo && (
        <p className="text-xs text-ink-400">
          <span className="font-bold text-ink-600">Bảo hiểm:</span> {booking.insuranceInfo}
        </p>
      )}
      <p className="text-center text-xs text-ink-400">
        Vui lòng có mặt tại điểm hẹn trước giờ khởi hành 15 phút và báo hướng dẫn viên tên người đặt để điểm danh.
      </p>
    </div>
  );
}

function InfoRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex justify-between gap-4">
      <dt className="shrink-0 text-ink-400">{label}</dt>
      <dd className="text-right font-semibold text-navy-900">{children}</dd>
    </div>
  );
}
