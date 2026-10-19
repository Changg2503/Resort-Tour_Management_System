import { useEffect, useRef, useState, type ReactNode } from 'react';
import { BedDouble, Banknote, CheckCircle2, CreditCard, QrCode } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { formatVnd } from '@/lib/format';
import { getErrorMessage } from '@/services/http';
import { restaurantService } from '@/services/restaurantService';
import thanhToanService from '@/services/thanhToanService';
import type { HoaDonPhienBanResponse, PaymentMethod, SessionPaymentMethod } from '@/types';
import { isSessionSettled } from './sessionPayment';

const POLL_INTERVAL_MS = 3000;
/** Giống SepayPaymentPanel: mỗi ~15s nhờ backend tự hỏi SePay (chạy localhost không có webhook vẫn tự phát hiện tiền về). */
const SEPAY_PULL_EVERY_N_POLLS = 5;
/** SePay API có giới hạn tần suất — khóa nút kiểm tra vài giây sau mỗi lần bấm. */
const CHECK_COOLDOWN_MS = 5000;

type PanelOption = SessionPaymentMethod | 'CHARGE_TO_ROOM';

const METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: 'Tiền mặt',
  CARD: 'Thẻ',
  BANK_TRANSFER: 'Chuyển khoản',
  VNPAY: 'VNPay',
  STRIPE: 'Stripe',
};

interface Props {
  invoice: HoaDonPhienBanResponse;
  onInvoiceChange: (invoice: HoaDonPhienBanResponse) => void;
}

/**
 * Thanh toán hóa đơn phiên bàn tại nhà hàng: tiền mặt / thẻ xác nhận ngay, chuyển khoản hiện VietQR SePay và tự
 * cập nhật khi tiền về, khách đang lưu trú có thể ghi nợ vào phòng.
 */
