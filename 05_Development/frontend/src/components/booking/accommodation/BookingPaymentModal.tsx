import { Dialog, DialogContent } from '@/components/ui/dialog';
import { X } from 'lucide-react';
import BookingPaymentStep from './BookingPaymentStep';
import type { DatPhongResponse, ThanhToanResponse } from '@/types';

interface BookingPaymentModalProps {
  open: boolean;
  booking: DatPhongResponse | null;
  onClose: () => void;
  onPaid: (payment: ThanhToanResponse) => void;
  onExpired: () => void;
  onCancelled?: () => void;
}

/**
 * Modal hiển thị giao diện thanh toán SePay VietQR đặt phòng online (chuẩn Vinpearl UI).
 *
 * @trace UC07 | PAY-01
 */
export default function BookingPaymentModal({
  open,
  booking,
  onClose,
  onPaid,
  onExpired,
  onCancelled,
}: BookingPaymentModalProps) {
  if (!booking) return null;

  return (
    <Dialog open={open} onOpenChange={(isOpen) => !isOpen && onClose()}>
      <DialogContent className="relative max-w-2xl max-h-[92vh] overflow-y-auto p-6 sm:p-8 scroll-thin rounded-2xl bg-white shadow-2xl border border-cream-200">
        {/* Nút đóng góc phải */}
        <button
          onClick={onClose}
          type="button"
          aria-label="Đóng"
          className="absolute right-4 top-4 rounded-full p-2 text-ink-400 hover:bg-cream-100 hover:text-ink-600 transition"
        >
          <X size={20} />
        </button>

        <BookingPaymentStep
          booking={booking}
          onPaid={onPaid}
          onExpired={onExpired}
          onCancelled={onCancelled}
        />
      </DialogContent>
    </Dialog>
  );
}
