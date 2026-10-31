import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { useAuth } from '../../context/useAuth';
import { authService } from '../../services/authService';
import { getErrorMessage, getFieldErrors, toApiError } from '../../services/http';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import AuthShell from '../../components/layout/AuthShell';
import type { LoginRequest } from '../../types';
import { Eye, EyeOff } from 'lucide-react';
import PATH from '@/configs/path';

const STAFF = ['RECEPTIONIST', 'FNB_STAFF', 'MANAGER', 'ADMIN'];
/** Trang không được dùng làm đích quay lại sau khi đăng nhập. */
const AUTH_PAGES = [PATH.LOGIN, PATH.REGISTER, PATH.CHANGE_PASSWORD, PATH.FORGOT_PASSWORD, PATH.VERIFY_EMAIL];
// Dùng khi demo chức năng đăng nhập
const DEMO_ACCOUNTS = [
  {
    label: "Admin Hệ Thống",
    username: "admin@phucnguyenresort.vn",
    matKhau: "123456",
  },
  {
    label: "Lễ Tân",
    username: "reception@phucnguyenresort.vn",
    matKhau: "123456",
  },
  {
    label: "Nhà Hàng",
    username: "restaurant@phucnguyenresort.vn",
    matKhau: "123456",
  },
  {
    label: "Hướng Dẫn Viên",
    username: "tourguide@phucnguyenresort.vn",
    matKhau: "123456",
  },
  {
    label: "Khách 1",
    username: "giahan@phucnguyen.vn",
    matKhau: "123456",
  },
  {
    label: "Khách 2",
    username: "david@phucnguyen.vn",
    matKhau: "123456",
  },
];

