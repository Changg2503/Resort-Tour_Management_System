/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useState } from 'react';
import { CloudOff, Droplets, Wind } from 'lucide-react';
import { Spinner } from '../ui/Feedback';
import { tourService } from '../../services/tourService';
import type { WeatherResponse } from '../../types';

/** UC15 — Dự báo thời tiết (OpenWeather). BR15-2: lỗi/timeout chỉ ẩn widget, không crash trang. */
export default function WeatherWidget({ tourId }: { tourId: string }) {
  const [weather, setWeather] = useState<WeatherResponse | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    tourService
      .getThoiTiet(tourId)
      .then((data) => alive && setWeather(data))
      .finally(() => alive && setLoading(false));
    return () => {
      alive = false;
    };
  }, [tourId]);

  if (loading) {
    return (
      <div className="flex items-center gap-3 py-6 text-sm text-ink-400">
        <Spinner /> Đang tải dự báo thời tiết…
      </div>
    );
  }

  const days = weather?.forecast ?? [];
  if (weather?.errorMessage || days.length === 0) {
    return (
      <div className="flex items-center gap-3 rounded-xl bg-cream-50 p-4 text-sm text-ink-400 ring-1 ring-cream-200">
        <CloudOff size={18} className="shrink-0" />
        {weather?.errorMessage ?? 'Dữ liệu tạm thời không khả dụng.'}
      </div>
    );
  }

  return (
    <div className="flex gap-3 overflow-x-auto scroll-thin pb-2">
      {days.map((d) => (
        <div
          key={d.date}
          className="w-32 shrink-0 rounded-xl bg-cream-50 p-3 text-center ring-1 ring-cream-200"
          title={d.warning ?? undefined}
        >
          <p className="text-xs font-bold text-navy-900">
            {new Date(d.date).toLocaleDateString('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit' })}
          </p>
          {d.icon && (
            <img
              src={`https://openweathermap.org/img/wn/${d.icon}@2x.png`}
              alt={d.description}
              className="mx-auto h-12 w-12"
            />
          )}
          <p className="text-sm font-black text-navy-900">
            {d.tempMax != null ? Math.round(d.tempMax) : '—'}° / {d.tempMin != null ? Math.round(d.tempMin) : '—'}°
          </p>
          <p className="mt-0.5 line-clamp-1 text-[11px] capitalize text-ink-400">{d.description}</p>
          <div className="mt-2 flex justify-center gap-2 text-[11px] text-ink-400">
            {d.humidity != null && (
              <span className="flex items-center gap-0.5">
                <Droplets size={11} />
                {Math.round(d.humidity)}%
              </span>
            )}
            {d.windSpeed != null && (
              <span className="flex items-center gap-0.5">
                <Wind size={11} />
                {d.windSpeed} m/s
              </span>
            )}
          </div>
          {d.warning && <p className="mt-2 text-[10px] font-bold leading-tight text-amber-700">⚠ {d.warning}</p>}
        </div>
      ))}
    </div>
  );
}
