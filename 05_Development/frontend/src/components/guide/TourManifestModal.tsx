/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { toast } from 'sonner';
import {
  AlertTriangle,
  BedDouble,
  Cake,
  CalendarClock,
  Check,
  Lock,
  MessageSquareText,
  NotebookPen,
  Phone,
  Search,
  Timer,
  Users,
  X,
} from 'lucide-react';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import { Loading } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import { formatTime } from '@/lib/tourFormat';
import { formatDate } from '@/lib/format';
import {
  ATTENDANCE_GRACE_MINUTES,
  DEPARTURE_STATUS_LABEL,
  canCompleteTour,
  formatActualDuration,
  formatActualTime,
  formatTimeLeft,
  isAttendanceOpen,
  isBeforeDepartureDay,
  isPastAttendanceDeadline,
} from '@/lib/departureStatus';
import tourGuideService from '@/services/tourGuideService';
import type { AttendanceStatus } from '@/services/tourGuideService';
import { getErrorMessage, toApiError } from '@/services/http';
import type { DatTourResponse, KhachThamGiaTourResponse, LichKhoiHanhResponse, ParticipantAttendance } from '@/types';

interface Props {
  /** Chuyến đi đang mở danh sách đoàn khách (null = đóng hộp thoại). */
  departure: LichKhoiHanhResponse | null;
  onClose: () => void;
  /** Gọi lại khi trạng thái chuyến đi thay đổi để trang lịch trình tải lại. */
  onChanged: () => void;
}

type Filter = 'ALL' | 'PENDING' | 'COMPLETED' | 'NO_SHOW';

const NOTE_MAX = 500;

/** Tuổi tròn tính đến hôm nay từ ngày sinh yyyy-MM-dd. */
const tinhTuoi = (dob: string) => {
  const sinh = new Date(dob);
  const nay = new Date();
  const tuoi = nay.getFullYear() - sinh.getFullYear();
  const chuaQuaSinhNhat = nay.getMonth() < sinh.getMonth() || (nay.getMonth() === sinh.getMonth() && nay.getDate() < sinh.getDate());
  return chuaQuaSinhNhat ? tuoi - 1 : tuoi;
};
const soNguoi = (list: DatTourResponse[]) => list.reduce((sum, m) => sum + (m.numParticipants ?? 0), 0);

/** Số khách Có mặt / Vắng mặt / Chưa điểm danh của một đơn — theo từng người nếu đơn có danh sách người tham gia. */
const demKhach = (m: DatTourResponse) => {
  const ds = m.participants ?? [];
  if (ds.length === 0) {
    const n = m.numParticipants ?? 0;
    return { coMat: m.status === 'COMPLETED' ? n : 0, vangMat: m.status === 'NO_SHOW' ? n : 0, chua: m.status === 'CONFIRMED' ? n : 0 };
  }
  return {
    coMat: ds.filter((k) => k.attendanceStatus === 'PRESENT').length,
    vangMat: ds.filter((k) => k.attendanceStatus === 'ABSENT').length,
    chua: ds.filter((k) => !k.attendanceStatus).length,
  };
};

/**
 * UC17 — Danh sách đoàn khách.
 * Trước ngày khởi hành: chỉ xem. Từ 00:00 ngày khởi hành đến giờ khởi hành + 30 phút: điểm danh Có mặt / Vắng mặt,
 * ghi chú điểm danh, đóng danh sách điểm danh & khởi hành (cần ít nhất 1 khách Có mặt). Sau đó: kết thúc tour.
 */
