import { useEffect, useRef } from 'react';
import { Label } from '@/components/common/Field';
import { AMENITY_GROUPS, AMENITY_OPTIONS, getAmenity, isKnownAmenity, type AmenityOption } from '@/constants/amenity.constant';

interface Props {
  value: string[];
  onChange: (next: string[]) => void;
}

const ALL_CODES = AMENITY_OPTIONS.map((a) => a.code);

export default function AmenityChecklist({ value, onChange }: Props) {
  const selected = new Set(value);
  // Giá trị cũ (text tự do) vẫn giữ lại để admin chủ động bỏ, tránh mất dữ liệu khi lưu
  const legacy = value.filter((v) => !isKnownAmenity(v));

  const toggle = (code: string) =>
    onChange(selected.has(code) ? value.filter((v) => v !== code) : [...value, code]);

  const setMany = (codes: string[], checked: boolean) => {
    const next = new Set(value);
    codes.forEach((c) => (checked ? next.add(c) : next.delete(c)));
    onChange([...next]);
  };

  const knownSelected = ALL_CODES.filter((c) => selected.has(c)).length;

  return (
    <div>
      <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
        <Label>Tiện nghi</Label>
        <TriStateCheckbox
          label={`Chọn tất cả (${knownSelected}/${ALL_CODES.length})`}
          checked={knownSelected === ALL_CODES.length}
          indeterminate={knownSelected > 0 && knownSelected < ALL_CODES.length}
          onChange={(checked) => setMany(ALL_CODES, checked)}
          bold
        />
      </div>

      <div className="space-y-4 rounded-xl border border-cream-300 bg-cream-50/50 p-4">
        {AMENITY_GROUPS.map((group) => {
          const codes = group.items.map((i) => i.code);
          const count = codes.filter((c) => selected.has(c)).length;
          return (
            <fieldset key={group.key}>
              <legend className="mb-2 flex w-full items-center justify-between border-b border-cream-200 pb-1.5">
                <TriStateCheckbox
                  label={`${group.label} (${count}/${codes.length})`}
                  checked={count === codes.length}
                  indeterminate={count > 0 && count < codes.length}
                  onChange={(checked) => setMany(codes, checked)}
                  bold
                />
              </legend>
              <div className="grid gap-x-4 gap-y-2 sm:grid-cols-2 lg:grid-cols-3">
                {group.items.map((item) => (
                  <AmenityCheckbox key={item.code} item={item} checked={selected.has(item.code)} onToggle={toggle} />
                ))}
              </div>
            </fieldset>
          );
        })}

        {legacy.length > 0 && (
          <fieldset>
            <legend className="mb-2 w-full border-b border-cream-200 pb-1.5 text-xs font-bold uppercase tracking-wider text-amber-700">
              Dữ liệu cũ (không có trong danh mục)
            </legend>
            <div className="grid gap-x-4 gap-y-2 sm:grid-cols-2 lg:grid-cols-3">
              {legacy.map((v) => (
                <AmenityCheckbox key={v} item={getAmenity(v)} checked onToggle={toggle} />
              ))}
            </div>
          </fieldset>
        )}
      </div>
    </div>
  );
}

function AmenityCheckbox({
  item,
  checked,
  onToggle,
}: {
  item: AmenityOption;
  checked: boolean;
  onToggle: (code: string) => void;
}) {
  const Icon = item.icon;
  return (
    <label className="flex cursor-pointer items-center gap-2.5 rounded-lg px-1.5 py-1 text-sm text-ink-600 transition hover:bg-white">
      <input
        type="checkbox"
        checked={checked}
        onChange={() => onToggle(item.code)}
        className="h-4 w-4 shrink-0 accent-gold-500"
      />
      <Icon size={16} strokeWidth={1.5} className="shrink-0 text-ink-400" />
      <span className={checked ? 'font-semibold text-navy-900' : ''}>{item.label}</span>
    </label>
  );
}

function TriStateCheckbox({
  label,
  checked,
  indeterminate,
  onChange,
  bold,
}: {
  label: string;
  checked: boolean;
  indeterminate: boolean;
  onChange: (checked: boolean) => void;
  bold?: boolean;
}) {
  const ref = useRef<HTMLInputElement>(null);
  // `indeterminate` chỉ set được qua DOM property, không có attribute HTML tương ứng
  useEffect(() => {
    if (ref.current) ref.current.indeterminate = indeterminate;
  }, [indeterminate]);

  return (
    <label
      className={
        'flex cursor-pointer items-center gap-2 text-xs uppercase tracking-wider ' +
        (bold ? 'font-bold text-navy-900' : 'text-ink-600')
      }
    >
      <input
        ref={ref}
        type="checkbox"
        checked={checked}
        onChange={(e) => onChange(e.target.checked)}
        className="h-4 w-4 accent-gold-500"
      />
      {label}
    </label>
  );
}
