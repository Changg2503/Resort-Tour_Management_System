import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { useAuth } from '../../context/useAuth';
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
import { Eye, EyeOff } from 'lucide-react';
import LegalLink from '@/components/common/LegalLink';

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
  const navigate = useNavigate();

  const [values, setValues] = useState<RegisterFormValues>(EMPTY);
  const [errors, setErrors] = useState<RegisterFormErrors>({});
  const [loading, setLoading] = useState(false);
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
      await register({
        email: values.email.trim(),
        password: values.password,
        fullName: values.fullName.trim(),
        phone: values.phone.trim() || undefined,
        acceptTerms: values.acceptTerms,
        acceptPrivacyPolicy: values.acceptPrivacyPolicy,
      });
      navigate(PATH.HOME, { replace: true });
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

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
        <div className='grid grid-cols-2 gap-4'>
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
            placeholder="Tối thiểu 6 ký tự"
            value={values.password}
            onChange={onChange('password')}
            error={errors.password}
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
      </form>
    </AuthShell>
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


