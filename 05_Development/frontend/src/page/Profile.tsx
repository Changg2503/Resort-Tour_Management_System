import { useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ChevronRight, IdCard, KeyRound, ShieldCheck, UserRound } from 'lucide-react';
import { useAuth } from '../context/useAuth';
import { nguoiDungService } from '../services/nguoiDungService';
import { getErrorMessage, getFieldErrors } from '../services/http';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import { Alert, Loading } from '@/components/common/Feedback';
import Badge from '@/components/common/Badge';
import { toast } from 'sonner';
import { classNames, formatDateTime } from '../lib/format';
import { ChangePasswordForm } from './ChangePassword';
import IdentitySection from '../components/profile/IdentitySection';
import PrivacySection from '../components/profile/PrivacySection';
import type { MyAccountResponse } from '../types/staff.interface';
import { ACTIVE_STATUS, ROLE } from '@/constants/system.constant';

const PHONE_REGEX = /^(0|\+84)\d{9,10}$/;

type TabKey = 'thong-tin' | 'bao-mat' | 'dinh-danh' | 'quyen-rieng-tu';

interface TabDef {
  key: TabKey;
  label: string;
  desc: string;
  icon: ReactNode;
  /** Chỉ tài khoản khách (GUEST) */
  guestOnly?: boolean;
}

const TABS: TabDef[] = [
  { key: 'thong-tin', label: 'Thông tin cá nhân', desc: 'Họ tên, số điện thoại', icon: <UserRound size={18} /> },
  { key: 'bao-mat', label: 'Mật khẩu & bảo mật', desc: 'Đổi mật khẩu đăng nhập', icon: <KeyRound size={18} /> },
  { key: 'dinh-danh', label: 'Giấy tờ định danh', desc: 'CCCD / Hộ chiếu', icon: <IdCard size={18} /> },
  { key: 'quyen-rieng-tu', label: 'Quyền riêng tư', desc: 'Yêu cầu xóa dữ liệu', icon: <ShieldCheck size={18} />, guestOnly: true },
];

/**
 * Trang Tài khoản của tôi — bố cục sidebar (thẻ tài khoản + menu) và nội dung theo tab.
 * Tab gắn với hash URL (#thong-tin, #bao-mat, #dinh-danh, #quyen-rieng-tu) để link cũ
 * /profile#quyen-rieng-tu (từ "Đặt chỗ của tôi") vẫn mở đúng mục.
 */
