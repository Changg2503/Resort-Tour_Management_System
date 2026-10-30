import { useEffect, useState } from 'react';
import { Clock, QrCode } from 'lucide-react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import thanhToanService from '@/services/thanhToanService';
import type { ThanhToanResponse } from '@/types';
import SepayPaymentPanel from './SepayPaymentPanel';
import PaymentSuccessModal from './PaymentSuccessModal';
import {
  clearPendingPayment,
  isBookingPaid,
  isPaymentSettled,
  subscribeOpenPendingPayment,
  usePendingPayment,
} from './pendingPayment';

/**
 * Khách (kể cả không có tài khoản) lỡ đóng modal / tab khi chưa thanh toán: thanh nổi ở mọi trang public
 * mở lại đúng QR của đơn cũ — đơn này vẫn đang giữ phòng / chỗ tour tới khi hết hạn, không cần tạo đơn mới.
 */
export default function PendingPaymentBanner() {
  const pending = usePendingPayment();
  const [payment, setPayment] = useState<ThanhToanResponse | null>(null);
  const [open, setOpen] = useState(false);
  const [now, setNow] = useState(() => Date.now());
  /** Đơn vừa thanh toán xong — hiện modal thành công (pending đã bị xóa nên phải giữ riêng) */
  const [paidBooking, setPaidBooking] = useState<{ bookingCode: string | null; loai: 'DAT_PHONG' | 'DAT_TOUR' } | null>(null);

  // Lấy trạng thái thật từ backend: đã thanh toán / đã hết hạn thì xóa nhắc nhở. Kiểm tra lại mỗi khi khách quay
  // lại tab — lễ tân có thể đã thu tiền tại quầy trong lúc tab này bị ẩn (PAY-07).
  const paymentCode = pending?.paymentCode;
  useEffect(() => {
    if (!paymentCode) return;
    let alive = true;
    const revalidate = () => {
      thanhToanService
        .layTrangThai(paymentCode)
        .then((latest) => {
          if (!alive) return;
          if (!isPaymentSettled(latest)) {
            setPayment(latest);
            return;
          }
          clearPendingPayment();
          setOpen(false);
          setPayment(null);
          if (isBookingPaid(latest)) {
            setPaidBooking({ bookingCode: latest.bookingCode, loai: latest.scope === 'TOUR_DIRECT' ? 'DAT_TOUR' : 'DAT_PHONG' });
          }
        })
        .catch(() => alive && clearPendingPayment());
    };
    const onVisibilityChange = () => {
      if (!document.hidden) revalidate();
    };
    revalidate();
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => {
      alive = false;
      document.removeEventListener('visibilitychange', onVisibilityChange);
    };
  }, [paymentCode]);

  // Modal đặt phòng / tour yêu cầu mở lại đơn đang chờ
  useEffect(() => subscribeOpenPendingPayment(() => setOpen(true)), []);

  const expiresAt = payment?.expiresAt ? new Date(payment.expiresAt).getTime() : null;
  useEffect(() => {
    if (!expiresAt) return;
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [expiresAt]);

  const successModal = (
    <PaymentSuccessModal open={!!paidBooking} bookingCode={paidBooking?.bookingCode ?? null} loai={paidBooking?.loai}
      onClose={() => setPaidBooking(null)} />
  );

  const active = !!pending && !!payment && payment.paymentCode === pending.paymentCode;
  if (!active) return successModal;

  const secondsLeft = expiresAt ? Math.max(0, Math.floor((expiresAt - now) / 1000)) : null;
  const mm = secondsLeft !== null ? String(Math.floor(secondsLeft / 60)).padStart(2, '0') : '--';
  const ss = secondsLeft !== null ? String(secondsLeft % 60).padStart(2, '0') : '--';

  return (
    <>
      {successModal}
      {!open && (
        <div className="fixed inset-x-4 bottom-4 z-40 mx-auto flex max-w-lg flex-wrap items-center justify-between gap-3 rounded-2xl bg-navy-700 px-4 py-3 text-sm text-white shadow-xl sm:inset-x-auto sm:right-6">
          <span className="flex items-center gap-2">
            <Clock size={16} className="shrink-0 text-gold-400" />
            <span>
              Đơn <b className="font-mono">#{payment.bookingCode}</b> đang chờ thanh toán · giữ chỗ còn{' '}
              <b>{mm}:{ss}</b>
            </span>
          </span>
          <Button size="sm" onClick={() => setOpen(true)} className="flex items-center gap-1.5">
            <QrCode size={14} /> Thanh toán tiếp
          </Button>
        </div>
      )}

      <Modal open={open} onClose={() => setOpen(false)} size="lg" title={`Thanh toán đơn #${payment.bookingCode}`}
        subtitle="Đơn vẫn đang được giữ">
        <SepayPaymentPanel
          initialPayment={payment}
          onPaid={() => {
            setPaidBooking({ bookingCode: payment.bookingCode, loai: payment.scope === 'TOUR_DIRECT' ? 'DAT_TOUR' : 'DAT_PHONG' });
            setOpen(false);
            setPayment(null);
          }}
          onCancelled={() => {
            toast.success('Đã bỏ đơn — phòng / chỗ đã được trả lại. Bạn có thể đặt lại ngay.');
            setOpen(false);
            setPayment(null);
          }}
          onExpired={() => {
            toast.error('Đơn đã hết thời gian giữ chỗ và bị hủy tự động. Vui lòng đặt lại.');
            setOpen(false);
            setPayment(null);
          }}
        />
      </Modal>
    </>
  );
}
