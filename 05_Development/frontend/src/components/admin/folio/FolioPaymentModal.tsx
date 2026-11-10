import { useState } from 'react';
import { X } from 'lucide-react';
import { toast } from 'sonner';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import Button from '@/components/common/Button';
import { useConfirm } from '@/components/common/ConfirmModal';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { BANK_TRANSFER_INFO } from '@/constants/payment.constants';
import { folioService } from '@/services/folioService';
import { getErrorMessage } from '@/services/http';
import { formatVnd } from '@/lib/format';
import type { FolioItem } from '@/types/folio.interface';

interface FolioPaymentModalProps {
  folio: FolioItem | null;
  onClose: () => void;
  onSuccess: () => void;
}

/**
 * Modal hiển thị giao diện thanh toán quyết toán Folio khi khách còn nợ (SePay / VietQR).
 * Tái sử dụng layout và component thanh toán chuẩn (như BookingPaymentModal / BankTransferDetails),
 * lược bỏ timer đếm ngược giữ chỗ (Hình 2) và link hủy / tra cứu đơn (Hình 3),
 * đổi nút "Tôi đã chuyển khoản" thành "Xác nhận đã thanh toán".
 *
 * @trace UC09 | BR-BIZ-19, PAY-01
 */
export function FolioPaymentModal({
  folio,
  onClose,
  onSuccess,
}: FolioPaymentModalProps) {
  const [submitting, setSubmitting] = useState(false);
  const { confirm, confirmModal } = useConfirm();

  if (!folio) return null;

  const balance = folio.balance ?? 0;
  const transferContent = folio.folioNumber;
  const qrUrl = `https://qr.sepay.vn/img?acc=${BANK_TRANSFER_INFO.accountNumber}&bank=${BANK_TRANSFER_INFO.bankCode}&amount=${Math.round(balance)}&des=${encodeURIComponent(transferContent)}`;

  // Luồng tiền: bắt lễ tân xác minh lại số tiền + nội dung CK trước khi ghi CREDIT và đóng folio
  const handleConfirm = async () => {
    const ok = await confirm({
      title: 'Xác nhận đã nhận đủ tiền?',
      description: (
        <>
          Chỉ xác nhận khi đã <b>kiểm tra tài khoản ngân hàng</b> và thấy giao dịch <b>{formatVnd(balance)}</b> với nội dung{' '}
          <b className="font-mono">{transferContent}</b>. Hệ thống sẽ ghi nhận thanh toán và <b>ĐÓNG Folio #{folio.folioNumber}</b>, không thể hoàn tác.
        </>
      ),
      confirmLabel: 'Đã nhận đủ tiền',
      cancelLabel: 'Kiểm tra lại',
      tone: 'danger',
    });
    if (!ok) return;
    try {
      setSubmitting(true);
      await folioService.thanhToanQuyetToanFolio(folio.id);
      toast.success(`Đã quyết toán & đóng Folio #${folio.folioNumber} thành công!`);
      onSuccess();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Dialog open={Boolean(folio)} onOpenChange={(isOpen) => !isOpen && onClose()}>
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

        <div className="mt-1 space-y-4">
          <div>
            <h2 className="text-xl font-bold font-serif text-navy-900 sm:text-2xl">
              Thanh toán đặt phòng
            </h2>
            <p className="mt-1 text-xs text-ink-500 sm:text-sm">
              Quét mã QR bằng ứng dụng ngân hàng để thanh toán 100%. Đặt phòng thành công ngay khi hệ thống nhận đủ tiền.
            </p>
          </div>

          <BankTransferDetails
            amount={balance}
            transferContent={transferContent}
            qrUrl={qrUrl}
            bank={BANK_TRANSFER_INFO}
            amountLabel="Tổng tiền cần thanh toán (100%)"
          />

          <p className="text-center text-xs text-ink-400">
            Giữ nguyên nội dung chuyển khoản <b className="font-mono text-navy-900">{transferContent}</b>. Đơn chỉ được
            xác nhận khi nhận đủ số tiền; hệ thống tự cập nhật sau vài giây.
          </p>

          <Button
            type="button"
            onClick={handleConfirm}
            loading={submitting}
            className="w-full"
          >
            Xác nhận đã thanh toán
          </Button>
        </div>
      </DialogContent>
      {confirmModal}
    </Dialog>
  );
}
