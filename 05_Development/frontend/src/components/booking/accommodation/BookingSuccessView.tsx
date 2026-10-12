import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, CheckCircle2, Copy } from 'lucide-react';
import Button from '@/components/common/Button';
import PATH from '@/configs/path';
import type { DatPhongResponse } from '../../../types';

interface BookingSuccessViewProps {
  booking: DatPhongResponse;
  onClose: () => void;
}

const formatVnd = (value: number) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(value);

/** Đặt phòng thành công sau khi thanh toán đủ — mã đơn hiển thị to để khách lưu lại và tra cứu. */
export default function BookingSuccessView({ booking, onClose }: BookingSuccessViewProps) {
  const [copied, setCopied] = useState(false);

  const copyCode = async () => {
    try {
      await navigator.clipboard.writeText(booking.bookingCode);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1500);
    } catch {
      // Clipboard có thể bị chặn — mã vẫn hiển thị để khách tự chép
    }
  };

  return (
    <div className="py-6 text-center">
      <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-emerald-100 text-emerald-600">
        <CheckCircle2 size={40} />
      </div>
      <h2 className="text-2xl font-bold text-gray-900">Đặt phòng thành công!</h2>
      <p className="mt-1 text-sm text-gray-500">Đã nhận đủ thanh toán, đơn của bạn đã được xác nhận.</p>

      <div className="mx-auto mt-4 inline-flex items-center gap-3 rounded-xl border border-emerald-200 bg-emerald-50 px-5 py-3">
        <div className="text-left">
          <p className="text-[11px] font-bold uppercase tracking-wider text-emerald-700">Mã đơn</p>
          <p className="font-mono text-xl font-black text-emerald-900">{booking.bookingCode}</p>
        </div>
        <button type="button" onClick={copyCode} title="Sao chép mã đơn"
          className="rounded-lg border border-emerald-200 bg-white p-2 text-emerald-700 hover:bg-emerald-100">
          {copied ? <Check size={16} /> : <Copy size={16} />}
        </button>
      </div>

      <div className="my-6 rounded-xl border border-gray-100 bg-gray-50 p-4 text-left space-y-2 text-sm">
        <div className="flex justify-between">
          <span className="text-gray-500">Hạng phòng:</span>
          <span className="font-semibold text-gray-900">{booking.hangPhongName}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-500">Họ tên người đặt:</span>
          <span className="font-medium text-gray-900">{booking.contactName}</span>
        </div>
        <div className="flex justify-between">
          <span className="text-gray-500">Thời gian lưu trú:</span>
          <span className="font-medium text-gray-900">
            {booking.checkInDate} đến {booking.checkOutDate}
          </span>
        </div>
        <div className="flex justify-between border-t border-gray-200 pt-2 font-semibold">
          <span className="text-gray-700">Đã thanh toán:</span>
          <span className="text-emerald-700">{formatVnd(booking.estimatedTotal)}</span>
        </div>
      </div>

      <p className="mb-4 rounded-xl border border-sky-200 bg-sky-50 p-3 text-left text-sm text-sky-900">
        Vui lòng lưu lại mã đơn. Có thể xem lại đơn bằng mã đơn và email <b>{booking.contactEmail}</b> tại{' '}
        <Link to={PATH.BOOKING_LOOKUP} onClick={onClose} className="font-semibold underline">
          Tra cứu đơn
        </Link>
        . Vui lòng mang CCCD/Hộ chiếu khi nhận phòng.
      </p>

      <Button onClick={onClose} size="lg" className="w-full">
        Hoàn tất & Đóng
      </Button>
    </div>
  );
}
