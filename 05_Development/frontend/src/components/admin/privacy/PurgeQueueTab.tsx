import Button from '@/components/common/Button';
import ReasonModal from '@/components/common/ReasonModal';
import StatCard from '@/components/common/StatCard';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { PURGE_REASON_COPY } from '@/constants/privacy.constant';
import { useAuth } from '@/context/useAuth';
import { PURGE_QUEUE_PAGE_SIZE, usePurgeQueue } from '@/hooks/usePurgeQueue';
import { usePurgeBookingDetail } from '@/hooks/usePurgeBookingDetail';
import BookingDetailModal from '@/components/booking/accommodation/BookingDetailModal';
import TourBookingDetailModal from '@/components/admin/tour-booking/TourBookingDetailModal';
import { formatDuration } from '@/lib/tourFormat';
import PurgeQueueFilters from './PurgeQueueFilters';
import PurgeQueueTable from './PurgeQueueTable';

/**
 * Tab "Tự động xóa theo đơn" của trang Xóa dữ liệu cá nhân (YeuCauDuLieuPage).
 * Hàng chờ tự động xóa dữ liệu cá nhân theo đơn (04_Implement/08_Data_Erasure_Request_Design.md).
 * Lễ tân / Quản lý / Admin: xem, tạm hoãn, gỡ hoãn. Chỉ Admin: xóa ngay (backend kiểm tra lại).
 */
export default function PurgeQueueTab() {
  const { hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');
  const queue = usePurgeQueue();
  const bookingDetail = usePurgeBookingDetail();
  const { stats } = queue;

  return (
    <div className="space-y-6">
      {queue.confirmModal}

      <div className="flex flex-wrap items-end justify-between gap-4">
        <p className="max-w-3xl text-sm text-ink-400">
          Đơn đã kết thúc tự xóa dữ liệu cá nhân sau <b>{stats ? formatDuration(stats.purgeAfterHours) : '7 ngày'}</b>.
          Có khiếu nại thì <b>Tạm hoãn</b>; khách muốn xóa sớm thì <b>Yêu cầu xóa ngay</b>.
        </p>
        <Button variant="outline" onClick={queue.reload}>
          Tải lại
        </Button>
      </div>

      {stats && (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
          <StatCard label="Khách yêu cầu xóa ngay" value={stats.purgeRequested} highlight={stats.purgeRequested > 0} />
          <StatCard label="Đang đếm ngược" value={stats.scheduled} />
          <StatCard label="Tới hạn trong 24 giờ" value={stats.dueWithin24h} />
          <StatCard label="Tạm hoãn" value={stats.onHold} />
          <StatCard label="Đã xóa" value={stats.purged} />
        </div>
      )}

      <PurgeQueueFilters
        keywordInput={queue.keywordInput}
        filter={queue.filter}
        stats={stats}
        onKeywordChange={queue.setKeywordInput}
        onFilterChange={queue.setFilter}
        onSubmit={queue.applyKeyword}
      />

      {queue.firstLoad ? (
        <Loading />
      ) : queue.rows.length === 0 ? (
        <EmptyState
          title="Không có đơn nào"
          description={
            queue.filter === 'REQUESTED'
              ? 'Chưa có khách nào yêu cầu xóa ngay.'
              : 'Chưa có đơn phù hợp bộ lọc trong hàng chờ.'
          }
        />
      ) : (
        <PurgeQueueTable
          rows={queue.rows}
          loading={queue.loading}
          page={queue.page}
          pageSize={PURGE_QUEUE_PAGE_SIZE}
          total={queue.total}
          isAdmin={isAdmin}
          busyId={queue.busyId}
          onPageChange={queue.setPage}
          onReason={queue.openReason}
          onRelease={queue.release}
          onPurgeNow={queue.purgeNow}
          onViewDetail={bookingDetail.openDetail}
          loadingDetailId={bookingDetail.loadingId}
        />
      )}

      {/* Dùng lại đúng modal chi tiết của /admin/dat-phong và /admin/tour-booking */}
      {bookingDetail.roomBooking && (
        <BookingDetailModal booking={bookingDetail.roomBooking} onClose={bookingDetail.closeRoomDetail} />
      )}
      <TourBookingDetailModal booking={bookingDetail.tourBooking} onClose={bookingDetail.closeTourDetail} />

      {queue.reasonTarget && (
        <ReasonModal
          key={`${queue.reasonTarget.mode}-${queue.reasonTarget.entry.id}`}
          copy={PURGE_REASON_COPY[queue.reasonTarget.mode]}
          subtitle={queue.reasonTarget.entry.bookingCode ?? undefined}
          initialValue={queue.reasonTarget.mode === 'hold' ? queue.reasonTarget.entry.holdReason ?? '' : ''}
          submitVariant={queue.reasonTarget.mode === 'request' ? 'danger' : 'primary'}
          onSubmit={queue.submitReason}
          onDone={queue.onReasonDone}
          onClose={queue.closeReason}
        />
      )}
    </div>
  );
}
