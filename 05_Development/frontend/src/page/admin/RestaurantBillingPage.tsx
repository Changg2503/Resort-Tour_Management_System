import { useCallback, useEffect, useMemo, useState } from 'react';
import { CreditCard, Eye, RefreshCw, Search } from 'lucide-react';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { useConfirm } from '@/components/common/ConfirmModal';
import { Alert, Loading } from '@/components/common/Feedback';
import { Input, Select } from '@/components/common/Field';
import Modal from '@/components/common/Modal';
import Pagination from '@/components/common/Pagination';
import SessionInvoicePaymentPanel from '@/components/payment/SessionInvoicePaymentPanel';
import { isSessionSettled, SESSION_PAYMENT_LABELS } from '@/components/payment/sessionPayment';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import type { DatBanResponse, DonMonResponse, HoaDonPhienBanResponse, OrderStatus, OrderType, SessionPaymentStatus, TableReservationStatus } from '../../types';

const PAGE_SIZE = 9;
type OrderTypeFilter = '' | Extract<OrderType, 'DINE_IN' | 'ROOM_SERVICE'>;
type StatusFilter = '' | 'SEATED' | 'COMPLETED' | 'PENDING_ROOM' | 'CHARGED_ROOM';
type SessionInvoiceMap = Record<string, HoaDonPhienBanResponse>;
type SessionRow = { kind: 'SESSION'; reservation: DatBanResponse; invoice: HoaDonPhienBanResponse };
type RoomRow = { kind: 'ROOM_SERVICE'; order: DonMonResponse };
type BillingRow = SessionRow | RoomRow;

const ORDER_TYPE_OPTIONS: Array<{ value: OrderTypeFilter; label: string }> = [
  { value: '', label: 'Tất cả loại' },
  { value: 'DINE_IN', label: 'Dùng tại nhà hàng' },
  { value: 'ROOM_SERVICE', label: 'Dịch vụ tại phòng' },
];

const STATUS_OPTIONS: Array<{ value: StatusFilter; label: string }> = [
  { value: '', label: 'Tất cả trạng thái' },
  { value: 'SEATED', label: 'Đã nhận bàn' },
  { value: 'COMPLETED', label: 'Hoàn thành' },
  { value: 'PENDING_ROOM', label: 'Chờ ghi nợ phòng' },
  { value: 'CHARGED_ROOM', label: 'Đã ghi nợ phòng' },
];

function orderTypeLabel(orderType: OrderType) {
  if (orderType === 'ROOM_SERVICE') return 'Dịch vụ tại phòng';
  if (orderType === 'DINE_IN') return 'Dùng tại nhà hàng';
  return 'Khác';
}

function sourceLabel(order: DonMonResponse) {
  return order.roomNumber ? `Phòng ${order.roomNumber}` : 'Dịch vụ tại phòng';
}

function reservationStatusLabel(status: TableReservationStatus) {
  if (status === 'CONFIRMED') return 'Đã xác nhận';
  if (status === 'SEATED') return 'Đã nhận bàn';
  if (status === 'COMPLETED') return 'Hoàn thành';
  if (status === 'CANCELLED') return 'Đã hủy';
  return 'Khách không đến';
}

function kotStatusLabel(status: OrderStatus) {
  if (status === 'PENDING') return 'Chờ chế biến';
  if (status === 'PREPARING') return 'Đang chế biến';
  if (status === 'SERVED') return 'Đã phục vụ';
  return 'Đã hủy';
}

function paymentTone(order: DonMonResponse) {
  if (order.folioCharged) return 'green';
  if (order.chargeToRoom) return 'amber';
  return 'slate';
}

function paymentLabel(order: DonMonResponse) {
  if (order.folioCharged) return 'Đã ghi nợ phòng';
  if (order.chargeToRoom) return 'Chờ ghi nợ phòng';
  return 'Thanh toán trực tiếp';
}

