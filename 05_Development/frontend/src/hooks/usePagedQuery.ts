import { useEffect, useRef, useState } from 'react';
import { toast } from 'sonner';
import { getErrorMessage } from '@/services/http';
import type { BaseResponsePaging, PagedQueryResult } from '@/types';

/**
 * Tải 1 trang danh sách mỗi khi `queryKey` đổi (gồm bộ lọc, trang, reloadTick…).
 * - loading suy ra từ queryKey (không setState đồng bộ trong effect — rule react-hooks/set-state-in-effect).
 * - Bỏ kết quả của request cũ nếu queryKey đã đổi; lỗi API hiện toast và trả danh sách rỗng.
 */
export function usePagedQuery<T>(queryKey: string, fetchPage: () => Promise<BaseResponsePaging<T>>) {
  const [result, setResult] = useState<PagedQueryResult<T> | null>(null);
  // Giữ hàm fetch mới nhất mà không đưa vào deps (deps thật là queryKey)
  const fetchRef = useRef(fetchPage);
  useEffect(() => {
    fetchRef.current = fetchPage;
  });

  useEffect(() => {
    let alive = true;
    fetchRef.current()
      .then((page) => alive && setResult({ key: queryKey, rows: page.data ?? [], total: page.total ?? 0 }))
      .catch((apiError) => {
        if (!alive) return;
        toast.error(getErrorMessage(apiError));
        setResult({ key: queryKey, rows: [], total: 0 });
      });
    return () => {
      alive = false;
    };
  }, [queryKey]);

  return {
    rows: result?.rows ?? [],
    total: result?.total ?? 0,
    /** Đang tải trang mới (giữ dữ liệu cũ, làm mờ bảng) */
    loading: result?.key !== queryKey,
    /** Chưa có dữ liệu lần nào (hiện spinner toàn khối) */
    firstLoad: result === null,
  };
}
