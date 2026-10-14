import { useState } from 'react';
import { Link, NavLink, Outlet, matchPath, useLocation, useNavigate } from 'react-router-dom';
import { ChevronDown } from 'lucide-react';
import { useAuth } from '@/context/useAuth';
import { classNames } from '@/lib/format';
import { ADMIN_SIDE_BAR_GROUPS, ADMIN_SIDE_BAR_TOP } from '@/constants/sidebar.constants';
import type { SidebarItem } from '@/types';
import { RESORT_NAME } from '@/constants/system.constant';

export default function AdminLayout() {
  const { user, logout, hasRole } = useAuth();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  // Nhóm đang thu gọn (mặc định mở hết). Nhóm chứa trang hiện tại luôn hiển thị mở.
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({});

  const canSee = ({ roles }: SidebarItem) => !roles?.length || hasRole(...roles);
  const visibleGroups = ADMIN_SIDE_BAR_GROUPS.map((group) => ({ ...group, items: group.items.filter(canSee) })).filter(
    (group) => group.items.length > 0
  );
  const isActiveItem = (item: SidebarItem) => !!matchPath({ path: item.to, end: !!item.end }, pathname);
  const toggleGroup = (key: string) => setCollapsed((collapsedGroups) => ({ ...collapsedGroups, [key]: !collapsedGroups[key] }));

  const itemClass = ({ isActive }: { isActive: boolean }) =>
    classNames(
      'flex items-center gap-3 rounded-xl px-3.5 py-2 text-sm font-semibold transition',
      isActive ? 'bg-gold-500 text-navy-900' : 'text-cream-200/70 hover:bg-white/5 hover:text-white'
    );
  const TopIcon = ADMIN_SIDE_BAR_TOP.icon;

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
      >
        <div className="flex h-16 shrink-0 items-center gap-3 px-5">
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
        </div>

        <nav className="mt-4 min-h-0 flex-1 space-y-4 overflow-y-auto px-3 pb-4">
          <NavLink
            to={ADMIN_SIDE_BAR_TOP.to}
            end={ADMIN_SIDE_BAR_TOP.end}
            onClick={() => setOpen(false)}
            className={({ isActive }) => classNames(itemClass({ isActive }), 'py-2.5')}
          >
            <TopIcon size={18} strokeWidth={2} aria-hidden="true" />
            {ADMIN_SIDE_BAR_TOP.label}
          </NavLink>

          {visibleGroups.map((group) => {
            const GroupIcon = group.icon;
            const hasActive = group.items.some(isActiveItem);
            const expanded = hasActive || !collapsed[group.key];
            const panelId = `admin-sidebar-${group.key}`;
            return (
              <div key={group.key}>
                <button
                  type="button"
                  onClick={() => toggleGroup(group.key)}
                  aria-expanded={expanded}
                  aria-controls={panelId}
                  className={classNames(
                    'flex w-full items-center gap-2 rounded-lg px-3.5 py-1.5 text-[11px] font-bold uppercase tracking-wider transition cursor-pointer',
                    hasActive ? 'text-gold-400' : 'text-cream-200/50 hover:text-cream-200'
                  )}
                >
                  <GroupIcon size={15} strokeWidth={2} aria-hidden="true" />
                  <span className="flex-1 text-left">{group.label}</span>
                  <ChevronDown
                    size={14}
                    aria-hidden="true"
                    className={classNames('transition-transform', expanded ? 'rotate-0' : '-rotate-90')}
                  />
                </button>
                {expanded && (
                  <div id={panelId} className="mt-1 space-y-0.5 border-l border-white/10 ml-5 pl-2">
                    {group.items.map((item) => (
                      <NavLink key={item.to} to={item.to} end={item.end} onClick={() => setOpen(false)} className={itemClass}>
                        {item.label}
                      </NavLink>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </nav>

        <div className="shrink-0 border-t border-white/10 p-4">
          <Link to="/" className="block text-xs font-semibold text-cream-200/60 transition hover:text-gold-400">
            ← Trở về trang khách
          </Link>
        </div>
      </aside>

      {open && <div className="fixed inset-0 z-30 bg-navy-950/50 lg:hidden" onClick={() => setOpen(false)} />}

      <div className="flex min-h-0 min-w-0 flex-1 flex-col lg:ml-64">
        <header className="z-20 flex h-16 shrink-0 items-center justify-between gap-4 border-b border-cream-300 bg-white px-4 sm:px-6">
          <button
            className="rounded-lg p-2 text-navy-900 lg:hidden"
            aria-label="Mở menu"
            onClick={() => setOpen(true)}
          >
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <path d="M3 6h18M3 12h18M3 18h18" />
            </svg>
          </button>

          <div className="ml-auto flex items-center gap-4">
            <div className="text-right leading-tight">
              <p className="text-sm font-bold text-navy-900">{user?.fullName}</p>
              <p className="text-[11px] font-semibold uppercase tracking-wider text-gold-600">
                {user?.roles.join(' - ') || 'NHÂN VIÊN'}
              </p>
            </div>
            <span className="grid h-9 w-9 place-items-center rounded-full bg-navy-900 text-sm font-bold text-gold-500">
              {(user?.fullName ?? '?').charAt(0).toUpperCase()}
            </span>
            <button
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
