import type { LucideIcon } from 'lucide-react';

/* ==========================================================================
 * UC02 — Hồ sơ định danh (CCCD/Hộ chiếu) — khớp HoSoKhachController (/api/me/ho-so)
 * ========================================================================== */

export type IdType = 'CCCD' | 'PASSPORT' | 'OTHER';
export type Gender = 'MALE' | 'FEMALE' | 'OTHER';
export type ConsentType = 'IDENTITY_DOCUMENT' | 'MARKETING' | 'PAYMENT_STORAGE' | 'POLICE_REPORTING';

/** Số giấy tờ luôn ở dạng che (BR-LEGAL-06) — backend không bao giờ trả plaintext. */
export interface HoSoKhachResponse {
  idType: IdType | null;
  idNumberMasked: string | null;
  idIssuedDate: string | null;
  idIssuedPlace: string | null;
  dateOfBirth: string | null;
  gender: Gender | null;
  nationality: string | null;
  permanentAddress: string | null;
  hasIdDocument: boolean | null;
  idDocumentMime: string | null;
  idDocumentUploadedAt: string | null;
  identityConsentGranted: boolean | null;
  identityConsentAt: string | null;
}

/** idNumber để trống/undefined = giữ nguyên số đã lưu. */
export interface HoSoKhachUpdateRequest {
  idType?: IdType | null;
  idNumber?: string | null;
  idIssuedDate?: string | null;
  idIssuedPlace?: string | null;
  dateOfBirth?: string | null;
  gender?: Gender | null;
  nationality?: string | null;
  permanentAddress?: string | null;
  consentAccepted?: boolean;
}

export interface ConsentResponse {
  consentType: ConsentType;
  granted: boolean;
  policyVersion: string;
  grantedAt: string | null;
  revokedAt: string | null;
}

/* ------------------------- Trang "Tài khoản của tôi" ------------------------- */

/** Tab của trang Hồ sơ — gắn với hash URL (#thong-tin, #bao-mat, #dinh-danh, #quyen-rieng-tu) */
export type ProfileTabKey = 'thong-tin' | 'bao-mat' | 'dinh-danh' | 'quyen-rieng-tu';

export interface ProfileTabDef {
  key: ProfileTabKey;
  label: string;
  desc: string;
  icon: LucideIcon;
  /** Chỉ tài khoản khách (GUEST) */
  guestOnly?: boolean;
}

/** Form "Thông tin cá nhân" (PUT /api/user/me) */
export interface MyProfileFormValues {
  fullName: string;
  phone: string;
}
