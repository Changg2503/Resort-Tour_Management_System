import { request } from './http';
import type { BaseResponsePaging } from '../types/common.interface';
import type {
  AccountStatus,
  StaffCreateRequest,
  StaffListParams,
  StaffResponse,
  StaffRoleCode,
  StaffRoleResponse,
  StaffUpdateRequest,
} from '../types/staff.interface';

/* =========================================================================
 * AdminStaffController — /api/admin  (ADMIN, MANAGER) — UC03
 * ======================================================================= */
export const staffService = {
  list(params: StaffListParams) {
    const clean = Object.fromEntries(
      Object.entries(params).filter(([, v]) => v !== undefined && v !== '')
    );
    return request<BaseResponsePaging<StaffResponse>>({ url: '/admin/staff', method: 'GET', params: clean });
  },

  get(id: string) {
    return request<StaffResponse>({ url: `/admin/staff/${id}`, method: 'GET' });
  },

  create(payload: StaffCreateRequest) {
    return request<StaffResponse>({ url: '/admin/staff', method: 'POST', data: payload });
  },

  update(id: string, payload: StaffUpdateRequest) {
    return request<StaffResponse>({ url: `/admin/staff/${id}`, method: 'PUT', data: payload });
  },

  changeRole(id: string, roleCode: StaffRoleCode) {
    return request<StaffResponse>({ url: `/admin/staff/${id}/role`, method: 'PATCH', data: { roleCode } });
  },

  changeStatus(id: string, status: Extract<AccountStatus, 'ACTIVE' | 'DISABLED'>) {
    return request<StaffResponse>({ url: `/admin/staff/${id}/status`, method: 'PATCH', data: { status } });
  },

  resetPassword(id: string) {
    return request<StaffResponse>({ url: `/admin/staff/${id}/reset-password`, method: 'POST' });
  },

  roles() {
    return request<StaffRoleResponse[]>({ url: '/admin/roles', method: 'GET' });
  },
};

export default staffService;
