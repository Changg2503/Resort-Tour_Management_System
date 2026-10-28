import { useEffect, useState } from 'react';
import { useLocation } from 'react-router-dom';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { useAuth } from '@/context/useAuth';
import { useMyErasureRequests } from '@/hooks/useMyErasureRequests';
import { formatDateTime } from '@/lib/format';
import ErasureRequestHistory from './ErasureRequestHistory';
import ErasureRequestModal from './ErasureRequestModal';

/**
 * UC05 — Quyền xóa dữ liệu cá nhân (NĐ 356/2025), đặt trong trang Hồ sơ.
 * Chỉ tài khoản khách; backend kiểm tra mật khẩu, đơn đang hoạt động (EF05-A) và yêu cầu trùng.
 */
export default function PrivacySection() {
  const { hasRole } = useAuth();
  // Chỉ tài khoản khách; dữ liệu nhân sự xử lý theo quy trình khác (backend trả 403)
  const isGuest = hasRole('GUEST');
  const { history, pending, reload } = useMyErasureRequests(isGuest);
  const [open, setOpen] = useState(false);

  // Đến từ nút "Yêu cầu xóa dữ liệu" ở trang Đặt chỗ của tôi -> cuộn tới mục này
  const { hash } = useLocation();
  useEffect(() => {
    if (history && hash === '#quyen-rieng-tu') {
      document.getElementById('quyen-rieng-tu')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }, [history, hash]);

  if (!isGuest) return null;

  return (
    <section id="quyen-rieng-tu" className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="max-w-2xl">
          <h2 className="text-lg font-extrabold text-navy-900">Quyền riêng tư &amp; xóa dữ liệu</h2>
        </div>
        <Button variant="danger" onClick={() => setOpen(true)} disabled={!history || !!pending}>
          Yêu cầu xóa dữ liệu
        </Button>
      </div>

      {/* Tự động xóa theo đơn — 04_Implement/08_Data_Erasure_Request_Design.md */}
      <div className="mt-5 rounded-xl bg-cream-50 p-4 text-sm text-ink-600 ring-1 ring-cream-200">
        <p className="font-bold text-navy-900">Dữ liệu trên đơn đặt được tự động xóa</p>
        <p className="mt-1">
          Bạn không cần gửi yêu cầu cho từng đơn: họ tên, email, số điện thoại, số giấy tờ và ghi chú trên mỗi đơn đặt
          phòng / đặt tour được tự động xóa <b>07 ngày sau khi đơn kết thúc</b> (trả phòng, hoàn tất tour, không đến hoặc
          đã hủy), kể cả đơn bạn đặt hộ người khác. Nút bên trên dùng để xóa <b>toàn bộ tài khoản</b> của bạn.
        </p>
      </div>

      {pending && (
        <div className="mt-4">
          <Alert tone="info">
            Yêu cầu gửi lúc {formatDateTime(pending.requestedAt)} đang được xử lý — bạn không thể gửi thêm yêu cầu mới.
          </Alert>
        </div>
      )}

      <ErasureRequestHistory history={history} />

      {open && (
        <ErasureRequestModal
          onClose={() => setOpen(false)}
          onSent={() => {
            setOpen(false);
            reload();
          }}
        />
      )}
    </section>
  );
}
