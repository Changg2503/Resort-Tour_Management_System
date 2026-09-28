import { ArrowLeft, CheckCircle2 } from 'lucide-react';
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
}

export default function BookingDepositStep({
  payload,
  hangPhong,
  onBack,
  onConfirmPaid,
  loading,
}: BookingDepositStepProps) {
  const { depositAmount } = computeBookingEstimate(hangPhong.basePrice, payload.checkInDate, payload.checkOutDate);
  const transferContent = `DAT PHONG ${payload.contactPhone}`;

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
