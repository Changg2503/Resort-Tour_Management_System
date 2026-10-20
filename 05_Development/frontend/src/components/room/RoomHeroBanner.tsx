import { RESORT_NAME } from '@/constants/system.constant';

interface RoomHeroBannerProps {
  appliedRooms: number;
  appliedAdults: number;
  appliedChildren: number;
  appliedInfants: number;
}

/**
 * Banner đầu trang danh sách phòng & villa cao cấp.
 *
 * @trace UC06
 */
export default function RoomHeroBanner({
  appliedRooms,
  appliedAdults,
  appliedChildren,
  appliedInfants,
}: RoomHeroBannerProps) {
  return (
    <section className="relative isolate overflow-hidden">
      <img
        src="https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?auto=format&fit=crop&w=2000&q=70"
        alt="Phòng và Villa cao cấp"
        className="absolute inset-0 -z-20 h-full w-full object-cover"
      />
      <div className="absolute inset-0 -z-10 bg-linear-to-r from-black/65 to-black/15" />
      <div className="container-page py-16 lg:py-24">
        <p className="text-sm text-white/75">Trang chủ / Lưu trú</p>
        <h1 className="mt-2 text-[36px] leading-tight text-white sm:text-[48px]">
          Phòng &amp; Villa cao cấp
        </h1>
        <p className="mt-2 max-w-xl text-white/85">
          {appliedAdults > 0
            ? `${appliedRooms} phòng phù hợp cho ${appliedAdults} người lớn${appliedChildren > 0 ? `, ${appliedChildren} trẻ em` : ''}${appliedInfants > 0 ? `, ${appliedInfants} em bé` : ''}`
            : `Toàn bộ hạng phòng đang kinh doanh tại ${RESORT_NAME}`}
        </p>
      </div>
    </section>
  );
}
