import { useEffect, useMemo, useState } from 'react';
import Button from '../ui/Button';
import { Alert, EmptyState, Loading } from '../ui/Feedback';
import { Input, Textarea } from '../ui/Field';
import { formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import { useAuth } from '../../context/useAuth';
import type { DonMonResponse, MonAnResponse, NhomMonAnResponse, OrderType } from '../../types';

type CartItem = {
  item: MonAnResponse;
  quantity: number;
  note: string;
};

type Props = {
  mode: Extract<OrderType, 'ROOM_SERVICE' | 'DINE_IN'>;
  banAnId?: string;
  tableLabel?: string;
  onSuccess?: (order: DonMonResponse) => void;
};

export default function MenuOrderPanel({ mode, banAnId, tableLabel, onSuccess }: Props) {
  const { isAuthenticated } = useAuth();
  const [categories, setCategories] = useState<NhomMonAnResponse[]>([]);
  const [items, setItems] = useState<MonAnResponse[]>([]);
  const [selectedCategory, setSelectedCategory] = useState('');
  const [cart, setCart] = useState<CartItem[]>([]);
  const [note, setNote] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState<DonMonResponse | null>(null);

  useEffect(() => {
    let mounted = true;
    Promise.all([restaurantService.listCategories(), restaurantService.listMenuItems()])
      .then(([categoryData, itemData]) => {
        if (!mounted) return;
        setCategories(categoryData);
        setItems(itemData);
      })
      .catch((err) => mounted && setError(getErrorMessage(err)))
      .finally(() => mounted && setLoading(false));
    return () => {
      mounted = false;
    };
  }, []);

  useEffect(() => {
    let mounted = true;
    restaurantService
      .listMenuItems(selectedCategory || undefined)
      .then((data) => mounted && setItems(data))
      .catch((err) => mounted && setError(getErrorMessage(err)));
    return () => {
      mounted = false;
    };
  }, [selectedCategory]);

  const total = useMemo(
    () => cart.reduce((sum, row) => sum + row.item.price * row.quantity, 0),
    [cart]
  );

  const addToCart = (item: MonAnResponse) => {
    setSuccess(null);
    setCart((current) => {
      const existing = current.find((row) => row.item.id === item.id);
      if (existing) {
        return current.map((row) =>
          row.item.id === item.id ? { ...row, quantity: row.quantity + 1 } : row
        );
      }
      return [...current, { item, quantity: 1, note: '' }];
    });
  };

  const updateQuantity = (id: string, nextQuantity: number) => {
    setCart((current) =>
      current
        .map((row) => (row.item.id === id ? { ...row, quantity: Math.max(0, nextQuantity) } : row))
        .filter((row) => row.quantity > 0)
    );
  };

  const updateItemNote = (id: string, nextNote: string) => {
    setCart((current) =>
      current.map((row) => (row.item.id === id ? { ...row, note: nextNote } : row))
    );
  };

  const submitOrder = async () => {
    setError('');
    setSuccess(null);

    if (!isAuthenticated) {
      setError('Vui lòng đăng nhập để đặt món.');
      return;
    }
    if (cart.length === 0) {
      setError('Vui lòng chọn ít nhất một món.');
      return;
    }
    if (mode === 'DINE_IN' && !banAnId) {
      setError('Ăn tại bàn cần chọn bàn đang phục vụ.');
      return;
    }

    setSubmitting(true);
    try {
      const result = await restaurantService.placeOrder({
        orderType: mode,
        banAnId: mode === 'DINE_IN' ? banAnId : undefined,
        chargeToRoom: mode === 'ROOM_SERVICE',
        note: note.trim() || undefined,
        items: cart.map((row) => ({
          monAnId: row.item.id,
          quantity: row.quantity,
          note: row.note.trim() || undefined,
        })),
      });
      setSuccess(result);
      setCart([]);
      setNote('');
      onSuccess?.(result);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return <Loading label="Đang tải thực đơn..." />;
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
      <div>
        {error && (
          <div className="mb-5">
            <Alert onClose={() => setError('')}>{error}</Alert>
          </div>
        )}
        {success && (
          <div className="mb-5">
            <Alert tone="success" onClose={() => setSuccess(null)}>
              Đặt món thành công! Mã đơn: {success.orderCode}, trạng thái: {success.status}, tổng tiền:{' '}
              {formatVnd(success.totalAmount)}.
            </Alert>
          </div>
        )}

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => setSelectedCategory('')}
            className={`rounded-full px-4 py-2 text-xs font-bold transition ${
              selectedCategory === ''
                ? 'bg-gold-500 text-navy-900'
                : 'bg-white text-ink-600 ring-1 ring-cream-200 hover:text-gold-700'
            }`}
          >
            Tất cả
          </button>
          {categories.map((category) => (
            <button
              key={category.id}
              type="button"
              onClick={() => setSelectedCategory(category.id)}
              className={`rounded-full px-4 py-2 text-xs font-bold transition ${
                selectedCategory === category.id
                  ? 'bg-gold-500 text-navy-900'
                  : 'bg-white text-ink-600 ring-1 ring-cream-200 hover:text-gold-700'
              }`}
            >
              {category.name}
            </button>
          ))}
        </div>

        {items.length === 0 ? (
          <div className="mt-6">
            <EmptyState title="Chưa có món khả dụng" description="Vui lòng chọn nhóm món khác hoặc thử lại sau." />
          </div>
        ) : (
          <div className="mt-6 grid gap-5 md:grid-cols-2">
            {items.map((item) => (
              <article
                key={item.id}
                className="group flex min-h-[220px] flex-col overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200 transition hover:-translate-y-1 hover:shadow-xl hover:ring-gold-400"
              >
                {item.imageUrl ? (
                  <img src={item.imageUrl} alt={item.name} className="h-32 w-full object-cover transition duration-500 group-hover:scale-105" />
                ) : (
                  <div className="grid h-32 place-items-center bg-navy-900 text-sm font-bold text-gold-400">
                    {item.nhomMonAnName}
                  </div>
                )}
                <div className="flex flex-1 flex-col gap-3 p-5">
                  <div>
                    <p className="text-[11px] font-bold uppercase tracking-wide text-gold-700">{item.nhomMonAnName}</p>
                    <h3 className="mt-1 text-lg font-extrabold text-navy-900">{item.name}</h3>
                    {item.description && <p className="mt-1 text-sm text-ink-400">{item.description}</p>}
                  </div>
                  <div className="mt-auto flex items-center justify-between gap-3">
                    <p className="text-xl font-black text-gold-700">{formatVnd(item.price)}</p>
                    <Button size="sm" onClick={() => addToCart(item)}>
                      Thêm món
                    </Button>
                  </div>
                </div>
              </article>
            ))}
          </div>
        )}
      </div>

      <aside className="h-fit rounded-2xl bg-white p-5 text-navy-900 shadow-soft ring-1 ring-cream-200 lg:sticky lg:top-24">
        <div className="flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-bold uppercase tracking-wider text-gold-700">
              {mode === 'ROOM_SERVICE' ? 'Dịch vụ phòng' : 'Ăn tại bàn'}
            </p>
            <h3 className="text-xl font-black">Giỏ món</h3>
          </div>
          <span className="rounded-full bg-navy-900 px-3 py-1 text-xs font-bold text-gold-400">{cart.length} món</span>
        </div>

        <div className="mt-5 space-y-4">
          {cart.length === 0 ? (
            <p className="rounded-xl bg-cream-100 p-4 text-sm text-ink-500">Chọn món từ thực đơn để bắt đầu.</p>
          ) : (
            cart.map((row) => (
              <div key={row.item.id} className="rounded-xl border border-cream-300 p-3">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="font-bold">{row.item.name}</p>
                    <p className="text-xs text-ink-500">{formatVnd(row.item.price)}</p>
                  </div>
                  <button type="button" className="text-xs font-bold text-red-600 cursor-pointer" onClick={() => updateQuantity(row.item.id, 0)}>
                    Xóa
                  </button>
                </div>
                <div className="mt-3 flex items-center gap-2">
                  <Button size="sm" variant="ghost" onClick={() => updateQuantity(row.item.id, row.quantity - 1)}>
                    -
                  </Button>
                  <span className="grid h-9 w-11 place-items-center rounded-lg bg-cream-100 text-sm font-black">{row.quantity}</span>
                  <Button size="sm" variant="ghost" onClick={() => updateQuantity(row.item.id, row.quantity + 1)}>
                    +
                  </Button>
                </div>
                <Input
                  className="mt-3"
                  placeholder="Ghi chú món: dị ứng, ít cay..."
                  value={row.note}
                  onChange={(event) => updateItemNote(row.item.id, event.target.value)}
                />
              </div>
            ))
          )}
        </div>

        <div className="mt-5 space-y-4 border-t border-cream-300 pt-5">
          <p className="rounded-xl bg-cream-100 p-3 text-sm font-semibold text-ink-600">
            {mode === 'ROOM_SERVICE'
              ? 'Hệ thống sẽ tự động liên kết với booking đang lưu trú (CHECKED_IN) của tài khoản hiện tại.'
              : `Tạo đơn tại bàn ${tableLabel ?? banAnId ?? ''}. Bàn phải đang trong trạng thái phục vụ.`}
          </p>
          <Textarea label="Ghi chú đơn hàng" value={note} onChange={(event) => setNote(event.target.value)} />
          <div className="flex items-center justify-between text-sm">
            <span className="font-bold text-ink-600">Tổng tiền</span>
            <span className="text-xl font-black text-gold-700">{formatVnd(total)}</span>
          </div>
          <Button className="w-full" loading={submitting} disabled={cart.length === 0} onClick={submitOrder}>
            Đặt món
          </Button>
        </div>
      </aside>
    </div>
  );
}
