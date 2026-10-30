import Badge, { type BadgeTone } from '@/components/common/Badge';
import { TRANG_THAI_KHAI_BAO_LABEL } from '@/lib/residence';
import type { TrangThaiKhaiBao } from '@/types';

const TONE: Record<TrangThaiKhaiBao, BadgeTone> = {
  DA_KHAI_BAO: 'green',
  CHUA_KHAI_BAO: 'amber',
  QUA_HAN: 'red',
};

export function TrangThaiKhaiBaoBadge({ trangThai }: { trangThai: TrangThaiKhaiBao }) {
  return <Badge tone={TONE[trangThai]}>{TRANG_THAI_KHAI_BAO_LABEL[trangThai]}</Badge>;
}
