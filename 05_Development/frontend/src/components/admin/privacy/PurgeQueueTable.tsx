import Pagination from '@/components/common/Pagination';
import { useNow } from '@/hooks/useNow';
import type { HangChoXoaResponse, PurgeReasonMode } from '@/types';
import PurgeQueueRow from './PurgeQueueRow';

interface PurgeQueueTableProps {
  rows: HangChoXoaResponse[];
  loading: boolean;
  page: number;
  pageSize: number;
  total: number;
  isAdmin: boolean;
  busyId: string | null;
  onPageChange: (page: number) => void;
  onReason: (entry: HangChoXoaResponse, mode: PurgeReasonMode) => void;
  onRelease: (entry: HangChoXoaResponse) => void;
  onPurgeNow: (entry: HangChoXoaResponse) => void;
  onViewDetail: (entry: HangChoXoaResponse) => void;
  /** id dòng đang tải chi tiết đơn */
  loadingDetailId: string | null;
}

/** Bảng hàng chờ xóa dữ liệu + phân trang; đếm ngược cập nhật mỗi phút. */
export default function PurgeQueueTable({
  rows,
  loading,
  page,
  pageSize,
  total,
  isAdmin,
  busyId,
  onPageChange,
  onReason,
  onRelease,
  onPurgeNow,
  onViewDetail,
  loadingDetailId,
}: PurgeQueueTableProps) {
  const now = useNow();

  return (
    <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
      <div className={`scroll-thin overflow-x-auto ${loading ? 'opacity-60' : ''}`}>
        <table className="w-full min-w-4xl text-left text-sm">
          <thead className="bg-cream-100 text-[11px] uppercase tracking-wider text-ink-400">
            <tr>
              <th className="px-4 py-3 font-bold">Đơn</th>
              <th className="px-4 py-3 font-bold">Kết thúc vì</th>
              <th className="px-4 py-3 font-bold">Vào hàng chờ</th>
              <th className="px-4 py-3 font-bold">Hạn xóa</th>
              <th className="px-4 py-3 font-bold">Trạng thái</th>
              <th className="px-4 py-3 text-right font-bold">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-cream-200">
            {rows.map((entry) => (
              <PurgeQueueRow
                key={entry.id}
                entry={entry}
                now={now}
                isAdmin={isAdmin}
                busy={busyId === entry.id}
                onReason={onReason}
                onRelease={onRelease}
                onPurgeNow={onPurgeNow}
                onViewDetail={onViewDetail}
                loadingDetail={loadingDetailId === entry.id}
              />
            ))}
          </tbody>
        </table>
      </div>
      <div className="border-t border-cream-100 px-4 pb-4">
        <Pagination page={page} size={pageSize} total={total} onChange={onPageChange} />
      </div>
    </div>
  );
}
