import { useEffect, useState } from 'react';
import { ArrowRight, CalendarCheck, ChefHat, Leaf, Sparkles, UtensilsCrossed } from 'lucide-react';
import { Link } from 'react-router-dom';
import RestaurantHero from '../components/restaurant/RestaurantHero';
import { EmptyState, Loading } from '@/components/common/Feedback';
import PATH from '../configs/path';
import { RESTAURANT_PROFILE } from '../constants/restaurant.constant';
import { getErrorMessage } from '../services/http';
import { restaurantService } from '../services/restaurantService';
import { formatVnd } from '../lib/format';
import type { MonAnResponse, NhomMonAnResponse } from '../types';

const FEATURED_STORIES = [
  {
    eyebrow: 'Không gian',
    title: 'Một nhịp dùng bữa thật thư thái',
    description: 'Những khoảng sáng, chất liệu tự nhiên và cách sắp đặt vừa đủ để mỗi bàn ăn giữ được sự riêng tư, ấm áp và gần gũi với tinh thần nghỉ dưỡng.',
    image: RESTAURANT_PROFILE.spaceImage,
    alt: 'Không gian dùng bữa tại nhà hàng',
    imageFirst: false,
  },
  {
    eyebrow: 'Tinh hoa thực đơn',
    title: 'Hương vị được chăm chút từ nguyên liệu',
    description: 'Thực đơn kết nối nguyên liệu địa phương với kỹ thuật chế biến hiện đại, giữ lại vị tươi và tạo nên những món ăn cân bằng, dễ nhớ.',
    image: RESTAURANT_PROFILE.signatureImage,
    alt: 'Món ăn được trình bày tinh tế',
    imageFirst: true,
  },
  {
    eyebrow: 'Phục vụ',
    title: 'Sự tinh tế nằm trong từng khoảnh khắc',
    description: 'Từ lời chào đầu tiên đến cách giới thiệu món, đội ngũ luôn hướng đến trải nghiệm tự nhiên, chu đáo và vừa vặn với từng cuộc gặp.',
    image: 'https://images.unsplash.com/photo-1552566626-52f8b828add9?auto=format&fit=crop&w=1400&q=80',
    alt: 'Bàn ăn được chuẩn bị chu đáo',
    imageFirst: false,
  },
] as const;

const GALLERY = [
  { image: RESTAURANT_PROFILE.spaceImage, alt: 'Không gian nhà hàng' },
  { image: RESTAURANT_PROFILE.signatureImage, alt: 'Món ăn đặc trưng' },
  { image: 'https://images.unsplash.com/photo-1515003197210-e0cd71810b5f?auto=format&fit=crop&w=1400&q=80', alt: 'Bàn ăn trong không gian ấm cúng' },
  { image: 'https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=1400&q=80', alt: 'Không gian ẩm thực ven biển' },
];

const DAYPARTS = [
  { title: 'Buổi sáng', description: 'Khởi đầu nhẹ nhàng với những lựa chọn tươi mới và nhịp dùng bữa thong thả.' },
  { title: 'Buổi trưa', description: 'Một khoảng nghỉ cân bằng giữa ngày, nơi món ăn được phục vụ vừa đủ và trọn vị.' },
  { title: 'Buổi tối', description: 'Ánh đèn dịu, câu chuyện dài hơn và những món ăn dành cho thời gian sum họp.' },
];

