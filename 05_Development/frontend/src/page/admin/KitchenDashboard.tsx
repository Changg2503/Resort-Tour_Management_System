import { useCallback, useEffect, useRef, useState } from 'react';
import { Eye, RefreshCw, Search, UtensilsCrossed } from 'lucide-react';
import MenuOrderPanel from '@/components/restaurant/MenuOrderPanel';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { Alert, Loading } from '@/components/common/Feedback';
import { Input, Select, Textarea } from '@/components/common/Field';
import Modal from '@/components/common/Modal';
import Pagination from '@/components/common/Pagination';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { classNames, formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { DonMonResponse, OrderStatus, OrderType } from '../../types';
import { STATUS_LABEL } from '../../constants/bep.constant';
import { toast } from 'sonner';

const PAGE_SIZE = 9;

type OrderTypeFilter = '' | Extract<OrderType, 'DINE_IN' | 'ROOM_SERVICE'>;
type KitchenQueryState = {
  status: '' | OrderStatus;
  orderType: OrderTypeFilter;
  keyword: string;
  page: number;
};

const STATUS_OPTIONS: Array<{ value: '' | OrderStatus; label: string }> = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ chế biến' },
  { value: 'PREPARING', label: 'Đang chế biến' },
  { value: 'SERVED', label: 'Đã phục vụ' },
  { value: 'CANCELLED', label: 'Đã hủy' },
];

const ORDER_TYPE_OPTIONS: Array<{ value: OrderTypeFilter; label: string }> = [
  { value: '', label: 'Tất cả loại đơn' },
  { value: 'DINE_IN', label: 'Dùng tại nhà hàng' },
  { value: 'ROOM_SERVICE', label: 'Dịch vụ tại phòng' },
];

function orderTypeLabel(orderType: OrderType) {
  if (orderType === 'ROOM_SERVICE') return 'Dịch vụ tại phòng';
  if (orderType === 'DINE_IN') return 'Dùng tại nhà hàng';
  return 'Khác';
}

function orderTypeTone(orderType: OrderType) {
  return orderType === 'ROOM_SERVICE' ? 'blue' : 'gold';
}

function kotCode(order: DonMonResponse) {
  return order.orderCode || '—';
}

function sourceLabel(order: DonMonResponse) {
  if (order.orderType === 'ROOM_SERVICE') {
    return order.roomNumber ? `Phòng ${order.roomNumber}` : 'Dịch vụ tại phòng';
  }
  if (order.orderType === 'DINE_IN') {
    return order.tableNumber ? `Bàn ${order.tableNumber}` : 'Dùng tại nhà hàng';
  }
  return orderTypeLabel(order.orderType);
}

function sourceDetail(order: DonMonResponse) {
  if (order.orderType === 'ROOM_SERVICE' && order.bookingCode) return `Mã đặt phòng ${order.bookingCode}`;
  return '';
}

function formatKitchenTime(value: string | null | undefined) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  const today = new Date();
  const sameDay =
    date.getFullYear() === today.getFullYear() &&
    date.getMonth() === today.getMonth() &&
    date.getDate() === today.getDate();
  const time = date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' });
  if (sameDay) return time;
  return `${time} ${date.toLocaleDateString('vi-VN')}`;
}

function formatFullTime(value: string | null | undefined) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function terminalText(status: OrderStatus) {
  if (status === 'SERVED') return 'Đã phục vụ';
  if (status === 'CANCELLED') return 'Đã hủy';
  return '';
}

const CANCELLATION_NOTE_PREFIX = 'Lý do hủy: ';

function splitOrderNote(note: string | null | undefined) {
  const normalizedNote = note?.trim() ?? '';
  const cancellationIndex = normalizedNote.lastIndexOf(CANCELLATION_NOTE_PREFIX);
  if (cancellationIndex < 0) return { orderNote: normalizedNote, cancellationReason: '' };
  const orderNote = normalizedNote.slice(0, cancellationIndex).replace(/\s*\|\s*$/, '').trim();
  return {
    orderNote,
    cancellationReason: normalizedNote.slice(cancellationIndex + CANCELLATION_NOTE_PREFIX.length).trim(),
  };
}

