import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { useAuth } from '../context/useAuth';
import { nguoiDungService } from '../services/nguoiDungService';
import { getErrorMessage, getFieldErrors } from '../services/http';
import AuthShell from '../components/layout/AuthShell';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import { Alert } from '@/components/common/Feedback';
import { validateStrongPassword } from '../validations/auth.validation';

const EMPTY = { currentPassword: '', newPassword: '', confirmPassword: '' };

/**
 * Form đổi mật khẩu dùng chung cho trang /change-password và trang Hồ sơ.
 * POST /api/user/me/change-password — backend thu hồi mọi refresh token khi thành công,
 * nên sau khi đổi xong sẽ đăng xuất để người dùng đăng nhập lại bằng mật khẩu mới.
 */
export function ChangePasswordForm({ submitLabel = 'Đổi mật khẩu' }: { submitLabel?: string }) {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState(EMPTY);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const onChange = (key: keyof typeof EMPTY) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setForm((f) => ({ ...f, [key]: e.target.value }));
    setErrors((s) => ({ ...s, [key]: '' }));
  };

  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const next: Record<string, string> = {};
    if (!form.currentPassword) next.currentPassword = 'Vui lòng nhập mật khẩu hiện tại';
    // BR-BIZ-01: cùng quy tắc với @StrongPassword ở backend
    const strong = validateStrongPassword(form.newPassword);
    if (!form.newPassword) next.newPassword = 'Vui lòng nhập mật khẩu mới';
    else if (strong) next.newPassword = strong;
    else if (form.newPassword === form.currentPassword)
      next.newPassword = 'Mật khẩu mới phải khác mật khẩu hiện tại';
    if (form.confirmPassword !== form.newPassword) next.confirmPassword = 'Mật khẩu nhập lại không khớp';
    if (Object.keys(next).length) {
      setErrors(next);
      return;
    }

    setSaving(true);
    try {
      await nguoiDungService.changePassword({
        currentPassword: form.currentPassword,
        newPassword: form.newPassword,
      });
      setForm(EMPTY);
      toast.success('Đổi mật khẩu thành công. Vui lòng đăng nhập lại bằng mật khẩu mới.');
      // Chuyển trang TRƯỚC khi xóa phiên: nếu logout trước, RequireAuth của /change-password tự đẩy về
      // /login với from='/change-password' -> đăng nhập lại bị đưa về trang đổi mật khẩu (vòng lặp).
      navigate('/login', { replace: true, state: null });
      await logout();
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={onSubmit} className="space-y-4" noValidate>
      <Input
        label="Mật khẩu hiện tại"
        type="password"
        autoComplete="current-password"
        value={form.currentPassword}
        onChange={onChange('currentPassword')}
        error={errors.currentPassword}
        required
      />
      <Input
        label="Mật khẩu mới"
        type="password"
        autoComplete="new-password"
        placeholder="8–64 ký tự, có chữ hoa, chữ thường và chữ số"
        value={form.newPassword}
        onChange={onChange('newPassword')}
        error={errors.newPassword}
        required
      />
      <Input
        label="Nhập lại mật khẩu mới"
        type="password"
        autoComplete="new-password"
        value={form.confirmPassword}
        onChange={onChange('confirmPassword')}
        error={errors.confirmPassword}
        required
      />
      <div className="flex justify-end pt-2">
        <Button type="submit" loading={saving}>
          {submitLabel}
        </Button>
      </div>
    </form>
  );
}

/** Route /change-password — bắt buộc khi tài khoản đang dùng mật khẩu tạm (UC03 bước 5). */
export default function ChangePassword() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [mustChange, setMustChange] = useState(false);

  useEffect(() => {
    let alive = true;
    nguoiDungService
      .getMe()
      .then((me) => alive && setMustChange(!!me.mustChangePassword))
      .catch(() => undefined);
    return () => {
      alive = false;
    };
  }, []);

  const onLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <AuthShell
      title="Đổi mật khẩu"
      footer={
        <button type="button" onClick={onLogout} className="font-semibold text-gold-600 hover:underline">
          Đăng xuất
        </button>
      }
    >
      {mustChange && (
        <div className="mb-6">
          <Alert tone="warning">
            Bạn đang dùng mật khẩu tạm (do quản trị viên cấp hoặc gửi qua email khi quên mật khẩu). Vui lòng đổi
            mật khẩu trước khi tiếp tục sử dụng hệ thống. Ô “Mật khẩu hiện tại” là mật khẩu tạm đó.
          </Alert>
        </div>
      )}
      <ChangePasswordForm />
    </AuthShell>
  );
}
