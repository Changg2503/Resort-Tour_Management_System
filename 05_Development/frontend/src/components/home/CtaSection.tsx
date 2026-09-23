import { Link } from 'react-router-dom';
import { useAuth } from '../../context/useAuth';
import { RESORT_NAME } from '@/constants/system.constant';

/** Banner thành viên 2 cột (tương tự khối VinClub). */
export default function CtaSection() {
  const { isAuthenticated } = useAuth();

  return (
    <section className="relative isolate overflow-hidden">
      <img
        src="https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=2000&q=70"
        alt=""
        loading="lazy"
        className="absolute inset-0 -z-20 h-full w-full object-cover"
      />
      <div className="absolute inset-0 -z-10 bg-navy-900/80" />

      <div className="container-page grid items-center gap-10 py-20 lg:grid-cols-2">
        <div>
          <p className="eyebrow text-gold-400">Thành viên {RESORT_NAME}</p>
          <h2 className="mt-3 text-[34px] leading-tight text-white lg:text-[44px]">
            Sẵn sàng cho kỳ nghỉ hoàn hảo của bạn?
          </h2>
        </div>
        <div>
          <p className="text-base leading-relaxed text-white/75">
            Tạo tài khoản miễn phí để quản lý đặt phòng, đặt bàn, theo dõi hóa đơn và nhận ưu đãi dành riêng cho
            thành viên.
          </p>
          <div className="mt-8 flex flex-wrap gap-4">
            {isAuthenticated ? (
              <Link to="/rooms" className="btn-cta">
                Xem danh sách phòng
              </Link>
            ) : (
              <>
                <Link to="/register" className="btn-cta">
                  Đăng ký thành viên
                </Link>
                <Link to="/login" className="btn-ghost-light text-base">
                  Đăng nhập
                </Link>
              </>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
