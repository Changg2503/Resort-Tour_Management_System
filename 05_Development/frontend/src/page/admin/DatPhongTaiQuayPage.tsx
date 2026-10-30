import { ArrowLeft, CheckCircle2, Crown, Edit3, FileCheck, Receipt, ShieldCheck, UserCheck, X } from 'lucide-react';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import BankTransferDetails from '@/components/common/BankTransferDetails';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import WalkInRoomSelectionCard from '@/components/admin/accommodation-booking/WalkInRoomSelectionCard';
import WalkInUpsellPackagesCard from '@/components/admin/accommodation-booking/WalkInUpsellPackagesCard';
import WalkInBasketList from '@/components/admin/accommodation-booking/WalkInBasketList';
import WalkInGuestDeclarationForm from '@/components/admin/accommodation-booking/WalkInGuestDeclarationForm';
import WalkInPaymentOptionsCard from '@/components/admin/accommodation-booking/WalkInPaymentOptionsCard';
import { useDatPhongTaiQuay } from '@/hooks/useDatPhongTaiQuay';
import { formatVnd } from '@/lib/format';
import PATH from '@/configs/path';

/**
 * Màn hình Đặt phòng tại quầy (POS Desk) và Chỉnh sửa đơn đặt phòng.
 *
 * @trace UC08, UC09
 */
