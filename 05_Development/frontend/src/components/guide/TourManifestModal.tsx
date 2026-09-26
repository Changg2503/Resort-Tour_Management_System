import { useState, useEffect } from 'react';
import type { DatTourResponse, BookingStatus } from '../../types';
import tourGuideService from '../../services/tourGuideService';
import { message } from 'antd';

interface Props {
  departureId: string | null;
  onClose: () => void;
}

export default function TourManifestModal({ departureId, onClose }: Props) {
  const [manifest, setManifest] = useState<DatTourResponse[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (departureId) {
      loadManifest();
    }
  }, [departureId]);

  const loadManifest = async () => {
    try {
      setLoading(true);
      const data = await tourGuideService.getTourManifest(departureId!);
      setManifest(data);
    } catch (err: any) {
      message.error('Lỗi khi lấy danh sách khách: ' + (err.response?.data?.message || err.message));
    } finally {
      setLoading(false);
    }
  };

  const handleUpdateStatus = async (bookingId: string, status: BookingStatus) => {
    try {
      await tourGuideService.guideCapNhatKetQua(bookingId, status);
      message.success('Cập nhật trạng thái thành công!');
      // Update local state without full reload to be snappy
      setManifest((prev) =>
        prev.map((m) => (m.id === bookingId ? { ...m, status } : m))
      );
    } catch (err: any) {
      message.error('Lỗi khi cập nhật trạng thái: ' + (err.response?.data?.message || err.message));
    }
  };

  const handleCompleteTour = async () => {
    try {
      if (!departureId) return;
      await tourGuideService.hoanThanhChuyenDi(departureId);
      message.success('Đã hoàn tất chuyến đi, hệ thống sẽ tự động mời khách đánh giá!');
      onClose(); // Auto close manifest on success
    } catch (err: any) {
      message.error('Lỗi khi hoàn tất chuyến đi: ' + (err.response?.data?.message || err.message));
    }
  };

  if (!departureId) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm">
      <div className="w-full max-w-5xl rounded-xl bg-white p-6 shadow-2xl">
        <div className="mb-4 flex items-center justify-between border-b pb-4">
          <div>
            <h2 className="text-xl font-bold text-gray-800">Danh sách đoàn khách (Manifest)</h2>
            <p className="text-sm text-gray-500">Mã chuyến: {departureId}</p>
          </div>
          <button
            onClick={onClose}
            className="rounded-lg p-2 text-gray-400 hover:bg-gray-100 hover:text-gray-600 transition"
          >
            <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>

        {loading ? (
          <div className="flex h-40 items-center justify-center">
            <div className="h-8 w-8 animate-spin rounded-full border-4 border-blue-600 border-t-transparent"></div>
          </div>
        ) : manifest.length === 0 ? (
          <div className="flex h-40 flex-col items-center justify-center text-gray-500">
            <svg className="mb-2 h-10 w-10 text-gray-300" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M20 12H4M8 16l-4-4 4-4" />
            </svg>
            <p>Không có khách nào trong chuyến đi này.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm text-gray-600">
              <thead className="bg-gray-50 text-xs font-semibold uppercase text-gray-700">
                <tr>
                  <th className="px-4 py-3">Mã Booking</th>
                  <th className="px-4 py-3">Tên Khách</th>
                  <th className="px-4 py-3">SĐT</th>
                  <th className="px-4 py-3">Số người</th>
                  <th className="px-4 py-3">Phòng</th>
                  <th className="px-4 py-3">Trạng thái</th>
                  <th className="px-4 py-3">Bảo hiểm</th>
                  <th className="px-4 py-3">Ghi chú</th>
                  <th className="px-4 py-3 text-center">Điểm danh</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-200 bg-white">
                {manifest.map((item) => (
                  <tr key={item.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-medium text-gray-900">{item.bookingCode}</td>
                    <td className="px-4 py-3">{item.contactName}</td>
                    <td className="px-4 py-3">{item.contactPhone}</td>
                    <td className="px-4 py-3">{item.numParticipants}</td>
                    <td className="px-4 py-3">{item.roomNumber || '-'}</td>
                    <td className="px-4 py-3 text-xs font-semibold">
                      <span className={`px-2 py-1 rounded-full ${
                        item.status === 'COMPLETED' ? 'bg-green-100 text-green-700' : 
                        item.status === 'NO_SHOW' ? 'bg-red-100 text-red-700' : 'bg-blue-100 text-blue-700'
                      }`}>
                        {item.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 max-w-[150px] truncate" title={item.insuranceInfo}>
                      {item.insuranceInfo || '-'}
                    </td>
                    <td className="px-4 py-3 max-w-[150px] truncate" title={item.specialRequests}>
                      {item.specialRequests || '-'}
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex justify-center gap-2">
                        <button
                          onClick={() => handleUpdateStatus(item.id, 'COMPLETED')}
                          className={`rounded px-3 py-1 text-xs font-medium transition ${
                            item.status === 'COMPLETED'
                              ? 'bg-green-100 text-green-700 ring-1 ring-green-600'
                              : 'bg-gray-100 text-gray-600 hover:bg-green-50 hover:text-green-600'
                          }`}
                        >
                          Có mặt
                        </button>
                        <button
                          onClick={() => handleUpdateStatus(item.id, 'NO_SHOW')}
                          className={`rounded px-3 py-1 text-xs font-medium transition ${
                            item.status === 'NO_SHOW'
                              ? 'bg-red-100 text-red-700 ring-1 ring-red-600'
                              : 'bg-gray-100 text-gray-600 hover:bg-red-50 hover:text-red-600'
                          }`}
                        >
                          Vắng mặt
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <div className="mt-6 flex justify-end gap-3 border-t pt-4">
          <button
            onClick={onClose}
            className="rounded-lg bg-gray-100 px-5 py-2 text-sm font-medium text-gray-600 transition hover:bg-gray-200"
          >
            Đóng Manifest
          </button>
          <button
            onClick={handleCompleteTour}
            className="rounded-lg bg-blue-600 px-5 py-2 text-sm font-medium text-white transition hover:bg-blue-700"
          >
            Đánh dấu hoàn tất tour
          </button>
        </div>
      </div>
    </div>
  );
}
