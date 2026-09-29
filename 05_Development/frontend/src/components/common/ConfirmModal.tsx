import { useCallback, useState } from 'react';
import type { ReactNode } from 'react';
import Modal from './Modal';
import Button from './Button';

export interface ConfirmOptions {
  title: string;
  description?: ReactNode;
  confirmLabel?: string;
  cancelLabel?: string;
  /** 'danger' cho hành động phá huỷ/khó hoàn tác (hủy đơn, xóa dữ liệu...), 'primary' cho hành động bình thường */
  tone?: 'danger' | 'primary';
}

interface PendingConfirm extends ConfirmOptions {
  resolve: (result: boolean) => void;
}

/**
 * Hook thay thế window.confirm(): const { confirm, confirmModal } = useConfirm();
 * if (!(await confirm({ title: '...' }))) return;
 * ...
 * return <div>{confirmModal}{...}</div>;
 */
export function useConfirm() {
  const [pending, setPending] = useState<PendingConfirm | null>(null);

  const confirm = useCallback((options: ConfirmOptions) => {
    return new Promise<boolean>((resolve) => {
      setPending({ ...options, resolve });
    });
  }, []);

  const settle = (result: boolean) => {
    pending?.resolve(result);
    setPending(null);
  };

  const confirmModal = (
    <Modal
      open={!!pending}
      title={pending?.title ?? ''}
      onClose={() => settle(false)}
      size="sm"
      footer={
        <>
          <Button variant="outline" onClick={() => settle(false)}>
            {pending?.cancelLabel ?? 'Hủy'}
          </Button>
          <Button variant={pending?.tone === 'danger' ? 'danger' : 'primary'} onClick={() => settle(true)}>
            {pending?.confirmLabel ?? 'Xác nhận'}
          </Button>
        </>
      }
    >
      {pending?.description && <p className="text-sm text-ink-600">{pending.description}</p>}
    </Modal>
  );

  return { confirm, confirmModal };
}