export default function TourManifestModal({ departure, onClose, onChanged }: Props) {
  const [chuyenDi, setChuyenDi] = useState<LichKhoiHanhResponse | null>(departure);
  const [manifest, setManifest] = useState<DatTourResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [busyIds, setBusyIds] = useState<string[]>([]);
  const [actionLoading, setActionLoading] = useState(false);
  const [noteDrafts, setNoteDrafts] = useState<Record<string, string>>({});
  const [editingNote, setEditingNote] = useState<string | null>(null);
  const [highlightIds, setHighlightIds] = useState<string[]>([]);
  const [filter, setFilter] = useState<Filter>('ALL');
  const [keyword, setKeyword] = useState('');
  /** Đồng hồ cập nhật mỗi 30 giây để khóa thao tác đúng hạn điểm danh (BR17-12). */
  const [now, setNow] = useState(() => Date.now());
  const { confirm, confirmModal } = useConfirm();

  const departureId = departure?.id ?? null;

  const loadManifest = useCallback(async () => {
    if (!departureId) return;
    setLoading(true);
    try {
      const data = await tourGuideService.getTourManifest(departureId);
      setManifest(data);
      setNoteDrafts(Object.fromEntries(data.map((d) => [d.id, d.attendanceNote ?? ''])));
    } catch (err) {
      toast.error('Không tải được danh sách đoàn khách: ' + getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [departureId]);

  useEffect(() => {
    setChuyenDi(departure);
    setHighlightIds([]);
    setFilter('ALL');
    setKeyword('');
    setEditingNote(null);
    void loadManifest();
  }, [departure, loadManifest]);

  useEffect(() => {
    if (!departure) return;
    setNow(Date.now());
    const timer = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, [departure]);

  const tongKet = useMemo(() => {
    const coMat = manifest.filter((m) => m.status === 'COMPLETED');
    const vangMat = manifest.filter((m) => m.status === 'NO_SHOW');
    const chua = manifest.filter((m) => m.status === 'CONFIRMED');
    const khach = manifest.map(demKhach);
    const tong = (key: 'coMat' | 'vangMat' | 'chua') => khach.reduce((sum, k) => sum + k[key], 0);
    return {
      tongDon: manifest.length,
      tongKhach: soNguoi(manifest),
      daDiemDanh: coMat.length + vangMat.length,
      donCoMat: coMat.length,
      donVangMat: vangMat.length,
      donChua: chua.length,
      khachCoMat: tong('coMat'),
      khachVangMat: tong('vangMat'),
      khachChua: tong('chua'),
      idsChua: chua.map((m) => m.id),
    };
  }, [manifest]);

  const hienThi = useMemo(() => {
    const q = keyword.trim().toLowerCase();
    return manifest.filter((m) => {
      if (filter === 'PENDING' && m.status !== 'CONFIRMED') return false;
      if (filter === 'COMPLETED' && m.status !== 'COMPLETED') return false;
      if (filter === 'NO_SHOW' && m.status !== 'NO_SHOW') return false;
      if (!q) return true;
      return [
        m.contactName, m.contactPhone, m.bookingCode, m.roomNumber,
        ...(m.participants ?? []).flatMap((k) => [k.fullName, k.phone]),
      ]
        .filter(Boolean)
        .some((v) => String(v).toLowerCase().includes(q));
    });
  }, [manifest, filter, keyword]);

  if (!departure || !chuyenDi) return null;

  const daHuy = chuyenDi.status === 'CANCELLED';
  const chuaDenNgay = isBeforeDepartureDay(chuyenDi.departureDate);
  const dangMoDiemDanh = isAttendanceOpen(chuyenDi) && !daHuy;
  /** BR17-12: quá giờ khởi hành + 30 phút thì khóa điểm danh, hệ thống tự đóng danh sách. */
  const quaHan = isPastAttendanceDeadline(chuyenDi.attendanceDeadline, now);
  /** Được thao tác: danh sách còn mở, đã tới ngày khởi hành (BR17-11) và chưa quá hạn điểm danh (BR17-12). */
  const duocThaoTac = dangMoDiemDanh && !chuaDenNgay && !quaHan;
  const choKetThuc = canCompleteTour(chuyenDi) && !chuaDenNgay;
  /** Đã điểm danh hết: phải có ít nhất 1 đơn VÀ không còn đơn nào chưa điểm danh. */
  const daDiemDanhHet = tongKet.tongDon > 0 && tongKet.donChua === 0;
  /** BR17-13: không có khách Có mặt thì không thể khởi hành. */
  const coKhachCoMat = tongKet.donCoMat > 0;
  const duocDongDanhSach = daDiemDanhHet && coKhachCoMat;
  const hanDiemDanh = formatActualTime(chuyenDi.attendanceDeadline);
  const conLai = formatTimeLeft(chuyenDi.attendanceDeadline, now);
  const statusLabel = DEPARTURE_STATUS_LABEL[chuyenDi.status];
  const insuranceInfo = manifest.find((m) => m.insuranceInfo)?.insuranceInfo;
  const tienDo = tongKet.tongDon === 0 ? 100 : Math.round((tongKet.daDiemDanh / tongKet.tongDon) * 100);

  const setBusy = (ids: string[], busy: boolean) =>
    setBusyIds((prev) => (busy ? [...prev, ...ids] : prev.filter((id) => !ids.includes(id))));

  const capNhatDon = (updated: DatTourResponse) =>
    setManifest((prev) => prev.map((m) => (m.id === updated.id ? { ...m, ...updated } : m)));

  const diemDanh = async (item: DatTourResponse, status: AttendanceStatus) => {
    if (item.status === status) return;
    setBusy([item.id], true);
    try {
      capNhatDon(await tourGuideService.diemDanh(item.id, status));
      setHighlightIds((ids) => ids.filter((id) => id !== item.id));
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setBusy([item.id], false);
    }
  };

  const diemDanhKhach = async (item: DatTourResponse, khach: KhachThamGiaTourResponse, status: ParticipantAttendance) => {
    if (khach.attendanceStatus === status) return;
    setBusy([khach.id], true);
    try {
      capNhatDon(await tourGuideService.diemDanhKhach(item.id, khach.id, status));
      setHighlightIds((ids) => ids.filter((id) => id !== item.id));
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setBusy([khach.id], false);
    }
  };

  /** Đánh dấu Có mặt cho những người trong đoàn chưa điểm danh (không ghi đè người đã đánh Vắng). */
  const coMatCaDoan = async (item: DatTourResponse) => {
    const chua = (item.participants ?? []).filter((k) => !k.attendanceStatus);
    if (chua.length === 0) return;
    const ids = chua.map((k) => k.id);
    setBusy(ids, true);
    try {
      for (const k of chua) capNhatDon(await tourGuideService.diemDanhKhach(item.id, k.id, 'PRESENT'));
      setHighlightIds((h) => h.filter((id) => id !== item.id));
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setBusy(ids, false);
    }
  };

  const coMatTatCaConLai = async () => {
    const ids = tongKet.idsChua;
    if (ids.length === 0) return;
    const ok = await confirm({
      title: `Đánh dấu “Có mặt” cho ${tongKet.khachChua} khách còn lại?`,
      description: `Áp dụng cho ${tongKet.khachChua} khách chưa điểm danh. Bạn vẫn có thể đổi từng khách trước khi đóng danh sách.`,
      confirmLabel: 'Đánh dấu có mặt',
    });
    if (!ok) return;
    setBusy(ids, true);
    let loi = 0;
    for (const id of ids) {
      const don = manifest.find((m) => m.id === id);
      const chuaDiemDanh = (don?.participants ?? []).filter((k) => !k.attendanceStatus);
      try {
        if (chuaDiemDanh.length === 0) {
          capNhatDon(await tourGuideService.diemDanh(id, 'COMPLETED'));
        } else {
          // Chỉ điểm danh người chưa điểm danh — không ghi đè khách đã đánh Vắng mặt
          for (const k of chuaDiemDanh) capNhatDon(await tourGuideService.diemDanhKhach(id, k.id, 'PRESENT'));
        }
      } catch {
        loi += 1;
      }
    }
    setBusy(ids, false);
    setHighlightIds([]);
    if (loi > 0) toast.error(`${loi} đơn chưa cập nhật được, vui lòng thử lại.`);
    else toast.success(`Đã đánh dấu có mặt ${tongKet.khachChua} khách`);
  };

  const luuGhiChu = async (item: DatTourResponse) => {
    const draft = (noteDrafts[item.id] ?? '').trim();
    setEditingNote(null);
    if (draft === (item.attendanceNote ?? '')) return;
    setBusy([item.id], true);
    try {
      const updated = await tourGuideService.capNhatGhiChuDiemDanh(item.id, draft);
      capNhatDon(updated);
      setNoteDrafts((d) => ({ ...d, [item.id]: updated.attendanceNote ?? '' }));
      toast.success('Đã lưu ghi chú điểm danh');
    } catch (err) {
      toast.error(getErrorMessage(err));
      setNoteDrafts((d) => ({ ...d, [item.id]: item.attendanceNote ?? '' }));
    } finally {
      setBusy([item.id], false);
    }
  };

  const dongDanhSach = async () => {
    const ok = await confirm({
      title: 'Đóng danh sách điểm danh & khởi hành?',
      description: (
        <>
          Có mặt: <b>{tongKet.donCoMat} đơn ({tongKet.khachCoMat} khách)</b> · Vắng mặt:{' '}
          <b>{tongKet.donVangMat} đơn ({tongKet.khachVangMat} khách)</b>.
          <br />
          Sau khi đóng, không thể sửa kết quả điểm danh. Chuyến đi chuyển sang “Đã khởi hành” với thời gian hiện tại.
        </>
      ),
      confirmLabel: 'Đóng danh sách & Khởi hành',
    });
    if (!ok) return;
    setActionLoading(true);
    try {
      const updated = await tourGuideService.dongDanhSachDiemDanh(chuyenDi.id);
      setChuyenDi(updated);
      setHighlightIds([]);
      setEditingNote(null);
      toast.success(`Đã khởi hành lúc ${formatActualTime(updated.actualDepartureAt)}`);
      onChanged();
    } catch (err) {
      const apiErr = toApiError(err);
      if (Array.isArray(apiErr.data)) {
        setHighlightIds(apiErr.data.map(String));
        setFilter('PENDING');
      }
      toast.error(apiErr.message);
      await loadManifest();
    } finally {
      setActionLoading(false);
    }
  };

  const ketThucTour = async () => {
    const ok = await confirm({
      title: 'Kết thúc tour?',
      description: `Chuyến đi chuyển sang “Đã hoàn thành” với thời gian hiện tại. Hệ thống gửi lời mời đánh giá cho ${tongKet.donCoMat} đơn có mặt.`,
      confirmLabel: 'Kết thúc tour',
    });
    if (!ok) return;
    setActionLoading(true);
    try {
      const updated = await tourGuideService.hoanThanhChuyenDi(chuyenDi.id);
      setChuyenDi(updated);
      toast.success(`Tour đã hoàn thành lúc ${formatActualTime(updated.actualCompletionAt)}`);
      onChanged();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setActionLoading(false);
    }
  };

  const footer = (
    <div className="flex w-full flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
      <p className="hidden text-xs text-ink-400 sm:block">
        {duocThaoTac && tongKet.tongDon === 0 && 'Chuyến đi không có khách trong danh sách — không thể khởi hành.'}
        {duocThaoTac && tongKet.donChua > 0 && `Còn ${tongKet.donChua}/${tongKet.tongDon} đơn chưa điểm danh.`}
        {duocThaoTac && daDiemDanhHet && !coKhachCoMat
          && `Cả ${tongKet.donVangMat}/${tongKet.tongDon} đơn đều Vắng mặt — chưa thể khởi hành.`}
        {duocThaoTac && duocDongDanhSach && 'Đã điểm danh đủ — có thể đóng danh sách và khởi hành.'}
        {choKetThuc && 'Đang trong tour — bấm “Kết thúc tour” khi hoàn tất hành trình.'}
      </p>
      <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        <Button variant="ghost" onClick={onClose}>
          Đóng
        </Button>
        {duocThaoTac && (
          <Button onClick={dongDanhSach} loading={actionLoading} disabled={!duocDongDanhSach || loading || busyIds.length > 0}>
            Đóng danh sách & Khởi hành
          </Button>
        )}
        {choKetThuc && (
          <Button variant="dark" onClick={ketThucTour} loading={actionLoading}>
            Kết thúc tour
          </Button>
        )}
      </div>
    </div>
  );

  const FILTERS: { key: Filter; label: string; count: number }[] = [
    { key: 'ALL', label: 'Tất cả', count: tongKet.tongDon },
    { key: 'PENDING', label: 'Chưa điểm danh', count: tongKet.donChua },
    { key: 'COMPLETED', label: 'Có mặt', count: tongKet.donCoMat },
    { key: 'NO_SHOW', label: 'Vắng mặt', count: tongKet.donVangMat },
  ];

  return (
    <Modal
      open
      size="lg"
      title={`Danh sách đoàn khách — ${chuyenDi.tourName ?? 'Tour'}`}
      subtitle={`Khởi hành ${formatDate(chuyenDi.departureDate)} lúc ${formatTime(chuyenDi.departureTime) || '--:--'}`}
      onClose={onClose}
      footer={footer}
    >
      {confirmModal}

      {/* Trạng thái chuyến đi */}
      <div className="flex flex-wrap items-center gap-x-4 gap-y-2 text-sm">
        <Badge tone={statusLabel.tone}>{statusLabel.text}</Badge>
        {chuyenDi.actualDepartureAt && (
          <span className="text-ink-600">
            Khởi hành thực tế <b className="text-navy-900">{formatActualTime(chuyenDi.actualDepartureAt)}</b>
          </span>
        )}
        {chuyenDi.actualCompletionAt && (
          <span className="text-ink-600">
            Hoàn thành <b className="text-navy-900">{formatActualTime(chuyenDi.actualCompletionAt)}</b>
            {' · '}
            {formatActualDuration(chuyenDi.actualDepartureAt, chuyenDi.actualCompletionAt)}
          </span>
        )}
      </div>

      {/* Thông báo chế độ */}
      {chuaDenNgay && !daHuy && (
        <Notice tone="blue" icon={<CalendarClock size={16} />}>
          Chưa đến ngày khởi hành. Bạn đang xem danh sách khách — điểm danh và cập nhật tour mở từ{' '}
          <b>00:00 ngày {formatDate(chuyenDi.departureDate)}</b>.
        </Notice>
      )}
      {duocThaoTac && hanDiemDanh && (
        <Notice tone="amber" icon={<Timer size={16} />}>
          Hạn điểm danh: <b>{hanDiemDanh}</b>
          {conLai && <> (còn {conLai})</>}
          {chuyenDi.departureTime && <> — {ATTENDANCE_GRACE_MINUTES} phút sau giờ khởi hành</>}. Quá hạn, hệ thống tự
          đóng danh sách: khách chưa điểm danh được ghi nhận Vắng mặt. Cần ít nhất 1 khách Có mặt để khởi hành.
        </Notice>
      )}
      {dangMoDiemDanh && !chuaDenNgay && quaHan && (
        coKhachCoMat ? (
          <Notice tone="slate" icon={<Lock size={16} />}>
            Đã quá hạn điểm danh ({hanDiemDanh}) và chuyến có <b>{tongKet.donCoMat} đơn Có mặt</b> — hệ thống đang tự
            đóng danh sách, {tongKet.donChua} đơn chưa điểm danh sẽ được ghi nhận Vắng mặt. Vui lòng tải lại sau ít phút.
          </Notice>
        ) : tongKet.tongDon === 0 ? (
          <Notice tone="red" icon={<AlertTriangle size={16} />}>
            Đã quá hạn điểm danh ({hanDiemDanh}) và chuyến đi <b>không có khách nào</b> trong danh sách điểm danh nên
            không thể khởi hành. Vui lòng liên hệ Quản trị viên để hủy chuyến.
          </Notice>
        ) : tongKet.donChua > 0 ? (
          <Notice tone="red" icon={<AlertTriangle size={16} />}>
            Đã quá hạn điểm danh ({hanDiemDanh}): còn <b>{tongKet.donChua}/{tongKet.tongDon} đơn chưa điểm danh</b> và
            chưa có khách nào Có mặt nên chuyến đi không khởi hành được. Vui lòng liên hệ Quản trị viên để xử lý.
          </Notice>
        ) : (
          <Notice tone="red" icon={<AlertTriangle size={16} />}>
            Đã quá hạn điểm danh ({hanDiemDanh}): <b>cả {tongKet.donVangMat}/{tongKet.tongDon} đơn đều Vắng mặt</b>,
            không có khách Có mặt nên chuyến đi không khởi hành được. Vui lòng liên hệ Quản trị viên để hủy chuyến.
          </Notice>
        )
      )}
      {/* {!dangMoDiemDanh && !daHuy && (
        <Notice tone="slate" icon={<Lock size={16} />}>
          Danh sách điểm danh đã đóng — chỉ xem.
        </Notice>
      )} */}
      {daHuy && (
        <Notice tone="red" icon={<Lock size={16} />}>
          Chuyến đi đã bị hủy — chỉ xem.
        </Notice>
      )}

      {/* Tổng quan điểm danh */}
      <div className="mt-4 grid grid-cols-2 gap-2 sm:grid-cols-4">
        <StatTile label="Tổng" value={tongKet.tongKhach} sub={`${tongKet.tongDon} đơn`} />
        <StatTile label="Có mặt" value={tongKet.khachCoMat} sub={`${tongKet.donCoMat} đơn`} tone="green" />
        <StatTile label="Vắng mặt" value={tongKet.khachVangMat} sub={`${tongKet.donVangMat} đơn`} tone="red" />
        <StatTile label="Chưa điểm danh" value={tongKet.khachChua} sub={`${tongKet.donChua} đơn`} tone="amber" />
      </div>
      <div className="mt-3 flex items-center gap-3">
        <div className="h-2 flex-1 overflow-hidden rounded-full bg-cream-200">
          <div className="h-full rounded-full bg-gold-500 transition-all" style={{ width: `${tienDo}%` }} />
        </div>
        <span className="shrink-0 text-xs font-bold text-navy-900">
          {tongKet.daDiemDanh}/{tongKet.tongDon} đơn
        </span>
      </div>
      {insuranceInfo && (
        <p className="mt-2 text-xs text-ink-400">
          <span className="font-bold text-ink-600">Bảo hiểm:</span> {insuranceInfo}
        </p>
      )}

      {/* Công cụ: lọc, tìm kiếm, thao tác nhanh */}
      <div className="sticky -top-5 z-10 -mx-6 mt-4 flex flex-col gap-2 border-y border-cream-200 bg-white/95 px-6 py-3 backdrop-blur md:flex-row md:items-center md:justify-between">
        <div className="flex flex-wrap gap-1.5">
          {FILTERS.map((f) => (
            <button
              key={f.key}
              type="button"
              onClick={() => setFilter(f.key)}
              className={`rounded-full px-3 py-1 text-xs font-bold transition ${filter === f.key ? 'bg-navy-900 text-white' : 'bg-cream-100 text-ink-600 hover:bg-cream-200'
                }`}
            >
              {f.label} <span className="opacity-70">({f.count})</span>
            </button>
          ))}
        </div>
        <div className="flex items-center gap-2">
          <label className="relative block flex-1 md:w-56 md:flex-none">
            <Search size={14} className="pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2 text-ink-400" />
            <input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Tìm tên, SĐT, mã đơn, phòng"
              className="w-full rounded-lg border border-cream-300 py-1.5 pl-8 pr-3 text-sm focus:border-gold-500 focus:outline-none"
            />
          </label>
          {duocThaoTac && tongKet.donChua > 0 && (
            <Button size="sm" variant="outline" onClick={coMatTatCaConLai} disabled={busyIds.length > 0}>
              <Check size={14} /> Có mặt tất cả
            </Button>
          )}
        </div>
      </div>

      {/* Danh sách khách */}
      {loading ? (
        <Loading label="Đang tải danh sách đoàn khách…" />
      ) : manifest.length === 0 ? (
        <p className="py-10 text-center text-sm text-ink-400">Chuyến đi này chưa có khách nào.</p>
      ) : hienThi.length === 0 ? (
        <p className="py-10 text-center text-sm text-ink-400">Không có khách phù hợp.</p>
      ) : (
        <ul className="mt-3 space-y-3">
          {hienThi.map((item) => {
            const coMat = item.status === 'COMPLETED';
            const vangMat = item.status === 'NO_SHOW';
            const noiBat = highlightIds.includes(item.id);
            const dangXuLy = busyIds.includes(item.id);
            const stt = manifest.indexOf(item) + 1;
            const dangSuaGhiChu = editingNote === item.id;
            const dsKhach = item.participants ?? [];
            const coDanhSachKhach = dsKhach.length > 0;
            const nguoiDatThamGia = dsKhach.some((k) => k.isBooker);
            const dem = demKhach(item);
            const tongDoan = dem.coMat + dem.vangMat + dem.chua;
            const doanDangXuLy = dangXuLy || dsKhach.some((k) => busyIds.includes(k.id));
            return (
              <li
                key={item.id}
                className={`overflow-hidden rounded-xl bg-white ring-1 transition ${noiBat ? 'ring-2 ring-amber-400' : 'ring-cream-200'}`}
              >
                {/* Đầu thẻ: thông tin đơn + tiến độ điểm danh của đoàn */}
                <div
                  className={`flex flex-wrap items-center gap-x-3 gap-y-2 border-b px-4 py-2.5 ${noiBat
                    ? 'border-amber-200 bg-amber-50'
                    : coMat
                      ? 'border-emerald-100 bg-emerald-50/60'
                      : vangMat
                        ? 'border-red-100 bg-red-50/60'
                        : 'border-cream-200 bg-cream-50'
                    }`}
                >
                  <span className="flex h-6 min-w-6 items-center justify-center rounded-md bg-navy-900 px-1.5 text-[11px] font-bold text-white">
                    {stt}
                  </span>
                  <div className="min-w-0 flex-1">
                    <p className="flex flex-wrap items-baseline gap-x-2">
                      {coDanhSachKhach
                        ? <span className="font-mono text-sm font-bold text-navy-900">{item.bookingCode}</span>
                        : <>
                          <span className="font-bold text-navy-900">{item.contactName}</span>
                          <span className="font-mono text-[11px] text-ink-400">{item.bookingCode}</span>
                        </>}
                    </p>
                    <div className="mt-0.5 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-ink-600">
                      <span className="inline-flex items-center gap-1"><Users size={12} /> {item.numParticipants} khách</span>
                      {coDanhSachKhach && !nguoiDatThamGia && (
                        <span>Người đặt: <b className="text-navy-900">{item.contactName}</b></span>
                      )}
                      {item.contactPhone && !nguoiDatThamGia && (
                        <a href={`tel:${item.contactPhone}`} className="inline-flex items-center gap-1 hover:text-gold-700">
                          <Phone size={12} /> {item.contactPhone}
                        </a>
                      )}
                      {item.roomNumber && (
                        <span className="inline-flex items-center gap-1"><BedDouble size={12} /> Phòng {item.roomNumber}</span>
                      )}
                    </div>
                  </div>

                  {coDanhSachKhach ? (
                    <div className="flex items-center gap-2">
                      <TienDoDoan coMat={dem.coMat} vangMat={dem.vangMat} tong={tongDoan} />
                      {duocThaoTac && dem.chua > 0 && (
                        <Button size="sm" variant="outline" onClick={() => coMatCaDoan(item)} disabled={doanDangXuLy}>
                          <Check size={14} /> Cả đoàn có mặt
                        </Button>
                      )}
                    </div>
                  ) : duocThaoTac ? (
                    <div role="radiogroup" aria-label={`Điểm danh ${item.contactName}`} className="inline-flex shrink-0 overflow-hidden rounded-lg ring-1 ring-cream-300">
                      <AttendanceButton active={coMat} disabled={dangXuLy} tone="green" onClick={() => diemDanh(item, 'COMPLETED')}>
                        <Check size={14} /> Có mặt
                      </AttendanceButton>
                      <AttendanceButton active={vangMat} disabled={dangXuLy} tone="red" onClick={() => diemDanh(item, 'NO_SHOW')}>
                        <X size={14} /> Vắng mặt
                      </AttendanceButton>
                    </div>
                  ) : (
                    <Badge tone={coMat ? 'green' : vangMat ? 'red' : 'amber'}>
                      {coMat ? 'Có mặt' : vangMat ? 'Vắng mặt' : 'Chưa điểm danh'}
                    </Badge>
                  )}
                </div>

                {/* UC16/UC17: từng người tham gia — điểm danh riêng từng khách */}
                {coDanhSachKhach && (
                  <ol className="divide-y divide-cream-100">
                    {dsKhach.map((k) => {
                      const trangThai = k.attendanceStatus;
                      return (
                        <li key={k.id} className="flex items-center gap-3 px-4 py-2.5">
                          <span
                            className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-xs font-bold ${trangThai === 'PRESENT'
                              ? 'bg-emerald-600 text-white'
                              : trangThai === 'ABSENT'
                                ? 'bg-red-600 text-white'
                                : 'bg-cream-100 text-ink-600 ring-1 ring-cream-300'
                              }`}
                            aria-hidden
                          >
                            {trangThai === 'PRESENT' ? <Check size={14} strokeWidth={3} /> : trangThai === 'ABSENT' ? <X size={14} strokeWidth={3} /> : k.sortOrder}
                          </span>
                          <div className="min-w-0 flex-1">
                            <p className="flex flex-wrap items-center gap-1.5 text-sm font-semibold text-navy-900">
                              <span className={trangThai === 'ABSENT' ? 'text-ink-400 line-through decoration-red-400' : undefined}>{k.fullName}</span>
                              {k.isBooker && (
                                <span className="rounded-full bg-sky-500/12 px-1.5 py-px text-[10px] font-bold text-sky-700">Người đặt</span>
                              )}
                            </p>
                            {(k.phone || k.dateOfBirth) && (
                              <div className="flex flex-wrap gap-x-3 text-xs text-ink-600">
                                {k.phone && (
                                  <a href={`tel:${k.phone}`} className="inline-flex items-center gap-1 hover:text-gold-700">
                                    <Phone size={11} /> {k.phone}
                                  </a>
                                )}
                                {k.dateOfBirth && (
                                  <span className="inline-flex items-center gap-1">
                                    <Cake size={11} /> {tinhTuoi(k.dateOfBirth)} tuổi
                                  </span>
                                )}
                              </div>
                            )}
                          </div>
                          {duocThaoTac ? (
                            <div role="radiogroup" aria-label={`Điểm danh ${k.fullName}`} className="inline-flex shrink-0 overflow-hidden rounded-lg ring-1 ring-cream-300">
                              <AttendanceButton compact active={trangThai === 'PRESENT'} disabled={busyIds.includes(k.id)}
                                tone="green" label={`${k.fullName} có mặt`} onClick={() => diemDanhKhach(item, k, 'PRESENT')}>
                                <Check size={14} /> <span className="hidden sm:inline">Có mặt</span>
                              </AttendanceButton>
                              <AttendanceButton compact active={trangThai === 'ABSENT'} disabled={busyIds.includes(k.id)}
                                tone="red" label={`${k.fullName} vắng mặt`} onClick={() => diemDanhKhach(item, k, 'ABSENT')}>
                                <X size={14} /> <span className="hidden sm:inline">Vắng</span>
                              </AttendanceButton>
                            </div>
                          ) : (
                            <Badge tone={trangThai === 'PRESENT' ? 'green' : trangThai === 'ABSENT' ? 'red' : 'amber'} className="shrink-0">
                              {trangThai === 'PRESENT' ? 'Có mặt' : trangThai === 'ABSENT' ? 'Vắng' : 'Chưa'}
                            </Badge>
                          )}
                        </li>
                      );
                    })}
                  </ol>
                )}

                {/* Ghi chú của khách (BR17-7) và ghi chú điểm danh của HDV */}
                {(item.specialRequests?.trim() || item.attendanceNote || duocThaoTac) && (
                  <div className="space-y-2 border-t border-cream-100 px-4 py-2.5">
                    {item.specialRequests?.trim() && (
                      <div className="flex gap-2 rounded-lg bg-gold-100/70 px-3 py-2 text-sm text-gold-800">
                        <MessageSquareText size={15} className="mt-0.5 shrink-0" />
                        <p className="whitespace-pre-wrap break-words">
                          <span className="font-bold">Khách ghi chú: </span>
                          {item.specialRequests}
                        </p>
                      </div>
                    )}
                    {duocThaoTac && dangSuaGhiChu ? (
                      <div>
                        <textarea
                          autoFocus
                          rows={2}
                          maxLength={NOTE_MAX}
                          value={noteDrafts[item.id] ?? ''}
                          onChange={(e) => setNoteDrafts((d) => ({ ...d, [item.id]: e.target.value }))}
                          onBlur={() => void luuGhiChu(item)}
                          placeholder="VD: Khách đến trễ 10 phút, đi 3/4 người…"
                          className="w-full rounded-lg border border-cream-300 px-3 py-2 text-sm focus:border-gold-500 focus:outline-none"
                        />
                        <p className="text-right text-[11px] text-ink-400">
                          {(noteDrafts[item.id] ?? '').length}/{NOTE_MAX} · tự lưu khi rời ô nhập
                        </p>
                      </div>
                    ) : item.attendanceNote ? (
                      <div className="flex items-start gap-2 text-sm text-ink-600">
                        <NotebookPen size={15} className="mt-0.5 shrink-0 text-ink-400" />
                        <p className="flex-1 whitespace-pre-wrap break-words">
                          <span className="font-bold text-navy-900">Ghi chú điểm danh: </span>
                          {item.attendanceNote}
                        </p>
                        {duocThaoTac && (
                          <button type="button" onClick={() => setEditingNote(item.id)} className="shrink-0 text-xs font-bold text-gold-700 hover:underline">
                            Sửa
                          </button>
                        )}
                      </div>
                    ) : (
                      duocThaoTac && (
                        <button
                          type="button"
                          onClick={() => setEditingNote(item.id)}
                          className="inline-flex items-center gap-1 text-xs font-bold text-ink-400 hover:text-gold-700"
                        >
                          <NotebookPen size={13} /> Thêm ghi chú điểm danh
                        </button>
                      )
                    )}
                  </div>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </Modal>
  );
}

/** Tiến độ điểm danh của đoàn: thanh 2 màu + “2/3 có mặt · 1 vắng”. */
function TienDoDoan({ coMat, vangMat, tong }: { coMat: number; vangMat: number; tong: number }) {
  const chua = tong - coMat - vangMat;
  const pct = (n: number) => `${tong === 0 ? 0 : (n / tong) * 100}%`;
  return (
    <div className="flex min-w-[7.5rem] flex-col gap-1" aria-label={`Có mặt ${coMat}, vắng ${vangMat}, chưa điểm danh ${chua} trên ${tong} khách`}>
      <div className="flex h-1.5 overflow-hidden rounded-full bg-cream-200">
        <div className="h-full bg-emerald-500 transition-all" style={{ width: pct(coMat) }} />
        <div className="h-full bg-red-400 transition-all" style={{ width: pct(vangMat) }} />
      </div>
      <p className="text-[11px] font-semibold text-ink-600">
        {chua > 0
          ? <><span className="text-amber-700">Còn {chua}/{tong} chưa điểm danh</span></>
          : <><span className="text-emerald-700">{coMat}/{tong} có mặt</span>{vangMat > 0 && <> · <span className="text-red-700">{vangMat} vắng</span></>}</>}
      </p>
    </div>
  );
}

function AttendanceButton({
  active,
  disabled,
  tone,
  onClick,
  children,
  compact,
  label,
}: {
  active: boolean;
  disabled: boolean;
  tone: 'green' | 'red';
  onClick: () => void;
  children: ReactNode;
  /** Nút gọn trên dòng khách (chỉ còn biểu tượng trên màn hình hẹp) — cần `label` cho trình đọc màn hình. */
  compact?: boolean;
  label?: string;
}) {
  const activeCls = tone === 'green' ? 'bg-emerald-600 text-white' : 'bg-red-600 text-white';
  const idleCls =
    tone === 'green' ? 'bg-white text-emerald-700 hover:bg-emerald-50' : 'bg-white text-red-700 hover:bg-red-50';
  return (
    <button
      type="button"
      role="radio"
      aria-checked={active}
      aria-label={label}
      title={label}
      disabled={disabled}
      onClick={onClick}
      className={`inline-flex ${compact ? 'h-8 min-w-9 px-2.5' : 'min-w-[6.5rem] px-3 py-2'} items-center justify-center gap-1 text-xs font-bold transition disabled:opacity-60 ${active ? activeCls : idleCls
        }`}
    >
      {children}
    </button>
  );
}

const STAT_TONES = {
  slate: 'bg-cream-50 text-navy-900 ring-cream-200',
  green: 'bg-emerald-50 text-emerald-800 ring-emerald-200',
  red: 'bg-red-50 text-red-800 ring-red-200',
  amber: 'bg-amber-50 text-amber-800 ring-amber-200',
};

function StatTile({
  label,
  value,
  sub,
  tone = 'slate',
}: {
  label: string;
  value: number;
  sub: string;
  tone?: keyof typeof STAT_TONES;
}) {
  return (
    <div className={`rounded-xl px-3 py-2.5 ring-1 ${STAT_TONES[tone]}`}>
      <p className="text-[11px] font-bold uppercase tracking-wider opacity-70">{label}</p>
      <p className="text-xl font-black leading-tight">
        {value} <span className="text-xs font-semibold opacity-70">khách</span>
      </p>
      <p className="text-[11px] opacity-70">{sub}</p>
    </div>
  );
}

const NOTICE_TONES = {
  blue: 'bg-sky-50 text-sky-800 ring-sky-200',
  amber: 'bg-amber-50 text-amber-800 ring-amber-200',
  slate: 'bg-cream-50 text-ink-600 ring-cream-200',
  red: 'bg-red-50 text-red-700 ring-red-200',
};

function Notice({ tone, icon, children }: { tone: keyof typeof NOTICE_TONES; icon: ReactNode; children: ReactNode }) {
  return (
    <div className={`mt-3 flex items-start gap-2 rounded-lg px-3 py-2.5 text-sm ring-1 ${NOTICE_TONES[tone]}`}>
      <span className="mt-0.5 shrink-0">{icon}</span>
      <p>{children}</p>
    </div>
  );
}
