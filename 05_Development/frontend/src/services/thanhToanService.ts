import http from "./http";
import type {
  LoaiThanhToan,
  ThanhToanResponse,
  TraCuuDonRequest,
  TraCuuDonResponse,
} from "../types";

/** Thanh toán SePay (VietQR) — trả trước 100%, không cọc, không hủy / hoàn tiền. */
export const thanhToanService = {
  /** Khách có tài khoản mở lại đơn đang chờ thanh toán (từ "Đặt chỗ của tôi"). */
  async layHoacTaoThanhToan(loai: LoaiThanhToan, doiTuongId: string): Promise<ThanhToanResponse> {
    const res = await http.post<ThanhToanResponse>("/thanh-toan/sepay", { loai, doiTuongId });
    return res.data;
  },

  /** Public — dùng paymentCode, không cần đăng nhập. */
  async layTrangThai(paymentCode: string): Promise<ThanhToanResponse> {
    const res = await http.get<ThanhToanResponse>(`/thanh-toan/${paymentCode}`);
    return res.data;
  },

  /** Nút "Tôi đã chuyển khoản": backend tự hỏi SePay (chạy được cả khi không có webhook). */
  async kiemTra(paymentCode: string): Promise<ThanhToanResponse> {
    const res = await http.post<ThanhToanResponse>(`/thanh-toan/${paymentCode}/kiem-tra`);
    return res.data;
  },

  /** PAY-14: khách bỏ đơn CHƯA thanh toán — nhả phòng / chỗ tour ngay. Đơn đã thanh toán không hủy được. */
  async huyDonChuaThanhToan(paymentCode: string): Promise<ThanhToanResponse> {
    const res = await http.post<ThanhToanResponse>(`/thanh-toan/${paymentCode}/huy`);
    return res.data;
  },

  /** PAY-10: tra cứu đơn bằng mã đơn + email (khách không có tài khoản). */
  async traCuuDon(data: TraCuuDonRequest): Promise<TraCuuDonResponse> {
    const res = await http.post<TraCuuDonResponse>("/tra-cuu-don", data);
    return res.data;
  },
};

export default thanhToanService;
