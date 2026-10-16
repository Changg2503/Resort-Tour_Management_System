import { useState } from 'react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import { Select, Textarea } from '@/components/common/Field';
import { phongService } from '../../../services/phongService';
import { getErrorMessage } from '../../../services/http';
import { HOUSEKEEPING_LABEL, SERVICE_LABEL } from '@/constants/roomStatus.constants';
import { HOUSEKEEPING_STATUS, SERVICE_STATUS } from '../../../types';
import type { HousekeepingStatus, PhongResponse, ServiceStatus } from '../../../types';

interface Props {
  open: boolean;
  phong: PhongResponse | null;
  onClose: () => void;
  onSaved: (msg: string) => void;
}

/**
 * PATCH /api/phong/{id}/trang-thai
 * occupancyStatus KHÔNG đổi ở đây — backend chỉ đổi qua check-in / check-out.
 * Parent gắn key theo phòng -> mỗi lần mở là mount mới, state khởi tạo thẳng từ props (không reset trong effect).
 */
export default function PhongStatusModal({ open, phong, onClose, onSaved }: Props) {
  const [housekeeping, setHousekeeping] = useState<HousekeepingStatus>(phong?.housekeepingStatus ?? 'CLEAN');
  const [service, setService] = useState<ServiceStatus>(phong?.serviceStatus ?? 'IN_SERVICE');
  const [note, setNote] = useState(phong?.note ?? '');
  const [saving, setSaving] = useState(false);

  const submit = async () => {
    if (!phong) return;
    setSaving(true);
    try {
      await phongService.updateTrangThai(phong.id, {
        housekeepingStatus: housekeeping,
        serviceStatus: service,
        note: note.trim() || undefined,
      });
      onSaved(`Đã cập nhật trạng thái phòng ${phong.roomNumber}`);
      onClose();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="sm"
      title={phong ? `Trạng thái phòng ${phong.roomNumber}` : 'Trạng thái phòng'}
      subtitle="Vệ sinh / kỹ thuật"
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button onClick={submit} loading={saving}>
            Cập nhật
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <Select
          label="Trạng thái vệ sinh"
          value={housekeeping}
          onChange={(e) => setHousekeeping(e.target.value as HousekeepingStatus)}
        >
          {HOUSEKEEPING_STATUS.map((status) => (
            <option key={status} value={status}>
              {HOUSEKEEPING_LABEL[status].text}
            </option>
          ))}
        </Select>

        <Select
          label="Trạng thái vận hành"
          value={service}
          onChange={(e) => setService(e.target.value as ServiceStatus)}
        >
          {SERVICE_STATUS.map((status) => (
            <option key={status} value={status}>
              {SERVICE_LABEL[status].text}
            </option>
          ))}
        </Select>

        <Textarea label="Ghi chú" value={note} onChange={(e) => setNote(e.target.value)} />
      </div>
    </Modal>
  );
}
