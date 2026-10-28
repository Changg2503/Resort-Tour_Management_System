/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useMemo, useCallback, useRef, useState, type ReactNode } from 'react';
import {
  BedDouble,
  Banknote,
  CheckCircle2,
  CreditCard,
  QrCode,
  Hotel,
  ShieldCheck,
  AlertTriangle,
  Search,
  Sparkles,
  X,
} from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { formatVnd } from '@/lib/format';
import { getErrorMessage } from '@/services/http';
import { restaurantService } from '@/services/restaurantService';
import thanhToanService from '@/services/thanhToanService';
import { folioService } from '@/services/folioService';
import type { HoaDonPhienBanResponse, PaymentMethod, SessionPaymentMethod } from '@/types';
import type { FolioItem } from '@/types/folio.interface';
import { isSessionSettled } from './sessionPayment';

const POLL_INTERVAL_MS = 3000;
/** Giống SepayPaymentPanel: mỗi ~15s nhờ backend tự hỏi SePay (chạy localhost không có webhook vẫn tự phát hiện tiền về). */
const SEPAY_PULL_EVERY_N_POLLS = 5;
/** SePay API có giới hạn tần suất — khóa nút kiểm tra vài giây sau mỗi lần bấm. */
const CHECK_COOLDOWN_MS = 5000;

type PanelOption = SessionPaymentMethod | 'CHARGE_TO_ROOM';

const METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: 'Tiền mặt',
  CARD: 'Thẻ',
  BANK_TRANSFER: 'Chuyển khoản',
  VNPAY: 'VNPay',
  STRIPE: 'Stripe',
};

const normalizeText = (value?: string | null) =>
  (value ?? '')
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim();

const cleanPhoneNumber = (value?: string | null) => (value ?? '').replace(/\D/g, '');

interface Props {
  invoice: HoaDonPhienBanResponse;
  onInvoiceChange: (invoice: HoaDonPhienBanResponse) => void;
}

/**
 * Thanh toán hóa đơn phiên bàn tại nhà hàng: tiền mặt / thẻ xác nhận ngay, chuyển khoản hiện VietQR SePay và tự
 * cập nhật khi tiền về, khách đang lưu trú có thể gộp vào Sổ Folio phòng.
 */
