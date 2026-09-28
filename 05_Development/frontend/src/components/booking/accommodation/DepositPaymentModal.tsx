import { useState } from 'react';
import { X, QrCode, CheckCircle2 } from 'lucide-react';
import { Dialog, DialogContent } from '../../ui/dialog';
import type { DatPhongResponse } from '../../../types';
import datPhongService from '../../../services/datPhongService';
import { getErrorMessage } from '../../../services/http';
import Button from '@/components/common/Button';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { toast } from 'sonner';

interface DepositPaymentModalProps {
  booking: DatPhongResponse | null;
  onClose: () => void;
  onSuccess: () => void;
}

export default function DepositPaymentModal({ booking, onClose, onSuccess }: DepositPaymentModalProps) {
  const [loading, setLoading] = useState(false);

  if (!booking) return null;

  const total = booking.estimatedTotal || 0;
  const deposit = booking.depositAmount || total * 0.3;

  const handleSimulatePayment = async () => {
    try {
      setLoading(true);
      await datPhongService.thanhToanCoc(booking.id);
      toast.success('Đã xác nhận thanh toán cọc');
      onSuccess();
      onClose();
    } catch (err: unknown) {
      toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="relative max-w-3xl overflow-hidden border border-gray-100 p-0">
        <div className="flex items-center justify-between px-6 py-4 bg-gray-900 text-white">
          <h3 className="text-lg font-bold flex items-center gap-2">
            <QrCode size={20} className="text-gold-400" /> Thanh toán Cọc (SePay VietQR)
          </h3>
          <button onClick={onClose} className="p-1 text-gray-400 hover:text-white rounded-lg">
            <X size={20} />
          </button>
        </div>

        <div className="p-6 text-center space-y-4">
          <div className="bg-amber-50 p-3 rounded-xl border border-amber-200 text-amber-900 text-xs font-medium">
            Mã đơn: <span className="font-bold font-mono">#{booking.bookingCode}</span> | Khách: <span className="font-bold">{booking.contactName}</span>
          </div>

          <BankTransferDetails
            amount={deposit}
            transferContent={`DAT PHONG ${booking.bookingCode}`}
            amountLabel="Số tiền cọc cần chuyển khoản (30%)"
          />

          <p className="text-xs text-gray-500 italic">
            Quét mã QR để chuyển khoản. Sau khi nhận được tiền cọc, SePay sẽ gửi Webhook xác nhận tự động.
          </p>

          <div className="pt-2">
            <Button
              onClick={handleSimulatePayment}
              disabled={loading}
              className="w-full bg-emerald-600 hover:bg-emerald-700 text-white flex items-center justify-center gap-2 py-3"
            >
              <CheckCircle2 size={18} />
              {loading ? 'Đang xử lý cọc...' : 'Giả lập SePay Webhook (Xác nhận cọc)'}
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
