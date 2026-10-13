import type { AttendanceOverdueReason, DepartureStatus, LichKhoiHanhResponse } from '../types';

/** Màu Badge dùng chung (khớp components/common/Badge). */
export type DepartureTone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue';

/** UC17 — nhãn trạng thái chuyến đi hiển thị cho HDV và Quản trị viên. */
export const DEPARTURE_STATUS_LABEL: Record<DepartureStatus, { text: string; tone: DepartureTone }> = {
  SCHEDULED: { text: 'Chờ khởi hành', tone: 'green' },
  FULL: { text: 'Đã đủ chỗ', tone: 'amber' },
  DEPARTED: { text: 'Đã khởi hành', tone: 'blue' },
  COMPLETED: { text: 'Đã hoàn thành', tone: 'slate' },
  CANCELLED: { text: 'Đã hủy', tone: 'red' },
};

type DepartureLike = Pick<LichKhoiHanhResponse, 'status' | 'actualDepartureAt'>;

/**
 * Danh sách điểm danh còn mở: chuyến Chờ khởi hành / Đã đủ chỗ.
 * Dữ liệu cũ: chuyến "Đã khởi hành" do job tự động chuyển (chưa có giờ khởi hành thực tế) vẫn cho điểm danh.
 */
export function isAttendanceOpen(d: DepartureLike): boolean {
  return d.status === 'SCHEDULED' || d.status === 'FULL' || (d.status === 'DEPARTED' && !d.actualDepartureAt);
}

/** Chuyến đã đóng danh sách điểm danh và đang chờ HDV kết thúc tour. */
export function canCompleteTour(d: DepartureLike): boolean {
  return d.status === 'DEPARTED' && !!d.actualDepartureAt;
}

