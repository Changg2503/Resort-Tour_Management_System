/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import TourCard from '../components/tour/TourCard';
import Pagination from '@/components/common/Pagination';
import Button from '@/components/common/Button';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { tourService } from '../services/tourService';
import { getErrorMessage } from '../services/http';
import type { TourResponse } from '../types';

const PAGE_SIZE = 9;

/** UC15 — Duyệt danh sách tour (Guest xem được, không cần đăng nhập). */
export default function Tours() {
  const [params, setParams] = useSearchParams();
  const q = params.get('q') ?? '';
  const maxPriceParam = params.get('maxPrice') ?? '';

  const [keyword, setKeyword] = useState(q);
  const [maxPrice, setMaxPrice] = useState(maxPriceParam);
  const [page, setPage] = useState(0);
  const [tours, setTours] = useState<TourResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await tourService.getDanhSach({
        keyword: q || undefined,
        maxPrice: maxPriceParam ? Number(maxPriceParam) : undefined,
        page,
        size: PAGE_SIZE,
      });
      setTours(res.data ?? []);
      setTotal(res.total ?? 0);
    } catch (err) {
      toast.error(getErrorMessage(err));
      setTours([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [q, maxPriceParam, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const applySearch = (e: React.FormEvent) => {
    e.preventDefault();
    const next = new URLSearchParams();
    if (keyword.trim()) next.set('q', keyword.trim());
    if (maxPrice) next.set('maxPrice', maxPrice);
    setParams(next);
    setPage(0);
  };

  return (
    <>
      <section className="relative isolate overflow-hidden bg-navy-900 py-20">
        <img
          src="https://images.unsplash.com/photo-1559592413-7cec4d0cae2b?auto=format&fit=crop&w=1600&q=70"
          alt="Đà Nẵng"
          className="absolute inset-0 -z-10 h-full w-full object-cover opacity-30"
        />
        <div className="container-page text-center">
          <p className="eyebrow text-gold-500">Tour &amp; Trải nghiệm</p>
          <h1 className="mt-3 text-4xl font-black text-white sm:text-5xl">Khám Phá Đà Nẵng &amp; Vùng Phụ Cận</h1>
          <p className="mx-auto mt-4 max-w-xl text-cream-200/70">
            Bà Nà Hills, phố cổ Hội An, Cù Lao Chàm — xe đón tận sảnh resort, hướng dẫn viên chuyên nghiệp dẫn đoàn, kèm dự báo thời tiết và bản đồ điểm hẹn.
          </p>
        </div>
      </section>

      <section className="container-page py-12">
        <form
          onSubmit={applySearch}
          className="mb-8 flex flex-wrap items-end gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200"
        >
          <div className="min-w-56 flex-1">
            <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
              Tìm tour
            </label>
            <input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Bà Nà Hills, Hội An, Cù Lao Chàm…"
              className="w-full rounded-xl border border-cream-300 px-4 py-2.5 text-sm focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15"
            />
          </div>
          <div>
            <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
              Giá tối đa / người
            </label>
            <select
              value={maxPrice}
              onChange={(e) => setMaxPrice(e.target.value)}
              className="rounded-xl border border-cream-300 px-4 py-2.5 text-sm font-semibold focus:border-gold-500 focus:outline-none"
            >
              <option value="">Tất cả</option>
              <option value="500000">≤ 500.000 ₫</option>
              <option value="1000000">≤ 1.000.000 ₫</option>
              <option value="2000000">≤ 2.000.000 ₫</option>
            </select>
          </div>
          <Button type="submit">Lọc</Button>
        </form>

        {loading && <Loading label="Đang tải danh sách tour…" />}

        {!loading && tours.length === 0 && (
          <EmptyState title="Chưa có tour phù hợp" description="Thử đổi từ khóa hoặc bỏ bớt điều kiện lọc." />
        )}

        {!loading && tours.length > 0 && (
          <>
            <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {tours.map((t) => (
                <TourCard key={t.id} tour={t} />
              ))}
            </div>
            <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
          </>
        )}
      </section>
    </>
  );
}
