/** "08:00:00" -> "08:00" */
export function formatTime(value?: string | null): string {
  return value ? value.slice(0, 5) : '';
}

/** 9 -> "9 giờ", 4.5 -> "4,5 giờ", 24+ -> "x ngày" */
export function formatDuration(hours?: number | null): string {
  const h = Number(hours ?? 0);
  if (!h) return '—';
  if (h >= 24) return `${Math.round((h / 24) * 10) / 10}`.replace('.', ',') + ' ngày';
  return `${h}`.replace('.', ',') + ' giờ';
}

export const TOUR_FALLBACK_IMAGE =
  'https://images.unsplash.com/photo-1583417319070-4a69db38a482?auto=format&fit=crop&w=1200&q=70';
