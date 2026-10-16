import type { ReactNode } from 'react';
import Logo from './Logo';
import { RESORT_NAME } from "@/constants/system.constant";

/** Bố cục 2 cột dùng chung cho trang Đăng nhập / Đăng ký. */
export default function AuthShell({
  title,
  subtitle,
  children,
  footer,
}: {
  title: string;
  subtitle?: ReactNode;
  children: ReactNode;
  footer: ReactNode;
}) {
  return (
    <div className="site-public grid min-h-screen lg:grid-cols-2 ">
      <div className="relative hidden overflow-hidden lg:block">
        <img
          src="https://images.unsplash.com/photo-1540541338287-41700207dee6?auto=format&fit=crop&w=1400&q=75"
          alt=""
          className="absolute inset-0 h-full w-full object-cover"
        />
        <div className="absolute inset-0 bg-linear-to-t from-black/70 via-black/25 to-black/30" />
        <div className="relative flex h-full flex-col justify-between p-12">
          <Logo light className="items-start" />
          <div>
            <p className="eyebrow text-gold-400">{RESORT_NAME}</p>
            <h2 className="mt-4 max-w-md text-5xl leading-tight text-white">
              Thiên đường nghỉ dưỡng chỉ một chạm
            </h2>
            <p className="mt-4 max-w-sm text-sm text-cream-200/70">
              Một tài khoản cho tất cả dịch vụ: phòng, nhà hàng, tour và hóa đơn tổng hợp.
            </p>
          </div>
        </div>
      </div>

      <div className="flex items-center justify-center bg-white px-4 py-12 sm:px-8">
        <div className="w-full max-w-125">
          <div className="mb-8 lg:hidden">
            <Logo />
          </div>
          <h1 className="text-4xl text-ink-800">{title}</h1>
          {subtitle && <p className="mt-2 text-sm text-ink-500">{subtitle}</p>}
          <div className="mt-8">{children}</div>
          <p className="mt-8 text-center text-sm text-ink-400">{footer}</p>
        </div>
      </div>
    </div>
  );
}
