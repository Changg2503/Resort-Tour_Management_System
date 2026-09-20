import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import PublicLayout from './components/layout/PublicLayout';
import AdminLayout from './components/layout/AdminLayout';
import RequireAuth from './components/RequireAuth';

import Home from './page/Home';
import Rooms from './page/Rooms';
import RoomDetail from './page/RoomDetail';
import Profile from './page/Profile';
import Forbidden from './page/Forbidden';
import NotFound from './page/NotFound';
import Login from './page/auth/Login';
import Register from './page/auth/Register';
import Tours from './page/tour/Tours';
import TourDetail from './page/tour/TourDetail';

import Dashboard from './page/admin/Dashboard';
import HangPhongPage from './page/admin/HangPhongPage';
import PhongPage from './page/admin/PhongPage';
import TaiKhoanPage from './page/admin/TaiKhoanPage';
import GuideManifest from './page/admin/GuideManifest';
import AdminTourReviews from './page/admin/AdminTourReviews';

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          {/* --------- Trang không có header/footer --------- */}
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />

          {/* --------------- Trang khách -------------------- */}
          <Route element={<PublicLayout />}>
            <Route index element={<Home />} />
            <Route path="/rooms" element={<Rooms />} />
            <Route path="/rooms/:id" element={<RoomDetail />} />
            <Route path="/tours" element={<Tours />} />
            <Route path="/tours/:id" element={<TourDetail />} />
            <Route path="/403" element={<Forbidden />} />

            {/* Cần đăng nhập */}
            <Route element={<RequireAuth />}>
              <Route path="/profile" element={<Profile />} />
            </Route>

            <Route path="*" element={<NotFound />} />
          </Route>

          {/* --------------- Khu quản trị ------------------- */}
          <Route element={<RequireAuth roles={['RECEPTIONIST', 'MANAGER', 'ADMIN', 'TOUR_GUIDE']} />}>
            <Route path="/admin" element={<AdminLayout />}>
              <Route index element={<Dashboard />} />
              <Route path="hang-phong" element={<HangPhongPage />} />
              <Route path="phong" element={<PhongPage />} />
              <Route path="tai-khoan" element={<TaiKhoanPage />} />
              <Route path="guide-manifest" element={<GuideManifest />} />
              <Route path="tour-reviews" element={<AdminTourReviews />} />
              <Route path="*" element={<Navigate to="/admin" replace />} />
            </Route>
          </Route>
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
