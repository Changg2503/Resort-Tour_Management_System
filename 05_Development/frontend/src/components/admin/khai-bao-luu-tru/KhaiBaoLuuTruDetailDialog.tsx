/* eslint-disable react-hooks/set-state-in-effect */
import { useCallback, useEffect, useState } from 'react';
import { Pencil, Trash2, UserPlus } from 'lucide-react';
import { toast } from 'sonner';
import Badge from '@/components/common/Badge';
import Button from '@/components/common/Button';
import { Loading } from '@/components/common/Feedback';
import { Dialog, DialogCloseButton, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { khaiBaoLuuTruService } from '@/services/khaiBaoLuuTruService';
import { getErrorMessage } from '@/services/http';
import { formatDate, formatDateTime } from '@/lib/format';
import { GENDER_LABEL, ID_TYPE_LABEL } from '@/lib/residence';
import type { KhaiBaoLuuTruNhomResponse, KhaiBaoLuuTruRequest, KhaiBaoLuuTruResponse } from '@/types';
import GuestDeclarationEditor from './GuestDeclarationEditor';
import { TrangThaiKhaiBaoBadge } from './TrangThaiKhaiBaoBadge';

interface Props {
  datPhongId: string;
  onClose: () => void;
  /** Gọi sau mỗi lần thêm / sửa / xóa để trang danh sách tải lại. */
  onChanged: () => void;
}

type EditorState = { mode: 'add'; chiTietId: string } | { mode: 'edit'; guest: KhaiBaoLuuTruResponse } | null;

export default function KhaiBaoLuuTruDetailDialog({ datPhongId, onClose, onChanged }: Props) {
  const [data, setData] = useState<KhaiBaoLuuTruNhomResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [editor, setEditor] = useState<EditorState>(null);
  const [saving, setSaving] = useState(false);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setData(await khaiBaoLuuTruService.layTheoDatPhong(datPhongId));
    } catch (err) {
      toast.error(getErrorMessage(err));
      onClose();
    } finally {
      setLoading(false);
    }
  }, [datPhongId, onClose]);

  useEffect(() => {
    void load();
  }, [load]);

  const canAdd = data?.bookingStatus === 'CHECKED_IN';
  const canEdit = data?.bookingStatus === 'CHECKED_IN' || data?.bookingStatus === 'CHECKED_OUT';

  const handleSubmit = async (payload: KhaiBaoLuuTruRequest) => {
    if (!editor) return;
    setSaving(true);
    try {
      if (editor.mode === 'add') {
        await khaiBaoLuuTruService.themKhach(payload);
        toast.success('Đã thêm khách lưu trú — nhớ gửi thông báo bổ sung cho công an');
      } else {
        await khaiBaoLuuTruService.capNhat(editor.guest.id, payload);
        toast.success('Đã cập nhật khai báo lưu trú');
      }
      setEditor(null);
      await load();
      onChanged();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id: string) => {
    setSaving(true);
    try {
      await khaiBaoLuuTruService.xoa(id);
      toast.success('Đã xóa khách khỏi khai báo');
      setConfirmDeleteId(null);
      await load();
      onChanged();
    } catch (err) {
      toast.error(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-4xl">
        <DialogHeader>
          <div>
            <DialogTitle>Khai báo lưu trú {data ? `— #${data.bookingCode}` : ''}</DialogTitle>
            {data && (
              <DialogDescription>
                {data.contactName} · {formatDate(data.checkInDate)} → {formatDate(data.checkOutDate)} · {data.bookingStatus}
              </DialogDescription>
            )}
          </div>
          <DialogCloseButton />
        </DialogHeader>

        <div className="max-h-[75vh] space-y-5 overflow-y-auto px-6 py-5">
          {loading && !data ? (
            <Loading label="Đang tải khai báo…" />
          ) : data ? (
            <>
              {!canAdd && (
                <p className="rounded-lg border border-cream-200 bg-cream-50 p-2.5 text-xs text-ink-600">
                  Chỉ thêm / xóa khách khi đơn đang ở (CHECKED_IN). {canEdit ? 'Vẫn có thể sửa thông tin đã khai báo.' : ''}
                </p>
              )}

              {editor && (
                <GuestDeclarationEditor
                  key={editor.mode === 'edit' ? editor.guest.id : `add-${editor.chiTietId}`}
                  guest={editor.mode === 'edit' ? editor.guest : null}
                  rooms={data.phong}
                  defaultChiTietId={editor.mode === 'add' ? editor.chiTietId : editor.guest.chiTietDatPhongId}
                  saving={saving}
                  onCancel={() => setEditor(null)}
                  onSubmit={handleSubmit}
                />
              )}

              {data.phong.map((room) => (
                <section key={room.chiTietDatPhongId} className="space-y-2">
                  <div className="flex items-center justify-between">
                    <h4 className="text-sm font-bold text-navy-900">
                      Phòng {room.roomNumber ?? '?'}
                      <span className="ml-2 text-xs font-medium text-ink-400">{room.hangPhongName}</span>
                    </h4>
                    {canAdd && (
                      <Button
                        type="button"
                        size="sm"
                        variant="outline"
                        className="flex items-center gap-1"
                        onClick={() => setEditor({ mode: 'add', chiTietId: room.chiTietDatPhongId })}
                      >
                        <UserPlus size={14} /> Thêm khách
                      </Button>
                    )}
                  </div>

                  {room.khach.length === 0 ? (
                    <p className="rounded-lg border border-dashed border-amber-300 bg-amber-50 p-3 text-xs text-amber-800">
                      Chưa có khách nào được khai báo cho phòng này.
                    </p>
                  ) : (
                    <div className="overflow-x-auto rounded-xl border border-cream-200">
                      <table className="w-full min-w-[720px] text-left text-xs">
                        <thead className="bg-cream-50 text-[11px] uppercase tracking-wide text-ink-500">
                          <tr>
                            <th className="px-3 py-2">Họ tên</th>
                            <th className="px-3 py-2">Ngày sinh / Giới tính</th>
                            <th className="px-3 py-2">Giấy tờ</th>
                            <th className="px-3 py-2">Quốc tịch / Thường trú</th>
                            <th className="px-3 py-2">Trạng thái</th>
                            <th className="px-3 py-2 text-right">Thao tác</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-cream-100">
                          {room.khach.map((g) => (
                            <tr key={g.id} className="align-top">
                              <td className="px-3 py-2.5">
                                <div className="font-semibold text-navy-900">{g.fullName}</div>
                                {g.isPrimaryGuest && <Badge tone="gold" className="mt-1">Đại diện</Badge>}
                              </td>
                              <td className="px-3 py-2.5">
                                {formatDate(g.dateOfBirth)}
                                <div className="text-ink-400">{GENDER_LABEL[g.gender]}</div>
                              </td>
                              <td className="px-3 py-2.5">
                                <div className="text-ink-400">{ID_TYPE_LABEL[g.idType]}</div>
                                <div className="font-mono">{g.idNumberMasked ?? '—'}</div>
                              </td>
                              <td className="px-3 py-2.5">
                                {g.nationality}
                                <div className="max-w-[220px] text-ink-400">{g.permanentAddress || '—'}</div>
                              </td>
                              <td className="px-3 py-2.5">
                                <TrangThaiKhaiBaoBadge trangThai={g.trangThai} />
                                <div className="mt-1 text-[11px] text-ink-400">
                                  {g.exportedAt
                                    ? `Gửi ${formatDateTime(g.exportedAt)}${g.exportedByName ? ` · ${g.exportedByName}` : ''}`
                                    : `Hạn ${formatDateTime(g.hanKhaiBao)}`}
                                </div>
                              </td>
                              <td className="px-3 py-2.5 text-right">
                                {confirmDeleteId === g.id ? (
                                  <div className="flex justify-end gap-1">
                                    <Button type="button" size="sm" variant="danger" loading={saving} onClick={() => handleDelete(g.id)}>
                                      Xóa
                                    </Button>
                                    <Button type="button" size="sm" variant="ghost" onClick={() => setConfirmDeleteId(null)}>
                                      Hủy
                                    </Button>
                                  </div>
                                ) : (
                                  <div className="flex justify-end gap-1">
                                    {canEdit && (
                                      <button
                                        type="button"
                                        onClick={() => setEditor({ mode: 'edit', guest: g })}
                                        className="rounded p-1.5 text-navy-900 hover:bg-cream-100"
                                        title="Sửa"
                                        aria-label={`Sửa khai báo ${g.fullName}`}
                                      >
                                        <Pencil size={14} />
                                      </button>
                                    )}
                                    {canAdd && !g.isPrimaryGuest && !g.exportedAt && (
                                      <button
                                        type="button"
                                        onClick={() => setConfirmDeleteId(g.id)}
                                        className="rounded p-1.5 text-red-500 hover:bg-red-50"
                                        title="Xóa khách khai nhầm"
                                        aria-label={`Xóa ${g.fullName}`}
                                      >
                                        <Trash2 size={14} />
                                      </button>
                                    )}
                                  </div>
                                )}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>
              ))}
            </>
          ) : null}
        </div>
      </DialogContent>
    </Dialog>
  );
}
