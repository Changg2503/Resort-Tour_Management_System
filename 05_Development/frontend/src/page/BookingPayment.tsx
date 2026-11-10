/**
 * Trang Checkout / Thanh toán Đặt phòng theo chuẩn Vinpearl UI.
 *
 * @trace UC07 | POST /api/dat-phong
 */
import { Link } from 'react-router-dom';
import { QrCode } from 'lucide-react';
import { EmptyState } from '@/components/common/Feedback';
import Button from '@/components/common/Button';
import BookingTimeoutModal from '@/components/booking/accommodation/BookingTimeoutModal';
import BookingCustomerInfo from '@/components/booking/accommodation/BookingCustomerInfo';
import BookingPaymentMethods from '@/components/booking/accommodation/BookingPaymentMethods';
import BookingTripSummary from '@/components/booking/accommodation/BookingTripSummary';
import BookingCheckoutSuccess from '@/components/booking/accommodation/BookingCheckoutSuccess';
import BookingPaymentModal from '@/components/booking/accommodation/BookingPaymentModal';
import BookingReviewModal from '@/components/booking/accommodation/BookingReviewModal';
import { useBookingPayment } from '@/hooks/useBookingPayment';
import PATH from '@/configs/path';

export default function BookingPayment() {
  const {
    bookingState,
    selectedRooms,
    checkInDate,
    checkOutDate,
    numAdults,
    numChildren,
    numInfants,
    nights,
    totalPerNightSum,
    grandTotal,
    fullName,
    setFullName,
    email,
    setEmail,
    confirmEmail,
    setConfirmEmail,
    confirmEmailError,
    phone,
    setPhone,
    isGuestStaying,
    setIsGuestStaying,
    specialRequest,
    setSpecialRequest,
    acceptTerms,
    setAcceptTerms,
    acceptPrivacyPolicy,
    setAcceptPrivacyPolicy,
    paymentMethod,
    setPaymentMethod,
    submitting,
    isSuccess,
    createdBookingCodes,
    pendingBooking,
    showPaymentModal,
    setShowPaymentModal,
    showReviewModal,
    setShowReviewModal,
    reviewPayload,
    hangPhongName,
    handleProceedToPayment,
    timeLeft,
    showTimeoutModal,
    formatTimer,
    handleReloadPage,
    handleSubmitBooking,
    handlePaymentPaid,
    handlePaymentExpired,
    handlePaymentCancelled,
    handleClosePaymentModal,
    isAuthenticated,
  } = useBookingPayment();

  if (!bookingState || !bookingState.selectedRooms || bookingState.selectedRooms.length === 0) {
    return (
      <div className="container-page py-20">
        <EmptyState
          title="Không tìm thấy thông tin phòng đã chọn"
          description="Vui lòng quay lại danh sách phòng để chọn phòng trước khi thanh toán."
          action={
            <Link to={PATH.ROOMS}>
              <Button className="mt-4">Quay lại danh sách phòng</Button>
            </Link>
          }
        />
      </div>
    );
  }

  if (isSuccess) {
    return (
      <BookingCheckoutSuccess
        createdBookingCodes={createdBookingCodes}
        email={email}
        isAuthenticated={isAuthenticated}
      />
    );
  }

  return (
    <>
      {/* Modal cảnh báo hết thời gian giữ chỗ */}
      <BookingTimeoutModal open={showTimeoutModal} onReload={handleReloadPage} />

      {/* Modal xác nhận thông tin đặt phòng trước khi thanh toán (Hình ảnh 2) */}
      <BookingReviewModal
        open={showReviewModal}
        onClose={() => setShowReviewModal(false)}
        payload={reviewPayload}
        hangPhongName={hangPhongName}
        totalPerNight={totalPerNightSum}
        totalAmount={grandTotal}
        nightsCount={nights}
        onProceedToPayment={handleProceedToPayment}
        loading={submitting}
      />

      {/* Modal quét mã QR chuyển khoản SePay (Hình ảnh 1) */}
      <BookingPaymentModal
        open={showPaymentModal}
        booking={pendingBooking}
        onClose={handleClosePaymentModal}
        onPaid={handlePaymentPaid}
        onExpired={handlePaymentExpired}
        onCancelled={handlePaymentCancelled}
      />

      <div className="container-page py-8">
        {/* Banner nhắc nhở mở lại QR nếu khách đóng modal trong lúc thanh toán */}
        {pendingBooking && !showPaymentModal && (
          <div className="mb-6 flex flex-col sm:flex-row items-center justify-between gap-3 rounded-xl border border-amber-300 bg-amber-50 p-4 shadow-xs">
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-amber-100 text-amber-700">
                <QrCode size={20} />
              </div>
              <div>
                <p className="text-sm font-bold text-navy-900">
                  Đơn #{pendingBooking.bookingCode} đang chờ thanh toán!
                </p>
                <p className="text-xs text-ink-600">
                  Phòng đang được giữ chỗ. Vui lòng quét mã QR thanh toán để xác nhận đơn ngay.
                </p>
              </div>
            </div>
            <Button
              type="button"
              onClick={() => setShowPaymentModal(true)}
              className="w-full sm:w-auto bg-gold-600 hover:bg-gold-700 text-navy-950 font-bold text-xs shrink-0"
            >
              Mở lại mã QR thanh toán
            </Button>
          </div>
        )}

        <div className="grid grid-cols-1 gap-8 lg:grid-cols-12 lg:items-start">
          {/* Cột trái: Form thông tin & Phương thức thanh toán */}
          <div className="lg:col-span-8 space-y-6">
            <form onSubmit={handleSubmitBooking} className="space-y-6">
              <BookingCustomerInfo
                fullName={fullName}
                email={email}
                confirmEmail={confirmEmail}
                confirmEmailError={confirmEmailError}
                phone={phone}
                isGuestStaying={isGuestStaying}
                onFullNameChange={setFullName}
                onEmailChange={setEmail}
                onConfirmEmailChange={setConfirmEmail}
                onPhoneChange={setPhone}
                onIsGuestStayingChange={setIsGuestStaying}
                specialRequest={specialRequest}
                onSpecialRequestChange={setSpecialRequest}
              />

              <BookingPaymentMethods
                paymentMethod={paymentMethod}
                submitting={submitting}
                grandTotal={grandTotal}
                onPaymentMethodChange={setPaymentMethod}
                acceptTerms={acceptTerms}
                acceptPrivacyPolicy={acceptPrivacyPolicy}
                onAcceptTermsChange={setAcceptTerms}
                onAcceptPrivacyPolicyChange={setAcceptPrivacyPolicy}
              />
            </form>
          </div>

          {/* Cột phải: Sidebar Chuyến đi (Sticky) */}
          <div className="lg:col-span-4">
            <BookingTripSummary
              timeLeft={timeLeft}
              formatTimer={formatTimer}
              selectedRooms={selectedRooms}
              checkInDate={checkInDate}
              checkOutDate={checkOutDate}
              nights={nights}
              numAdults={numAdults}
              numChildren={numChildren}
              numInfants={numInfants}
              grandTotal={grandTotal}
            />
          </div>
        </div>
      </div>
    </>
  );
}
