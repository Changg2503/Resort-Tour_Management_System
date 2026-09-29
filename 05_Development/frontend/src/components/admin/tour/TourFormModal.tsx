/* eslint-disable react-hooks/set-state-in-effect */
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import Modal from '@/components/common/Modal';
import Button from '@/components/common/Button';
import { Input, Textarea } from '@/components/common/Field';
import { adminTourService } from '../../../services/adminTourService';
import { getErrorMessage, getFieldErrors } from '../../../services/http';
import type { TourRequest, TourResponse } from '../../../types';
import { formatDate } from '../../../lib/format';
import { formatTime } from '@/lib/tourFormat';

interface Props {
  open: boolean;
  /** null = tạo mới */
  editing: TourResponse | null;
  onClose: () => void;
  onSaved: (msg: string) => void;
}

interface FormState {
  code: string;
  name: string;
  description: string;
  itinerary: string;
  durationHours: string;
  pricePerPerson: string;
  minParticipants: string;
  meetingPoint: string;
  latitude: string;
  longitude: string;
  safetyWarning: string;
  insuranceInfo: string;
  refundPolicy: string;
  isActive: boolean;
  images: string[];
}

const EMPTY: FormState = {
  code: '',
  name: '',
  description: '',
  itinerary: '',
  durationHours: '',
  pricePerPerson: '',
  minParticipants: '1',
  meetingPoint: '',
  latitude: '',
  longitude: '',
  safetyWarning: '',
  insuranceInfo: '',
  refundPolicy: '',
  isActive: true,
  images: [],
};

