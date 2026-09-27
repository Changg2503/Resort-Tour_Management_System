import { useEffect, useRef, useState } from 'react';
import { ChevronDown, Cloud, CloudRain, CloudSun, Droplets, MapPin, Sun, Waves, Wind } from 'lucide-react';
import { useWeather } from '../../hooks/useWeather';
import { classNames } from '../../lib/format';

interface WeatherWidgetProps {
  transparent?: boolean;
  variant?: 'desktop' | 'mobile';
}

export default function WeatherWidget({ transparent = false, variant = 'desktop' }: WeatherWidgetProps) {
  const { weather, loading } = useWeather();
  const [showDetails, setShowDetails] = useState(false);
  const closeTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const isMobile = variant === 'mobile';

  useEffect(() => () => {
    if (closeTimerRef.current) clearTimeout(closeTimerRef.current);
  }, []);

  const openDesktopDetails = () => {
    if (isMobile) return;
    if (closeTimerRef.current) clearTimeout(closeTimerRef.current);
    setShowDetails(true);
  };

  const closeDesktopDetails = () => {
    if (isMobile) return;
    closeTimerRef.current = setTimeout(() => setShowDetails(false), 200);
  };

  if (loading && !weather) {
    return (
      <div className={classNames('flex items-center gap-2 text-xs opacity-60', isMobile && 'border border-cream-300 px-4 py-3')}>
        <span className="h-2 w-2 animate-pulse rounded-full bg-gold-500" />
        <span>Đang tải thời tiết Đà Nẵng...</span>
      </div>
    );
  }

  if (!weather) return null;

  const description = weather.description.toLowerCase();
  const weatherIcon = description.includes('mưa') || description.includes('rain')
    ? <CloudRain size={15} className="shrink-0 text-sky-500" />
    : description.includes('mây') || description.includes('cloud')
      ? <CloudSun size={15} className="shrink-0 text-amber-500" />
      : description.includes('nắng') || description.includes('quang')
        ? <Sun size={15} className="shrink-0 text-gold-500" />
        : <Cloud size={15} className="shrink-0 text-gold-500" />;

  return (
    <div
      className={classNames('relative', isMobile ? 'block border border-cream-300 bg-cream-50' : 'inline-block')}
      onMouseEnter={openDesktopDetails}
      onMouseLeave={closeDesktopDetails}
    >
      {/* Thông tin thời tiết rút gọn */}
      <button
        type="button"
        onClick={() => isMobile && setShowDetails((current) => !current)}
        className={classNames(
          'inline-flex cursor-pointer select-none items-center gap-1.5 text-xs transition-colors',
          isMobile ? 'w-full px-4 py-3 text-navy-900' : 'py-1',
          !isMobile && (transparent ? 'text-white/90 hover:text-gold-400' : 'text-ink-600 hover:text-gold-600')
        )}
        aria-label="Xem thời tiết Đà Nẵng"
        aria-expanded={showDetails}
      >
        <MapPin size={13} className={transparent && !isMobile ? 'text-gold-400' : 'text-gold-600'} />
        <span className="font-medium">{weather.cityName}</span>
        {weatherIcon}
        <span className="font-semibold">{Math.round(weather.temp)}°C</span>
        <span className={classNames('opacity-75', isMobile ? 'inline' : 'hidden xl:inline')}>· {weather.description}</span>
        {isMobile ? <ChevronDown size={17} className={classNames('ml-auto transition-transform', showDetails && 'rotate-180')} /> : null}
      </button>

      {/* Chi tiết: popup hover trên desktop, accordion chạm trên mobile */}
      {showDetails ? (
        <div
          className={classNames(
            'bg-white p-3.5 text-navy-900 animate-in fade-in duration-150',
            isMobile
              ? 'static w-full border-t border-cream-300'
              : 'absolute left-0 top-full z-50 mt-2 w-76 origin-top-left border border-cream-300 shadow-card ring-1 ring-black/5 zoom-in-95'
          )}
          onMouseEnter={openDesktopDetails}
          onMouseLeave={closeDesktopDetails}
        >
          <div className="flex items-center justify-between border-b border-cream-200 pb-2.5">
            <div className="flex items-center gap-1.5">
              <MapPin size={14} className="text-gold-600" />
              <span className="text-xs font-bold uppercase tracking-wider">Thời tiết {weather.cityName}</span>
            </div>
            {weatherIcon}
          </div>

          <div className="mt-3 flex items-end justify-between gap-3">
            <div>
              <span className="font-serif text-3xl text-navy-900">{weather.temp}°C</span>
              <p className="mt-0.5 text-xs font-semibold text-gold-700">{weather.description}</p>
            </div>
            <span className="text-xs text-ink-500">Cảm giác {weather.feelsLike}°C</span>
          </div>

          <div className="mt-3 grid grid-cols-2 gap-2 border-t border-cream-200 pt-3 text-xs text-ink-600">
            <span className="flex items-center gap-1.5"><Droplets size={14} className="text-sky-500" /> Độ ẩm: <strong>{weather.humidity}%</strong></span>
            <span className="flex items-center gap-1.5"><Wind size={14} className="text-teal-600" /> Gió: <strong>{weather.windSpeed} km/h</strong></span>
          </div>

          <div className="mt-3 flex items-start gap-2 border border-cream-200 bg-cream-50 p-2 text-xs text-ink-700">
            <Waves size={15} className="mt-0.5 shrink-0 text-gold-600" />
            <p className="leading-relaxed">{weather.seaCondition}</p>
          </div>
        </div>
      ) : null}
    </div>
  );
}
