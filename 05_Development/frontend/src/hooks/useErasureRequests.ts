import { useState } from 'react';
import { toast } from 'sonner';
import { useConfirm } from '@/components/common/ConfirmModal';
import { ERASURE_SLA_HOURS } from '@/constants/privacy.constant';
import { usePagedQuery } from '@/hooks/usePagedQuery';
import { getErrorMessage } from '@/services/http';
import { yeuCauDuLieuService } from '@/services/yeuCauDuLieuService';
import { isErasurePastDue } from '@/lib/privacy';
import type { DataRequestStatus, YeuCauDuLieuResponse } from '@/types';

export const ERASURE_REQUESTS_PAGE_SIZE = 10;

/**
 * Logic tab "Yêu cầu xóa tài khoản" (UC05): lọc trạng thái, phân trang, duyệt (confirm) và từ chối (modal lý do).
 * Chỉ ADMIN duyệt / từ chối — backend kiểm tra lại (BR-LEGAL-06).
 */
export function useErasureRequests() {
  const { confirm, confirmModal } = useConfirm();

  const [status, setStatusState] = useState<DataRequestStatus | ''>('');
  const [page, setPage] = useState(0);
  const [reloadTick, setReloadTick] = useState(0);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [rejectTarget, setRejectTarget] = useState<YeuCauDuLieuResponse | null>(null);

  const list = usePagedQuery<YeuCauDuLieuResponse>(`${status}|${page}|${reloadTick}`, () =>
    yeuCauDuLieuService.layTatCaYeuCauAdmin({ status, page, size: ERASURE_REQUESTS_PAGE_SIZE }),
  );

  const reload = () => setReloadTick((tick) => tick + 1);

  const setStatus = (next: DataRequestStatus | '') => {
    setStatusState(next);
    setPage(0);
  };

  const approve = async (request: YeuCauDuLieuResponse) => {
    const accepted = await confirm({
      title: 'Duyệt yêu cầu xóa dữ liệu',
      description:
        `Hệ thống sẽ ẩn danh hóa ngay dữ liệu cá nhân của khách ${request.nguoiDungHoTen || request.nguoiDungEmail}: ` +
        'xóa hồ sơ & ảnh giấy tờ, thông tin liên hệ trên đặt phòng, thu hồi đồng ý và khóa tài khoản. ' +
        'Chứng từ kế toán được giữ lại. Thao tác không thể hoàn tác.',
      confirmLabel: 'Duyệt & thực thi',
      tone: 'danger',
    });
    if (!accepted) return;
    setBusyId(request.id);
    try {
      const result = await yeuCauDuLieuService.duyetYeuCau(request.id);
      if (result.status === 'COMPLETED') toast.success('Đã duyệt và ẩn danh hóa dữ liệu');
      else toast.warning(`Đã duyệt; thực thi chưa thành công, hệ thống sẽ tự thử lại (hạn ${ERASURE_SLA_HOURS} giờ)`);
      reload();
    } catch (apiError) {
      toast.error(getErrorMessage(apiError));
    } finally {
      setBusyId(null);
    }
  };

  const submitReject = (reason: string) =>
    rejectTarget ? yeuCauDuLieuService.tuChoiYeuCau(rejectTarget.id, reason) : Promise.resolve();

  const onRejectDone = () => {
    setRejectTarget(null);
    toast.success('Đã từ chối yêu cầu và thông báo cho khách');
    reload();
  };

  return {
    status,
    setStatus,
    page,
    setPage,
    ...list,
    /** Số yêu cầu quá hạn trên trang đang xem */
    overdueCount: list.rows.filter(isErasurePastDue).length,
    reload,
    busyId,
    approve,
    confirmModal,
    rejectTarget,
    openReject: setRejectTarget,
    closeReject: () => setRejectTarget(null),
    submitReject,
    onRejectDone,
  };
}
