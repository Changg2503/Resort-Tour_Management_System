import { useEffect, useState } from 'react';
import { weatherService } from '../services/weatherService';
import type { WeatherResponse } from '../types';

let cachedWeather: WeatherResponse | null = null;
let weatherRequest: Promise<WeatherResponse> | null = null;

/** Chia sẻ cùng một request thời tiết cho mọi phiên bản header. */
export function useWeather() {
  const [weather, setWeather] = useState<WeatherResponse | null>(cachedWeather);
  const [loading, setLoading] = useState(cachedWeather === null);

  useEffect(() => {
    if (cachedWeather) return;

    let active = true;
    weatherRequest ??= weatherService.getCurrent();
    weatherRequest
      .then((data) => {
        cachedWeather = data;
        if (active) setWeather(data);
      })
      .catch(() => {
        weatherRequest = null;
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  return { weather, loading };
}
