import { useSearchParams } from 'react-router-dom';
import ErasureRequestsTab from '@/components/admin/privacy/ErasureRequestsTab';
import PurgeQueueTab from '@/components/admin/privacy/PurgeQueueTab';
import { PRIVACY_PAGE_TABS } from '@/constants/privacy.constant';
import { useAuth } from '@/context/useAuth';
import type { PrivacyPageTab } from '@/types';

/**
 * Trang Xóa dữ liệu cá nhân (NĐ 356/2025) — 2 tab:
 * - "Tự động xóa theo đơn": hàng chờ xóa dữ liệu trên đơn đã kết thúc (RECEPTIONIST, MANAGER, ADMIN).
 * - "Yêu cầu xóa tài khoản" (UC05): khách gửi yêu cầu xóa cả tài khoản (MANAGER, ADMIN).
 * Tab gắn với ?tab= để link thẳng được; lễ tân không thấy tab UC05.
 */
export default function YeuCauDuLieuPage() {
  const { hasRole } = useAuth();
  const canSeeRequests = hasRole('MANAGER', 'ADMIN');
  const [params, setParams] = useSearchParams();
  const tab: PrivacyPageTab = canSeeRequests && params.get('tab') === 'tai-khoan' ? 'tai-khoan' : 'theo-don';
  const tabs = PRIVACY_PAGE_TABS.filter(([key]) => key === 'theo-don' || canSeeRequests);

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <section>
          <h1 className="text-2xl font-black text-navy-900">Xóa dữ liệu cá nhân</h1>
          <p className="mt-1 text-sm text-ink-400">
            Theo NĐ 356/2025. Hồ sơ khai báo lưu trú và chứng từ kế toán được giữ lại.
          </p>
        </section>

        {tabs.length > 1 && (
          <div className="flex gap-1 border-b border-cream-200" role="tablist" aria-label="Loại xóa dữ liệu">
            {tabs.map(([key, label]) => {
              const active = tab === key;
              return (
                <button
                  key={key}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => setParams(key === 'theo-don' ? {} : { tab: key }, { replace: true })}
                  className={`-mb-px border-b-2 px-4 py-2.5 text-sm font-bold transition ${active ? 'border-gold-500 text-navy-900' : 'border-transparent text-ink-400 hover:text-navy-900'}`}
                >
                  {label}
                </button>
              );
            })}
          </div>
        )}
      </div>

      {tab === 'theo-don' ? <PurgeQueueTab /> : <ErasureRequestsTab />}
    </div>
  );
}
