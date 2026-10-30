import RoomCard from '@/components/room/RoomCard';
import Pagination from '@/components/common/Pagination';
import { EmptyState, Loading } from '@/components/common/Feedback';
import RoomHeroBanner from '@/components/room/RoomHeroBanner';
import RoomSearchBar from '@/components/room/RoomSearchBar';
import RoomSelectionSidebar from '@/components/room/RoomSelectionSidebar';
import { useRooms, ROOMS_PAGE_SIZE } from '@/hooks/useRooms';

/**
 * Trang danh sách phòng & villa cao cấp của khách sạn/resort.
 *
 * @trace UC06, UC07
 */
export default function Rooms() {
  const {
    today,
    appliedCheckIn,
    appliedCheckOut,
    appliedAdults,
    appliedRooms,
    appliedChildren,
    appliedInfants,
    checkIn,
    setCheckIn,
    checkOut,
    setCheckOut,
    numRooms,
    setNumRooms,
    numAdults,
    setNumAdults,
    numChildren,
    setNumChildren,
    numInfants,
    setNumInfants,
    sort,
    handleSortChange,
    page,
    setPage,
    rooms,
    total,
    loading,
    selectedRooms,
    currentSelectingIndex,
    setCurrentSelectingIndex,
    totalPrice,
    isAllRoomsSelected,
    applySearch,
    getRemainingRooms,
    handleSelectRoom,
    handleAddRoomInSidebar,
    handleRemoveRoomInSidebar,
    handleContinue,
  } = useRooms();

  return (
    <>
      {/* Banner đầu trang */}
      <RoomHeroBanner
        appliedRooms={appliedRooms}
        appliedAdults={appliedAdults}
        appliedChildren={appliedChildren}
        appliedInfants={appliedInfants}
      />

      <section className="container-page py-8">
        {/* Thanh tìm kiếm / lọc phòng */}
        <RoomSearchBar
          checkIn={checkIn}
          checkOut={checkOut}
          today={today}
          numRooms={numRooms}
          numAdults={numAdults}
          numChildren={numChildren}
          numInfants={numInfants}
          sort={sort}
          onCheckInChange={setCheckIn}
          onCheckOutChange={setCheckOut}
          onNumRoomsChange={setNumRooms}
          onNumAdultsChange={setNumAdults}
          onNumChildrenChange={setNumChildren}
          onNumInfantsChange={setNumInfants}
          onSortChange={handleSortChange}
          onSearch={applySearch}
        />

        {loading && <Loading label="Đang tải hạng phòng…" />}

        {!loading && rooms.length === 0 && (
          <EmptyState
            title="Không tìm thấy hạng phòng phù hợp"
            description="Thử chọn lại số khách hoặc số phòng ít hơn rồi nhấn Tìm kiếm."
          />
        )}

        {!loading && rooms.length > 0 && (
          <div className="grid grid-cols-1 gap-8 lg:grid-cols-12 lg:items-start">
            {/* Cột trái: Danh sách phòng hiển thị theo card ngang */}
            <div className="lg:col-span-8">
              {/* Header bar hiển thị tiến trình chọn phòng */}
              <div className="mb-4 flex flex-col gap-2 border-b border-cream-200 pb-3 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-base font-bold text-ink-900">
                    {appliedRooms > 1
                      ? `Chọn phòng ${currentSelectingIndex + 1}/${appliedRooms}`
                      : 'Danh sách hạng phòng'}
                  </h2>
                  {appliedRooms > 1 && (
                    <span className="rounded bg-gold-100 px-2.5 py-0.5 text-xs font-semibold text-gold-900">
                      Đang chọn Phòng {currentSelectingIndex + 1}
                    </span>
                  )}
                  {(appliedRooms === 3 || appliedRooms === 6) && (
                    <span className="rounded bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                      ★ Ưu tiên Villa {appliedRooms === 3 ? '3 Phòng Ngủ' : '2 Căn 3PN'}
                    </span>
                  )}
                  {Math.ceil(appliedAdults / Math.max(1, appliedRooms)) > 2 && (
                    <span className="rounded bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-900">
                      Đã lọc theo sức chứa ({appliedAdults} người lớn)
                    </span>
                  )}
                </div>
                <span className="text-xs text-ink-500">
                  Hiển thị {rooms.length} hạng phòng phù hợp
                </span>
              </div>

              {/* Danh sách các card phòng */}
              <div className="space-y-4">
                {rooms.map((r, i) => {
                  const isSelectedForCurrentIndex =
                    selectedRooms[currentSelectingIndex]?.id === r.id;
                  return (
                    <RoomCard
                      key={r.id}
                      room={r}
                      index={i}
                      variant="horizontal"
                      onSelect={() => handleSelectRoom(r)}
                      isSelected={isSelectedForCurrentIndex}
                      availableRooms={getRemainingRooms(r)}
                    />
                  );
                })}
              </div>

              <div className="mt-6">
                <Pagination page={page} size={ROOMS_PAGE_SIZE} total={total} onChange={setPage} />
              </div>
            </div>

            {/* Cột phải: Sidebar "Chuyến đi" Sticky */}
            <div className="lg:col-span-4">
              <RoomSelectionSidebar
                appliedCheckIn={appliedCheckIn}
                appliedCheckOut={appliedCheckOut}
                appliedRooms={appliedRooms}
                appliedAdults={appliedAdults}
                appliedChildren={appliedChildren}
                appliedInfants={appliedInfants}
                selectedRooms={selectedRooms}
                currentSelectingIndex={currentSelectingIndex}
                totalPrice={totalPrice}
                isAllRoomsSelected={isAllRoomsSelected}
                onSelectIndex={setCurrentSelectingIndex}
                onAddRoom={handleAddRoomInSidebar}
                onRemoveRoom={handleRemoveRoomInSidebar}
                onContinue={handleContinue}
              />
            </div>
          </div>
        )}
      </section>
    </>
  );
}
