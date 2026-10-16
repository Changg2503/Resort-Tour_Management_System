import { Link } from 'react-router-dom';
import SepayPaymentPanel from '@/components/payment/SepayPaymentPanel';
import { Alert } from '@/components/common/Feedback';
import PATH from '@/configs/path';
import type { DatPhongResponse, ThanhToanResponse } from '@/types';

interface BookingPaymentStepProps {
  booking: DatPhongResponse;
  onPaid: (payment: ThanhToanResponse) => void;
  onExpired: () => void;
  onCancelled?: () => void;
}

/**
 * Bước thanh toán 100% qua SePay VietQR — hiển thị QR và thông tin tài khoản chuyển khoản.
 *
 * @trace UC07 | PAY-01
 */
export default function BookingPaymentStep({
  booking,
  onPaid,
  onExpired,
  onCancelled,
}: BookingPaymentStepProps) {
  return (
    <div className="mt-1 space-y-4">
      <div>
        <h2 className="text-xl font-bold font-serif text-navy-900 sm:text-2xl">Thanh toán đặt phòng</h2>
        <p className="mt-1 text-xs text-ink-500 sm:text-sm">
          Quét mã QR bằng ứng dụng ngân hàng để thanh toán 100%. Đặt phòng thành công ngay khi hệ thống nhận đủ tiền.
        </p>
      </div>

      {booking.payment ? (
        <SepayPaymentPanel
          initialPayment={booking.payment}
          onPaid={onPaid}
          onExpired={onExpired}
          onCancelled={onCancelled}
        />
      ) : (
        <Alert tone="info">
          Đơn <b>#{booking.bookingCode}</b> đã được tạo. Vui lòng thanh toán tại quầy lễ tân.
        </Alert>
      )}

      <p className="text-center text-xs text-ink-400">
        Lỡ đóng cửa sổ? Vào{' '}
        <Link to={PATH.BOOKING_LOOKUP} className="font-semibold text-gold-700 underline hover:text-gold-800">
          Tra cứu đơn
        </Link>{' '}
        với mã đơn <b>{booking.bookingCode}</b> và email đã nhập để quét QR tiếp.
      </p>
    </div>
  );
}
