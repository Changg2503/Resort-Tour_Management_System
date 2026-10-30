import { ROLE } from "@/constants/system.constant";

/** Định dạng tiền VND giống template: "2.800.000 ₫" */
export function formatVnd(value: number | string | null | undefined): string {
  const n = typeof value === "string" ? Number(value) : value;
  if (n === null || n === undefined || Number.isNaN(n)) return "—";
  return new Intl.NumberFormat("vi-VN").format(n) + " ₫";
}

export function formatNumber(value: number | null | undefined): string {
  if (value === null || value === undefined) return "0";
  return new Intl.NumberFormat("vi-VN").format(value);
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return "—";
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return "—";
  return d.toLocaleString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function formatDate(value: string | null | undefined): string {
  if (!value) return "—";
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return "—";
  return d.toLocaleDateString("vi-VN");
}

/**
 * Thời gian còn lại tới mốc `target`: "còn 2 ngày 3 giờ" / "còn 4 giờ 15 phút" / "còn 45 phút".
 * Trả null khi mốc không hợp lệ hoặc đã qua — nơi gọi tự hiển thị câu phù hợp ngữ cảnh.
 * `now` truyền vào (thay vì gọi Date.now() bên trong) để component tự quyết nhịp cập nhật.
 */
export function formatTimeLeft(target: string | null | undefined, now: number): string | null {
  if (!target) return null;
  const ms = new Date(target).getTime() - now;
  if (Number.isNaN(ms) || ms <= 0) return null;
  const minutes = Math.floor(ms / 60_000);
  const days = Math.floor(minutes / 1440);
  const hours = Math.floor((minutes % 1440) / 60);
  if (days > 0) return `còn ${days} ngày ${hours} giờ`;
  if (hours > 0) return `còn ${hours} giờ ${minutes % 60} phút`;
  return `còn ${minutes} phút`;
}

/** amenities lưu dưới dạng chuỗi JSON '["wifi","tv"]' -> mảng string */
export function parseAmenities(raw: string | null | undefined): string[] {
  if (!raw) return [];
  try {
    const parsed = JSON.parse(raw);
    if (Array.isArray(parsed)) return parsed.map(String);
  } catch {
    /* không phải JSON -> tách theo dấu phẩy */
  }
  return raw
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
}

export function stringifyAmenities(list: string[]): string {
  return JSON.stringify(list.map((s) => s.trim()).filter(Boolean));
}

/** Nhãn tiếng Việt của danh sách vai trò, VD: ["ADMIN","MANAGER"] -> "Quản trị viên - Quản lý". Mã chưa có nhãn giữ nguyên. */
export function formatRoles(roles: string[] | null | undefined): string {
  return (roles ?? [])
    .map((role) => ROLE[role as keyof typeof ROLE] ?? role)
    .join(" - ");
}

export function classNames(...values: unknown[]): string {
  return values
    .filter((v): v is string => typeof v === "string" && v.length > 0)
    .join(" ");
}

/**
 * Rút gọn nội dung mô tả giao dịch Folio, loại bỏ mã đơn rườm rà (BK-..., TOUR-..., KOT-...)
 * và chuẩn hoá câu chữ ngắn gọn, dễ hiểu cho người xem.
 */
export function formatFolioDescription(raw: string | null | undefined): string {
  if (!raw) return "—";
  let desc = raw.trim();

  // Bỏ mã đơn trong ngoặc ở cuối: (BK-20261027-E003E6), (BK-...), v.v.
  desc = desc.replace(/\s*\([A-Za-z0-9_-]+\)$/, "");

  // Bỏ mã đơn sau dấu gạch nối ở cuối: - TOUR-20261027-7F5512, - KOT-..., - don KOT-..., v.v.
  desc = desc.replace(/\s*-\s*(?:don\s+|đơn\s+)?[A-Za-z0-9]+-[A-Za-z0-9_-]+$/, "");

  // Chuẩn hoá các cụm từ dài/trùng lặp thành ngắn gọn, dễ hiểu
  if (desc === "Thanh toán cọc / Thanh toán trước khi Check-in") {
    return "Tiền cọc trước Check-in";
  }
  if (desc === "Tiền phòng & Phí dịch vụ lưu trú") {
    return "Tiền phòng & Dịch vụ lưu trú";
  }
  if (desc.startsWith("Dich vu an uong")) {
    return "Dịch vụ ăn uống tại phòng (Room Service)";
  }
  if (desc.startsWith("Dịch vụ ăn uống tại bàn")) {
    return "Dịch vụ ăn uống tại bàn (Dine-in)";
  }
  if (desc.startsWith("Quyết toán toàn bộ dư nợ")) {
    return "Quyết toán khi Check-out";
  }

  return desc;
}

/** Định dạng Date thành chuỗi YYYY-MM-DD theo giờ địa phương (tránh lỗi múi giờ UTC của toISOString) */
export function formatLocalDateToYmd(d: Date = new Date()): string {
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

/** Lấy ngày hôm nay theo giờ địa phương (YYYY-MM-DD) */
export function getTodayLocalDateString(): string {
  return formatLocalDateToYmd(new Date());
}

/** Lấy ngày mai theo giờ địa phương (YYYY-MM-DD) */
export function getTomorrowLocalDateString(): string {
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);
  return formatLocalDateToYmd(tomorrow);
}

