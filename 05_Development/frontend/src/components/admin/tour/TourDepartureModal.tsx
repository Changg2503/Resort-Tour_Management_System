/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import { Loading } from '@/components/common/Feedback';
import { Input, Select } from '@/components/common/Field';
import { useConfirm } from '@/components/common/ConfirmModal';
import { formatTime } from '@/lib/tourFormat';
import {
  attendanceOverdueAdminText,
  describeAttendanceOverdue,
  formatActualDuration,
  formatActualTime,
  todayIso,
} from '@/lib/departureStatus';
import { adminTourService } from '../../../services/adminTourService';
import { getErrorMessage } from '../../../services/http';
import { formatDate } from '../../../lib/format';
import PATH from '../../../configs/path';
import { Table, TableBody, TableHeader } from '../../../components/ui/table';
import type {
  DepartureStatus,
  HuongDanVienResponse,
  LichKhoiHanhResponse,
  TourResponse,
} from '../../../types';

const DEPARTURE_STATUS: Record<DepartureStatus, { text: string; tone: 'green' | 'amber' | 'blue' | 'slate' | 'red' }> = {
  SCHEDULED: { text: 'Mở bán', tone: 'green' },
  FULL: { text: 'Hết chỗ', tone: 'amber' },
  DEPARTED: { text: 'Đã khởi hành', tone: 'blue' },
  COMPLETED: { text: 'Đã hoàn thành', tone: 'slate' },
  CANCELLED: { text: 'Đã hủy', tone: 'red' },
};

// Trạng thái bán của tour là trạng thái hiệu lực cho toàn bộ lịch khởi hành.
const TOUR_INACTIVE_STATUS = { text: 'Ngừng bán', tone: 'slate' as const };

/**
 * UC04: thời điểm khởi hành đang chọn trên form (ngày + giờ) theo đồng hồ máy.
 * Trả null khi chưa chọn ngày hoặc giá trị không hợp lệ.
 */
function departureMoment(date: string, time: string): Date | null {
  if (!date) return null;
  const d = new Date(`${date}T${time || '00:00'}:00`);
  return Number.isNaN(d.getTime()) ? null : d;
}

/** Kiểm tra lịch khởi hành đã quá giờ khởi hành chưa. */
function isDepartureExpired(departureDate: string, departureTime: string | null): boolean {
  const timeStr = departureTime ?? '00:00:00';
  return new Date(`${departureDate}T${timeStr}`) < new Date();
}

/** Trả về badge hiển thị phù hợp cho 1 lịch khởi hành. */
function getDepartureBadge(
  d: LichKhoiHanhResponse,
  isActive: boolean,
): { text: string; tone: 'green' | 'amber' | 'blue' | 'slate' | 'red' } {
  if (!isActive) return TOUR_INACTIVE_STATUS;
  // UC17 (BR17-12, BR17-13): quá hạn điểm danh — nhãn nêu rõ lý do (không có khách / chưa điểm danh / tất cả vắng)
  const quaHan = describeAttendanceOverdue(d);
  if (quaHan) {
    return quaHan.badge as { text: string; tone: 'green' | 'amber' | 'blue' | 'slate' | 'red' };
  }
  // Các status đã chốt giữ nguyên nhãn thật
  if (d.status === 'DEPARTED' || d.status === 'COMPLETED' || d.status === 'CANCELLED') {
    return DEPARTURE_STATUS[d.status];
  }
  // SCHEDULED / FULL nhưng đã qua giờ khởi hành → HDV chưa đóng danh sách điểm danh (UC17)
  if (isDepartureExpired(d.departureDate, d.departureTime ?? null)) {
    return { text: 'Quá giờ, chưa khởi hành', tone: 'amber' };
  }
  return DEPARTURE_STATUS[d.status];
}

interface FormState {
  departureDate: string;
  departureTime: string;
  capacity: string;
  guideId: string;
  status: DepartureStatus;
}

const EMPTY: FormState = { departureDate: '', departureTime: '08:00', capacity: '20', guideId: '', status: 'SCHEDULED' };

interface Props {
  tour: TourResponse | null;
  onClose: () => void;
  onChanged: () => void;
}

