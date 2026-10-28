/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import { Input, Textarea } from '@/components/common/Field';
import { hangPhongService } from '../../../services/hangPhongService';
import { getErrorMessage, getFieldErrors } from '../../../services/http';
import { formatVnd, parseAmenities, stringifyAmenities } from '../../../lib/format';
import type { HangPhongRequest, HangPhongResponse } from '../../../types';
import AmenityChecklist from './AmenityChecklist';

interface Props {
  open: boolean;
  /** null = tạo mới */
  editing: HangPhongResponse | null;
  onClose: () => void;
  onSaved: (msg: string) => void;
}

interface FormState {
  code: string;
  name: string;
  description: string;
  basePrice: string;
  vatRate: string;
  maxAdults: string;
  maxChildren: string;
  bedType: string;
  areaSqm: string;
  amenities: string[];
}

const EMPTY: FormState = {
  code: '',
  name: '',
  description: '',
  basePrice: '',
  vatRate: '8',
  maxAdults: '2',
  maxChildren: '1',
  bedType: '',
  areaSqm: '',
  amenities: [],
};

export default function HangPhongFormModal({ open, editing, onClose, onSaved }: Props) {
  const [form, setForm] = useState<FormState>(EMPTY);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!open) return;
    setErrors({});
    setForm(
      editing
        ? {
          code: editing.code ?? '',
          name: editing.name ?? '',
          description: editing.description ?? '',
          basePrice: editing.basePrice != null ? String(editing.basePrice) : '',
          vatRate: editing.vatRate != null ? String(editing.vatRate) : '8',
          maxAdults: String(editing.maxAdults ?? 2),
          maxChildren: String(editing.maxChildren ?? 1),
          bedType: editing.bedType ?? '',
          areaSqm: editing.areaSqm != null ? String(editing.areaSqm) : '',
          amenities: parseAmenities(editing.amenities),
        }
        : EMPTY
    );
  }, [open, editing]);

  const handleFieldChange = (key: keyof FormState) => (event: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    const value = event.target.value;
    setForm((previousForm) => ({ ...previousForm, [key]: value }));
    setErrors((previousErrors) => ({ ...previousErrors, [key]: '' }));
  };

  /** Validate khớp annotation của HangPhongRequest ở backend */
  const validate = () => {
    const nextErrors: Record<string, string> = {};
    if (!form.code.trim()) nextErrors.code = 'Mã hạng phòng không được để trống';
    else if (form.code.trim().length > 20) nextErrors.code = 'Tối đa 20 ký tự';
    if (!form.name.trim()) nextErrors.name = 'Tên hạng phòng không được để trống';
    else if (form.name.trim().length > 120) nextErrors.name = 'Tối đa 120 ký tự';
    if (!form.basePrice) nextErrors.basePrice = 'Giá cơ bản không được để trống';
    else if (Number(form.basePrice) < 0) nextErrors.basePrice = 'Giá không được âm';
    const vatRateNumber = Number(form.vatRate);
    if (form.vatRate && (isNaN(vatRateNumber) || vatRateNumber < 0 || vatRateNumber > 100)) {
      nextErrors.vatRate = 'Từ 0% đến 100%';
    }
    const adults = Number(form.maxAdults);
    if (form.maxAdults && (adults < 1 || adults > 10)) nextErrors.maxAdults = 'Từ 1 đến 10';
    const children = Number(form.maxChildren);
    if (form.maxChildren && (children < 0 || children > 10)) nextErrors.maxChildren = 'Từ 0 đến 10';
    if (form.bedType.length > 60) nextErrors.bedType = 'Tối đa 60 ký tự';
    return nextErrors;
  };

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    const nextErrors = validate();
    if (Object.keys(nextErrors).length) {
      setErrors(nextErrors);
      return;
    }

    const payload: HangPhongRequest = {
      code: form.code.trim().toUpperCase(),
      name: form.name.trim(),
      description: form.description.trim() || undefined,
      basePrice: Number(form.basePrice),
      vatRate: form.vatRate ? Number(form.vatRate) : 8,
      maxAdults: form.maxAdults ? Number(form.maxAdults) : undefined,
      maxChildren: form.maxChildren ? Number(form.maxChildren) : undefined,
      bedType: form.bedType.trim() || undefined,
      areaSqm: form.areaSqm ? Number(form.areaSqm) : undefined,
      // Gửi '[]' thay vì undefined để thao tác bỏ chọn hết vẫn được lưu
      amenities: stringifyAmenities(form.amenities),
    };

    setSaving(true);
    try {
      if (editing) {
        await hangPhongService.update(editing.id, payload);
        onSaved('Cập nhật hạng phòng thành công');
      } else {
        await hangPhongService.create(payload);
        onSaved('Tạo hạng phòng thành công');
      }
      onClose();
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={editing ? 'Cập nhật hạng phòng' : 'Thêm hạng phòng'}
      size={"lg"}
      footer={
        <>
          <Button variant="outline" onClick={onClose} type="button">
            Hủy
          </Button>
          <Button onClick={submit} loading={saving}>
            {editing ? 'Lưu thay đổi' : 'Tạo mới'}
          </Button>
        </>
      }
    >
      <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
        {/* Hàng 1: Mã hạng phòng & Tên hạng phòng */}
        <Input label="Mã hạng phòng" placeholder="DLX" value={form.code} onChange={handleFieldChange('code')} error={errors.code} required />
        <Input label="Tên hạng phòng" placeholder="Deluxe Ocean View" value={form.name} onChange={handleFieldChange('name')} error={errors.name} required />

        {/* Hàng 2: Giá cơ bản & % VAT cùng một dòng */}
        <Input
          label="Giá cơ bản (VNĐ/đêm)"
          type="number"
          min={0}
          step={1000}
          placeholder="2800000"
          value={form.basePrice}
          onChange={handleFieldChange('basePrice')}
          error={errors.basePrice}
          required
        />
        <Input
          label="% VAT"
          type="number"
          min={0}
          max={100}
          step={1}
          placeholder="8"
          value={form.vatRate}
          onChange={handleFieldChange('vatRate')}
          error={errors.vatRate}
        />

        {/* [BR-BIZ-40] Hiển thị công thức tính tiền khách phải trả gồm % VAT */}
        {(() => {
          const numericBasePrice = Number(form.basePrice) || 0;
          const numericVatRate = Number(form.vatRate) || 0;
          const vatAmountPerNight = Math.round(numericBasePrice * (numericVatRate / 100));
          const finalPricePerNight = numericBasePrice + vatAmountPerNight;

          return (
            <div className="sm:col-span-2 rounded-xl border border-gold-300/60 bg-cream-50/70 p-3.5 text-sm transition-all">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="font-bold text-navy-900">
                  Công thức tính tiền khách trả / đêm:
                </span>
                <span className="text-xs font-semibold text-gold-700 bg-gold-100/60 px-2.5 py-0.5 rounded-md">
                  Giá cơ bản + {numericVatRate}% VAT
                </span>
              </div>
              <div className="mt-2.5 flex flex-wrap items-baseline justify-between gap-2 border-t border-cream-200/90 pt-2.5">
                <div className="text-xs text-ink-500">
                  {numericBasePrice > 0 ? (
                    <span>
                      {formatVnd(numericBasePrice)} + {numericVatRate}% VAT ({formatVnd(vatAmountPerNight)})
                    </span>
                  ) : (
                    <span className="italic text-ink-400">Nhập giá cơ bản để xem tính toán chi tiết</span>
                  )}
                </div>
                <div className="text-right">
                  <span className="text-xs font-semibold text-ink-500">Khách phải trả:&nbsp;</span>
                  <span className="text-base font-black text-gold-700">
                    {formatVnd(finalPricePerNight)}
                  </span>
                  <span className="text-xs text-ink-400"> / đêm</span>
                </div>
              </div>
            </div>
          );
        })()}

        {/* Hàng 3: Tối đa người lớn, Tối đa trẻ em, Diện tích và Loại giường cùng một dòng */}
        <div className="sm:col-span-2 grid grid-cols-2 sm:grid-cols-4 gap-4">
          <Input label="Tối đa người lớn" type="number" min={1} max={10} value={form.maxAdults} onChange={handleFieldChange('maxAdults')} error={errors.maxAdults} />
          <Input label="Tối đa trẻ em" type="number" min={0} max={10} value={form.maxChildren} onChange={handleFieldChange('maxChildren')} error={errors.maxChildren} />
          <Input label="Diện tích (m²)" type="number" min={0} step={0.5} placeholder="45" value={form.areaSqm} onChange={handleFieldChange('areaSqm')} error={errors.areaSqm} />
          <Input label="Loại giường" placeholder="King Bed" value={form.bedType} onChange={handleFieldChange('bedType')} error={errors.bedType} />
        </div>

        <div className="sm:col-span-2">
          <AmenityChecklist
            value={form.amenities}
            onChange={(amenities) => setForm((previousForm) => ({ ...previousForm, amenities }))}
          />
        </div>

        <div className="sm:col-span-2">
          <Textarea label="Mô tả" placeholder="Mô tả chi tiết hạng phòng…" value={form.description} onChange={handleFieldChange('description')} error={errors.description} />
        </div>
      </form>
    </Modal>
  );
}
