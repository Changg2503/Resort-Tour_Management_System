import { useEffect, useMemo, useState } from 'react';
import { toast } from 'sonner';
import { useConfirm } from '@/components/common/ConfirmModal';
import { ROLE } from '@/constants/system.constant';
import { useAuth } from '@/context/useAuth';
import { usePagedQuery } from '@/hooks/usePagedQuery';
import { isGuestAccount, nextStatusAction } from '@/lib/account';
import { getErrorMessage } from '@/services/http';
import { staffService } from '@/services/staffService';
import {
  MANAGER_ASSIGNABLE_ROLES,
  STAFF_ROLE_CODES,
  type StaffCredential,
  type StaffResponse,
  type StaffRoleCode,
  type StaffRoleResponse,
} from '@/types';

export const ACCOUNTS_PAGE_SIZE = 10;

/**
 * Logic màn quản lý tài khoản (UC03): bộ lọc, tải trang, modal tạo / sửa / đổi vai trò,
 * khóa / mở, reset mật khẩu. UI chỉ ẩn/hiện; quyền thật kiểm ở backend (BR-LEGAL-06, BR03-3, BR-BIZ-06).
 */
export function useAccounts() {
  const { user, hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');
  const { confirm, confirmModal } = useConfirm();

  /* ------------------------------ bộ lọc ------------------------------ */
  const [keywordInput, setKeywordInput] = useState('');
  const [keyword, setKeyword] = useState('');
  const [role, setRoleState] = useState('');
  const [status, setStatusState] = useState('');
  const [page, setPage] = useState(0);
  const [reloadTick, setReloadTick] = useState(0);

  /* ------------------------------ modal ------------------------------- */
  const [formTarget, setFormTarget] = useState<StaffResponse | 'new' | null>(null);
  const [roleTarget, setRoleTarget] = useState<StaffResponse | null>(null);
  const [credential, setCredential] = useState<StaffCredential | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [roles, setRoles] = useState<StaffRoleResponse[]>([]);

  const list = usePagedQuery<StaffResponse>(JSON.stringify({ keyword, role, status, page, reloadTick }), () =>
    staffService.list({ keyword, role, status, page, size: ACCOUNTS_PAGE_SIZE }),
  );

  /* GET /api/admin/roles — tên vai trò hiển thị */
  useEffect(() => {
    staffService
      .roles()
      .then(setRoles)
      .catch(() => setRoles([]));
  }, []);

  const roleName = useMemo(() => {
    const names: Record<string, string> = { ...ROLE };
    roles.forEach((staffRole) => (names[staffRole.code] = staffRole.name));
    return (code: string | null) => (code ? (names[code] ?? code) : '—');
  }, [roles]);

  /** BR03-3: MANAGER chỉ gán RECEPTIONIST / FNB_STAFF / TOUR_GUIDE. */
  const assignableRoles: StaffRoleCode[] = isAdmin ? [...STAFF_ROLE_CODES] : MANAGER_ASSIGNABLE_ROLES;

  const reload = () => setReloadTick((tick) => tick + 1);
  const setRole = (next: string) => {
    setRoleState(next);
    setPage(0);
  };
  const setStatus = (next: string) => {
    setStatusState(next);
    setPage(0);
  };
  const applyKeyword = () => {
    setKeyword(keywordInput.trim());
    setPage(0);
  };

  const isSelf = (account: StaffResponse) => !!user?.id && account.id === user.id;
  /** MANAGER không thao tác trên tài khoản ADMIN/MANAGER khác; tài khoản đã ẩn danh không thao tác được. */
  const canManage = (account: StaffResponse) =>
    (isAdmin || (account.role !== 'ADMIN' && account.role !== 'MANAGER')) && account.status !== 'ANONYMIZED';

  /* ---------------------------- thao tác ------------------------------ */
  const toggleStatus = async (account: StaffResponse) => {
    const { disabling, label } = nextStatusAction(account);
    const accepted = await confirm(
      disabling
        ? {
            title: 'Vô hiệu hóa tài khoản',
            description: `${isGuestAccount(account) ? 'Khách hàng' : 'Nhân viên'} ${account.fullName} sẽ bị đăng xuất khỏi mọi thiết bị và không thể đăng nhập cho tới khi được kích hoạt lại.`,
            confirmLabel: label,
            tone: 'danger',
          }
        : {
            title: `${label} tài khoản`,
            description: `Tài khoản ${account.fullName} sẽ hoạt động trở lại và bộ đếm đăng nhập sai được đặt về 0.`,
            confirmLabel: label,
          },
    );
    if (!accepted) return;
    setBusyId(account.id);
    try {
      await staffService.changeStatus(account.id, disabling ? 'DISABLED' : 'ACTIVE');
      toast.success(disabling ? 'Đã vô hiệu hóa tài khoản' : 'Đã kích hoạt / mở khóa tài khoản');
      reload();
    } catch (apiError) {
      toast.error(getErrorMessage(apiError));
    } finally {
      setBusyId(null);
    }
  };

  /** W1-m7: gửi email mật khẩu tạm thất bại — tài khoản vẫn đã tạo/reset, cần cấp lại. */
  const warnIfEmailFailed = (account: StaffResponse) => {
    if (account.emailDelivered === false && !account.temporaryPassword) {
      toast.warning('Không gửi được email mật khẩu tạm. Hãy dùng "Reset mật khẩu" để cấp lại sau khi kiểm tra email.');
    }
  };

  const resetPassword = async (account: StaffResponse) => {
    const accepted = await confirm({
      title: 'Đặt lại mật khẩu',
      description: `Hệ thống sẽ tạo mật khẩu tạm mới cho ${account.fullName}, gửi qua email và đăng xuất nhân viên khỏi mọi thiết bị. Nhân viên phải đổi mật khẩu ở lần đăng nhập tiếp theo.`,
      confirmLabel: 'Đặt lại',
      tone: 'danger',
    });
    if (!accepted) return;
    setBusyId(account.id);
    try {
      const result = await staffService.resetPassword(account.id);
      warnIfEmailFailed(result);
      if (result.temporaryPassword) setCredential({ staff: result, title: 'Đã đặt lại mật khẩu' });
      else if (result.emailDelivered !== false) toast.success('Đã đặt lại mật khẩu và gửi email cho nhân viên');
      reload();
    } catch (apiError) {
      toast.error(getErrorMessage(apiError));
    } finally {
      setBusyId(null);
    }
  };

  const onCreated = (account: StaffResponse) => {
    setFormTarget(null);
    warnIfEmailFailed(account);
    if (account.temporaryPassword) setCredential({ staff: account, title: 'Đã tạo tài khoản nhân viên' });
    else if (account.emailDelivered !== false) toast.success('Đã tạo tài khoản và gửi mật khẩu tạm qua email');
    setPage(0);
    reload();
  };

  const onUpdated = () => {
    setFormTarget(null);
    toast.success('Đã cập nhật thông tin nhân viên');
    reload();
  };

  const onRoleSaved = () => {
    setRoleTarget(null);
    toast.success('Đã đổi vai trò');
    reload();
  };

  return {
    // bộ lọc
    keywordInput,
    setKeywordInput,
    applyKeyword,
    role,
    setRole,
    status,
    setStatus,
    page,
    setPage,
    // dữ liệu
    ...list,
    roleName,
    assignableRoles,
    isSelf,
    canManage,
    // thao tác
    busyId,
    toggleStatus,
    resetPassword,
    confirmModal,
    formTarget,
    setFormTarget,
    onCreated,
    onUpdated,
    roleTarget,
    setRoleTarget,
    onRoleSaved,
    credential,
    closeCredential: () => setCredential(null),
  };
}
