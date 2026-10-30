package com.dev.backend.service;

import com.dev.backend.constant.enums.TrangThaiKhaiBao;
import com.dev.backend.dto.request.GuestDeclarationDto;
import com.dev.backend.dto.request.KhaiBaoLuuTruRequest;
import com.dev.backend.dto.response.KhaiBaoLuuTruNhomResponse;
import com.dev.backend.dto.response.KhaiBaoLuuTruResponse;
import com.dev.backend.dto.response.KhaiBaoLuuTruTongHopResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatPhong;

import java.time.LocalDate;
import java.util.List;

/** Khai báo lưu trú theo Luật Cư trú Điều 30 (BR-LEGAL-11..14). */
public interface KhaiBaoLuuTruService {

    /**
     * Danh sách gom theo đơn. {@code ngay} = ngày khách đến (được khai báo);
     * {@code ngay == null} = mọi bản chưa gửi công an ở tất cả các ngày (tồn đọng).
     */
    List<KhaiBaoLuuTruNhomResponse> layDanhSach(LocalDate ngay, TrangThaiKhaiBao trangThai, String keyword);

    KhaiBaoLuuTruTongHopResponse layTongHop(LocalDate ngay);

    KhaiBaoLuuTruNhomResponse layTheoDatPhong(String datPhongId);

    /** Thêm khách đến sau khi đơn đã check-in. */
    KhaiBaoLuuTruResponse themKhach(KhaiBaoLuuTruRequest request);

    /** Sửa bản khai báo; nếu bản đó đã gửi công an thì chuyển về "chưa khai báo" để gửi bổ sung. */
    KhaiBaoLuuTruResponse capNhat(String id, KhaiBaoLuuTruRequest request);

    void xoa(String id);

    /** Lễ tân xác nhận đã gửi thông báo lưu trú; trả về số bản được đánh dấu mới. */
    int danhDauDaKhaiBao(List<String> ids);

    /** File Excel (.xlsx) danh sách khách lưu trú theo cùng bộ lọc với {@link #layDanhSach}. */
    byte[] xuatFileExcel(LocalDate ngay, TrangThaiKhaiBao trangThai);

    /** Kiểm tra & lưu khai báo khi check-in; mỗi khách gắn đúng phòng mình ở. */
    void luuKhaiBaoKhiCheckIn(DatPhong datPhong, List<ChiTietDatPhong> chiTietDaGan, List<GuestDeclarationDto> danhSachKhach);
}
