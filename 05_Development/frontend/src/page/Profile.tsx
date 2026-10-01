import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/useAuth';
import { nguoiDungService } from '../services/nguoiDungService';
import { getErrorMessage, getFieldErrors } from '../services/http';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import { Alert, Loading } from '@/components/common/Feedback';
import Badge from '@/components/common/Badge';
import { toast } from 'sonner';
import { formatDateTime } from '../lib/format';
import { ChangePasswordForm } from './ChangePassword';
import IdentitySection from '../components/profile/IdentitySection';
import PrivacySection from '../components/profile/PrivacySection';
import type { MyAccountResponse } from '../types/staff.interface';

const PHONE_REGEX = /^(0|\+84)\d{9,10}$/;

export default function Profile() {
  const { user, setUser } = useAuth();

  const [profile, setProfile] = useState<MyAccountResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [form, setForm] = useState({ fullName: '', phone: '' });

  /* GET /api/user/me — danh tính lấy từ token phía backend (chống IDOR) */
  useEffect(() => {
    let alive = true;
    nguoiDungService
      .getMe()
      .then((data) => {
        if (!alive) return;
        setProfile(data);
        setForm({ fullName: data.fullName ?? '', phone: data.phone ?? '' });
      })
      .catch((err) => alive && toast.error(getErrorMessage(err)))
      .finally(() => alive && setLoading(false));
    return () => {
      alive = false;
    };
  }, []);

  /* PUT /api/user/me — chỉ họ tên + số điện thoại */
  const onSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrors({});

    const fullName = form.fullName.trim();
    const phone = form.phone.trim();
    const next: Record<string, string> = {};
    if (!fullName) next.fullName = 'Họ tên không được để trống';
    else if (fullName.length > 150) next.fullName = 'Họ tên tối đa 150 ký tự';
    if (phone && !PHONE_REGEX.test(phone)) next.phone = 'Số điện thoại không hợp lệ';
    if (Object.keys(next).length) {
      setErrors(next);
      return;
    }

    setSaving(true);
    try {
      const updated = await nguoiDungService.updateMe({ fullName, phone });
      setProfile(updated);
      if (user) setUser({ ...user, fullName: updated.fullName, phone: updated.phone });
      toast.success('Cập nhật thông tin thành công');
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  if (loading) return <Loading label="Đang tải hồ sơ…" />;

  return (
    <div className="container-page py-12">
      <h1 className="text-3xl font-black text-navy-900">Tài khoản của tôi</h1>
      <p className="mt-2 text-sm text-ink-400">Quản lý thông tin cá nhân và mật khẩu đăng nhập</p>

      {profile?.mustChangePassword && (
        <div className="mt-6">
          <Alert tone="warning">
            Bạn đang dùng mật khẩu tạm.{' '}
            <Link to="/change-password" className="underline">
              Đổi mật khẩu ngay
            </Link>
          </Alert>
        </div>
      )}

      <div className="mt-8 grid gap-6 lg:grid-cols-[1fr_1.4fr]">
        {/* Thẻ thông tin */}
        <div className="h-fit rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
          <div className="flex items-center gap-4">
            <span className="grid h-14 w-14 place-items-center rounded-full bg-navy-900 text-xl font-black text-gold-500">
              {(profile?.fullName ?? user?.fullName ?? '?').charAt(0).toUpperCase()}
            </span>
            <div className="min-w-0">
              <p className="truncate text-lg font-extrabold text-navy-900">{profile?.fullName ?? user?.fullName}</p>
              <p className="truncate text-sm text-ink-400">{profile?.email ?? user?.email}</p>
            </div>
          </div>

          <dl className="mt-6 space-y-3 border-t border-cream-200 pt-5 text-sm">
            <div className="flex items-center justify-between gap-3">
              <dt className="text-ink-400">Vai trò</dt>
              <dd className="flex flex-wrap justify-end gap-1.5">
                {(profile?.roles ?? user?.roles ?? []).map((r) => (
                  <Badge key={r} tone="gold">
                    {r}
                  </Badge>
                ))}
              </dd>
            </div>
            <div className="flex items-center justify-between gap-3">
              <dt className="text-ink-400">Trạng thái</dt>
              <dd>
                <Badge tone={profile?.status === 'ACTIVE' ? 'green' : 'amber'}>{profile?.status ?? '—'}</Badge>
              </dd>
            </div>
            <div className="flex items-center justify-between gap-3">
              <dt className="text-ink-400">Số điện thoại</dt>
              <dd className="font-semibold text-navy-900">{profile?.phone ?? '—'}</dd>
            </div>
            <div className="flex items-center justify-between gap-3">
              <dt className="text-ink-400">Ngày tạo</dt>
              <dd className="font-semibold text-navy-900">{formatDateTime(profile?.createdAt)}</dd>
            </div>
          </dl>
        </div>

        <div className="space-y-6">
          {/* Form cập nhật thông tin cơ bản — PUT /api/user/me */}
          <div className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
            <h2 className="text-lg font-extrabold text-navy-900">Thông tin cơ bản</h2>
            <p className="mt-1 text-sm text-ink-400">Email là định danh đăng nhập nên không thể thay đổi.</p>

            <form onSubmit={onSubmit} className="mt-6 space-y-4" noValidate>
              <Input label="Email" value={profile?.email ?? user?.email ?? ''} disabled />
              <Input
                label="Họ và tên"
                value={form.fullName}
                maxLength={150}
                onChange={(e) => setForm((f) => ({ ...f, fullName: e.target.value }))}
                error={errors.fullName}
                required
              />
              <Input
                label="Số điện thoại"
                placeholder="0912345678"
                value={form.phone}
                onChange={(e) => setForm((f) => ({ ...f, phone: e.target.value }))}
                error={errors.phone}
              />
              <div className="flex justify-end pt-2">
                <Button type="submit" loading={saving}>
                  Lưu thay đổi
                </Button>
              </div>
            </form>
          </div>

          {/* Form đổi mật khẩu — POST /api/user/me/change-password */}
          <div className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
            <h2 className="text-lg font-extrabold text-navy-900">Đổi mật khẩu</h2>
            <p className="mt-1 text-sm text-ink-400">
              Mật khẩu 8–64 ký tự, gồm chữ hoa, chữ thường và chữ số. Sau khi đổi, bạn cần đăng nhập lại.
            </p>
            <div className="mt-6">
              <ChangePasswordForm />
            </div>
          </div>
        </div>
      </div>

      {/* Hồ sơ định danh / CCCD (UC02) */}
      <div className="mt-6">
        {/* UC02 — hồ sơ định danh & giấy tờ (Dev B) */}
        <IdentitySection />
      </div>

      {/* UC05 — quyền xóa dữ liệu cá nhân (NĐ 356/2025) */}
      <div className="mt-6">
        <PrivacySection />
      </div>
    </div>
  );
}
