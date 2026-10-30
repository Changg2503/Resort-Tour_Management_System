import { useEffect, useRef, useState } from 'react';
import { CheckCircle2, Clock, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import thanhToanService from '@/services/thanhToanService';
import { getErrorMessage } from '@/services/http';
import type { LoaiThanhToan, ThanhToanResponse } from '@/types';
import { clearPendingPayment, isBookingPaid, isPaymentSettled, savePendingPayment } from './pendingPayment';

const POLL_INTERVAL_MS = 3000;
/**
 * Cứ mỗi N lần poll (~15s) thì nhờ backend tự hỏi SePay API thay vì chỉ đọc DB. Nhờ vậy vẫn tự phát hiện tiền về
 * khi webhook không tới được backend (chạy localhost không có ngrok). Backend cache kết quả SePay 5s nên không vượt giới hạn.
 */
const SEPAY_PULL_EVERY_N_POLLS = 5;
/** SePay API có giới hạn tần suất — khóa nút vài giây sau mỗi lần bấm. */
const CHECK_COOLDOWN_MS = 5000;

interface Props {
  /** QR có sẵn từ response tạo đơn / tra cứu đơn — khi có thì không gọi API tạo. */
  initialPayment?: ThanhToanResponse | null;
  /** Chỉ dùng khi khách CÓ tài khoản mở lại đơn chờ thanh toán từ "Đặt chỗ của tôi". */
  loai?: LoaiThanhToan;
  doiTuongId?: string;
  onPaid: (payment: ThanhToanResponse) => void;
  onExpired?: () => void;
  /** Khách tự bỏ đơn chưa thanh toán (PAY-14). Không truyền thì dùng onExpired. */
  onCancelled?: () => void;
  /**
   * Lưu đơn chờ thanh toán vào trình duyệt để khách mở lại QR (mặc định bật).
   * Tắt khi lễ tân đặt hộ tại quầy — máy quầy dùng chung, không được nhắc đơn của khách khác.
   */
  rememberPending?: boolean;
}

/**
 * Thanh toán 100% qua SePay VietQR (PAY-01): hiển thị QR, đếm ngược thời gian giữ chỗ, tự cập nhật khi
 * webhook SePay xác nhận (polling 3s) và nút "Tôi đã chuyển khoản" khi chạy localhost không có webhook.
 */
export default function SepayPaymentPanel({ initialPayment, loai, doiTuongId, onPaid, onExpired, onCancelled, rememberPending = true }: Props) {
  const [payment, setPayment] = useState<ThanhToanResponse | null>(initialPayment ?? null);
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  /** Khách tự bỏ đơn (để phân biệt với hết hạn) */
  const [cancelledByUser, setCancelledByUser] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState<number | null>(null);
  const { confirm, confirmModal } = useConfirm();

  // Giữ callback mới nhất trong ref để interval không bị tạo lại mỗi lần component cha render
  const onPaidRef = useRef(onPaid);
  const onExpiredRef = useRef(onExpired);
  const onCancelledRef = useRef(onCancelled);
  useEffect(() => {
    onPaidRef.current = onPaid;
    onExpiredRef.current = onExpired;
    onCancelledRef.current = onCancelled;
  }, [onPaid, onExpired, onCancelled]);

  useEffect(() => {
    if (initialPayment || !loai || !doiTuongId) return;
    let alive = true;
    thanhToanService
      .layHoacTaoThanhToan(loai, doiTuongId)
      .then((p) => alive && setPayment(p))
      .catch((e) => alive && setError(getErrorMessage(e)));
    return () => {
      alive = false;
    };
  }, [initialPayment, loai, doiTuongId]);

  const paymentCode = payment?.paymentCode;
  const finished = !!payment && isPaymentSettled(payment);

  // Khách không có tài khoản không có "Đặt chỗ của tôi" — lưu mã để lỡ đóng modal / tab vẫn mở lại đúng QR này
  useEffect(() => {
    if (rememberPending && payment && !isPaymentSettled(payment) && payment.bookingCode) {
      savePendingPayment({
        paymentCode: payment.paymentCode,
        bookingCode: payment.bookingCode,
        loai: payment.scope === 'TOUR_DIRECT' ? 'DAT_TOUR' : 'DAT_PHONG',
        expiresAt: payment.expiresAt,
      });
    }
  }, [payment, rememberPending]);

  // Polling: mỗi 3s đọc trạng thái trong DB (webhook SePay cập nhật DB), mỗi ~15s nhờ backend tự hỏi SePay API
  // (dùng được khi webhook không tới được backend, vd chạy localhost không có ngrok).
  useEffect(() => {
    if (!paymentCode || finished) return;
    let tick = 0;
    const timer = window.setInterval(async () => {
      tick += 1;
      try {
        const latest = tick % SEPAY_PULL_EVERY_N_POLLS === 0
          ? await thanhToanService.kiemTra(paymentCode)
          : await thanhToanService.layTrangThai(paymentCode);
        if (isPaymentSettled(latest)) setPayment(latest);
      } catch {
        // lỗi mạng tạm thời — lần poll sau thử lại
      }
    }, POLL_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [paymentCode, finished]);

  // Báo cho component cha đúng một lần khi trạng thái kết thúc
  useEffect(() => {
    if (!payment || !isPaymentSettled(payment)) return;
    // Đã nhận tiền qua QR hoặc lễ tân đã thu tại quầy (QR bị CANCELLED) -> đều là đơn đã thanh toán
    if (isBookingPaid(payment)) {
      clearPendingPayment();
      onPaidRef.current(payment);
    } else {
      clearPendingPayment();
      if (cancelledByUser && onCancelledRef.current) onCancelledRef.current();
      else onExpiredRef.current?.();
    }
  }, [payment, cancelledByUser]);

  // PAY-14: khách chủ động bỏ đơn chưa thanh toán -> nhả phòng / chỗ tour ngay (đơn đã thanh toán không hủy được)
  const handleCancel = async () => {
    if (!paymentCode) return;
    const ok = await confirm({
      title: 'Bỏ đơn chưa thanh toán?',
      description: `Đơn #${payment?.bookingCode ?? ''} sẽ bị hủy và phòng / chỗ đang giữ được trả lại ngay. Nếu bạn đã chuyển khoản, đừng bỏ đơn — hãy bấm "Tôi đã chuyển khoản".`,
      confirmLabel: 'Bỏ đơn',
      tone: 'danger',
    });
    if (!ok) return;
    setCancelling(true);
    try {
      setCancelledByUser(true);
      const latest = await thanhToanService.huyDonChuaThanhToan(paymentCode);
      setPayment(latest);
    } catch (e) {
      setCancelledByUser(false);
      toast.error(getErrorMessage(e));
      // Có thể tiền vừa về đúng lúc bấm -> lấy lại trạng thái mới nhất
      thanhToanService.layTrangThai(paymentCode).then(setPayment).catch(() => undefined);
    } finally {
      setCancelling(false);
    }
  };

  // Đếm ngược thời gian giữ chỗ (PAY-03)
  const expiresAt = payment?.expiresAt;
  useEffect(() => {
    if (!expiresAt || finished) return;
    const deadline = new Date(expiresAt).getTime();
    const tick = () => setSecondsLeft(Math.max(0, Math.floor((deadline - Date.now()) / 1000)));
    tick();
    const timer = window.setInterval(tick, 1000);
    return () => window.clearInterval(timer);
  }, [expiresAt, finished]);

  const handleCheck = async () => {
    if (!paymentCode) return;
    setChecking(true);
    try {
      const latest = await thanhToanService.kiemTra(paymentCode);
      if (!isPaymentSettled(latest)) {
        toast.info('Chưa nhận được tiền. Ngân hàng có thể chậm vài chục giây, vui lòng thử lại sau.');
      } else {
        setPayment(latest);
      }
    } catch (e) {
      toast.error(getErrorMessage(e));
    } finally {
      window.setTimeout(() => setChecking(false), CHECK_COOLDOWN_MS);
    }
  };

  if (error) return <Alert tone="warning">{error}</Alert>;
  if (!payment) {
    return (
      <p className="flex items-center justify-center gap-2 py-8 text-sm text-ink-400">
        <Loader2 size={16} className="animate-spin" /> Đang tạo mã thanh toán...
      </p>
    );
  }
  if (isBookingPaid(payment)) {
    return (
      <Alert tone="success">
        <span className="flex items-center gap-2"><CheckCircle2 size={16} /> Đã nhận đủ thanh toán.</span>
      </Alert>
    );
  }
  if (isPaymentSettled(payment)) {
    return (
      <Alert tone="warning">
        {cancelledByUser
          ? 'Bạn đã bỏ đơn này — phòng / chỗ đã được trả lại.'
          : 'Đơn đã hết thời gian giữ chỗ và bị hủy tự động. Vui lòng đặt lại.'}
      </Alert>
    );
  }

  const mm = secondsLeft !== null ? String(Math.floor(secondsLeft / 60)).padStart(2, '0') : '--';
  const ss = secondsLeft !== null ? String(secondsLeft % 60).padStart(2, '0') : '--';

  return (
    <div className="space-y-4">
      {confirmModal}
      {payment.testMode && (
        <Alert tone="info">
          Chế độ thử nghiệm: chỉ cần chuyển {payment.amount.toLocaleString('vi-VN')} VNĐ, đơn vẫn được ghi nhận là đã
          thanh toán đủ.
        </Alert>
      )}
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-cream-50 px-4 py-3 text-sm ring-1 ring-cream-200">
        <span className="text-ink-600">
          Mã đơn <b className="font-mono text-navy-900">#{payment.bookingCode}</b>
        </span>
        <span className="flex items-center gap-1.5 font-semibold text-amber-700">
          <Clock size={15} /> Giữ chỗ còn {mm}:{ss}
        </span>
      </div>

      <BankTransferDetails
        amount={payment.amount}
        transferContent={payment.paymentCode}
        qrUrl={payment.qrUrl}
        bank={{ bankName: payment.bankCode, accountNumber: payment.accountNumber, accountHolder: payment.accountHolder }}
        amountLabel={payment.testMode ? 'Số tiền chuyển khoản (thử nghiệm)' : 'Tổng tiền cần thanh toán (100%)'}
      />

      <p className="text-center text-xs text-ink-400">
        Giữ nguyên nội dung chuyển khoản <b className="font-mono text-navy-900">{payment.paymentCode}</b>. Đơn chỉ được
        xác nhận khi nhận đủ số tiền; hệ thống tự cập nhật sau vài giây.
      </p>

      <Button type="button" onClick={handleCheck} loading={checking} disabled={cancelling} className="w-full">
        Tôi đã chuyển khoản
      </Button>
      {/* PAY-14: chỉ áp dụng cho đơn CHƯA thanh toán — đơn đã thanh toán không hủy / hoàn tiền */}
      <button type="button" onClick={handleCancel} disabled={cancelling || checking}
        className="w-full text-center text-xs font-semibold text-ink-400 underline hover:text-red-600 disabled:opacity-50">
        {cancelling ? 'Đang bỏ đơn…' : 'Không muốn thanh toán nữa? Bỏ đơn này và trả lại chỗ'}
      </button>
    </div>
  );
}
