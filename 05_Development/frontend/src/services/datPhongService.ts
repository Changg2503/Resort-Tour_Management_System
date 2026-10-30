import http from "./http";
import type {
  CheckInRequest,
  DatPhongCreateRequest,
  DatPhongResponse,
  BaseResponsePaging,
  KiemTraCccdResponse,
} from "../types";

export const datPhongService = {
  async taoDatPhong(data: DatPhongCreateRequest): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>("/dat-phong", data);
    return res.data;
  },

  /** @trace UC08, UC09 | POST /api/dat-phong/admin/walk-in */
  async taoDatPhongTaiQuay(data: DatPhongCreateRequest): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>("/dat-phong/admin/walk-in", data);
    return res.data;
  },

  async layDanhSachCuaToi(): Promise<DatPhongResponse[]> {
    const res = await http.get<DatPhongResponse[]>("/dat-phong/my-bookings");
    return res.data;
  },

  async layChiTiet(id: string): Promise<DatPhongResponse> {
    const res = await http.get<DatPhongResponse>(`/dat-phong/${id}`);
    return res.data;
  },

  /** @trace UC08, UC09 | GET /api/dat-phong/admin/all */
  async layTatCaDatPhongAdmin(params?: {
    page?: number;
    size?: number;
    search?: string;
    status?: string;
  }): Promise<BaseResponsePaging<DatPhongResponse>> {
    const res = await http.get<BaseResponsePaging<DatPhongResponse>>("/dat-phong/admin/all", {
      params,
    });
    return res.data;
  },

  /** PAY-07: lễ tân xác nhận đã thu đủ 100% tại quầy (tiền mặt / thẻ). */
  async xacNhanThanhToanTaiQuay(id: string, method: "CASH" | "CARD" = "CASH"): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>(`/dat-phong/admin/${id}/xac-nhan`, null, {
      params: { method },
    });
    return res.data;
  },

  /** Đối chiếu CCCD/Hộ chiếu người đặt với số đã lưu khi đặt phòng (số gửi trong body, không lên URL). */
  async kiemTraCccd(
    id: string,
    data: { idNumber: string; idType?: "CCCD" | "PASSPORT" | "OTHER" },
  ): Promise<KiemTraCccdResponse> {
    const res = await http.post<KiemTraCccdResponse>(`/dat-phong/admin/${id}/kiem-tra-cccd`, data);
    return res.data;
  },

  async checkInLuuTru(
    id: string,
    data: CheckInRequest,
  ): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>(
      `/dat-phong/admin/${id}/check-in`,
      data,
    );
    return res.data;
  },

  async doiPhongLuuTru(id: string, phongMoiId: string): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>(
      `/dat-phong/admin/${id}/doi-phong?phongMoiId=${phongMoiId}`
    );
    return res.data;
  },

  async checkOutAdmin(id: string): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>(`/dat-phong/admin/${id}/check-out`);
    return res.data;
  },

  async checkOutGuest(id: string): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>(`/dat-phong/${id}/check-out-guest`);
    return res.data;
  },

  async danhDauNoShow(id: string): Promise<DatPhongResponse> {
    const res = await http.post<DatPhongResponse>(`/dat-phong/admin/${id}/no-show`);
    return res.data;
  },

  async suaDatPhongPending(id: string, data: DatPhongCreateRequest): Promise<DatPhongResponse> {
    const res = await http.put<DatPhongResponse>(`/dat-phong/${id}/sua-pending`, data);
    return res.data;
  },

  async capNhatDatPhongAdmin(id: string, data: DatPhongCreateRequest): Promise<DatPhongResponse> {
    const res = await http.put<DatPhongResponse>(`/dat-phong/admin/${id}`, data);
    return res.data;
  },
  // Không có API hủy đơn: dự án không hỗ trợ hủy / hoàn tiền (đơn chờ thanh toán quá hạn do hệ thống tự hủy).
};

export default datPhongService;
