import { useEffect, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import Modal from '@/components/common/Modal';
import { Input, Textarea } from '@/components/common/Field';
import { Alert, Spinner } from '@/components/common/Feedback';
import { useAuth } from '../../context/useAuth';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import { formatDateTime } from '../../lib/format';
import {
  ERASURE_SLA_HOURS,
  yeuCauDuLieuService,
  type DataRequestStatus,
  type YeuCauDuLieuResponse,
} from '../../services/yeuCauDuLieuService';

type Tone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue';

const STATUS_LABEL: Record<DataRequestStatus, { text: string; tone: Tone }> = {
  RECEIVED: { text: 'Chờ xét duyệt', tone: 'amber' },
  PROCESSING: { text: 'Đang xử lý', tone: 'blue' },
  COMPLETED: { text: 'Đã xóa dữ liệu', tone: 'green' },
  REJECTED: { text: 'Bị từ chối', tone: 'red' },
};

/**
 * UC05 — Quyền xóa dữ liệu cá nhân (NĐ 356/2025), đặt trong trang Hồ sơ.
 * Chỉ tài khoản khách; backend kiểm tra mật khẩu, booking CONFIRMED/CHECKED_IN (EF05-A) và yêu cầu trùng.
 */
export default function PrivacySection() {
  const { hasRole } = useAuth();
  // Chỉ tài khoản khách; dữ liệu nhân sự xử lý theo quy trình khác (backend trả 403)
  const isGuest = hasRole('GUEST');
  const [history, setHistory] = useState<YeuCauDuLieuResponse[] | null>(null);
  const [reloadTick, setReloadTick] = useState(0);
  const [open, setOpen] = useState(false);

  useEffect(() => {
    if (!isGuest) return;
    let alive = true;
    yeuCauDuLieuService
      .cuaToi()
      .then((data) => alive && setHistory(data))
      .catch(() => alive && setHistory([]));
    return () => {
      alive = false;
    };
  }, [isGuest, reloadTick]);

  // Đến từ nút "Yêu cầu xóa dữ liệu" ở trang Đặt chỗ của tôi -> cuộn tới mục này
  const { hash } = useLocation();
  useEffect(() => {
    if (history && hash === '#quyen-rieng-tu') {
      document.getElementById('quyen-rieng-tu')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }, [history, hash]);

  if (!isGuest) return null;

  const pending = history?.find((r) => r.status === 'RECEIVED' || r.status === 'PROCESSING');

  return (
    <section id="quyen-rieng-tu" className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="max-w-2xl">
          <h2 className="text-lg font-extrabold text-navy-900">Quyền riêng tư &amp; xóa dữ liệu</h2>
          <p className="mt-1 text-sm text-ink-400">
            Theo Nghị định 356/2025, bạn có quyền yêu cầu xóa dữ liệu cá nhân. Sau khi được duyệt, tài khoản sẽ được ẩn danh
            hóa trong vòng {ERASURE_SLA_HOURS} giờ và không thể đăng nhập lại. Chứng từ kế toán (hóa đơn, thanh toán) vẫn
            được lưu theo quy định nhưng không còn gắn với thông tin cá nhân của bạn.
          </p>
        </div>
        <Button variant="danger" onClick={() => setOpen(true)} disabled={!history || !!pending}>
          Yêu cầu xóa dữ liệu
        </Button>
      </div>

      {pending && (
        <div className="mt-4">
          <Alert tone="info">
            Yêu cầu gửi lúc {formatDateTime(pending.requestedAt)} đang được xử lý — bạn không thể gửi thêm yêu cầu mới.
          </Alert>
        </div>
      )}

      <div className="mt-6">
        <h3 className="text-xs font-bold uppercase tracking-wider text-ink-600">Lịch sử yêu cầu</h3>
        {history === null ? (
          <div className="flex justify-center py-6">
            <Spinner />
          </div>
        ) : history.length === 0 ? (
          <p className="mt-2 text-sm text-ink-400">Bạn chưa gửi yêu cầu nào.</p>
        ) : (
          <ul className="mt-3 divide-y divide-cream-200">
            {history.map((r) => {
              const s = STATUS_LABEL[r.status] ?? { text: r.status, tone: 'slate' as Tone };
              return (
                <li key={r.id} className="flex flex-wrap items-start justify-between gap-3 py-3 text-sm">
                  <div className="min-w-0">
                    <p className="font-semibold text-navy-900">Xóa dữ liệu cá nhân</p>
                    <p className="text-xs text-ink-400">Gửi lúc {formatDateTime(r.requestedAt)}</p>
                    {r.reason && <p className="mt-1 text-xs text-ink-600">Lý do: {r.reason}</p>}
                    {r.status === 'REJECTED' && r.rejectReason && (
                      <p className="mt-1 text-xs text-red-600">Lý do từ chối: {r.rejectReason}</p>
                    )}
                  </div>
                  <Badge tone={s.tone}>{s.text}</Badge>
                </li>
              );
            })}
          </ul>
        )}
      </div>

      {open && (
        <ErasureRequestModal
          onClose={() => setOpen(false)}
          onSent={() => {
            setOpen(false);
            setReloadTick((t) => t + 1);
          }}
        />
      )}
    </section>
  );
}

function ErasureRequestModal({ onClose, onSent }: { onClose: () => void; onSent: () => void }) {
  const [password, setPassword] = useState('');
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [sending, setSending] = useState(false);

  const submit = async () => {
    const next: Record<string, string> = {};
    if (!password) next.password = 'Vui lòng nhập mật khẩu để xác nhận';
    if (reason.length > 500) next.reason = 'Lý do tối đa 500 ký tự';
    if (Object.keys(next).length) {
      setErrors(next);
      return;
    }
    setSending(true);
    try {
      await yeuCauDuLieuService.guiYeuCauXoa({ password, reason: reason.trim() || undefined });
      toast.success(`Đã gửi yêu cầu. Quản trị viên sẽ xử lý trong vòng ${ERASURE_SLA_HOURS} giờ.`);
      onSent();
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(err));
    } finally {
      setSending(false);
    }
  };

  return (
    <Modal
      open
      size="sm"
      title="Yêu cầu xóa dữ liệu cá nhân"
      onClose={onClose}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button variant="danger" onClick={submit} loading={sending}>
            Gửi yêu cầu xóa
          </Button>
        </>
      }
    >
      <form
        className="space-y-4"
        noValidate
        onSubmit={(e) => {
          e.preventDefault();
          void submit();
        }}
      >
        <Alert tone="warning">
          Hành động này không thể hoàn tác. Sau khi được duyệt, hồ sơ, giấy tờ định danh và thông tin liên hệ của bạn sẽ bị
          xóa/ẩn danh hóa và tài khoản không thể đăng nhập lại.
        </Alert>
        <Input
          label="Mật khẩu hiện tại"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => {
            setPassword(e.target.value);
            setErrors((s) => ({ ...s, password: '' }));
          }}
          error={errors.password}
          required
        />
        <Textarea
          label="Lý do (không bắt buộc)"
          maxLength={500}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          error={errors.reason}
        />
        <button type="submit" className="hidden" />
      </form>
    </Modal>
  );
}
