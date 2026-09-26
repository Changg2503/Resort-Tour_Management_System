import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { Menu, Phone, Search, X, Globe } from 'lucide-react';
import UserDropdownMenu from './UserDropdownMenu';
import Logo from './Logo';
import { useAuth } from '../../context/useAuth';
import { classNames } from '../../lib/format';
import PATH from '../../configs/path';
import { HOTLINE } from '@/constants/system.constant';

const NAV_LEFT = [
  { to: PATH.ROOMS, label: 'Phòng & Villa' },
  { to: '/#dining', label: 'Ẩm thực' },
  { to: PATH.TOURS, label: 'Trải nghiệm' },
];
const NAV_RIGHT = [
  { to: PATH.RESTAURANT_MENU, label: 'Thực đơn' },
  { to: PATH.RESTAURANT_RESERVATION, label: 'Đặt bàn' },
  { to: PATH.ABOUT_ME, label: 'Về chúng tôi' },
];
const NAV_ALL = [...NAV_LEFT, ...NAV_RIGHT];

/**
 * Header kiểu Vinpearl: trong suốt nằm đè lên hero ở trang chủ,
 * chuyển nền trắng khi cuộn / ở các trang khác. Logo ở giữa, menu chia 2 bên,
 * nút "Đặt ngay" màu cam bên phải, hàng tiện ích nhỏ (hotline, đăng nhập, ngôn ngữ) phía trên.
 */
