import { Link } from 'react-router-dom';
import PATH from '../../configs/path';
import SectionHeading from './SectionHeading';

const SERVICES = [
  { icon: 'RS', title: 'Goi mon tan phong', sub: 'Room Service cho khach dang CHECKED_IN', to: PATH.RESTAURANT_MENU },
  { icon: 'TB', title: 'Dat ban nha hang', sub: 'Kiem tra ban trong theo ngay va khung gio', to: PATH.RESTAURANT_RESERVATION },
  { icon: 'KT', title: 'Xu ly KOT', sub: 'Nhan bep cap nhat order trong khu quan tri', to: PATH.ADMIN_KITCHEN },
];

export default function DiningSection() {
  return (
    <section id="dining" className="bg-navy-900 py-20">
      <div className="container-page">
        <SectionHeading
          light
          eyebrow="Nha hang & F&B"
          title="Am Thuc Dang Cap 5 Sao"
          description="Room Service, dat ban va van hanh bep duoc tach thanh cac man hinh nghiep vu rieng theo Module 3."
        />

        <div className="mt-12 grid gap-5 sm:grid-cols-3">
          {SERVICES.map((service) => (
            <Link
              key={service.title}
              to={service.to}
              className="group rounded-2xl bg-ink-900 p-6 text-center ring-1 ring-white/5 transition hover:-translate-y-1 hover:ring-gold-500/40"
            >
              <span className="mx-auto grid h-12 w-12 place-items-center rounded-full bg-gold-500 text-sm font-black text-navy-900">
                {service.icon}
              </span>
              <p className="mt-4 text-sm font-bold text-white">{service.title}</p>
              <p className="mt-1 text-xs leading-relaxed text-cream-200/60">{service.sub}</p>
              <span className="mt-5 inline-flex text-xs font-bold text-gold-400 transition group-hover:text-gold-300">
                Mo man hinh
              </span>
            </Link>
          ))}
        </div>
      </div>
    </section>
  );
}
