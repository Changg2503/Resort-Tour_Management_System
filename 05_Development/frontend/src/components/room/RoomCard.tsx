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
}

export default function RoomCard({ room, index = 0 }: Props) {
  const image = room.images?.[0]?.imageUrl || FALLBACK_IMAGES[index % FALLBACK_IMAGES.length];
  const amenities = getAmenitySummary(parseAmenities(room.amenities), 3);
  const guests = (room.maxAdults ?? 2) + (room.maxChildren ?? 0);

  return (
    <article className="group flex flex-col bg-white ">
      <Link to={`/rooms/${room.id}`} className="relative block aspect-4/3 overflow-hidden bg-cream-200">
        <img
          src={image}
          alt={room.name}
          loading="lazy"
          className="h-full w-full object-cover transition-transform duration-700 group-hover:scale-105"
        />
        {room.code && (<p className="absolute left-4 top-4 bg-white/90 px-3 py-1 text-xs font-medium text-ink-800">{room.code}</p>)}

        {room.areaSqm != null && (
          <p className="absolute right-4 top-4 bg-white/90 px-3 py-1 text-xs font-medium text-ink-800">
            {Number(room.areaSqm)} m²
          </p>
        )}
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
            <p className="font-serif text-2xl text-ink-800">
              {formatVnd(room.basePrice)}
              <span className="font-sans text-xs text-ink-400"> /đêm</span>
            </p>
          </div>
          <Link to={`/rooms/${room.id}`} className="link-explore text-base">
            Đặt phòng <ArrowRight size={18} strokeWidth={1.5} />
          </Link>
        </div>
      </div>
    </article>
  );
}
