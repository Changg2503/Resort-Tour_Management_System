import { useEffect, useState, type FormEvent } from 'react';
import { toast } from 'sonner';
import { useAuth } from '@/context/useAuth';
import { getErrorMessage, getFieldErrors } from '@/services/http';
import { nguoiDungService } from '@/services/nguoiDungService';
import type { MyAccountResponse, MyProfileFormValues } from '@/types';
import { validateMyProfile } from '@/validations/profile.validation';

/**
 * Hồ sơ "của tôi": GET /api/user/me (danh tính lấy từ token phía backend — chống IDOR)
 * và form sửa họ tên + SĐT (PUT /api/user/me), đồng bộ lại user trong AuthContext sau khi lưu.
 */
export function useMyProfile() {
  const { user, setUser } = useAuth();
  const [profile, setProfile] = useState<MyAccountResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [form, setForm] = useState<MyProfileFormValues>({ fullName: '', phone: '' });

  useEffect(() => {
    let alive = true;
    nguoiDungService
      .getMe()
      .then((data) => {
        if (!alive) return;
        setProfile(data);
        setForm({ fullName: data.fullName ?? '', phone: data.phone ?? '' });
      })
      .catch((apiError) => alive && toast.error(getErrorMessage(apiError)))
      .finally(() => alive && setLoading(false));
    return () => {
      alive = false;
    };
  }, []);

  const setField = (key: keyof MyProfileFormValues, value: string) =>
    setForm((current) => ({ ...current, [key]: value }));

  const resetForm = () => setForm({ fullName: profile?.fullName ?? '', phone: profile?.phone ?? '' });

  const isDirty =
    form.fullName.trim() !== (profile?.fullName ?? '') || form.phone.trim() !== (profile?.phone ?? '');

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    const nextErrors = validateMyProfile(form);
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length) return;

    setSaving(true);
    try {
      const updated = await nguoiDungService.updateMe({ fullName: form.fullName.trim(), phone: form.phone.trim() });
      setProfile(updated);
      if (user) setUser({ ...user, fullName: updated.fullName, phone: updated.phone });
      toast.success('Cập nhật thông tin thành công');
    } catch (apiError) {
      const fieldErrors = getFieldErrors(apiError);
      if (Object.keys(fieldErrors).length) setErrors(fieldErrors);
      else toast.error(getErrorMessage(apiError));
    } finally {
      setSaving(false);
    }
  };

  return { profile, loading, saving, errors, form, setField, resetForm, isDirty, submit };
}
