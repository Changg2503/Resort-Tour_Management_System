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

const GALLERY = [
  { image: RESTAURANT_PROFILE.spaceImage, alt: 'Không gian dùng bữa trong resort' },
  { image: RESTAURANT_PROFILE.signatureImage, alt: 'Món ăn được trình bày tinh tế' },
  { image: 'https://images.unsplash.com/photo-1515003197210-e0cd71810b5f?auto=format&fit=crop&w=1400&q=80', alt: 'Bàn ăn trong không gian ấm cúng' },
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
        title="Tinh hoa vị giác giữa lòng kỳ nghỉ"
        description={RESTAURANT_PROFILE.summary}
        image={RESTAURANT_PROFILE.heroImage}
      />

      <section className="bg-cream-50 py-16 sm:py-24">
        <div className="container-page grid gap-10 lg:grid-cols-[0.85fr_1.15fr] lg:items-center">
          <div>
            <p className="eyebrow">Giới thiệu nhà hàng</p>
            <h2 className="mt-3 text-4xl leading-tight text-navy-900 sm:text-5xl">Một không gian để thưởng thức chậm rãi</h2>
            <p className="mt-5 text-base leading-8 text-ink-600">{RESTAURANT_PROFILE.description}</p>
            <div className="mt-7 grid gap-3">
              {RESTAURANT_PROFILE.highlights.map((item) => <p key={item} className="flex items-start gap-3 text-sm font-semibold text-ink-700"><Leaf size={18} className="mt-0.5 shrink-0 text-gold-600" />{item}</p>)}
            </div>
          </div>
          <div className="aspect-[4/3] overflow-hidden bg-cream-200"><img src={RESTAURANT_PROFILE.spaceImage} alt="Không gian nhà hàng trong resort" className="h-full w-full object-cover" loading="lazy" /></div>
        </div>
      </section>

      <section className="bg-white py-16 sm:py-24">
        <div className="container-page grid gap-10 lg:grid-cols-[1.05fr_0.95fr] lg:items-center">
          <div className="aspect-[4/3] overflow-hidden bg-cream-100"><img src={RESTAURANT_PROFILE.signatureImage} alt="Món ăn tiêu biểu của nhà hàng" className="h-full w-full object-cover" loading="lazy" /></div>
          <div>
            <p className="eyebrow">Cảm hứng ẩm thực</p>
            <h2 className="mt-3 text-4xl leading-tight text-navy-900 sm:text-5xl">Tôn trọng nguyên liệu, chăm chút từng lớp hương vị</h2>
            <p className="mt-5 text-base leading-8 text-ink-600">Cảm hứng của thực đơn bắt đầu từ những nguyên liệu quen thuộc của miền biển và khu vườn nhiệt đới. Kỹ thuật chế biến hiện đại được dùng để làm rõ vị tươi, giữ lại sự cân bằng và tạo nên một cách thưởng thức nhẹ nhàng.</p>
            <div className="mt-8 grid gap-5 sm:grid-cols-3">
              {['Theo mùa', 'Cân bằng', 'Tinh tế'].map((title) => <article key={title} className="border-t border-cream-300 pt-4"><Sparkles size={18} className="text-gold-600" /><h3 className="mt-2 text-xl text-navy-900">{title}</h3></article>)}
            </div>
          </div>
        </div>
      </section>

      <section className="bg-navy-900 py-16 text-white sm:py-24">
        <div className="container-page grid gap-10 lg:grid-cols-2 lg:items-center">
          <div><p className="eyebrow text-gold-300">Không gian ẩm thực</p><h2 className="mt-3 text-4xl leading-tight sm:text-5xl">Những cuộc gặp đáng nhớ bắt đầu quanh bàn ăn</h2><p className="mt-5 max-w-xl text-base leading-8 text-cream-100/75">Từ bữa sáng thong thả đến buổi tối trò chuyện, không gian được giữ ở nhịp vừa đủ để thực khách tập trung vào món ăn và người đồng hành.</p></div>
          <div className="grid gap-4 sm:grid-cols-2"><div className="border border-white/15 p-6"><ChefHat className="text-gold-400" /><h3 className="mt-4 text-2xl">Chỉn chu trong phục vụ</h3><p className="mt-2 text-sm leading-7 text-cream-100/70">Sự quan tâm thể hiện qua cách đón tiếp, giới thiệu món và chăm sóc trải nghiệm tại bàn.</p></div><div className="border border-white/15 p-6"><Leaf className="text-gold-400" /><h3 className="mt-4 text-2xl">Gần gũi với tự nhiên</h3><p className="mt-2 text-sm leading-7 text-cream-100/70">Hương vị và không gian cùng gợi nhắc tinh thần nghỉ dưỡng ven biển của Phúc Nguyên.</p></div></div>
        </div>
      </section>

      <section className="bg-cream-50 py-16 sm:py-24">
        <div className="container-page"><div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between"><div><p className="eyebrow">Tinh hoa thực đơn</p><h2 className="mt-3 text-4xl text-navy-900 sm:text-5xl">Những lựa chọn theo khẩu vị của bạn</h2></div><Link to={PATH.RESTAURANT_MENU} className="link-explore">Xem thực đơn <ArrowRight size={18} /></Link></div>
          {menuLoading ? <div className="mt-10"><Loading label="Đang tải món nổi bật..." /></div> : menuError ? <p className="mt-8 text-sm text-ink-500">Thực đơn đang được cập nhật. Bạn có thể xem lại tại trang Thực đơn.</p> : featuredItems.length === 0 ? <div className="mt-8"><EmptyState title="Chưa có món nổi bật" description="Thực đơn sẽ được cập nhật khi có dữ liệu món ăn." /></div> : <div className="mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">{featuredItems.map((item) => <article key={item.id} className="border border-cream-300 bg-white"><div className="aspect-[4/3] overflow-hidden bg-cream-200">{item.imageUrl ? <img src={item.imageUrl} alt={item.name} className="h-full w-full object-cover transition duration-500 hover:scale-105" loading="lazy" /> : <div className="grid h-full place-items-center text-gold-600"><UtensilsCrossed size={30} /></div>}</div><div className="p-5"><p className="text-xs font-bold uppercase tracking-wider text-gold-700">{item.nhomMonAnName}</p><h3 className="mt-2 text-xl text-navy-900">{item.name}</h3><p className="mt-3 text-sm font-black text-gold-700">{formatVnd(item.price)}</p></div></article>)}</div>}
          {categories.length > 0 && <p className="mt-8 text-sm text-ink-500">Nhóm món hiện có: {categories.map((category) => category.name).join(' · ')}</p>}
        </div>
      </section>

      <section className="bg-white py-16 sm:py-24"><div className="container-page"><div className="max-w-2xl"><p className="eyebrow">Trải nghiệm ẩm thực</p><h2 className="mt-3 text-4xl text-navy-900 sm:text-5xl">Mỗi bữa ăn mang một nhịp riêng</h2></div><div className="mt-10 grid gap-6 md:grid-cols-3">{RESTAURANT_PROFILE.experiences.map((item) => <article key={item.title} className="border-t-2 border-gold-500 pt-5"><p className="text-xs font-bold uppercase tracking-[0.18em] text-gold-700">Khoảnh khắc</p><h3 className="mt-3 text-2xl text-navy-900">{item.title}</h3><p className="mt-3 text-sm leading-7 text-ink-600">{item.description}</p></article>)}</div></div></section>

      <section className="bg-cream-50 py-16 sm:py-24"><div className="container-page"><div className="grid gap-4 md:grid-cols-[1.2fr_0.8fr] md:grid-rows-2"><div className="row-span-2 aspect-[4/3] overflow-hidden bg-cream-200 md:aspect-auto"><img src={GALLERY[0].image} alt={GALLERY[0].alt} className="h-full w-full object-cover" loading="lazy" /></div><div className="aspect-[16/9] overflow-hidden bg-cream-200"><img src={GALLERY[1].image} alt={GALLERY[1].alt} className="h-full w-full object-cover" loading="lazy" /></div><div className="aspect-[16/9] overflow-hidden bg-cream-200"><img src={GALLERY[2].image} alt={GALLERY[2].alt} className="h-full w-full object-cover" loading="lazy" /></div></div></div></section>

      <section className="bg-navy-950 py-16 text-center text-white sm:py-20"><div className="container-page"><p className="eyebrow text-gold-300">Đặt bàn</p><h2 className="mx-auto mt-3 max-w-2xl text-4xl sm:text-5xl">Dành chỗ cho một trải nghiệm trọn vị</h2><p className="mx-auto mt-4 max-w-xl text-sm leading-7 text-cream-100/75">Chọn thời gian phù hợp và gửi yêu cầu đặt bàn đến nhà hàng.</p><Link to={PATH.RESTAURANT_RESERVATION} className="btn-cta mt-8"><CalendarCheck size={18} /> Đặt bàn nhà hàng</Link></div></section>
    </>
  );
}
