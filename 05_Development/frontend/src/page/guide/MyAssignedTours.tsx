/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useState, useEffect } from 'react';
import type { LichKhoiHanhResponse } from '../../types';
import tourGuideService from '../../services/tourGuideService';
import TourManifestModal from '../../components/guide/TourManifestModal';
import { message } from 'antd';
import dayjs from 'dayjs';

export default function MyAssignedTours() {
  const [departures, setDepartures] = useState<LichKhoiHanhResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedDate, setSelectedDate] = useState<string>(dayjs().format('YYYY-MM-DD'));
  const [manifestDepartureId, setManifestDepartureId] = useState<string | null>(null);

  const loadDepartures = useCallback(async () => {
    try {
      setLoading(true);
      const data = await tourGuideService.getMyDepartures(selectedDate);
      setDepartures(data);
    } catch (error: unknown) {
      const detail = error instanceof Error ? error.message : 'Lỗi không xác định';
      message.error('Lỗi lấy lịch phân công: ' + detail);
    } finally {
      setLoading(false);
    }
  }, [selectedDate]);

  useEffect(() => {
    void loadDepartures();
  }, [loadDepartures]);

  const today = dayjs().format('YYYY-MM-DD');
  const tomorrow = dayjs().add(1, 'day').format('YYYY-MM-DD');

  return (
    <div className="min-h-screen bg-gray-50 py-12">
      <div className="container mx-auto max-w-5xl px-4">
        <div className="mb-8 flex flex-col items-start justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-3xl font-bold text-gray-900">Lịch phân công Tour</h1>
            <p className="text-gray-600 mt-1">Quản lý và điểm danh các chuyến đi được phân công</p>
          </div>
          <div className="flex rounded-lg bg-white p-1 shadow-sm border">
            <button
              onClick={() => setSelectedDate(today)}
              className={`rounded-md px-4 py-2 text-sm font-medium transition ${
                selectedDate === today
                  ? 'bg-blue-600 text-white shadow'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              Hôm nay
            </button>
            <button
              onClick={() => setSelectedDate(tomorrow)}
              className={`rounded-md px-4 py-2 text-sm font-medium transition ${
                selectedDate === tomorrow
                  ? 'bg-blue-600 text-white shadow'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              Ngày mai
            </button>
            <input
              type="date"
              value={selectedDate}
              onChange={(e) => setSelectedDate(e.target.value)}
              className="ml-2 rounded-md border-gray-300 px-3 py-1.5 text-sm text-gray-700"
            />
          </div>
        </div>

        {loading ? (
          <div className="flex h-64 items-center justify-center rounded-xl bg-white shadow-sm border">
            <div className="h-10 w-10 animate-spin rounded-full border-4 border-blue-600 border-t-transparent"></div>
          </div>
        ) : departures.length === 0 ? (
          <div className="flex h-64 flex-col items-center justify-center rounded-xl bg-white shadow-sm border text-gray-500">
            <svg className="mb-3 h-12 w-12 text-gray-300" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
            </svg>
            <p className="text-lg font-medium text-gray-900">Không có lịch trình</p>
            <p>Bạn không có chuyến đi nào được phân công trong ngày này.</p>
          </div>
        ) : (
          <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {departures.map((lich) => (
              <div
                key={lich.id}
                className="group flex flex-col justify-between rounded-xl bg-white p-5 shadow-sm border transition-shadow hover:shadow-md"
              >
                <div>
                  <div className="mb-3 flex items-center justify-between">
                    <span className="inline-flex items-center rounded-full bg-blue-100 px-2.5 py-0.5 text-xs font-semibold text-blue-800">
                      {lich.departureTime?.slice(0, 5) ?? '--:--'}
                    </span>
                    <span
                      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${
                        lich.status === 'SCHEDULED'
                          ? 'bg-green-100 text-green-800'
                          : lich.status === 'FULL'
                          ? 'bg-orange-100 text-orange-800'
                          : 'bg-red-100 text-red-800'
                      }`}
                    >
                      {lich.status}
                    </span>
                  </div>
                  <h3 className="mb-2 text-lg font-bold text-gray-900">{lich.tourName}</h3>
                  <div className="mb-4 space-y-2 text-sm text-gray-600">
                    <p className="flex items-center">
                      <svg className="mr-2 h-4 w-4 text-gray-400" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0z" />
                      </svg>
                      Khách: <span className="ml-1 font-medium text-gray-900">{lich.bookedSeats} / {lich.capacity}</span>
                    </p>
                  </div>
                </div>
                <button
                  onClick={() => setManifestDepartureId(lich.id)}
                  className="mt-4 flex w-full items-center justify-center rounded-lg bg-blue-50 px-4 py-2.5 text-sm font-semibold text-blue-700 transition hover:bg-blue-100"
                >
                  <svg className="mr-2 h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4" />
                  </svg>
                  Xem Manifest & Điểm danh
                </button>
              </div>
            ))}
          </div>
        )}
      </div>

      <TourManifestModal
        departureId={manifestDepartureId}
        onClose={() => setManifestDepartureId(null)}
      />
    </div>
  );
}
