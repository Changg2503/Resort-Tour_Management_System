import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { Alert, Loading } from '@/components/common/Feedback';
import { Input, Select } from '@/components/common/Field';
import Pagination from '@/components/common/Pagination';
import { formatDateTime, formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { DonMonResponse, OrderStatus, OrderType } from '../../types';
import { STATUS_OPTIONS, STATUS_LABEL } from '../../constants/bep.constant';

const PAGE_SIZE = 9;

type OrderTypeFilter = '' | Extract<OrderType, 'DINE_IN' | 'ROOM_SERVICE'>;

const ORDER_TYPE_OPTIONS: Array<{ value: OrderTypeFilter; label: string }> = [
  { value: '', label: 'Tất cả loại đơn' },
  { value: 'DINE_IN', label: 'Tại bàn' },
  { value: 'ROOM_SERVICE', label: 'Phục vụ phòng' },
];

function orderTypeLabel(orderType: OrderType) {
  if (orderType === 'ROOM_SERVICE') return 'Phục vụ phòng';
  if (orderType === 'DINE_IN') return 'Tại bàn';
  return 'Khác';
}

function locationLabel(order: DonMonResponse) {
  if (order.orderType === 'ROOM_SERVICE') {
    if (order.roomNumber) return `Phòng ${order.roomNumber}`;
    if (order.bookingCode) return `Mã đặt phòng ${order.bookingCode}`;
    return 'Phục vụ phòng';
  }
  if (order.orderType === 'DINE_IN') {
    return order.tableNumber ? `Bàn ${order.tableNumber}` : 'Tại bàn';
  }
  return orderTypeLabel(order.orderType);
}

type KitchenQueryState = {
  status: '' | OrderStatus;
  orderType: OrderTypeFilter;
  keyword: string;
  page: number;
};

export default function KitchenDashboard() {
  const [orders, setOrders] = useState<DonMonResponse[]>([]);
  const [status, setStatus] = useState<'' | OrderStatus>('');
  const [orderType, setOrderType] = useState<OrderTypeFilter>('');
  const [keyword, setKeyword] = useState('');
  const [queryKeyword, setQueryKeyword] = useState('');
  const [page, setPage] = useState(0);
  const [totalOrders, setTotalOrders] = useState(0);
  const queryRef = useRef<KitchenQueryState>({ status: '', orderType: '', keyword: '', page: 0 });
  const requestSeq = useRef(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [updatingId, setUpdatingId] = useState('');
  const [chargingId, setChargingId] = useState('');
  const [streamState, setStreamState] = useState<'connecting' | 'connected' | 'offline'>('connecting');
  const [error, setError] = useState('');

  const loadOrders = useCallback(async (overrides: Partial<KitchenQueryState> = {}, silent = false) => {
    const query = { ...queryRef.current, ...overrides };
    queryRef.current = query;
    const seq = requestSeq.current + 1;
    requestSeq.current = seq;
    if (silent) setRefreshing(true);
    try {
      const data = await restaurantService.getKitchenOrdersPage({
        status: query.status || undefined,
        orderType: query.orderType || undefined,
        keyword: query.keyword || undefined,
        page: query.page,
        size: PAGE_SIZE,
      });
      if (seq !== requestSeq.current) return;

      if (data.totalElements > 0 && query.page >= data.totalPages) {
        const lastPage = Math.max(0, data.totalPages - 1);
        queryRef.current = { ...query, page: lastPage };
        setPage(lastPage);
        const corrected = await restaurantService.getKitchenOrdersPage({
          status: query.status || undefined,
          orderType: query.orderType || undefined,
          keyword: query.keyword || undefined,
          page: lastPage,
          size: PAGE_SIZE,
        });
        if (seq !== requestSeq.current) return;
        setOrders(corrected.content);
        setTotalOrders(corrected.totalElements);
        setError('');
        return;
      }

      setOrders(data.content);
      setTotalOrders(data.totalElements);
      setError('');
    } catch (err) {
      if (seq !== requestSeq.current) return;
      setError(getErrorMessage(err));
    } finally {
      if (seq === requestSeq.current) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadOrders({ status, orderType, keyword: queryKeyword, page });
    }, 0);
    return () => window.clearTimeout(timer);
  }, [loadOrders, orderType, page, queryKeyword, status]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setQueryKeyword(keyword.trim());
      setPage(0);
    }, 350);
    return () => window.clearTimeout(timer);
  }, [keyword]);

  useEffect(() => {
    let reconnectTimer: number | undefined;
    const connect = () => {
      setStreamState('connecting');
      const unsubscribe = restaurantService.subscribeKitchenStream({
        onConnected: () => setStreamState('connected'),
        onCreated: () => void loadOrders(),
        onUpdated: () => void loadOrders(),
        onError: () => {
          setStreamState('offline');
          reconnectTimer = window.setTimeout(connect, 5000);
        },
      });
      return unsubscribe;
    };

    const unsubscribe = connect();
    return () => {
      unsubscribe();
      if (reconnectTimer) window.clearTimeout(reconnectTimer);
    };
  }, [loadOrders]);

  const totalPages = Math.max(1, Math.ceil(totalOrders / PAGE_SIZE));
  const currentPage = Math.min(page, totalPages - 1);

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

  const handleStatusChange = (nextStatus: '' | OrderStatus) => {
    setStatus(nextStatus);
    setPage(0);
  };

  const handleOrderTypeChange = (nextOrderType: OrderTypeFilter) => {
    setOrderType(nextOrderType);
    setPage(0);
  };

  const handleKeywordChange = (nextKeyword: string) => {
    setKeyword(nextKeyword);
  };

  const updateStatus = async (id: string, nextStatus: OrderStatus) => {
    setUpdatingId(id);
    setError('');
    try {
      await restaurantService.updateOrderStatus(id, nextStatus);
      await loadOrders();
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
      await loadOrders();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setChargingId('');
    }
  };

  const visibleGroups = status ? [status] : (['PENDING', 'PREPARING', 'SERVED', 'CANCELLED'] as OrderStatus[]);

  return (
    <div className="space-y-6">
      <div className="space-y-4">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
          <div>
            <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Dịch vụ Nhà hàng POS</p>
            <h1 className="text-2xl font-black text-navy-900">Màn hình Điều phối Bếp (KOT)</h1>
            <p className="mt-1 text-sm text-ink-500">
              Theo dõi phiếu chế biến KOT và cập nhật tiến độ món ăn theo thời gian thực.
            </p>
          </div>
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
            <div className="rounded-xl bg-white px-4 py-2.5 text-xs font-bold text-ink-500 ring-1 ring-cream-200">
              SSE: {streamState === 'connected' ? 'Đã kết nối' : streamState === 'connecting' ? 'Đang kết nối' : 'Tạm ngắt'}
            </div>
            <Button variant="dark" loading={refreshing} onClick={() => loadOrders({}, true)}>
              Làm mới
            </Button>
          </div>
        </div>

        <div className="grid gap-3 rounded-xl bg-white p-4 shadow-soft lg:grid-cols-[minmax(260px,1fr)_220px_220px]">
          <Input
            label="Tìm kiếm"
            value={keyword}
            onChange={(event) => handleKeywordChange(event.target.value)}
            placeholder="Mã đơn, bàn, phòng, mã đặt phòng, món ăn..."
          />
          <Select
            label="Trạng thái"
            value={status}
            onChange={(event) => handleStatusChange(event.target.value as '' | OrderStatus)}
          >
            {STATUS_OPTIONS.map((option) => (
              <option key={option.value || 'ALL'} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
          <Select
            label="Loại đơn"
            value={orderType}
            onChange={(event) => handleOrderTypeChange(event.target.value as OrderTypeFilter)}
          >
            {ORDER_TYPE_OPTIONS.map((option) => (
              <option key={option.value || 'ALL'} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
        </div>
      </div>

      {error && <Alert onClose={() => setError('')}>{error}</Alert>}

      {loading ? (
        <Loading label="Đang tải dữ liệu bếp..." />
      ) : orders.length === 0 ? (
        <p className="rounded-xl border border-dashed border-cream-300 bg-cream-50 p-8 text-center text-sm font-semibold text-ink-400">
          Không tìm thấy đơn phù hợp.
        </p>
      ) : (
        <>
          <div className="flex items-center justify-between gap-3">
            <p className="text-sm font-semibold text-ink-500">
              Tìm thấy <span className="font-black text-navy-900">{totalOrders}</span> đơn phù hợp
            </p>
          </div>

          <div className="grid gap-5 xl:grid-cols-2">
            {visibleGroups.map((group) => (
              <section key={group} className="rounded-xl bg-white p-4 shadow-soft">
                <div className="mb-4 flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <Badge tone={STATUS_LABEL[group].tone}>{STATUS_LABEL[group].text}</Badge>
                    <span className="text-xs font-bold text-ink-400">{grouped[group].length} đơn món</span>
                  </div>
                </div>

                <div className="space-y-4">
                  {grouped[group].length === 0 ? (
                    <p className="rounded-xl border border-dashed border-cream-300 bg-cream-50 p-6 text-center text-sm font-semibold text-ink-400">
                      Không có đơn món ở trạng thái này.
                    </p>
                  ) : (
                    grouped[group].map((order) => (
                      <article key={order.id} className="rounded-xl border border-cream-300 p-4">
                        <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                          <div>
                            <div className="flex flex-wrap items-center gap-2">
                              <p className="font-mono text-xs font-bold text-gold-700">{order.orderCode}</p>
                              <Badge tone={order.orderType === 'ROOM_SERVICE' ? 'blue' : 'gold'}>
                                {orderTypeLabel(order.orderType)}
                              </Badge>
                            </div>
                            <h3 className="mt-1 text-lg font-black text-navy-900">{locationLabel(order)}</h3>
                            <p className="mt-1 text-xs font-semibold text-ink-400">{formatDateTime(order.orderedAt)}</p>
                            {order.orderType === 'ROOM_SERVICE' && (order.roomNumber || order.bookingCode) && (
                              <div className="mt-2 space-y-1 text-xs font-semibold text-ink-500">
                                {order.roomNumber && <p>Phòng: {order.roomNumber}</p>}
                                {order.bookingCode && <p>Mã đặt phòng: {order.bookingCode}</p>}
                              </div>
                            )}
                            {order.orderType === 'DINE_IN' && order.tableNumber && (
                              <p className="mt-2 text-xs font-semibold text-ink-500">Bàn: {order.tableNumber}</p>
                            )}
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
                                Bắt đầu chế biến
                              </Button>
                              <Button size="sm" variant="danger" loading={updatingId === order.id} onClick={() => updateStatus(order.id, 'CANCELLED')}>
                                Hủy đơn
                              </Button>
                            </>
                          )}
                          {order.status === 'PREPARING' && (
                            <Button size="sm" loading={updatingId === order.id} onClick={() => updateStatus(order.id, 'SERVED')}>
                              Đã phục vụ
                            </Button>
                          )}
                          {order.status === 'SERVED' && order.orderType === 'ROOM_SERVICE' && order.chargeToRoom && (
                            order.folioCharged ? (
                              <Badge tone="green">Đã ghi nợ phòng</Badge>
                            ) : (
                              <Button size="sm" variant="outline" loading={chargingId === order.id} onClick={() => chargeToRoom(order.id)}>
                                Ghi nợ phòng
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

          <Pagination page={currentPage} size={PAGE_SIZE} total={totalOrders} onChange={setPage} />
        </>
      )}
    </div>
  );
}