/** @trace UC11 - Điều phối KOT theo trạng thái đơn. */
export default function KitchenDashboard() {
  const [orders, setOrders] = useState<DonMonResponse[]>([]);
  const [status, setStatus] = useState<'' | OrderStatus>('');
  const [orderType, setOrderType] = useState<OrderTypeFilter>('');
  const [keyword, setKeyword] = useState('');
  const [queryKeyword, setQueryKeyword] = useState('');
  const [page, setPage] = useState(0);
  const [totalOrders, setTotalOrders] = useState(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [updatingId, setUpdatingId] = useState('');
  const [error, setError] = useState('');
  const [detailOrder, setDetailOrder] = useState<DonMonResponse | null>(null);
  const [roomServiceOpen, setRoomServiceOpen] = useState(false);
  const [cancellationOrder, setCancellationOrder] = useState<DonMonResponse | null>(null);
  const [cancellationReason, setCancellationReason] = useState('');
  const [cancellationError, setCancellationError] = useState('');
  const [cancellationLoading, setCancellationLoading] = useState(false);
  const queryRef = useRef<KitchenQueryState>({ status: '', orderType: '', keyword: '', page: 0 });
  const requestSeq = useRef(0);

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
    let unsubscribe = () => { };
    const connect = () => {
      unsubscribe = restaurantService.subscribeKitchenStream({
        onCreated: () => void loadOrders({}, true),
        onUpdated: () => void loadOrders({}, true),
        onError: () => {
          reconnectTimer = window.setTimeout(connect, 5000);
        },
      });
    };

    connect();
    return () => {
      unsubscribe();
      if (reconnectTimer) window.clearTimeout(reconnectTimer);
    };
  }, [loadOrders]);

  const totalPages = Math.max(1, Math.ceil(totalOrders / PAGE_SIZE));
  const currentPage = Math.min(page, totalPages - 1);
  const hasFilter = Boolean(status || orderType || keyword.trim());

  const handleStatusChange = (nextStatus: '' | OrderStatus) => {
    setStatus(nextStatus);
    setPage(0);
  };

  const handleOrderTypeChange = (nextOrderType: OrderTypeFilter) => {
    setOrderType(nextOrderType);
    setPage(0);
  };

  const clearFilters = () => {
    setStatus('');
    setOrderType('');
    setKeyword('');
    setQueryKeyword('');
    setPage(0);
  };

  const updateStatus = async (order: DonMonResponse, nextStatus: OrderStatus) => {
    setUpdatingId(order.id);
    setError('');
    try {
      await restaurantService.updateOrderStatus(order.id, nextStatus);
      await loadOrders({}, true);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setUpdatingId('');
    }
  };

  const openCancellation = (order: DonMonResponse) => {
    setCancellationOrder(order);
    setCancellationReason('');
    setCancellationError('');
  };

  const submitCancellation = async () => {
    if (!cancellationOrder) return;
    const normalizedReason = cancellationReason.trim();
    if (!normalizedReason) {
      setCancellationError('Vui lòng nhập lý do hủy đơn món.');
      return;
    }

    setCancellationLoading(true);
    setCancellationError('');
    try {
      await restaurantService.updateOrderStatus(cancellationOrder.id, 'CANCELLED', normalizedReason);
      setCancellationOrder(null);
      await loadOrders({}, true);
      toast.success('Đã hủy đơn món thành công.');
    } catch (err) {
      setCancellationError(getErrorMessage(err));
    } finally {
      setCancellationLoading(false);
    }
  };

  return (
    <div className="space-y-5">
      <div>
        <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Dịch vụ nhà hàng</p>
        <h1 className="text-2xl font-black text-navy-900">Điều phối Bếp (KOT)</h1>
      </div>

      <div className="flex flex-col gap-3 rounded-sm bg-white p-4 shadow-soft xl:flex-row xl:items-center">
        <div className="flex min-w-0 flex-1 flex-col gap-3 lg:flex-row lg:items-center">
          <div className="min-w-[260px] flex-1">
            <Input
              aria-label="Tìm kiếm KOT"
              value={keyword}
              onChange={(event) => setKeyword(event.target.value)}
              placeholder="Tìm mã KOT, bàn, phòng, món ăn..."
              icon={<Search size={16} />}
            />
          </div>
          <Select
            className="lg:w-48"
            aria-label="Trạng thái KOT"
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
            className="lg:w-48"
            aria-label="Loại đơn"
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
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center xl:justify-end">
          <Button variant="outline" onClick={() => setRoomServiceOpen(true)}>
            <UtensilsCrossed size={16} />
            Tạo dịch vụ tại phòng
          </Button>
          <Button variant="outline" loading={refreshing} onClick={() => loadOrders({}, true)} title="Làm mới">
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
        <Loading label="Đang tải dữ liệu bếp..." />
      ) : orders.length === 0 ? (
        <div className="rounded-sm border border-dashed border-cream-300 bg-cream-50 p-8 text-center">
          <p className="text-sm font-semibold text-ink-500">Không tìm thấy KOT phù hợp.</p>
          {hasFilter && (
            <Button className="mt-4" size="sm" variant="outline" onClick={clearFilters}>
              Xóa bộ lọc
            </Button>
          )}
        </div>
      ) : (
        <>
          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
            <p className="text-sm font-semibold text-ink-500">
              Tìm thấy <span className="font-black text-navy-900">{totalOrders}</span> KOT
            </p>
            <p className="text-xs font-semibold text-ink-400">
              Trang {currentPage + 1}/{totalPages}
            </p>
          </div>

          <div className="rounded-sm bg-white shadow-soft">
            <Table className="min-w-5xl text-left">
              <TableHeader className="bg-cream-50 text-[11px] uppercase tracking-wider text-ink-500">
                <TableRow>
                  <TableHead>Mã KOT</TableHead>
                  <TableHead>Nguồn</TableHead>
                  <TableHead className="min-w-[320px]">Món ăn</TableHead>
                  <TableHead>Thời gian</TableHead>
                  <TableHead>Trạng thái</TableHead>
                  <TableHead className="text-right">Thao tác</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody className="divide-y divide-cream-200">
                {orders.map((order) => (
                  <TableRow key={order.id} className="align-top">
                    <TableCell className="align-top">
                      <button
                        type="button"
                        className="font-mono text-xs font-black text-gold-700 underline-offset-4 hover:underline"
                        onClick={() => setDetailOrder(order)}
                      >
                        {kotCode(order)}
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
                        <div className="space-y-2">
                          {order.items.map((item) => (
                            <div key={item.id}>
                              <p className="text-sm font-bold text-navy-900">
                                {item.monAnName} <span className="text-gold-700">×{item.quantity}</span>
                              </p>
                              {item.note && (
                                <p className="mt-0.5 truncate text-xs text-ink-500" title={item.note}>
                                  Ghi chú món: {item.note}
                                </p>
                              )}
                            </div>
                          ))}
                          {order.note && (
                            <p className="truncate rounded-sm bg-cream-100 px-2 py-1 text-xs text-ink-600" title={order.note}>
                              Ghi chú đơn: {order.note}
                            </p>
                          )}
                        </div>
                      </button>
                    </TableCell>
                    <TableCell className="align-top font-semibold text-ink-600">{formatKitchenTime(order.orderedAt)}</TableCell>
                    <TableCell className="align-top">
                      <Badge tone={STATUS_LABEL[order.status].tone}>{STATUS_LABEL[order.status].text}</Badge>
                    </TableCell>
                    <TableCell className="align-top">
                      <div className="flex flex-wrap justify-start gap-2 sm:justify-end">
                        <Button size="sm" variant="ghost" onClick={() => setDetailOrder(order)} title="Xem chi tiết">
                          <Eye size={15} />
                        </Button>
                        {order.status === 'PENDING' && (
                          <>
                            <Button
                              size="sm"
                              loading={updatingId === order.id}
                              onClick={() => updateStatus(order, 'PREPARING')}
                            >
                              Bắt đầu
                            </Button>
                            <Button
                              size="sm"
                              variant="danger"
                              loading={updatingId === order.id}
                              onClick={() => openCancellation(order)}
                            >
                              Hủy
                            </Button>
                          </>
                        )}
                        {order.status === 'PREPARING' && (
                          <Button size="sm" loading={updatingId === order.id} onClick={() => updateStatus(order, 'SERVED')}>
                            Phục vụ
                          </Button>
                        )}
                        {terminalText(order.status) && (
                          <span className="px-2 py-1.5 text-xs font-bold text-ink-400">{terminalText(order.status)}</span>
                        )}
                      </div>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          <Pagination page={currentPage} size={PAGE_SIZE} total={totalOrders} onChange={setPage} />
        </>
      )}

      <OrderDetailModal order={detailOrder} onClose={() => setDetailOrder(null)} />
      <Modal
        open={Boolean(cancellationOrder)}
        title="Xác nhận hủy KOT"
        subtitle={cancellationOrder ? `KOT ${kotCode(cancellationOrder)}` : undefined}
        onClose={() => setCancellationOrder(null)}
        size="sm"
        footer={
          <>
            <Button variant="outline" onClick={() => setCancellationOrder(null)}>
              Quay lại
            </Button>
            <Button variant="danger" loading={cancellationLoading} onClick={submitCancellation}>
              Xác nhận hủy
            </Button>
          </>
        }
      >
        {cancellationError && <Alert onClose={() => setCancellationError('')}>{cancellationError}</Alert>}
        <Textarea
          label="Lý do hủy"
          required
          maxLength={300}
          value={cancellationReason}
          error={cancellationError}
          placeholder="Nhập lý do hủy đơn món"
          onChange={(event) => {
            setCancellationReason(event.target.value);
            setCancellationError('');
          }}
        />
      </Modal>
      <Modal
        open={roomServiceOpen}
        title="Tạo dịch vụ tại phòng"
        subtitle="Chọn phòng đang lưu trú, món ăn và ghi chú. Đơn sẽ được đưa vào luồng KOT hiện có."
        onClose={() => setRoomServiceOpen(false)}
        size="lg"
      >
        {roomServiceOpen && (
          <MenuOrderPanel
            mode="ROOM_SERVICE"
            staffRoomService
            onOrderCreated={() => void loadOrders({}, true)}
          />
        )}
      </Modal>
    </div>
  );
}

