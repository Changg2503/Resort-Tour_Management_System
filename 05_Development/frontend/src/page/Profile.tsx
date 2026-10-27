import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Alert, Loading } from '@/components/common/Feedback';
import IdentitySection from '@/components/profile/IdentitySection';
import PrivacySection from '@/components/profile/PrivacySection';
import ProfileAccountCard from '@/components/profile/ProfileAccountCard';
import ProfileInfoForm from '@/components/profile/ProfileInfoForm';
import ProfilePanel from '@/components/profile/ProfilePanel';
import ProfileTabNav from '@/components/profile/ProfileTabNav';
import { PROFILE_TABS } from '@/constants/profile.constant';
import { useAuth } from '@/context/useAuth';
import { useMyProfile } from '@/hooks/useMyProfile';
import type { ProfileTabKey } from '@/types';
import { ChangePasswordForm } from './ChangePassword';

/**
 * Trang Tài khoản của tôi — bố cục sidebar (thẻ tài khoản + menu) và nội dung theo tab.
 * Tab gắn với hash URL (#thong-tin, #bao-mat, #dinh-danh, #quyen-rieng-tu) để link cũ
 * /profile#quyen-rieng-tu (từ "Đặt chỗ của tôi") vẫn mở đúng mục.
 */
export default function Profile() {
  const { user, hasRole } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const myProfile = useMyProfile();
  const { profile } = myProfile;

  const isGuest = hasRole('GUEST');
  const tabs = PROFILE_TABS.filter((tab) => !tab.guestOnly || isGuest);
  const hashKey = location.hash.replace('#', '') as ProfileTabKey;
  const activeTab: ProfileTabKey = tabs.some((tab) => tab.key === hashKey) ? hashKey : 'thong-tin';
  const selectTab = (key: ProfileTabKey) => navigate({ hash: key }, { replace: true });

  if (myProfile.loading) return <Loading label="Đang tải hồ sơ…" />;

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
          <ProfileAccountCard
            profile={profile}
            fallbackName={user?.fullName ?? ''}
            fallbackEmail={user?.email}
            fallbackRoles={user?.roles ?? []}
          />
          <ProfileTabNav tabs={tabs} activeTab={activeTab} onSelect={selectTab} />
        </aside>

        {/* ── Nội dung theo tab ──────────────────────────────────────── */}
        <main className="min-w-0">
          {activeTab === 'thong-tin' && (
            <ProfilePanel title="Thông tin cá nhân" desc="Email là định danh đăng nhập nên không thể thay đổi.">
              <ProfileInfoForm
                email={profile?.email ?? user?.email ?? ''}
                form={myProfile.form}
                errors={myProfile.errors}
                saving={myProfile.saving}
                isDirty={myProfile.isDirty}
                onFieldChange={myProfile.setField}
                onReset={myProfile.resetForm}
                onSubmit={myProfile.submit}
              />
            </ProfilePanel>
          )}

          {activeTab === 'bao-mat' && (
            <ProfilePanel
              title="Mật khẩu & bảo mật"
              desc="Mật khẩu 8–64 ký tự, gồm chữ hoa, chữ thường và chữ số. Sau khi đổi, bạn cần đăng nhập lại."
            >
              <ChangePasswordForm />
            </ProfilePanel>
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
