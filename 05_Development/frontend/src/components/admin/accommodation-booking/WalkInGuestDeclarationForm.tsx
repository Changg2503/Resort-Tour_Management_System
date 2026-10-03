import React from 'react';
import { Crown, ShieldCheck, Trash2, UserPlus } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input, Select, Textarea } from '@/components/common/Field';
import type { AccompanyingGuestItem } from '@/types';

interface WalkInGuestDeclarationFormProps {
  contactName: string;
  contactPhone: string;
  contactEmail: string;
  specialRequest: string;
  discountPercent: number;
  accompanyingGuests: AccompanyingGuestItem[];
  totalAdultsInRooms?: number;
  onContactNameChange: (val: string) => void;
  onContactPhoneChange: (val: string) => void;
  onContactEmailChange: (val: string) => void;
  onSpecialRequestChange: (val: string) => void;
  onDiscountPercentChange: (val: number) => void;
  onAddAccompanyingGuest: () => void;
  onRemoveAccompanyingGuest: (id: string) => void;
  onUpdateAccompanyingGuest?: (id: string, field: keyof AccompanyingGuestItem, val: string) => void;
  onAccompanyingGuestChange?: (updated: AccompanyingGuestItem[]) => void;
}

export function WalkInGuestDeclarationForm({
  contactName,
  contactPhone,
  contactEmail,
  specialRequest,
  discountPercent,
  accompanyingGuests,
  totalAdultsInRooms,
  onContactNameChange,
  onContactPhoneChange,
  onContactEmailChange,
  onSpecialRequestChange,
  onDiscountPercentChange,
  onAddAccompanyingGuest,
  onRemoveAccompanyingGuest,
  onUpdateAccompanyingGuest,
  onAccompanyingGuestChange,
}: WalkInGuestDeclarationFormProps) {
  const handleUpdateGuestField = (id: string, field: keyof AccompanyingGuestItem, val: string) => {
    if (onUpdateAccompanyingGuest) {
      onUpdateAccompanyingGuest(id, field, val);
    }
    if (onAccompanyingGuestChange) {
      const updated = accompanyingGuests.map((g) => (g.id === id ? { ...g, [field]: val } : g));
      onAccompanyingGuestChange(updated);
    }
  };

  const declaredGuestsCount = (contactName.trim() ? 1 : 0) + accompanyingGuests.length;
  const isEnoughGuests = typeof totalAdultsInRooms === 'number' ? declaredGuestsCount >= totalAdultsInRooms : true;

  return (
    <div className="space-y-4 border-t border-cream-200 pt-3">
      {/* TIÊU ĐỀ SECTION */}
      <div className="border-b border-cream-100 pb-2">
        <h4 className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
          <ShieldCheck size={16} className="text-gold-600" /> Thông tin khách hàng & Khai báo lưu trú
        </h4>
      </div>

      {/* THANH TIẾN ĐỘ KHAI BÁO KHÁCH */}
      {typeof totalAdultsInRooms === 'number' && totalAdultsInRooms > 0 && (
        <div
          className={`p-3 rounded-xl border text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-2 transition-all ${
            isEnoughGuests
              ? 'bg-emerald-50 border-emerald-300 text-emerald-900'
              : 'bg-amber-50 border-amber-300 text-amber-900'
          }`}
        >
          <div className="flex items-center gap-2 font-medium">
            <ShieldCheck size={18} className={isEnoughGuests ? 'text-emerald-600' : 'text-amber-600'} />
            <span>
              Yêu cầu khai báo khách ({totalAdultsInRooms} người lớn trong các phòng):{' '}
              <strong className="font-bold">
                {declaredGuestsCount} / {totalAdultsInRooms} người
              </strong>
            </span>
          </div>
          {!isEnoughGuests ? (
            <span className="text-[11px] font-bold bg-amber-200/80 text-amber-950 px-2.5 py-0.5 rounded border border-amber-400/50">
              ⚠️ Còn thiếu {totalAdultsInRooms - declaredGuestsCount} người
            </span>
          ) : (
            <span className="text-[11px] font-bold bg-emerald-200/80 text-emerald-950 px-2.5 py-0.5 rounded border border-emerald-400/50">
              ✓ Đã khai báo đủ
            </span>
          )}
        </div>
      )}

      {/* THÔNG TIN KHÁCH CHÍNH (TRƯỞNG ĐOÀN) */}
      <Input
        label="Họ và tên Trưởng đoàn *"
        placeholder="Ví dụ: Nguyễn Văn A"
        value={contactName}
        onChange={(e) => onContactNameChange(e.target.value)}
        required
      />
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Input
          label="Số điện thoại liên hệ *"
          placeholder="0912345678"
          value={contactPhone}
          onChange={(e) => onContactPhoneChange(e.target.value)}
          required
        />
        <Input
          label="Email"
          type="email"
          placeholder="example@gmail.com"
          value={contactEmail}
          onChange={(e) => onContactEmailChange(e.target.value)}
        />
      </div>

      {/* KHAI BÁO DANH SÁCH KHÁCH ĐI CÙNG (NĐ 356 & LUẬT CƯ TRÚ) */}
      <div className="space-y-3 pt-2 border-t border-cream-200">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
          <div>
            <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
              <ShieldCheck size={16} className="text-gold-600" /> Danh sách khách đi cùng ({accompanyingGuests.length} người)
            </label>
            <p className="text-[11px] text-ink-400">Khai báo tạm trú NĐ 356/2025 cho các thành viên trong đoàn</p>
          </div>
          <Button
            type="button"
            size="sm"
            onClick={onAddAccompanyingGuest}
            className="text-[11px] py-1.5 px-3 flex items-center gap-1.5 bg-navy-900 text-white hover:bg-navy-950 shadow-sm"
          >
            <UserPlus size={14} /> + Thêm khách đi cùng
          </Button>
        </div>

        {accompanyingGuests.length > 0 && (
          <div className="space-y-2.5 max-h-[240px] overflow-y-auto scroll-thin pr-1">
            {accompanyingGuests.map((guest, idx) => (
              <div
                key={guest.id}
                className="p-3 rounded-xl border border-cream-200 bg-cream-50/70 space-y-2 text-xs relative"
              >
                <div className="flex items-center justify-between border-b border-cream-200 pb-1">
                  <span className="font-bold text-navy-900 text-[11px]">
                    Khách đi cùng #{idx + 1}
                  </span>
                  <button
                    type="button"
                    onClick={() => onRemoveAccompanyingGuest(guest.id)}
                    className="text-red-500 hover:text-red-700 p-0.5 rounded hover:bg-red-50"
                    title="Xóa người này khỏi danh sách"
                  >
                    <Trash2 size={14} />
                  </button>
                </div>

                <div>
                  <Input
                    label="Họ và tên *"
                    placeholder="Nhập họ tên khách"
                    value={guest.fullName}
                    onChange={(e) => handleUpdateGuestField(guest.id, 'fullName', e.target.value)}
                    required
                  />
                </div>

                <div className="grid grid-cols-3 gap-2">
                  <Input
                    label="Ngày sinh"
                    type="date"
                    value={guest.dateOfBirth}
                    onChange={(e) => handleUpdateGuestField(guest.id, 'dateOfBirth', e.target.value)}
                  />
                  <div>
                    <label className="block text-[11px] font-semibold text-ink-600 mb-1">Giới tính</label>
                    <Select
                      value={guest.gender}
                      onChange={(e) => handleUpdateGuestField(guest.id, 'gender', e.target.value as 'MALE' | 'FEMALE' | 'OTHER')}
                    >
                      <option value="MALE">Nam</option>
                      <option value="FEMALE">Nữ</option>
                      <option value="OTHER">Khác</option>
                    </Select>
                  </div>
                  <Input
                    label="Quốc tịch"
                    value={guest.nationality || 'Việt Nam'}
                    onChange={(e) => handleUpdateGuestField(guest.id, 'nationality', e.target.value)}
                  />
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      <Textarea
        label="Yêu cầu đặc biệt & Ghi chú"
        placeholder="Phòng hướng biển, kê giường đôi, phòng trang trí honeymoon..."
        rows={2}
        value={specialRequest}
        onChange={(e) => onSpecialRequestChange(e.target.value)}
      />

      {/* ƯU ĐÃI LỄ TÂN (CHIẾT KHẤU %) */}
      <div className="flex items-center justify-between gap-4 bg-cream-50 p-3 rounded-xl border border-cream-200">
        <label className="text-xs font-bold text-navy-900 flex items-center gap-1">
          <Crown size={14} className="text-gold-600" /> Ưu đãi / Giảm giá Lễ tân:
        </label>
        <div className="w-28">
          <Select
            value={String(discountPercent)}
            onChange={(e) => onDiscountPercentChange(Number(e.target.value))}
          >
            <option value="0">0% (Giá gốc)</option>
            <option value="5">Giảm 5% VIP</option>
            <option value="10">Giảm 10% Quen</option>
            <option value="15">Giảm 15% Đối tác</option>
          </Select>
        </div>
      </div>
    </div>
  );
}

export default WalkInGuestDeclarationForm;
