import { DoorOpen, Layers, Trash2 } from 'lucide-react';
import { formatVnd } from '@/lib/format';
import type { SelectedRoomItem, PhongResponse } from '@/types';

interface WalkInBasketListProps {
  selectedRooms: SelectedRoomItem[];
  allRooms: PhongResponse[];
  nights: number;
  connectingRoomRequired: boolean;
  onRemoveRoom: (cartItemId: string) => void;
  onUpdateRoomGuests: (cartItemId: string, field: 'numAdults' | 'numChildren', val: number) => void;
  onAssignRoom: (cartItemId: string, roomId: string, roomNumber?: string) => void;
  onConnectingRoomChange: (val: boolean) => void;
  isEditing?: boolean;
}

export default function WalkInBasketList({
  selectedRooms,
  allRooms,
  nights,
  connectingRoomRequired,
  onRemoveRoom,
  onUpdateRoomGuests,
  onAssignRoom,
  onConnectingRoomChange,
  isEditing,
}: WalkInBasketListProps) {
  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between">
        <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
          <Layers size={16} className="text-gold-600" /> Danh sách phòng ({selectedRooms.length} phòng):
        </label>
        <span className="text-[11px] font-medium text-ink-400">{nights} đêm ở</span>
      </div>

      <div className="space-y-2.5 max-h-[260px] overflow-y-auto scroll-thin pr-1">
        {selectedRooms.length === 0 ? (
          <div className="rounded-xl border-2 border-dashed border-cream-300 p-5 text-center space-y-1 bg-cream-50/50">
            <p className="text-xs font-bold text-navy-900">Chưa chọn phòng nào</p>
            <p className="text-[11px] text-ink-400">
              Nhấn <strong>"+ Thêm phòng"</strong> ở danh sách bên trái để thêm phòng vào đơn.
            </p>
          </div>
        ) : (
          selectedRooms.map((item, idx) => (
            <div
              key={item.cartItemId}
              className="rounded-xl border border-cream-200 bg-cream-50 p-3 flex items-center justify-between gap-3 text-xs"
            >
              <div className="flex-1 space-y-1">
                <div className="flex items-center gap-2">
                  <span className="font-bold text-navy-900">
                    Phòng {idx + 1}: {item.hangPhongName}
                  </span>
                </div>
                <p className="text-[11px] text-gold-700 font-semibold">
                  {formatVnd(item.basePrice)} / đêm × {nights} đêm = {formatVnd(item.basePrice * nights)}
                </p>
                <div className="flex items-center gap-3 pt-1 text-[11px] text-ink-500">
                  <div className="flex items-center gap-1">
                    <span>Người lớn:</span>
                    <button
                      type="button"
                      onClick={() => onUpdateRoomGuests(item.cartItemId, 'numAdults', item.numAdults + 1)}
                      className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                    >
                      +
                    </button>
                    <span className="font-bold text-navy-900">{item.numAdults}</span>
                    <button
                      type="button"
                      onClick={() => onUpdateRoomGuests(item.cartItemId, 'numAdults', item.numAdults - 1)}
                      className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                    >
                      -
                    </button>
                  </div>
                  <div className="flex items-center gap-1">
                    <span>Trẻ em:</span>
                    <button
                      type="button"
                      onClick={() => onUpdateRoomGuests(item.cartItemId, 'numChildren', item.numChildren + 1)}
                      className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                    >
                      +
                    </button>
                    <span className="font-bold text-navy-900">{item.numChildren}</span>
                    <button
                      type="button"
                      onClick={() => onUpdateRoomGuests(item.cartItemId, 'numChildren', item.numChildren - 1)}
                      className="h-4 w-4 bg-white border rounded flex items-center justify-center font-bold text-ink-700 hover:bg-cream-100 transition-colors"
                    >
                      -
                    </button>
                  </div>
                </div>

                {/* GÁN SỐ PHÒNG THỰC TẾ */}
                <div className="mt-2 pt-2 border-t border-cream-200 space-y-1">
                  <div className="flex items-center justify-between text-[11px]">
                    <span className="font-bold text-navy-900 flex items-center gap-1">
                      <DoorOpen size={13} className="text-gold-600" /> Gán phòng thực tế :
                    </span>

                    {/* {item.assignedRoomNumber ? (
                      <span className="font-bold text-emerald-700 bg-emerald-100 px-1.5 py-0.5 rounded flex items-center gap-1 border border-emerald-300">
                        <Check size={11} /> P.{item.assignedRoomNumber}
                      </span>
                    ) : (
                      <span className="text-amber-600 font-medium text-[10px]">Chưa gán</span>
                    )} */}
                    <select
                      value={item.assignedRoomId || ''}
                      onChange={(e) => {
                        const selectedId = e.target.value;
                        const targetRoom = allRooms.find((r) => r.id === selectedId);
                        onAssignRoom(item.cartItemId, selectedId, targetRoom?.roomNumber);
                      }}
                      className="max-w-full min-w-[400px] text-[11px] bg-white border border-cream-300 rounded-lg px-2 py-1 focus:outline-none focus:ring-1 focus:ring-gold-500 font-medium text-navy-900"
                    >
                      <option value="">-- Tự động xếp phòng khi Check-in --</option>
                      {allRooms
                        .filter((r) => !item.hangPhongId || r.hangPhongId === item.hangPhongId)
                        .filter(
                          (r) =>
                            r.occupancyStatus === 'VACANT' ||
                            r.id === item.assignedRoomId ||
                            Boolean(isEditing)
                        )
                        .filter(
                          (r) =>
                            r.id === item.assignedRoomId ||
                            !selectedRooms.some((sr) => sr.assignedRoomId === r.id)
                        )
                        .map((r) => (
                          <option key={r.id} value={r.id}>
                            Phòng {r.roomNumber} (Tầng {r.floorNo} · {r.housekeepingStatus === 'CLEAN' ? 'Đã dọn sạch ✨' : 'Chưa dọn ⚠️'} · {r.occupancyStatus === 'VACANT' ? 'Phòng Trống' : 'Đang có khách'})
                          </option>
                        ))}
                    </select>
                  </div>
                </div>

              </div>

              <button
                type="button"
                onClick={() => onRemoveRoom(item.cartItemId)}
                className="text-red-500 hover:text-red-700 p-1 rounded hover:bg-red-50"
                title="Xóa phòng này khỏi hóa đơn"
              >
                <Trash2 size={16} />
              </button>
            </div>
          ))
        )}
      </div>

      {/* TÙY CHỌN CONNECTING ROOM */}
      <label className="flex items-center gap-2 p-2.5 rounded-xl bg-amber-50 border border-amber-200 text-xs font-medium text-amber-900 cursor-pointer">
        <input
          type="checkbox"
          checked={connectingRoomRequired}
          onChange={(e) => onConnectingRoomChange(e.target.checked)}
          className="h-4 w-4 rounded accent-amber-600"
        />
        <span>Ưu tiên xếp các phòng gần nhau / Phòng liền cửa (Connecting Doors)</span>
      </label>
    </div>
  );
}
