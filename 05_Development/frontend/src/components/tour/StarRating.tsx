import { useState } from 'react';
import { Star } from 'lucide-react';
import { classNames } from '../../lib/format';

const LABELS = ['', 'Rất tệ', 'Chưa hài lòng', 'Bình thường', 'Hài lòng', 'Tuyệt vời'];

/** Hiển thị số sao (hỗ trợ nửa sao theo làm tròn). */
export function StarDisplay({ value, size = 16 }: { value: number; size?: number }) {
  const rounded = Math.round(value);
  return (
    <span className="inline-flex items-center gap-0.5" aria-label={`${value} trên 5 sao`}>
      {[1, 2, 3, 4, 5].map((i) => (
        <Star
          key={i}
          size={size}
          className={i <= rounded ? 'fill-gold-500 text-gold-500' : 'fill-cream-200 text-cream-300'}
        />
      ))}
    </span>
  );
}

/** Chọn số sao 1-5 (UC18 bước 3). */
export function StarInput({ value, onChange }: { value: number; onChange: (v: number) => void }) {
  const [hover, setHover] = useState(0);
  const shown = hover || value;
  return (
    <div className="flex items-center gap-3">
      <div className="flex gap-1" onMouseLeave={() => setHover(0)}>
        {[1, 2, 3, 4, 5].map((i) => (
          <button
            key={i}
            type="button"
            aria-label={`${i} sao`}
            onMouseEnter={() => setHover(i)}
            onClick={() => onChange(i)}
            className="rounded p-0.5 transition hover:scale-110"
          >
            <Star
              size={30}
              className={classNames(i <= shown ? 'fill-gold-500 text-gold-500' : 'fill-cream-100 text-cream-300')}
            />
          </button>
        ))}
      </div>
      <span className="text-sm font-semibold text-ink-600">{LABELS[shown]}</span>
    </div>
  );
}
