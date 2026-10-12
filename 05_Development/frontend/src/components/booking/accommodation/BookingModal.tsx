import { useState } from 'react';
import { Link } from 'react-router-dom';
import { X } from 'lucide-react';
import { Dialog, DialogContent } from '../../ui/dialog';
import BookingForm from './BookingForm';
import BookingReviewStep from './BookingReviewStep';
import BookingPaymentStep from './BookingPaymentStep';
import BookingSuccessView from './BookingSuccessView';
import { toast } from 'sonner';
import { useAuth } from '../../../context/useAuth';
import { datPhongService } from '../../../services';
import { getErrorMessage } from '../../../services/http';
import PATH from '@/configs/path';
import PendingPaymentNotice from '@/components/payment/PendingPaymentNotice';
import type { DatPhongFormData } from '../../../validations/datPhongValidation';
import type { DatPhongCreateRequest, DatPhongResponse, HangPhongResponse } from '../../../types';

interface BookingModalProps {
  isOpen: boolean;
  onClose: () => void;
  hangPhong: HangPhongResponse | null;
}

type Step = 'form' | 'review' | 'payment' | 'success';

/**
 * PAY-08: khách có hoặc không có tài khoản đều đặt được.
 * Luồng: form → review → (tạo đơn PENDING + QR SePay) → thanh toán 100% → thành công (hiện mã đơn để khách tra cứu).
 */
export default function BookingModal({ isOpen, onClose, hangPhong }: BookingModalProps) {
  const { isAuthenticated } = useAuth();

  const [step, setStep] = useState<Step>('form');
  const [formSnapshot, setFormSnapshot] = useState<DatPhongFormData | undefined>(undefined);
  const [payload, setPayload] = useState<DatPhongCreateRequest | null>(null);
  const [createdBooking, setCreatedBooking] = useState<DatPhongResponse | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (!isOpen || !hangPhong) return null;

  // Reset dữ liệu đã điền khi thực sự đóng Modal
  const handleClose = () => {
    setStep('form');
    setFormSnapshot(undefined);
    setPayload(null);
    setCreatedBooking(null);
    onClose();
  };

  // Tạo đơn PENDING (giữ phòng) + nhận QR SePay trong cùng response
  const handleProceedToPayment = async () => {
    if (!payload) return;
    try {
      setSubmitting(true);
      const created = await datPhongService.taoDatPhong(payload);
      setCreatedBooking(created);
      setStep('payment');
    } catch (err: unknown) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handlePaid = () => {
    toast.success('Thanh toán thành công — đặt phòng đã được xác nhận!');
    setCreatedBooking((prev) => (prev ? { ...prev, status: 'CONFIRMED', depositAmount: prev.estimatedTotal } : prev));
    setStep('success');
  };

  const handleExpired = () => {
    toast.error('Đơn đã hết thời gian giữ phòng và bị hủy tự động. Vui lòng đặt lại.');
    handleClose();
  };

  return (
    <Dialog open={isOpen} onOpenChange={(open) => !open && handleClose()}>
      <DialogContent className="relative max-w-2xl p-6 transition-all">
        {/* Nút đóng */}
        <button
          onClick={handleClose}
          className="absolute right-4 top-4 rounded-full p-2 text-gray-400 hover:bg-gray-100 hover:text-gray-600"
        >
          <X size={20} />
        </button>

        {step === 'form' && (
          <div>
            <div className="mb-4">
              <h2 className="text-2xl font-bold text-gray-900">Đặt phòng {hangPhong.name}</h2>
              <p className="text-sm text-gray-500">Vui lòng điền thông tin để giữ phòng của bạn tại Phúc Nguyên Luxury Resort.</p>
              {!isAuthenticated && (
                <p className="mt-2 text-xs text-gray-500">
                  Không cần tài khoản — dùng mã đơn và email để tra cứu đơn.{' '}
                  <Link to={PATH.LOGIN} onClick={handleClose} className="font-semibold text-emerald-700 underline">
                    Đăng nhập
                  </Link>{' '}
                  để theo dõi đơn trong "Đặt chỗ của tôi".
                </p>
              )}
            </div>

            <PendingPaymentNotice onResume={handleClose} />

            <BookingForm
              hangPhong={hangPhong}
              initialValues={formSnapshot}
              onSubmit={(fd, p) => {
                setFormSnapshot(fd);
                setPayload(p);
                setStep('review');
              }}
              onCancel={handleClose}
            />
          </div>
        )}

        {step === 'review' && payload && (
          <BookingReviewStep
            payload={payload}
            hangPhong={hangPhong}
            onBack={() => setStep('form')}
            onProceedToPayment={handleProceedToPayment}
            loading={submitting}
          />
        )}

        {step === 'payment' && createdBooking && (
          <BookingPaymentStep booking={createdBooking} onPaid={handlePaid} onExpired={handleExpired} />
        )}

        {step === 'success' && createdBooking && (
          <BookingSuccessView booking={createdBooking} onClose={handleClose} />
        )}
      </DialogContent>
    </Dialog>
  );
}
