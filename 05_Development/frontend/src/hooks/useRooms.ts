/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { useSearchParams, useNavigate, useLocation } from 'react-router-dom';
import { toast } from 'sonner';
import { hangPhongService } from '@/services/hangPhongService';
import { getErrorMessage } from '@/services/http';
import type { FilterCriteria, HangPhongResponse, SortDirection } from '@/types';
import PATH from '@/configs/path';
import { readPendingPayment } from '@/components/payment/pendingPayment';

export const ROOMS_PAGE_SIZE = 9;
export const STORAGE_SELECTED_ROOMS_KEY = 'phucnguyen_selected_rooms';
export const STORAGE_CHECKOUT_DATA_KEY = 'phucnguyen_booking_checkout_data';
export const STORAGE_EXPIRES_KEY = 'phucnguyen_booking_expires_at';

function getDefaultDates() {
  const d = new Date();
  const today = d.toISOString().slice(0, 10);
  const nextDay = new Date(d.getTime() + 86400000);
  const tomorrow = nextDay.toISOString().slice(0, 10);
  return { today, tomorrow };
}

/**
 * Custom hook quản lý logic tìm kiếm, lọc, phân trang và chọn phòng nhiều bước.
 *
 * @trace UC06, UC07
 */
export function useRooms() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();

  const [{ today, tomorrow }] = useState(getDefaultDates);

  // Giá trị áp dụng từ URL search params (chỉ cập nhật khi ấn "Tìm kiếm")
  const appliedCheckIn = params.get('checkIn');
  const appliedCheckOut = params.get('checkOut');
  const appliedAdults = Number(params.get('adults') ?? params.get('guests') ?? 0);
  const appliedRooms = Number(params.get('rooms') ?? 1);
  const appliedChildren = Number(params.get('children') ?? 0);
  const appliedInfants = Number(params.get('infants') ?? 0);

  // Form input states
  const [checkIn, setCheckIn] = useState(appliedCheckIn || today);
  const [checkOut, setCheckOut] = useState(appliedCheckOut || tomorrow);
  const [numRooms, setNumRooms] = useState(appliedRooms);
  const [numAdults, setNumAdults] = useState(appliedAdults || 1);
  const [numChildren, setNumChildren] = useState(appliedChildren);
  const [numInfants, setNumInfants] = useState(appliedInfants);
  const [sort, setSort] = useState<SortDirection>((params.get('sort') as SortDirection) || 'ASC');
  const [page, setPage] = useState(0);

  const [rooms, setRooms] = useState<HangPhongResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);

  const locationState = location.state as { selectedRooms?: (HangPhongResponse | null)[] } | null;

  // Multi-room selection stepper state
  const [selectedRooms, setSelectedRooms] = useState<(HangPhongResponse | null)[]>(() => {
    let initialArr: (HangPhongResponse | null)[] = [];
    if (
      locationState?.selectedRooms &&
      Array.isArray(locationState.selectedRooms) &&
      locationState.selectedRooms.length > 0
    ) {
      initialArr = locationState.selectedRooms;
    } else {
      try {
        const saved = sessionStorage.getItem(STORAGE_SELECTED_ROOMS_KEY);
        if (saved) {
          const parsed = JSON.parse(saved);
          if (Array.isArray(parsed) && parsed.length > 0) {
            initialArr = parsed;
          }
        }
      } catch {
        // ignore
      }
    }
    const count = Math.max(1, appliedRooms);
    const nextArr: (HangPhongResponse | null)[] = [];
    for (let i = 0; i < count; i++) {
      nextArr.push(initialArr[i] || null);
    }
    return nextArr;
  });

  const [currentSelectingIndex, setCurrentSelectingIndex] = useState(0);

  // Đồng bộ độ dài mảng selectedRooms khi appliedRooms thay đổi
  useEffect(() => {
    setSelectedRooms((prev) => {
      const count = Math.max(1, appliedRooms);
      if (prev.length === count) {
        return prev;
      }
      const nextArr: (HangPhongResponse | null)[] = [];
      for (let i = 0; i < count; i++) {
        nextArr.push(prev[i] || null);
      }
      return nextArr;
    });
  }, [appliedRooms]);

  // Tải danh sách phòng theo URL params và phân trang/sắp xếp
  const load = useCallback(async () => {
    setLoading(true);
    try {
      const avgAdultsPerRoom =
        appliedRooms > 0 ? Math.ceil(appliedAdults / appliedRooms) : appliedAdults;

      const filters: FilterCriteria[] = [
        { fieldName: 'isActive', operation: 'EQUALS', value: true, logicType: 'AND' },
      ];

      if (avgAdultsPerRoom > 2) {
        filters.push({
          fieldName: 'maxAdults',
          operation: 'GREATER_THAN_OR_EQUAL',
          value: avgAdultsPerRoom,
          logicType: 'AND',
        });
      }

      // Tồn kho tính theo đúng khoảng ngày khách tìm — phòng trống hôm nay chưa chắc trống tuần sau
      const res = await hangPhongService.filter(
        {
          filters,
          sorts: [{ fieldName: 'basePrice', direction: sort }],
          page,
          size: ROOMS_PAGE_SIZE,
        },
        { checkIn: appliedCheckIn || today, checkOut: appliedCheckOut || tomorrow },
      );

      let fetchedData = res.data ?? [];

      // Smart recommendation sorting cho 3 hoặc 6 phòng (ưu tiên Villa 3PN lên trước)
      if (appliedRooms === 3 || appliedRooms === 6) {
        fetchedData = [...fetchedData].sort((a, b) => {
          const aIsVilla =
            a.code?.startsWith('V') ||
            a.name.toLowerCase().includes('biệt thự') ||
            a.name.toLowerCase().includes('villa');
          const bIsVilla =
            b.code?.startsWith('V') ||
            b.name.toLowerCase().includes('biệt thự') ||
            b.name.toLowerCase().includes('villa');
          if (aIsVilla && !bIsVilla) return -1;
          if (!aIsVilla && bIsVilla) return 1;
          return 0;
        });
      }

      setRooms(fetchedData);
      setTotal(res.total ?? 0);
    } catch (err) {
      toast.error(getErrorMessage(err));
      setRooms([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [appliedAdults, appliedRooms, appliedCheckIn, appliedCheckOut, today, tomorrow, page, sort]);

  useEffect(() => {
    void load();
  }, [load]);

  // Xử lý khi nhấn nút "Tìm kiếm"
  const applySearch = (e: React.FormEvent) => {
    e.preventDefault();
    try {
      sessionStorage.removeItem(STORAGE_SELECTED_ROOMS_KEY);
    } catch {
      // ignore
    }
    const next = new URLSearchParams();
    if (checkIn) next.set('checkIn', checkIn);
    if (checkOut) next.set('checkOut', checkOut);
    next.set('rooms', numRooms.toString());
    next.set('adults', numAdults.toString());
    next.set('children', numChildren.toString());
    next.set('infants', numInfants.toString());
    next.set('sort', sort);
    setParams(next);
    setPage(0);
  };

  // Số phòng hạng này còn chọn được cho slot đang chọn (trừ các slot khác đã chọn cùng hạng)
  const getRemainingRooms = (room: HangPhongResponse) => {
    const selectedInOtherSlots = selectedRooms.filter(
      (selected, slotIndex) => slotIndex !== currentSelectingIndex && selected?.id === room.id,
    ).length;
    return Math.max(0, (room.soPhongTrong ?? 0) - selectedInOtherSlots);
  };

  // Chọn phòng cho slot đang chọn
  const handleSelectRoom = (room: HangPhongResponse) => {
    if (getRemainingRooms(room) <= 0) {
      toast.error(`${room.name} đã hết phòng trống cho ngày đã chọn.`);
      return;
    }
    const updated = [...selectedRooms];
    updated[currentSelectingIndex] = room;
    setSelectedRooms(updated);
    try {
      sessionStorage.setItem(STORAGE_SELECTED_ROOMS_KEY, JSON.stringify(updated));
    } catch {
      // ignore
    }

    toast.success(`Đã chọn ${room.name} cho Phòng ${currentSelectingIndex + 1}`);

    // Tự động chuyển sang phòng tiếp theo nếu còn phòng chưa chọn
    if (currentSelectingIndex < appliedRooms - 1) {
      setCurrentSelectingIndex((prev) => prev + 1);
    }
  };

  // [BR-BIZ-40] Tính tổng giá tạm tính các phòng đã chọn (đã gồm % VAT của từng phòng)
  const totalPrice = selectedRooms.reduce((sum, room) => {
    if (!room) return sum;
    const vatRate = room.vatRate != null ? Number(room.vatRate) : 8;
    const priceWithVat = Math.round(Number(room.basePrice) * (1 + vatRate / 100));
    return sum + priceWithVat;
  }, 0);
  const isAllRoomsSelected = selectedRooms.every((r) => r !== null);

  // Thêm slot phòng trực tiếp từ sidebar "Chuyến đi"
  const handleAddRoomInSidebar = () => {
    const newRoomCount = appliedRooms + 1;
    setNumRooms(newRoomCount);

    const next = new URLSearchParams(params);
    next.set('rooms', newRoomCount.toString());
    setParams(next);

    const updated = [...selectedRooms, null];
    setSelectedRooms(updated);
    try {
      sessionStorage.setItem(STORAGE_SELECTED_ROOMS_KEY, JSON.stringify(updated));
    } catch {
      // ignore
    }

    setCurrentSelectingIndex(newRoomCount - 1);
    toast.info(`Đã thêm Phòng ${newRoomCount}. Vui lòng chọn hạng phòng cho Phòng ${newRoomCount}.`);
  };

  // Xóa bớt slot phòng trực tiếp từ sidebar
  const handleRemoveRoomInSidebar = (indexToRemove: number, e: React.MouseEvent) => {
    e.stopPropagation();
    if (appliedRooms <= 1) return;

    const newRoomCount = appliedRooms - 1;
    setNumRooms(newRoomCount);

    const next = new URLSearchParams(params);
    next.set('rooms', newRoomCount.toString());
    setParams(next);

    const updated = selectedRooms.filter((_, idx) => idx !== indexToRemove);
    setSelectedRooms(updated);
    try {
      sessionStorage.setItem(STORAGE_SELECTED_ROOMS_KEY, JSON.stringify(updated));
    } catch {
      // ignore
    }

    setCurrentSelectingIndex((prev) => Math.min(prev, newRoomCount - 1));
    toast.info(`Đã giảm xuống ${newRoomCount} phòng.`);
  };

  // Chuyển sang trang thanh toán / đặt phòng
  const handleContinue = () => {
    const pending = readPendingPayment();
    if (pending) {
      toast.warning('Vui lòng thanh toán hoá đơn cũ');
      return;
    }

    if (!isAllRoomsSelected) {
      toast.error('Vui lòng chọn đủ phòng trước khi tiếp tục!');
      return;
    }
    const bookingData = {
      selectedRooms: selectedRooms.filter((r): r is HangPhongResponse => r !== null),
      checkInDate: appliedCheckIn || today,
      checkOutDate: appliedCheckOut || tomorrow,
      numAdults: appliedAdults || 1,
      numChildren: appliedChildren || 0,
      numInfants: appliedInfants || 0,
      totalPrice,
    };
    try {
      sessionStorage.setItem(STORAGE_CHECKOUT_DATA_KEY, JSON.stringify(bookingData));
      sessionStorage.setItem(STORAGE_SELECTED_ROOMS_KEY, JSON.stringify(selectedRooms));
      sessionStorage.removeItem(STORAGE_EXPIRES_KEY);
    } catch {
      // ignore
    }
    navigate(PATH.BOOKING_PAYMENT, { state: bookingData });
  };

  const handleSortChange = (newSort: SortDirection) => {
    setSort(newSort);
    setPage(0);
    const next = new URLSearchParams(params);
    next.set('sort', newSort);
    setParams(next);
  };

  return {
    today,
    tomorrow,
    appliedCheckIn,
    appliedCheckOut,
    appliedAdults,
    appliedRooms,
    appliedChildren,
    appliedInfants,
    checkIn,
    setCheckIn,
    checkOut,
    setCheckOut,
    numRooms,
    setNumRooms,
    numAdults,
    setNumAdults,
    numChildren,
    setNumChildren,
    numInfants,
    setNumInfants,
    sort,
    handleSortChange,
    page,
    setPage,
    rooms,
    total,
    loading,
    selectedRooms,
    currentSelectingIndex,
    setCurrentSelectingIndex,
    totalPrice,
    isAllRoomsSelected,
    applySearch,
    getRemainingRooms,
    handleSelectRoom,
    handleAddRoomInSidebar,
    handleRemoveRoomInSidebar,
    handleContinue,
  };
}
