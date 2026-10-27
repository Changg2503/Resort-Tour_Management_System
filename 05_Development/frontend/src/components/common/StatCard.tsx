/** Thẻ số liệu nhỏ (nhãn + con số) ở đầu các trang quản trị; highlight = tô đỏ khi cần chú ý. */
export default function StatCard({ label, value, highlight }: { label: string; value: number; highlight?: boolean }) {
  return (
    <div className="rounded-xl bg-white px-4 py-3 shadow-soft ring-1 ring-cream-200">
      <p className="text-[10px] font-bold uppercase tracking-wider text-ink-400">{label}</p>
      <p className={`text-xl font-black leading-tight ${highlight ? 'text-red-600' : 'text-navy-900'}`}>{value}</p>
    </div>
  );
}
