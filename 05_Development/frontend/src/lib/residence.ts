/* ==========================================================================
 * Quy tắc khai báo lưu trú dùng chung (check-in + trang Khai báo lưu trú).
 * Backend kiểm tra lại toàn bộ (KhaiBaoLuuTruServiceImpl) — đây chỉ để báo lỗi sớm.
 * ========================================================================== */
import type { GuestGender, GuestIdType, TrangThaiKhaiBao } from '@/types';

export const DEFAULT_STAY_PURPOSE = 'Du lịch, nghỉ dưỡng';

export const ID_TYPE_LABEL: Record<GuestIdType, string> = {
  CCCD: 'CCCD',
  PASSPORT: 'Hộ chiếu',
  OTHER: 'Giấy tờ khác (trẻ < 14 tuổi)',
};

export const GENDER_LABEL: Record<GuestGender, string> = {
  MALE: 'Nam',
  FEMALE: 'Nữ',
  OTHER: 'Khác',
};

export const TRANG_THAI_KHAI_BAO_LABEL: Record<TrangThaiKhaiBao, string> = {
  DA_KHAI_BAO: 'Đã khai báo',
  CHUA_KHAI_BAO: 'Chưa khai báo',
  QUA_HAN: 'Quá hạn',
};

/** "Việt Nam" / "viet nam" / "VN" / bỏ trống -> true. */
export function isVietnamNationality(value?: string | null): boolean {
  if (!value || !value.trim()) return true;
  const s = value
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/[đĐ]/g, 'd')
    .replace(/[^A-Za-z]/g, '')
    .toLowerCase();
  return s === 'vietnam' || s === 'vn' || s === 'vnm';
}

export function normalizeIdNumber(value: string): string {
  return value.replace(/[\s-]/g, '').toUpperCase();
}

function ageOn(dob: string, today: Date): number {
  const d = new Date(`${dob}T00:00:00`);
  let age = today.getFullYear() - d.getFullYear();
  const m = today.getMonth() - d.getMonth();
  if (m < 0 || (m === 0 && today.getDate() < d.getDate())) age--;
  return age;
}

export interface GuestFormValues {
  fullName: string;
  dateOfBirth: string;
  gender: GuestGender | '';
  idType: GuestIdType;
  idNumber: string;
  nationality: string;
  permanentAddress: string;
}

/**
 * Trả thông báo lỗi đầu tiên hoặc null. `label` dùng để chỉ rõ khách nào (vd "Khách 2").
 * `idOptional` = true khi sửa và để trống số giấy tờ (giữ số cũ).
 */
export function validateGuest(g: GuestFormValues, label: string, idOptional = false): string | null {
  if (!g.fullName.trim()) return `Vui lòng nhập họ tên cho ${label}`;
  if (!g.dateOfBirth) return `Vui lòng nhập ngày sinh cho ${label}`;
  const today = new Date();
  const dob = new Date(`${g.dateOfBirth}T00:00:00`);
  if (Number.isNaN(dob.getTime()) || dob > today || dob.getFullYear() < 1900) {
    return `Ngày sinh của ${label} không hợp lệ`;
  }
  if (!g.gender) return `Vui lòng chọn giới tính cho ${label}`;
  const vn = isVietnamNationality(g.nationality);
  if (!vn && g.idType !== 'PASSPORT') return `${label} là khách nước ngoài, phải khai báo bằng hộ chiếu`;
  if (vn && !g.permanentAddress.trim()) return `Vui lòng nhập địa chỉ thường trú cho ${label}`;
  if (vn && g.idType === 'OTHER' && ageOn(g.dateOfBirth, today) >= 14) {
    return `${label} từ 14 tuổi trở lên phải dùng CCCD hoặc hộ chiếu`;
  }
  const id = normalizeIdNumber(g.idNumber);
  if (!id) return idOptional ? null : `Vui lòng nhập số giấy tờ cho ${label}`;
  return validateIdNumber(g.idType, id, `của ${label}`);
}

/**
 * Định dạng số giấy tờ — khớp backend GiayToUtils (và hồ sơ khách):
 * CCCD đúng 12 chữ số, hộ chiếu 6–9 ký tự chữ/số, giấy tờ khác 4–20 ký tự. Trả lỗi hoặc null.
 */
export function validateIdNumber(idType: GuestIdType, raw: string, chuThe = ''): string | null {
  const id = normalizeIdNumber(raw);
  const cua = chuThe ? ` ${chuThe}` : '';
  if (!id) return `Vui lòng nhập số giấy tờ${cua}`;
  if (idType === 'CCCD' && !/^\d{12}$/.test(id)) return `Số CCCD${cua} phải gồm đúng 12 chữ số`;
  if (idType === 'PASSPORT' && !/^[A-Z0-9]{6,9}$/.test(id)) return `Số hộ chiếu${cua} phải gồm 6–9 ký tự chữ/số`;
  if (idType === 'OTHER' && !/^[A-Z0-9]{4,20}$/.test(id)) return `Số giấy tờ${cua} phải từ 4 đến 20 ký tự chữ/số`;
  return null;
}

/** ****1234 — không lộ số đầy đủ (BR-LEGAL-06). */
export function maskIdNumber(raw?: string | null): string {
  const id = normalizeIdNumber(raw ?? '');
  if (!id) return '';
  return id.length <= 4 ? '****' : `****${id.slice(-4)}`;
}

/** 4 ký tự cuối của số đã che (****1234 -> 1234); null nếu không đọc được. */
export function lastFourOfMasked(masked?: string | null): string | null {
  const m = masked?.match(/([A-Z0-9]{4})$/i);
  return m ? m[1].toUpperCase() : null;
}