export default function SessionInvoicePaymentPanel({ invoice, onInvoiceChange }: Props) {
  const pendingPayment = invoice.pendingPayment;
  const [option, setOption] = useState<PanelOption>(pendingPayment ? 'BANK_TRANSFER' : 'CASH');
  const [submitting, setSubmitting] = useState(false);
  const [checking, setChecking] = useState(false);
  const [openFolios, setOpenFolios] = useState<FolioItem[]>([]);
  const [selectedDatPhongId, setSelectedDatPhongId] = useState<string>('');
  const [loadingFolios, setLoadingFolios] = useState(false);
  const [fetchFolioError, setFetchFolioError] = useState<string>('');
  const [roomSearchQuery, setRoomSearchQuery] = useState('');
  const [onlyMatchingRooms, setOnlyMatchingRooms] = useState(false);
  const [confirmMismatch, setConfirmMismatch] = useState(false);
  const { confirm, confirmModal } = useConfirm();

  const onInvoiceChangeRef = useRef(onInvoiceChange);
  useEffect(() => {
    onInvoiceChangeRef.current = onInvoiceChange;
  }, [onInvoiceChange]);

  const datBanId = invoice.datBanId;
  const pendingCode = pendingPayment?.paymentCode;

  // Đối soát thông tin khách tại bàn vs chủ phòng lưu trú
  const checkRoomMatch = useCallback(
    (folio: FolioItem) => {
      const roomPhone = cleanPhoneNumber(folio.contactPhone);
      const guestPhone = cleanPhoneNumber(invoice.contactPhone);
      const isPhoneMatch = Boolean(
        guestPhone && roomPhone && (guestPhone === roomPhone || guestPhone.endsWith(roomPhone) || roomPhone.endsWith(guestPhone))
      );

      const normRoomName = normalizeText(folio.contactName);
      const normGuestName = normalizeText(invoice.contactName);
      const isNameMatch = Boolean(
        normGuestName &&
        normRoomName &&
        (normGuestName === normRoomName || normGuestName.includes(normRoomName) || normRoomName.includes(normGuestName))
      );

      return {
        isPhoneMatch,
        isNameMatch,
        isFullMatch: isPhoneMatch && isNameMatch,
        isAnyMatch: isPhoneMatch || isNameMatch,
      };
    },
    [invoice.contactPhone, invoice.contactName]
  );

  const selectedFolio = useMemo(
    () => openFolios.find((item) => item.datPhongId === selectedDatPhongId),
    [openFolios, selectedDatPhongId]
  );

  const selectedRoomMatch = useMemo(
    () => (selectedFolio ? checkRoomMatch(selectedFolio) : null),
    [selectedFolio, checkRoomMatch]
  );

  const isMismatch = selectedRoomMatch ? !selectedRoomMatch.isAnyMatch : false;

  const matchingRoomsCount = useMemo(
    () => openFolios.filter((item) => checkRoomMatch(item).isAnyMatch).length,
    [openFolios, checkRoomMatch]
  );

  // Tải danh sách Folio đang mở nếu phiên bàn chưa liên kết phòng lưu trú
  useEffect(() => {
    if (option === 'CHARGE_TO_ROOM' && !invoice.roomBookingCode && openFolios.length === 0) {
      let isAlive = true;
      setLoadingFolios(true);
      setFetchFolioError('');
      folioService
        .layTatCaFolioAdmin()
        .then((items) => {
          if (isAlive) {
            const active = items.filter((folioItem) => folioItem.status === 'OPEN');
            setOpenFolios(active);
          }
        })
        .catch((error) => {
          if (isAlive) {
            setFetchFolioError(getErrorMessage(error));
          }
        })
        .finally(() => {
          if (isAlive) setLoadingFolios(false);
        });
      return () => {
        isAlive = false;
      };
    }
  }, [option, invoice.roomBookingCode, openFolios.length]);

  // Tự động gán phòng nếu có đúng 1 phòng khớp chính xác SĐT hoặc cả SĐT & Tên
  useEffect(() => {
    if (option === 'CHARGE_TO_ROOM' && !invoice.roomBookingCode && openFolios.length > 0) {
      const fullMatches = openFolios.filter((item) => checkRoomMatch(item).isFullMatch);
      if (fullMatches.length === 1) {
        setSelectedDatPhongId(fullMatches[0].datPhongId);
        return;
      }
      const phoneMatches = openFolios.filter((item) => checkRoomMatch(item).isPhoneMatch);
      if (phoneMatches.length === 1) {
        setSelectedDatPhongId(phoneMatches[0].datPhongId);
        return;
      }
      setSelectedDatPhongId((prev) => prev || openFolios[0].datPhongId);
    }
  }, [option, invoice.roomBookingCode, openFolios, checkRoomMatch]);

  const filteredOpenFolios = useMemo(() => {
    const query = normalizeText(roomSearchQuery);
    return openFolios
      .map((item) => ({
        folio: item,
        match: checkRoomMatch(item),
      }))
      .filter(({ folio: item, match }) => {
        if (onlyMatchingRooms && !match.isAnyMatch) return false;
        if (!query) return true;

        const roomNum = normalizeText(item.roomNumber);
        const name = normalizeText(item.contactName);
        const phone = cleanPhoneNumber(item.contactPhone);
        const code = normalizeText(item.bookingCode);
        const hangPhong = normalizeText(item.hangPhongName);
        const folioNum = normalizeText(item.folioNumber);

        return (
          roomNum.includes(query) ||
          name.includes(query) ||
          phone.includes(query) ||
          code.includes(query) ||
          hangPhong.includes(query) ||
          folioNum.includes(query)
        );
      })
      .sort((itemA, itemB) => {
        if (itemA.match.isFullMatch && !itemB.match.isFullMatch) return -1;
        if (!itemA.match.isFullMatch && itemB.match.isFullMatch) return 1;
        if (itemA.match.isAnyMatch && !itemB.match.isAnyMatch) return -1;
        if (!itemA.match.isAnyMatch && itemB.match.isAnyMatch) return 1;
        return (itemA.folio.roomNumber ?? '').localeCompare(itemB.folio.roomNumber ?? '', undefined, { numeric: true });
      });
  }, [openFolios, roomSearchQuery, onlyMatchingRooms, checkRoomMatch]);

  const handleSelectRoom = (newDatPhongId: string) => {
    setSelectedDatPhongId(newDatPhongId);
    setConfirmMismatch(false);
  };

  // QR đang chờ: 3s đọc trạng thái trong DB, mỗi ~15s nhờ backend hỏi SePay; xong thì tải lại hóa đơn
  useEffect(() => {
    if (!pendingCode) return;
    let tick = 0;
    let stopped = false;
    const timer = window.setInterval(async () => {
      tick += 1;
      try {
        const latest = tick % SEPAY_PULL_EVERY_N_POLLS === 0
          ? await thanhToanService.kiemTra(pendingCode)
          : await thanhToanService.layTrangThai(pendingCode);
        if (latest.status === 'INITIATED' || stopped) return;
        stopped = true;
        window.clearInterval(timer);
        if (latest.status === 'FAILED') toast.warning('Mã QR đã hết hạn. Vui lòng tạo mã mới.');
        onInvoiceChangeRef.current(await restaurantService.getSessionInvoice(datBanId));
      } catch {
        // lỗi mạng tạm thời — lần poll sau thử lại
      }
    }, POLL_INTERVAL_MS);
    return () => {
      stopped = true;
      window.clearInterval(timer);
    };
  }, [pendingCode, datBanId]);

  const reloadInvoice = async () => {
    try {
      onInvoiceChange(await restaurantService.getSessionInvoice(datBanId));
    } catch {
      // giữ hóa đơn đang hiển thị
    }
  };

  const runAction = async (action: () => Promise<HoaDonPhienBanResponse>) => {
    setSubmitting(true);
    try {
      onInvoiceChange(await action());
    } catch (error) {
      toast.error(getErrorMessage(error) || 'Không thể thanh toán hóa đơn.');
      // Có thể hóa đơn vừa được thanh toán ở nơi khác -> lấy lại trạng thái mới nhất
      await reloadInvoice();
    } finally {
      setSubmitting(false);
    }
  };

  const payAtCounter = async (method: Extract<SessionPaymentMethod, 'CASH' | 'CARD'>) => {
    const accepted = await confirm({
      title: method === 'CASH' ? 'Xác nhận đã thu tiền mặt?' : 'Xác nhận đã quẹt thẻ thành công?',
      description: `Hóa đơn ${formatVnd(invoice.outstandingAmount)} sẽ được ghi nhận đã thanh toán và phiên bàn được đóng.`,
      confirmLabel: 'Xác nhận đã thu',
      cancelLabel: 'Hủy',
    });
    if (accepted) await runAction(() => restaurantService.paySessionInvoice(datBanId, method));
  };

  const chargeToRoom = async (targetDatPhongId?: string) => {
    if (!invoice.roomBookingCode && isMismatch && !confirmMismatch) {
      toast.error('Vui lòng xác nhận đã kiểm tra đối chiếu thẻ phòng/CCCD trước khi ghi nợ.');
      return;
    }
    const chosenFolio = openFolios.find((item) => item.datPhongId === targetDatPhongId);
    const roomInfo = invoice.roomNumber
      ? `phòng ${invoice.roomNumber} (đơn ${invoice.roomBookingCode ?? '—'})`
      : chosenFolio
        ? `phòng ${chosenFolio.roomNumber || 'Chưa gán'} (${chosenFolio.contactName} - Folio #${chosenFolio.folioNumber})`
        : 'phòng đã chọn';

    const accepted = await confirm({
      title: 'Gộp hóa đơn vào Folio?',
      description: `${formatVnd(invoice.outstandingAmount)} sẽ được gộp vào Sổ Folio của ${roomInfo} và quyết toán khi khách làm thủ tục trả phòng (Check-out).`,
      confirmLabel: 'Xác nhận gộp Folio',
      cancelLabel: 'Hủy',
    });
    if (accepted) {
      await runAction(() => restaurantService.chargeSessionInvoiceToRoom(datBanId, targetDatPhongId));
      toast.success('Đã gộp hóa đơn vào Sổ Folio thành công!');
    }
  };

  const checkTransfer = async () => {
    if (!pendingCode) return;
    setChecking(true);
    try {
      const latest = await thanhToanService.kiemTra(pendingCode);
      if (latest.status === 'INITIATED') {
        toast.info('Chưa nhận được tiền. Ngân hàng có thể chậm vài chục giây, vui lòng thử lại sau.');
      } else {
        await reloadInvoice();
      }
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      window.setTimeout(() => setChecking(false), CHECK_COOLDOWN_MS);
    }
  };

  if (isSessionSettled(invoice)) {
    return (
      <Alert tone="success">
        <span className="flex flex-wrap items-center gap-2">
          <CheckCircle2 size={16} />
          {invoice.paymentStatus === 'CHARGED_TO_ROOM'
            ? `Đã gộp ${formatVnd(invoice.roomChargedAmount)} vào Sổ Folio phòng ${invoice.roomNumber ?? ''} (đơn ${invoice.roomBookingCode ?? '—'}).`
            : `Đã thanh toán ${formatVnd(invoice.paidAmount)} bằng ${invoice.paidMethod ? METHOD_LABELS[invoice.paidMethod] : '—'}`
              + `${invoice.paidAt ? ` lúc ${new Date(invoice.paidAt).toLocaleString('vi-VN')}` : ''}`
              + `${invoice.paymentCode ? ` · mã ${invoice.paymentCode}` : ''}.`}
        </span>
      </Alert>
    );
  }

  if (invoice.outstandingAmount <= 0) {
    return <p className="rounded-sm bg-cream-50 p-3 text-sm font-semibold text-ink-500">Phiên chưa có món nào để thanh toán.</p>;
  }

  const options: Array<{ value: PanelOption; label: string; icon: ReactNode }> = [
    { value: 'CASH', label: 'Tiền mặt', icon: <Banknote size={16} /> },
    { value: 'CARD', label: 'Thẻ', icon: <CreditCard size={16} /> },
    { value: 'BANK_TRANSFER', label: 'Chuyển khoản QR', icon: <QrCode size={16} /> },
    { value: 'CHARGE_TO_ROOM', label: 'Gộp vào folio', icon: <BedDouble size={16} /> },
  ];

  return (
    <section className="space-y-4 rounded-sm border border-cream-200 p-4">
      {confirmModal}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Thanh toán hóa đơn</p>
        <p className="text-sm font-semibold text-ink-500">
          Cần thu <span className="font-black text-gold-700">{formatVnd(invoice.outstandingAmount)}</span>
        </p>
      </div>

      <div role="radiogroup" aria-label="Phương thức thanh toán" className="grid gap-2 sm:grid-cols-4">
        {options.map((item) => (
          <button
            key={item.value}
            type="button"
            role="radio"
            aria-checked={option === item.value}
            onClick={() => setOption(item.value)}
            disabled={submitting}
            className={`flex items-center justify-center gap-2 rounded-sm border px-3 py-2.5 text-sm font-bold transition ${
              option === item.value
                ? 'border-navy-900 bg-navy-900 text-white'
                : 'border-cream-200 bg-white text-navy-900 hover:border-navy-900/40'
            }`}
          >
            {item.icon} {item.label}
          </button>
        ))}
      </div>

      {(option === 'CASH' || option === 'CARD') && (
        <div className="space-y-2">
          {pendingPayment && (
            <p className="text-xs text-ink-500">Mã QR đang chờ ({pendingPayment.paymentCode}) sẽ bị hủy khi xác nhận thu tại quầy.</p>
          )}
          <Button className="w-full" loading={submitting} onClick={() => void payAtCounter(option)}>
            {option === 'CASH' ? 'Xác nhận đã thu tiền mặt' : 'Xác nhận đã thanh toán bằng thẻ'}
          </Button>
        </div>
      )}

      {option === 'CHARGE_TO_ROOM' && (
        <div className="space-y-3">
          {invoice.roomBookingCode ? (
            <div className="space-y-3 rounded-2xl border border-cream-200 bg-cream-50/60 p-4">
              <div className="flex items-center justify-between border-b border-cream-200 pb-2.5">
                <span className="flex items-center gap-1.5 font-bold text-navy-900">
                  <Hotel size={16} className="text-gold-600" />
                  Phòng {invoice.roomNumber ?? '—'}
                </span>
                <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[11px] font-bold text-emerald-800">
                  Đã liên kết phòng
                </span>
              </div>
              <p className="text-xs text-ink-600 leading-relaxed">
                Khách đang lưu trú phòng <b className="text-navy-900">{invoice.roomNumber ?? '—'}</b> (mã đặt phòng{' '}
                <b className="font-mono text-navy-900">{invoice.roomBookingCode ?? '—'}</b>). Hóa đơn này sẽ được gộp vào
                Sổ Folio của khách và quyết toán khi làm thủ tục trả phòng (Check-out).
              </p>
              <Button className="w-full" loading={submitting} onClick={() => void chargeToRoom()}>
                Xác nhận gộp vào Folio phòng {invoice.roomNumber ?? ''}
              </Button>
            </div>
          ) : (
            <div className="space-y-3 rounded-2xl border border-cream-200 bg-cream-50/50 p-4">
              <div className="flex items-center justify-between gap-2">
                <label className="text-xs font-bold text-navy-900">
                  Phòng / Sổ Folio khách đang lưu trú
                </label>
                {matchingRoomsCount > 0 && (
                  <button
                    type="button"
                    onClick={() => setOnlyMatchingRooms((previousState) => !previousState)}
                    className={`flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-bold transition ${
                      onlyMatchingRooms
                        ? 'bg-emerald-600 text-white shadow-sm'
                        : 'bg-emerald-100 text-emerald-800 hover:bg-emerald-200 ring-1 ring-emerald-300'
                    }`}
                  >
                    <Sparkles size={12} />
                    {onlyMatchingRooms ? 'Hiện tất cả phòng' : `Gợi ý: ${matchingRoomsCount} phòng khớp khách`}
                  </button>
                )}
              </div>

              {loadingFolios ? (
                <p className="text-xs text-ink-500 italic">Đang tải danh sách phòng đang lưu trú...</p>
              ) : fetchFolioError ? (
                <Alert tone="warning">
                  Không thể tải danh sách Folio: {fetchFolioError}
                </Alert>
              ) : openFolios.length === 0 ? (
                <Alert tone="warning">
                  Hiện không có khách nào đang lưu trú (Checked-in) có Sổ Folio mở để gộp hóa đơn.
                </Alert>
              ) : (
                <div className="space-y-3">
                  {/* Bộ lọc tìm kiếm nhanh đa trường */}
                  <div className="relative">
                    <Search className="absolute left-3 top-1/2 -translate-y-1/2 text-ink-400" size={16} />
                    <input
                      type="text"
                      value={roomSearchQuery}
                      onChange={(event) => setRoomSearchQuery(event.target.value)}
                      placeholder="Tìm theo số phòng, tên khách, SĐT hoặc mã booking..."
                      className="w-full rounded-xl border border-cream-300 bg-white py-2 pl-9 pr-8 text-xs text-navy-900 placeholder:text-ink-400 focus:border-gold-500 focus:outline-none"
                    />
                    {roomSearchQuery && (
                      <button
                        type="button"
                        onClick={() => setRoomSearchQuery('')}
                        className="absolute right-2.5 top-1/2 -translate-y-1/2 text-ink-400 hover:text-navy-900"
                        aria-label="Xóa tìm kiếm"
                      >
                        <X size={15} />
                      </button>
                    )}
                  </div>

                  {/* Dropdown danh sách phòng đã lọc */}
                  <div>
                    <select
                      value={selectedDatPhongId}
                      onChange={(event) => handleSelectRoom(event.target.value)}
                      className="w-full rounded-xl border border-cream-300 bg-white px-3 py-2 text-xs font-semibold text-navy-900 focus:border-gold-500 focus:outline-none"
                    >
                      <option value="">— Chọn phòng ({filteredOpenFolios.length} phòng khả dụng) —</option>
                      {filteredOpenFolios.map(({ folio: item }) => (
                        <option key={item.id} value={item.datPhongId}>
                          Phòng {item.roomNumber || 'Chưa gán'} - {item.contactName} (#{item.bookingCode})
                        </option>
                      ))}
                    </select>
                  </div>

                  {/* Thẻ đối soát chi tiết khi đã chọn phòng */}
                  {selectedFolio && (
                    <div className="space-y-2.5 pt-1">
                      <div className="rounded-xl border border-cream-300 bg-white p-3.5 text-xs text-navy-900 shadow-xs space-y-2">
                        <div className="flex items-center justify-between border-b border-cream-200 pb-2">
                          <span className="flex items-center gap-1.5 font-bold text-navy-900">
                            <Hotel size={14} className="text-gold-600" />
                            Phòng {selectedFolio.roomNumber || 'Chưa gán'}{' '}
                            {selectedFolio.hangPhongName ? `· ${selectedFolio.hangPhongName}` : ''}
                          </span>
                          <span className="rounded-full bg-emerald-100 px-2 py-0.5 text-[11px] font-bold text-emerald-800">
                            Đang lưu trú
                          </span>
                        </div>

                        <div className="grid grid-cols-2 gap-x-4 gap-y-1.5">
                          <div>
                            <p className="text-ink-400">Chủ phòng lưu trú:</p>
                            <p className="font-bold text-navy-900">{selectedFolio.contactName}</p>
                          </div>
                          <div>
                            <p className="text-ink-400">Số điện thoại chủ phòng:</p>
                            <p className="font-bold text-navy-900">{selectedFolio.contactPhone || '—'}</p>
                          </div>
                          <div>
                            <p className="text-ink-400">Mã đơn đặt phòng:</p>
                            <p className="font-mono font-semibold text-gold-700">#{selectedFolio.bookingCode}</p>
                          </div>
                          <div>
                            <p className="text-ink-400">Mã sổ Folio:</p>
                            <p className="font-mono font-semibold text-navy-900">#{selectedFolio.folioNumber}</p>
                          </div>
                          <div>
                            <p className="text-ink-400">Dư nợ Folio hiện tại:</p>
                            <p className="font-bold text-amber-700">{formatVnd(selectedFolio.balance)}</p>
                          </div>
                        </div>
                      </div>

                      {/* Đánh giá khớp / lệch thông tin */}
                      {selectedRoomMatch?.isAnyMatch ? (
                        <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-xs text-emerald-900">
                          <ShieldCheck size={18} className="mt-0.5 shrink-0 text-emerald-600" />
                          <div className="leading-relaxed">
                            <p className="font-bold">Thông tin trùng khớp an toàn</p>
                            <p className="text-emerald-800">
                              Khách tại bàn trùng khớp{' '}
                              {selectedRoomMatch.isFullMatch
                                ? 'cả Họ tên và Số điện thoại'
                                : selectedRoomMatch.isPhoneMatch
                                  ? 'Số điện thoại'
                                  : 'Họ tên'}{' '}
                              với khách đại diện phòng {selectedFolio.roomNumber || 'Chưa gán'}.
                            </p>
                          </div>
                        </div>
                      ) : (
                        <div className="space-y-2.5 rounded-xl border border-amber-300 bg-amber-50 p-3.5 text-xs">
                          <div className="flex items-start gap-2">
                            <AlertTriangle className="mt-0.5 shrink-0 text-amber-600" size={18} />
                            <div className="space-y-1">
                              <p className="font-bold text-amber-950">Cảnh báo: Thông tin không trùng khớp</p>
                              <p className="leading-relaxed text-amber-900">
                                • Khách tại bàn: <b>{invoice.contactName || 'Khách vãng lai'}</b>{' '}
                                ({invoice.contactPhone || 'Không có SĐT'})
                                <br />
                                • Chủ phòng <b>{selectedFolio.roomNumber || '?'}</b>: <b>{selectedFolio.contactName}</b>{' '}
                                ({selectedFolio.contactPhone || 'Không có SĐT'})
                              </p>
                              <p className="text-[11px] text-amber-800 italic">
                                Khách tại bàn có thể là người lưu trú cùng phòng hoặc được chủ phòng ủy quyền.
                              </p>
                            </div>
                          </div>
                          <label className="flex cursor-pointer items-start gap-2.5 border-t border-amber-200/90 pt-2.5">
                            <input
                              type="checkbox"
                              className="mt-0.5 h-4 w-4 rounded accent-gold-500 cursor-pointer"
                              checked={confirmMismatch}
                              onChange={(event) => setConfirmMismatch(event.target.checked)}
                            />
                            <span className="font-semibold leading-relaxed text-amber-950">
                              Tôi (Thu ngân / Lễ tân) xác nhận đã kiểm tra đối chiếu thẻ phòng/CCCD và khách tại bàn
                              được chủ phòng đồng ý ghi nợ hóa đơn này vào phòng.
                            </span>
                          </label>
                        </div>
                      )}

                      <Button
                        className="w-full mt-2"
                        loading={submitting}
                        disabled={!selectedDatPhongId || (isMismatch && !confirmMismatch)}
                        onClick={() => void chargeToRoom(selectedDatPhongId)}
                      >
                        Xác nhận gộp vào Folio
                      </Button>
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {option === 'BANK_TRANSFER' && (pendingPayment ? (
        <div className="space-y-3">
          {pendingPayment.testMode && (
            <Alert tone="info">
              Chế độ thử nghiệm: chỉ cần chuyển {formatVnd(pendingPayment.amount)}, hóa đơn vẫn được ghi nhận là đã
              thanh toán đủ.
            </Alert>
          )}
          <BankTransferDetails
            amount={pendingPayment.amount}
            transferContent={pendingPayment.paymentCode}
            qrUrl={pendingPayment.qrUrl}
            bank={{
              bankName: pendingPayment.bankCode,
              accountNumber: pendingPayment.accountNumber,
              accountHolder: pendingPayment.accountHolder,
            }}
            amountLabel={pendingPayment.testMode ? 'Số tiền chuyển khoản (thử nghiệm)' : 'Số tiền cần chuyển khoản'}
          />
          <p className="text-center text-xs text-ink-400">
            Đang chờ khách chuyển khoản với nội dung <b className="font-mono text-navy-900">{pendingPayment.paymentCode}</b>
            {pendingPayment.expiresAt ? ` (hết hạn lúc ${new Date(pendingPayment.expiresAt).toLocaleTimeString('vi-VN')})` : ''}.
            Hệ thống tự cập nhật khi nhận đủ tiền.
          </p>
          <Button className="w-full" variant="dark" loading={checking} onClick={() => void checkTransfer()}>
            Kiểm tra thanh toán
          </Button>
        </div>
      ) : (
        <Button className="w-full" loading={submitting} onClick={() => void runAction(() => restaurantService.paySessionInvoice(datBanId, 'BANK_TRANSFER'))}>
          <QrCode size={16} /> Tạo mã VietQR
        </Button>
      ))}
    </section>
  );
}
