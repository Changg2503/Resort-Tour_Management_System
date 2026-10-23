import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { BedDouble, Compass, Utensils, ChevronLeft, ChevronRight } from 'lucide-react';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import { toast } from 'sonner';
import { datPhongService, tourService } from '../services';
import { getErrorMessage } from '../services/http';
import { restaurantService } from '@/services/restaurantService';
import { useNavigate } from 'react-router-dom';
import type { DatPhongResponse, DatTourResponse } from '../types';
import BookingDetailModal from '../components/booking/accommodation/BookingDetailModal';
import PaymentModal from '../components/payment/PaymentModal';
import AccommodationBookingCard from '../components/booking/accommodation/AccommodationBookingCard';
import TourBookingsTab from '../components/booking/tour/TourBookingsTab';
import DiningBookingsTab from '../components/booking/restaurant/DiningBookingsTab';
import { RESORT_NAME } from '@/constants/system.constant';

type ServiceTab = 'ROOMS' | 'TOURS' | 'DINING';

export const MyBookings: React.FC = () => {
  // ?tab=tour — link mời đánh giá sau khi tour hoàn thành (UC18-EX2) mở thẳng tab Tour
  const [searchParams] = useSearchParams();
  const initialTab = searchParams.get('tab')?.toUpperCase();
  const [activeTab, setActiveTab] = useState<ServiceTab>(
    initialTab === 'TOUR' || initialTab === 'TOURS' ? 'TOURS' : initialTab === 'DINING' ? 'DINING' : 'ROOMS'
  );
  const [roomBookings, setRoomBookings] = useState<DatPhongResponse[]>([]);
  const [tourBookings, setTourBookings] = useState<DatTourResponse[]>([]);
  const [diningServiceCount, setDiningServiceCount] = useState<number | null>(null);
  const [loading, setLoading] = useState<boolean>(true);

  // Pagination state
  const [currentPage, setCurrentPage] = useState<number>(1);
  const pageSize = 4; // 2 booking/hàng, 2 hàng = 4 booking/trang

  // Modals & Request state
  const [detailBooking, setDetailBooking] = useState<DatPhongResponse | null>(null);
  const [payingBooking, setPayingBooking] = useState<DatPhongResponse | null>(null);
  const navigate = useNavigate();

  const fetchMyBookings = async () => {
    try {
      setLoading(true);
      const res = await datPhongService.layDanhSachCuaToi();
      setRoomBookings(res);
    } catch (err: unknown) {
      toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const fetchMyTourBookings = async () => {
    try {
      setLoading(true);
      const res = await tourService.getBookingCuaToi();
      setTourBookings(res);
    } catch (err: unknown) {
      toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  /** @trace UC11, UC12 - Chỉ lấy tổng phân trang, không tải toàn bộ lịch sử để đếm badge. */
  const fetchDiningServiceCount = async () => {
    try {
      const [reservations, orders] = await Promise.all([
        restaurantService.getMyReservations(0, 1),
        restaurantService.getMyDiningOrders(0, 1),
      ]);
      setDiningServiceCount(reservations.totalElements + orders.totalElements);
    } catch (err: unknown) {
      setDiningServiceCount(null);
      toast.error(getErrorMessage(err));
    }
  };

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    fetchMyBookings();
    fetchMyTourBookings();
    fetchDiningServiceCount();
  }, []);

  /** UC05: yêu cầu xóa dữ liệu chuyển sang trang Hồ sơ (PrivacySection — xác nhận mật khẩu, lịch sử yêu cầu). */
  const handleRequestErasure = () => {
    navigate('/profile#quyen-rieng-tu');
  };

  // Pagination logic
  const totalPages = Math.ceil(roomBookings.length / pageSize) || 1;
  const paginatedBookings = roomBookings.slice((currentPage - 1) * pageSize, currentPage * pageSize);

  return (
    <div className="container-page py-10 min-h-screen">
      {/* Page Title */}
      <div className="mb-8">
        <h1 className="text-3xl font-black text-navy-900 sm:text-4xl">Dịch vụ đã đặt của tôi</h1>
        <p className="mt-2 text-sm text-ink-600">
          Theo dõi và quản trị toàn bộ lịch trình chuyến đi (Chỗ ở, Tour trải nghiệm, Đặt bàn nhà hàng).
        </p>
      </div>

      {/* Service Tabs */}
      <div className="flex border-b border-cream-300 gap-2 overflow-x-auto mb-8">
        <button
          type="button"
          onClick={() => {
            setActiveTab('ROOMS');
            setCurrentPage(1);
          }}
          className={`flex items-center gap-2 px-5 py-3 text-sm font-bold border-b-2 transition-colors cursor-pointer ${activeTab === 'ROOMS'
            ? 'border-gold-500 text-gold-700 bg-gold-50/50 rounded-t-xl'
            : 'border-transparent text-ink-400 hover:text-navy-900'
            }`}
        >
          <BedDouble size={18} /> Chỗ ở (Phòng nghỉ)
          {roomBookings.length > 0 && (
            <span className="ml-1 rounded-full bg-gold-200 px-2 py-0.5 text-xs text-gold-800">
              {roomBookings.length}
            </span>
          )}
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('TOURS')}
          className={`flex items-center gap-2 px-5 py-3 text-sm font-bold border-b-2 transition-colors cursor-pointer ${activeTab === 'TOURS'
            ? 'border-gold-500 text-gold-700 bg-gold-50/50 rounded-t-xl'
            : 'border-transparent text-ink-400 hover:text-navy-900'
            }`}
        >
          <Compass size={18} /> Tour du lịch
          {tourBookings.length > 0 && (
            <span className="ml-1 rounded-full bg-gold-200 px-2 py-0.5 text-xs text-gold-800">
              {tourBookings.length}
            </span>
          )}
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('DINING')}
          className={`flex items-center gap-2 px-5 py-3 text-sm font-bold border-b-2 transition-colors cursor-pointer ${activeTab === 'DINING'
            ? 'border-gold-500 text-gold-700 bg-gold-50/50 rounded-t-xl'
            : 'border-transparent text-ink-400 hover:text-navy-900'
            }`}
        >
          <Utensils size={18} /> Ẩm thực & Nhà hàng
          {diningServiceCount !== null && diningServiceCount > 0 && (
            <span className="ml-1 rounded-full bg-gold-200 px-2 py-0.5 text-xs text-gold-800">
              {diningServiceCount}
            </span>
          )}
        </button>
      </div>

      {/* Tab 1: ROOMS */}
      {activeTab === 'ROOMS' && (
        <div className="space-y-6">
          {loading ? (
            <Loading label="Đang tải danh sách phòng nghỉ đã đặt…" />
          ) : roomBookings.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-cream-300 bg-white p-12 text-center">
              <BedDouble size={48} className="mx-auto text-ink-300 mb-3" />
              <h3 className="text-lg font-bold text-navy-900">Bạn chưa có đơn đặt phòng nào</h3>
              <p className="text-sm text-ink-400 mt-1 max-w-md mx-auto">
                Khám phá danh sách các hạng phòng cao cấp 5 sao tại {RESORT_NAME} và đặt phòng ngay hôm nay.
              </p>
            </div>
          ) : (
            <>
              {/* 2 Booking / hàng */}
              <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                {paginatedBookings.map((booking) => (
                  <AccommodationBookingCard
                    key={booking.id}
                    booking={booking}
                    isRequestedErasure={false}
                    isRequestingErasure={false}
                    onOpenDetail={(b) => setDetailBooking(b)}
                    onPay={(b) => setPayingBooking(b)}
                    onRequestErasure={handleRequestErasure}
                  />
                ))}
              </div>

              {/* Pagination Controls */}
              {totalPages > 1 && (
                <div className="flex justify-center items-center gap-3 pt-6">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={currentPage === 1}
                    onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
                    className="flex items-center gap-1"
                  >
                    <ChevronLeft size={16} /> Trang trước
                  </Button>
                  <span className="text-sm font-semibold text-gray-700">
                    Trang {currentPage} / {totalPages}
                  </span>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={currentPage === totalPages}
                    onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
                    className="flex items-center gap-1"
                  >
                    Trang sau <ChevronRight size={16} />
                  </Button>
                </div>
              )}
            </>
          )}
        </div>
      )}

      {/* Tab 2: TOURS */}
      {activeTab === 'TOURS' && <TourBookingsTab />}

      {/* Tab 3: DINING */}
      {activeTab === 'DINING' && <DiningBookingsTab />}

      {/* Modals */}
      {detailBooking && (
        <BookingDetailModal booking={detailBooking} onClose={() => setDetailBooking(null)} />
      )}

      {payingBooking && (
        <PaymentModal
          loai="DAT_PHONG"
          doiTuongId={payingBooking.id}
          bookingCode={payingBooking.bookingCode}
          onClose={() => setPayingBooking(null)}
          onFinished={fetchMyBookings}
        />
      )}
    </div>
  );
};

export default MyBookings;
