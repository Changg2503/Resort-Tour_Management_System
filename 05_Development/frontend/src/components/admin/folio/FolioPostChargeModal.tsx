import React, { useState } from 'react';
import { PlusCircle, X } from 'lucide-react';
import Button from '@/components/common/Button';
import { Input, Select, Textarea } from '@/components/common/Field';
import { Dialog, DialogContent } from '@/components/ui/dialog';
import type { FolioItem, FolioPostChargePayload, TransactionDirection, TransactionType } from '@/types/folio.interface';

interface FolioPostChargeModalProps {
  folio: FolioItem;
  onClose: () => void;
  onSubmit: (payload: FolioPostChargePayload) => Promise<void>;
}

export function FolioPostChargeModal({
  folio,
  onClose,
  onSubmit,
}: FolioPostChargeModalProps) {
  const [transactionType, setTransactionType] = useState<TransactionType>('FNB');
  const [direction, setDirection] = useState<TransactionDirection>('DEBIT');
  const [amount, setAmount] = useState<string>('');
  const [description, setDescription] = useState<string>('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const numAmount = Number(amount);
    if (!numAmount || numAmount <= 0) {
      return;
    }
    if (!description.trim()) {
      return;
    }

    setLoading(true);
    try {
      await onSubmit({
        transactionType,
        direction,
        amount: numAmount,
        description: description.trim(),
      });
      onClose();
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open onOpenChange={onClose}>
      <DialogContent className="max-w-md p-6 space-y-4">
        <div className="flex items-center justify-between border-b border-cream-200 pb-3">
          <div className="flex items-center gap-2">
            <PlusCircle size={20} className="text-gold-600" />
            <h3 className="font-bold text-navy-900">Ghi Nợ Dịch Vụ Vào Folio #{folio.folioNumber}</h3>
          </div>
          <button onClick={onClose} className="text-ink-400 hover:text-navy-900">
            <X size={20} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 text-xs">
          <div>
            <label className="block font-semibold text-navy-900 mb-1">Loại dịch vụ phát sinh *</label>
            <Select
              value={transactionType}
              onChange={(e) => setTransactionType(e.target.value as TransactionType)}
              className="text-xs"
            >
              <option value="FNB">Ăn uống tại Nhà hàng / Phục vụ tại phòng (F&B)</option>
              <option value="TOUR">Tour du lịch & Trải nghiệm 5★</option>
              <option value="ROOM">Phí tiền phòng bổ sung / Nâng hạng phòng</option>
              <option value="ADJUSTMENT">Khoản phí / Điều chỉnh khác</option>
            </Select>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-navy-900 mb-1">Chiều giao dịch *</label>
              <Select
                value={direction}
                onChange={(e) => setDirection(e.target.value as TransactionDirection)}
                className="text-xs"
              >
                <option value="DEBIT">DEBIT (+ Ghi nợ khách)</option>
                <option value="CREDIT">CREDIT (- Trả tiền / Giảm giá)</option>
              </Select>
            </div>

            <Input
              label="Số tiền (VNĐ) *"
              type="number"
              placeholder="VD: 500000"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              required
            />
          </div>

          <Textarea
            label="Mô tả chi tiết giao dịch *"
            placeholder="VD: Phục vụ bữa tối tại phòng 302, Đặt vé Tour Bà Nà Hills tại quầy..."
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={3}
            required
          />

          <div className="flex gap-2 pt-2">
            <Button type="button" variant="outline" onClick={onClose} className="flex-1 text-xs">
              Hủy
            </Button>
            <Button
              type="submit"
              loading={loading}
              className="flex-1 bg-gold-600 hover:bg-gold-700 text-navy-950 font-bold text-xs"
            >
              Xác nhận Ghi nợ
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
