import { z } from "zod";

/** Khớp annotation của RegisterRequest ở backend */
const registerBaseSchema = z.object({
  fullName: z.string().trim().min(1, "Họ tên không được để trống"),

  email: z
    .string()
    .trim()
    .min(1, "Email không được để trống")
    .regex(/^[^\s@]+@[^\s@]+\.[^\s@]+$/, "Email không đúng định dạng"),

  // Không bắt buộc, nhưng nếu có thì phải đúng dạng
  phone: z
    .string()
    .trim()
    .refine(
      (val) => !val || /^(0|\+84)\d{9,10}$/.test(val),
      "Số điện thoại không hợp lệ",
    ),

  password: z
    .string()
    .min(1, "Mật khẩu không được để trống")
    .min(6, "Mật khẩu phải từ 6 đến 64 ký tự")
    .max(64, "Mật khẩu phải từ 6 đến 64 ký tự"),

  confirmPassword: z.string(),

  acceptTerms: z
    .boolean()
    .refine((val) => val, "Bạn cần đồng ý với Điều khoản chung"),

  acceptPrivacyPolicy: z
    .boolean()
    .refine((val) => val, "Bạn cần đồng ý với Chính sách bảo mật thông tin"),
});

const passwordPairSchema = z.object({
  password: z.string(),
  confirmPassword: z.string(),
});

export const registerFormSchema = registerBaseSchema.refine(
  (data) => data.confirmPassword === data.password,
  {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmPassword"],
    // Mặc định refine cấp object bị bỏ qua khi có field khác lỗi -> chỉ yêu cầu 2 field mật khẩu là string
    // để vẫn báo "không khớp" cùng lúc với các lỗi còn lại
    when: (payload) => passwordPairSchema.safeParse(payload.value).success,
  },
);

export type RegisterFormValues = z.input<typeof registerFormSchema>;
export type RegisterFormErrors = Partial<
  Record<keyof RegisterFormValues, string>
>;

/** Trả về lỗi đầu tiên của từng field; object rỗng nghĩa là hợp lệ */
export function validateRegisterForm(
  values: RegisterFormValues,
): RegisterFormErrors {
  const result = registerFormSchema.safeParse(values);
  if (result.success) return {};

  const errors: RegisterFormErrors = {};
  for (const issue of result.error.issues) {
    const key = issue.path[0] as keyof RegisterFormValues | undefined;
    if (key && !errors[key]) errors[key] = issue.message;
  }
  return errors;
}
