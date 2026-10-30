import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { toast } from "sonner";
import { hangPhongService } from "@/services/hangPhongService";
import { phongService } from "@/services/phongService";
import { datPhongService } from "@/services/datPhongService";
import { getErrorMessage } from "@/services/http";
import {
  formatVnd,
  formatDate,
  getTodayLocalDateString,
  getTomorrowLocalDateString,
} from "@/lib/format";
import { UPSELL_PACKAGES } from "@/constants/datPhong.constant";
import type {
  DatPhongCreateRequest,
  DatPhongResponse,
  HangPhongResponse,
  PhongResponse,
  SelectedRoomItem,
  AccompanyingGuestItem,
} from "@/types";
import PATH from "@/configs/path";
import {
  isVietnamNationality,
  maskIdNumber,
  normalizeIdNumber,
  validateIdNumber,
} from "@/lib/residence";

const generateUniqueId = (prefix = "") => {
  const randomStr =
    typeof window !== "undefined" &&
    window.crypto &&
    typeof window.crypto.randomUUID === "function"
      ? window.crypto.randomUUID().replace(/-/g, "").slice(0, 8)
      : Math.random().toString(36).substring(2, 10);
  return prefix ? `${prefix}-${randomStr}` : randomStr;
};

export const getTodayString = () => getTodayLocalDateString();

/** Khách đi cùng không có ô loại giấy tờ: người nước ngoài -> hộ chiếu; người Việt nhập toàn số -> CCCD. */
function guessIdType(
  nationality: string,
  idNumber: string,
): "CCCD" | "PASSPORT" {
  if (!isVietnamNationality(nationality)) return "PASSPORT";
  return /^\d+$/.test(normalizeIdNumber(idNumber)) ? "CCCD" : "PASSPORT";
}

/**
 * Custom hook quản lý toàn bộ nghiệp vụ và state của màn hình Đặt phòng tại quầy (POS Desk)
 *
 * @trace UC08, UC09
 */
