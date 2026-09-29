import { useState } from 'react';
import { Receipt, LogOut, X, BedDouble, Compass, UtensilsCrossed } from 'lucide-react';
import Button from '@/components/common/Button';
import type { DatPhongResponse } from '../../../types';
import { Dialog, DialogContent } from '../../ui/dialog';

interface CheckOutInvoiceModalProps {
  booking: DatPhongResponse;
  onClose: () => void;
  onConfirm: () => void;
  loading?: boolean;
}

const formatVnd = (v: number) => `${v.toLocaleString('vi-VN')} VNĐ`;

/**
 * Base tạm thời cho "hóa đơn tổng" lúc check-out - hiện tại hệ thống mới chỉ có dịch vụ Phòng
 * (dat_phong/chi_tiet_dat_phong). Các dòng Tour / Đồ ăn để sẵn vị trí, sẽ nối vào dữ liệu thật
 * khi Module 5 (so_khach/giao_dich_so_khach/hoa_don) được triển khai.
 */
export default function CheckOutInvoiceModal({ booking, onClose, onConfirm, loading }: CheckOutInvoiceModalProps) {
  const total = booking.estimatedTotal || 0;
  const deposit = booking.depositAmount || 0;
  const remaining = Math.max(0, total - deposit);
  const [paymentConfirmed, setPaymentConfirmed] = useState(remaining <= 0);

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-lg overflow-hidden border border-gray-100 p-0">
        <div className="flex items-center justify-between px-6 py-4 bg-gray-900 text-white">
          <h3 className="text-lg font-bold flex items-center gap-2">
            <Receipt size={20} className="text-gold-400" /> Hóa đơn tổng kết Check-out
          </h3>
          <button onClick={onClose} className="p-1 text-gray-400 hover:text-white rounded-lg">
            <X size={20} />
          </button>
        </div>

        <div className="p-6 space-y-4">
          <div className="bg-gray-50 p-3 rounded-xl border border-gray-100 text-xs text-gray-600">
            Mã đơn: <span className="font-bold font-mono text-gray-900">#{booking.bookingCode}</span> · Khách:{' '}
            <span className="font-bold text-gray-900">{booking.contactName}</span>
          </div>

          {/* Dòng dịch vụ */}
          <div className="rounded-xl border border-gray-200 divide-y divide-gray-100 text-sm">
            <div className="flex items-center justify-between px-4 py-3">
              <span className="flex items-center gap-2 text-gray-700">
                <BedDouble size={15} className="text-emerald-600" /> Phòng ({booking.hangPhongName || '—'})
              </span>
              <span className="font-semibold text-gray-900">{formatVnd(total)}</span>
            </div>
            <div className="flex items-center justify-between px-4 py-3 text-gray-400">
              <span className="flex items-center gap-2">
                <Compass size={15} /> Tour
              </span>
              <span className="text-xs italic">Chưa triển khai</span>
            </div>
            <div className="flex items-center justify-between px-4 py-3 text-gray-400">
              <span className="flex items-center gap-2">
                <UtensilsCrossed size={15} /> Đồ ăn / Nhà hàng
              </span>
              <span className="text-xs italic">Chưa triển khai</span>
            </div>
          </div>

          {/* Tổng kết */}
          <div className="rounded-xl border border-amber-200/60 bg-amber-50/50 p-4 space-y-2 text-sm">
            <div className="flex justify-between text-gray-600">
              <span>Tổng cộng dịch vụ:</span>
              <span className="font-semibold text-gray-900">{formatVnd(total)}</span>
            </div>
            <div className="flex justify-between text-gray-600">
              <span>Đã thanh toán (cọc):</span>
              <span className="font-semibold text-emerald-700">- {formatVnd(deposit)}</span>
            </div>
            <div className="flex justify-between border-t border-amber-200/60 pt-2 text-base font-bold text-amber-800">
              <span>Còn lại phải thu:</span>
              <span>{formatVnd(remaining)}</span>
            </div>
          </div>

          {remaining > 0 && (
            <label className="flex items-start gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50/60 p-3 text-xs text-emerald-900 cursor-pointer">
              <input
                type="checkbox"
                checked={paymentConfirmed}
                onChange={(e) => setPaymentConfirmed(e.target.checked)}
                className="mt-0.5 h-4 w-4 rounded border-emerald-300 text-emerald-600 focus:ring-emerald-500"
              />
              <span>
                Tôi xác nhận đã thu đủ <span className="font-bold">{formatVnd(remaining)}</span> còn lại từ khách
                trước khi check-out.
              </span>
            </label>
          )}

          <div className="flex justify-end gap-3 pt-1">
            <Button variant="outline" onClick={onClose}>
              Hủy
            </Button>
            <Button
              onClick={onConfirm}
              disabled={!paymentConfirmed}
              loading={loading}
              className="bg-purple-600 hover:bg-purple-700 text-white flex items-center gap-1.5"
            >
              <LogOut size={16} /> Xác nhận Check-out
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
