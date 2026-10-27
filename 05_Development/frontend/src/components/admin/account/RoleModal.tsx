import { useState } from 'react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';
import { Select } from '@/components/common/Field';
import { getErrorMessage } from '@/services/http';
import { staffService } from '@/services/staffService';
import type { StaffResponse, StaffRoleCode } from '@/types';

interface RoleModalProps {
  staff: StaffResponse;
  assignableRoles: StaffRoleCode[];
  roleName: (code: string | null) => string;
  onClose: () => void;
  onSaved: () => void;
}

/** Modal đổi vai trò — mỗi tài khoản đúng 1 vai trò (BR-BIZ-05), vai trò cũ bị thay hoàn toàn. */
export default function RoleModal({ staff, assignableRoles, roleName, onClose, onSaved }: RoleModalProps) {
  const [roleCode, setRoleCode] = useState<StaffRoleCode>(
    () => assignableRoles.find((assignable) => assignable === staff.role) ?? assignableRoles[0],
  );
  const [saving, setSaving] = useState(false);

  const save = async () => {
    setSaving(true);
    try {
      await staffService.changeRole(staff.id, roleCode);
      onSaved();
    } catch (apiError) {
      toast.error(getErrorMessage(apiError));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      size="sm"
      title="Đổi vai trò"
      subtitle={`${staff.fullName} · hiện tại: ${roleName(staff.role)}`}
      onClose={onClose}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button onClick={save} loading={saving} disabled={roleCode === staff.role}>
            Lưu vai trò
          </Button>
        </>
      }
    >
      <Select label="Vai trò mới" value={roleCode} onChange={(event) => setRoleCode(event.target.value as StaffRoleCode)}>
        {assignableRoles.map((assignable) => (
          <option key={assignable} value={assignable}>
            {roleName(assignable)} ({assignable})
          </option>
        ))}
      </Select>
      <p className="mt-3 text-xs text-ink-400">
        Mỗi tài khoản chỉ có đúng 1 vai trò — vai trò cũ sẽ được thay thế hoàn toàn.
      </p>
    </Modal>
  );
}
