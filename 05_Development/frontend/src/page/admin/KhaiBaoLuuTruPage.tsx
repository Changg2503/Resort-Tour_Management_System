/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import {
  AlarmClock,
  CheckCheck,
  ClipboardList,
  Download,
  FileWarning,
  RefreshCw,
  Search,
  ShieldCheck,
  Users,
} from 'lucide-react';
import { toast } from 'sonner';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { Input, Select } from '@/components/common/Field';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import KhaiBaoLuuTruDetailDialog from '@/components/admin/khai-bao-luu-tru/KhaiBaoLuuTruDetailDialog';
import { TrangThaiKhaiBaoBadge } from '@/components/admin/khai-bao-luu-tru/TrangThaiKhaiBaoBadge';
import { khaiBaoLuuTruService } from '@/services/khaiBaoLuuTruService';
import { getErrorMessage } from '@/services/http';
import { classNames, formatDate, formatDateTime, formatTimeLeft, getTodayLocalDateString } from '@/lib/format';
import { GENDER_LABEL, ID_TYPE_LABEL, TRANG_THAI_KHAI_BAO_LABEL } from '@/lib/residence';
import type {
  KhaiBaoLuuTruNhomResponse,
  KhaiBaoLuuTruTongHopResponse,
  TrangThaiKhaiBao,
} from '@/types';

/**
 * Khai báo lưu trú (Luật Cư trú 2020, Điều 30): theo dõi khách đã / chưa thông báo cho công an cấp xã,
 * xuất danh sách .xlsx và xác nhận đã gửi. Số giấy tờ chỉ hiển thị dạng che (BR-LEGAL-06).
 *
 * @trace UC24 | BR-LEGAL-11..14
 */
