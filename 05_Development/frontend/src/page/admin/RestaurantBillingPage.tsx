import { useCallback, useEffect, useMemo, useState } from 'react';
import Badge from '../../components/ui/Badge';
import Button from '../../components/ui/Button';
import { Alert, EmptyState, Loading } from '../../components/ui/Feedback';
import { formatDateTime, formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { DonMonResponse } from '../../types';

function locationLabel(order: DonMonResponse) {
  if (order.orderType === 'ROOM_SERVICE') {
    return order.roomNumber ? `Phong ${order.roomNumber}` : order.bookingCode ? `Booking ${order.bookingCode}` : 'Room Service';
  }
  return order.tableNumber ? `Ban ${order.tableNumber}` : 'Dine-in';
}

export default function RestaurantBillingPage() {
  const [orders, setOrders] = useState<DonMonResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [chargingId, setChargingId] = useState('');
  const [error, setError] = useState('');

  const pendingTotal = useMemo(
    () => orders.filter((order) => !order.folioCharged).reduce((sum, order) => sum + order.totalAmount, 0),
    [orders]
  );

  const loadOrders = useCallback(async (silent = false) => {
    if (silent) setRefreshing(true);
    setError('');
    try {
      setOrders(await restaurantService.getKitchenOrders('SERVED'));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadOrders();
    }, 0);
    return () => window.clearTimeout(timer);
  }, [loadOrders]);

  const chargeToRoom = async (orderId: string) => {
    setChargingId(orderId);
    setError('');
    try {
      await restaurantService.chargeOrderToRoom(orderId);
      await loadOrders();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setChargingId('');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Restaurant POS</p>
          <h1 className="text-2xl font-black text-navy-900">Restaurant Billing</h1>
          <p className="mt-1 text-sm text-ink-500">
            Don da phuc vu cho Charge to Room hoac theo doi thanh toan truc tiep.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <div className="rounded-2xl bg-white px-4 py-3 shadow-soft ring-1 ring-cream-200">
            <p className="text-[11px] font-bold uppercase tracking-wider text-ink-400">Chua post folio</p>
            <p className="text-lg font-black text-gold-700">{formatVnd(pendingTotal)}</p>
          </div>
          <Button variant="dark" loading={refreshing} onClick={() => loadOrders(true)}>
            Refresh
          </Button>
        </div>
      </div>

      {error && <Alert onClose={() => setError('')}>{error}</Alert>}

      {loading ? (
        <Loading label="Dang tai don can thanh toan..." />
      ) : orders.length === 0 ? (
        <EmptyState title="Chua co don da phuc vu" description="Don SERVED se xuat hien tai day de xu ly billing." />
      ) : (
        <div className="grid gap-5 xl:grid-cols-2">
          {orders.map((order) => (
            <article key={order.id} className="rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                <div>
                  <p className="font-mono text-xs font-bold text-gold-700">{order.orderCode}</p>
                  <h2 className="mt-1 text-lg font-black text-navy-900">{locationLabel(order)}</h2>
                  <p className="mt-1 text-xs font-semibold text-ink-400">
                    {order.orderType} - {formatDateTime(order.orderedAt)}
                  </p>
                </div>
                <div className="text-left sm:text-right">
                  <Badge tone={order.folioCharged ? 'green' : 'amber'}>
                    {order.folioCharged ? 'Da tinh vao phong' : 'Cho thanh toan'}
                  </Badge>
                  <p className="mt-2 text-xl font-black text-gold-700">{formatVnd(order.totalAmount)}</p>
                </div>
              </div>

              <div className="mt-4 divide-y divide-cream-200 rounded-xl border border-cream-200">
                {order.items.map((item) => (
                  <div key={item.id} className="grid gap-2 p-3 text-sm sm:grid-cols-[1fr_auto_auto]">
                    <div>
                      <p className="font-bold text-navy-900">{item.monAnName}</p>
                      {item.note && <p className="mt-1 text-xs text-ink-500">{item.note}</p>}
                    </div>
                    <span className="font-semibold text-ink-500">x{item.quantity}</span>
                    <span className="font-black text-navy-900">{formatVnd(item.lineTotal)}</span>
                  </div>
                ))}
              </div>

              <div className="mt-4 flex flex-wrap gap-2">
                {order.orderType === 'ROOM_SERVICE' && order.chargeToRoom ? (
                  order.folioCharged ? (
                    <Badge tone="green">Charge to Room done</Badge>
                  ) : (
                    <Button size="sm" loading={chargingId === order.id} onClick={() => chargeToRoom(order.id)}>
                      Charge to Room
                    </Button>
                  )
                ) : (
                  <Button size="sm" variant="outline" disabled>
                    Pay Now chua tich hop
                  </Button>
                )}
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}
