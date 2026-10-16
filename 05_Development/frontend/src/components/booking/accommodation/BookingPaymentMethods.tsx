import { CreditCard, ShieldCheck } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import LegalLink from '@/components/common/LegalLink';
import PATH from '@/configs/path';

interface BookingPaymentMethodsProps {
  paymentMethod: 'ATM' | 'VISA' | 'VNPAY';
  submitting: boolean;
  grandTotal: number;
  onPaymentMethodChange: (method: 'ATM' | 'VISA' | 'VNPAY') => void;
  acceptTerms: boolean;
  acceptPrivacyPolicy: boolean;
  onAcceptTermsChange: (val: boolean) => void;
  onAcceptPrivacyPolicyChange: (val: boolean) => void;
}

/**
 * Section chọn phương thức thanh toán, xác nhận điều khoản và nút thanh toán.
 *
 * @trace UC07
 */
export default function BookingPaymentMethods({
  paymentMethod,
  submitting,
  onPaymentMethodChange,
  acceptTerms,
  acceptPrivacyPolicy,
  onAcceptTermsChange,
  onAcceptPrivacyPolicyChange,
}: BookingPaymentMethodsProps) {
  const canInteract = acceptTerms && acceptPrivacyPolicy;

  return (
    <div className="rounded-xl border border-cream-200 bg-white p-6 shadow-xs">
      <div className="flex items-center justify-between border-b border-cream-200 pb-3">
        <h3 className="text-base font-bold text-ink-900 flex items-center gap-2">
          <CreditCard size={18} className="text-gold-600" /> Phương thức thanh toán
        </h3>
      </div>

      <div className="mt-4 space-y-3">
        {/* Chuyển khoản QR ngân hàng */}
        <label className="flex items-center justify-between rounded-lg border border-cream-200 p-4 cursor-pointer transition hover:border-gold-400">
          <div className="flex items-center gap-3">
            <input
              type="radio"
              name="payment"
              value="VNPAY"
              checked={paymentMethod === 'VNPAY'}
              onChange={() => onPaymentMethodChange('VNPAY')}
              className="text-gold-500 focus:ring-gold-500 accent-gold-500"
            />
            <div>
              <p className="text-sm font-semibold text-ink-800">Chuyển khoản ngân hàng</p>
              <p className="text-xs text-ink-500">Quét mã QR thanh toán giá trị đơn hàng</p>
            </div>
          </div>
          <CreditCard size={24} className="text-gold-600" />
        </label>

        {/* ATM Napas */}
        <label
          onClick={(e) => {
            e.preventDefault();
            toast.info('Phương thức thanh toán đang phát triển!');
          }}
          className="flex items-center justify-between rounded-lg border border-cream-200 p-4 cursor-pointer transition hover:border-gold-400"
        >
          <div className="flex items-center gap-3">
            <input
              type="radio"
              name="payment"
              value="ATM"
              checked={paymentMethod === 'ATM'}
              onChange={() => { }}
              className="text-gold-500 focus:ring-gold-500 accent-gold-500"
            />
            <div>
              <p className="text-sm font-semibold text-ink-800">Thẻ/Tài khoản ngân hàng nội địa</p>
              <p className="text-xs text-ink-500">Thanh toán qua cổng ATM nội địa (NapAS)</p>
            </div>
          </div>
        </label>

        {/* Visa / Master / JCB */}
        <label
          onClick={(e) => {
            e.preventDefault();
            toast.info('Phương thức thanh toán đang phát triển!');
          }}
          className="flex items-center justify-between rounded-lg border border-cream-200 p-4 cursor-pointer transition hover:border-gold-400"
        >
          <div className="flex items-center gap-3">
            <input
              type="radio"
              name="payment"
              value="VISA"
              checked={paymentMethod === 'VISA'}
              onChange={() => { }}
              className="text-gold-500 focus:ring-gold-500 accent-gold-500"
            />
            <div>
              <p className="text-sm font-semibold text-ink-800">Thẻ tín dụng / ghi nợ quốc tế</p>
              <p className="text-xs text-ink-500">Visa, MasterCard, JCB</p>
            </div>
          </div>
        </label>
      </div>

      {/* Điều khoản Bảo vệ dữ liệu cá nhân theo Nghị định 356/2025 */}
      <div className="mt-5 rounded-xl border border-cream-300 bg-cream-50 p-3.5 text-xs text-ink-700">
        <div className="flex items-center gap-2.5">
          <ShieldCheck size={20} className="shrink-0 text-emerald-600" />
          <div>
            <label className="flex items-center gap-2 font-medium cursor-pointer">
              <input
                type="checkbox"
                checked={canInteract}
                onChange={(e) => {
                  const checked = e.target.checked;
                  onAcceptTermsChange(checked);
                  onAcceptPrivacyPolicyChange(checked);
                }}
                className="h-4 w-4 rounded border-cream-300 text-gold-500 focus:ring-gold-500 accent-gold-500 cursor-pointer"
              />
              <span>
                Tôi đã đọc và đồng ý <LegalLink to={PATH.TERMS_OF_USE}>Điều khoản chung</LegalLink> & <LegalLink to={PATH.PRIVACY_POLICY}>Chính sách bảo mật thông tin</LegalLink>.
              </span>
            </label>
          </div>
        </div>
      </div>

      <div className="mt-6">
        <Button
          type="submit"
          loading={submitting}
          disabled={!canInteract || submitting}
          className="w-full bg-gold-500 hover:bg-gold-600 text-white font-bold py-3.5 shadow-md active:scale-95 disabled:opacity-40 disabled:cursor-not-allowed"
        >
          {submitting ? 'Đang tạo đơn & mã thanh toán…' : 'Thanh toán'}
        </Button>
        {!canInteract && (
          <p className="mt-2 text-center text-xs text-ink-400">
            * Vui lòng đồng ý với Điều khoản chung & Chính sách bảo mật để tiếp tục thanh toán.
          </p>
        )}
      </div>
    </div>
  );
}
