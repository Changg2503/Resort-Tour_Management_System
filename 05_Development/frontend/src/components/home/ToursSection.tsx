import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, ChevronLeft, ChevronRight, Clock, Star } from 'lucide-react';
import SectionHeading from './SectionHeading';
import { tourService } from '../../services/tourService';
import { TOUR_FALLBACK_IMAGE, formatDuration } from '../tour/tourFormat';
import PATH from '../../configs/path';
import type { TourResponse } from '../../types';

/** "Khám phá" — carousel ngang các tour Đà Nẵng (UC15), thẻ ảnh dọc có chữ đè. */
export default function ToursSection() {
  const track = useRef<HTMLDivElement>(null);
  const [tours, setTours] = useState<TourResponse[]>([]);
  const [loaded, setLoaded] = useState(false);

  // UC15: dữ liệu tour thật từ catalog (UC04) — không còn dữ liệu mẫu cứng
  useEffect(() => {
    let alive = true;
    tourService
      .getDanhSach({ page: 0, size: 6 })
      .then((res) => alive && setTours(res.data ?? []))
      .catch(() => alive && setTours([]))
      .finally(() => alive && setLoaded(true));
    return () => {
      alive = false;
    };
  }, []);

  if (loaded && tours.length === 0) return null;
  const scroll = (dir: 1 | -1) => {
    const el = track.current;
    if (el) el.scrollBy({ left: dir * el.clientWidth * 0.8, behavior: 'smooth' });
  };

  return (
    <section id="tours" className="scroll-mt-28 py-20">
      <div className="container-page">
        <SectionHeading
          title="Khám phá"
          description="Bà Nà Hills, phố cổ Hội An, Cù Lao Chàm — hành trình khởi hành ngay tại sảnh resort Đà Nẵng, kèm dự báo thời tiết thực tế"
          action={
            <div className="flex gap-2">
              <button
                type="button"
                aria-label="Trước"
                onClick={() => scroll(-1)}
                className="grid h-11 w-11 place-items-center border border-cream-300 text-ink-800 transition hover:border-gold-500 hover:text-gold-600"
              >
                <ChevronLeft size={20} strokeWidth={1.5} />
              </button>
              <button
                type="button"
                aria-label="Sau"
                onClick={() => scroll(1)}
                className="grid h-11 w-11 place-items-center border border-cream-300 text-ink-800 transition hover:border-gold-500 hover:text-gold-600"
              >
                <ChevronRight size={20} strokeWidth={1.5} />
              </button>
            </div>
          }
        />

        <div
          ref={track}
          className="no-scrollbar mt-10 flex snap-x snap-mandatory gap-6 overflow-x-auto pb-2"
        >
          {tours.map((t) => (
            <Link
              key={t.id}
              to={PATH.TOUR_DETAIL.replace(':id', t.id)}
              className="group relative aspect-[3/4] w-[78%] shrink-0 snap-start overflow-hidden sm:w-[45%] lg:w-[calc((100%-3rem)/3)]"
            >
              <img
                src={t.images?.[0] || TOUR_FALLBACK_IMAGE}
                alt={t.name}
                loading="lazy"
                className="absolute inset-0 h-full w-full object-cover transition-transform duration-700 group-hover:scale-105"
              />
              <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/15 to-transparent" />
              <span className="absolute left-5 top-5 bg-white/90 px-3 py-1 text-xs font-medium text-ink-800">
                {t.departures.length > 0 ? `${t.departures.length} lịch khởi hành` : 'Sắp mở lịch'}
              </span>
              <div className="absolute inset-x-5 bottom-6 text-white">
                <h3 className="text-[28px] leading-tight">{t.name}</h3>
                <p className="mt-2 flex items-center gap-4 text-sm text-white/85">
                  <span className="inline-flex items-center gap-1.5">
                    <Clock size={15} /> {formatDuration(t.durationHours)}
                  </span>
                  {t.averageRating != null && (
                    <span className="inline-flex items-center gap-1.5">
                      <Star size={15} className="fill-gold-400 text-gold-400" /> {t.averageRating.toFixed(1)}
                    </span>
                  )}
                </p>
                <div className="mt-4 flex items-end justify-between gap-3 border-t border-white/25 pt-4">
                  <p className="text-sm text-white/80">
                    Từ <span className="font-serif text-2xl text-white">{Number(t.pricePerPerson).toLocaleString('vi-VN')} ₫</span>
                  </p>
                  <span className="inline-flex items-center gap-1.5 font-serif text-base font-semibold text-gold-300">
                    Khám phá <ArrowRight size={18} strokeWidth={1.5} />
                  </span>
                </div>
              </div>
            </Link>
          ))}
        </div>
      </div>
    </section>
  );
}
