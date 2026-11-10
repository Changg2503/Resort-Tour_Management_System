import { expect, type APIRequestContext, type Page } from '@playwright/test';
// eslint-disable-next-line @typescript-eslint/no-require-imports
const env = require('../../scripts/env');

export const API = `http://localhost:${env.API_PORT}/api`;
export const DEMO_PASSWORD = '123456';

/** Tài khoản demo trong golden dataset (database/hotel_management.sql) */
export const ACCOUNTS = {
  admin: 'admin@phucnguyenresort.vn',
  manager: 'manager@phucnguyenresort.vn',
  reception: 'reception@phucnguyenresort.vn',
  restaurant: 'restaurant@phucnguyenresort.vn',
  guide: 'tourguide@phucnguyenresort.vn',
  guest: 'giahan@phucnguyen.vn',
  erasureOk: 'xoa.ok@demo.phucnguyen.vn',
  erasureBlockedRoom: 'xoa.chan.phong@demo.phucnguyen.vn',
  erasureRejected: 'xoa.tuchoi@demo.phucnguyen.vn',
} as const;
export type Role = keyof typeof ACCOUNTS;

export const authFile = (role: Role) => `.auth/${role}.json`;

/** Dữ liệu nghiệp vụ cố định trong golden dataset */
export const SEED = {
  roomTypeDeluxeGarden: '20000000-0000-0000-0000-000000000001',
  roomTypeDeluxeOcean: '20000000-0000-0000-0000-000000000002',
  tourDanangCity: '50000000-0000-0000-0000-000000000009',
  bookingCheckedInWithDebt: { id: '30000000-0000-0000-0000-000000000004', code: 'BK-DEMO-004', folio: 'FOLIO-DEMO-002' },
  bookingPendingDemo: 'BK-DEMO-001',
  menuGoiCuon: 'Gỏi cuốn tôm',
  menuBoLucLac: 'Bò lúc lắc khoai tây',
};

/** Hậu tố duy nhất cho dữ liệu tạo trong lần chạy */
export const uid = () => `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`;

/** SĐT ngẫu nhiên — PAY-12 giới hạn 2 đơn chờ thanh toán / SĐT nên mỗi đơn test cần SĐT riêng */
export const randomPhone = () => `09${Math.floor(Math.random() * 1e8).toString().padStart(8, '0')}`;

/** Ngày theo giờ Việt Nam, dạng yyyy-MM-dd, lệch `days` ngày so với hôm nay */
export function vnDate(days = 0): string {
  const d = new Date(Date.now() + 7 * 3600_000 + days * 86_400_000);
  return d.toISOString().slice(0, 10);
}

/** Giờ hiện tại theo giờ Việt Nam cộng thêm `minutes`, dạng HH:mm */
export function vnTime(minutes = 0): string {
  const d = new Date(Date.now() + 7 * 3600_000 + minutes * 60_000);
  return d.toISOString().slice(11, 16);
}

/** Chặn tài nguyên bên ngoài (Google Maps, QR SePay, thời tiết) để kết quả không phụ thuộc mạng */
export async function blockExternal(page: Page) {
  await page.route(/googleapis|gstatic|google\.com\/maps|qr\.sepay\.vn|openweathermap/, (route) => route.abort());
}

export async function loginUI(page: Page, email: string, password = DEMO_PASSWORD) {
  await page.goto('/login');
  await page.getByPlaceholder('email@example.com').fill(email);
  await page.getByPlaceholder('••••••••').fill(password);
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
}

export async function apiLogin(request: APIRequestContext, email: string, password = DEMO_PASSWORD): Promise<string> {
  const res = await request.post(`${API}/auth/login`, { data: { email, password } });
  expect(res.status(), `login ${email}`).toBe(200);
  return (await res.json()).data.accessToken;
}

export const bearer = (token: string) => ({ Authorization: `Bearer ${token}` });

/** Đăng ký + kích hoạt tài khoản khách qua API (mail mode = log trả devVerificationLink) */
export async function createVerifiedGuest(request: APIRequestContext, prefix = 'e2e') {
  const email = `${prefix}.${uid()}@example.com`;
  const password = 'E2eTest@2026';
  const res = await request.post(`${API}/auth/register`, {
    data: { email, password, fullName: 'Khách Kiểm Thử', phone: '0912345678', acceptTerms: true, acceptPrivacyPolicy: true },
  });
  expect(res.status(), await res.text()).toBeLessThan(300);
  const link: string = (await res.json()).data.devVerificationLink;
  const token = new URL(link).searchParams.get('token');
  const verify = await request.post(`${API}/auth/verify-email`, { data: { token } });
  expect(verify.status(), await verify.text()).toBeLessThan(300);
  return { email, password };
}

/** Giả lập SePay báo có tiền vào cho mã thanh toán (webhook ký bằng khóa test của môi trường e2e) */
export async function sepayWebhook(request: APIRequestContext, paymentCode: string, amount: number, apiKey = env.SEPAY_WEBHOOK_KEY) {
  return request.post(`${API}/webhooks/sepay`, {
    headers: { Authorization: `Apikey ${apiKey}`, 'Content-Type': 'application/json' },
    data: {
      id: Math.floor(Math.random() * 1e9),
      gateway: 'MBBank',
      transactionDate: new Date().toISOString().replace('T', ' ').slice(0, 19),
      accountNumber: '0000000000',
      code: null,
      content: `${paymentCode} thanh toan`,
      transferType: 'in',
      transferAmount: amount,
      accumulated: amount,
      referenceCode: `E2E${uid()}`,
      description: `${paymentCode} thanh toan`,
    },
  });
}

export async function getPayment(request: APIRequestContext, paymentCode: string) {
  const res = await request.get(`${API}/thanh-toan/${paymentCode}`);
  expect(res.status()).toBe(200);
  return res.json();
}

/** Tạo đơn đặt phòng khách vãng lai qua API, trả về {booking, payment} */
export async function createRoomBooking(request: APIRequestContext, opts: { hangPhongId?: string; checkIn?: string; checkOut?: string; rooms?: number; email?: string; phone?: string } = {}) {
  const hangPhongId = opts.hangPhongId ?? SEED.roomTypeDeluxeGarden;
  const res = await request.post(`${API}/dat-phong`, {
    data: {
      hangPhongId,
      hangPhongIds: Array(opts.rooms ?? 1).fill(hangPhongId),
      contactName: 'Khách API E2E',
      contactEmail: opts.email ?? `api.${uid()}@example.com`,
      contactPhone: opts.phone ?? randomPhone(),
      checkInDate: opts.checkIn ?? vnDate(20),
      checkOutDate: opts.checkOut ?? vnDate(21),
      numAdults: 1,
      numChildren: 0,
      consentAccepted: true,
    },
  });
  return res;
}

/** Đọc toast mới nhất (sonner) */
export const toast = (page: Page) => page.getByRole('region', { name: /Notifications/ }).getByRole('listitem');
