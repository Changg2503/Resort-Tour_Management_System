/* eslint-disable react-hooks/set-state-in-effect */
import React, { useState, useEffect, useMemo } from 'react';
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import axios from 'axios';
import {
  AlertTriangle,
  ArrowLeft,
  Banknote,
  CalendarDays,
  CheckCircle2,
  FileCheck,
  FileText,
  Hotel,
  Mail,
  Phone,
  QrCode,
  ShieldCheck,
  Trash2,
  UserCheck,
  UserPlus,
  Users,
  Wallet,
  X,
} from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import { Input, Select } from '@/components/common/Field';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import { datPhongService, phongService } from '@/services';
import { formatDate, formatVnd, getTodayLocalDateString } from '@/lib/format';
import { getErrorMessage } from '@/services/http';
import PATH from '@/configs/path';
import {
  DEFAULT_STAY_PURPOSE,
  ID_TYPE_LABEL,
  isVietnamNationality,
  lastFourOfMasked,
  maskIdNumber,
  normalizeIdNumber,
  validateGuest,
  type GuestFormValues,
} from '@/lib/residence';
import type {
  DatPhongResponse,
  PhongResponse,
  CheckInRequest,
  GuestDeclarationDto,
  GuestIdType,
  ChiTietPhongGanDto,
  ChiTietDatPhongResponse,
} from '@/types';

/** Một khách trên form khai báo; chiTietId = phòng (chi tiết đặt phòng) khách ở. */
type GuestForm = GuestFormValues & { isPrimaryGuest: boolean; chiTietId: string };

/** Dữ liệu điền sẵn khi chuyển từ màn đặt phòng tại quầy (walk-in) sang check-in. */
export interface CheckInPrefillState {
  prefillGuests?: Array<Partial<GuestFormValues>>;
}

function emptyGuest(isPrimaryGuest: boolean, chiTietId: string, base?: Partial<GuestFormValues>): GuestForm {
  const nationality = base?.nationality?.trim() || 'Việt Nam';
  return {
    fullName: base?.fullName ?? '',
    dateOfBirth: base?.dateOfBirth ?? '',
    gender: base?.gender ?? '',
    idType: base?.idType ?? (isVietnamNationality(nationality) ? 'CCCD' : 'PASSPORT'),
    idNumber: base?.idNumber ?? '',
    nationality,
    permanentAddress: base?.permanentAddress ?? '',
    isPrimaryGuest,
    chiTietId,
  };
}

/**
 * Trang Check-in Booking Online cho Lễ tân.
 * Tải toàn bộ thông tin khách đã đặt online, hỗ trợ gán phòng thực tế,
 * khai báo lưu trú theo NĐ 356 và thanh toán số tiền còn lại tại quầy.
 *
 * @trace UC08, UC09 | ADR-001
 */
