import type { ReactNode } from 'react';

export type ActionButtonTone = 'neutral' | 'danger' | 'success';

const TONES: Record<ActionButtonTone, string> = {
  neutral: 'border-cream-300 text-ink-600 hover:border-gold-400 hover:text-navy-900',
  danger: 'border-red-200 text-red-600 hover:bg-red-50',
  success: 'border-emerald-200 text-emerald-700 hover:bg-emerald-50',
};

interface ActionButtonProps {
  children: ReactNode;
  onClick: () => void;
  disabled?: boolean;
  tone?: ActionButtonTone;
  title?: string;
}

/** Nút thao tác nhỏ trong cột "Thao tác" của bảng quản trị. */
export default function ActionButton({ children, onClick, disabled = false, tone = 'neutral', title }: ActionButtonProps) {
  return (
    <button
      type="button"
      title={title}
      onClick={onClick}
      disabled={disabled}
      className={`whitespace-nowrap rounded-lg border bg-white px-2.5 py-1.5 text-xs font-bold transition disabled:opacity-50 ${TONES[tone]}`}
    >
      {children}
    </button>
  );
}
