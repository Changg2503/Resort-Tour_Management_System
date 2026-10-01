/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { MessageSquareQuote } from 'lucide-react';
import Button from '@/components/common/Button';
import { Spinner } from '@/components/common/Feedback';
import { StarDisplay } from './StarRating';
import ReviewModal from './ReviewModal';
import { useAuth } from '../../context/useAuth';
import { danhGiaService } from '../../services/danhGiaService';
import { tourService } from '../../services/tourService';
import { formatDate } from '../../lib/format';
import type { DanhGiaResponse, DatTourResponse } from '../../types';

const PAGE_SIZE = 5;

/**
 * Đánh giá của khách trên trang chi tiết tour (UC15):
 * điểm trung bình + danh sách review đã duyệt, và nút "Viết đánh giá"
 * nếu khách có booking tour này đã COMPLETED mà chưa đánh giá (UC18, BR-BIZ-35/36).
 */
export default function ReviewSection({
  tourId,
  averageRating,
  reviewCount,
}: {
  tourId: string;
  averageRating?: number | null;
  reviewCount?: number;
}) {
  const { isAuthenticated } = useAuth();
  const [reviews, setReviews] = useState<DanhGiaResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [reviewable, setReviewable] = useState<DatTourResponse | null>(null);
  const [writing, setWriting] = useState<DatTourResponse | null>(null);

  const loadReviews = useCallback(
    async (nextPage: number) => {
      setLoading(true);
      try {
        const res = await danhGiaService.getDanhGiaTour(tourId, nextPage, PAGE_SIZE);
        setReviews((prev) => (nextPage === 0 ? res.data : [...prev, ...res.data]));
        setTotal(res.total);
        setPage(nextPage);
      } catch {
        // Review chỉ là phần phụ của trang tour — lỗi thì hiển thị trống, không chặn trang
        if (nextPage === 0) setReviews([]);
      } finally {
        setLoading(false);
      }
    },
    [tourId]
  );

  const loadReviewable = useCallback(async () => {
    if (!isAuthenticated) {
      setReviewable(null);
      return;
    }
    try {
      const mine = await tourService.getBookingCuaToi();
      setReviewable(mine.find((b) => b.tourId === tourId && b.status === 'COMPLETED' && !b.reviewed) ?? null);
    } catch {
      setReviewable(null);
    }
  }, [isAuthenticated, tourId]);

  useEffect(() => {
    void loadReviews(0);
  }, [loadReviews]);

  useEffect(() => {
    void loadReviewable();
  }, [loadReviewable]);

  const count = reviewCount ?? total;

  return (
    <div>
      <ReviewModal booking={writing} onClose={() => setWriting(null)} onSubmitted={() => void loadReviewable()} />

      <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl bg-cream-50 p-5 ring-1 ring-cream-200">
        <div className="flex items-center gap-4">
          <p className="text-4xl font-black text-navy-900">{averageRating != null ? averageRating.toFixed(1) : '–'}</p>
          <div>
            <StarDisplay value={averageRating ?? 0} size={18} />
            <p className="mt-1 text-sm text-ink-400">
              {count > 0 ? `${count} đánh giá đã xác thực` : 'Chưa có đánh giá nào'}
            </p>
          </div>
        </div>
        {reviewable && (
          <Button onClick={() => setWriting(reviewable)}>Viết đánh giá</Button>
        )}
      </div>

      {reviews.length > 0 && (
        <ul className="mt-5 space-y-4">
          {reviews.map((r) => (
            <li key={r.id} className="rounded-2xl bg-white p-5 ring-1 ring-cream-200">
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-3">
                  <span className="grid h-10 w-10 place-items-center rounded-full bg-navy-900 text-sm font-bold text-gold-500">
                    {r.reviewerName.charAt(0).toUpperCase()}
                  </span>
                  <div>
                    <p className="text-sm font-bold text-navy-900">{r.reviewerName}</p>
                    <p className="text-xs text-ink-400">
                      {r.departureDate ? `Đi tour ngày ${formatDate(r.departureDate)}` : formatDate(r.createdAt)}
                    </p>
                  </div>
                </div>
                <StarDisplay value={r.rating} size={14} />
              </div>
              {r.comment && (
                <p className="mt-3 flex gap-2 whitespace-pre-line text-sm leading-relaxed text-ink-600">
                  <MessageSquareQuote size={16} className="mt-0.5 shrink-0 text-gold-500" />
                  {r.comment}
                </p>
              )}
            </li>
          ))}
        </ul>
      )}

      {loading && (
        <div className="mt-5 flex justify-center">
          <Spinner />
        </div>
      )}

      {!loading && reviews.length < total && (
        <div className="mt-5 text-center">
          <Button variant="outline" size="sm" onClick={() => void loadReviews(page + 1)}>
            Xem thêm đánh giá
          </Button>
        </div>
      )}
    </div>
  );
}
