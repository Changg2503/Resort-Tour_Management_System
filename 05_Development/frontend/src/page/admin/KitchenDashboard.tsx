import { useEffect, useMemo, useState } from 'react';
import Badge from '../../components/ui/Badge';
import Button from '../../components/ui/Button';
import { Alert, Loading } from '../../components/ui/Feedback';
import { formatDateTime, formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { DonMonResponse, OrderStatus } from '../../types';

const STATUS_OPTIONS: Array<{ value: '' | OrderStatus; label: string }> = [
  { value: '', label: 'Tat ca' },
  { value: 'PENDING', label: 'Pending' },
  { value: 'PREPARING', label: 'Cooking' },
  { value: 'SERVED', label: 'Delivered' },
  { value: 'CANCELLED', label: 'Cancelled' },
];

const STATUS_LABEL: Record<OrderStatus, { text: string; tone: 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue' }> = {
  PENDING: { text: 'Pending', tone: 'amber' },
  PREPARING: { text: 'Cooking', tone: 'blue' },
  SERVED: { text: 'Delivered', tone: 'green' },
  CANCELLED: { text: 'Cancelled', tone: 'red' },
};

function locationLabel(order: DonMonResponse) {
  if (order.orderType === 'ROOM_SERVICE') {
    return order.roomNumber ? `Room ${order.roomNumber}` : order.bookingCode ? `Booking ${order.bookingCode}` : 'Room Service';
  }
  if (order.orderType === 'DINE_IN') {
    return order.tableNumber ? `Table ${order.tableNumber}` : 'Dine-in';
  }
  return order.orderType;
}

export default function KitchenDashboard() {
  const [orders, setOrders] = useState<DonMonResponse[]>([]);
  const [status, setStatus] = useState<'' | OrderStatus>('');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [updatingId, setUpdatingId] = useState('');
  const [chargingId, setChargingId] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    restaurantService
      .getKitchenOrders(status || undefined)
      .then((data) => active && setOrders(data))
      .catch((err) => active && setError(getErrorMessage(err)))
      .finally(() => active && setLoading(false));
    return () => {
      active = false;
    };
  }, [status]);

  const grouped = useMemo(() => {
    const result: Record<OrderStatus, DonMonResponse[]> = {
      PENDING: [],
      PREPARING: [],
      SERVED: [],
      CANCELLED: [],
    };
    orders.forEach((order) => result[order.status].push(order));
    return result;
  }, [orders]);

  const refresh = async () => {
    setRefreshing(true);
    setError('');
    try {
      setOrders(await restaurantService.getKitchenOrders(status || undefined));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setRefreshing(false);
    }
  };

  const updateStatus = async (id: string, nextStatus: OrderStatus) => {
    setUpdatingId(id);
    setError('');
    try {
      await restaurantService.updateOrderStatus(id, nextStatus);
      setOrders(await restaurantService.getKitchenOrders(status || undefined));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setUpdatingId('');
    }
  };

  const chargeToRoom = async (id: string) => {
    setChargingId(id);
    setError('');
    try {
      await restaurantService.chargeOrderToRoom(id);
      setOrders(await restaurantService.getKitchenOrders(status || undefined));
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setChargingId('');
    }
  };

  const visibleGroups = status ? [status] : (['PENDING', 'PREPARING', 'SERVED', 'CANCELLED'] as OrderStatus[]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Restaurant POS</p>
          <h1 className="text-2xl font-black text-navy-900">Kitchen Dashboard</h1>
          <p className="mt-1 text-sm text-ink-500">Theo doi KOT va cap nhat trang thai don mon.</p>
        </div>
        <div className="flex flex-col gap-3 sm:flex-row">
          <select
            value={status}
            onChange={(event) => setStatus(event.target.value as '' | OrderStatus)}
            className="rounded-xl border border-cream-300 bg-white px-4 py-2.5 text-sm font-semibold text-navy-900 focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15"
          >
            {STATUS_OPTIONS.map((option) => (
              <option key={option.value || 'ALL'} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
          <Button variant="dark" loading={refreshing} onClick={refresh}>
            Refresh
          </Button>
        </div>
      </div>

      {error && <Alert onClose={() => setError('')}>{error}</Alert>}

      {loading ? (
        <Loading label="Dang tai Kitchen Dashboard..." />
      ) : (
        <div className="grid gap-5 xl:grid-cols-2">
          {visibleGroups.map((group) => (
            <section key={group} className="rounded-xl bg-white p-4 shadow-soft">
              <div className="mb-4 flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Badge tone={STATUS_LABEL[group].tone}>{STATUS_LABEL[group].text}</Badge>
                  <span className="text-xs font-bold text-ink-400">{grouped[group].length} order</span>
                </div>
              </div>

              <div className="space-y-4">
                {grouped[group].length === 0 ? (
                  <p className="rounded-xl border border-dashed border-cream-300 bg-cream-50 p-6 text-center text-sm font-semibold text-ink-400">
                    Khong co order o trang thai nay.
                  </p>
                ) : (
                  grouped[group].map((order) => (
                    <article key={order.id} className="rounded-xl border border-cream-300 p-4">
                      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                        <div>
                          <p className="font-mono text-xs font-bold text-gold-700">{order.orderCode}</p>
                          <h3 className="mt-1 text-lg font-black text-navy-900">{locationLabel(order)}</h3>
                          <p className="mt-1 text-xs font-semibold text-ink-400">
                            {order.orderType} - {formatDateTime(order.orderedAt)}
                          </p>
                        </div>
                        <div className="text-left sm:text-right">
                          <Badge tone={STATUS_LABEL[order.status].tone}>{STATUS_LABEL[order.status].text}</Badge>
                          <p className="mt-2 text-sm font-black text-gold-700">{formatVnd(order.totalAmount)}</p>
                        </div>
                      </div>

                      {order.note && <p className="mt-3 rounded-lg bg-cream-100 p-3 text-sm text-ink-600">{order.note}</p>}

                      <div className="mt-4 divide-y divide-cream-200 rounded-xl border border-cream-200">
                        {order.items.map((item) => (
                          <div key={item.id} className="flex items-start justify-between gap-3 p-3">
                            <div>
                              <p className="text-sm font-bold text-navy-900">{item.monAnName}</p>
                              {item.note && <p className="mt-1 text-xs text-ink-500">{item.note}</p>}
                            </div>
                            <span className="rounded-lg bg-navy-900 px-2.5 py-1 text-xs font-black text-gold-400">
                              x{item.quantity}
                            </span>
                          </div>
                        ))}
                      </div>

                      <div className="mt-4 flex flex-wrap gap-2">
                        {order.status === 'PENDING' && (
                          <>
                            <Button size="sm" loading={updatingId === order.id} onClick={() => updateStatus(order.id, 'PREPARING')}>
                              Start Cooking
                            </Button>
                            <Button size="sm" variant="danger" loading={updatingId === order.id} onClick={() => updateStatus(order.id, 'CANCELLED')}>
                              Cancel
                            </Button>
                          </>
                        )}
                        {order.status === 'PREPARING' && (
                          <Button size="sm" loading={updatingId === order.id} onClick={() => updateStatus(order.id, 'SERVED')}>
                            Mark Delivered
                          </Button>
                        )}
                        {order.status === 'SERVED' && order.orderType === 'ROOM_SERVICE' && order.chargeToRoom && (
                          order.folioCharged ? (
                            <Badge tone="green">Charged to Room</Badge>
                          ) : (
                            <Button size="sm" variant="outline" loading={chargingId === order.id} onClick={() => chargeToRoom(order.id)}>
                              Charge to Room
                            </Button>
                          )
                        )}
                      </div>
                    </article>
                  ))
                )}
              </div>
            </section>
          ))}
        </div>
      )}
    </div>
  );
}
