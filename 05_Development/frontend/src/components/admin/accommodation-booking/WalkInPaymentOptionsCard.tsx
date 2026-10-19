import { Banknote, QrCode, RefreshCw, Sparkles, Wallet } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import { formatVnd } from '@/lib/format';
import type { DatPhongResponse, SelectedRoomItem } from '@/types';

interface WalkInPaymentOptionsCardProps {
  roomSubtotal: number;
  addonTotal: number;
  discountAmount: number;
  discountPercent: number;
  serviceCharge: number;
  vatAmount: number;
  estimatedTotal: number;
  paymentMethod: 'CASH' | 'VIETQR';
  cashTendered: string;
  cashTenderedNum: number;
  cashChange: number;
  selectedRoomsCount: number;
  nights: number;
  onPaymentMethodChange: (val: 'CASH' | 'VIETQR') => void;
  onCashTenderedChange: (val: string) => void;
  onShowQrModal: () => void;
  editingBooking?: DatPhongResponse | null;
  originalTotal?: number;
  priceDiff?: number;
  selectedRooms?: SelectedRoomItem[];
  checkInDate?: string;
  checkOutDate?: string;
  selectedAddons?: string[];
}

export default function WalkInPaymentOptionsCard({
  roomSubtotal,
  addonTotal,
  discountAmount,
  discountPercent,
  serviceCharge,
  vatAmount,
  estimatedTotal,
  paymentMethod,
  cashTendered,
  cashTenderedNum,
  cashChange,
  selectedRoomsCount,
  nights,
  onPaymentMethodChange,
  onCashTenderedChange,
  onShowQrModal,
  editingBooking,
  originalTotal = 0,
  priceDiff = 0,
  selectedRooms = [],
  checkInDate,
  checkOutDate,
  selectedAddons = [],
}: WalkInPaymentOptionsCardProps) {
  const isEditing = Boolean(editingBooking);
  const targetPaymentAmount = isEditing ? priceDiff : estimatedTotal;

  return (
    <div className="space-y-4">
      {/* BẢNG TÍNH GIÁ TỔNG REAL-TIME HÓA ĐƠN MASTER */}
      <div className="rounded-xl bg-navy-900 p-5 text-white space-y-3">
        <div className="flex justify-between text-xs text-ink-300">
          <span>Tiền phòng gộp ({selectedRoomsCount} phòng × {nights} đêm):</span>
          <span className="font-bold text-white">{formatVnd(roomSubtotal)}</span>
        </div>

        {addonTotal > 0 && (
          <div className="flex justify-between text-xs text-ink-300">
            <span>Gói dịch vụ 5★ đi kèm:</span>
            <span className="font-bold text-emerald-400">+{formatVnd(addonTotal)}</span>
          </div>
        )}

        {discountAmount > 0 && (
          <div className="flex justify-between text-xs text-gold-400">
            <span>Chiết khấu ưu đãi ({discountPercent}%):</span>
            <span className="font-bold">-{formatVnd(discountAmount)}</span>
          </div>
        )}

        <div className="flex justify-between text-xs text-ink-300">
          <span>Phí dịch vụ 5★ (5% SVC):</span>
          <span>+{formatVnd(serviceCharge)}</span>
        </div>

        <div className="flex justify-between text-xs text-ink-300">
          <span>Thuế GTGT (8% VAT):</span>
          <span>+{formatVnd(vatAmount)}</span>
        </div>

        <div className="border-t border-white/20 pt-3 flex items-center justify-between">
          <div>
            <p className="text-xs text-gold-400 uppercase font-bold">Tổng hóa đơn master</p>
            <p className="text-xs text-ink-300">Đã gồm thuế & phí SVC</p>
          </div>
          <span className="font-serif text-2xl font-black text-gold-400">
            {formatVnd(estimatedTotal)}
          </span>
        </div>
      </div>

      {/* BẢNG ĐỐI CHIẾU SONG SONG HÓA ĐƠN BAN ĐẦU ➔ MỚI (SPLIT-VIEW KHI CHỈNH SỬA) */}
      {isEditing && editingBooking && (
        <div className="rounded-2xl border border-amber-300 bg-amber-50/60 p-4 space-y-3.5 text-xs text-navy-900 shadow-sm">
          <div className="flex items-center justify-between border-b border-amber-200 pb-2">
            <span className="font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
              <Sparkles size={16} className="text-amber-600" /> Bảng đối chiếu hóa đơn (Ban đầu ⚡ Cập nhật)
            </span>
            <span className="font-mono bg-amber-200 text-amber-950 px-2 py-0.5 rounded font-bold">
              #{editingBooking.bookingCode}
            </span>
          </div>

          {/* CHIA ĐÔI 2 CỘT SONG SONG */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            {/* CỘT 1: HÓA ĐƠN BAN ĐẦU */}
            <div className="rounded-xl border border-cream-300 bg-white p-3 space-y-1.5 shadow-xs">
              <span className="text-[10px] font-bold uppercase tracking-wider text-ink-400 block border-b border-cream-100 pb-1">
                📜 Hóa đơn ban đầu
              </span>
              <p className="font-bold text-navy-900 text-xs">
                {editingBooking.hangPhongName || 'Phòng ban đầu'}
              </p>
              <p className="text-[11px] text-ink-500">
                {editingBooking.checkInDate} ➔ {editingBooking.checkOutDate}
              </p>
              <div className="border-t border-cream-200 pt-1 flex justify-between font-bold text-navy-900">
                <span>Giá ban đầu (gồm thuế & phí):</span>
                <span>{formatVnd(originalTotal)}</span>
              </div>
            </div>

            {/* CỘT 2: HÓA ĐƠN CẬP NHẬT MỚI */}
            <div className="rounded-xl border border-gold-400 bg-gold-50/70 p-3 space-y-1.5 shadow-xs">
              <span className="text-[10px] font-bold uppercase tracking-wider text-gold-700 block border-b border-gold-200 pb-1">
                📝 Hóa đơn cập nhật mới
              </span>
              <p className="font-bold text-navy-900 text-xs">
                {selectedRooms.map((r) => r.hangPhongName).join(', ') || 'Chưa chọn'}
              </p>
              <p className="text-[11px] text-ink-500">
                {checkInDate} ➔ {checkOutDate} ({nights} đêm)
              </p>
              {selectedAddons.length > 0 && (
                <p className="text-[10px] text-emerald-700 font-semibold truncate">
                  + {selectedAddons.length} Gói dịch vụ 5★
                </p>
              )}
              <div className="border-t border-gold-200 pt-1 flex justify-between font-bold text-gold-900">
                <span>Giá mới:</span>
                <span>{formatVnd(estimatedTotal)}</span>
              </div>
            </div>
          </div>

          {/* KẾT QUẢ CHÊNH LỆCH CHI TIẾT */}
          <div className="rounded-xl bg-white p-3 border border-amber-200 space-y-1.5">
            <div className="flex justify-between items-center text-xs font-bold">
              <span>Phân tích chênh lệch chi phí:</span>
              {priceDiff > 0 ? (
                <span className="text-emerald-700 text-sm font-black bg-emerald-100 px-2.5 py-0.5 rounded border border-emerald-300">
                  + {formatVnd(priceDiff)} (Phụ thu thêm)
                </span>
              ) : priceDiff < 0 ? (
                <span className="text-indigo-700 text-sm font-black bg-indigo-100 px-2.5 py-0.5 rounded border border-indigo-300">
                  - {formatVnd(Math.abs(priceDiff))} (Hoàn lại tiền thừa)
                </span>
              ) : (
                <span className="text-emerald-800 bg-emerald-50 px-2 py-0.5 rounded border border-emerald-200">
                  0 VNĐ (Đổi phòng cùng hạng - Không tốn phí)
                </span>
              )}
            </div>
          </div>
        </div>
      )}

      {/* TÙY CHỌN THANH TOÁN */}
      {isEditing && priceDiff === 0 ? (
        /* TH 1: ĐỔI PHÒNG CÙNG HẠNG -> KHÔNG YÊU CẦU THANH TOÁN */
        <div className="rounded-2xl bg-emerald-50 border border-emerald-300 p-4 text-center space-y-1 text-xs">
          <div className="mx-auto h-9 w-9 rounded-full bg-emerald-100 text-emerald-600 flex items-center justify-center font-bold text-lg">
            ✓
          </div>
          <p className="font-bold text-emerald-950 text-sm">Đổi phòng cùng hạng thành công!</p>
          <p className="text-ink-600 text-[11px]">
            Tổng giá trị hóa đơn giữ nguyên (Chênh lệch: 0 VNĐ). Hệ thống không yêu cầu thanh toán hay hoàn tiền.
          </p>
        </div>
      ) : isEditing && priceDiff < 0 ? (
        /* TH 2: HẠ HẠNG PHÒNG / GIẢM DỊCH VỤ -> XÁC NHẬN HOÀN TIỀN THỪA */
        <div className="rounded-2xl bg-indigo-50 border border-indigo-300 p-4 space-y-2 text-xs">
          <div className="flex items-center gap-2 text-indigo-950 font-bold text-sm border-b border-indigo-200 pb-1.5">
            <RefreshCw size={18} className="text-indigo-600" /> Xác nhận hoàn tiền thừa cho khách
          </div>
          <p className="text-ink-600 leading-relaxed text-[11px]">
            Khách hạ hạng phòng hoặc giảm bớt dịch vụ. Lễ tân thực hiện hoàn lại tiền thừa{' '}
            <strong className="text-indigo-700 text-sm font-black">{formatVnd(Math.abs(priceDiff))}</strong> cho khách.
          </p>
        </div>
      ) : (
        /* TH 3: TẠO ĐƠN MỚI HOẶC PHỤ THU CHÊNH LỆCH */
        <div className="rounded-xl bg-cream-50 p-4 border border-cream-200 space-y-3">
          <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
            <Wallet size={16} className="text-gold-600" />
            {isEditing
              ? `Thanh toán số tiền phụ thu chênh lệch (+${formatVnd(priceDiff)}):`
              : 'Tùy chọn thanh toán tại quầy:'}
          </label>

          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => onPaymentMethodChange('CASH')}
              className={`p-2.5 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${
                paymentMethod === 'CASH'
                  ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                  : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
              }`}
            >
              <Banknote size={18} /> Tiền mặt
            </button>
            <button
              type="button"
              onClick={() => onPaymentMethodChange('VIETQR')}
              className={`p-2.5 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all ${
                paymentMethod === 'VIETQR'
                  ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                  : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
              }`}
            >
              <QrCode size={18} /> VietQR (CK)
            </button>
          </div>

          {/* THANH TOÁN TIỀN MẶT */}
          {paymentMethod === 'CASH' && (
            <div className="space-y-3 pt-2">
              <div>
                <label className="text-[11px] font-semibold text-ink-600 block mb-1">
                  Tiền khách đưa (VNĐ):
                </label>
                <Input
                  type="number"
                  placeholder={`Nhập số tiền (VD: ${targetPaymentAmount})`}
                  value={cashTendered}
                  onChange={(e) => onCashTenderedChange(e.target.value)}
                />
              </div>

              <div className="flex flex-wrap gap-1.5">
                <button
                  type="button"
                  onClick={() => onCashTenderedChange(String(targetPaymentAmount))}
                  className="px-2.5 py-1 bg-white border border-cream-300 rounded-lg text-[11px] font-bold text-navy-900 hover:border-gold-500 transition-colors"
                >
                  {isEditing ? `Thu đủ phụ thu (${formatVnd(priceDiff)})` : `Đủ tiền (${formatVnd(estimatedTotal)})`}
                </button>
                {[500000, 1000000, 2000000, 5000000, 10000000].map((amt) => (
                  <button
                    key={amt}
                    type="button"
                    onClick={() => onCashTenderedChange(String(amt))}
                    className="px-2 py-1 bg-white border border-cream-300 rounded-lg text-[11px] font-semibold text-ink-700 hover:border-gold-500 transition-colors"
                  >
                    {formatVnd(amt)}
                  </button>
                ))}
              </div>

              {cashTenderedNum > 0 && (
                <div
                  className={`p-3 rounded-xl border text-xs font-bold flex items-center justify-between transition-all ${
                    (isEditing ? cashTenderedNum - priceDiff : cashChange) >= 0
                      ? 'bg-emerald-50 border-emerald-300 text-emerald-900'
                      : 'bg-red-50 border-red-300 text-red-900'
                  }`}
                >
                  <span>
                    {(isEditing ? cashTenderedNum - priceDiff : cashChange) >= 0
                      ? 'Tiền thừa trả khách:'
                      : 'Còn thiếu:'}
                  </span>
                  <span className="text-base font-black">
                    {formatVnd(Math.abs(isEditing ? cashTenderedNum - priceDiff : cashChange))}
                  </span>
                </div>
              )}
            </div>
          )}

          {/* THANH TOÁN CHUYỂN KHOẢN VIETQR */}
          {paymentMethod === 'VIETQR' && (
            <div className="p-3 bg-white rounded-xl border border-cream-200 text-xs space-y-2">
              <p className="text-ink-600">
                Tạo mã VietQR động thu tiền {isEditing ? `phụ thu +${formatVnd(priceDiff)}` : `gộp ${formatVnd(estimatedTotal)}`}.
              </p>
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="w-full flex items-center justify-center gap-1.5 text-xs text-navy-900 border-navy-900"
                onClick={onShowQrModal}
              >
                <QrCode size={16} /> Hiển thị mã VietQR ngân hàng
              </Button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
