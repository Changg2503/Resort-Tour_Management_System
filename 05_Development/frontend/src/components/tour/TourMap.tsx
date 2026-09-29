import { MapPinOff } from 'lucide-react';

/**
 * UC15 — Bản đồ điểm hẹn tour (Google Maps embed, không cần API key).
 * BR15-2: thiếu tọa độ thì hiển thị thông báo thay vì khung trống.
 */
export default function TourMap({
  latitude,
  longitude,
  label,
}: {
  latitude?: number | null;
  longitude?: number | null;
  label?: string | null;
}) {
  if (latitude == null || longitude == null) {
    return (
      <div className="flex items-center gap-3 rounded-xl bg-cream-50 p-4 text-sm text-ink-400 ring-1 ring-cream-200">
        <MapPinOff size={18} className="shrink-0" /> Dữ liệu bản đồ tạm thời không khả dụng.
      </div>
    );
  }

  const q = `${latitude},${longitude}`;
  return (
    <div>
      <div className="overflow-hidden rounded-xl ring-1 ring-cream-200">
        <iframe
          title={label ?? 'Bản đồ tour'}
          src={`https://maps.google.com/maps?q=${encodeURIComponent(q)}&z=13&output=embed`}
          className="h-72 w-full border-0"
          loading="lazy"
          referrerPolicy="no-referrer-when-downgrade"
        />
      </div>
      <a
        href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(q)}`}
        target="_blank"
        rel="noreferrer"
        className="mt-2 inline-block text-xs font-bold text-gold-700 hover:underline"
      >
        Mở trong Google Maps ↗
      </a>
    </div>
  );
}