export default function Profile() {
  const { user, setUser, hasRole } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [profile, setProfile] = useState<MyAccountResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [form, setForm] = useState({ fullName: '', phone: '' });

  const isGuest = hasRole('GUEST');
  const tabs = TABS.filter((t) => !t.guestOnly || isGuest);
  const hashKey = location.hash.replace('#', '') as TabKey;
  const activeTab: TabKey = tabs.some((t) => t.key === hashKey) ? hashKey : 'thong-tin';

  const selectTab = (key: TabKey) => navigate({ hash: key }, { replace: true });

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

  const displayName = profile?.fullName ?? user?.fullName ?? '';
  const isDirty = form.fullName.trim() !== (profile?.fullName ?? '') || form.phone.trim() !== (profile?.phone ?? '');
  const accountStatus = profile?.status;
  const accountStatusLabel = accountStatus
    ? ACTIVE_STATUS[accountStatus as keyof typeof ACTIVE_STATUS] ?? accountStatus
    : 'Không xác định';

  return (
    <div className="container-page py-10">
      <div>
        <h1 className="text-3xl font-black text-navy-900">Tài khoản của tôi</h1>
        <p className="mt-2 text-sm text-ink-400">Quản lý thông tin cá nhân, bảo mật và quyền riêng tư dữ liệu</p>
      </div>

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

      <div className="mt-8 grid gap-6 lg:grid-cols-[300px_1fr] lg:items-start">
        {/* ── Sidebar: thẻ tài khoản + menu ───────────────────────────── */}
        <aside className="space-y-4 lg:sticky lg:top-32">
          <div className="rounded-2xl bg-white p-5 shadow-card ring-1 ring-cream-200">
            <div className="flex items-center gap-4">
              <span className="grid h-14 w-14 shrink-0 place-items-center rounded-full bg-navy-900 text-xl font-black text-gold-500">
                {(displayName || '?').charAt(0).toUpperCase()}
              </span>
              <div className="min-w-0">
                <p className="truncate text-lg font-extrabold text-navy-900">{displayName}</p>
                <p className="truncate text-sm text-ink-400">{profile?.email ?? user?.email}</p>
              </div>
            </div>
            <div className="mt-4 flex flex-wrap gap-1.5">
              {(profile?.roles ?? user?.roles ?? []).map((role) => (
                <Badge key={role} tone="gold">
                  {ROLE[role as keyof typeof ROLE] ?? role}
                </Badge>
              ))}
              <Badge tone={accountStatus === 'ACTIVE' ? 'green' : 'amber'}>
                {accountStatusLabel}
              </Badge>
            </div>
            <dl className="mt-4 space-y-2 border-t border-cream-200 pt-4 text-sm">
              <InfoRow label="Số điện thoại">{profile?.phone ?? '—'}</InfoRow>
              <InfoRow label="Thành viên từ">{formatDateTime(profile?.createdAt)}</InfoRow>
            </dl>
          </div>

          {/* Menu: dọc trên desktop, cuộn ngang trên mobile */}
          <nav aria-label="Mục tài khoản"
            className="flex gap-2 overflow-x-auto rounded-2xl bg-white p-2 shadow-card ring-1 ring-cream-200 lg:flex-col lg:overflow-visible">
            {tabs.map((t) => {
              const active = t.key === activeTab;
              return (
                <button key={t.key} type="button" onClick={() => selectTab(t.key)} aria-current={active ? 'page' : undefined}
                  className={classNames(
                    'flex min-w-max items-center gap-3 rounded-xl px-3 py-2.5 text-left transition lg:min-w-0',
                    active ? 'bg-navy-900 text-white' : 'text-navy-900 hover:bg-cream-50',
                  )}>
                  <span className={classNames('shrink-0', active ? 'text-gold-400' : 'text-ink-400')}>{t.icon}</span>
                  <span className="min-w-0 flex-1">
                    <span className="block text-sm font-bold">{t.label}</span>
                    <span className={classNames('hidden text-xs lg:block', active ? 'text-white/70' : 'text-ink-400')}>{t.desc}</span>
                  </span>
                  <ChevronRight size={16} className={classNames('hidden shrink-0 lg:block', active ? 'text-gold-400' : 'text-ink-300')} />
                </button>
              );
            })}
          </nav>
        </aside>

        {/* ── Nội dung theo tab ──────────────────────────────────────── */}
        <main className="min-w-0">
          {activeTab === 'thong-tin' && (
            <Panel title="Thông tin cá nhân" desc="Email là định danh đăng nhập nên không thể thay đổi.">
              <form onSubmit={onSubmit} className="space-y-4" noValidate>
                <Input label="Email" value={profile?.email ?? user?.email ?? ''} disabled />
                <div className="grid gap-4 sm:grid-cols-2">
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
                </div>
                <div className="flex justify-end gap-2 border-t border-cream-200 pt-4">
                  <Button type="button" variant="ghost" disabled={!isDirty || saving}
                    onClick={() => setForm({ fullName: profile?.fullName ?? '', phone: profile?.phone ?? '' })}>
                    Hoàn tác
                  </Button>
                  <Button type="submit" loading={saving} disabled={!isDirty}>
                    Lưu thay đổi
                  </Button>
                </div>
              </form>
            </Panel>
          )}

          {activeTab === 'bao-mat' && (
            <Panel title="Mật khẩu & bảo mật"
              desc="Mật khẩu 8–64 ký tự, gồm chữ hoa, chữ thường và chữ số. Sau khi đổi, bạn cần đăng nhập lại.">
              <ChangePasswordForm />
            </Panel>
          )}

          {/* UC02 — hồ sơ định danh & giấy tờ (component tự có khung + tiêu đề) */}
          {activeTab === 'dinh-danh' && <IdentitySection />}

          {/* UC05 — quyền xóa dữ liệu cá nhân (NĐ 356/2025) — chỉ tài khoản khách */}
          {activeTab === 'quyen-rieng-tu' && isGuest && <PrivacySection />}
        </main>
      </div>
    </div>
  );
}

function Panel({ title, desc, children }: { title: string; desc?: string; children: ReactNode }) {
  return (
    <section className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
      <h2 className="text-lg font-extrabold text-navy-900">{title}</h2>
      {desc && <p className="mt-1 text-sm text-ink-400">{desc}</p>}
      <div className="mt-6">{children}</div>
    </section>
  );
}

function InfoRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-3">
      <dt className="text-ink-400">{label}</dt>
      <dd className="text-right font-semibold text-navy-900">{children}</dd>
    </div>
  );
}
