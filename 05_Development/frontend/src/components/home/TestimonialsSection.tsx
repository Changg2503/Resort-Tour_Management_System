import { Quote } from 'lucide-react';
import SectionHeading from './SectionHeading';

/** Nhận xét minh họa (dữ liệu mẫu — thay bằng API đánh giá khi backend hỗ trợ). */
const REVIEWS = [
  {
    text: 'Resort rất đẳng cấp! Đặt phòng online tiện lợi, giao đồ ăn tận phòng nhanh chóng. Sẽ quay lại!',
    name: 'Khách lưu trú',
    date: 'Tháng 8/2026',
  },
  {
    text: 'Hệ thống đặt chỗ liền mạch — phòng, nhà hàng và tour Bà Nà Hills đều trong một ứng dụng.',
    name: 'Khách quốc tế',
    date: 'Tháng 7/2026',
  },
  {
    text: 'Hóa đơn tổng hợp khi check-out rất rõ ràng. Nhân viên nhiệt tình, sẽ giới thiệu cho bạn bè.',
    name: 'Khách gia đình',
    date: 'Tháng 6/2026',
  },
];

export default function TestimonialsSection() {
  return (
    <section className="py-20">
      <div className="container-page">
        <SectionHeading title="Cảm nhận của khách hàng" />

        <div className="mt-10 grid gap-8 md:grid-cols-3">
          {REVIEWS.map((r) => (
            <figure key={r.text} className="border-t-2 border-gold-500 bg-cream-50 p-7">
              <Quote size={28} strokeWidth={1.25} className="text-gold-500" />
              <blockquote className="mt-4 font-serif text-xl leading-relaxed text-ink-800">{r.text}</blockquote>
              <figcaption className="mt-6 text-sm text-ink-600">
                <span className="font-medium text-ink-800">{r.name}</span> · {r.date}
              </figcaption>
            </figure>
          ))}
        </div>
      </div>
    </section>
  );
}
