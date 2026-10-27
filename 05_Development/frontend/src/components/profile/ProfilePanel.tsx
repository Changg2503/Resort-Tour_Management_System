import type { ReactNode } from 'react';

/** Khung nội dung 1 tab của trang Hồ sơ: tiêu đề + mô tả ngắn + nội dung. */
export default function ProfilePanel({ title, desc, children }: { title: string; desc?: string; children: ReactNode }) {
  return (
    <section className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
      <h2 className="text-lg font-extrabold text-navy-900">{title}</h2>
      {desc && <p className="mt-1 text-sm text-ink-400">{desc}</p>}
      <div className="mt-6">{children}</div>
    </section>
  );
}
