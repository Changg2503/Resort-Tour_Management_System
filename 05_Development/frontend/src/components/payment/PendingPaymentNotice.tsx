import { useState } from 'react';
import { QrCode } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import thanhToanService from '@/services/thanhToanService';
import { getErrorMessage } from '@/services/http';
import { clearPendingPayment, requestOpenPendingPayment, usePendingPayment } from './pendingPayment';

interface Props {
  /** Đóng modal đặt hiện tại trước khi mở QR đơn cũ */
  onResume: () => void;
}

/**
 * Hiện ở bước đầu modal đặt phòng / tour khi trình duyệt còn đơn chờ thanh toán:
 * - Thanh toán tiếp đơn cũ (vẫn đang giữ chỗ), hoặc
 * - Bỏ đơn cũ CHƯA thanh toán để trả chỗ ngay rồi đặt mới (PAY-14) — không phải đợi hết hạn giữ chỗ.
 */
export default function PendingPaymentNotice({ onResume }: Props) {
  const pending = usePendingPayment();
  const [discarding, setDiscarding] = useState(false);
  if (!pending) return null;

  const discard = async () => {
    setDiscarding(true);
    try {
      const latest = await thanhToanService.huyDonChuaThanhToan(pending.paymentCode);
      clearPendingPayment();
      toast.success(latest.status === 'FAILED'
        ? `Đã bỏ đơn #${pending.bookingCode} — chỗ đã được trả lại, bạn có thể đặt mới.`
        : 'Đơn cũ không còn chờ thanh toán.');
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setDiscarding(false);
    }
  };

  return (
    <div className="mb-4 space-y-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
      <p>
        Bạn đang có đơn <b className="font-mono">#{pending.bookingCode}</b> chưa thanh toán và vẫn đang được giữ chỗ.
      </p>
      <div className="flex flex-wrap items-center justify-end gap-2">
        <Button type="button" size="sm" variant="ghost" loading={discarding} onClick={discard}>
          Bỏ đơn cũ, đặt mới
        </Button>
        <Button
          type="button"
          size="sm"
          disabled={discarding}
          onClick={() => {
            onResume();
            requestOpenPendingPayment();
          }}
          className="flex items-center gap-1.5"
        >
          <QrCode size={14} /> Thanh toán tiếp
        </Button>
      </div>
    </div>
  );
}
