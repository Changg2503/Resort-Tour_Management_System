/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { toast } from 'sonner';
import Button from '../../components/ui/Button';
import Badge from '../../components/ui/Badge';
import Pagination from '../../components/ui/Pagination';
import { EmptyState, Loading } from '../../components/ui/Feedback';
import { useConfirm } from '../../components/ui/ConfirmModal';
import { StarDisplay } from '../../components/tour/StarRating';
import { danhGiaService } from '../../services/danhGiaService';
import { getErrorMessage } from '../../services/http';
import { classNames, formatDate, formatDateTime, formatNumber } from '../../lib/format';
import type { DanhGiaResponse, ReviewStatus } from '../../types';
import { useAuth } from '../../context/useAuth';

const PAGE_SIZE = 20;

type Tone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue';
const STATUS: Record<ReviewStatus, { text: string; tone: Tone }> = {
  PENDING_MODERATION: { text: 'Chờ duyệt', tone: 'amber' },
  APPROVED: { text: 'Đã duyệt', tone: 'green' },
  HIDDEN: { text: 'Đã ẩn', tone: 'slate' },
};

const FILTERS: { value: ReviewStatus | ''; label: string }[] = [
  { value: 'PENDING_MODERATION', label: 'Chờ duyệt' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'HIDDEN', label: 'Đã ẩn' },
  { value: '', label: 'Tất cả' },
];

/** UC19 — Kiểm duyệt đánh giá tour: Duyệt (hiển thị public) hoặc Ẩn. */
export default function TourReviewPage() {
  const { hasRole } = useAuth();
  const canModerate = hasRole('ADMIN', 'MANAGER');
  const [status, setStatus] = useState<ReviewStatus | ''>('PENDING_MODERATION');
  const [rows, setRows] = useState<DanhGiaResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [updating, setUpdating] = useState<string | null>(null);
  const { confirm, confirmModal } = useConfirm();

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await danhGiaService.getDanhSachAdmin({ status: status || undefined, page, size: PAGE_SIZE });
      setRows(res.data ?? []);
      setTotal(res.total ?? 0);
    } catch (err) {
      toast.error(getErrorMessage(err));
      setRows([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [status, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const moderate = async (r: DanhGiaResponse, approved: boolean) => {
    if (!approved) {
      const ok = await confirm({
        title: 'Ẩn đánh giá này?',
        description: `Đánh giá ${r.rating} sao của ${r.reviewerName} sẽ không hiển thị trên trang tour.`,
        confirmLabel: 'Ẩn đánh giá',
        tone: 'danger',
      });
      if (!ok) return;
    }
    setUpdating(r.id);
    try {
      await danhGiaService.duyetDanhGia(r.id, approved);
      toast.success(approved ? 'Đã duyệt — đánh giá hiển thị công khai' : 'Đã ẩn đánh giá');
      void load();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setUpdating(null);
    }
  };

  return (
    <div className="space-y-6">
      {confirmModal}
      <div>
        <h1 className="text-2xl font-black text-navy-900">Đánh giá tour</h1>
        <p className="mt-1 text-sm text-ink-400">
          {formatNumber(total)} đánh giá · chỉ đánh giá đã duyệt mới hiển thị trên trang tour
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button
            key={f.label}
            onClick={() => {
              setStatus(f.value);
              setPage(0);
            }}
            className={classNames(
              'rounded-full px-4 py-1.5 text-sm font-bold ring-1 transition',
              status === f.value
                ? 'bg-navy-900 text-white ring-navy-900'
                : 'bg-white text-ink-600 ring-cream-300 hover:ring-navy-900'
            )}
          >
            {f.label}
          </button>
        ))}
      </div>

      {loading ? (
        <Loading />
      ) : rows.length === 0 ? (
        <EmptyState
          title={status === 'PENDING_MODERATION' ? 'Không có đánh giá chờ duyệt' : 'Chưa có đánh giá'}
          description="Đánh giá mới từ khách sau khi hoàn thành tour sẽ xuất hiện tại đây."
        />
      ) : (
        <ul className="space-y-4">
          {rows.map((r) => {
            const st = STATUS[r.status];
            return (
              <li key={r.id} className="rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <StarDisplay value={r.rating} />
                      <Badge tone={st.tone}>{st.text}</Badge>
                    </div>
                    <p className="mt-2 text-sm font-bold text-navy-900">
                      {r.tourName ?? 'Tour đã xóa'}
                      {r.tourCode && <span className="ml-2 font-mono text-xs text-ink-400">{r.tourCode}</span>}
                    </p>
                    <p className="mt-0.5 text-xs text-ink-400">
                      {r.reviewerName}
                      {r.reviewerEmail ? ` · ${r.reviewerEmail}` : ''}
                      {r.bookingCode ? ` · ${r.bookingCode}` : ''}
                      {r.departureDate ? ` · tour ngày ${formatDate(r.departureDate)}` : ''}
                    </p>
                  </div>
                  <p className="text-xs text-ink-400">Gửi lúc {formatDateTime(r.createdAt)}</p>
                </div>

                <p className="mt-3 whitespace-pre-line rounded-xl bg-cream-50 p-3 text-sm text-ink-600">
                  {r.comment || <span className="italic text-ink-400">(Khách không để lại nhận xét)</span>}
                </p>

                <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
                  <p className="text-xs text-ink-400">
                    {r.moderatedAt
                      ? `Kiểm duyệt bởi ${r.moderatedByName ?? '—'} lúc ${formatDateTime(r.moderatedAt)}`
                      : 'Chưa kiểm duyệt'}
                  </p>
                  {canModerate && <div className="flex gap-2">
                    {r.status !== 'HIDDEN' && (
                      <Button
                        size="sm"
                        variant="ghost"
                        loading={updating === r.id}
                        onClick={() => moderate(r, false)}
                      >
                        Ẩn
                      </Button>
                    )}
                    {r.status !== 'APPROVED' && (
                      <Button size="sm" loading={updating === r.id} onClick={() => moderate(r, true)}>
                        Duyệt
                      </Button>
                    )}
                  </div>}
                </div>
              </li>
            );
          })}
        </ul>
      )}

      <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
    </div>
  );
}
