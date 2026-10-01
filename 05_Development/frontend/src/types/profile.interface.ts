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
