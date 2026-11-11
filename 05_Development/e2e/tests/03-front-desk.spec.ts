import { test, expect } from '@playwright/test';
import { ACCOUNTS, API, SEED, apiLogin, authFile, bearer, blockExternal, createRoomBooking, toast } from './support/helpers';

/** Sheet: FrontDeskFlow — M2 Lễ tân + M5 Folio (UC09–UC13, BR-BIZ-19, BR-DATA-08) */
test.describe('FrontDeskFlow', () => {
  test.use({ storageState: authFile('reception') });
  test.beforeEach(async ({ page }) => blockExternal(page));

  test('FD-FLOW-01 Lễ tân tìm kiếm & lọc danh sách đặt phòng', async ({ page }) => {
    await page.goto('/admin/dat-phong');
    await expect(page.getByRole('heading', { name: 'Quản lý Đặt phòng & Check-in Lễ tân' })).toBeVisible();

    await test.step('A. Lọc trạng thái "Đang lưu trú"/"Đã Check-in" -> chỉ còn đơn CHECKED_IN', async () => {
      await page.getByRole('combobox').first().selectOption({ label: 'Đã Check-in' });
      const rows = page.getByRole('rowgroup').nth(1).getByRole('row');
      await expect(rows.first()).toBeVisible();
      for (const text of await rows.allInnerTexts()) expect(text).toContain('Đang lưu trú');
    });
    await test.step('B. Tìm theo mã đơn "BK-DEMO-002" -> đúng 1 kết quả', async () => {
      await page.getByRole('combobox').first().selectOption({ label: 'Tất cả trạng thái' });
      await page.getByPlaceholder('Tìm theo Mã đặt phòng, Tên khách, Số điện thoại...').fill('BK-DEMO-002');
      await expect(page.getByRole('row', { name: /BK-DEMO-002/ })).toBeVisible();
      await expect(page.getByRole('rowgroup').nth(1).getByRole('row')).toHaveCount(1);
    });
  });

  test('FD-FLOW-02 Lễ tân xác nhận đã thu tiền tại quầy cho đơn chờ thanh toán -> đơn được xác nhận', async ({ page, request }) => {
    const created = await createRoomBooking(request);
    const { bookingCode } = await created.json();

    await page.goto('/admin/dat-phong');
    await page.getByPlaceholder('Tìm theo Mã đặt phòng, Tên khách, Số điện thoại...').fill(bookingCode);
    const row = page.getByRole('row', { name: new RegExp(bookingCode) });
    await expect(row).toContainText('Chờ thanh toán');

    await test.step('1. Bấm "Đã thu tiền tại quầy" trên dòng đơn -> xác nhận', async () => {
      page.once('dialog', (d) => d.accept());
      await row.getByRole('button', { name: 'Đã thu tiền tại quầy' }).click();
      const dlg = page.getByRole('dialog');
      if (await dlg.isVisible().catch(() => false)) {
        await dlg.getByRole('button', { name: /Xác nhận|Đã thu|Đồng ý/ }).last().click();
      }
    });
    await test.step('2. Trạng thái đơn chuyển "Đã xác nhận", xuất hiện nút "Check-in"', async () => {
      await expect(row).toContainText('Đã xác nhận');
      await expect(row.getByRole('button', { name: 'Check-in' })).toBeVisible();
    });
  });

  test('FD-NEG-01 [BR-BIZ-19] Chặn Check-out khi Folio còn dư nợ — ở cả giao diện và API', async ({ page, request }) => {
    const { id, code } = SEED.bookingCheckedInWithDebt;

    await test.step('A. Giao diện: bấm "Check-out" đơn BK-DEMO-004 (folio còn nợ 645.000 ₫) -> báo lỗi, trạng thái không đổi', async () => {
      await page.goto('/admin/dat-phong');
      const row = page.getByRole('row', { name: new RegExp(code) });
      await row.getByRole('button', { name: 'Check-out' }).click();
      await expect(toast(page).filter({ hasText: 'Chưa thể Check-out: Khách còn dư nợ Folio' })).toBeVisible();
      await expect(row).toContainText('Đang lưu trú');
    });
    await test.step('B. API: gọi thẳng POST /dat-phong/admin/{id}/check-out (bỏ qua UI) -> 400, báo rõ số dư nợ', async () => {
      const token = await apiLogin(request, ACCOUNTS.reception);
      const res = await request.post(`${API}/dat-phong/admin/${id}/check-out`, { headers: bearer(token) });
      expect(res.status()).toBe(400);
      expect((await res.json()).msg).toContain('645.000');
    });
  });

  test('FD-FLOW-03 Quyết toán Folio -> Folio đóng -> Check-out thành công', async ({ page }) => {
    const { code, folio } = SEED.bookingCheckedInWithDebt;

    await test.step('1. Mở "Quản lý Sổ Folio": FO-DEMO-004 đang mở, còn phải trả 645.000 ₫', async () => {
      await page.goto('/admin/folio');
      const row = page.getByRole('row', { name: new RegExp(folio) });
      await expect(row).toContainText('645.000 ₫');
      await expect(row).toContainText('ĐANG MỞ');
    });
    await test.step('2. "Chi tiết" -> sổ folio hiện nhật ký giao dịch và dư nợ hiện tại', async () => {
      await page.getByRole('row', { name: new RegExp(folio) }).getByRole('button', { name: 'Chi tiết' }).click();
      const dlg = page.getByRole('dialog').filter({ has: page.getByRole('heading', { name: 'Sổ Folio' }) });
      await expect(dlg.getByText(`#${code}`)).toBeVisible();
      await expect(dlg.getByText('Dư Nợ Hiện Tại')).toBeVisible();
      await dlg.getByRole('button', { name: 'Đóng', exact: true }).click();
    });
    await test.step('3. "Quyết toán" -> "Xác nhận đã thanh toán" -> folio ĐÃ ĐÓNG, còn nợ 0 ₫', async () => {
      await page.getByRole('row', { name: new RegExp(folio) }).getByRole('button', { name: 'Quyết toán' }).click();
      await page.getByRole('dialog').getByRole('button', { name: 'Xác nhận đã thanh toán' }).click();
      // Luồng tiền có thêm bước xác minh: ConfirmModal "Xác nhận đã nhận đủ tiền?"
      const moneyConfirm = page.getByRole('dialog').filter({ has: page.getByRole('heading', { name: 'Xác nhận đã nhận đủ tiền?' }) });
      await moneyConfirm.getByRole('button', { name: 'Đã nhận đủ tiền' }).click();
      const row = page.getByRole('row', { name: new RegExp(folio) });
      await expect(row).toContainText('ĐÃ ĐÓNG');
      await expect(row).toContainText('0 ₫');
    });
    await test.step('4. Quay lại "Đặt phòng & Check-in" -> "Check-out" BK-DEMO-004 -> xác nhận -> "Đã trả phòng"', async () => {
      await page.goto('/admin/dat-phong');
      const row = page.getByRole('row', { name: new RegExp(code) });
      await row.getByRole('button', { name: 'Check-out' }).click();
      // Xác nhận bằng ConfirmModal (không còn window.confirm)
      const confirmDlg = page.getByRole('dialog').filter({ has: page.getByRole('heading', { name: 'Xác nhận Check-out?' }) });
      await confirmDlg.getByRole('button', { name: 'Check-out' }).click();
      await expect(toast(page).filter({ hasText: 'Đã hoàn tất Check-out thành công' })).toBeVisible();
      await expect(page.getByRole('row', { name: new RegExp(code) })).toContainText('Đã trả phòng');
    });
  });
});
