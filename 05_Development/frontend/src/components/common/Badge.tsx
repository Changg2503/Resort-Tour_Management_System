import type { ReactNode } from 'react';
import { classNames } from '../../lib/format';

/** Màu của Badge — export để các bảng map trạng thái -> màu dùng chung, không tự khai báo lại. */
export type BadgeTone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue' | 'sky';
type Tone = BadgeTone;

const TONES: Record<Tone, string> = {
  gold: 'bg-gold-500/15 text-gold-700 ring-gold-500/30',
  green: 'bg-emerald-500/12 text-emerald-700 ring-emerald-500/25',
  red: 'bg-red-500/12 text-red-700 ring-red-500/25',
  amber: 'bg-amber-500/15 text-amber-700 ring-amber-500/30',
  slate: 'bg-ink-400/12 text-ink-600 ring-ink-400/25',
  blue: 'bg-sky-500/12 text-sky-700 ring-sky-500/25',
  sky: 'bg-sky-500/12 text-sky-700 ring-sky-500/25',
};

export default function Badge({
  tone = 'slate',
  children,
  className,
}: {
  tone?: Tone;
  children: ReactNode;
  className?: string;
}) {
  return (
    <span
      className={classNames(
        'inline-flex items-center rounded-full px-2.5 py-1 text-[11px] font-bold uppercase tracking-wide ring-1 ring-inset',
        TONES[tone],
        className
      )}
    >
      {children}
    </span>
  );
}

