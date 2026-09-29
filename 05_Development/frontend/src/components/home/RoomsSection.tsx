import { Link } from 'react-router-dom';
import { ArrowRight } from 'lucide-react';
import SectionHeading from './SectionHeading';
import RoomCard from '../room/RoomCard';
import { Loading } from '@/components/common/Feedback';
import type { HangPhongResponse } from '../../types';

interface Props {
  rooms: HangPhongResponse[];
  loading: boolean;
}

/** Section "Phòng & Villa" — dữ liệu lấy từ POST /api/hang-phong/filter */
export default function RoomsSection({ rooms, loading }: Props) {
  return (
    <section id="rooms" className="container-page py-20">
      <SectionHeading
        title="Phòng & Villa cao cấp"
        description="Không gian nghỉ dưỡng sang trọng với tầm nhìn ra biển và vườn nhiệt đới"
        action={
          <Link to="/rooms" className="link-explore">
            Xem tất cả <ArrowRight size={20} strokeWidth={1.5} />
          </Link>
        }
      />

      <div className="mt-10">
        {loading && <Loading label="Đang tải hạng phòng…" />}

        {!loading && rooms.length === 0 && (
          <p className="text-sm text-ink-600">
            Chưa có hạng phòng nào được đăng. Hãy thêm hạng phòng trong khu quản trị.
          </p>
        )}

        {!loading && rooms.length > 0 && (
          <div className="grid gap-8 sm:grid-cols-2 lg:grid-cols-3">
            {rooms.map((r, i) => (
              <RoomCard key={r.id} room={r} index={i} />
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
