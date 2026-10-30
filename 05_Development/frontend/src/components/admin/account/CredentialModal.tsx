import { toast } from 'sonner';
import ActionButton from '@/components/common/ActionButton';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';
import type { StaffCredential } from '@/types';

/** Dev mode: hiện mật khẩu tạm sau khi tạo / reset tài khoản (production chỉ gửi qua email). */
export default function CredentialModal({ credential, onClose }: { credential: StaffCredential | null; onClose: () => void }) {
  const copyPassword = () => {
    void navigator.clipboard
      ?.writeText(credential?.staff.temporaryPassword ?? '')
      .then(() => toast.success('Đã sao chép'));
  };

  return (
    <Modal
      open={!!credential}
      size="sm"
      title={credential?.title ?? ''}
      subtitle="Chế độ phát triển: mật khẩu tạm hiển thị để thử nghiệm (production chỉ gửi qua email)"
      onClose={onClose}
      footer={<Button onClick={onClose}>Đóng</Button>}
    >
      {credential && (
        <div className="space-y-3 text-sm">
          <p className="text-ink-600">
            Email đăng nhập: <b className="text-navy-900">{credential.staff.email}</b>
          </p>
          <div className="flex items-center justify-between gap-3 rounded-xl bg-cream-100 px-4 py-3">
            <code className="font-mono text-base font-bold tracking-wider text-navy-900">
              {credential.staff.temporaryPassword}
            </code>
            <ActionButton onClick={copyPassword}>Sao chép</ActionButton>
          </div>
          <p className="text-xs text-ink-400">Nhân viên phải đổi mật khẩu này ở lần đăng nhập đầu tiên.</p>
        </div>
      )}
    </Modal>
  );
}
