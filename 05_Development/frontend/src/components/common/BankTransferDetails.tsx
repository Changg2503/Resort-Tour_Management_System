import { useState } from 'react';
import { Check, Copy, Landmark, QrCode } from 'lucide-react';
import { BANK_TRANSFER_INFO } from '@/constants/payment.constants';

interface BankAccountInfo {
  bankName: string;
  accountNumber: string;
  accountHolder: string;
}

interface BankTransferDetailsProps {
  amount: number;
  transferContent: string;
  amountLabel?: string;
  /** QR SePay do backend dựng (khớp tài khoản đã liên kết SePay). Không truyền -> VietQR theo BANK_TRANSFER_INFO. */
  qrUrl?: string;
  bank?: BankAccountInfo;
  online?: boolean; // Kiểm tra thanh toán tại trực tiếp quầy hay online
}

export default function BankTransferDetails({
  amount,
  transferContent,
  amountLabel = 'Số tiền cần chuyển khoản',
  qrUrl: providedQrUrl,
  bank,
  online = true,
}: BankTransferDetailsProps) {
  const roundedAmount = Math.round(amount);
  const amountText = roundedAmount.toLocaleString('vi-VN');
  const qrUrl = providedQrUrl ?? createVietQrUrl(roundedAmount, transferContent);
  const account: BankAccountInfo = bank ?? BANK_TRANSFER_INFO;

  return (
    <div className="space-y-4">
      <div className="rounded-xl border border-amber-200 bg-amber-50/60 p-2 text-center">
        <p className="text-xs text-amber-800">{amountLabel}</p>
        <p className="text-2xl font-black text-amber-700">{amountText} VNĐ</p>
      </div>

      <div className={`grid grid-cols-1 gap-4 ${online && "sm:grid-cols-2"}`}>
        <div className="space-y-2 rounded-xl border border-gray-200 p-4 text-center">
          <h3 className="flex items-center justify-center gap-1.5 text-xs font-bold uppercase tracking-wider text-gray-600">
            <QrCode size={14} /> Quét mã QR
          </h3>
          <img src={qrUrl} alt="Mã VietQR chuyển khoản" className="mx-auto h-40 w-40 rounded-lg border border-gray-100 object-contain" />
          <p className="text-[11px] text-gray-400">Quét bằng ứng dụng ngân hàng hoặc Mobile Banking</p>
        </div>

        {online && (
          <div className="space-y-2 rounded-xl border border-gray-200 p-4 text-left">
            <h3 className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-gray-600">
              <Landmark size={14} /> Hoặc chuyển khoản thủ công
            </h3>
            <CopyRow label="Ngân hàng" value={account.bankName} />
            <CopyRow label="Số tài khoản" value={account.accountNumber} />
            <CopyRow label="Chủ tài khoản" value={account.accountHolder} />
            <CopyRow label="Số tiền" value={amountText} />
            <CopyRow label="Nội dung chuyển khoản" value={transferContent} />
          </div>
        )}
      </div>
    </div>
  );
}

function createVietQrUrl(amount: number, transferContent: string) {
  const { bankCode, accountNumber, accountHolder } = BANK_TRANSFER_INFO;
  const params = new URLSearchParams({
    amount: String(amount),
    addInfo: transferContent,
    accountName: accountHolder,
  });
  return `https://img.vietqr.io/image/${bankCode}-${accountNumber}-compact2.png?${params.toString()}`;
}

function CopyRow({ label, value }: { label: string; value: string }) {
  const [copied, setCopied] = useState(false);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(value);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1500);
    } catch {
      // Clipboard API có thể bị chặn; giá trị vẫn hiển thị để người dùng sao chép thủ công.
    }
  };

  return (
    <div className="flex items-center justify-between gap-3 rounded-lg border border-gray-200 bg-white px-3 py-2">
      <div className="min-w-0">
        <p className="text-[11px] text-gray-500">{label}</p>
        <p className="truncate font-mono text-sm font-semibold text-gray-900" title={value}>{value}</p>
      </div>
      <button type="button" onClick={handleCopy} className="shrink-0 rounded-lg border border-gray-200 p-2 text-gray-500 hover:bg-gray-50 hover:text-gray-700" title={`Sao chép ${label.toLowerCase()}`}>
        {copied ? <Check size={14} className="text-emerald-600" /> : <Copy size={14} />}
      </button>
    </div>
  );
}
