import { useEffect, useMemo, useState } from 'react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import Modal from '@/components/common/Modal';
import Pagination from '@/components/common/Pagination';
import { Input, Select } from '@/components/common/Field';
import { EmptyState, Loading } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import { useAuth } from '../../context/useAuth';
import { staffService } from '../../services/staffService';
import { getErrorMessage, getFieldErrors } from '../../services/http';
import { formatDateTime, formatNumber } from '../../lib/format';
import {
  MANAGER_ASSIGNABLE_ROLES,
  STAFF_ROLE_CODES,
  type AccountStatus,
  type StaffResponse,
  type StaffRoleCode,
  type StaffRoleResponse,
} from '../../types/staff.interface';

/**
 * UC03 — Quản lý tài khoản & phân quyền nhân viên (/api/admin/staff).
 * UI chỉ ẩn/hiện cho tiện; quyền thật được kiểm tra ở backend (BR-LEGAL-06, BR03-3, BR-BIZ-06).
 */
const PAGE_SIZE = 10;

type Tone = 'gold' | 'green' | 'red' | 'amber' | 'slate' | 'blue';

const STATUS_LABEL: Record<AccountStatus, { text: string; tone: Tone }> = {
  ACTIVE: { text: 'Hoạt động', tone: 'green' },
  LOCKED: { text: 'Bị khóa', tone: 'red' },
  DISABLED: { text: 'Vô hiệu hóa', tone: 'slate' },
  PENDING_VERIFICATION: { text: 'Chờ xác thực', tone: 'amber' },
  ANONYMIZED: { text: 'Đã ẩn danh', tone: 'slate' },
};

const DEFAULT_ROLE_NAME: Record<StaffRoleCode, string> = {
  RECEPTIONIST: 'Lễ tân',
  FNB_STAFF: 'Nhân viên nhà hàng',
  TOUR_GUIDE: 'Hướng dẫn viên',
  MANAGER: 'Quản lý',
  ADMIN: 'Quản trị hệ thống',
};

const ROLE_TONE: Record<StaffRoleCode, Tone> = {
  RECEPTIONIST: 'blue',
  FNB_STAFF: 'amber',
  TOUR_GUIDE: 'green',
  MANAGER: 'gold',
  ADMIN: 'red',
};

const FILTER_CLASS =
  'w-full rounded-xl border border-cream-300 px-3 py-2.5 text-sm focus:border-gold-500 focus:outline-none';
const ACTION_CLASS =
  'rounded-lg border border-cream-300 px-2.5 py-1.5 text-xs font-bold text-ink-600 transition hover:border-gold-400 hover:text-navy-900';

interface ListResult {
  key: string;
  rows: StaffResponse[];
  total: number;
}

/** Khóa tạm (5 lần sai — BR-BIZ-02) còn hiệu lực? */
function isTempLocked(s: StaffResponse): boolean {
  return !!s.lockedUntil && new Date(s.lockedUntil).getTime() > Date.now();
}