export function useDatPhongTaiQuay() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const editBookingId = searchParams.get("editBookingId");

  const [editingBooking, setEditingBooking] = useState<DatPhongResponse | null>(
    null,
  );
  const [hangPhongs, setHangPhongs] = useState<HangPhongResponse[]>([]);
  const [allRooms, setAllRooms] = useState<PhongResponse[]>([]);
  const [loading, setLoading] = useState(true);

  // Giỏ hàng danh sách các phòng được chọn (Multi-room selection)
  const [selectedRooms, setSelectedRooms] = useState<SelectedRoomItem[]>([]);

  // Form states
  const [checkInDate, setCheckInDate] = useState(() =>
    getTodayLocalDateString(),
  );
  const [checkOutDate, setCheckOutDate] = useState(() =>
    getTomorrowLocalDateString(),
  );
  const [contactName, setContactName] = useState("");
  const [contactPhone, setContactPhone] = useState("");
  const [contactEmail, setContactEmail] = useState("");
  const [idNumber, setIdNumber] = useState("");
  const [idType, setIdType] = useState<"CCCD" | "PASSPORT">("CCCD");
  /** Sửa đơn: số giấy tờ đang lưu (đã che) — ô nhập để trống nghĩa là giữ nguyên số này */
  const [savedIdMasked, setSavedIdMasked] = useState("");

  // Danh sách khách đi cùng (Accompanying Guests - NĐ 356)
  const [accompanyingGuests, setAccompanyingGuests] = useState<
    AccompanyingGuestItem[]
  >([]);

  const [specialRequest, setSpecialRequest] = useState("");
  const [connectingRoomRequired, setConnectingRoomRequired] = useState(false);
  const [consentAccepted, setConsentAccepted] = useState(true);
  const [selectedAddons, setSelectedAddons] = useState<string[]>([]);
  const [discountPercent, setDiscountPercent] = useState<number>(0);

  // Tùy chọn thanh toán Tiền mặt / VietQR
  const [paymentMethod, setPaymentMethod] = useState<"CASH" | "VIETQR">("CASH");
  const [cashTendered, setCashTendered] = useState<string>("");

  // Success / Modal states
  const [submitting, setSubmitting] = useState(false);
  const [createdBooking, setCreatedBooking] = useState<DatPhongResponse | null>(
    null,
  );
  const [showQrModal, setShowQrModal] = useState(false);

  useEffect(() => {
    let alive = true;
    Promise.all([
      hangPhongService.listActive(0, 50),
      phongService.filter({ size: 100 }),
      editBookingId
        ? datPhongService.layChiTiet(editBookingId)
        : Promise.resolve(null),
    ])
      .then(([hpRes, roomRes, bookingDetail]) => {
        if (!alive) return;
        const hps = hpRes.data || [];
        const rooms = roomRes.data || [];
        setHangPhongs(hps);
        setAllRooms(rooms);

        if (bookingDetail) {
          setEditingBooking(bookingDetail);
          setContactName(bookingDetail.contactName || "");
          setContactPhone(bookingDetail.contactPhone || "");
          setContactEmail(bookingDetail.contactEmail || "");
          // Không đưa số đã che (****1234) vào ô nhập — gửi lại sẽ ghi đè số thật bằng chuỗi che
          setIdNumber("");
          setSavedIdMasked(bookingDetail.idNumberMasked || "");
          setCheckInDate(bookingDetail.checkInDate);
          setCheckOutDate(bookingDetail.checkOutDate);
          if (bookingDetail.specialRequest) {
            setSpecialRequest(bookingDetail.specialRequest);
          }

          // Phục hồi phòng ban đầu được chọn (hỗ trợ nhiều phòng)
          let restoredRooms: SelectedRoomItem[] = [];

          if (bookingDetail.details && bookingDetail.details.length > 0) {
            restoredRooms = bookingDetail.details.map((d, index) => {
              const targetHp =
                hps.find((hp) => hp.id === d.hangPhongId) ||
                hps.find((hp) => hp.id === bookingDetail.hangPhongId);
              const roomNumStr = d.roomNumber || "";
              const assignedRoomObj = d.phongId
                ? rooms.find((r) => r.id === d.phongId)
                : d.roomNumber
                  ? rooms.find(
                      (r) =>
                        r.roomNumber === roomNumStr.replace(/^P\./i, "").trim(),
                    )
                  : null;

              return {
                cartItemId: `edit-room-${d.id || index}`,
                hangPhongId: d.hangPhongId || bookingDetail.hangPhongId || "",
                hangPhongName:
                  targetHp?.name ||
                  d.hangPhongName ||
                  bookingDetail.hangPhongName ||
                  `Phòng ${index + 1}`,
                basePrice: d.ratePerNight
                  ? Number(d.ratePerNight)
                  : targetHp
                    ? Number(targetHp.basePrice)
                    : Math.round(
                        (bookingDetail.estimatedTotal || 0) /
                          (bookingDetail.details?.length || 1),
                      ),
                vatRate:
                  targetHp?.vatRate != null ? Number(targetHp.vatRate) : 8,
                numAdults: targetHp?.maxAdults || 2,
                numChildren: 0,
                assignedRoomId: assignedRoomObj?.id || d.phongId || undefined,
                assignedRoomNumber:
                  assignedRoomObj?.roomNumber || d.roomNumber || undefined,
              };
            });
          } else {
            const rawName = bookingDetail.hangPhongName || "";
            const matchX = rawName.match(/^(\d+)\s*x\s*(.+)$/i);

            let assignedRoomNumbers: string[] = [];
            if (bookingDetail.roomNumber) {
              assignedRoomNumbers = bookingDetail.roomNumber
                .split(",")
                .map((s) => s.trim().replace(/^P\./i, ""));
            }

            if (matchX) {
              const qty = parseInt(matchX[1], 10);
              const hpName = matchX[2].trim();
              const targetHp =
                hps.find(
                  (hp) => hp.name.toLowerCase() === hpName.toLowerCase(),
                ) || hps.find((hp) => hp.id === bookingDetail.hangPhongId);

              for (let i = 0; i < qty; i++) {
                const roomNum = assignedRoomNumbers[i];
                const foundRoomObj = roomNum
                  ? rooms.find((r) => r.roomNumber === roomNum)
                  : null;

                restoredRooms.push({
                  cartItemId: `edit-room-${bookingDetail.id}-${i}`,
                  hangPhongId: targetHp?.id || bookingDetail.hangPhongId || "",
                  hangPhongName: targetHp?.name || hpName,
                  basePrice: targetHp
                    ? Number(targetHp.basePrice)
                    : Math.round((bookingDetail.estimatedTotal || 0) / qty),
                  vatRate:
                    targetHp?.vatRate != null ? Number(targetHp.vatRate) : 8,
                  numAdults: targetHp?.maxAdults || 2,
                  numChildren: 0,
                  assignedRoomId:
                    foundRoomObj?.id ||
                    (i === 0 ? bookingDetail.phongId || undefined : undefined),
                  assignedRoomNumber:
                    foundRoomObj?.roomNumber ||
                    roomNum ||
                    (i === 0
                      ? bookingDetail.roomNumber || undefined
                      : undefined),
                });
              }
            } else if (rawName.includes(",")) {
              const parts = rawName
                .split(",")
                .map((s) => s.trim())
                .filter(Boolean);
              restoredRooms = parts.map((partName, i) => {
                const targetHp =
                  hps.find(
                    (hp) => hp.name.toLowerCase() === partName.toLowerCase(),
                  ) || hps.find((hp) => hp.id === bookingDetail.hangPhongId);
                const roomNum = assignedRoomNumbers[i];
                const foundRoomObj = roomNum
                  ? rooms.find((r) => r.roomNumber === roomNum)
                  : null;

                return {
                  cartItemId: `edit-room-${i}`,
                  hangPhongId: targetHp?.id || bookingDetail.hangPhongId || "",
                  hangPhongName: targetHp?.name || partName,
                  basePrice: targetHp ? Number(targetHp.basePrice) : 0,
                  vatRate:
                    targetHp?.vatRate != null ? Number(targetHp.vatRate) : 8,
                  numAdults: targetHp?.maxAdults || 2,
                  numChildren: 0,
                  assignedRoomId:
                    foundRoomObj?.id ||
                    (i === 0 ? bookingDetail.phongId || undefined : undefined),
                  assignedRoomNumber:
                    foundRoomObj?.roomNumber ||
                    roomNum ||
                    (i === 0
                      ? bookingDetail.roomNumber || undefined
                      : undefined),
                };
              });
            } else {
              const targetHp = hps.find(
                (hp) => hp.id === bookingDetail.hangPhongId,
              );
              restoredRooms = [
                {
                  cartItemId: `edit-room-${bookingDetail.id}`,
                  hangPhongId: bookingDetail.hangPhongId || "",
                  hangPhongName:
                    targetHp?.name ||
                    bookingDetail.hangPhongName ||
                    "Phòng ban đầu",
                  basePrice: targetHp
                    ? Number(targetHp.basePrice)
                    : Math.round((bookingDetail.estimatedTotal || 0) / 1),
                  vatRate:
                    targetHp?.vatRate != null ? Number(targetHp.vatRate) : 8,
                  numAdults:
                    bookingDetail.numAdults || targetHp?.maxAdults || 2,
                  numChildren: bookingDetail.numChildren || 0,
                  assignedRoomId: bookingDetail.phongId || undefined,
                  assignedRoomNumber: bookingDetail.roomNumber || undefined,
                },
              ];
            }
          }

          setSelectedRooms(restoredRooms);
        }
      })
      .catch((err) => toast.error(getErrorMessage(err)))
      .finally(() => alive && setLoading(false));

    return () => {
      alive = false;
    };
  }, [editBookingId]);

  // Đổi ngày lưu trú -> tải lại tồn kho theo đúng khoảng [checkIn, checkOut) để giới hạn số phòng thêm vào giỏ
  useEffect(() => {
    if (!checkInDate || !checkOutDate || checkOutDate <= checkInDate) return;
    let alive = true;
    hangPhongService
      .listActive(0, 50, undefined, {
        checkIn: checkInDate,
        checkOut: checkOutDate,
      })
      .then((res) => alive && setHangPhongs(res.data || []))
      .catch((err) => alive && toast.error(getErrorMessage(err)));
    return () => {
      alive = false;
    };
  }, [checkInDate, checkOutDate]);

  // Tính số đêm lưu trú
  const calculateNights = () => {
    if (!checkInDate || !checkOutDate) return 1;
    const start = new Date(checkInDate);
    const end = new Date(checkOutDate);
    const diff = Math.max(
      1,
      Math.ceil((end.getTime() - start.getTime()) / (1000 * 3600 * 24)),
    );
    return diff;
  };

  const nights = calculateNights();

  // Đếm số lượng phòng theo Hạng phòng
  const getCountByHangPhong = (hangPhongId: string) => {
    return selectedRooms.filter((r) => r.hangPhongId === hangPhongId).length;
  };

  // Phòng của chính đơn đang sửa đã bị trừ tồn kho -> cộng lại, nếu không sẽ tự chặn chính mình
  const getHeldByEditingBooking = (hangPhongId: string) => {
    if (!editingBooking?.details?.length) return 0;
    return editingBooking.details.filter(
      (detail) => detail.hangPhongId === hangPhongId,
    ).length;
  };

  // Số phòng hạng này còn thêm được vào giỏ cho khoảng ngày đang chọn
  const getRemainingByHangPhong = (hp: HangPhongResponse) => {
    const available = (hp.soPhongTrong ?? 0) + getHeldByEditingBooking(hp.id);
    return Math.max(0, available - getCountByHangPhong(hp.id));
  };

  // Thao tác thêm phòng vào giỏ
  const handleAddRoomType = (hp: HangPhongResponse) => {
    if (getRemainingByHangPhong(hp) <= 0) {
      toast.error(`${hp.name} đã hết phòng trống cho khoảng ngày đã chọn.`);
      return;
    }
    const vatRate = hp.vatRate != null ? Number(hp.vatRate) : 8;
    const newItem: SelectedRoomItem = {
      cartItemId: generateUniqueId(`room-${hp.id}`),
      hangPhongId: hp.id,
      hangPhongName: hp.name,
      basePrice: Number(hp.basePrice),
      vatRate,
      numAdults: hp.maxAdults ?? 2,
      numChildren: 0,
    };
    setSelectedRooms((prev) => [...prev, newItem]);
    toast.success(`Đã thêm 1 phòng ${hp.name} vào hóa đơn gộp!`);
  };

  // Thao tác xóa phòng khỏi giỏ
  const handleRemoveRoom = (cartItemId: string) => {
    setSelectedRooms((prev) =>
      prev.filter((item) => item.cartItemId !== cartItemId),
    );
  };

  // Cập nhật số người trong phòng
  const handleUpdateRoomGuests = (
    cartItemId: string,
    field: "numAdults" | "numChildren",
    val: number,
  ) => {
    setSelectedRooms((prev) =>
      prev.map((item) =>
        item.cartItemId === cartItemId
          ? { ...item, [field]: Math.max(0, val) }
          : item,
      ),
    );
  };

  // Gán / Đổi số phòng thực tế cho item trong giỏ
  const handleAssignRoom = (
    cartItemId: string,
    roomId: string,
    roomNumber?: string,
  ) => {
    setSelectedRooms((prev) =>
      prev.map((item) =>
        item.cartItemId === cartItemId
          ? {
              ...item,
              assignedRoomId: roomId || undefined,
              assignedRoomNumber: roomNumber || undefined,
            }
          : item,
      ),
    );
  };

  // Tính tổng tiền phòng (Tất cả các phòng trong giỏ * số đêm)
  const roomSubtotal = selectedRooms.reduce(
    (sum, item) => sum + item.basePrice * nights,
    0,
  );

  // Tổng tiền các gói đi kèm
  const addonTotal = selectedAddons.reduce((sum, addonId) => {
    const pkg = UPSELL_PACKAGES.find((p) => p.id === addonId);
    return sum + (pkg ? pkg.price : 0);
  }, 0);

  const rawTotal = roomSubtotal + addonTotal;
  const discountAmount = Math.round((rawTotal * discountPercent) / 100);
  const subtotalAfterDiscount = Math.max(0, rawTotal - discountAmount);

  // [BR-BIZ-40] Công thức: Tiền khách phải trả = Tiền phòng (sau chiết khấu) + Thuế VAT (Không tính 5% SVC)
  const discountRatio = rawTotal > 0 ? subtotalAfterDiscount / rawTotal : 1;
  const vatAmount =
    selectedRooms.reduce((sum, item) => {
      const roomRate = item.vatRate != null ? Number(item.vatRate) : 8;
      const roomTotal = item.basePrice * nights * discountRatio;
      return sum + Math.round(roomTotal * (roomRate / 100));
    }, 0) +
    (addonTotal > 0 ? Math.round(addonTotal * discountRatio * 0.08) : 0);

  const estimatedTotal = subtotalAfterDiscount + vatAmount;

  // Tính toán tiền thừa khi trả tiền mặt
  const cashTenderedNum = Number(cashTendered) || 0;
  const cashChange = cashTenderedNum - estimatedTotal;

  // Chênh lệch giá khi chỉnh sửa đơn (Giá ban đầu đã gồm VAT do backend tính)
  const originalTotal = editingBooking
    ? Math.round(Number(editingBooking.estimatedTotal || 0))
    : 0;
  const priceDiff = estimatedTotal - originalTotal;

  // Thêm 1 dòng khai báo khách đi cùng
  const handleAddAccompanyingGuest = () => {
    setAccompanyingGuests((prev) => [
      ...prev,
      {
        id: generateUniqueId("guest"),
        fullName: "",
        idNumber: "",
        dateOfBirth: "",
        gender: "",
        nationality: "Việt Nam",
      },
    ]);
  };

  // Xóa khách đi cùng khỏi danh sách
  const handleRemoveAccompanyingGuest = (id: string) => {
    setAccompanyingGuests((prev) => prev.filter((g) => g.id !== id));
  };

  // Cập nhật thông tin khách đi cùng
  const handleUpdateAccompanyingGuest = (
    id: string,
    field: keyof AccompanyingGuestItem,
    val: string,
  ) => {
    setAccompanyingGuests((prev) =>
      prev.map((g) => (g.id === id ? { ...g, [field]: val } : g)),
    );
  };

  const toggleAddon = (id: string) => {
    setSelectedAddons((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id],
    );
  };

  // Xử lý tạo HOẶC CẬP NHẬT 1 HÓA ĐƠN MASTER TỔNG DUY NHẤT cho toàn bộ các phòng của khách hàng
  const handleCreateWalkInBooking = async (e: React.FormEvent) => {
    e.preventDefault();
    if (selectedRooms.length === 0) {
      toast.error("Vui lòng chọn ít nhất 1 phòng!");
      return;
    }
    if (!contactName.trim() || !contactPhone.trim()) {
      toast.error("Vui lòng điền Họ tên và Số điện thoại khách hàng!");
      return;
    }

    // Đổi ngày sau khi đã thêm phòng có thể làm giỏ vượt tồn kho của khoảng ngày mới
    const overbookedHangPhong = hangPhongs.find(
      (hp) =>
        getCountByHangPhong(hp.id) >
        (hp.soPhongTrong ?? 0) + getHeldByEditingBooking(hp.id),
    );
    if (overbookedHangPhong) {
      toast.error(
        `${overbookedHangPhong.name} chỉ còn ${(overbookedHangPhong.soPhongTrong ?? 0) + getHeldByEditingBooking(overbookedHangPhong.id)} phòng trống cho khoảng ngày đã chọn. Vui lòng bớt phòng hoặc đổi ngày.`,
      );
      return;
    }

    // KIỂM TRA QUY TẮC SỐ LƯỢNG KHÁCH KHAI BÁO VỚI SỐ NGƯỜI LỚN TRONG PHÒNG
    const totalAdults = selectedRooms.reduce((sum, r) => sum + r.numAdults, 0);
    const declaredGuestCount = 1 + accompanyingGuests.length; // 1 Khách chính + số khách đi cùng

    if (declaredGuestCount < totalAdults) {
      toast.error(
        `Danh sách phòng đã chọn có tổng cộng ${totalAdults} người lớn, nhưng bạn mới khai báo ${declaredGuestCount} người (${contactName.trim()} + ${accompanyingGuests.length} khách đi cùng). Vui lòng khai báo thêm ${totalAdults - declaredGuestCount} khách đi cùng trước khi check-in!`,
      );
      return;
    }

    // Kiểm tra định dạng CCCD/Hộ chiếu người đặt (không bắt buộc nhập, nhưng nhập thì phải đúng)
    if (idNumber.trim()) {
      const loi = validateIdNumber(idType, idNumber, "của khách đặt phòng");
      if (loi) {
        toast.error(loi);
        return;
      }
    }

    // Kiểm tra thông tin từng khách đi cùng
    for (let i = 0; i < accompanyingGuests.length; i++) {
      const g = accompanyingGuests[i];
      if (!g.fullName.trim()) {
        toast.error(`Vui lòng nhập Họ và tên cho Khách đi cùng #${i + 1}!`);
        return;
      }
      if (!g.idNumber.trim()) {
        toast.error(
          `Vui lòng nhập Số CCCD/Passport cho Khách đi cùng #${i + 1} (${g.fullName})!`,
        );
        return;
      }
      const loi = validateIdNumber(
        guessIdType(g.nationality, g.idNumber),
        g.idNumber,
        `của khách đi cùng #${i + 1} (${g.fullName})`,
      );
      if (loi) {
        toast.error(loi);
        return;
      }
    }

    // Tổng hợp danh sách chi tiết các phòng trong đơn tổng
    const roomBreakdown = selectedRooms
      .map(
        (r, idx) =>
          `Phòng ${idx + 1}: ${r.hangPhongName} (${r.numAdults} NL${r.numChildren > 0 ? `, ${r.numChildren} TE` : ""})`,
      )
      .join("; ");

    // Danh sách số phòng thực tế được gán
    const assignedRoomsText = selectedRooms
      .map(
        (r, idx) =>
          `Phòng ${idx + 1} (${r.hangPhongName}): ${r.assignedRoomNumber ? `Số phòng ${r.assignedRoomNumber}` : "Chưa gán"}`,
      )
      .join("; ");

    const paymentDetailText =
      paymentMethod === "CASH"
        ? `[Thanh toán: Tiền mặt - Khách đưa: ${cashTendered ? formatVnd(cashTenderedNum) : "Đủ tiền"}${cashTenderedNum > 0 ? ` - Tiền thừa: ${cashChange >= 0 ? formatVnd(cashChange) : "Còn thiếu " + formatVnd(-cashChange)}` : ""}]`
        : `[Thanh toán: Chuyển khoản VietQR Ngân hàng]`;

    const addonNames = selectedAddons
      .map((id) => UPSELL_PACKAGES.find((p) => p.id === id)?.name)
      .filter(Boolean)
      .join(", ");

    // Khai báo danh sách khách đi cùng NĐ 356
    const accompanyingGuestsText =
      accompanyingGuests.length > 0
        ? `[Khai báo NĐ 356 - Khách đi cùng (${accompanyingGuests.length} người): ${accompanyingGuests.map((g, i) => `#${i + 1} ${g.fullName || "Khách"} (Giấy tờ: ${maskIdNumber(g.idNumber) || "Chưa có"})`).join("; ")}]`
        : "";

    const fullSpecialRequest = [
      `[HÓA ĐƠN TỔNG GỘP - ĐOÀN ${selectedRooms.length} PHÒNG]`,
      `[Gán phòng thực tế: ${assignedRoomsText}]`,
      accompanyingGuestsText,
      paymentDetailText,
      `[Chi tiết hạng phòng: ${roomBreakdown}]`,
      connectingRoomRequired
        ? "[Yêu cầu các phòng xếp gần nhau / cửa nối]"
        : "",
      specialRequest.trim(),
      addonNames ? `[Dịch vụ 5★ đi kèm: ${addonNames}]` : "",
      discountPercent > 0 ? `[Chiết khấu Lễ tân: -${discountPercent}%]` : "",
    ]
      .filter(Boolean)
      .join(" | ");

    // Tính tổng trẻ em toàn đoàn
    const totalChildren = selectedRooms.reduce(
      (sum, r) => sum + r.numChildren,
      0,
    );

    const payload: DatPhongCreateRequest = {
      hangPhongId: selectedRooms[0]?.hangPhongId || "", // Hạng phòng đại diện chính
      hangPhongIds: selectedRooms.map((r) => r.hangPhongId), // Danh sách tất cả các hạng phòng trong giỏ
      contactName: contactName.trim(),
      contactEmail: contactEmail.trim() || undefined,
      contactPhone: contactPhone.trim(),
      idNumber: normalizeIdNumber(idNumber) || undefined,
      idType: idNumber.trim() ? idType : undefined,
      checkInDate,
      checkOutDate,
      numAdults: totalAdults,
      numChildren: totalChildren,
      specialRequest: fullSpecialRequest,
      consentAccepted,
    };

    // TRƯỜNG HỢP 1: CẬP NHẬT ĐƠN ĐẶT PHÒNG ĐÃ CÓ (EDIT MODE)
    if (editingBooking) {
      setSubmitting(true);
      try {
        const updated = await datPhongService.capNhatDatPhongAdmin(
          editingBooking.id,
          payload,
        );
        toast.success(
          `Đã cập nhật đơn đặt phòng #${updated.bookingCode} thành công!`,
        );
        navigate(PATH.ADMIN_RESERVATIONS);
      } catch (err) {
        toast.error(getErrorMessage(err));
      } finally {
        setSubmitting(false);
      }
      return;
    }

    // TRƯỜNG HỢP 2: TẠO ĐƠN MỚI TẠI QUẦY (WALK-IN)
    setSubmitting(true);
    try {
      const created = await datPhongService.taoDatPhongTaiQuay(payload);
      let finalBooking = created;
      let paymentConfirmed = false;
      try {
        const confirmed = await datPhongService.xacNhanThanhToanTaiQuay(
          created.id,
          "CASH",
        );
        finalBooking = confirmed;
        paymentConfirmed = true;

        // Không tự check-in ở đây nữa: check-in bắt buộc khai báo lưu trú đủ & đúng giấy tờ thật
        // (Luật Cư trú Đ.30) -> lễ tân chuyển sang trang Check-in (nút trong hộp thoại thành công).
      } catch (err) {
        toast.warning(
          `Đơn #${created.bookingCode} đã tạo nhưng chưa xác nhận được thanh toán: ${getErrorMessage(err)}`,
        );
        finalBooking = created;
      }
      setCreatedBooking(finalBooking);
      if (checkInDate === getTodayString()) {
        if (paymentConfirmed) {
          toast.success(
            "Đã tạo đơn tại quầy. Tiếp tục khai báo lưu trú để nhận phòng.",
          );
        }
      } else {
        toast.success(
          `Đặt trước phòng tại quầy thành công! Đơn ở trạng thái Đã xác nhận (Ngày nhận phòng: ${formatDate(checkInDate)}).`,
        );
      }
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  /** Chuyển sang trang Check-in, điền sẵn người đặt + khách đi cùng (ngày sinh/giới tính lễ tân nhập theo giấy tờ). */
  const goToCheckIn = (bookingIdToCheckIn: string) => {
    navigate(`${PATH.ADMIN_CHECK_IN_ONLINE}?bookingId=${bookingIdToCheckIn}`, {
      state: {
        prefillGuests: [
          {
            fullName: contactName.trim(),
            idNumber: normalizeIdNumber(idNumber),
            idType,
          },
          ...accompanyingGuests.map((g) => ({
            fullName: g.fullName,
            idNumber: g.idNumber,
            dateOfBirth: g.dateOfBirth || "",
            gender: g.gender || "",
            nationality: g.nationality || "Việt Nam",
          })),
        ],
      },
    });
  };

  return {
    navigate,
    goToCheckIn,
    editBookingId,
    editingBooking,
    hangPhongs,
    allRooms,
    loading,
    selectedRooms,
    checkInDate,
    setCheckInDate,
    checkOutDate,
    setCheckOutDate,
    contactName,
    setContactName,
    contactPhone,
    setContactPhone,
    contactEmail,
    setContactEmail,
    idNumber,
    setIdNumber,
    idType,
    setIdType,
    savedIdMasked,
    accompanyingGuests,
    specialRequest,
    setSpecialRequest,
    connectingRoomRequired,
    setConnectingRoomRequired,
    consentAccepted,
    setConsentAccepted,
    selectedAddons,
    discountPercent,
    setDiscountPercent,
    paymentMethod,
    setPaymentMethod,
    cashTendered,
    setCashTendered,
    submitting,
    createdBooking,
    setCreatedBooking,
    showQrModal,
    setShowQrModal,
    nights,
    roomSubtotal,
    addonTotal,
    discountAmount,
    vatAmount,
    estimatedTotal,
    cashTenderedNum,
    cashChange,
    originalTotal,
    priceDiff,
    handleAddRoomType,
    handleRemoveRoom,
    handleUpdateRoomGuests,
    handleAssignRoom,
    getCountByHangPhong,
    getRemainingByHangPhong,
    handleAddAccompanyingGuest,
    handleRemoveAccompanyingGuest,
    handleUpdateAccompanyingGuest,
    toggleAddon,
    handleCreateWalkInBooking,
    getTodayString,
    isCheckInToday: checkInDate === getTodayString(),
  };
}
