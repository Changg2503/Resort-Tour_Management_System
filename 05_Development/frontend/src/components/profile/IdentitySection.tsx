import { useCallback, useEffect, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { toast } from 'sonner';
import Button from '@/components/common/Button';
import Badge from '@/components/common/Badge';
import Modal from '@/components/common/Modal';
import { Input, Label, Select } from '@/components/common/Field';
import { Alert, Loading } from '@/components/common/Feedback';
import { useConfirm } from '@/components/common/ConfirmModal';
import { formatDate, formatDateTime } from '../../lib/format';
import { getFieldErrors, toApiError } from '../../services/http';
import { hoSoService, ID_DOCUMENT_ACCEPT, validateIdDocumentFile } from '../../services/hoSoService';
import type { Gender, HoSoKhachResponse, IdType } from '../../types/profile.interface';

/* ==========================================================================
 * UC02 — Hồ sơ định danh & giấy tờ CCCD/Hộ chiếu (component tự chứa, chèn vào Profile).
 * - BR-LEGAL-02: banner đồng ý tường minh (NĐ 356/2025, Điều 6); chưa đồng ý -> chỉ lưu thông tin không nhạy cảm (AF02-A).
 * - BR-LEGAL-06: chỉ hiển thị số giấy tờ đã che, không bao giờ nhận plaintext từ server.
 * - BR-TECH-07: kiểm tra đuôi file + ≤ 5MB phía client (server kiểm tra lại bằng magic bytes).
 * ========================================================================== */

interface FormState {
  idType: IdType;
  idNumber: string;
  idIssuedDate: string;
  idIssuedPlace: string;
  dateOfBirth: string;
  gender: Gender | '';
  nationality: string;
  permanentAddress: string;
}

const ID_TYPE_LABEL: Record<IdType, string> = {
  CCCD: 'Căn cước công dân (CCCD)',
  PASSPORT: 'Hộ chiếu',
  OTHER: 'Giấy tờ khác',
};

function toForm(h: HoSoKhachResponse | null): FormState {
  return {
    idType: h?.idType ?? 'CCCD',
    idNumber: '',
    idIssuedDate: h?.idIssuedDate ?? '',
    idIssuedPlace: h?.idIssuedPlace ?? '',
    dateOfBirth: h?.dateOfBirth ?? '',
    gender: h?.gender ?? '',
    nationality: h?.nationality ?? '',
    permanentAddress: h?.permanentAddress ?? '',
  };
}

/** Kiểm tra số giấy tờ giống backend: CCCD 12 số, hộ chiếu 6–9 ký tự chữ/số. */
function validateIdNumber(type: IdType, raw: string): string | null {
  const v = raw.replace(/[\s-]/g, '').toUpperCase();
  if (!v) return null;
  if (type === 'CCCD' && !/^\d{12}$/.test(v)) return 'Số CCCD phải gồm đúng 12 chữ số';
  if (type === 'PASSPORT' && !/^[A-Z0-9]{6,9}$/.test(v)) return 'Số hộ chiếu phải gồm 6–9 ký tự chữ/số';
  if (type === 'OTHER' && !/^[A-Z0-9]{6,20}$/.test(v)) return 'Số giấy tờ phải gồm 6–20 ký tự chữ/số';
  return null;
}

/** Thông báo lỗi upload theo mã HTTP thật từ server (413/415/422). */
function uploadErrorMessage(err: unknown): string {
  const e = toApiError(err);
  if (e.code === 413) return e.message || 'File quá lớn, tối đa 5MB';
  if (e.code === 415) return e.message || 'Định dạng file không hợp lệ, chỉ chấp nhận JPG, PNG, WEBP, PDF';
  if (e.code === 422) return e.message || 'Bạn cần đồng ý cho phép xử lý dữ liệu định danh (NĐ 356/2025)';
  return e.message;
}

export default function IdentitySection() {
  const [hoSo, setHoSo] = useState<HoSoKhachResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [form, setForm] = useState<FormState>(() => toForm(null));
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [consentChecked, setConsentChecked] = useState(false);
  const [saving, setSaving] = useState(false);

  const [uploading, setUploading] = useState(false);
  const [progress, setProgress] = useState(0);
  const [fileError, setFileError] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [preview, setPreview] = useState<{ url: string; mime: string } | null>(null);
  const [opening, setOpening] = useState(false);
  const [revoking, setRevoking] = useState(false);

  const { confirm, confirmModal } = useConfirm();

  const consentGranted = !!hoSo?.identityConsentGranted;
  const canSubmitSensitive = consentGranted || consentChecked;

  const applyHoSo = useCallback((data: HoSoKhachResponse) => {
    setHoSo(data);
    setForm(toForm(data));
  }, []);

  useEffect(() => {
    let alive = true;
    hoSoService
      .getMine()
      .then((data) => {
        if (alive) applyHoSo(data);
      })
      .catch((err) => {
        if (alive) setLoadError(toApiError(err).message);
      })
      .finally(() => {
        if (alive) setLoading(false);
      });
    return () => {
      alive = false;
    };
  }, [applyHoSo]);

  // Thu hồi blob URL khi đóng xem trước / unmount (không giữ dữ liệu giấy tờ trong bộ nhớ)
  useEffect(() => {
    return () => {
      if (preview) URL.revokeObjectURL(preview.url);
    };
  }, [preview]);

  const set = <K extends keyof FormState>(key: K) =>
    (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
      setForm((f) => ({ ...f, [key]: e.target.value as FormState[K] }));

  /* ------------------------------ Lưu hồ sơ ------------------------------ */
  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrors({});

    const next: Record<string, string> = {};
    const idNumber = form.idNumber.trim();
    const idErr = validateIdNumber(form.idType, idNumber);
    if (idErr) next.idNumber = idErr;
    if (idNumber && !canSubmitSensitive) {
      next.idNumber = 'Vui lòng tích chọn đồng ý xử lý dữ liệu định danh trước khi nhập số giấy tờ';
    }
    if (hoSo?.idNumberMasked && !idNumber && hoSo.idType && hoSo.idType !== form.idType) {
      next.idNumber = 'Vui lòng nhập lại số giấy tờ khi đổi loại giấy tờ';
    }
    const today = new Date().toISOString().slice(0, 10);
    if (form.dateOfBirth && form.dateOfBirth >= today) next.dateOfBirth = 'Ngày sinh phải trước ngày hôm nay';
    if (form.idIssuedDate && form.idIssuedDate > today) next.idIssuedDate = 'Ngày cấp không được ở tương lai';
    if (Object.keys(next).length) {
      setErrors(next);
      return;
    }

    setSaving(true);
    try {
      // W1-m8: loại/số/ngày cấp/nơi cấp là dữ liệu định danh -> chỉ gửi khi đã/đang đồng ý (AF02-A)
      const updated = await hoSoService.updateMine({
        idType: canSubmitSensitive ? form.idType : null,
        idNumber: canSubmitSensitive ? idNumber || null : null,
        idIssuedDate: canSubmitSensitive ? form.idIssuedDate || null : null,
        idIssuedPlace: canSubmitSensitive ? form.idIssuedPlace.trim() || null : null,
        dateOfBirth: form.dateOfBirth || null,
        gender: form.gender || null,
        nationality: form.nationality.trim() || null,
        permanentAddress: form.permanentAddress.trim() || null,
        consentAccepted: consentChecked || undefined,
      });
      applyHoSo(updated);
      setConsentChecked(false);
      toast.success('Cập nhật hồ sơ định danh thành công');
    } catch (err) {
      const apiErr = toApiError(err);
      const fieldErrors = getFieldErrors(err);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else if (apiErr.code === 422) setErrors({ consent: apiErr.message });
      else toast.error(apiErr.message);
    } finally {
      setSaving(false);
    }
  };

  /* ------------------------------ Upload giấy tờ ------------------------------ */
  const onFileChange = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ''; // cho phép chọn lại cùng file
    setFileError(null);
    if (!file) return;

    const clientErr = validateIdDocumentFile(file);
    if (clientErr) {
      setFileError(clientErr);
      return;
    }
    if (!canSubmitSensitive) {
      setFileError('Vui lòng tích chọn đồng ý xử lý dữ liệu định danh trước khi tải giấy tờ lên');
      return;
    }

    setUploading(true);
    setProgress(0);
    try {
      // BR-LEGAL-02: ghi consent trước khi gửi dữ liệu định danh
      if (!consentGranted) {
        await hoSoService.grantConsent('IDENTITY_DOCUMENT');
        setConsentChecked(false);
      }
      const updated = await hoSoService.uploadDocument(file, setProgress);
      setHoSo(updated);
      toast.success('Tải lên giấy tờ thành công');
    } catch (err) {
      setFileError(uploadErrorMessage(err));
      // consent có thể đã được ghi dù upload lỗi -> đồng bộ lại trạng thái
      hoSoService.getMine().then(setHoSo).catch(() => undefined);
    } finally {
      setUploading(false);
    }
  };

  /* ------------------------------ Xem giấy tờ ------------------------------ */
  const openDocument = async () => {
    setOpening(true);
    try {
      const blob = await hoSoService.getMyDocument();
      setPreview({ url: URL.createObjectURL(blob), mime: blob.type || hoSo?.idDocumentMime || '' });
    } catch (err) {
      toast.error(toApiError(err).message);
    } finally {
      setOpening(false);
    }
  };

  /* ------------------------------ Thu hồi đồng ý ------------------------------ */
  const onRevoke = async () => {
    const ok = await confirm({
      title: 'Thu hồi đồng ý xử lý dữ liệu định danh?',
      description:
        'Số giấy tờ, ngày cấp, nơi cấp và ảnh CCCD/Hộ chiếu đã lưu trong hồ sơ sẽ bị xóa vĩnh viễn. ' +
        'Bạn có thể phải xuất trình giấy tờ trực tiếp khi nhận phòng.',
      confirmLabel: 'Thu hồi & xóa dữ liệu',
      tone: 'danger',
    });
    if (!ok) return;
    setRevoking(true);
    try {
      const updated = await hoSoService.revokeConsent('IDENTITY_DOCUMENT');
      applyHoSo(updated);
      setPreview(null);
      toast.success('Đã thu hồi đồng ý và xóa dữ liệu định danh');
    } catch (err) {
      toast.error(toApiError(err).message);
    } finally {
      setRevoking(false);
    }
  };

  if (loading) return <Loading label="Đang tải hồ sơ định danh…" />;

  return (
    <section className="rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200">
      {confirmModal}

      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-lg font-extrabold text-navy-900">Giấy tờ định danh (CCCD / Hộ chiếu)</h2>
          <p className="mt-1 text-sm text-ink-400">
            Dùng để xác minh danh tính khi nhận phòng và khai báo lưu trú theo Luật Cư trú.
          </p>
        </div>
        {consentGranted ? (
          <Badge tone="green">Đã đồng ý</Badge>
        ) : (
          <Badge tone="amber">Chưa đồng ý</Badge>
        )}
      </div>

      {loadError && (
        <div className="mt-4">
          <Alert tone="warning">{loadError}</Alert>
        </div>
      )}

      {/* ---------- Consent banner — NĐ 356/2025/NĐ-CP, Điều 6 (BR-LEGAL-02) ---------- */}
      <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
        <p className="font-bold">Thông báo xử lý dữ liệu cá nhân nhạy cảm (Nghị định 356/2025/NĐ-CP, Điều 6)</p>
        <ul className="mt-2 list-disc space-y-1 pl-5 text-[13px] leading-relaxed">
          <li>
            <b>Dữ liệu thu thập:</b> loại và số CCCD/Hộ chiếu, ngày cấp, nơi cấp, ảnh giấy tờ.
          </li>
          <li>
            <b>Mục đích:</b> xác minh danh tính khi nhận phòng và khai báo lưu trú với cơ quan công an theo quy định.
          </li>
          <li>
            <b>Bảo vệ:</b> số giấy tờ và ảnh được mã hóa AES-256 trước khi lưu; nhân viên chỉ thấy số đã che (****1234);
            mọi lượt truy cập đều được ghi nhật ký.
          </li>
          <li>
            <b>Quyền của bạn:</b> có thể thu hồi đồng ý bất kỳ lúc nào — dữ liệu định danh trong hồ sơ sẽ bị xóa. Ảnh giấy
            tờ được xóa sau 30 ngày kể từ khi trả phòng nếu bạn không yêu cầu giữ lại.
          </li>
        </ul>

        {consentGranted ? (
          <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-amber-200 pt-3">
            <p className="text-[13px]">
              Bạn đã đồng ý lúc <b>{formatDateTime(hoSo?.identityConsentAt)}</b>.
            </p>
            <Button type="button" variant="danger" size="sm" loading={revoking} onClick={onRevoke}>
              Thu hồi đồng ý
            </Button>
          </div>
        ) : (
          <label className="mt-3 flex cursor-pointer items-start gap-2.5 border-t border-amber-200 pt-3 font-semibold">
            <input
              type="checkbox"
              className="mt-0.5 h-4 w-4 accent-gold-500"
              checked={consentChecked}
              onChange={(e) => {
                setConsentChecked(e.target.checked);
                setErrors((er) => ({ ...er, consent: '' }));
              }}
            />
            <span>Tôi đồng ý cho hệ thống xử lý thông tin định danh của tôi theo các nội dung trên.</span>
          </label>
        )}
        {errors.consent && <p className="mt-2 text-xs font-semibold text-red-600">{errors.consent}</p>}
      </div>

      {/* ---------- Form hồ sơ ---------- */}
      <form onSubmit={onSubmit} className="mt-6 space-y-4" noValidate>
        <div className="grid gap-4 sm:grid-cols-2">
          <Select label="Loại giấy tờ" value={form.idType} onChange={set('idType')} disabled={!canSubmitSensitive}>
            {(Object.keys(ID_TYPE_LABEL) as IdType[]).map((t) => (
              <option key={t} value={t}>
                {ID_TYPE_LABEL[t]}
              </option>
            ))}
          </Select>
          <Input
            label="Số giấy tờ"
            value={form.idNumber}
            onChange={set('idNumber')}
            error={errors.idNumber}
            disabled={!canSubmitSensitive}
            autoComplete="off"
            inputMode={form.idType === 'CCCD' ? 'numeric' : 'text'}
            maxLength={30}
            placeholder={
              !canSubmitSensitive
                ? 'Cần đồng ý xử lý dữ liệu định danh'
                : hoSo?.idNumberMasked
                  ? 'Để trống nếu không thay đổi'
                  : form.idType === 'CCCD'
                    ? '12 chữ số'
                    : 'Số hộ chiếu'
            }
          />
        </div>
        {hoSo?.idNumberMasked && (
          <p className="-mt-2 text-xs text-ink-400">
            Số đang lưu: <span className="font-mono font-bold text-navy-900">{hoSo.idNumberMasked}</span>
          </p>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Ngày cấp"
            type="date"
            value={form.idIssuedDate}
            onChange={set('idIssuedDate')}
            error={errors.idIssuedDate}
            disabled={!canSubmitSensitive}
          />
          <Input
            label="Nơi cấp"
            value={form.idIssuedPlace}
            onChange={set('idIssuedPlace')}
            error={errors.idIssuedPlace}
            disabled={!canSubmitSensitive}
            maxLength={150}
          />
          <Input
            label="Ngày sinh"
            type="date"
            value={form.dateOfBirth}
            onChange={set('dateOfBirth')}
            error={errors.dateOfBirth}
          />
          <Select label="Giới tính" value={form.gender} onChange={set('gender')} error={errors.gender}>
            <option value="">— Chọn —</option>
            <option value="MALE">Nam</option>
            <option value="FEMALE">Nữ</option>
            <option value="OTHER">Khác</option>
          </Select>
          <Input
            label="Quốc tịch"
            value={form.nationality}
            onChange={set('nationality')}
            error={errors.nationality}
            maxLength={80}
            placeholder="Việt Nam"
          />
          <Input
            label="Địa chỉ thường trú"
            value={form.permanentAddress}
            onChange={set('permanentAddress')}
            error={errors.permanentAddress}
            maxLength={255}
          />
        </div>

        {!canSubmitSensitive && (
          <p className="text-xs text-ink-400">
            Chưa đồng ý: bạn vẫn có thể lưu ngày sinh, giới tính, quốc tịch, địa chỉ; loại/số giấy tờ, ngày cấp, nơi cấp
            và ảnh giấy tờ sẽ không được lưu.
          </p>
        )}

        <div className="flex justify-end">
          <Button type="submit" loading={saving}>
            Lưu hồ sơ định danh
          </Button>
        </div>
      </form>

      {/* ---------- Ảnh giấy tờ ---------- */}
      <div className="mt-6 border-t border-cream-200 pt-5">
        <Label>Ảnh CCCD / Hộ chiếu</Label>
        <div className="flex flex-wrap items-center gap-3">
          {hoSo?.hasIdDocument ? (
            <div className="text-sm text-ink-600">
              Đã tải lên{' '}
              <span className="font-semibold text-navy-900">{formatDateTime(hoSo.idDocumentUploadedAt)}</span>
              {hoSo.idDocumentMime && <span className="text-ink-400"> · {hoSo.idDocumentMime}</span>}
            </div>
          ) : (
            <div className="text-sm text-ink-400">Chưa có ảnh giấy tờ.</div>
          )}
        </div>

        <div className="mt-3 flex flex-wrap gap-2">
          <input
            ref={fileInputRef}
            type="file"
            accept={ID_DOCUMENT_ACCEPT}
            className="hidden"
            onChange={onFileChange}
          />
          <Button
            type="button"
            variant="outline"
            size="sm"
            loading={uploading}
            disabled={!canSubmitSensitive}
            onClick={() => fileInputRef.current?.click()}
          >
            {uploading ? `Đang tải lên… ${progress}%` : hoSo?.hasIdDocument ? 'Thay ảnh giấy tờ' : 'Tải ảnh giấy tờ'}
          </Button>
          {hoSo?.hasIdDocument && (
            <Button type="button" variant="ghost" size="sm" loading={opening} onClick={openDocument}>
              Xem ảnh đã tải
            </Button>
          )}
        </div>
        <p className="mt-2 text-xs text-ink-400">JPG, PNG, WEBP hoặc PDF — tối đa 5MB. File được mã hóa trước khi lưu.</p>
        {fileError && <p className="mt-1.5 text-xs font-medium text-red-600">{fileError}</p>}
      </div>

      {/* ---------- Xem trước (blob đã giải mã, không cache) ---------- */}
      <Modal
        open={!!preview}
        title="Ảnh giấy tờ định danh"
        subtitle={hoSo?.idDocumentUploadedAt ? `Tải lên ${formatDate(hoSo.idDocumentUploadedAt)}` : undefined}
        onClose={() => setPreview(null)}
        size="lg"
      >
        {preview &&
          (preview.mime === 'application/pdf' ? (
            <iframe title="Giấy tờ định danh" src={preview.url} className="h-[70vh] w-full rounded-lg border border-cream-200" />
          ) : (
            <img src={preview.url} alt="Giấy tờ định danh" className="mx-auto max-h-[70vh] rounded-lg object-contain" />
          ))}
      </Modal>
    </section>
  );
}
