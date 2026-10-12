import { Link } from 'react-router-dom';
import { CheckCircle2 } from 'lucide-react';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import PATH from '@/configs/path';

interface Props {
  open: boolean;
  bookingCode: string | null;
  /** DAT_PHONG | DAT_TOUR — chỉ để chọn câu chữ */
  loai?: 'DAT_PHONG' | 'DAT_TOUR';
  onClose: () => void;
}

/**
 * Thông báo thanh toán thành công (dùng khi khách thanh toán tiếp đơn từ thanh nhắc nhở, "Đặt chỗ của tôi"
 * hoặc trang Tra cứu đơn) — cùng kiểu với màn hình đặt tour thành công.
 */
export default function PaymentSuccessModal({ open, bookingCode, loai = 'DAT_PHONG', onClose }: Props) {
  const isTour = loai === 'DAT_TOUR';
  return (
    <Modal open={open} onClose={onClose} size="md" title={isTour ? 'Đặt tour thành công' : 'Đặt phòng thành công'}
      footer={<Button onClick={onClose}>Hoàn tất</Button>}>
      <div className="space-y-4 text-center">
        <CheckCircle2 size={44} className="mx-auto text-emerald-600" />
        <div className="rounded-2xl bg-amber-50 p-6 ring-1 ring-amber-200">
          <p className="text-xs font-bold uppercase tracking-wider text-amber-700">{isTour ? 'Mã booking' : 'Mã đơn'}</p>
          <p className="mt-2 font-mono text-xl font-black text-navy-900">{bookingCode}</p>
          <p className="mt-3 text-sm leading-relaxed text-amber-900">
            {isTour
              ? 'Đã nhận đủ thanh toán. Booking đã được xác nhận và phát vé QR — vui lòng lưu lại mã booking.'
              : 'Đã nhận đủ thanh toán. Đơn đặt phòng đã được xác nhận — vui lòng lưu lại mã đơn và mang CCCD/Hộ chiếu khi nhận phòng.'}
          </p>
        </div>
        <p className="text-sm text-ink-400">
          Xem lại đơn tại{' '}
          <Link to={PATH.BOOKING_LOOKUP} onClick={onClose} className="font-semibold text-gold-700 underline">Tra cứu đơn</Link>.
        </p>
      </div>
    </Modal>
  );
}
