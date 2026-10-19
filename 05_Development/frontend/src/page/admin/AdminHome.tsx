import { Navigate } from 'react-router-dom';
import { useAuth } from '@/context/useAuth';
import { ADMIN_SIDE_BAR } from '@/constants/sidebar.constants';
import Forbidden from '@/page/Forbidden';
import type { RoleCode } from '@/types';
import Dashboard from './Dashboard';

/**
 * Trang mặc định của khu quản trị (/admin).
 * Role xem được "Tổng quan" -> Dashboard; role khác (FNB_STAFF, TOUR_GUIDE)
 * -> chuyển thẳng tới mục sidebar đầu tiên họ có quyền (VD: Bếp, Quản lý Tour).
 * Đọc từ ADMIN_SIDE_BAR để route và sidebar luôn đồng bộ.
 */
export default function AdminHome() {
  const { hasRole } = useAuth();
  const canSee = (roles?: RoleCode[]) => !roles?.length || hasRole(...roles);

  const dashboardMenu = ADMIN_SIDE_BAR.find((menu) => menu.key === 'dashboard');
  if (!dashboardMenu || canSee(dashboardMenu.roles)) return <Dashboard />;

  const firstAllowedPath = ADMIN_SIDE_BAR.filter((menu) => menu.key !== 'dashboard' && canSee(menu.roles))
    .flatMap((menu) => (menu.items ?? []).filter((subItem) => canSee(subItem.roles)))
    .map((subItem) => subItem.to)
    .at(0);

  return firstAllowedPath ? <Navigate to={firstAllowedPath} replace /> : <Forbidden />;
}
