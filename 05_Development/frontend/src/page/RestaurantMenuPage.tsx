import { ArrowRight, ChefHat, Leaf } from "lucide-react";
import { Link } from "react-router-dom";
import MenuOrderPanel from "../components/restaurant/MenuOrderPanel";
import RestaurantHero from "../components/restaurant/RestaurantHero";
import PATH from "../configs/path";
import { RESTAURANT_PROFILE } from "../constants/restaurant.constant";

export default function RestaurantMenuPage() {
  return (
    <>
      <RestaurantHero
        eyebrow="Thực đơn · Nhà hàng Hải Vân"
        title="Tinh hoa vị giác, ngay tại không gian nghỉ dưỡng"
        description="Khám phá những món ăn được chuẩn bị theo mùa, cân bằng giữa hương vị Á Đông quen thuộc và cách trình bày hiện đại."
        image={RESTAURANT_PROFILE.heroImage}
      />

      <section className="bg-cream-50 py-10 sm:py-14">
        <div className="container-page grid gap-6 sm:grid-cols-3">
          <div className="flex items-start gap-3">
            <Leaf className="mt-0.5 shrink-0 text-gold-600" size={19} />
            <div>
              <p className="font-bold text-navy-900">Nguyên liệu chọn lọc</p>
              <p className="mt-1 text-sm leading-6 text-ink-500">
                Ưu tiên hương vị tự nhiên và nguyên liệu theo mùa.
              </p>
            </div>
          </div>
          <div className="flex items-start gap-3">
            <ChefHat className="mt-0.5 shrink-0 text-gold-600" size={19} />
            <div>
              <p className="font-bold text-navy-900">Chế biến chỉn chu</p>
              <p className="mt-1 text-sm leading-6 text-ink-500">
                Mỗi món được trình bày để bạn thưởng thức trọn vẹn.
              </p>
            </div>
          </div>
          <div className="flex items-start gap-3">
            <ArrowRight className="mt-0.5 shrink-0 text-gold-600" size={19} />
            <div>
              <p className="font-bold text-navy-900">Đặt món thuận tiện</p>
              <p className="mt-1 text-sm leading-6 text-ink-500">
                Xem chi tiết món và thêm lựa chọn vào giỏ.
              </p>
            </div>
          </div>
        </div>
      </section>

      <section
        id="restaurant-menu"
        className="container-page scroll-mt-20 py-14 pt-8 sm:py-20"
      >
        <div className="mb-9 max-w-2xl">
          <p className="eyebrow">Thực đơn hiện tại</p>
          <h2 className="mt-3 text-4xl leading-tight text-navy-900 sm:text-5xl">
            Chọn món theo khẩu vị của bạn
          </h2>
        </div>
        <MenuOrderPanel mode="ROOM_SERVICE" />
      </section>

      <section className="bg-navy-950 py-14 text-center text-white">
        <div className="container-page">
          <p className="eyebrow text-gold-300">Một trải nghiệm trọn vẹn</p>
          <h2 className="mx-auto mt-3 max-w-2xl text-4xl sm:text-5xl">
            Muốn thưởng thức tại nhà hàng?
          </h2>
          <p className="mx-auto mt-4 max-w-xl text-sm leading-7 text-cream-100/75">
            Gửi yêu cầu đặt bàn để nhân viên hỗ trợ bạn lựa chọn không gian phù
            hợp.
          </p>
          <Link to={PATH.RESTAURANT_RESERVATION} className="btn-cta mt-7">
            Đặt bàn <ArrowRight size={18} />
          </Link>
        </div>
      </section>
    </>
  );
}