function OrderDetailModal({ order, onClose }: { order: DonMonResponse | null; onClose: () => void }) {
  if (!order) return null;
  const { orderNote, cancellationReason } = splitOrderNote(order.note);

  return (
    <Modal
      open={Boolean(order)}
      title={`Chi tiết KOT ${kotCode(order)}`}
      subtitle={`${orderTypeLabel(order.orderType)} - ${sourceLabel(order)}`}
      onClose={onClose}
      size="lg"
    >
      <div className="space-y-5">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <DetailBlock label="Nguồn" value={sourceLabel(order)} hint={sourceDetail(order)} />
          <DetailBlock label="Thời gian" value={formatFullTime(order.orderedAt)} />
          <DetailBlock
            label="Trạng thái"
            value={<Badge tone={STATUS_LABEL[order.status].tone}>{STATUS_LABEL[order.status].text}</Badge>}
          />
          <DetailBlock label="Tổng tiền" value={formatVnd(order.totalAmount)} />
        </div>

        {orderNote && (
          <div className="rounded-sm bg-cream-50 p-3">
            <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Ghi chú đơn</p>
            <p className="mt-1 text-sm text-ink-700">{orderNote}</p>
          </div>
        )}
        {cancellationReason && (
          <div className="rounded-sm border border-red-200 bg-red-50 p-3">
            <p className="text-xs font-bold uppercase tracking-wider text-red-600">Lý do hủy</p>
            <p className="mt-1 text-sm text-red-800">{cancellationReason}</p>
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
