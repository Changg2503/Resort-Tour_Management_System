import { useState } from 'react';
import { QrCode, X } from 'lucide-react';
import { toast } from 'sonner';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import SepayPaymentPanel from './SepayPaymentPanel';
import PaymentSuccessModal from './PaymentSuccessModal';
import type { LoaiThanhToan } from '@/types';

interface PaymentModalProps {
  loai: LoaiThanhToan;
  doiTuongId: string;
  bookingCode: string;
  onClose: () => void;
  /** Gọi khi đã nhận đủ tiền, đơn hết hạn hoặc khách bỏ đơn — để trang cha tải lại danh sách */
  onFinished: () => void;
}

/** Khách có tài khoản mở lại QR SePay cho đơn phòng / tour đang chờ thanh toán. */
export default function PaymentModal({ loai, doiTuongId, bookingCode, onClose, onFinished }: PaymentModalProps) {
  const [paid, setPaid] = useState(false);

  if (paid) {
    return (
      <PaymentSuccessModal open bookingCode={bookingCode} loai={loai} onClose={onClose} />
    );
  }

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="relative max-w-3xl overflow-hidden border border-gray-100 p-0">
        <div className="flex items-center justify-between bg-gray-900 px-6 py-4 text-white">
          <h3 className="flex items-center gap-2 text-lg font-bold">
            <QrCode size={20} className="text-gold-400" /> Thanh toán đơn #{bookingCode}
          </h3>
          <button type="button" onClick={onClose} className="rounded-lg p-1 text-gray-400 hover:text-white">
            <X size={20} />
          </button>
        </div>

        <div className="p-6">
          <SepayPaymentPanel
            loai={loai}
            doiTuongId={doiTuongId}
            onPaid={() => {
              setPaid(true);
              onFinished();
            }}
            onExpired={() => {
              toast.error('Đơn đã hết thời gian giữ chỗ và bị hủy tự động.');
              onFinished();
            }}
            onCancelled={() => {
              toast.success('Đã bỏ đơn — chỗ đã được trả lại.');
              onFinished();
              onClose();
            }}
          />
        </div>
      </DialogContent>
    </Dialog>
  );
}
