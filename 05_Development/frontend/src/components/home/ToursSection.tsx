import { useRef } from 'react';
import { ArrowRight, ChevronLeft, ChevronRight, Clock, Star } from 'lucide-react';
import SectionHeading from './SectionHeading';

/**
 * Backend chưa có TourController — dữ liệu dưới đây là dữ liệu mẫu.
 * Khi có API /api/tours, chỉ cần thay mảng TOURS bằng tourService.filter().
 */
const TOURS = [
  {
    tag: 'Bestseller',
    name: 'Du thuyền Vịnh Hạ Long',
    duration: '2 ngày 1 đêm',
    rating: 4.9,
    price: 1_200_000,
    image: 'https://images.unsplash.com/photo-1528127269322-539801943592?auto=format&fit=crop&w=900&q=70',
  },
  {
    tag: 'Thiên nhiên',
    name: 'Trekking núi rừng Sapa',
    duration: 'Cả ngày',
    rating: 4.8,
    price: 650_000,
    image: 'https://images.unsplash.com/photo-1528181304800-259b08848526?auto=format&fit=crop&w=900&q=70',
  },
  {
    tag: 'Văn hóa',
    name: 'Miền Tây sông nước',
    duration: 'Nửa ngày',
    rating: 4.7,
    price: 450_000,
    image: 'https://images.unsplash.com/photo-1509233725247-49e657c54213?auto=format&fit=crop&w=900&q=70',
  },
  {
    tag: 'Gia đình',
    name: 'Lặn ngắm san hô',
    duration: '3 giờ',
    rating: 4.8,
    price: 550_000,
    image: 'https://images.unsplash.com/photo-1544551763-46a013bb70d5?auto=format&fit=crop&w=900&q=70',
  },
  {
    tag: 'Hoàng hôn',
    name: 'Chèo kayak ngắm hoàng hôn',
    duration: '2 giờ',
    rating: 4.6,
    price: 350_000,
    image: 'https://images.unsplash.com/photo-1472745942893-4b9f730c7668?auto=format&fit=crop&w=900&q=70',
  },
];

/** "Khám phá" — carousel ngang các thẻ ảnh dọc có chữ đè, giống section Discovery của Vinpearl. */
export default function ToursSection() {
  const track = useRef<HTMLDivElement>(null);
  const scroll = (dir: 1 | -1) => {
    const el = track.current;
    if (el) el.scrollBy({ left: dir * el.clientWidth * 0.8, behavior: 'smooth' });
  };

  return (
    <section id="tours" className="scroll-mt-28 py-20">
      <div className="container-page">
        <SectionHeading
          title="Khám phá"
          description="Các tour được thiết kế riêng bởi đội ngũ hướng dẫn viên, tích hợp dự báo thời tiết thực tế"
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
          {TOURS.map((t) => (
            <article
              key={t.name}
              className="group relative aspect-[3/4] w-[78%] shrink-0 snap-start overflow-hidden sm:w-[45%] lg:w-[calc((100%-3rem)/3)]"
            >
              <img
                src={t.image}
                alt={t.name}
                loading="lazy"
                className="absolute inset-0 h-full w-full object-cover transition-transform duration-700 group-hover:scale-105"
              />
              <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/15 to-transparent" />
              <span className="absolute left-5 top-5 bg-white/90 px-3 py-1 text-xs font-medium text-ink-800">
                {t.tag}
              </span>
              <div className="absolute inset-x-5 bottom-6 text-white">
                <h3 className="text-[28px] leading-tight">{t.name}</h3>
                <p className="mt-2 flex items-center gap-4 text-sm text-white/85">
                  <span className="inline-flex items-center gap-1.5">
                    <Clock size={15} /> {t.duration}
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <Star size={15} className="fill-gold-400 text-gold-400" /> {t.rating}
                  </span>
                </p>
                <div className="mt-4 flex items-end justify-between gap-3 border-t border-white/25 pt-4">
                  <p className="text-sm text-white/80">
                    Từ <span className="font-serif text-2xl text-white">{t.price.toLocaleString('vi-VN')} ₫</span>
                  </p>
                  <span
                    className="inline-flex items-center gap-1.5 font-serif text-base font-semibold text-gold-300"
                    title="Chức năng đặt tour sẽ mở khi backend có TourController"
                  >
                    Khám phá <ArrowRight size={18} strokeWidth={1.5} />
                  </span>
                </div>
              </div>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
