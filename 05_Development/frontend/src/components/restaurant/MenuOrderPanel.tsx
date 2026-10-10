import { useEffect, useMemo, useState } from 'react';
import { Alert, EmptyState, Loading } from '@/components/common/Feedback';
import Pagination from '@/components/common/Pagination';
import { formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import { useAuth } from '../../context/useAuth';
import type { DonMonResponse, MonAnResponse, NhomMonAnResponse, OrderType, RestaurantCartItem } from '../../types';
import FloatingCart from './FloatingCart';
import MenuItemCard from './MenuItemCard';

type Props = {
  mode: Extract<OrderType, 'ROOM_SERVICE' | 'DINE_IN'>;
  banAnId?: string;
  datBanId?: string;
  tableLabel?: string;
};

const PAGE_SIZE = 9;

export default function MenuOrderPanel({ mode, banAnId, datBanId, tableLabel }: Props) {
  const { isAuthenticated } = useAuth();
  const [categories, setCategories] = useState<NhomMonAnResponse[]>([]);
  const [items, setItems] = useState<MonAnResponse[]>([]);
  const [selectedCategory, setSelectedCategory] = useState('');
  const [page, setPage] = useState(0);
  const [totalItems, setTotalItems] = useState(0);
  const [cart, setCart] = useState<RestaurantCartItem[]>([]);
  const [cartOpen, setCartOpen] = useState(false);
  const [note, setNote] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState<DonMonResponse | null>(null);

  useEffect(() => {
    let mounted = true;
    restaurantService
      .listCategories()
      .then((data) => mounted && setCategories(data))
      .catch((err) => mounted && setError(getErrorMessage(err)));
    return () => {
      mounted = false;
    };
  }, []);

  useEffect(() => {
    let mounted = true;
    restaurantService
      .listMenuItems(selectedCategory || undefined, page)
      .then((data) => {
        if (!mounted) return;
        // Backend cũ trả array; backend mới trả Spring Page với 9 món/trang.
        if (Array.isArray(data)) {
          setItems(data.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE));
          setTotalItems(data.length);
          return;
        }
        setItems(data.content);
        setTotalItems(data.totalElements);
      })
      .catch((err) => mounted && setError(getErrorMessage(err)))
      .finally(() => mounted && setLoading(false));
    return () => {
      mounted = false;
    };
  }, [selectedCategory, page]);
  const total = useMemo(
    () => cart.reduce((sum, row) => sum + row.item.price * row.quantity, 0),
    [cart]
  );

  const selectCategory = (categoryId: string) => {
    setSelectedCategory(categoryId);
    setPage(0);
  };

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
    if (mode === 'DINE_IN' && (!banAnId || !datBanId)) {
      setError('Ăn tại bàn cần chọn bàn đang phục vụ.');
      return;
    }

    setSubmitting(true);
    try {
      const result = await restaurantService.placeOrder({
        orderType: mode,
        banAnId: mode === 'DINE_IN' ? banAnId : undefined,
        datBanId: mode === 'DINE_IN' ? datBanId : undefined,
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
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading && items.length === 0) {
    return <Loading label="Đang tải thực đơn..." />;
  }

  return (
    <div>
      {/* Section thông báo lỗi và kết quả đặt món */}
      {error && !cartOpen && (
        <div className="mb-5">
          <Alert onClose={() => setError('')}>{error}</Alert>
        </div>
      )}
      {success && !cartOpen && (
        <div className="mb-5">
          <Alert tone="success" onClose={() => setSuccess(null)}>
            Đặt món thành công! Đơn món đã được gửi đến bếp. Mã đơn: {success.orderCode}, tổng tiền:{' '}
            {formatVnd(success.totalAmount)}.
          </Alert>
        </div>
      )}

      {/* Section bộ lọc nhóm món */}
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => selectCategory('')}
          className={`rounded-full px-4 py-2 text-xs font-bold transition ${selectedCategory === '' ? 'bg-gold-500 text-navy-900' : 'bg-white text-ink-600 ring-1 ring-cream-200 hover:text-gold-700'}`}
        >
          Tất cả
        </button>
        {categories.map((category) => (
          <button
            key={category.id}
            type="button"
            onClick={() => selectCategory(category.id)}
            className={`rounded-full px-4 py-2 text-xs font-bold transition ${selectedCategory === category.id ? 'bg-gold-500 text-navy-900' : 'bg-white text-ink-600 ring-1 ring-cream-200 hover:text-gold-700'}`}
          >
            {category.name}
          </button>
        ))}
      </div>

      {/* Section danh sách card món ăn */}
      {items?.length === 0 ? (
        <div className="mt-6">
          <EmptyState title="Chưa có món khả dụng" description="Vui lòng chọn nhóm món khác hoặc thử lại sau." />
        </div>
      ) : (
        <div className="mt-6 grid gap-5 md:grid-cols-2 xl:grid-cols-3">
          {items?.map((item) => (
            <MenuItemCard key={item.id} item={item} onAdd={addToCart} />
          ))}
        </div>
      )}

      {/* Section phân trang thực đơn */}
      <Pagination page={page} size={PAGE_SIZE} total={totalItems} onChange={setPage} />

      {/* Section giỏ món nổi góc dưới phải */}
      <FloatingCart
        open={cartOpen}
        mode={mode}
        tableLabel={tableLabel}
        banAnId={banAnId}
        cart={cart}
        note={note}
        total={total}
        submitting={submitting}
        onOpen={() => setCartOpen(true)}
        onClose={() => setCartOpen(false)}
        onNoteChange={setNote}
        onQuantityChange={updateQuantity}
        onItemNoteChange={updateItemNote}
        onSubmit={submitOrder}
        errorMessage={error}
        successMessage={success ? `Đặt món thành công! Đơn món đã được gửi đến bếp. Mã đơn: ${success.orderCode}.` : undefined}
      />
    </div>
  );
}
