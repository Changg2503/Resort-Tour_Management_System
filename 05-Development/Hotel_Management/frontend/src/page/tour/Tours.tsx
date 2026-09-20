import { useCallback, useEffect, useState } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import Pagination from '../../components/ui/Pagination';
import { Alert, EmptyState, Loading } from '../../components/ui/Feedback';
import Button from '../../components/ui/Button';
import tourService from '../../services/tourService';
import { getErrorMessage } from '../../services/http';
import type { FilterCriteria, SortDirection, TourResponse } from '../../types';
import { ClockCircleOutlined, EnvironmentOutlined } from '@ant-design/icons';

const PAGE_SIZE = 9;

export default function Tours() {
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();

  const [keyword, setKeyword] = useState(params.get('q') ?? '');
  const [sort, setSort] = useState<SortDirection>('ASC');
  const [page, setPage] = useState(0);

  const [tours, setTours] = useState<TourResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const filters: FilterCriteria[] = [
        { fieldName: 'isActive', operation: 'EQUALS', value: true, logicType: 'AND' },
      ];
      const q = params.get('q');
      if (q) {
        filters.push({ fieldName: 'name', operation: 'LIKE', value: q, logicType: 'AND' });
      }

      const res = await tourService.getTourList({
        filters,
        sorts: [{ fieldName: 'pricePerPerson', direction: sort }],
        page,
        size: PAGE_SIZE,
      });
      setTours(res.data ?? []);
      setTotal(res.total ?? 0);
    } catch (err) {
      setError(getErrorMessage(err));
      setTours([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [page, sort, params]);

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

  return (
    <>
      {/* Banner đầu trang (Đồng bộ với Rooms.tsx) */}
      <section className="relative isolate overflow-hidden bg-navy-900 py-20">
        <img
          src="https://images.unsplash.com/photo-1469854523086-cc02fe5d8800?auto=format&fit=crop&w=1600&q=70"
          alt=""
          className="absolute inset-0 -z-10 h-full w-full object-cover opacity-30"
        />
        <div className="container-page text-center">
          <p className="eyebrow text-gold-500">Trải nghiệm</p>
          <h1 className="mt-3 text-4xl font-black text-white sm:text-5xl">Khám Phá Hành Trình</h1>
          <p className="mx-auto mt-4 max-w-xl text-cream-200/70">
            Trải nghiệm những chuyến đi tuyệt vời và dịch vụ đẳng cấp cùng PhucNguyen Resort
          </p>
        </div>
      </section>

      <section className="container-page py-12">
        {/* Thanh lọc */}
        <form
          onSubmit={applySearch}
          className="mb-8 flex flex-wrap items-end gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200"
        >
          <div className="min-w-56 flex-1">
            <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
              Tìm theo tên tour
            </label>
            <input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Ví dụ: City Tour, Biển đảo..."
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

        {loading && <Loading label="Đang tải danh sách tour…" />}

        {!loading && error && <Alert tone="error">{error}</Alert>}

        {!loading && !error && tours.length === 0 && (
          <EmptyState
            title="Không tìm thấy tour phù hợp"
            description="Thử thay đổi từ khóa tìm kiếm của bạn."
          />
        )}

        {!loading && tours.length > 0 && (
          <>
            <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {tours.map((tour) => {
                const coverImage = tour.images && tour.images.length > 0 
                  ? tour.images[0].imageUrl 
                  : 'https://images.unsplash.com/photo-1469854523086-cc02fe5d8800?auto=format&fit=crop&w=800&q=80';
                
                return (
                  <div key={tour.id} className="group relative flex flex-col overflow-hidden rounded-2xl bg-white shadow-card ring-1 ring-cream-200 transition-all hover:-translate-y-1 hover:shadow-2xl">
                    <div className="relative aspect-[4/3] overflow-hidden">
                      <img
                        src={coverImage}
                        alt={tour.name}
                        className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-110"
                      />
                      <div className="absolute inset-0 bg-gradient-to-t from-navy-900/60 to-transparent"></div>
                      <div className="absolute bottom-4 left-4 right-4 text-white">
                        <div className="mb-1 font-bold tracking-wide text-gold-400 text-lg">
                          {tour.pricePerPerson.toLocaleString()} ₫
                        </div>
                      </div>
                    </div>
                    <div className="flex flex-1 flex-col p-5">
                      <h3 className="text-xl font-bold text-navy-900 line-clamp-1 group-hover:text-gold-700 transition-colors">
                        {tour.name}
                      </h3>
                      <div className="mt-3 flex flex-col gap-2 flex-1">
                        <span className="flex items-center text-sm font-medium text-ink-600">
                          <ClockCircleOutlined className="mr-2 text-gold-500" /> 
                          {tour.durationHours} giờ
                        </span>
                        {tour.meetingPoint && (
                          <span className="flex items-center text-sm font-medium text-ink-600 line-clamp-1">
                            <EnvironmentOutlined className="mr-2 text-gold-500" /> 
                            {tour.meetingPoint}
                          </span>
                        )}
                        <p className="mt-2 text-sm text-ink-400 line-clamp-2">
                          {tour.description || 'Chưa có mô tả chi tiết.'}
                        </p>
                      </div>
                      <div className="mt-6 pt-4 border-t border-cream-100 flex justify-end">
                        <Button variant="outline" size="sm" onClick={() => navigate(`/tours/${tour.id}`)}>
                          Xem chi tiết
                        </Button>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
            <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
          </>
        )}
      </section>
    </>
  );
}
