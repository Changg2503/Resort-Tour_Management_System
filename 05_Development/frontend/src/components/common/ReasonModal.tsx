import { useState } from 'react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';
import { Textarea } from '@/components/common/Field';
import { getErrorMessage } from '@/services/http';
import type { ReasonModalCopy } from '@/types';

interface ReasonModalProps {
  copy: ReasonModalCopy;
  subtitle?: string;
  /** Giá trị ban đầu (vd sửa lý do tạm hoãn đang có) */
  initialValue?: string;
  maxLength?: number;
  submitVariant?: 'primary' | 'danger';
  /** Gọi API; ném lỗi thì modal giữ nguyên và báo lỗi */
  onSubmit: (reason: string) => Promise<unknown>;
  onDone: () => void;
  onClose: () => void;
}

/**
 * Modal nhập 1 lý do bắt buộc (từ chối yêu cầu, tạm hoãn, ghi chú xác minh…).
 * Tự kiểm tra rỗng / độ dài, hiện lỗi API qua toast.
 */
export default function ReasonModal({
  copy,
  subtitle,
  initialValue = '',
  maxLength = 255,
  submitVariant = 'primary',
  onSubmit,
  onDone,
  onClose,
}: ReasonModalProps) {
  const [reason, setReason] = useState(initialValue);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const submit = async () => {
    const trimmedReason = reason.trim();
    if (!trimmedReason) return setError(copy.empty);
    if (trimmedReason.length > maxLength) return setError(`Tối đa ${maxLength} ký tự`);
    setSaving(true);
    try {
      await onSubmit(trimmedReason);
      onDone();
    } catch (apiError) {
      toast.error(getErrorMessage(apiError));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      size="sm"
      title={copy.title}
      subtitle={subtitle}
      onClose={onClose}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button variant={submitVariant} onClick={submit} loading={saving}>
            {copy.submit}
          </Button>
        </>
      }
    >
      <div className="space-y-3">
        {copy.intro && <p className="text-sm text-ink-600">{copy.intro}</p>}
        <Textarea
          label={copy.label}
          placeholder={copy.placeholder}
          maxLength={maxLength}
          value={reason}
          onChange={(event) => {
            setReason(event.target.value);
            setError('');
          }}
          error={error}
          required
        />
      </div>
    </Modal>
  );
}