/** Thông báo nổi bật khi đăng nhập bị chặn (khóa / chưa xác thực email). */
interface LoginNotice {
  tone: 'warning' | 'danger';
  message: string;
  /** true -> hiện nút "Gửi lại email xác thực" (BR-BIZ-04) */
  canResend?: boolean;
  /** true -> gợi ý "Quên mật khẩu?" — nhận mật khẩu tạm qua email (khóa tạm do nhập sai nhiều lần) */
  canReset?: boolean;
}

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const params = new URLSearchParams(location.search);
  const expired = params.get('expired') === '1';
  const verified = params.get('verified') === '1';

  // Email điền sẵn khi quay lại từ trang Quên mật khẩu
  const [values, setValues] = useState<LoginRequest>({
    email: (location.state as { email?: string } | null)?.email ?? '',
    password: '',
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [notice, setNotice] = useState<LoginNotice | null>(null);
  const [resending, setResending] = useState(false);

  useEffect(() => {
    if (expired) toast.warning('Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.');
    if (verified) toast.success('Email đã được xác thực, bạn có thể đăng nhập.');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleQuickFill = (username: string, matKhau: string) => {
    setValues((v) => ({ ...v, email: username, password: matKhau }));
  };

  const onChange = (key: keyof LoginRequest) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setValues((v) => ({ ...v, [key]: e.target.value }));
    setErrors((s) => ({ ...s, [key]: '' }));
  };

  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    const next: Record<string, string> = {};
    if (!values.email.trim()) next.email = 'Vui lòng nhập email';
    if (!values.password) next.password = 'Vui lòng nhập mật khẩu';
    if (Object.keys(next).length) {
      setErrors(next);
      return;
    }

    setLoading(true);
    setNotice(null);
    try {
      const user = await login(values);
      // UC03: tài khoản dùng mật khẩu tạm -> bắt buộc đổi trước khi dùng hệ thống
      if (user.mustChangePassword) {
        navigate('/change-password', { replace: true });
        return;
      }
      // Không quay lại các trang xác thực (vd /change-password): sau khi đổi mật khẩu, RequireAuth đẩy về /login
      // kèm from='/change-password' -> nếu dùng lại 'from' sẽ bị đưa về trang đổi mật khẩu mãi (vòng lặp).
      const from = (location.state as { from?: string } | null)?.from;
      const safeFrom = from && !AUTH_PAGES.some((p) => from.startsWith(p)) ? from : undefined;
      const isStaff = STAFF.some((r) => user.roles.includes(r));
      navigate(safeFrom ?? (isStaff ? '/admin' : '/'), { replace: true });
    } catch (err) {
      const apiErr = toApiError(err);
      const fieldErrors = getFieldErrors(apiErr);
      if (Object.keys(fieldErrors).length) {
        setErrors(fieldErrors);
      } else if (apiErr.code === 423) {
        // BR-BIZ-02: khóa tạm 15 phút / khóa vĩnh viễn
        // Khóa hẳn (10 lần sai) chỉ quản trị viên mở -> không gợi ý đặt lại qua email
        setNotice({ tone: 'danger', message: apiErr.message, canReset: apiErr.data === 'ACCOUNT_TEMP_LOCKED' });
      } else if (apiErr.code === 403 && apiErr.data === 'EMAIL_NOT_VERIFIED') {
        setNotice({
          tone: 'warning',
          message: 'Tài khoản chưa xác thực email. Vui lòng mở link kích hoạt trong email đã gửi cho bạn.',
          canResend: true,
        });
      } else if (apiErr.code === 401 && apiErr.data === 'ACCOUNT_TEMP_LOCKED') {
        setNotice({
          tone: 'danger',
          message: 'Bạn đã nhập sai mật khẩu 5 lần. Tài khoản tạm khóa 15 phút, email cảnh báo đã được gửi.',
          canReset: true,
        });
      } else if (apiErr.code === 401 && apiErr.data === 'ACCOUNT_LOCKED') {
        setNotice({ tone: 'danger', message: 'Tài khoản đã bị khóa, vui lòng liên hệ quản trị viên.' });
      } else {
        toast.error(apiErr.message);
      }
    } finally {
      setLoading(false);
    }
  };

  const onResend = async () => {
    setResending(true);
    try {
      const res = await authService.resendVerification(values.email);
      toast.success(res.message);
      if (res.devVerificationLink) {
        setNotice({ tone: 'warning', message: `[DEV] Link xác thực: ${res.devVerificationLink}` });
      }
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setResending(false);
    }
  };

  const onShowPassword = () => {
    setShowPassword((show) => !show);
  }

  return (
    <AuthShell
      title="Đăng nhập"
      footer={
        <>
          Chưa có tài khoản?{' '}
          <Link to={PATH.REGISTER} state={location.state} className="font-bold text-gold-700 hover:underline">
            Đăng ký miễn phí
          </Link>
        </>
      }
    >
      {notice && (
        <div
          role="alert"
          className={`mb-4 rounded-lg border px-4 py-3 text-sm wrap-break-word ${notice.tone === 'danger'
            ? 'border-red-200 bg-red-50 text-red-700'
            : 'border-amber-200 bg-amber-50 text-amber-800'
            }`}
        >
          <p>{notice.message}</p>
          {notice.canResend && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="mt-3"
              loading={resending}
              onClick={onResend}
            >
              Gửi lại email xác thực
            </Button>
          )}
          {notice.canReset && (
            <p className="mt-2">
              Không nhớ mật khẩu?{' '}
              <Link
                to={PATH.FORGOT_PASSWORD}
                state={{ email: values.email.trim() }}
                className="font-bold underline"
              >
                Nhận mật khẩu tạm qua email
              </Link>
            </p>
          )}
        </div>
      )}

      <form onSubmit={onSubmit} className="space-y-4" noValidate>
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
        <div className="relative">
          <Input
            label="Mật khẩu"
            type={showPassword ? 'text' : 'password'}
            autoComplete="current-password"
            placeholder="••••••••"
            value={values.password}
            onChange={onChange('password')}
            error={errors.password}
            required
          />
          <button
            type="button"
            onClick={onShowPassword}
            className="absolute right-3 top-1/2"
            aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
          >
            {showPassword ? <EyeOff size={20} /> : <Eye size={20} />}
          </button>
        </div>
        <div className="-mt-1 flex justify-end">
          <Link
            to={PATH.FORGOT_PASSWORD}
            state={{ email: values.email.trim() }}
            className="text-xs font-semibold text-gold-700 hover:underline"
          >
            Quên mật khẩu?
          </Link>
        </div>
        <Button type="submit" size="lg" className="w-full" loading={loading}>
          Đăng nhập
        </Button>
      </form>

      <p className="mt-6 text-center text-xs text-ink-400">
        <Link to={PATH.HOME} className="hover:text-navy-900">
          ← Về trang chủ
        </Link>
      </p>

      {/* Quick fill account - for testing */}
      <div className="border-border mt-4 flex flex-col justify-center space-y-2 border-t pt-4">
        <p className="text-muted-foreground text-[11px] font-semibold tracking-wider uppercase">
          Tài khoản dùng thử
        </p>
        <div className="grid grid-cols-2 gap-2">
          {DEMO_ACCOUNTS.map((acc) => (
            <button
              key={acc.username}
              type="button"
              onClick={() => handleQuickFill(acc.username, acc.matKhau)}
              className="border-border bg-muted/50 hover:border-primary-teal hover:bg-primary-teal/5 flex cursor-pointer flex-col items-start rounded-xl border p-2.5 text-left text-xs font-medium transition-all"
            >
              <span className="text-foreground w-full truncate font-semibold">
                {acc.label}
              </span>
              <span className="text-muted-foreground text-[10px]">
                {acc.username}
              </span>
            </button>
          ))}
        </div>
      </div>
    </AuthShell>
  );
}
