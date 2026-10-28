/**
 * Ước tính số đêm / tổng tiền phía Frontend trước khi đơn được tạo ở Backend (logic khớp với DatPhongServiceImpl#taoDatPhong).
 * Dự án không nhận cọc: khách thanh toán 100% tổng tiền. Số tiền chính xác để chuyển khoản luôn lấy từ
 * payment.amount do backend trả về, không dùng con số ước tính này.
 *
 * @trace [BR-BIZ-40] Công thức tiền khách phải trả = Tiền phòng + % VAT của hạng phòng
 */
export function computeBookingEstimate(
  basePrice: number,
  checkInDate: string,
  checkOutDate: string,
  vatRate = 8
) {
  const checkIn = new Date(checkInDate);
  const checkOut = new Date(checkOutDate);
  let nights = Math.round((checkOut.getTime() - checkIn.getTime()) / (1000 * 60 * 60 * 24));
  if (nights <= 0) nights = 1;

  const roomSubtotal = basePrice * nights;
  const vatAmount = Math.round(roomSubtotal * (vatRate / 100));
  const estimatedTotal = roomSubtotal + vatAmount;

  return { nights, roomSubtotal, vatAmount, estimatedTotal };
}
