import type { ReactNode } from 'react';
import { classNames } from '../../lib/format';

/** Tiêu đề section kiểu Vinpearl: serif lớn, canh trái, mô tả xám; tùy chọn nút/link ở bên phải. */
export default function SectionHeading({
  eyebrow,
  title,
  description,
  light = false,
  align = 'left',
  action,
}: {
  eyebrow?: string;
  title: string;
  description?: string;
  light?: boolean;
  align?: 'left' | 'center';
  action?: ReactNode;
}) {
  return (
    <div
      className={classNames(
        'flex flex-col gap-4 md:flex-row md:items-end',
        align === 'center' ? 'items-center text-center md:justify-center' : 'md:justify-between'
      )}
    >
      <div className={classNames('max-w-3xl', align === 'center' && 'mx-auto')}>
        {eyebrow && <p className="eyebrow">{eyebrow}</p>}
        <h2
          className={classNames(
            'text-[30px] leading-tight sm:text-[34px] lg:text-[40px]',
            eyebrow && 'mt-2',
            light ? 'text-white' : 'text-ink-800'
          )}
        >
          {title}
        </h2>
        {description && (
          <p className={classNames('mt-3 text-base leading-relaxed', light ? 'text-white/70' : 'text-ink-600')}>
            {description}
          </p>
        )}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  );
}
