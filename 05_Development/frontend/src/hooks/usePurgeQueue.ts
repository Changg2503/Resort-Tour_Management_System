import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { useConfirm } from '@/components/common/ConfirmModal';
import { usePagedQuery } from '@/hooks/usePagedQuery';
import { hangChoXoaService } from '@/services/hangChoXoaService';
import { getErrorMessage } from '@/services/http';
import type {
  HangChoXoaResponse,
  HangChoXoaThongKe,
  PurgeQueueFilterKey,
  PurgeReasonMode,
  PurgeReasonTarget,
} from '@/types';

export const PURGE_QUEUE_PAGE_SIZE = 20;

/**
 * Toàn bộ logic màn "Tự động xóa theo đơn": bộ lọc, tải trang + thống kê, và các thao tác
 * tạm hoãn / gỡ hoãn / yêu cầu xóa ngay / xóa ngay (confirm + toast + tải lại).
 */
export function usePurgeQueue() {
  const { confirm, confirmModal } = useConfirm();

  const [filter, setFilterState] = useState<PurgeQueueFilterKey>('');
  const [keywordInput, setKeywordInput] = useState('');
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(0);
  const [reloadTick, setReloadTick] = useState(0);
  const [stats, setStats] = useState<HangChoXoaThongKe | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [reasonTarget, setReasonTarget] = useState<PurgeReasonTarget | null>(null);

  const queryKey = `${filter}|${keyword}|${page}|${reloadTick}`;
  const list = usePagedQuery<HangChoXoaResponse>(queryKey, () => {
    // REQUESTED / DUE_SOON là bộ lọc con của "đang đếm ngược"
    const requested = filter === 'REQUESTED';
    const dueSoon = filter === 'DUE_SOON';
    return hangChoXoaService.danhSach({
      status: requested || dueSoon ? 'SCHEDULED' : filter,
      requested,
      dueSoon,
      q: keyword,
      page,
      size: PURGE_QUEUE_PAGE_SIZE,
    });
  });

  // Thống kê tải lại cùng nhịp với danh sách (sau mỗi thao tác / đổi bộ lọc)
  useEffect(() => {
    let alive = true;
    hangChoXoaService
      .thongKe()
      .then((data) => alive && setStats(data))
      .catch(() => undefined);
    return () => {
      alive = false;
    };
  }, [queryKey]);

  const reload = () => setReloadTick((tick) => tick + 1);

  const setFilter = (next: PurgeQueueFilterKey) => {
    setFilterState(next);
    setPage(0);
  };

  const applyKeyword = () => {
    setKeyword(keywordInput.trim());
    setPage(0);
  };

  const runAction = async (entry: HangChoXoaResponse, action: () => Promise<unknown>, successMessage: string) => {
    setBusyId(entry.id);
    try {
      await action();
      toast.success(successMessage);
      reload();
    } catch (apiError) {
      toast.error(getErrorMessage(apiError));
    } finally {
      setBusyId(null);
    }
  };

  const release = async (entry: HangChoXoaResponse) => {
    const accepted = await confirm({
      title: `Gỡ hoãn đơn ${entry.bookingCode ?? ''}?`,
      description: 'Đơn tiếp tục đếm ngược. Nếu hạn cũ đã qua, hệ thống cho thêm 24 giờ trước khi xóa.',
      confirmLabel: 'Gỡ hoãn',
    });
    if (accepted) void runAction(entry, () => hangChoXoaService.goHoan(entry.id), 'Đã gỡ hoãn');
  };

  const purgeNow = async (entry: HangChoXoaResponse) => {
    const accepted = await confirm({
      title: `Xóa ngay dữ liệu cá nhân của đơn ${entry.bookingCode ?? ''}?`,
      description:
        'Họ tên, email, SĐT, số giấy tờ, ghi chú yêu cầu đặc biệt và thông tin người chuyển khoản của đơn sẽ bị xóa ' +
        'VĨNH VIỄN. Số tiền, ngày, mã đơn và chứng từ thanh toán được giữ lại. Chỉ thực hiện khi khách yêu cầu và đã ' +
        'xác minh danh tính.',
      confirmLabel: 'Xóa ngay',
      tone: 'danger',
    });
    if (accepted) void runAction(entry, () => hangChoXoaService.xoaNgay(entry.id), 'Đã xóa dữ liệu cá nhân của đơn');
  };

  const openReason = (entry: HangChoXoaResponse, mode: PurgeReasonMode) => setReasonTarget({ entry, mode });
  const closeReason = () => setReasonTarget(null);

  /** Gửi lý do từ modal: tạm hoãn hoặc chuyển yêu cầu xóa ngay */
  const submitReason = (reason: string) => {
    if (!reasonTarget) return Promise.resolve();
    const { entry, mode } = reasonTarget;
    return mode === 'hold'
      ? hangChoXoaService.tamHoan(entry.id, reason)
      : hangChoXoaService.yeuCauXoaNgay(entry.id, reason);
  };

  const onReasonDone = () => {
    toast.success(
      reasonTarget?.mode === 'hold' ? 'Đã tạm hoãn xóa dữ liệu' : 'Đã chuyển yêu cầu xóa ngay cho quản trị viên',
    );
    setReasonTarget(null);
    reload();
  };

  return {
    // bộ lọc
    filter,
    setFilter,
    keywordInput,
    setKeywordInput,
    applyKeyword,
    page,
    setPage,
    // dữ liệu
    ...list,
    stats,
    reload,
    // thao tác
    busyId,
    release,
    purgeNow,
    confirmModal,
    reasonTarget,
    openReason,
    closeReason,
    submitReason,
    onReasonDone,
  };
}
