/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { BookOpen, RefreshCw } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import Pagination from '@/components/common/Pagination';
import { useConfirm } from '@/components/common/ConfirmModal';
import { folioService } from '@/services/folioService';
import { getErrorMessage } from '@/services/http';
import type { FolioItem } from '@/types/folio.interface';
import { FolioFilterBar } from '@/components/admin/folio/FolioFilterBar';
import { FolioTable } from '@/components/admin/folio/FolioTable';
import { FolioDetailModal } from '@/components/admin/folio/FolioDetailModal';
import { FolioPaymentModal } from '@/components/admin/folio/FolioPaymentModal';

const PAGE_SIZE = 10;

export default function FolioPage() {
  const [searchParams] = useSearchParams();
  const { confirm, confirmModal } = useConfirm();
  const [folios, setFolios] = useState<FolioItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [loaded, setLoaded] = useState(false);

  // Pagination & Filter state
  const [page, setPage] = useState(0);
  const [searchInput, setSearchInput] = useState(() => searchParams.get('search') ?? '');
  const [search, setSearch] = useState(() => searchParams.get('search') ?? '');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');

  // Modal states
  const [selectedFolio, setSelectedFolio] = useState<FolioItem | null>(null);
  const [folioToSettle, setFolioToSettle] = useState<FolioItem | null>(null);

  // Đồng bộ URL query param khi người dùng chuyển trang từ bên ngoài sang
  useEffect(() => {
    const query = searchParams.get('search');
    if (query !== null) {
      setSearchInput(query);
      setSearch(query.trim());
      setPage(0);
    }
  }, [searchParams]);

  // Debounce search input 400ms giống bên đặt phòng & check-in
  useEffect(() => {
    const timer = setTimeout(() => {
      setSearch(searchInput.trim());
      setPage(0);
    }, 400);
    return () => clearTimeout(timer);
  }, [searchInput]);

  const handleStatusFilterChange = (value: string) => {
    setStatusFilter(value);
    setPage(0);
  };

  const loadData = useCallback(async () => {
    try {
      setLoading(true);
      const data = await folioService.layTatCaFolioAdmin();
      setFolios(data);
      setLoaded(true);

      // Nếu đang mở modal chi tiết thì cập nhật lại thông tin mới nhất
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

  const handleSettle = async (folio: FolioItem) => {
    const balance = folio.balance ?? 0;
    if (balance > 0) {
      // Thiếu tiền -> hiển thị modal thanh toán QR / chuyển khoản SePay
      setSelectedFolio(null);
      setFolioToSettle(folio);
    } else {
      const ok = await confirm({
        title: 'Quyết toán & đóng Folio?',
        description: (
          <>
            Xác nhận quyết toán toàn bộ và <b>ĐÓNG {folio.folioNumber}</b>. Sau khi đóng sẽ không ghi thêm giao dịch được nữa.
          </>
        ),
        confirmLabel: 'Quyết toán & đóng',
      });
      if (!ok) return;
      try {
        await folioService.thanhToanQuyetToanFolio(folio.id);
        toast.success(`Đã quyết toán & đóng Folio #${folio.folioNumber} thành công!`);
        setSelectedFolio(null);
        await loadData();
      } catch (err) {
        toast.error(getErrorMessage(err));
      }
    }
  };

  // Filtered folios
  const filteredFolios = useMemo(() => {
    const rawQuery = search.trim();
    const normalizeSearch = (text: string | null | undefined): string => {
      if (!text) return '';
      return text
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase()
        .trim();
    };

    if (!rawQuery) {
      return statusFilter === 'ALL'
        ? folios
        : folios.filter((folioItem) => folioItem.status === statusFilter);
    }

    const normQuery = normalizeSearch(rawQuery);
    const digitsQuery = rawQuery.replace(/\D/g, '');

    return folios.filter((folioItem) => {
      // 1. Tên khách hàng (hỗ trợ cả có dấu và không dấu tiếng Việt)
      const nameNorm = normalizeSearch(folioItem.contactName);
      const nameMatch = nameNorm.includes(normQuery);

      // 2. Số điện thoại (tìm theo chuỗi hoặc số liên tiếp)
      const phoneRaw = folioItem.contactPhone || '';
      const phoneDigits = phoneRaw.replace(/\D/g, '');
      const phoneMatch =
        phoneRaw.toLowerCase().includes(normQuery) ||
        (digitsQuery.length >= 3 && phoneDigits.includes(digitsQuery));

      // 3. Số phòng / Mã phòng (hỗ trợ 101, P101, Phòng 101, DGV-T2, v.v.)
      const roomRaw = folioItem.roomNumber || '';
      const roomNorm = normalizeSearch(roomRaw);
      const roomMatch =
        roomNorm.includes(normQuery) ||
        normalizeSearch(`Phòng ${roomRaw}`).includes(normQuery) ||
        (normQuery.startsWith('phong ') && roomNorm.includes(normQuery.replace('phong ', '').trim())) ||
        (normQuery.startsWith('p') && roomNorm.includes(normQuery.substring(1).trim()));

      // 4. Mã Folio & Mã Đơn đặt phòng
      const folioMatch = folioItem.folioNumber?.toLowerCase().includes(normQuery);
      const bookingMatch = normalizeSearch(folioItem.bookingCode).includes(normQuery);

      // 5. Mã & Tên Hạng phòng
      const hangPhongMatch =
        normalizeSearch(folioItem.hangPhongName).includes(normQuery) ||
        normalizeSearch(folioItem.hangPhongCode).includes(normQuery);

      const matchesSearch =
        nameMatch || phoneMatch || roomMatch || folioMatch || bookingMatch || hangPhongMatch;

      const matchesStatus =
        statusFilter === 'ALL' || folioItem.status === statusFilter;

      return matchesSearch && matchesStatus;
    });
  }, [folios, search, statusFilter]);

  const total = filteredFolios.length;
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const safePage = Math.min(page, Math.max(0, totalPages - 1));

  // Cắt đúng 10 bản ghi theo trang hiện tại
  const pagedFolios = useMemo(() => {
    const start = safePage * PAGE_SIZE;
    return filteredFolios.slice(start, start + PAGE_SIZE);
  }, [filteredFolios, safePage]);

  return (
    <div className="space-y-6 pb-12">
      {/* HEADER BANNER */}
      <div className="rounded-3xl bg-navy-900 p-6 text-white shadow-xl relative overflow-hidden">
        <div className="absolute right-0 top-0 h-full w-1/3 opacity-10 bg-linear-to-l from-gold-400 to-transparent pointer-events-none" />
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
        search={searchInput}
        onSearchChange={setSearchInput}
        statusFilter={statusFilter}
        onStatusFilterChange={handleStatusFilterChange}
      />

      {/* TABLE COMPONENT & PHÂN TRANG */}
      {loading && !loaded ? (
        <Loading label="Đang tải danh sách Folio lưu trú..." />
      ) : (
        <div aria-busy={loading} className={loading ? 'pointer-events-none opacity-60 transition-opacity space-y-4' : 'transition-opacity space-y-4'}>
          <FolioTable
            folios={pagedFolios}
            onViewDetail={(f) => setSelectedFolio(f)}
            onSettle={handleSettle}
          />

          {/* Phân trang chuẩn giống Đặt phòng & Check-in */}
          <Pagination page={safePage} size={PAGE_SIZE} total={total} onChange={setPage} />
        </div>
      )}

      {/* MODAL CHI TIẾT SỔ NỢ FOLIO */}
      {selectedFolio && (
        <FolioDetailModal
          folio={selectedFolio}
          onClose={() => setSelectedFolio(null)}
          onSettle={() => handleSettle(selectedFolio)}
        />
      )}

      {/* MODAL THANH TOÁN QUYẾT TOÁN FOLIO KHI THIẾU TIỀN */}
      <FolioPaymentModal
        folio={folioToSettle}
        onClose={() => setFolioToSettle(null)}
        onSuccess={async () => {
          setFolioToSettle(null);
          setSelectedFolio(null);
          await loadData();
        }}
      />

      {/* Render sau cùng để nằm trên modal chi tiết Folio */}
      {confirmModal}
    </div>
  );
}

