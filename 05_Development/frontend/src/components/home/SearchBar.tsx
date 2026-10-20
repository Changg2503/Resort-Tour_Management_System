/* eslint-disable react-hooks/purity */
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BedDouble, CalendarDays, Compass, Search, UtensilsCrossed } from 'lucide-react';
import { classNames } from '../../lib/format';
import PATH from '../../configs/path';
import GuestRoomPicker from '../room/GuestRoomPicker';

type Tab = 'room' | 'dining' | 'tour';

const TABS: { id: Tab; label: string; icon: typeof BedDouble }[] = [
  { id: 'room', label: 'Khách sạn', icon: BedDouble },
  { id: 'dining', label: 'Nhà hàng', icon: UtensilsCrossed },
  { id: 'tour', label: 'Trải nghiệm', icon: Compass },
];

function FieldBox({
  icon: Icon,
  label,
  children,
}: {
  icon: typeof BedDouble;
  label: string;
  children: React.ReactNode;
}) {
  return (
    <label className="flex min-w-0 items-center gap-3 border border-cream-300 bg-white px-4 py-2.5 transition focus-within:border-gold-500">
      <Icon size={20} strokeWidth={1.5} className="shrink-0 text-ink-600" />
      <span className="min-w-0 flex-1">
        <span className="block text-[11px] font-normal text-gold-600">{label}</span>
        {children}
      </span>
    </label>
  );
}

const inputCls = 'w-full bg-transparent text-sm font-semibold text-ink-800 outline-none';

/** Widget đặt chỗ nằm chồng lên đáy hero (tab Khách sạn / Nhà hàng / Tour). */
export default function SearchBar() {
  const navigate = useNavigate();
  const today = new Date().toISOString().slice(0, 10);
  const tomorrow = new Date(Date.now() + 86400000).toISOString().slice(0, 10);

  const [tab, setTab] = useState<Tab>('room');
  const [checkIn, setCheckIn] = useState(today);
  const [checkOut, setCheckOut] = useState(tomorrow);

  // Số phòng - Số người state
  const [numRooms, setNumRooms] = useState(1);
  const [numAdults, setNumAdults] = useState(1);
  const [numChildren, setNumChildren] = useState(0);
  const [numInfants, setNumInfants] = useState(0);

  const [keyword, setKeyword] = useState('');

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (tab === 'room') {
      const params = new URLSearchParams({
        checkIn,
        checkOut,
        rooms: numRooms.toString(),
        adults: numAdults.toString(),
        children: numChildren.toString(),
        infants: numInfants.toString(),
        guests: (numAdults + numChildren).toString(),
      });
      navigate(`${PATH.ROOMS}?${params.toString()}`);
    } else if (tab === 'dining') {
      navigate(PATH.RESTAURANT_RESERVATION);
    } else {
      navigate(keyword.trim() ? `${PATH.TOURS}?q=${encodeURIComponent(keyword.trim())}` : PATH.TOURS);
    }
  };

  return (
    <section id="search" className="container-page relative z-10 -mt-20">
      <div className="bg-white shadow-card">
        <div className="flex overflow-x-auto border-b border-cream-200 no-scrollbar">
          {TABS.map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setTab(t.id)}
              className={classNames(
                'relative inline-flex shrink-0 items-center gap-2 px-5 py-3.5 text-sm font-medium transition',
                tab === t.id ? 'text-gold-600 font-semibold' : 'text-ink-600 hover:text-navy-900'
              )}
            >
              <t.icon size={18} strokeWidth={1.5} />
              {t.label}
              {tab === t.id && <span className="absolute inset-x-0 bottom-0 h-0.5 bg-gold-500" />}
            </button>
          ))}
        </div>

        <form
          onSubmit={submit}
          className="grid gap-3 p-4 sm:p-5 md:grid-cols-2 lg:grid-cols-[1.5fr_1.5fr_auto]"
        >
          {tab === 'room' && (
            <>
              {/* Ngày nhận — Ngày trả */}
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

              {/* Số phòng - Số người (GuestRoomPicker Popover) */}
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
            </>
          )}

          {tab === 'dining' && (
            <p className="flex items-center text-sm text-ink-600 lg:col-span-2">
              Đặt bàn tại nhà hàng của resort — chọn ngày, khung giờ và số khách ở bước tiếp theo.
            </p>
          )}

          {tab === 'tour' && (
            <>
              <FieldBox icon={Search} label="Điểm đến">
                <input
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                  placeholder="Bà Nà Hills, Hội An, Cù Lao Chàm…"
                  className={inputCls}
                />
              </FieldBox>
              <p className="flex items-center text-sm text-ink-600 lg:col-span-1">
                Tour khởi hành ngay tại sảnh resort Đà Nẵng, do đội ngũ hướng dẫn viên của resort dẫn đoàn.
              </p>
            </>
          )}

          <button type="submit" className="btn-cta min-h-[52px] md:col-span-2 lg:col-span-1">
            {tab === 'room' ? 'Tìm kiếm' : tab === 'dining' ? 'Đặt bàn' : 'Xem tour'}
          </button>
        </form>
      </div>
    </section>
  );
}
