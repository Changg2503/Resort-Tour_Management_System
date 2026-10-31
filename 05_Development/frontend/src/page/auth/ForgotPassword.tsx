import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { MailCheck } from 'lucide-react';
import { authService } from '../../services/authService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import AuthShell from '../../components/layout/AuthShell';
import PATH from '@/configs/path';

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/**
 * UC01 — Quên mật khẩu: hệ thống gửi MẬT KHẨU TẠM ngẫu nhiên tới email (hiệu lực 30 phút).
 * Đăng nhập bằng mật khẩu tạm -> hệ thống bắt đổi mật khẩu mới (trang /change-password).
 * Mật khẩu cũ vẫn dùng được cho tới khi đăng nhập bằng mật khẩu tạm.
 * Backend luôn trả cùng một thông báo, không cho biết email có tồn tại hay không.
 */
export default function ForgotPassword() {
  const location = useLocation();
  const initialEmail = (location.state as { email?: string } | null)?.email ?? '';

  const [email, setEmail] = useState(initialEmail);
  const [error, setError] = useState('');
  const [sending, setSending] = useState(false);
  const [sentMessage, setSentMessage] = useState<string | null>(null);

  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim()) {
      setError('Vui lòng nhập email');
      return;
    }
    if (!EMAIL_REGEX.test(email.trim())) {
      setError('Email không đúng định dạng');
      return;
    }
    setSending(true);
    try {
      const res = await authService.forgotPassword(email);
      setSentMessage(res.message);
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      setError(fieldErrors.email ?? getErrorMessage(err));
    } finally {
      setSending(false);
    }
  };

  return (
    <AuthShell
      title="Quên mật khẩu"
      footer={
        <>
          Nhớ ra mật khẩu?{' '}
          <Link to={PATH.LOGIN} className="font-bold text-gold-700 hover:underline">
            Đăng nhập
          </Link>
        </>
      }
    >
      {sentMessage ? (
        <div className="space-y-5">
          <div className="flex items-start gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
            <MailCheck className="mt-0.5 shrink-0" size={20} />
            <div className="space-y-1">
              <p>{sentMessage}</p>
              <p className="text-xs text-emerald-700">
                Mật khẩu tạm có hiệu lực 30 phút. Đăng nhập bằng mật khẩu tạm, hệ thống sẽ yêu cầu bạn đặt mật khẩu
                mới.
              </p>
            </div>
          </div>

          <Link to={PATH.LOGIN} state={{ email: email.trim() }} className="block">
            <Button type="button" className="w-full">
              Đăng nhập bằng mật khẩu tạm
            </Button>
          </Link>
          <p className="text-sm text-ink-500">
            Không nhận được email? Kiểm tra mục Spam hoặc{' '}
            <button
              type="button"
              className="font-semibold text-gold-700 hover:underline"
              onClick={() => setSentMessage(null)}
            >
              gửi lại
            </button>{' '}
            sau ít phút.
          </p>
        </div>
      ) : (
        <form onSubmit={onSubmit} className="space-y-4" noValidate>
          <p className="text-sm text-ink-600">
            Nhập email bạn đã dùng để đăng ký. Hệ thống sẽ gửi một mật khẩu tạm mới tới email này.
          </p>
          <Input
            label="Email"
            type="email"
            autoComplete="email"
            placeholder="email@example.com"
            value={email}
            onChange={(e) => {
              setEmail(e.target.value);
              setError('');
            }}
            error={error}
            required
          />
          <Button type="submit" size="lg" className="w-full" loading={sending}>
            Gửi mật khẩu mới qua email
          </Button>
          <p className="text-xs text-ink-400">
            Mật khẩu hiện tại vẫn dùng được cho tới khi bạn đăng nhập bằng mật khẩu tạm. Tài khoản nhân viên vui lòng
            liên hệ quản trị viên.
          </p>
        </form>
      )}
    </AuthShell>
  );
}
