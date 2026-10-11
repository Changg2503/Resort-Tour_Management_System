import { useState } from 'react';
import type { FormEvent, ReactNode } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Search, Ticket } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import { Alert } from '@/components/common/Feedback';
import { Input } from '@/components/common/Field';
import SepayPaymentPanel from '@/components/payment/SepayPaymentPanel';
import PaymentSuccessModal from '@/components/payment/PaymentSuccessModal';
import { readPendingPayment } from '@/components/payment/pendingPayment';
import thanhToanService from '@/services/thanhToanService';
import { getErrorMessage } from '@/services/http';
import { formatDate, formatVnd } from '@/lib/format';
import type { ThanhToanResponse, TraCuuDonResponse } from '@/types';

const STATUS_LABEL: Record<string, { text: string; tone: 'gold' | 'blue' | 'green' | 'slate' | 'red' }> = {
  PENDING: { text: 'Chờ thanh toán', tone: 'gold' },
  CONFIRMED: { text: 'Đã xác nhận', tone: 'blue' },
  CHECKED_IN: { text: 'Đang lưu trú', tone: 'green' },
  CHECKED_OUT: { text: 'Đã hoàn thành', tone: 'slate' },
  COMPLETED: { text: 'Đã hoàn thành', tone: 'slate' },
  CANCELLED: { text: 'Đã hủy (quá hạn thanh toán)', tone: 'red' },
  NO_SHOW: { text: 'Vắng mặt', tone: 'slate' },
};

/**
 * PAY-10: khách (kể cả không có tài khoản) tra cứu đơn phòng / tour bằng mã đơn + email đã đặt.
 * Đơn còn chờ thanh toán thì quét QR tiếp ngay tại trang này.
 */
export default function BookingLookup() {
  const [searchParams] = useSearchParams();
  const [bookingCode, setBookingCode] = useState(() => searchParams.get('code') ?? readPendingPayment()?.bookingCode ?? '');
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<TraCuuDonResponse | null>(null);
  const [payment, setPayment] = useState<ThanhToanResponse | null>(null);
  /** Mã đơn vừa thanh toán xong — hiện modal thông báo thành công */
  const [paidCode, setPaidCode] = useState<string | null>(null);

  const lookup = async (code = bookingCode, mail = email) => {
    setLoading(true);
    setResult(null);
    setPayment(null);
    try {
      const data = await thanhToanService.traCuuDon({ bookingCode: code.trim(), email: mail.trim() });
      setResult(data);
      if (data.status === 'PENDING' && data.paymentCode) {
        setPayment(await thanhToanService.layTrangThai(data.paymentCode));
      }
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!bookingCode.trim() || !email.trim()) {
      toast.error('Vui lòng nhập mã đơn và email đã dùng khi đặt');
      return;
    }
    lookup();
  };

  const status = result ? STATUS_LABEL[result.status] ?? { text: result.status, tone: 'slate' as const } : null;

  return (
    <div className="container-page min-h-[70vh] py-10">
      <PaymentSuccessModal open={!!paidCode} bookingCode={paidCode}
        loai={result?.loaiDon === 'TOUR' ? 'DAT_TOUR' : 'DAT_PHONG'} onClose={() => setPaidCode(null)} />
      <div className="mx-auto max-w-2xl space-y-6">
        <div>
          <h1 className="text-3xl font-black text-navy-900">Tra cứu đơn</h1>
          <p className="mt-2 text-sm text-ink-600">
            Nhập mã đơn (hiển thị khi đặt xong) và email đã dùng khi đặt.
          </p>
        </div>

        <form onSubmit={handleSubmit} className="grid gap-4 rounded-2xl border border-cream-200 bg-white p-5 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
          <Input label="Mã đơn" required placeholder="BK-20261011-AB12CD" value={bookingCode}
            onChange={(e) => setBookingCode(e.target.value)} />
          <Input label="Email đặt đơn" required type="email" autoComplete="email" placeholder="example@gmail.com"
            value={email} onChange={(e) => setEmail(e.target.value)} />
          <Button type="submit" loading={loading} className="flex items-center justify-center gap-1.5">
            <Search size={16} /> Tra cứu
          </Button>
        </form>

        {result && status && (
          <div className="space-y-4 rounded-2xl border border-cream-200 bg-white p-5">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-cream-100 pb-3">
              <span className="font-mono text-lg font-black text-navy-900">#{result.bookingCode}</span>
              <Badge tone={status.tone}>{status.text}</Badge>
            </div>

            <dl className="space-y-2 text-sm">
              <Row label={result.loaiDon === 'PHONG' ? 'Hạng phòng' : 'Tour'}>{result.tenDichVu}</Row>
              {result.loaiDon === 'PHONG' ? (
                <Row label="Lưu trú">{formatDate(result.ngayBatDau)} → {formatDate(result.ngayKetThuc)}</Row>
              ) : (
                <Row label="Khởi hành">{formatDate(result.ngayBatDau)} {result.gioKhoiHanh?.slice(0, 5)}</Row>
              )}
              <Row label="Số khách">{result.soKhach}</Row>
              <Row label="Người đặt">{result.contactNameMasked} · {result.contactPhoneMasked}</Row>
              <Row label="Tổng tiền">{formatVnd(result.tongTien)}</Row>
              <Row label="Đã thanh toán"><span className="text-emerald-700">{formatVnd(result.daThanhToan)}</span></Row>
            </dl>

            {result.qrTicketCode && (
              <Alert tone="success">
                <span className="flex items-center gap-2"><Ticket size={16} /> Mã vé: <b className="font-mono">{result.qrTicketCode}</b></span>
              </Alert>
            )}

            {payment && payment.status === 'INITIATED' && (
              <div className="border-t border-cream-100 pt-4">
                <p className="mb-3 text-sm font-semibold text-navy-900">Đơn đang chờ thanh toán — quét QR để hoàn tất:</p>
                <SepayPaymentPanel
                  initialPayment={payment}
                  onPaid={() => {
                    setPaidCode(result.bookingCode);
                    lookup(result.bookingCode, email);
                  }}
                  onExpired={() => lookup(result.bookingCode, email)}
                  onCancelled={() => {
                    toast.success('Đã bỏ đơn — chỗ đã được trả lại.');
                    lookup(result.bookingCode, email);
                  }}
                />
              </div>
            )}

            <p className="text-xs text-ink-400">
              Đơn đã thanh toán không hỗ trợ hủy hoặc đổi. Cần hỗ trợ, vui lòng liên hệ lễ tân kèm mã đơn.
            </p>
          </div>
        )}
      </div>
    </div>
  );
}

function Row({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex justify-between gap-4">
      <dt className="text-ink-400">{label}</dt>
      <dd className="text-right font-semibold text-navy-900">{children}</dd>
    </div>
  );
}
