import { formatVnd } from '@/lib/format';
import { RESORT_NAME } from '@/constants/system.constant';
import type { HangPhongResponse } from '@/types';

interface BookingTripSummaryProps {
  timeLeft: number;
  formatTimer: (seconds: number) => string;
  selectedRooms: HangPhongResponse[];
  checkInDate: string;
  checkOutDate: string;
  nights: number;
  numAdults: number;
  numChildren: number;
  numInfants: number;
  grandTotal: number;
}

/**
 * Sidebar sticky tóm tắt chuyến đi, phòng đã chọn và đồng hồ đếm ngược giữ phòng.
 */
export default function BookingTripSummary({
  timeLeft,
  formatTimer,
  selectedRooms,
  checkInDate,
  checkOutDate,
  nights,
  numAdults,
  numChildren,
  numInfants,
  grandTotal,
}: BookingTripSummaryProps) {
  return (
    <div className="sticky top-6 rounded-xl border border-cream-200 bg-white p-5 shadow-sm">
      <div className="flex items-center justify-between border-b border-cream-200 pb-3">
        <h3 className="text-base font-bold text-ink-900">Chuyến đi</h3>
        {/* Đếm ngược 8 phút giữ chỗ */}
        <span className="text-sm font-bold text-gold-600 font-mono tracking-wider">
          {formatTimer(timeLeft)}
        </span>
      </div>

      <div className="mt-4 space-y-4">
        <div>
          <h4 className="text-sm font-bold text-ink-800">{RESORT_NAME} Phú Quốc</h4>
          <p className="mt-1 text-xs text-ink-600 font-medium">
            {checkInDate} → {checkOutDate} ({nights} Đêm)
          </p>
          <p className="mt-0.5 text-xs text-ink-500">
            {selectedRooms.length} Phòng · {numAdults} Người lớn
            {numChildren > 0 ? `, ${numChildren} Trẻ em` : ''}
            {numInfants > 0 ? `, ${numInfants} Em bé` : ''}
          </p>
        </div>

        <div className="border-t border-cream-200 pt-3">
          <p className="mb-2 text-xs font-semibold text-gold-700">Chi tiết phòng đã chọn:</p>
          <div className="space-y-2.5">
            {selectedRooms.map((room, idx) => {
              const vatRate = room.vatRate != null ? Number(room.vatRate) : 8;
              const pricePerNightWithVat = Math.round(Number(room.basePrice || 0) * (1 + vatRate / 100));
              const roomPriceForNights = pricePerNightWithVat * nights;
              return (
                <div key={idx} className="rounded-lg border border-cream-200 bg-cream-50/70 p-3 text-xs">
                  <div className="flex items-center justify-between font-semibold text-ink-800">
                    <span>
                      Phòng {idx + 1}: {room.name}
                    </span>
                    <span className="text-gold-700">{formatVnd(roomPriceForNights)}</span>
                  </div>
                  <div className="mt-1 flex items-center justify-between text-[11px] text-ink-500">
                    <span>
                      {formatVnd(pricePerNightWithVat)} /đêm x {nights} đêm
                    </span>
                    <span>{room.bedType || 'Tiêu chuẩn'}</span>
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        <div className="border-t border-cream-200 pt-3">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-ink-800">Tổng cộng:</span>
            <span className="font-serif text-xl font-bold text-gold-700">{formatVnd(grandTotal)}</span>
          </div>
          <p className="mt-1 text-[11px] text-ink-400 italic text-right">(Bao gồm thuế &amp; phí dịch vụ)</p>
        </div>
      </div>
    </div>
  );
}
