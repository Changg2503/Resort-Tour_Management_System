import { BedDouble, Calendar, CheckCircle2, Plus, Users } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import { formatVnd } from '@/lib/format';
import type { HangPhongResponse } from '@/types';

interface WalkInRoomSelectionCardProps {
  checkInDate: string;
  checkOutDate: string;
  nights: number;
  hangPhongs: HangPhongResponse[];
  onCheckInDateChange: (val: string) => void;
  onCheckOutDateChange: (val: string) => void;
  onAddRoomType: (hp: HangPhongResponse) => void;
  getCountByHangPhong: (hangPhongId: string) => number;
  /** Số phòng hạng này còn thêm được vào giỏ cho khoảng ngày đang chọn */
  getRemainingByHangPhong: (hp: HangPhongResponse) => number;
  getTodayString: () => string;
}

export default function WalkInRoomSelectionCard({
  checkInDate,
  checkOutDate,
  nights,
  hangPhongs,
  onCheckInDateChange,
  onCheckOutDateChange,
  onAddRoomType,
  getCountByHangPhong,
  getRemainingByHangPhong,
  getTodayString,
}: WalkInRoomSelectionCardProps) {
  return (
    <div className="space-y-6">
      {/* LỌC THỜI GIAN LƯU TRÚ */}
      <div className="rounded-2xl bg-white p-5 shadow-card border border-cream-200 space-y-4">
        <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900 flex items-center gap-2">
          <Calendar size={18} className="text-gold-600" /> Thời gian lưu trú đoàn khách
        </h3>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <Input
            label="Ngày Check-in *"
            type="date"
            min={getTodayString()}
            value={checkInDate}
            onChange={(e) => onCheckInDateChange(e.target.value)}
          />
          <Input
            label="Ngày Check-out *"
            type="date"
            min={checkInDate || getTodayString()}
            value={checkOutDate}
            onChange={(e) => onCheckOutDateChange(e.target.value)}
          />
        </div>
        <p className="text-xs text-ink-400 text-right font-medium">
          Thời gian ở: <strong className="text-navy-900">{nights} đêm</strong>
        </p>
      </div>

      {/* DANH SÁCH HẠNG PHÒNG VÀ NÚT TĂNG GIẢM SỐ PHÒNG */}
      <div className="rounded-2xl bg-white p-5 shadow-card border border-cream-200 space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900 flex items-center gap-2">
              <BedDouble size={18} className="text-gold-600" /> Chọn hạng phòng gộp hóa đơn
            </h3>
            <p className="text-xs text-ink-400 mt-0.5">Bấm nút (+) để gộp thêm phòng vào cùng 1 hóa đơn tổng</p>
          </div>
          <span className="text-xs font-semibold text-gold-700 bg-gold-50 px-3 py-1 rounded-full border border-gold-200">
            {hangPhongs.length} Hạng phòng
          </span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 max-h-120 overflow-y-auto scroll-thin pr-1">
          {hangPhongs.map((hp) => {
            const countInCart = getCountByHangPhong(hp.id);
            const remaining = getRemainingByHangPhong(hp);
            const imgUrl =
              hp.images?.[0]?.imageUrl ||
              'https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=70';

            return (
              <div
                key={hp.id}
                className={`rounded-2xl border p-4 transition-all ${countInCart > 0
                  ? 'border-gold-500 bg-gold-50/30 ring-2 ring-gold-500/20 shadow-md'
                  : 'border-cream-200 bg-white hover:border-gold-300'
                  }`}
              >
                <div className="relative aspect-16/9 overflow-hidden rounded-xl bg-cream-100 mb-3">
                  <img src={imgUrl} alt={hp.name} className="h-full w-full object-cover" />
                  <span className="absolute top-2 left-2 bg-navy-900/80 text-white px-2 py-0.5 text-[10px] font-bold rounded">
                    {hp.code || 'SUITE'}
                  </span>
                  {countInCart > 0 && (
                    <span className="absolute top-2 right-2 bg-gold-500 text-navy-950 font-black px-2.5 py-1 text-xs rounded-full shadow border border-gold-300 flex items-center gap-1">
                      <CheckCircle2 size={14} /> {countInCart} phòng
                    </span>
                  )}
                </div>

                <h4 className="font-bold text-navy-900 text-base">{hp.name}</h4>
                <p className="mt-1 text-xs text-ink-500 flex items-center gap-2">
                  <Users size={14} /> Tối đa {hp.maxAdults ?? 2} người lớn
                  {hp.areaSqm ? ` · ${Number(hp.areaSqm)}m²` : ''}
                </p>
                <p className={`mt-1 text-xs font-semibold ${remaining > 0 ? 'text-emerald-700' : 'text-red-600'}`}>
                  {remaining > 0
                    ? `Còn ${remaining} phòng trống cho ${nights} đêm đã chọn`
                    : 'Hết phòng cho ngày đã chọn'}
                </p>

                <div className="mt-3 flex items-center justify-between border-t border-cream-200 pt-2">
                  <div>
                    <span className="text-[10px] text-ink-400 block">Giá niêm yết:</span>
                    <span className="font-serif text-lg font-bold text-gold-700">
                      {formatVnd(hp.basePrice)}
                    </span>
                  </div>

                  <Button
                    type="button"
                    size="sm"
                    onClick={() => onAddRoomType(hp)}
                    disabled={remaining <= 0}
                    className="bg-navy-900 hover:bg-navy-950 text-white text-xs flex items-center gap-1"
                  >
                    <Plus size={14} /> Thêm phòng
                  </Button>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
