import { Clock3, UtensilsCrossed } from 'lucide-react';
import type { MonAnResponse } from '../../types';
import { formatVnd } from '../../lib/format';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';

type Props = {
  item: MonAnResponse | null;
  onClose: () => void;
  onAdd: (item: MonAnResponse) => void;
};

export default function MenuItemDetailModal({ item, onClose, onAdd }: Props) {
  if (!item) return null;

  return (
    <Modal
      open
      size="md"
      title={item.name}
      subtitle={item.nhomMonAnName}
      onClose={onClose}
      footer={
        <div className="flex w-full items-center justify-between gap-4">
          <p className="text-xl font-black text-gold-700">{formatVnd(item.price)}</p>
          <Button
            onClick={() => {
              onAdd(item);
              onClose();
            }}
          >
            Thêm vào giỏ
          </Button>
        </div>
      }
    >
      {/* Section ảnh và thông tin tổng quan */}
      <div className="grid gap-5 sm:grid-cols-[220px_1fr]">
        {item.imageUrl ? (
          <img src={item.imageUrl} alt={item.name} className="aspect-square w-full rounded-xl object-cover" />
        ) : (
          <div className="grid aspect-square w-full place-items-center rounded-xl bg-navy-900 text-gold-400">
            <UtensilsCrossed size={36} />
          </div>
        )}
        <div>
          {item.prepMinutes && (
            <p className="inline-flex items-center gap-1.5 rounded-full bg-cream-100 px-3 py-1.5 text-xs font-bold text-ink-600">
              <Clock3 size={14} className="text-gold-700" /> Khoảng {item.prepMinutes} phút
            </p>
          )}
          <p className="mt-4 whitespace-pre-line text-sm leading-7 text-ink-600">{item.description}</p>
        </div>
      </div>
    </Modal>
  );
}
