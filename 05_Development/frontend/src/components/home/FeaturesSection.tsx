import { Link } from 'react-router-dom';
import { ArrowRight } from 'lucide-react';
import SectionHeading from './SectionHeading';
import PATH from '../../configs/path';

const OFFERS = [
  {
    title: 'Đặt phòng thông minh — xác nhận tức thì',
    desc: 'Chống trùng lịch, thanh toán VietQR và xác nhận tự động ngay khi nhận tiền — không cần tài khoản.',
    to: PATH.ROOMS,
    image: 'https://images.unsplash.com/photo-1582719508461-905c673771fd?auto=format&fit=crop&w=900&q=70',
  },
  {
    title: 'Giao đồ ăn tận phòng, cộng thẳng vào hóa đơn',
    desc: 'Bếp nhận order real-time, món ăn được tự động ghi vào hóa đơn phòng.',
    to: PATH.RESTAURANT_MENU,
    image: 'https://images.unsplash.com/photo-1551218808-94e220e084d2?auto=format&fit=crop&w=900&q=70',
  },
  {
    title: 'Hóa đơn tổng hợp — check-out một lần',
    desc: 'Thanh toán mọi dịch vụ qua VNPay, Stripe hoặc tiền mặt tại quầy lễ tân.',
    to: PATH.MY_BOOKINGS,
    image: 'https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=900&q=70',
  },
];

/** "Ưu đãi & đặc quyền" — 3 thẻ ảnh + tiêu đề serif, giống section Ưu đãi khuyến mãi. */
export default function FeaturesSection() {
  return (
    <section id="about" className="scroll-mt-28 bg-cream-50 py-20">
      <div className="container-page">
        <SectionHeading
          title="Ưu đãi & đặc quyền"
          description="Một tài khoản cho mọi dịch vụ — minh bạch từ lúc đặt đến khi check-out"
        />

        <div className="mt-10 grid gap-8 md:grid-cols-3">
          {OFFERS.map((o) => (
            <Link key={o.title} to={o.to} className="group block bg-white">
              <div className="aspect-[4/3] overflow-hidden">
                <img
                  src={o.image}
                  alt=""
                  loading="lazy"
                  className="h-full w-full object-cover transition-transform duration-700 group-hover:scale-105"
                />
              </div>
              <div className="p-6">
                <h3 className="text-[22px] leading-snug text-ink-800 transition group-hover:text-gold-600">
                  {o.title}
                </h3>
                <p className="mt-2 text-sm leading-relaxed text-ink-600">{o.desc}</p>
                <span className="link-explore mt-4 text-base">
                  Xem chi tiết <ArrowRight size={18} strokeWidth={1.5} />
                </span>
              </div>
            </Link>
          ))}
        </div>
      </div>
    </section>
  );
}
