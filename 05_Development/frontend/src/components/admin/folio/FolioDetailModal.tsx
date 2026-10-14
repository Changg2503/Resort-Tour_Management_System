import { BookOpen, CheckCircle, PlusCircle, Printer, X } from 'lucide-react';
import Button from '@/components/common/Button';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import { Table, TableBody, TableHeader } from '@/components/ui/table';
import { formatVnd } from '@/lib/format';
import type { FolioItem } from '@/types/folio.interface';

interface FolioDetailModalProps {
  folio: FolioItem;
  onClose: () => void;
  onPostCharge: () => void;
  onSettle: () => void;
}

export function FolioDetailModal({
  folio,
  onClose,
  onPostCharge,
  onSettle,
}: FolioDetailModalProps) {
  const isClosed = folio.status === 'CLOSED';
  const balance = folio.balance ?? 0;

  return (
    <Dialog open onOpenChange={onClose}>
      <DialogContent className="max-w-3xl p-6 space-y-5">
        {/* HEADER */}
        <div className="flex items-center justify-between border-b border-cream-200 pb-3">
          <div className="flex items-center gap-2">
            <div className="p-2 rounded-xl bg-gold-500/10 text-gold-600 border border-gold-500/20">
              <BookOpen size={20} />
            </div>
            <div>
              <h2 className="text-xl font-black text-navy-900">
                Sổ Ghi Nợ Folio #{folio.folioNumber}
              </h2>
              <p className="text-xs text-ink-400">
                Đơn đặt phòng: <strong className="font-mono text-gold-700">#{folio.bookingCode}</strong> — Phòng: <strong className="text-navy-900">{folio.roomNumber || 'Chưa gán'}</strong>
              </p>
            </div>
          </div>
          <button onClick={onClose} className="text-ink-400 hover:text-navy-900 transition-colors">
            <X size={20} />
          </button>
        </div>

        {/* THÔNG TIN KHÁCH HÀNG & TỔNG TÀI KHOẢN */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
          <div className="p-3.5 rounded-xl bg-cream-50 border border-cream-200 space-y-1">
            <span className="text-ink-400 uppercase font-bold text-[10px]">Khách hàng lưu trú</span>
            <p className="font-bold text-navy-900 text-sm">{folio.contactName}</p>
            <p className="text-ink-500">{folio.contactPhone}</p>
          </div>

          <div className="p-3.5 rounded-xl bg-cream-50 border border-cream-200 space-y-1">
            <span className="text-ink-400 uppercase font-bold text-[10px]">Hạng phòng & Ngày mở</span>
            <p className="font-bold text-navy-900">{folio.hangPhongName || 'Tiêu chuẩn 5★'}</p>
            <p className="text-ink-500">Mở ngày: {folio.openedAt ? new Date(folio.openedAt).toLocaleDateString('vi-VN') : 'Mới tạo'}</p>
          </div>

          <div className="p-3.5 rounded-xl bg-navy-900 text-white space-y-1">
            <span className="text-gold-400 uppercase font-bold text-[10px]">Dư Nợ Hiện Tại (Balance)</span>
            <p className="font-serif text-xl font-black text-gold-400">
              {formatVnd(balance)}
            </p>
            <p className="text-[11px] text-ink-300">
              {isClosed ? 'Đã thanh toán đủ' : balance > 0 ? 'Cần thanh toán khi Check-out' : 'Đã thanh toán trước đủ / Dư tiền'}
            </p>
          </div>
        </div>

        {/* BẢNG LỊCH SỬ GIAO DỊCH (APPEND-ONLY LEDGER) */}
        <div className="space-y-2">
          <h4 className="text-xs font-bold uppercase tracking-wider text-navy-900">
            Nhật Ký Giao Dịch Folio (Append-only Ledger)
          </h4>

          <div className="rounded-xl border border-cream-200 overflow-hidden max-h-64 overflow-y-auto scroll-thin">
            <Table className="text-left text-xs">
              <TableHeader className="bg-cream-100/70 text-navy-900 font-bold sticky top-0">
                <tr>
                  <th className="px-3 py-2">Thời gian</th>
                  <th className="px-3 py-2">Loại phát sinh</th>
                  <th className="px-3 py-2">Nội dung / Mô tả</th>
                  <th className="px-3 py-2 text-right">Ghi Nợ (Debit +)</th>
                  <th className="px-3 py-2 text-right">Ghi Có (Credit -)</th>
                </tr>
              </TableHeader>
              <TableBody className="divide-y divide-cream-200">
                {folio.transactions.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="p-4 text-center text-ink-400 italic">
                      Chưa có giao dịch phát sinh nào trên Folio này.
                    </td>
                  </tr>
                ) : (
                  folio.transactions.map((tx) => {
                    const isDebit = tx.direction === 'DEBIT';
                    return (
                      <tr key={tx.id} className="hover:bg-cream-50">
                        <td className="px-3 py-2 text-ink-500 whitespace-nowrap">
                          {tx.postedAt ? new Date(tx.postedAt).toLocaleString('vi-VN') : tx.businessDate}
                        </td>
                        <td className="px-3 py-2 font-bold text-navy-900">
                          {tx.transactionType === 'ROOM' && 'Tiền phòng'}
                          {tx.transactionType === 'FNB' && 'Nhà hàng / Đồ ăn'}
                          {tx.transactionType === 'TOUR' && 'Tour trải nghiệm'}
                          {tx.transactionType === 'PAYMENT' && 'Thanh toán'}
                          {tx.transactionType === 'REFUND' && 'Hoàn tiền'}
                          {tx.transactionType === 'SERVICE_CHARGE' && 'Phí dịch vụ'}
                          {tx.transactionType === 'VAT' && 'Thuế VAT'}
                          {tx.transactionType === 'ADJUSTMENT' && 'Điều chỉnh'}
                        </td>
                        <td className="px-3 py-2 text-ink-700">{tx.description}</td>
                        <td className="px-3 py-2 text-right font-bold text-red-600">
                          {isDebit ? formatVnd(tx.amount) : '—'}
                        </td>
                        <td className="px-3 py-2 text-right font-bold text-emerald-600">
                          {!isDebit ? formatVnd(tx.amount) : '—'}
                        </td>
                      </tr>
                    );
                  })
                )}
              </TableBody>
            </Table>
          </div>
        </div>

        {/* SUMMARY STATS */}
        <div className="flex justify-between items-center text-xs p-3 rounded-xl bg-cream-50 border border-cream-200 font-semibold text-navy-900">
          <div>
            <span>Tổng ghi nợ (Debit): </span>
            <strong className="text-red-600">{formatVnd(folio.totalDebit ?? 0)}</strong>
          </div>
          <div>
            <span>Đã thanh toán (Credit): </span>
            <strong className="text-emerald-600">{formatVnd(folio.totalCredit ?? 0)}</strong>
          </div>
          <div>
            <span>Dư nợ Folio: </span>
            <strong className="text-gold-700 text-sm font-black">{formatVnd(balance)}</strong>
          </div>
        </div>

        {/* ACTION BUTTONS */}
        <div className="flex flex-wrap justify-between items-center gap-3 pt-2">
          <Button variant="outline" size="sm" onClick={() => window.print()} className="flex items-center gap-1 text-xs">
            <Printer size={15} /> In Bảng Kê Folio
          </Button>

          <div className="flex items-center gap-2">
            {!isClosed && (
              <>
                <Button
                  size="sm"
                  onClick={onPostCharge}
                  className="bg-gold-600 hover:bg-gold-700 text-navy-950 font-bold flex items-center gap-1 text-xs"
                >
                  <PlusCircle size={15} /> Ghi nợ dịch vụ
                </Button>
                <Button
                  size="sm"
                  onClick={onSettle}
                  className="bg-emerald-600 hover:bg-emerald-700 text-white font-bold flex items-center gap-1 text-xs"
                >
                  <CheckCircle size={15} /> Quyết toán & Đóng Folio
                </Button>
              </>
            )}
            <Button variant="outline" size="sm" onClick={onClose} className="text-xs">
              Đóng
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
