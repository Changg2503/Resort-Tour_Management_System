import { useState } from 'react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';
import { Textarea } from '@/components/common/Field';
import PasswordInput from '@/components/common/PasswordInput';
import { Alert } from '@/components/common/Feedback';
import { ERASURE_SLA_HOURS } from '@/constants/privacy.constant';
import { getErrorMessage, getFieldErrors } from '@/services/http';
import { yeuCauDuLieuService } from '@/services/yeuCauDuLieuService';

/** UC05 — khách gửi yêu cầu xóa tài khoản: nhập lại mật khẩu (sai nhiều lần bị khóa tạm như đăng nhập). */
export default function ErasureRequestModal({ onClose, onSent }: { onClose: () => void; onSent: () => void }) {
  const [password, setPassword] = useState('');
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [sending, setSending] = useState(false);

  const submit = async () => {
    const nextErrors: Record<string, string> = {};
    if (!password) nextErrors.password = 'Vui lòng nhập mật khẩu để xác nhận';
    if (reason.length > 500) nextErrors.reason = 'Lý do tối đa 500 ký tự';
    if (Object.keys(nextErrors).length) {
      setErrors(nextErrors);
      return;
    }
    setSending(true);
    try {
      await yeuCauDuLieuService.guiYeuCauXoa({ password, reason: reason.trim() || undefined });
      toast.success(`Đã gửi yêu cầu. Quản trị viên sẽ xử lý trong vòng ${ERASURE_SLA_HOURS} giờ.`);
      onSent();
    } catch (apiError) {
      const fieldErrors = getFieldErrors(apiError);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(apiError));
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
        onSubmit={(event) => {
          event.preventDefault();
          void submit();
        }}
      >
        <Alert tone="warning">
          Hành động này không thể hoàn tác. Sau khi được duyệt, hồ sơ, giấy tờ định danh và thông tin liên hệ của bạn sẽ bị
          xóa/ẩn danh hóa và tài khoản không thể đăng nhập lại.
        </Alert>
        <PasswordInput
          label="Mật khẩu hiện tại"
          autoComplete="current-password"
          value={password}
          onChange={(event) => {
            setPassword(event.target.value);
            setErrors((current) => ({ ...current, password: '' }));
          }}
          error={errors.password}
          required
        />
        <Textarea
          label="Lý do (không bắt buộc)"
          maxLength={500}
          value={reason}
          onChange={(event) => setReason(event.target.value)}
          error={errors.reason}
        />
        <button type="submit" className="hidden" />
      </form>
    </Modal>
  );
}
