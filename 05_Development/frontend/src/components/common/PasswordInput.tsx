import { useState } from 'react';
import type { InputHTMLAttributes } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { classNames } from '@/lib/format';
import { ErrorText, Label } from './Field';

/** Cùng style với Input trong Field.tsx, thêm pr-11 chừa chỗ cho nút con mắt. */
const INPUT_CLASS =
  'w-full rounded-xl border border-cream-300 bg-white px-4 py-2.5 pr-11 text-sm text-navy-900 ' +
  'placeholder:text-ink-400/70 transition focus:border-gold-500 focus:outline-none ' +
  'focus:ring-4 focus:ring-gold-500/15 disabled:bg-cream-100 disabled:text-ink-400';

interface PasswordInputProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'type'> {
  label?: string;
  error?: string;
  /** Class cho thẻ bọc — dùng khi field nằm trong lưới và cần col-span riêng. */
  wrapperClassName?: string;
}

/**
 * Ô mật khẩu có nút con mắt ẩn / hiện. Mỗi ô tự giữ trạng thái hiển thị riêng.
 * Nút nằm trong khung input (không căn theo cả khối label + lỗi) nên không bị lệch khi có thông báo lỗi.
 */
export default function PasswordInput({
  label,
  error,
  className,
  wrapperClassName,
  required,
  ...rest
}: PasswordInputProps) {
  const [showPassword, setShowPassword] = useState(false);

  return (
    <div className={wrapperClassName}>
      {label && <Label required={required}>{label}</Label>}
      <div className="relative">
        <input
          {...rest}
          type={showPassword ? 'text' : 'password'}
          className={classNames(
            INPUT_CLASS,
            error && 'border-red-400 focus:border-red-500 focus:ring-red-500/15',
            className,
          )}
        />
        <button
          type="button"
          onClick={() => setShowPassword((show) => !show)}
          className="absolute right-3 top-1/2 -translate-y-1/2 text-ink-400 transition hover:text-navy-900"
          aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
          aria-pressed={showPassword}
        >
          {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
        </button>
      </div>
      <ErrorText>{error}</ErrorText>
    </div>
  );
}
