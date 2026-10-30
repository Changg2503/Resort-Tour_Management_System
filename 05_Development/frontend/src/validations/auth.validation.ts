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
    .min(8, "Mật khẩu phải có ít nhất 8 ký tự")
    .max(64, "Mật khẩu không được vượt quá 64 ký tự")
    .refine(
      (password) => new TextEncoder().encode(password).length <= 72,
      "Mật khẩu không được vượt quá 72 byte",
    )
    .regex(/\p{Lu}/u, "Mật khẩu phải có ít nhất một chữ hoa")
    .regex(/\p{Ll}/u, "Mật khẩu phải có ít nhất một chữ thường")
    .regex(/\p{Nd}/u, "Mật khẩu phải có ít nhất một chữ số"),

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

/** BR-BIZ-01 / BR01-1: 8–64 ký tự, có chữ hoa, chữ thường, chữ số (khớp @StrongPassword). */
export function validateStrongPassword(value: string): string | null {
  if (value.length < 8 || value.length > 64) return 'Mật khẩu phải từ 8–64 ký tự';
  if (!/[A-Z]/.test(value) || !/[a-z]/.test(value) || !/\d/.test(value))
    return 'Mật khẩu phải có chữ hoa, chữ thường và chữ số';
  return null;
}
