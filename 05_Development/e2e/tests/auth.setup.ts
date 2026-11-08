import { test as setup, expect } from '@playwright/test';
import { ACCOUNTS, authFile, loginUI, type Role } from './support/helpers';

/**
 * Đăng nhập 1 lần cho mỗi vai trò và lưu phiên (access token trong localStorage + cookie refresh_token)
 * để các test sau dùng lại — tránh chạm giới hạn 100 request/phút của API đăng nhập (BR-TECH-01).
 */
const ROLES: Role[] = ['admin', 'reception', 'restaurant', 'guide', 'guest'];

for (const role of ROLES) {
  setup(`đăng nhập ${role}`, async ({ page }) => {
    await loginUI(page, ACCOUNTS[role]);
    await page.waitForURL((u) => !u.pathname.startsWith('/login'));
    expect(await page.evaluate(() => localStorage.getItem('accessToken'))).toBeTruthy();
    await page.context().storageState({ path: authFile(role) });
  });
}
