import {
  CalendarDays,
  CircleDollarSign,
  Home,
  Mail,
  Phone,
  Sparkles,
  UserRound,
  UsersRound,
} from 'lucide-react';
import type { ReactNode } from 'react';
import { BOOKING_STATUS_CONFIG } from '../../../constants/datPhong.constant';
import { formatDate, formatDateTime, formatVnd } from '../../../lib/format';
import type { BookingStatus, DatPhongResponse } from '../../../types';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import Modal from '@/components/common/Modal';

interface BookingDetailModalProps {
  booking: DatPhongResponse | null;
  onClose: () => void;
}

type BadgeTone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue';

const STATUS_TONES: Record<BookingStatus, BadgeTone> = {
  PENDING: 'amber',
  CONFIRMED: 'blue',
  CHECKED_IN: 'green',
  CHECKED_OUT: 'slate',
  COMPLETED: 'green',
  CANCELLED: 'red',
  NO_SHOW: 'slate',
};

function InfoItem({ icon, label, children, className }: { icon: ReactNode; label: string; children: ReactNode; className?: string }) {
  return (
    <div className={`flex min-w-0 items-start gap-3 rounded-xl bg-cream-50 p-3.5 ${className || ''}`}>
      <span className="mt-0.5 shrink-0 text-gold-600">{icon}</span>
      <div className="min-w-0 flex-1">
        <p className="text-[11px] font-bold uppercase tracking-wide text-ink-400">{label}</p>
        <div className="mt-1 text-xs sm:text-sm font-semibold text-navy-900 break-all">{children}</div>
      </div>
    </div>
  );
}

function SectionTitle({ icon, children }: { icon: ReactNode; children: ReactNode }) {
  return (
    <h4 className="mb-3 flex items-center gap-2 text-sm font-extrabold text-navy-900">
      <span className="text-gold-600">{icon}</span>
      {children}
    </h4>
  );
}

export default function BookingDetailModal({ booking, onClose }: BookingDetailModalProps) {
  if (!booking) return null;

  const statusConfig = BOOKING_STATUS_CONFIG[booking.status] ?? {
    label: booking.status,
    description: '',
  };
  const total = booking.estimatedTotal ?? 0;
  // 100% Payment model: Paid amount equals full total amount
  const paidAmount = (booking.depositAmount && booking.depositAmount >= total) ? booking.depositAmount : total;
  const remainingAmount = Math.max(0, total - paidAmount);

  return (
    <Modal
      open
      size="lg"
      title="Chi tiết đơn đặt phòng"
      subtitle={`Mã đơn #${booking.bookingCode}`}
      onClose={onClose}
      footer={
        <Button variant="dark" onClick={onClose}>
          Đóng
        </Button>
      }
    >
      <div className="space-y-6">
        <div className="flex flex-col gap-3 rounded-xl border border-cream-200 bg-cream-50 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <p className="text-xs font-semibold text-ink-400">Đặt lúc {formatDateTime(booking.createdAt)}</p>
            {statusConfig.description && (
              <p className="mt-1 text-sm text-ink-600">{statusConfig.description}</p>
            )}
          </div>
          <Badge tone={STATUS_TONES[booking.status] ?? 'slate'} className="self-start whitespace-nowrap sm:self-center">
            {statusConfig.label}
          </Badge>
        </div>

        <section>
          <SectionTitle icon={<UserRound size={17} />}>Thông tin khách hàng</SectionTitle>
          <div className="grid gap-3 grid-cols-1 sm:grid-cols-12">
            <InfoItem icon={<UserRound size={17} />} label="Họ và tên" className="sm:col-span-3">
              {booking.contactName}
            </InfoItem>
            <InfoItem icon={<Phone size={17} />} label="Số điện thoại" className="sm:col-span-3">
              {booking.contactPhone || 'Chưa cung cấp'}
            </InfoItem>
            <InfoItem icon={<Mail size={17} />} label="Email" className="sm:col-span-6">
              {booking.contactEmail || 'Chưa cung cấp'}
            </InfoItem>
          </div>
        </section>

        <section>
          <SectionTitle icon={<Home size={17} />}>Thông tin lưu trú</SectionTitle>
          <div className="grid gap-3 sm:grid-cols-2">
            <InfoItem icon={<Home size={17} />} label="Hạng phòng">
              <div className="flex flex-wrap gap-1.5 mt-0.5">
                {booking.hangPhongName ? (
                  booking.hangPhongName.split(', ').map((hp, idx) => (
                    <span key={idx} className="inline-block rounded-md bg-gold-50 px-2 py-0.5 text-xs font-bold text-gold-800 border border-gold-200 shadow-2xs">
                      {hp}
                    </span>
                  ))
                ) : (
                  'Chưa xác định'
                )}
              </div>
            </InfoItem>
            <InfoItem icon={<Home size={17} />} label="Phòng thực tế">
              <span className={booking.roomNumber ? 'text-emerald-700' : 'text-amber-700'}>
                {booking.roomNumber ? `Phòng ${booking.roomNumber}` : 'Chưa gán phòng'}
              </span>
            </InfoItem>
            <InfoItem icon={<CalendarDays size={17} />} label="Ngày nhận phòng">
              {formatDate(booking.checkInDate)}
            </InfoItem>
            <InfoItem icon={<CalendarDays size={17} />} label="Ngày trả phòng">
              {formatDate(booking.checkOutDate)}
            </InfoItem>
            <InfoItem icon={<UsersRound size={17} />} label="Số khách">
              {booking.numAdults} người lớn · {booking.numChildren} trẻ em
            </InfoItem>
            <InfoItem icon={<Sparkles size={17} />} label="Yêu cầu đặc biệt">
              {booking.specialRequest || 'Không có'}
            </InfoItem>
          </div>
        </section>

        <section>
          <SectionTitle icon={<CircleDollarSign size={17} />}>Chi tiết thanh toán</SectionTitle>
          <div className="rounded-xl border border-gold-500/30 bg-gold-500/5 p-4">
            <div className="space-y-3 text-sm">
              <div className="flex items-center justify-between gap-4 text-ink-600">
                <span>Tổng tiền đơn hàng</span>
                <span className="font-bold text-navy-900">{formatVnd(total)}</span>
              </div>
              <div className="flex items-center justify-between gap-4 text-ink-600">
                <span>Đã thanh toán (100%)</span>
                <span className="font-bold text-emerald-700">− {formatVnd(paidAmount)}</span>
              </div>
              <div className="flex items-center justify-between gap-4 border-t border-gold-500/25 pt-3 text-base font-extrabold text-navy-900">
                <span>Còn lại</span>
                <span className="text-emerald-600 font-bold">{formatVnd(remainingAmount)}</span>
              </div>
            </div>
          </div>
        </section>
      </div>
    </Modal>
  );
}