export default function CheckInBookingOnlinePage() {
  const navigate = useNavigate();
  const location = useLocation();
  const prefillGuests = (location.state as CheckInPrefillState | null)?.prefillGuests;
  const [searchParams] = useSearchParams();
  const bookingId = searchParams.get('bookingId');

  const [booking, setBooking] = useState<DatPhongResponse | null>(null);
  const [rooms, setRooms] = useState<PhongResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  // State quản lý việc gán phòng thực tế (chiTietDatPhongId -> phongId)
  const [roomAssignments, setRoomAssignments] = useState<Record<string, string>>({});

  // Danh sách khách khai báo lưu trú thực tế
  const [guests, setGuests] = useState<GuestForm[]>([]);

  // Quyết toán tại quầy
  const [paymentMethod, setPaymentMethod] = useState<'CASH' | 'VIETQR'>('CASH');
  const [cashTendered, setCashTendered] = useState<string>('');
  const [showQrModal, setShowQrModal] = useState(false);
  const [consentAccepted, setConsentAccepted] = useState(true);

  // Số CCCD người đặt nhập lúc check-in khác số đã lưu khi đặt phòng -> chờ lễ tân xác nhận đổi
  const [cccdMismatch, setCccdMismatch] = useState<{
    thongBao: string;
    soDaLuu?: string | null;
    soMoi?: string | null;
    request: CheckInRequest;
  } | null>(null);

  // 1. Tải thông tin đơn đặt phòng và danh sách phòng vật lý
  useEffect(() => {
    if (!bookingId) {
      toast.error('Không tìm thấy mã đơn đặt phòng cần check-in');
      navigate(PATH.ADMIN_RESERVATIONS);
      return;
    }

    let isMounted = true;
    setLoading(true);

    Promise.all([
      datPhongService.layChiTiet(bookingId),
      phongService.filter({ size: 100 }),
    ])
      .then(([bookingData, roomPaging]) => {
        if (!isMounted) return;
        setBooking(bookingData);
        setRooms(roomPaging.data ?? []);

        // Khởi tạo gán phòng
        const initialAssignments: Record<string, string> = {};
        if (bookingData.details && bookingData.details.length > 0) {
          bookingData.details.forEach((detailItem) => {
            if (detailItem.id && detailItem.phongId) {
              initialAssignments[detailItem.id] = detailItem.phongId;
            }
          });
        } else if (bookingData.chiTietDatPhongId && bookingData.phongId) {
          initialAssignments[bookingData.chiTietDatPhongId] = bookingData.phongId;
        }
        setRoomAssignments(initialAssignments);

        // Khởi tạo danh sách khách lưu trú: người đặt + (nếu có) dữ liệu điền sẵn từ màn walk-in.
        // Không điền giá trị giả cho ngày sinh / giới tính — lễ tân nhập theo giấy tờ thật.
        const detailIds = (bookingData.details ?? []).map((d) => d.id).filter(Boolean);
        const singleDetailId =
          detailIds.length === 1 ? detailIds[0] : detailIds.length === 0 ? bookingData.chiTietDatPhongId ?? '' : '';
        const seeds = prefillGuests && prefillGuests.length > 0
          ? prefillGuests
          : [{ fullName: bookingData.contactName || '' }];
        setGuests(seeds.map((seed, index) => emptyGuest(index === 0, singleDetailId, seed)));
      })
      .catch((error: unknown) => {
        if (!isMounted) return;
        toast.error(getErrorMessage(error));
        navigate(PATH.ADMIN_RESERVATIONS);
      })
      .finally(() => {
        if (isMounted) setLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [bookingId, navigate, prefillGuests]);

  // Danh sách các phòng trong đơn đặt phòng
  const detailsToAssign: ChiTietDatPhongResponse[] = useMemo(() => {
    if (!booking) return [];
    if (booking.details && booking.details.length > 0) {
      return booking.details;
    }
    return [
      {
        id: booking.chiTietDatPhongId || 'detail-default',
        hangPhongId: booking.hangPhongId,
        hangPhongName: booking.hangPhongName,
        phongId: booking.phongId,
        roomNumber: booking.roomNumber,
      },
    ];
  }, [booking]);

  // Tính số đêm lưu trú
  const nights = useMemo(() => {
    if (!booking?.checkInDate || !booking?.checkOutDate) return 1;
    const diffTime = Math.abs(
      new Date(booking.checkOutDate).getTime() - new Date(booking.checkInDate).getTime()
    );
    return Math.max(1, Math.ceil(diffTime / (1000 * 60 * 60 * 24)));
  }, [booking]);

  // Tính toán số tiền quyết toán
  const remainingAmount = useMemo(() => {
    if (!booking) return 0;
    return Math.max(0, (booking.estimatedTotal || 0) - (booking.depositAmount || 0));
  }, [booking]);

  const cashTenderedNum = Number(cashTendered) || 0;
  const cashChange = cashTenderedNum - remainingAmount;

  // Thao tác với danh sách khách lưu trú
  const handleAddGuest = () => {
    const defaultDetailId = detailsToAssign.length === 1 ? detailsToAssign[0].id : '';
    setGuests((previousState) => [...previousState, emptyGuest(false, defaultDetailId)]);
  };

  const handleRemoveGuest = (index: number) => {
    if (guests.length <= 1) {
      toast.error('Phải giữ lại thông tin người đặt phòng chính!');
      return;
    }
    setGuests((previousState) => previousState.filter((_, guestIndex) => guestIndex !== index));
  };

  const handleUpdateGuest = <K extends keyof GuestForm>(index: number, field: K, value: GuestForm[K]) => {
    setGuests((previousState) => {
      const nextList = [...previousState];
      const next = { ...nextList[index], [field]: value };
      // BR-LEGAL-14: khách nước ngoài chỉ khai báo bằng hộ chiếu
      if (field === 'nationality' && !isVietnamNationality(String(value))) next.idType = 'PASSPORT';
      nextList[index] = next;
      return nextList;
    });
  };

  // Kiểm tra tất cả các phòng đã được gán
  const allAssigned = useMemo(() => {
    if (detailsToAssign.length === 0) return false;
    return detailsToAssign.every((item) => Boolean(roomAssignments[item.id]));
  }, [detailsToAssign, roomAssignments]);

  // Xử lý gửi Check-in
  const handleSubmitCheckIn = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!booking) return;

    // [BR-BIZ-10] Chặn check-in trước ngày nhận phòng (so sánh theo ngày địa phương)
    const todayStr = getTodayLocalDateString();
    if (booking.checkInDate && booking.checkInDate > todayStr) {
      toast.error(
        `Chưa đến ngày nhận phòng (${formatDate(booking.checkInDate)}). Chỉ có thể làm thủ tục Check-in từ ngày nhận phòng!`
      );
      return;
    }

    // 1. Kiểm tra gán phòng thực tế
    for (let index = 0; index < detailsToAssign.length; index++) {
      const item = detailsToAssign[index];
      if (!roomAssignments[item.id]) {
        const roomLabel = detailsToAssign.length > 1 ? ` (Phòng ${index + 1}: ${item.hangPhongName || 'Hạng phòng'})` : '';
        toast.error(`Vui lòng chọn số phòng thực tế để gán cho khách${roomLabel}!`);
        return;
      }
    }

    // 2. Kiểm tra số lượng người lớn theo luật lưu trú
    const totalAdults = booking.numAdults || 1;
    if (guests.length < totalAdults) {
      toast.error(
        `Đơn đặt phòng có ${totalAdults} người lớn, nhưng hiện tại bạn mới khai báo ${guests.length} người. Vui lòng bấm "+ Thêm người ở cùng" để khai báo đủ ${totalAdults} người trước khi check-in!`
      );
      return;
    }

    // 3. Kiểm tra đủ thông tin khai báo lưu trú của từng khách (Luật Cư trú Đ.30, BR-LEGAL-11/14)
    const seenIds = new Set<string>();
    for (let index = 0; index < guests.length; index++) {
      const guestItem = guests[index];
      const label = `Khách ${index + 1}${guestItem.fullName.trim() ? ` (${guestItem.fullName.trim()})` : ''}`;
      const error = validateGuest(guestItem, label);
      if (error) {
        toast.error(error);
        return;
      }
      const idKey = `${guestItem.idType}:${normalizeIdNumber(guestItem.idNumber)}`;
      if (seenIds.has(idKey)) {
        toast.error(`Số giấy tờ của ${label} bị trùng với khách khác`);
        return;
      }
      seenIds.add(idKey);
      if (detailsToAssign.length > 1 && !guestItem.chiTietId) {
        toast.error(`Vui lòng chọn phòng cho ${label}`);
        return;
      }
    }
    if (detailsToAssign.length > 1) {
      const emptyRoom = detailsToAssign.findIndex((d) => !guests.some((g) => g.chiTietId === d.id));
      if (emptyRoom >= 0) {
        toast.error(`Phòng ${emptyRoom + 1} chưa có khách nào được khai báo`);
        return;
      }
    }

    const primaryIdNumber = normalizeIdNumber(guests[0]?.idNumber || '');

    // 4. Kiểm tra tiền mặt nếu còn nợ tại quầy
    if (remainingAmount > 0 && paymentMethod === 'CASH' && cashTenderedNum < remainingAmount) {
      toast.error(`Số tiền khách đưa chưa đủ để thanh toán phần còn lại (${formatVnd(remainingAmount)})!`);
      return;
    }

    try {
      setSubmitting(true);

      const danhSachPhongGan: ChiTietPhongGanDto[] = detailsToAssign
        .filter((item) => item.id && roomAssignments[item.id])
        .map((item) => ({
          chiTietDatPhongId: item.id,
          phongId: roomAssignments[item.id],
        }));

      const firstDetailId = detailsToAssign[0]?.id || booking.chiTietDatPhongId || undefined;
      const firstPhongId = (firstDetailId ? roomAssignments[firstDetailId] : undefined) || booking.phongId || undefined;

      const request: CheckInRequest = {
        chiTietDatPhongId: firstDetailId,
        phongId: firstPhongId,
        danhSachPhongGan,
        contactIdNumber: primaryIdNumber,
        contactIdType: guests[0]?.idType,
        danhSachKhach: guests.map((g): GuestDeclarationDto => ({
          fullName: g.fullName.trim(),
          dateOfBirth: g.dateOfBirth,
          gender: g.gender as GuestDeclarationDto['gender'],
          idType: g.idType,
          idNumber: normalizeIdNumber(g.idNumber),
          nationality: g.nationality.trim() || 'Việt Nam',
          permanentAddress: g.permanentAddress.trim() || undefined,
          stayPurpose: DEFAULT_STAY_PURPOSE,
          phongId: (g.chiTietId ? roomAssignments[g.chiTietId] : undefined) || firstPhongId,
          isPrimaryGuest: g.isPrimaryGuest,
        })),
      };

      // 5. Đối chiếu CCCD/Hộ chiếu người đặt với số đã lưu khi đặt phòng (tại quầy / khách tự khai)
      const ketQua = await datPhongService.kiemTraCccd(booking.id, {
        idNumber: primaryIdNumber,
        idType: guests[0]?.idType,
      });
      if (!ketQua.khop) {
        const thongBao = ketQua.thongBao || 'Số CCCD/Hộ chiếu không khớp với số đã lưu khi đặt phòng';
        toast.error(thongBao);
        setCccdMismatch({ thongBao, soDaLuu: ketQua.soDaLuuMasked, soMoi: ketQua.soMoiMasked, request });
        return;
      }

      await submitCheckIn(request);
    } catch (error: unknown) {
      toast.error(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  };

  /** Gửi check-in. Backend vẫn tự đối chiếu CCCD: số khác mà chưa xác nhận -> 409 -> hỏi lại lễ tân. */
  const submitCheckIn = async (request: CheckInRequest) => {
    if (!booking) return;
    try {
      await datPhongService.checkInLuuTru(booking.id, request);
      toast.success(
        `Check-in thành công cho khách ${booking.contactName}! Đã bàn giao ${request.danhSachPhongGan?.length ?? 1} phòng.`
      );
      navigate(PATH.ADMIN_RESERVATIONS);
    } catch (error: unknown) {
      if (axios.isAxiosError(error) && error.response?.status === 409 && !request.xacNhanDoiCccd) {
        const thongBao = getErrorMessage(error);
        toast.error(thongBao);
        setCccdMismatch({ thongBao, soDaLuu: booking.idNumberMasked, soMoi: maskIdNumber(request.contactIdNumber), request });
        return;
      }
      throw error;
    }
  };

  const handleConfirmDoiCccd = async () => {
    if (!cccdMismatch) return;
    const request = { ...cccdMismatch.request, xacNhanDoiCccd: true };
    setCccdMismatch(null);
    try {
      setSubmitting(true);
      await submitCheckIn(request);
      toast.info('Đã cập nhật số CCCD/Hộ chiếu mới cho đơn đặt phòng');
    } catch (error: unknown) {
      toast.error(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading || !booking) {
    return <Loading label="Đang tải dữ liệu đơn đặt phòng online…" />;
  }

  return (
    <div className="space-y-6 pb-12">
      {/* HEADER BANNER 5-STAR SANG TRỌNG */}
      <div className="relative overflow-hidden rounded-3xl bg-navy-900 p-6 text-white shadow-xl">
        <div className="pointer-events-none absolute right-0 top-0 h-full w-1/3 bg-linear-to-l from-gold-400 to-transparent opacity-10" />
        <div className="relative z-10 flex flex-col justify-between gap-4 md:flex-row md:items-center">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <span className="flex items-center gap-1 rounded-full border border-sky-500/30 bg-sky-500/20 px-3 py-1 text-xs font-bold text-sky-400">
                <UserCheck size={14} /> CHẾ ĐỘ CHECK-IN BOOKING ONLINE
              </span>
              <span className="rounded-full bg-white/10 px-3 py-1 font-mono text-xs text-gold-300">
                Mã booking: #{booking.bookingCode}
              </span>
            </div>
            <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">
              Checkin Booking
            </h1>
            <p className="mt-1 text-xs text-ink-300">
              Khách hàng chính: <strong className="text-white">{booking.contactName}</strong> (
              {booking.contactPhone || 'Chưa có SĐT'} · {booking.contactEmail || 'Chưa có Email'})
            </p>
          </div>

          <div className="flex items-center gap-3">
            <Button
              type="button"
              variant="outline"
              onClick={() => navigate(PATH.ADMIN_RESERVATIONS)}
              className="flex items-center gap-1.5 border-white/20 bg-white/10 text-xs font-bold text-white hover:bg-white/20"
            >
              <ArrowLeft size={16} /> Quay lại Quản lý đặt phòng
            </Button>
          </div>
        </div>
      </div>

      {/* FORM CHECK-IN BỐ CỤC 2 CỘT */}
      <form onSubmit={handleSubmitCheckIn}>
        <div className="grid gap-8 lg:grid-cols-[1.3fr_1fr]">
          {/* CỘT TRÁI: THÔNG TIN ĐƠN ĐẶT ONLINE & GÁN PHÒNG THỰC TẾ */}
          <div className="space-y-6">
            {/* THẺ 1: TÓM TẮT THÔNG TIN ĐƠN ĐẶT ONLINE */}
            <div className="space-y-4 rounded-2xl border border-cream-200 bg-white p-6 shadow-card">
              <div className="flex items-center justify-between border-b border-cream-200 pb-3">
                <h3 className="flex items-center gap-2 text-sm font-bold uppercase tracking-wider text-navy-900">
                  <FileText size={16} className="text-gold-600" /> Thông Tin Đơn Đặt Phòng Trực Tuyến
                </h3>
                <span className="rounded-full bg-gold-50 px-2.5 py-0.5 text-xs font-bold text-gold-700 ring-1 ring-gold-300">
                  {nights} đêm lưu trú
                </span>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 text-xs">
                <div className="flex items-start gap-3 rounded-xl bg-cream-50/60 p-3 border border-cream-100">
                  <CalendarDays size={18} className="mt-0.5 shrink-0 text-navy-700" />
                  <div>
                    <p className="text-ink-400">Thời gian lưu trú:</p>
                    <p className="font-bold text-navy-900 text-sm">
                      {formatDate(booking.checkInDate)} ➔ {formatDate(booking.checkOutDate)}
                    </p>
                    <p className="text-[11px] text-ink-500 mt-0.5">Nhận phòng: 14:00 · Trả phòng: 12:00</p>
                  </div>
                </div>

                <div className="flex items-start gap-3 rounded-xl bg-cream-50/60 p-3 border border-cream-100">
                  <Users size={18} className="mt-0.5 shrink-0 text-navy-700" />
                  <div>
                    <p className="text-ink-400">Quy mô đoàn khách:</p>
                    <p className="font-bold text-navy-900 text-sm">
                      {booking.numAdults} người lớn{booking.numChildren > 0 ? `, ${booking.numChildren} trẻ em` : ''}
                    </p>
                    <p className="text-[11px] text-ink-500 mt-0.5">
                      Tổng số phòng đã đặt: <strong>{detailsToAssign.length} phòng</strong>
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-3 rounded-xl bg-cream-50/60 p-3 border border-cream-100">
                  <Phone size={18} className="mt-0.5 shrink-0 text-navy-700" />
                  <div>
                    <p className="text-ink-400">Số điện thoại liên hệ:</p>
                    <p className="font-bold text-navy-900 text-sm">{booking.contactPhone || 'Chưa cung cấp'}</p>
                  </div>
                </div>

                <div className="flex items-start gap-3 rounded-xl bg-cream-50/60 p-3 border border-cream-100">
                  <Mail size={18} className="mt-0.5 shrink-0 text-navy-700" />
                  <div>
                    <p className="text-ink-400">Email nhận xác nhận:</p>
                    <p className="font-bold text-navy-900 text-sm">{booking.contactEmail || 'Chưa cung cấp'}</p>
                  </div>
                </div>
              </div>

              {booking.specialRequest && (
                <div className="rounded-xl border border-cream-200 bg-amber-50/50 p-3 text-xs">
                  <p className="font-bold text-amber-900">Yêu cầu đặc biệt của khách:</p>
                  <p className="mt-0.5 italic text-amber-800">{booking.specialRequest}</p>
                </div>
              )}
            </div>

            {/* THẺ 2: CHỌN SỐ PHÒNG THỰC TẾ ĐỂ GÁN CHO KHÁCH */}
            <div className="space-y-4 rounded-2xl border border-cream-200 bg-white p-6 shadow-card">
              <div className="flex items-center justify-between border-b border-cream-200 pb-3">
                <h3 className="flex items-center gap-2 text-sm font-bold uppercase tracking-wider text-navy-900">
                  <Hotel size={16} className="text-gold-600" /> 1. Chọn Số Phòng Thực Tế Để Gán Cho Khách ({detailsToAssign.length} phòng) *
                </h3>
                {allAssigned ? (
                  <span className="flex items-center gap-1 rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800 ring-1 ring-emerald-300">
                    <CheckCircle2 size={13} /> Đã gán đủ {detailsToAssign.length} phòng
                  </span>
                ) : (
                  <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-800">
                    Cần gán phòng
                  </span>
                )}
              </div>

              <div className="space-y-3.5">
                {detailsToAssign.map((item, index) => {
                  const assignedId = roomAssignments[item.id] || '';
                  const assignedRoomObj = rooms.find((roomItem) => roomItem.id === assignedId);
                  const hangPhongTitle = item.hangPhongName || booking.hangPhongName || 'Hạng phòng';

                  // Lọc danh sách phòng trống thực tế thuộc đúng hạng phòng
                  const matchingRooms = rooms.filter((roomItem) => {
                    const matchCategory = !item.hangPhongId || roomItem.hangPhongId === item.hangPhongId;
                    const isVacantOrCurrent = roomItem.occupancyStatus === 'VACANT' || roomItem.id === assignedId;
                    const pickedInOtherSlot = Object.entries(roomAssignments).some(
                      ([candidateId, pickedRoomId]) => candidateId !== item.id && pickedRoomId === roomItem.id
                    );
                    return matchCategory && isVacantOrCurrent && !pickedInOtherSlot;
                  });

                  return (
                    <div
                      key={item.id || index}
                      className="space-y-2.5 rounded-xl border border-cream-200 bg-cream-50/50 p-4 transition"
                    >
                      <div className="flex items-center justify-between">
                        <span className="flex items-center gap-2 text-sm font-bold text-navy-900">
                          <span className="flex h-6 w-6 items-center justify-center rounded-full bg-navy-900 text-xs font-black text-gold-400">
                            {index + 1}
                          </span>
                          {hangPhongTitle}
                        </span>

                        {assignedRoomObj ? (
                          <span className="flex items-center gap-1 rounded-md bg-gold-400 px-2.5 py-0.5 text-xs font-bold text-navy-950">
                            <CheckCircle2 size={12} /> Đã chọn phòng P.{assignedRoomObj.roomNumber}
                          </span>
                        ) : (
                          <span className="rounded border border-amber-300 bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-800">
                            Chưa gán số phòng
                          </span>
                        )}
                      </div>

                      <select
                        value={assignedId}
                        onChange={(event) => {
                          const val = event.target.value;
                          setRoomAssignments((previousState) => ({
                            ...previousState,
                            [item.id]: val,
                          }));
                        }}
                        className="w-full rounded-xl border border-cream-300 bg-white p-3 text-xs font-semibold text-navy-900 focus:border-gold-500 focus:outline-none focus:ring-2 focus:ring-gold-500"
                        required
                      >
                        <option value="">-- Chọn số phòng thực tế thuộc hạng {hangPhongTitle} --</option>
                        {matchingRooms.map((roomItem) => (
                          <option key={roomItem.id} value={roomItem.id}>
                            Phòng {roomItem.roomNumber} (Tầng {roomItem.floorNo} · {roomItem.housekeepingStatus === 'CLEAN' ? 'Đã dọn sạch ✨' : 'Chưa dọn ⚠️'} · {roomItem.occupancyStatus === 'VACANT' ? 'Phòng Trống' : 'Đang ở'})
                          </option>
                        ))}
                      </select>

                      {matchingRooms.length === 0 && !assignedId && (
                        <p className="rounded-lg border border-amber-200 bg-amber-50 p-2 text-xs font-medium text-amber-800">
                          ⚠️ Hiện chưa có phòng trống sẵn sàng thuộc hạng <strong>{hangPhongTitle}</strong>. Vui lòng kiểm tra lại sơ đồ phòng vật lý.
                        </p>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          </div>

          {/* CỘT PHẢI: KHAI BÁO LƯU TRÚ & QUYẾT TOÁN THANH TOÁN */}
          <div className="space-y-6">
            {/* THẺ 3: KHAI BÁO LƯU TRÚ NĐ 356 & LUẬT CƯ TRÚ */}
            <div className="space-y-4 rounded-2xl border border-cream-200 bg-white p-6 shadow-card">
              <div className="flex items-center justify-between border-b border-cream-200 pb-3">
                <div>
                  <h3 className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-navy-900">
                    <ShieldCheck size={16} className="text-gold-600" /> 2. Khai Báo Lưu Trú Khách Hàng
                  </h3>
                  <p className="mt-0.5 text-[11px] text-ink-400">Luật Cư trú & Nghị định 356/2025/NĐ-CP</p>
                </div>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={handleAddGuest}
                  className="flex items-center gap-1 border-cream-300 text-xs text-navy-900 hover:border-gold-500"
                >
                  <UserPlus size={14} /> Thêm người ở cùng
                </Button>
              </div>

              {/* THÔNG BÁO TIẾN ĐỘ KHAI BÁO */}
              <div className="flex items-center justify-between rounded-xl bg-cream-50 p-2.5 text-xs text-navy-900">
                <span>Số người lớn cần khai báo:</span>
                <span className={`font-bold ${guests.length >= (booking.numAdults || 1) ? 'text-emerald-700' : 'text-amber-700'}`}>
                  {guests.length} / {booking.numAdults || 1} khách
                </span>
              </div>

              {/* DANH SÁCH FORM KHÁCH */}
              <div className="max-h-[30rem] space-y-3 overflow-y-auto pr-1">
                {guests.map((guestItem, guestIndex) => (
                  <div
                    key={guestIndex}
                    className="space-y-2.5 rounded-xl border border-cream-200 bg-white p-3.5 text-xs shadow-xs"
                  >
                    <div className="flex items-center justify-between border-b border-cream-100 pb-1.5">
                      <span className="rounded bg-cream-100 px-2 py-0.5 text-[11px] font-bold text-navy-900">
                        Khách {guestIndex + 1}: {guestItem.isPrimaryGuest ? 'Trưởng đoàn (Người đặt chính)' : 'Thành viên ở cùng'}
                      </span>
                      {guests.length > 1 && (
                        <button
                          type="button"
                          onClick={() => handleRemoveGuest(guestIndex)}
                          className="rounded p-1 text-red-500 hover:bg-red-50 hover:text-red-700"
                          title="Xóa người này"
                          aria-label={`Xóa khách ${guestIndex + 1}`}
                        >
                          <Trash2 size={14} />
                        </button>
                      )}
                    </div>

                    <Input
                      label="Họ và tên"
                      value={guestItem.fullName}
                      onChange={(event) => handleUpdateGuest(guestIndex, 'fullName', event.target.value)}
                      placeholder="Đúng như trên giấy tờ"
                      required
                    />

                    <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                      <Input
                        label="Quốc tịch"
                        value={guestItem.nationality}
                        onChange={(event) => handleUpdateGuest(guestIndex, 'nationality', event.target.value)}
                        required
                      />
                      <Select
                        label="Loại giấy tờ"
                        value={guestItem.idType}
                        onChange={(event) => handleUpdateGuest(guestIndex, 'idType', event.target.value as GuestIdType)}
                        disabled={!isVietnamNationality(guestItem.nationality)}
                      >
                        {(Object.keys(ID_TYPE_LABEL) as GuestIdType[]).map((t) => (
                          <option key={t} value={t}>{ID_TYPE_LABEL[t]}</option>
                        ))}
                      </Select>
                      <Input
                        label="Số giấy tờ"
                        value={guestItem.idNumber}
                        onChange={(event) => handleUpdateGuest(guestIndex, 'idNumber', event.target.value)}
                        placeholder={guestItem.idType === 'CCCD' ? '12 chữ số' : 'Số hộ chiếu / giấy tờ'}
                        autoComplete="off"
                        required
                      />
                    </div>

                    {guestIndex === 0 && booking.idNumberMasked && (() => {
                      const savedLast4 = lastFourOfMasked(booking.idNumberMasked);
                      const typed = normalizeIdNumber(guestItem.idNumber);
                      const lechSo = Boolean(savedLast4 && typed.length >= 4 && typed.slice(-4) !== savedLast4);
                      return (
                        <p
                          className={`flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-[11px] ${
                            lechSo ? 'border border-red-200 bg-red-50 font-semibold text-red-700' : 'bg-cream-50 text-ink-500'
                          }`}
                        >
                          {lechSo && <AlertTriangle size={13} />}
                          Số giấy tờ đã lưu khi đặt phòng: <span className="font-mono">{booking.idNumberMasked}</span>
                          {lechSo && ' — số vừa nhập KHÔNG khớp, vui lòng kiểm tra lại giấy tờ'}
                        </p>
                      );
                    })()}

                    <div className="grid grid-cols-2 gap-2">
                      <Input
                        label="Ngày sinh"
                        type="date"
                        value={guestItem.dateOfBirth}
                        max={getTodayLocalDateString()}
                        onChange={(event) => handleUpdateGuest(guestIndex, 'dateOfBirth', event.target.value)}
                        required
                      />
                      <Select
                        label="Giới tính"
                        value={guestItem.gender}
                        onChange={(event) => handleUpdateGuest(guestIndex, 'gender', event.target.value as GuestForm['gender'])}
                        required
                      >
                        <option value="">-- Chọn --</option>
                        <option value="MALE">Nam</option>
                        <option value="FEMALE">Nữ</option>
                        <option value="OTHER">Khác</option>
                      </Select>
                    </div>

                    <Input
                      label={isVietnamNationality(guestItem.nationality) ? 'Địa chỉ thường trú' : 'Địa chỉ thường trú (nếu có)'}
                      value={guestItem.permanentAddress}
                      onChange={(event) => handleUpdateGuest(guestIndex, 'permanentAddress', event.target.value)}
                      placeholder="Số nhà, đường, phường/xã, tỉnh/thành phố"
                      required={isVietnamNationality(guestItem.nationality)}
                    />

                    {detailsToAssign.length > 1 && (
                      <Select
                        label="Ở phòng"
                        value={guestItem.chiTietId}
                        onChange={(event) => handleUpdateGuest(guestIndex, 'chiTietId', event.target.value)}
                        required
                      >
                        <option value="">-- Chọn phòng --</option>
                        {detailsToAssign.map((d, i) => {
                          const room = rooms.find((r) => r.id === roomAssignments[d.id]);
                          return (
                            <option key={d.id} value={d.id}>
                              {room ? `Phòng ${room.roomNumber}` : `Phòng ${i + 1} (chưa gán)`} · {d.hangPhongName || 'Hạng phòng'}
                            </option>
                          );
                        })}
                      </Select>
                    )}
                  </div>
                ))}
              </div>
            </div>

            {/* THẺ 4: QUYẾT TOÁN THANH TOÁN TẠI QUẦY */}
            <div className="space-y-4 rounded-2xl border border-cream-200 bg-white p-6 shadow-card">
              <div className="flex items-center justify-between border-b border-cream-200 pb-3">
                <h3 className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-navy-900">
                  <Wallet size={16} className="text-gold-600" /> 3. Thanh Toán Số Tiền Còn Lại Tại Quầy
                </h3>
              </div>

              {/* BẢNG TÍNH TIỀN QUYẾT TOÁN */}
              <div className="space-y-2 rounded-xl bg-navy-950 p-4 text-xs text-white">
                <div className="flex items-center justify-between text-ink-300">
                  <span>Tổng giá trị đơn đặt phòng:</span>
                  <span className="font-bold text-white">{formatVnd(booking.estimatedTotal)}</span>
                </div>
                <div className="flex items-center justify-between text-emerald-400">
                  <span>Đã thanh toán trước (SePay / Chuyển khoản):</span>
                  <span className="font-bold">-{formatVnd(booking.depositAmount || 0)}</span>
                </div>
                <div className="flex items-center justify-between border-t border-white/10 pt-2 text-sm font-black">
                  <span className="text-amber-300">SỐ TIỀN CẦN THU CÒN LẠI:</span>
                  <span className={remainingAmount > 0 ? 'text-xl text-amber-400' : 'text-xl text-emerald-400'}>
                    {formatVnd(remainingAmount)}
                  </span>
                </div>
              </div>

              {/* TRƯỜNG HỢP ĐÃ THANH TOÁN 100% */}
              {remainingAmount <= 0 ? (
                <div className="flex items-center gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50 p-3.5 text-xs text-emerald-900">
                  <CheckCircle2 size={18} className="shrink-0 text-emerald-600" />
                  <p className="leading-relaxed">
                    <strong>Đơn đã thanh toán đủ 100%:</strong> Khách hàng đã thanh toán trọn vẹn qua cổng trực tuyến. Không phát sinh số tiền cần thu thêm tại quầy.
                  </p>
                </div>
              ) : (
                /* TRƯỜNG HỢP CÒN NỢ CẦN THU TẠI QUẦY */
                <div className="space-y-3 pt-1">
                  <p className="text-xs font-bold text-navy-900">Hình thức thu tiền còn lại:</p>
                  <div className="grid grid-cols-2 gap-2">
                    <button
                      type="button"
                      onClick={() => setPaymentMethod('CASH')}
                      className={`flex items-center justify-center gap-1.5 rounded-xl border p-2.5 text-xs font-bold transition ${paymentMethod === 'CASH'
                          ? 'border-gold-500 bg-gold-500/10 text-navy-900 ring-2 ring-gold-500'
                          : 'border-cream-300 bg-white text-ink-600 hover:bg-cream-50'
                        }`}
                    >
                      <Banknote size={16} /> Tiền mặt
                    </button>
                    <button
                      type="button"
                      onClick={() => setPaymentMethod('VIETQR')}
                      className={`flex items-center justify-center gap-1.5 rounded-xl border p-2.5 text-xs font-bold transition ${paymentMethod === 'VIETQR'
                          ? 'border-gold-500 bg-gold-500/10 text-navy-900 ring-2 ring-gold-500'
                          : 'border-cream-300 bg-white text-ink-600 hover:bg-cream-50'
                        }`}
                    >
                      <QrCode size={16} /> Quét VietQR
                    </button>
                  </div>

                  {paymentMethod === 'CASH' ? (
                    <div className="space-y-2 rounded-xl bg-cream-50/70 p-3 text-xs border border-cream-200">
                      <Input
                        label="Tiền khách đưa (VNĐ) *"
                        type="number"
                        placeholder="Nhập số tiền khách đưa..."
                        value={cashTendered}
                        onChange={(event) => setCashTendered(event.target.value)}
                        required
                      />
                      <div className="flex items-center justify-between pt-1">
                        <span className="text-ink-600">Tiền thừa trả khách:</span>
                        <span className={`font-bold ${cashChange >= 0 ? 'text-emerald-700' : 'text-red-600'}`}>
                          {cashChange >= 0 ? formatVnd(cashChange) : 'Khách đưa thiếu'}
                        </span>
                      </div>
                    </div>
                  ) : (
                    <div className="rounded-xl border border-sky-200 bg-sky-50/60 p-3 text-xs space-y-2">
                      <p className="text-sky-900">
                        Bấm nút bên dưới để mở mã QR chuyển khoản VietQR cho khách quét thanh toán nốt phần còn lại.
                      </p>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => setShowQrModal(true)}
                        className="w-full flex items-center justify-center gap-1.5 border-sky-300 text-sky-900 hover:bg-sky-100 font-bold"
                      >
                        <QrCode size={15} /> Mở mã QR VietQR thu tiền ({formatVnd(remainingAmount)})
                      </Button>
                    </div>
                  )}
                </div>
              )}

              {/* ĐỒNG Ý ĐIỀU KHOẢN NĐ 356 */}
              <label className="flex items-start gap-2 pt-1 text-xs text-ink-600 cursor-pointer">
                <input
                  type="checkbox"
                  checked={consentAccepted}
                  onChange={(event) => setConsentAccepted(event.target.checked)}
                  className="mt-0.5 h-4 w-4 rounded accent-gold-500"
                />
                <span>Đồng ý xử lý dữ liệu cá nhân khách lưu trú theo NĐ 356/2025/NĐ-CP.</span>
              </label>

              {/* NÚT SUBMIT CHECK-IN */}
              <div className="pt-2 space-y-2">
                <Button
                  type="submit"
                  size="lg"
                  loading={submitting}
                  disabled={submitting || !allAssigned || !consentAccepted}
                  className="w-full bg-gold-600 hover:bg-gold-700 text-navy-950 font-black flex items-center justify-center gap-2 shadow-lg disabled:opacity-50"
                >
                  <FileCheck size={20} /> Xác nhận Check-in & Bàn giao phòng
                </Button>
                <p className="text-center text-[11px] text-ink-400">
                  Hệ thống sẽ chuyển trạng thái booking sang CHECKED_IN và kích hoạt Sổ Folio khách hàng.
                </p>
              </div>
            </div>
          </div>
        </div>
      </form>

      {/* DIALOG HIỂN THỊ VIETQR THANH TOÁN THU NỐT TIỀN */}
      <Dialog open={showQrModal} onOpenChange={setShowQrModal}>
        <DialogContent className="max-w-md bg-white p-6 rounded-2xl">
          <div className="flex items-center justify-between border-b border-cream-200 pb-3">
            <h3 className="font-bold text-navy-900 flex items-center gap-2 text-sm">
              <QrCode size={18} className="text-gold-600" /> Quét mã VietQR thanh toán tại quầy
            </h3>
            <button
              type="button"
              onClick={() => setShowQrModal(false)}
              className="text-ink-400 hover:text-navy-900"
              aria-label="Đóng"
            >
              <X size={18} />
            </button>
          </div>

          <div className="py-2">
            <BankTransferDetails
              amount={remainingAmount}
              transferContent={booking.bookingCode}
              amountLabel="Số tiền cần thanh toán nốt tại quầy"
            />
          </div>

          <div className="pt-2">
            <Button
              type="button"
              className="w-full"
              onClick={() => {
                setShowQrModal(false);
                toast.success('Đã xác nhận thanh toán chuyển khoản thành công!');
              }}
            >
              Đã nhận đủ thanh toán chuyển khoản
            </Button>
          </div>
        </DialogContent>
      </Dialog>

      {/* XÁC NHẬN ĐỔI SỐ CCCD KHI KHÔNG KHỚP VỚI SỐ LÚC ĐẶT PHÒNG */}
      {cccdMismatch && (
        <Dialog open onOpenChange={(open) => !open && setCccdMismatch(null)}>
          <DialogContent className="max-w-md space-y-4 p-6">
            <div className="flex items-start gap-3">
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-red-100 text-red-600">
                <AlertTriangle size={20} />
              </span>
              <div>
                <h3 className="text-lg font-black text-navy-900">Số CCCD/Hộ chiếu không khớp</h3>
                <p className="mt-1 text-sm text-ink-600">{cccdMismatch.thongBao}</p>
              </div>
            </div>
            <div className="space-y-1.5 rounded-xl border border-cream-200 bg-cream-50 p-3 text-sm">
              <div className="flex justify-between">
                <span className="text-ink-500">Số lưu khi đặt phòng:</span>
                <span className="font-mono font-bold text-navy-900">{cccdMismatch.soDaLuu || '****'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-500">Số vừa nhập khi check-in:</span>
                <span className="font-mono font-bold text-red-600">{cccdMismatch.soMoi || '****'}</span>
              </div>
            </div>
            <p className="text-xs text-ink-500">
              Chỉ xác nhận khi đã đối chiếu giấy tờ gốc của khách. Số mới sẽ thay thế số cũ trên đơn đặt phòng và được ghi
              nhật ký.
            </p>
            <div className="flex gap-2">
              <Button type="button" variant="outline" className="flex-1 text-xs" onClick={() => setCccdMismatch(null)}>
                Kiểm tra lại
              </Button>
              <Button type="button" className="flex-1 text-xs" loading={submitting} onClick={handleConfirmDoiCccd}>
                Xác nhận đổi sang số mới
              </Button>
            </div>
          </DialogContent>
        </Dialog>
      )}
    </div>
  );
}
