import Pagination from '@/components/common/Pagination';
import type { StaffResponse } from '@/types';
import AccountRow from './AccountRow';

interface AccountTableProps {
  rows: StaffResponse[];
  loading: boolean;
  page: number;
  pageSize: number;
  total: number;
  busyId: string | null;
  roleName: (code: string | null) => string;
  isSelf: (account: StaffResponse) => boolean;
  canManage: (account: StaffResponse) => boolean;
  onPageChange: (page: number) => void;
  onEdit: (account: StaffResponse) => void;
  onChangeRole: (account: StaffResponse) => void;
  onToggleStatus: (account: StaffResponse) => void;
  onResetPassword: (account: StaffResponse) => void;
}

/** Bảng tài khoản (nhân viên + khách hàng) + phân trang. */
export default function AccountTable({
  rows,
  loading,
  page,
  pageSize,
  total,
  busyId,
  roleName,
  isSelf,
  canManage,
  onPageChange,
  onEdit,
  onChangeRole,
  onToggleStatus,
  onResetPassword,
}: AccountTableProps) {
  return (
    <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
      <div className={`scroll-thin overflow-x-auto ${loading ? 'opacity-60' : ''}`}>
        <table className="w-full min-w-4xl text-left text-sm">
          <thead className="bg-cream-100 text-[11px] uppercase tracking-wider text-ink-400">
            <tr>
              <th className="px-4 py-3 font-bold">Tài khoản</th>
              <th className="px-4 py-3 font-bold">Số điện thoại</th>
              <th className="px-4 py-3 font-bold">Vai trò</th>
              <th className="px-4 py-3 font-bold">Trạng thái</th>
              <th className="px-4 py-3 font-bold">Đăng nhập gần nhất</th>
              <th className="px-4 py-3 text-right font-bold">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-cream-200">
            {rows.map((account) => (
              <AccountRow
                key={account.id}
                account={account}
                self={isSelf(account)}
                manageable={canManage(account)}
                busy={busyId === account.id}
                roleName={roleName}
                onEdit={onEdit}
                onChangeRole={onChangeRole}
                onToggleStatus={onToggleStatus}
                onResetPassword={onResetPassword}
              />
            ))}
          </tbody>
        </table>
      </div>
      <div className="px-4 pb-4">
        <Pagination page={page} size={pageSize} total={total} onChange={onPageChange} />
      </div>
    </div>
  );
}
