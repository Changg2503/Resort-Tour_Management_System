import { CheckCircle, Eye } from 'lucide-react';
import Button from '@/components/common/Button';
import { Table, TableBody, TableHeader } from '@/components/ui/table';
import { formatVnd } from '@/lib/format';
import type { FolioItem } from '@/types/folio.interface';

interface FolioTableProps {
  folios: FolioItem[];
  onViewDetail: (folio: FolioItem) => void;
  onSettle: (folio: FolioItem) => void;
}

export function FolioTable({
  folios,
  onViewDetail,
  onSettle,
}: FolioTableProps) {
  return (
    <div className="bg-white rounded-2xl shadow-card border border-cream-200 overflow-hidden">
      <Table className="text-left">
        <TableHeader className="bg-cream-100/60 text-navy-900 font-bold border-b border-cream-200 text-xs uppercase tracking-wider">
          <tr>
            <th className="px-4 py-3">Mã Folio</th>
            <th className="px-4 py-3">Khách hàng</th>
            <th className="px-4 py-3">Số Phòng</th>
            <th className="px-4 py-3 text-right">Chi phí</th>
            <th className="px-4 py-3 text-right">Đã Thu</th>
            <th className="px-4 py-3 text-right">Dư Nợ</th>
            <th className="px-4 py-3 text-center">Trạng Thái</th>
            <th className="px-4 py-3 text-right">Thao Tác Lễ Tân</th>
          </tr>
        </TableHeader>
        <TableBody className="divide-y divide-cream-200 text-ink-700">
          {folios.length === 0 ? (
            <tr>
              <td colSpan={8} className="p-8 text-center text-ink-400">
                Chưa có Folio lưu trú nào được tạo.
              </td>
            </tr>
          ) : (
            folios.map((f) => {
              const isClosed = f.status === 'CLOSED';
              const balance = f.balance ?? 0;

              return (
                <tr key={f.id} className="hover:bg-cream-50/80 transition-colors text-xs">
                  <td className="px-4 py-3">
                    <span className="font-mono font-bold text-navy-900 bg-cream-100 px-2.5 py-1 rounded-md border border-cream-300">
                      {f.folioNumber}
                    </span>
                  </td>

                  <td className="px-4 py-3">
                    <div className="font-bold text-navy-900">{f.contactName}</div>
                    <div className="text-[11px] text-ink-500">{f.contactPhone}</div>
                  </td>

                  <td className="px-4 py-3">
                    {f.roomNumber ? (
                      <span className="font-bold text-emerald-800 bg-emerald-50 px-2.5 py-1 rounded-md border border-emerald-200">
                        Phòng {f.roomNumber}
                      </span>
                    ) : (
                      <span className="text-amber-600 italic bg-amber-50 px-2 py-0.5 rounded">
                        Đang sắp xếp
                      </span>
                    )}
                  </td>

                  <td className="px-4 py-3 text-right font-semibold text-red-600">
                    {formatVnd(f.totalDebit ?? 0)}
                  </td>

                  <td className="px-4 py-3 text-right font-semibold text-emerald-600">
                    {formatVnd(f.totalCredit ?? 0)}
                  </td>

                  <td className="px-4 py-3 text-right">
                    <span className={`font-black text-sm ${balance > 0 ? 'text-amber-600' : 'text-emerald-700'}`}>
                      {formatVnd(balance)}
                    </span>
                  </td>

                  <td className="px-4 py-3 text-center">
                    <span
                      className={`px-2.5 py-1 text-[11px] font-bold rounded-full border ${
                        isClosed
                          ? 'bg-gray-100 text-gray-700 border-gray-300'
                          : 'bg-emerald-100 text-emerald-800 border-emerald-300'
                      }`}
                    >
                      {isClosed ? 'ĐÃ ĐÓNG' : 'ĐANG MỞ'}
                    </span>
                  </td>

                  <td className="px-4 py-3 text-right whitespace-nowrap">
                    <div className="flex justify-end items-center gap-1.5">
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => onViewDetail(f)}
                        className="text-navy-900 border-cream-300 hover:bg-cream-100 flex items-center gap-1 text-[11px]"
                      >
                        <Eye size={13} /> Chi tiết
                      </Button>

                      {!isClosed && (
                        <Button
                          size="sm"
                          onClick={() => onSettle(f)}
                          className="bg-emerald-600 hover:bg-emerald-700 text-white flex items-center gap-1 text-[11px]"
                        >
                          <CheckCircle size={13} /> Quyết toán
                        </Button>
                      )}
                    </div>
                  </td>
                </tr>
              );
            })
          )}
        </TableBody>
      </Table>
    </div>
  );
}
