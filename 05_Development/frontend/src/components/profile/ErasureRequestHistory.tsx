import Badge from '@/components/common/Badge';
import { Spinner } from '@/components/common/Feedback';
import { DATA_REQUEST_STATUS_GUEST } from '@/constants/privacy.constant';
import { formatDateTime } from '@/lib/format';
import type { YeuCauDuLieuResponse } from '@/types';

/** Lịch sử yêu cầu xóa tài khoản của khách (trang Hồ sơ → Quyền riêng tư). history = null: đang tải. */
export default function ErasureRequestHistory({ history }: { history: YeuCauDuLieuResponse[] | null }) {
  return (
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
          {history.map((request) => {
            const statusLabel = DATA_REQUEST_STATUS_GUEST[request.status] ?? {
              text: request.status,
              tone: 'slate' as const,
            };
            return (
              <li key={request.id} className="flex flex-wrap items-start justify-between gap-3 py-3 text-sm">
                <div className="min-w-0">
                  <p className="font-semibold text-navy-900">Xóa dữ liệu cá nhân</p>
                  <p className="text-xs text-ink-400">Gửi lúc {formatDateTime(request.requestedAt)}</p>
                  {request.reason && <p className="mt-1 text-xs text-ink-600">Lý do: {request.reason}</p>}
                  {request.status === 'REJECTED' && request.rejectReason && (
                    <p className="mt-1 text-xs text-red-600">Lý do từ chối: {request.rejectReason}</p>
                  )}
                </div>
                <Badge tone={statusLabel.tone}>{statusLabel.text}</Badge>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
