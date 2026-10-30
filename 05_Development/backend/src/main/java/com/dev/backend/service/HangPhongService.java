package com.dev.backend.service;

import com.dev.backend.dto.request.AnhHangPhongRequest;
import com.dev.backend.dto.request.BaseFilterRequest;
import com.dev.backend.dto.request.HangPhongRequest;
import com.dev.backend.dto.response.AnhHangPhongResponse;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.HangPhongResponse;
import com.dev.backend.entity.HangPhong;

import java.time.LocalDate;

public interface HangPhongService extends BaseService<HangPhong, String> {

    BaseResponse<HangPhongResponse> createHangPhong(HangPhongRequest request);

    BaseResponse<HangPhongResponse> updateHangPhong(String id, HangPhongRequest request);

    /** checkIn / checkOut null -> tính số phòng trống cho đêm hôm nay. */
    BaseResponse<HangPhongResponse> getDetail(String id, LocalDate checkIn, LocalDate checkOut);

    /** checkIn / checkOut null -> tính số phòng trống cho đêm hôm nay. */
    BaseResponse<BaseResponsePaging<HangPhongResponse>> filterHangPhong(BaseFilterRequest request,
                                                                       LocalDate checkIn, LocalDate checkOut);

    /** Bật / tắt hạng phòng (thay cho xóa cứng vì đã có đặt phòng tham chiếu). */
    BaseResponse<HangPhongResponse> setActive(String id, boolean active);

    BaseResponse<AnhHangPhongResponse> addImage(String hangPhongId, AnhHangPhongRequest request);

    BaseResponse<Void> removeImage(String hangPhongId, String anhId);
}
