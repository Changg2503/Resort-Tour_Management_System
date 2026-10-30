import { Link } from 'react-router-dom';
import { ArrowRight, Users } from 'lucide-react';
import { formatVnd, parseAmenities } from '../../lib/format';
import type { HangPhongResponse } from '../../types';
import { getAmenitySummary } from '@/constants/amenity.constant';

/** Ảnh dự phòng khi hạng phòng chưa có ảnh trong bảng anh_hang_phong */
const FALLBACK_IMAGES = [
  'https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=900&q=70',
  'https://images.unsplash.com/photo-1571003123894-1f0594d2b5d9?auto=format&fit=crop&w=900&q=70',
  'https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=900&q=70',
  'https://images.unsplash.com/photo-1611892440504-42a792e24d32?auto=format&fit=crop&w=900&q=70',
  'https://images.unsplash.com/photo-1631049307264-da0ec9d70304?auto=format&fit=crop&w=900&q=70',
  'https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=900&q=70',
];

interface Props {
  room: HangPhongResponse;
  index?: number;
  variant?: 'grid' | 'horizontal';
  onSelect?: (room: HangPhongResponse) => void;
  isSelected?: boolean;
  /** Số phòng còn chọn được cho khoảng ngày đang tìm; bỏ trống = không giới hạn hiển thị */
  availableRooms?: number;
}

/** Ngưỡng hiện nhãn "Chỉ còn N phòng" để khách biết sắp hết */
const LOW_STOCK_THRESHOLD = 3;