export default function SessionInvoicePaymentPanel({ invoice, onInvoiceChange }: Props) {
  const pendingPayment = invoice.pendingPayment;
  const [option, setOption] = useState<PanelOption>(pendingPayment ? 'BANK_TRANSFER' : 'CASH');
  const [submitting, setSubmitting] = useState(false);
  const [checking, setChecking] = useState(false);
  const { confirm, confirmModal } = useConfirm();

  const onInvoiceChangeRef = useRef(onInvoiceChange);
  useEffect(() => {
    onInvoiceChangeRef.current = onInvoiceChange;
  }, [onInvoiceChange]);

  const datBanId = invoice.datBanId;
  const pendingCode = pendingPayment?.paymentCode;

  // QR đang chờ: 3s đọc trạng thái trong DB, mỗi ~15s nhờ backend hỏi SePay; xong thì tải lại hóa đơn
  useEffect(() => {
    if (!pendingCode) return;
    let tick = 0;
    let stopped = false;
    const timer = window.setInterval(async () => {
      tick += 1;
      try {
        const latest = tick % SEPAY_PULL_EVERY_N_POLLS === 0
          ? await thanhToanService.kiemTra(pendingCode)
          : await thanhToanService.layTrangThai(pendingCode);
        if (latest.status === 'INITIATED' || stopped) return;
        stopped = true;
        window.clearInterval(timer);
        if (latest.status === 'FAILED') toast.warning('Mã QR đã hết hạn. Vui lòng tạo mã mới.');
        onInvoiceChangeRef.current(await restaurantService.getSessionInvoice(datBanId));
      } catch {
        // lỗi mạng tạm thời — lần poll sau thử lại
      }
    }, POLL_INTERVAL_MS);
    return () => {
      stopped = true;
      window.clearInterval(timer);
    };
  }, [pendingCode, datBanId]);

  const reloadInvoice = async () => {
    try {
      onInvoiceChange(await restaurantService.getSessionInvoice(datBanId));
    } catch {
      // giữ hóa đơn đang hiển thị
    }
  };

  const runAction = async (action: () => Promise<HoaDonPhienBanResponse>) => {
    setSubmitting(true);
    try {
      onInvoiceChange(await action());
    } catch (error) {
      toast.error(getErrorMessage(error) || 'Không thể thanh toán hóa đơn.');
      // Có thể hóa đơn vừa được thanh toán ở nơi khác -> lấy lại trạng thái mới nhất
      await reloadInvoice();
    } finally {
      setSubmitting(false);
    }
  };

  const payAtCounter = async (method: Extract<SessionPaymentMethod, 'CASH' | 'CARD'>) => {
    const accepted = await confirm({
      title: method === 'CASH' ? 'Xác nhận đã thu tiền mặt?' : 'Xác nhận đã quẹt thẻ thành công?',
      description: `Hóa đơn ${formatVnd(invoice.outstandingAmount)} sẽ được ghi nhận đã thanh toán và phiên bàn được đóng.`,
      confirmLabel: 'Xác nhận đã thu',
      cancelLabel: 'Hủy',
    });
    if (accepted) await runAction(() => restaurantService.paySessionInvoice(datBanId, method));
  };

  const chargeToRoom = async () => {
    const accepted = await confirm({
      title: 'Ghi nợ vào phòng?',
      description: `${formatVnd(invoice.outstandingAmount)} sẽ được ghi vào folio phòng ${invoice.roomNumber ?? ''} (đơn ${invoice.roomBookingCode ?? '—'}) và thanh toán khi khách trả phòng.`,
      confirmLabel: 'Ghi nợ phòng',
      cancelLabel: 'Hủy',
    });
    if (accepted) await runAction(() => restaurantService.chargeSessionInvoiceToRoom(datBanId));
  };

  const checkTransfer = async () => {
    if (!pendingCode) return;
    setChecking(true);
    try {
      const latest = await thanhToanService.kiemTra(pendingCode);
      if (latest.status === 'INITIATED') {
        toast.info('Chưa nhận được tiền. Ngân hàng có thể chậm vài chục giây, vui lòng thử lại sau.');
      } else {
        await reloadInvoice();
      }
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      window.setTimeout(() => setChecking(false), CHECK_COOLDOWN_MS);
    }
  };

  if (isSessionSettled(invoice)) {
    return (
      <Alert tone="success">
        <span className="flex flex-wrap items-center gap-2">
          <CheckCircle2 size={16} />
          {invoice.paymentStatus === 'CHARGED_TO_ROOM'
            ? `Đã ghi nợ ${formatVnd(invoice.roomChargedAmount)} vào phòng ${invoice.roomNumber ?? ''} (đơn ${invoice.roomBookingCode ?? '—'}).`
            : `Đã thanh toán ${formatVnd(invoice.paidAmount)} bằng ${invoice.paidMethod ? METHOD_LABELS[invoice.paidMethod] : '—'}`
              + `${invoice.paidAt ? ` lúc ${new Date(invoice.paidAt).toLocaleString('vi-VN')}` : ''}`
              + `${invoice.paymentCode ? ` · mã ${invoice.paymentCode}` : ''}.`}
        </span>
      </Alert>
    );
  }

  if (invoice.outstandingAmount <= 0) {
    return <p className="rounded-sm bg-cream-50 p-3 text-sm font-semibold text-ink-500">Phiên chưa có món nào để thanh toán.</p>;
  }

  const options: Array<{ value: PanelOption; label: string; icon: ReactNode }> = [
    { value: 'CASH', label: 'Tiền mặt', icon: <Banknote size={16} /> },
    { value: 'CARD', label: 'Thẻ', icon: <CreditCard size={16} /> },
    { value: 'BANK_TRANSFER', label: 'Chuyển khoản QR', icon: <QrCode size={16} /> },
    ...(invoice.chargeToRoomAvailable
      ? [{ value: 'CHARGE_TO_ROOM' as const, label: 'Ghi nợ phòng', icon: <BedDouble size={16} /> }]
      : []),
  ];

  return (
    <section className="space-y-4 rounded-sm border border-cream-200 p-4">
      {confirmModal}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Thanh toán hóa đơn</p>
        <p className="text-sm font-semibold text-ink-500">
          Cần thu <span className="font-black text-gold-700">{formatVnd(invoice.outstandingAmount)}</span>
        </p>
      </div>

      <div role="radiogroup" aria-label="Phương thức thanh toán" className="grid gap-2 sm:grid-cols-4">
        {options.map((item) => (
          <button
            key={item.value}
            type="button"
            role="radio"
            aria-checked={option === item.value}
            onClick={() => setOption(item.value)}
            disabled={submitting}
            className={`flex items-center justify-center gap-2 rounded-sm border px-3 py-2.5 text-sm font-bold transition ${
              option === item.value
                ? 'border-navy-900 bg-navy-900 text-white'
                : 'border-cream-200 bg-white text-navy-900 hover:border-navy-900/40'
            }`}
          >
            {item.icon} {item.label}
          </button>
        ))}
      </div>

      {(option === 'CASH' || option === 'CARD') && (
        <div className="space-y-2">
          {pendingPayment && (
            <p className="text-xs text-ink-500">Mã QR đang chờ ({pendingPayment.paymentCode}) sẽ bị hủy khi xác nhận thu tại quầy.</p>
          )}
          <Button className="w-full" loading={submitting} onClick={() => void payAtCounter(option)}>
            {option === 'CASH' ? 'Xác nhận đã thu tiền mặt' : 'Xác nhận đã thanh toán bằng thẻ'}
          </Button>
        </div>
      )}

      {option === 'CHARGE_TO_ROOM' && (
        <div className="space-y-2">
          <p className="text-sm text-ink-600">
            Khách đang lưu trú phòng <b className="text-navy-900">{invoice.roomNumber ?? '—'}</b> (đơn{' '}
            <b className="font-mono text-navy-900">{invoice.roomBookingCode ?? '—'}</b>). Hóa đơn được ghi vào folio và
            thanh toán khi trả phòng.
          </p>
          <Button className="w-full" loading={submitting} onClick={() => void chargeToRoom()}>
            Ghi nợ vào phòng
          </Button>
        </div>
      )}

      {option === 'BANK_TRANSFER' && (pendingPayment ? (
        <div className="space-y-3">
          {pendingPayment.testMode && (
            <Alert tone="info">
              Chế độ thử nghiệm: chỉ cần chuyển {formatVnd(pendingPayment.amount)}, hóa đơn vẫn được ghi nhận là đã
              thanh toán đủ.
            </Alert>
          )}
          <BankTransferDetails
            amount={pendingPayment.amount}
            transferContent={pendingPayment.paymentCode}
            qrUrl={pendingPayment.qrUrl}
            bank={{
              bankName: pendingPayment.bankCode,
              accountNumber: pendingPayment.accountNumber,
              accountHolder: pendingPayment.accountHolder,
            }}
            amountLabel={pendingPayment.testMode ? 'Số tiền chuyển khoản (thử nghiệm)' : 'Số tiền cần chuyển khoản'}
          />
          <p className="text-center text-xs text-ink-400">
            Đang chờ khách chuyển khoản với nội dung <b className="font-mono text-navy-900">{pendingPayment.paymentCode}</b>
            {pendingPayment.expiresAt ? ` (hết hạn lúc ${new Date(pendingPayment.expiresAt).toLocaleTimeString('vi-VN')})` : ''}.
            Hệ thống tự cập nhật khi nhận đủ tiền.
          </p>
          <Button className="w-full" variant="dark" loading={checking} onClick={() => void checkTransfer()}>
            Kiểm tra thanh toán
          </Button>
        </div>
      ) : (
        <Button className="w-full" loading={submitting} onClick={() => void runAction(() => restaurantService.paySessionInvoice(datBanId, 'BANK_TRANSFER'))}>
          <QrCode size={16} /> Tạo mã VietQR
        </Button>
      ))}
    </section>
  );
}