export default function KhaiBaoLuuTruPage() {
  const [ngay, setNgay] = useState<string>(() => getTodayLocalDateString());
  /** true = xem tồn đọng: mọi khách chưa gửi ở tất cả các ngày */
  const [tonDong, setTonDong] = useState(false);
  const [trangThai, setTrangThai] = useState<TrangThaiKhaiBao | ''>('');
  const [keywordInput, setKeywordInput] = useState('');
  const [keyword, setKeyword] = useState('');

  const [groups, setGroups] = useState<KhaiBaoLuuTruNhomResponse[]>([]);
  const [summary, setSummary] = useState<KhaiBaoLuuTruTongHopResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [detailId, setDetailId] = useState<string | null>(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [marking, setMarking] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [now, setNow] = useState(() => Date.now());

  const filter = useMemo(
    () => ({
      ngay: tonDong ? undefined : ngay,
      trangThai: trangThai || undefined,
      keyword: keyword || undefined,
    }),
    [tonDong, ngay, trangThai, keyword]
  );

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [list, tongHop] = await Promise.all([
        khaiBaoLuuTruService.layDanhSach(filter),
        khaiBaoLuuTruService.layTongHop(tonDong ? undefined : ngay),
      ]);
      setGroups(list);
      setSummary(tongHop);
      setSelected(new Set());
      setNow(Date.now());
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [filter, tonDong, ngay]);

  useEffect(() => {
    void load();
  }, [load]);

  // Debounce ô tìm kiếm
  useEffect(() => {
    const t = setTimeout(() => setKeyword(keywordInput.trim()), 350);
    return () => clearTimeout(t);
  }, [keywordInput]);

  // Cập nhật đồng hồ đếm hạn mỗi phút
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 60_000);
    return () => clearInterval(t);
  }, []);

  const selectableIds = useMemo(
    () =>
      groups.flatMap((g) => g.phong.flatMap((p) => p.khach.filter((k) => k.trangThai !== 'DA_KHAI_BAO').map((k) => k.id))),
    [groups]
  );

  const toggle = (id: string) =>
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });

  const toggleGroup = (group: KhaiBaoLuuTruNhomResponse, checked: boolean) =>
    setSelected((prev) => {
      const next = new Set(prev);
      group.phong.forEach((p) =>
        p.khach.forEach((k) => {
          if (k.trangThai === 'DA_KHAI_BAO') return;
          if (checked) next.add(k.id);
          else next.delete(k.id);
        })
      );
      return next;
    });

  const allSelected = selectableIds.length > 0 && selectableIds.every((id) => selected.has(id));

  const handleExport = async () => {
    setExporting(true);
    try {
      await khaiBaoLuuTruService.xuatFile({ ngay: filter.ngay, trangThai: filter.trangThai });
      toast.success('Đã xuất file danh sách khách lưu trú (.xlsx)');
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setExporting(false);
    }
  };

  const handleMark = async () => {
    setMarking(true);
    try {
      const count = await khaiBaoLuuTruService.danhDauDaKhaiBao([...selected]);
      toast.success(`Đã xác nhận gửi thông báo lưu trú cho ${count} khách`);
      setConfirmOpen(false);
      await load();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setMarking(false);
    }
  };

  const showOverdueBacklog = () => {
    setTonDong(true);
    setTrangThai('QUA_HAN');
  };

  const hanGanNhatText = summary?.hanGanNhat
    ? `${formatDateTime(summary.hanGanNhat)} · ${formatTimeLeft(summary.hanGanNhat, now) ?? 'đã đến hạn'}`
    : 'Không còn khách chờ gửi';

  return (
    <div className="space-y-6 pb-12">
      {/* HEADER */}
      <div className="relative overflow-hidden rounded-3xl bg-navy-900 p-6 text-white shadow-xl">
        <div className="pointer-events-none absolute right-0 top-0 h-full w-1/3 bg-linear-to-l from-gold-400 to-transparent opacity-10" />
        <div className="relative z-10 flex flex-col justify-between gap-4 md:flex-row md:items-center">
          <div>
            <span className="inline-flex items-center gap-1 rounded-full border border-gold-500/30 bg-gold-500/20 px-3 py-1 text-xs font-bold text-gold-400">
              <ShieldCheck size={14} /> LUẬT CƯ TRÚ 2020 · ĐIỀU 30
            </span>
            <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">Khai báo lưu trú</h1>
            <p className="mt-1 max-w-2xl text-xs text-ink-300">
              Thông báo cho công an cấp xã trước 23h ngày khách đến; khách đến sau 23h thì trước 8h sáng hôm sau.
              Xuất danh sách, gửi công an rồi bấm “Đánh dấu đã khai báo”.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Button
              variant="outline"
              onClick={() => void load()}
              className="flex items-center gap-1.5 border-white/20 bg-white/10 text-xs text-white hover:bg-white/20"
            >
              <RefreshCw size={14} /> Làm mới
            </Button>
            <Button onClick={handleExport} loading={exporting} className="flex items-center gap-1.5 text-xs">
              <Download size={14} /> Xuất danh sách (.xlsx)
            </Button>
          </div>
        </div>
      </div>

      {/* THẺ TỔNG HỢP */}
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <StatCard
          icon={<Users size={18} />}
          label={tonDong ? 'Khách đến hôm nay' : `Khách đến ${formatDate(ngay)}`}
          value={summary?.tongKhach ?? 0}
          hint={`${summary?.daKhaiBao ?? 0} đã khai báo`}
        />
        <StatCard
          icon={<ClipboardList size={18} />}
          label="Chưa khai báo (còn hạn)"
          value={summary?.chuaKhaiBao ?? 0}
          tone="amber"
        />
        <StatCard
          icon={<FileWarning size={18} />}
          label="Quá hạn"
          value={summary?.quaHan ?? 0}
          tone="red"
          hint={`Tồn đọng mọi ngày: ${summary?.quaHanTatCa ?? 0}`}
          onClick={summary && summary.quaHanTatCa > 0 ? showOverdueBacklog : undefined}
        />
        <StatCard icon={<AlarmClock size={18} />} label="Hạn gần nhất" valueText={hanGanNhatText} />
      </div>

      {/* BỘ LỌC */}
      <div className="flex flex-col gap-3 rounded-2xl border border-cream-200 bg-white p-4 shadow-card md:flex-row md:items-end">
        <Input
          label="Ngày khách đến"
          type="date"
          value={ngay}
          onChange={(e) => {
            setNgay(e.target.value || getTodayLocalDateString());
            setTonDong(false);
          }}
          disabled={tonDong}
          wrapperClassName="md:w-44"
        />
        <label className="flex items-center gap-2 pb-2.5 text-xs font-semibold text-navy-900">
          <input
            type="checkbox"
            checked={tonDong}
            onChange={(e) => {
              setTonDong(e.target.checked);
              if (e.target.checked && trangThai === 'DA_KHAI_BAO') setTrangThai('');
            }}
            className="h-4 w-4 accent-gold-500"
          />
          Tồn đọng chưa gửi (mọi ngày)
        </label>
        <Select
          label="Trạng thái"
          value={trangThai}
          onChange={(e) => setTrangThai(e.target.value as TrangThaiKhaiBao | '')}
          wrapperClassName="md:w-48"
        >
          <option value="">Tất cả</option>
          {(Object.keys(TRANG_THAI_KHAI_BAO_LABEL) as TrangThaiKhaiBao[])
            .filter((t) => !(tonDong && t === 'DA_KHAI_BAO'))
            .map((t) => (
              <option key={t} value={t}>{TRANG_THAI_KHAI_BAO_LABEL[t]}</option>
            ))}
        </Select>
        <Input
          label="Tìm kiếm"
          icon={<Search size={16} />}
          value={keywordInput}
          onChange={(e) => setKeywordInput(e.target.value)}
          placeholder="Tên khách, mã đặt phòng, số phòng…"
          wrapperClassName="flex-1"
        />
      </div>

      {/* THANH THAO TÁC HÀNG LOẠT */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <label className="flex items-center gap-2 text-xs font-semibold text-navy-900">
          <input
            type="checkbox"
            checked={allSelected}
            disabled={selectableIds.length === 0}
            onChange={(e) => setSelected(e.target.checked ? new Set(selectableIds) : new Set())}
            className="h-4 w-4 accent-gold-500"
          />
          Chọn tất cả khách chưa khai báo ({selectableIds.length})
        </label>
        <Button
          variant="dark"
          size="sm"
          disabled={selected.size === 0}
          onClick={() => setConfirmOpen(true)}
          className="flex items-center gap-1.5"
        >
          <CheckCheck size={14} /> Đánh dấu đã khai báo ({selected.size})
        </Button>
      </div>

      {/* DANH SÁCH */}
      {loading ? (
        <Loading label="Đang tải danh sách khai báo…" />
      ) : groups.length === 0 ? (
        <EmptyState
          title="Không có khách lưu trú nào"
          description={tonDong ? 'Không còn khách nào chưa gửi thông báo lưu trú.' : 'Không có khách nào nhận phòng trong ngày đã chọn với bộ lọc hiện tại.'}
        />
      ) : (
        <div className="space-y-4">
          {groups.map((group) => {
            const pendingIds = group.phong.flatMap((p) => p.khach.filter((k) => k.trangThai !== 'DA_KHAI_BAO').map((k) => k.id));
            const groupChecked = pendingIds.length > 0 && pendingIds.every((id) => selected.has(id));
            const timeLeft = formatTimeLeft(group.hanKhaiBao, now);
            return (
              <div
                key={group.datPhongId}
                className={classNames(
                  'overflow-hidden rounded-2xl border bg-white shadow-card',
                  group.trangThai === 'QUA_HAN' ? 'border-red-300' : 'border-cream-200'
                )}
              >
                <div className="flex flex-col gap-2 border-b border-cream-200 bg-cream-50/60 px-4 py-3 md:flex-row md:items-center md:justify-between">
                  <div className="flex items-start gap-3">
                    <input
                      type="checkbox"
                      checked={groupChecked}
                      disabled={pendingIds.length === 0}
                      onChange={(e) => toggleGroup(group, e.target.checked)}
                      className="mt-1 h-4 w-4 accent-gold-500"
                      aria-label={`Chọn khách chưa khai báo của đơn ${group.bookingCode}`}
                    />
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-mono text-sm font-bold text-navy-900">#{group.bookingCode}</span>
                        <TrangThaiKhaiBaoBadge trangThai={group.trangThai} />
                        <Badge tone="slate">{group.bookingStatus}</Badge>
                      </div>
                      <p className="mt-0.5 text-xs text-ink-500">
                        {group.contactName} · {formatDate(group.checkInDate)} → {formatDate(group.checkOutDate)} · {group.soKhach} khách
                        {group.soChuaKhaiBao > 0 ? ` (${group.soChuaKhaiBao} chưa gửi)` : ''}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    {group.hanKhaiBao && (
                      <span
                        className={classNames(
                          'text-xs font-semibold',
                          group.trangThai === 'QUA_HAN' ? 'text-red-600' : 'text-amber-700'
                        )}
                      >
                        Hạn {formatDateTime(group.hanKhaiBao)} · {timeLeft ?? 'đã quá hạn'}
                      </span>
                    )}
                    <Button size="sm" variant="outline" onClick={() => setDetailId(group.datPhongId)}>
                      Chi tiết / Sửa
                    </Button>
                  </div>
                </div>

                <div className="overflow-x-auto">
                  <table className="w-full min-w-[860px] text-left text-xs">
                    <thead className="text-[11px] uppercase tracking-wide text-ink-400">
                      <tr>
                        <th className="w-10 px-4 py-2" />
                        <th className="px-3 py-2">Họ tên</th>
                        <th className="px-3 py-2">Phòng</th>
                        <th className="px-3 py-2">Ngày sinh</th>
                        <th className="px-3 py-2">Giấy tờ</th>
                        <th className="px-3 py-2">Quốc tịch</th>
                        <th className="px-3 py-2">Địa chỉ thường trú</th>
                        <th className="px-3 py-2">Trạng thái</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-cream-100">
                      {group.phong.flatMap((room) =>
                        room.khach.map((k) => (
                          <tr key={k.id} className="align-top hover:bg-cream-50/50">
                            <td className="px-4 py-2.5">
                              <input
                                type="checkbox"
                                checked={selected.has(k.id)}
                                disabled={k.trangThai === 'DA_KHAI_BAO'}
                                onChange={() => toggle(k.id)}
                                className="h-4 w-4 accent-gold-500"
                                aria-label={`Chọn ${k.fullName}`}
                              />
                            </td>
                            <td className="px-3 py-2.5">
                              <span className="font-semibold text-navy-900">{k.fullName}</span>
                              {k.isPrimaryGuest && <Badge tone="gold" className="ml-2">Đại diện</Badge>}
                            </td>
                            <td className="px-3 py-2.5 font-semibold">{room.roomNumber ?? '—'}</td>
                            <td className="px-3 py-2.5">
                              {formatDate(k.dateOfBirth)}
                              <div className="text-ink-400">{GENDER_LABEL[k.gender]}</div>
                            </td>
                            <td className="px-3 py-2.5">
                              <div className="text-ink-400">{ID_TYPE_LABEL[k.idType]}</div>
                              <div className="font-mono">{k.idNumberMasked ?? '—'}</div>
                            </td>
                            <td className="px-3 py-2.5">{k.nationality}</td>
                            <td className="max-w-[240px] px-3 py-2.5 text-ink-500">{k.permanentAddress || '—'}</td>
                            <td className="px-3 py-2.5">
                              <TrangThaiKhaiBaoBadge trangThai={k.trangThai} />
                              {k.exportedAt && (
                                <div className="mt-1 text-[11px] text-ink-400">
                                  {formatDateTime(k.exportedAt)}
                                  {k.exportedByName ? ` · ${k.exportedByName}` : ''}
                                </div>
                              )}
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {detailId && (
        <KhaiBaoLuuTruDetailDialog datPhongId={detailId} onClose={() => setDetailId(null)} onChanged={() => void load()} />
      )}

      {confirmOpen && (
        <Dialog open onOpenChange={(open) => !open && setConfirmOpen(false)}>
          <DialogContent className="max-w-md">
            <DialogHeader>
              <div>
                <DialogTitle>Xác nhận đã khai báo</DialogTitle>
                <DialogDescription>
                  Xác nhận đã gửi thông báo lưu trú của {selected.size} khách cho công an cấp xã (qua cổng dịch vụ công /
                  ứng dụng hoặc nộp trực tiếp)?
                </DialogDescription>
              </div>
            </DialogHeader>
            <div className="px-6 py-4 text-xs text-ink-500">
              Hệ thống ghi lại thời điểm và người xác nhận. Bản khai báo đã gửi sẽ được tự động xóa sau 30 ngày kể từ khi khách
              trả phòng.
            </div>
            <DialogFooter>
              <Button variant="ghost" size="sm" onClick={() => setConfirmOpen(false)}>Hủy</Button>
              <Button size="sm" loading={marking} onClick={handleMark}>Xác nhận</Button>
            </DialogFooter>
          </DialogContent>
        </Dialog>
      )}
    </div>
  );
}

function StatCard({
  icon,
  label,
  value,
  valueText,
  hint,
  tone = 'navy',
  onClick,
}: {
  icon: ReactNode;
  label: string;
  value?: number;
  valueText?: string;
  hint?: string;
  tone?: 'navy' | 'amber' | 'red';
  onClick?: () => void;
}) {
  const color = tone === 'red' ? 'text-red-600' : tone === 'amber' ? 'text-amber-600' : 'text-navy-900';
  const Wrapper = onClick ? 'button' : 'div';
  return (
    <Wrapper
      type={onClick ? 'button' : undefined}
      onClick={onClick}
      className={classNames(
        'rounded-2xl border border-cream-200 bg-white p-4 text-left shadow-card',
        onClick && 'transition hover:border-gold-400 hover:shadow-md'
      )}
    >
      <div className="flex items-center gap-2 text-xs font-semibold text-ink-500">
        <span className={color}>{icon}</span>
        {label}
      </div>
      {valueText !== undefined ? (
        <p className="mt-2 text-sm font-bold text-navy-900">{valueText}</p>
      ) : (
        <p className={classNames('mt-1 text-3xl font-black', color)}>{value}</p>
      )}
      {hint && <p className="mt-1 text-[11px] text-ink-400">{hint}{onClick ? ' — bấm để xem' : ''}</p>}
    </Wrapper>
  );
}
