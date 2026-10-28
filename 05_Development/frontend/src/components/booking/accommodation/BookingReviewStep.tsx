import { ArrowLeft, CreditCard } from 'lucide-react';
import Button from '@/components/common/Button';
import { computeBookingEstimate } from '../../../utils/bookingEstimate';
import { PAYMENT_HOLD_MINUTES } from '@/constants/datPhong.constant';
import type { DatPhongCreateRequest, HangPhongResponse } from '../../../types';

interface BookingReviewStepProps {
  payload: DatPhongCreateRequest;
  hangPhong?: HangPhongResponse;
  hangPhongName?: string;
  totalPerNight?: number;
  totalAmount?: number;
  nightsCount?: number;
  onBack: () => void;
  onProceedToPayment: () => void;
  /** Đang tạo đơn + mã thanh toán ở backend */
  loading?: boolean;
}

const formatCurrency = (value: number) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(value);

export default function BookingReviewStep({
  payload,
  hangPhong,
  hangPhongName,
  totalPerNight,
  totalAmount,
  nightsCount,
  onBack,
  onProceedToPayment,
  loading = false,
}: BookingReviewStepProps) {
  const vatRate = hangPhong?.vatRate != null ? Number(hangPhong.vatRate) : 8;
  const estimate = hangPhong
    ? computeBookingEstimate(hangPhong.basePrice, payload.checkInDate, payload.checkOutDate, vatRate)
    : {
      nights: nightsCount || 1,
      roomSubtotal: totalAmount || 0,
      vatAmount: Math.round((totalAmount || 0) * (vatRate / 100)),
      estimatedTotal: Math.round((totalAmount || 0) * (1 + vatRate / 100)),
    };

  const nights = nightsCount ?? estimate.nights;
  const estimatedTotal = totalAmount ?? estimate.estimatedTotal;
  const pricePerNight = totalPerNight ?? (hangPhong ? hangPhong.basePrice : Math.round(estimatedTotal / nights));
  const displayHangPhongName = hangPhongName || hangPhong?.name || 'Phòng nghỉ dưỡng';

  return (
    <div className="mt-3 space-y-4">
      <div>
        <h2 className="text-xl font-bold text-gray-900">Xác nhận thông tin đặt phòng</h2>
        <p className="text-sm text-gray-500">Vui lòng kiểm tra lại thông tin trước khi thanh toán.</p>
      </div>

      <div className="rounded-xl border border-gray-100 bg-gray-50 p-4 space-y-2 text-sm">
        <h3 className="text-xs font-bold uppercase tracking-wider text-gray-500">Thông tin người đặt</h3>
        <div className="flex justify-between">
          <span className="text-gray-500">Họ và tên:</span>
          <span className="font-semibold text-gray-900">{payload.contactName}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-500">Số điện thoại:</span>
          <span className="font-semibold text-gray-900">{payload.contactPhone}</span>
        </div>
        <div className="flex justify-between gap-4">
          <span className="text-gray-500">Email liên hệ:</span>
          <span className="font-semibold text-gray-900 break-all text-right">{payload.contactEmail}</span>
        </div>
        {/* <p className="text-xs text-amber-700">Kiểm tra kỹ email — mã đơn và xác nhận thanh toán sẽ được gửi về địa chỉ này.</p> */}
      </div>

      <div className="rounded-xl border border-gray-100 bg-gray-50 p-4 space-y-2 text-sm">
        <h3 className="text-xs font-bold uppercase tracking-wider text-gray-500">Dịch vụ đã chọn</h3>
        <div className="flex justify-between">
          <span className="text-gray-500">Hạng phòng:</span>
          <span className="font-semibold text-gray-900">{displayHangPhongName}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-500">Thời gian lưu trú:</span>
          <span className="font-semibold text-gray-900">
            {payload.checkInDate} → {payload.checkOutDate} ({nights} đêm)
          </span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-500">Số khách:</span>
          <span className="font-semibold text-gray-900">
            {payload.numAdults} người lớn{payload.numChildren ? `, ${payload.numChildren} trẻ em` : ''}
          </span>
        </div>
        {payload.specialRequest && (
          <div className="flex justify-between gap-4">
            <span className="text-gray-500 shrink-0">Ghi chú:</span>
            <span className="font-semibold text-gray-900 text-right">{payload.specialRequest}</span>
          </div>
        )}
      </div>

      <div className="rounded-xl border border-emerald-200 bg-emerald-50/70 p-4 space-y-2 text-sm">
        <div className="flex justify-between">
          <span className="text-gray-600">Giá phòng / đêm:</span>
          <span className="font-semibold text-gray-900">{formatCurrency(pricePerNight)}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-600">Số đêm:</span>
          <span className="font-semibold text-gray-900">{nights}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-600">Tiền phòng (tạm tính):</span>
          <span className="font-semibold text-gray-900">{formatCurrency(estimate.roomSubtotal)}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-600">Thuế VAT ({vatRate}%):</span>
          <span className="font-semibold text-gray-900">{formatCurrency(estimate.vatAmount)}</span>
        </div>
        <div className="flex justify-between border-t border-emerald-200 pt-2 font-bold">
          <span className="text-emerald-800">Tổng thanh toán:</span>
          <span className="text-emerald-800">{formatCurrency(estimatedTotal)}</span>
        </div>
      </div>

      <p className="text-xs text-gray-500">
        Bấm <b>Thanh toán</b> để giữ phòng trong {PAYMENT_HOLD_MINUTES} phút và nhận mã QR chuyển khoản. Đơn chỉ được xác nhận khi đã
        thanh toán đủ 100%.
      </p>

      <div className="pt-2 flex justify-between gap-3">
        <Button type="button" variant="outline" onClick={onBack} disabled={loading} className="flex items-center gap-1.5">
          <ArrowLeft size={16} /> Quay lại
        </Button>
        <Button
          type="button"
          onClick={onProceedToPayment}
          loading={loading}
          className="flex items-center gap-1.5 bg-gold-500 hover:bg-gold-600 text-white font-bold px-5"
        >
          <CreditCard size={16} /> Thanh toán
        </Button>
      </div>
    </div>
  );
}
