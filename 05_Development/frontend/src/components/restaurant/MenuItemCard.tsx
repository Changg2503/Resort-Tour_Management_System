import { useState } from 'react';
import { ArrowUpRight, Clock3, Info, UtensilsCrossed } from 'lucide-react';
import type { MonAnResponse } from '../../types';
import { formatVnd } from '../../lib/format';
import Button from '@/components/common/Button';
import MenuItemDetailModal from './MenuItemDetailModal';

type Props = {
  item: MonAnResponse;
  onAdd: (item: MonAnResponse) => void;
};

export default function MenuItemCard({ item, onAdd }: Props) {
  const [detailOpen, setDetailOpen] = useState(false);

  return (
    <>
      <article
        tabIndex={0}
        className="group flex min-h-72 flex-col overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200 transition duration-300 hover:-translate-y-1 hover:shadow-xl hover:ring-gold-400 focus-visible:-translate-y-1 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-gold-500 focus-visible:ring-gold-400"
        aria-label={`${item.name}, ${formatVnd(item.price)}`}
      >
        {/* Section ảnh đại diện món ăn */}
        <button type="button" onClick={() => setDetailOpen(true)} className="relative block h-40 w-full cursor-pointer overflow-hidden text-left">
          {item.imageUrl ? (
            <img src={item.imageUrl} alt={item.name} className="h-full w-full object-cover transition duration-500 group-hover:scale-105" loading="lazy" />
          ) : (
            <span className="grid h-full place-items-center bg-navy-900 text-sm font-bold text-gold-400">
              <UtensilsCrossed size={34} />
              <span className="sr-only">{item.nhomMonAnName}</span>
            </span>
          )}
          <span className="absolute inset-0 flex items-end bg-linear-to-t from-navy-950/55 via-transparent to-transparent p-3 opacity-0 transition group-hover:opacity-100 group-focus-within:opacity-100">
            <span className="ml-auto inline-flex items-center gap-1 rounded-full bg-white/95 px-3 py-1.5 text-xs font-bold text-navy-900 shadow">
              Xem chi tiết <ArrowUpRight size={13} />
            </span>
          </span>
        </button>

        <div className="flex flex-1 flex-col gap-3 p-5">
          {/* Section tên, nhóm và mô tả tóm tắt */}
          <div>
            <p className="text-[11px] font-bold uppercase tracking-wide text-gold-700">{item.nhomMonAnName}</p>
            <h3 className="mt-1 text-lg font-extrabold text-navy-900">{item.name}</h3>
            {item.description && <p className="mt-2 line-clamp-2 text-sm leading-6 text-ink-500">{item.description}</p>}
            <div className="mt-3 max-h-0 overflow-hidden border-t border-cream-200 opacity-0 transition-all duration-300 group-hover:max-h-40 group-hover:pt-3 group-hover:opacity-100 group-focus-within:max-h-40 group-focus-within:pt-3 group-focus-within:opacity-100 group-focus:max-h-40 group-focus:pt-3 group-focus:opacity-100">
              <div className="flex flex-wrap gap-2">
                {item.prepMinutes ? (
                  <span className="inline-flex items-center gap-1.5 bg-cream-100 px-2.5 py-1 text-xs font-bold text-ink-600">
                    <Clock3 size={13} className="text-gold-700" /> Khoảng {item.prepMinutes} phút
                  </span>
                ) : null}
                <span className="inline-flex items-center gap-1.5 bg-cream-100 px-2.5 py-1 text-xs font-bold text-ink-600">
                  <Info size={13} className="text-gold-700" /> {item.isAvailable ? 'Đang phục vụ' : 'Tạm hết'}
                </span>
              </div>
              {item.description ? (
                <p className="mt-2 line-clamp-3 text-xs leading-5 text-ink-600">{item.description}</p>
              ) : (
                <p className="mt-2 text-xs leading-5 text-ink-500">Món ăn được chuẩn bị theo tiêu chuẩn phục vụ của nhà hàng.</p>
              )}
            </div>
            <button type="button" onClick={() => setDetailOpen(true)} className="mt-2 cursor-pointer text-xs font-bold text-gold-700 hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-gold-500">
              Xem chi tiết
            </button>
          </div>

          {/* Section giá và thao tác thêm giỏ */}
          <div className="mt-auto flex items-center justify-between gap-3">
            <p className="text-xl font-black text-gold-700">{formatVnd(item.price)}</p>
            <Button size="sm" onClick={() => onAdd(item)}>Thêm món</Button>
          </div>
        </div>
      </article>

      <MenuItemDetailModal item={detailOpen ? item : null} onClose={() => setDetailOpen(false)} onAdd={onAdd} />
    </>
  );
}
