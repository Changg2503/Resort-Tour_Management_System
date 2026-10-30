import ActionButton from '@/components/common/ActionButton';
import Badge from '@/components/common/Badge';
import { ACCOUNT_ROLE_TONE, ACCOUNT_STATUS_LABEL } from '@/constants/account.constant';
import { isGuestAccount, isTempLocked, nextStatusAction } from '@/lib/account';
import { formatDateTime } from '@/lib/format';
import type { StaffResponse } from '@/types';

interface AccountRowProps {
  account: StaffResponse;
  self: boolean;
  manageable: boolean;
  busy: boolean;
  roleName: (code: string | null) => string;
  onEdit: (account: StaffResponse) => void;
  onChangeRole: (account: StaffResponse) => void;
  onToggleStatus: (account: StaffResponse) => void;
  onResetPassword: (account: StaffResponse) => void;
}

/**
 * 1 dòng tài khoản. Khách hàng chỉ có Vô hiệu hóa / Kích hoạt (backend cũng chặn sửa / đổi vai trò / reset);
 * BR-BIZ-06: không tự đổi vai trò / khóa / reset chính mình.
 */
export default function AccountRow({
  account,
  self,
  manageable,
  busy,
  roleName,
  onEdit,
  onChangeRole,
  onToggleStatus,
  onResetPassword,
}: AccountRowProps) {
  const isGuest = isGuestAccount(account);
  const tempLocked = isTempLocked(account);
  const statusLabel = ACCOUNT_STATUS_LABEL[account.status] ?? { text: account.status, tone: 'slate' as const };
  const statusAction = nextStatusAction(account);

  return (
    <tr className="transition hover:bg-cream-50">
      {/* Email ẩn danh (sha256@anonymized.local) rất dài -> giới hạn độ rộng, xuống dòng */}
      <td className="max-w-72 px-4 py-3">
        <p className="wrap-break-word font-bold text-navy-900">
          {account.fullName}
          {self && <span className="ml-2 text-xs font-semibold text-gold-600">(bạn)</span>}
        </p>
        <p className="break-all text-xs text-ink-400">{account.email}</p>
      </td>
      <td className="px-4 py-3 text-ink-600">{account.phone ?? '—'}</td>
      <td className="px-4 py-3">
        {account.role ? (
          <Badge tone={ACCOUNT_ROLE_TONE[account.role] ?? 'slate'}>{roleName(account.role)}</Badge>
        ) : (
          '—'
        )}
      </td>
      <td className="px-4 py-3">
        <div className="flex flex-wrap gap-1.5">
          <Badge tone={statusLabel.tone}>{statusLabel.text}</Badge>
          {tempLocked && account.status === 'ACTIVE' && (
            <Badge tone="amber">Khóa tạm đến {formatDateTime(account.lockedUntil)}</Badge>
          )}
          {account.mustChangePassword && <Badge tone="blue">Chờ đổi mật khẩu</Badge>}
        </div>
      </td>
      <td className="whitespace-nowrap px-4 py-3 text-xs text-ink-400">{formatDateTime(account.lastLoginAt)}</td>
      <td className="px-4 py-3 text-right">
        <div className="flex flex-wrap justify-end gap-1.5">
          {(manageable || self) && !isGuest && <ActionButton onClick={() => onEdit(account)}>Sửa</ActionButton>}
          {manageable && !self && (
            <>
              {!isGuest && <ActionButton onClick={() => onChangeRole(account)}>Đổi vai trò</ActionButton>}
              <ActionButton
                tone={statusAction.disabling ? 'danger' : 'success'}
                disabled={busy}
                onClick={() => onToggleStatus(account)}
              >
                {statusAction.label}
              </ActionButton>
              {!isGuest && (
                <ActionButton disabled={busy} onClick={() => onResetPassword(account)}>
                  Reset mật khẩu
                </ActionButton>
              )}
            </>
          )}
        </div>
      </td>
    </tr>
  );
}
