import { Link } from 'react-router-dom';
import { ArrowRight } from 'lucide-react';
import { RESORT_NAME } from '@/constants/system.constant';
import SectionHeading from './SectionHeading';
import PATH from '../../configs/path';
import { classNames } from '../../lib/format';

const ITEMS = [
  {
    title: 'Nghỉ dưỡng',
    desc: 'Trải mình bên những bãi biển đẹp nhất, trong các hạng phòng và villa hướng biển sang trọng.',
    to: PATH.ROOMS,
    image: 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=1200&q=70',
  },
  {
    title: 'Ẩm thực',
    desc: 'Nhà hàng, Room Service tận phòng và thực đơn tinh hoa Á – Âu phục vụ suốt ngày.',
    to: PATH.RESTAURANT_MENU,
    image: 'https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=900&q=70',
  },
  {
    title: 'Tour & Trải nghiệm',
    desc: 'Bà Nà Hills, phố cổ Hội An, Cù Lao Chàm — hành trình khởi hành từ resort cùng hướng dẫn viên.',
    to: PATH.TOURS,
    image: 'https://images.unsplash.com/photo-1583417319070-4a69db38a482?auto=format&fit=crop&w=900&q=70',
  },
  {
    title: 'Hội họp và sự kiện',
    desc: 'Không gian sự kiện đa chức năng cho hội nghị, tiệc cưới và các buổi gặp mặt riêng tư.',
    to: PATH.ABOUT_ME,
    image: 'https://images.unsplash.com/photo-1519167758481-83f550bb49b3?auto=format&fit=crop&w=1200&q=70',
  },
];

/** "Trải nghiệm hệ sinh thái" — lưới 4 thẻ so le (rộng/hẹp) trên nền kem như Vinpearl. */
export default function EcosystemSection() {
  return (
    <section id="ecosystem" className="scroll-mt-28 bg-cream-50 pt-16 pb-20 lg:pt-20">
      <div className="container-page">
        <SectionHeading title={`Trải nghiệm hệ sinh thái ${RESORT_NAME}`} />

        <div className="mt-10 grid gap-x-6 gap-y-12 md:grid-cols-12">
          {ITEMS.map((it, i) => {
            const wide = i === 0 || i === 3;
            return (
              <Link
                key={it.title}
                to={it.to}
                className={classNames('group block', wide ? 'md:col-span-7' : 'md:col-span-5')}
              >
                <div className="aspect-[16/10] overflow-hidden bg-cream-200">
                  <img
                    src={it.image}
                    alt={it.title}
                    loading="lazy"
                    className="h-full w-full object-cover transition-transform duration-700 group-hover:scale-105"
                  />
                </div>
                <h3 className="mt-6 text-[28px] leading-tight text-ink-800 lg:text-[32px]">{it.title}</h3>
                <p className="mt-2 line-clamp-2 text-[15px] text-ink-600">{it.desc}</p>
                <span className="link-explore mt-5">
                  Khám phá <ArrowRight size={20} strokeWidth={1.5} />
                </span>
              </Link>
            );
          })}
        </div>
      </div>
    </section>
  );
}
