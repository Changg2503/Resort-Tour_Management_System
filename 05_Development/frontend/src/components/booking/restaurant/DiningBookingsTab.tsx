import { useEffect, useState } from 'react';
import { RefreshCw, UtensilsCrossed } from 'lucide-react';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { Alert, EmptyState, Loading } from '@/components/common/Feedback';
import Pagination from '@/components/common/Pagination';
import { formatDateTime, formatVnd } from '@/lib/format';
import { getErrorMessage } from '@/services/http';
import { restaurantService } from '@/services/restaurantService';
import type { MyDiningOrderResponse, MyDiningReservationResponse, OrderStatus, PageResponse, TableReservationStatus } from '@/types';

type DiningSection = 'RESERVATIONS' | 'ORDERS';

const PAGE_SIZE = 10;

const reservationStatus: Record<TableReservationStatus, { label: string; tone: 'green' | 'blue' | 'slate' | 'red' | 'amber' }> = {
  CONFIRMED: { label: 'Đã xác nhận', tone: 'green' },
  SEATED: { label: 'Đã nhận bàn', tone: 'blue' },
  COMPLETED: { label: 'Hoàn thành', tone: 'slate' },
  CANCELLED: { label: 'Đã hủy', tone: 'red' },
  NO_SHOW: { label: 'Khách không đến', tone: 'amber' },
};

const orderStatus: Record<OrderStatus, { label: string; tone: 'amber' | 'blue' | 'green' | 'red' }> = {
  PENDING: { label: 'Chờ chế biến', tone: 'amber' },
  PREPARING: { label: 'Đang chế biến', tone: 'blue' },
  SERVED: { label: 'Đã phục vụ', tone: 'green' },
  CANCELLED: { label: 'Đã hủy', tone: 'red' },
};

/** @trace UC11, UC12 - Dữ liệu Nhà hàng thật của tài khoản đang đăng nhập. */
export default function DiningBookingsTab() {
  const [section, setSection] = useState<DiningSection>('RESERVATIONS');
  const [reservationPage, setReservationPage] = useState(0);
  const [orderPage, setOrderPage] = useState(0);
  const [reservations, setReservations] = useState<PageResponse<MyDiningReservationResponse> | null>(null);
  const [orders, setOrders] = useState<PageResponse<MyDiningOrderResponse> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    let mounted = true;
    const timer = window.setTimeout(() => {
      setLoading(true);
      setError('');
      Promise.all([
        restaurantService.getMyReservations(reservationPage, PAGE_SIZE),
        restaurantService.getMyDiningOrders(orderPage, PAGE_SIZE),
      ])
        .then(([reservationData, orderData]) => {
          if (!mounted) return;
          setReservations(reservationData);
          setOrders(orderData);
        })
        .catch((err) => mounted && setError(getErrorMessage(err)))
        .finally(() => mounted && setLoading(false));
    });
    return () => {
      mounted = false;
      window.clearTimeout(timer);
    };
  }, [orderPage, refreshKey, reservationPage]);

  const refresh = () => setRefreshKey((current) => current + 1);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex rounded-xl border border-cream-300 bg-white p-1">
          <SectionButton active={section === 'RESERVATIONS'} onClick={() => setSection('RESERVATIONS')}>Đặt bàn</SectionButton>
          <SectionButton active={section === 'ORDERS'} onClick={() => setSection('ORDERS')}>Đơn món</SectionButton>
        </div>
        <Button size="sm" variant="outline" onClick={refresh} loading={loading}>
          <RefreshCw size={15} /> Tải lại
        </Button>
      </div>

      {error && <Alert onClose={() => setError('')}>{error}</Alert>}
      {loading && !reservations && !orders ? <Loading label="Đang tải dịch vụ nhà hàng..." /> : null}

      {section === 'RESERVATIONS' && reservations && (
        <ReservationList page={reservations} onPageChange={setReservationPage} />
      )}
      {section === 'ORDERS' && orders && (
        <OrderList page={orders} onPageChange={setOrderPage} />
      )}
    </div>
  );
}

function SectionButton({ active, onClick, children }: { active: boolean; onClick: () => void; children: string }) {
  return <button type="button" onClick={onClick} className={`rounded-lg px-4 py-2 text-sm font-bold transition ${active ? 'bg-gold-500 text-navy-900' : 'text-ink-500 hover:text-navy-900'}`}>{children}</button>;
}

