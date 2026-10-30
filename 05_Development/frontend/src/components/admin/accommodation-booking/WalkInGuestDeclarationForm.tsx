import { Crown, ShieldCheck, Trash2, UserPlus } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input, Select, Textarea } from '@/components/common/Field';
import type { AccompanyingGuestItem } from '@/types';
import { validateIdNumber } from '@/lib/residence';

interface WalkInGuestDeclarationFormProps {
  contactName: string;
  contactPhone: string;
  contactEmail: string;
  idNumber: string;
  idType: 'CCCD' | 'PASSPORT';
  /** Sửa đơn: số đang lưu (đã che); để trống ô nhập = giữ nguyên */
  savedIdMasked?: string;
  specialRequest: string;
  discountPercent: number;
  accompanyingGuests: AccompanyingGuestItem[];
  onContactNameChange: (val: string) => void;
  onContactPhoneChange: (val: string) => void;
  onContactEmailChange: (val: string) => void;
  onIdNumberChange: (val: string) => void;
  onIdTypeChange: (val: 'CCCD' | 'PASSPORT') => void;
  onSpecialRequestChange: (val: string) => void;
  onDiscountPercentChange: (val: number) => void;
  onAddAccompanyingGuest: () => void;
  onRemoveAccompanyingGuest: (id: string) => void;
  onUpdateAccompanyingGuest: (id: string, field: keyof AccompanyingGuestItem, val: string) => void;
}

export default function WalkInGuestDeclarationForm({
  contactName,
  contactPhone,
  contactEmail,
  idNumber,
  idType,
  savedIdMasked,
  specialRequest,
  discountPercent,
  accompanyingGuests,
  onContactNameChange,
  onContactPhoneChange,
  onContactEmailChange,
  onIdNumberChange,
  onIdTypeChange,
  onSpecialRequestChange,
  onDiscountPercentChange,
  onAddAccompanyingGuest,
  onRemoveAccompanyingGuest,
  onUpdateAccompanyingGuest,
}: WalkInGuestDeclarationFormProps) {
  const idError = idNumber.trim() ? validateIdNumber(idType, idNumber) : null;
  return (
    <div className="space-y-4 border-t border-cream-200 pt-3">
      <div className="flex items-center justify-between">
        <h4 className="text-xs font-bold text-navy-900 uppercase tracking-wider">
          Thông tin khách hàng & Khai báo lưu trú
        </h4>
      </div>

      <Input
        label="Họ và tên *"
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

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <Select
          label="Loại giấy tờ"
          value={idType}
          onChange={(e) => onIdTypeChange(e.target.value as 'CCCD' | 'PASSPORT')}
        >
          <option value="CCCD">CCCD (12 số)</option>
          <option value="PASSPORT">Hộ chiếu</option>
        </Select>
        <Input
          label="Số CCCD / Hộ chiếu"
          placeholder={savedIdMasked ? `Đang lưu ${savedIdMasked} — để trống nếu không đổi` : 'Dùng xác minh khi Check-in'}
          value={idNumber}
          onChange={(e) => onIdNumberChange(e.target.value)}
          error={idError ?? undefined}
          inputMode={idType === 'CCCD' ? 'numeric' : 'text'}
          autoComplete="off"
        />
      </div>

      {/* KHAI BÁO DANH SÁCH KHÁCH ĐI CÙNG (NĐ 356 & LUẬT CƯ TRÚ) */}
      <div className="space-y-3 pt-2 border-t border-cream-200">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
          <div>
            <label className="text-xs font-bold text-navy-900 uppercase tracking-wider flex items-center gap-1.5">
              <ShieldCheck size={16} className="text-gold-600" /> Khách đi cùng ({accompanyingGuests.length} người)
            </label>
            <p className="text-[11px] text-ink-400">Khai báo tạm trú NĐ 356/2025 cho các thành viên trong đoàn</p>
          </div>
          <div className="flex items-center gap-1.5">
            <Button
              type="button"
              size="sm"
              onClick={onAddAccompanyingGuest}
              className="text-[11px] py-1 px-2.5 flex items-center gap-1 bg-navy-900 text-white hover:bg-navy-950"
            >
              <UserPlus size={13} /> + Thêm khách
            </Button>
          </div>
        </div>

        {accompanyingGuests.length > 0 && (
          <div className="space-y-2.5 max-h-[220px] overflow-y-auto scroll-thin pr-1">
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

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                  <Input
                    label="Họ và tên *"
                    placeholder="Nhập họ tên khách"
                    value={guest.fullName}
                    onChange={(e) => onUpdateAccompanyingGuest(guest.id, 'fullName', e.target.value)}
                    required
                  />
                  <Input
                    label="Số CCCD / Passport *"
                    placeholder="Nhập số CCCD"
                    value={guest.idNumber}
                    onChange={(e) => onUpdateAccompanyingGuest(guest.id, 'idNumber', e.target.value)}
                    required
                  />
                </div>

                <div className="grid grid-cols-3 gap-2">
                  <Input
                    label="Ngày sinh"
                    type="date"
                    value={guest.dateOfBirth}
                    onChange={(e) => onUpdateAccompanyingGuest(guest.id, 'dateOfBirth', e.target.value)}
                  />
                  <div>
                    <label className="block text-[11px] font-semibold text-ink-600 mb-1">Giới tính</label>
                    <Select
                      value={guest.gender}
                      onChange={(e) => onUpdateAccompanyingGuest(guest.id, 'gender', e.target.value)}
                    >
                      <option value="">-- Chọn --</option>
                      <option value="MALE">Nam</option>
                      <option value="FEMALE">Nữ</option>
                      <option value="OTHER">Khác</option>
                    </Select>
                  </div>
                  <Input
                    label="Quốc tịch"
                    value={guest.nationality || 'Việt Nam'}
                    onChange={(e) => onUpdateAccompanyingGuest(guest.id, 'nationality', e.target.value)}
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
