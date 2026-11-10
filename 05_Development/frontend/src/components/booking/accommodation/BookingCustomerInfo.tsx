import { useState } from 'react';
import { User } from 'lucide-react';
import { Input, Textarea } from '@/components/common/Field';

/** Khớp @Size(max = 500) của DatPhongCreateRequest.specialRequest / cột dat_phong.special_request */
export const SPECIAL_REQUEST_MAX_LENGTH = 500;

interface BookingCustomerInfoProps {
  fullName: string;
  email: string;
  confirmEmail: string;
  phone?: string;
  isGuestStaying: boolean;
  onFullNameChange: (val: string) => void;
  onEmailChange: (val: string) => void;
  onConfirmEmailChange: (val: string) => void;
  onPhoneChange?: (val: string) => void;
  onIsGuestStayingChange: (val: boolean) => void;
  confirmEmailError?: string;
  specialRequest: string;
  onSpecialRequestChange: (val: string) => void;
}

/**
 * Section thông tin khách hàng người đặt chỗ.
 *
 * @trace UC07
 */
export default function BookingCustomerInfo({
  fullName,
  email,
  confirmEmail,
  phone = '',
  isGuestStaying,
  onFullNameChange,
  onEmailChange,
  onConfirmEmailChange,
  onPhoneChange,
  onIsGuestStayingChange,
  confirmEmailError: externalError,
  specialRequest,
  onSpecialRequestChange,
}: BookingCustomerInfoProps) {
  const [touched, setTouched] = useState(false);

  const isMismatch = Boolean(
    confirmEmail && email && confirmEmail.trim().toLowerCase() !== email.trim().toLowerCase()
  );

  const errorText =
    externalError ||
    (touched && isMismatch
      ? 'Email chưa trùng khớp'
      : confirmEmail.length >= email.length && isMismatch && email.length > 0
        ? 'Email chưa trùng khớp'
        : '');

  return (
    <div className="rounded-xl border border-cream-200 bg-white p-6 shadow-xs">
      <div className="flex items-center justify-between border-b border-cream-200 pb-3">
        <h3 className="text-base font-bold text-ink-900 flex items-center gap-2">
          <User size={18} className="text-gold-600" /> Thông tin người đặt chỗ
        </h3>
        <span className="text-xs text-ink-400 italic"></span>
      </div>

      <div className="mt-5 space-y-4">
        {/* Họ và tên & Số điện thoại */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Họ và tên"
            placeholder="Ví dụ: Nguyễn Văn A"
            value={fullName}
            onChange={(e) => onFullNameChange(e.target.value)}
            required
          />

          <Input
            label="Số điện thoại"
            type="tel"
            placeholder="0912345678"
            value={phone}
            onChange={(e) => onPhoneChange?.(e.target.value)}
          />
        </div>

        {/* Email & Xác nhận email */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Email"
            type="email"
            placeholder="example@gmail.com"
            value={email}
            onChange={(e) => onEmailChange(e.target.value)}
            required
          />

          <Input
            label="Xác nhận email"
            type="email"
            placeholder="example@gmail.com"
            value={confirmEmail}
            onChange={(e) => {
              onConfirmEmailChange(e.target.value);
            }}
            onBlur={() => {
              if (confirmEmail.trim()) {
                setTouched(true);
              }
            }}
            error={errorText}
            required
          />
        </div>

        {/* Yêu cầu đặc biệt -> dat_phong.special_request */}
        <div>
          <Textarea
            label="Yêu cầu đặc biệt (không bắt buộc)"
            placeholder="Ví dụ: phòng tầng cao, cần nôi em bé, nhận phòng sớm..."
            rows={3}
            maxLength={SPECIAL_REQUEST_MAX_LENGTH}
            value={specialRequest}
            onChange={(e) => onSpecialRequestChange(e.target.value)}
          />
          <p className="mt-1 text-right text-xs text-ink-400">
            {specialRequest.length}/{SPECIAL_REQUEST_MAX_LENGTH} · Resort sẽ cố gắng đáp ứng, tùy tình trạng phòng thực tế
          </p>
        </div>

        {/* Checkbox: Tôi là khách lưu trú */}
        <label className="flex items-center gap-2.5 text-xs font-medium text-ink-800 cursor-pointer pt-1">
          <input
            type="checkbox"
            checked={isGuestStaying}
            onChange={(e) => onIsGuestStayingChange(e.target.checked)}
            className="h-4 w-4 rounded border-cream-300 text-gold-500 focus:ring-gold-500 accent-gold-500"
          />
          <span>Tôi là khách lưu trú trực tiếp</span>
        </label>
      </div>
    </div>
  );
}
