import { useEffect, useMemo, useState } from 'react';
import SectionHeading from './SectionHeading';
import Button from '../ui/Button';
import { Alert, Loading } from '../ui/Feedback';
import { Input, Select, Textarea } from '../ui/Field';
import { formatVnd } from '../../lib/format';
import { getErrorMessage } from '../../services/http';
import { restaurantService } from '../../services/restaurantService';
import { useAuth } from '../../context/useAuth';
import type { BanAnResponse, DonMonResponse, MonAnResponse, NhomMonAnResponse, OrderType } from '../../types';
import TableReservationPanel from './TableReservationPanel';

type CartItem = {
  item: MonAnResponse;
  quantity: number;
  note: string;
};

const SERVICES = [
  { icon: '🍽️', title: 'Goi do an tan phong', sub: '24/7 Room Service' },
  { icon: '🪑', title: 'Dat mon dung tai ban', sub: 'Dine-in Order' },
  { icon: '💳', title: 'San sang tinh vao phong', sub: 'Charge to Room later' },
];

export default function DiningSection() {
  const { isAuthenticated } = useAuth();
  const [categories, setCategories] = useState<NhomMonAnResponse[]>([]);
  const [items, setItems] = useState<MonAnResponse[]>([]);
  const [tables, setTables] = useState<BanAnResponse[]>([]);
  const [selectedCategory, setSelectedCategory] = useState('');
  const [cart, setCart] = useState<CartItem[]>([]);
  const [orderType, setOrderType] = useState<OrderType>('ROOM_SERVICE');
  const [banAnId, setBanAnId] = useState('');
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
    if (!isAuthenticated || orderType !== 'DINE_IN') return;
    restaurantService
      .listTables()
      .then(setTables)
      .catch((err) => setError(getErrorMessage(err)));
  }, [isAuthenticated, orderType]);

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
      setError('Vui long dang nhap de dat mon.');
      return;
    }
    if (cart.length === 0) {
      setError('Vui long chon it nhat mot mon.');
      return;
    }
    if (orderType === 'DINE_IN' && !banAnId) {
      setError('Dine-in can chon ban.');
      return;
    }

    setSubmitting(true);
    try {
      const result = await restaurantService.placeOrder({
        orderType,
        banAnId: orderType === 'DINE_IN' ? banAnId : undefined,
        chargeToRoom: orderType === 'ROOM_SERVICE',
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

  return (
    <section id="dining" className="bg-navy-900 py-20">
      <div className="container-page">
        <SectionHeading
          light
          eyebrow="Nha hang & F&B"
          title="Am Thuc Dang Cap 5 Sao"
          description="Dat mon tan phong hoac dung tai ban voi menu duoc tai truc tiep tu he thong nha hang"
        />

        <div className="mt-8 grid gap-5 sm:grid-cols-3">
          {SERVICES.map((s) => (
            <div key={s.title} className="rounded-2xl bg-ink-900 p-6 text-center ring-1 ring-white/5">
              <div className="text-2xl">{s.icon}</div>
              <p className="mt-3 text-sm font-bold text-white">{s.title}</p>
              <p className="mt-0.5 text-xs text-cream-200/45">{s.sub}</p>
            </div>
          ))}
        </div>

        {error && (
          <div className="mt-8">
            <Alert onClose={() => setError('')}>{error}</Alert>
          </div>
        )}

        {success && (
          <div className="mt-8">
            <Alert tone="success" onClose={() => setSuccess(null)}>
              Dat mon thanh cong. Ma don {success.orderCode}, trang thai {success.status}, tong tien{' '}
              {formatVnd(success.totalAmount)}.
            </Alert>
          </div>
        )}

        {loading ? (
          <Loading label="Dang tai menu..." />
        ) : (
          <>
            <TableReservationPanel />

            <div className="mt-10 grid gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
              <div>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() => setSelectedCategory('')}
                    className={`rounded-full px-4 py-2 text-xs font-bold transition ${
                      selectedCategory === ''
                        ? 'bg-gold-500 text-navy-900'
                        : 'bg-white/8 text-cream-100 hover:bg-white/12'
                    }`}
                  >
                    Tat ca
                  </button>
                  {categories.map((category) => (
                    <button
                      key={category.id}
                      type="button"
                      onClick={() => setSelectedCategory(category.id)}
                      className={`rounded-full px-4 py-2 text-xs font-bold transition ${
                        selectedCategory === category.id
                          ? 'bg-gold-500 text-navy-900'
                          : 'bg-white/8 text-cream-100 hover:bg-white/12'
                      }`}
                    >
                      {category.name}
                    </button>
                  ))}
                </div>

                <div className="mt-6 grid gap-5 md:grid-cols-2">
                  {items.map((item) => (
                    <article
                      key={item.id}
                      className="flex min-h-[220px] flex-col overflow-hidden rounded-2xl bg-ink-900 ring-1 ring-white/5 transition hover:ring-gold-500/40"
                    >
                      {item.imageUrl ? (
                        <img src={item.imageUrl} alt={item.name} className="h-32 w-full object-cover" />
                      ) : (
                        <div className="grid h-32 place-items-center bg-navy-800 text-sm font-bold text-gold-400">
                          {item.nhomMonAnName}
                        </div>
                      )}
                      <div className="flex flex-1 flex-col gap-3 p-5">
                        <div>
                          <p className="text-[11px] font-bold uppercase tracking-wide text-gold-400">
                            {item.nhomMonAnName}
                          </p>
                          <h3 className="mt-1 text-lg font-extrabold text-white">{item.name}</h3>
                          {item.description && <p className="mt-1 text-sm text-cream-200/60">{item.description}</p>}
                        </div>
                        <div className="mt-auto flex items-center justify-between gap-3">
                          <p className="text-xl font-black text-gold-500">{formatVnd(item.price)}</p>
                          <Button size="sm" variant="outline" onClick={() => addToCart(item)}>
                            Goi mon
                          </Button>
                        </div>
                      </div>
                    </article>
                  ))}
                </div>
              </div>

              <aside className="h-fit rounded-2xl bg-white p-5 text-navy-900 shadow-soft">
                <div className="flex items-center justify-between gap-3">
                  <div>
                    <p className="text-xs font-bold uppercase tracking-wider text-gold-700">Gio mon</p>
                    <h3 className="text-xl font-black">Don goi mon</h3>
                  </div>
                  <span className="rounded-full bg-navy-900 px-3 py-1 text-xs font-bold text-gold-400">
                    {cart.length} mon
                  </span>
                </div>

                <div className="mt-5 space-y-4">
                  {cart.length === 0 ? (
                    <p className="rounded-xl bg-cream-100 p-4 text-sm text-ink-500">
                      Chon mon tu menu de bat dau dat Room Service hoac Dine-in.
                    </p>
                  ) : (
                    cart.map((row) => (
                      <div key={row.item.id} className="rounded-xl border border-cream-300 p-3">
                        <div className="flex items-start justify-between gap-3">
                          <div>
                            <p className="font-bold">{row.item.name}</p>
                            <p className="text-xs text-ink-500">{formatVnd(row.item.price)}</p>
                          </div>
                          <button
                            type="button"
                            className="text-xs font-bold text-red-600"
                            onClick={() => updateQuantity(row.item.id, 0)}
                          >
                            Xoa
                          </button>
                        </div>
                        <div className="mt-3 flex items-center gap-2">
                          <Button size="sm" variant="ghost" onClick={() => updateQuantity(row.item.id, row.quantity - 1)}>
                            -
                          </Button>
                          <span className="grid h-9 w-11 place-items-center rounded-lg bg-cream-100 text-sm font-black">
                            {row.quantity}
                          </span>
                          <Button size="sm" variant="ghost" onClick={() => updateQuantity(row.item.id, row.quantity + 1)}>
                            +
                          </Button>
                        </div>
                        <Input
                          className="mt-3"
                          placeholder="Ghi chu mon: di ung, it cay..."
                          value={row.note}
                          onChange={(event) => updateItemNote(row.item.id, event.target.value)}
                        />
                      </div>
                    ))
                  )}
                </div>

                <div className="mt-5 space-y-4 border-t border-cream-300 pt-5">
                  <Select label="Phuong thuc" value={orderType} onChange={(event) => setOrderType(event.target.value as OrderType)}>
                    <option value="ROOM_SERVICE">Giao tan phong</option>
                    <option value="DINE_IN">Dung tai ban</option>
                  </Select>

                  {orderType === 'ROOM_SERVICE' ? (
                    <p className="rounded-xl bg-cream-100 p-3 text-sm font-semibold text-ink-600">
                      He thong se tu dung booking dang CHECKED_IN cua tai khoan hien tai.
                    </p>
                  ) : (
                    <Select label="Ban an" value={banAnId} onChange={(event) => setBanAnId(event.target.value)}>
                      <option value="">Chon ban</option>
                      {tables.map((table) => (
                        <option key={table.id} value={table.id}>
                          Ban {table.tableNumber} - {table.capacity} khach{table.zone ? ` - ${table.zone}` : ''}
                        </option>
                      ))}
                    </Select>
                  )}

                  <Textarea
                    label="Ghi chu don"
                    placeholder="Thoi gian giao, yeu cau phuc vu..."
                    value={note}
                    onChange={(event) => setNote(event.target.value)}
                  />

                  <div className="flex items-center justify-between text-sm">
                    <span className="font-bold text-ink-600">Tong tien</span>
                    <span className="text-xl font-black text-gold-700">{formatVnd(total)}</span>
                  </div>

                  <Button className="w-full" loading={submitting} disabled={cart.length === 0} onClick={submitOrder}>
                    Place Order
                  </Button>
                </div>
              </aside>
            </div>
          </>
        )}
      </div>
    </section>
  );
}
