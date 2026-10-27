import Button from '@/components/common/Button';
import FilterField from '@/components/common/FilterField';
import { PURGE_FILTER_OPTIONS } from '@/constants/privacy.constant';
import { purgeFilterLabel } from '@/lib/privacy';
import type { HangChoXoaThongKe, PurgeQueueFilterKey } from '@/types';

interface PurgeQueueFiltersProps {
  keywordInput: string;
  filter: PurgeQueueFilterKey;
  stats: HangChoXoaThongKe | null;
  onKeywordChange: (value: string) => void;
  onFilterChange: (value: PurgeQueueFilterKey) => void;
  onSubmit: () => void;
}

/** Bộ lọc hàng chờ: mã đơn + trạng thái (dropdown cùng kiểu trang Hạng phòng). */
export default function PurgeQueueFilters({
  keywordInput,
  filter,
  stats,
  onKeywordChange,
  onFilterChange,
  onSubmit,
}: PurgeQueueFiltersProps) {
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        onSubmit();
      }}
      className="flex flex-wrap items-end gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200"
    >
      <div className="min-w-56 flex-1">
        <FilterField label="Mã đơn">
          <input
            value={keywordInput}
            onChange={(event) => onKeywordChange(event.target.value)}
            placeholder="BK-…, TOUR-…"
            className="w-full rounded-xl border border-cream-300 px-4 py-2.5 text-sm focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15"
          />
        </FilterField>
      </div>
      <FilterField label="Trạng thái">
        <select
          value={filter}
          onChange={(event) => onFilterChange(event.target.value as PurgeQueueFilterKey)}
          className="rounded-xl border border-cream-300 px-4 py-2.5 text-sm font-semibold focus:border-gold-500 focus:outline-none"
        >
          {PURGE_FILTER_OPTIONS.map(([key, label]) => (
            <option key={key || 'ALL'} value={key}>
              {purgeFilterLabel(key, label, stats)}
            </option>
          ))}
        </select>
      </FilterField>
      <Button type="submit" variant="dark">
        Lọc
      </Button>
    </form>
  );
}
