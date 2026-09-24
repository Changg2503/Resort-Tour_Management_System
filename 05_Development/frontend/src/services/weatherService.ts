import { request } from './http';
import type { WeatherResponse } from '../types';

/* =========================================================================
 * WeatherService — /api/weather
 *   GET /api/weather/current -> BaseResponse<WeatherResponse>
 * ======================================================================= */
export const weatherService = {
  getCurrent() {
    return request<WeatherResponse>({ url: '/weather/current', method: 'GET' });
  },
};

export default weatherService;
