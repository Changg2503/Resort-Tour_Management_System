import { useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { MailCheck } from 'lucide-react';
import { useAuth } from '../../context/useAuth';
import { authService } from '../../services/authService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import AuthShell from '../../components/layout/AuthShell';
import type { RegisterResponse } from '../../types';

interface FormValues {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  confirmPassword: string;
}

const EMPTY: FormValues = { fullName: '', email: '', phone: '', password: '', confirmPassword: '' };

/** BR-BIZ-01 / BR01-1 — khớp @StrongPassword ở backend: 8–64 ký tự, có chữ hoa, chữ thường, chữ số. */
const PASSWORD_RULES: { label: string; test: (p: string) => boolean }[] = [
  { label: '8–64 ký tự', test: (p) => p.length >= 8 && p.length <= 64 },
  { label: 'Có chữ hoa (A–Z)', test: (p) => /\p{Lu}/u.test(p) },
  { label: 'Có chữ thường (a–z)', test: (p) => /\p{Ll}/u.test(p) },
  { label: 'Có chữ số (0–9)', test: (p) => /\d/.test(p) },
];

export default function Register() {
  const { register } = useAuth();

  const [values, setValues] = useState<FormValues>(EMPTY);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<{ email: string; data: RegisterResponse } | null>(null);
  const [resending, setResending] = useState(false);

  const onChange = (key: keyof FormValues) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setValues((v) => ({ ...v, [key]: e.target.value }));
    setErrors((s) => ({ ...s, [key]: '' }));
  };

  /** Validate trùng khớp với annotation của RegisterRequest ở backend */
  const validate = (): Record<string, string> => {
    const e: Record<string, string> = {};
    if (!values.fullName.trim()) e.fullName = 'Họ tên không được để trống';
    if (!values.email.trim()) e.email = 'Email không được để trống';
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(values.email.trim())) e.email = 'Email không đúng định dạng';
    if (values.phone && !/^(0|\+84)\d{9,10}$/.test(values.phone.trim())) e.phone = 'Số điện thoại không hợp lệ';
    if (!values.password) e.password = 'Mật khẩu không được để trống';
    else if (!PASSWORD_RULES.every((r) => r.test(values.password)))
      e.password = 'Mật khẩu phải từ 8–64 ký tự, gồm chữ hoa, chữ thường và chữ số';
    if (values.confirmPassword !== values.password) e.confirmPassword = 'Mật khẩu xác nhận không khớp';
    return e;
  };

  const onSubmit = async (ev: React.FormEvent) => {
    ev.preventDefault();

    const next = validate();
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
        subtitle="Còn một bước nữa để kích hoạt tài khoản"
        footer={
          <>
            Đã xác thực?{' '}
            <Link to="/login" className="font-bold text-gold-700 hover:underline">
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
      subtitle="Miễn phí — dùng cho phòng, nhà hàng và tour"
      footer={
        <>
          Đã có tài khoản?{' '}
          <Link to="/login" className="font-bold text-gold-700 hover:underline">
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
        <div>
          <Input
            label="Mật khẩu"
            type="password"
            autoComplete="new-password"
            placeholder="Tối thiểu 8 ký tự, có chữ hoa, chữ thường và số"
            value={values.password}
            onChange={onChange('password')}
            error={errors.password}
            required
          />
          <ul className="mt-2 grid grid-cols-2 gap-x-3 gap-y-1 text-xs" aria-label="Yêu cầu mật khẩu">
            {PASSWORD_RULES.map((r) => {
              const ok = r.test(values.password);
              return (
                <li key={r.label} className={ok ? 'text-emerald-700' : 'text-ink-400'}>
                  {ok ? '✓' : '•'} {r.label}
                </li>
              );
            })}
          </ul>
        </div>
        <Input
          label="Xác nhận mật khẩu"
          type="password"
          autoComplete="new-password"
          placeholder="Nhập lại mật khẩu"
          value={values.confirmPassword}
          onChange={onChange('confirmPassword')}
          error={errors.confirmPassword}
          required
        />
        <Button type="submit" size="lg" className="w-full" loading={loading}>
          Đăng ký miễn phí
        </Button>
      </form>
    </AuthShell>
  );
}
