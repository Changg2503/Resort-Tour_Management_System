import { ChevronRight } from 'lucide-react';
import { classNames } from '@/lib/format';
import type { ProfileTabDef, ProfileTabKey } from '@/types';

interface ProfileTabNavProps {
  tabs: ProfileTabDef[];
  activeTab: ProfileTabKey;
  onSelect: (key: ProfileTabKey) => void;
}

/** Menu tab trang Hồ sơ: dọc trên desktop, cuộn ngang trên mobile. */
export default function ProfileTabNav({ tabs, activeTab, onSelect }: ProfileTabNavProps) {
  return (
    <nav
      aria-label="Mục tài khoản"
      className="flex gap-2 overflow-x-auto rounded-2xl bg-white p-2 shadow-card ring-1 ring-cream-200 lg:flex-col lg:overflow-visible"
    >
      {tabs.map((tab) => {
        const active = tab.key === activeTab;
        const Icon = tab.icon;
        return (
          <button
            key={tab.key}
            type="button"
            onClick={() => onSelect(tab.key)}
            aria-current={active ? 'page' : undefined}
            className={classNames(
              'flex min-w-max items-center gap-3 rounded-xl px-3 py-2.5 text-left transition lg:min-w-0',
              active ? 'bg-navy-900 text-white' : 'text-navy-900 hover:bg-cream-50',
            )}
          >
            <span className={classNames('shrink-0', active ? 'text-gold-400' : 'text-ink-400')}>
              <Icon size={18} />
            </span>
            <span className="min-w-0 flex-1">
              <span className="block text-sm font-bold">{tab.label}</span>
              <span className={classNames('hidden text-xs lg:block', active ? 'text-white/70' : 'text-ink-400')}>
                {tab.desc}
              </span>
            </span>
            <ChevronRight
              size={16}
              className={classNames('hidden shrink-0 lg:block', active ? 'text-gold-400' : 'text-ink-300')}
            />
          </button>
        );
      })}
    </nav>
  );
}
