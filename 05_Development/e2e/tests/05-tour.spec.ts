import { test, expect, type APIRequestContext } from '@playwright/test';
import { API, SEED, authFile, blockExternal, getPayment, sepayWebhook, uid } from './support/helpers';

/** Sheet: TourFlow — M4 Tour (UC18–UC21, giữ ghế nguyên tử reserveSeats/releaseSeats, PAY-03) */

type Departure = { id: string; departureDate: string; availableSlots: number; capacity: number; bookedSeats: number };

async function getDepartures(request: APIRequestContext, tourId = SEED.tourDanangCity): Promise<Departure[]> {
  const res = await request.get(`${API}/tours/${tourId}`);
  expect(res.status()).toBe(200);
  return (await res.json()).departures;
}

/** "2026-11-05" -> "5/11/2026" như trên giao diện */
const viDate = (iso: string) => { const [y, m, d] = iso.split('-').map(Number); return `${d}/${m}/${y}`; };

test.describe('TourFlow', () => {
  test.beforeEach(async ({ page }) => blockExternal(page));

  test('TOUR-FLOW-01 Tìm kiếm và lọc tour theo từ khóa, giá tối đa', async ({ page }) => {
    await page.goto('/tours');
    await test.step('A. Nhập "Hội An" -> "Lọc": danh sách thu hẹp, chỉ còn tour liên quan Hội An (khớp tên hoặc mô tả)', async () => {
      const cards = page.locator('main a[href^="/tours/"]');
      await expect(cards.first()).toBeVisible();
      const totalBefore = await cards.count();
      await page.getByPlaceholder('Bà Nà Hills, Hội An, Cù Lao Chàm…').fill('Hội An');
      await page.getByRole('button', { name: 'Lọc' }).click();
      await expect.poll(() => cards.count()).toBeLessThan(totalBefore);
      await expect(cards.first()).toBeVisible();
      // Từ khóa tìm cả trong mô tả (vd tour "Trà Quế" mô tả "làng quê Hội An") nên card có thể không chứa chữ "Hội An"
      expect((await cards.allInnerTexts()).some((t) => /Hội An/.test(t))).toBe(true);
    });
    await test.step('B. Xóa từ khóa, chọn giá "≤ 1.000.000 ₫" -> mọi tour hiển thị có giá ≤ 1.000.000 ₫/người', async () => {
      await page.getByPlaceholder('Bà Nà Hills, Hội An, Cù Lao Chàm…').fill('');
      await page.locator('main').getByRole('combobox').selectOption({ label: '≤ 1.000.000 ₫' });
      await page.getByRole('button', { name: 'Lọc' }).click();
      const cards = page.locator('main a[href^="/tours/"]');
      await expect(cards.first()).toBeVisible();
      // Danh sách tải lại bất đồng bộ sau khi bấm Lọc -> poll tới khi giá lớn nhất đạt điều kiện
      const maxPrice = async () => Math.max(...(await cards.allInnerTexts())
        .map((t) => Number(t.match(/([\d.]+) ₫\/người/)![1].replace(/\./g, ''))));
      await expect.poll(maxPrice).toBeLessThanOrEqual(1_000_000);
    });
  });

  test('TOUR-FLOW-02 Khách đặt tour qua 5 bước -> QR -> SePay báo đủ tiền -> booking xác nhận, số chỗ giảm', async ({ page, request }) => {
    const email = `e2e.tour.${uid()}@example.com`;
    const before = (await getDepartures(request)).filter((d) => d.availableSlots >= 2).at(-1)!;
    let paymentCode = '', bookingCode = '', amount = 0;

    await test.step(`1. Mở tour "Khám phá thành phố Đà Nẵng", chọn lịch ${viDate(before.departureDate)} -> wizard "Đặt tour" bước 1/5`, async () => {
      await page.goto(`/tours/${SEED.tourDanangCity}`);
      await page.getByRole('button', { name: new RegExp(viDate(before.departureDate)) }).click();
      await expect(page.getByText('Bước 1/5 — Lịch đi')).toBeVisible();
      await page.getByRole('dialog').getByRole('button', { name: 'Tiếp tục' }).click();
    });
    const dlg = page.getByRole('dialog');
    await test.step('2. Bước 2 Người đặt: nhập họ tên, email, nhập lại email, SĐT -> "Tiếp tục"', async () => {
      const tb = dlg.getByRole('textbox');
      await tb.nth(0).fill('Khách Tour E2E');
      await tb.nth(1).fill(email);
      await tb.nth(2).fill(email);
      await tb.nth(3).fill('0912333444');
      await dlg.getByRole('button', { name: 'Tiếp tục' }).click();
    });
    await test.step('3. Bước 3 Người tham gia: tăng lên 2 khách, nhập họ tên khách 2 -> tạm tính 1.100.000 ₫ -> "Tiếp tục"', async () => {
      await expect(dlg.getByText('Bước 3/5 — Người tham gia')).toBeVisible();
      await dlg.getByRole('button', { name: 'Tăng số người' }).click();
      await dlg.getByRole('listitem').filter({ hasText: 'Khách 2' }).getByRole('textbox').first().fill('Người Đi Cùng E2E');
      await expect(dlg.getByText('1.100.000 ₫')).toBeVisible();
      await dlg.getByRole('button', { name: 'Tiếp tục' }).click();
    });
    await test.step('4. Bước 4 Xác nhận: đúng tour, ngày, 2 × 550.000 ₫, tổng 1.100.000 ₫ -> "Thanh toán"', async () => {
      await expect(dlg.getByText('Bước 4/5 — Xác nhận')).toBeVisible();
      await expect(dlg.getByText('2 × 550.000 ₫')).toBeVisible();
      const paymentRes = page.waitForResponse((r) => /\/api\/thanh-toan\/PN[A-Z0-9]+$/.test(r.url()));
      await dlg.getByRole('button', { name: 'Thanh toán' }).click();
      const payment = await (await paymentRes).json();
      ({ paymentCode, bookingCode } = payment);
      amount = Number(payment.amount);
    });
    await test.step('5. Bước 5 Thanh toán: hiện mã đơn TOUR-..., QR 1.100.000 VNĐ, giữ chỗ 8 phút; số chỗ còn lại giảm 2', async () => {
      await expect(dlg.getByText('Bước 5/5 — Thanh toán')).toBeVisible();
      await expect(dlg.getByText(`Mã đơn #${bookingCode}`)).toBeVisible();
      expect(amount).toBe(1_100_000);
      const after = (await getDepartures(request)).find((d) => d.id === before.id)!;
      expect(after.availableSlots).toBe(before.availableSlots - 2);
    });
    await test.step('6. Webhook SePay đủ tiền -> booking CONFIRMED', async () => {
      expect((await sepayWebhook(request, paymentCode, amount)).status()).toBe(200);
      await expect.poll(async () => (await getPayment(request, paymentCode)).bookingStatus).toBe('CONFIRMED');
    });
    test.info().annotations.push({ type: 'booking', description: bookingCode });
  });

  test('TOUR-FLOW-03 Quản trị xem booking tour trong "Khách đặt tour" và lọc theo trạng thái', async ({ browser, request }) => {
    const dep = (await getDepartures(request)).find((d) => d.availableSlots >= 1)!;
    const res = await request.post(`${API}/dat-tour`, {
      data: { lichKhoiHanhId: dep.id, numParticipants: 1, contactName: 'Khách Quản Trị Xem', contactEmail: `e2e.adm.${uid()}@example.com`, contactPhone: '0912333555', participants: [{ fullName: 'Khách Quản Trị Xem', phone: '0912333555' }] },
    });
    expect(res.status(), await res.text()).toBe(200);
    const bookingCode: string = (await res.json()).bookingCode;

    const ctx = await browser.newContext({ storageState: authFile('admin') });
    const page = await ctx.newPage();
    await page.goto('/admin/tour-bookings');
    await test.step('A. Tìm theo mã booking -> hiện đúng booking, trạng thái chờ', async () => {
      await page.getByPlaceholder('Mã booking, tên, SĐT, email…').fill(bookingCode);
      await page.getByRole('button', { name: 'Lọc' }).click();
      await expect(page.getByRole('row', { name: new RegExp(bookingCode) })).toBeVisible();
    });
    await test.step('B. Tab "Chờ xác nhận" vẫn có booking; tab "Đã hủy" không có', async () => {
      await page.getByRole('tab', { name: 'Chờ xác nhận' }).click();
      await expect(page.getByRole('row', { name: new RegExp(bookingCode) })).toBeVisible();
      await page.getByRole('tab', { name: 'Đã hủy' }).click();
      await expect(page.getByRole('row', { name: new RegExp(bookingCode) })).toHaveCount(0);
    });
    await ctx.close();
  });

  test('TOUR-NEG-01 Kiểm tra dữ liệu và sức chứa khi đặt tour (sub-case)', async ({ page, request }) => {
    const deps = await getDepartures(request);
    await test.step('A. Bước Người đặt: "Nhập lại email" không khớp -> báo lỗi, không sang bước 3', async () => {
      await page.goto(`/tours/${SEED.tourDanangCity}`);
      await page.getByRole('button', { name: new RegExp(viDate(deps[0].departureDate)) }).click();
      const dlg = page.getByRole('dialog');
      await dlg.getByRole('button', { name: 'Tiếp tục' }).click();
      const tb = dlg.getByRole('textbox');
      await tb.nth(0).fill('Khách Sai Email');
      await tb.nth(1).fill('a@example.com');
      await tb.nth(2).fill('b@example.com');
      await tb.nth(3).fill('0912333444');
      await dlg.getByRole('button', { name: 'Tiếp tục' }).click();
      await expect(dlg.getByText(/không khớp/i).first()).toBeVisible();
      await expect(dlg.getByText('Bước 2/5 — Người đặt')).toBeVisible();
    });
    await test.step('B. API: số khách vượt số chỗ còn lại của lịch -> bị từ chối (4xx), số chỗ không đổi', async () => {
      const dep = deps[0];
      const res = await request.post(`${API}/dat-tour`, {
        data: { lichKhoiHanhId: dep.id, numParticipants: dep.availableSlots + 1, contactName: 'Đoàn Quá Đông', contactEmail: 'doan@example.com', contactPhone: '0912333444' },
      });
      expect(res.status()).toBeGreaterThanOrEqual(400);
      expect(res.status()).toBeLessThan(500);
      expect((await getDepartures(request)).find((d) => d.id === dep.id)!.availableSlots).toBe(dep.availableSlots);
    });
  });

  test('TOUR-FLOW-04 Hướng dẫn viên xem lịch tour được phân công', async ({ browser }) => {
    const ctx = await browser.newContext({ storageState: authFile('guide') });
    const page = await ctx.newPage();
    await page.goto('/guide/my-tours');
    await expect(page.getByRole('heading', { name: 'Lịch tour được phân công' })).toBeVisible();
    await page.getByRole('button', { name: '30 ngày tới' }).click();
    await expect(page.getByText('Khám phá thành phố Đà Nẵng').first()).toBeVisible();
    await expect(page.getByText('Không có lịch trình')).toHaveCount(0);
    await ctx.close();
  });
});
