import { useEffect, useState } from 'react';
import { yeuCauDuLieuService } from '@/services/yeuCauDuLieuService';
import type { YeuCauDuLieuResponse } from '@/types';

/**
 * Lịch sử yêu cầu xóa tài khoản của khách đang đăng nhập (UC05).
 * enabled = false (tài khoản nhân viên) thì không gọi API — backend chỉ cho GUEST.
 */
export function useMyErasureRequests(enabled: boolean) {
  const [history, setHistory] = useState<YeuCauDuLieuResponse[] | null>(null);
  const [reloadTick, setReloadTick] = useState(0);

  useEffect(() => {
    if (!enabled) return;
    let alive = true;
    yeuCauDuLieuService
      .cuaToi()
      .then((data) => alive && setHistory(data))
      .catch(() => alive && setHistory([]));
    return () => {
      alive = false;
    };
  }, [enabled, reloadTick]);

  return {
    /** null = đang tải */
    history,
    /** Yêu cầu đang chờ xử lý — có thì không cho gửi thêm */
    pending: history?.find((request) => request.status === 'RECEIVED' || request.status === 'PROCESSING') ?? null,
    reload: () => setReloadTick((tick) => tick + 1),
  };
}
