import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { CheckCircle2, Clock, XCircle } from 'lucide-react';
import { authService } from '../../services/authService';
import { getErrorMessage, toApiError } from '../../services/http';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import AuthShell from '../../components/layout/AuthShell';
import { Loading } from '@/components/common/Feedback';

type Status = 'loading' | 'success' | 'expired' | 'invalid';

/**
 * UC01 bước 7–8 / BR-BIZ-04: trang mở từ link trong email — /verify-email?token=...
 * Route public (Lead nối vào App.tsx).
 */
export default function VerifyEmail() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';

  const [status, setStatus] = useState<Status>(token ? 'loading' : 'invalid');
  const [message, setMessage] = useState(token ? '' : 'Link xác thực không hợp lệ hoặc thiếu mã xác thực.');
  const [email, setEmail] = useState('');
  const [emailError, setEmailError] = useState('');
  const [resending, setResending] = useState(false);
  const [devLink, setDevLink] = useState<string | null>(null);
  // StrictMode chạy effect 2 lần -> chỉ gọi API 1 lần (token dùng 1 lần)
  const started = useRef(false);

  useEffect(() => {
    if (!token || started.current) return;
    started.current = true;
    authService
      .verifyEmail(token)
      .then(() => {
        setStatus('success');
        setMessage('Xác thực email thành công. Tài khoản của bạn đã được kích hoạt.');
      })
      .catch((err) => {
        const apiErr = toApiError(err);
        setStatus(apiErr.code === 410 ? 'expired' : 'invalid');
        setMessage(apiErr.message);
      });
  }, [token]);

  const onResend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      setEmailError('Email không đúng định dạng');
      return;
    }
    setResending(true);
    try {
      const res = await authService.resendVerification(email);
      toast.success(res.message);
      setDevLink(res.devVerificationLink ?? null);
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setResending(false);
    }
  };

  return (
    <AuthShell
      title="Xác thực email"
      subtitle="Kích hoạt tài khoản để đặt phòng, đặt bàn và đặt tour"
      footer={
        <Link to="/" className="hover:text-navy-900">
          ← Về trang chủ
        </Link>
      }
    >
      {status === 'loading' && <Loading label="Đang xác thực email…" />}

      {status === 'success' && (
        <div className="space-y-5">
          <div className="flex items-start gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
            <CheckCircle2 className="mt-0.5 shrink-0" size={20} />
            <p>{message}</p>
          </div>
          <Link to="/login?verified=1" className="block">
            <Button type="button" size="lg" className="w-full">
              Đăng nhập ngay
            </Button>
          </Link>
        </div>
      )}

      {(status === 'expired' || status === 'invalid') && (
        <div className="space-y-5">
          <div
            role="alert"
            className="flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800"
          >
            {status === 'expired' ? (
              <Clock className="mt-0.5 shrink-0" size={20} />
            ) : (
              <XCircle className="mt-0.5 shrink-0" size={20} />
            )}
            <p>{message}</p>
          </div>

          <form onSubmit={onResend} className="space-y-3" noValidate>
            <p className="text-sm text-ink-600">Nhập email đã đăng ký để nhận link kích hoạt mới (hiệu lực 24 giờ):</p>
            <Input
              label="Email"
              type="email"
              autoComplete="email"
              placeholder="email@example.com"
              value={email}
              onChange={(e) => {
                setEmail(e.target.value);
                setEmailError('');
              }}
              error={emailError}
              required
            />
            <Button type="submit" variant="outline" className="w-full" loading={resending}>
              Gửi lại email xác thực
            </Button>
          </form>

          {devLink && (
            <div className="rounded-xl border border-sky-200 bg-sky-50 p-4 text-sm text-sky-800">
              <p className="font-semibold">[Chế độ dev] Link xác thực mới:</p>
              <a href={devLink} className="mt-1 block break-all underline">
                {devLink}
              </a>
            </div>
          )}

          <p className="text-center text-sm text-ink-400">
            Đã kích hoạt?{' '}
            <Link to="/login" className="font-bold text-gold-700 hover:underline">
              Đăng nhập
            </Link>
          </p>
        </div>
      )}
    </AuthShell>
  );
}
