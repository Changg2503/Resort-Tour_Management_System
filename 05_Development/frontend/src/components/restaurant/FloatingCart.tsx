import { useState } from 'react';
import { MessageSquareText, Minus, Plus, ShoppingCart, Trash2, X } from 'lucide-react';
import Button from '@/components/common/Button';
import { Alert } from '@/components/common/Feedback';
import { Input } from '@/components/common/Field';
import { formatVnd } from '../../lib/format';
import type { OrderType, RestaurantCartItem } from '../../types';

type Props = {
  open: boolean;
  mode: Extract<OrderType, 'ROOM_SERVICE' | 'DINE_IN'>;
  tableLabel?: string;
  roomServiceLabel?: string;
  banAnId?: string;
  cart: RestaurantCartItem[];
  note: string;
  total: number;
  submitting: boolean;
  onOpen: () => void;
  onClose: () => void;
  onNoteChange: (value: string) => void;
  onQuantityChange: (id: string, quantity: number) => void;
  onItemNoteChange: (id: string, note: string) => void;
  onSubmit: () => void;
  errorMessage?: string;
  successMessage?: string;
};

export default function FloatingCart({
  open,
  mode,
  tableLabel,
  roomServiceLabel,
  banAnId,
  cart,
  note,
  total,
  submitting,
  onOpen,
  onClose,
  onNoteChange,
  onQuantityChange,
  onItemNoteChange,
  onSubmit,
  errorMessage,
  successMessage,
}: Props) {
  const [noteItemId, setNoteItemId] = useState<string | null>(null);
  const [orderNoteOpen, setOrderNoteOpen] = useState(false);
  const itemCount = cart.reduce((sum, row) => sum + row.quantity, 0);

  return (
    <>
      {/* Nút giỏ hàng cố định góc dưới phải */}
      {!open && (
        <button
          type="button"
          onClick={onOpen}
          aria-label={`Giỏ hàng có ${itemCount} sản phẩm`}
          className="fixed right-4 bottom-[max(1.25rem,env(safe-area-inset-bottom))] z-60 grid size-14 cursor-pointer place-items-center bg-navy-900 text-gold-400 shadow-xl transition hover:-translate-y-1 hover:bg-navy-800 sm:right-6"
        >
          <ShoppingCart size={25} />
          {itemCount > 0 && (
            <span className="absolute -top-1 -right-1 grid h-6 min-w-6 place-items-center bg-gold-500 px-1 text-xs font-black text-navy-900">
              {itemCount > 99 ? '99+' : itemCount}
            </span>
          )}
        </button>
      )}

      {/* Overlay - nền*/}
      {open && <button type="button" aria-label="Đóng giỏ hàng" className="fixed inset-0 z-50 cursor-default bg-navy-950/35 backdrop-blur-[1px]" onClick={onClose} />}

      {/* Giỏ hàng: bottom sheet trên mobile, popup bên phải trên desktop */}
      {open && (
        <aside className="fixed inset-x-0 bottom-0 z-60 flex max-h-[88dvh] flex-col overflow-hidden bg-white text-navy-900 shadow-2xl ring-1 ring-cream-300 sm:inset-x-auto sm:right-6 sm:bottom-24 sm:max-h-[min(72vh,620px)] sm:w-105 sm:rounded-2xl">
          <div className="mx-auto mt-2 h-1 w-10 bg-cream-300 sm:hidden" aria-hidden="true" />

          {/* Tiêu đề và ngữ cảnh đơn hàng */}
          <div className="flex items-center justify-between border-b border-cream-200 px-4 py-3 sm:px-5">
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <h3 className="text-lg font-black">Giỏ hàng</h3>
                <span className="rounded-full bg-gold-500/15 px-2 py-0.5 text-[11px] font-bold text-gold-700">{itemCount} sản phẩm</span>
              </div>
              <p className="mt-0.5 truncate text-xs text-ink-400">
                {mode === 'ROOM_SERVICE' ? roomServiceLabel ?? 'Dịch vụ tại phòng · áp dụng cho lượt lưu trú hiện tại' : `Dùng tại ${tableLabel ?? banAnId ?? 'bàn đã chọn'}`}
              </p>
            </div>
            <button type="button" aria-label="Đóng" onClick={onClose} className="rounded-lg p-2 text-ink-400 hover:bg-cream-100 hover:text-navy-900">
              <X size={20} />
            </button>
          </div>

          {/* Danh sách món dạng compact */}
          <div className="min-h-0 flex-1 divide-y divide-cream-200 overflow-y-auto overscroll-contain px-4 sm:px-5">
            {cart.length === 0 ? (
              <div className="py-10 text-center">
                <ShoppingCart className="mx-auto text-cream-400" size={34} />
                <p className="mt-3 text-sm font-semibold text-ink-500">Giỏ hàng đang trống</p>
              </div>
            ) : (
              cart.map((row) => (
                <div key={row.item.id} className="py-3">
                  <div className="flex items-center gap-3">
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-bold">{row.item.name}</p>
                      <p className="mt-0.5 text-xs font-semibold text-gold-700">{formatVnd(row.item.price * row.quantity)}</p>
                    </div>

                    {/* Bộ điều chỉnh số lượng nhỏ gọn */}
                    <div className="flex shrink-0 items-center rounded-lg border border-cream-300 bg-cream-50">
                      <button type="button" aria-label={`Giảm ${row.item.name}`} onClick={() => onQuantityChange(row.item.id, row.quantity - 1)} className="grid h-8 w-8 place-items-center text-ink-500 hover:text-navy-900">
                        <Minus size={14} />
                      </button>
                      <span className="min-w-7 text-center text-xs font-black">{row.quantity}</span>
                      <button type="button" aria-label={`Tăng ${row.item.name}`} onClick={() => onQuantityChange(row.item.id, row.quantity + 1)} className="grid h-8 w-8 place-items-center text-ink-500 hover:text-navy-900">
                        <Plus size={14} />
                      </button>
                    </div>
                    <button type="button" aria-label={`Xóa ${row.item.name}`} onClick={() => onQuantityChange(row.item.id, 0)} className="grid h-8 w-8 shrink-0 place-items-center rounded-lg text-ink-400 hover:bg-red-50 hover:text-red-600">
                      <Trash2 size={15} />
                    </button>
                  </div>

                  {/* Ghi chú món chỉ mở khi người dùng cần */}
                  <button type="button" onClick={() => setNoteItemId((id) => (id === row.item.id ? null : row.item.id))} className="mt-1.5 inline-flex items-center gap-1 text-[11px] font-bold text-ink-400 hover:text-gold-700">
                    <MessageSquareText size={12} /> {row.note ? 'Sửa ghi chú' : 'Thêm ghi chú'}
                  </button>
                  {noteItemId === row.item.id && (
                    <Input autoFocus className="mt-2 py-2 text-xs" placeholder="Ví dụ: ít cay, không đậu phộng..." value={row.note} onChange={(event) => onItemNoteChange(row.item.id, event.target.value)} />
                  )}
                </div>
              ))
            )}
          </div>

          {/* Tổng tiền, ghi chú tùy chọn và xác nhận */}
          <div className="border-t border-cream-200 bg-cream-50 px-4 py-3 sm:px-5">
            {errorMessage && <div className="mb-3"><Alert>{errorMessage}</Alert></div>}
            {successMessage && <div className="mb-3"><Alert tone="success">{successMessage}</Alert></div>}
            <button type="button" onClick={() => setOrderNoteOpen((value) => !value)} className="inline-flex items-center gap-1.5 text-xs font-bold text-ink-500 hover:text-gold-700">
              <MessageSquareText size={14} /> {note ? 'Sửa ghi chú đơn' : 'Thêm ghi chú cho đơn'}
            </button>
            {orderNoteOpen && (
              <Input autoFocus className="mt-2 py-2 text-xs" placeholder="Ghi chú chung cho nhà hàng..." value={note} onChange={(event) => onNoteChange(event.target.value)} />
            )}
            <div className="mt-3 flex items-center justify-between gap-4">
              <div>
                <p className="text-[11px] font-semibold uppercase tracking-wide text-ink-400">Tổng thanh toán</p>
                <p className="text-xl font-black text-gold-700">{formatVnd(total)}</p>
              </div>
              <Button loading={submitting} disabled={cart.length === 0} onClick={onSubmit}>Đặt món</Button>
            </div>
          </div>
        </aside>
      )}
    </>
  );
}