function ReservationList({ page, onPageChange }: { page: PageResponse<MyDiningReservationResponse>; onPageChange: (page: number) => void }) {
  if (page.empty) return <EmptyState title="Chưa có lượt đặt bàn" description="Các lượt đặt bàn gắn với tài khoản của bạn sẽ hiển thị tại đây." />;
  return <>
    <div className="grid gap-4 lg:grid-cols-2">
      {page.content.map((reservation, index) => {
        const status = reservationStatus[reservation.status];
        return <article key={`${reservation.createdAt ?? reservation.reservationDate}-${index}`} className="rounded-2xl border border-cream-200 bg-white p-5 shadow-sm">
          <div className="flex items-start justify-between gap-3"><div><p className="text-xs font-bold uppercase tracking-wider text-gold-700">Đặt bàn</p><h3 className="mt-1 text-lg font-black text-navy-900">{reservation.zone || 'Nhà hàng Phúc Nguyên'}</h3></div><Badge tone={status.tone}>{status.label}</Badge></div>
          <p className="mt-3 text-sm font-semibold text-ink-700">{reservation.reservationDate} · {reservation.slotStart.slice(0, 5)} – {reservation.slotEnd.slice(0, 5)}</p>
          <p className="mt-1 text-sm text-ink-500">{reservation.tableNumber ? `Bàn ${reservation.tableNumber}` : 'Bàn đang được phân bổ'} · {reservation.partySize} khách</p>
          <p className="mt-3 border-t border-cream-100 pt-3 text-sm text-ink-600">Liên hệ: {reservation.contactName}{reservation.contactPhone ? ` · ${reservation.contactPhone}` : ''}</p>
          {reservation.note && <p className="mt-2 text-sm text-ink-500">Ghi chú: {reservation.note}</p>}
        </article>;
      })}
    </div>
    <Pagination page={page.number} size={page.size} total={page.totalElements} onChange={onPageChange} />
  </>;
}

function OrderList({ page, onPageChange }: { page: PageResponse<MyDiningOrderResponse>; onPageChange: (page: number) => void }) {
  if (page.empty) return <EmptyState title="Chưa có đơn món" description="Đơn dùng tại nhà hàng và dịch vụ tại phòng thuộc tài khoản của bạn sẽ hiển thị tại đây." />;
  return <>
    <div className="space-y-4">
      {page.content.map((order) => {
        const status = orderStatus[order.status];
        const source = order.orderType === 'ROOM_SERVICE'
          ? `Dịch vụ tại phòng${order.roomNumber ? ` · Giao phòng ${order.roomNumber}` : ''}`
          : order.orderType === 'DINE_IN' ? `Dùng tại nhà hàng${order.tableNumber ? ` · Bàn ${order.tableNumber}` : ''}` : 'Đơn món';
        return <article key={order.orderCode} className="rounded-2xl border border-cream-200 bg-white p-5 shadow-sm">
          <div className="flex flex-wrap items-start justify-between gap-3"><div><p className="font-mono text-xs font-bold text-gold-700">{order.orderCode}</p><h3 className="mt-1 flex items-center gap-2 text-lg font-black text-navy-900"><UtensilsCrossed size={18} /> {source}</h3><p className="mt-1 text-sm text-ink-500">Tạo lúc {formatDateTime(order.orderedAt)}</p></div><Badge tone={status.tone}>{status.label}</Badge></div>
          <div className="mt-4 divide-y divide-cream-100 rounded-xl bg-cream-50 px-4">
            {order.items.map((item, index) => <div key={`${item.monAnName}-${index}`} className="flex justify-between gap-4 py-3 text-sm"><div><p className="font-bold text-navy-900">{item.monAnName} <span className="text-ink-500">×{item.quantity}</span></p>{item.note && <p className="mt-1 text-xs text-ink-500">Ghi chú món: {item.note}</p>}</div><p className="shrink-0 font-semibold text-ink-700">{formatVnd(item.lineTotal)}</p></div>)}
          </div>
          {order.note && <p className="mt-3 text-sm text-ink-500">Ghi chú đơn: {order.note}</p>}
          <div className="mt-4 flex justify-end border-t border-cream-100 pt-4 text-base font-black text-gold-700">Tổng tiền: {formatVnd(order.totalAmount)}</div>
        </article>;
      })}
    </div>
    <Pagination page={page.number} size={page.size} total={page.totalElements} onChange={onPageChange} />
  </>;
}
