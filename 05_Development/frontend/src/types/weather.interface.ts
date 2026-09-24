export interface WeatherResponse {
  cityName: string;
  temp: number;
  feelsLike: number;
  tempMin: number;
  tempMax: number;
  humidity: number;
  windSpeed: number; // km/h
  description: string;
  icon: string;
  seaCondition: string;
  ttlMinutes: number;
  updatedAt: string;
  isCached: boolean;
}
