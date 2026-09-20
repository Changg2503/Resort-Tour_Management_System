import MenuOrderPanel from '../components/restaurant/MenuOrderPanel';

export default function RestaurantMenuPage() {
  return (
    <>
      <section className="relative isolate overflow-hidden bg-navy-900 py-20">
        <img
          src="https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=1600&q=80"
          alt="Nha hang PhucNguyen"
          className="absolute inset-0 -z-10 h-full w-full object-cover opacity-25"
        />
        <div className="container-page text-center">
          <p className="text-xs font-bold uppercase tracking-[0.25em] text-gold-500">Restaurant POS</p>
          <h1 className="mt-3 text-4xl font-black text-white sm:text-5xl">Menu & Room Service</h1>
          <p className="mx-auto mt-4 max-w-xl text-base leading-relaxed text-cream-200/70">
            Chon mon tu menu nha hang va gui order toi booking dang CHECKED_IN cua tai khoan hien tai.
          </p>
        </div>
      </section>

      <section className="container-page py-12">
        <MenuOrderPanel mode="ROOM_SERVICE" />
      </section>
    </>
  );
}
