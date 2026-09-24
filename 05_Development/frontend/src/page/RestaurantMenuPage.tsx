import { ArrowDown, ChefHat, Clock3, Leaf } from 'lucide-react';
import MenuOrderPanel from '../components/restaurant/MenuOrderPanel';

export default function RestaurantMenuPage() {
  const scrollToMenu = () => {
    document.getElementById('restaurant-menu')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  return (
    <>
      {/* Section hero giới thiệu trải nghiệm ẩm thực */}
      <section className="relative isolate min-h-107.5 overflow-hidden bg-navy-950 sm:min-h-125">
        <img
          src="https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=2000&q=85"
          alt="Không gian nhà hàng Phúc Nguyên"
          className="absolute inset-0 -z-20 h-full w-full object-cover"
        />
        <div className="absolute inset-0 -z-10 bg-linear-to-r from-navy-950/95 via-navy-950/70 to-navy-950/25" />
        <div className="absolute inset-0 -z-10 bg-linear-to-t from-navy-950/70 via-transparent to-transparent" />

        <div className="container-page flex min-h-107.5 items-center py-14 sm:min-h-125">
          <div className="max-w-3xl">
            <p className="inline-flex items-center gap-2 rounded-full border border-gold-400/35 bg-navy-950/35 px-4 py-2 text-xs font-bold uppercase tracking-[0.22em] text-gold-300 backdrop-blur-sm">
              <ChefHat size={15} /> Ẩm thực Phúc Nguyên
            </p>
            <h1 className="mt-5 max-w-2xl font-serif text-4xl font-semibold leading-tight text-white sm:text-6xl">
              Hương vị địa phương,
              <span className="block text-gold-400">phục vụ tại nơi bạn nghỉ.</span>
            </h1>
            <p className="mt-5 max-w-xl text-base leading-7 text-cream-100/80 sm:text-lg">
              Khám phá thực đơn được chuẩn bị từ nguyên liệu theo mùa và đặt món trực tiếp vào phòng chỉ trong vài thao tác.
            </p>

            {/* Section đặc điểm dịch vụ */}
            <div className="mt-7 flex flex-wrap gap-x-6 gap-y-3 text-sm font-semibold text-cream-100/85">
              <span className="inline-flex items-center gap-2"><Leaf size={17} className="text-gold-400" /> Nguyên liệu chọn lọc</span>
              <span className="inline-flex items-center gap-2"><Clock3 size={17} className="text-gold-400" /> Phục vụ mỗi ngày</span>
              <span className="inline-flex items-center gap-2"><ChefHat size={17} className="text-gold-400" /> Chế biến khi gọi món</span>
            </div>

            <button type="button" onClick={scrollToMenu} className="mt-8 inline-flex cursor-pointer items-center gap-2 bg-gold-500 px-6 py-3 text-sm font-bold text-navy-950 transition hover:bg-gold-400">
              Khám phá thực đơn <ArrowDown size={17} />
            </button>
          </div>
        </div>
      </section>

      {/* Section danh sách thực đơn và đặt món */}
      <section id="restaurant-menu" className="container-page scroll-mt-20 py-12 sm:py-16">
        <div className="mb-8 max-w-2xl">
          <p className="text-xs font-bold uppercase tracking-[0.22em] text-gold-700">Thực đơn hôm nay</p>
          <h2 className="mt-2 font-serif text-3xl font-semibold text-navy-900 sm:text-4xl">Chọn món theo khẩu vị của bạn</h2>
          <p className="mt-3 text-sm leading-6 text-ink-500">Lọc theo nhóm món, xem thông tin chi tiết và thêm vào giỏ.</p>
        </div>
        <MenuOrderPanel mode="ROOM_SERVICE" />
      </section>
    </>
  );
}
