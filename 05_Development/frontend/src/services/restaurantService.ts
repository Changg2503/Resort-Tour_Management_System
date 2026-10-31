import { request, TOKEN_KEY } from './http';
import type {
  BanAnResponse,
  BanAnRequest,
  DatBanRequest,
  DatBanResponse,
  DonMonRequest,
  DonMonResponse,
  HoaDonPhienBanResponse,
  KitchenStreamEventName,
  MonAnRequest,
  MonAnResponse,
  MyDiningOrderResponse,
  MyDiningReservationResponse,
  NhomMonAnRequest,
  NhomMonAnResponse,
  OrderStatus,
  OrderType,
  PageResponse,
  RoomServiceStayResponse,
  SessionPaymentMethod,
  TableReservationStatus,
} from '../types';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api';

type KitchenStreamHandlers = {
  onConnected?: () => void;
  onCreated?: (order: DonMonResponse) => void;
  onUpdated?: (order: DonMonResponse) => void;
  onError?: (error: unknown) => void;
};

type KitchenOrderParams = {
  status?: OrderStatus;
  orderType?: Extract<OrderType, 'DINE_IN' | 'ROOM_SERVICE'>;
  keyword?: string;
  orderedDate?: string;
  page?: number;
  size?: number;
};

type BillingOrderParams = {
  orderType?: Extract<OrderType, 'DINE_IN' | 'ROOM_SERVICE'>;
  folioCharged?: boolean;
  keyword?: string;
  page?: number;
  size?: number;
};

type AdminMenuItemParams = {
  keyword?: string;
  groupId?: string;
  page?: number;
  size?: number;
};

function readSseBlock(block: string) {
  return block.split('\n').reduce(
    (event, line) => {
      if (line.startsWith('event:')) {
        event.name = line.slice('event:'.length).trim() as KitchenStreamEventName;
      }
      if (line.startsWith('data:')) {
        event.data = `${event.data}${line.slice('data:'.length).trim()}`;
      }
      return event;
    },
    { name: 'message' as KitchenStreamEventName | 'message', data: '' }
  );
}

