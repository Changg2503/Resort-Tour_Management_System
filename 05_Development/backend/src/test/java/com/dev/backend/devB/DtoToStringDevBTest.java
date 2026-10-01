package com.dev.backend.devB;

import com.dev.backend.dto.request.CheckInRequest;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.request.GuestDeclarationDto;
import com.dev.backend.dto.request.HoSoKhachUpdateRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Review s3: toString() của DTO không chứa số giấy tờ (tránh lộ khi log request). */
class DtoToStringDevBTest {

    private static final String CCCD = "079123456789";

    @Test
    void idNumbersExcludedFromToString() {
        assertThat(HoSoKhachUpdateRequest.builder().idNumber(CCCD).nationality("VN").build().toString())
                .doesNotContain(CCCD).contains("VN");

        DatPhongCreateRequest dp = new DatPhongCreateRequest();
        dp.setIdNumber(CCCD);
        assertThat(dp.toString()).doesNotContain(CCCD);

        GuestDeclarationDto g = new GuestDeclarationDto();
        g.setIdNumber(CCCD);
        CheckInRequest ci = new CheckInRequest();
        ci.setContactIdNumber(CCCD);
        ci.getDanhSachKhach().add(g);
        assertThat(ci.toString()).doesNotContain(CCCD);
        assertThat(g.toString()).doesNotContain(CCCD);
    }
}
