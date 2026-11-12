import type {
  DataRequestStatus,
  PurgeQueueFilterKey,
  PurgeQueueStatus,
  PrivacyPageTab,
  PurgeReasonMode,
  ReasonModalCopy,
  StatusLabel,
} from "@/types";

/* ==========================================================================
 * Quyền riêng tư — UC05 xóa tài khoản + hàng chờ tự động xóa dữ liệu theo đơn
 * ========================================================================== */

/** Hạn xử lý yêu cầu xóa tài khoản (giờ) — BR-LEGAL-03 / EF05-B. */
export const ERASURE_SLA_HOURS = 72;

/** UC05 — nhãn trạng thái phía quản trị */
export const DATA_REQUEST_STATUS_ADMIN: Record<DataRequestStatus, StatusLabel> = {
  RECEIVED: { text: "Chờ duyệt", tone: "amber" },
  PROCESSING: { text: "Đang thực thi", tone: "blue" },
  COMPLETED: { text: "Đã ẩn danh hóa", tone: "green" },
  REJECTED: { text: "Đã từ chối", tone: "red" },
};

/** UC05 — nhãn trạng thái phía khách (trang Hồ sơ) */
export const DATA_REQUEST_STATUS_GUEST: Record<DataRequestStatus, StatusLabel> = {
  RECEIVED: { text: "Chờ xét duyệt", tone: "amber" },
  PROCESSING: { text: "Đang xử lý", tone: "blue" },
  COMPLETED: { text: "Đã xóa dữ liệu", tone: "green" },
  REJECTED: { text: "Bị từ chối", tone: "red" },
};

/** Trang "Xóa dữ liệu cá nhân" — các tab (tab UC05 chỉ MANAGER / ADMIN thấy) */
export const PRIVACY_PAGE_TABS: [PrivacyPageTab, string][] = [
  ["theo-don", "Tự động xóa theo đơn"],
  ["tai-khoan", "Yêu cầu xóa tài khoản"],
];

/** UC05 — modal từ chối yêu cầu (lý do gửi cho khách) */
export const ERASURE_REJECT_COPY: ReasonModalCopy = {
  title: "Từ chối yêu cầu xóa dữ liệu",
  intro: "",
  label: "Lý do từ chối (gửi cho khách)",
  empty: "Vui lòng nhập lý do từ chối",
  submit: "Từ chối",
};

/** Hàng chờ — nhãn trạng thái */
export const PURGE_STATUS_LABEL: Record<PurgeQueueStatus, StatusLabel> = {
  SCHEDULED: { text: "Đang đếm ngược", tone: "blue" },
  ON_HOLD: { text: "Tạm hoãn", tone: "amber" },
  PURGED: { text: "Đã xóa", tone: "green" },
};

/** Hàng chờ — lựa chọn bộ lọc trạng thái (theo thứ tự hiển thị) */
export const PURGE_FILTER_OPTIONS: [PurgeQueueFilterKey, string][] = [
  ["", "Tất cả"],
  ["SCHEDULED", "Đang đếm ngược"],
  ["REQUESTED", "Khách yêu cầu xóa ngay"],
  ["ON_HOLD", "Tạm hoãn"],
  ["DUE_SOON", "Tới hạn trong 24 giờ"],
  ["PURGED", "Đã xóa"],
];

/** Hàng chờ — trạng thái đơn khiến đơn vào hàng chờ */
/** Loại đơn trong hàng chờ xóa dữ liệu */
export const PURGE_TARGET_LABEL: Record<string, string> = {
  DAT_PHONG: "Đặt phòng",
  DAT_TOUR: "Đặt tour",
  DAT_BAN: "Đặt bàn",
};

export const PURGE_TRIGGER_LABEL: Record<string, string> = {
  CHECKED_OUT: "Đã trả phòng",
  COMPLETED: "Hoàn tất",
  NO_SHOW: "Không đến",
  CANCELLED: "Đã hủy",
};

/** Hàng chờ — dưới 24 giờ là gấp (khớp bộ lọc "Tới hạn trong 24 giờ") */
export const PURGE_URGENT_MS = 24 * 3600_000;

/** Hàng chờ — nội dung modal nhập lý do: tạm hoãn / chuyển yêu cầu xóa ngay */
export const PURGE_REASON_COPY: Record<PurgeReasonMode, ReasonModalCopy> = {
  hold: {
    title: "Tạm hoãn xóa dữ liệu",
    intro:
      "Dữ liệu của đơn sẽ được giữ cho tới khi gỡ hoãn. Chỉ hoãn khi có lý do cụ thể (khiếu nại, tra soát giao dịch, sự cố bảo hiểm tour…). Yêu cầu xóa ngay (nếu có) sẽ bị bỏ.",
    label: "Lý do tạm hoãn",
    empty: "Vui lòng nhập lý do tạm hoãn",
    submit: "Tạm hoãn",
  },
  request: {
    title: "Khách yêu cầu xóa ngay",
    intro:
      "Chỉ chuyển yêu cầu sau khi đã xác minh đúng người: khách đọc được mã đơn và xuất trình giấy tờ tùy thân khớp với thông tin trên đơn. Quản trị viên sẽ thấy yêu cầu này và thực hiện xóa.",
    label: "Cách đã xác minh khách",
    placeholder: "VD: Khách đọc đúng mã đơn, đối chiếu CCCD khớp tên trên đơn",
    empty: "Vui lòng ghi cách đã xác minh khách",
    submit: "Chuyển cho quản trị viên",
  },
};
