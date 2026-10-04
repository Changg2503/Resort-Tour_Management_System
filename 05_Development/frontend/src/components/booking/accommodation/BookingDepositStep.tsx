import { Link } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, LogIn, Store } from 'lucide-react';
import Button from '@/components/common/Button';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { computeBookingEstimate } from '../../../utils/bookingEstimate';
import type { DatPhongCreateRequest, HangPhongResponse } from '../../../types';

interface BookingDepositStepProps {
  payload: DatPhongCreateRequest;
  hangPhong: HangPhongResponse;
  onBack: () => void;
  onConfirmPaid: () => void;
  loading: boolean;
  /** W2-m3: true khi khách chưa đăng nhập -> không hiển thị thanh toán cọc online. */
  guestCheckout?: boolean;
}

export default function BookingDepositStep({
  payload,
  hangPhong,
  onBack,
  onConfirmPaid,
  loading,
  guestCheckout = false,
}: BookingDepositStepProps) {
  const { depositAmount } = computeBookingEstimate(hangPhong.basePrice, payload.checkInDate, payload.checkOutDate);
  const transferContent = `DAT PHONG ${payload.contactPhone}`;

  // W2-m3: khách vãng lai — không có nút thanh toán cọc, chỉ hướng dẫn đăng nhập hoặc thanh toán tại quầy
  if (guestCheckout) {
    const depositText = Math.round(depositAmount).toLocaleString('vi-VN');
    return (
      <div className="mt-3 space-y-4">
        <div>
          <h2 className="text-xl font-bold text-gray-900">Tiền cọc giữ phòng</h2>
          <p className="text-sm text-gray-500">Bạn đang đặt phòng khi chưa đăng nhập.</p>
        </div>

        <div className="rounded-xl border border-amber-200 bg-amber-50/60 p-3 text-center">
          <p className="text-xs text-amber-800">Tiền cọc dự kiến</p>
          <p className="text-2xl font-black text-amber-700">{depositText} VNĐ</p>
        </div>

        <div className="space-y-3 rounded-xl border border-gray-200 p-4 text-sm text-gray-700">
          <p className="font-semibold text-gray-900">Đăng nhập để thanh toán cọc online hoặc thanh toán tại quầy.</p>
          <ul className="space-y-2">
            <li className="flex items-start gap-2">
              <LogIn size={16} className="mt-0.5 shrink-0 text-emerald-600" />
              <span>
                <Link to="/login" className="font-semibold text-emerald-700 underline">
                  Đăng nhập
                </Link>{' '}
                (hoặc tạo tài khoản) rồi đặt lại để thanh toán cọc online và theo dõi đơn trong "Đặt chỗ của tôi".
              </span>
            </li>
            <li className="flex items-start gap-2">
              <Store size={16} className="mt-0.5 shrink-0 text-emerald-600" />
              <span>
                Hoặc gửi yêu cầu đặt phòng ngay: đơn ở trạng thái <b>Chờ xác nhận</b>, lễ tân sẽ liên hệ qua số điện
                thoại bạn cung cấp; tiền cọc thanh toán tại quầy.
              </span>
            </li>
          </ul>
        </div>

        <div className="pt-2 flex justify-between gap-3">
          <Button type="button" variant="outline" onClick={onBack} disabled={loading} className="flex items-center gap-1.5">
            <ArrowLeft size={16} /> Quay lại
          </Button>
          <Button type="button" onClick={onConfirmPaid} loading={loading} className="flex items-center gap-1.5">
            <Store size={16} /> Gửi đặt phòng, thanh toán tại quầy
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="mt-3 space-y-4">
      <div>
        <h2 className="text-xl font-bold text-gray-900">Thanh toán tiền cọc</h2>
        <p className="text-sm text-gray-500">
          Vui lòng chuyển khoản số tiền cọc bên dưới để giữ phòng.
        </p>
      </div>

      <BankTransferDetails amount={depositAmount} transferContent={transferContent} />

      <div className="pt-2 flex justify-between gap-3">
        <Button type="button" variant="outline" onClick={onBack} disabled={loading} className="flex items-center gap-1.5">
          <ArrowLeft size={16} /> Quay lại
        </Button>
        <Button
          type="button"
          onClick={onConfirmPaid}
          loading={loading}
          className="flex items-center gap-1.5 bg-emerald-600 hover:bg-emerald-700"
        >
          <CheckCircle2 size={16} /> Thanh toán đã hoàn tất
        </Button>
      </div>
    </div>
  );
}
