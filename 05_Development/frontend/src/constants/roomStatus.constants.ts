import type {
  HousekeepingStatus,
  OccupancyStatus,
  ServiceStatus,
} from "@/types";

type StatusTone = "gold" | "green" | "red" | "amber" | "slate" | "blue";
type StatusLabel = { text: string; tone: StatusTone };

export const OCCUPANCY_LABEL: Record<OccupancyStatus, StatusLabel> = {
  VACANT: { text: "Phòng trống", tone: "green" },
  OCCUPIED: { text: "Đang ở", tone: "blue" },
};

export const HOUSEKEEPING_LABEL: Record<HousekeepingStatus, StatusLabel> = {
  CLEAN: { text: "Đã dọn", tone: "green" },
  DIRTY: { text: "Chưa dọn", tone: "amber" },
  INSPECTED: { text: "Đã kiểm tra", tone: "gold" },
};

export const SERVICE_LABEL: Record<ServiceStatus, StatusLabel> = {
  IN_SERVICE: { text: "Đang hoạt động", tone: "green" },
  OUT_OF_ORDER: { text: "Hỏng hóc", tone: "red" },
  OUT_OF_SERVICE: { text: "Ngừng hoạt động", tone: "slate" },
};
