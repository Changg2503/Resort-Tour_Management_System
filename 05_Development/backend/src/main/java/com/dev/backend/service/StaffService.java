package com.dev.backend.service;

import com.dev.backend.dto.request.StaffCreateRequest;
import com.dev.backend.dto.request.StaffRoleChangeRequest;
import com.dev.backend.dto.request.StaffStatusChangeRequest;
import com.dev.backend.dto.request.StaffUpdateRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.StaffResponse;
import com.dev.backend.dto.response.StaffRoleResponse;

import java.util.List;

/**
 * UC03 — Quản lý tài khoản & phân quyền nhân viên.
 * Staff = tài khoản có vai trò khác GUEST. Lỗi nghiệp vụ ném CommonException với HTTP status thật.
 */
public interface StaffService {

    /** Danh sách staff, lọc keyword (email/họ tên), role, status; phân trang (page từ 0). */
    BaseResponsePaging<StaffResponse> list(String keyword, String role, String status, int page, int size);

    StaffResponse get(String id);

    StaffResponse create(StaffCreateRequest request);

    StaffResponse update(String id, StaffUpdateRequest request);

    StaffResponse changeRole(String id, StaffRoleChangeRequest request);

    StaffResponse changeStatus(String id, StaffStatusChangeRequest request);

    StaffResponse resetPassword(String id);

    List<StaffRoleResponse> roles();
}
