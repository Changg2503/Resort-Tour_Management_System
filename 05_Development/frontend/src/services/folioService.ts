import http from './http';
import type { FolioItem, FolioPostChargePayload } from '../types/folio.interface';

export const folioService = {
  async layTatCaFolioAdmin(): Promise<FolioItem[]> {
    const res = await http.get<FolioItem[]>('/folio/admin/all');
    return res.data;
  },

  async layChiTietFolio(id: string): Promise<FolioItem> {
    const res = await http.get<FolioItem>(`/folio/${id}`);
    return res.data;
  },

  async layChiTietFolioTheoBookingId(bookingId: string): Promise<FolioItem> {
    const res = await http.get<FolioItem>(`/folio/booking/${bookingId}`);
    return res.data;
  },

  async ghiNoFolio(id: string, payload: FolioPostChargePayload): Promise<FolioItem> {
    const res = await http.post<FolioItem>(`/folio/admin/${id}/post-charge`, payload);
    return res.data;
  },

  async thanhToanQuyetToanFolio(id: string): Promise<FolioItem> {
    const res = await http.post<FolioItem>(`/folio/admin/${id}/settle`);
    return res.data;
  },
};

export default folioService;
