export type TourBookingTone =
  | "gold"
  | "green"
  | "red"
  | "amber"
  | "slate"
  | "blue";

export const TOUR_BOOKING_STATUS: Record<
  string,
  { text: string; tone: TourBookingTone }
> = {
  PENDING: { text: "Chờ xác nhận", tone: "amber" },
  CONFIRMED: { text: "Đã xác nhận", tone: "green" },
  COMPLETED: { text: "Hoàn thành", tone: "blue" },
  DEPARTED: { text: "Đang khởi hành", tone: "gold" },
  CANCELLED: { text: "Đã hủy", tone: "red" },
  NO_SHOW: { text: "Vắng mặt", tone: "slate" },
};
