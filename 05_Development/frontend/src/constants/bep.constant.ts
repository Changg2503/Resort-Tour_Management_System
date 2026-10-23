import type { OrderStatus } from "../types";

export const STATUS_OPTIONS: Array<{ value: "" | OrderStatus; label: string }> =
  [
    { value: "", label: "Tất cả" },
    { value: "PENDING", label: "Chờ chế biến" },
    { value: "PREPARING", label: "Đang chế biến" },
    { value: "SERVED", label: "Đã phục vụ" },
    { value: "CANCELLED", label: "Đã hủy" },
  ];

export const STATUS_LABEL: Record<
  OrderStatus,
  { text: string; tone: "gold" | "green" | "red" | "amber" | "slate" | "blue" }
> = {
  PENDING: { text: "Chờ chế biến", tone: "amber" },
  PREPARING: { text: "Đang chế biến", tone: "blue" },
  SERVED: { text: "Đã phục vụ", tone: "green" },
  CANCELLED: { text: "Đã hủy", tone: "red" },
};
