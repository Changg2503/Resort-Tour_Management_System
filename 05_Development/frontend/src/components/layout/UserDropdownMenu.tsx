import { useState, useRef, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { User, CalendarCheck, ShieldCheck, LogOut, ChevronDown } from 'lucide-react';
import { useAuth } from '../../context/useAuth';
import PATH from '../../configs/path';
import { classNames } from '../../lib/format';

interface UserDropdownMenuProps {
  transparent?: boolean;
}

export default function UserDropdownMenu({ transparent = false }: UserDropdownMenuProps) {
  const { user, isStaff, hasRole, logout } = useAuth();
  const navigate = useNavigate();
  const [isOpen, setIsOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  const handleLogout = async () => {
    setIsOpen(false);
    await logout();
    navigate(PATH.LOGIN);
  };

  // Đóng dropdown khi click ra ngoài hoặc bấm phím Escape
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    };
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, []);

  return (
    <div className="relative inline-block text-left" ref={dropdownRef}>
      {/* Nút Trigger đại diện người dùng */}
      <button
        type="button"
        onClick={() => setIsOpen(!isOpen)}
        className={classNames(
          'flex items-center gap-2.5 py-1 px-2 transition-all cursor-pointer hover:bg-white/20',
          transparent
            ? 'text-white backdrop-blur-x '
            : 'text-navy-900 shadow-xs '
        )}
        aria-expanded={isOpen}
        aria-haspopup="true"
      >
        <span className="max-w-36 truncate text-[13px] font-semibold">
          {user?.fullName || 'Tài khoản'}
        </span>
        <ChevronDown
          size={14}
          className={classNames(
            'transition-transform duration-200',
            isOpen ? 'rotate-180' : '',
            transparent ? 'text-white/80' : 'text-ink-400'
          )}
        />
      </button>

      {/* Menu thả xuống chuẩn phong cách nghỉ dưỡng sang trọng Vinpearl */}
      {
        isOpen && (
          <div className="absolute right-0 mt-2 w-64 origin-top-right rounded-xs border border-cream-300 bg-white p-2 shadow-card ring-1 ring-black/5 focus:outline-none z-50 animate-in fade-in zoom-in-95 duration-150">
            {/* Header thông tin người dùng */}
            <div className="border-b border-cream-200 bg-cream-50/70 px-3.5 py-3 rounded-xs">
              <p className="font-serif text-[15px] font-semibold text-navy-900 truncate">
                {user?.fullName || 'Tài khoản thành viên'}
              </p>
              <p className="font-sans text-xs text-ink-500 truncate mt-0.5">{user?.email}</p>
              {isStaff && (
                <span className="mt-2 inline-flex items-center gap-1 rounded-xs border border-gold-300 bg-gold-100 px-2 py-0.5 text-[10px] font-bold text-gold-800 uppercase tracking-wider">
                  Nhân viên hệ thống
                </span>
              )}
            </div>

            {/* Danh sách mục chuyển hướng */}
            <div className="py-1.5 space-y-0.5">
              {/* 1. Thông tin cá nhân */}
              <Link
                to={PATH.PROFILE}
                onClick={() => setIsOpen(false)}
                className="flex items-center gap-2.5 rounded-xs px-3 py-2 text-[13.5px] font-medium text-ink-800 hover:bg-cream-100 hover:text-gold-600 transition-colors"
              >
                <User size={16} className="text-gold-600 shrink-0" />
                <span>Thông tin cá nhân</span>
              </Link>

              {/* 2. Dịch vụ đã đặt */}
              <Link
                to={PATH.MY_BOOKINGS}
                onClick={() => setIsOpen(false)}
                className="flex items-center gap-2.5 rounded-xs px-3 py-2 text-[13.5px] font-medium text-ink-800 hover:bg-cream-100 hover:text-gold-600 transition-colors"
              >
                <CalendarCheck size={16} className="text-emerald-700 shrink-0" />
                <span>Dịch vụ đã đặt</span>
              </Link>

              {hasRole('TOUR_GUIDE') && (
                <Link
                  to={PATH.GUIDE_MY_TOURS}
                  onClick={() => setIsOpen(false)}
                  className="flex items-center gap-2.5 rounded-xs px-3 py-2 text-[13.5px] font-medium text-ink-800 hover:bg-cream-100 hover:text-gold-600 transition-colors"
                >
                  <CalendarCheck size={16} className="text-orange-600 shrink-0" />
                  <span>Lịch dẫn tour (Manifest)</span>
                </Link>
              )}

              {/* 3. Bảng điều khiển Quản trị (nếu là nhân viên) */}
              {isStaff && (
                <Link
                  to={PATH.ADMIN}
                  onClick={() => setIsOpen(false)}
                  className="flex items-center gap-2.5 rounded-xs px-3 py-2 text-[13.5px] font-medium text-ink-800 hover:bg-cream-100 hover:text-gold-600 transition-colors"
                >
                  <ShieldCheck size={16} className="text-navy-700 shrink-0" />
                  <span>Bảng điều khiển Quản trị</span>
                </Link>
              )}
            </div>

            <div className="my-1 border-t border-cream-200" />

            {/* 4. Đăng xuất */}
            <button
              type="button"
              onClick={handleLogout}
              className="flex w-full items-center gap-2.5 rounded-xs px-3 py-2 text-[13.5px] font-medium text-red-600 hover:bg-red-50 hover:text-red-700 transition-colors cursor-pointer"
            >
              <LogOut size={16} className="shrink-0" />
              <span>Đăng xuất</span>
            </button>
          </div>
        )
      }
    </div >
  );
}
