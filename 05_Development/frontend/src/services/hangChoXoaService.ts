import { request } from "./http";
import type {
  BaseResponsePaging,
  HangChoXoaListParams,
  HangChoXoaResponse,
  HangChoXoaThongKe,
} from "@/types";

/* =========================================================================
 * AdminPrivacyController — /api/admin/hang-cho-xoa
 * Tự động xóa dữ liệu cá nhân theo đơn (04_Implement/08_Data_Erasure_Request_Design.md)
 *   GET  /?status=&q=&requested=&dueSoon=&page=&size= RECEPTIONIST, MANAGER, ADMIN
 *   GET  /thong-ke                             RECEPTIONIST, MANAGER, ADMIN
 *   POST /{id}/hoan              {reason}      RECEPTIONIST, MANAGER, ADMIN
 *   POST /{id}/go-hoan                         RECEPTIONIST, MANAGER, ADMIN
 *   POST /{id}/yeu-cau-xoa-ngay  {note}        RECEPTIONIST, MANAGER, ADMIN — khách yêu cầu, chuyển cho ADMIN
 *   POST /{id}/xoa-ngay                        chỉ ADMIN
 * ======================================================================= */
export const hangChoXoaService = {
  danhSach(params: HangChoXoaListParams) {
    return request<BaseResponsePaging<HangChoXoaResponse>>({
      url: "/admin/hang-cho-xoa",
      method: "GET",
      params: {
        ...params,
        status: params.status || undefined,
        q: params.q || undefined,
        requested: params.requested || undefined,
        dueSoon: params.dueSoon || undefined,
      },
    });
  },

  thongKe() {
    return request<HangChoXoaThongKe>({
      url: "/admin/hang-cho-xoa/thong-ke",
      method: "GET",
    });
  },

  tamHoan(id: string, reason: string) {
    return request<HangChoXoaResponse>({
      url: `/admin/hang-cho-xoa/${id}/hoan`,
      method: "POST",
      data: { reason },
    });
  },

  goHoan(id: string) {
    return request<HangChoXoaResponse>({
      url: `/admin/hang-cho-xoa/${id}/go-hoan`,
      method: "POST",
    });
  },

  /** Lễ tân: khách yêu cầu xóa ngay, đã xác minh -> chuyển cho ADMIN */
  yeuCauXoaNgay(id: string, note: string) {
    return request<HangChoXoaResponse>({
      url: `/admin/hang-cho-xoa/${id}/yeu-cau-xoa-ngay`,
      method: "POST",
      data: { note },
    });
  },

  xoaNgay(id: string) {
    return request<HangChoXoaResponse>({
      url: `/admin/hang-cho-xoa/${id}/xoa-ngay`,
      method: "POST",
    });
  },
};

export default hangChoXoaService;
