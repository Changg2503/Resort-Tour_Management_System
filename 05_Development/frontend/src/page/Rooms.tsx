/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import RoomCard from '../components/room/RoomCard';
import Pagination from '@/components/common/Pagination';
import { EmptyState, Loading } from '@/components/common/Feedback';
import Button from '@/components/common/Button';
import { hangPhongService } from '../services/hangPhongService';
import { getErrorMessage } from '../services/http';
import type { FilterCriteria, HangPhongResponse, SortDirection } from '../types';
import { RESORT_NAME } from '@/constants/system.constant';

const PAGE_SIZE = 9;

export default function Rooms() {
  const [params, setParams] = useSearchParams();
  const guests = Number(params.get('guests') ?? 0);

  const [keyword, setKeyword] = useState(params.get('q') ?? '');
  const [sort, setSort] = useState<SortDirection>('ASC');
  const [page, setPage] = useState(0);

  const [rooms, setRooms] = useState<HangPhongResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const filters: FilterCriteria[] = [
        { fieldName: 'isActive', operation: 'EQUALS', value: true, logicType: 'AND' },
      ];
      if (guests > 0) {
        filters.push({
          fieldName: 'maxAdults',
          operation: 'GREATER_THAN_OR_EQUAL',
          value: guests,
          logicType: 'AND',
        });
      }
      const q = params.get('q');
      if (q) {
        filters.push({ fieldName: 'name', operation: 'LIKE', value: q, logicType: 'AND' });
      }

      const res = await hangPhongService.filter({
        filters,
        sorts: [{ fieldName: 'basePrice', direction: sort }],
        page,
        size: PAGE_SIZE,
      });
      setRooms(res.data ?? []);
      setTotal(res.total ?? 0);
    } catch (err) {
      toast.error(getErrorMessage(err));
      setRooms([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [guests, page, sort, params]);

  useEffect(() => {
    void load();
  }, [load]);

  const applySearch = (e: React.FormEvent) => {
    e.preventDefault();
    const next = new URLSearchParams(params);
    if (keyword.trim()) next.set('q', keyword.trim());
    else next.delete('q');
    setParams(next);
    setPage(0);
  };

  const checkIn = params.get('checkIn');
  const checkOut = params.get('checkOut');

  return (
    <>
      {/* Banner đầu trang */}
      <section className="relative isolate overflow-hidden">
        <img
          src="https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?auto=format&fit=crop&w=2000&q=70"
          alt=""
          className="absolute inset-0 -z-20 h-full w-full object-cover"
        />
        <div className="absolute inset-0 -z-10 bg-linear-to-r from-black/65 to-black/15" />
        <div className="container-page py-20 lg:py-28">
          <p className="text-sm text-white/75">Trang chủ / Lưu trú</p>
          <h1 className="mt-3 text-[40px] leading-tight text-white sm:text-[52px]">Phòng &amp; Villa cao cấp</h1>
          <p className="mt-3 max-w-xl text-white/85">
            {guests > 0
              ? `Hạng phòng phù hợp cho ${guests} khách`
              : `Toàn bộ hạng phòng đang kinh doanh tại ${RESORT_NAME}`}
          </p>
          {checkIn && checkOut && (
            <p className="mt-2 text-sm font-medium text-gold-300">
              {checkIn} → {checkOut}
            </p>
          )}
        </div>
      </section>

      <section className="container-page py-12">
        {/* Thanh lọc */}
        <form
          onSubmit={applySearch}
          className="relative z-10 -mt-20 mb-12 flex flex-wrap items-end gap-3 bg-white p-5 shadow-card"
        >
          <div className="min-w-56 flex-1">
            <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
              Tìm theo tên hạng phòng
            </label>
            <input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Deluxe, Villa, Suite…"
              className="w-full rounded-xl border border-cream-300 px-4 py-2.5 text-sm focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
              Sắp xếp giá
            </label>
            <select
              value={sort}
              onChange={(e) => {
                setSort(e.target.value as SortDirection);
                setPage(0);
              }}
              className="rounded-xl border border-cream-300 px-4 py-2.5 text-sm font-semibold focus:border-gold-500 focus:outline-none"
            >
              <option value="ASC">Thấp → cao</option>
              <option value="DESC">Cao → thấp</option>
            </select>
          </div>

          <Button type="submit">Lọc</Button>
        </form>

        {loading && <Loading label="Đang tải hạng phòng…" />}

        {!loading && rooms.length === 0 && (
          <EmptyState
            title="Không tìm thấy hạng phòng phù hợp"
            description="Thử bỏ bớt điều kiện lọc hoặc chọn số khách ít hơn."
          />
        )}

        {!loading && rooms.length > 0 && (
          <>
            <div className="grid gap-x-8 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
              {rooms.map((r, i) => (
                <RoomCard key={r.id} room={r} index={i} />
              ))}
            </div>
            <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
          </>
        )}
      </section>
    </>
  );
}
