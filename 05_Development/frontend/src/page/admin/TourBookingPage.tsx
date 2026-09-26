/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import Button from '../../components/ui/Button';
import Badge from '../../components/ui/Badge';
import Modal from '../../components/ui/Modal';
import Pagination from '../../components/ui/Pagination';
import { EmptyState, Loading } from '../../components/ui/Feedback';
import { useConfirm } from '../../components/ui/ConfirmModal';
import { formatTime } from '../../components/tour/tourFormat';
import { adminTourService } from '../../services/adminTourService';
import { getErrorMessage } from '../../services/http';
import { formatDate, formatDateTime, formatNumber, formatVnd } from '../../lib/format';
import type { BookingStatus, DatTourResponse, TourResponse } from '../../types';

const PAGE_SIZE = 20;

type Tone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue';
const STATUS: Record<string, { text: string; tone: Tone }> = {
  PENDING: { text: 'Chờ xác nhận', tone: 'amber' },
  CONFIRMED: { text: 'Đã xác nhận', tone: 'green' },
  COMPLETED: { text: 'Hoàn thành', tone: 'blue' },
  CANCELLED: { text: 'Đã hủy', tone: 'red' },
  NO_SHOW: { text: 'Vắng mặt', tone: 'slate' },
};

/** Admin — danh sách khách đã đặt tour: thông tin khách hàng + thông tin đặt tour. */
export default function TourBookingPage() {
  const [params, setParams] = useSearchParams();
  const tourId = params.get('tourId') ?? '';
  const lichId = params.get('lichId') ?? '';
  const status = (params.get('status') ?? '') as BookingStatus | '';
  const fromDate = params.get('fromDate') ?? '';
  const toDate = params.get('toDate') ?? '';
  const keyword = params.get('q') ?? '';

  const [keywordInput, setKeywordInput] = useState(keyword);
  const [tours, setTours] = useState<TourResponse[]>([]);
  const [rows, setRows] = useState<DatTourResponse[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [detail, setDetail] = useState<DatTourResponse | null>(null);
  const [updating, setUpdating] = useState<string | null>(null);
  const { confirm, confirmModal } = useConfirm();

  useEffect(() => {
    adminTourService
      .getDanhSachTour({ page: 0, size: 100 })
      .then((res) => setTours(res.data ?? []))
      .catch(() => setTours([]));
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await adminTourService.getKhachDatTour({
        tourId: tourId || undefined,
        lichId: lichId || undefined,
        status: status || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
        keyword: keyword || undefined,
        page,
        size: PAGE_SIZE,
      });
      setRows(res.data ?? []);
      setTotal(res.total ?? 0);
    } catch (err) {
      toast.error(getErrorMessage(err));
      setRows([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [tourId, lichId, status, fromDate, toDate, keyword, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const setFilter = (key: string, value: string) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    // Đổi tour thì bỏ lọc theo lịch cũ
    if (key === 'tourId') next.delete('lichId');
    setParams(next);
    setPage(0);
  };

  const selectedTour = tours.find((t) => t.id === tourId);
  const selectedDeparture = selectedTour?.departures.find((d) => d.id === lichId);
  const pageGuests = useMemo(
    () => rows.filter((r) => r.status !== 'CANCELLED').reduce((sum, r) => sum + r.numParticipants, 0),
    [rows]
  );

  const changeStatus = async (b: DatTourResponse, next: BookingStatus) => {
    const label = STATUS[next]?.text ?? next;
    const ok = await confirm({
      title: `Chuyển booking ${b.bookingCode} sang "${label}"?`,
      description:
        next === 'CANCELLED'
          ? 'Số chỗ sẽ được hoàn lại cho lịch khởi hành. Nếu khách đã ghi nợ vào phòng, hệ thống ghi dòng hoàn tiền vào folio.'
          : undefined,
      confirmLabel: label,
      tone: next === 'CANCELLED' ? 'danger' : 'primary',
    });
    if (!ok) return;
    setUpdating(b.id);
    try {
      // Admin chỉ được đặt CONFIRMED hoặc CANCELLED — COMPLETED/NO_SHOW do HDV update
      const updated = await adminTourService.adminCapNhatTrangThai(b.id, next);
      toast.success('Đã cập nhật trạng thái booking');
      if (detail?.id === b.id) setDetail(updated);
      void load();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setUpdating(null);
    }
  };

  /**
   * Admin chỉ thấy: PENDING → Xác nhận | PENDING/CONFIRMED → Hủy.
   * COMPLETED và NO_SHOW do Hướng dẫn viên cập nhật sau chuyến đi.
   */
  const actionsFor = (b: DatTourResponse) => {
    if (b.status === 'PENDING') return [['CONFIRMED', 'Xác nhận'], ['CANCELLED', 'Hủy']] as const;
    if (b.status === 'CONFIRMED') return [['CANCELLED', 'Hủy']] as const;
    return [] as const;
  };

  return (
    <div className="space-y-6">
      {confirmModal}
      <div>
        <h1 className="text-2xl font-black text-navy-900">Khách đặt tour</h1>
        <p className="mt-1 text-sm text-ink-400">
          {formatNumber(total)} booking · trang này {formatNumber(pageGuests)} khách (không tính booking đã hủy)
        </p>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          setFilter('q', keywordInput.trim());
        }}
        className="grid gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 sm:grid-cols-2 lg:grid-cols-[2fr_1.5fr_1fr_1fr_1fr_auto]"
      >
        <FilterField label="Tìm khách / booking">
          <input
            value={keywordInput}
            onChange={(e) => setKeywordInput(e.target.value)}
            placeholder="Mã booking, tên, SĐT, email…"
            className={INPUT}
          />
        </FilterField>
        <FilterField label="Tour">
          <select value={tourId} onChange={(e) => setFilter('tourId', e.target.value)} className={INPUT}>
            <option value="">Tất cả tour</option>
            {tours.map((t) => (
              <option key={t.id} value={t.id}>{t.code} — {t.name}</option>
            ))}
          </select>
        </FilterField>
        <FilterField label="Trạng thái">
          <select value={status} onChange={(e) => setFilter('status', e.target.value)} className={INPUT}>
            <option value="">Tất cả</option>
            {Object.entries(STATUS).map(([k, v]) => (
              <option key={k} value={k}>{v.text}</option>
            ))}
          </select>
        </FilterField>
        <FilterField label="Khởi hành từ">
          <input type="date" value={fromDate} onChange={(e) => setFilter('fromDate', e.target.value)} className={INPUT} />
        </FilterField>
        <FilterField label="Đến ngày">
          <input type="date" value={toDate} onChange={(e) => setFilter('toDate', e.target.value)} className={INPUT} />
        </FilterField>
        <div className="flex items-end">
          <Button type="submit" variant="dark" className="w-full">Lọc</Button>
        </div>
      </form>

      {lichId && (
        <div className="flex items-center gap-2 text-sm">
          <Badge tone="gold">
            Lịch {selectedDeparture ? `${formatDate(selectedDeparture.departureDate)} ${formatTime(selectedDeparture.departureTime)}` : 'đã chọn'}
          </Badge>
          <button className="text-xs font-bold text-ink-400 hover:text-red-600" onClick={() => setFilter('lichId', '')}>
            Bỏ lọc lịch ×
          </button>
        </div>
      )}

      {loading ? (
        <Loading />
      ) : rows.length === 0 ? (
        <EmptyState title="Chưa có booking phù hợp" description="Thử đổi bộ lọc hoặc chọn tour khác." />
      ) : (
        <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
          <div className="scroll-thin overflow-x-auto">
            <table className="w-full min-w-6xl text-left text-sm">
              <thead className="bg-cream-100 text-[11px] uppercase tracking-wider text-ink-400">
                <tr>
                  <Th>Booking</Th>
                  <Th>Khách hàng (tài khoản)</Th>
                  <Th>Người liên hệ</Th>
                  <Th>Tour & lịch khởi hành</Th>
                  <Th>Số khách</Th>
                  <Th>Thanh toán</Th>
                  <Th>Trạng thái</Th>
                  <Th className="text-right">Thao tác</Th>
                </tr>
              </thead>
              <tbody className="divide-y divide-cream-200">
                {rows.map((b) => {
                  const st = STATUS[b.status] ?? { text: b.status, tone: 'slate' as Tone };
                  return (
                    <tr key={b.id} className="align-top transition hover:bg-cream-50">
                      <Td>
                        <p className="font-mono text-xs font-black text-navy-900">{b.bookingCode}</p>
                        <p className="mt-0.5 text-xs text-ink-400">{formatDateTime(b.createdAt)}</p>
                      </Td>
                      <Td>
                        <p className="font-bold text-navy-900">{b.customerName ?? '—'}</p>
                        <p className="text-xs text-ink-400">{b.customerEmail}</p>
                        {b.customerPhone && <p className="text-xs text-ink-400">{b.customerPhone}</p>}
                      </Td>
                      <Td>
                        <p className="font-semibold text-navy-900">{b.contactName}</p>
                        <p className="text-xs text-ink-400">{b.contactPhone ?? '—'}</p>
                      </Td>
                      <Td>
                        <p className="font-bold text-navy-900">{b.tourName}</p>
                        <p className="text-xs text-ink-400">
                          {formatDate(b.departureDate)} {formatTime(b.departureTime)}
                          {b.guideName ? ` · HDV ${b.guideName}` : ''}
                        </p>
                      </Td>
                      <Td><span className="font-bold text-navy-900">{b.numParticipants}</span> người</Td>
                      <Td>
                        <p className="font-bold text-gold-700">{formatVnd(b.totalAmount)}</p>
                        <p className="text-xs text-ink-400">
                          {b.chargeToRoom ? `Ghi nợ phòng ${b.datPhongBookingCode ?? ''}` : 'Trực tuyến'}
                        </p>
                      </Td>
                      <Td><Badge tone={st.tone}>{st.text}</Badge></Td>
                      <Td className="text-right">
                        <div className="flex flex-wrap justify-end gap-1.5">
                          <SmallBtn onClick={() => setDetail(b)}>Chi tiết</SmallBtn>
                          {actionsFor(b).map(([next, label]) => (
                            <SmallBtn
                              key={next}
                              tone={next === 'CANCELLED' ? 'danger' : 'default'}
                              disabled={updating === b.id}
                              onClick={() => changeStatus(b, next)}
                            >
                              {label}
                            </SmallBtn>
                          ))}
                          {/* CONFIRMED: nhắc admin rằng HDV sẽ update kết quả sau chuyến đi */}
                          {b.status === 'CONFIRMED' && (
                            <span className="text-[10px] text-ink-400 italic w-full text-right mt-0.5">
                              HDV cập nhật sau chuyến đi
                            </span>
                          )}
                        </div>
                      </Td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <div className="px-4 pb-4">
            <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
          </div>
        </div>
      )}

      {detail && (
        <Modal
          open
          title={`Booking ${detail.bookingCode}`}
          subtitle={detail.tourName}
          onClose={() => setDetail(null)}
          footer={<Button variant="ghost" onClick={() => setDetail(null)}>Đóng</Button>}
        >
          <div className="grid gap-5 sm:grid-cols-2">
            <DetailGroup title="Khách hàng">
              <DetailRow label="Họ tên">{detail.customerName ?? '—'}</DetailRow>
              <DetailRow label="Email">{detail.customerEmail ?? '—'}</DetailRow>
              <DetailRow label="SĐT tài khoản">{detail.customerPhone ?? '—'}</DetailRow>
              <DetailRow label="Người liên hệ">{detail.contactName}</DetailRow>
              <DetailRow label="SĐT liên hệ">{detail.contactPhone ?? '—'}</DetailRow>
            </DetailGroup>
            <DetailGroup title="Thông tin đặt tour">
              <DetailRow label="Tour">{detail.tourName} ({detail.tourCode})</DetailRow>
              <DetailRow label="Khởi hành">
                {formatDate(detail.departureDate)} {formatTime(detail.departureTime)}
              </DetailRow>
              <DetailRow label="Điểm hẹn">{detail.meetingPoint ?? '—'}</DetailRow>
              <DetailRow label="HDV">{detail.guideName ?? 'Chưa phân công'}</DetailRow>
              <DetailRow label="Số khách">{detail.numParticipants} × {formatVnd(detail.unitPrice)}</DetailRow>
              <DetailRow label="Tổng tiền">
                <span className="font-black text-gold-700">{formatVnd(detail.totalAmount)}</span>
              </DetailRow>
              <DetailRow label="Thanh toán">
                {detail.chargeToRoom ? `Ghi nợ phòng ${detail.datPhongBookingCode ?? ''}` : 'Trực tuyến'}
              </DetailRow>
              <DetailRow label="Trạng thái">
                <Badge tone={STATUS[detail.status]?.tone ?? 'slate'}>{STATUS[detail.status]?.text ?? detail.status}</Badge>
              </DetailRow>
              <DetailRow label="Ngày đặt">{formatDateTime(detail.createdAt)}</DetailRow>
              {detail.cancelledAt && <DetailRow label="Ngày hủy">{formatDateTime(detail.cancelledAt)}</DetailRow>}
              {detail.qrTicketCode && <DetailRow label="Mã vé">{detail.qrTicketCode}</DetailRow>}
            </DetailGroup>
          </div>
        </Modal>
      )}
    </div>
  );
}

const INPUT =
  'w-full rounded-xl border border-cream-300 px-3 py-2.5 text-sm focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15';

function FilterField({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">{label}</label>
      {children}
    </div>
  );
}

function Th({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <th className={`whitespace-nowrap px-4 py-3 font-bold ${className}`}>{children}</th>;
}

function Td({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <td className={`px-4 py-3 text-ink-600 ${className}`}>{children}</td>;
}

function SmallBtn({
  children,
  onClick,
  disabled,
  tone = 'default',
}: {
  children: ReactNode;
  onClick: () => void;
  disabled?: boolean;
  tone?: 'default' | 'danger';
}) {
  const cls =
    tone === 'danger'
      ? 'border-red-200 text-red-600 hover:bg-red-50'
      : 'border-cream-300 text-ink-600 hover:border-gold-400 hover:text-navy-900';
  return (
    <button
      onClick={onClick}
      disabled={disabled}
      className={`whitespace-nowrap rounded-lg border px-2.5 py-1.5 text-xs font-bold transition disabled:opacity-50 ${cls}`}
    >
      {children}
    </button>
  );
}

function DetailGroup({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div>
      <p className="mb-2 text-xs font-bold uppercase tracking-wider text-ink-400">{title}</p>
      <dl className="space-y-2 rounded-xl bg-cream-50 p-4 text-sm ring-1 ring-cream-200">{children}</dl>
    </div>
  );
}

function DetailRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex justify-between gap-3">
      <dt className="shrink-0 text-ink-400">{label}</dt>
      <dd className="text-right font-semibold text-navy-900">{children}</dd>
    </div>
  );
}
