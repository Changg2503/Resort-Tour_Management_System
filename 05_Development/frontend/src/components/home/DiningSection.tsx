import { Link } from 'react-router-dom';
import { ArrowRight } from 'lucide-react';
import PATH from '../../configs/path';

const SERVICES = [
  { title: 'Gọi món tận phòng', sub: 'Room Service cho khách đang lưu trú', to: PATH.RESTAURANT_MENU },
  { title: 'Đặt bàn nhà hàng', sub: 'Kiểm tra bàn trống theo ngày và khung giờ', to: PATH.RESTAURANT_RESERVATION },
  { title: 'Thực đơn hôm nay', sub: 'Tinh hoa ẩm thực Á – Âu do bếp trưởng tuyển chọn', to: PATH.RESTAURANT_MENU },
];

/** Banner 2 cột ảnh + nội dung trên nền navy (giống khối thành viên của Vinpearl). */
export default function DiningSection() {
  return (
    <section id="dining" className="scroll-mt-28 bg-navy-900">
      <div className="grid lg:grid-cols-2">
        <div className="relative min-h-[320px] lg:min-h-[560px]">
          <img
            src="https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=1400&q=70"
            alt="Nhà hàng resort"
            loading="lazy"
            className="absolute inset-0 h-full w-full object-cover"
          />
        </div>

        <div className="flex items-center px-6 py-14 sm:px-12 lg:px-16">
          <div className="max-w-lg">
            <p className="eyebrow text-gold-400">Nhà hàng & F&B</p>
            <h2 className="mt-3 text-[34px] leading-tight text-white lg:text-[42px]">Ẩm thực đẳng cấp 5 sao</h2>
            <p className="mt-4 text-base leading-relaxed text-white/70">
              Từ bữa sáng bên hồ bơi đến bữa tối lãng mạn bên bờ biển — đặt bàn hoặc gọi món tận phòng chỉ với
              vài thao tác.
            </p>

            <ul className="mt-8 divide-y divide-white/10 border-y border-white/10">
              {SERVICES.map((s) => (
                <li key={s.title}>
                  <Link to={s.to} className="group flex items-center justify-between gap-4 py-4">
                    <span>
                      <span className="block font-serif text-xl text-white transition group-hover:text-gold-400">
                        {s.title}
                      </span>
                      <span className="mt-0.5 block text-sm text-white/55">{s.sub}</span>
                    </span>
                    <ArrowRight
                      size={20}
                      strokeWidth={1.5}
                      className="shrink-0 text-gold-500 transition group-hover:translate-x-1"
                    />
                  </Link>
                </li>
              ))}
            </ul>

            <Link to={PATH.RESTAURANT_RESERVATION} className="btn-cta mt-8">
              Đặt bàn ngay
            </Link>
          </div>
        </div>
      </div>
    </section>
  );
}
