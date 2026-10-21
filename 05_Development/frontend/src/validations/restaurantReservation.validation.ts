import { z } from 'zod';

const PHONE_PATTERN = /^[0-9+()\s.-]{8,20}$/;

export const restaurantReservationSchema = z.object({
  reservationDate: z.string().min(1, 'Vui lòng chọn ngày đặt bàn.'),
  slotStart: z.string().min(1, 'Vui lòng chọn giờ bắt đầu.'),
  partySize: z.coerce.number().int('Số khách phải là số nguyên.').min(1, 'Số khách phải lớn hơn 0.'),
  preferredZone: z.string().trim().min(1, 'Vui lòng chọn khu vực mong muốn.').max(50, 'Khu vực không được vượt quá 50 ký tự.'),
  contactName: z.string().trim().min(1, 'Vui lòng nhập họ tên người liên hệ.').max(150, 'Họ tên không được vượt quá 150 ký tự.'),
  contactPhone: z.string().trim().min(1, 'Vui lòng nhập số điện thoại.').regex(PHONE_PATTERN, 'Số điện thoại không hợp lệ.'),
  contactEmail: z.string().trim().max(190, 'Email không được vượt quá 190 ký tự.').refine(
    (value) => !value || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value),
    'Email không đúng định dạng.',
  ),
  note: z.string().trim().max(300, 'Ghi chú không được vượt quá 300 ký tự.'),
});

export type RestaurantReservationFormValues = z.input<typeof restaurantReservationSchema>;
export type RestaurantReservationFormErrors = Partial<Record<keyof RestaurantReservationFormValues, string>>;

export function validateRestaurantReservation(values: RestaurantReservationFormValues) {
  const result = restaurantReservationSchema.safeParse(values);
  if (result.success) return {};

  const errors: RestaurantReservationFormErrors = {};
  for (const issue of result.error.issues) {
    const key = issue.path[0] as keyof RestaurantReservationFormValues | undefined;
    if (key && !errors[key]) errors[key] = issue.message;
  }
  return errors;
}
