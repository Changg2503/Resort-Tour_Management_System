import { useEffect } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import Header from './Header';
import Footer from './Footer';
import PendingPaymentBanner from '../payment/PendingPaymentBanner';
import PATH from '../../configs/path';

export default function PublicLayout() {
  const location = useLocation();
  const isHome = location.pathname === PATH.HOME;

  useEffect(() => {
    if (!location.hash) {
      window.scrollTo({ top: 0 });
      return;
    }

    const targetId = location.hash.slice(1);
    window.setTimeout(() => {
      document.getElementById(targetId)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }, 0);
  }, [location.pathname, location.hash]);

  return (
    <div className="site-public flex min-h-screen flex-col">
      <Header />
      {/* Trang chủ: header nằm đè lên hero. Trang khác: chừa khoảng trống bằng chiều cao header */}
      {!isHome && <div className="h-16 shrink-0 lg:h-29" aria-hidden="true" />}
      <main className="flex-1">
        <Outlet />
      </main>
      <Footer />
      {/* Nhắc & mở lại đơn đang chờ thanh toán (khách lỡ đóng modal / tab) */}
      <PendingPaymentBanner />
    </div>
  );
}
