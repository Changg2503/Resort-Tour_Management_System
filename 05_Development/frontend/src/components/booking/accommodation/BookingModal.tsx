import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { LogIn, ShieldAlert, UserPlus, X } from 'lucide-react';
import { Dialog, DialogContent } from '../../ui/dialog';
import Button from '@/components/common/Button';
import BookingForm from './BookingForm';
import BookingReviewStep from './BookingReviewStep';
import BookingDepositStep from './BookingDepositStep';
import BookingSuccessView from './BookingSuccessView';
import { toast } from 'sonner';
import { useAuth } from '../../../context/useAuth';
import { datPhongService } from '../../../services';
import { getErrorMessage } from '../../../services/http';
import type { DatPhongFormData } from '../../../validations/datPhongValidation';
import type { DatPhongCreateRequest, DatPhongResponse, HangPhongResponse } from '../../../types';

interface BookingModalProps {
  isOpen: boolean;
  onClose: () => void;
  hangPhong: HangPhongResponse | null;
}

type Step = 'form' | 'review' | 'deposit' | 'success';

export default function BookingModal({ isOpen, onClose, hangPhong }: BookingModalProps) {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [step, setStep] = useState<Step>('form');
  const [formSnapshot, setFormSnapshot] = useState<DatPhongFormData | undefined>(undefined);
  const [payload, setPayload] = useState<DatPhongCreateRequest | null>(null);
  const [successBooking, setSuccessBooking] = useState<DatPhongResponse | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (!isOpen || !hangPhong) return null;

  // Reset dữ liệu đã điền khi thực sự đóng Modal
  const handleClose = () => {
    setStep('form');
    setFormSnapshot(undefined);
    setPayload(null);
    setSuccessBooking(null);
    onClose();
  };

  const handleLoginRedirect = () => {
    handleClose();
    navigate('/login', { state: { from: location.pathname } });
  };

  const handleRegisterRedirect = () => {
    handleClose();
    navigate('/register', { state: { from: location.pathname } });
  };

  const handleConfirmPaid = async () => {
    if (!payload) return;
    try {
      setSubmitting(true);
      // Đơn luôn tạo ở trạng thái PENDING - lễ tân xác nhận đã nhận cọc thì mới chuyển sang CONFIRMED.
      const created = await datPhongService.taoDatPhong(payload);
      setSuccessBooking(created);
      setStep('success');
    } catch (err: unknown) {
      toast.error(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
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

        {!isAuthenticated ? (
          <div className="py-6 px-2 text-center space-y-5">
            <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-gold-50 text-gold-600 ring-8 ring-gold-50/50">
              <ShieldAlert size={32} />
            </div>
            <div>
              <h2 className="text-2xl font-bold text-navy-900">Đăng nhập để đặt phòng</h2>
              <p className="mt-2 text-sm leading-relaxed text-ink-600 max-w-md mx-auto">
                Vui lòng đăng nhập hoặc tạo tài khoản mới trước khi tiến hành đặt phòng{' '}
                <strong className="text-navy-900">{hangPhong.name}</strong>. Đăng nhập giúp quý khách quản lý mã đặt phòng và dễ dàng theo dõi dịch vụ.
              </p>
            </div>
            <div className="pt-2 flex flex-col sm:flex-row justify-center gap-3">
              <Button
                variant="outline"
                onClick={handleRegisterRedirect}
                className="flex items-center justify-center gap-2"
              >
                <UserPlus size={18} />
                Tạo tài khoản mới
              </Button>
              <Button
                onClick={handleLoginRedirect}
                className="flex items-center justify-center gap-2"
              >
                <LogIn size={18} />
                Đăng nhập ngay
              </Button>
            </div>
          </div>
        ) : (
          <>
            {step === 'form' && (
              <div>
                <div className="mb-4">
                  <h2 className="text-2xl font-bold text-gray-900">Đặt phòng {hangPhong.name}</h2>
                  <p className="text-sm text-gray-500">Vui lòng điền thông tin để giữ phòng của bạn tại Phúc Nguyên Luxury Resort.</p>
                </div>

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
                onProceedToPayment={() => setStep('deposit')}
              />
            )}

            {step === 'deposit' && payload && (
              <BookingDepositStep
                payload={payload}
                hangPhong={hangPhong}
                onBack={() => setStep('review')}
                onConfirmPaid={handleConfirmPaid}
                loading={submitting}
              />
            )}

            {step === 'success' && successBooking && (
              <BookingSuccessView booking={successBooking} onClose={handleClose} />
            )}
          </>
        )}
      </DialogContent>
    </Dialog>
  );
}
