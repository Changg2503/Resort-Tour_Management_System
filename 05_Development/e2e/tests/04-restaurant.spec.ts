import { test, expect, type APIRequestContext, type Page } from '@playwright/test';
import { ACCOUNTS, API, SEED, apiLogin, authFile, bearer, blockExternal, uid, vnDate, vnTime } from './support/helpers';

/** Sheet: RestaurantFlow — M3 Nhà hàng / POS (UC14–UC17, BR-TECH-04 KOT real-time) */

/** Lỗi hệ thống đã xác nhận khi chạy system test — ghi vào cột Note của báo cáo nếu test Fail */
const DEFECT_SEATED_EARLY = 'Nhân viên được nhận khách sớm tới 30 phút trước giờ đặt (đơn chuyển SEATED), nhưng POST /api/don-mon trả 409 "Bàn chưa có lượt đặt bàn đang sử dụng" vì DonMonServiceImpl.isReservationServingNow() yêu cầu now >= slotStart -> khách đã ngồi bàn không gọi món được cho tới đúng giờ đặt. Đề xuất: cho phép gọi món khi phiên đặt bàn ở trạng thái SEATED (hoặc dùng cùng khung ±30 phút với bước nhận khách).';

/** Khách đặt bàn qua API với giờ bắt đầu cách hiện tại `minutes` phút -> trả về đơn đặt bàn */
async function reserveTable(request: APIRequestContext, contactName: string, minutes = 5, partySize = 2) {
  const res = await request.post(`${API}/dat-ban`, {
    data: { reservationDate: vnDate(0), slotStart: vnTime(minutes), partySize, contactName, contactPhone: '0912555666', contactEmail: `${uid()}@example.com` },
  });
  expect(res.status(), await res.text()).toBe(201);
  return (await res.json()).data as { id: string; banAnId: string; tableNumber: string };
}

async function openBoard(page: Page, contactName: string) {
  await page.goto('/admin/table-reservations');
  await page.getByPlaceholder('Tên khách, SĐT, số bàn...').fill(contactName);
  const row = page.getByRole('row', { name: new RegExp(contactName) });
  await expect(row).toBeVisible();
  return row;
}

