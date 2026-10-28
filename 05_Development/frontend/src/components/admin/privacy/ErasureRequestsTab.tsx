import Button from '@/components/common/Button';
import FilterField from '@/components/common/FilterField';
import ReasonModal from '@/components/common/ReasonModal';
import { Alert, EmptyState, Loading } from '@/components/common/Feedback';
import { DATA_REQUEST_STATUS_ADMIN, ERASURE_REJECT_COPY, ERASURE_SLA_HOURS } from '@/constants/privacy.constant';
import { FILTER_CONTROL_CLASS } from '@/constants/ui.constant';
import { useAuth } from '@/context/useAuth';
import { ERASURE_REQUESTS_PAGE_SIZE, useErasureRequests } from '@/hooks/useErasureRequests';
import type { DataRequestStatus } from '@/types';
import ErasureRequestTable from './ErasureRequestTable';

/** UC05 — tab "Yêu cầu xóa tài khoản": khách gửi yêu cầu xóa cả tài khoản; ADMIN, MANAGER xem; chỉ ADMIN duyệt / từ chối. */
export default function ErasureRequestsTab() {
  const { hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');
  const requests = useErasureRequests();

  return (
    <div className="space-y-6">
      {requests.confirmModal}

      <div className="flex flex-wrap items-end justify-between gap-4">
        <p className="max-w-3xl text-sm text-ink-400">
          Khách có tài khoản gửi yêu cầu xóa <b>toàn bộ tài khoản</b>: xét duyệt trong {ERASURE_SLA_HOURS} giờ, thực thi
          trong {ERASURE_SLA_HOURS} giờ kể từ khi duyệt.
        </p>
        <div className="flex items-end gap-3">
          <div className="w-48">
            <FilterField label="Trạng thái">
              <select
                value={requests.status}
                onChange={(event) => requests.setStatus(event.target.value as DataRequestStatus | '')}
                className={FILTER_CONTROL_CLASS}
              >
                <option value="">Tất cả</option>
                {(Object.keys(DATA_REQUEST_STATUS_ADMIN) as DataRequestStatus[]).map((statusCode) => (
                  <option key={statusCode} value={statusCode}>
                    {DATA_REQUEST_STATUS_ADMIN[statusCode].text}
                  </option>
                ))}
              </select>
            </FilterField>
          </div>
          <Button variant="outline" onClick={requests.reload}>
            Tải lại
          </Button>
        </div>
      </div>

      {requests.overdueCount > 0 && (
        <Alert tone="warning">
          Trang này có {requests.overdueCount} yêu cầu đã quá hạn {ERASURE_SLA_HOURS} giờ — cần xử lý ngay để tuân thủ NĐ
          356/2025.
        </Alert>
      )}

      {requests.firstLoad ? (
        <Loading />
      ) : requests.rows.length === 0 ? (
        <EmptyState title="Không có yêu cầu nào" description="Chưa có yêu cầu xóa dữ liệu phù hợp bộ lọc." />
      ) : (
        <ErasureRequestTable
          rows={requests.rows}
          loading={requests.loading}
          page={requests.page}
          pageSize={ERASURE_REQUESTS_PAGE_SIZE}
          total={requests.total}
          isAdmin={isAdmin}
          busyId={requests.busyId}
          onPageChange={requests.setPage}
          onApprove={requests.approve}
          onReject={requests.openReject}
        />
      )}

      {requests.rejectTarget && (
        <ReasonModal
          key={requests.rejectTarget.id}
          copy={ERASURE_REJECT_COPY}
          subtitle={requests.rejectTarget.nguoiDungHoTen || requests.rejectTarget.nguoiDungEmail}
          maxLength={500}
          submitVariant="danger"
          onSubmit={requests.submitReject}
          onDone={requests.onRejectDone}
          onClose={requests.closeReject}
        />
      )}
    </div>
  );
}
