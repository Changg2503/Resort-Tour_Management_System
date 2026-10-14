/* eslint-disable react-hooks/set-state-in-effect */
import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { QrCode } from 'lucide-react';
import { toast } from 'sonner';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { EmptyState, Loading } from '@/components/common/Feedback';
import PaymentModal from '@/components/payment/PaymentModal';
import TourItineraryModal from '../../tour/TourItineraryModal';
import ReviewModal from '../../tour/ReviewModal';
import { StarDisplay } from '../../tour/StarRating';
import { formatTime } from '@/lib/tourFormat';
import { tourService } from '../../../services/tourService';
import { getErrorMessage } from '../../../services/http';
import { formatDate, formatVnd } from '../../../lib/format';
import PATH from '../../../configs/path';
import type { BookingStatus, DatTourResponse } from '../../../types';

const STATUS: Partial<Record<BookingStatus, { text: string; tone: 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue' }>> = {
  PENDING: { text: 'Chờ thanh toán', tone: 'amber' },
  CONFIRMED: { text: 'Đã xác nhận', tone: 'green' },
  COMPLETED: { text: 'Đã hoàn thành', tone: 'blue' },
  CANCELLED: { text: 'Đã hủy (quá hạn thanh toán)', tone: 'red' },
  NO_SHOW: { text: 'Vắng mặt', tone: 'slate' },
};

/**
 * Danh sách booking tour của khách (UC16) — thanh toán booking đang chờ, xem lịch trình, đánh giá.
 * Không có chức năng hủy: dự án không hỗ trợ hủy / hoàn tiền.
 */
export const TourBookingsTab: React.FC = () => {
  const [bookings, setBookings] = useState<DatTourResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [lichTrinh, setLichTrinh] = useState<DatTourResponse | null>(null);
  const [paying, setPaying] = useState<DatTourResponse | null>(null);
  const [reviewing, setReviewing] = useState<DatTourResponse | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setBookings(await tourService.getBookingCuaToi());
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  if (loading) return <Loading label="Đang tải booking tour…" />;

  if (bookings.length === 0) {
    return (
      <EmptyState
        title="Bạn chưa đặt tour nào"
        description="Khám phá các tour trải nghiệm cùng hướng dẫn viên của resort."
        action={
          <Link to={PATH.TOURS}>
            <Button>Xem tour</Button>
          </Link>
        }
      />
    );
  }

  return (
    <div className="space-y-6">
      <TourItineraryModal booking={lichTrinh} onClose={() => setLichTrinh(null)} />
      <ReviewModal booking={reviewing} onClose={() => setReviewing(null)} onSubmitted={() => void load()} />
      {paying && (
        <PaymentModal
          loai="DAT_TOUR"
          doiTuongId={paying.id}
          bookingCode={paying.bookingCode}
          onClose={() => setPaying(null)}
          onFinished={() => void load()}
        />
      )}

      <div className="grid gap-6 md:grid-cols-2">
        {bookings.map((b) => {
          // UC17: khách đã điểm danh có mặt nhưng HDV chưa kết thúc tour
          const tourDaHoanThanh = (b.departureStatus ?? 'COMPLETED') === 'COMPLETED';
          const status = b.status === 'COMPLETED' && !tourDaHoanThanh
            ? { text: 'Đã điểm danh', tone: 'green' as const }
            : STATUS[b.status] ?? { text: b.status, tone: 'slate' as const };
          // Charge to Room thanh toán khi trả phòng — không có QR
          const canPay = b.status === 'PENDING' && !b.chargeToRoom;
          return (
            <div key={b.id} className="rounded-2xl border border-cream-200 bg-white p-6 shadow-sm">
              <div className="flex items-start justify-between">
                <span className="rounded bg-amber-100 px-2 py-0.5 font-mono text-xs font-bold text-amber-800">
                  {b.bookingCode}
                </span>
                <Badge tone={status.tone}>{status.text}</Badge>
              </div>
              <Link to={`/tours/${b.tourId}`} className="mt-2 block text-lg font-bold text-navy-900 hover:text-gold-700">
                {b.tourName}
              </Link>
              <p className="mt-1 text-xs text-ink-400">
                Khởi hành {formatDate(b.departureDate)} {formatTime(b.departureTime)}
                {b.guideName ? ` · HDV ${b.guideName}` : ''}
              </p>
              <div className="mt-4 flex items-center justify-between border-t border-cream-100 pt-4 text-sm">
                <span className="text-ink-400">
                  {b.numParticipants} người{b.chargeToRoom ? ' · Ghi nợ phòng' : ''}
                </span>
                <span className="font-bold text-gold-700">{formatVnd(b.totalAmount)}</span>
              </div>
              <div className="mt-4 flex items-center justify-end gap-2">
                {/* UC18: mời đánh giá sau khi tour hoàn thành (BR-BIZ-35, 36) */}
                {b.status === 'COMPLETED' && tourDaHoanThanh && b.reviewed && (
                  <span className="mr-auto inline-flex items-center gap-1.5 text-xs text-ink-400">
                    Bạn đã đánh giá <StarDisplay value={b.myRating ?? 0} size={12} />
                  </span>
                )}
                {b.status === 'COMPLETED' && tourDaHoanThanh && !b.reviewed && (
                  <Button size="sm" variant="outline" onClick={() => setReviewing(b)}>
                    Đánh giá tour
                  </Button>
                )}
                {canPay && (
                  <Button size="sm" onClick={() => setPaying(b)} className="flex items-center gap-1">
                    <QrCode size={13} /> Thanh toán
                  </Button>
                )}
                {/* UC16 (BR16-3): tour không có vé QR — khách xem lịch trình và liên hệ HDV */}
                {(b.status === 'CONFIRMED' || b.status === 'COMPLETED') && (
                  <Button size="sm" onClick={() => setLichTrinh(b)}>
                    Xem lịch trình
                  </Button>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default TourBookingsTab;
