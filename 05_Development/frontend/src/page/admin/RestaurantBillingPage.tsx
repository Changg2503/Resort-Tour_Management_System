import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { CreditCard, Eye, RefreshCw, Search } from 'lucide-react';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { useConfirm } from '@/components/common/ConfirmModal';
import { Alert, Loading } from '@/components/common/Feedback';
import { Input, Select } from '@/components/common/Field';
import Modal from '@/components/common/Modal';
import Pagination from '@/components/common/Pagination';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { classNames, formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { DonMonResponse, OrderType } from '../../types';

const PAGE_SIZE = 9;

type OrderTypeFilter = '' | Extract<OrderType, 'DINE_IN' | 'ROOM_SERVICE'>;
type PaymentFilter = '' | 'PENDING' | 'CHARGED';
type BillingQueryState = {
  keyword: string;
  orderType: OrderTypeFilter;
  payment: PaymentFilter;
  page: number;
};

const ORDER_TYPE_OPTIONS: Array<{ value: OrderTypeFilter; label: string }> = [
  { value: '', label: 'Tất cả loại đơn' },
  { value: 'DINE_IN', label: 'Tại bàn' },
  { value: 'ROOM_SERVICE', label: 'Phục vụ phòng' },
];

const PAYMENT_OPTIONS: Array<{ value: PaymentFilter; label: string }> = [
  { value: '', label: 'Tất cả thanh toán' },
  { value: 'PENDING', label: 'Chờ xử lý' },
  { value: 'CHARGED', label: 'Đã ghi nợ phòng' },
];

function orderTypeLabel(orderType: OrderType) {
  if (orderType === 'ROOM_SERVICE') return 'Phục vụ phòng';
  if (orderType === 'DINE_IN') return 'Tại bàn';
  return 'Khác';
}

function orderTypeTone(orderType: OrderType) {
  return orderType === 'ROOM_SERVICE' ? 'blue' : 'gold';
}

function paymentTone(order: DonMonResponse) {
  if (order.folioCharged) return 'green';
  if (order.orderType === 'ROOM_SERVICE' && order.chargeToRoom) return 'amber';
  return 'slate';
}

function paymentLabel(order: DonMonResponse) {
  if (order.folioCharged) return 'Đã ghi nợ phòng';
  if (order.orderType === 'ROOM_SERVICE' && order.chargeToRoom) return 'Chờ ghi nợ phòng';
  return 'Thanh toán trực tiếp';
}

function orderCode(order: DonMonResponse) {
  return order.orderCode || '—';
}

function sourceLabel(order: DonMonResponse) {
  if (order.orderType === 'ROOM_SERVICE') {
    return order.roomNumber ? `Phòng ${order.roomNumber}` : 'Phục vụ phòng';
  }
  if (order.orderType === 'DINE_IN') {
    return order.tableNumber ? `Bàn ${order.tableNumber}` : 'Tại bàn';
  }
  return orderTypeLabel(order.orderType);
}

function sourceHint(order: DonMonResponse) {
  if (order.orderType === 'ROOM_SERVICE' && order.bookingCode) return `Mã đặt phòng ${order.bookingCode}`;
  return '';
}

function compactTime(value: string | null | undefined) {
  if (!value) return { date: '—', time: '' };
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return { date: '—', time: '' };
  return {
    date: date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' }),
    time: date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' }),
  };
}

function folioChargedParam(payment: PaymentFilter) {
  if (payment === 'CHARGED') return true;
  if (payment === 'PENDING') return false;
  return undefined;
}

function emptyText(keyword: string) {
  return keyword.trim()
    ? 'Không tìm thấy đơn hàng phù hợp với từ khóa.'
    : 'Không có đơn hàng phù hợp.';
}

export default function RestaurantBillingPage() {
  const [orders, setOrders] = useState<DonMonResponse[]>([]);
  const [keyword, setKeyword] = useState('');
  const [queryKeyword, setQueryKeyword] = useState('');
  const [orderType, setOrderType] = useState<OrderTypeFilter>('');
  const [payment, setPayment] = useState<PaymentFilter>('');
  const [page, setPage] = useState(0);
  const [totalOrders, setTotalOrders] = useState(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [chargingId, setChargingId] = useState('');
  const [error, setError] = useState('');
  const [detailOrder, setDetailOrder] = useState<DonMonResponse | null>(null);
  const queryRef = useRef<BillingQueryState>({ keyword: '', orderType: '', payment: '', page: 0 });
  const requestSeq = useRef(0);
  const { confirm, confirmModal } = useConfirm();

  const pendingTotal = useMemo(
    () => orders.filter((order) => !order.folioCharged).reduce((sum, order) => sum + order.totalAmount, 0),
    [orders]
  );

  const loadOrders = useCallback(async (overrides: Partial<BillingQueryState> = {}, silent = false) => {
    const query = { ...queryRef.current, ...overrides };
    queryRef.current = query;
    const seq = requestSeq.current + 1;
    requestSeq.current = seq;
    if (silent) setRefreshing(true);
    setError('');
    try {
      const data = await restaurantService.getBillingOrdersPage({
        keyword: query.keyword || undefined,
        orderType: query.orderType || undefined,
        folioCharged: folioChargedParam(query.payment),
        page: query.page,
        size: PAGE_SIZE,
      });
      if (seq !== requestSeq.current) return;

      if (data.totalElements > 0 && query.page >= data.totalPages) {
        const lastPage = Math.max(0, data.totalPages - 1);
        queryRef.current = { ...query, page: lastPage };
        setPage(lastPage);
        const corrected = await restaurantService.getBillingOrdersPage({
          keyword: query.keyword || undefined,
          orderType: query.orderType || undefined,
          folioCharged: folioChargedParam(query.payment),
          page: lastPage,
          size: PAGE_SIZE,
        });
        if (seq !== requestSeq.current) return;
        setOrders(corrected.content);
        setTotalOrders(corrected.totalElements);
        return;
      }

      setOrders(data.content);
      setTotalOrders(data.totalElements);
    } catch (err) {
      if (seq !== requestSeq.current) return;
      setError(getErrorMessage(err) || 'Không thể tải danh sách thanh toán.');
    } finally {
      if (seq === requestSeq.current) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setQueryKeyword(keyword.trim());
      setPage(0);
    }, 350);
    return () => window.clearTimeout(timer);
  }, [keyword]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadOrders({ keyword: queryKeyword, orderType, payment, page });
    }, 0);
    return () => window.clearTimeout(timer);
  }, [loadOrders, orderType, page, payment, queryKeyword]);

  const totalPages = Math.max(1, Math.ceil(totalOrders / PAGE_SIZE));
  const currentPage = Math.min(page, totalPages - 1);
  const hasFilter = Boolean(keyword.trim() || orderType || payment);

  const clearFilters = () => {
    setKeyword('');
    setQueryKeyword('');
    setOrderType('');
    setPayment('');
    setPage(0);
  };

  const chargeToRoom = async (order: DonMonResponse) => {
    const accepted = await confirm({
      title: 'Ghi nợ vào phòng?',
      description: `Đơn ${orderCode(order)} sẽ được ghi vào folio của ${sourceLabel(order)}.`,
      confirmLabel: 'Ghi nợ phòng',
      cancelLabel: 'Hủy',
    });
    if (!accepted) return;

    setChargingId(order.id);
    setError('');
    try {
      await restaurantService.chargeOrderToRoom(order.id);
      await loadOrders({}, true);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setChargingId('');
    }
  };

  return (
    <div className="space-y-5">
      {confirmModal}

      <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Dịch vụ Nhà hàng POS</p>
          <h1 className="text-2xl font-black text-navy-900">Thanh toán Nhà hàng & F&B</h1>
          <p className="mt-1 text-sm text-ink-500">
            Theo dõi đơn đã phục vụ, ghi nợ Room Service vào folio và đối soát các đơn thanh toán trực tiếp.
          </p>
        </div>
        <div className="rounded-sm bg-white px-4 py-3 shadow-soft ring-1 ring-cream-200">
          <p className="text-[11px] font-bold uppercase tracking-wider text-ink-400">Chờ xử lý trên trang</p>
          <p className="text-lg font-black text-gold-700">{formatVnd(pendingTotal)}</p>
        </div>
      </div>

      <div className="flex flex-col gap-3 rounded-sm bg-white p-4 shadow-soft xl:flex-row xl:items-center">
        <div className="flex min-w-0 flex-1 flex-col gap-3 lg:flex-row lg:items-center">
          <Input
            aria-label="Tìm kiếm đơn hàng"
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
            placeholder="Tìm kiếm đơn hàng..."
            icon={<Search size={16} />}
            className="lg:min-w-[320px]"
          />
          <Select
            aria-label="Loại đơn"
            value={orderType}
            onChange={(event) => {
              setOrderType(event.target.value as OrderTypeFilter);
              setPage(0);
            }}
            className="lg:w-48"
          >
            {ORDER_TYPE_OPTIONS.map((option) => (
              <option key={option.value || 'ALL'} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
          <Select
            aria-label="Trạng thái thanh toán"
            value={payment}
            onChange={(event) => {
              setPayment(event.target.value as PaymentFilter);
              setPage(0);
            }}
            className="lg:w-52"
          >
            {PAYMENT_OPTIONS.map((option) => (
              <option key={option.value || 'ALL'} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
        </div>
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center xl:justify-end">
          {hasFilter && (
            <Button size="sm" variant="ghost" onClick={clearFilters}>
              Xóa bộ lọc
            </Button>
          )}
          <Button variant="dark" loading={refreshing} onClick={() => loadOrders({}, true)}>
            <RefreshCw size={16} />
            Làm mới
          </Button>
        </div>
      </div>

      {error && (
        <Alert onClose={() => setError('')}>
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <span>{error}</span>
            <Button size="sm" variant="outline" onClick={() => loadOrders({}, true)}>
              Thử lại
            </Button>
          </div>
        </Alert>
      )}

      {loading ? (
        <Loading label="Đang tải danh sách thanh toán..." />
      ) : (
        <section className="overflow-hidden rounded-sm bg-white shadow-soft">
          <div className="flex flex-col gap-2 border-b border-cream-200 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
            <p className="text-sm font-semibold text-ink-500">
              Tìm thấy <span className="font-black text-navy-900">{totalOrders}</span> đơn hàng
            </p>
            <p className="text-xs font-semibold text-ink-400">
              Trang {currentPage + 1}/{totalPages}
            </p>
          </div>
          <Table className="min-w-5xl text-left">
            <TableHeader className="bg-cream-50 text-[11px] uppercase tracking-wider text-ink-500">
              <TableRow>
                <TableHead>Mã đơn</TableHead>
                <TableHead>Nguồn</TableHead>
                <TableHead className="min-w-[300px]">Chi tiết món</TableHead>
                <TableHead>Tổng tiền</TableHead>
                <TableHead>Trạng thái</TableHead>
                <TableHead>Thời gian</TableHead>
                <TableHead className="text-right">Thao tác</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {orders.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={7} className="py-10 text-center text-sm font-semibold text-ink-400">
                    {emptyText(queryKeyword)}
                  </TableCell>
                </TableRow>
              ) : (
                orders.map((order) => {
                  const time = compactTime(order.orderedAt);
                  return (
                    <TableRow key={order.id} className="align-top">
                      <TableCell className="align-top">
                        <button
                          type="button"
                          className="font-mono text-xs font-black text-gold-700 underline-offset-4 hover:underline"
                          onClick={() => setDetailOrder(order)}
                        >
                          {orderCode(order)}
                        </button>
                      </TableCell>
                      <TableCell className="align-top">
                        <div className="space-y-1.5">
                          <Badge tone={orderTypeTone(order.orderType)}>{orderTypeLabel(order.orderType)}</Badge>
                          <p className="font-bold text-navy-900">{sourceLabel(order)}</p>
                        </div>
                      </TableCell>
                      <TableCell className="whitespace-normal align-top">
                        <button type="button" className="block w-full text-left" onClick={() => setDetailOrder(order)}>
                          <div className="space-y-1.5">
                            {order.items.slice(0, 2).map((item) => (
                              <p key={item.id} className="text-sm font-bold text-navy-900">
                                {item.monAnName} <span className="text-gold-700">×{item.quantity}</span>
                              </p>
                            ))}
                            {order.items.length > 2 && (
                              <p className="text-xs font-semibold text-ink-400">+{order.items.length - 2} món khác</p>
                            )}
                            {order.note && (
                              <p className="truncate rounded-sm bg-cream-100 px-2 py-1 text-xs text-ink-600" title={order.note}>
                                Ghi chú: {order.note}
                              </p>
                            )}
                          </div>
                        </button>
                      </TableCell>
                      <TableCell className="align-top font-black text-gold-700">{formatVnd(order.totalAmount)}</TableCell>
                      <TableCell className="align-top">
                        <Badge tone={paymentTone(order)}>{paymentLabel(order)}</Badge>
                      </TableCell>
                      <TableCell className="align-top">
                        <p className="font-semibold text-navy-900">{time.date}</p>
                        {time.time && <p className="text-xs font-semibold text-ink-500">{time.time}</p>}
                      </TableCell>
                      <TableCell className="align-top">
                        <div className="flex flex-wrap justify-start gap-2 sm:justify-end">
                          <Button size="sm" variant="ghost" onClick={() => setDetailOrder(order)} title="Xem chi tiết">
                            <Eye size={15} />
                          </Button>
                          {order.orderType === 'ROOM_SERVICE' && order.chargeToRoom && !order.folioCharged ? (
                            <Button size="sm" loading={chargingId === order.id} onClick={() => chargeToRoom(order)}>
                              <CreditCard size={15} />
                              Ghi nợ
                            </Button>
                          ) : order.folioCharged ? (
                            <span className="px-2 py-1.5 text-xs font-bold text-ink-400">Đã xử lý</span>
                          ) : (
                            <Button size="sm" variant="outline" disabled>
                              Thanh toán ngay
                            </Button>
                          )}
                        </div>
                      </TableCell>
                    </TableRow>
                  );
                })
              )}
            </TableBody>
          </Table>
          <div className="px-4 pb-4">
            <Pagination page={currentPage} size={PAGE_SIZE} total={totalOrders} onChange={setPage} />
          </div>
        </section>
      )}

      <BillingDetailModal order={detailOrder} onClose={() => setDetailOrder(null)} />
    </div>
  );
}

function BillingDetailModal({ order, onClose }: { order: DonMonResponse | null; onClose: () => void }) {
  if (!order) return null;
  const time = compactTime(order.orderedAt);

  return (
    <Modal
      open={Boolean(order)}
      title={`Chi tiết đơn ${orderCode(order)}`}
      subtitle={`${orderTypeLabel(order.orderType)} - ${sourceLabel(order)}`}
      onClose={onClose}
      size="lg"
    >
      <div className="space-y-5">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <DetailBlock label="Nguồn" value={sourceLabel(order)} hint={sourceHint(order)} />
          <DetailBlock label="Thời gian" value={`${time.date}${time.time ? ` ${time.time}` : ''}`} />
          <DetailBlock label="Trạng thái" value={<Badge tone={paymentTone(order)}>{paymentLabel(order)}</Badge>} />
          <DetailBlock label="Tổng tiền" value={formatVnd(order.totalAmount)} />
        </div>

        {order.note && (
          <div className="rounded-sm bg-cream-50 p-3">
            <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Ghi chú đơn</p>
            <p className="mt-1 text-sm text-ink-700">{order.note}</p>
          </div>
        )}

        <div className="overflow-hidden rounded-sm border border-cream-200">
          <Table className="text-left">
            <TableHeader className="bg-cream-50 text-[11px] uppercase tracking-wider text-ink-500">
              <TableRow>
                <TableHead>Món ăn</TableHead>
                <TableHead className="w-24 text-right">SL</TableHead>
                <TableHead className="w-36 text-right">Thành tiền</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {order.items.map((item) => (
                <TableRow key={item.id}>
                  <TableCell className="whitespace-normal">
                    <p className="font-bold text-navy-900">{item.monAnName}</p>
                    {item.note && <p className="mt-1 text-xs text-ink-500">Ghi chú món: {item.note}</p>}
                  </TableCell>
                  <TableCell className="text-right font-bold">×{item.quantity}</TableCell>
                  <TableCell className="text-right font-bold text-gold-700">{formatVnd(item.lineTotal)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </div>
      </div>
    </Modal>
  );
}

function DetailBlock({
  label,
  value,
  hint,
}: {
  label: string;
  value: string | React.ReactNode;
  hint?: string;
}) {
  return (
    <div className="rounded-sm border border-cream-200 bg-white p-3">
      <p className="text-xs font-bold uppercase tracking-wider text-ink-400">{label}</p>
      <div className={classNames('mt-1 text-sm font-black text-navy-900', typeof value === 'string' ? '' : 'flex')}>
        {value}
      </div>
      {hint && <p className="mt-1 text-xs text-ink-500">{hint}</p>}
    </div>
  );
}
