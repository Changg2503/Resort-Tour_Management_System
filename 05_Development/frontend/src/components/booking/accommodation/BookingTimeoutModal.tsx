import { Dialog, DialogContent } from '@/components/ui/dialog';
import Button from '@/components/common/Button';

interface BookingTimeoutModalProps {
  open: boolean;
  onReload: () => void;
}

/**
 * Modal cảnh báo khi hết thời gian giữ chỗ tạm thời (8 phút),
 * yêu cầu khách tải lại trang để cập nhật tình trạng phòng và giá mới nhất.
 */
export default function BookingTimeoutModal({ open, onReload }: BookingTimeoutModalProps) {
  return (
    <Dialog open={open}>
      <DialogContent className="max-w-lg p-8 text-center shadow-2xl [&>button]:hidden">
        {/* Logo / Brand Icon */}
        <div className="flex justify-center mb-4">
          <div className="flex flex-col items-center">
            <svg className="w-12 h-12 text-gold-500" viewBox="0 0 24 24" fill="currentColor">
              <path d="M12 2L15 9H22L16.5 13.5L18.5 21L12 16.5L5.5 21L7.5 13.5L2 9H9L12 2Z" />
            </svg>
            <span className="mt-2 text-lg font-serif font-bold tracking-widest text-gold-600 uppercase">
              PHUCNGUYEN
            </span>
          </div>
        </div>

        <h2 className="text-2xl font-bold text-ink-900 sm:text-3xl">Chào mừng bạn đã quay lại!</h2>
        <p className="mt-3 text-sm text-ink-600 leading-relaxed max-w-md mx-auto">
          Giá phòng có thể đã thay đổi, vui lòng tải lại trang để có cập nhật giá mới nhất
        </p>

        <div className="mt-8 flex justify-center">
          <Button
            type="button"
            onClick={onReload}
            className="w-full sm:w-auto px-10 py-3.5 bg-gold-500 hover:bg-gold-600 text-white font-bold text-sm tracking-wider uppercase transition shadow-md active:scale-95"
          >
            TẢI LẠI TRANG
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
