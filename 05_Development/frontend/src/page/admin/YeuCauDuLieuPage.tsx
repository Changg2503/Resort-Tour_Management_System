import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import Modal from '@/components/common/Modal';
import { Textarea } from '@/components/common/Field';
import { Alert, EmptyState, Loading } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import { useAuth } from '../../context/useAuth';
import { getErrorMessage } from '../../services/http';
import { formatDateTime } from '../../lib/format';
import {
  ERASURE_SLA_HOURS,
  yeuCauDuLieuService,
  type DataRequestStatus,
  type YeuCauDuLieuResponse,
} from '../../services/yeuCauDuLieuService';

/**
 * UC05 — Quản lý yêu cầu xóa dữ liệu cá nhân (NĐ 356/2025).
 * ADMIN, MANAGER xem; chỉ ADMIN duyệt/từ chối (BR-LEGAL-06 — backend kiểm tra lại).
 */
type Tone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue';

const STATUS_LABEL: Record<DataRequestStatus, { text: string; tone: Tone }> = {
  RECEIVED: { text: 'Chờ duyệt', tone: 'amber' },
  PROCESSING: { text: 'Đang thực thi', tone: 'blue' },
  COMPLETED: { text: 'Đã ẩn danh hóa', tone: 'green' },
  REJECTED: { text: 'Đã từ chối', tone: 'red' },
};

const FILTER_CLASS =
  'w-full rounded-xl border border-cream-300 px-3 py-2.5 text-sm focus:border-gold-500 focus:outline-none';

interface ListResult {
  key: string;
  rows: YeuCauDuLieuResponse[];
}

/** Hạn phải xử lý: RECEIVED -> gửi + 72h (EF05-B); PROCESSING -> dueAt (BR-LEGAL-03). */
function deadlineOf(r: YeuCauDuLieuResponse): string | null {
  if (r.status === 'RECEIVED') {
    const d = new Date(r.requestedAt);
    if (Number.isNaN(d.getTime())) return null;
    return new Date(d.getTime() + ERASURE_SLA_HOURS * 3600_000).toISOString();
  }
  if (r.status === 'PROCESSING') return r.dueAt ?? null;
  return null;
}

function isPastDue(r: YeuCauDuLieuResponse): boolean {
  if (r.overdue) return true;
  return r.status === 'PROCESSING' && !!r.dueAt && new Date(r.dueAt).getTime() < Date.now();
}

