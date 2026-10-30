import { useState, type FormEvent } from 'react';
import { Save, X } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input, Select } from '@/components/common/Field';
import { getTodayLocalDateString } from '@/lib/format';
import {
  DEFAULT_STAY_PURPOSE,
  ID_TYPE_LABEL,
  isVietnamNationality,
  normalizeIdNumber,
  validateGuest,
  type GuestFormValues,
} from '@/lib/residence';
import type { GuestIdType, KhaiBaoLuuTruRequest, KhaiBaoLuuTruResponse, PhongKhaiBao } from '@/types';

interface Props {
  /** null = thêm khách mới */
  guest: KhaiBaoLuuTruResponse | null;
  rooms: PhongKhaiBao[];
  defaultChiTietId: string;
  saving: boolean;
  onCancel: () => void;
  onSubmit: (payload: KhaiBaoLuuTruRequest) => void;
}

/** Form thêm / sửa một khách lưu trú. Số giấy tờ không bao giờ được trả về đầy đủ (BR-LEGAL-06). */
export default function GuestDeclarationEditor({ guest, rooms, defaultChiTietId, saving, onCancel, onSubmit }: Props) {
  const isEdit = guest !== null;
  const [values, setValues] = useState<GuestFormValues & { stayPurpose: string; chiTietId: string }>(() => ({
    fullName: guest?.fullName ?? '',
    dateOfBirth: guest?.dateOfBirth ?? '',
    gender: guest?.gender ?? '',
    idType: guest?.idType ?? 'CCCD',
    idNumber: '',
    nationality: guest?.nationality ?? 'Việt Nam',
    permanentAddress: guest?.permanentAddress ?? '',
    stayPurpose: guest?.stayPurpose ?? DEFAULT_STAY_PURPOSE,
    chiTietId: guest?.chiTietDatPhongId ?? defaultChiTietId,
  }));
  const [error, setError] = useState<string | null>(null);

  const set = <K extends keyof typeof values>(key: K, value: (typeof values)[K]) =>
    setValues((prev) => {
      const next = { ...prev, [key]: value };
      if (key === 'nationality' && !isVietnamNationality(String(value))) next.idType = 'PASSPORT';
      return next;
    });

  const vn = isVietnamNationality(values.nationality);

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const message = validateGuest(values, 'khách', isEdit);
    if (message) {
      setError(message);
      return;
    }
    if (!values.chiTietId) {
      setError('Vui lòng chọn phòng của khách');
      return;
    }
    setError(null);
    onSubmit({
      chiTietDatPhongId: values.chiTietId,
      fullName: values.fullName.trim(),
      dateOfBirth: values.dateOfBirth,
      gender: values.gender as KhaiBaoLuuTruRequest['gender'],
      idType: values.idType,
      idNumber: values.idNumber.trim() ? normalizeIdNumber(values.idNumber) : undefined,
      nationality: values.nationality.trim() || 'Việt Nam',
      permanentAddress: values.permanentAddress.trim() || undefined,
      stayPurpose: values.stayPurpose.trim() || undefined,
    });
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-3 rounded-xl border border-gold-300 bg-gold-50/40 p-4">
      <div className="flex items-center justify-between">
        <h4 className="text-sm font-bold text-navy-900">{isEdit ? `Sửa khai báo: ${guest.fullName}` : 'Thêm khách lưu trú'}</h4>
        <button type="button" onClick={onCancel} className="rounded p-1 text-ink-400 hover:bg-cream-100 hover:text-navy-900" aria-label="Đóng form">
          <X size={16} />
        </button>
      </div>

      {isEdit && guest.trangThai === 'DA_KHAI_BAO' && (
        <p className="rounded-lg border border-amber-200 bg-amber-50 p-2 text-xs text-amber-800">
          Khách này đã được gửi cho công an. Lưu thay đổi sẽ chuyển về <strong>Chưa khai báo</strong> để gửi bổ sung.
        </p>
      )}

      <Input label="Họ và tên" value={values.fullName} onChange={(e) => set('fullName', e.target.value)} required />

      <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
        <Input label="Quốc tịch" value={values.nationality} onChange={(e) => set('nationality', e.target.value)} required />
        <Select
          label="Loại giấy tờ"
          value={values.idType}
          onChange={(e) => set('idType', e.target.value as GuestIdType)}
          disabled={!vn}
        >
          {(Object.keys(ID_TYPE_LABEL) as GuestIdType[]).map((t) => (
            <option key={t} value={t}>{ID_TYPE_LABEL[t]}</option>
          ))}
        </Select>
        <Input
          label="Số giấy tờ"
          value={values.idNumber}
          onChange={(e) => set('idNumber', e.target.value)}
          placeholder={isEdit ? `Để trống = giữ ${guest.idNumberMasked ?? 'số cũ'}` : values.idType === 'CCCD' ? '12 chữ số' : ''}
          autoComplete="off"
          required={!isEdit}
        />
      </div>

      <div className="grid grid-cols-2 gap-2">
        <Input
          label="Ngày sinh"
          type="date"
          value={values.dateOfBirth}
          max={getTodayLocalDateString()}
          onChange={(e) => set('dateOfBirth', e.target.value)}
          required
        />
        <Select label="Giới tính" value={values.gender} onChange={(e) => set('gender', e.target.value as GuestFormValues['gender'])} required>
          <option value="">-- Chọn --</option>
          <option value="MALE">Nam</option>
          <option value="FEMALE">Nữ</option>
          <option value="OTHER">Khác</option>
        </Select>
      </div>

      <Input
        label="Địa chỉ thường trú"
        value={values.permanentAddress}
        onChange={(e) => set('permanentAddress', e.target.value)}
        placeholder="Số nhà, đường, phường/xã, tỉnh/thành phố"
        required={vn}
      />

      <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
        <Input label="Lý do lưu trú" value={values.stayPurpose} onChange={(e) => set('stayPurpose', e.target.value)} />
        <Select label="Phòng" value={values.chiTietId} onChange={(e) => set('chiTietId', e.target.value)} required>
          <option value="">-- Chọn phòng --</option>
          {rooms.map((r) => (
            <option key={r.chiTietDatPhongId} value={r.chiTietDatPhongId}>
              Phòng {r.roomNumber ?? '?'}{r.hangPhongName ? ` · ${r.hangPhongName}` : ''}
            </option>
          ))}
        </Select>
      </div>

      {error && <p className="text-xs font-semibold text-red-600">{error}</p>}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="ghost" size="sm" onClick={onCancel}>Hủy</Button>
        <Button type="submit" size="sm" loading={saving} className="flex items-center gap-1.5">
          <Save size={14} /> {isEdit ? 'Lưu thay đổi' : 'Thêm khách'}
        </Button>
      </div>
    </form>
  );
}
