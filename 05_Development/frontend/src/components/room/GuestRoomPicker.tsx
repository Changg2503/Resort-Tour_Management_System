import { useEffect, useRef, useState } from 'react';
import { Minus, Plus, User } from 'lucide-react';

export interface RoomGuestDetail {
  adults: number;
  children: number;
  infants: number;
}

interface GuestRoomPickerProps {
  numRooms: number;
  onChangeRooms: (val: number) => void;
  numAdults: number;
  onChangeAdults: (val: number) => void;
  numChildren: number;
  onChangeChildren: (val: number) => void;
  numInfants: number;
  onChangeInfants: (val: number) => void;
  className?: string;
}

export default function GuestRoomPicker({
  numRooms,
  onChangeRooms,
  numAdults,
  onChangeAdults,
  numChildren,
  onChangeChildren,
  numInfants,
  onChangeInfants,
  className = '',
}: GuestRoomPickerProps) {
  const [isOpen, setIsOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  // Array of detailed configuration per room
  const [roomDetails, setRoomDetails] = useState<RoomGuestDetail[]>(() => {
    const initial: RoomGuestDetail[] = [];
    const count = Math.max(1, numRooms);
    for (let i = 0; i < count; i++) {
      initial.push({
        adults: i === 0 ? Math.max(1, numAdults) : 1,
        children: i === 0 ? Math.max(0, numChildren) : 0,
        infants: i === 0 ? Math.max(0, numInfants) : 0,
      });
    }
    return initial;
  });

  // Sync state changes with parent callbacks
  const syncWithParent = (newDetails: RoomGuestDetail[]) => {
    setRoomDetails(newDetails);
    const totalRooms = newDetails.length;
    const totalAdults = newDetails.reduce((sum, r) => sum + r.adults, 0);
    const totalChildren = newDetails.reduce((sum, r) => sum + r.children, 0);
    const totalInfants = newDetails.reduce((sum, r) => sum + r.infants, 0);

    onChangeRooms(totalRooms);
    onChangeAdults(totalAdults);
    onChangeChildren(totalChildren);
    onChangeInfants(totalInfants);
  };

  // Close popover when clicking outside
  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  // Handle adding a room
  const handleAddRoom = () => {
    if (roomDetails.length >= 10) return;
    const updated = [...roomDetails, { adults: 1, children: 0, infants: 0 }];
    syncWithParent(updated);
  };

  // Handle removing a room
  const handleRemoveRoom = () => {
    if (roomDetails.length <= 1) return;
    const updated = roomDetails.slice(0, -1);
    syncWithParent(updated);
  };

  // Handle changing guests for a specific room index
  const handleUpdateRoomGuest = (index: number, field: keyof RoomGuestDetail, delta: number) => {
    const updated = roomDetails.map((room, i) => {
      if (i !== index) return room;
      const minVal = field === 'adults' ? 1 : 0;
      const newVal = Math.max(minVal, Math.min(10, room[field] + delta));
      return { ...room, [field]: newVal };
    });
    syncWithParent(updated);
  };

  const totalRooms = roomDetails.length;
  const totalAdults = roomDetails.reduce((sum, r) => sum + r.adults, 0);
  const totalChildren = roomDetails.reduce((sum, r) => sum + r.children, 0);
  const totalInfants = roomDetails.reduce((sum, r) => sum + r.infants, 0);

  const displayText = `${totalRooms} Phòng - ${totalAdults} Người lớn - ${totalChildren} Trẻ em - ${totalInfants} Em bé`;

  return (
    <div ref={containerRef} className={`relative ${className}`}>
      {/* Trigger Box matching Image 3 */}
      <button
        type="button"
        onClick={() => setIsOpen((prev) => !prev)}
        className="flex w-full items-center gap-3 border border-cream-300 bg-white px-4 py-2.5 text-left transition focus:border-gold-500 focus:outline-none"
      >
        <User size={20} strokeWidth={1.5} className="shrink-0 text-ink-600" />
        <span className="min-w-0 flex-1 select-none">
          <span className="block text-[11px] font-normal text-gold-600">Số phòng - Số người</span>
          <span className="block truncate text-sm font-semibold text-ink-800">{displayText}</span>
        </span>
      </button>

      {/* Popover Content matching Image 4 & Image 5 (Multiple Rooms support) */}
      {isOpen && (
        <div className="absolute left-0 top-full z-50 mt-2 w-[340px] rounded-lg border border-cream-200 bg-white p-5 shadow-2xl animate-in fade-in zoom-in-95 duration-150 sm:w-[380px]">
          {/* Row 1: Số phòng */}
          <div className="flex items-center justify-between py-1">
            <span className="text-sm font-medium text-ink-800">Số phòng</span>
            <div className="flex items-center gap-3">
              <button
                type="button"
                disabled={totalRooms <= 1}
                onClick={handleRemoveRoom}
                className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30 disabled:hover:border-gray-300 disabled:hover:text-gray-600"
                aria-label="Giảm số phòng"
              >
                <Minus size={14} />
              </button>
              <span className="w-5 text-center text-sm font-semibold text-ink-800">{totalRooms}</span>
              <button
                type="button"
                disabled={totalRooms >= 10}
                onClick={handleAddRoom}
                className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30"
                aria-label="Tăng số phòng"
              >
                <Plus size={14} />
              </button>
            </div>
          </div>

          <div className="my-3 border-b border-cream-200" />

          {/* List of rooms */}
          <div className="max-h-[340px] space-y-4 overflow-y-auto pr-1 no-scrollbar">
            {roomDetails.map((room, idx) => (
              <div key={idx} className="space-y-3">
                {idx > 0 && <div className="my-3 border-b border-cream-200" />}

                {/* Subheader: Phòng 1, Phòng 2, ... */}
                <div className="text-sm font-semibold text-ink-700">Phòng {idx + 1}</div>

                {/* 3 Columns: Người lớn, Trẻ em, Em bé */}
                <div className="grid grid-cols-3 gap-2 text-center">
                  {/* Người lớn */}
                  <div className="flex flex-col items-center">
                    <span className="mb-2 block text-xs font-medium text-ink-500">Người lớn</span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        disabled={room.adults <= 1}
                        onClick={() => handleUpdateRoomGuest(idx, 'adults', -1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30"
                        aria-label={`Giảm người lớn phòng ${idx + 1}`}
                      >
                        <Minus size={14} />
                      </button>
                      <span className="w-4 text-center text-sm font-semibold text-ink-800">{room.adults}</span>
                      <button
                        type="button"
                        disabled={room.adults >= 10}
                        onClick={() => handleUpdateRoomGuest(idx, 'adults', 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30"
                        aria-label={`Tăng người lớn phòng ${idx + 1}`}
                      >
                        <Plus size={14} />
                      </button>
                    </div>
                  </div>

                  {/* Trẻ em */}
                  <div className="flex flex-col items-center">
                    <span className="mb-2 block text-xs font-medium text-ink-500">Trẻ em</span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        disabled={room.children <= 0}
                        onClick={() => handleUpdateRoomGuest(idx, 'children', -1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30"
                        aria-label={`Giảm trẻ em phòng ${idx + 1}`}
                      >
                        <Minus size={14} />
                      </button>
                      <span className="w-4 text-center text-sm font-semibold text-ink-800">{room.children}</span>
                      <button
                        type="button"
                        disabled={room.children >= 10}
                        onClick={() => handleUpdateRoomGuest(idx, 'children', 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30"
                        aria-label={`Tăng trẻ em phòng ${idx + 1}`}
                      >
                        <Plus size={14} />
                      </button>
                    </div>
                  </div>

                  {/* Em bé */}
                  <div className="flex flex-col items-center">
                    <span className="mb-2 block text-xs font-medium text-ink-500">Em bé</span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        disabled={room.infants <= 0}
                        onClick={() => handleUpdateRoomGuest(idx, 'infants', -1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30"
                        aria-label={`Giảm em bé phòng ${idx + 1}`}
                      >
                        <Minus size={14} />
                      </button>
                      <span className="w-4 text-center text-sm font-semibold text-ink-800">{room.infants}</span>
                      <button
                        type="button"
                        disabled={room.infants >= 10}
                        onClick={() => handleUpdateRoomGuest(idx, 'infants', 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-300 text-gray-600 transition hover:border-gold-500 hover:text-gold-600 disabled:opacity-30"
                        aria-label={`Tăng em bé phòng ${idx + 1}`}
                      >
                        <Plus size={14} />
                      </button>
                    </div>
                  </div>
                </div>
              </div>
            ))}
          </div>

          <div className="my-3 border-b border-cream-200" />

          {/* Note at bottom matching user image */}
          <div className="text-[11px] italic text-ink-400">
            *Em bé: Dưới 4 tuổi/ Trẻ em: Từ 4 - dưới 12 tuổi
          </div>
        </div>
      )}
    </div>
  );
}
