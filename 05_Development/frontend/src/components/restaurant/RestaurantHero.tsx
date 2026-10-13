import type { ReactNode } from 'react';

type Props = {
  eyebrow: string;
  title: string;
  description: string;
  image: string;
  children?: ReactNode;
};

export default function RestaurantHero({ eyebrow, title, description, image, children }: Props) {
  return (
    <section className="relative isolate h-80 overflow-hidden bg-navy-900 py-20">
      <img src={image} alt="Không gian ẩm thực Phúc Nguyên" className="absolute inset-0 -z-10 h-full w-full object-cover opacity-25" />
      <div className="container-page text-center">
        <p className="text-xs font-bold uppercase tracking-[0.25em] text-gold-500">{eyebrow}</p>
        <h1 className="mt-3 text-4xl font-black text-white sm:text-5xl">{title}</h1>
        <p className="mx-auto mt-4 max-w-xl text-base leading-relaxed text-cream-200/70">{description}</p>
        {children && <div className="mt-5 flex flex-wrap justify-center gap-3">{children}</div>}
      </div>
    </section>
  );
}
