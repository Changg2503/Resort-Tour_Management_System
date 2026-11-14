import { useEffect, useMemo, useRef, useState } from 'react';
import { Alert, EmptyState, Loading } from '@/components/common/Feedback';
import { Input } from '@/components/common/Field';
import Pagination from '@/components/common/Pagination';
import { formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import { useAuth } from '../../context/useAuth';
import type { DonMonResponse, MonAnResponse, NhomMonAnResponse, OrderType, RestaurantCartItem, RoomServiceStayResponse } from '../../types';
import FloatingCart from './FloatingCart';
import MenuItemCard from './MenuItemCard';

type Props = {
  mode: Extract<OrderType, 'ROOM_SERVICE' | 'DINE_IN'>;
  banAnId?: string;
  datBanId?: string;
  tableLabel?: string;
  /** UC11: nhân viên tạo Room Service cho phòng thực tế đang lưu trú. */
  staffRoomService?: boolean;
  /** Phiên tại bàn đã thanh toán, chỉ áp dụng cho DINE_IN. */
  orderLocked?: boolean;
  onOrderCreated?: (order: DonMonResponse) => void;
};

const PAGE_SIZE = 9;

/** @trace UC11 - Chọn thực đơn và tạo KOT cho phục vụ phòng hoặc tại bàn. */
export default function MenuOrderPanel({
  mode,
  banAnId,
  datBanId,
  tableLabel,
  staffRoomService = false,
  orderLocked = false,
  onOrderCreated,
}: Props) {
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
  const [roomServiceStays, setRoomServiceStays] = useState<RoomServiceStayResponse[]>([]);
  const [selectedRoomId, setSelectedRoomId] = useState('');
  const [roomSearch, setRoomSearch] = useState('');
  const [roomServiceStaysLoading, setRoomServiceStaysLoading] = useState(false);
  const [roomSuggestionsOpen, setRoomSuggestionsOpen] = useState(false);
  const roomSearchRef = useRef<HTMLDivElement>(null);

  const selectedRoom = useMemo(
    () => roomServiceStays.find((stay) => stay.roomId === selectedRoomId) ?? null,
    [roomServiceStays, selectedRoomId],
  );

  const matchingRoomStays = useMemo(() => {
    const keyword = roomSearch.trim().toLowerCase();
    if (!keyword) return [];
    return roomServiceStays.filter((stay) => stay.roomNumber.toLowerCase().includes(keyword));
  }, [roomSearch, roomServiceStays]);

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

  useEffect(() => {
    if (mode !== 'ROOM_SERVICE' || !staffRoomService) return undefined;

    let mounted = true;
    const timer = window.setTimeout(() => {
      setRoomServiceStaysLoading(true);
      restaurantService.listRoomServiceStays()
        .then((stays) => {
          if (!mounted) return;
          setRoomServiceStays(stays);
        })
        .catch((err) => mounted && setError(getErrorMessage(err)))
        .finally(() => mounted && setRoomServiceStaysLoading(false));
    });
    return () => {
      mounted = false;
      window.clearTimeout(timer);
    };
  }, [mode, staffRoomService]);

  useEffect(() => {
    const closeSuggestionsWhenClickOutside = (event: MouseEvent) => {
      if (!roomSearchRef.current?.contains(event.target as Node)) {
        setRoomSuggestionsOpen(false);
      }
    };
    document.addEventListener('mousedown', closeSuggestionsWhenClickOutside);
    return () => document.removeEventListener('mousedown', closeSuggestionsWhenClickOutside);
  }, []);
  const total = useMemo(
    () => cart.reduce((sum, row) => sum + row.item.price * row.quantity, 0),
    [cart]
  );

  const selectCategory = (categoryId: string) => {
    setSelectedCategory(categoryId);
    setPage(0);
  };

  const addToCart = (item: MonAnResponse) => {
    if (orderLocked) {
      setError('Phiên bàn đã thanh toán, không thể gọi thêm món.');
      return;
    }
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

    if (orderLocked) {
      setError('Phiên bàn đã thanh toán, không thể gọi thêm món.');
      return;
    }

    if (!isAuthenticated) {
      setError('Vui lòng đăng nhập để đặt món.');
      return;
    }
    if (cart.length === 0) {
      setError('Vui lòng chọn ít nhất một món.');
      return;
    }
    if (mode === 'DINE_IN' && (!banAnId || !datBanId)) {
      setError('Đơn dùng tại nhà hàng cần chọn bàn đang phục vụ.');
      return;
    }
    if (mode === 'ROOM_SERVICE' && staffRoomService && !selectedRoom) {
      setError('Vui lòng chọn phòng đang lưu trú trước khi tạo dịch vụ tại phòng.');
      return;
    }

    setSubmitting(true);
    try {
      const result = await restaurantService.placeOrder({
        orderType: mode,
        roomId: mode === 'ROOM_SERVICE' && staffRoomService ? selectedRoom?.roomId : undefined,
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
      onOrderCreated?.(result);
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

  if (orderLocked) {
    return <Alert>Phiên bàn đã thanh toán, không thể gọi thêm món.</Alert>;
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

      {mode === 'ROOM_SERVICE' && staffRoomService && (
        <div className="mb-5 rounded-sm border border-cream-200 bg-cream-50 p-4">
          <div ref={roomSearchRef} className="relative">
            <Input
              label="Tìm phòng giao món"
              required
              value={roomSearch}
              placeholder="Nhập số phòng để tìm kiếm..."
              disabled={roomServiceStaysLoading || submitting}
              onFocus={() => setRoomSuggestionsOpen(Boolean(roomSearch.trim()) && !selectedRoom)}
              onChange={(event) => {
                setRoomSearch(event.target.value);
                setSelectedRoomId('');
                setRoomSuggestionsOpen(Boolean(event.target.value.trim()));
                setError('');
                setSuccess(null);
              }}
            />
            {roomSuggestionsOpen && roomSearch.trim() && (
              <div className="absolute z-20 mt-1 max-h-56 w-full overflow-y-auto rounded-lg border border-cream-300 bg-white p-1 shadow-soft">
                {roomServiceStaysLoading ? (
                  <p className="px-3 py-2 text-sm font-semibold text-ink-500">Đang tìm phòng đang lưu trú...</p>
                ) : matchingRoomStays.length === 0 ? (
                  <p className="px-3 py-2 text-sm font-semibold text-ink-500">Không tìm thấy phòng đang lưu trú phù hợp.</p>
                ) : (
                  matchingRoomStays.map((stay) => (
                    <button
                      key={stay.roomId}
                      type="button"
                      className="block w-full rounded-md px-3 py-2 text-left text-sm font-bold text-ink-700 transition hover:bg-cream-50 hover:text-navy-900"
                      onClick={() => {
                        setSelectedRoomId(stay.roomId);
                        setRoomSearch(stay.roomNumber);
                        setRoomSuggestionsOpen(false);
                        setError('');
                        setSuccess(null);
                      }}
                    >
                      Phòng {stay.roomNumber}
                    </button>
                  ))
                )}
              </div>
            )}
          </div>
          {selectedRoom ? (
            <div className="mt-3 rounded-sm border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-900">
              <p className="font-bold">Đã chọn giao đến phòng {selectedRoom.roomNumber}</p>
              <div className="mt-2 grid gap-x-4 gap-y-1 text-xs sm:grid-cols-2">
                <p>Người liên hệ đơn lưu trú: <span className="font-bold">{selectedRoom.contactName || '—'}</span></p>
                <p>Số điện thoại: <span className="font-bold">{selectedRoom.contactPhoneMasked || '—'}</span></p>
                <p>Mã đặt phòng: <span className="font-mono font-bold">{selectedRoom.bookingCode || '—'}</span></p>
                <p>Ngày trả dự kiến: <span className="font-bold">{selectedRoom.checkOutDate || '—'}</span></p>
              </div>
              <p className="mt-2 text-xs font-semibold">Vui lòng đối chiếu với khách trước khi gửi đơn đến bếp. Chi phí sẽ được ghi vào hóa đơn phòng sau khi phục vụ.</p>
            </div>
          ) : !roomServiceStaysLoading && roomServiceStays.length === 0 ? (
            <p className="mt-3 text-sm font-semibold text-ink-500">Không có phòng nào đang lưu trú hợp lệ để tạo dịch vụ tại phòng.</p>
          ) : null}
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

      {/* Section giỏ hàng nổi góc dưới phải */}
      <FloatingCart
        open={cartOpen}
        mode={mode}
        tableLabel={tableLabel}
        roomServiceLabel={mode === 'ROOM_SERVICE' && staffRoomService
          ? selectedRoom
            ? `Dịch vụ tại phòng · Giao phòng ${selectedRoom.roomNumber} · ${selectedRoom.contactName || 'Khách lưu trú'} · Chờ ghi phí vào hóa đơn phòng`
            : 'Dịch vụ tại phòng · Chọn phòng đang lưu trú trước khi đặt'
          : undefined}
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