export default function RestaurantLandingPage() {
  const [categories, setCategories] = useState<NhomMonAnResponse[]>([]);
  const [featuredItems, setFeaturedItems] = useState<MonAnResponse[]>([]);
  const [menuLoading, setMenuLoading] = useState(true);
  const [menuError, setMenuError] = useState('');

  useEffect(() => {
    let mounted = true;
    Promise.all([restaurantService.listCategories(), restaurantService.listMenuItems(undefined, 0)])
      .then(([categoryData, menuData]) => {
        if (!mounted) return;
        setCategories(categoryData);
        setFeaturedItems(Array.isArray(menuData) ? menuData.slice(0, 4) : menuData.content.slice(0, 4));
      })
      .catch((error) => mounted && setMenuError(getErrorMessage(error)))
      .finally(() => mounted && setMenuLoading(false));

    return () => { mounted = false; };
  }, []);

  return (
    <>
      <RestaurantHero
        eyebrow={`${RESTAURANT_PROFILE.name} · ${RESTAURANT_PROFILE.cuisine}`}
        title="Trải nghiệm ẩm thực đa dạng tinh túy tại Phúc Nguyên Resort"
        description={RESTAURANT_PROFILE.summary}
        image={RESTAURANT_PROFILE.heroImage}
      >
        <Link to={PATH.RESTAURANT_MENU} className="btn-cta">Khám phá thực đơn <ArrowRight size={18} /></Link>
      </RestaurantHero>

      <section className="bg-cream-50 py-16 sm:py-24 lg:py-28">
        <div className="container-page grid gap-10 lg:grid-cols-[0.9fr_1.1fr] lg:items-center lg:gap-20">
          <div className="max-w-xl">
            <p className="eyebrow">Một nhà hàng duy nhất</p>
            <h2 className="mt-4 text-4xl leading-tight text-navy-900 sm:text-5xl">Nơi mỗi bữa ăn trở thành một phần của kỳ nghỉ</h2>
            <p className="mt-6 text-base leading-8 text-ink-600">{RESTAURANT_PROFILE.description}</p>
            <div className="mt-8 grid gap-4 border-t border-cream-300 pt-6">
              {RESTAURANT_PROFILE.highlights.map((item) => (
                <p key={item} className="flex items-start gap-3 text-sm font-semibold leading-6 text-ink-700">
                  <Leaf size={18} className="mt-0.5 shrink-0 text-gold-600" />
                  {item}
                </p>
              ))}
            </div>
          </div>
          <div className="aspect-[4/5] overflow-hidden bg-cream-200">
            <img src={RESTAURANT_PROFILE.spaceImage} alt="Không gian dùng bữa tại nhà hàng" className="h-full w-full object-cover" loading="lazy" />
          </div>
        </div>
      </section>

      <section className="bg-white py-16 sm:py-24 lg:py-28">
        <div className="container-page">
          <div className="max-w-2xl">
            <p className="eyebrow">Khám phá nhà hàng</p>
            <h2 className="mt-4 text-4xl leading-tight text-navy-900 sm:text-5xl">Ba lát cắt của một trải nghiệm trọn vẹn</h2>
          </div>
          <div className="mt-14 grid gap-16 lg:gap-24">
            {FEATURED_STORIES.map((story) => (
              <article key={story.title} className={`grid gap-8 lg:grid-cols-2 lg:items-center lg:gap-16 ${story.imageFirst ? '' : 'lg:[&>div:first-child]:order-2'}`}>
                <div className="aspect-[4/3] overflow-hidden bg-cream-200">
                  <img src={story.image} alt={story.alt} className="h-full w-full object-cover transition duration-700 hover:scale-105" loading="lazy" />
                </div>
                <div className="max-w-xl">
                  <p className="eyebrow">{story.eyebrow}</p>
                  <h3 className="mt-4 text-3xl leading-tight text-navy-900 sm:text-4xl">{story.title}</h3>
                  <p className="mt-5 text-base leading-8 text-ink-600">{story.description}</p>
                  <div className="mt-7 h-px w-14 bg-gold-500" />
                </div>
              </article>
            ))}
          </div>
        </div>
      </section>

      <section className="bg-navy-900 py-16 text-white sm:py-24 lg:py-28">
        <div className="container-page">
          <div className="grid gap-10 lg:grid-cols-[0.8fr_1.2fr] lg:items-end lg:gap-20">
            <div>
              <p className="eyebrow text-gold-300">Nhịp một ngày bên bàn ăn</p>
              <h2 className="mt-4 text-4xl leading-tight sm:text-5xl">Mỗi thời điểm có một cách thưởng thức riêng</h2>
            </div>
            <p className="max-w-xl text-base leading-8 text-cream-100/75">Từ buổi sáng thong thả đến buổi tối trò chuyện, nhà hàng giữ lại một nhịp vừa đủ để thực khách tập trung vào hương vị và những người đồng hành.</p>
          </div>
          <div className="mt-14 grid gap-8 border-t border-white/15 pt-8 md:grid-cols-3">
            {DAYPARTS.map((part, index) => (
              <article key={part.title} className="border-l border-gold-500/70 pl-5">
                <p className="text-sm font-bold text-gold-300">0{index + 1}</p>
                <h3 className="mt-4 text-2xl">{part.title}</h3>
                <p className="mt-3 text-sm leading-7 text-cream-100/70">{part.description}</p>
              </article>
            ))}
          </div>
        </div>
      </section>

      <section className="bg-cream-50 py-16 sm:py-24 lg:py-28">
        <div className="container-page">
          <div className="flex flex-col gap-5 sm:flex-row sm:items-end sm:justify-between">
            <div className="max-w-2xl">
              <p className="eyebrow">Tinh hoa thực đơn</p>
              <h2 className="mt-4 text-4xl leading-tight text-navy-900 sm:text-5xl">Những lựa chọn theo khẩu vị của bạn</h2>
              <p className="mt-4 text-base leading-7 text-ink-600">Khám phá món ăn đang được phục vụ tại nhà hàng, với giá và trạng thái được cập nhật từ thực đơn hiện tại.</p>
            </div>
            <Link to={PATH.RESTAURANT_MENU} className="link-explore shrink-0">Xem thực đơn <ArrowRight size={18} /></Link>
          </div>
          {menuLoading ? <div className="mt-10"><Loading label="Đang tải món nổi bật..." /></div> : menuError ? <p className="mt-8 text-sm text-ink-500">Thực đơn đang được cập nhật. Bạn có thể xem lại tại trang Thực đơn.</p> : featuredItems.length === 0 ? <div className="mt-8"><EmptyState title="Chưa có món nổi bật" description="Thực đơn sẽ được cập nhật khi có dữ liệu món ăn." /></div> : <div className="mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">{featuredItems.map((item) => <article key={item.id} className="border border-cream-300 bg-white"><div className="aspect-[4/3] overflow-hidden bg-cream-200">{item.imageUrl ? <img src={item.imageUrl} alt={item.name} className="h-full w-full object-cover transition duration-500 hover:scale-105" loading="lazy" /> : <div className="grid h-full place-items-center text-gold-600"><UtensilsCrossed size={30} /></div>}</div><div className="p-5"><p className="text-xs font-bold uppercase tracking-wider text-gold-700">{item.nhomMonAnName}</p><h3 className="mt-2 text-xl text-navy-900">{item.name}</h3><p className="mt-3 text-sm font-black text-gold-700">{formatVnd(item.price)}</p></div></article>)}</div>}
          {categories.length > 0 && <p className="mt-8 text-sm text-ink-500">Nhóm món hiện có: {categories.map((category) => category.name).join(' · ')}</p>}
        </div>
      </section>

      <section className="bg-white py-16 sm:py-24 lg:py-28">
        <div className="container-page">
          <div className="flex items-end justify-between gap-6">
            <div className="max-w-2xl">
              <p className="eyebrow">Trải nghiệm đặc trưng</p>
              <h2 className="mt-4 text-4xl leading-tight text-navy-900 sm:text-5xl">Những khoảnh khắc đáng nhớ quanh bàn ăn</h2>
            </div>
            <Sparkles className="hidden shrink-0 text-gold-500 sm:block" size={28} />
          </div>
          <div className="mt-12 grid gap-4 md:grid-cols-[1.25fr_0.75fr] md:grid-rows-2">
            <div className="row-span-2 aspect-[4/3] overflow-hidden bg-cream-200 md:aspect-auto"><img src={GALLERY[0].image} alt={GALLERY[0].alt} className="h-full w-full object-cover" loading="lazy" /></div>
            <div className="aspect-[16/9] overflow-hidden bg-cream-200"><img src={GALLERY[1].image} alt={GALLERY[1].alt} className="h-full w-full object-cover" loading="lazy" /></div>
            <div className="aspect-[16/9] overflow-hidden bg-cream-200"><img src={GALLERY[2].image} alt={GALLERY[2].alt} className="h-full w-full object-cover" loading="lazy" /></div>
          </div>
          <div className="mt-4 grid gap-4 sm:grid-cols-2"><div className="aspect-[16/9] overflow-hidden bg-cream-200"><img src={GALLERY[3].image} alt={GALLERY[3].alt} className="h-full w-full object-cover" loading="lazy" /></div><div className="flex items-center border-t-2 border-gold-500 py-6 sm:px-8"><div><ChefHat className="text-gold-600" size={24} /><p className="mt-4 text-lg leading-8 text-ink-700">Một không gian được tạo nên để món ăn, cuộc trò chuyện và cảm xúc có thể cùng hiện diện.</p></div></div></div>
        </div>
      </section>

      <section className="relative isolate overflow-hidden bg-navy-950 py-20 text-center text-white sm:py-28">
        <img src={RESTAURANT_PROFILE.heroImage} alt="Không gian ẩm thực của nhà hàng" className="absolute inset-0 -z-10 h-full w-full object-cover opacity-20" loading="lazy" />
        <div className="container-page">
          <p className="eyebrow text-gold-300">Đặt bàn tại nhà hàng</p>
          <h2 className="mx-auto mt-4 max-w-2xl text-4xl leading-tight sm:text-5xl">Dành chỗ cho một trải nghiệm trọn vị</h2>
          <p className="mx-auto mt-5 max-w-xl text-base leading-7 text-cream-100/75">Chọn thời gian phù hợp và gửi yêu cầu đặt bàn đến Nhà hàng Hải Vân.</p>
          <Link to={PATH.RESTAURANT_RESERVATION} className="btn-cta mt-8"><CalendarCheck size={18} /> Đặt bàn ngay</Link>
        </div>
      </section>
    </>
  );
}
