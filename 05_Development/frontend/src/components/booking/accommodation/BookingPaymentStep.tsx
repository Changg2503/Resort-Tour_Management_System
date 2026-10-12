import { Link } from 'react-router-dom';
import SepayPaymentPanel from '@/components/payment/SepayPaymentPanel';
import { Alert } from '@/components/common/Feedback';
import PATH from '@/configs/path';
import type { DatPhongResponse, ThanhToanResponse } from '../../../types';

interface BookingPaymentStepProps {
  booking: DatPhongResponse;
  onPaid: (payment: ThanhToanResponse) => void;
  onExpired: () => void;
}

/** Bước thanh toán 100% qua SePay — đơn đã tạo ở trạng thái chờ thanh toán (giữ phòng PAYMENT_HOLD_MINUTES phút). */
export default function BookingPaymentStep({ booking, onPaid, onExpired }: BookingPaymentStepProps) {
  return (
    <div className="mt-3 space-y-4">
      <div>
        <h2 className="text-xl font-bold text-gray-900">Thanh toán đặt phòng</h2>
        <p className="text-sm text-gray-500">
          Quét mã QR bằng ứng dụng ngân hàng để thanh toán 100%. Đặt phòng thành công ngay khi hệ thống nhận đủ tiền.
        </p>
      </div>

      {booking.payment ? (
        <SepayPaymentPanel initialPayment={booking.payment} onPaid={onPaid} onExpired={onExpired} />
      ) : (
        <Alert tone="info">
          Đơn <b>#{booking.bookingCode}</b> đã được tạo. Vui lòng thanh toán tại quầy lễ tân.
        </Alert>
      )}

      <p className="text-center text-xs text-gray-400">
        Lỡ đóng cửa sổ? Vào <Link to={PATH.BOOKING_LOOKUP} className="font-semibold text-emerald-700 underline">Tra cứu đơn</Link>{' '}
        với mã đơn <b>{booking.bookingCode}</b> và email đã nhập để quét QR tiếp.
      </p>
    </div>
  );
}
