import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import SectionHeading from './SectionHeading';
import TourCard from '../tour/TourCard';
import { tourService } from '../../services/tourService';
import PATH from '../../configs/path';
import type { TourResponse } from '../../types';

/** Tour nổi bật trên trang chủ — lấy 3 tour mới nhất từ /api/tours (UC15). */
export default function ToursSection() {
  const [tours, setTours] = useState<TourResponse[]>([]);

  useEffect(() => {
    let alive = true;
    tourService
      .getDanhSach({ page: 0, size: 3 })
      .then((res) => alive && setTours(res.data ?? []))
      .catch(() => alive && setTours([]));
    return () => {
      alive = false;
    };
  }, []);

  return (
    <section id="tours" className="bg-cream-100 py-20">
      <div className="container-page">
        <SectionHeading
          eyebrow="Tour & Trải nghiệm"
          title="Khám Phá Địa Danh Nổi Tiếng"
          description="Các tour được thiết kế riêng bởi đội ngũ hướng dẫn chuyên nghiệp, tích hợp dự báo thời tiết thực tế"
        />

        {tours.length > 0 ? (
          <div className="mt-12 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {tours.map((t) => (
              <TourCard key={t.id} tour={t} />
            ))}
          </div>
        ) : (
          <p className="mt-12 text-center text-sm text-ink-400">Các tour mới sẽ sớm được mở bán.</p>
        )}

        <div className="mt-10 text-center">
          <Link
            to={PATH.TOURS}
            className="inline-block rounded-xl bg-navy-900 px-6 py-3 text-sm font-bold text-white transition hover:bg-navy-800"
          >
            Xem tất cả tour
          </Link>
        </div>
      </div>
    </section>
  );
}
