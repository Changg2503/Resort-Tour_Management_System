import type { PaymentMethod, ThanhToanResponse } from './payment.interface';

export type OrderType = 'ROOM_SERVICE' | 'DINE_IN' | 'TAKEAWAY';
export type OrderStatus = 'PENDING' | 'PREPARING' | 'SERVED' | 'CANCELLED';
export type TableReservationStatus = 'CONFIRMED' | 'SEATED' | 'COMPLETED' | 'CANCELLED' | 'NO_SHOW';

export interface NhomMonAnResponse {
  id: string;
  name: string;
  sortOrder: number;
  isActive: boolean;
}

export interface MonAnResponse {
  id: string;
  nhomMonAnId: string;
  nhomMonAnName: string;
  code: string;
  name: string;
  description: string | null;
  price: number;
  imageUrl: string | null;
  prepMinutes: number | null;
  isAvailable: boolean;
}

/** Một dòng trong giỏ hàng ở client trước khi tạo đơn. */
export interface RestaurantCartItem {
  item: MonAnResponse;
  quantity: number;
  note: string;
}

export interface BanAnResponse {
  id: string;
  tableNumber: string;
  capacity: number;
  zone: string | null;
  isActive: boolean;
}

export interface BanAnRequest {
  tableNumber: string;
  capacity: number;
  zone?: string | null;
  isActive?: boolean;
}

export interface NhomMonAnRequest {
  name: string;
  sortOrder?: number | null;
  isActive?: boolean;
}

export interface MonAnRequest {
  nhomMonAnId: string;
  code: string;
  name: string;
  description?: string | null;
  price: number;
  imageUrl?: string | null;
  prepMinutes?: number | null;
  isAvailable?: boolean;
}

export interface DonMonItemRequest {
  monAnId: string;
  quantity: number;
  note?: string;
}

export interface DonMonRequest {
  orderType: OrderType;
  datPhongId?: string;
  bookingCode?: string;
  roomId?: string;
  banAnId?: string;
  datBanId?: string;
  chargeToRoom?: boolean;
  note?: string;
  items: DonMonItemRequest[];
}

export interface DonMonItemResponse {
  id: string;
  monAnId: string;
  monAnName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
  note: string | null;
}

export interface DonMonResponse {
  id: string;
  orderCode: string;
  orderType: OrderType;
  status: OrderStatus;
  chargeToRoom: boolean;
  folioCharged: boolean;
  totalAmount: number;
  note: string | null;
  orderedAt: string | null;
  datPhongId: string | null;
  bookingCode: string | null;
  roomNumber: string | null;
  roomContactName: string | null;
  roomContactPhoneMasked: string | null;
  roomCheckOutDate: string | null;
  banAnId: string | null;
  datBanId: string | null;
  tableNumber: string | null;
  items: DonMonItemResponse[];
}

export interface DatBanRequest {
  preferredZone?: string;
  reservationDate: string;
  slotStart: string;
  partySize: number;
  contactName: string;
  contactPhone: string;
  contactEmail?: string;
  note?: string;
}

/** Phòng thực tế đang lưu trú để nhân viên chọn giao Room Service. */
export interface RoomServiceStayResponse {
  roomId: string;
  roomNumber: string;
  bookingCode: string | null;
  contactName: string | null;
  contactPhoneMasked: string | null;
  checkOutDate: string | null;
}

export interface DatBanResponse {
  id: string;
  banAnId: string;
  preferredZone: string;
  tableNumber: string;
  capacity: number;
  zone: string;
  reservationDate: string;
  slotStart: string;
  slotEnd: string;
  partySize: number;
  contactName: string;
  contactPhone: string;
  contactEmail: string | null;
  status: TableReservationStatus;
  note: string | null;
  createdAt: string | null;
  activeSlot: string | null;
}

/** Lịch sử đặt bàn đã được backend giới hạn cho tài khoản đang đăng nhập. */
export interface MyDiningReservationResponse {
  tableNumber: string | null;
  zone: string | null;
  reservationDate: string;
  slotStart: string;
  slotEnd: string;
  partySize: number;
  contactName: string;
  contactPhone: string | null;
  contactEmail: string | null;
  status: TableReservationStatus;
  note: string | null;
  createdAt: string | null;
}

export interface MyDiningOrderItemResponse {
  monAnName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
  note: string | null;
}

/** KOT đã được backend xác minh liên kết với tài khoản đang đăng nhập. */
export interface MyDiningOrderResponse {
  orderCode: string;
  orderType: OrderType;
  status: OrderStatus;
  totalAmount: number;
  note: string | null;
  orderedAt: string | null;
  roomNumber: string | null;
  tableNumber: string | null;
  items: MyDiningOrderItemResponse[];
}

export interface HoaDonPhienBanKotResponse {
  id: string;
  orderCode: string;
  status: OrderStatus;
  orderedAt: string | null;
  totalAmount: number;
  note: string | null;
  items: DonMonItemResponse[];
}

export interface HoaDonPhienBanResponse {
  id: string | null;
  datBanId: string;
  invoiceNumber: string | null;
  status: 'DRAFT' | 'ISSUED' | 'PAID' | 'VOID' | null;
  sessionStatus: TableReservationStatus;
  totalAmount: number;
  reservationDate: string;
  slotStart: string;
  slotEnd: string;
  tableNumber: string | null;
  zone: string | null;
  contactName?: string | null;
  contactPhone?: string | null;
  createdAt: string | null;
  updatedAt: string | null;
  kots: HoaDonPhienBanKotResponse[];
  paymentStatus: SessionPaymentStatus;
  /** Số tiền đã thu trực tiếp (tiền mặt / thẻ / chuyển khoản) */
  paidAmount: number;
  /** Số tiền đã ghi nợ vào folio phòng */
  roomChargedAmount: number;
  outstandingAmount: number;
  paidMethod: PaymentMethod | null;
  paymentCode: string | null;
  paidAt: string | null;
  /** Mã VietQR đang chờ khách chuyển khoản */
  pendingPayment: ThanhToanResponse | null;
  chargeToRoomAvailable: boolean;
  roomBookingCode: string | null;
  roomNumber: string | null;
}

export type SessionPaymentStatus = 'UNPAID' | 'PENDING_TRANSFER' | 'PAID' | 'CHARGED_TO_ROOM';

/** Phương thức nhân viên chọn khi thanh toán hóa đơn phiên bàn */
export type SessionPaymentMethod = Extract<PaymentMethod, 'CASH' | 'CARD' | 'BANK_TRANSFER'>;

export interface DatBanChangeTableRequest {
  banAnId: string;
}

export type KitchenStreamEventName = 'connected' | 'kot-created' | 'kot-updated';
