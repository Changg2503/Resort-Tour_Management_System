import TableReservationPanel from '@/components/restaurant/TableReservationPanel';

export default function RestaurantReservationPage() {
  return (
    <>
      <section className="relative isolate h-80 overflow-hidden bg-navy-900 py-20">
        <img
          src="https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=1600&q=80"
          alt="Đặt bàn nhà hàng"
          className="absolute inset-0 -z-10 h-full w-full object-cover opacity-25"
        />
        <div className="container-page text-center">
          <p className="text-xs font-bold uppercase tracking-[0.25em] text-gold-500">Đặt bàn ẩm thực</p>
          <h1 className="mt-3 text-4xl font-black text-white sm:text-5xl">Đặt bàn nhà hàng</h1>
          <p className="mx-auto mt-4 max-w-xl text-base leading-relaxed text-cream-200/70">
            Kiểm tra bàn trống theo ngày, thời gian bắt đầu và số khách trước khi xác nhận giữ chỗ.
          </p>
        </div>
      </section>

      <section className="container-page pb-15">
        <TableReservationPanel />
      </section>
    </>
  );
}
