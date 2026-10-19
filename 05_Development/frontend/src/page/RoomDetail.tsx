/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { Loading } from '@/components/common/Feedback';
import { hangPhongService } from '../services/hangPhongService';
import { getErrorMessage } from '../services/http';
import { parseAmenities } from '../lib/format';
import AmenityList from '@/components/room/AmenityList';
import type { HangPhongResponse } from '../types';

const FALLBACK = 'https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=1400&q=75';

export default function RoomDetail() {
  const { id = '' } = useParams();

  const [room, setRoom] = useState<HangPhongResponse | null>(null);
  const [active, setActive] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    hangPhongService
      .getById(id)
      .then((data) => alive && setRoom(data))
      .catch((err) => alive && toast.error(getErrorMessage(err)))
      .finally(() => alive && setLoading(false));
    return () => {
      alive = false;
    };
  }, [id]);

  if (loading) return <Loading label="Đang tải thông tin hạng phòng…" />;

  if (!room) {
    return (
      <div className="container-page py-20">
        <p className="text-sm font-semibold text-red-700">Không tìm thấy hạng phòng</p>
        <Link to="/rooms" className="mt-6 inline-block text-sm font-bold text-gold-700">
          ← Quay lại danh sách phòng
        </Link>
      </div>
    );
  }

  const images = room.images?.length ? room.images.map((i) => i.imageUrl) : [FALLBACK];

  return (
    <div className="container-page py-10">
      <nav className="mb-6 text-sm text-ink-400">
        <Link to="/" className="hover:text-navy-900">
          Trang chủ
        </Link>
        <span className="mx-2">/</span>
        <Link to="/rooms" className="hover:text-navy-900">
          Phòng
        </Link>
        <span className="mx-2">/</span>
        <span className="font-semibold text-navy-900">{room.name}</span>
      </nav>

      <div className="grid gap-10 lg:grid-cols-2 lg:items-start">
        {/* Cột trái: Hình ảnh phòng */}
        <div className="space-y-3">
          <div className="overflow-hidden rounded-2xl bg-cream-200 shadow-card">
            <img
              src={images[active]}
              alt={room.name}
              className="aspect-4/3 w-full object-cover"
            />
          </div>

          {/* Thumbnail gallery */}
          {images.length > 1 && (
            <div className="flex gap-3 overflow-x-auto scroll-thin pb-1">
              {images.map((src, i) => (
                <button
                  key={src + i}
                  onClick={() => setActive(i)}
                  className={
                    'h-16 w-24 shrink-0 overflow-hidden rounded-xl ring-2 transition ' +
                    (i === active ? 'ring-gold-500' : 'ring-transparent hover:ring-cream-300')
                  }
                >
                  <img src={src} alt="" className="h-full w-full object-cover" />
                </button>
              ))}
            </div>
          )}
        </div>

        {/* Cột phải: Tiêu đề + Thông số + Mô tả chi tiết */}
        <div className="space-y-5">
          <h1 className="font-serif text-3xl font-bold text-navy-900 sm:text-4xl">{room.name}</h1>

          {/* Thông số cơ bản */}
          <div className="flex flex-wrap items-center gap-x-6 gap-y-2 rounded-xl border border-cream-200 bg-cream-50/60 p-4 text-xs text-ink-700">
            <span>
              <b className="text-navy-900">Sức chứa:</b> {room.maxAdults ?? 2} người lớn
              {room.maxChildren ? ` · ${room.maxChildren} trẻ em` : ''}
            </span>
            {room.bedType && (
              <span>
                <b className="text-navy-900">Loại giường:</b> {room.bedType}
              </span>
            )}
            {room.areaSqm && (
              <span>
                <b className="text-navy-900">Diện tích:</b> {Number(room.areaSqm)} m²
              </span>
            )}
          </div>

          {room.description && (
            <p className="whitespace-pre-line text-sm leading-relaxed text-ink-600">
              {room.description}
            </p>
          )}

          <div className="pt-2 flex justify-end">
            <Link
              to="/rooms"
              className="inline-flex items-center gap-2 rounded-full bg-gold-500 px-6 py-2.5 text-sm font-semibold text-white shadow-xs transition hover:bg-gold-600"
            >
              ← Quay lại danh sách phòng
            </Link>
          </div>
        </div>
      </div>

      <AmenityList amenities={parseAmenities(room.amenities)} />
    </div>
  );
}
