import axios from 'axios';
import { http, request, ApiError, toApiError } from './http';
import type {
  ConsentResponse,
  ConsentType,
  HoSoKhachResponse,
  HoSoKhachUpdateRequest,
} from '../types/profile.interface';

/* =========================================================================
 * HoSoKhachController — /api/me/ho-so (cần đăng nhập, UC02)
 *   GET    /me/ho-so                          -> BaseResponse<HoSoKhachResponse>
 *   PUT    /me/ho-so                          -> BaseResponse<HoSoKhachResponse>  (422 nếu thiếu consent)
 *   POST   /me/ho-so/consent                  -> BaseResponse<ConsentResponse>
 *   DELETE /me/ho-so/consent/{type}           -> BaseResponse<HoSoKhachResponse>
 *   POST   /me/ho-so/giay-to (multipart file) -> BaseResponse<HoSoKhachResponse>  (413/415/422)
 *   GET    /me/ho-so/giay-to                  -> file nhị phân đã giải mã
 * AdminHoSoKhachController — /api/admin/khach/{id}/ho-so (RECEPTIONIST/MANAGER/ADMIN)
 * ======================================================================= */

/** BR-TECH-07: kiểm tra phía client (server vẫn kiểm tra lại bằng magic bytes). */
export const ID_DOCUMENT_MAX_BYTES = 5 * 1024 * 1024;
export const ID_DOCUMENT_EXTENSIONS = ['jpg', 'jpeg', 'png', 'webp', 'pdf'] as const;
export const ID_DOCUMENT_ACCEPT = '.jpg,.jpeg,.png,.webp,.pdf,image/jpeg,image/png,image/webp,application/pdf';

/** Trả thông báo lỗi nếu file không hợp lệ, null nếu hợp lệ. */
export function validateIdDocumentFile(file: File): string | null {
  const ext = file.name.includes('.') ? file.name.split('.').pop()!.toLowerCase() : '';
  if (!(ID_DOCUMENT_EXTENSIONS as readonly string[]).includes(ext)) {
    return 'Định dạng file không hợp lệ, chỉ chấp nhận JPG, PNG, WEBP, PDF';
  }
  if (file.size > ID_DOCUMENT_MAX_BYTES) return 'File quá lớn, tối đa 5MB';
  if (file.size === 0) return 'File rỗng, vui lòng chọn file khác';
  return null;
}

/** Lỗi của request responseType=blob: body lỗi JSON bị bọc trong Blob -> đọc lại để lấy msg. */
async function toBlobApiError(err: unknown): Promise<ApiError> {
  if (axios.isAxiosError(err) && err.response?.data instanceof Blob) {
    const status = err.response.status;
    try {
      const body = JSON.parse(await err.response.data.text()) as { msg?: string; message?: string };
      return new ApiError(body.msg ?? body.message ?? 'Có lỗi xảy ra', status);
    } catch {
      return new ApiError(status === 404 ? 'Chưa có ảnh giấy tờ' : 'Có lỗi xảy ra', status);
    }
  }
  return toApiError(err);
}

async function getBlob(url: string): Promise<Blob> {
  try {
    const res = await http.get<Blob>(url, { responseType: 'blob' });
    return res.data;
  } catch (err) {
    throw await toBlobApiError(err);
  }
}

export const hoSoService = {
  getMine() {
    return request<HoSoKhachResponse>({ url: '/me/ho-so', method: 'GET' });
  },

  updateMine(payload: HoSoKhachUpdateRequest) {
    return request<HoSoKhachResponse>({ url: '/me/ho-so', method: 'PUT', data: payload });
  },

  grantConsent(consentType: ConsentType = 'IDENTITY_DOCUMENT') {
    return request<ConsentResponse>({ url: '/me/ho-so/consent', method: 'POST', data: { consentType } });
  },

  revokeConsent(consentType: ConsentType = 'IDENTITY_DOCUMENT') {
    return request<HoSoKhachResponse>({ url: `/me/ho-so/consent/${consentType}`, method: 'DELETE' });
  },

  /**
   * Multipart: instance http mặc định 'Content-Type: application/json' -> phải ghi đè,
   * nếu không axios sẽ chuyển FormData thành JSON. Trình duyệt tự thêm boundary.
   */
  uploadDocument(file: File, onProgress?: (percent: number) => void) {
    const form = new FormData();
    form.append('file', file);
    return request<HoSoKhachResponse>({
      url: '/me/ho-so/giay-to',
      method: 'POST',
      data: form,
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 60000,
      onUploadProgress: (e) => {
        if (onProgress && e.total) onProgress(Math.round((e.loaded / e.total) * 100));
      },
    });
  },

  /** Ảnh/PDF giấy tờ đã giải mã của chính mình (mở bằng URL.createObjectURL, nhớ revoke). */
  getMyDocument() {
    return getBlob('/me/ho-so/giay-to');
  },

  /* ---------------- Nhân viên (BR-LEGAL-06: số giấy tờ đã che) ---------------- */
  getForStaff(nguoiDungId: string) {
    return request<HoSoKhachResponse>({ url: `/admin/khach/${encodeURIComponent(nguoiDungId)}/ho-so`, method: 'GET' });
  },

  getDocumentForStaff(nguoiDungId: string) {
    return getBlob(`/admin/khach/${encodeURIComponent(nguoiDungId)}/ho-so/giay-to`);
  },
};

export default hoSoService;
