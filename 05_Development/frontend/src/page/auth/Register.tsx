import { useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { useAuth } from '../../context/useAuth';
import { authService } from '../../services/authService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import Button from '@/components/common/Button';
import { ErrorText, Input } from '@/components/common/Field';
import AuthShell from '../../components/layout/AuthShell';
import PATH from '@/configs/path';
import { RESORT_NAME } from '@/constants/system.constant';
import {
  validateRegisterForm,
  type RegisterFormErrors,
  type RegisterFormValues,
} from '@/validations/auth.validation';
import { Eye, EyeOff, MailCheck } from 'lucide-react';
import LegalLink from '@/components/common/LegalLink';
import type { RegisterResponse } from '@/types';

type ConsentField = 'acceptTerms' | 'acceptPrivacyPolicy';
type TextField = Exclude<keyof RegisterFormValues, ConsentField>;

const EMPTY: RegisterFormValues = {
  fullName: '',
  email: '',
  phone: '',
  password: '',
  confirmPassword: '',
  acceptTerms: false,
  acceptPrivacyPolicy: false,
};

export default function Register() {
  const { register } = useAuth();

  const [values, setValues] = useState<RegisterFormValues>(EMPTY);
  const [errors, setErrors] = useState<RegisterFormErrors>({});
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<{ email: string; data: RegisterResponse } | null>(null);
  const [resending, setResending] = useState(false);
  const [showPassword, setShowPassword] = useState(false);

  const onChange = (key: TextField) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setValues((v) => ({ ...v, [key]: e.target.value }));
    setErrors((s) => ({ ...s, [key]: '' }));
  };

  const onToggle = (key: ConsentField) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setValues((v) => ({ ...v, [key]: e.target.checked }));
    setErrors((s) => ({ ...s, [key]: '' }));
  };

  const onShowPassword = () => {
    setShowPassword((show) => !show);
  }

  const consented = values.acceptTerms && values.acceptPrivacyPolicy;

  const onSubmit = async (ev: React.FormEvent) => {
    ev.preventDefault();

    const next = validateRegisterForm(values);
    if (Object.keys(next).length) {
      setErrors(next);
      return;
    }

    setLoading(true);
    try {
      const email = values.email.trim();
      const data = await register({
        email,
        password: values.password,
        fullName: values.fullName.trim(),
        phone: values.phone.trim() || undefined,
        acceptTerms: values.acceptTerms,
        acceptPrivacyPolicy: values.acceptPrivacyPolicy,
      });
      // BR-BIZ-04: không đăng nhập luôn — hiển thị màn hình "kiểm tra email"
      setResult({ email, data });
      setValues(EMPTY);
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const onResend = async () => {
    if (!result) return;
    setResending(true);
    try {
      const res = await authService.resendVerification(result.email);
      toast.success(res.message);
      if (res.devVerificationLink) {
        setResult({ ...result, data: { ...result.data, devVerificationLink: res.devVerificationLink } });
      }
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setResending(false);
    }
  };

  if (result) {
    return (
      <AuthShell
        title="Kiểm tra email của bạn"
        footer={
          <>
            Đã xác thực?{' '}
            <Link to={PATH.LOGIN} className="font-bold text-gold-700 hover:underline">
              Đăng nhập
            </Link>
          </>
        }
      >
        <div className="space-y-4 text-sm text-ink-600">
          <div className="flex items-start gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-emerald-800">
            <MailCheck className="mt-0.5 shrink-0" size={20} />
            <p>
              {result.data.message ||
                'Đăng ký thành công. Vui lòng kiểm tra email để kích hoạt tài khoản.'}
              <br />
              Email kích hoạt đã được gửi tới <strong className="break-all">{result.email}</strong>. Link có hiệu
              lực trong 24 giờ.
            </p>
          </div>

          {result.data.devVerificationLink && (
            <div className="rounded-xl border border-sky-200 bg-sky-50 p-4 text-sky-800">
              <p className="font-semibold">[Chế độ dev] Email chỉ được ghi ra log — dùng link sau để kích hoạt:</p>
              <a href={result.data.devVerificationLink} className="mt-1 block break-all underline">
                {result.data.devVerificationLink}
              </a>
            </div>
          )}

          <p>Không nhận được email? Kiểm tra thư mục Spam hoặc yêu cầu gửi lại.</p>
          <Button type="button" variant="outline" className="w-full" loading={resending} onClick={onResend}>
            Gửi lại email xác thực
          </Button>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      title="Đăng ký tài khoản"
      footer={
        <>
          Đã có tài khoản?{' '}
          <Link to={PATH.LOGIN} className="font-bold text-gold-700 hover:underline">
            Đăng nhập
          </Link>
        </>
      }
    >
      <form onSubmit={onSubmit} className="space-y-4" noValidate>
        <Input
          label="Họ và tên"
          placeholder="Nguyễn Văn A"
          value={values.fullName}
          onChange={onChange('fullName')}
          error={errors.fullName}
          required
        />

        {/* Email & SDT */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Email"
            type="email"
            autoComplete="email"
            placeholder="email@example.com"
            value={values.email}
            onChange={onChange('email')}
            error={errors.email}
            required
          />
          <Input
            label="Số điện thoại"
            placeholder="0912345678"
            value={values.phone}
            onChange={onChange('phone')}
            error={errors.phone}
          />
        </div>

        {/* Password */}
        <div className='relative'>
          <Input
            label="Mật khẩu"
            type={showPassword ? 'text' : 'password'}
            autoComplete="new-password"
            placeholder="8–64 ký tự, gồm chữ hoa, chữ thường và chữ số"
            value={values.password}
            onChange={onChange('password')}
            error={errors.password}
            minLength={8}
            maxLength={64}
            required
          />
          <button type="button" onClick={onShowPassword} className='absolute right-3 top-1/2'>
            {showPassword ? <EyeOff size={20} /> : <Eye size={20} />}
          </button>
        </div>

        {/* Confirm Password */}
        <div className='relative'>
          <Input
            label="Xác nhận mật khẩu"
            type={showPassword ? 'text' : 'password'}
            autoComplete="new-password"
            placeholder="Nhập lại mật khẩu"
            value={values.confirmPassword}
            onChange={onChange('confirmPassword')}
            error={errors.confirmPassword}
            required
          />
          <button type="button" onClick={onShowPassword} className='absolute right-3 top-1/2'>
            {showPassword ? <EyeOff size={20} /> : <Eye size={20} />}
          </button>
        </div>

        <div className="space-y-3 rounded-xl border border-cream-300 bg-cream-50 p-4">
          <ConsentCheckbox
            checked={values.acceptTerms}
            onChange={onToggle('acceptTerms')}
            error={errors.acceptTerms}
          >
            Tôi đã đọc và đồng ý với{' '}
            <LegalLink to={PATH.TERMS_OF_USE}>Điều khoản chung</LegalLink> của {RESORT_NAME}.
          </ConsentCheckbox>
          <ConsentCheckbox
            checked={values.acceptPrivacyPolicy}
            onChange={onToggle('acceptPrivacyPolicy')}
            error={errors.acceptPrivacyPolicy}
          >
            Tôi đồng ý cho {RESORT_NAME} thu thập và xử lý dữ liệu cá nhân theo{' '}
            <LegalLink to={PATH.PRIVACY_POLICY}>Chính sách bảo mật thông tin</LegalLink>.
          </ConsentCheckbox>
        </div>

        <Button type="submit" size="lg" className="w-full" loading={loading} disabled={!consented}>
          Đăng ký miễn phí
        </Button>
      </form >
    </AuthShell >
  );
}

function ConsentCheckbox({
  checked,
  onChange,
  error,
  children,
}: {
  checked: boolean;
  onChange: (e: React.ChangeEvent<HTMLInputElement>) => void;
  error?: string;
  children: React.ReactNode;
}) {
  return (
    <div>
      <label className="flex cursor-pointer items-start gap-3 text-sm leading-relaxed text-ink-600">
        <input
          type="checkbox"
          checked={checked}
          onChange={onChange}
          aria-invalid={!!error}
          className="mt-0.5 h-4 w-4 shrink-0 accent-gold-500"
        />
        <span>{children}</span>
      </label>
      <ErrorText>{error}</ErrorText>
    </div>
  );
}


