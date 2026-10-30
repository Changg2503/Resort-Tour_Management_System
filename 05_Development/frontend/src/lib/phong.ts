import type { PhongResponse } from '@/types';

/**
 * [BR-BIZ-21, BR-BIZ-22] Phòng xếp được khách: đang hoạt động (không hỏng / ngừng hoạt động) và còn trống.
 * Phòng đang gán cho chính dòng này (`currentAssignedId`) vẫn giữ trong danh sách để select hiển thị đúng.
 * Backend kiểm tra lại cùng điều kiện khi check-in / đổi phòng.
 */
export function isPhongCoTheGan(room: PhongResponse, currentAssignedId?: string | null): boolean {
  if (room.id === currentAssignedId) return true;
  return room.serviceStatus === 'IN_SERVICE' && room.occupancyStatus === 'VACANT';
}
