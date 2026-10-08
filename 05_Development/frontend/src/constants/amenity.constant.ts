import {
  AirVent,
  AlarmClock,
  Baby,
  Bath,
  Blinds,
  BrushCleaning,
  Bus,
  Check,
  Coffee,
  CookingPot,
  DoorOpen,
  Droplet,
  Fence,
  Flame,
  Footprints,
  LampDesk,
  Layers,
  Luggage,
  Phone,
  Refrigerator,
  SatelliteDish,
  ScanFace,
  Scissors,
  Shirt,
  ShowerHead,
  Sofa,
  SoapDispenserDroplet,
  Clock,
  Archive,
  Toilet,
  TreePalm,
  Trees,
  Tv,
  Vault,
  VolumeOff,
  WashingMachine,
  Waves,
  WavesLadder,
  Wifi,
  Wind,
  Wine,
  type LucideIcon,
  Dumbbell,
} from "lucide-react";

/**
 * Catalog tiện nghi hạng phòng.
 * DB (`hang_phong.amenities`) chỉ lưu mảng `code` dạng JSON để label/icon đổi được
 * mà không phải migrate dữ liệu.
 */
export interface AmenityOption {
  code: string;
  label: string;
  icon: LucideIcon;
}

export interface AmenityGroup {
  key: string;
  label: string;
  items: AmenityOption[];
}

export const AMENITY_GROUPS: AmenityGroup[] = [
  {
    key: "room",
    label: "Trong phòng",
    items: [
      { code: "air_conditioning", label: "Điều hoà không khí", icon: AirVent },
      { code: "free_wifi", label: "Wifi miễn phí", icon: Wifi },
      { code: "flat_tv", label: "TV màn hình phẳng", icon: Tv },
      {
        code: "cable_tv",
        label: "Truyền hình cáp/vệ tinh",
        icon: SatelliteDish,
      },
      { code: "telephone", label: "Điện thoại", icon: Phone },
      { code: "safe_box", label: "Két an toàn", icon: Vault },
      { code: "minibar", label: "Minibar (có phí)", icon: Wine },
      { code: "fridge", label: "Tủ lạnh", icon: Refrigerator },
      { code: "kettle", label: "Ấm đun nước", icon: Coffee },
      { code: "free_water", label: "Nước uống miễn phí", icon: Droplet },
      { code: "slippers", label: "Dép đi trong phòng", icon: Footprints },
      { code: "bathrobe", label: "Áo choàng tắm", icon: Shirt },
      { code: "wardrobe", label: "Tủ quần áo", icon: Archive },
      { code: "work_desk", label: "Bàn làm việc", icon: LampDesk },
      { code: "blackout_curtains", label: "Rèm cản sáng", icon: Blinds },
      { code: "soundproof_window", label: "Cửa sổ cách âm", icon: VolumeOff },
      { code: "balcony", label: "Ban công/Sân hiên", icon: Fence },
    ],
  },
  {
    key: "bathroom",
    label: "Phòng tắm",
    items: [
      { code: "private_bathroom", label: "Phòng tắm riêng", icon: Toilet },
      { code: "bathtub", label: "Bồn tắm", icon: Bath },
      { code: "shower", label: "Vòi sen", icon: ShowerHead },
      { code: "hair_dryer", label: "Máy sấy tóc", icon: Wind },
      { code: "vanity_mirror", label: "Gương trang điểm", icon: ScanFace },
      { code: "towels", label: "Khăn tắm", icon: Layers },
      {
        code: "free_toiletries",
        label: "Đồ vệ sinh cá nhân",
        icon: SoapDispenserDroplet,
      },
      { code: "razor", label: "Dao cạo râu", icon: Scissors },
      { code: "bath_slippers", label: "Dép phòng tắm", icon: Footprints },
    ],
  },
  {
    key: "service",
    label: "Dịch vụ",
    items: [
      {
        code: "daily_housekeeping",
        label: "Dọn phòng hàng ngày",
        icon: BrushCleaning,
      },
      { code: "reception_24h", label: "Lễ tân 24 giờ", icon: Clock },
      { code: "laundry", label: "Dịch vụ giặt là", icon: WashingMachine },
      { code: "dry_cleaning", label: "Giặt khô", icon: Shirt },
      { code: "luggage_storage", label: "Giữ hành lý", icon: Luggage },
      { code: "wake_up_call", label: "Dịch vụ đánh thức", icon: AlarmClock },
    ],
  },
  {
    key: "premium",
    label: "Đặc quyền theo hạng",
    items: [
      { code: "ocean_view", label: "Hướng biển", icon: Waves },
      { code: "garden_view", label: "Hướng vườn", icon: Trees },
      { code: "beachfront", label: "Sát biển", icon: TreePalm },
      { code: "private_pool", label: "Hồ bơi riêng", icon: WavesLadder },
      { code: "living_room", label: "Phòng khách riêng", icon: Sofa },
      { code: "kitchenette", label: "Bếp riêng", icon: CookingPot },
      { code: "coffee_machine", label: "Máy pha cà phê", icon: Coffee },
      { code: "connecting_room", label: "Phòng thông nhau", icon: DoorOpen },
      { code: "kids_kit", label: "Bộ tiện ích trẻ em", icon: Baby },
      { code: "gym", label: "Phòng gym", icon: Dumbbell },
      { code: "sauna", label: "Phòng xông hơi", icon: Flame },
      { code: "airport_shuttle", label: "Xe đưa đón sân bay", icon: Bus },
    ],
  },
];

export const AMENITY_OPTIONS: AmenityOption[] = AMENITY_GROUPS.flatMap(
  (g) => g.items,
);

const AMENITY_BY_CODE = new Map(AMENITY_OPTIONS.map((a) => [a.code, a]));

/** Fallback cho dữ liệu cũ lưu text tự do (vd "Wi-Fi") — hiển thị nguyên văn với icon mặc định */
export function getAmenity(value: string): AmenityOption {
  return (
    AMENITY_BY_CODE.get(value) ?? { code: value, label: value, icon: Check }
  );
}

export function isKnownAmenity(value: string): boolean {
  return AMENITY_BY_CODE.has(value);
}

const PREMIUM_CODES = new Set(
  AMENITY_GROUPS.find((g) => g.key === "premium")?.items.map((i) => i.code),
);

/** Label dùng cho card/bảng tóm tắt: ưu tiên đặc quyền theo hạng vì tiện nghi cơ bản hạng nào cũng có */
export function getAmenitySummary(values: string[], limit: number): string[] {
  return [...values]
    .sort((a, b) => Number(PREMIUM_CODES.has(b)) - Number(PREMIUM_CODES.has(a)))
    .slice(0, limit)
    .map((v) => getAmenity(v).label);
}
