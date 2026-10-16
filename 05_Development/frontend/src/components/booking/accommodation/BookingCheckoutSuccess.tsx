import { Link } from 'react-router-dom';
import { Check } from 'lucide-react';
import { RESORT_NAME } from '@/constants/system.constant';
import PATH from '@/configs/path';

interface BookingCheckoutSuccessProps {
  createdBookingCodes: string[];
  email: string;
  isAuthenticated: boolean;
}

/**
 * Giao diện thông báo thành công sau khi hoàn tất đặt phòng & thanh toán 100%.
 */
export default function BookingCheckoutSuccess({
  createdBookingCodes,
  email,
  isAuthenticated,
}: BookingCheckoutSuccessProps) {
  return (
    <div className="container-page py-16">
      <div className="mx-auto max-w-xl rounded-2xl border border-cream-200 bg-white p-8 text-center shadow-lg sm:p-10">
        <div className="mx-auto flex h-20 w-20 items-center justify-center rounded-full bg-emerald-50 text-emerald-600 ring-8 ring-emerald-50/50 shadow-xs mb-4">
          <Check size={40} strokeWidth={2.5} />
        </div>

        <h2 className="text-2xl font-bold font-serif text-ink-900 sm:text-3xl">Đặt phòng thành công!</h2>
        <p className="mt-2 text-sm text-ink-600">
          Cảm ơn bạn đã lựa chọn lưu trú tại <span className="font-semibold text-ink-800">{RESORT_NAME}</span>.
        </p>

        <div className="my-6 rounded-xl border border-gold-200 bg-cream-50/80 p-5 text-left shadow-2xs">
          <p className="text-xs font-bold text-gold-700 uppercase tracking-wider">Mã đơn đặt phòng của bạn:</p>
          <div className="mt-2.5 flex flex-wrap gap-2">
            {createdBookingCodes.map((code) => (
              <span
                key={code}
                className="rounded-md bg-white px-3.5 py-1.5 font-mono text-sm font-bold text-ink-900 border border-gold-300 shadow-2xs"
              >
                {code}
              </span>
            ))}
          </div>
          <p className="mt-3.5 text-xs text-ink-500 leading-relaxed border-t border-cream-200 pt-3">
            Thông tin xác nhận &amp; hóa đơn chi tiết đã được gửi tới email{' '}
            <span className="font-semibold text-ink-800">{email}</span>.
          </p>
        </div>

        <div className="mt-8 flex flex-col sm:flex-row items-center justify-center gap-3">
          {isAuthenticated && (
            <Link
              to={PATH.MY_BOOKINGS}
              className="inline-flex h-12 w-full sm:w-auto min-w-[200px] items-center justify-center rounded-full bg-gold-500 px-6 text-sm font-bold text-white shadow-md transition hover:bg-gold-600 active:scale-95"
            >
              Xem đơn hàng của tôi
            </Link>
          )}
          <Link
            to={PATH.HOME}
            className="inline-flex h-12 w-full sm:w-auto min-w-[160px] items-center justify-center rounded-full border border-ink-300 bg-white px-6 text-sm font-semibold text-ink-700 shadow-2xs transition hover:border-gold-500 hover:text-gold-600 active:scale-95"
          >
            Về trang chủ
          </Link>
        </div>
      </div>
    </div>
  );
}