export default function TaiKhoanPage() {
  const { user, hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');
  const { confirm, confirmModal } = useConfirm();

  /* ------------------------------ bộ lọc ------------------------------ */
  const [keywordInput, setKeywordInput] = useState('');
  const [keyword, setKeyword] = useState('');
  const [role, setRole] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [reloadTick, setReloadTick] = useState(0);

  const [result, setResult] = useState<ListResult | null>(null);
  const [roles, setRoles] = useState<StaffRoleResponse[]>([]);

  /* ------------------------------ modal ------------------------------- */
  const [formTarget, setFormTarget] = useState<StaffResponse | 'new' | null>(null);
  const [roleTarget, setRoleTarget] = useState<StaffResponse | null>(null);
  const [credential, setCredential] = useState<{ staff: StaffResponse; title: string } | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const queryKey = JSON.stringify({ keyword, role, status, page, reloadTick });
  const loading = result?.key !== queryKey;

  /* GET /api/admin/staff — loading suy ra từ queryKey, không setState đồng bộ trong effect */
  useEffect(() => {
    let alive = true;
    staffService
      .list({ keyword, role, status, page, size: PAGE_SIZE })
      .then((res) => alive && setResult({ key: queryKey, rows: res.data ?? [], total: res.total ?? 0 }))
      .catch((err) => {
        if (!alive) return;
        toast.error(getErrorMessage(err));
        setResult({ key: queryKey, rows: [], total: 0 });
      });
    return () => {
      alive = false;
    };
  }, [keyword, role, status, page, queryKey]);

  /* GET /api/admin/roles */
  useEffect(() => {
    staffService
      .roles()
      .then(setRoles)
      .catch(() => setRoles([]));
  }, []);

  const roleName = useMemo(() => {
    const map: Record<string, string> = { ...DEFAULT_ROLE_NAME };
    roles.forEach((r) => (map[r.code] = r.name));
    return (code: string | null) => (code ? (map[code] ?? code) : '—');
  }, [roles]);

  /** BR03-3: MANAGER chỉ gán RECEPTIONIST / FNB_STAFF / TOUR_GUIDE. */
  const assignableRoles: StaffRoleCode[] = isAdmin ? [...STAFF_ROLE_CODES] : MANAGER_ASSIGNABLE_ROLES;

  const reload = () => setReloadTick((t) => t + 1);
  const isSelf = (s: StaffResponse) => !!user?.id && s.id === user.id;
  /** MANAGER không thao tác trên tài khoản ADMIN/MANAGER khác. */
  const canManage = (s: StaffResponse) => isAdmin || (s.role !== 'ADMIN' && s.role !== 'MANAGER');

  /* ---------------------------- thao tác ------------------------------ */
  const toggleStatus = async (s: StaffResponse) => {
    const disabling = s.status === 'ACTIVE' && !isTempLocked(s);
    const ok = await confirm(
      disabling
        ? {
            title: 'Vô hiệu hóa tài khoản',
            description: `Nhân viên ${s.fullName} sẽ bị đăng xuất khỏi mọi thiết bị và không thể đăng nhập cho tới khi được kích hoạt lại.`,
            confirmLabel: 'Vô hiệu hóa',
            tone: 'danger',
          }
        : {
            title: s.status === 'DISABLED' ? 'Kích hoạt tài khoản' : 'Mở khóa tài khoản',
            description: `Tài khoản ${s.fullName} sẽ hoạt động trở lại và bộ đếm đăng nhập sai được đặt về 0.`,
            confirmLabel: s.status === 'DISABLED' ? 'Kích hoạt' : 'Mở khóa',
          }
    );
    if (!ok) return;
    setBusyId(s.id);
    try {
      await staffService.changeStatus(s.id, disabling ? 'DISABLED' : 'ACTIVE');
      toast.success(disabling ? 'Đã vô hiệu hóa tài khoản' : 'Đã kích hoạt / mở khóa tài khoản');
      reload();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const resetPassword = async (s: StaffResponse) => {
    const ok = await confirm({
      title: 'Đặt lại mật khẩu',
      description: `Hệ thống sẽ tạo mật khẩu tạm mới cho ${s.fullName}, gửi qua email và đăng xuất nhân viên khỏi mọi thiết bị. Nhân viên phải đổi mật khẩu ở lần đăng nhập tiếp theo.`,
      confirmLabel: 'Đặt lại',
      tone: 'danger',
    });
    if (!ok) return;
    setBusyId(s.id);
    try {
      const res = await staffService.resetPassword(s.id);
      warnIfEmailFailed(res);
      if (res.temporaryPassword) setCredential({ staff: res, title: 'Đã đặt lại mật khẩu' });
      else if (res.emailDelivered !== false) toast.success('Đã đặt lại mật khẩu và gửi email cho nhân viên');
      reload();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  /** W1-m7: gửi email mật khẩu tạm thất bại — tài khoản vẫn đã tạo/reset, cần cấp lại. */
  const warnIfEmailFailed = (s: StaffResponse) => {
    if (s.emailDelivered === false && !s.temporaryPassword) {
      toast.warning('Không gửi được email mật khẩu tạm. Hãy dùng "Reset mật khẩu" để cấp lại sau khi kiểm tra email.');
    }
  };

  const onCreated = (s: StaffResponse) => {
    setFormTarget(null);
    warnIfEmailFailed(s);
    if (s.temporaryPassword) setCredential({ staff: s, title: 'Đã tạo tài khoản nhân viên' });
    else if (s.emailDelivered !== false) toast.success('Đã tạo tài khoản và gửi mật khẩu tạm qua email');
    setPage(0);
    reload();
  };

  const rows = result?.rows ?? [];
  const total = result?.total ?? 0;

  return (
    <div className="space-y-6">
      {confirmModal}

      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Tài khoản nhân viên</h1>
          <p className="mt-1 text-sm text-ink-400">
            Phân quyền theo vai trò · mỗi tài khoản 1 vai trò · {formatNumber(total)} tài khoản
          </p>
        </div>
        <Button onClick={() => setFormTarget('new')}>+ Tạo tài khoản</Button>
      </div>

      {/* Bộ lọc */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          setKeyword(keywordInput.trim());
          setPage(0);
        }}
        className="grid gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 md:grid-cols-2 xl:grid-cols-4"
      >
        <FilterField label="Tìm kiếm">
          <input
            value={keywordInput}
            onChange={(e) => setKeywordInput(e.target.value)}
            placeholder="Email hoặc họ tên"
            className={FILTER_CLASS}
          />
        </FilterField>
        <FilterField label="Vai trò">
          <select
            value={role}
            onChange={(e) => {
              setRole(e.target.value);
              setPage(0);
            }}
            className={FILTER_CLASS}
          >
            <option value="">Tất cả</option>
            {STAFF_ROLE_CODES.map((r) => (
              <option key={r} value={r}>
                {roleName(r)}
              </option>
            ))}
          </select>
        </FilterField>
        <FilterField label="Trạng thái">
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
            className={FILTER_CLASS}
          >
            <option value="">Tất cả</option>
            {(['ACTIVE', 'LOCKED', 'DISABLED', 'PENDING_VERIFICATION'] as AccountStatus[]).map((s) => (
              <option key={s} value={s}>
                {STATUS_LABEL[s].text}
              </option>
            ))}
          </select>
        </FilterField>
        <div className="flex items-end">
          <Button type="submit" variant="dark" className="w-full">
            Lọc
          </Button>
        </div>
      </form>

      {loading && !result ? (
        <Loading />
      ) : rows.length === 0 ? (
        <EmptyState title="Không có tài khoản nào" description="Thử bỏ bớt bộ lọc hoặc tạo tài khoản mới." />
      ) : (
        <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
          <div className={`scroll-thin overflow-x-auto ${loading ? 'opacity-60' : ''}`}>
            <table className="w-full min-w-4xl text-left text-sm">
              <thead className="bg-cream-100 text-[11px] uppercase tracking-wider text-ink-400">
                <tr>
                  <th className="px-4 py-3 font-bold">Nhân viên</th>
                  <th className="px-4 py-3 font-bold">Số điện thoại</th>
                  <th className="px-4 py-3 font-bold">Vai trò</th>
                  <th className="px-4 py-3 font-bold">Trạng thái</th>
                  <th className="px-4 py-3 font-bold">Đăng nhập gần nhất</th>
                  <th className="px-4 py-3 text-right font-bold">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-cream-200">
                {rows.map((s) => {
                  const self = isSelf(s);
                  const manageable = canManage(s) && s.status !== 'ANONYMIZED';
                  const tempLocked = isTempLocked(s);
                  const statusInfo = STATUS_LABEL[s.status] ?? { text: s.status, tone: 'slate' as Tone };
                  return (
                    <tr key={s.id} className="transition hover:bg-cream-50">
                      <td className="px-4 py-3">
                        <p className="font-bold text-navy-900">
                          {s.fullName}
                          {self && <span className="ml-2 text-xs font-semibold text-gold-600">(bạn)</span>}
                        </p>
                        <p className="text-xs text-ink-400">{s.email}</p>
                      </td>
                      <td className="px-4 py-3 text-ink-600">{s.phone ?? '—'}</td>
                      <td className="px-4 py-3">
                        {s.role ? <Badge tone={ROLE_TONE[s.role] ?? 'slate'}>{roleName(s.role)}</Badge> : '—'}
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap gap-1.5">
                          <Badge tone={statusInfo.tone}>{statusInfo.text}</Badge>
                          {tempLocked && s.status === 'ACTIVE' && (
                            <Badge tone="amber">Khóa tạm đến {formatDateTime(s.lockedUntil)}</Badge>
                          )}
                          {s.mustChangePassword && <Badge tone="blue">Chờ đổi mật khẩu</Badge>}
                        </div>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-xs text-ink-400">
                        {formatDateTime(s.lastLoginAt)}
                      </td>
                      <td className="px-4 py-3 text-right">
                        <div className="flex flex-wrap justify-end gap-1.5">
                          {(manageable || self) && (
                            <button onClick={() => setFormTarget(s)} className={ACTION_CLASS}>
                              Sửa
                            </button>
                          )}
                          {/* BR-BIZ-06: không tự đổi vai trò / khóa / reset chính mình */}
                          {manageable && !self && (
                            <>
                              <button onClick={() => setRoleTarget(s)} className={ACTION_CLASS}>
                                Đổi vai trò
                              </button>
                              <button
                                onClick={() => toggleStatus(s)}
                                disabled={busyId === s.id}
                                className={
                                  s.status === 'ACTIVE' && !tempLocked
                                    ? 'rounded-lg border border-red-200 px-2.5 py-1.5 text-xs font-bold text-red-600 transition hover:bg-red-50 disabled:opacity-50'
                                    : 'rounded-lg border border-emerald-200 px-2.5 py-1.5 text-xs font-bold text-emerald-700 transition hover:bg-emerald-50 disabled:opacity-50'
                                }
                              >
                                {s.status === 'ACTIVE' && !tempLocked
                                  ? 'Vô hiệu hóa'
                                  : s.status === 'DISABLED'
                                    ? 'Kích hoạt'
                                    : 'Mở khóa'}
                              </button>
                              <button
                                onClick={() => resetPassword(s)}
                                disabled={busyId === s.id}
                                className={`${ACTION_CLASS} disabled:opacity-50`}
                              >
                                Reset mật khẩu
                              </button>
                            </>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <div className="px-4 pb-4">
            <Pagination page={page} size={PAGE_SIZE} total={total} onChange={setPage} />
          </div>
        </div>
      )}

      {formTarget && (
        <StaffFormModal
          key={formTarget === 'new' ? 'new' : formTarget.id}
          editing={formTarget === 'new' ? null : formTarget}
          assignableRoles={assignableRoles}
          roleName={roleName}
          onClose={() => setFormTarget(null)}
          onCreated={onCreated}
          onUpdated={() => {
            setFormTarget(null);
            toast.success('Đã cập nhật thông tin nhân viên');
            reload();
          }}
        />
      )}

      {roleTarget && (
        <RoleModal
          key={roleTarget.id}
          staff={roleTarget}
          assignableRoles={assignableRoles}
          roleName={roleName}
          onClose={() => setRoleTarget(null)}
          onSaved={() => {
            setRoleTarget(null);
            toast.success('Đã đổi vai trò');
            reload();
          }}
        />
      )}

      <Modal
        open={!!credential}
        size="sm"
        title={credential?.title ?? ''}
        subtitle="Chế độ phát triển: mật khẩu tạm hiển thị để thử nghiệm (production chỉ gửi qua email)"
        onClose={() => setCredential(null)}
        footer={<Button onClick={() => setCredential(null)}>Đóng</Button>}
      >
        {credential && (
          <div className="space-y-3 text-sm">
            <p className="text-ink-600">
              Email đăng nhập: <b className="text-navy-900">{credential.staff.email}</b>
            </p>
            <div className="flex items-center justify-between gap-3 rounded-xl bg-cream-100 px-4 py-3">
              <code className="font-mono text-base font-bold tracking-wider text-navy-900">
                {credential.staff.temporaryPassword}
              </code>
              <button
                type="button"
                className={ACTION_CLASS}
                onClick={() => {
                  void navigator.clipboard
                    ?.writeText(credential.staff.temporaryPassword ?? '')
                    .then(() => toast.success('Đã sao chép'));
                }}
              >
                Sao chép
              </button>
            </div>
            <p className="text-xs text-ink-400">Nhân viên phải đổi mật khẩu này ở lần đăng nhập đầu tiên.</p>
          </div>
        )}
      </Modal>
    </div>
  );
}

/* ========================== Modal tạo / sửa ========================== */
function StaffFormModal({
  editing,
  assignableRoles,
  roleName,
  onClose,
  onCreated,
  onUpdated,
}: {
  editing: StaffResponse | null;
  assignableRoles: StaffRoleCode[];
  roleName: (code: string | null) => string;
  onClose: () => void;
  onCreated: (s: StaffResponse) => void;
  onUpdated: () => void;
}) {
  const [form, setForm] = useState({
    fullName: editing?.fullName ?? '',
    email: editing?.email ?? '',
    phone: editing?.phone ?? '',
    roleCode: (assignableRoles[0] ?? 'RECEPTIONIST') as StaffRoleCode,
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const set = (key: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
    setForm((f) => ({ ...f, [key]: e.target.value }));
    setErrors((s) => ({ ...s, [key]: '' }));
  };

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    const next: Record<string, string> = {};
    const fullName = form.fullName.trim();
    const email = form.email.trim().toLowerCase();
    const phone = form.phone.trim();
    if (!fullName) next.fullName = 'Họ tên không được để trống';
    if (!editing) {
      if (!email) next.email = 'Email không được để trống';
      else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) next.email = 'Email không hợp lệ';
    }
    if (phone && !/^(0|\+84)\d{9,10}$/.test(phone)) next.phone = 'Số điện thoại không hợp lệ';
    if (Object.keys(next).length) {
      setErrors(next);
      return;
    }

    setSaving(true);
    try {
      if (editing) {
        await staffService.update(editing.id, { fullName, phone });
        onUpdated();
      } else {
        onCreated(await staffService.create({ fullName, email, phone, roleCode: form.roleCode }));
      }
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      title={editing ? 'Sửa thông tin nhân viên' : 'Tạo tài khoản nhân viên'}
      subtitle={
        editing
          ? editing.email
          : 'Mật khẩu tạm 12 ký tự được tạo ngẫu nhiên và gửi qua email; nhân viên phải đổi ở lần đăng nhập đầu.'
      }
      onClose={onClose}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button onClick={() => submit()} loading={saving}>
            {editing ? 'Lưu thay đổi' : 'Tạo tài khoản'}
          </Button>
        </>
      }
    >
      <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
        <div className="sm:col-span-2">
          <Input
            label="Họ và tên"
            value={form.fullName}
            maxLength={150}
            onChange={set('fullName')}
            error={errors.fullName}
            required
          />
        </div>
        <Input
          label="Email"
          type="email"
          value={form.email}
          onChange={set('email')}
          error={errors.email}
          disabled={!!editing}
          required={!editing}
        />
        <Input
          label="Số điện thoại"
          placeholder="0912345678"
          value={form.phone}
          onChange={set('phone')}
          error={errors.phone}
        />
        {!editing && (
          <div className="sm:col-span-2">
            <Select label="Vai trò" value={form.roleCode} onChange={set('roleCode')} error={errors.roleCode} required>
              {assignableRoles.map((r) => (
                <option key={r} value={r}>
                  {roleName(r)} ({r})
                </option>
              ))}
            </Select>
          </div>
        )}
        {/* nút submit ẩn để Enter gửi form */}
        <button type="submit" className="hidden" />
      </form>
    </Modal>
  );
}

/* ========================== Modal đổi vai trò ========================== */
function RoleModal({
  staff,
  assignableRoles,
  roleName,
  onClose,
  onSaved,
}: {
  staff: StaffResponse;
  assignableRoles: StaffRoleCode[];
  roleName: (code: string | null) => string;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [roleCode, setRoleCode] = useState<StaffRoleCode>(
    staff.role && assignableRoles.includes(staff.role) ? staff.role : assignableRoles[0]
  );
  const [saving, setSaving] = useState(false);

  const save = async () => {
    setSaving(true);
    try {
      await staffService.changeRole(staff.id, roleCode);
      onSaved();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      size="sm"
      title="Đổi vai trò"
      subtitle={`${staff.fullName} · hiện tại: ${roleName(staff.role)}`}
      onClose={onClose}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button onClick={save} loading={saving} disabled={roleCode === staff.role}>
            Lưu vai trò
          </Button>
        </>
      }
    >
      <Select label="Vai trò mới" value={roleCode} onChange={(e) => setRoleCode(e.target.value as StaffRoleCode)}>
        {assignableRoles.map((r) => (
          <option key={r} value={r}>
            {roleName(r)} ({r})
          </option>
        ))}
      </Select>
      <p className="mt-3 text-xs text-ink-400">
        Mỗi tài khoản chỉ có đúng 1 vai trò — vai trò cũ sẽ được thay thế hoàn toàn.
      </p>
    </Modal>
  );
}

function FilterField({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div>
      <label className="mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400">
        {label}
      </label>
      {children}
    </div>
  );
}
