import { Link } from 'react-router-dom';
import { Mail, MapPin, Phone } from 'lucide-react';
import { HOTLINE, RESORT_NAME } from '@/constants/system.constant';
import Logo from './Logo';
import PATH from '../../configs/path';

const COLUMNS = [
  {
    title: 'Về chúng tôi',
    links: [
      { label: 'Giới thiệu', to: PATH.ABOUT_ME },
      { label: 'Liên hệ', to: PATH.ABOUT_ME },
      { label: 'Câu hỏi thường gặp', to: PATH.ABOUT_ME },
      { label: 'Quyền xóa dữ liệu', to: PATH.PROFILE },
    ],
  },
  {
    title: 'Dịch vụ',
    links: [
      { label: 'Đặt phòng', to: PATH.ROOMS },
      { label: 'Thực đơn & Room Service', to: PATH.RESTAURANT_MENU },
      { label: 'Đặt bàn nhà hàng', to: PATH.RESTAURANT_RESERVATION },
      { label: 'Tour & Trải nghiệm', to: PATH.TOURS },
    ],
  },
  {
    title: 'Điều khoản & Quy định',
    links: [
      { label: 'Điều khoản chung', to: PATH.TERMS_OF_USE },
      { label: 'Chính sách bảo mật thông tin', to: PATH.PRIVACY_POLICY },
      { label: 'Chính sách hủy phòng', to: `${PATH.TERMS_OF_USE}#dat-phong` },
      { label: 'Quy định về thanh toán', to: `${PATH.TERMS_OF_USE}#thanh-toan` },
      // { label: 'Nghị định 356/2025 & Luật Cư trú', to: PATH.ABOUT_ME },
      // { label: 'Cookie Policy', to: PATH.ABOUT_ME },
    ],
  },
];

const TAGS = ['Nghỉ dưỡng biển Mỹ Khê', 'Villa', 'Ẩm thực', 'Bà Nà Hills', 'Phố cổ Hội An', 'Cù Lao Chàm'];

export default function Footer() {
  return (
    <footer className="bg-navy-900 text-white/80">
      <div className="container-page grid gap-12 py-16 lg:grid-cols-[1.3fr_2fr]">
        <div>
          <Logo light className="items-start" />
          <ul className="mt-8 space-y-4 text-sm">
            <li className="flex gap-3">
              <MapPin size={18} className="mt-0.5 shrink-0 text-gold-500" />
              Đường Võ Nguyên Giáp, P. Mỹ An, Q. Ngũ Hành Sơn, TP. Đà Nẵng, Việt Nam
            </li>
            <li className="flex gap-3">
              <Mail size={18} className="mt-0.5 shrink-0 text-gold-500" />
              callcenter@phucnguyen-resort.vn
            </li>
            <li className="flex gap-3">
              <Phone size={18} className="mt-0.5 shrink-0 text-gold-500" />
              {HOTLINE}
            </li>
          </ul>
        </div>

        <div className="grid gap-10 sm:grid-cols-3">
          {COLUMNS.map((col) => (
            <div key={col.title}>
              <h4 className="font-serif text-lg font-medium text-white">{col.title}</h4>
              <ul className="mt-5 space-y-3">
                {col.links.map((l) => (
                  <li key={l.label}>
                    <Link to={l.to} className="text-sm text-white/65 transition hover:text-gold-400">
                      {l.label}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      </div>

      <div className="container-page border-t border-white/10 py-6">
        <div className="flex flex-wrap items-center gap-2">
          <span className="mr-2 font-serif text-base text-white">Tag</span>
          {TAGS.map((t) => (
            <span key={t} className="border border-white/20 px-3 py-1 text-xs text-white/70">
              {t}
            </span>
          ))}
        </div>
      </div>

      <div className="border-t border-white/10">
        <div className="container-page flex flex-col items-center justify-between gap-2 py-5 text-xs text-white/50 sm:flex-row">
          <p>Copyright © 2026 {RESORT_NAME}. All rights reserved.</p>
          <p>Thanh toán: VNPay · Stripe · Tiền mặt</p>
        </div>
      </div>
    </footer>
  );
}
