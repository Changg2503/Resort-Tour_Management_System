import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import PublicLayout from './components/layout/PublicLayout';
import AdminLayout from './components/layout/AdminLayout';
import RequireAuth from '@/components/auth/RequireAuth';

import Home from './page/Home';
import Rooms from './page/Rooms';
import RoomDetail from './page/RoomDetail';
import BookingPayment from './page/BookingPayment';
import Tours from './page/Tours';
import TourDetail from './page/TourDetail';
import Profile from './page/Profile';
import ChangePassword from './page/ChangePassword';
import Forbidden from './page/Forbidden';
import NotFound from './page/NotFound';
import Login from './page/auth/Login';
import Register from './page/auth/Register';
import VerifyEmail from './page/auth/VerifyEmail';
import ForgotPassword from './page/auth/ForgotPassword';
import RestaurantLandingPage from './page/RestaurantLandingPage';
import RestaurantMenuPage from './page/RestaurantMenuPage';
import RestaurantReservationPage from './page/RestaurantReservationPage';

import AdminHome from './page/admin/AdminHome';
import HangPhongPage from './page/admin/HangPhongPage';
import PhongPage from './page/admin/PhongPage';
import TaiKhoanPage from './page/admin/TaiKhoanPage';
import DatPhongPage from './page/admin/DatPhongPage';
import DatPhongTaiQuayPage from './page/admin/DatPhongTaiQuayPage';
import CheckInBookingOnlinePage from './page/admin/CheckInBookingOnlinePage';
import KhaiBaoLuuTruPage from './page/admin/KhaiBaoLuuTruPage';
import FolioPage from './page/admin/FolioPage';
import YeuCauDuLieuPage from './page/admin/YeuCauDuLieuPage';import KitchenDashboard from './page/admin/KitchenDashboard';
import ReservationBoard from './page/admin/ReservationBoard';
import RestaurantBillingPage from './page/admin/RestaurantBillingPage';
import RestaurantManagementPage from './page/admin/RestaurantManagementPage';
import TourPage from './page/admin/TourPage';
import TourBookingPage from './page/admin/TourBookingPage';
import TourReviewPage from './page/admin/TourReviewPage';
import MyAssignedTours from './page/guide/MyAssignedTours';
import MyBookings from './page/MyBookings';
import BookingLookup from './page/BookingLookup';
import AboutMe from './page/AboutMe';
import TermsOfUse from './page/TermsOfUse';
import PrivacyPolicy from './page/PrivacyPolicy';
import PATH from './configs/path';

const adminChildPath = (path: string) => path.replace(`${PATH.ADMIN}/`, '');

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* --------- Trang không có header/footer --------- */}
        <Route path={PATH.LOGIN} element={<Login />} />
        <Route path={PATH.REGISTER} element={<Register />} />
        <Route path={PATH.VERIFY_EMAIL} element={<VerifyEmail />} />
        <Route path={PATH.FORGOT_PASSWORD} element={<ForgotPassword />} />
        {/* UC03: đổi mật khẩu (bắt buộc khi đang dùng mật khẩu tạm) */}
        <Route element={<RequireAuth />}>
          <Route path={PATH.CHANGE_PASSWORD} element={<ChangePassword />} />
        </Route>

        {/* --------------- Trang khách -------------------- */}
        <Route element={<PublicLayout />}>
          <Route index element={<Home />} />
          <Route path={PATH.ROOMS} element={<Rooms />} />
          <Route path={PATH.ROOM_DETAIL} element={<RoomDetail />} />
          <Route path={PATH.BOOKING_PAYMENT} element={<BookingPayment />} />
          <Route path="/checkout" element={<Navigate to={PATH.BOOKING_PAYMENT} replace />} />
          <Route path={PATH.TOURS} element={<Tours />} />
          <Route path={PATH.TOUR_DETAIL} element={<TourDetail />} />
          <Route path={PATH.ABOUT_ME} element={<AboutMe />} />
          <Route path={PATH.TERMS_OF_USE} element={<TermsOfUse />} />
          <Route path={PATH.PRIVACY_POLICY} element={<PrivacyPolicy />} />
          <Route path={PATH.RESTAURANT} element={<RestaurantLandingPage />} />
          <Route path={PATH.RESTAURANT_MENU} element={<RestaurantMenuPage />} />
          <Route path={PATH.RESTAURANT_RESERVATION} element={<RestaurantReservationPage />} />
          {/* PAY-10: tra cứu đơn không cần đăng nhập (mã đơn + email) */}
          <Route path={PATH.BOOKING_LOOKUP} element={<BookingLookup />} />

          {/* Không có quyền truy cập */}
          <Route path={PATH.FORBIDDEN} element={<Forbidden />} />

          {/* Cần đăng nhập */}
          <Route element={<RequireAuth />}>
            <Route path={PATH.PROFILE} element={<Profile />} />
            <Route path={PATH.MY_BOOKINGS} element={<MyBookings />} />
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
            <Route index element={<AdminHome />} />
            <Route path={adminChildPath(PATH.ADMIN_KITCHEN)} element={<KitchenDashboard />} />
            <Route path={adminChildPath(PATH.ADMIN_TABLE_RESERVATIONS)} element={<ReservationBoard />} />
            <Route path={adminChildPath(PATH.ADMIN_RESTAURANT_BILLING)} element={<RestaurantBillingPage />} />

            <Route element={<RequireAuth roles={['ADMIN', 'MANAGER']} />}>
              <Route path={adminChildPath(PATH.ADMIN_RESTAURANT)} element={<RestaurantManagementPage />} />
            </Route>

            <Route path={adminChildPath(PATH.ADMIN_ROOM_TYPES)} element={<HangPhongPage />} />
            <Route path={adminChildPath(PATH.ADMIN_ROOMS)} element={<PhongPage />} />
            <Route path={adminChildPath(PATH.ADMIN_RESERVATIONS)} element={<DatPhongPage />} />
            <Route path={adminChildPath(PATH.ADMIN_WALK_IN_BOOKING)} element={<DatPhongTaiQuayPage />} />
            <Route path={adminChildPath(PATH.ADMIN_CHECK_IN_ONLINE)} element={<CheckInBookingOnlinePage />} />
            <Route path={adminChildPath(PATH.ADMIN_FOLIO)} element={<FolioPage />} />
            {/* Khai báo lưu trú (Luật Cư trú Đ.30) — khớp @PreAuthorize KhaiBaoLuuTruController */}
            <Route element={<RequireAuth roles={['RECEPTIONIST', 'MANAGER', 'ADMIN']} />}>
              <Route path={adminChildPath(PATH.ADMIN_RESIDENCE_DECLARATION)} element={<KhaiBaoLuuTruPage />} />
            </Route>
            {/* Xóa dữ liệu cá nhân: tab hàng chờ cho lễ tân trở lên, tab yêu cầu UC05 chỉ MANAGER/ADMIN (ẩn trong trang) */}
            <Route element={<RequireAuth roles={['RECEPTIONIST', 'MANAGER', 'ADMIN']} />}>
              <Route path={adminChildPath(PATH.ADMIN_DATA_REQUESTS)} element={<YeuCauDuLieuPage />} />
            </Route>

            {/* UC03: quản lý tài khoản nhân viên — chỉ ADMIN, MANAGER (khớp @PreAuthorize backend) */}
            <Route element={<RequireAuth roles={['ADMIN', 'MANAGER']} />}>
              <Route path={adminChildPath(PATH.ADMIN_ACCOUNTS)} element={<TaiKhoanPage />} />
            </Route>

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
