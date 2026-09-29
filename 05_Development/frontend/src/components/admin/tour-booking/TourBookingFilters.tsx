import type { FormEvent } from 'react';
import Button from '@/components/common/Button';
import type { BookingStatus, TourResponse } from '../../../types';
import { TOUR_BOOKING_STATUS } from '../../../constants/datTour.constants';

const INPUT =
  'w-full rounded-xl border border-cream-300 px-3 py-2.5 text-sm focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15';

interface TourBookingFiltersProps {
  keywordInput: string;
  tourId: string;
  status: BookingStatus | '';
  fromDate: string;
  toDate: string;
  tours: TourResponse[];
  onKeywordChange: (value: string) => void;
  onFilterChange: (key: string, value: string) => void;
}

export default function TourBookingFilters({
  keywordInput,
  tourId,
  status,
  fromDate,
  toDate,
  tours,
  onKeywordChange,
  onFilterChange,
}: TourBookingFiltersProps) {
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    onFilterChange('q', keywordInput.trim());
  };

  return (
    <form
      onSubmit={submit}
      className="grid gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 sm:grid-cols-2 lg:grid-cols-[2fr_1.5fr_1fr_1fr_1fr_auto]"
    >
      <FilterField label="Tìm khách / booking">
        <input value={keywordInput} onChange={(event) => onKeywordChange(event.target.value)} placeholder="Mã booking, tên, SĐT, email…" className={INPUT} />
      </FilterField>
      <FilterField label="Tour">
        <select value={tourId} onChange={(event) => onFilterChange('tourId', event.target.value)} className={INPUT}>
          <option value="">Tất cả tour</option>
          {tours.map((tour) => <option key={tour.id} value={tour.id}>{tour.code} — {tour.name}</option>)}
        </select>
      </FilterField>
      <FilterField label="Trạng thái">
        <select value={status} onChange={(event) => onFilterChange('status', event.target.value)} className={INPUT}>
          <option value="">Tất cả</option>
          {Object.entries(TOUR_BOOKING_STATUS).map(([key, value]) => <option key={key} value={key}>{value.text}</option>)}
        </select>
      </FilterField>
      <FilterField label="Khởi hành từ">
        <input type="date" value={fromDate} onChange={(event) => onFilterChange('fromDate', event.target.value)} className={INPUT} />
      </FilterField>
      <FilterField label="Đến ngày">
        <input type="date" value={toDate} onChange={(event) => onFilterChange('toDate', event.target.value)} className={INPUT} />
      </FilterField>
      <div className="flex items-end">
        <Button type="submit" variant="dark" className="w-full">Lọc</Button>
      </div>
    </form>
  );
}

function FilterField({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div>
      <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">{label}</label>
      {children}
    </div>
  );
}
