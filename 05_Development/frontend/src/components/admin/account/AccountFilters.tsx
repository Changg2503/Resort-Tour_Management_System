import Button from '@/components/common/Button';
import FilterField from '@/components/common/FilterField';
import { ACCOUNT_STATUS_FILTER_OPTIONS, ACCOUNT_STATUS_LABEL } from '@/constants/account.constant';
import { FILTER_CONTROL_CLASS } from '@/constants/ui.constant';
import { ALL_STAFF_FILTER, GUEST_ROLE, STAFF_ROLE_CODES } from '@/types';

interface AccountFiltersProps {
  keywordInput: string;
  role: string;
  status: string;
  roleName: (code: string | null) => string;
  onKeywordChange: (value: string) => void;
  onRoleChange: (value: string) => void;
  onStatusChange: (value: string) => void;
  onSubmit: () => void;
}

/** Bộ lọc danh sách tài khoản: từ khóa, vai trò (gồm "Tất cả nhân viên", "Khách hàng"), trạng thái. */
export default function AccountFilters({
  keywordInput,
  role,
  status,
  roleName,
  onKeywordChange,
  onRoleChange,
  onStatusChange,
  onSubmit,
}: AccountFiltersProps) {
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        onSubmit();
      }}
      className="grid gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 md:grid-cols-2 xl:grid-cols-4"
    >
      <FilterField label="Tìm kiếm">
        <input
          value={keywordInput}
          onChange={(event) => onKeywordChange(event.target.value)}
          placeholder="Email hoặc họ tên"
          className={FILTER_CONTROL_CLASS}
        />
      </FilterField>
      <FilterField label="Vai trò">
        <select value={role} onChange={(event) => onRoleChange(event.target.value)} className={FILTER_CONTROL_CLASS}>
          <option value="">Tất cả</option>
          <option value={ALL_STAFF_FILTER}>Tất cả nhân viên</option>
          <option value={GUEST_ROLE}>{roleName(GUEST_ROLE)}</option>
          {STAFF_ROLE_CODES.map((roleCode) => (
            <option key={roleCode} value={roleCode}>
              {roleName(roleCode)}
            </option>
          ))}
        </select>
      </FilterField>
      <FilterField label="Trạng thái">
        <select value={status} onChange={(event) => onStatusChange(event.target.value)} className={FILTER_CONTROL_CLASS}>
          <option value="">Tất cả</option>
          {ACCOUNT_STATUS_FILTER_OPTIONS.map((statusCode) => (
            <option key={statusCode} value={statusCode}>
              {ACCOUNT_STATUS_LABEL[statusCode].text}
            </option>
          ))}
        </select>
      </FilterField>
      <div className="flex items-end">
        <Button type="submit" variant="dark" className="w-full">
          Lọc
        </Button>
      </div>
    </form>
  );
}
