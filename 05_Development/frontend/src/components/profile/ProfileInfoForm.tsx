import type { FormEvent } from 'react';
import Button from '@/components/common/Button';
import { Input } from '@/components/common/Field';
import type { MyProfileFormValues } from '@/types';

interface ProfileInfoFormProps {
  email: string;
  form: MyProfileFormValues;
  errors: Record<string, string>;
  saving: boolean;
  isDirty: boolean;
  onFieldChange: (key: keyof MyProfileFormValues, value: string) => void;
  onReset: () => void;
  onSubmit: (event: FormEvent) => void;
}

/** Form "Thông tin cá nhân": email (không sửa được), họ tên, SĐT + Hoàn tác / Lưu. */
export default function ProfileInfoForm({
  email,
  form,
  errors,
  saving,
  isDirty,
  onFieldChange,
  onReset,
  onSubmit,
}: ProfileInfoFormProps) {
  return (
    <form onSubmit={onSubmit} className="space-y-4" noValidate>
      <Input label="Email" value={email} disabled />
      <div className="grid gap-4 sm:grid-cols-2">
        <Input
          label="Họ và tên"
          value={form.fullName}
          maxLength={150}
          onChange={(event) => onFieldChange('fullName', event.target.value)}
          error={errors.fullName}
          required
        />
        <Input
          label="Số điện thoại"
          placeholder="0912345678"
          value={form.phone}
          onChange={(event) => onFieldChange('phone', event.target.value)}
          error={errors.phone}
        />
      </div>
      <div className="flex justify-end gap-2 border-t border-cream-200 pt-4">
        <Button type="button" variant="ghost" disabled={!isDirty || saving} onClick={onReset}>
          Hoàn tác
        </Button>
        <Button type="submit" loading={saving} disabled={!isDirty}>
          Lưu thay đổi
        </Button>
      </div>
    </form>
  );
}
