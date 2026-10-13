/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { AlertTriangle, CalendarClock, ClipboardCheck, ExternalLink, Lock, Timer, Users } from 'lucide-react';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import TourManifestModal from '@/components/guide/TourManifestModal';
import tourGuideService from '@/services/tourGuideService';
import { getErrorMessage } from '@/services/http';
import { formatDate } from '@/lib/format';
import { formatTime } from '@/lib/tourFormat';
import {
  DEPARTURE_STATUS_LABEL,
  addDaysIso,
  attendanceOverdueGuideText,
  describeAttendanceOverdue,
  formatActualTime,
  isAttendanceOpen,
  isBeforeDepartureDay,
  todayIso,
} from '@/lib/departureStatus';
import type { LichKhoiHanhResponse } from '@/types';

type Tab = 'TODAY' | 'TOMORROW' | 'UPCOMING' | 'DATE';

const UPCOMING_DAYS = 30;

/** UC17 — Lịch tour được phân công cho Hướng dẫn viên. */
export default function MyAssignedTours() {
  const today = todayIso();
  const tomorrow = addDaysIso(today, 1);

  const [tab, setTab] = useState<Tab>('TODAY');
  const [pickedDate, setPickedDate] = useState<string>(today);
  const [departures, setDepartures] = useState<LichKhoiHanhResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [manifestDeparture, setManifestDeparture] = useState<LichKhoiHanhResponse | null>(null);

  const loadDepartures = useCallback(async () => {
    setLoading(true);
    try {
      const data =
        tab === 'UPCOMING'
          ? await tourGuideService.getMyUpcomingDepartures(UPCOMING_DAYS)
          : await tourGuideService.getMyDepartures(tab === 'TODAY' ? today : tab === 'TOMORROW' ? tomorrow : pickedDate);
      setDepartures(data);
    } catch (error: unknown) {
      toast.error('Lỗi lấy lịch phân công: ' + getErrorMessage(error));
    } finally {
      setLoading(false);
    }
  }, [tab, today, tomorrow, pickedDate]);

  useEffect(() => {
    void loadDepartures();
  }, [loadDepartures]);

  const TABS: { key: Tab; label: string }[] = [
    { key: 'TODAY', label: 'Hôm nay' },
    { key: 'TOMORROW', label: 'Ngày mai' },
    { key: 'UPCOMING', label: `${UPCOMING_DAYS} ngày tới` },
  ];

  const emptyText =
    tab === 'UPCOMING'
      ? `Bạn không có chuyến đi nào được phân công trong ${UPCOMING_DAYS} ngày tới.`
      : 'Bạn không có chuyến đi nào được phân công trong ngày này.';

  return (
    <div className="min-h-screen bg-cream-50 py-10">
      <div className="container mx-auto max-w-5xl px-4">
        <div className="mb-6">
          <h1 className="text-3xl font-bold text-navy-900">Lịch tour được phân công</h1>
          <p className="mt-1 text-ink-600"></p>
        </div>
        <div className="mb-6 flex flex-wrap items-center gap-2 bg-white p-1.5 shadow-sm ring-1 ring-cream-200">
          {TABS.map((t) => (
            <button
              key={t.key}
              type="button"
              onClick={() => setTab(t.key)}
              className={`rounded-lg px-3.5 py-2 text-sm font-semibold transition ${tab === t.key ? 'bg-navy-900 text-white' : 'text-ink-600 hover:bg-cream-100'
                }`}
            >
              {t.label}
            </button>
          ))}
          <input
            type="date"
            aria-label="Chọn ngày"
            value={pickedDate}
            onChange={(e) => {
              setPickedDate(e.target.value || today);
              setTab('DATE');
            }}
            className={`ml-auto rounded-lg border px-3 py-1.5 text-sm text-ink-600 ${tab === 'DATE' ? 'border-navy-900' : 'border-cream-300'
              }`}
          />
        </div>

        {loading ? (
          <div className="rounded-xl bg-white p-10 shadow-sm ring-1 ring-cream-200">
            <Loading label="Đang tải lịch phân công…" />
          </div>
        ) : departures.length === 0 ? (
          <div className="flex h-64 flex-col items-center justify-center rounded-xl bg-white text-center text-ink-400 shadow-sm ring-1 ring-cream-200">
            <CalendarClock size={40} className="mb-3 text-cream-300" />
            <p className="text-lg font-semibold text-navy-900">Không có lịch trình</p>
            <p className="px-4">{emptyText}</p>
          </div>
        ) : (
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {departures.map((lich) => {
              const chuaDenNgay = isBeforeDepartureDay(lich.departureDate);
              const moDiemDanh = isAttendanceOpen(lich) && lich.status !== 'CANCELLED';
              /** BR17-12/BR17-13: quá giờ khởi hành + 30 phút thì khóa điểm danh — kèm lý do cụ thể của chuyến này. */
              const quaHan = describeAttendanceOverdue(lich);
              const st = quaHan && !chuaDenNgay ? quaHan.badge : DEPARTURE_STATUS_LABEL[lich.status];
              const duocDiemDanh = moDiemDanh && !chuaDenNgay && !quaHan;
              return (
                <div
                  key={lich.id}
                  className="flex flex-col justify-between rounded-xl bg-white p-5 shadow-sm ring-1 ring-cream-200 transition-shadow hover:shadow-md"
                >
                  <div>
                    <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                      <span className="inline-flex items-center gap-1.5 rounded-full bg-navy-900/5 px-2.5 py-1 text-xs font-bold text-navy-900">
                        <CalendarClock size={13} />
                        {formatDate(lich.departureDate)} · {formatTime(lich.departureTime) || '--:--'}
                      </span>
                      <Badge tone={st.tone}>{st.text}</Badge>
                    </div>
                    {/* UC17: bấm tên tour để mở trang chi tiết tour */}
                    {lich.tourId ? (
                      <Link
                        to={`/tours/${lich.tourId}`}
                        title="Xem chi tiết tour"
                        className="group inline-flex items-start gap-1.5 text-lg font-bold leading-snug text-navy-900 hover:text-gold-700"
                      >
                        <span className="underline-offset-4 group-hover:underline">{lich.tourName}</span>
                        <ExternalLink size={14} className="mt-1.5 shrink-0 opacity-50 group-hover:opacity-100" />
                      </Link>
                    ) : (
                      <h3 className="text-lg font-bold leading-snug text-navy-900">{lich.tourName}</h3>
                    )}
                    {lich.tourCode && <p className="font-mono text-[11px] text-ink-400">{lich.tourCode}</p>}
                    <div className="mt-3 space-y-1.5 text-sm text-ink-600">
                      <p className="flex items-center gap-1.5">
                        <Users size={14} className="text-ink-400" /> Khách:{' '}
                        <b className="text-navy-900">
                          {lich.bookedSeats} / {lich.capacity}
                        </b>
                      </p>
                      {lich.actualDepartureAt && (
                        <p>
                          Khởi hành thực tế: <b className="text-navy-900">{formatActualTime(lich.actualDepartureAt)}</b>
                        </p>
                      )}
                      {lich.actualCompletionAt && (
                        <p>
                          Hoàn thành thực tế: <b className="text-navy-900">{formatActualTime(lich.actualCompletionAt)}</b>
                        </p>
                      )}
                      {moDiemDanh && chuaDenNgay && (
                        <p className="flex items-center gap-1.5 text-xs text-sky-700">
                          <Lock size={12} /> Điểm danh mở từ 00:00 ngày {formatDate(lich.departureDate)}
                        </p>
                      )}
                      {duocDiemDanh && lich.attendanceDeadline && (
                        <p className="flex items-center gap-1.5 text-xs font-semibold text-amber-700">
                          <Timer size={12} /> Hạn điểm danh: {formatActualTime(lich.attendanceDeadline)}
                        </p>
                      )}
                      {quaHan && !chuaDenNgay && (
                        <p
                          className={`flex items-start gap-1.5 text-xs font-semibold ${quaHan.autoClosing ? 'text-ink-600' : 'text-red-700'
                            }`}
                        >
                          {quaHan.autoClosing ? (
                            <Lock size={12} className="mt-0.5 shrink-0" />
                          ) : (
                            <AlertTriangle size={12} className="mt-0.5 shrink-0" />
                          )}
                          {attendanceOverdueGuideText(quaHan)}
                        </p>
                      )}
                    </div>
                  </div>
                  <Button
                    size="sm"
                    className="mt-5 w-full"
                    variant={duocDiemDanh ? 'primary' : 'dark'}
                    onClick={() => setManifestDeparture(lich)}
                  >
                    <ClipboardCheck size={14} />
                    {duocDiemDanh ? 'Điểm danh' : 'Danh sách khách'}
                  </Button>
                </div>
              );
            })}
          </div>
        )}
      </div>

      <TourManifestModal
        departure={manifestDeparture}
        onClose={() => setManifestDeparture(null)}
        onChanged={() => void loadDepartures()}
      />
    </div>
  );
}
