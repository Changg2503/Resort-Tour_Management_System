import React from 'react';
import { CalendarDays } from 'lucide-react';
import GuestRoomPicker from '@/components/room/GuestRoomPicker';
import type { SortDirection } from '@/types';

interface FieldBoxProps {
  icon: typeof CalendarDays;
  label: string;
  children: React.ReactNode;
}

function FieldBox({ icon: Icon, label, children }: FieldBoxProps) {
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

interface RoomSearchBarProps {
  checkIn: string;
  checkOut: string;
  today: string;
  numRooms: number;
  numAdults: number;
  numChildren: number;
  numInfants: number;
  sort: SortDirection;
  onCheckInChange: (val: string) => void;
  onCheckOutChange: (val: string) => void;
  onNumRoomsChange: (val: number) => void;
  onNumAdultsChange: (val: number) => void;
  onNumChildrenChange: (val: number) => void;
  onNumInfantsChange: (val: number) => void;
  onSortChange: (val: SortDirection) => void;
  onSearch: (e: React.FormEvent) => void;
}

/**
 * Thanh tìm kiếm & lọc phòng theo ngày, số khách/phòng và sắp xếp giá.
 *
 * @trace UC06
 */
export default function RoomSearchBar({
  checkIn,
  checkOut,
  today,
  numRooms,
  numAdults,
  numChildren,
  numInfants,
  sort,
  onCheckInChange,
  onCheckOutChange,
  onNumRoomsChange,
  onNumAdultsChange,
  onNumChildrenChange,
  onNumInfantsChange,
  onSortChange,
  onSearch,
}: RoomSearchBarProps) {
  return (
    <div className="relative z-10 -mt-16 mb-8 bg-white shadow-card">
      <form
        onSubmit={onSearch}
        className="grid gap-3 p-4 sm:p-5 md:grid-cols-2 lg:grid-cols-[1.5fr_1.8fr_1fr_auto] lg:items-center"
      >
        {/* Field 1: Ngày nhận — Ngày trả */}
        <FieldBox icon={CalendarDays} label="Ngày nhận — Ngày trả">
          <span className="flex items-center gap-2">
            <input
              type="date"
              value={checkIn}
              min={today}
              onChange={(e) => onCheckInChange(e.target.value)}
              className={inputCls}
              aria-label="Nhận phòng"
            />
            <span className="text-ink-400">–</span>
            <input
              type="date"
              value={checkOut}
              min={checkIn}
              onChange={(e) => onCheckOutChange(e.target.value)}
              className={inputCls}
              aria-label="Trả phòng"
            />
          </span>
        </FieldBox>

        {/* Field 2: Số phòng - Số người (GuestRoomPicker Popover) */}
        <GuestRoomPicker
          numRooms={numRooms}
          onChangeRooms={onNumRoomsChange}
          numAdults={numAdults}
          onChangeAdults={onNumAdultsChange}
          numChildren={numChildren}
          onChangeChildren={onNumChildrenChange}
          numInfants={numInfants}
          onChangeInfants={onNumInfantsChange}
        />

        {/* Field 3: Sắp xếp giá */}
        <div className="flex min-w-0 flex-1 items-center gap-3 border border-cream-300 bg-white px-4 py-2.5">
          <span className="min-w-0 flex-1">
            <span className="block text-[11px] font-normal text-gold-600">Sắp xếp giá</span>
            <select
              value={sort}
              onChange={(e) => onSortChange(e.target.value as SortDirection)}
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
  );
}