/** UC04 — Lịch khởi hành (tồn kho chỗ) + phân công hướng dẫn viên (BR-LEGAL-17, BR-LEGAL-19). */
export default function TourDepartureModal({ tour, onClose, onChanged }: Props) {
  const [departures, setDepartures] = useState<LichKhoiHanhResponse[]>([]);
  const [guides, setGuides] = useState<HuongDanVienResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [editingId, setEditingId] = useState<string | null>(null); // 'new' = thêm mới
  const [form, setForm] = useState<FormState>(EMPTY);
  const [saving, setSaving] = useState(false);
  const { confirm, confirmModal } = useConfirm();

  const load = useCallback(async () => {
    if (!tour) return;
    setLoading(true);
    try {
      const detail = await adminTourService.getChiTietTour(tour.id);
      setDepartures(detail.departures ?? []);
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [tour]);

  useEffect(() => {
    if (!tour) return;
    setEditingId(null);
    void load();
    adminTourService.getHuongDanVien().then(setGuides).catch(() => setGuides([]));
  }, [tour, load]);

  const startEdit = (d?: LichKhoiHanhResponse) => {
    if (!d) {
      setEditingId('new');
      setForm(EMPTY);
      return;
    }
    setEditingId(d.id);
    setForm({
      departureDate: d.departureDate,
      departureTime: formatTime(d.departureTime),
      capacity: String(d.capacity),
      guideId: d.guideId ?? '',
      status: d.status,
    });
  };

  const save = async () => {
    if (!tour || !editingId) return;
    if (!form.departureDate) return toast.error('Chọn ngày khởi hành');
    if (!(Number(form.capacity) >= 1)) return toast.error('Sức chứa tối thiểu 1');
    // UC04: lịch mới / lịch vừa đổi ngày-giờ phải khởi hành ở tương lai (19:00 ngày 15/10 không tạo được chuyến 08:00 cùng ngày)
    const truocDo = editingId !== 'new' ? departures.find((d) => d.id === editingId) : undefined;
    const doiNgayGio = !truocDo
      || form.departureDate !== truocDo.departureDate
      || form.departureTime !== formatTime(truocDo.departureTime);
    if (doiNgayGio) {
      const batDau = departureMoment(form.departureDate, form.departureTime);
      const khongLuuDuoc = editingId === 'new' ? 'Không thể thêm lịch mới' : 'Không thể lưu lịch khởi hành';
      if (form.departureTime && batDau && batDau.getTime() <= Date.now()) {
        return toast.error(`${khongLuuDuoc}, hãy chọn giờ muộn hơn hoặc đổi sang ngày khác.`);
      }
      if (!form.departureTime && form.departureDate < todayIso()) {
        return toast.error(`${khongLuuDuoc}, hãy chọn ngày từ hôm nay trở đi.`);
      }
    }
    if (editingId === 'new' && !form.guideId) {
      return toast.error('Vui lòng phân công hướng dẫn viên trước khi tạo lịch khởi hành');
    }
    const payload = {
      departureDate: form.departureDate,
      departureTime: form.departureTime ? `${form.departureTime}:00` : null,
      capacity: Number(form.capacity),
      guideId: form.guideId || null,
      status: form.status,
    };
    setSaving(true);
    try {
      if (editingId === 'new') {
        await adminTourService.taoLichKhoiHanh(tour.id, payload);
        toast.success('Đã thêm lịch khởi hành');
      } else {
        await adminTourService.capNhatLichKhoiHanh(editingId, payload);
        toast.success('Đã cập nhật lịch khởi hành');
      }
      setEditingId(null);
      await load();
      onChanged();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const remove = async (d: LichKhoiHanhResponse) => {
    const ok = await confirm({
      title: 'Xóa lịch khởi hành?',
      description: `Lịch ${formatDate(d.departureDate)} ${formatTime(d.departureTime)} sẽ bị xóa vĩnh viễn. Lịch đã có booking chỉ có thể chuyển sang "Đã hủy".`,
      confirmLabel: 'Xóa',
      tone: 'danger',
    });
    if (!ok) return;
    try {
      await adminTourService.xoaLichKhoiHanh(d.id);
      toast.success('Đã xóa lịch khởi hành');
      await load();
      onChanged();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  if (!tour) return null;

  const dangSua = editingId && editingId !== 'new' ? departures.find((d) => d.id === editingId) : undefined;
  /** HDV đã khởi hành / kết thúc tour. Chuyến "Đã khởi hành" cũ chưa có giờ thực tế vẫn cho hủy (BR17-13). */
  const daKhoiHanh =
    (dangSua?.status === 'DEPARTED' && !!dangSua.actualDepartureAt) || dangSua?.status === 'COMPLETED';
  /** UC17 (BR17-13): lý do cụ thể chuyến đang sửa quá hạn điểm danh. */
  const dangSuaQuaHan = dangSua ? describeAttendanceOverdue(dangSua) : null;
  const now = new Date();
  const today = todayIso();
  /** UC04: lịch mới hoặc lịch đang đổi ngày-giờ — chỉ khi đó mới cần thời điểm khởi hành ở tương lai. */
  const doiNgayGio = !dangSua
    || form.departureDate !== dangSua.departureDate
    || form.departureTime !== formatTime(dangSua.departureTime);
  const batDau = departureMoment(form.departureDate, form.departureTime);
  /** Thời điểm khởi hành đã chọn nằm trong quá khứ → không cho lưu. */
  const khoiHanhDaQua = !daKhoiHanh && doiNgayGio && (form.departureTime
    ? !!batDau && batDau.getTime() <= now.getTime()
    : !!form.departureDate && form.departureDate < today);

  return (
    <Modal
      open
      size="lg"
      title={`Lịch khởi hành — ${tour.name}`}
      subtitle={tour.code}
      onClose={onClose}
      footer={<Button variant="ghost" onClick={onClose}>Đóng</Button>}
    >
      {confirmModal}
      <div className="mb-4 flex justify-end">
        {editingId === null && <Button size="sm" onClick={() => startEdit()}>+ Thêm lịch</Button>}
      </div>

      {editingId !== null && (
        <div className="mb-5 rounded-xl bg-cream-50 p-4 ring-1 ring-cream-200">
          <p className="mb-3 text-sm font-bold text-navy-900">
            {editingId === 'new' ? 'Thêm lịch khởi hành' : 'Sửa lịch khởi hành'}
          </p>
          {/* Lưới 3 cột: mỗi ô đủ rộng cho ngày/giờ và tên HDV dài, không bị cắt chữ */}
          <div className="grid gap-x-3 gap-y-4 sm:grid-cols-2 lg:grid-cols-3">
            <Input label="Ngày khởi hành" required type="date" min={editingId === 'new' ? today : undefined}
              value={form.departureDate} onChange={(e) => setForm({ ...form, departureDate: e.target.value })} />
            <Input label="Giờ khởi hành" type="time" value={form.departureTime}
              min={doiNgayGio && form.departureDate === today ? now.toTimeString().slice(0, 5) : undefined}
              onChange={(e) => setForm({ ...form, departureTime: e.target.value })} />
            <Input label="Sức chứa" required type="number" min={1} max={500} value={form.capacity}
              onChange={(e) => setForm({ ...form, capacity: e.target.value })} />
            <Select label="Hướng dẫn viên" required={editingId === 'new'} value={form.guideId}
              wrapperClassName="lg:col-span-2"
              onChange={(e) => setForm({ ...form, guideId: e.target.value })}>
              <option value="">{editingId === 'new' ? '— Chọn hướng dẫn viên —' : '— Chưa phân công —'}</option>
              {guides.map((g) => (
                <option key={g.id} value={g.id}>{g.fullName}</option>
              ))}
            </Select>
            <Select label="Trạng thái" value={tour.isActive ? form.status : 'INACTIVE'}
              disabled={editingId === 'new' || !tour.isActive || daKhoiHanh}
              onChange={(e) => setForm({ ...form, status: e.target.value as DepartureStatus })}>
              {!tour.isActive && <option value="INACTIVE">Ngừng bán</option>}
              <option value="SCHEDULED">Mở bán</option>
              {form.status === 'FULL' && <option value="FULL">Hết chỗ (tự động)</option>}
              {/* UC17: "Đã khởi hành" / "Đã hoàn thành" do HDV cập nhật — chỉ hiển thị, không chọn được */}
              {dangSua?.status === 'DEPARTED' && <option value="DEPARTED">Đã khởi hành (HDV)</option>}
              {dangSua?.status === 'COMPLETED' && <option value="COMPLETED">Đã hoàn thành (HDV)</option>}
              <option value="CANCELLED">Đã hủy</option>
            </Select>
          </div>
          {(khoiHanhDaQua || dangSuaQuaHan || daKhoiHanh || guides.length === 0 || !tour.isActive) && (
            <div className="mt-3 space-y-1.5 text-xs leading-relaxed">
              {khoiHanhDaQua && (
                <p className="font-semibold text-red-600">
                  {editingId === 'new' ? 'Không thể thêm lịch mới' : 'Không thể lưu lịch khởi hành'}
                  {form.departureTime ? ', hãy chọn giờ muộn hơn hoặc đổi sang ngày khác.' : ', hãy chọn ngày từ hôm nay trở đi.'}
                </p>
              )}
              {dangSuaQuaHan && (
                <p className={`font-semibold ${dangSuaQuaHan.autoClosing ? 'text-ink-600' : 'text-red-700'}`}>
                  {attendanceOverdueAdminText(dangSuaQuaHan)}
                </p>
              )}
              {daKhoiHanh && (
                <p className="text-ink-400">
                  Chuyến đi đã khởi hành/hoàn thành — trạng thái do hướng dẫn viên cập nhật khi điểm danh, không đổi được ngày giờ.
                </p>
              )}
              {guides.length === 0 && (
                <p className="text-red-600">Chưa có tài khoản TOUR_GUIDE đang hoạt động để phân công; chưa thể tạo lịch mới.</p>
              )}
              {!tour.isActive && (
                <p className="text-ink-400">Lịch khởi hành đang theo trạng thái “Ngừng bán” của tour.</p>
              )}
            </div>
          )}
          <div className="mt-4 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button size="sm" variant="ghost" onClick={() => setEditingId(null)} disabled={saving}>Hủy</Button>
            <Button size="sm" onClick={save} loading={saving} disabled={khoiHanhDaQua}>
              {editingId === 'new' ? 'Thêm lịch khởi hành' : 'Lưu thay đổi'}
            </Button>
          </div>
        </div>
      )}

      {loading ? (
        <Loading />
      ) : departures.length === 0 ? (
        <p className="py-8 text-center text-sm text-ink-400">Tour chưa có lịch khởi hành nào.</p>
      ) : (
        <div className="rounded-xl ring-1 ring-cream-200">
          <Table className="min-w-3xl text-left">
            <TableHeader className="text-[11px] uppercase tracking-wider text-ink-400">
              <tr>
                <th className="px-3 py-2.5">Khởi hành</th>
                <th className="px-3 py-2.5">Đã đặt / Sức chứa</th>
                <th className="px-3 py-2.5">HDV</th>
                <th className="px-3 py-2.5">Trạng thái</th>
                <th className="px-3 py-2.5">Cập nhật từ HDV</th>
                <th className="px-3 py-2.5 text-right">Thao tác</th>
              </tr>
            </TableHeader>
            <TableBody className="divide-y divide-cream-200">
              {departures.map((d) => {
                const st = getDepartureBadge(d, tour.isActive);
                const quaHan = describeAttendanceOverdue(d);
                return (
                  <tr key={d.id} className="hover:bg-cream-50">
                    <td className="px-3 py-2.5 font-bold text-navy-900">
                      <button type="button" onClick={() => startEdit(d)}
                        className="underline-offset-2 hover:text-gold-700 hover:underline" title="Bấm để sửa lịch khởi hành">
                        {formatDate(d.departureDate)} {formatTime(d.departureTime)}
                      </button>
                    </td>
                    <td className="px-3 py-2.5">
                      <span className="font-bold text-navy-900">{d.bookedSeats}</span> / {d.capacity}
                      <span className="ml-1 text-xs text-ink-400">(còn {d.availableSlots})</span>
                    </td>
                    <td className="px-3 py-2.5 text-ink-600">{d.guideName ?? <span className="text-ink-400">—</span>}</td>
                    <td className="px-3 py-2.5"><Badge tone={st.tone}>{st.text}</Badge></td>
                    <td className="px-3 py-2.5 text-xs text-ink-600">
                      {d.actualDepartureAt || d.actualCompletionAt ? (
                        <div className="space-y-0.5">
                          {d.actualDepartureAt && (
                            <p>Khởi hành: <b className="text-navy-900">{formatActualTime(d.actualDepartureAt)}</b></p>
                          )}
                          {d.actualCompletionAt && (
                            <p>Hoàn thành: <b className="text-navy-900">{formatActualTime(d.actualCompletionAt)}</b></p>
                          )}
                          {d.actualDepartureAt && d.actualCompletionAt && (
                            <p className="text-ink-400">
                              Thời lượng: {formatActualDuration(d.actualDepartureAt, d.actualCompletionAt)}
                            </p>
                          )}
                        </div>
                      ) : quaHan ? (
                        <span
                          title={attendanceOverdueAdminText(quaHan)}
                          className={quaHan.autoClosing ? 'text-ink-600' : 'font-semibold text-red-700'}
                        >
                          {quaHan.shortNote}
                        </span>
                      ) : d.status === 'DEPARTED' ? (
                        <span className="text-ink-400">Chờ HDV đóng danh sách điểm danh</span>
                      ) : (
                        <span className="text-ink-400">—</span>
                      )}
                    </td>
                    <td className="px-3 py-2.5">
                      <div className="flex justify-end gap-1.5 text-xs font-bold">
                        <Link
                          to={`${PATH.ADMIN_TOUR_BOOKINGS}?tourId=${tour.id}&lichId=${d.id}`}
                          className="rounded-lg border border-cream-300 px-2.5 py-1.5 text-ink-600 hover:border-gold-400"
                        >
                          Khách ({d.bookedSeats})
                        </Link>
                        <button onClick={() => remove(d)}
                          className="rounded-lg border border-red-200 px-2.5 py-1.5 text-red-600 hover:bg-red-50">
                          Xóa
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </TableBody>
          </Table>
        </div>
      )}
    </Modal>
  );
}