test.describe('RestaurantFlow', () => {
  test.beforeEach(async ({ page }) => blockExternal(page));

  test('FNB-FLOW-01 Khách đặt bàn online -> hệ thống tự chọn bàn phù hợp và xác nhận ngay', async ({ page }) => {
    const name = `Khách Bàn ${uid()}`;
    await test.step('1. Mở "Đặt bàn", chọn ngày mai 19:00, 4 khách, nhập họ tên, SĐT, email -> "Xác nhận đặt bàn"', async () => {
      await page.goto('/restaurant/reservation');
      const main = page.locator('main');
      await main.locator('input[type=date]').fill(vnDate(1));
      await main.locator('input[type=time]').fill('19:00');
      await main.getByRole('spinbutton').fill('4');
      const tb = main.getByRole('textbox');
      await tb.nth(2).fill(name);
      await tb.nth(3).fill('0912555666');
      await tb.nth(4).fill('e2e.table@example.com');
      await main.getByRole('button', { name: 'Xác nhận đặt bàn' }).click();
    });
    await test.step('2. Hiển thị "Đặt bàn đã được xác nhận" kèm số bàn, khu vực, sức chứa >= 4, khung giờ 19:00 - 21:00', async () => {
      await expect(page.getByText('Đặt bàn đã được xác nhận')).toBeVisible();
      await expect(page.getByText(/Bàn [A-Z]+-\d+ · .+ · sức chứa ([4-9]|\d{2}) khách/)).toBeVisible();
      await expect(page.getByText(`${vnDate(1)}, 19:00 - 21:00 · 4 khách`)).toBeVisible();
    });
  });

  test('FNB-NEG-01 Kiểm tra dữ liệu đặt bàn (sub-case)', async ({ page, request }) => {
    await test.step('A. Bỏ trống họ tên + SĐT -> báo lỗi bắt buộc, không tạo đơn', async () => {
      let posted = false;
      page.on('request', (r) => { if (r.url().endsWith('/api/dat-ban') && r.method() === 'POST') posted = true; });
      await page.goto('/restaurant/reservation');
      await page.locator('main').getByRole('button', { name: 'Xác nhận đặt bàn' }).click();
      await expect(page.getByText(/họ tên|tên liên hệ/i).filter({ hasText: /vui lòng|không được|bắt buộc/i }).first()).toBeVisible();
      expect(posted).toBe(false);
    });
    await test.step('B. API: đặt bàn ngày đã qua -> 400', async () => {
      const res = await request.post(`${API}/dat-ban`, {
        data: { reservationDate: vnDate(-1), slotStart: '19:00', partySize: 2, contactName: 'Quá khứ', contactPhone: '0912555666' },
      });
      expect(res.status()).toBe(400);
    });
    await test.step('C. API: email sai định dạng -> 400', async () => {
      const res = await request.post(`${API}/dat-ban`, {
        data: { reservationDate: vnDate(1), slotStart: '19:00', partySize: 2, contactName: 'Email lỗi', contactPhone: '0912555666', contactEmail: 'abc@' },
      });
      expect(res.status()).toBe(400);
    });
    await test.step('D. API: số khách vượt sức chứa mọi bàn -> 409 hết bàn phù hợp', async () => {
      const res = await request.post(`${API}/dat-ban`, {
        data: { reservationDate: vnDate(1), slotStart: '12:00', partySize: 60, contactName: 'Đoàn lớn', contactPhone: '0912555666' },
      });
      expect(res.status()).toBe(409);
    });
  });

  test('FNB-NEG-02 Không cho nhận khách vào bàn ngoài khung ±30 phút so với giờ đặt', async ({ browser, request }) => {
    const name = `Khách Sớm ${uid()}`;
    await reserveTable(request, name, 180); // đặt trước 3 giờ
    const ctx = await browser.newContext({ storageState: authFile('restaurant') });
    const page = await ctx.newPage();
    const row = await openBoard(page, name);
    await row.getByRole('button', { name: 'Xếp vào bàn' }).click();
    const dlg = page.getByRole('dialog', { name: 'Nhận khách vào bàn' });
    await dlg.getByRole('button', { name: 'Xác nhận nhận khách' }).click();
    await expect(dlg.getByText('Chỉ có thể nhận khách trong khoảng 30 phút trước hoặc sau giờ đặt bàn.')).toBeVisible();
    await dlg.getByRole('button', { name: 'Hủy' }).click();
    await expect(row).toContainText('Đã xác nhận');
    await ctx.close();
  });

  test('FNB-FLOW-02 Nhận khách -> gọi món tại bàn -> bếp nhận KOT -> chế biến -> phục vụ', async ({ browser, request }) => {
    test.info().annotations.push({ type: 'Defect', description: DEFECT_SEATED_EARLY });
    const name = `Khách Ăn ${uid()}`;
    const reservation = await reserveTable(request, name, 5);
    const ctx = await browser.newContext({ storageState: authFile('restaurant') });
    const page = await ctx.newPage();
    await blockExternal(page);
    let kotCode = '';

    await test.step('1. "Quản lý đặt bàn": tìm khách -> "Ngồi bàn" -> "Xác nhận nhận khách" -> trạng thái "Đã nhận bàn"', async () => {
      const row = await openBoard(page, name);
      await row.getByRole('button', { name: 'Xếp vào bàn' }).click();
      await page.getByRole('dialog', { name: 'Nhận khách vào bàn' }).getByRole('button', { name: 'Xác nhận nhận khách' }).click();
      await expect(row).toContainText('Đã nhận bàn');
    });
    await test.step('2. "Gọi món" -> thêm Gỏi cuốn tôm + Bò lúc lắc -> mở giỏ (tổng 490.000 ₫) -> "Đặt món"', async () => {
      await page.getByRole('row', { name: new RegExp(name) }).getByRole('button', { name: 'Gọi món tại bàn' }).click();
      const dlg = page.getByRole('dialog', { name: 'Gọi món tại bàn' });
      await expect(dlg.getByText(`Bàn ${reservation.tableNumber} - ${name}`)).toBeVisible();
      await dlg.getByRole('article', { name: new RegExp(SEED.menuGoiCuon) }).getByRole('button', { name: 'Thêm món' }).click();
      await dlg.getByRole('article', { name: new RegExp(SEED.menuBoLucLac) }).getByRole('button', { name: 'Thêm món' }).click();
      await page.getByRole('button', { name: 'Giỏ món có 2 sản phẩm' }).click();
      await expect(page.getByText('490.000 ₫').last()).toBeVisible();
      const created = page.waitForResponse((r) => r.url().endsWith('/api/don-mon') && r.request().method() === 'POST');
      await page.getByRole('button', { name: 'Đặt món' }).click();
      const res = await created;
      expect(res.status(), await res.text()).toBeLessThan(300);
      kotCode = (await res.json()).data.orderCode;
    });
    await test.step('3. "Điều phối Bếp (KOT)": phiếu mới ở trạng thái "Chờ chế biến" với đúng bàn và món', async () => {
      await page.goto('/admin/kitchen');
      const row = page.getByRole('row', { name: new RegExp(kotCode) });
      await expect(row).toContainText(`Bàn ${reservation.tableNumber}`);
      await expect(row).toContainText(`${SEED.menuGoiCuon} ×1`);
      await expect(row).toContainText('Chờ chế biến');
    });
    await test.step('4. "Bắt đầu" -> "Đang chế biến"; "Phục vụ" -> "Đã phục vụ"', async () => {
      const row = page.getByRole('row', { name: new RegExp(kotCode) });
      await row.getByRole('button', { name: 'Bắt đầu' }).click();
      await expect(row).toContainText('Đang chế biến');
      await row.getByRole('button', { name: 'Phục vụ' }).click();
      const confirm = page.getByRole('dialog');
      if (await confirm.isVisible().catch(() => false)) await confirm.getByRole('button', { name: /Xác nhận|Phục vụ|Đồng ý/ }).last().click();
      await expect(row).toContainText('Đã phục vụ');
    });
    await ctx.close();
  });

  test('FNB-FLOW-03 [BR-TECH-04] Màn hình bếp nhận KOT mới theo thời gian thực (SSE) trong < 3 giây, không cần tải lại', async ({ browser, request }) => {
    test.info().annotations.push({ type: 'Defect', description: DEFECT_SEATED_EARLY });
    const name = `Khách SSE ${uid()}`;
    const reservation = await reserveTable(request, name, 5);
    const token = await apiLogin(request, ACCOUNTS.restaurant);
    const seat = await request.patch(`${API}/dat-ban/${reservation.id}/status`, { headers: bearer(token), data: { status: 'SEATED' } });
    expect(seat.status(), await seat.text()).toBeLessThan(300);
    const menu = await (await request.get(`${API}/mon-an?page=0`)).json();
    const monAnId: string = menu.data.content[0].id;

    const ctx = await browser.newContext({ storageState: authFile('restaurant') });
    const kitchen = await ctx.newPage();
    await kitchen.goto('/admin/kitchen');
    await expect(kitchen.getByRole('heading', { name: 'Điều phối Bếp (KOT)' })).toBeVisible();
    await kitchen.waitForTimeout(1500); // chờ kết nối SSE /don-mon/kitchen/stream

    const created = await request.post(`${API}/don-mon`, {
      headers: bearer(token),
      data: { orderType: 'DINE_IN', banAnId: reservation.banAnId, datBanId: reservation.id, items: [{ monAnId, quantity: 1 }] },
    });
    expect(created.status(), await created.text()).toBeLessThan(300);
    const kotCode: string = (await created.json()).data.orderCode;
    const started = Date.now();
    await expect(kitchen.getByRole('row', { name: new RegExp(kotCode) })).toBeVisible({ timeout: 3_000 });
    test.info().annotations.push({ type: 'latency', description: `KOT hiển thị sau ${Date.now() - started} ms` });
    await ctx.close();
  });

  test('FNB-SEC-01 Khách không truy cập được màn hình bếp và API vận hành nhà hàng', async ({ browser, request }) => {
    const ctx = await browser.newContext({ storageState: authFile('guest') });
    const page = await ctx.newPage();
    await page.goto('/admin/kitchen');
    await expect(page).toHaveURL(/\/403/);
    await ctx.close();
    const guestToken = await apiLogin(request, ACCOUNTS.guest);
    expect((await request.get(`${API}/don-mon/kitchen?page=0&size=5`, { headers: bearer(guestToken) })).status()).toBe(403);
    expect((await request.get(`${API}/dat-ban/staff?reservationDate=${vnDate(0)}&page=0&size=5`)).status()).toBe(401);
  });
});