export default function Header() {
  const { isAuthenticated, isStaff, hasRole, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [scrolled, setScrolled] = useState(false);
  // Menu tự đóng khi đổi trang: chỉ "mở" nếu được mở ở đúng URL hiện tại
  const here = location.pathname + location.hash;
  const [openAt, setOpenAt] = useState<string | null>(null);
  const open = openAt === here;

  const isHome = location.pathname === PATH.HOME;
  const transparent = isHome && !scrolled && !open;

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 40);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const handleLogout = async () => {
    await logout();
    navigate('/');
  };

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    classNames(
      'font-serif text-[17px] font-medium transition-colors',
      transparent
        ? 'text-white hover:text-gold-300'
        : isActive
          ? 'text-gold-600'
          : 'text-ink-800 hover:text-gold-600'
    );

  return (
    <header
      className={classNames(
        'fixed inset-x-0 top-0 z-40 transition-all duration-300',
        transparent
          ? 'bg-gradient-to-b from-black/55 to-transparent'
          : 'bg-white shadow-[0_1px_0_rgba(0,0,0,0.06),0_6px_20px_-12px_rgba(21,27,64,0.25)]'
      )}
    >
      {/* Hàng tiện ích */}
      <div className="hidden lg:block">
        <div
          className={classNames(
            'container-page flex h-9 items-center justify-end gap-5 text-[13px]',
            transparent ? 'text-white/90' : 'text-ink-600'
          )}
        >
          <a href={`tel:${HOTLINE.replace(/\s/g, '')}`} className="inline-flex items-center gap-1.5 hover:text-gold-500">
            <Phone size={14} /> Hotline: {HOTLINE}
          </a>
          <span className="h-3 w-px bg-current opacity-30" />
          <Link to={PATH.ROOMS} className="inline-flex items-center gap-1.5 hover:text-gold-500" aria-label="Tìm kiếm">
            <Search size={14} /> Tìm kiếm
          </Link>
          <span className="h-3 w-px bg-current opacity-30" />
          {isAuthenticated ? (
            <UserDropdownMenu />
          ) : (
            <span className="inline-flex items-center gap-1.5">
              <Link to={PATH.LOGIN} className="hover:text-gold-500">Đăng nhập</Link>
              <span className="opacity-50">/</span>
              <Link to={PATH.REGISTER} className="hover:text-gold-500">Đăng ký</Link>
            </span>
          )}
          <span className="h-3 w-px bg-current opacity-30" />
          <span className="inline-flex items-center gap-1.5">
            <Globe size={14} /> VIE
          </span>
        </div>
      </div>

      {/* Hàng chính */}
      <div className="container-page grid h-16 grid-cols-[1fr_auto_1fr] items-center gap-4 lg:h-20">
        <div className="flex items-center gap-8">
          <button
            className={classNames('-ml-1 p-1', transparent ? 'text-white' : 'text-navy-900')}
            aria-label={open ? 'Đóng menu' : 'Mở menu'}
            onClick={() => setOpenAt(open ? null : here)}
          >
            {open ? <X size={28} strokeWidth={1.5} /> : <Menu size={28} strokeWidth={1.5} />}
          </button>
          <nav className="hidden items-center gap-7 xl:flex">
            {NAV_LEFT.map((item) => (
              <NavLink key={item.to} to={item.to} className={navLinkClass}>
                {item.label}
              </NavLink>
            ))}
          </nav>
        </div>

        <Logo light={transparent} />

        <div className="flex items-center justify-end gap-7">
          <nav className="hidden items-center gap-7 xl:flex">
            {NAV_RIGHT.map((item) => (
              <NavLink key={item.to} to={item.to} className={navLinkClass}>
                {item.label}
              </NavLink>
            ))}
          </nav>
          <button onClick={() => navigate(PATH.ROOMS)} className="btn-cta whitespace-nowrap px-4 py-2 text-sm sm:px-7 sm:py-2.5 sm:text-[15px]">
            Đặt ngay
          </button>
        </div>
      </div>

      {/* Menu mở rộng (hamburger) */}
      {open && (
        <div className="max-h-[calc(100vh-4rem)] overflow-y-auto border-t border-cream-200 bg-white">
          <div className="container-page grid gap-8 py-8 md:grid-cols-[2fr_1fr]">
            <nav className="grid gap-1 sm:grid-cols-2">
              {NAV_ALL.map((item) => (
                <Link
                  key={item.to}
                  to={item.to}
                  className="border-b border-cream-200 py-3 font-serif text-2xl text-ink-800 transition hover:pl-2 hover:text-gold-600"
                >
                  {item.label}
                </Link>
              ))}
            </nav>
            <div className="flex flex-col gap-3 bg-cream-50 p-6">
              <p className="eyebrow">Tài khoản</p>
              {isAuthenticated ? (
                <>
                  {isStaff && (
                    <Link to={PATH.ADMIN} className="text-sm font-medium hover:text-gold-600">
                      Bảng điều khiển quản trị
                    </Link>
                  )}
                  {hasRole('TOUR_GUIDE') && (
                    <Link to={PATH.GUIDE_MY_TOURS} className="text-sm font-medium hover:text-gold-600">
                      Lịch dẫn tour (Manifest)
                    </Link>
                  )}
                  <Link to={PATH.PROFILE} className="text-sm font-medium hover:text-gold-600">
                    Thông tin cá nhân
                  </Link>
                  <Link to={PATH.MY_BOOKINGS} className="text-sm font-medium hover:text-gold-600">
                    Dịch vụ đã đặt
                  </Link>
                  <button onClick={handleLogout} className="mt-2 text-left text-sm font-medium text-red-600">
                    Đăng xuất
                  </button>
                </>
              ) : (
                <>
                  <Link to={PATH.LOGIN} className="btn-cta">Đăng nhập</Link>
                  <Link
                    to={PATH.REGISTER}
                    className="inline-flex items-center justify-center border border-navy-900 px-7 py-3 font-serif font-semibold text-navy-900 transition hover:bg-navy-900 hover:text-white"
                  >
                    Đăng ký thành viên
                  </Link>
                </>
              )}
              <p className="mt-4 text-sm text-ink-600">
                Hotline: <span className="font-semibold text-navy-900">{HOTLINE}</span>
              </p>
            </div>
          </div>
        </div>
      )}
    </header>
  );
}
