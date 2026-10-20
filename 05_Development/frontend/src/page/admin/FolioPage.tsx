/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { BookOpen, RefreshCw } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import { folioService } from '@/services/folioService';
import { getErrorMessage } from '@/services/http';
import type { FolioItem, FolioPostChargePayload } from '@/types/folio.interface';
import { FolioFilterBar } from '@/components/admin/folio/FolioFilterBar';
import { FolioTable } from '@/components/admin/folio/FolioTable';
import { FolioDetailModal } from '@/components/admin/folio/FolioDetailModal';
import { FolioPostChargeModal } from '@/components/admin/folio/FolioPostChargeModal';

export default function FolioPage() {
  const [folios, setFolios] = useState<FolioItem[]>([]);
  const [loading, setLoading] = useState(true);

  // Search & Filter state
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');

  // Modal states
  const [selectedFolio, setSelectedFolio] = useState<FolioItem | null>(null);
  const [postChargeFolio, setPostChargeFolio] = useState<FolioItem | null>(null);

  const loadData = useCallback(async () => {
    try {
      setLoading(true);
      const data = await folioService.layTatCaFolioAdmin();
      setFolios(data);

      // Nếu đang mở modal chi tiết thì cập nhật lại thông tin mới nhất (functional update -> không đọc state cũ trong closure)
      setSelectedFolio((current) =>
        current ? (data.find((folio) => folio.id === current.id) ?? current) : current
      );
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handlePostCharge = async (payload: FolioPostChargePayload) => {
    if (!postChargeFolio) return;
    try {
      await folioService.ghiNoFolio(postChargeFolio.id, payload);
      toast.success(`Đã ghi nợ ${payload.description} vào Folio #${postChargeFolio.folioNumber}`);
      await loadData();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  const handleSettle = async (folio: FolioItem) => {
    if (!window.confirm(`Xác nhận quyết toán toàn bộ dư nợ và ĐÓNG Folio #${folio.folioNumber}?`)) {
      return;
    }
    try {
      await folioService.thanhToanQuyetToanFolio(folio.id);
      toast.success(`Đã quyết toán & đóng Folio #${folio.folioNumber} thành công!`);
      await loadData();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  // Filtered folios
  const filteredFolios = folios.filter((f) => {
    const matchesSearch =
      search.trim() === '' ||
      f.folioNumber?.toLowerCase().includes(search.toLowerCase()) ||
      f.bookingCode?.toLowerCase().includes(search.toLowerCase()) ||
      f.contactName?.toLowerCase().includes(search.toLowerCase()) ||
      f.contactPhone?.toLowerCase().includes(search.toLowerCase()) ||
      f.roomNumber?.toLowerCase().includes(search.toLowerCase());

    const matchesStatus =
      statusFilter === 'ALL' || f.status === statusFilter;

    return matchesSearch && matchesStatus;
  });

  if (loading && folios.length === 0) return <Loading label="Đang tải danh sách Folio lưu trú..." />;

  return (
    <div className="space-y-6 pb-12">
      {/* HEADER BANNER */}
      <div className="rounded-3xl bg-navy-900 p-6 text-white shadow-xl relative overflow-hidden">
        <div className="absolute right-0 top-0 h-full w-1/3 opacity-10 bg-gradient-to-l from-gold-400 to-transparent pointer-events-none" />
        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <span className="flex items-center gap-1 rounded-full bg-gold-500/20 px-3 py-1 text-xs font-bold text-gold-400 border border-gold-500/30">
                <BookOpen size={14} /> GUEST FOLIO LEDGER MANAGEMENT
              </span>
              <span className="text-xs text-ink-300">Phúc Nguyên Luxury Resort 5★</span>
            </div>
            <h1 className="mt-2 text-2xl font-black text-white sm:text-3xl">
              Quản Lý Hóa Đơn & Sổ Nợ Folio
            </h1>
            <p className="mt-1 text-xs text-ink-300">
              Quản lý sổ ghi nợ cá nhân cho khách nghỉ dưỡng đã Check-in (không áp dụng cho khách vãng lai mua lẻ tour / nhà hàng)
            </p>
          </div>

          <div className="flex items-center gap-3">
            <Button onClick={loadData} variant="outline" className="bg-white/10 hover:bg-white/20 text-white border-white/20 text-xs flex items-center gap-1.5 font-bold px-4 py-2 rounded-xl transition-all shadow-sm">
              <RefreshCw size={14} /> Tải lại dữ liệu
            </Button>
          </div>
        </div>
      </div>

      {/* FILTER BAR */}
      <FolioFilterBar
        search={search}
        onSearchChange={setSearch}
        statusFilter={statusFilter}
        onStatusFilterChange={setStatusFilter}
      />

      {/* TABLE COMPONENT */}
      <FolioTable
        folios={filteredFolios}
        onViewDetail={(f) => setSelectedFolio(f)}
        onPostCharge={(f) => setPostChargeFolio(f)}
        onSettle={handleSettle}
      />

      {/* MODAL CHI TIẾT SỔ NỢ FOLIO */}
      {selectedFolio && (
        <FolioDetailModal
          folio={selectedFolio}
          onClose={() => setSelectedFolio(null)}
          onPostCharge={() => {
            setPostChargeFolio(selectedFolio);
          }}
          onSettle={() => handleSettle(selectedFolio)}
        />
      )}

      {/* MODAL GHI NỢ PHÍ MỚI VÀO FOLIO */}
      {postChargeFolio && (
        <FolioPostChargeModal
          folio={postChargeFolio}
          onClose={() => setPostChargeFolio(null)}
          onSubmit={handlePostCharge}
        />
      )}
    </div>
  );
}
