import { BrowserRouter, Route, Routes } from 'react-router-dom';
import PublicLayout from './components/layout/PublicLayout';
import RequireAuth from './components/RequireAuth';

import Home from './page/Home';
import Profile from './page/Profile';
import Forbidden from './page/Forbidden';
import NotFound from './page/NotFound';
import Login from './page/auth/Login';
import Register from './page/auth/Register';
import PATH from './configs/path';

/*
 * Phạm vi giai đoạn 1: Login / Logout, Home page, Register, Edit profile.
 * Các route còn lại (Rooms, RoomDetail, MyBookings, AboutMe, khu /admin)
 * sẽ được bổ sung khi chuyển tiếp các module tương ứng.
 */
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

          {/* Không có quyền truy cập */}
          <Route path={PATH.FORBIDDEN} element={<Forbidden />} />

          {/* Cần đăng nhập */}
          <Route element={<RequireAuth />}>
            <Route path={PATH.PROFILE} element={<Profile />} />
          </Route>

          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
