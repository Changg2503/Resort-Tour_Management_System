/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { Link, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { CalendarDays, CheckCircle2, Clock, MapPin, ShieldAlert, ShieldCheck, Undo2, Users } from 'lucide-react';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import { Loading } from '@/components/common/Feedback';
import TourMap from '../components/tour/TourMap';
import TourBookingModal from '../components/tour/TourBookingModal';
import ReviewSection from '../components/tour/ReviewSection';
import { StarDisplay } from '../components/tour/StarRating';
import { TOUR_FALLBACK_IMAGE, formatDuration, formatTime } from '@/lib/tourFormat';
import { tourService } from '../services/tourService';
import { getErrorMessage } from '../services/http';
import { formatDate, formatVnd } from '../lib/format';
import PATH from '../configs/path';
import { useAuth } from '../context/useAuth';
import type { TourResponse } from '../types';

/** UC15 — Chi tiết tour: mô tả, lịch trình, giá, số chỗ, cảnh báo an toàn, hoàn tiền, thời tiết, bản đồ. */
export default function TourDetail() {
  const { id = '' } = useParams();
  const { isAuthenticated } = useAuth();
  const [tour, setTour] = useState<TourResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [activeImage, setActiveImage] = useState(0);
  const [bookingOpen, setBookingOpen] = useState(false);
  const [selectedDeparture, setSelectedDeparture] = useState<string | undefined>();
  const bookedRef = useRef(false);
  /** Set lichKhoiHanhId mà khách đã đặt (status !== CANCELLED) */
  const [bookedDepartureIds, setBookedDepartureIds] = useState<Set<string>>(new Set());

  const load = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true);
      try {
        const [tourData, myBookings] = await Promise.all([
          tourService.getChiTiet(id),
          // Lỗi tải booking của tôi không được làm mất trang chi tiết tour.
          isAuthenticated ? tourService.getBookingCuaToi().catch(() => []) : Promise.resolve([]),
        ]);
        setTour(tourData);
        const bookedIds = new Set(
          myBookings
            .filter((b) => b.status !== 'CANCELLED')
            .map((b) => b.lichKhoiHanhId),
        );
        setBookedDepartureIds(bookedIds);
      } catch (err) {
        toast.error(getErrorMessage(err));
        if (!silent) setTour(null);
      } finally {
        if (!silent) setLoading(false);
      }
    },
    [id, isAuthenticated],
  );

  useEffect(() => {
    void load();
  }, [load]);

  const openBooking = (departureId?: string) => {
    setSelectedDeparture(departureId);
    setBookingOpen(true);
  };

  const closeBooking = () => {
    setBookingOpen(false);
    // Tải lại số chỗ còn sau khi đặt thành công
    if (bookedRef.current) {
      bookedRef.current = false;
      void load(true);
    }
  };

  if (loading) return <Loading label="Đang tải thông tin tour…" />;

  if (!tour) {
    return (
      <div className="container-page py-20">
        <p className="text-sm font-semibold text-red-700">Không tìm thấy tour hoặc tour đã ngừng mở bán</p>
        <Link to={PATH.TOURS} className="mt-6 inline-block text-sm font-bold text-gold-700">
          ← Quay lại danh sách tour
        </Link>
      </div>
    );
  }

  const images = tour.images?.length ? tour.images : [TOUR_FALLBACK_IMAGE];
  const itinerary = (tour.itinerary ?? '').split(/\r?\n|\\n/).map((s) => s.trim()).filter(Boolean);
  const totalSlots = tour.departures.reduce((sum, d) => sum + d.availableSlots, 0);

  return (
    <div className="container-page py-10">
      <TourBookingModal
        open={bookingOpen}
        tour={tour}
        initialDepartureId={selectedDeparture}
        onClose={closeBooking}
        onBooked={() => {
          bookedRef.current = true;
        }}
      />

      <nav className="mb-6 text-sm text-ink-400">
        <Link to="/" className="hover:text-navy-900">Trang chủ</Link>
        <span className="mx-2">/</span>
        <Link to={PATH.TOURS} className="hover:text-navy-900">Tour</Link>
        <span className="mx-2">/</span>
        <span className="font-semibold text-navy-900">{tour.name}</span>
      </nav>

      <div className="grid gap-10 lg:grid-cols-[1.5fr_1fr]">
        <div className="min-w-0">
          <div className="overflow-hidden rounded-2xl bg-cream-200 shadow-card">
            <img src={images[activeImage]} alt={tour.name} className="aspect-16/10 w-full object-cover" />
          </div>
          {images.length > 1 && (
            <div className="mt-3 flex gap-3 overflow-x-auto scroll-thin pb-1">
              {images.map((src, i) => (
                <button
                  key={src + i}
                  onClick={() => setActiveImage(i)}
                  className={
                    'h-20 w-28 shrink-0 overflow-hidden rounded-xl ring-2 transition ' +
                    (i === activeImage ? 'ring-gold-500' : 'ring-transparent hover:ring-cream-300')
                  }
                >
                  <img src={src} alt="" className="h-full w-full object-cover" />
                </button>
              ))}
            </div>
          )}

          <h1 className="mt-8 text-3xl font-black text-navy-900 sm:text-4xl">{tour.name}</h1>
          <div className="mt-3 flex flex-wrap items-center gap-2">
            {tour.averageRating != null && (
              <a href="#danh-gia" className="mr-1 inline-flex items-center gap-1.5 text-sm font-bold text-navy-900">
                <StarDisplay value={tour.averageRating} size={14} />
                {tour.averageRating.toFixed(1)}
                <span className="font-normal text-ink-400">({tour.reviewCount ?? 0} đánh giá)</span>
              </a>
            )}
            <Badge tone="gold">{tour.code}</Badge>
            <Badge tone="blue">
              <Clock size={11} className="mr-1" /> {formatDuration(tour.durationHours)}
            </Badge>
            {tour.meetingPoint && (
              <Badge tone="slate">
                <MapPin size={11} className="mr-1" /> {tour.meetingPoint}
              </Badge>
            )}
          </div>

          {tour.description && (
            <p className="mt-6 whitespace-pre-line text-base leading-relaxed text-ink-600">{tour.description}</p>
          )}

          {itinerary.length > 0 && (
            <Section title="Lịch trình">
              <ol className="relative space-y-3 border-l-2 border-cream-200 pl-5">
                {itinerary.map((step, i) => (
                  <li key={i} className="relative text-sm text-ink-600">
                    <span className="absolute -left-[27px] top-1 h-3 w-3 rounded-full bg-gold-500 ring-4 ring-white" />
                    {step}
                  </li>
                ))}
              </ol>
            </Section>
          )}

          {/* BR15-1 / BR-LEGAL-16: cảnh báo an toàn + bảo hiểm + hoàn tiền bắt buộc hiển thị */}
          <Section title="Thông tin an toàn & chính sách">
            <div className="space-y-3">
              <InfoBlock tone="red" icon={<ShieldAlert size={18} />} title="Cảnh báo an toàn">
                {tour.safetyWarning}
              </InfoBlock>
              <InfoBlock tone="green" icon={<ShieldCheck size={18} />} title="Bảo hiểm">
                {tour.insuranceInfo}
              </InfoBlock>
              <InfoBlock tone="amber" icon={<Undo2 size={18} />} title="Chính sách hoàn tiền">
                {tour.refundPolicy}
              </InfoBlock>
            </div>
          </Section>

          <Section title="Bản đồ điểm hẹn">
            <TourMap latitude={tour.latitude} longitude={tour.longitude} label={tour.meetingPoint} />
          </Section>

          <Section title="Đánh giá từ khách" id="danh-gia">
            <ReviewSection tourId={tour.id} averageRating={tour.averageRating} reviewCount={tour.reviewCount} />
          </Section>
        </div>

        <aside className="lg:sticky lg:top-24 lg:self-start">
          <div className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
            <p className="text-sm text-ink-400">Giá mỗi người</p>
            <p className="text-3xl font-black text-gold-700">{formatVnd(tour.pricePerPerson)}</p>
            <p className="mt-1 flex items-center gap-1.5 text-sm text-ink-400">
              <Users size={14} /> Tối thiểu {tour.minParticipants} người · còn {totalSlots} chỗ
            </p>

            <h3 className="mt-6 border-t border-cream-200 pt-5 text-xs font-bold uppercase tracking-wider text-ink-400">
              Lịch khởi hành đang mở
            </h3>
            {tour.departures.length === 0 ? (
              <p className="mt-3 text-sm text-ink-400">Hiện chưa có lịch khởi hành còn nhận khách.</p>
            ) : (
              <ul className="mt-3 max-h-80 space-y-2 overflow-y-auto scroll-thin pr-1">
                {tour.departures.map((d) => {
                  const isBooked = bookedDepartureIds.has(d.id);
                  return (
                    <li key={d.id}>
                      <button
                        onClick={() => !isBooked && openBooking(d.id)}
                        disabled={isBooked}
                        className={
                          'flex w-full items-center justify-between gap-3 rounded-xl p-3 text-left ring-1 transition ' +
                          (isBooked
                            ? 'cursor-default bg-blue-50 ring-blue-200'
                            : 'bg-cream-50 ring-cream-200 hover:ring-gold-500')
                        }
                      >
                        <div>
                          <p className="flex items-center gap-1.5 text-sm font-bold text-navy-900">
                            <CalendarDays size={14} /> {formatDate(d.departureDate)} {formatTime(d.departureTime)}
                          </p>
                          {/* BR-LEGAL-17: khách biết HDV trước khi khởi hành */}
                          <p className="mt-0.5 text-xs text-ink-400">HDV: {d.guideName ?? 'Đang phân công'}</p>
                        </div>
                        {isBooked ? (
                          <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-blue-100 px-2.5 py-1 text-xs font-bold text-blue-700">
                            <CheckCircle2 size={12} /> Đã đặt
                          </span>
                        ) : (
                          <Badge tone={d.availableSlots <= 3 ? 'amber' : 'green'}>còn {d.availableSlots} chỗ</Badge>
                        )}
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}

            <Button
              size="lg"
              className="mt-6 w-full"
              disabled={tour.departures.length === 0}
              onClick={() => openBooking()}
            >
              Đặt ngay
            </Button>
          </div>
        </aside>
      </div>
    </div>
  );
}

function Section({ title, id, children }: { title: string; id?: string; children: ReactNode }) {
  return (
    <section id={id} className="mt-10 scroll-mt-32">
      <h2 className="mb-4 text-sm font-bold uppercase tracking-wider text-ink-400">{title}</h2>
      {children}
    </section>
  );
}

const INFO_TONES = {
  red: 'bg-red-50 ring-red-200 text-red-900',
  green: 'bg-emerald-50 ring-emerald-200 text-emerald-900',
  amber: 'bg-amber-50 ring-amber-200 text-amber-900',
} as const;

function InfoBlock({
  tone,
  icon,
  title,
  children,
}: {
  tone: keyof typeof INFO_TONES;
  icon: ReactNode;
  title: string;
  children: ReactNode;
}) {
  return (
    <div className={'flex gap-3 rounded-xl p-4 ring-1 ' + INFO_TONES[tone]}>
      <span className="mt-0.5 shrink-0">{icon}</span>
      <div>
        <p className="text-sm font-bold">{title}</p>
        <p className="mt-1 whitespace-pre-line text-sm opacity-90">{children}</p>
      </div>
    </div>
  );
}
