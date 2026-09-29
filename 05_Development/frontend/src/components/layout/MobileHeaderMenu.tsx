import { useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CalendarCheck, ChevronDown, LogOut, Phone, Search, ShieldCheck, User } from 'lucide-react';
import PATH from '../../configs/path';
import { HOTLINE } from '../../constants/system.constant';
import { useAuth } from '../../context/useAuth';
import { classNames } from '../../lib/format';
import WeatherWidget from './WeatherWidget';

interface NavItem {
  to: string;
  label: string;
}

interface MobileHeaderMenuProps {
  items: NavItem[];
  onClose: () => void;
}

export default function MobileHeaderMenu({ items, onClose }: MobileHeaderMenuProps) {
  const { user, isAuthenticated, isStaff, logout } = useAuth();
  const navigate = useNavigate();
  const [accountOpen, setAccountOpen] = useState(false);

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose();
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [onClose]);

  const handleLogout = async () => {
    onClose();
    await logout();
    navigate(PATH.LOGIN);
  };

  return (
    <div className="max-h-[calc(100dvh-4rem)] overflow-y-auto border-t border-cream-200 bg-white text-navy-900 shadow-xl xl:hidden">
      <div className="container-page py-5 sm:py-7">
        {/* Thời tiết dành cho thiết bị cảm ứng */}
        <WeatherWidget variant="mobile" />

        {/* Điều hướng chính */}
        <nav className="mt-5 border-t border-cream-300" aria-label="Điều hướng di động">
          {items.map((item, index) => (
            <Link
              key={item.to}
              to={item.to}
              onClick={onClose}
              className="group grid grid-cols-[2rem_1fr_auto] items-center border-b border-cream-200 py-3.5 transition-colors hover:text-gold-700"
            >
              <span className="text-xs font-semibold text-ink-400">{String(index + 1).padStart(2, '0')}</span>
              <span className="font-serif text-xl font-medium sm:text-2xl">{item.label}</span>
              <span className="text-lg text-gold-600 transition-transform group-hover:translate-x-1">→</span>
            </Link>
          ))}

          {/* Dropdown tài khoản nằm trực tiếp trong danh sách nav */}
          <div className="border-b border-cream-200">
            <button
              type="button"
              onClick={() => setAccountOpen((current) => !current)}
              className="grid w-full grid-cols-[2rem_1fr_auto] items-center py-3.5 text-left transition-colors hover:text-gold-700"
              aria-expanded={accountOpen}
              aria-controls="mobile-account-menu"
            >
              <User size={16} className="text-ink-400" />
              <span className="font-serif text-xl font-medium sm:text-2xl">Tài khoản</span>
              <ChevronDown size={19} className={classNames('transition-transform duration-200', accountOpen && 'rotate-180')} />
            </button>

            {accountOpen ? (
              <div id="mobile-account-menu" className="mb-4 border-l-2 border-gold-500 bg-cream-50 px-4 py-3">
                {isAuthenticated ? (
                  <>
                    <div className="mb-2 border-b border-cream-200 pb-3">
                      <p className="font-semibold text-navy-900">{user?.fullName || 'Tài khoản thành viên'}</p>
                      <p className="mt-0.5 truncate text-xs text-ink-500">{user?.email}</p>
                    </div>
                    <AccountLink to={PATH.PROFILE} icon={<User size={16} />} onClick={onClose}>Thông tin cá nhân</AccountLink>
                    <AccountLink to={PATH.MY_BOOKINGS} icon={<CalendarCheck size={16} />} onClick={onClose}>Dịch vụ đã đặt</AccountLink>
                    {isStaff ? (
                      <AccountLink to={PATH.ADMIN} icon={<ShieldCheck size={16} />} onClick={onClose}>Bảng điều khiển quản trị</AccountLink>
                    ) : null}
                    <button type="button" onClick={handleLogout} className="flex w-full items-center gap-3 py-2.5 text-sm font-semibold text-red-600">
                      <LogOut size={16} /> Đăng xuất
                    </button>
                  </>
                ) : (
                  <div className="grid grid-cols-2 gap-3">
                    <Link to={PATH.LOGIN} onClick={onClose} className="btn-cta px-4 py-2.5 text-sm">Đăng nhập</Link>
                    <Link to={PATH.REGISTER} onClick={onClose} className="flex items-center justify-center border border-navy-900 px-4 py-2.5 text-sm font-semibold">Đăng ký</Link>
                  </div>
                )}
              </div>
            ) : null}
          </div>
        </nav>

        {/* Tiện ích liên hệ và tìm kiếm */}
        <div className="mt-5 grid grid-cols-2 divide-x divide-cream-300 border border-cream-300 text-sm font-semibold">
          <a href={`tel:${HOTLINE.replace(/\s/g, '')}`} className="flex items-center justify-center gap-2 px-3 py-3.5 hover:text-gold-700">
            <Phone size={16} /> Gọi hotline
          </a>
          <Link to={PATH.ROOMS} onClick={onClose} className="flex items-center justify-center gap-2 px-3 py-3.5 hover:text-gold-700">
            <Search size={16} /> Tìm phòng
          </Link>
        </div>
      </div>
    </div>
  );
}

function AccountLink({ to, icon, onClick, children }: { to: string; icon: ReactNode; onClick: () => void; children: ReactNode }) {
  return (
    <Link to={to} onClick={onClick} className="flex items-center gap-3 border-b border-cream-200 py-2.5 text-sm font-semibold text-ink-700 hover:text-gold-700">
      <span className="text-gold-600">{icon}</span>
      {children}
    </Link>
  );
}