/** Ngày hôm nay theo giờ máy người dùng, dạng "YYYY-MM-DD". */
export function todayIso(): string {
  const now = new Date();
  return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

/** "YYYY-MM-DD" cộng thêm n ngày. */
export function addDaysIso(iso: string, days: number): string {
  const d = new Date(`${iso}T00:00:00`);
  d.setDate(d.getDate() + days);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

/**
 * UC17 (BR17-11): điểm danh & cập nhật tour chỉ mở từ 00:00 ngày khởi hành.
 * Trả true khi hôm nay còn trước ngày khởi hành (chỉ được xem danh sách).
 */
export function isBeforeDepartureDay(departureDate: string): boolean {
  return todayIso() < departureDate;
}

/** "2026-10-12T08:05:31" → "08:05 12/10/2026" */
export function formatActualTime(value?: string | null): string {
  if (!value) return '';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return '';
  const time = d.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' });
  const date = d.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' });
  return `${time} ${date}`;
}

/** Thời lượng thực tế giữa 2 mốc, VD "3 giờ 25 phút". */
export function formatActualDuration(from?: string | null, to?: string | null): string {
  if (!from || !to) return '';
  const ms = new Date(to).getTime() - new Date(from).getTime();
  if (!Number.isFinite(ms) || ms < 0) return '';
  const totalMinutes = Math.round(ms / 60000);
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (hours === 0) return `${minutes} phút`;
  return minutes === 0 ? `${hours} giờ` : `${hours} giờ ${minutes} phút`;
}

/** UC17 (BR17-12): danh sách điểm danh tự đóng sau giờ khởi hành bao nhiêu phút. */
export const ATTENDANCE_GRACE_MINUTES = 30;

/** Đã quá hạn chót điểm danh (giờ khởi hành + 30 phút) theo đồng hồ máy người dùng. */
export function isPastAttendanceDeadline(deadline?: string | null, now: number = Date.now()): boolean {
  if (!deadline) return false;
  const t = new Date(deadline).getTime();
  return Number.isFinite(t) && now > t;
}

/** Thời gian còn lại tới hạn điểm danh, VD "1 giờ 5 phút" / "dưới 1 phút"; '' nếu đã quá hạn. */
export function formatTimeLeft(deadline?: string | null, now: number = Date.now()): string {
  if (!deadline) return '';
  const ms = new Date(deadline).getTime() - now;
  if (!Number.isFinite(ms) || ms <= 0) return '';
  const totalMinutes = Math.floor(ms / 60000);
  if (totalMinutes < 1) return 'dưới 1 phút';
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (hours === 0) return `${minutes} phút`;
  return minutes === 0 ? `${hours} giờ` : `${hours} giờ ${minutes} phút`;
}

/* ── UC17 (BR17-12, BR17-13): chuyến quá hạn điểm danh ───────────────────── */

type OverdueLike = Pick<
  LichKhoiHanhResponse,
  | 'status'
  | 'actualDepartureAt'
  | 'attendanceDeadline'
  | 'attendanceOverdue'
  | 'attendanceOverdueReason'
  | 'attendanceTotal'
  | 'attendancePresent'
  | 'attendanceAbsent'
  | 'attendancePending'
>;

export interface AttendanceOverdueInfo {
  /** Lý do cụ thể; null khi backend chưa kịp phân loại (đồng hồ máy đã quá hạn, dữ liệu chưa làm mới). */
  reason: AttendanceOverdueReason | null;
  /** Nhãn ngắn cho Badge/cột trạng thái. */
  badge: { text: string; tone: DepartureTone };
  /** Ghi chú rất ngắn cho ô bảng chật (dùng kèm title = message đầy đủ). */
  shortNote: string;
  /** Câu thông báo đầy đủ: nêu rõ chuyến quá hạn lúc nào và vì sao chưa khởi hành được. */
  message: string;
  /** Câu hướng dẫn tiếp theo cho Quản trị viên (null khi chỉ cần chờ hệ thống tự đóng). */
  adminHint: string | null;
  /** Câu hướng dẫn tiếp theo cho Hướng dẫn viên (null khi chỉ cần chờ hệ thống tự đóng). */
  guideHint: string | null;
  /** Chuyến còn cơ hội tự khởi hành (có khách Có mặt) — không cần Quản trị viên can thiệp. */
  autoClosing: boolean;
}

/**
 * Mô tả tình huống quá hạn điểm danh của 1 chuyến; trả null khi chuyến chưa quá hạn.
 * Phân biệt 4 trường hợp thay vì báo chung chung: đang tự đóng / không có khách /
 * chưa điểm danh hết / tất cả khách vắng mặt.
 */
export function describeAttendanceOverdue(d: OverdueLike, now: number = Date.now()): AttendanceOverdueInfo | null {
  const quaHan = isAttendanceOpen(d) && d.status !== 'CANCELLED'
    && (!!d.attendanceOverdue || isPastAttendanceDeadline(d.attendanceDeadline, now));
  if (!quaHan) return null;

  const luc = formatActualTime(d.attendanceDeadline);
  const moc = luc ? ` (hạn ${luc})` : '';
  const tong = d.attendanceTotal ?? 0;
  const coMat = d.attendancePresent ?? 0;
  const vang = d.attendanceAbsent ?? 0;
  const chua = d.attendancePending ?? 0;

  switch (d.attendanceOverdueReason) {
    case 'AUTO_CLOSING':
      return {
        reason: 'AUTO_CLOSING',
        badge: { text: 'Đang tự đóng danh sách', tone: 'slate' },
        shortNote: 'Đang tự đóng danh sách',
        message:
          `Đã quá hạn điểm danh${moc} và chuyến có ${coMat}/${tong} đơn Có mặt — hệ thống đang tự đóng danh sách, ` +
          'các đơn chưa điểm danh được ghi nhận Vắng mặt. Vui lòng tải lại sau ít phút.',
        adminHint: null,
        guideHint: null,
        autoClosing: true,
      };
    case 'NO_BOOKING':
      return {
        reason: 'NO_BOOKING',
        badge: { text: 'Quá hạn, không có khách', tone: 'red' },
        shortNote: 'Không có khách — cần hủy chuyến',
        message: `Quá hạn điểm danh${moc}: chuyến đi không có khách nào trong danh sách điểm danh nên không thể khởi hành.`,
        adminHint: 'Chuyến không có khách — chuyển lịch khởi hành sang “Đã hủy”.',
        guideHint: 'Vui lòng liên hệ Quản trị viên để hủy chuyến.',
        autoClosing: false,
      };
    case 'NOT_CHECKED_IN':
      return {
        reason: 'NOT_CHECKED_IN',
        badge: { text: 'Quá hạn, chưa điểm danh', tone: 'red' },
        shortNote: `Còn ${chua}/${tong} đơn chưa điểm danh`,
        message:
          `Quá hạn điểm danh${moc}: còn ${chua}/${tong} đơn chưa được điểm danh và chưa có khách nào Có mặt, ` +
          `nên chuyến đi không khởi hành được.`,
        adminHint: `HDV chưa điểm danh ${chua}/${tong} đơn và không có khách Có mặt — xác minh với HDV rồi hủy chuyến nếu tour không chạy.`,
        guideHint: 'Danh sách điểm danh đã khóa — vui lòng liên hệ Quản trị viên để xử lý chuyến này.',
        autoClosing: false,
      };
    case 'ALL_ABSENT':
      return {
        reason: 'ALL_ABSENT',
        badge: { text: 'Quá hạn, khách vắng hết', tone: 'red' },
        shortNote: `Cả ${vang} đơn đều vắng — cần hủy chuyến`,
        message: `Quá hạn điểm danh${moc}: cả ${vang}/${tong} đơn đều Vắng mặt, không có khách Có mặt nên chuyến đi không khởi hành được.`,
        adminHint: `Tất cả ${vang} đơn đều Vắng mặt — hủy các booking còn lại rồi chuyển lịch sang “Đã hủy”.`,
        guideHint: 'Vui lòng liên hệ Quản trị viên để hủy chuyến.',
        autoClosing: false,
      };
    default:
      // Backend chưa trả lý do (dữ liệu cũ hoặc vừa mới quá hạn theo đồng hồ máy)
      return {
        reason: null,
        badge: { text: 'Quá hạn điểm danh', tone: 'amber' },
        shortNote: 'Đang kiểm tra kết quả điểm danh',
        message: `Đã quá hạn điểm danh${moc} — hệ thống đang kiểm tra kết quả điểm danh. Vui lòng tải lại sau ít phút.`,
        adminHint: null,
        guideHint: null,
        autoClosing: true,
      };
  }
}

/** Câu thông báo quá hạn kèm hướng dẫn xử lý — dùng cho màn hình Quản trị viên. */
export function attendanceOverdueAdminText(info: AttendanceOverdueInfo): string {
  return info.adminHint ? `${info.message} ${info.adminHint}` : info.message;
}

/** Câu thông báo quá hạn kèm hướng dẫn xử lý — dùng cho màn hình Hướng dẫn viên. */
export function attendanceOverdueGuideText(info: AttendanceOverdueInfo): string {
  return info.guideHint ? `${info.message} ${info.guideHint}` : info.message;
}
