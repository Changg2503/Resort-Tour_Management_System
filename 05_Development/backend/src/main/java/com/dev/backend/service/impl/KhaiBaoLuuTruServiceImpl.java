package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.Gender;
import com.dev.backend.constant.enums.IdType;
import com.dev.backend.constant.enums.TrangThaiKhaiBao;
import com.dev.backend.dto.request.GuestDeclarationDto;
import com.dev.backend.dto.request.KhaiBaoLuuTruRequest;
import com.dev.backend.dto.response.KhaiBaoLuuTruNhomResponse;
import com.dev.backend.dto.response.KhaiBaoLuuTruResponse;
import com.dev.backend.dto.response.KhaiBaoLuuTruTongHopResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.KhaiBaoLuuTru;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.mapper.KhaiBaoLuuTruMapper;
import com.dev.backend.repository.ChiTietDatPhongRepository;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.KhaiBaoLuuTruRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.KhaiBaoLuuTruService;
import com.dev.backend.util.GiayToUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class KhaiBaoLuuTruServiceImpl implements KhaiBaoLuuTruService {

    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** Luật Cư trú Đ.30 k.4: đến trước 23h -> thông báo trước 23h cùng ngày; đến từ 23h -> trước 8h sáng hôm sau. */
    static final LocalTime MOC_23H = LocalTime.of(23, 0);
    static final LocalTime MOC_8H = LocalTime.of(8, 0);
    static final String LY_DO_MAC_DINH = "Du lịch, nghỉ dưỡng";
    private static final int TUOI_BAT_BUOC_CCCD = 14;

    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final KhaiBaoLuuTruRepository khaiBaoLuuTruRepository;
    private final DatPhongRepository datPhongRepository;
    private final ChiTietDatPhongRepository chiTietDatPhongRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final CryptoService cryptoService;
    private final AuditLogService auditLogService;
    private final KhaiBaoLuuTruMapper khaiBaoLuuTruMapper;

    @Value("${app.residence.hotel-name:PhucNguyen Resort}")
    private String tenCoSo;

    @Value("${app.residence.hotel-address:Đường Võ Nguyên Giáp, P. Mỹ An, Q. Ngũ Hành Sơn, TP. Đà Nẵng}")
    private String diaChiCoSo;

    // ------------------------------------------------------------------ quy tắc hạn khai báo

    /** Hạn gửi thông báo lưu trú tính từ thời điểm khách đến. */
    public static LocalDateTime tinhHanKhaiBao(LocalDateTime denLuc) {
        if (denLuc == null) return null;
        if (denLuc.toLocalTime().isBefore(MOC_23H)) {
            return denLuc.toLocalDate().atTime(MOC_23H);
        }
        return denLuc.toLocalDate().plusDays(1).atTime(MOC_8H);
    }

    static TrangThaiKhaiBao tinhTrangThai(LocalDateTime exportedAt, LocalDateTime han, LocalDateTime now) {
        if (exportedAt != null) return TrangThaiKhaiBao.DA_KHAI_BAO;
        if (han != null && now.isAfter(han)) return TrangThaiKhaiBao.QUA_HAN;
        return TrangThaiKhaiBao.CHUA_KHAI_BAO;
    }

    static boolean laNguoiVietNam(String quocTich) {
        if (quocTich == null || quocTich.isBlank()) return true;
        String s = Normalizer.normalize(quocTich, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .replaceAll("[^A-Za-z]", "")
                .toLowerCase(Locale.ROOT);
        return s.equals("vietnam") || s.equals("vn") || s.equals("vnm");
    }

    // ------------------------------------------------------------------ đọc

    @Override
    @Transactional(readOnly = true)
    public List<KhaiBaoLuuTruNhomResponse> layDanhSach(LocalDate ngay, TrangThaiKhaiBao trangThai, String keyword) {
        LocalDateTime now = LocalDateTime.now(ZONE);
        List<KhaiBaoLuuTru> nguon = nguon(ngay, trangThai);
        Map<String, KhaiBaoLuuTru> entityById = new LinkedHashMap<>();
        for (KhaiBaoLuuTru k : nguon) entityById.put(k.getId(), k);
        return gomNhom(locDanhSach(nguon, trangThai, keyword, now), entityById);
    }

    @Override
    @Transactional(readOnly = true)
    public KhaiBaoLuuTruTongHopResponse layTongHop(LocalDate ngay) {
        LocalDate d = ngay != null ? ngay : LocalDate.now(ZONE);
        LocalDateTime now = LocalDateTime.now(ZONE);
        long tong = 0, da = 0, chua = 0, qua = 0;
        for (KhaiBaoLuuTru k : khaiBaoLuuTruRepository.timTheoThoiDiemKhaiBao(d.atStartOfDay(), d.plusDays(1).atStartOfDay())) {
            tong++;
            switch (tinhTrangThai(k.getExportedAt(), tinhHanKhaiBao(k.getDeclaredAt()), now)) {
                case DA_KHAI_BAO -> da++;
                case CHUA_KHAI_BAO -> chua++;
                case QUA_HAN -> qua++;
            }
        }
        long quaHanTatCa = 0;
        LocalDateTime hanGanNhat = null;
        for (KhaiBaoLuuTru k : khaiBaoLuuTruRepository.timChuaKhaiBao()) {
            LocalDateTime han = tinhHanKhaiBao(k.getDeclaredAt());
            if (han == null) continue;
            if (now.isAfter(han)) {
                quaHanTatCa++;
            } else if (hanGanNhat == null || han.isBefore(hanGanNhat)) {
                hanGanNhat = han;
            }
        }
        return KhaiBaoLuuTruTongHopResponse.builder()
                .ngay(d).tongKhach(tong).daKhaiBao(da).chuaKhaiBao(chua).quaHan(qua)
                .quaHanTatCa(quaHanTatCa).hanGanNhat(hanGanNhat)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public KhaiBaoLuuTruNhomResponse layTheoDatPhong(String datPhongId) {
        DatPhong dp = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));
        LocalDateTime now = LocalDateTime.now(ZONE);
        List<KhaiBaoLuuTru> list = khaiBaoLuuTruRepository.timTheoDatPhong(datPhongId);

        Map<String, KhaiBaoLuuTruNhomResponse.PhongKhaiBao> phong = new LinkedHashMap<>();
        // Mọi phòng đã gán của đơn (kể cả phòng chưa có khách khai báo) để lễ tân thêm khách
        for (ChiTietDatPhong ct : dp.getDetails()) {
            if (ct.getPhong() == null) continue;
            phong.put(ct.getId(), taoPhong(ct));
        }
        List<KhaiBaoLuuTruResponse> khach = new ArrayList<>();
        for (KhaiBaoLuuTru k : list) {
            KhaiBaoLuuTruResponse r = toResponse(k, now);
            khach.add(r);
            phong.computeIfAbsent(k.getChiTietDatPhong().getId(), id -> taoPhong(k.getChiTietDatPhong()))
                    .getKhach().add(r);
        }
        return taoNhom(dp, new ArrayList<>(phong.values()), khach);
    }

    // ------------------------------------------------------------------ ghi

    @Override
    @Transactional
    public KhaiBaoLuuTruResponse themKhach(KhaiBaoLuuTruRequest request) {
        if (request.getChiTietDatPhongId() == null || request.getChiTietDatPhongId().isBlank()) {
            throw new CommonException("Vui lòng chọn phòng của khách");
        }
        ChiTietDatPhong ct = chiTietDatPhongRepository.findById(request.getChiTietDatPhongId())
                .orElseThrow(() -> new CommonException("Không tìm thấy phòng trong đơn đặt phòng"));
        DatPhong dp = ct.getDatPhong();
        if (dp.getStatus() != BookingStatus.CHECKED_IN) {
            throw new CommonException("Chỉ thêm khách lưu trú cho đơn đang ở (CHECKED_IN)");
        }
        if (ct.getPhong() == null) {
            throw new CommonException("Phòng này chưa được gán số phòng thực tế");
        }
        if (request.getIdNumber() == null || request.getIdNumber().isBlank()) {
            throw new CommonException("Số giấy tờ của khách không được để trống");
        }
        String idNumber = CryptoService.normalizeIdNumber(request.getIdNumber().trim());
        String nationality = chuanHoaQuocTich(request.getNationality());
        kiemTraKhach(request.getFullName(), request.getDateOfBirth(), request.getGender(), request.getIdType(),
                idNumber, nationality, request.getPermanentAddress());
        kiemTraTrungGiayTo(dp.getId(), idNumber, null);

        KhaiBaoLuuTru kb = KhaiBaoLuuTru.builder()
                .chiTietDatPhong(ct)
                .fullName(request.getFullName().trim())
                .dateOfBirth(request.getDateOfBirth())
                .gender(request.getGender())
                .idType(request.getIdType())
                .idNumberEncrypted(cryptoService.encryptString(idNumber))
                .nationality(nationality)
                .permanentAddress(trimToNull(request.getPermanentAddress()))
                .stayPurpose(lyDo(request.getStayPurpose()))
                .isPrimaryGuest(false)
                .build();
        kb = khaiBaoLuuTruRepository.save(kb);
        // BR-LEGAL-05: không ghi thông tin khách vào log
        auditLogService.log(AuditAction.RESIDENCE_DECLARATION_CREATE, "KHAI_BAO_LUU_TRU", kb.getId(),
                "datPhongId=" + dp.getId() + ", source=bo-sung, legalBasis=LUAT_CU_TRU");
        return toResponse(kb, LocalDateTime.now(ZONE));
    }

    @Override
    @Transactional
    public KhaiBaoLuuTruResponse capNhat(String id, KhaiBaoLuuTruRequest request) {
        KhaiBaoLuuTru kb = khaiBaoLuuTruRepository.timTheoId(id)
                .orElseThrow(() -> new CommonException("Không tìm thấy bản khai báo lưu trú"));
        DatPhong dp = kb.getChiTietDatPhong().getDatPhong();
        if (dp.getStatus() != BookingStatus.CHECKED_IN && dp.getStatus() != BookingStatus.CHECKED_OUT) {
            throw new CommonException("Không thể sửa khai báo của đơn ở trạng thái " + dp.getStatus());
        }

        String idNumber = null;
        if (request.getIdNumber() != null && !request.getIdNumber().isBlank()) {
            idNumber = CryptoService.normalizeIdNumber(request.getIdNumber().trim());
        }
        String nationality = chuanHoaQuocTich(request.getNationality());
        // Không đổi số giấy tờ -> kiểm tra định dạng theo số đang lưu
        String idDeKiemTra = idNumber != null ? idNumber : giaiMa(kb.getIdNumberEncrypted());
        kiemTraKhach(request.getFullName(), request.getDateOfBirth(), request.getGender(), request.getIdType(),
                idDeKiemTra, nationality, request.getPermanentAddress());
        if (idNumber != null) kiemTraTrungGiayTo(dp.getId(), idNumber, kb.getId());

        if (request.getChiTietDatPhongId() != null && !request.getChiTietDatPhongId().isBlank()
                && !request.getChiTietDatPhongId().equals(kb.getChiTietDatPhong().getId())) {
            ChiTietDatPhong ctMoi = chiTietDatPhongRepository.findById(request.getChiTietDatPhongId())
                    .orElseThrow(() -> new CommonException("Không tìm thấy phòng trong đơn đặt phòng"));
            if (!ctMoi.getDatPhong().getId().equals(dp.getId())) {
                throw new CommonException("Chỉ được chuyển khách sang phòng khác trong cùng đơn đặt phòng");
            }
            kb.setChiTietDatPhong(ctMoi);
        }

        kb.setFullName(request.getFullName().trim());
        kb.setDateOfBirth(request.getDateOfBirth());
        kb.setGender(request.getGender());
        kb.setIdType(request.getIdType());
        if (idNumber != null) kb.setIdNumberEncrypted(cryptoService.encryptString(idNumber));
        kb.setNationality(nationality);
        kb.setPermanentAddress(trimToNull(request.getPermanentAddress()));
        kb.setStayPurpose(lyDo(request.getStayPurpose()));

        boolean daGui = kb.getExportedAt() != null;
        if (daGui) {
            // Thông tin đã gửi công an bị sửa -> cần gửi bổ sung
            kb.setExportedAt(null);
            kb.setExportedBy(null);
        }
        kb = khaiBaoLuuTruRepository.save(kb);
        auditLogService.log(AuditAction.RESIDENCE_DECLARATION_UPDATE, "KHAI_BAO_LUU_TRU", kb.getId(),
                "datPhongId=" + dp.getId() + (idNumber != null ? ", fields+=idNumber" : "")
                        + (daGui ? ", reopened=true" : "") + ", legalBasis=LUAT_CU_TRU");
        return toResponse(kb, LocalDateTime.now(ZONE));
    }

    @Override
    @Transactional
    public void xoa(String id) {
        KhaiBaoLuuTru kb = khaiBaoLuuTruRepository.timTheoId(id)
                .orElseThrow(() -> new CommonException("Không tìm thấy bản khai báo lưu trú"));
        DatPhong dp = kb.getChiTietDatPhong().getDatPhong();
        if (kb.getExportedAt() != null) {
            throw new CommonException("Khách đã được khai báo với công an, không thể xóa");
        }
        if (Boolean.TRUE.equals(kb.getIsPrimaryGuest())) {
            throw new CommonException("Không thể xóa khách đại diện của đơn");
        }
        if (dp.getStatus() != BookingStatus.CHECKED_IN) {
            throw new CommonException("Chỉ xóa khai báo của đơn đang ở (CHECKED_IN)");
        }
        kb.getChiTietDatPhong().getDeclarations().remove(kb);
        khaiBaoLuuTruRepository.delete(kb);
        auditLogService.log(AuditAction.RESIDENCE_DECLARATION_DELETE, "KHAI_BAO_LUU_TRU", id,
                "datPhongId=" + dp.getId() + ", legalBasis=LUAT_CU_TRU");
    }

    @Override
    @Transactional
    public int danhDauDaKhaiBao(List<String> ids) {
        if (ids == null || ids.isEmpty()) throw new CommonException("Chưa chọn khách nào");
        Set<String> unique = new HashSet<>(ids);
        List<KhaiBaoLuuTru> list = khaiBaoLuuTruRepository.timTheoIds(unique);
        if (list.size() != unique.size()) {
            throw new CommonException("Có bản khai báo không tồn tại hoặc đã bị xóa, vui lòng tải lại trang");
        }
        LocalDateTime now = LocalDateTime.now(ZONE);
        var nguoiXuat = nguoiDungRepository.getReferenceById(SecurityUtils.requireCurrentUser().getId());
        int count = 0;
        for (KhaiBaoLuuTru k : list) {
            if (k.getExportedAt() != null) continue;
            k.setExportedAt(now);
            k.setExportedBy(nguoiXuat);
            count++;
        }
        khaiBaoLuuTruRepository.saveAll(list);
        auditLogService.log(AuditAction.RESIDENCE_DECLARATION_SUBMITTED, "KHAI_BAO_LUU_TRU", null,
                "count=" + count + ", legalBasis=LUAT_CU_TRU");
        return count;
    }

    @Override
    @Transactional
    public void luuKhaiBaoKhiCheckIn(DatPhong datPhong, List<ChiTietDatPhong> chiTietDaGan,
                                     List<GuestDeclarationDto> danhSachKhach) {
        if (danhSachKhach == null || danhSachKhach.isEmpty()) {
            throw new CommonException("Vui lòng khai báo thông tin khách lưu trú trước khi check-in (Luật Cư trú)");
        }
        int nguoiLon = datPhong.getNumAdults() == null ? 1 : datPhong.getNumAdults();
        if (danhSachKhach.size() < nguoiLon) {
            throw new CommonException("Đơn có " + nguoiLon + " người lớn, cần khai báo đủ " + nguoiLon + " khách");
        }
        if (chiTietDaGan == null || chiTietDaGan.isEmpty()) {
            throw new CommonException("Vui lòng gán phòng trước khi khai báo lưu trú");
        }
        Map<String, ChiTietDatPhong> theoPhong = new LinkedHashMap<>();
        for (ChiTietDatPhong ct : chiTietDaGan) {
            if (ct.getPhong() != null) theoPhong.put(ct.getPhong().getId(), ct);
        }

        Set<String> giayToDaCo = new HashSet<>();
        Set<String> phongCoKhach = new HashSet<>();
        // Không ai được đánh dấu đại diện -> khách đầu tiên là đại diện; nhiều người được đánh dấu -> lấy người đầu
        boolean khongAiDaiDien = danhSachKhach.stream().noneMatch(g -> Boolean.TRUE.equals(g.getIsPrimaryGuest()));
        boolean daGanDaiDien = false;
        List<KhaiBaoLuuTru> luu = new ArrayList<>();

        for (int i = 0; i < danhSachKhach.size(); i++) {
            GuestDeclarationDto g = danhSachKhach.get(i);
            String ten = g.getFullName() == null || g.getFullName().isBlank() ? "thứ " + (i + 1) : g.getFullName().trim();
            if (g.getIdNumber() == null || g.getIdNumber().isBlank()) {
                throw new CommonException("Số giấy tờ của khách " + ten + " không được để trống");
            }
            String idNumber = CryptoService.normalizeIdNumber(g.getIdNumber().trim());
            String nationality = chuanHoaQuocTich(g.getNationality());
            IdType idType = g.getIdType() != null ? g.getIdType()
                    : (laNguoiVietNam(nationality) ? IdType.CCCD : IdType.PASSPORT);
            kiemTraKhach(g.getFullName(), g.getDateOfBirth(), g.getGender(), idType, idNumber, nationality,
                    g.getPermanentAddress());
            if (!giayToDaCo.add(idType + ":" + idNumber)) {
                throw new CommonException("Số giấy tờ của khách " + ten + " bị trùng với khách khác trong đơn");
            }

            ChiTietDatPhong ct;
            if (g.getPhongId() != null && !g.getPhongId().isBlank()) {
                ct = theoPhong.get(g.getPhongId());
                if (ct == null) {
                    throw new CommonException("Phòng của khách " + ten + " không thuộc các phòng đã gán cho đơn");
                }
            } else if (theoPhong.size() == 1) {
                ct = theoPhong.values().iterator().next();
            } else {
                throw new CommonException("Vui lòng chọn phòng cho khách " + ten);
            }
            phongCoKhach.add(ct.getId());

            boolean laDaiDien = !daGanDaiDien && (khongAiDaiDien ? i == 0 : Boolean.TRUE.equals(g.getIsPrimaryGuest()));
            if (laDaiDien) daGanDaiDien = true;

            luu.add(KhaiBaoLuuTru.builder()
                    .chiTietDatPhong(ct)
                    .fullName(g.getFullName().trim())
                    .dateOfBirth(g.getDateOfBirth())
                    .gender(g.getGender())
                    .idType(idType)
                    .idNumberEncrypted(cryptoService.encryptString(idNumber))
                    .nationality(nationality)
                    .permanentAddress(trimToNull(g.getPermanentAddress()))
                    .stayPurpose(lyDo(g.getStayPurpose()))
                    .isPrimaryGuest(laDaiDien)
                    .build());
        }
        for (ChiTietDatPhong ct : theoPhong.values()) {
            if (!phongCoKhach.contains(ct.getId())) {
                throw new CommonException("Phòng " + ct.getPhong().getRoomNumber() + " chưa có khách nào được khai báo");
            }
        }
        khaiBaoLuuTruRepository.saveAll(luu);
        // BR-LEGAL-05: chỉ ghi số lượng, không ghi thông tin khách
        auditLogService.log(AuditAction.RESIDENCE_DECLARATION_CREATE, "DAT_PHONG", datPhong.getId(),
                "khaiBaoLuuTru=" + luu.size() + ", source=check-in, legalBasis=LUAT_CU_TRU");
    }

    // ------------------------------------------------------------------ xuất Excel

    @Override
    @Transactional(readOnly = true)
    public byte[] xuatFileExcel(LocalDate ngay, TrangThaiKhaiBao trangThai) {
        LocalDateTime now = LocalDateTime.now(ZONE);
        LocalDate ngayLoc = ngay == null && trangThai == TrangThaiKhaiBao.DA_KHAI_BAO ? LocalDate.now(ZONE) : ngay;
        List<KhaiBaoLuuTru> list = new ArrayList<>();
        for (KhaiBaoLuuTru k : nguon(ngayLoc, trangThai)) {
            TrangThaiKhaiBao tt = tinhTrangThai(k.getExportedAt(), tinhHanKhaiBao(k.getDeclaredAt()), now);
            if (trangThai == null || trangThai == tt) list.add(k);
        }
        if (list.isEmpty()) {
            throw new CommonException("Không có khách lưu trú nào để xuất");
        }

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("Khai bao luu tru");
            Font bold = wb.createFont();
            bold.setBold(true);
            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);

            CellStyle title = wb.createCellStyle();
            title.setFont(titleFont);
            title.setAlignment(HorizontalAlignment.CENTER);
            CellStyle header = wb.createCellStyle();
            header.setFont(bold);
            header.setWrapText(true);
            header.setAlignment(HorizontalAlignment.CENTER);
            header.setVerticalAlignment(VerticalAlignment.CENTER);
            header.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            vien(header);
            CellStyle body = wb.createCellStyle();
            body.setWrapText(true);
            body.setVerticalAlignment(VerticalAlignment.TOP);
            vien(body);

            String[] cot = {"STT", "Họ và tên", "Ngày sinh", "Giới tính", "Quốc tịch", "Loại giấy tờ",
                    "Số giấy tờ", "Địa chỉ thường trú", "Số phòng", "Mã đặt phòng", "Thời gian đến",
                    "Dự kiến đi", "Lý do lưu trú", "Địa chỉ cơ sở lưu trú", "Trạng thái"};
            int[] rong = {6, 26, 12, 10, 14, 13, 18, 36, 10, 16, 18, 12, 22, 36, 16};

            int r = 0;
            Row t = sh.createRow(r++);
            o(t, 0, "DANH SÁCH KHÁCH LƯU TRÚ", title);
            sh.addMergedRegion(new CellRangeAddress(0, 0, 0, cot.length - 1));
            o(sh.createRow(r++), 0, "Cơ sở lưu trú: " + tenCoSo + " — " + diaChiCoSo, null);
            o(sh.createRow(r++), 0, (ngayLoc != null ? "Ngày đến: " + ngayLoc.format(D) : "Tất cả các ngày")
                    + (trangThai != null ? " — Lọc: " + nhanTrangThai(trangThai) : "")
                    + " — Xuất lúc " + now.format(DT), null);
            o(sh.createRow(r++), 0, "Căn cứ: Luật Cư trú 2020, Điều 30 (thông báo lưu trú)", null);
            r++;

            int headerRow = r;
            Row h = sh.createRow(r++);
            h.setHeightInPoints(30);
            for (int i = 0; i < cot.length; i++) {
                o(h, i, cot[i], header);
                sh.setColumnWidth(i, rong[i] * 256);
            }

            int stt = 1;
            for (KhaiBaoLuuTru k : list) {
                ChiTietDatPhong ct = k.getChiTietDatPhong();
                DatPhong dp = ct.getDatPhong();
                Row row = sh.createRow(r++);
                int c = 0;
                o(row, c++, String.valueOf(stt++), body);
                o(row, c++, k.getFullName(), body);
                o(row, c++, k.getDateOfBirth() != null ? k.getDateOfBirth().format(D) : "", body);
                o(row, c++, nhanGioiTinh(k.getGender()), body);
                o(row, c++, k.getNationality(), body);
                o(row, c++, nhanGiayTo(k.getIdType()), body);
                o(row, c++, giaiMa(k.getIdNumberEncrypted()), body);
                o(row, c++, k.getPermanentAddress(), body);
                o(row, c++, ct.getPhong() != null ? ct.getPhong().getRoomNumber() : "", body);
                o(row, c++, dp.getBookingCode(), body);
                o(row, c++, k.getDeclaredAt() != null ? k.getDeclaredAt().format(DT) : "", body);
                o(row, c++, dp.getCheckOutDate() != null ? dp.getCheckOutDate().format(D) : "", body);
                o(row, c++, k.getStayPurpose() != null ? k.getStayPurpose() : LY_DO_MAC_DINH, body);
                o(row, c++, tenCoSo + ", " + diaChiCoSo + (ct.getPhong() != null ? " (phòng " + ct.getPhong().getRoomNumber() + ")" : ""), body);
                o(row, c, nhanTrangThai(tinhTrangThai(k.getExportedAt(), tinhHanKhaiBao(k.getDeclaredAt()), now)), body);
            }
            sh.createFreezePane(2, headerRow + 1);
            sh.setAutoFilter(new CellRangeAddress(headerRow, r - 1, 0, cot.length - 1));
            wb.write(out);

            // File chứa số giấy tờ đầy đủ -> bắt buộc ghi nhật ký (BR-LEGAL-05, không ghi nội dung)
            auditLogService.log(AuditAction.RESIDENCE_DECLARATION_EXPORT, "KHAI_BAO_LUU_TRU", null,
                    "ngay=" + (ngayLoc != null ? ngayLoc : "ALL") + ", trangThai=" + trangThai
                            + ", soKhach=" + list.size() + ", format=xlsx");
            return out.toByteArray();
        } catch (IOException e) {
            throw new CommonException("Không tạo được file Excel", e);
        }
    }

    // ------------------------------------------------------------------ helpers

    private List<KhaiBaoLuuTru> nguon(LocalDate ngay, TrangThaiKhaiBao trangThai) {
        if (ngay != null) {
            return khaiBaoLuuTruRepository.timTheoThoiDiemKhaiBao(ngay.atStartOfDay(), ngay.plusDays(1).atStartOfDay());
        }
        if (trangThai == TrangThaiKhaiBao.DA_KHAI_BAO) {
            LocalDate today = LocalDate.now(ZONE);
            return khaiBaoLuuTruRepository.timTheoThoiDiemKhaiBao(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        }
        return khaiBaoLuuTruRepository.timChuaKhaiBao();
    }

    private List<KhaiBaoLuuTruResponse> locDanhSach(List<KhaiBaoLuuTru> nguon, TrangThaiKhaiBao trangThai,
                                                    String keyword, LocalDateTime now) {
        String kw = keyword == null ? null : boDau(keyword.trim());
        List<KhaiBaoLuuTruResponse> out = new ArrayList<>();
        for (KhaiBaoLuuTru k : nguon) {
            KhaiBaoLuuTruResponse r = toResponse(k, now);
            if (trangThai != null && r.getTrangThai() != trangThai) continue;
            if (kw != null && !kw.isEmpty()) {
                DatPhong dp = k.getChiTietDatPhong().getDatPhong();
                String hay = boDau(String.join(" ", Objects.toString(k.getFullName(), ""),
                        Objects.toString(dp.getBookingCode(), ""), Objects.toString(dp.getContactName(), ""),
                        Objects.toString(r.getRoomNumber(), "")));
                if (!hay.contains(kw)) continue;
            }
            out.add(r);
        }
        return out;
    }

    private List<KhaiBaoLuuTruNhomResponse> gomNhom(List<KhaiBaoLuuTruResponse> items,
                                                    Map<String, KhaiBaoLuuTru> entityById) {
        Map<String, DatPhong> donTheoId = new LinkedHashMap<>();
        Map<String, Map<String, KhaiBaoLuuTruNhomResponse.PhongKhaiBao>> phongTheoDon = new LinkedHashMap<>();
        Map<String, List<KhaiBaoLuuTruResponse>> khachTheoDon = new LinkedHashMap<>();
        for (KhaiBaoLuuTruResponse r : items) {
            KhaiBaoLuuTru k = entityById.get(r.getId());
            ChiTietDatPhong ct = k.getChiTietDatPhong();
            DatPhong dp = ct.getDatPhong();
            donTheoId.putIfAbsent(dp.getId(), dp);
            phongTheoDon.computeIfAbsent(dp.getId(), x -> new LinkedHashMap<>())
                    .computeIfAbsent(ct.getId(), x -> taoPhong(ct)).getKhach().add(r);
            khachTheoDon.computeIfAbsent(dp.getId(), x -> new ArrayList<>()).add(r);
        }
        List<KhaiBaoLuuTruNhomResponse> out = new ArrayList<>();
        for (DatPhong dp : donTheoId.values()) {
            out.add(taoNhom(dp, new ArrayList<>(phongTheoDon.get(dp.getId()).values()), khachTheoDon.get(dp.getId())));
        }
        // Quá hạn lên đầu, rồi chưa khai báo (hạn gần nhất trước), cuối cùng đã khai báo
        out.sort(Comparator.comparing((KhaiBaoLuuTruNhomResponse n) -> n.getTrangThai() == TrangThaiKhaiBao.QUA_HAN ? 0
                        : n.getTrangThai() == TrangThaiKhaiBao.CHUA_KHAI_BAO ? 1 : 2)
                .thenComparing(KhaiBaoLuuTruNhomResponse::getHanKhaiBao, Comparator.nullsLast(Comparator.naturalOrder())));
        return out;
    }

    private KhaiBaoLuuTruNhomResponse taoNhom(DatPhong dp, List<KhaiBaoLuuTruNhomResponse.PhongKhaiBao> phong,
                                              List<KhaiBaoLuuTruResponse> khach) {
        int chua = 0;
        boolean quaHan = false;
        LocalDateTime han = null;
        for (KhaiBaoLuuTruResponse r : khach) {
            if (r.getTrangThai() == TrangThaiKhaiBao.DA_KHAI_BAO) continue;
            chua++;
            if (r.getTrangThai() == TrangThaiKhaiBao.QUA_HAN) quaHan = true;
            if (r.getHanKhaiBao() != null && (han == null || r.getHanKhaiBao().isBefore(han))) han = r.getHanKhaiBao();
        }
        TrangThaiKhaiBao tt = quaHan ? TrangThaiKhaiBao.QUA_HAN
                : chua > 0 ? TrangThaiKhaiBao.CHUA_KHAI_BAO : TrangThaiKhaiBao.DA_KHAI_BAO;
        return KhaiBaoLuuTruNhomResponse.builder()
                .datPhongId(dp.getId())
                .bookingCode(dp.getBookingCode())
                .contactName(dp.getContactName())
                .bookingStatus(dp.getStatus())
                .checkInDate(dp.getCheckInDate())
                .checkOutDate(dp.getCheckOutDate())
                .soKhach(khach.size())
                .soChuaKhaiBao(chua)
                .hanKhaiBao(han)
                .trangThai(tt)
                .phong(phong)
                .build();
    }

    private static KhaiBaoLuuTruNhomResponse.PhongKhaiBao taoPhong(ChiTietDatPhong ct) {
        return KhaiBaoLuuTruNhomResponse.PhongKhaiBao.builder()
                .chiTietDatPhongId(ct.getId())
                .roomNumber(ct.getPhong() != null ? ct.getPhong().getRoomNumber() : null)
                .hangPhongName(ct.getHangPhong() != null ? ct.getHangPhong().getName() : null)
                .khach(new ArrayList<>())
                .build();
    }

    private KhaiBaoLuuTruResponse toResponse(KhaiBaoLuuTru k, LocalDateTime now) {
        KhaiBaoLuuTruResponse r = khaiBaoLuuTruMapper.toResponse(k);
        r.setIdNumberMasked(CryptoService.mask(giaiMa(k.getIdNumberEncrypted())));
        LocalDateTime han = tinhHanKhaiBao(k.getDeclaredAt());
        r.setHanKhaiBao(han);
        r.setTrangThai(tinhTrangThai(k.getExportedAt(), han, now));
        if (r.getStayPurpose() == null) r.setStayPurpose(LY_DO_MAC_DINH);
        return r;
    }

    /** Giải mã số giấy tờ; dữ liệu cũ lưu plaintext (trước khi có AES-GCM) vẫn đọc được. */
    private String giaiMa(byte[] data) {
        if (data == null) return null;
        try {
            return CryptoService.isEncrypted(data) ? cryptoService.decryptToString(data)
                    : new String(data, StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            log.warn("Không giải mã được số giấy tờ khai báo lưu trú: {}", e.getMessage());
            return null;
        }
    }

    /** BR-LEGAL-11/14: kiểm tra đủ & đúng các trường bắt buộc của thông báo lưu trú. */
    private void kiemTraKhach(String fullName, LocalDate dob, Gender gender, IdType idType, String idNumber,
                              String nationality, String permanentAddress) {
        if (fullName == null || fullName.isBlank()) {
            throw new CommonException("Họ tên khách không được để trống");
        }
        String ten = fullName.trim();
        if (ten.length() > 150) throw new CommonException("Họ tên khách tối đa 150 ký tự");
        LocalDate today = LocalDate.now(ZONE);
        if (dob == null) throw new CommonException("Vui lòng nhập ngày sinh của khách " + ten);
        if (dob.isAfter(today) || dob.isBefore(LocalDate.of(1900, 1, 1))) {
            throw new CommonException("Ngày sinh của khách " + ten + " không hợp lệ");
        }
        if (gender == null) throw new CommonException("Vui lòng chọn giới tính của khách " + ten);
        if (idType == null) throw new CommonException("Vui lòng chọn loại giấy tờ của khách " + ten);
        if (idNumber == null || idNumber.isBlank()) {
            throw new CommonException("Số giấy tờ của khách " + ten + " không được để trống");
        }
        if (nationality.length() > 80) throw new CommonException("Quốc tịch tối đa 80 ký tự");

        if (!laNguoiVietNam(nationality)) {
            // BR-LEGAL-14: người nước ngoài khai báo bằng hộ chiếu
            if (idType != IdType.PASSPORT) {
                throw new CommonException("Khách nước ngoài (" + ten + ") phải khai báo bằng hộ chiếu");
            }
        } else {
            if (permanentAddress == null || permanentAddress.isBlank()) {
                throw new CommonException("Vui lòng nhập địa chỉ thường trú của khách " + ten);
            }
            if (idType == IdType.OTHER && Period.between(dob, today).getYears() >= TUOI_BAT_BUOC_CCCD) {
                throw new CommonException("Khách " + ten + " từ 14 tuổi trở lên phải dùng CCCD hoặc hộ chiếu");
            }
        }
        if (permanentAddress != null && permanentAddress.trim().length() > 255) {
            throw new CommonException("Địa chỉ thường trú tối đa 255 ký tự");
        }
        String loi = GiayToUtils.loiDinhDang(idType, idNumber, "của khách " + ten);
        if (loi != null) throw new CommonException(loi);
    }

    /** Một giấy tờ chỉ xuất hiện một lần trong cùng đơn. */
    private void kiemTraTrungGiayTo(String datPhongId, String idNumber, String boQuaId) {
        for (KhaiBaoLuuTru k : khaiBaoLuuTruRepository.timTheoDatPhong(datPhongId)) {
            if (k.getId().equals(boQuaId)) continue;
            if (idNumber.equals(giaiMa(k.getIdNumberEncrypted()))) {
                throw new CommonException("Số giấy tờ này đã được khai báo cho khách khác trong đơn");
            }
        }
    }

    private static String chuanHoaQuocTich(String nationality) {
        return nationality == null || nationality.isBlank() ? "Việt Nam" : nationality.trim();
    }

    private static String lyDo(String stayPurpose) {
        return stayPurpose == null || stayPurpose.isBlank() ? LY_DO_MAC_DINH : stayPurpose.trim();
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String boDau(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }

    private static void vien(CellStyle s) {
        s.setBorderTop(BorderStyle.THIN);
        s.setBorderBottom(BorderStyle.THIN);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
    }

    private static void o(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value == null ? "" : value);
        if (style != null) cell.setCellStyle(style);
    }

    private static String nhanGioiTinh(Gender g) {
        if (g == null) return "";
        return switch (g) {
            case MALE -> "Nam";
            case FEMALE -> "Nữ";
            case OTHER -> "Khác";
        };
    }

    private static String nhanGiayTo(IdType t) {
        if (t == null) return "";
        return switch (t) {
            case CCCD -> "CCCD";
            case PASSPORT -> "Hộ chiếu";
            case OTHER -> "Giấy tờ khác";
        };
    }

    private static String nhanTrangThai(TrangThaiKhaiBao t) {
        return switch (t) {
            case DA_KHAI_BAO -> "Đã khai báo";
            case CHUA_KHAI_BAO -> "Chưa khai báo";
            case QUA_HAN -> "Quá hạn";
        };
    }
}
