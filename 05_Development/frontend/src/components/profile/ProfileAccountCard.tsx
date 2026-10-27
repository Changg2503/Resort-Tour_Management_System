import type { ReactNode } from 'react';
import Badge from '@/components/common/Badge';
import { ACTIVE_STATUS, ROLE } from '@/constants/system.constant';
import { formatDateTime } from '@/lib/format';
import type { MyAccountResponse } from '@/types';

interface ProfileAccountCardProps {
  profile: MyAccountResponse | null;
  /** Dự phòng khi chưa tải được hồ sơ */
  fallbackName: string;
  fallbackEmail?: string;
  fallbackRoles: string[];
}

/** Thẻ tài khoản ở sidebar trang Hồ sơ: avatar chữ cái, tên, email, vai trò, trạng thái, SĐT, ngày tham gia. */
export default function ProfileAccountCard({ profile, fallbackName, fallbackEmail, fallbackRoles }: ProfileAccountCardProps) {
  const displayName = profile?.fullName ?? fallbackName;
  const accountStatus = profile?.status;
  const accountStatusLabel = accountStatus
    ? (ACTIVE_STATUS[accountStatus as keyof typeof ACTIVE_STATUS] ?? accountStatus)
    : 'Không xác định';

  return (
    <div className="rounded-2xl bg-white p-5 shadow-card ring-1 ring-cream-200">
      <div className="flex items-center gap-4">
        <span className="grid h-14 w-14 shrink-0 place-items-center rounded-full bg-navy-900 text-xl font-black text-gold-500">
          {(displayName || '?').charAt(0).toUpperCase()}
        </span>
        <div className="min-w-0">
          <p className="truncate text-lg font-extrabold text-navy-900">{displayName}</p>
          <p className="truncate text-sm text-ink-400">{profile?.email ?? fallbackEmail}</p>
        </div>
      </div>
      <div className="mt-4 flex flex-wrap gap-1.5">
        {(profile?.roles ?? fallbackRoles).map((role) => (
          <Badge key={role} tone="gold">
            {ROLE[role as keyof typeof ROLE] ?? role}
          </Badge>
        ))}
        <Badge tone={accountStatus === 'ACTIVE' ? 'green' : 'amber'}>{accountStatusLabel}</Badge>
      </div>
      <dl className="mt-4 space-y-2 border-t border-cream-200 pt-4 text-sm">
        <InfoRow label="Số điện thoại">{profile?.phone ?? '—'}</InfoRow>
        <InfoRow label="Thành viên từ">{formatDateTime(profile?.createdAt)}</InfoRow>
      </dl>
    </div>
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
