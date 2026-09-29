import { Link } from 'react-router-dom';
import { CalendarDays, Clock, MapPin } from 'lucide-react';
import { formatDate, formatVnd } from '../../lib/format';
import type { TourResponse } from '../../types';
import { TOUR_FALLBACK_IMAGE, formatDuration } from '@/lib/tourFormat';

export default function TourCard({ tour }: { tour: TourResponse }) {
  const next = tour.departures?.[0];
  const image = tour.images?.[0] ?? TOUR_FALLBACK_IMAGE;

  return (
    <Link
      to={`/tours/${tour.id}`}
      className="group flex flex-col overflow-hidden rounded-2xl bg-white shadow-card ring-1 ring-cream-200 transition hover:-translate-y-1 hover:shadow-xl"
    >
      <div className="relative aspect-4/3 overflow-hidden">
        <img
          src={image}
          alt={tour.name}
          loading="lazy"
          className="h-full w-full object-cover transition duration-500 group-hover:scale-105"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-navy-950/85 via-navy-950/10 to-transparent" />
        <div className="absolute bottom-4 left-4 right-4">
          <h3 className="text-lg font-extrabold text-white">{tour.name}</h3>
          <p className="mt-0.5 flex items-center gap-1 text-xs text-cream-200/80">
            <Clock size={12} /> {formatDuration(tour.durationHours)}
          </p>
        </div>
      </div>

      <div className="flex flex-1 flex-col justify-between gap-4 p-5">
        <div className="space-y-1.5 text-xs text-ink-400">
          {tour.meetingPoint && (
            <p className="flex items-center gap-1.5">
              <MapPin size={13} className="shrink-0" /> {tour.meetingPoint}
            </p>
          )}
          <p className="flex items-center gap-1.5">
            <CalendarDays size={13} className="shrink-0" />
            {next
              ? `Khởi hành gần nhất ${formatDate(next.departureDate)} · còn ${next.availableSlots} chỗ`
              : 'Chưa có lịch khởi hành còn chỗ'}
          </p>
        </div>
        <div className="flex items-end justify-between gap-3">
          <p className="text-lg font-black text-gold-700">
            {formatVnd(tour.pricePerPerson)}
            <span className="text-xs font-semibold text-ink-400">/người</span>
          </p>
          <span className="rounded-xl bg-cream-100 px-4 py-2 text-xs font-bold text-navy-900 transition group-hover:bg-gold-500">
            Xem chi tiết
          </span>
        </div>
      </div>
    </Link>
  );
}
