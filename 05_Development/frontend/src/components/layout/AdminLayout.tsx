import { useState } from 'react';
import { Link, NavLink, Outlet, matchPath, useLocation, useNavigate } from 'react-router-dom';
import { ChevronDown, MenuIcon } from 'lucide-react';
import { useAuth } from '../../context/useAuth';
import { classNames, formatRoles } from '@/lib/format';
import { ADMIN_SIDE_BAR, type SidebarItem, type SidebarSubItem } from '@/constants/sidebar.constants';
import { RESORT_NAME } from '@/constants/system.constant';
import type { RoleCode } from '@/types';

export default function AdminLayout() {
  const { user, logout, hasRole } = useAuth();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  // Nhóm đang thu gọn (mặc định mở hết). Nhóm chứa trang hiện tại luôn hiển thị mở.
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({});

  const canSeeRoles = (roles?: RoleCode[]) => !roles?.length || hasRole(...roles);

  const visibleMenuItems = ADMIN_SIDE_BAR.map((menu) => {
    // Nếu là nhóm có submenu
    if (menu.items && menu.items.length > 0) {
      if (!canSeeRoles(menu.roles)) return null;
      const visibleSubItems = menu.items.filter((subItem) => canSeeRoles(subItem.roles));
      if (visibleSubItems.length === 0) return null;
      return { ...menu, items: visibleSubItems };
    }
    // Nếu là menu đơn trực tiếp (như Tổng quan)
    if (canSeeRoles(menu.roles)) {
      return menu;
    }
    return null;
  }).filter((menu): menu is SidebarItem => menu !== null);

  const hasActiveSub = (items: SidebarSubItem[]) =>
    items.some((subItem) => !!matchPath({ path: subItem.to }, pathname));

  const toggleGroup = (key: string) => setCollapsed((prev) => ({ ...prev, [key]: !prev[key] }));

  const itemClass = ({ isActive }: { isActive: boolean }) =>
    classNames(
      'flex items-center gap-3 rounded-xl px-3.5 py-2 text-sm font-semibold transition',
      isActive ? 'bg-gold-500 text-navy-900' : 'text-cream-200/70 hover:bg-white/5 hover:text-white'
    );

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <div className="flex min-h-screen bg-cream-100">
      <aside
        className={classNames(
          'fixed inset-y-0 left-0 z-40 flex w-64 flex-col bg-navy-900 text-cream-200 transition-transform lg:translate-x-0',
          open ? 'translate-x-0' : '-translate-x-full'
        )}
        aria-label="Thanh điều hướng quản trị"
      >
        <header className="flex h-16 shrink-0 items-center gap-3 px-5">
          {/* Logo */}
          <svg width="30" height="22" viewBox="0 0 30 22" fill="none" aria-hidden="true">
            <circle cx="15" cy="8" r="6" className="fill-gold-500" />
            <path
              d="M1 18c3.5-3 7-3 10.5 0s7 3 10.5 0 5.5-2.5 7-1.5"
              className="stroke-gold-500"
              strokeWidth="2"
              strokeLinecap="round"
            />
          </svg>

          {/* Tên resort */}
          <div className="leading-tight">
            <p className="text-sm font-extrabold text-white">{RESORT_NAME}</p>
            <p className="text-[10px] font-semibold tracking-wider text-gold-500">BẢNG ĐIỀU KHIỂN</p>
          </div>
        </header>

        <nav
          className="mt-4 min-h-0 flex-1 overflow-y-auto px-3 pb-4 scrollbar-none [&::-webkit-scrollbar]:hidden"
          aria-label="Danh mục quản trị"
        >
          <ul className="space-y-2">
            {visibleMenuItems.map((menu) => {
              const MenuIcon = menu.icon;

              // Menu đơn trực tiếp không có submenu (VD: Tổng quan)
              if (menu.to && (!menu.items || menu.items.length === 0)) {
                return (
                  <li key={menu.key}>
                    <NavLink
                      to={menu.to}
                      end={menu.end}
                      onClick={() => setOpen(false)}
                      className={({ isActive }) => classNames(itemClass({ isActive }), 'py-2.5')}
                    >
                      <MenuIcon size={18} strokeWidth={2} aria-hidden="true" />
                      <span>{menu.label}</span>
                    </NavLink>
                  </li>
                );
              }

              // Nhóm menu có submenu
              const hasActive = menu.items ? hasActiveSub(menu.items) : false;
              const expanded = hasActive || !collapsed[menu.key];
              const panelId = `admin-sidebar-${menu.key}`;

              return (
                <li key={menu.key}>
                  <button
                    type="button"
                    onClick={() => toggleGroup(menu.key)}
                    aria-expanded={expanded}
                    aria-controls={panelId}
                    className={classNames(
                      'flex w-full items-center gap-2 rounded-lg px-3.5 py-1.5 text-[11px] font-bold uppercase tracking-wider transition cursor-pointer',
                      hasActive ? 'text-gold-400' : 'text-cream-200/50 hover:text-cream-200'
                    )}
                  >
                    <MenuIcon size={15} strokeWidth={2} aria-hidden="true" />
                    <span className="flex-1 text-left">{menu.label}</span>
                    <ChevronDown
                      size={14}
                      aria-hidden="true"
                      className={classNames('transition-transform', expanded ? 'rotate-0' : '-rotate-90')}
                    />
                  </button>
                  {expanded && menu.items && (
                    <ul id={panelId} className="mt-1 space-y-0.5 border-l border-white/10 ml-5 pl-2">
                      {menu.items.map((subItem) => (
                        <li key={subItem.to}>
                          <NavLink
                            to={subItem.to}
                            onClick={() => setOpen(false)}
                            className={itemClass}
                          >
                            {subItem.label}
                          </NavLink>
                        </li>
                      ))}
                    </ul>
                  )}
                </li>
              );
            })}
          </ul>
        </nav>

        <footer className="shrink-0 border-t border-white/10 p-4">
          <Link to="/" className="block text-xs font-semibold text-cream-200/60 transition hover:text-gold-400">
            ← Trở về trang khách
          </Link>
        </footer>
      </aside>

      {open && (
        <div
          className="fixed inset-0 z-30 bg-navy-950/50 lg:hidden"
          aria-hidden="true"
          onClick={() => setOpen(false)}
        />
      )}

      <div className="flex min-h-0 min-w-0 flex-1 flex-col lg:ml-64">
        <header className="z-20 flex h-16 shrink-0 items-center justify-between gap-4 border-b border-cream-300 bg-white px-4 sm:px-6">
          {/* Mobile Menu Toggle */}
          <button
            type="button"
            className="rounded-lg p-1.5 text-navy-900 lg:hidden"
            aria-label="Mở menu"
            onClick={() => setOpen(true)}
          >
            <MenuIcon size={18} strokeWidth={2} aria-hidden="true" />
          </button>

          {/* User Profile and Logout */}
          <div className="ml-auto flex items-center gap-4">
            <div className="text-right leading-tight">
              <p className="text-sm font-bold text-navy-900">{user?.fullName}</p>
              <p className="text-[11px] font-semibold uppercase tracking-wider text-gold-600">
                {formatRoles(user?.roles) || 'NHÂN VIÊN'}
              </p>
            </div>
            <span className="hidden lg:grid size-9 place-items-center rounded-full bg-navy-900 text-sm font-bold text-gold-500" aria-hidden="true">
              {(user?.fullName ?? '?').charAt(0).toUpperCase()}
            </span>
            <button
              type="button"
              onClick={handleLogout}
              className="rounded-lg border border-cream-300 px-3 py-1.5 text-xs font-bold text-ink-600 transition hover:border-red-300 hover:text-red-600 cursor-pointer"
            >
              Đăng xuất
            </button>
          </div>
        </header>

        <main className="min-w-0 flex-1 p-4 sm:p-6 lg:p-8">
          <div className="admin-content h-full min-h-0">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
