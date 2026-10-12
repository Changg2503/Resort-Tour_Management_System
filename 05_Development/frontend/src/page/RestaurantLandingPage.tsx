import { Link } from 'react-router-dom';
import { ArrowRight, CalendarCheck, ChefHat, Leaf, Sparkles, UtensilsCrossed } from 'lucide-react';
import PATH from '../configs/path';
import { RESTAURANT_PROFILE } from '../constants/restaurant.constant';

const STATS = [
  { label: 'Phong cách', value: 'Á - Âu' },
  { label: 'Không gian', value: 'Resort' },
  { label: 'Phục vụ', value: 'Mỗi ngày' },
];

export default function RestaurantLandingPage() {
  return (
    <>
      <section className="relative isolate min-h-[calc(100vh-4rem)] overflow-hidden bg-navy-950 lg:min-h-[calc(100vh-116px)]">
        <img
          src={RESTAURANT_PROFILE.heroImage}
          alt={RESTAURANT_PROFILE.name}
          className="absolute inset-0 -z-20 h-full w-full object-cover"
        />
        <div className="absolute inset-0 -z-10 bg-linear-to-r from-navy-950/95 via-navy-950/70 to-navy-950/25" />
        <div className="absolute inset-x-0 bottom-0 -z-10 h-40 bg-linear-to-t from-navy-950 to-transparent" />

        <div className="container-page flex min-h-[calc(100vh-4rem)] items-center py-16 lg:min-h-[calc(100vh-116px)]">
          <div className="max-w-3xl">
            <p className="inline-flex items-center gap-2 border border-gold-400/40 bg-navy-950/35 px-4 py-2 text-xs font-bold uppercase tracking-[0.22em] text-gold-300 backdrop-blur-sm">
              <ChefHat size={15} /> {RESTAURANT_PROFILE.cuisine}
            </p>
            <h1 className="mt-5 max-w-3xl font-serif text-5xl font-semibold leading-tight text-white sm:text-7xl">
              {RESTAURANT_PROFILE.name}
            </h1>
            <p className="mt-5 max-w-2xl text-base leading-7 text-cream-100/85 sm:text-lg">
              {RESTAURANT_PROFILE.summary}
            </p>

            <div className="mt-8 flex flex-col gap-3 sm:flex-row">
              <Link to={PATH.RESTAURANT_MENU} className="btn-cta">
                Xem thực đơn <UtensilsCrossed size={18} />
              </Link>
              <Link to={PATH.RESTAURANT_RESERVATION} className="btn-ghost-light">
                Đặt bàn <CalendarCheck size={18} />
              </Link>
            </div>
          </div>
        </div>
      </section>

      <section className="bg-navy-950 pb-14">
        <div className="container-page grid border-y border-white/10 text-white sm:grid-cols-3">
          {STATS.map((item) => (
            <div key={item.label} className="border-white/10 py-6 sm:border-r sm:px-6 sm:last:border-r-0">
              <p className="text-xs font-bold uppercase tracking-[0.22em] text-gold-400">{item.label}</p>
              <p className="mt-2 font-serif text-3xl">{item.value}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="bg-cream-50 py-16 sm:py-20">
        <div className="container-page grid gap-10 lg:grid-cols-[0.95fr_1.05fr] lg:items-center">
          <div>
            <p className="eyebrow">Không gian ẩm thực</p>
            <h2 className="mt-3 text-4xl leading-tight text-navy-900 sm:text-5xl">
              Một nhà hàng, nhiều nhịp thưởng thức trong ngày
            </h2>
            <p className="mt-5 text-base leading-8 text-ink-600">{RESTAURANT_PROFILE.description}</p>
            <div className="mt-7 grid gap-3">
              {RESTAURANT_PROFILE.highlights.map((item) => (
                <p key={item} className="flex items-start gap-3 text-sm font-semibold text-ink-700">
                  <Leaf size={18} className="mt-0.5 shrink-0 text-gold-600" /> {item}
                </p>
              ))}
            </div>
          </div>

          <div className="aspect-[4/3] overflow-hidden bg-cream-200">
            <img
              src={RESTAURANT_PROFILE.spaceImage}
              alt="Không gian nhà hàng trong resort"
              className="h-full w-full object-cover"
              loading="lazy"
            />
          </div>
        </div>
      </section>

      <section className="bg-white py-16 sm:py-20">
        <div className="container-page">
          <div className="max-w-2xl">
            <p className="eyebrow">Trải nghiệm nổi bật</p>
            <h2 className="mt-3 text-4xl leading-tight text-navy-900 sm:text-5xl">
              Từ bữa sáng nhẹ nhàng đến bữa tối trọn vị
            </h2>
          </div>

          <div className="mt-10 grid gap-8 lg:grid-cols-[1.05fr_0.95fr] lg:items-stretch">
            <div className="aspect-[16/10] overflow-hidden bg-cream-100 lg:aspect-auto">
              <img
                src={RESTAURANT_PROFILE.signatureImage}
                alt="Món ăn nổi bật của nhà hàng"
                className="h-full w-full object-cover"
                loading="lazy"
              />
            </div>
            <div className="grid gap-4">
              {RESTAURANT_PROFILE.experiences.map((item) => (
                <article key={item.title} className="border border-cream-300 bg-cream-50 p-6">
                  <Sparkles size={20} className="text-gold-600" />
                  <h3 className="mt-3 text-2xl text-navy-900">{item.title}</h3>
                  <p className="mt-2 text-sm leading-7 text-ink-600">{item.description}</p>
                </article>
              ))}
            </div>
          </div>

          <div className="mt-10 flex flex-col gap-3 sm:flex-row">
            <Link to={PATH.RESTAURANT_MENU} className="btn-cta">
              Xem thực đơn <ArrowRight size={18} />
            </Link>
            <Link to={PATH.RESTAURANT_RESERVATION} className="inline-flex items-center justify-center gap-2 border border-navy-900 px-7 py-3 font-serif text-base font-semibold text-navy-900 transition hover:bg-navy-900 hover:text-white">
              Đặt bàn
            </Link>
          </div>
        </div>
      </section>
    </>
  );
}