export const restaurantService = {
  listCategories() {
    return request<NhomMonAnResponse[]>({ url: '/mon-an/nhom', method: 'GET' });
  },

  listAdminCategories() {
    return request<NhomMonAnResponse[]>({ url: '/mon-an/admin/nhom', method: 'GET' });
  },

  createCategory(payload: NhomMonAnRequest) {
    return request<NhomMonAnResponse>({ url: '/mon-an/admin/nhom', method: 'POST', data: payload });
  },

  updateCategory(id: string, payload: NhomMonAnRequest) {
    return request<NhomMonAnResponse>({ url: `/mon-an/admin/nhom/${id}`, method: 'PUT', data: payload });
  },

  deleteCategory(id: string) {
    return request<void>({ url: `/mon-an/admin/nhom/${id}`, method: 'DELETE' });
  },

  listMenuItems(nhomMonAnId?: string, page = 0) {
    return request<PageResponse<MonAnResponse> | MonAnResponse[]>({
      url: '/mon-an',
      method: 'GET',
      params: {
        page,
        ...(nhomMonAnId ? { nhomMonAnId } : {}),
      },
    });
  },

  listAdminMenuItems(params: AdminMenuItemParams = {}) {
    const keyword = params.keyword?.trim();
    return request<PageResponse<MonAnResponse>>({
      url: '/mon-an/admin',
      method: 'GET',
      params: {
        ...(keyword ? { keyword } : {}),
        ...(params.groupId ? { groupId: params.groupId } : {}),
        page: params.page ?? 0,
        size: params.size ?? 9,
      },
    });
  },

  createMenuItem(payload: MonAnRequest) {
    return request<MonAnResponse>({ url: '/mon-an/admin', method: 'POST', data: payload });
  },

  updateMenuItem(id: string, payload: MonAnRequest) {
    return request<MonAnResponse>({ url: `/mon-an/admin/${id}`, method: 'PUT', data: payload });
  },

  deleteMenuItem(id: string) {
    return request<void>({ url: `/mon-an/admin/${id}`, method: 'DELETE' });
  },

  listTables() {
    return request<BanAnResponse[]>({ url: '/ban-an', method: 'GET' });
  },

  /** @trace UC12 | GET /api/ban-an/zones - Danh sách khu vực công khai cho khách đặt bàn. */
  listReservationZones() {
    return request<string[]>({ url: '/ban-an/zones', method: 'GET' });
  },

  listAdminTables() {
    return request<BanAnResponse[]>({ url: '/ban-an/admin', method: 'GET' });
  },

  createTable(payload: BanAnRequest) {
    return request<BanAnResponse>({ url: '/ban-an', method: 'POST', data: payload });
  },

  updateTable(id: string, payload: BanAnRequest) {
    return request<BanAnResponse>({ url: `/ban-an/${id}`, method: 'PUT', data: payload });
  },

  deleteTable(id: string) {
    return request<void>({ url: `/ban-an/${id}`, method: 'DELETE' });
  },

  listAvailableTables(params: {
    reservationDate: string;
    slotStart: string;
    slotEnd: string;
    partySize: number;
    preferredZone?: string;
  }) {
    return request<BanAnResponse[]>({
      url: '/ban-an/kha-dung',
      method: 'GET',
      params: {
        ...params,
        ...(params.preferredZone?.trim() ? { preferredZone: params.preferredZone.trim() } : {}),
      },
    });
  },

  placeOrder(payload: DonMonRequest) {
    return request<DonMonResponse>({ url: '/don-mon', method: 'POST', data: payload });
  },

  /** @trace UC11 | GET /api/don-mon/room-service/stays */
  listRoomServiceStays() {
    return request<RoomServiceStayResponse[]>({ url: '/don-mon/room-service/stays', method: 'GET' });
  },

  /** @trace UC12 - Tạo đặt bàn công khai, backend tự gán bàn và xác nhận. */
  createReservation(payload: DatBanRequest) {
    return request<DatBanResponse>({ url: '/dat-ban', method: 'POST', data: payload });
  },

  /** @trace UC12 | Lịch sử đặt bàn mà backend đã xác minh thuộc tài khoản hiện tại. */
  getMyReservations(page = 0, size = 10) {
    return request<PageResponse<MyDiningReservationResponse>>({
      url: '/dat-ban/my', method: 'GET', params: { page, size },
    });
  },

  /** @trace UC11 | Lịch sử KOT mà backend đã xác minh thuộc tài khoản hiện tại. */
  getMyDiningOrders(page = 0, size = 10) {
    return request<PageResponse<MyDiningOrderResponse>>({
      url: '/don-mon/my', method: 'GET', params: { page, size },
    });
  },

  /** @trace UC12 - Danh sách đặt bàn dành cho nhân viên. */
  getStaffReservations(params: {
    reservationDate?: string;
    startDate?: string;
    endDate?: string;
    status?: TableReservationStatus;
    keyword?: string;
    page?: number;
    size?: number;
  }) {
    const keyword = params.keyword?.trim();
    return request<PageResponse<DatBanResponse>>({
      url: '/dat-ban/staff',
      method: 'GET',
      params: {
        ...(params.reservationDate ? { reservationDate: params.reservationDate } : {}),
        ...(params.startDate ? { startDate: params.startDate } : {}),
        ...(params.endDate ? { endDate: params.endDate } : {}),
        ...(params.status ? { status: params.status } : {}),
        ...(keyword ? { keyword } : {}),
        page: params.page ?? 0,
        size: params.size ?? 9,
      },
    });
  },

  getSessionInvoice(datBanId: string) {
    return request<HoaDonPhienBanResponse>({
      url: `/dat-ban/${datBanId}/invoice`,
      method: 'GET',
    });
  },

  /** CASH / CARD ghi nhận đã thanh toán ngay; BANK_TRANSFER trả về hóa đơn kèm mã VietQR đang chờ (pendingPayment). */
  paySessionInvoice(datBanId: string, method: SessionPaymentMethod) {
    return request<HoaDonPhienBanResponse>({
      url: `/dat-ban/${datBanId}/invoice/payment`,
      method: 'POST',
      data: { method },
    });
  },

  /** Khách đang lưu trú: ghi nợ toàn bộ hóa đơn phiên bàn vào folio phòng. */
  chargeSessionInvoiceToRoom(datBanId: string, datPhongId?: string) {
    return request<HoaDonPhienBanResponse>({
      url: `/dat-ban/${datBanId}/invoice/charge-to-room`,
      method: 'POST',
      data: datPhongId ? { datPhongId } : undefined,
    });
  },

  updateReservationStatus(id: string, status: TableReservationStatus, cancellationReason?: string) {
    return request<DatBanResponse>({
      url: `/dat-ban/${id}/status`,
      method: 'PATCH',
      data: { status, ...(cancellationReason ? { cancellationReason } : {}) },
    });
  },

  changeReservationTable(id: string, banAnId: string) {
    return request<DatBanResponse>({
      url: `/dat-ban/${id}/table`,
      method: 'PATCH',
      data: { banAnId },
    });
  },

  getKitchenOrdersPage(params: KitchenOrderParams = {}) {
    const keyword = params.keyword?.trim();
    return request<PageResponse<DonMonResponse>>({
      url: '/don-mon/kitchen',
      method: 'GET',
      params: {
        ...(params.status ? { status: params.status } : {}),
        ...(params.orderType ? { orderType: params.orderType } : {}),
        ...(keyword ? { keyword } : {}),
        ...(params.orderedDate ? { orderedDate: params.orderedDate } : {}),
        page: params.page ?? 0,
        size: params.size ?? 9,
      },
    });
  },

  async getKitchenOrders(status?: OrderStatus) {
    const page = await restaurantService.getKitchenOrdersPage({ status, page: 0, size: 100 });
    return page.content;
  },

  getBillingOrdersPage(params: BillingOrderParams = {}) {
    const keyword = params.keyword?.trim();
    return request<PageResponse<DonMonResponse>>({
      url: '/don-mon/billing',
      method: 'GET',
      params: {
        ...(params.orderType ? { orderType: params.orderType } : {}),
        ...(params.folioCharged !== undefined ? { folioCharged: params.folioCharged } : {}),
        ...(keyword ? { keyword } : {}),
        page: params.page ?? 0,
        size: params.size ?? 9,
      },
    });
  },

  updateOrderStatus(id: string, status: OrderStatus, cancellationReason?: string) {
    return request<DonMonResponse>({
      url: `/don-mon/${id}/status`,
      method: 'PATCH',
      data: { status, ...(cancellationReason ? { cancellationReason } : {}) },
    });
  },

  chargeOrderToRoom(id: string) {
    return request<DonMonResponse>({
      url: `/don-mon/${id}/charge-to-room`,
      method: 'POST',
    });
  },

  subscribeKitchenStream(handlers: KitchenStreamHandlers) {
    const controller = new AbortController();
    let cancelled = false;

    const connect = async () => {
      const token = localStorage.getItem(TOKEN_KEY);
      const response = await fetch(`${API_BASE_URL}/don-mon/kitchen/stream`, {
        headers: {
          Accept: 'text/event-stream',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        signal: controller.signal,
      });

      if (!response.ok || !response.body) {
        throw new Error('Không kết nối được realtime bếp.');
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      while (!cancelled) {
        const { value, done } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });
        const blocks = buffer.split('\n\n');
        buffer = blocks.pop() ?? '';

        blocks.forEach((block) => {
          const event = readSseBlock(block);
          if (event.name === 'connected') {
            handlers.onConnected?.();
            return;
          }
          if (!event.data) return;
          const order = JSON.parse(event.data) as DonMonResponse;
          if (event.name === 'kot-created') handlers.onCreated?.(order);
          if (event.name === 'kot-updated') handlers.onUpdated?.(order);
        });
      }
    };

    void connect().catch((error) => {
      if (!cancelled) handlers.onError?.(error);
    });

    return () => {
      cancelled = true;
      controller.abort();
    };
  },
};

export default restaurantService;
