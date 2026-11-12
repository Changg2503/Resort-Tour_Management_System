import { FileText } from 'lucide-react';
import ActionButton from '@/components/common/ActionButton';
import { hasBookingDetail } from '@/hooks/usePurgeBookingDetail';
import Badge from '@/components/common/Badge';
import { PURGE_STATUS_LABEL, PURGE_TARGET_LABEL, PURGE_TRIGGER_LABEL, PURGE_URGENT_MS } from '@/constants/privacy.constant';
import { formatDateTime, formatTimeLeft } from '@/lib/format';
import type { HangChoXoaResponse, PurgeReasonMode } from '@/types';

interface PurgeQueueRowProps {
  entry: HangChoXoaResponse;
  now: number;
  isAdmin: boolean;
  busy: boolean;
  onReason: (entry: HangChoXoaResponse, mode: PurgeReasonMode) => void;
  onRelease: (entry: HangChoXoaResponse) => void;
  onPurgeNow: (entry: HangChoXoaResponse) => void;
  /** Bấm mã đơn -> mở modal chi tiết đơn */
  onViewDetail: (entry: HangChoXoaResponse) => void;
  loadingDetail: boolean;
}

/**
 * 1 dòng của bảng hàng chờ. Nút theo vai trò: lễ tân / quản lý = Yêu cầu xóa ngay, Tạm hoãn, Gỡ hoãn;
 * Admin = Tạm hoãn, Gỡ hoãn, Xóa ngay (backend kiểm tra lại quyền).
 */
export default function PurgeQueueRow({
  entry,
  now,
  isAdmin,
  busy,
  onReason,
  onRelease,
  onPurgeNow,
  onViewDetail,
  loadingDetail,
}: PurgeQueueRowProps) {
  const statusLabel = PURGE_STATUS_LABEL[entry.status];
  const timeLeft = formatTimeLeft(entry.dueAt, now);
  const urgent = new Date(entry.dueAt).getTime() - now < PURGE_URGENT_MS;
  const requested = entry.status === 'SCHEDULED' && !!entry.purgeRequestedAt;

  return (
    <tr className={`align-top transition hover:bg-cream-50 ${requested ? 'bg-red-50/40' : ''}`}>
      <td className="px-4 py-3">
        {entry.bookingCode && hasBookingDetail(entry) ? (
          <button
            type="button"
            onClick={() => onViewDetail(entry)}
            disabled={loadingDetail}
            className="inline-flex items-center gap-1 rounded-md border border-emerald-200 bg-emerald-50 px-2 py-0.5 font-mono text-xs font-black text-emerald-800 transition hover:bg-emerald-100 disabled:opacity-60"
          >
            <FileText size={12} className="text-emerald-600" /> #{entry.bookingCode}
          </button>
        ) : (
          <p className="font-mono text-xs font-black text-navy-900">{entry.bookingCode ?? '—'}</p>
        )}
        <p className="mt-0.5 text-xs text-ink-400">{PURGE_TARGET_LABEL[entry.targetType] ?? entry.targetType}</p>
      </td>
      <td className="px-4 py-3 text-xs text-ink-600">{PURGE_TRIGGER_LABEL[entry.triggerStatus] ?? entry.triggerStatus}</td>
      <td className="whitespace-nowrap px-4 py-3 text-xs text-ink-400">{formatDateTime(entry.enqueuedAt)}</td>
      <td className="whitespace-nowrap px-4 py-3 text-xs">
        {entry.status === 'PURGED' ? (
          <span className="text-ink-400">
            Xóa lúc {formatDateTime(entry.purgedAt)}
            <br />
            {entry.purgedByName ? `bởi ${entry.purgedByName}` : 'tự động'}
          </span>
        ) : (
          <>
            <span className="text-ink-600">{formatDateTime(entry.dueAt)}</span>
            {entry.status === 'SCHEDULED' && (
              <p className={urgent ? 'font-bold text-red-600' : 'text-ink-400'}>
                {timeLeft ?? 'Đã tới hạn — xóa ở lượt chạy kế tiếp'}
              </p>
            )}
          </>
        )}
      </td>
      <td className="max-w-72 px-4 py-3">
        <div className="flex flex-wrap gap-1.5">
          <Badge tone={statusLabel.tone}>{statusLabel.text}</Badge>
          {requested && <Badge tone="red">Khách yêu cầu xóa ngay</Badge>}
        </div>
        {requested && (
          <p className="mt-1 text-xs text-ink-600">
            Xác minh: {entry.purgeRequestNote}
            <span className="block text-[11px] text-ink-400">
              {entry.purgeRequestedByName ?? '—'} · {formatDateTime(entry.purgeRequestedAt)}
            </span>
          </p>
        )}
        {entry.status === 'ON_HOLD' && (
          <p className="mt-1 text-xs text-ink-600">
            {entry.holdReason}
            {entry.heldByName && (
              <span className="block text-[11px] text-ink-400">
                {entry.heldByName} · {formatDateTime(entry.heldAt)}
              </span>
            )}
          </p>
        )}
        {entry.lastError && entry.status !== 'PURGED' && (
          <p className="mt-1 text-[11px] text-red-600" title={entry.lastError}>
            Chưa xóa được{entry.attempts > 0 ? ` (${entry.attempts} lần)` : ''}: {entry.lastError}
          </p>
        )}
      </td>
      <td className="px-4 py-3 text-right">
        <div className="flex justify-end gap-1.5">
          {!isAdmin && entry.status === 'SCHEDULED' && !requested && (
            <ActionButton tone="danger" disabled={busy} onClick={() => onReason(entry, 'request')}>
              Yêu cầu xóa ngay
            </ActionButton>
          )}
          {entry.status === 'SCHEDULED' && (
            <ActionButton disabled={busy} onClick={() => onReason(entry, 'hold')}>
              Tạm hoãn
            </ActionButton>
          )}
          {entry.status === 'ON_HOLD' && (
            <>
              <ActionButton disabled={busy} onClick={() => onReason(entry, 'hold')}>
                Sửa lý do
              </ActionButton>
              <ActionButton disabled={busy} onClick={() => onRelease(entry)}>
                Gỡ hoãn
              </ActionButton>
            </>
          )}
          {isAdmin && entry.status === 'SCHEDULED' && (
            <ActionButton tone="danger" disabled={busy} onClick={() => onPurgeNow(entry)}>
              Xóa ngay
            </ActionButton>
          )}
        </div>
      </td>
    </tr>
  );
}
