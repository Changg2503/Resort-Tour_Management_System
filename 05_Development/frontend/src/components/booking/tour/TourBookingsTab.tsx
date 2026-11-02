/* eslint-disable react-hooks/set-state-in-effect */
import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { QrCode } from 'lucide-react';
import { toast } from 'sonner';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import PaymentModal from '@/components/payment/PaymentModal';
import TourItineraryModal from '../../tour/TourItineraryModal';
import ReviewModal from '../../tour/ReviewModal';
import { StarDisplay } from '../../tour/StarRating';
import { formatTime } from '@/lib/tourFormat';
import { tourService } from '../../../services/tourService';
import { danhGiaService } from '../../../services/danhGiaService';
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
 *
 * @trace UC16, UC18 | BR-BIZ-35, BR-BIZ-36, BR-BIZ-37, BR-BIZ-38
 */
export const TourBookingsTab: React.FC = () => {
  const [bookings, setBookings] = useState<DatTourResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [lichTrinh, setLichTrinh] = useState<DatTourResponse | null>(null);
  const [paying, setPaying] = useState<DatTourResponse | null>(null);
  const [reviewing, setReviewing] = useState<DatTourResponse | null>(null);
  const { confirm, confirmModal } = useConfirm();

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

  const handleDeleteReview = async (b: DatTourResponse) => {
    if (!b.myReviewId) return;
    const ok = await confirm({
      title: 'Xóa đánh giá tour',
      description: `Bạn có chắc chắn muốn xóa đánh giá cho tour "${b.tourName}"? Bạn có thể gửi lại đánh giá mới sau này nếu muốn.`,
      confirmLabel: 'Xóa đánh giá',
      cancelLabel: 'Giữ lại',
      tone: 'danger',
    });
    if (!ok) return;

    try {
      await danhGiaService.xoaDanhGia(b.myReviewId);
      toast.success('Đã xóa đánh giá thành công.');
      await load();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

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
      {confirmModal}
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
                  <div className="mr-auto flex items-center gap-1.5 flex-wrap">
                    <span className="inline-flex items-center gap-1 text-xs text-ink-400">
                      Đã đánh giá: <StarDisplay value={b.myRating ?? 0} size={12} />
                    </span>
                    <Button
                      size="sm"
                      variant="ghost"
                      className="h-7 px-2 text-xs text-navy-700 hover:text-gold-700"
                      onClick={() => setReviewing(b)}
                    >
                      Sửa
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      className="h-7 px-2 text-xs text-red-600 hover:text-red-700 hover:bg-red-50"
                      onClick={() => void handleDeleteReview(b)}
                    >
                      Xóa
                    </Button>
                  </div>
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