export default function YeuCauDuLieuPage() {
  const { hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');
  const { confirm, confirmModal } = useConfirm();

  const [status, setStatus] = useState<DataRequestStatus | ''>('');
  const [reloadTick, setReloadTick] = useState(0);
  const [result, setResult] = useState<ListResult | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [rejectTarget, setRejectTarget] = useState<YeuCauDuLieuResponse | null>(null);

  const queryKey = `${status}|${reloadTick}`;
  const loading = result?.key !== queryKey;

  useEffect(() => {
    let alive = true;
    yeuCauDuLieuService
      .layTatCaYeuCauAdmin(status)
      .then((rows) => alive && setResult({ key: queryKey, rows }))
      .catch((err) => {
        if (!alive) return;
        toast.error(getErrorMessage(err));
        setResult({ key: queryKey, rows: [] });
      });
    return () => {
      alive = false;
    };
  }, [status, queryKey]);

  const reload = () => setReloadTick((t) => t + 1);
  const rows = result?.rows ?? [];
  const overdueCount = rows.filter(isPastDue).length;

  const approve = async (r: YeuCauDuLieuResponse) => {
    const ok = await confirm({
      title: 'Duyệt yêu cầu xóa dữ liệu',
      description: (
        <>
          Hệ thống sẽ <b>ẩn danh hóa ngay</b> dữ liệu cá nhân của khách <b>{r.nguoiDungHoTen || r.nguoiDungEmail}</b>: xóa
          hồ sơ &amp; ảnh giấy tờ, thông tin liên hệ trên đặt phòng, thu hồi đồng ý và khóa tài khoản. Chứng từ kế toán
          được giữ lại. Thao tác không thể hoàn tác.
        </>
      ),
      confirmLabel: 'Duyệt & thực thi',
      tone: 'danger',
    });
    if (!ok) return;
    setBusyId(r.id);
    try {
      const res = await yeuCauDuLieuService.duyetYeuCau(r.id);
      if (res.status === 'COMPLETED') toast.success('Đã duyệt và ẩn danh hóa dữ liệu');
      else toast.warning('Đã duyệt; thực thi chưa thành công, hệ thống sẽ tự thử lại (hạn 72 giờ)');
      reload();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-6">
      {confirmModal}

      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Yêu cầu xóa dữ liệu cá nhân</h1>
          <p className="mt-1 text-sm text-ink-400">
            NĐ 356/2025 — xét duyệt trong {ERASURE_SLA_HOURS} giờ, thực thi trong {ERASURE_SLA_HOURS} giờ kể từ khi duyệt.
            Hồ sơ lưu trú (Luật Cư trú) và chứng từ kế toán được giữ lại.
          </p>
        </div>
        <div className="flex items-end gap-3">
          <div className="w-48">
            <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
              Trạng thái
            </label>
            <select
              value={status}
              onChange={(e) => setStatus(e.target.value as DataRequestStatus | '')}
              className={FILTER_CLASS}
            >
              <option value="">Tất cả</option>
              {(Object.keys(STATUS_LABEL) as DataRequestStatus[]).map((s) => (
                <option key={s} value={s}>
                  {STATUS_LABEL[s].text}
                </option>
              ))}
            </select>
          </div>
          <Button variant="outline" onClick={reload}>
            Tải lại
          </Button>
        </div>
      </div>

      {overdueCount > 0 && (
        <Alert tone="warning">
          Có {overdueCount} yêu cầu đã quá hạn {ERASURE_SLA_HOURS} giờ — cần xử lý ngay để tuân thủ NĐ 356/2025.
        </Alert>
      )}

      {loading && !result ? (
        <Loading />
      ) : rows.length === 0 ? (
        <EmptyState title="Không có yêu cầu nào" description="Chưa có yêu cầu xóa dữ liệu phù hợp bộ lọc." />
      ) : (
        <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
          <div className={`scroll-thin overflow-x-auto ${loading ? 'opacity-60' : ''}`}>
            <table className="w-full min-w-4xl text-left text-sm">
              <thead className="bg-cream-100 text-[11px] uppercase tracking-wider text-ink-400">
                <tr>
                  <th className="px-4 py-3 font-bold">Khách hàng</th>
                  <th className="px-4 py-3 font-bold">Lý do</th>
                  <th className="px-4 py-3 font-bold">Gửi lúc</th>
                  <th className="px-4 py-3 font-bold">Hạn xử lý (72h)</th>
                  <th className="px-4 py-3 font-bold">Trạng thái</th>
                  <th className="px-4 py-3 text-right font-bold">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-cream-200">
                {rows.map((r) => {
                  const s = STATUS_LABEL[r.status] ?? { text: r.status, tone: 'slate' as Tone };
                  const pastDue = isPastDue(r);
                  return (
                    <tr key={r.id} className="align-top transition hover:bg-cream-50">
                      <td className="px-4 py-3">
                        <p className="font-bold text-navy-900">{r.nguoiDungHoTen || '—'}</p>
                        <p className="text-xs text-ink-400">{r.nguoiDungEmail}</p>
                      </td>
                      <td className="max-w-64 px-4 py-3 text-xs text-ink-600">
                        {r.reason || <span className="text-ink-400">—</span>}
                        {r.status === 'REJECTED' && r.rejectReason && (
                          <p className="mt-1 text-red-600">Từ chối: {r.rejectReason}</p>
                        )}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-xs text-ink-400">{formatDateTime(r.requestedAt)}</td>
                      <td className="whitespace-nowrap px-4 py-3 text-xs">
                        {deadlineOf(r) ? (
                          <span className={pastDue ? 'font-bold text-red-600' : 'text-ink-600'}>
                            {formatDateTime(deadlineOf(r))}
                          </span>
                        ) : (
                          <span className="text-ink-400">
                            {r.processedAt ? `Xử lý ${formatDateTime(r.processedAt)}` : '—'}
                          </span>
                        )}
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap gap-1.5">
                          <Badge tone={s.tone}>{s.text}</Badge>
                          {pastDue && <Badge tone="red">Quá hạn</Badge>}
                          {r.escalatedAt && r.status === 'RECEIVED' && <Badge tone="amber">Đã cảnh báo</Badge>}
                        </div>
                        {r.processedByEmail && (
                          <p className="mt-1 text-[11px] text-ink-400">bởi {r.processedByEmail}</p>
                        )}
                      </td>
                      <td className="px-4 py-3 text-right">
                        {isAdmin && r.status === 'RECEIVED' && (
                          <div className="flex justify-end gap-1.5">
                            <button
                              onClick={() => approve(r)}
                              disabled={busyId === r.id}
                              className="rounded-lg border border-emerald-200 px-2.5 py-1.5 text-xs font-bold text-emerald-700 transition hover:bg-emerald-50 disabled:opacity-50"
                            >
                              {busyId === r.id ? 'Đang xử lý…' : 'Duyệt'}
                            </button>
                            <button
                              onClick={() => setRejectTarget(r)}
                              disabled={busyId === r.id}
                              className="rounded-lg border border-red-200 px-2.5 py-1.5 text-xs font-bold text-red-600 transition hover:bg-red-50 disabled:opacity-50"
                            >
                              Từ chối
                            </button>
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {rejectTarget && (
        <RejectModal
          key={rejectTarget.id}
          request={rejectTarget}
          onClose={() => setRejectTarget(null)}
          onDone={() => {
            setRejectTarget(null);
            toast.success('Đã từ chối yêu cầu và thông báo cho khách');
            reload();
          }}
        />
      )}
    </div>
  );
}

function RejectModal({
  request,
  onClose,
  onDone,
}: {
  request: YeuCauDuLieuResponse;
  onClose: () => void;
  onDone: () => void;
}) {
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const submit = async () => {
    const r = reason.trim();
    if (!r) return setError('Vui lòng nhập lý do từ chối');
    if (r.length > 500) return setError('Lý do tối đa 500 ký tự');
    setSaving(true);
    try {
      await yeuCauDuLieuService.tuChoiYeuCau(request.id, r);
      onDone();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      size="sm"
      title="Từ chối yêu cầu xóa dữ liệu"
      subtitle={request.nguoiDungHoTen || request.nguoiDungEmail}
      onClose={onClose}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button variant="danger" onClick={submit} loading={saving}>
            Từ chối
          </Button>
        </>
      }
    >
      <Textarea
        label="Lý do từ chối (gửi cho khách)"
        maxLength={500}
        value={reason}
        onChange={(e) => {
          setReason(e.target.value);
          setError('');
        }}
        error={error}
        required
      />
    </Modal>
  );
}
