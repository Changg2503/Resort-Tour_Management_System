import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import Hero from '../components/home/Hero';
import SearchBar from '../components/home/SearchBar';
import EcosystemSection from '../components/home/EcosystemSection';
import RoomsSection from '../components/home/RoomsSection';
import ToursSection from '../components/home/ToursSection';
import DiningSection from '../components/home/DiningSection';
import FeaturesSection from '../components/home/FeaturesSection';
import TestimonialsSection from '../components/home/TestimonialsSection';
import CtaSection from '../components/home/CtaSection';
import { hangPhongService } from '../services/hangPhongService';
import { ApiError } from '../services/http';
import type { HangPhongResponse } from '../types';

export default function Home() {
  const [rooms, setRooms] = useState<HangPhongResponse[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let alive = true;

    hangPhongService
      .listActive(0, 3)
      .then((page) => {
        if (!alive) return;
        setRooms(page.data ?? []);
      })
      .catch((err: unknown) => {
        if (!alive) return;
        const code = err instanceof ApiError ? err.code : 500;
        toast.error(
          code === 401 || code === 403
            ? 'Danh mục hạng phòng hiện yêu cầu đăng nhập (endpoint POST /api/hang-phong/filter chưa được permitAll ở backend).'
            : err instanceof ApiError
              ? err.message
              : 'Không tải được danh sách hạng phòng'
        );
      })
      .finally(() => {
        if (alive) setLoading(false);
      });

    return () => {
      alive = false;
    };
  }, []);

  return (
    <>
      <Hero />
      <SearchBar />
      <EcosystemSection />
      <RoomsSection rooms={rooms} loading={loading} />
      <DiningSection />
      <ToursSection />
      <FeaturesSection />
      <TestimonialsSection />
      <CtaSection />
    </>
  );
}
