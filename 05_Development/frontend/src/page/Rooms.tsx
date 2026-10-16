/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { useSearchParams, useNavigate, useLocation } from 'react-router-dom';
import { toast } from 'sonner';
import { CalendarDays, CheckCircle2, Plus, Trash2 } from 'lucide-react';
import RoomCard from '../components/room/RoomCard';
import GuestRoomPicker from '../components/room/GuestRoomPicker';
import Pagination from '@/components/common/Pagination';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { hangPhongService } from '../services/hangPhongService';
import { getErrorMessage } from '../services/http';
import { formatVnd } from '../lib/format';
import type { FilterCriteria, HangPhongResponse, SortDirection } from '../types';
import { RESORT_NAME } from '@/constants/system.constant';
import PATH from '@/configs/path';

const PAGE_SIZE = 9;

function FieldBox({
  icon: Icon,
  label,
  children,
}: {
  icon: typeof CalendarDays;
  label: string;
  children: React.ReactNode;
}) {
  return (
    <label className="flex min-w-0 flex-1 items-center gap-3 border border-cream-300 bg-white px-4 py-2.5 transition focus-within:border-gold-500">
      <Icon size={20} strokeWidth={1.5} className="shrink-0 text-ink-600" />
      <span className="min-w-0 flex-1">
        <span className="block text-[11px] font-normal text-gold-600">{label}</span>
        {children}
      </span>
    </label>
  );
}

const inputCls = 'w-full bg-transparent text-sm font-semibold text-ink-800 outline-none';

