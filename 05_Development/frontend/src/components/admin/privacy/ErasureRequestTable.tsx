import ActionButton from '@/components/common/ActionButton';
import Badge from '@/components/common/Badge';
import Pagination from '@/components/common/Pagination';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { DATA_REQUEST_STATUS_ADMIN } from '@/constants/privacy.constant';
import { formatDateTime } from '@/lib/format';
import { erasureDeadline, isErasurePastDue } from '@/lib/privacy';
import type { YeuCauDuLieuResponse } from '@/types';

interface ErasureRequestTableProps {
  rows: YeuCauDuLieuResponse[];
  loading: boolean;
  page: number;
  pageSize: number;
  total: number;
  isAdmin: boolean;
  busyId: string | null;
  onPageChange: (page: number) => void;
  onApprove: (request: YeuCauDuLieuResponse) => void;
  onReject: (request: YeuCauDuLieuResponse) => void;
}

/** Bảng yêu cầu xóa tài khoản (UC05) + phân trang. Cột Khách hàng / Lý do giới hạn độ rộng, tự xuống dòng. */
export default function ErasureRequestTable({
  rows,
  loading,
  page,
  pageSize,
  total,
  isAdmin,
  busyId,
  onPageChange,
  onApprove,
  onReject,
}: ErasureRequestTableProps) {
  return (
    <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
      <div className={loading ? 'opacity-60' : ''}>
        <Table className="min-w-4xl table-fixed text-left">
          <TableHeader className="bg-cream-100 text-[11px] uppercase tracking-wider [&_th]:text-ink-400">
            <TableRow className="hover:bg-transparent">
              <TableHead className="w-64">Khách hàng</TableHead>
              <TableHead className="w-56">Lý do</TableHead>
              <TableHead>Gửi lúc</TableHead>
              <TableHead>Hạn xử lý (72h)</TableHead>
              <TableHead>Trạng thái</TableHead>
              <TableHead className="text-right">Thao tác</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {rows.map((request) => {
              const statusLabel = DATA_REQUEST_STATUS_ADMIN[request.status] ?? {
                text: request.status,
                tone: 'slate' as const,
              };
              const pastDue = isErasurePastDue(request);
              const deadline = erasureDeadline(request);
              const busy = busyId === request.id;
              return (
                <TableRow key={request.id} className="[&_td]:align-top">
                  {/* Email ẩn danh (sha256@anonymized.local) rất dài -> cho xuống dòng ở bất kỳ ký tự nào */}
                  <TableCell className="whitespace-normal">
                    <p className="wrap-break-word font-bold text-navy-900">{request.nguoiDungHoTen || '—'}</p>
                    <p className="break-all text-xs text-ink-400">{request.nguoiDungEmail}</p>
                  </TableCell>
                  <TableCell className="wrap-break-word whitespace-normal text-xs text-ink-600">
                    {request.reason || <span className="text-ink-400">—</span>}
                    {request.status === 'REJECTED' && request.rejectReason && (
                      <p className="mt-1 text-red-600">Từ chối: {request.rejectReason}</p>
                    )}
                  </TableCell>
                  <TableCell className="text-xs text-ink-400">{formatDateTime(request.requestedAt)}</TableCell>
                  <TableCell className="text-xs">
                    {deadline ? (
                      <span className={pastDue ? 'font-bold text-red-600' : 'text-ink-600'}>{formatDateTime(deadline)}</span>
                    ) : (
                      <span className="text-ink-400">
                        {request.processedAt ? `Xử lý ${formatDateTime(request.processedAt)}` : '—'}
                      </span>
                    )}
                  </TableCell>
                  <TableCell className="whitespace-normal">
                    <div className="flex flex-wrap gap-1.5">
                      <Badge tone={statusLabel.tone}>{statusLabel.text}</Badge>
                      {pastDue && <Badge tone="red">Quá hạn</Badge>}
                      {request.escalatedAt && request.status === 'RECEIVED' && <Badge tone="amber">Đã cảnh báo</Badge>}
                    </div>
                    {(request.processedByName || request.processedByEmail) && (
                      <p className="mt-1 break-all text-[11px] text-ink-400">
                        <span className="font-bold">Bởi: </span>
                        {request.processedByName && <span className="text-ink-600">{request.processedByName}</span>}
                        {request.processedByEmail && (
                          <span className="block">{request.processedByEmail}</span>
                        )}
                      </p>
                    )}
                  </TableCell>
                  <TableCell className="text-right">
                    {isAdmin && request.status === 'RECEIVED' && (
                      <div className="flex justify-end gap-1.5">
                        <ActionButton tone="success" disabled={busy} onClick={() => onApprove(request)}>
                          {busy ? 'Đang xử lý…' : 'Duyệt'}
                        </ActionButton>
                        <ActionButton tone="danger" disabled={busy} onClick={() => onReject(request)}>
                          Từ chối
                        </ActionButton>
                      </div>
                    )}
                  </TableCell>
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      </div>
      <div className="border-t border-cream-100 px-4 pb-4">
        <Pagination page={page} size={pageSize} total={total} onChange={onPageChange} />
      </div>
    </div>
  );
}
