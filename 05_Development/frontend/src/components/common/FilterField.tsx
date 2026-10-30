import type { ReactNode } from 'react';

/** Nhãn nhỏ viết hoa phía trên 1 ô lọc (input / select) trong thanh bộ lọc của các trang quản trị. */
export default function FilterField({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">{label}</label>
      {children}
    </div>
  );
}
