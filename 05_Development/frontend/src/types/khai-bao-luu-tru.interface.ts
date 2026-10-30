/* ==========================================================================
 * Khai báo lưu trú — Luật Cư trú Điều 30 (KhaiBaoLuuTruController)
 * ========================================================================== */

export type TrangThaiKhaiBao = 'DA_KHAI_BAO' | 'CHUA_KHAI_BAO' | 'QUA_HAN';
export type GuestGender = 'MALE' | 'FEMALE' | 'OTHER';
export type GuestIdType = 'CCCD' | 'PASSPORT' | 'OTHER';

export interface KhaiBaoLuuTruResponse {
  id: string;
  chiTietDatPhongId: string;
  roomNumber?: string | null;
  fullName: string;
  dateOfBirth: string;
  gender: GuestGender;
  idType: GuestIdType;
  /** BR-LEGAL-06: chỉ trả dạng che ****1234 */
  idNumberMasked?: string | null;
  nationality: string;
  permanentAddress?: string | null;
  stayPurpose?: string | null;
  isPrimaryGuest: boolean;
  declaredAt: string;
  updatedAt?: string | null;
  exportedAt?: string | null;
  exportedByName?: string | null;
  hanKhaiBao?: string | null;
  trangThai: TrangThaiKhaiBao;
}

export interface PhongKhaiBao {
  chiTietDatPhongId: string;
  roomNumber?: string | null;
  hangPhongName?: string | null;
  khach: KhaiBaoLuuTruResponse[];
}

export interface KhaiBaoLuuTruNhomResponse {
  datPhongId: string;
  bookingCode: string;
  contactName: string;
  bookingStatus: string;
  checkInDate: string;
  checkOutDate: string;
  soKhach: number;
  soChuaKhaiBao: number;
  hanKhaiBao?: string | null;
  trangThai: TrangThaiKhaiBao;
  phong: PhongKhaiBao[];
}

export interface KhaiBaoLuuTruTongHopResponse {
  ngay: string;
  tongKhach: number;
  daKhaiBao: number;
  chuaKhaiBao: number;
  quaHan: number;
  quaHanTatCa: number;
  hanGanNhat?: string | null;
}

export interface KhaiBaoLuuTruRequest {
  chiTietDatPhongId?: string;
  fullName: string;
  dateOfBirth: string;
  gender: GuestGender;
  idType: GuestIdType;
  /** Khi sửa: để trống = giữ số cũ */
  idNumber?: string;
  nationality: string;
  permanentAddress?: string;
  stayPurpose?: string;
}

export interface KhaiBaoLuuTruFilter {
  /** yyyy-MM-dd; bỏ trống = mọi khách chưa gửi công an ở tất cả các ngày */
  ngay?: string;
  trangThai?: TrangThaiKhaiBao;
  keyword?: string;
}