function sessionPaymentTone(status: SessionPaymentStatus) {
  if (status === 'PAID' || status === 'CHARGED_TO_ROOM') return 'green';
  if (status === 'PENDING_TRANSFER') return 'amber';
  return 'slate';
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

function sessionMatches(reservation: DatBanResponse, keyword: string) {
  const value = [reservation.id, reservation.contactName, reservation.contactPhone, reservation.tableNumber, reservation.zone].join(' ');
  return value.toLowerCase().includes(keyword.toLowerCase());
}

function roomMatches(order: DonMonResponse, keyword: string) {
  const value = [order.orderCode, order.roomNumber, order.bookingCode, order.note, ...order.items.map((item) => item.monAnName)].join(' ');
  return value.toLowerCase().includes(keyword.toLowerCase());
}

function billingPriority(row: BillingRow) {
  if (row.kind === 'SESSION') {
    if (row.invoice.totalAmount <= 0
      || row.reservation.status === 'COMPLETED'
      || isSessionSettled(row.invoice)) return 1;
    return 0;
  }
  return row.order.totalAmount <= 0 || row.order.folioCharged ? 1 : 0;
}

function billingTimestamp(row: BillingRow, useReservationStart: boolean) {
  if (row.kind === 'ROOM_SERVICE') {
    return Date.parse(row.order.orderedAt ?? '') || Number.MIN_SAFE_INTEGER;
  }

  if (useReservationStart) {
    return Date.parse(`${row.reservation.reservationDate}T${row.reservation.slotStart}+07:00`)
      || Number.MIN_SAFE_INTEGER;
  }

  const latestKotTime = row.invoice.kots.reduce<string | null>(
    (latest, kot) => !latest || (kot.orderedAt && kot.orderedAt > latest) ? kot.orderedAt : latest,
    null,
  );
  return Date.parse(latestKotTime ?? `${row.reservation.reservationDate}T${row.reservation.slotStart}+07:00`)
    || Number.MIN_SAFE_INTEGER;
}

function billingRowId(row: BillingRow) {
  return row.kind === 'SESSION' ? row.reservation.id : row.order.id;
}

/** @trace UC13, UC14 */
export default function RestaurantBillingPage() {
  const [reservations, setReservations] = useState<DatBanResponse[]>([]);
  const [invoices, setInvoices] = useState<SessionInvoiceMap>({});
  const [roomOrders, setRoomOrders] = useState<DonMonResponse[]>([]);
  const [keyword, setKeyword] = useState('');
  const [orderType, setOrderType] = useState<OrderTypeFilter>('');
  const [status, setStatus] = useState<StatusFilter>('');
  const [selectedDate, setSelectedDate] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState('');
  const [detailRow, setDetailRow] = useState<BillingRow | null>(null);
  const [chargingId, setChargingId] = useState('');
  const { confirm, confirmModal } = useConfirm();

  const loadData = useCallback(async (silent = false) => {
    if (silent) setRefreshing(true);
    setError('');
    try {
      const [seated, completed, roomPage] = await Promise.all([
        restaurantService.getStaffReservations({ status: 'SEATED', reservationDate: selectedDate || undefined, page: 0, size: 50 }),
        restaurantService.getStaffReservations({ status: 'COMPLETED', reservationDate: selectedDate || undefined, page: 0, size: 50 }),
        restaurantService.getBillingOrdersPage({ orderType: 'ROOM_SERVICE', page: 0, size: 50 }),
      ]);
      const sessionMap = new Map<string, DatBanResponse>();
      [...seated.content, ...completed.content].forEach((reservation) => sessionMap.set(reservation.id, reservation));
      const sessionList = Array.from(sessionMap.values());
      const invoiceEntries = await Promise.all(sessionList.map(async (reservation) => {
        const invoice = await restaurantService.getSessionInvoice(reservation.id);
        return [reservation.id, invoice] as const;
      }));
      setReservations(sessionList);
      setInvoices(Object.fromEntries(invoiceEntries));
      setRoomOrders(roomPage.content);
    } catch (err) {
      setError(getErrorMessage(err) || 'Không thể tải dữ liệu thanh toán nhà hàng.');
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [selectedDate]);

  useEffect(() => {
    const initialLoad = window.setTimeout(() => void loadData(), 0);
    const timer = window.setInterval(() => void loadData(true), 20000);
    const unsubscribe = restaurantService.subscribeKitchenStream({
      onCreated: (order) => { if (order.orderType === 'DINE_IN' || order.orderType === 'ROOM_SERVICE') void loadData(true); },
      onUpdated: (order) => { if (order.orderType === 'DINE_IN' || order.orderType === 'ROOM_SERVICE') void loadData(true); },
    });
    return () => {
      window.clearTimeout(initialLoad);
      window.clearInterval(timer);
      unsubscribe();
    };
  }, [loadData]);

  const rows = useMemo<BillingRow[]>(() => {
    const query = keyword.trim();
    const matchesSelectedDate = (value: string | null | undefined) => {
      if (!value) return false;
      const date = value.slice(0, 10);
      return !selectedDate || date === selectedDate;
    };
    const sessionRows: SessionRow[] = reservations
      .filter((reservation) => !query || sessionMatches(reservation, query))
      .filter((reservation) => !status || status === reservation.status)
      .filter(() => orderType !== 'ROOM_SERVICE')
      .map((reservation) => ({ kind: 'SESSION', reservation, invoice: invoices[reservation.id] }))
      .filter((row): row is SessionRow => Boolean(row.invoice));
    const roomRows: RoomRow[] = roomOrders
      .filter((order) => matchesSelectedDate(order.orderedAt))
      .filter((order) => !query || roomMatches(order, query))
      .filter(() => orderType !== 'DINE_IN')
      .filter((order) => !status || (status === 'PENDING_ROOM' && !order.folioCharged) || (status === 'CHARGED_ROOM' && order.folioCharged))
      .map((order) => ({ kind: 'ROOM_SERVICE', order }));
    return [...sessionRows, ...roomRows].sort((left, right) => {
      // [UC13, UC14] Thu ngân xử lý trước các khoản còn thu/ghi Folio; các dòng không còn cần xử lý đi sau theo thời gian giảm dần.
      const leftPriority = billingPriority(left);
      const rightPriority = billingPriority(right);
      const priorityDifference = leftPriority - rightPriority;
      if (priorityDifference !== 0) return priorityDifference;

      const timestampDifference = billingTimestamp(right, leftPriority === 1) - billingTimestamp(left, leftPriority === 1);
      return timestampDifference || billingRowId(left).localeCompare(billingRowId(right));
    });
  }, [invoices, keyword, orderType, reservations, roomOrders, selectedDate, status]);

  const totalPages = Math.max(1, Math.ceil(rows.length / PAGE_SIZE));
  const currentPage = Math.min(page, totalPages - 1);
  const visibleRows = rows.slice(currentPage * PAGE_SIZE, (currentPage + 1) * PAGE_SIZE);

  // Thanh toán trong modal: cập nhật ngay hóa đơn đang mở rồi tải lại danh sách (trạng thái phiên có thể đổi sang COMPLETED)
  const handleInvoiceChange = useCallback((invoice: HoaDonPhienBanResponse) => {
    setInvoices((current) => ({ ...current, [invoice.datBanId]: invoice }));
    void loadData(true);
  }, [loadData]);

  const chargeToRoom = async (order: DonMonResponse) => {
    const accepted = await confirm({
      title: 'Ghi nợ vào phòng?',
      description: <>
        <span>Đơn <b>{order.orderCode || '—'}</b> sẽ được ghi vào folio của <b>{sourceLabel(order)}</b>.</span><br />
        <span>Người liên hệ đơn lưu trú: <b>{order.roomContactName || '—'}</b></span><br />
        <span>Số điện thoại: <b>{order.roomContactPhoneMasked || '—'}</b></span><br />
        <span>Mã đặt phòng: <b>{order.bookingCode || '—'}</b> · Trả phòng dự kiến: <b>{order.roomCheckOutDate || '—'}</b></span><br />
        <span>Tổng cần ghi nợ: <b>{formatVnd(order.totalAmount)}</b></span>
      </>,
      confirmLabel: 'Ghi nợ phòng',
      cancelLabel: 'Hủy',
    });
    if (!accepted) return;
    setChargingId(order.id);
    try {
      await restaurantService.chargeOrderToRoom(order.id);
      await loadData(true);
    } catch (err) {
      setError(getErrorMessage(err) || 'Không thể ghi nợ phòng.');
    } finally {
      setChargingId('');
    }
  };

  return (
    <div className="space-y-5">
      {confirmModal}
      <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Dịch vụ nhà hàng</p>
          <h1 className="text-2xl font-black text-navy-900">Thanh toán nhà hàng</h1>
        </div>
      </div>

      <div className="flex flex-col gap-3 rounded-sm bg-white p-4 shadow-soft xl:flex-row xl:items-center">
        <Input aria-label="Tìm kiếm hóa đơn hoặc đơn hàng" value={keyword} onChange={(event) => { setKeyword(event.target.value); setPage(0); }} placeholder="Tìm mã phiên, mã đơn, bàn, phòng..." icon={<Search size={16} />} className="min-w-0 flex-1" />
        <Select aria-label="Loại dữ liệu" value={orderType} onChange={(event) => { setOrderType(event.target.value as OrderTypeFilter); setPage(0); }} className="xl:w-48">
          {ORDER_TYPE_OPTIONS.map((option) => <option key={option.value || 'ALL'} value={option.value}>{option.label}</option>)}
        </Select>
        <Select aria-label="Trạng thái" value={status} onChange={(event) => { setStatus(event.target.value as StatusFilter); setPage(0); }} className="xl:w-52">
          {STATUS_OPTIONS.map((option) => <option key={option.value || 'ALL'} value={option.value}>{option.label}</option>)}
        </Select>
        <Input aria-label="Ngày" type="date" value={selectedDate} onChange={(event) => { setSelectedDate(event.target.value); setPage(0); }} className="xl:w-40" />
        {selectedDate && <Button variant="outline" onClick={() => { setSelectedDate(''); setPage(0); }}>Xóa lọc</Button>}
        <Button variant="dark" loading={refreshing} onClick={() => void loadData(true)}><RefreshCw size={16} /> Làm mới</Button>
      </div>

      {error && <Alert onClose={() => setError('')}><div className="flex items-center justify-between gap-3"><span>{error}</span><Button size="sm" variant="outline" onClick={() => void loadData(true)}>Thử lại</Button></div></Alert>}

      {loading ? <Loading label="Đang tải dữ liệu thanh toán..." /> : (
        <section className="overflow-hidden rounded-sm bg-white shadow-soft">
          <div className="flex items-center justify-between border-b border-cream-200 px-4 py-3"><p className="text-sm font-semibold text-ink-500">Tìm thấy <span className="font-black text-navy-900">{rows.length}</span> dòng</p><p className="text-xs font-semibold text-ink-400">Trang {currentPage + 1}/{totalPages}</p></div>
          <Table className="min-w-[980px] text-left">
            <TableHeader className="bg-cream-50 text-[11px] uppercase tracking-wider text-ink-500"><TableRow><TableHead>Mã hóa đơn/đơn</TableHead><TableHead>Loại</TableHead><TableHead>Bàn/phòng</TableHead><TableHead>Thời gian</TableHead><TableHead>Trạng thái</TableHead><TableHead>Tổng tiền</TableHead><TableHead className="text-right">Thao tác</TableHead></TableRow></TableHeader>
            <TableBody>
              {visibleRows.length === 0 ? <TableRow><TableCell colSpan={7} className="py-10 text-center text-sm font-semibold text-ink-400">Không có dữ liệu phù hợp.</TableCell></TableRow> : visibleRows.map((row) => row.kind === 'SESSION' ? (
                <SessionTableRow key={`session-${row.reservation.id}`} row={row} onDetails={() => setDetailRow(row)} />
              ) : (
                <RoomTableRow key={`room-${row.order.id}`} row={row} charging={chargingId === row.order.id} onDetails={() => setDetailRow(row)} onCharge={() => void chargeToRoom(row.order)} />
              ))}
            </TableBody>
          </Table>
          <div className="px-4 pb-4"><Pagination page={currentPage} size={PAGE_SIZE} total={rows.length} onChange={setPage} /></div>
        </section>
      )}

      {detailRow?.kind === 'SESSION' && <SessionInvoiceModal invoice={invoices[detailRow.reservation.id] ?? detailRow.invoice} onInvoiceChange={handleInvoiceChange} onClose={() => setDetailRow(null)} />}
      {detailRow?.kind === 'ROOM_SERVICE' && <BillingDetailModal order={detailRow.order} onClose={() => setDetailRow(null)} />}
    </div>
  );
}

function SessionTableRow({ row, onDetails }: { row: SessionRow; onDetails: () => void }) {
  const { reservation, invoice } = row;
  return <TableRow className="align-top"><TableCell className="font-mono text-xs font-bold text-navy-900">{reservation.id.slice(0, 8)}</TableCell><TableCell><Badge tone="gold">Dùng tại nhà hàng</Badge></TableCell><TableCell><p className="font-bold text-navy-900">{reservation.tableNumber ? `Bàn ${reservation.tableNumber}` : 'Chưa gán bàn'}</p><p className="text-xs text-ink-500">{reservation.contactName}</p></TableCell><TableCell><p className="font-semibold text-navy-900">{reservation.reservationDate}</p><p className="text-xs text-ink-500">{reservation.slotStart} - {reservation.slotEnd}</p></TableCell><TableCell><div className="flex flex-col items-start gap-1"><Badge tone={reservation.status === 'SEATED' ? 'green' : 'slate'}>{reservationStatusLabel(reservation.status)}</Badge>{invoice.paymentStatus && <Badge tone={sessionPaymentTone(invoice.paymentStatus)}>{SESSION_PAYMENT_LABELS[invoice.paymentStatus]}</Badge>}</div></TableCell><TableCell className="font-black text-gold-700">{formatVnd(invoice.totalAmount)}</TableCell><TableCell><div className="flex justify-end gap-2"><Button size="sm" variant="ghost" onClick={onDetails}><Eye size={15} /> Chi tiết</Button>{isSessionSettled(invoice) ? <span className="px-2 py-1.5 text-xs font-bold text-ink-400">Đã xử lý</span> : <Button size="sm" variant="outline" disabled={invoice.totalAmount <= 0} onClick={onDetails}><CreditCard size={15} /> Thanh toán</Button>}</div></TableCell></TableRow>;
}

function RoomTableRow({ row, charging, onDetails, onCharge }: { row: RoomRow; charging: boolean; onDetails: () => void; onCharge: () => void }) {
  const { order } = row;
  const time = compactTime(order.orderedAt);
  return <TableRow className="align-top"><TableCell className="font-mono text-xs font-black text-gold-700">{order.orderCode || '—'}</TableCell><TableCell><Badge tone="blue">{orderTypeLabel(order.orderType)}</Badge></TableCell><TableCell className="font-bold text-navy-900">{sourceLabel(order)}</TableCell><TableCell><p className="font-semibold text-navy-900">{time.date}</p><p className="text-xs text-ink-500">{time.time}</p></TableCell><TableCell><Badge tone={paymentTone(order)}>{paymentLabel(order)}</Badge></TableCell><TableCell className="font-black text-gold-700">{formatVnd(order.totalAmount)}</TableCell><TableCell><div className="flex justify-end gap-2"><Button size="sm" variant="ghost" onClick={onDetails}><Eye size={15} /> Chi tiết</Button>{order.chargeToRoom && !order.folioCharged ? <Button size="sm" loading={charging} onClick={onCharge}><CreditCard size={15} /> Ghi nợ</Button> : order.folioCharged ? <span className="px-2 py-1.5 text-xs font-bold text-ink-400">Đã xử lý</span> : <Button size="sm" variant="outline" disabled>Thanh toán</Button>}</div></TableCell></TableRow>;
}

function SessionInvoiceModal({ invoice, onInvoiceChange, onClose }: { invoice: HoaDonPhienBanResponse; onInvoiceChange: (invoice: HoaDonPhienBanResponse) => void; onClose: () => void }) {
  return <Modal open title="Chi tiết hóa đơn phiên bàn" subtitle={`${invoice.tableNumber ? `Bàn ${invoice.tableNumber}` : 'Dùng tại nhà hàng'} · ${reservationStatusLabel(invoice.sessionStatus)}`} onClose={onClose} size="lg"><div className="space-y-4"><div className="grid gap-3 sm:grid-cols-4"><DetailBlock label="Nguồn" value={invoice.tableNumber ? `Bàn ${invoice.tableNumber}` : 'Dùng tại nhà hàng'} hint={invoice.zone ?? undefined} /><DetailBlock label="Trạng thái phiên" value={reservationStatusLabel(invoice.sessionStatus)} /><DetailBlock label="Số KOT" value={String(invoice.kots.length)} /><DetailBlock label="Tổng hóa đơn" value={formatVnd(invoice.totalAmount)} hint={invoice.paymentStatus ? SESSION_PAYMENT_LABELS[invoice.paymentStatus] : undefined} /></div>{invoice.kots.length === 0 ? <p className="rounded-sm bg-cream-50 p-4 text-sm font-semibold text-ink-500">Phiên chưa có KOT. Tổng tiền: {formatVnd(0)}.</p> : invoice.kots.map((kot) => <div key={kot.id} className="rounded-sm border border-cream-200 p-3"><div className="flex items-center justify-between gap-2"><div><p className="font-black text-navy-900">{kot.orderCode || '—'}</p><p className="text-xs text-ink-500">{kot.orderedAt ? new Date(kot.orderedAt).toLocaleString('vi-VN') : '—'} · {kotStatusLabel(kot.status)}</p></div><p className="font-black text-gold-700">{formatVnd(kot.totalAmount)}</p></div><div className="mt-3 divide-y divide-cream-100">{kot.items.map((item) => <div key={item.id} className="flex justify-between gap-3 py-2 text-sm"><span className="font-semibold text-navy-900">{item.monAnName} ×{item.quantity} · {formatVnd(item.unitPrice)}</span><span>{formatVnd(item.lineTotal)}</span></div>)}</div></div>)}<SessionInvoicePaymentPanel key={invoice.datBanId} invoice={invoice} onInvoiceChange={onInvoiceChange} /></div></Modal>;
}

function BillingDetailModal({ order, onClose }: { order: DonMonResponse; onClose: () => void }) {
  const time = compactTime(order.orderedAt);
  return <Modal open title={`Chi tiết đơn ${order.orderCode || '—'}`} subtitle={`${orderTypeLabel(order.orderType)} - ${sourceLabel(order)}`} onClose={onClose} size="lg"><div className="space-y-5"><div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4"><DetailBlock label="Nguồn" value={sourceLabel(order)} hint={order.bookingCode ? `Mã đặt phòng ${order.bookingCode}` : undefined} /><DetailBlock label="Thời gian" value={`${time.date}${time.time ? ` ${time.time}` : ''}`} /><DetailBlock label="Trạng thái" value={<Badge tone={paymentTone(order)}>{paymentLabel(order)}</Badge>} /><DetailBlock label="Tổng tiền" value={formatVnd(order.totalAmount)} /></div>{order.note && <div className="rounded-sm bg-cream-50 p-3"><p className="text-xs font-bold uppercase tracking-wider text-ink-400">Ghi chú đơn</p><p className="mt-1 text-sm text-ink-700">{order.note}</p></div>}<div className="overflow-hidden rounded-sm border border-cream-200"><Table className="text-left"><TableHeader className="bg-cream-50 text-[11px] uppercase tracking-wider text-ink-500"><TableRow><TableHead>Món ăn</TableHead><TableHead className="w-24 text-right">SL</TableHead><TableHead className="w-36 text-right">Thành tiền</TableHead></TableRow></TableHeader><TableBody>{order.items.map((item) => <TableRow key={item.id}><TableCell><p className="font-bold text-navy-900">{item.monAnName}</p>{item.note && <p className="mt-1 text-xs text-ink-500">Ghi chú món: {item.note}</p>}</TableCell><TableCell className="text-right font-bold">×{item.quantity}</TableCell><TableCell className="text-right font-bold text-gold-700">{formatVnd(item.lineTotal)}</TableCell></TableRow>)}</TableBody></Table></div></div></Modal>;
}

function DetailBlock({ label, value, hint }: { label: string; value: string | React.ReactNode; hint?: string }) {
  return <div className="rounded-sm border border-cream-200 bg-white p-3"><p className="text-xs font-bold uppercase tracking-wider text-ink-400">{label}</p><div className="mt-1 text-sm font-black text-navy-900">{value}</div>{hint && <p className="mt-1 text-xs text-ink-500">{hint}</p>}</div>;
}