export default function Rooms() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();

  const today = new Date().toISOString().slice(0, 10);
  const tomorrow = new Date(Date.now() + 86400000).toISOString().slice(0, 10);

  // Applied values from URL search params (updated ONLY when clicking "Tìm kiếm")
  const appliedCheckIn = params.get('checkIn');
  const appliedCheckOut = params.get('checkOut');
  const appliedAdults = Number(params.get('adults') ?? params.get('guests') ?? 0);
  const appliedRooms = Number(params.get('rooms') ?? 1);
  const appliedChildren = Number(params.get('children') ?? 0);
  const appliedInfants = Number(params.get('infants') ?? 0);

  // Form input states (local UI controls, change does NOT trigger API reload until "Tìm kiếm" submit)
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

  const location = useLocation();
  const locationState = location.state as { selectedRooms?: (HangPhongResponse | null)[] } | null;

  // Multi-room selection stepper state (persisted across navigation)
  const [selectedRooms, setSelectedRooms] = useState<(HangPhongResponse | null)[]>(() => {
    let initialArr: (HangPhongResponse | null)[] = [];
    if (locationState?.selectedRooms && Array.isArray(locationState.selectedRooms) && locationState.selectedRooms.length > 0) {
      initialArr = locationState.selectedRooms;
    } else {
      try {
        const saved = sessionStorage.getItem('phucnguyen_selected_rooms');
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

  // Sync selectedRooms array length when appliedRooms changes without wiping existing rooms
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

  // Fetch rooms based strictly on applied URL parameters and sort/page
  const load = useCallback(async () => {
    setLoading(true);
    try {
      // Smart scenario filtering logic:
      // Calculate average adults required per room
      const avgAdultsPerRoom =
        appliedRooms > 0 ? Math.ceil(appliedAdults / appliedRooms) : appliedAdults;

      const filters: FilterCriteria[] = [
        { fieldName: 'isActive', operation: 'EQUALS', value: true, logicType: 'AND' },
      ];

      // If average adults required per room is > 2, filter out standard 1-room hotel categories (maxAdults = 2)
      if (avgAdultsPerRoom > 2) {
        filters.push({
          fieldName: 'maxAdults',
          operation: 'GREATER_THAN_OR_EQUAL',
          value: avgAdultsPerRoom,
          logicType: 'AND',
        });
      }

      const res = await hangPhongService.filter({
        filters,
        sorts: [{ fieldName: 'basePrice', direction: sort }],
        page,
        size: PAGE_SIZE,
      });

      let fetchedData = res.data ?? [];

      // Smart Recommendation Sorting:
      // For 3 rooms or 6 rooms, place Villa 3-Bedrooms (VGV, VBF) at the top of the recommendation list!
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
  }, [appliedAdults, appliedRooms, page, sort]);

  useEffect(() => {
    void load();
  }, [load]);

  // Click "Tìm kiếm" submit handler
  const applySearch = (e: React.FormEvent) => {
    e.preventDefault();
    try {
      sessionStorage.removeItem('phucnguyen_selected_rooms');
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

  // Handle selecting a room
  const handleSelectRoom = (room: HangPhongResponse) => {
    const updated = [...selectedRooms];
    updated[currentSelectingIndex] = room;
    setSelectedRooms(updated);
    try {
      sessionStorage.setItem('phucnguyen_selected_rooms', JSON.stringify(updated));
    } catch {
      // ignore
    }

    toast.success(`Đã chọn ${room.name} cho Phòng ${currentSelectingIndex + 1}`);

    // Auto advance to next room selection if available
    if (currentSelectingIndex < appliedRooms - 1) {
      setCurrentSelectingIndex((prev) => prev + 1);
    }
  };

  // Calculate total price sum of selected rooms
  const totalPrice = selectedRooms.reduce((sum, r) => sum + (r ? Number(r.basePrice) : 0), 0);
  const isAllRoomsSelected = selectedRooms.every((r) => r !== null);

  // Add a room directly from the "Chuyến đi" sidebar (Request 2)
  const handleAddRoomInSidebar = () => {
    const newRoomCount = appliedRooms + 1;
    setNumRooms(newRoomCount);

    const next = new URLSearchParams(params);
    next.set('rooms', newRoomCount.toString());
    setParams(next);

    const updated = [...selectedRooms, null];
    setSelectedRooms(updated);
    try {
      sessionStorage.setItem('phucnguyen_selected_rooms', JSON.stringify(updated));
    } catch {
      // ignore
    }

    setCurrentSelectingIndex(newRoomCount - 1);
    toast.info(`Đã thêm Phòng ${newRoomCount}. Vui lòng chọn hạng phòng cho Phòng ${newRoomCount}.`);
  };

  // Remove a room slot directly from sidebar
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
      sessionStorage.setItem('phucnguyen_selected_rooms', JSON.stringify(updated));
    } catch {
      // ignore
    }

    setCurrentSelectingIndex((prev) => Math.min(prev, newRoomCount - 1));
    toast.info(`Đã giảm xuống ${newRoomCount} phòng.`);
  };

  const handleContinue = () => {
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
      sessionStorage.setItem('phucnguyen_booking_checkout_data', JSON.stringify(bookingData));
      sessionStorage.setItem('phucnguyen_selected_rooms', JSON.stringify(selectedRooms));
      sessionStorage.removeItem('phucnguyen_booking_expires_at');
    } catch {
      // ignore
    }
    navigate(PATH.BOOKING_PAYMENT, { state: bookingData });
  };

  return (
    <>
      {/* Banner đầu trang */}
      <section className="relative isolate overflow-hidden">
        <img
          src="https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?auto=format&fit=crop&w=2000&q=70"
          alt=""
          className="absolute inset-0 -z-20 h-full w-full object-cover"
        />
        <div className="absolute inset-0 -z-10 bg-linear-to-r from-black/65 to-black/15" />
        <div className="container-page py-16 lg:py-24">
          <p className="text-sm text-white/75">Trang chủ / Lưu trú</p>
          <h1 className="mt-2 text-[36px] leading-tight text-white sm:text-[48px]">Phòng &amp; Villa cao cấp</h1>
          <p className="mt-2 max-w-xl text-white/85">
            {appliedAdults > 0
              ? `${appliedRooms} phòng phù hợp cho ${appliedAdults} người lớn${appliedChildren > 0 ? `, ${appliedChildren} trẻ em` : ''}${appliedInfants > 0 ? `, ${appliedInfants} em bé` : ''}`
              : `Toàn bộ hạng phòng đang kinh doanh tại ${RESORT_NAME}`}
          </p>
        </div>
      </section>

      <section className="container-page py-8">
        {/* Thanh tìm kiếm / lọc phòng */}
        <div className="relative z-10 -mt-16 mb-8 bg-white shadow-card">
          <form
            onSubmit={applySearch}
            className="grid gap-3 p-4 sm:p-5 md:grid-cols-2 lg:grid-cols-[1.5fr_1.8fr_1fr_auto] lg:items-center"
          >
            {/* Field 1: Ngày nhận — Ngày trả */}
            <FieldBox icon={CalendarDays} label="Ngày nhận — Ngày trả">
              <span className="flex items-center gap-2">
                <input
                  type="date"
                  value={checkIn}
                  min={today}
                  onChange={(e) => setCheckIn(e.target.value)}
                  className={inputCls}
                  aria-label="Nhận phòng"
                />
                <span className="text-ink-400">–</span>
                <input
                  type="date"
                  value={checkOut}
                  min={checkIn}
                  onChange={(e) => setCheckOut(e.target.value)}
                  className={inputCls}
                  aria-label="Trả phòng"
                />
              </span>
            </FieldBox>

            {/* Field 2: Số phòng - Số người (GuestRoomPicker Popover) */}
            <GuestRoomPicker
              numRooms={numRooms}
              onChangeRooms={setNumRooms}
              numAdults={numAdults}
              onChangeAdults={setNumAdults}
              numChildren={numChildren}
              onChangeChildren={setNumChildren}
              numInfants={numInfants}
              onChangeInfants={setNumInfants}
            />

            {/* Field 3: Sắp xếp giá */}
            <div className="flex min-w-0 flex-1 items-center gap-3 border border-cream-300 bg-white px-4 py-2.5">
              <span className="min-w-0 flex-1">
                <span className="block text-[11px] font-normal text-gold-600">Sắp xếp giá</span>
                <select
                  value={sort}
                  onChange={(e) => {
                    const newSort = e.target.value as SortDirection;
                    setSort(newSort);
                    setPage(0);
                    // Update URL sort directly
                    const next = new URLSearchParams(params);
                    next.set('sort', newSort);
                    setParams(next);
                  }}
                  className={inputCls}
                >
                  <option value="ASC">Thấp → cao</option>
                  <option value="DESC">Cao → thấp</option>
                </select>
              </span>
            </div>

            {/* Nút Tìm kiếm */}
            <button type="submit" className="btn-cta min-h-[52px] md:col-span-2 lg:col-span-1">
              Tìm kiếm
            </button>
          </form>
        </div>

        {loading && <Loading label="Đang tải hạng phòng…" />}

        {!loading && rooms.length === 0 && (
          <EmptyState
            title="Không tìm thấy hạng phòng phù hợp"
            description="Thử chọn lại số khách hoặc số phòng ít hơn rồi nhấn Tìm kiếm."
          />
        )}

        {!loading && rooms.length > 0 && (
          <div className="grid grid-cols-1 gap-8 lg:grid-cols-12 lg:items-start">
            {/* Left Column: Room Results List matching Vinpearl Image 2 */}
            <div className="lg:col-span-8">
              {/* Header bar showing current room selecting status */}
              <div className="mb-4 flex flex-col gap-2 border-b border-cream-200 pb-3 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-base font-bold text-ink-900">
                    {appliedRooms > 1
                      ? `Chọn phòng ${currentSelectingIndex + 1}/${appliedRooms}`
                      : 'Danh sách hạng phòng'}
                  </h2>
                  {appliedRooms > 1 && (
                    <span className="rounded bg-gold-100 px-2.5 py-0.5 text-xs font-semibold text-gold-900">
                      Đang chọn Phòng {currentSelectingIndex + 1}
                    </span>
                  )}
                  {(appliedRooms === 3 || appliedRooms === 6) && (
                    <span className="rounded bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                      ★ Ưu tiên Villa {appliedRooms === 3 ? '3 Phòng Ngủ' : '2 Căn 3PN'}
                    </span>
                  )}
                  {Math.ceil(appliedAdults / Math.max(1, appliedRooms)) > 2 && (
                    <span className="rounded bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-900">
                      Đã lọc theo sức chứa ({appliedAdults} người lớn)
                    </span>
                  )}
                </div>
                <span className="text-xs text-ink-500">Hiển thị {rooms.length} hạng phòng phù hợp</span>
              </div>

              {/* Vertical list of Vinpearl horizontal room cards */}
              <div className="space-y-4">
                {rooms.map((r, i) => {
                  const isSelectedForCurrentIndex =
                    selectedRooms[currentSelectingIndex]?.id === r.id;
                  return (
                    <RoomCard
                      key={r.id}
                      room={r}
                      index={i}
                      variant="horizontal"
                      onSelect={() => handleSelectRoom(r)}
                      isSelected={isSelectedForCurrentIndex}
                    />
                  );
                })}
              </div>

              <div className="mt-6">
                <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
              </div>
            </div>

            {/* Right Column: Vinpearl "Chuyến đi" Sticky Sidebar */}
            <div className="lg:col-span-4">
              <div className="sticky top-6 rounded-lg border border-cream-200 bg-white p-5 shadow-sm">
                <h3 className="border-b border-cream-200 pb-3 text-base font-bold text-ink-900">
                  Chuyến đi
                </h3>

                <div className="mt-4 space-y-3">
                  <div>
                    <h4 className="text-sm font-bold text-ink-800">{RESORT_NAME} Phu Quoc</h4>
                    {appliedCheckIn && appliedCheckOut && (
                      <p className="mt-1 text-xs text-ink-600">
                        {appliedCheckIn} → {appliedCheckOut}
                      </p>
                    )}
                    <p className="mt-0.5 text-xs text-ink-500">
                      {appliedRooms} Phòng · {appliedAdults} Người lớn
                      {appliedChildren > 0 ? `, ${appliedChildren} Trẻ em` : ''}
                      {appliedInfants > 0 ? `, ${appliedInfants} Em bé` : ''}
                    </p>
                  </div>

                  <div className="my-3 border-t border-cream-200 pt-3">
                    <div className="mb-2 flex items-center justify-between">
                      <p className="text-xs font-semibold text-gold-700">Chi tiết chọn phòng:</p>
                      <button
                        type="button"
                        onClick={handleAddRoomInSidebar}
                        className="flex cursor-pointer items-center gap-1 rounded-md border border-gold-300 bg-gold-50/80 px-2.5 py-1 text-[11px] font-bold text-gold-700 transition hover:bg-gold-500 hover:text-white shadow-2xs"
                      >
                        <Plus size={13} /> Thêm phòng
                      </button>
                    </div>
                    <div className="space-y-2">
                      {Array.from({ length: appliedRooms }).map((_, idx) => {
                        const selected = selectedRooms[idx];
                        const isCurrent = idx === currentSelectingIndex;
                        return (
                          <div
                            key={idx}
                            onClick={() => setCurrentSelectingIndex(idx)}
                            className={`flex cursor-pointer items-center justify-between rounded-lg border p-2.5 text-xs transition ${isCurrent
                              ? 'border-gold-500 bg-gold-50/60 shadow-2xs'
                              : selected
                                ? 'border-emerald-200 bg-emerald-50/30'
                                : 'border-cream-200 bg-cream-50 hover:border-cream-300'
                              }`}
                          >
                            <div className="min-w-0 flex-1 pr-2">
                              <span className="font-semibold text-ink-800">Phòng {idx + 1}: </span>
                              <span className="truncate text-ink-700">
                                {selected ? selected.name : isCurrent ? 'Đang chọn…' : 'Chưa chọn'}
                              </span>
                            </div>
                            <div className="flex items-center gap-2">
                              {selected ? (
                                <span className="shrink-0 font-semibold text-gold-700">
                                  {formatVnd(selected.basePrice)}
                                </span>
                              ) : (
                                <span className="shrink-0 text-ink-400 italic">Chọn ngay</span>
                              )}
                              {appliedRooms > 1 && (
                                <button
                                  type="button"
                                  title="Xóa bớt phòng này"
                                  onClick={(e) => handleRemoveRoomInSidebar(idx, e)}
                                  className="shrink-0 rounded p-1 text-ink-400 hover:bg-red-50 hover:text-red-500 transition cursor-pointer"
                                >
                                  <Trash2 size={13} />
                                </button>
                              )}
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>

                  {/* Total price section */}
                  <div className="border-t border-cream-200 pt-3">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-medium text-ink-600">Tổng tiền tạm tính:</span>
                      <span className="font-serif text-xl font-bold text-ink-900">
                        {formatVnd(totalPrice)}
                      </span>
                    </div>
                  </div>

                  {/* Action button "Tiếp tục" */}
                  <button
                    type="button"
                    disabled={!isAllRoomsSelected}
                    onClick={handleContinue}
                    className="mt-4 flex w-full items-center justify-center gap-2 rounded-full bg-gold-500 py-3 text-sm font-semibold text-white shadow-xs transition hover:bg-gold-600 active:scale-95 disabled:opacity-40 disabled:cursor-not-allowed disabled:active:scale-100"
                  >
                    <CheckCircle2 size={16} /> Tiếp tục
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}
      </section>
    </>
  );
}
