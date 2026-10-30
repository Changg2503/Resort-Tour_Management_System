import AccountFilters from '@/components/admin/account/AccountFilters';
import AccountTable from '@/components/admin/account/AccountTable';
import CredentialModal from '@/components/admin/account/CredentialModal';
import RoleModal from '@/components/admin/account/RoleModal';
import StaffFormModal from '@/components/admin/account/StaffFormModal';
import Button from '@/components/common/Button';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { ACCOUNTS_PAGE_SIZE, useAccounts } from '@/hooks/useAccounts';
import { formatNumber } from '@/lib/format';

/**
 * UC03 — Quản lý tài khoản & phân quyền. Liệt kê mọi tài khoản (nhân viên + khách hàng);
 * tài khoản khách chỉ được khóa / mở, không sửa / đổi vai trò / reset mật khẩu.
 * UI chỉ ẩn/hiện cho tiện; quyền thật được kiểm tra ở backend (BR-LEGAL-06, BR03-3, BR-BIZ-06).
 */
export default function TaiKhoanPage() {
  const accounts = useAccounts();
  const { formTarget, roleTarget } = accounts;

  return (
    <div className="space-y-6">
      {accounts.confirmModal}

      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Tài khoản</h1>
          <p className="mt-1 text-sm text-ink-400">
            Nhân viên và khách hàng · mỗi tài khoản 1 vai trò · {formatNumber(accounts.total)} tài khoản
          </p>
        </div>
        <Button onClick={() => accounts.setFormTarget('new')}>+ Tạo tài khoản</Button>
      </div>

      <AccountFilters
        keywordInput={accounts.keywordInput}
        role={accounts.role}
        status={accounts.status}
        roleName={accounts.roleName}
        onKeywordChange={accounts.setKeywordInput}
        onRoleChange={accounts.setRole}
        onStatusChange={accounts.setStatus}
        onSubmit={accounts.applyKeyword}
      />

      {accounts.firstLoad ? (
        <Loading />
      ) : accounts.rows.length === 0 ? (
        <EmptyState title="Không có tài khoản nào" description="Thử bỏ bớt bộ lọc hoặc tạo tài khoản mới." />
      ) : (
        <AccountTable
          rows={accounts.rows}
          loading={accounts.loading}
          page={accounts.page}
          pageSize={ACCOUNTS_PAGE_SIZE}
          total={accounts.total}
          busyId={accounts.busyId}
          roleName={accounts.roleName}
          isSelf={accounts.isSelf}
          canManage={accounts.canManage}
          onPageChange={accounts.setPage}
          onEdit={accounts.setFormTarget}
          onChangeRole={accounts.setRoleTarget}
          onToggleStatus={accounts.toggleStatus}
          onResetPassword={accounts.resetPassword}
        />
      )}

      {formTarget && (
        <StaffFormModal
          key={formTarget === 'new' ? 'new' : formTarget.id}
          editing={formTarget === 'new' ? null : formTarget}
          assignableRoles={accounts.assignableRoles}
          roleName={accounts.roleName}
          onClose={() => accounts.setFormTarget(null)}
          onCreated={accounts.onCreated}
          onUpdated={accounts.onUpdated}
        />
      )}

      {roleTarget && (
        <RoleModal
          key={roleTarget.id}
          staff={roleTarget}
          assignableRoles={accounts.assignableRoles}
          roleName={accounts.roleName}
          onClose={() => accounts.setRoleTarget(null)}
          onSaved={accounts.onRoleSaved}
        />
      )}

      <CredentialModal credential={accounts.credential} onClose={accounts.closeCredential} />
    </div>
  );
}
