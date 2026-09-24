import { useEffect, useRef, useState } from 'react';
import { Cloud, CloudRain, CloudSun, Droplets, MapPin, Sun, Waves, Wind } from 'lucide-react';
import { classNames } from '../../lib/format';
import { weatherService } from '../../services/weatherService';
import type { WeatherResponse } from '../../types';

interface WeatherWidgetProps {
  transparent?: boolean;
}

export default function WeatherWidget({ transparent }: WeatherWidgetProps) {
  const [weather, setWeather] = useState<WeatherResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [showPopup, setShowPopup] = useState(false);
  const closeTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    let isMounted = true;
    const fetchWeather = async () => {
      try {
        const data = await weatherService.getCurrent();
        if (isMounted) {
          setWeather(data);
        }
      } catch {
        // Fallback im lặng nếu mạng chậm để không làm vỡ UI header
      } finally {
        if (isMounted) setLoading(false);
      }
    };

    fetchWeather();
    return () => {
      isMounted = false;
      if (closeTimerRef.current) clearTimeout(closeTimerRef.current);
    };
  }, []);

  const handleMouseEnter = () => {
    if (closeTimerRef.current) clearTimeout(closeTimerRef.current);
    setShowPopup(true);
  };

  const handleMouseLeave = () => {
    closeTimerRef.current = setTimeout(() => {
      setShowPopup(false);
    }, 200);
  };

  if (loading && !weather) {
    return (
      <div className="flex items-center gap-1.5 text-xs opacity-60">
        <span className="h-2 w-2 rounded-full bg-gold-500 animate-pulse" />
        <span>Đà Nẵng...</span>
      </div>
    );
  }

  if (!weather) return null;

  // Lựa chọn icon phù hợp theo điều kiện
  const renderWeatherIcon = () => {
    const desc = weather.description.toLowerCase();
    if (desc.includes('mưa') || desc.includes('rain')) {
      return <CloudRain size={14} className="text-sky-400 shrink-0" />;
    }
    if (desc.includes('mây') || desc.includes('cloud')) {
      return <CloudSun size={14} className="text-amber-400 shrink-0" />;
    }
    if (desc.includes('nắng') || desc.includes('quang')) {
      return <Sun size={14} className="text-gold-500 shrink-0" />;
    }
    return <Cloud size={14} className="text-gold-400 shrink-0" />;
  };

  return (
    <div
      className="relative inline-block"
      onMouseEnter={handleMouseEnter}
      onMouseLeave={handleMouseLeave}
    >
      {/* Nút Trigger thu nhỏ trên Top Bar */}
      <button
        type="button"
        className={classNames(
          'inline-flex items-center gap-1.5 text-xs transition-colors cursor-pointer py-1 select-none',
          transparent
            ? 'text-white/90 hover:text-gold-400'
            : 'text-ink-600 hover:text-gold-600'
        )}
        aria-label="Xem dự báo thời tiết Đà Nẵng"
      >
        <MapPin size={12} className={transparent ? 'text-gold-400' : 'text-gold-600'} />
        <span className="font-medium">{weather.cityName}</span>
        {renderWeatherIcon()}
        <span className="font-semibold">{Math.round(weather.temp)}°C</span>
        <span className="hidden xl:inline text-xs opacity-80">· {weather.description}</span>
      </button>

      {/* Popup chi tiết chuẩn phong cách nghỉ dưỡng Vinpearl */}
      {showPopup && (
        <div
          className="absolute left-0 top-full mt-2 w-76 origin-top-left rounded-xs border border-cream-300 bg-white p-3.5 text-navy-900 shadow-card ring-1 ring-black/5 z-50 animate-in fade-in zoom-in-95 duration-150"
          onMouseEnter={handleMouseEnter}
          onMouseLeave={handleMouseLeave}
        >
          {/* Header địa danh */}
          <div className="flex items-center justify-between border-b border-cream-200 pb-2.5">
            <div className="flex items-center gap-1.5">
              <MapPin size={14} className="text-gold-600" />
              <span className="text-xs font-bold uppercase tracking-wider text-navy-900">
                Thời tiết {weather.cityName}
              </span>
            </div>
            {/* <span className="rounded-xs bg-gold-100 px-1.5 py-0.5 text-[10px] font-bold text-gold-800">
              Biển Mỹ Khê
            </span> */}
          </div>

          {/* Nhiệt độ & trạng thái tổng quan */}
          <div className="mt-3 flex items-center justify-between">
            <div>
              <div className="flex items-baseline gap-1.5">
                <span className="font-serif text-3xl font-extrabold text-navy-900">
                  {weather.temp}°C
                </span>
                <span className="text-xs text-ink-500 font-medium">
                  (Cảm giác {weather.feelsLike}°C)
                </span>
              </div>
              <p className="mt-0.5 text-xs font-semibold text-gold-700">
                {weather.description}
              </p>
            </div>
            <div className="h-10 w-10 rounded-xs bg-cream-100 flex items-center justify-center">
              {renderWeatherIcon()}
            </div>
          </div>

          {/* Các chỉ số phụ */}
          <div className="mt-3 grid grid-cols-2 gap-2 border-t border-cream-200 pt-3 text-xs">
            <div className="flex items-center gap-1.5 text-ink-600">
              <Droplets size={13} className="text-sky-500 shrink-0" />
              <span>Độ ẩm: <strong className="text-navy-900 font-semibold">{weather.humidity}%</strong></span>
            </div>
            <div className="flex items-center gap-1.5 text-ink-600">
              <Wind size={13} className="text-teal-600 shrink-0" />
              <span>Gió: <strong className="text-navy-900 font-semibold">{weather.windSpeed} km/h</strong></span>
            </div>
          </div>

          {/* Đánh giá tình trạng biển dành cho tour & bơi lội */}
          <div className="mt-3 rounded-xs bg-cream-50 p-2 border border-cream-200 text-xs">
            <div className="flex items-start gap-1.5">
              <Waves size={14} className="text-gold-600 shrink-0 mt-0.5" />
              <p className="text-[11.5px] leading-relaxed text-ink-700 font-medium">
                {weather.seaCondition}
              </p>
            </div>
          </div>

          {/* Footer thông tin tối ưu cache */}
          {/* <div className="mt-2.5 flex items-center justify-between text-[10px] text-ink-400 border-t border-cream-100 pt-2">
            <span>Chu kỳ làm mới: <strong>{weather.ttlMinutes} phút/lần</strong></span>
            <span>{weather.isCached ? 'Dữ liệu bộ đệm' : 'Vừa cập nhật'}</span>
          </div> */}
        </div>
      )}
    </div>
  );
}