export default function DatPhongTaiQuayPage() {
  const {
    navigate,
    goToCheckIn,
    editingBooking,
    hangPhongs,
    allRooms,
    loading,
    selectedRooms,
    checkInDate,
    setCheckInDate,
    isCheckInToday,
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
  } = useDatPhongTaiQuay();

  if (loading) return <Loading label="Đang tải sơ đồ phòng tại quầy…" />;

  return (
    <div className="space-y-6 pb-12">
      {/* HEADER BANNER 5-STAR */}
      <div className="rounded-3xl bg-navy-900 p-6 text-white shadow-xl relative overflow-hidden">
        <div className="absolute right-0 top-0 h-full w-1/3 opacity-10 bg-linear-to-l from-gold-400 to-transparent pointer-events-none" />
        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          {editingBooking ? (
            <div>
              <div className="flex items-center gap-2">
                <span className="flex items-center gap-1 rounded-full bg-amber-500/20 px-3 py-1 text-xs font-bold text-amber-400 border border-amber-500/30">
                  <Edit3 size={14} /> CHẾ ĐỘ CHỈNH SỬA ĐƠN
                </span>
                <span className="text-xs text-ink-300">Mã booking: #{editingBooking.bookingCode}</span>
              </div>
              <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">Chỉnh Sửa Đơn Đặt Phòng</h1>
              <p className="mt-1 text-xs text-amber-200">
                Khách hàng chính: <strong className="text-white">{editingBooking.contactName}</strong> (
                {editingBooking.contactPhone || 'Chưa có SĐT'})
              </p>
            </div>
          ) : (
            <div>
              <div className="flex items-center gap-2">
                <span className="flex items-center gap-1 rounded-full bg-gold-500/20 px-3 py-1 text-xs font-bold text-gold-400 border border-gold-500/30">
                  <Crown size={14} /> MASTER INVOICE POS DESK
                </span>
                <span className="text-xs text-ink-300">Phúc Nguyên Luxury Resort 5★</span>
              </div>
              <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">Đặt Phòng Tại Quầy</h1>
            </div>
          )}

          <div className="flex items-center gap-3">
            <Button
              type="button"
              variant="outline"
              onClick={() => navigate(PATH.ADMIN_RESERVATIONS)}
              className="bg-white/10 hover:bg-white/20 text-white border-white/20 text-xs flex items-center gap-1.5 font-bold"
            >
              <ArrowLeft size={16} /> Quay lại Quản lý Đặt phòng
            </Button>
          </div>
        </div>
      </div>

      {/* MAIN SPLIT-SCREEN CONTENT */}
      <div className="grid gap-8 lg:grid-cols-[1.4fr_1fr]">
        {/* CỘT TRÁI: CHỌN HẠNG PHÒNG & GÓI UP-SELL 5 SAO */}
        <div className="space-y-6">
          <WalkInRoomSelectionCard
            checkInDate={checkInDate}
            checkOutDate={checkOutDate}
            nights={nights}
            hangPhongs={hangPhongs}
            onCheckInDateChange={setCheckInDate}
            onCheckOutDateChange={setCheckOutDate}
            onAddRoomType={handleAddRoomType}
            getCountByHangPhong={getCountByHangPhong}
            getRemainingByHangPhong={getRemainingByHangPhong}
            getTodayString={getTodayString}
          />

          <WalkInUpsellPackagesCard
            selectedAddons={selectedAddons}
            onToggleAddon={toggleAddon}
          />
        </div>

        {/* CỘT PHẢI: PHIẾU ĐẶT PHÒNG & HÓA ĐƠN TỔNG GỘP */}
        <div>
          <form
            onSubmit={handleCreateWalkInBooking}
            className="scroll-mt-24 lg:sticky lg:top-20 space-y-6"
          >
            <div className="rounded-2xl bg-white p-6 shadow-card border border-cream-200 space-y-5">
              <div className="flex items-center justify-between border-b border-cream-200 pb-4">
                <h3 className="text-xl font-bold text-navy-900">Chi Tiết Hóa Đơn</h3>
              </div>

              {/* BẢNG GIỎ PHÒNG ĐÃ CHỌN (MULTI-ROOM BASKET) */}
              <WalkInBasketList
                selectedRooms={selectedRooms}
                allRooms={allRooms}
                nights={nights}
                connectingRoomRequired={connectingRoomRequired}
                onRemoveRoom={handleRemoveRoom}
                onUpdateRoomGuests={handleUpdateRoomGuests}
                onAssignRoom={handleAssignRoom}
                onConnectingRoomChange={setConnectingRoomRequired}
              />

              {/* THÔNG TIN KHÁCH HÀNG & KHAI BÁO LƯU TRÚ */}
              <WalkInGuestDeclarationForm
                contactName={contactName}
                contactPhone={contactPhone}
                contactEmail={contactEmail}
                idNumber={idNumber}
                idType={idType}
                savedIdMasked={savedIdMasked}
                onIdTypeChange={setIdType}
                specialRequest={specialRequest}
                discountPercent={discountPercent}
                accompanyingGuests={accompanyingGuests}
                onContactNameChange={setContactName}
                onContactPhoneChange={setContactPhone}
                onContactEmailChange={setContactEmail}
                onIdNumberChange={setIdNumber}
                onSpecialRequestChange={setSpecialRequest}
                onDiscountPercentChange={setDiscountPercent}
                onAddAccompanyingGuest={handleAddAccompanyingGuest}
                onRemoveAccompanyingGuest={handleRemoveAccompanyingGuest}
                onUpdateAccompanyingGuest={handleUpdateAccompanyingGuest}
              />

              {/* BẢNG TÍNH GIÁ, ĐỐI CHIẾU SỬA ĐƠN & TÙY CHỌN THANH TOÁN */}
              <WalkInPaymentOptionsCard
                roomSubtotal={roomSubtotal}
                addonTotal={addonTotal}
                discountAmount={discountAmount}
                discountPercent={discountPercent}
                vatAmount={vatAmount}
                estimatedTotal={estimatedTotal}
                paymentMethod={paymentMethod}
                cashTendered={cashTendered}
                cashTenderedNum={cashTenderedNum}
                cashChange={cashChange}
                selectedRoomsCount={selectedRooms.length}
                nights={nights}
                onPaymentMethodChange={setPaymentMethod}
                onCashTenderedChange={setCashTendered}
                onShowQrModal={() => setShowQrModal(true)}
                editingBooking={editingBooking}
                originalTotal={originalTotal}
                priceDiff={priceDiff}
                selectedRooms={selectedRooms}
                checkInDate={checkInDate}
                checkOutDate={checkOutDate}
                selectedAddons={selectedAddons}
              />
              {/* CĂN CỨ PHÁP LÝ TẠI QUẦY (LUẬT CƯ TRÚ) */}
              <div className="flex items-center gap-2 rounded-xl border border-cream-200 bg-cream-50/80 px-3 py-2 text-xs text-ink-600">
                <ShieldCheck size={16} className="shrink-0 text-emerald-600" />
                <span>Khai báo lưu trú trực tiếp tại quầy theo quy định Luật Cư trú (không cần tài khoản trực tuyến).</span>
              </div>

              {/* ACTION BUTTONS */}
              <div className="pt-2 space-y-2">
                <Button
                  type="submit"
                  size="lg"
                  loading={submitting}
                  className="w-full bg-gold-600 hover:bg-gold-700 text-navy-950 font-black flex items-center justify-center gap-2 shadow-lg"
                >
                  <FileCheck size={20} />{' '}
                  {editingBooking
                    ? 'Lưu & Cập nhật đơn đặt phòng'
                    : isCheckInToday
                      ? 'Xác nhận & Check-in ngay'
                      : 'Xác nhận đặt trước phòng'}
                </Button>
                <p className="text-center text-[11px] text-ink-400">
                  {editingBooking
                    ? `Cập nhật thông tin đơn đặt phòng #${editingBooking.bookingCode}`
                    : isCheckInToday
                      ? 'Đơn sẽ được thanh toán và làm thủ tục nhận phòng ngay tại quầy'
                      : 'Đơn đặt trước sẽ được xác nhận (Khách làm thủ tục nhận phòng khi đến nơi)'}
                </p>
              </div>
            </div>
          </form>
        </div>
      </div>

      {/* MODAL THÀNH CÔNG VÀ XUẤT HÓA ĐƠN MASTER / VIETQR */}
      {createdBooking && (
        <Dialog open onOpenChange={() => setCreatedBooking(null)}>
          <DialogContent className="max-w-lg p-6 space-y-5">
            <div className="text-center space-y-2">
              <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-emerald-100 text-emerald-600">
                <CheckCircle2 size={32} />
              </div>
              <h2 className="text-2xl font-black text-navy-900">
                {createdBooking.status === 'CHECKED_IN'
                  ? 'Check-in Nhận Phòng Thành Công!'
                  : checkInDate === getTodayString()
                  ? 'Tạo Đơn Thành Công — Chờ Nhận Phòng'
                  : 'Tạo Đơn Đặt Trước Thành Công!'}
              </h2>
              <p className="text-sm text-ink-500">
                Mã Hóa Đơn Master: <strong className="font-mono text-gold-700">#{createdBooking.bookingCode}</strong>
              </p>
            </div>

            <div className="rounded-2xl bg-cream-50 p-4 border border-cream-200 text-sm space-y-2.5">
              <div className="flex justify-between">
                <span className="text-ink-500">Trưởng đoàn / Khách hàng:</span>
                <span className="font-bold text-navy-900">{createdBooking.contactName}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-500">Số điện thoại:</span>
                <span className="font-semibold">{createdBooking.contactPhone}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-500">Tổng số phòng gộp:</span>
                <span className="font-bold text-gold-700">{selectedRooms.length} Phòng lưu trú</span>
              </div>
              <div className="flex justify-between text-xs text-ink-400">
                <span>Chi tiết các phòng:</span>
                <span className="text-right font-medium max-w-50 truncate">
                  {selectedRooms.map((r) => r.hangPhongName).join(', ')}
                </span>
              </div>
              <div className="flex justify-between border-t border-cream-200 pt-2">
                <span className="text-ink-500">Tổng tiền hóa đơn:</span>
                <span className="font-black text-navy-900 text-base">{formatVnd(estimatedTotal)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-500">Trạng thái:</span>
                <span className="font-bold text-emerald-600">
                  {createdBooking.status === 'CONFIRMED'
                    ? 'ĐÃ XÁC NHẬN (ĐẶT TRƯỚC)'
                    : createdBooking.status === 'CHECKED_IN'
                      ? 'ĐÃ NHẬN PHÒNG (CHECKED_IN)'
                      : createdBooking.status}
                </span>
              </div>
            </div>

            {createdBooking.status === 'CONFIRMED' && checkInDate === getTodayString() && (
              <div className="space-y-2 rounded-xl border border-gold-300 bg-gold-50 p-3 text-xs text-navy-900">
                <p>
                  Khách nhận phòng hôm nay: cần <strong>khai báo lưu trú</strong> (ngày sinh, giới tính, giấy tờ, địa chỉ
                  thường trú của từng khách — Luật Cư trú Điều 30) trước khi bàn giao phòng.
                </p>
                <Button
                  className="flex w-full items-center justify-center gap-1.5 text-xs"
                  onClick={() => goToCheckIn(createdBooking.id)}
                >
                  <UserCheck size={16} /> Khai báo lưu trú &amp; nhận phòng
                </Button>
              </div>
            )}

            <div className="flex gap-3 pt-2">
              <Button
                variant="outline"
                className="flex-1 flex items-center justify-center gap-1.5 text-xs"
                onClick={() => setShowQrModal(true)}
              >
                <Receipt size={16} /> Thu tiền VietQR Gộp
              </Button>
              <Button
                className="flex-1 bg-navy-900 hover:bg-navy-950 text-white text-xs"
                onClick={() => setCreatedBooking(null)}
              >
                Hoàn tất & Đóng
              </Button>
            </div>
          </DialogContent>
        </Dialog>
      )}

      {/* MODAL VIETQR CHO 1 HÓA ĐƠN GỘP DUY NHẤT */}
      {showQrModal && (
        <Dialog open onOpenChange={() => setShowQrModal(false)}>
          <DialogContent className="max-w-xl p-6">
            <div className="flex justify-between items-center pb-3 border-b border-cream-200">
              <h3 className="font-bold text-navy-900">Mã QR</h3>
              <button onClick={() => setShowQrModal(false)} className="text-ink-400 hover:text-navy-900">
                <X size={20} />
              </button>
            </div>
            <div className="py-4">
              <BankTransferDetails
                amount={editingBooking && priceDiff > 0 ? priceDiff : estimatedTotal}
                transferContent={`HOA DON MASTER ${editingBooking ? editingBooking.bookingCode : (createdBooking?.bookingCode || 'POS')}`}
                amountLabel="Số tiền thu gộp duy nhất tại quầy"
                online={false}
              />
            </div>
            <Button className="w-full" onClick={() => setShowQrModal(false)}>
              Đã nhận thanh toán thành công
            </Button>
          </DialogContent>
        </Dialog>
      )}
    </div>
  );
}
