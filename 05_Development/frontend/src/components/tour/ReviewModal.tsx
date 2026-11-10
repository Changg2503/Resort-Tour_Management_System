import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import { Label, Textarea } from '@/components/common/Field';
import { StarInput } from './StarRating';
import { danhGiaService } from '../../services/danhGiaService';
import { getErrorMessage } from '../../services/http';
import { formatDate } from '../../lib/format';
import type { DatTourResponse } from '../../types';

const MAX_COMMENT = 2000;

/**
 * UC18 — Gửi & Chỉnh sửa đánh giá & rating 5 sao cho booking tour đã hoàn thành.
 * Review được lưu PENDING_MODERATION, chỉ hiển thị public sau khi Admin duyệt (UC19).
 *
 * @trace UC18 | BR-BIZ-37, BR-BIZ-38
 */
export default function ReviewModal({
  booking,
  initialRating,
  initialComment,
  reviewId,
  onClose,
  onSubmitted,
}: {
  booking: DatTourResponse | null;
  initialRating?: number | null;
  initialComment?: string | null;
  reviewId?: string | null;
  onClose: () => void;
  onSubmitted?: () => void;
}) {
  const [rating, setRating] = useState(0);
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const currentReviewId = reviewId || booking?.myReviewId;
  const isEdit = Boolean(currentReviewId);

  useEffect(() => {
    if (booking) {
      setRating(initialRating ?? booking.myRating ?? 0);
      setComment(initialComment ?? booking.myComment ?? '');
    } else {
      setRating(0);
      setComment('');
    }
  }, [booking, initialRating, initialComment]);

  const close = () => {
    setRating(0);
    setComment('');
    onClose();
  };

  const submit = async () => {
    if (!booking) return;
    if (rating < 1) {
      toast.error('Vui lòng chọn số sao đánh giá');
      return;
    }
    setSubmitting(true);
    try {
      if (isEdit && currentReviewId) {
        await danhGiaService.suaDanhGia(currentReviewId, { rating, comment: comment.trim() || undefined });
        toast.success('Đã cập nhật đánh giá thành công và đang chờ kiểm duyệt lại.');
      } else {
        await danhGiaService.guiDanhGia({ datTourId: booking.id, rating, comment: comment.trim() || undefined });
        toast.success('Cảm ơn bạn! Đánh giá đã được gửi và đang chờ kiểm duyệt.');
      }
      onSubmitted?.();
      close();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      open={!!booking}
      title={isEdit ? 'Chỉnh sửa đánh giá' : 'Đánh giá tour'}
      subtitle={booking ? `${booking.tourName} · ${formatDate(booking.departureDate)}` : undefined}
      onClose={close}
      size="sm"
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={submitting}>
            Hủy
          </Button>
          <Button onClick={submit} loading={submitting} disabled={rating < 1}>
            {isEdit ? 'Lưu thay đổi' : 'Gửi đánh giá'}
          </Button>
        </>
      }
    >
      <div className="space-y-5">
        <div>
          <Label required>Bạn chấm tour này mấy sao?</Label>
          <StarInput value={rating} onChange={setRating} />
        </div>
        <div>
          <Textarea
            label="Chia sẻ trải nghiệm của bạn"
            placeholder="Hướng dẫn viên, lịch trình, ẩm thực, cảnh đẹp… điều gì khiến bạn ấn tượng?"
            value={comment}
            maxLength={MAX_COMMENT}
            onChange={(e) => setComment(e.target.value)}
            rows={5}
          />
          <p className="mt-1 text-right text-xs text-ink-400">
            {comment.length}/{MAX_COMMENT}
          </p>
        </div>
        <p className="text-xs text-ink-400">
          {isEdit
            ? 'Đánh giá sau khi chỉnh sửa sẽ được gửi lại cho bộ phận quản lý kiểm duyệt trước khi hiển thị công khai.'
            : 'Đánh giá sẽ được hiển thị công khai sau khi bộ phận quản lý kiểm duyệt. Mỗi booking chỉ được đánh giá một lần.'}
        </p>
      </div>
    </Modal>
  );
}
