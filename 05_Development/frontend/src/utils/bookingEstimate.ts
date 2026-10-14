/**
 * Ước tính số đêm / tổng tiền phía Frontend trước khi đơn được tạo ở Backend (logic khớp với DatPhongServiceImpl#taoDatPhong).
 * Dự án không nhận cọc: khách thanh toán 100% tổng tiền. Số tiền chính xác để chuyển khoản luôn lấy từ
 * payment.amount do backend trả về, không dùng con số ước tính này.
 */
export function computeBookingEstimate(basePrice: number, checkInDate: string, checkOutDate: string) {
  const checkIn = new Date(checkInDate);
  const checkOut = new Date(checkOutDate);
  let nights = Math.round((checkOut.getTime() - checkIn.getTime()) / (1000 * 60 * 60 * 24));
  if (nights <= 0) nights = 1;

  const estimatedTotal = basePrice * nights;

  return { nights, estimatedTotal };
}
