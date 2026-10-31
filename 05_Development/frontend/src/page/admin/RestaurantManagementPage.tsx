/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useMemo, useState } from 'react';
import type { FormEvent, ReactNode } from 'react';
import { Clock, Edit3, FolderCog, Plus, Search, Trash2 } from 'lucide-react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import Modal from '@/components/common/Modal';
import Pagination from '@/components/common/Pagination';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { Input, Select, Textarea } from '@/components/common/Field';
import { useConfirm } from '@/components/common/ConfirmModal';
import { Table, TableBody, TableHeader } from '@/components/ui/table';
import { restaurantService } from '@/services/restaurantService';
import { getErrorMessage, getFieldErrors } from '@/services/http';
import { formatVnd } from '@/lib/format';
import type {
  BanAnRequest,
  BanAnResponse,
  MonAnRequest,
  MonAnResponse,
  NhomMonAnRequest,
  NhomMonAnResponse,
} from '@/types';

const MENU_PAGE_SIZE = 9;
const TABLE_PAGE_SIZE = 10;

type ActiveTab = 'tables' | 'menu';
type FieldErrors<T extends string> = Partial<Record<T, string>>;
type TableField = 'tableNumber' | 'capacity' | 'zone';
type CategoryField = 'name' | 'sortOrder';
type ItemField = 'nhomMonAnId' | 'code' | 'name' | 'description' | 'price' | 'imageUrl' | 'prepMinutes';

interface TableFormState {
  tableNumber: string;
  capacity: string;
  zone: string;
  isActive: boolean;
}

interface CategoryFormState {
  name: string;
  sortOrder: string;
  isActive: boolean;
}

interface ItemFormState {
  nhomMonAnId: string;
  code: string;
  name: string;
  description: string;
  price: string;
  imageUrl: string;
  prepMinutes: string;
  isAvailable: boolean;
}

