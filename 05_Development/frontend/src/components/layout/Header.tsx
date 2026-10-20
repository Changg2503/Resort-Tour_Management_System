import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { Menu, Phone, Search, X, Globe } from 'lucide-react';
import UserDropdownMenu from './UserDropdownMenu';
import WeatherWidget from './WeatherWidget';
import MobileHeaderMenu from './MobileHeaderMenu';
import { useAuth } from '../../context/useAuth';
import { classNames } from '../../lib/format';
import PATH from '../../configs/path';
import { HOTLINE } from '@/constants/system.constant';
import Logo from './Logo';

const NAV_LEFT = [
  { to: PATH.ROOMS, label: 'Phòng & Villa' },
  { to: PATH.RESTAURANT, label: 'Ẩm thực' },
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
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [scrolled, setScrolled] = useState(false);
  const scrollFrame = useRef<number | null>(null);
  // Menu tự đóng khi đổi trang: chỉ "mở" nếu được mở ở đúng URL hiện tại
  const here = location.pathname + location.hash;
  const [openAt, setOpenAt] = useState<string | null>(null);
  const open = openAt === here;

  const isHome = location.pathname === PATH.HOME;
  const transparent = isHome && !scrolled && !open;

  useEffect(() => {
    const onScroll = () => {
      if (scrollFrame.current !== null) return;
      scrollFrame.current = window.requestAnimationFrame(() => {
        setScrolled(window.scrollY > 56);
        scrollFrame.current = null;
      });
    };
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => {
      window.removeEventListener('scroll', onScroll);
      if (scrollFrame.current !== null) window.cancelAnimationFrame(scrollFrame.current);
    };
  }, []);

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
          ? 'bg-linear-to-b from-black/55 to-transparent'
          : 'bg-white shadow-[0_1px_0_rgba(0,0,0,0.06),0_6px_20px_-12px_rgba(21,27,64,0.25)]'
      )}
    >
      {/* Hàng tiện ích */}
      <div
        className={classNames(
          'relative z-50 hidden transition-[max-height,opacity,transform] duration-300 ease-out lg:block',
          scrolled
            ? 'pointer-events-none max-h-0 -translate-y-2 overflow-hidden opacity-0'
            : 'mt-1 max-h-10 translate-y-0 overflow-visible opacity-100'
        )}
      >
        <div
          className={classNames(
            'container-page flex h-9 items-center justify-between text-[13px]',
            transparent ? 'text-white/90' : 'text-ink-600'
          )}
        >
          {/* Widget thời tiết Đà Nẵng */}
          <WeatherWidget transparent={transparent} />

          {/* Hotline + Tìm kiếm + Ngôn ngữ + Tài khoản */}
          <div className="flex items-center gap-5">
            <a href={`tel:${HOTLINE.replace(/\s/g, '')}`} className="inline-flex items-center gap-1.5 hover:text-gold-500">
              <Phone size={14} /> Hotline: {HOTLINE}
            </a>

            <span className="h-3 w-px bg-current opacity-30" />
            <Link to={PATH.BOOKING_LOOKUP} className="inline-flex items-center gap-1.5 hover:text-gold-500" aria-label="Tra cứu đơn">
              <Search size={14} /> Tra cứu đơn
            </Link>
            <span className="h-3 w-px bg-current opacity-30" />

            <span className="inline-flex items-center gap-1.5">
              <Globe size={14} /> VIE
            </span>

            <span className="h-3 w-px bg-current opacity-30" />
            {isAuthenticated ? (
              <UserDropdownMenu transparent={transparent} />
            ) : (
              <span className="inline-flex items-center gap-1.5">
                <Link to={PATH.LOGIN} className="hover:text-gold-500">Đăng nhập</Link>
                <span className="opacity-50">/</span>
                <Link to={PATH.REGISTER} className="hover:text-gold-500">Đăng ký</Link>
              </span>
            )}
          </div>
        </div>
      </div>

      {/* Hàng chính */}
      <div
        className={classNames(
          'container-page grid h-16 grid-cols-[1fr_auto_1fr] items-center gap-4 transition-[height] duration-300',
          scrolled ? 'lg:h-16' : 'lg:h-20'
        )}
      >
        <div className="flex items-center gap-8">

          {/* Mobile menu */}
          <button
            className={`-ml-1 p-1 block xl:hidden ${transparent ? 'text-white' : 'text-navy-900'}`}
            aria-label={open ? 'Đóng menu' : 'Mở menu'}
            aria-expanded={open}
            aria-controls="mobile-header-menu"
            onClick={() => setOpenAt(open ? null : here)}
          >
            {open ? <X size={28} strokeWidth={1.5} /> : <Menu size={28} strokeWidth={1.5} />}
          </button>

          {/* Desktop menu */}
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
        <div id="mobile-header-menu">
          <MobileHeaderMenu items={NAV_ALL} onClose={() => setOpenAt(null)} />
        </div>
      )}
    </header>
  );
}