export default function RoomCard({
  room,
  index = 0,
  variant = 'grid',
  onSelect,
  isSelected = false,
  availableRooms,
}: Props) {
  const isSoldOut = availableRooms !== undefined && availableRooms <= 0 && !isSelected;
  const image = room.images?.[0]?.imageUrl || FALLBACK_IMAGES[index % FALLBACK_IMAGES.length];
  const amenities = getAmenitySummary(parseAmenities(room.amenities), 3);
  const guests = (room.maxAdults ?? 2) + (room.maxChildren ?? 0);

  if (variant === 'horizontal') {
    return (
      <article className="group flex flex-col overflow-hidden rounded-lg border border-cream-200 bg-white shadow-xs transition hover:border-gold-400 hover:shadow-md sm:flex-row">
        {/* Left image */}
        <Link to={`/rooms/${room.id}`} className="relative aspect-4/3 w-full shrink-0 overflow-hidden bg-cream-200 sm:w-64 sm:aspect-auto">
          <img
            src={image}
            alt={room.name}
            loading="lazy"
            className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-105"
          />
        </Link>

        {/* Center info */}
        <div className="flex flex-1 flex-col justify-between p-5">
          <div>
            <h3 className="text-base font-bold text-ink-800 transition hover:text-gold-600 sm:text-lg">
              <Link to={`/rooms/${room.id}`}>{room.name}</Link>
            </h3>
            <div className="mt-2 flex flex-wrap items-center gap-1 text-xs text-ink-600">
              <span className="flex items-center gap-1 font-medium text-ink-700">
                <Users size={14} className="text-ink-500" /> {guests} Khách
              </span>
              {room.areaSqm != null && <span>· {Number(room.areaSqm)} m²</span>}
              {room.bedType && <span>· {room.bedType}</span>}
            </div>
            {amenities.length > 0 && (
              <p className="mt-2 line-clamp-1 text-xs text-ink-500">{amenities.join(' · ')}</p>
            )}
          </div>

          <div className="mt-4 flex items-center gap-4">
            <Link to={`/rooms/${room.id}`} className="text-xs font-semibold text-gold-500 hover:underline flex items-center gap-1">
              Chi tiết phòng <ArrowRight size={18} strokeWidth={1.5} />
            </Link>
          </div>
        </div>

        {/* Right price & button */}
        <div className="flex shrink-0 flex-col items-end justify-between border-t border-cream-100 bg-cream-50/50 p-5 sm:w-52 sm:border-l sm:border-t-0">
          <div className="text-right">
            {(() => {
              const vatRate = room.vatRate != null ? Number(room.vatRate) : 8;
              const priceWithVat = Math.round(Number(room.basePrice) * (1 + vatRate / 100));
              return (
                <div className="flex items-baseline justify-end gap-1 whitespace-nowrap">
                  <span className="font-serif text-xl font-bold text-ink-900">
                    {formatVnd(priceWithVat)}
                  </span>
                  <span className="text-xs font-normal text-ink-400">/đêm</span>
                </div>
              );
            })()}
          </div>

          {isSoldOut && (
            <p className="mt-2 text-right text-xs font-semibold text-red-600">Hết phòng cho ngày đã chọn</p>
          )}
          {!isSoldOut && availableRooms !== undefined && availableRooms > 0 && availableRooms <= LOW_STOCK_THRESHOLD && (
            <p className="mt-2 text-right text-xs font-semibold text-amber-700">Chỉ còn {availableRooms} phòng</p>
          )}

          <button
            type="button"
            onClick={() => onSelect?.(room)}
            disabled={isSoldOut}
            className={`mt-4 w-full rounded-full px-6 py-2.5 text-xs font-semibold shadow-xs transition active:scale-95 disabled:cursor-not-allowed disabled:bg-ink-200 disabled:text-ink-500 disabled:active:scale-100 ${isSelected
              ? 'bg-emerald-600 text-white hover:bg-emerald-700'
              : 'bg-gold-500 text-white hover:bg-gold-600'
              }`}
          >
            {isSelected ? 'Đã chọn' : isSoldOut ? 'Hết phòng' : 'Chọn'}
          </button>
        </div>
      </article>
    );
  }

  // Grid layout fallback
  return (
    <article className="group flex flex-col bg-white">
      <Link to={`/rooms/${room.id}`} className="relative block aspect-4/3 overflow-hidden bg-cream-200">
        <img
          src={image}
          alt={room.name}
          loading="lazy"
          className="h-full w-full object-cover transition-transform duration-700 group-hover:scale-105"
        />
      </Link>

      <div className="flex flex-1 flex-col py-2 px-4 border border-cream-200">
        <h3 className="mt-1 text-[26px] leading-tight text-ink-800">
          <Link to={`/rooms/${room.id}`} className="transition hover:text-gold-600">
            {room.name}
          </Link>
        </h3>
        <p className="mt-2 flex items-center gap-1.5 text-sm text-ink-600">
          <Users size={15} strokeWidth={1.5} /> Tối đa {guests} khách
          {room.bedType ? ` · ${room.bedType}` : ''}
        </p>

        {amenities.length > 0 && (
          <p className="mt-2 line-clamp-1 text-sm text-ink-600">{amenities.join(' · ')}</p>
        )}

        {room.description && (
          <p className="mt-2 line-clamp-2 text-sm leading-relaxed text-ink-600">{room.description}</p>
        )}

        <div className="h-5" />
        <div className="mt-auto flex items-center justify-between gap-3 border-t border-cream-200 pt-4">
          <div>
            <p className="text-xs text-ink-400">Giá chỉ từ</p>
            {(() => {
              const vatRate = room.vatRate != null ? Number(room.vatRate) : 8;
              const priceWithVat = Math.round(Number(room.basePrice) * (1 + vatRate / 100));
              return (
                <p className="font-serif text-2xl text-ink-800">
                  {formatVnd(priceWithVat)}
                  <span className="font-sans text-xs text-ink-400"> /đêm</span>
                </p>
              );
            })()}
          </div>
          <Link to={`/rooms/${room.id}`} className="link-explore text-base">
            Chi tiết phòng <ArrowRight size={18} strokeWidth={1.5} />
          </Link>
        </div>
      </div>
    </article>
  );
}
