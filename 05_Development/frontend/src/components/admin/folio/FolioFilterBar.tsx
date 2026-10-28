import { Search } from 'lucide-react';
import { Input, Select } from '@/components/common/Field';

interface FolioFilterBarProps {
  search: string;
  onSearchChange: (val: string) => void;
  statusFilter: string;
  onStatusFilterChange: (val: string) => void;
}

export function FolioFilterBar({
  search,
  onSearchChange,
  statusFilter,
  onStatusFilterChange,
}: FolioFilterBarProps) {
  return (
    <div className="rounded-2xl bg-white p-4 shadow-sm border border-cream-200 flex flex-col md:flex-row gap-4 items-center justify-between">
      <div className="relative w-full md:w-96">
        <Search size={18} className="absolute left-3 top-1/2 -translate-y-1/2 text-ink-400" />
        <Input
          type="text"
          placeholder="Tìm theo số phòng, mã phòng, số điện thoại, tên khách..."
          value={search}
          onChange={(e) => onSearchChange(e.target.value)}
          className="pl-9 text-xs"
        />
      </div>

      <div className="flex items-center gap-3 w-full md:w-auto">
        <label className="text-xs font-semibold text-navy-900 whitespace-nowrap">Trạng thái Folio:</label>
        <Select
          value={statusFilter}
          onChange={(e) => onStatusFilterChange(e.target.value)}
          className="text-xs w-44"
        >
          <option value="ALL">Tất cả Folio</option>
          <option value="OPEN">Đang mở (OPEN)</option>
          <option value="CLOSED">Đã quyết toán (CLOSED)</option>
        </Select>
      </div>
    </div>
  );
}
