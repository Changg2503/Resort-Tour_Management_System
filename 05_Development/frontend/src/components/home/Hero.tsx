import { ArrowRight } from 'lucide-react';
import { RESORT_NAME } from '@/constants/system.constant';

/** Hero toàn màn hình, tiêu đề serif canh trái — theo bố cục trang chủ Vinpearl. */
export default function Hero() {
  return (
    <section className="relative isolate flex min-h-[640px] items-center overflow-hidden lg:h-[92vh]">
      <img
        src="https://images.unsplash.com/photo-1540541338287-41700207dee6?auto=format&fit=crop&w=2000&q=75"
        alt="Resort biển về đêm"
        className="absolute inset-0 -z-20 h-full w-full scale-105 object-cover"
      />
      <div className="absolute inset-0 -z-10 bg-gradient-to-r from-black/65 via-black/30 to-black/10" />
      <div className="absolute inset-x-0 bottom-0 -z-10 h-40 bg-gradient-to-t from-black/40 to-transparent" />

      <div className="container-page w-full pt-24 pb-28 lg:pt-32">
        <div className="max-w-2xl animate-fade-up">
          <h1 className="text-[42px] leading-[1.1] text-white sm:text-6xl lg:text-[64px]">
            Chào mừng đến với {RESORT_NAME}
          </h1>
          <p className="mt-6 max-w-xl text-base leading-relaxed text-white/90 sm:text-lg">
            Đánh thức mọi giác quan với hệ sinh thái nghỉ dưỡng ven biển — lưu trú, ẩm thực và
            tour trải nghiệm, tất cả trong một nền tảng.
          </p>
          <a href="#ecosystem" className="btn-ghost-light mt-9">
            Khám phá <ArrowRight size={20} strokeWidth={1.5} />
          </a>
        </div>
      </div>
    </section>
  );
}
