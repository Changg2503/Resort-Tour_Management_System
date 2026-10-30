import { useState } from 'react';
import { toast } from 'sonner';
import { adminTourService } from '@/services/adminTourService';
import { datPhongService } from '@/services/datPhongService';
import { getErrorMessage } from '@/services/http';
import type { DatPhongResponse, DatTourResponse, HangChoXoaResponse } from '@/types';

/** Loại đơn trong hàng chờ có modal chi tiết dùng lại được (đặt bàn chưa có). */
export function hasBookingDetail(entry: HangChoXoaResponse): boolean {
  return entry.targetType === 'DAT_PHONG' || entry.targetType === 'DAT_TOUR';
}

/**
 * Bấm mã đơn trong hàng chờ xóa dữ liệu -> tải chi tiết đơn rồi mở đúng modal đang dùng ở
 * /admin/dat-phong (BookingDetailModal) và /admin/tour-booking (TourBookingDetailModal).
 */
export function usePurgeBookingDetail() {
  const [roomBooking, setRoomBooking] = useState<DatPhongResponse | null>(null);
  const [tourBooking, setTourBooking] = useState<DatTourResponse | null>(null);
  const [loadingId, setLoadingId] = useState<string | null>(null);

  const openDetail = async (entry: HangChoXoaResponse) => {
    if (!hasBookingDetail(entry) || loadingId) return;
    setLoadingId(entry.id);
    try {
      if (entry.targetType === 'DAT_PHONG') {
        setRoomBooking(await datPhongService.layChiTiet(entry.targetId));
      } else {
        setTourBooking(await adminTourService.getChiTietBooking(entry.targetId));
      }
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setLoadingId(null);
    }
  };

  return {
    roomBooking,
    tourBooking,
    loadingId,
    openDetail,
    closeRoomDetail: () => setRoomBooking(null),
    closeTourDetail: () => setTourBooking(null),
  };
}
