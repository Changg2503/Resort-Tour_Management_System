import { test, expect, type Browser } from '@playwright/test';
import { ACCOUNTS, API, DEMO_PASSWORD, authFile, loginUI } from './support/helpers';

/** Sheet: PrivacyFlow — M6 Quyền riêng tư theo Luật BVDLCN 91/2025 & NĐ 356/2025 (UC05, BR-LEGAL-03/05) */

async function openPrivacyTab(browser: Browser, email: string) {
  const ctx = await browser.newContext();
  const page = await ctx.newPage();
  await loginUI(page, email);
  await page.waitForURL((u) => !u.pathname.startsWith('/login'));
  await page.goto('/profile#quyen-rieng-tu');
  await expect(page.getByRole('heading', { name: 'Quyền riêng tư & xóa dữ liệu' })).toBeVisible();
  return { ctx, page };
}

async function submitErasure(page: import('@playwright/test').Page, password: string, reason = 'Kiểm thử hệ thống') {
  await page.getByRole('button', { name: 'Yêu cầu xóa dữ liệu' }).click();
  const dlg = page.getByRole('dialog', { name: 'Yêu cầu xóa dữ liệu cá nhân' });
  await dlg.getByRole('textbox').nth(0).fill(password);
  await dlg.getByRole('textbox').nth(1).fill(reason);
  const res = page.waitForResponse((r) => r.url().endsWith('/yeu-cau-du-lieu/gui-yeu-cau-xoa'));
  await dlg.getByRole('button', { name: 'Gửi yêu cầu xóa' }).click();
  return { dlg, res: await res };
}

test.describe('PrivacyFlow', () => {
  test('PRIV-FLOW-01 Admin duyệt yêu cầu xóa tài khoản -> dữ liệu được ẩn danh hóa, tài khoản không đăng nhập được nữa', async ({ browser, request }) => {
    const ctx = await browser.newContext({ storageState: authFile('admin') });
    const page = await ctx.newPage();

    await test.step('1. Admin mở "Xóa dữ liệu (NĐ 356)" -> tab "Yêu cầu xóa tài khoản": yêu cầu của Trương Thanh Bình ở trạng thái CHỜ DUYỆT, có hạn xử lý 72h', async () => {
      await page.goto('/admin/yeu-cau-du-lieu');
      await page.getByRole('tab', { name: 'Yêu cầu xóa tài khoản' }).click();
      const row = page.getByRole('row', { name: new RegExp(ACCOUNTS.erasureOk.replace(/\./g, '\\.')) });
      await expect(row).toContainText('CHỜ DUYỆT');
    });
    await test.step('2. "Duyệt" -> đọc cảnh báo hậu quả -> "Duyệt & thực thi" -> trạng thái ĐÃ ẨN DANH HÓA', async () => {
      await page.getByRole('row', { name: /Trương Thanh Bình/ }).getByRole('button', { name: 'Duyệt' }).click();
      const dlg = page.getByRole('dialog', { name: 'Duyệt yêu cầu xóa dữ liệu' });
      await expect(dlg.getByText(/ẩn danh hóa ngay dữ liệu cá nhân của khách Trương Thanh Bình/)).toBeVisible();
      await dlg.getByRole('button', { name: 'Duyệt & thực thi' }).click();
      await expect(page.getByRole('row').filter({ hasText: 'ĐÃ ẨN DANH HÓA' }).filter({ hasText: /Không còn nhu cầu sử dụng dịch vụ/ })).toBeVisible();
      await expect(page.getByRole('row', { name: /Trương Thanh Bình/ })).toHaveCount(0);
    });
    await test.step('3. Tài khoản đã ẩn danh hóa không đăng nhập được bằng email/mật khẩu cũ', async () => {
      const res = await request.post(`${API}/auth/login`, { data: { email: ACCOUNTS.erasureOk, password: DEMO_PASSWORD } });
      expect(res.status()).toBeGreaterThanOrEqual(400);
    });
    await ctx.close();
  });

  test('PRIV-NEG-01 Khách còn đơn phòng sắp tới gửi yêu cầu xóa tài khoản -> bị chặn', async ({ browser }) => {
    const { ctx, page } = await openPrivacyTab(browser, ACCOUNTS.erasureBlockedRoom);
    const { res } = await submitErasure(page, DEMO_PASSWORD);
    expect(res.status()).toBe(409);
    await expect(page.getByText(/đơn|đặt phòng/i).filter({ hasText: /chưa|còn|đang/i }).first()).toBeVisible();
    await expect(page.getByText('Bạn chưa gửi yêu cầu nào.')).toBeVisible();
    await ctx.close();
  });

  test('PRIV-NEG-02 Gửi yêu cầu xóa với mật khẩu xác nhận sai -> bị từ chối', async ({ browser }) => {
    const { ctx, page } = await openPrivacyTab(browser, ACCOUNTS.erasureRejected);
    const { dlg, res } = await submitErasure(page, 'SaiMatKhau@1');
    expect(res.status()).toBeGreaterThanOrEqual(400);
    await expect(dlg).toBeVisible();
    await ctx.close();
  });

  test('PRIV-FLOW-02 Khách từng bị từ chối gửi lại yêu cầu xóa -> yêu cầu mới ở trạng thái chờ duyệt', async ({ browser }) => {
    const { ctx, page } = await openPrivacyTab(browser, ACCOUNTS.erasureRejected);
    await test.step('1. Lịch sử hiển thị yêu cầu cũ đã bị từ chối', async () => {
      await expect(page.getByText(/từ chối/i).first()).toBeVisible();
    });
    await test.step('2. Gửi yêu cầu mới với đúng mật khẩu -> thành công, lịch sử có yêu cầu "Chờ duyệt"', async () => {
      const { res } = await submitErasure(page, DEMO_PASSWORD, 'Gửi lại sau khi khiếu nại đã giải quyết');
      expect(res.status()).toBeLessThan(300);
      await expect(page.getByText(/chờ duyệt/i).first()).toBeVisible();
    });
    await ctx.close();
  });
});
