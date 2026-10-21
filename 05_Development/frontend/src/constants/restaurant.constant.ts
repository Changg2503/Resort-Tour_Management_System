export const RESTAURANT_PROFILE = {
  name: 'Nhà hàng Hải Vân',
  cuisine: 'Ẩm thực Á - Âu',
  heroImage: 'https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=2200&q=85',
  spaceImage: 'https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=1600&q=80',
  signatureImage: 'https://images.unsplash.com/photo-1551218808-94e220e084d2?auto=format&fit=crop&w=1400&q=80',
  summary:
    'Không gian ẩm thực ven biển của Phúc Nguyên Resort, nơi nguyên liệu địa phương gặp kỹ thuật chế biến Á - Âu tinh tế.',
  description:
    'Nhà hàng phục vụ bữa sáng thư thái, thực đơn gọi món trong ngày và các bữa tối ấm cúng dành cho khách nghỉ dưỡng. Mỗi món ăn được chuẩn bị theo mùa, cân bằng giữa hương vị quen thuộc của châu Á và phong cách trình bày hiện đại của châu Âu.',
  highlights: [
    'Món Á và món Âu trong cùng một thực đơn',
    'Nguyên liệu địa phương theo mùa',
    'Không gian trong nhà, sân vườn và khu vực gần hồ bơi',
  ],
  experiences: [
    {
      title: 'Bữa sáng resort',
      description: 'Các món nóng, bánh nướng, trái cây nhiệt đới và cà phê rang mới cho một buổi sáng chậm rãi.',
    },
    {
      title: 'Bữa tối Á - Âu',
      description: 'Thực đơn gọi món với hải sản địa phương, món nướng, pasta, salad và món Việt được tinh chỉnh nhẹ nhàng.',
    },
    {
      title: 'Room Service',
      description: 'Khách đang lưu trú có thể chọn món trực tuyến và gửi yêu cầu phục vụ về phòng.',
    },
  ],
} as const;

/** Các khu vực bàn dùng chung trong nghiệp vụ đặt bàn Module 3. */
export const RESTAURANT_RESERVATION_ZONES = [
  'Sảnh Chính',
  'Hồ Bơi',
  'Sân Hiên',
  'Phòng VIP',
] as const;