export default function RestaurantManagementPage() {
  const [activeTab, setActiveTab] = useState<ActiveTab>('tables');
  const [tables, setTables] = useState<BanAnResponse[]>([]);
  const [categories, setCategories] = useState<NhomMonAnResponse[]>([]);
  const [items, setItems] = useState<MonAnResponse[]>([]);
  const [itemsTotal, setItemsTotal] = useState(0);
  const [itemsPage, setItemsPage] = useState(0);
  const [tablesLoading, setTablesLoading] = useState(true);
  const [menuLoading, setMenuLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [menuSearch, setMenuSearch] = useState('');
  const [debouncedMenuSearch, setDebouncedMenuSearch] = useState('');
  const [selectedCategoryId, setSelectedCategoryId] = useState('');

  const [tableFormOpen, setTableFormOpen] = useState(false);
  const [categoryFormOpen, setCategoryFormOpen] = useState(false);
  const [itemFormOpen, setItemFormOpen] = useState(false);
  const [categoryManagerOpen, setCategoryManagerOpen] = useState(false);
  const [editingTable, setEditingTable] = useState<BanAnResponse | null>(null);
  const [editingCategory, setEditingCategory] = useState<NhomMonAnResponse | null>(null);
  const [editingItem, setEditingItem] = useState<MonAnResponse | null>(null);

  const [tableForm, setTableForm] = useState<TableFormState>(emptyTableForm);
  const [categoryForm, setCategoryForm] = useState<CategoryFormState>(emptyCategoryForm);
  const [itemForm, setItemForm] = useState<ItemFormState>(() => emptyItemForm(''));
  const [tableErrors, setTableErrors] = useState<FieldErrors<TableField>>({});
  const [categoryErrors, setCategoryErrors] = useState<FieldErrors<CategoryField>>({});
  const [itemErrors, setItemErrors] = useState<FieldErrors<ItemField>>({});
  const { confirm, confirmModal } = useConfirm();

  const activeCategories = useMemo(() => categories.filter((category) => category.isActive), [categories]);

  const loadTables = useCallback(async () => {
    setTablesLoading(true);
    try {
      const data = await restaurantService.listAdminTables();
      setTables(data ?? []);
    } catch (err) {
      toast.error(getErrorMessage(err));
      setTables([]);
    } finally {
      setTablesLoading(false);
    }
  }, []);

  const loadMenu = useCallback(async (page = itemsPage) => {
    setMenuLoading(true);
    try {
      const [categoryData, itemData] = await Promise.all([
        restaurantService.listAdminCategories(),
        restaurantService.listAdminMenuItems({
          keyword: debouncedMenuSearch,
          groupId: selectedCategoryId,
          page,
          size: MENU_PAGE_SIZE,
        }),
      ]);
      setCategories(categoryData ?? []);
      setItems(itemData.content ?? []);
      setItemsTotal(itemData.totalElements ?? 0);
      return itemData;
    } catch (err) {
      toast.error(getErrorMessage(err));
      setCategories([]);
      setItems([]);
      setItemsTotal(0);
      return null;
    } finally {
      setMenuLoading(false);
    }
  }, [debouncedMenuSearch, itemsPage, selectedCategoryId]);

  useEffect(() => {
    void loadTables();
  }, [loadTables]);

  useEffect(() => {
    void loadMenu();
  }, [loadMenu]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedMenuSearch(menuSearch.trim());
    }, 350);
    return () => window.clearTimeout(timer);
  }, [menuSearch]);

  useEffect(() => {
    if (selectedCategoryId && !categories.some((category) => category.id === selectedCategoryId && category.isActive)) {
      setSelectedCategoryId('');
      if (itemsPage !== 0) setItemsPage(0);
    }
  }, [categories, itemsPage, selectedCategoryId]);

  const refreshMenuAfterMutation = async () => {
    const pageData = await loadMenu();
    if (!pageData || pageData.totalPages === 0) return;
    const lastPage = pageData.totalPages - 1;
    if (itemsPage > lastPage) {
      setItemsPage(lastPage);
    }
  };

  const handleMenuSearchChange = (value: string) => {
    setMenuSearch(value);
    if (itemsPage !== 0) setItemsPage(0);
  };

  const handleCategoryFilterChange = (categoryId: string) => {
    setSelectedCategoryId(categoryId);
    if (itemsPage !== 0) setItemsPage(0);
  };

  const openTableForm = (row: BanAnResponse | null) => {
    setEditingTable(row);
    setTableForm(row ? tableToForm(row) : emptyTableForm);
    setTableErrors({});
    setTableFormOpen(true);
  };

  const openCategoryForm = (row: NhomMonAnResponse | null) => {
    setEditingCategory(row);
    setCategoryForm(row ? categoryToForm(row) : emptyCategoryForm);
    setCategoryErrors({});
    setCategoryFormOpen(true);
  };

  const openItemForm = (row: MonAnResponse | null) => {
    setEditingItem(row);
    setItemForm(row ? itemToForm(row) : emptyItemForm(activeCategories[0]?.id ?? categories[0]?.id ?? ''));
    setItemErrors({});
    setItemFormOpen(true);
  };

  const handleTableSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const nextErrors = validateTable(tableForm);
    setTableErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;

    setSubmitting(true);
    try {
      const payload = toTablePayload(tableForm);
      if (editingTable) {
        await restaurantService.updateTable(editingTable.id, payload);
        toast.success('Đã cập nhật bàn ăn');
      } else {
        await restaurantService.createTable(payload);
        toast.success('Đã thêm bàn ăn');
      }
      setTableFormOpen(false);
      await loadTables();
    } catch (err) {
      setTableErrors(getFieldErrors(err));
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleCategorySubmit = async (event: FormEvent) => {
    event.preventDefault();
    const nextErrors = validateCategory(categoryForm);
    setCategoryErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;

    setSubmitting(true);
    try {
      const payload = toCategoryPayload(categoryForm);
      if (editingCategory) {
        await restaurantService.updateCategory(editingCategory.id, payload);
        toast.success('Đã cập nhật nhóm món');
      } else {
        await restaurantService.createCategory(payload);
        toast.success('Đã thêm nhóm món');
      }
      setCategoryFormOpen(false);
      await refreshMenuAfterMutation();
    } catch (err) {
      setCategoryErrors(getFieldErrors(err));
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleItemSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const nextErrors = validateItem(itemForm);
    setItemErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;

    setSubmitting(true);
    try {
      const payload = toItemPayload(itemForm);
      if (editingItem) {
        await restaurantService.updateMenuItem(editingItem.id, payload);
        toast.success('Đã cập nhật món ăn');
      } else {
        await restaurantService.createMenuItem(payload);
        toast.success('Đã thêm món ăn');
      }
      setItemFormOpen(false);
      await refreshMenuAfterMutation();
    } catch (err) {
      setItemErrors(getFieldErrors(err));
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const toggleTable = async (row: BanAnResponse) => {
    try {
      await restaurantService.updateTable(row.id, {
        tableNumber: row.tableNumber,
        capacity: row.capacity,
        zone: row.zone,
        isActive: !row.isActive,
      });
      toast.success(row.isActive ? 'Đã tắt bàn ăn' : 'Đã kích hoạt bàn ăn');
      await loadTables();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  const toggleCategory = async (row: NhomMonAnResponse) => {
    try {
      await restaurantService.updateCategory(row.id, {
        name: row.name,
        sortOrder: row.sortOrder,
        isActive: !row.isActive,
      });
      toast.success(row.isActive ? 'Đã ẩn nhóm món' : 'Đã kích hoạt nhóm món');
      await refreshMenuAfterMutation();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  const toggleItem = async (row: MonAnResponse) => {
    try {
      await restaurantService.updateMenuItem(row.id, {
        nhomMonAnId: row.nhomMonAnId,
        code: row.code,
        name: row.name,
        description: row.description,
        price: row.price,
        imageUrl: row.imageUrl,
        prepMinutes: row.prepMinutes,
        isAvailable: !row.isAvailable,
      });
      toast.success(row.isAvailable ? 'Đã chuyển món sang hết/không bán' : 'Đã mở bán món');
      await refreshMenuAfterMutation();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  const deleteTable = async (row: BanAnResponse) => {
    const ok = await confirm({
      title: `Xóa bàn ${row.tableNumber}?`,
      description: 'Hệ thống chỉ cho xóa bàn chưa có lịch sử đặt bàn. Nếu đã được sử dụng, hãy chuyển bàn sang tạm tắt.',
      confirmLabel: 'Xóa bàn',
      tone: 'danger',
    });
    if (!ok) return;
    try {
      await restaurantService.deleteTable(row.id);
      toast.success('Đã xóa bàn ăn');
      await loadTables();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  const deleteCategory = async (row: NhomMonAnResponse) => {
    const ok = await confirm({
      title: `Xóa nhóm ${row.name}?`,
      description: 'Hệ thống sẽ từ chối nếu nhóm đang có món ăn. Màn hình này không tự động xóa các món liên quan.',
      confirmLabel: 'Xóa nhóm',
      tone: 'danger',
    });
    if (!ok) return;
    try {
      await restaurantService.deleteCategory(row.id);
      toast.success('Đã xóa nhóm món');
      await refreshMenuAfterMutation();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  const deleteItem = async (row: MonAnResponse) => {
    const ok = await confirm({
      title: `Xóa món ${row.code}?`,
      description:
        'Hệ thống sẽ từ chối nếu món đã xuất hiện trong đơn cũ. Khi cần giữ lịch sử, hãy chuyển món sang hết/không bán.',
      confirmLabel: 'Xóa món',
      tone: 'danger',
    });
    if (!ok) return;
    try {
      await restaurantService.deleteMenuItem(row.id);
      toast.success('Đã xóa món ăn');
      await refreshMenuAfterMutation();
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      {confirmModal}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Quản lý nhà hàng</h1>
        </div>
        <div className="flex flex-wrap gap-2">{activeTab === 'tables' ? <Button onClick={() => openTableForm(null)}>+ Thêm bàn</Button> : null}</div>
      </div>

      <div className="inline-flex rounded-xl bg-white p-1 shadow-soft ring-1 ring-cream-200">
        <TabButton active={activeTab === 'tables'} onClick={() => setActiveTab('tables')}>
          Bàn ăn
        </TabButton>
        <TabButton active={activeTab === 'menu'} onClick={() => setActiveTab('menu')}>
          Thực đơn
        </TabButton>
      </div>

      {activeTab === 'tables' ? (
        <TablesPanel rows={tables} loading={tablesLoading} onEdit={openTableForm} onToggle={toggleTable} onDelete={deleteTable} />
      ) : (
        <MenuPanel
          categories={categories}
          items={items}
          itemsTotal={itemsTotal}
          itemsPage={itemsPage}
          loading={menuLoading}
          menuSearch={menuSearch}
          selectedCategoryId={selectedCategoryId}
          onMenuSearchChange={handleMenuSearchChange}
          onCategoryFilterChange={handleCategoryFilterChange}
          onOpenCategoryManager={() => setCategoryManagerOpen(true)}
          onCreateItem={() => openItemForm(null)}
          onItemsPageChange={setItemsPage}
          onEditItem={openItemForm}
          onToggleItem={toggleItem}
          onDeleteItem={deleteItem}
        />
      )}

      <Modal
        open={tableFormOpen}
        title={editingTable ? 'Sửa bàn ăn' : 'Thêm bàn ăn'}
        onClose={() => setTableFormOpen(false)}
        size="sm"
        footer={
          <>
            <Button variant="outline" onClick={() => setTableFormOpen(false)}>
              Hủy
            </Button>
            <Button onClick={handleTableSubmit} loading={submitting}>
              Lưu
            </Button>
          </>
        }
      >
        <form id="table-form" className="space-y-4" onSubmit={handleTableSubmit}>
          <Input
            label="Số bàn"
            required
            value={tableForm.tableNumber}
            error={tableErrors.tableNumber}
            onChange={(event) => setTableForm((prev) => ({ ...prev, tableNumber: event.target.value }))}
          />
          <Input
            label="Sức chứa"
            required
            type="number"
            min={1}
            value={tableForm.capacity}
            error={tableErrors.capacity}
            onChange={(event) => setTableForm((prev) => ({ ...prev, capacity: event.target.value }))}
          />
          <Input
            label="Khu vực"
            value={tableForm.zone}
            error={tableErrors.zone}
            onChange={(event) => setTableForm((prev) => ({ ...prev, zone: event.target.value }))}
          />
          <CheckboxField
            checked={tableForm.isActive}
            label="Bàn đang hoạt động"
            onChange={(checked) => setTableForm((prev) => ({ ...prev, isActive: checked }))}
          />
        </form>
      </Modal>

      <Modal
        open={categoryFormOpen}
        title={editingCategory ? 'Sửa nhóm món' : 'Thêm nhóm món'}
        onClose={() => setCategoryFormOpen(false)}
        size="sm"
        footer={
          <>
            <Button variant="outline" onClick={() => setCategoryFormOpen(false)}>
              Hủy
            </Button>
            <Button onClick={handleCategorySubmit} loading={submitting}>
              Lưu
            </Button>
          </>
        }
      >
        <form className="space-y-4" onSubmit={handleCategorySubmit}>
          <Input
            label="Tên nhóm"
            required
            value={categoryForm.name}
            error={categoryErrors.name}
            onChange={(event) => setCategoryForm((prev) => ({ ...prev, name: event.target.value }))}
          />
          <Input
            label="Thứ tự hiển thị"
            type="number"
            min={0}
            value={categoryForm.sortOrder}
            error={categoryErrors.sortOrder}
            onChange={(event) => setCategoryForm((prev) => ({ ...prev, sortOrder: event.target.value }))}
          />
          <CheckboxField
            checked={categoryForm.isActive}
            label="Nhóm đang hoạt động"
            onChange={(checked) => setCategoryForm((prev) => ({ ...prev, isActive: checked }))}
          />
        </form>
      </Modal>

      <Modal
        open={itemFormOpen}
        title={editingItem ? 'Sửa món ăn' : 'Thêm món ăn'}
        onClose={() => setItemFormOpen(false)}
        size="lg"
        footer={
          <>
            <Button variant="outline" onClick={() => setItemFormOpen(false)}>
              Hủy
            </Button>
            <Button onClick={handleItemSubmit} loading={submitting}>
              Lưu
            </Button>
          </>
        }
      >
        <form className="grid gap-4 md:grid-cols-2" onSubmit={handleItemSubmit}>
          <Select
            label="Nhóm món"
            required
            value={itemForm.nhomMonAnId}
            error={itemErrors.nhomMonAnId}
            onChange={(event) => setItemForm((prev) => ({ ...prev, nhomMonAnId: event.target.value }))}
          >
            <option value="">Chọn nhóm món</option>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name} {!category.isActive ? '(ngừng hiển thị)' : ''}
              </option>
            ))}
          </Select>
          <Input
            label="Mã món"
            required
            value={itemForm.code}
            error={itemErrors.code}
            onChange={(event) => setItemForm((prev) => ({ ...prev, code: event.target.value }))}
          />
          <Input
            label="Tên món"
            required
            value={itemForm.name}
            error={itemErrors.name}
            onChange={(event) => setItemForm((prev) => ({ ...prev, name: event.target.value }))}
          />
          <Input
            label="Giá (VNĐ)"
            required
            type="number"
            min={1}
            step={1}
            inputMode="numeric"
            value={itemForm.price}
            error={itemErrors.price}
            onChange={(event) => setItemForm((prev) => ({ ...prev, price: event.target.value }))}
          />
          <Input
            label="URL ảnh"
            value={itemForm.imageUrl}
            error={itemErrors.imageUrl}
            onChange={(event) => setItemForm((prev) => ({ ...prev, imageUrl: event.target.value }))}
          />
          <Input
            label="Thời gian chuẩn bị (phút)"
            type="number"
            min={5}
            value={itemForm.prepMinutes}
            error={itemErrors.prepMinutes}
            onChange={(event) => setItemForm((prev) => ({ ...prev, prepMinutes: event.target.value }))}
          />
          <div className="md:col-span-2">
            <Textarea
              label="Mô tả"
              value={itemForm.description}
              error={itemErrors.description}
              onChange={(event) => setItemForm((prev) => ({ ...prev, description: event.target.value }))}
            />
          </div>
          <div className="md:col-span-2">
            <CheckboxField
              checked={itemForm.isAvailable}
              label="Món đang bán"
              onChange={(checked) => setItemForm((prev) => ({ ...prev, isAvailable: checked }))}
            />
          </div>
        </form>
      </Modal>

      <Modal
        open={categoryManagerOpen}
        title="Quản lý nhóm món"
        onClose={() => setCategoryManagerOpen(false)}
        size="lg"
        footer={
          <>
            <Button variant="outline" onClick={() => setCategoryManagerOpen(false)}>
              Đóng
            </Button>
            <Button onClick={() => openCategoryForm(null)}>
              <Plus size={16} aria-hidden="true" />
              Thêm nhóm món
            </Button>
          </>
        }
      >
        <CategoryManager
          categories={categories}
          onEditCategory={openCategoryForm}
          onToggleCategory={toggleCategory}
          onDeleteCategory={deleteCategory}
        />
      </Modal>
    </div>
  );
}

function TablesPanel({
  rows,
  loading,
  onEdit,
  onToggle,
  onDelete,
}: {
  rows: BanAnResponse[];
  loading: boolean;
  onEdit: (row: BanAnResponse) => void;
  onToggle: (row: BanAnResponse) => void;
  onDelete: (row: BanAnResponse) => void;
}) {
  const [search, setSearch] = useState('');
  const [selectedZone, setSelectedZone] = useState('');
  const [page, setPage] = useState(0);

  const zones = useMemo(() => {
    const uniqueZones = new Map<string, string>();
    rows.forEach((row) => {
      const zone = row.zone?.trim();
      if (zone) uniqueZones.set(zone.toLocaleLowerCase('vi-VN'), zone);
    });
    return [...uniqueZones.values()].sort((left, right) => left.localeCompare(right, 'vi-VN', { sensitivity: 'base' }));
  }, [rows]);

  const filteredRows = useMemo(() => {
    const keyword = search.trim().toLocaleLowerCase('vi-VN');
    const normalizedZone = selectedZone.toLocaleLowerCase('vi-VN');
    return rows
      .filter((row) => {
        const rowZone = row.zone?.trim() ?? '';
        const matchesZone = !normalizedZone || rowZone.toLocaleLowerCase('vi-VN') === normalizedZone;
        const matchesKeyword = !keyword
          || row.tableNumber.toLocaleLowerCase('vi-VN').includes(keyword);
        return matchesZone && matchesKeyword;
      })
      .sort((left, right) => {
        const zoneComparison = (left.zone?.trim() ?? '').localeCompare(
          right.zone?.trim() ?? '',
          'vi-VN',
          { sensitivity: 'base' },
        );
        return zoneComparison || left.tableNumber.localeCompare(right.tableNumber, 'vi-VN', { numeric: true, sensitivity: 'base' });
      });
  }, [rows, search, selectedZone]);

  const totalPages = Math.max(1, Math.ceil(filteredRows.length / TABLE_PAGE_SIZE));
  const visibleRows = filteredRows.slice(page * TABLE_PAGE_SIZE, (page + 1) * TABLE_PAGE_SIZE);

  useEffect(() => {
    setPage((currentPage) => Math.min(currentPage, totalPages - 1));
  }, [totalPages]);

  const handleSearchChange = (value: string) => {
    setSearch(value);
    setPage(0);
  };

  const handleZoneChange = (value: string) => {
    setSelectedZone(value);
    setPage(0);
  };

  if (loading) return <Loading />;
  if (rows.length === 0) {
    return <EmptyState title="Chưa có bàn ăn" description="Thêm bàn để quản trị viên có thể quản lý sức chứa và khu vực." />;
  }

  return (
    <div className="space-y-4">
      <div className="rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200">
        <div className="flex flex-wrap gap-3">
          <Input
            aria-label="Tìm kiếm số bàn"
            placeholder="Tìm kiếm số bàn..."
            value={search}
            icon={<Search size={16} aria-hidden="true" />}
            onChange={(event) => handleSearchChange(event.target.value)}
            className="min-w-64"
          />
          <Select
            aria-label="Lọc khu vực"
            value={selectedZone}
            onChange={(event) => handleZoneChange(event.target.value)}
            className="min-w-56"
          >
            <option value="">Tất cả khu vực</option>
            {zones.map((zone) => (
              <option key={zone} value={zone}>
                {zone}
              </option>
            ))}
          </Select>
        </div>
      </div>

      {filteredRows.length === 0 ? (
        <EmptyState title="Không tìm thấy bàn phù hợp" description="Thử đổi từ khóa tìm kiếm hoặc chọn khu vực khác." />
      ) : (
        <Panel>
          <Table className="min-w-3xl text-left">
            <TableHeader className="text-[11px] uppercase tracking-wider text-ink-400">
              <tr>
                <Th>Số bàn</Th>
                <Th>Sức chứa</Th>
                <Th>Khu vực</Th>
                <Th>Trạng thái</Th>
                <Th className="text-right">Thao tác</Th>
              </tr>
            </TableHeader>
            <TableBody className="divide-y divide-cream-200">
              {visibleRows.map((row) => (
                <tr key={row.id} className="transition hover:bg-cream-50">
                  <Td>
                    <button className="font-black text-navy-900 underline-offset-2 hover:text-gold-700 hover:underline" onClick={() => onEdit(row)}>
                      {row.tableNumber}
                    </button>
                  </Td>
                  <Td>{row.capacity} khách</Td>
                  <Td>{row.zone || '-'}</Td>
                  <Td>{row.isActive ? <Badge tone="green">Đang dùng</Badge> : <Badge tone="slate">Tạm tắt</Badge>}</Td>
                  <Td className="text-right">
                    <ActionGroup>
                      <TableBtn onClick={() => onEdit(row)}>Sửa</TableBtn>
                      <TableBtn tone={row.isActive ? 'danger' : 'success'} onClick={() => onToggle(row)}>
                        {row.isActive ? 'Tắt' : 'Bật'}
                      </TableBtn>
                      <TableBtn tone="danger" onClick={() => onDelete(row)}>
                        Xóa
                      </TableBtn>
                    </ActionGroup>
                  </Td>
                </tr>
              ))}
            </TableBody>
          </Table>
          <div className="flex flex-wrap items-center justify-between gap-3 px-4 pb-4">
            <p className="text-sm font-semibold text-ink-500">Trang {page + 1} / {totalPages}</p>
            <Pagination page={page} size={TABLE_PAGE_SIZE} total={filteredRows.length} onChange={setPage} />
          </div>
        </Panel>
      )}
    </div>
  );
}

function MenuPanel({
  categories,
  items,
  itemsTotal,
  itemsPage,
  loading,
  menuSearch,
  selectedCategoryId,
  onMenuSearchChange,
  onCategoryFilterChange,
  onOpenCategoryManager,
  onCreateItem,
  onItemsPageChange,
  onEditItem,
  onToggleItem,
  onDeleteItem,
}: {
  categories: NhomMonAnResponse[];
  items: MonAnResponse[];
  itemsTotal: number;
  itemsPage: number;
  loading: boolean;
  menuSearch: string;
  selectedCategoryId: string;
  onMenuSearchChange: (value: string) => void;
  onCategoryFilterChange: (categoryId: string) => void;
  onOpenCategoryManager: () => void;
  onCreateItem: () => void;
  onItemsPageChange: (page: number) => void;
  onEditItem: (row: MonAnResponse) => void;
  onToggleItem: (row: MonAnResponse) => void;
  onDeleteItem: (row: MonAnResponse) => void;
}) {
  if (loading) return <Loading />;

  const activeCategories = categories.filter((category) => category.isActive);
  const hasMenuFilters = Boolean(menuSearch.trim() || selectedCategoryId);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200">
        <div className="flex min-w-64 flex-1 flex-wrap gap-3">
          <Input
            aria-label="Tìm kiếm món ăn"
            placeholder="Tìm kiếm món ăn..."
            value={menuSearch}
            icon={<Search size={16} aria-hidden="true" />}
            onChange={(event) => onMenuSearchChange(event.target.value)}
            className="min-w-64"
          />
          <Select
            aria-label="Lọc nhóm món"
            value={selectedCategoryId}
            onChange={(event) => onCategoryFilterChange(event.target.value)}
            className="min-w-56"
          >
            <option value="">Tất cả nhóm món</option>
            {activeCategories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </Select>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={onOpenCategoryManager}>
            <FolderCog size={16} aria-hidden="true" />
            Quản lý nhóm
          </Button>
          <Button onClick={onCreateItem}>+ Thêm món ăn</Button>
        </div>
      </div>

      <section className="space-y-3">
        <SectionTitle title="Món ăn" />
        {items.length === 0 && !hasMenuFilters ? (
          <EmptyState title="Chưa có món ăn" description="Thêm món ăn để hiển thị trên thực đơn khách hàng." />
        ) : items.length === 0 ? (
          <EmptyState title="Không tìm thấy món ăn" description="Thử đổi từ khóa tìm kiếm hoặc chọn nhóm món khác." />
        ) : (
          <Panel>
            <Table className="min-w-5xl text-left">
              <TableHeader className="text-[11px] uppercase tracking-wider text-ink-400">
                <tr>
                  <Th>#</Th>
                  <Th>Hình ảnh</Th>
                  <Th>Tên món ăn</Th>
                  <Th>Nhóm món</Th>
                  <Th>Giá (VNĐ)</Th>
                  <Th>Chuẩn bị</Th>
                  <Th>Trạng thái</Th>
                  <Th className="text-right">Thao tác</Th>
                </tr>
              </TableHeader>
              <TableBody className="divide-y divide-cream-200">
                {items.map((item, index) => (
                  <tr key={item.id} className="transition hover:bg-cream-50">
                    <Td className="font-semibold text-ink-400">{itemsPage * MENU_PAGE_SIZE + index + 1}</Td>
                    <Td>
                      <img
                        src={item.imageUrl || '/favicon.svg'}
                        alt=""
                        className="h-12 w-16 shrink-0 rounded-lg bg-cream-100 object-cover"
                      />
                    </Td>
                    <Td className="max-w-80">
                        <div className="min-w-0">
                          <button className="truncate text-left font-bold text-navy-900 underline-offset-2 hover:text-gold-700 hover:underline" onClick={() => onEditItem(item)}>
                            {item.name}
                          </button>
                          <p className="text-xs font-black text-gold-700">{item.code}</p>
                          {item.description && <p className="max-w-64 truncate text-xs text-ink-400">{item.description}</p>}
                        </div>
                    </Td>
                    <Td>
                      <Badge tone="slate">{item.nhomMonAnName}</Badge>
                    </Td>
                    <Td>
                      <span className="font-bold text-gold-700">{formatVnd(item.price)}</span>
                    </Td>
                    <Td>
                      <span className="inline-flex items-center gap-1.5">
                        <Clock size={15} aria-hidden="true" className="text-ink-400" />
                        {formatPrepMinutes(item.prepMinutes)}
                      </span>
                    </Td>
                    <Td>{item.isAvailable ? <Badge tone="green">Đang bán</Badge> : <Badge tone="slate">Tạm ngưng</Badge>}</Td>
                    <Td className="text-right">
                      <ActionGroup>
                        <IconTableBtn title="Sửa món ăn" ariaLabel="Sửa món ăn" onClick={() => onEditItem(item)}>
                          <Edit3 size={15} aria-hidden="true" />
                        </IconTableBtn>
                        <TableBtn tone={item.isAvailable ? 'danger' : 'success'} onClick={() => onToggleItem(item)}>
                          {item.isAvailable ? 'Tắt' : 'Mở bán'}
                        </TableBtn>
                        <IconTableBtn title="Xóa món ăn" ariaLabel="Xóa món ăn" tone="danger" onClick={() => onDeleteItem(item)}>
                          <Trash2 size={15} aria-hidden="true" />
                        </IconTableBtn>
                      </ActionGroup>
                    </Td>
                  </tr>
                ))}
              </TableBody>
            </Table>
            <div className="px-4 pb-4">
              <Pagination page={itemsPage} size={MENU_PAGE_SIZE} total={itemsTotal} onChange={onItemsPageChange} />
            </div>
          </Panel>
        )}
      </section>
    </div>
  );
}

function CategoryManager({
  categories,
  onEditCategory,
  onToggleCategory,
  onDeleteCategory,
}: {
  categories: NhomMonAnResponse[];
  onEditCategory: (row: NhomMonAnResponse) => void;
  onToggleCategory: (row: NhomMonAnResponse) => void;
  onDeleteCategory: (row: NhomMonAnResponse) => void;
}) {
  if (categories.length === 0) {
    return <EmptyState title="Chưa có nhóm món" description="Cần có nhóm món trước khi thêm món ăn." />;
  }

  return (
    <Panel>
      <Table className="min-w-2xl text-left">
        <TableHeader className="text-[11px] uppercase tracking-wider text-ink-400">
          <tr>
            <Th>Nhóm món</Th>
            <Th>Thứ tự</Th>
            <Th>Trạng thái</Th>
            <Th className="text-right">Thao tác</Th>
          </tr>
        </TableHeader>
        <TableBody className="divide-y divide-cream-200">
          {categories.map((category) => (
            <tr key={category.id} className="transition hover:bg-cream-50">
              <Td>
                <button className="font-bold text-navy-900 underline-offset-2 hover:text-gold-700 hover:underline" onClick={() => onEditCategory(category)}>
                  {category.name}
                </button>
              </Td>
              <Td>{category.sortOrder}</Td>
              <Td>{category.isActive ? <Badge tone="green">Đang dùng</Badge> : <Badge tone="slate">Tạm tắt</Badge>}</Td>
              <Td className="text-right">
                <ActionGroup>
                  <TableBtn onClick={() => onEditCategory(category)}>Sửa</TableBtn>
                  <TableBtn tone={category.isActive ? 'danger' : 'success'} onClick={() => onToggleCategory(category)}>
                    {category.isActive ? 'Tắt' : 'Bật'}
                  </TableBtn>
                  <TableBtn tone="danger" onClick={() => onDeleteCategory(category)}>
                    Xóa
                  </TableBtn>
                </ActionGroup>
              </Td>
            </tr>
          ))}
        </TableBody>
      </Table>
    </Panel>
  );
}

function emptyItemForm(nhomMonAnId: string): ItemFormState {
  return {
    nhomMonAnId,
    code: '',
    name: '',
    description: '',
    price: '',
    imageUrl: '',
    prepMinutes: '',
    isAvailable: true,
  };
}

const emptyTableForm: TableFormState = { tableNumber: '', capacity: '2', zone: '', isActive: true };
const emptyCategoryForm: CategoryFormState = { name: '', sortOrder: '0', isActive: true };

function tableToForm(row: BanAnResponse): TableFormState {
  return {
    tableNumber: row.tableNumber,
    capacity: String(row.capacity),
    zone: row.zone ?? '',
    isActive: row.isActive,
  };
}

function categoryToForm(row: NhomMonAnResponse): CategoryFormState {
  return {
    name: row.name,
    sortOrder: String(row.sortOrder ?? 0),
    isActive: row.isActive,
  };
}

function itemToForm(row: MonAnResponse): ItemFormState {
  return {
    nhomMonAnId: row.nhomMonAnId,
    code: row.code,
    name: row.name,
    description: row.description ?? '',
    price: String(row.price),
    imageUrl: row.imageUrl ?? '',
    prepMinutes: row.prepMinutes == null ? '' : String(row.prepMinutes),
    isAvailable: row.isAvailable,
  };
}

function toTablePayload(form: TableFormState): BanAnRequest {
  return {
    tableNumber: form.tableNumber.trim(),
    capacity: Number(form.capacity),
    zone: blankToNull(form.zone),
    isActive: form.isActive,
  };
}

function toCategoryPayload(form: CategoryFormState): NhomMonAnRequest {
  return {
    name: form.name.trim(),
    sortOrder: form.sortOrder === '' ? null : Number(form.sortOrder),
    isActive: form.isActive,
  };
}

function toItemPayload(form: ItemFormState): MonAnRequest {
  return {
    nhomMonAnId: form.nhomMonAnId,
    code: form.code.trim(),
    name: form.name.trim(),
    description: blankToNull(form.description),
    price: Number(form.price),
    imageUrl: blankToNull(form.imageUrl),
    prepMinutes: form.prepMinutes === '' ? null : Number(form.prepMinutes),
    isAvailable: form.isAvailable,
  };
}

function formatPrepMinutes(value: number | null) {
  return typeof value === 'number' && Number.isFinite(value) && value >= 0 ? `${value} phút` : '-';
}

function validateTable(form: TableFormState): FieldErrors<TableField> {
  const errors: FieldErrors<TableField> = {};
  if (!form.tableNumber.trim()) errors.tableNumber = 'Nhập số bàn';
  if (form.tableNumber.trim().length > 10) errors.tableNumber = 'Số bàn tối đa 10 ký tự';
  if (!isPositiveInteger(form.capacity)) errors.capacity = 'Sức chứa phải lớn hơn 0';
  if (form.zone.trim().length > 50) errors.zone = 'Khu vực tối đa 50 ký tự';
  return errors;
}

function validateCategory(form: CategoryFormState): FieldErrors<CategoryField> {
  const errors: FieldErrors<CategoryField> = {};
  if (!form.name.trim()) errors.name = 'Nhập tên nhóm món';
  if (form.name.trim().length > 100) errors.name = 'Tên nhóm tối đa 100 ký tự';
  if (form.sortOrder !== '' && !isNonNegativeInteger(form.sortOrder)) errors.sortOrder = 'Thứ tự không được âm';
  return errors;
}

function validateItem(form: ItemFormState): FieldErrors<ItemField> {
  const errors: FieldErrors<ItemField> = {};
  if (!form.nhomMonAnId) errors.nhomMonAnId = 'Chọn nhóm món';
  if (!form.code.trim()) errors.code = 'Nhập mã món';
  if (form.code.trim().length > 20) errors.code = 'Mã món tối đa 20 ký tự';
  if (!form.name.trim()) errors.name = 'Nhập tên món';
  if (form.name.trim().length > 150) errors.name = 'Tên món tối đa 150 ký tự';
  if (form.description.trim().length > 500) errors.description = 'Mô tả tối đa 500 ký tự';
  if (form.imageUrl.trim().length > 500) errors.imageUrl = 'URL ảnh tối đa 500 ký tự';
  if (!isValidMenuPrice(form.price)) errors.price = 'Giá món phải là số nguyên lớn hơn 0.';
  if (form.prepMinutes !== '' && !isMinimumInteger(form.prepMinutes, 5)) errors.prepMinutes = 'Thời gian chuẩn bị phải ít nhất 5 phút';
  return errors;
}

function blankToNull(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

function isPositiveInteger(value: string) {
  return Number.isInteger(Number(value)) && Number(value) > 0;
}

function isValidMenuPrice(value: string) {
  const trimmed = value.trim();
  if (!/^\d+$/.test(trimmed)) return false;

  const parsed = Number(trimmed);
  return Number.isSafeInteger(parsed) && parsed > 0 && parsed <= 9_999_999_999_999;
}

function isNonNegativeInteger(value: string) {
  return Number.isInteger(Number(value)) && Number(value) >= 0;
}

function isMinimumInteger(value: string, min: number) {
  return Number.isInteger(Number(value)) && Number(value) >= min;
}

function TabButton({ active, children, onClick }: { active: boolean; children: ReactNode; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`rounded-lg px-4 py-2 text-sm font-bold transition ${
        active ? 'bg-navy-900 text-white' : 'text-ink-500 hover:bg-cream-100 hover:text-navy-900'
      }`}
    >
      {children}
    </button>
  );
}

function CheckboxField({
  checked,
  label,
  onChange,
}: {
  checked: boolean;
  label: string;
  onChange: (checked: boolean) => void;
}) {
  return (
    <label className="flex items-center gap-3 rounded-xl border border-cream-300 bg-cream-50 px-4 py-3 text-sm font-semibold text-navy-900">
      <input
        type="checkbox"
        checked={checked}
        onChange={(event) => onChange(event.target.checked)}
        className="h-4 w-4 rounded border-cream-300 accent-gold-500"
      />
      {label}
    </label>
  );
}

function Panel({ children }: { children: ReactNode }) {
  return <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">{children}</div>;
}

function SectionTitle({ title }: { title: string }) {
  return (
    <div className="flex items-center justify-between">
      <h2 className="text-base font-black text-navy-900">{title}</h2>
    </div>
  );
}

function ActionGroup({ children }: { children: ReactNode }) {
  return <div className="flex justify-end gap-1.5">{children}</div>;
}

function Th({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <th className={`whitespace-nowrap px-4 py-3 font-bold ${className}`}>{children}</th>;
}

function Td({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <td className={`px-4 py-3 align-middle text-ink-600 ${className}`}>{children}</td>;
}

function TableBtn({
  children,
  onClick,
  tone = 'default',
}: {
  children: ReactNode;
  onClick: () => void;
  tone?: 'default' | 'danger' | 'success';
}) {
  const tones = {
    default: 'border-cream-300 text-ink-600 hover:border-gold-400 hover:text-navy-900',
    danger: 'border-red-200 text-red-600 hover:bg-red-50',
    success: 'border-emerald-200 text-emerald-700 hover:bg-emerald-50',
  };
  return (
    <button
      type="button"
      onClick={onClick}
      className={`whitespace-nowrap rounded-lg border px-2.5 py-1.5 text-xs font-bold transition ${tones[tone]}`}
    >
      {children}
    </button>
  );
}

function IconTableBtn({
  children,
  onClick,
  title,
  ariaLabel,
  tone = 'default',
}: {
  children: ReactNode;
  onClick: () => void;
  title: string;
  ariaLabel: string;
  tone?: 'default' | 'danger';
}) {
  const tones = {
    default: 'border-cream-300 text-ink-600 hover:border-gold-400 hover:text-navy-900',
    danger: 'border-red-200 text-red-600 hover:bg-red-50',
  };

  return (
    <button
      type="button"
      title={title}
      aria-label={ariaLabel}
      onClick={onClick}
      className={`inline-flex h-8 w-8 items-center justify-center rounded-lg border transition ${tones[tone]}`}
    >
      {children}
    </button>
  );
}