/** UC04 — Thêm / sửa tour. BR-LEGAL-16: bắt buộc 3 thông tin pháp lý; BR-BIZ-08: mở bán phải có ảnh. */
export default function TourFormModal({ open, editing, onClose, onSaved }: Props) {
  const [form, setForm] = useState<FormState>(EMPTY);
  const [newImage, setNewImage] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const [departureCapacities, setDepartureCapacities] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) return;
    setErrors({});
    setNewImage('');
    setDepartureCapacities(
      Object.fromEntries((editing?.departures ?? []).map((departure) => [departure.id, String(departure.capacity)]))
    );
    setForm(
      editing
        ? {
          code: editing.code,
          name: editing.name,
          description: editing.description ?? '',
          itinerary: editing.itinerary ?? '',
          durationHours: String(editing.durationHours ?? ''),
          pricePerPerson: String(editing.pricePerPerson ?? ''),
          minParticipants: '1',
          meetingPoint: editing.meetingPoint ?? '',
          latitude: editing.latitude != null ? String(editing.latitude) : '',
          longitude: editing.longitude != null ? String(editing.longitude) : '',
          safetyWarning: editing.safetyWarning ?? '',
          insuranceInfo: editing.insuranceInfo ?? '',
          refundPolicy: editing.refundPolicy ?? '',
          isActive: editing.isActive,
          images: editing.images ?? [],
        }
        : EMPTY
    );
  }, [open, editing]);

  const set = <K extends keyof FormState>(key: K, value: FormState[K]) =>
    setForm((f) => ({ ...f, [key]: value }));

  const addImage = () => {
    const url = newImage.trim();
    if (!url) return;
    if (!/^https?:\/\//i.test(url)) {
      setErrors((e) => ({ ...e, images: 'URL ảnh phải bắt đầu bằng http:// hoặc https://' }));
      return;
    }
    if (!form.images.includes(url)) set('images', [...form.images, url]);
    setNewImage('');
    setErrors((e) => ({ ...e, images: '' }));
  };

  const moveImage = (index: number, dir: -1 | 1) => {
    const next = [...form.images];
    const target = index + dir;
    if (target < 0 || target >= next.length) return;
    [next[index], next[target]] = [next[target], next[index]];
    set('images', next);
  };

  const validate = (): boolean => {
    const e: Record<string, string> = {};
    if (!form.code.trim()) e.code = 'Mã tour là bắt buộc';
    else if (!/^[A-Za-z0-9_-]+$/.test(form.code.trim())) e.code = "Chỉ gồm chữ, số, '-' hoặc '_'";
    if (!form.name.trim()) e.name = 'Tên tour là bắt buộc';
    if (!(Number(form.durationHours) >= 0.5)) e.durationHours = 'Thời lượng tối thiểu 0,5 giờ';
    if (!(Number(form.pricePerPerson) > 0)) e.pricePerPerson = 'Giá tour phải lớn hơn 0';
    for (const departure of editing?.departures ?? []) {
      const capacity = Number(departureCapacities[departure.id]);
      if (!Number.isInteger(capacity) || capacity < departure.bookedSeats) {
        e[`capacity-${departure.id}`] = `Sức chứa không được thấp hơn ${departure.bookedSeats} chỗ đã đặt`;
      }
    }
    if (!!form.latitude !== !!form.longitude) e.latitude = 'Nhập đủ cả vĩ độ và kinh độ, hoặc bỏ trống cả hai';
    if (!form.safetyWarning.trim()) e.safetyWarning = 'Bắt buộc theo Luật Du lịch 2017, Chương VI';
    if (!form.insuranceInfo.trim()) e.insuranceInfo = 'Bắt buộc theo Luật Du lịch 2017, Chương VI';
    if (!form.refundPolicy.trim()) e.refundPolicy = 'Chính sách hoàn tiền là bắt buộc';
    if (form.isActive && form.images.length === 0) e.images = 'Tour đang mở bán phải có ít nhất 1 ảnh';
    setErrors(e);
    return Object.keys(e).length === 0;
  };

  const submit = async () => {
    if (!validate()) return;
    const payload: TourRequest = {
      code: form.code.trim(),
      name: form.name.trim(),
      description: form.description,
      itinerary: form.itinerary,
      durationHours: Number(form.durationHours),
      pricePerPerson: Number(form.pricePerPerson),
      minParticipants: 1,
      meetingPoint: form.meetingPoint,
      latitude: form.latitude ? Number(form.latitude) : null,
      longitude: form.longitude ? Number(form.longitude) : null,
      safetyWarning: form.safetyWarning,
      insuranceInfo: form.insuranceInfo,
      refundPolicy: form.refundPolicy,
      isActive: form.isActive,
      images: form.images,
    };
    setSaving(true);
    try {
      if (editing) {
        const departureUpdates = editing.departures
          .filter((departure) => Number(departureCapacities[departure.id]) !== departure.capacity)
          .map((departure) => adminTourService.capNhatLichKhoiHanh(departure.id, {
            departureDate: departure.departureDate,
            departureTime: departure.departureTime,
            capacity: Number(departureCapacities[departure.id]),
            guideId: departure.guideId ?? null,
            status: departure.status,
          }));
        await Promise.all([adminTourService.capNhatTour(editing.id, payload), ...departureUpdates]);
        onSaved('Đã cập nhật tour');
      } else {
        await adminTourService.taoTour(payload);
        onSaved('Đã tạo tour mới');
      }
      onClose();
    } catch (err) {
      setErrors(getFieldErrors(err));
      toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={open}
      size="lg"
      title={editing ? `Sửa tour ${editing.code}` : 'Thêm tour mới'}
      subtitle="Tour Catalog Management (UC04)"
      onClose={saving ? () => undefined : onClose}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>Hủy</Button>
          <Button onClick={submit} loading={saving}>{editing ? 'Lưu thay đổi' : 'Tạo tour'}</Button>
        </>
      }
    >
      <div className="space-y-6">
        <section className="space-y-4 rounded-2xl bg-cream-50 p-4 ring-1 ring-cream-200">
          <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900">Thông tin cơ bản</h3>
          <div className="grid gap-4 sm:grid-cols-[1fr_2fr]">
            <Input label="Mã tour" required value={form.code} maxLength={20}
              onChange={(e) => set('code', e.target.value.toUpperCase())} error={errors.code} placeholder="TOUR-BANA" />
            <Input label="Tên tour" required value={form.name} maxLength={180}
              onChange={(e) => set('name', e.target.value)} error={errors.name} />
          </div>

          <div className="grid gap-4 sm:grid-cols-3">
            <Input label="Giá / người (VNĐ)" required type="number" min={1} value={form.pricePerPerson}
              onChange={(e) => set('pricePerPerson', e.target.value)} error={errors.pricePerPerson} />
            <Input label="Thời lượng (giờ)" required type="number" min={0.5} step={0.5} value={form.durationHours}
              onChange={(e) => set('durationHours', e.target.value)} error={errors.durationHours} />
            {/* <div className="rounded-xl bg-white px-4 py-2.5 ring-1 ring-cream-300">
              <p className="text-xs font-bold uppercase tracking-wider text-ink-600">Số khách tối thiểu</p>
              <p className="mt-1 font-bold text-navy-900">1 người</p>
            </div> */}
            <Input label="Số khách tối thiểu" required type="number" min={0.5} step={0.5} value={form.minParticipants}
              onChange={(e) => set('minParticipants', e.target.value)} error={errors.minParticipants} />
          </div>

          <Textarea label="Mô tả" className="min-h-32" value={form.description} onChange={(e) => set('description', e.target.value)} />
          <Textarea label="Lịch trình (mỗi dòng một chặng)" className="min-h-40 font-mono" value={form.itinerary}
            onChange={(e) => set('itinerary', e.target.value)} placeholder={'06:30 Đón tại resort\n08:00 Di chuyển đến điểm tham quan\n12:00 Ăn trưa\n16:30 Về resort'} />
        </section>

        <section className="space-y-4 rounded-2xl bg-white p-4 ring-1 ring-cream-200">
          <h3 className="text-sm font-bold uppercase tracking-wider text-navy-900">Điểm hẹn và vị trí</h3>
          <div className="grid gap-4 sm:grid-cols-[2fr_1fr_1fr]">
            <Input label="Điểm hẹn" value={form.meetingPoint} maxLength={255}
              onChange={(e) => set('meetingPoint', e.target.value)} />
            <Input label="Vĩ độ" type="number" step="any" value={form.latitude}
              onChange={(e) => set('latitude', e.target.value)} error={errors.latitude} placeholder="15.9990" />
            <Input label="Kinh độ" type="number" step="any" value={form.longitude}
              onChange={(e) => set('longitude', e.target.value)} error={errors.longitude} placeholder="107.9889" />
          </div>
        </section>

        {editing && editing.departures.length > 0 && (
          <section className="space-y-3 rounded-2xl bg-blue-50 p-4 ring-1 ring-blue-200">
            <div>
              <h3 className="text-sm font-bold uppercase tracking-wider text-blue-900">Số chỗ theo lịch khởi hành</h3>
              <p className="mt-1 text-xs text-blue-700">Số chỗ còn lại = sức chứa − số chỗ đã đặt. Chỉ sửa được sức chứa và không thể giảm thấp hơn số đã đặt.</p>
            </div>
            <div className="grid gap-3 sm:grid-cols-2">
              {editing.departures.map((departure) => {
                const capacity = Number(departureCapacities[departure.id] ?? departure.capacity);
                return (
                  <div key={departure.id} className="rounded-xl bg-white p-3 ring-1 ring-blue-200">
                    <p className="mb-2 text-sm font-bold text-navy-900">{formatDate(departure.departureDate)} · {formatTime(departure.departureTime)}</p>
                    <div className="grid grid-cols-[1fr_auto] items-start gap-3">
                      <Input label="Sức chứa" type="number" min={departure.bookedSeats} max={500}
                        value={departureCapacities[departure.id] ?? ''}
                        onChange={(event) => setDepartureCapacities((current) => ({ ...current, [departure.id]: event.target.value }))}
                        error={errors[`capacity-${departure.id}`]} />
                      <div className="pt-6 text-right text-xs text-ink-400">
                        <p>Đã đặt: <strong className="text-navy-900">{departure.bookedSeats}</strong></p>
                        <p>Còn lại: <strong className="text-emerald-700">{Math.max(0, capacity - departure.bookedSeats)}</strong></p>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        )}

        <div className="rounded-xl bg-amber-50 p-4 ring-1 ring-amber-200">
          <p className="mb-3 text-xs font-bold uppercase tracking-wider text-amber-800">
            Thông tin bắt buộc — Luật Du lịch 2017, Chương VI
          </p>
          <div className="space-y-3">
            <Textarea label="Cảnh báo an toàn" required value={form.safetyWarning}
              onChange={(e) => set('safetyWarning', e.target.value)} error={errors.safetyWarning} />
            <Textarea label="Thông tin bảo hiểm" required value={form.insuranceInfo}
              onChange={(e) => set('insuranceInfo', e.target.value)} error={errors.insuranceInfo} />
            <Textarea label="Chính sách hoàn tiền (tiếng Việt & tiếng Anh)" required value={form.refundPolicy}
              onChange={(e) => set('refundPolicy', e.target.value)} error={errors.refundPolicy}
              placeholder={'VI: Hủy trước 24 giờ hoàn 100%...\nEN: Cancel 24h+ before departure: 100% refund...'} />
          </div>
        </div>

        <div>
          <p className="mb-1.5 text-xs font-bold uppercase tracking-wider text-ink-600">Ảnh tour (URL)</p>
          <div className="flex gap-2">
            <input
              value={newImage}
              onChange={(e) => setNewImage(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  addImage();
                }
              }}
              placeholder="https://..."
              className="w-full rounded-xl border border-cream-300 px-4 py-2.5 text-sm focus:border-gold-500 focus:outline-none focus:ring-4 focus:ring-gold-500/15"
            />
            <Button type="button" variant="dark" onClick={addImage}>Thêm</Button>
          </div>
          {errors.images && <p className="mt-1.5 text-xs font-medium text-red-600">{errors.images}</p>}
          {form.images.length > 0 && (
            <div className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-4">
              {form.images.map((url, i) => (
                <div key={url} className="group relative overflow-hidden rounded-xl ring-1 ring-cream-200">
                  <img src={url} alt="" className="aspect-4/3 w-full object-cover" />
                  {i === 0 && (
                    <span className="absolute left-1.5 top-1.5 rounded bg-gold-500 px-1.5 py-0.5 text-[10px] font-black text-navy-900">
                      Ảnh bìa
                    </span>
                  )}
                  <div className="absolute inset-x-0 bottom-0 flex justify-between bg-navy-950/70 px-1.5 py-1 text-xs font-bold text-white">
                    <span className="flex gap-2">
                      <button type="button" onClick={() => moveImage(i, -1)} aria-label="Lên trước">←</button>
                      <button type="button" onClick={() => moveImage(i, 1)} aria-label="Ra sau">→</button>
                    </span>
                    <button type="button" className="text-red-300"
                      onClick={() => set('images', form.images.filter((u) => u !== url))}>
                      Xóa
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        <label className="flex cursor-pointer items-center gap-2 text-sm font-semibold text-navy-900">
          <input type="checkbox" className="h-4 w-4 accent-gold-500" checked={form.isActive}
            onChange={(e) => set('isActive', e.target.checked)} />
          Mở bán ngay (hiển thị cho khách)
        </label>
      </div>
    </Modal>
  );
}
