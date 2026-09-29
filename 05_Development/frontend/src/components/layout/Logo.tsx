import { Link } from 'react-router-dom';
import { classNames } from '../../lib/format';

/** Logo chữ serif + biểu tượng sóng/ngọc trai (thiết kế riêng, không dùng logo thương hiệu khác). */
export default function Logo({ light = false, className }: { light?: boolean; className?: string }) {
  return (
    <Link to="/" className={classNames('flex flex-col items-center leading-none', className)} aria-label="Trang chủ">
      {/* Logo */}
      <svg width="30" height="22" viewBox="0 0 30 22" fill="none" aria-hidden="true">
        <circle cx="15" cy="8" r="6" className="fill-gold-500" />
        <path
          d="M1 18c3.5-3 7-3 10.5 0s7 3 10.5 0 5.5-2.5 7-1.5"
          className="stroke-gold-500"
          strokeWidth="2"
          strokeLinecap="round"
        />
      </svg>
      {/* Tên resort */}
      <span
        className={classNames(
          'mt-1 font-serif text-[15px] font-medium tracking-[0.08em] transition-colors',
          light ? 'text-white' : 'text-navy-900'
        )}
      >
        PHUCNGUYEN
      </span>
      <span
        className={classNames(
          'mt-0.5 text-[9px] font-medium tracking-[0.32em] transition-colors',
          light ? 'text-white/75' : 'text-ink-600'
        )}
      >
        RESORT &amp; TOUR
      </span>
    </Link>
  );
}
