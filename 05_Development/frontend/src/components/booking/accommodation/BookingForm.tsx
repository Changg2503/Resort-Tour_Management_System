/* eslint-disable react-hooks/purity */
import React, { useState } from 'react';
import { ShieldCheck } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import { useAuth } from '../../../context/useAuth';
import { datPhongFormSchema, type DatPhongFormData } from '../../../validations/datPhongValidation';
import type { DatPhongCreateRequest, HangPhongResponse } from '../../../types';
import LegalLink from '@/components/common/LegalLink';
import PATH from '@/configs/path';

interface BookingFormProps {
  hangPhong: HangPhongResponse;
  initialValues?: DatPhongFormData;
  onSubmit: (formData: DatPhongFormData, payload: DatPhongCreateRequest) => void;
  onCancel: () => void;
}

export default function BookingForm({ hangPhong, initialValues, onSubmit, onCancel }: BookingFormProps) {
  const { user } = useAuth();
  const todayStr = new Date().toISOString().split('T')[0];
  const tomorrowStr = new Date(Date.now() + 86400000).toISOString().split('T')[0];

  // initialValues chỉ được đọc 1 lần lúc mount để khôi phục dữ liệu khi user bấm "Quay lại" từ bước sau
  const [formData, setFormData] = useState<DatPhongFormData>(
    () =>
      initialValues ?? {
        contactName: user?.fullName ?? '',
        contactPhone: user?.phone ?? '',
        contactEmail: user?.email ?? '',
        confirmEmail: user?.email ?? '',
        idNumber: '',
        checkInDate: todayStr,
        checkOutDate: tomorrowStr,
        numAdults: '1',
        numChildren: '0',
        specialRequest: '',
        consentAccepted: false,
      }
  );

  const [fieldErrors, setFieldErrors] = useState<Partial<Record<keyof DatPhongFormData, string>>>({});

  // BR-LEGAL-02 (review W1-M6): chỉ khách đã đăng nhập (GUEST) mới được nhập CCCD khi đặt online —
  // consent cần gắn với tài khoản (timestamp + IP). Khách vãng lai / nhân viên: xuất trình tại quầy khi nhận phòng.
  const { isAuthenticated, hasRole } = useAuth();
  const canEnterIdNumber = isAuthenticated && hasRole('GUEST');

  const handleChange = (field: keyof DatPhongFormData) => (
    e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>
  ) => {
    const val = e.target.type === 'checkbox' ? (e.target as HTMLInputElement).checked : e.target.value;
    setFormData((prev) => ({ ...prev, [field]: val }));
    // Clear error when user types
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setFieldErrors({});

    // Validate bằng Zod Schema ở Frontend
    const validationResult = datPhongFormSchema.safeParse(formData);
    if (!validationResult.success) {
      const errors: Partial<Record<keyof DatPhongFormData, string>> = {};
      validationResult.error.issues.forEach((issue) => {
        const pathKey = issue.path[0] as keyof DatPhongFormData;
        if (pathKey) {
          errors[pathKey] = issue.message;
        }
      });
      setFieldErrors(errors);
      return;
    }

    const validData = validationResult.data;

    const payload: DatPhongCreateRequest = {
      hangPhongId: hangPhong.id,
      contactName: validData.contactName,
      contactEmail: validData.contactEmail,
      contactPhone: validData.contactPhone,
      idNumber: canEnterIdNumber && validData.idNumber ? validData.idNumber : undefined,
      checkInDate: validData.checkInDate,
      checkOutDate: validData.checkOutDate,
      numAdults: parseInt(validData.numAdults, 10),
      numChildren: parseInt(validData.numChildren, 10),
      specialRequest: validData.specialRequest || '',
      consentAccepted: validData.consentAccepted,
    };

    onSubmit(formData, payload);
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-4 mt-3">
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Input
          label="Họ và tên *"
          placeholder="Ví dụ: Nguyễn Văn A"
          value={formData.contactName}
          onChange={handleChange('contactName')}
          error={fieldErrors.contactName}
        />
        <Input
          label="Số điện thoại liên hệ *"
          placeholder="0912345678"
          value={formData.contactPhone}
          onChange={handleChange('contactPhone')}
          error={fieldErrors.contactPhone}
        />
      </div>

      {/* Email + mã đơn dùng để tra cứu đơn (PAY-10) — kể cả khi không có tài khoản. Gửi email xác nhận: tích hợp sau */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Input
          label="Email liên hệ *"
          type="email"
          autoComplete="email"
          placeholder="example@gmail.com"
          value={formData.contactEmail}
          onChange={handleChange('contactEmail')}
          error={fieldErrors.contactEmail}
        />
        <Input
          label="Nhập lại email *"
          type="email"
          autoComplete="off"
          placeholder="example@gmail.com"
          value={formData.confirmEmail}
          onChange={handleChange('confirmEmail')}
          error={fieldErrors.confirmEmail}
        />
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Input
          label="Ngày nhận phòng (Check-in) *"
          type="date"
          min={todayStr}
          value={formData.checkInDate}
          onChange={handleChange('checkInDate')}
          error={fieldErrors.checkInDate}
        />
        <Input
          label="Ngày trả phòng (Check-out) *"
          type="date"
          min={formData.checkInDate || todayStr}
          value={formData.checkOutDate}
          onChange={handleChange('checkOutDate')}
          error={fieldErrors.checkOutDate}
        />
      </div>

      {/* Input Số lượng dạng Text, validate chỉ được nhập số */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Input
          label="Số người lớn *"
          type="text"
          placeholder="1"
          value={formData.numAdults}
          onChange={handleChange('numAdults')}
          error={fieldErrors.numAdults}
        />
        <Input
          label="Số trẻ em *"
          type="text"
          placeholder="0"
          value={formData.numChildren}
          onChange={handleChange('numChildren')}
          error={fieldErrors.numChildren}
        />
      </div>

      {/* Điều khoản Bảo vệ dữ liệu cá nhân theo Nghị định 356/2025 */}
      <div className="rounded-xl border border-cream-300 bg-cream-50 p-3.5 text-xs">
        <div className="flex items-center gap-2.5">
          <ShieldCheck size={20} className="shrink-0 mt-0.5" />
          <div>
            <label className="flex items-center gap-2 font-medium cursor-pointer">
              <input
                type="checkbox"
                checked={formData.consentAccepted}
                onChange={handleChange('consentAccepted')}
                className='border-cream-300'
              />
              <span>
                Tôi đã đọc và đồng ý <LegalLink to={PATH.TERMS_OF_USE}>Điều khoản chung</LegalLink> & <LegalLink to={PATH.PRIVACY_POLICY}>Chính sách bảo mật thông tin</LegalLink>.
              </span>
            </label>
            {fieldErrors.consentAccepted && (
              <p className="mt-1 text-xs font-semibold text-red-600">{fieldErrors.consentAccepted}</p>
            )}
          </div>
        </div>
      </div>

      <div className="pt-2 flex justify-between items-center">
        <div>
          <span className="text-xs text-gray-500 block">Giá phòng 1 đêm:</span>
          <span className="text-lg font-bold text-emerald-700">
            {new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(hangPhong.basePrice)}
          </span>
        </div>
        <div className="flex gap-3">
          <Button type="button" variant="outline" onClick={onCancel}>
            Hủy
          </Button>
          <Button type="submit">
            Tiếp tục
          </Button>
        </div>
      </div>
    </form>
  );
}
