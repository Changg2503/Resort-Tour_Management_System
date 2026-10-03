import React from 'react';
import { Banknote, QrCode, Wallet } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import { formatVnd } from '@/lib/format';

interface WalkInPaymentOptionsCardProps {
  roomSubtotal?: number;
  addonTotal?: number;
  discountAmount?: number;
  discountPercent?: number;
  serviceCharge?: number;
  vatAmount?: number;
  estimatedTotal: number;
  paymentMethod: 'CASH' | 'VIETQR';
  cashTendered: string;
  cashTenderedNum: number;
  cashChange: number;
  selectedRoomsCount?: number;
  nights?: number;
  onPaymentMethodChange: (val: 'CASH' | 'VIETQR') => void;
  onCashTenderedChange: (val: string) => void;
  onShowQrModal: () => void;
}

export function WalkInPaymentOptionsCard({
  paymentMethod,
  cashTendered,
  cashTenderedNum,
  cashChange,
  estimatedTotal,
  onPaymentMethodChange,
  onCashTenderedChange,
  onShowQrModal,
}: WalkInPaymentOptionsCardProps) {
  return (
    <div className="space-y-4">
      {/* TÙY CHỌN THANH TOÁN TIỀN MẶT / VIETQR */}
      <div className="rounded-xl bg-cream-50 p-4 border border-cream-200 space-y-3">
        <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
          <Wallet size={16} className="text-gold-600" /> Tùy chọn thanh toán tại quầy:
        </label>

        <div className="grid grid-cols-2 gap-3">
          <button
            type="button"
            onClick={() => onPaymentMethodChange('CASH')}
            className={`p-3 rounded-xl border text-xs font-bold flex flex-col items-center gap-1.5 transition-all ${
              paymentMethod === 'CASH'
                ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
            }`}
          >
            <Banknote size={20} /> Tiền mặt
          </button>
          <button
            type="button"
            onClick={() => onPaymentMethodChange('VIETQR')}
            className={`p-3 rounded-xl border text-xs font-bold flex flex-col items-center gap-1.5 transition-all ${
              paymentMethod === 'VIETQR'
                ? 'border-gold-500 bg-gold-500 text-navy-950 shadow-sm'
                : 'border-cream-300 bg-white text-navy-900 hover:bg-cream-100'
            }`}
          >
            <QrCode size={20} /> VietQR (Chuyển khoản)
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
                placeholder={`Nhập số tiền (VD: ${estimatedTotal})`}
                value={cashTendered}
                onChange={(e) => onCashTenderedChange(e.target.value)}
              />
            </div>

            <div className="flex flex-wrap gap-1.5">
              <button
                type="button"
                onClick={() => onCashTenderedChange(String(estimatedTotal))}
                className="px-2.5 py-1 bg-white border border-cream-300 rounded-lg text-[11px] font-bold text-navy-900 hover:border-gold-500 transition-colors"
              >
                Đủ tiền ({formatVnd(estimatedTotal)})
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
                  cashChange >= 0
                    ? 'bg-emerald-50 border-emerald-300 text-emerald-900'
                    : 'bg-red-50 border-red-300 text-red-900'
                }`}
              >
                <span>
                  {cashChange >= 0 ? 'Tiền thừa trả khách:' : 'Còn thiếu:'}
                </span>
                <span className="text-base font-black">
                  {formatVnd(Math.abs(cashChange))}
                </span>
              </div>
            )}
          </div>
        )}

        {/* THANH TOÁN CHUYỂN KHOẢN VIETQR */}
        {paymentMethod === 'VIETQR' && (
          <div className="p-3 bg-white rounded-xl border border-cream-200 text-xs space-y-2">
            <p className="text-ink-600">
              Tạo mã VietQR động thu tiền gộp <strong>{formatVnd(estimatedTotal)}</strong>.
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
    </div>
  );
}

export default WalkInPaymentOptionsCard;
