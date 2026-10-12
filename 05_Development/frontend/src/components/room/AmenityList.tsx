import { getAmenity } from '@/constants/amenity.constant';

interface Props {
  amenities: string[];
}

export default function AmenityList({ amenities }: Props) {
  if (amenities.length === 0) return null;

  return (
    <section className="mt-10 border-t border-cream-200 pt-8">
      <h2 className="font-serif text-2xl font-medium text-navy-900">Tiện ích</h2>
      <ul className="mt-5 grid grid-cols-1 gap-x-6 gap-y-4 min-[420px]:grid-cols-2 md:grid-cols-3 xl:grid-cols-5">
        {amenities.map((value) => {
          const { code, label, icon: Icon } = getAmenity(value);
          return (
            <li key={code} className="flex items-center gap-2.5 text-[15px] text-ink-600">
              <Icon size={16} strokeWidth={1.5} className="shrink-0 text-ink-400" aria-hidden />
              <span>{label}</span>
            </li>
          );
        })}
      </ul>
    </section>
  );
}
