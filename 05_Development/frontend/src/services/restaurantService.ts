import { request } from './http';
import type {
  BanAnResponse,
  DatBanRequest,
  DatBanResponse,
  DonMonRequest,
  DonMonResponse,
  MonAnResponse,
  NhomMonAnResponse,
  TableReservationStatus,
} from '../types';

export const restaurantService = {
  listCategories() {
    return request<NhomMonAnResponse[]>({ url: '/mon-an/nhom', method: 'GET' });
  },

  listMenuItems(nhomMonAnId?: string) {
    return request<MonAnResponse[]>({
      url: '/mon-an',
      method: 'GET',
      params: nhomMonAnId ? { nhomMonAnId } : undefined,
    });
  },

  listTables() {
    return request<BanAnResponse[]>({ url: '/ban-an', method: 'GET' });
  },

  listAvailableTables(params: {
    reservationDate: string;
    slotStart: string;
    slotEnd: string;
    partySize: number;
  }) {
    return request<BanAnResponse[]>({
      url: '/ban-an/kha-dung',
      method: 'GET',
      params,
    });
  },

  placeOrder(payload: DonMonRequest) {
    return request<DonMonResponse>({ url: '/don-mon', method: 'POST', data: payload });
  },

  createReservation(payload: DatBanRequest) {
    return request<DatBanResponse>({ url: '/dat-ban', method: 'POST', data: payload });
  },

  cancelReservation(id: string) {
    return request<DatBanResponse>({ url: `/dat-ban/${id}/cancel`, method: 'PATCH' });
  },

  getStaffReservations(params: { reservationDate?: string; status?: TableReservationStatus }) {
    return request<DatBanResponse[]>({
      url: '/dat-ban/staff',
      method: 'GET',
      params: {
        ...(params.reservationDate ? { reservationDate: params.reservationDate } : {}),
        ...(params.status ? { status: params.status } : {}),
      },
    });
  },

  updateReservationStatus(id: string, status: TableReservationStatus) {
    return request<DatBanResponse>({
      url: `/dat-ban/${id}/status`,
      method: 'PATCH',
      data: { status },
    });
  },

  getKitchenOrders(status?: string) {
    return request<DonMonResponse[]>({
      url: '/don-mon/kitchen',
      method: 'GET',
      params: status ? { status } : undefined,
    });
  },

  updateOrderStatus(id: string, status: string) {
    return request<DonMonResponse>({
      url: `/don-mon/${id}/status`,
      method: 'PATCH',
      data: { status },
    });
  },

  chargeOrderToRoom(id: string) {
    return request<DonMonResponse>({
      url: `/don-mon/${id}/charge-to-room`,
      method: 'POST',
    });
  },
};

export default restaurantService;
