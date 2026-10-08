import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import LegalDocumentView, { LegalTable } from '@/components/legal/LegalDocumentView';
import { Alert, Spinner } from '@/components/common/Feedback';
import { ROOM_CATALOG_SLOT, TERMS_OF_USE } from '@/constants/legal/termsOfUse.constant';
import { hangPhongService } from '@/services/hangPhongService';
import { getErrorMessage } from '@/services/http';
import { formatVnd } from '@/lib/format';
import type { HangPhongResponse } from '@/types';

export default function TermsOfUse() {
  const [rooms, setRooms] = useState<HangPhongResponse[] | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let alive = true;
    hangPhongService
      .filter({
        filters: [{ fieldName: 'isActive', operation: 'EQUALS', value: true, logicType: 'AND' }],
        sorts: [{ fieldName: 'basePrice', direction: 'ASC' }],
        size: 100,
      })
      .then((res) => alive && setRooms(res.data ?? []))
      .catch((err) => alive && setError(getErrorMessage(err)));
    return () => {
      alive = false;
    };
  }, []);

  return <LegalDocumentView doc={TERMS_OF_USE} slots={{ [ROOM_CATALOG_SLOT]: <RoomCatalog rooms={rooms} error={error} /> }} />;
}

function RoomCatalog({ rooms, error }: { rooms: HangPhongResponse[] | null; error: string }) {
  if (error) return <Alert tone="warning">Không tải được danh mục hạng phòng: {error}</Alert>;
  if (!rooms) return <Spinner />;
  if (rooms.length === 0) return <p className="italic">Hiện chưa có hạng phòng nào đang mở bán.</p>;

  return (
    <LegalTable
      head={['STT', 'Mã', 'Hạng phòng', 'Sức chứa tối đa', 'Loại giường', 'Diện tích', 'Giá từ / đêm']}
      rows={rooms.map((r, i) => [
        String(i + 1),
        r.code,
        <Link key={r.id} to={`/rooms/${r.id}`} className="font-semibold text-navy-900 hover:text-gold-700">
          {r.name}
        </Link>,
        `${String(r.maxAdults ?? 2).padStart(2, '0')}A & ${String(r.maxChildren ?? 0).padStart(2, '0')}C`,
        r.bedType || '—',
        r.areaSqm ? `${Number(r.areaSqm)} m²` : '—',
        formatVnd(r.basePrice),
      ])}
    />
  );
}
