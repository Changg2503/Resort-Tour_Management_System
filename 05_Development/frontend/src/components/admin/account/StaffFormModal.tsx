import { useState, type ChangeEvent, type FormEvent } from 'react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';
import { Input, Select } from '@/components/common/Field';
import { getErrorMessage, getFieldErrors } from '@/services/http';
import { staffService } from '@/services/staffService';
import type { StaffFormValues, StaffResponse, StaffRoleCode } from '@/types';
import { validateStaffForm } from '@/validations/staff.validation';

interface StaffFormModalProps {
  /** null = tạo mới */
  editing: StaffResponse | null;
  assignableRoles: StaffRoleCode[];
  roleName: (code: string | null) => string;
  onClose: () => void;
  onCreated: (account: StaffResponse) => void;
  onUpdated: () => void;
}

/** Modal tạo tài khoản nhân viên (mật khẩu tạm gửi qua email) / sửa họ tên + SĐT. */
export default function StaffFormModal({
  editing,
  assignableRoles,
  roleName,
  onClose,
  onCreated,
  onUpdated,
}: StaffFormModalProps) {
  const [form, setForm] = useState<StaffFormValues>({
    fullName: editing?.fullName ?? '',
    email: editing?.email ?? '',
    phone: editing?.phone ?? '',
    roleCode: assignableRoles[0] ?? 'RECEPTIONIST',
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const setField =
    (key: keyof StaffFormValues) => (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
      setForm((current) => ({ ...current, [key]: event.target.value }));
      setErrors((current) => ({ ...current, [key]: '' }));
    };

  const submit = async (event?: FormEvent) => {
    event?.preventDefault();
    const nextErrors = validateStaffForm(form, !!editing);
    if (Object.keys(nextErrors).length) {
      setErrors(nextErrors);
      return;
    }
    const fullName = form.fullName.trim();
    const phone = form.phone.trim();
    setSaving(true);
    try {
      if (editing) {
        await staffService.update(editing.id, { fullName, phone });
        onUpdated();
      } else {
        const email = form.email.trim().toLowerCase();
        onCreated(await staffService.create({ fullName, email, phone, roleCode: form.roleCode }));
      }
    } catch (apiError) {
      const fieldErrors = getFieldErrors(apiError);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(apiError));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      title={editing ? 'Sửa thông tin nhân viên' : 'Tạo tài khoản nhân viên'}
      subtitle={
        editing
          ? editing.email
          : 'Mật khẩu tạm 12 ký tự được tạo ngẫu nhiên và gửi qua email; nhân viên phải đổi ở lần đăng nhập đầu.'
      }
      onClose={onClose}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button onClick={() => submit()} loading={saving}>
            {editing ? 'Lưu thay đổi' : 'Tạo tài khoản'}
          </Button>
        </>
      }
    >
      <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
        <div className="sm:col-span-2">
          <Input
            label="Họ và tên"
            value={form.fullName}
            maxLength={150}
            onChange={setField('fullName')}
            error={errors.fullName}
            required
          />
        </div>
        <Input
          label="Email"
          type="email"
          value={form.email}
          onChange={setField('email')}
          error={errors.email}
          disabled={!!editing}
          required={!editing}
        />
        <Input
          label="Số điện thoại"
          placeholder="0912345678"
          value={form.phone}
          onChange={setField('phone')}
          error={errors.phone}
        />
        {!editing && (
          <div className="sm:col-span-2">
            <Select label="Vai trò" value={form.roleCode} onChange={setField('roleCode')} error={errors.roleCode} required>
              {assignableRoles.map((roleCode) => (
                <option key={roleCode} value={roleCode}>
                  {roleName(roleCode)} ({roleCode})
                </option>
              ))}
            </Select>
          </div>
        )}
        {/* nút submit ẩn để Enter gửi form */}
        <button type="submit" className="hidden" />
      </form>
    </Modal>
  );
}
