import { Dialog, DialogContent } from '@/components/ui/dialog';
import { X } from 'lucide-react';
import BookingReviewStep from './BookingReviewStep';
import type { DatPhongCreateRequest, HangPhongResponse } from '@/types';

interface BookingReviewModalProps {
  open: boolean;
  onClose: () => void;
  payload: DatPhongCreateRequest | null;
  hangPhong?: HangPhongResponse;
  hangPhongName?: string;
  totalPerNight?: number;
  totalAmount?: number;
  nightsCount?: number;
  onProceedToPayment: () => void;
  loading?: boolean;
}

/**
 * Modal xác nhận thông tin đặt phòng trước khi chuyển sang bước thanh toán quét mã QR.
 * Tái sử dụng BookingReviewStep từ luồng booking cũ (chuẩn UI 5 sao).
 *
 * @trace UC07
 */
export default function BookingReviewModal({
  open,
  onClose,
  payload,
  hangPhong,
  hangPhongName,
  totalPerNight,
  totalAmount,
  nightsCount,
  onProceedToPayment,
  loading = false,
}: BookingReviewModalProps) {
  if (!open || !payload) return null;

  return (
    <Dialog open={open} onOpenChange={(isOpen) => !isOpen && !loading && onClose()}>
      <DialogContent className="relative max-w-2xl max-h-[92vh] overflow-y-auto p-6 sm:p-8 scroll-thin rounded-2xl bg-white shadow-2xl border border-cream-200">
        <button
          onClick={onClose}
          type="button"
          disabled={loading}
          aria-label="Đóng"
          className="absolute right-4 top-4 rounded-full p-2 text-ink-400 hover:bg-cream-100 hover:text-ink-600 transition disabled:opacity-50"
        >
          <X size={20} />
        </button>

        <BookingReviewStep
          payload={payload}
          hangPhong={hangPhong}
          hangPhongName={hangPhongName}
          totalPerNight={totalPerNight}
          totalAmount={totalAmount}
          nightsCount={nightsCount}
          onBack={onClose}
          onProceedToPayment={onProceedToPayment}
          loading={loading}
        />
      </DialogContent>
    </Dialog>
  );
}
