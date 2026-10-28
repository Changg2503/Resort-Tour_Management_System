import React from 'react';
import { CheckCircle2, Plus, Trash2 } from 'lucide-react';
import { formatVnd } from '@/lib/format';
import { RESORT_NAME } from '@/constants/system.constant';
import type { HangPhongResponse } from '@/types';

interface RoomSelectionSidebarProps {
  appliedCheckIn: string | null;
  appliedCheckOut: string | null;
  appliedRooms: number;
  appliedAdults: number;
  appliedChildren: number;
  appliedInfants: number;
  selectedRooms: (HangPhongResponse | null)[];
  currentSelectingIndex: number;
  totalPrice: number;
  isAllRoomsSelected: boolean;
  onSelectIndex: (idx: number) => void;
  onAddRoom: () => void;
  onRemoveRoom: (idx: number, e: React.MouseEvent) => void;
  onContinue: () => void;
}

/**
 * Sidebar sticky "Chuyến đi" hiển thị tiến trình chọn nhiều phòng, tổng tiền và nút tiếp tục.
 *
 * @trace UC06, UC07
 */
export default function RoomSelectionSidebar({
  appliedCheckIn,
  appliedCheckOut,
  appliedRooms,
  appliedAdults,
  appliedChildren,
  appliedInfants,
  selectedRooms,
  currentSelectingIndex,
  totalPrice,
  isAllRoomsSelected,
  onSelectIndex,
  onAddRoom,
  onRemoveRoom,
  onContinue,
}: RoomSelectionSidebarProps) {
  return (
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
              onClick={onAddRoom}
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
                  onClick={() => onSelectIndex(idx)}
                  className={`flex cursor-pointer items-center justify-between rounded-lg border p-2.5 text-xs transition ${
                    isCurrent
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
                      (() => {
                        const vatRate = selected.vatRate != null ? Number(selected.vatRate) : 8;
                        const priceWithVat = Math.round(Number(selected.basePrice) * (1 + vatRate / 100));
                        return (
                          <span className="shrink-0 font-semibold text-gold-700">
                            {formatVnd(priceWithVat)}
                          </span>
                        );
                      })()
                    ) : (
                      <span className="shrink-0 text-ink-400 italic">Chọn ngay</span>
                    )}
                    {appliedRooms > 1 && (
                      <button
                        type="button"
                        title="Xóa bớt phòng này"
                        onClick={(e) => onRemoveRoom(idx, e)}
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
          onClick={onContinue}
          className="mt-4 flex w-full items-center justify-center gap-2 rounded-full bg-gold-500 py-3 text-sm font-semibold text-white shadow-xs transition hover:bg-gold-600 active:scale-95 disabled:opacity-40 disabled:cursor-not-allowed disabled:active:scale-100"
        >
          <CheckCircle2 size={16} /> Tiếp tục
        </button>
      </div>
    </div>
  );
}
