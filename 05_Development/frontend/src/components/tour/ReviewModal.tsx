import { useState } from 'react';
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
 * UC18 — Gửi đánh giá & rating 5 sao cho booking tour đã hoàn thành.
 * Review được lưu PENDING_MODERATION, chỉ hiển thị public sau khi Admin duyệt (UC19).
 */
export default function ReviewModal({
  booking,
  onClose,
  onSubmitted,
}: {
  booking: DatTourResponse | null;
  onClose: () => void;
  onSubmitted?: () => void;
}) {
  const [rating, setRating] = useState(0);
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);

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
      await danhGiaService.guiDanhGia({ datTourId: booking.id, rating, comment: comment.trim() || undefined });
      toast.success('Cảm ơn bạn! Đánh giá đã được gửi và đang chờ kiểm duyệt.');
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
      title="Đánh giá tour"
      subtitle={booking ? `${booking.tourName} · ${formatDate(booking.departureDate)}` : undefined}
      onClose={close}
      size="sm"
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={submitting}>
            Để sau
          </Button>
          <Button onClick={submit} loading={submitting} disabled={rating < 1}>
            Gửi đánh giá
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
          Đánh giá sẽ được hiển thị công khai sau khi bộ phận quản lý kiểm duyệt. Mỗi booking chỉ được đánh giá một lần.
        </p>
      </div>
    </Modal>
  );
}
