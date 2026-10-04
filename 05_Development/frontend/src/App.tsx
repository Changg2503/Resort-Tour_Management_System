import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import PublicLayout from './components/layout/PublicLayout';
import AdminLayout from './components/layout/AdminLayout';
import RequireAuth from '@/components/auth/RequireAuth';

import Home from './page/Home';
import Rooms from './page/Rooms';
import RoomDetail from './page/RoomDetail';
import Tours from './page/Tours';
import TourDetail from './page/TourDetail';
import Profile from './page/Profile';
import Forbidden from './page/Forbidden';
import NotFound from './page/NotFound';
import Login from './page/auth/Login';
import Register from './page/auth/Register';
import RestaurantMenuPage from './page/RestaurantMenuPage';
import RestaurantReservationPage from './page/RestaurantReservationPage';

import Dashboard from './page/admin/Dashboard';
import HangPhongPage from './page/admin/HangPhongPage';
import PhongPage from './page/admin/PhongPage';
import TaiKhoanPage from './page/admin/TaiKhoanPage';
import DatPhongPage from './page/admin/DatPhongPage';
import DatPhongTaiQuayPage from './page/admin/DatPhongTaiQuayPage';
import FolioPage from './page/admin/FolioPage';
import YeuCauDuLieuPage from './page/admin/YeuCauDuLieuPage';
import KitchenDashboard from './page/admin/KitchenDashboard';
import ReservationBoard from './page/admin/ReservationBoard';
import RestaurantBillingPage from './page/admin/RestaurantBillingPage';
import TourPage from './page/admin/TourPage';
import TourBookingPage from './page/admin/TourBookingPage';
import TourReviewPage from './page/admin/TourReviewPage';
import MyAssignedTours from './page/guide/MyAssignedTours';
import MyBookings from './page/MyBookings';
import AboutMe from './page/AboutMe';
import PATH from './configs/path';

const adminChildPath = (path: string) => path.replace(`${PATH.ADMIN}/`, '');

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* --------- Trang không có header/footer --------- */}
        <Route path={PATH.LOGIN} element={<Login />} />
        <Route path={PATH.REGISTER} element={<Register />} />

        {/* --------------- Trang khách -------------------- */}
        <Route element={<PublicLayout />}>
          <Route index element={<Home />} />
          <Route path={PATH.ROOMS} element={<Rooms />} />
          <Route path={PATH.ROOM_DETAIL} element={<RoomDetail />} />
          <Route path={PATH.TOURS} element={<Tours />} />
          <Route path={PATH.TOUR_DETAIL} element={<TourDetail />} />
          <Route path={PATH.ABOUT_ME} element={<AboutMe />} />
          <Route path={PATH.RESTAURANT_MENU} element={<RestaurantMenuPage />} />

          {/* Không có quyền truy cập */}
          <Route path={PATH.FORBIDDEN} element={<Forbidden />} />

          {/* Cần đăng nhập */}
          <Route element={<RequireAuth />}>
            <Route path={PATH.PROFILE} element={<Profile />} />
            <Route path={PATH.MY_BOOKINGS} element={<MyBookings />} />
            <Route path={PATH.RESTAURANT_RESERVATION} element={<RestaurantReservationPage />} />
          </Route>

          {/* Dành riêng cho Hướng dẫn viên */}
          <Route element={<RequireAuth roles={['TOUR_GUIDE']} />}>
            <Route path={PATH.GUIDE_MY_TOURS} element={<MyAssignedTours />} />
          </Route>

          <Route path="*" element={<NotFound />} />
        </Route>

        {/* --------------- Khu quản trị ------------------- */}
        <Route element={<RequireAuth roles={['RECEPTIONIST', 'FNB_STAFF', 'TOUR_GUIDE', 'MANAGER', 'ADMIN']} />}>
          <Route path={PATH.ADMIN} element={<AdminLayout />}>
            <Route index element={<Dashboard />} />
            <Route path={adminChildPath(PATH.ADMIN_KITCHEN)} element={<KitchenDashboard />} />
            <Route path={adminChildPath(PATH.ADMIN_TABLE_RESERVATIONS)} element={<ReservationBoard />} />
            <Route path={adminChildPath(PATH.ADMIN_RESTAURANT_BILLING)} element={<RestaurantBillingPage />} />
            <Route path={adminChildPath(PATH.ADMIN_ROOM_TYPES)} element={<HangPhongPage />} />
            <Route path={adminChildPath(PATH.ADMIN_ROOMS)} element={<PhongPage />} />
            <Route path={adminChildPath(PATH.ADMIN_RESERVATIONS)} element={<DatPhongPage />} />
            <Route path={adminChildPath(PATH.ADMIN_WALK_IN_BOOKING)} element={<DatPhongTaiQuayPage />} />
            <Route path={adminChildPath(PATH.ADMIN_FOLIO)} element={<FolioPage />} />
            <Route path={adminChildPath(PATH.ADMIN_DATA_REQUESTS)} element={<YeuCauDuLieuPage />} />
            <Route path={adminChildPath(PATH.ADMIN_ACCOUNTS)} element={<TaiKhoanPage />} />
            <Route path={adminChildPath(PATH.ADMIN_TOURS)} element={<TourPage />} />
            <Route path={adminChildPath(PATH.ADMIN_TOUR_BOOKINGS)} element={<TourBookingPage />} />
            <Route path={adminChildPath(PATH.ADMIN_TOUR_REVIEWS)} element={<TourReviewPage />} />
            <Route path="*" element={<Navigate to={PATH.ADMIN} replace />} />
          </Route>
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
