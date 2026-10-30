/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, BedDouble, Compass, LogIn, LogOut, RefreshCw, ShieldCheck, Users, UtensilsCrossed, Wallet } from 'lucide-react';
import { toast } from 'sonner';
import { tongQuanService } from '../../services/tongQuanService';
import { khaiBaoLuuTruService } from '../../services/khaiBaoLuuTruService';
import { getErrorMessage } from '../../services/http';
import { Loading } from '@/components/common/Feedback';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import PATH from '@/configs/path';
import { DEPARTURE_STATUS_LABEL } from '@/lib/departureStatus';
import { formatTime } from '@/lib/tourFormat';
import { classNames, formatDate, formatDateTime, formatNumber, formatVnd } from '../../lib/format';
import { useAuth } from '../../context/useAuth';
import type {
  DoanhThuNgay,
  DoanhThuTongQuan,
  KhaiBaoLuuTruTongHopResponse,
  LeTanTongQuan,
  LuotLuuTru,
  NhaHangTongQuan,
  PhongTongQuan,
  TongQuanResponse,
  TourTongQuan,
} from '../../types';

/** UC08: dashboard lễ tân tự làm mới mỗi 2 phút. */
const REFRESH_INTERVAL_MS = 2 * 60 * 1000;

export default function Dashboard() {
  const { user } = useAuth();
  const [data, setData] = useState<TongQuanResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);

  const load = useCallback(async (showToastOnError: boolean) => {
    try {
      const result = await tongQuanService.layTongQuan();
      setData(result);
    } catch (err) {
      if (showToastOnError) toast.error(getErrorMessage(err));
    } finally {
      setRefreshing(false);
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load(true);
    // Lần tự làm mới lỗi (mất mạng tạm thời) thì im lặng, giữ số liệu cũ
    const timer = window.setInterval(() => void load(false), REFRESH_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [load]);

  const refresh = () => {
    setRefreshing(true);
    void load(true);
  };

  if (loading) return <Loading label="Đang tổng hợp số liệu…" />;

  const hasAnySection = !!(data?.phong || data?.leTan || data?.doanhThu || data?.tour || data?.nhaHang);

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Xin chào, {user?.fullName} 👋</h1>
          <p className="mt-1 text-sm text-ink-400">
            Tổng quan hoạt động ngày {formatDate(data?.ngay)}
            {data?.capNhatLuc && <> · cập nhật lúc {data.capNhatLuc.slice(11, 16)}</>}
          </p>
        </div>
        <Button variant="outline" size="sm" onClick={refresh} loading={refreshing} className="flex items-center gap-1.5">
          <RefreshCw size={14} /> Làm mới
        </Button>
      </div>

      {!hasAnySection && (
        <div className="rounded-2xl bg-white p-8 text-center text-sm text-ink-400 shadow-soft ring-1 ring-cream-200">
          Chưa có số liệu tổng quan cho vai trò của bạn.
        </div>
      )}

      {(data?.phong || data?.leTan) && <KpiPhongVaLeTan phong={data.phong} leTan={data.leTan} />}
      {data?.leTan && <KhaiBaoLuuTruBanner refreshKey={data.capNhatLuc} />}
      {data?.doanhThu && <DoanhThuSection doanhThu={data.doanhThu} />}
      {data?.leTan && <LeTanSection leTan={data.leTan} />}

      {(data?.tour || data?.nhaHang) && (
        <div className="grid gap-6 xl:grid-cols-2">
          {data.tour && <TourSection tour={data.tour} />}
          {data.nhaHang && <NhaHangSection nhaHang={data.nhaHang} />}
        </div>
      )}
    </div>
  );
}

/* ------------------------------ Phòng & lễ tân ------------------------------ */

function KpiPhongVaLeTan({ phong, leTan }: { phong?: PhongTongQuan; leTan?: LeTanTongQuan }) {
  const khachDiQuaHan = leTan?.khachDi.filter((luot) => luot.quaHan).length ?? 0;
  return (
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {phong && (
        <StatCard
          label="Tỷ lệ lấp đầy"
          value={`${phong.tyLeLapDay.toLocaleString('vi-VN')}%`}
          hint={`${formatNumber(phong.dangCoKhach)}/${formatNumber(phong.dangHoatDong)} phòng đang hoạt động có khách`}
          icon={<BedDouble size={18} />}
        >
          <ProgressBar percent={phong.tyLeLapDay} />
        </StatCard>
      )}
      {leTan && (
        <StatCard
          label="Khách đến hôm nay"
          value={formatNumber(leTan.khachDen.length)}
          hint={`${formatNumber(leTan.khachDen.reduce((sum, luot) => sum + luot.soKhach, 0))} khách · chờ check-in`}
          icon={<LogIn size={18} />}
        />
      )}
      {leTan && (
        <StatCard
          label="Khách đi hôm nay"
          value={formatNumber(leTan.khachDi.length)}
          hint={khachDiQuaHan > 0 ? `${khachDiQuaHan} lượt quá hạn trả phòng` : 'Chờ check-out'}
          icon={<LogOut size={18} />}
          tone={khachDiQuaHan > 0 ? 'red' : 'navy'}
        />
      )}
      {leTan && (
        <StatCard
          label="Đang lưu trú"
          value={formatNumber(leTan.dangLuuTru.length)}
          hint={`${formatNumber(leTan.dangLuuTru.reduce((sum, luot) => sum + luot.soKhach, 0))} khách trong resort`}
          icon={<Users size={18} />}
        />
      )}
      {phong && (
        <StatCard label="Phòng trống" value={formatNumber(phong.phongTrong)} hint={`Trên ${formatNumber(phong.tongPhong)} phòng`} icon={<BedDouble size={18} />} />
      )}
      {phong && (
        <StatCard label="Chưa dọn" value={formatNumber(phong.chuaDon)} hint="Cần buồng phòng xử lý" icon={<span>🧹</span>} tone={phong.chuaDon > 0 ? 'amber' : 'navy'} />
      )}
      {phong && (
        <StatCard
          label="Ngừng hoạt động"
          value={formatNumber(phong.ngungHoatDong)}
          hint="Hỏng hóc / bảo trì"
          icon={<AlertTriangle size={18} />}
          tone={phong.ngungHoatDong > 0 ? 'red' : 'navy'}
        />
      )}
      {leTan && (
        <StatCard
          label="Đơn chờ thanh toán"
          value={formatNumber(leTan.donChoThanhToan)}
          hint="Đặt phòng đang giữ chỗ"
          icon={<Wallet size={18} />}
          tone={leTan.donChoThanhToan > 0 ? 'amber' : 'navy'}
        />
      )}
    </div>
  );
}

/** Nhắc việc khai báo lưu trú (Luật Cư trú Đ.30) — chỉ hiện cho vai trò có khối lễ tân. */
function KhaiBaoLuuTruBanner({ refreshKey }: { refreshKey?: string }) {
  const [tongHop, setTongHop] = useState<KhaiBaoLuuTruTongHopResponse | null>(null);

  useEffect(() => {
    let active = true;
    khaiBaoLuuTruService
      .layTongHop()
      .then((res) => {
        if (active) setTongHop(res);
      })
      .catch(() => {
        /* không chặn trang Tổng quan nếu API khai báo lỗi */
      });
    return () => {
      active = false;
    };
  }, [refreshKey]);

  if (!tongHop) return null;
  const tone = tongHop.quaHanTatCa > 0 ? 'red' : tongHop.chuaKhaiBao > 0 ? 'amber' : 'green';
  const toneClass =
    tone === 'red'
      ? 'bg-red-50 ring-red-200 text-red-800'
      : tone === 'amber'
        ? 'bg-amber-50 ring-amber-200 text-amber-800'
        : 'bg-emerald-50 ring-emerald-200 text-emerald-800';

  return (
    <Link
      to={PATH.ADMIN_RESIDENCE_DECLARATION}
      className={classNames('flex flex-wrap items-center justify-between gap-3 rounded-2xl p-4 text-sm ring-1 transition hover:shadow-soft', toneClass)}
    >
      <span className="flex items-center gap-2 font-bold">
        <ShieldCheck size={18} /> Khai báo lưu trú hôm nay
      </span>
      <span className="flex flex-wrap gap-x-4 gap-y-1 text-xs font-semibold">
        <span>{formatNumber(tongHop.tongKhach)} khách đến</span>
        <span>{formatNumber(tongHop.daKhaiBao)} đã gửi</span>
        <span>{formatNumber(tongHop.chuaKhaiBao)} chưa gửi</span>
        <span>{formatNumber(tongHop.quaHanTatCa)} quá hạn (mọi ngày)</span>
        {tongHop.hanGanNhat && <span>Hạn gần nhất {formatDateTime(tongHop.hanGanNhat)}</span>}
      </span>
      <span className="text-xs font-bold underline-offset-2 hover:underline">Mở trang khai báo →</span>
    </Link>
  );
}

type LeTanTab = 'den' | 'di' | 'dangO';

function LeTanSection({ leTan }: { leTan: LeTanTongQuan }) {
  const [tab, setTab] = useState<LeTanTab>('den');
  const tabs: { key: LeTanTab; label: string; rows: LuotLuuTru[]; empty: string }[] = [
    { key: 'den', label: 'Khách đến', rows: leTan.khachDen, empty: 'Hôm nay không có khách đến.' },
    { key: 'di', label: 'Khách đi', rows: leTan.khachDi, empty: 'Hôm nay không có khách trả phòng.' },
    { key: 'dangO', label: 'Đang lưu trú', rows: leTan.dangLuuTru, empty: 'Hiện không có khách lưu trú.' },
  ];
  const current = tabs.find((item) => item.key === tab) ?? tabs[0];

  return (
    <Panel title="Đến / Đi trong ngày" to={PATH.ADMIN_RESERVATIONS} linkLabel="Đặt phòng & Check-in →">
      <div className="mb-3 flex flex-wrap gap-2" role="tablist">
        {tabs.map((item) => (
          <button
            key={item.key}
            type="button"
            role="tab"
            aria-selected={tab === item.key}
            onClick={() => setTab(item.key)}
            className={classNames(
              'rounded-full px-3.5 py-1.5 text-xs font-bold transition',
              tab === item.key ? 'bg-navy-900 text-white' : 'bg-cream-50 text-ink-600 ring-1 ring-cream-200 hover:bg-cream-100'
            )}
          >
            {item.label} ({item.rows.length})
          </button>
        ))}
      </div>

      {current.rows.length === 0 ? (
        <p className="py-6 text-sm text-ink-400">{current.empty}</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[640px] text-left text-sm">
            <thead>
              <tr className="border-b border-cream-200 text-xs uppercase tracking-wider text-ink-400">
                <th className="py-2 pr-3 font-bold">Mã đơn</th>
                <th className="py-2 pr-3 font-bold">Khách</th>
                <th className="py-2 pr-3 font-bold">Phòng</th>
                <th className="py-2 pr-3 font-bold">Lưu trú</th>
                <th className="py-2 text-right font-bold">Số khách</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-cream-200">
              {current.rows.map((luot) => (
                <tr key={luot.datPhongId} className={luot.quaHan ? 'bg-red-50/60' : undefined}>
                  <td className="py-2.5 pr-3">
                    <span className="font-mono text-xs font-bold text-navy-900">{luot.bookingCode}</span>
                    {luot.quaHan && <Badge tone="red" className="ml-2">Quá hạn</Badge>}
                  </td>
                  <td className="py-2.5 pr-3">
                    <p className="font-semibold text-navy-900">{luot.contactName}</p>
                    {luot.contactPhone && <p className="text-xs text-ink-400">{luot.contactPhone}</p>}
                  </td>
                  <td className="py-2.5 pr-3">
                    <p className="font-semibold text-navy-900">{luot.soPhong.length > 0 ? luot.soPhong.join(', ') : 'Chưa gán phòng'}</p>
                    <p className="text-xs text-ink-400">{luot.hangPhong.join(', ')}</p>
                  </td>
                  <td className="py-2.5 pr-3 text-ink-600">
                    {formatDate(luot.checkInDate)} → {formatDate(luot.checkOutDate)}
                  </td>
                  <td className="py-2.5 text-right font-semibold text-navy-900">{luot.soKhach}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Panel>
  );
}

/* --------------------------------- Doanh thu -------------------------------- */

const NGUON_DOANH_THU: { key: keyof Omit<DoanhThuNgay, 'ngay' | 'tong'>; label: string }[] = [
  { key: 'datPhong', label: 'Đặt phòng (trả trước)' },
  { key: 'hoaDonTraPhong', label: 'Hóa đơn trả phòng' },
  { key: 'tour', label: 'Tour' },
  { key: 'nhaHang', label: 'Nhà hàng' },
];

function DoanhThuSection({ doanhThu }: { doanhThu: DoanhThuTongQuan }) {
  const homNay = doanhThu.homNay;
  return (
    <section className="rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200">
      <div className="mb-4 flex flex-wrap items-baseline justify-between gap-2">
        <h2 className="flex items-center gap-2 text-base font-extrabold text-navy-900">
          <Wallet size={18} /> Tiền đã thu
        </h2>
        <p className="text-xs text-ink-400">Các khoản thanh toán thành công, theo ngày thanh toán</p>
      </div>
      <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,2fr)]">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Hôm nay</p>
          <p className="mt-1 text-3xl font-black text-navy-900">{formatVnd(homNay.tong)}</p>
          <dl className="mt-4 space-y-2 text-sm">
            {NGUON_DOANH_THU.map((nguon) => (
              <div key={nguon.key} className="flex justify-between gap-3">
                <dt className="text-ink-600">{nguon.label}</dt>
                <dd className="font-semibold text-navy-900">{formatVnd(homNay[nguon.key])}</dd>
              </div>
            ))}
          </dl>
          <p className="mt-4 border-t border-cream-200 pt-3 text-sm text-ink-600">
            7 ngày qua: <strong className="text-navy-900">{formatVnd(doanhThu.tongBayNgay)}</strong>
          </p>
        </div>
        <BieuDoDoanhThu bayNgay={doanhThu.bayNgay} />
      </div>
    </section>
  );
}

/** Cột tổng tiền thu mỗi ngày; rê chuột vào cột để xem chi tiết theo nguồn. */
function BieuDoDoanhThu({ bayNgay }: { bayNgay: DoanhThuNgay[] }) {
  const [hovered, setHovered] = useState<number | null>(null);
  const max = Math.max(...bayNgay.map((ngay) => ngay.tong), 0);
  const lastIndex = bayNgay.length - 1;

  return (
    <div>
      <p className="mb-2 text-xs font-bold uppercase tracking-wider text-ink-400">7 ngày gần nhất</p>
      <div className="relative flex h-48 items-end gap-2 border-b border-cream-300" role="img" aria-label="Biểu đồ tiền đã thu 7 ngày gần nhất">
        {bayNgay.map((ngay, index) => {
          const heightPercent = max > 0 ? (ngay.tong / max) * 100 : 0;
          return (
            <div
              key={ngay.ngay}
              className="relative flex h-full flex-1 cursor-default items-end justify-center"
              onMouseEnter={() => setHovered(index)}
              onMouseLeave={() => setHovered(null)}
              onFocus={() => setHovered(index)}
              onBlur={() => setHovered(null)}
              tabIndex={0}
            >
              <div
                className={classNames(
                  'w-full max-w-10 rounded-t transition-opacity',
                  index === lastIndex ? 'bg-gold-500' : 'bg-navy-700',
                  hovered !== null && hovered !== index && 'opacity-50'
                )}
                style={{ height: `${Math.max(heightPercent, ngay.tong > 0 ? 2 : 0)}%` }}
              />
            </div>
          );
        })}
        {/* Tooltip bám mép vùng biểu đồ (trái/phải theo cột đang rê) để không tràn ra ngoài thẻ */}
        {hovered !== null && <TooltipDoanhThu ngay={bayNgay[hovered]} alignRight={hovered >= bayNgay.length / 2} />}
      </div>
      <div className="mt-1.5 flex gap-2">
        {bayNgay.map((ngay, index) => (
          <p key={ngay.ngay} className={classNames('flex-1 text-center text-[11px]', index === lastIndex ? 'font-bold text-navy-900' : 'text-ink-400')}>
            {index === lastIndex ? 'Hôm nay' : formatDate(ngay.ngay).slice(0, 5)}
          </p>
        ))}
      </div>
      {max === 0 && <p className="mt-2 text-xs text-ink-400">Chưa có khoản thanh toán nào trong 7 ngày qua.</p>}
    </div>
  );
}

function TooltipDoanhThu({ ngay, alignRight }: { ngay: DoanhThuNgay; alignRight: boolean }) {
  return (
    <div
      className={classNames(
        'pointer-events-none absolute top-0 z-10 w-56 max-w-full rounded-xl bg-white p-3 text-xs shadow-lg ring-1 ring-cream-200',
        alignRight ? 'right-0' : 'left-0'
      )}
    >
      <p className="font-bold text-navy-900">{formatDate(ngay.ngay)}</p>
      <dl className="mt-1.5 space-y-1">
        {NGUON_DOANH_THU.map((nguon) => (
          <div key={nguon.key} className="flex justify-between gap-2">
            <dt className="text-ink-600">{nguon.label}</dt>
            <dd className="font-semibold text-navy-900">{formatVnd(ngay[nguon.key])}</dd>
          </div>
        ))}
        <div className="flex justify-between gap-2 border-t border-cream-200 pt-1">
          <dt className="font-bold text-navy-900">Tổng</dt>
          <dd className="font-black text-navy-900">{formatVnd(ngay.tong)}</dd>
        </div>
      </dl>
    </div>
  );
}

/* ----------------------------------- Tour ----------------------------------- */

function TourSection({ tour }: { tour: TourTongQuan }) {
  const linkTo = tour.chiChuyenCuaToi ? PATH.GUIDE_MY_TOURS : PATH.ADMIN_TOURS;
  return (
    <Panel
      title={tour.chiChuyenCuaToi ? 'Chuyến của tôi hôm nay' : 'Tour khởi hành hôm nay'}
      icon={<Compass size={18} />}
      to={linkTo}
      linkLabel="Xem tất cả →"
    >
      {tour.bookingChoThanhToan != null && tour.bookingChoThanhToan > 0 && (
        <p className="mb-2 text-xs text-amber-700">{formatNumber(tour.bookingChoThanhToan)} booking tour đang chờ thanh toán</p>
      )}
      <ul className="divide-y divide-cream-200">
        {tour.chuyenHomNay.map((chuyen) => {
          const label = DEPARTURE_STATUS_LABEL[chuyen.status];
          return (
            <li key={chuyen.lichKhoiHanhId} className="flex items-center justify-between gap-3 py-3">
              <div className="min-w-0">
                <p className="truncate text-sm font-bold text-navy-900">
                  {formatTime(chuyen.departureTime) || '--:--'} · {chuyen.tourName}
                </p>
                <p className="text-xs text-ink-400">
                  {chuyen.bookedSeats}/{chuyen.capacity} chỗ · HDV {chuyen.guideName ?? 'chưa phân công'}
                </p>
              </div>
              <Badge tone={label.tone} className="shrink-0">{label.text}</Badge>
            </li>
          );
        })}
        {tour.chuyenHomNay.length === 0 && <li className="py-6 text-sm text-ink-400">Hôm nay không có chuyến khởi hành.</li>}
      </ul>
    </Panel>
  );
}

/* --------------------------------- Nhà hàng --------------------------------- */

function NhaHangSection({ nhaHang }: { nhaHang: NhaHangTongQuan }) {
  const items = [
    { label: 'Đơn chờ xử lý', value: nhaHang.donChoXuLy, to: PATH.ADMIN_KITCHEN, warn: nhaHang.donChoXuLy > 0 },
    { label: 'Đang chế biến', value: nhaHang.donDangLam, to: PATH.ADMIN_KITCHEN, warn: false },
    { label: 'Đặt bàn hôm nay', value: nhaHang.datBanHomNay, to: PATH.ADMIN_TABLE_RESERVATIONS, warn: false },
    { label: 'Chờ xác nhận', value: nhaHang.datBanChoXacNhan, to: PATH.ADMIN_TABLE_RESERVATIONS, warn: nhaHang.datBanChoXacNhan > 0 },
    { label: 'Bàn đang phục vụ', value: nhaHang.banDangPhucVu, to: PATH.ADMIN_TABLE_RESERVATIONS, warn: false },
  ];
  return (
    <Panel title="Nhà hàng hôm nay" icon={<UtensilsCrossed size={18} />} to={PATH.ADMIN_KITCHEN} linkLabel="Bếp & Nhà hàng →">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
        {items.map((item) => (
          <Link
            key={item.label}
            to={item.to}
            className={classNames(
              'rounded-xl p-3 ring-1 transition hover:shadow-soft',
              item.warn ? 'bg-amber-50 ring-amber-200' : 'bg-cream-50 ring-cream-200'
            )}
          >
            <p className="text-xs text-ink-600">{item.label}</p>
            <p className="mt-1 text-2xl font-black text-navy-900">{formatNumber(item.value)}</p>
          </Link>
        ))}
      </div>
    </Panel>
  );
}

/* --------------------------------- Dùng chung -------------------------------- */

function StatCard({
  label,
  value,
  hint,
  icon,
  tone = 'navy',
  children,
}: {
  label: string;
  value: string;
  hint?: string;
  icon: ReactNode;
  tone?: 'navy' | 'amber' | 'red';
  children?: ReactNode;
}) {
  const ring = tone === 'amber' ? 'ring-amber-200' : tone === 'red' ? 'ring-red-200' : 'ring-cream-200';
  return (
    <div className={`rounded-2xl bg-white p-5 shadow-soft ring-1 ${ring}`}>
      <div className="flex items-start justify-between">
        <p className="text-xs font-bold uppercase tracking-wider text-ink-400">{label}</p>
        <span className="text-ink-400">{icon}</span>
      </div>
      <p className="mt-3 text-3xl font-black text-navy-900">{value}</p>
      {hint && <p className="mt-1 text-xs text-ink-400">{hint}</p>}
      {children}
    </div>
  );
}

function ProgressBar({ percent }: { percent: number }) {
  return (
    <div className="mt-3 h-1.5 overflow-hidden rounded-full bg-cream-200" aria-hidden="true">
      <div className="h-full rounded-full bg-gold-500" style={{ width: `${Math.min(Math.max(percent, 0), 100)}%` }} />
    </div>
  );
}

function Panel({
  title,
  icon,
  to,
  linkLabel,
  children,
}: {
  title: string;
  icon?: ReactNode;
  to: string;
  linkLabel: string;
  children: ReactNode;
}) {
  return (
    <section className="rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200">
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="flex items-center gap-2 text-base font-extrabold text-navy-900">
          {icon}
          {title}
        </h2>
        <Link to={to} className="shrink-0 text-xs font-bold text-gold-700 hover:underline">
          {linkLabel}
        </Link>
      </div>
      {children}
    </section>
  );
}
