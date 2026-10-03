import React from 'react';
import { BedDouble, Coffee, Car, Sparkles, Utensils } from 'lucide-react';
import { formatVnd } from '@/lib/format';
import { UPSELL_PACKAGES, type WalkInUpsellPackage } from '@/constants/datPhong.constant';

interface WalkInUpsellPackagesCardProps {
  selectedAddons: string[];
  onToggleAddon: (id: string) => void;
}

const ICON_MAP = {
  BedDouble,
  Utensils,
  Coffee,
  Sparkles,
  Car,
};

export function WalkInUpsellPackagesCard({
  selectedAddons,
  onToggleAddon,
}: WalkInUpsellPackagesCardProps) {
  return (
    <div className="rounded-2xl bg-white p-5 shadow-card border border-cream-200 space-y-4">
      <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900 flex items-center gap-2">
        <Sparkles size={18} className="text-gold-600" /> Gợi ý dịch vụ 5★ đi kèm (Up-sell)
      </h3>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        {UPSELL_PACKAGES.map((pkg: WalkInUpsellPackage) => {
          const isSelected = selectedAddons.includes(pkg.id);
          const IconComponent = ICON_MAP[pkg.iconName] || Sparkles;

          return (
            <div
              key={pkg.id}
              onClick={() => onToggleAddon(pkg.id)}
              className={`cursor-pointer rounded-xl border p-3.5 transition-all flex items-start gap-3 ${
                isSelected
                  ? 'border-emerald-500 bg-emerald-50/50 ring-1 ring-emerald-500'
                  : 'border-cream-200 bg-white hover:border-gold-300'
              }`}
            >
              <div
                className={`p-2 rounded-lg ${
                  isSelected ? 'bg-emerald-600 text-white' : 'bg-cream-100 text-ink-600'
                }`}
              >
                <IconComponent size={20} />
              </div>
              <div className="flex-1">
                <div className="flex items-center justify-between">
                  <p className="text-xs font-bold text-navy-900">{pkg.name}</p>
                  <input
                    type="checkbox"
                    checked={isSelected}
                    onChange={() => undefined}
                    className="h-4 w-4 accent-emerald-600"
                  />
                </div>
                <p className="mt-1 text-[11px] text-ink-500 leading-tight">{pkg.desc}</p>
                <p className="mt-2 text-xs font-bold text-emerald-700">+{formatVnd(pkg.price)}</p>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}

export default WalkInUpsellPackagesCard;

