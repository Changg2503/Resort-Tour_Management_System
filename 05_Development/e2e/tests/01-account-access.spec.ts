import { test, expect } from '@playwright/test';
import { ACCOUNTS, API, apiLogin, authFile, bearer, createVerifiedGuest, loginUI, uid } from './support/helpers';

/** Sheet: AccountAccessFlow — M1 Auth & Tài khoản (UC01–UC03, BR-BIZ-01..06, BR-LEGAL-06) */
test.describe('AccountAccessFlow', () => {
  test('AUTH-FLOW-01 Đăng ký tài khoản khách -> kích hoạt email -> đăng nhập -> đăng xuất', async ({ page }) => {
    const email = `e2e.reg.${uid()}@example.com`;
    const password = 'E2eTest@2026';

    await test.step('1. Mở /register, nhập đủ thông tin hợp lệ, tick 2 ô đồng ý, bấm "Đăng ký miễn phí"', async () => {
      await page.goto('/register');
      await page.getByPlaceholder('Nguyễn Văn A').fill('Khách Đăng Ký E2E');
      await page.getByPlaceholder('email@example.com').fill(email);
      await page.getByPlaceholder('0912345678').fill('0912345678');
      await page.getByPlaceholder('8–64 ký tự, gồm chữ hoa, chữ thường và chữ số').fill(password);
      await page.getByPlaceholder('Nhập lại mật khẩu').fill(password);
      await page.getByRole('checkbox', { name: /Điều khoản chung/ }).check();
      await page.getByRole('checkbox', { name: /thu thập và xử lý dữ liệu cá nhân/ }).check();
      await page.getByRole('button', { name: 'Đăng ký miễn phí' }).click();
    });

    await test.step('2. Hệ thống không đăng nhập ngay mà yêu cầu xác thực email (BR-BIZ-04)', async () => {
      await expect(page.getByText(/Chế độ dev/)).toBeVisible();
      expect(await page.evaluate(() => localStorage.getItem('accessToken'))).toBeNull();
    });

    await test.step('3. Đăng nhập trước khi kích hoạt bị chặn', async () => {
      const res = await page.request.post(`${API}/auth/login`, { data: { email, password } });
      expect(res.status()).toBe(403);
    });

    await test.step('4. Mở link xác thực -> báo thành công', async () => {
      const link = await page.locator('a[href*="verify-email"]').getAttribute('href');
      await page.goto(new URL(link!).pathname + new URL(link!).search);
      await expect(page.getByText('Xác thực email thành công. Tài khoản của bạn đã được kích hoạt.')).toBeVisible();
    });

    await test.step('5. Đăng nhập -> về trang chủ khách, có access token', async () => {
      await loginUI(page, email, password);
      await page.waitForURL((u) => u.pathname === '/');
      expect(await page.evaluate(() => localStorage.getItem('accessToken'))).toBeTruthy();
    });

    await test.step('6. Đăng xuất -> xóa phiên', async () => {
      const token = await page.evaluate(() => localStorage.getItem('accessToken'));
      await page.getByRole('button', { name: /Khách Đăng Ký E2E|tài khoản/i }).first().click();
      await page.getByRole('menuitem', { name: /Đăng xuất/ }).or(page.getByRole('button', { name: /Đăng xuất/ })).first().click();
      await expect.poll(() => page.evaluate(() => localStorage.getItem('accessToken'))).toBeNull();
      // Token cũ bị đưa vào blacklist
      const me = await page.request.get(`${API}/user/me`, { headers: bearer(token!) });
      expect(me.status()).toBe(401);
    });
  });

  test('AUTH-FLOW-02 Đăng nhập theo vai trò -> điều hướng & menu quản trị đúng quyền', async ({ page }) => {
    await test.step('1. Khách (GUEST) đăng nhập -> ở lại trang khách "/"', async () => {
      await loginUI(page, ACCOUNTS.guest);
      await page.waitForURL((u) => u.pathname === '/');
    });
    await page.context().clearCookies();
    await page.evaluate(() => localStorage.clear());

    await test.step('2. Lễ tân đăng nhập -> vào /admin, thấy menu Phòng, KHÔNG thấy "Tài khoản"', async () => {
      await loginUI(page, ACCOUNTS.reception);
      await page.waitForURL('**/admin');
      const nav = page.getByRole('navigation', { name: 'Danh mục quản trị' });
      await expect(nav.getByRole('link', { name: 'Đặt phòng & Check-in' })).toBeVisible();
      await expect(nav.getByRole('link', { name: /^Tài khoản/ })).toHaveCount(0);
    });
    await page.context().clearCookies();
    await page.evaluate(() => localStorage.clear());

    await test.step('3. Admin đăng nhập -> vào /admin, thấy menu "Tài khoản"', async () => {
      await loginUI(page, ACCOUNTS.admin);
      await page.waitForURL('**/admin');
      await expect(page.getByRole('navigation', { name: 'Danh mục quản trị' }).getByRole('link', { name: /Tài khoản/ })).toBeVisible();
    });
  });

  test('AUTH-NEG-01 Kiểm tra dữ liệu form đăng ký (sub-case)', async ({ page, request }) => {
    await page.goto('/register');
    const submit = page.getByRole('button', { name: 'Đăng ký miễn phí' });

    await test.step('A. Chưa tick 2 ô đồng ý -> nút "Đăng ký miễn phí" bị vô hiệu', async () => {
      await expect(submit).toBeDisabled();
    });

    await test.step('B. Email sai định dạng, mật khẩu yếu, xác nhận không khớp -> báo lỗi tại form, không gọi API đăng ký', async () => {
      let registerCalled = false;
      page.on('request', (r) => { if (r.url().endsWith('/auth/register')) registerCalled = true; });
      await page.getByPlaceholder('Nguyễn Văn A').fill('Khách Lỗi');
      await page.getByPlaceholder('email@example.com').fill('khong-phai-email');
      await page.getByPlaceholder('8–64 ký tự, gồm chữ hoa, chữ thường và chữ số').fill('123');
      await page.getByPlaceholder('Nhập lại mật khẩu').fill('456');
      await page.getByRole('checkbox', { name: /Điều khoản chung/ }).check();
      await page.getByRole('checkbox', { name: /thu thập và xử lý dữ liệu cá nhân/ }).check();
      await submit.click();
      await expect(page.getByText('Email không đúng định dạng')).toBeVisible();
      await expect(page.getByText('Mật khẩu xác nhận không khớp')).toBeVisible();
      expect(registerCalled).toBe(false);
    });

    await test.step('C. API: mật khẩu không đạt chính sách (BR-BIZ-01) -> 400', async () => {
      const res = await request.post(`${API}/auth/register`, {
        data: { email: `weak.${uid()}@example.com`, password: 'abcdefgh', fullName: 'Weak', acceptTerms: true, acceptPrivacyPolicy: true },
      });
      expect(res.status()).toBe(400);
    });

    await test.step('D. API: email đã tồn tại -> 409', async () => {
      const res = await request.post(`${API}/auth/register`, {
        data: { email: ACCOUNTS.guest, password: 'E2eTest@2026', fullName: 'Trùng', acceptTerms: true, acceptPrivacyPolicy: true },
      });
      expect(res.status()).toBe(409);
    });
  });

  test('AUTH-NEG-02 Tài khoản chưa xác thực email không đăng nhập được', async ({ page, request }) => {
    const email = `e2e.unverified.${uid()}@example.com`;
    await request.post(`${API}/auth/register`, {
      data: { email, password: 'E2eTest@2026', fullName: 'Chưa Xác Thực', acceptTerms: true, acceptPrivacyPolicy: true },
    });
    await loginUI(page, email, 'E2eTest@2026');
    await expect(page.getByText(/chưa xác thực email/i)).toBeVisible();
    await expect(page.getByRole('button', { name: /Gửi lại email xác thực/ })).toBeVisible();
    await expect(page).toHaveURL(/\/login/);
  });

  test('AUTH-NEG-03 Nhập sai mật khẩu 5 lần -> khóa tạm 15 phút (BR-BIZ-02)', async ({ page, request }) => {
    const { email, password } = await createVerifiedGuest(request, 'e2e.lock');
    await test.step('1. Nhập sai mật khẩu 4 lần -> báo sai thông tin đăng nhập', async () => {
      for (let i = 1; i <= 4; i++) {
        const res = await request.post(`${API}/auth/login`, { data: { email, password: 'SaiMatKhau@1' } });
        expect(res.status(), `lần ${i}`).toBe(401);
      }
    });
    await test.step('2. Lần sai thứ 5 trên giao diện -> thông báo khóa tạm 15 phút', async () => {
      await loginUI(page, email, 'SaiMatKhau@1');
      await expect(page.getByText(/tạm khóa 15 phút|khóa tạm/i).first()).toBeVisible();
    });
    await test.step('3. Nhập đúng mật khẩu trong thời gian khóa vẫn bị từ chối', async () => {
      const res = await request.post(`${API}/auth/login`, { data: { email, password } });
      expect([401, 423]).toContain(res.status());
    });
  });

  test('AUTH-SEC-01 Phân quyền truy cập trang theo vai trò (route guard)', async ({ browser }) => {
    await test.step('A. Chưa đăng nhập mở /admin -> chuyển về /login', async () => {
      const ctx = await browser.newContext();
      const page = await ctx.newPage();
      await page.goto('/admin/dat-phong');
      await expect(page).toHaveURL(/\/login/);
      await ctx.close();
    });
    await test.step('B. Khách (GUEST) mở /admin -> trang 403', async () => {
      const ctx = await browser.newContext({ storageState: authFile('guest') });
      const page = await ctx.newPage();
      await page.goto('/admin');
      await expect(page).toHaveURL(/\/403/);
      await ctx.close();
    });
    await test.step('C. Nhân viên nhà hàng mở trang quản lý tài khoản (chỉ ADMIN/MANAGER) -> bị chặn', async () => {
      const ctx = await browser.newContext({ storageState: authFile('restaurant') });
      const page = await ctx.newPage();
      await page.goto('/admin/tai-khoan');
      await expect(page.getByRole('heading', { name: 'Tài khoản', exact: true })).toHaveCount(0);
      await expect(page).not.toHaveURL(/\/admin\/tai-khoan$/);
      await ctx.close();
    });
  });

  test('AUTH-SEC-02 Phân quyền ở tầng API (BR-LEGAL-06) — UI ẩn nút không thay thế kiểm tra backend', async ({ request }) => {
    const guestToken = await apiLogin(request, ACCOUNTS.guest);
    const receptionToken = await apiLogin(request, ACCOUNTS.reception);
    const fnbToken = await apiLogin(request, ACCOUNTS.restaurant);

    await test.step('A. Không có JWT gọi API quản trị đặt phòng -> 401', async () => {
      expect((await request.get(`${API}/dat-phong/admin/all?page=0&size=5`)).status()).toBe(401);
    });
    await test.step('B. JWT của khách (GUEST) -> 403', async () => {
      expect((await request.get(`${API}/dat-phong/admin/all?page=0&size=5`, { headers: bearer(guestToken) })).status()).toBe(403);
    });
    await test.step('C. JWT lễ tân -> 200', async () => {
      expect((await request.get(`${API}/dat-phong/admin/all?page=0&size=5`, { headers: bearer(receptionToken) })).status()).toBe(200);
    });
    await test.step('D. Nhân viên nhà hàng gọi API quản lý nhân sự -> 403', async () => {
      expect((await request.get(`${API}/admin/staff`, { headers: bearer(fnbToken) })).status()).toBe(403);
    });
    await test.step('E. JWT giả mạo -> 401', async () => {
      expect((await request.get(`${API}/dat-phong/admin/all`, { headers: bearer('eyJhbGciOiJIUzUxMiJ9.e30.invalid') })).status()).toBe(401);
    });
  });

  test('AUTH-FLOW-03 Admin tạo tài khoản nhân viên -> nhân viên đăng nhập bằng mật khẩu tạm và bắt buộc đổi mật khẩu', async ({ browser }) => {
    const email = `e2e.staff.${uid()}@example.com`;
    let tempPassword = '';

    await test.step('1. Admin mở "Tài khoản" -> "+ Tạo tài khoản", nhập họ tên, email, vai trò Lễ tân -> "Tạo tài khoản"', async () => {
      const ctx = await browser.newContext({ storageState: authFile('admin') });
      const page = await ctx.newPage();
      await page.goto('/admin/tai-khoan');
      await page.getByRole('button', { name: '+ Tạo tài khoản' }).click();
      const dlg = page.getByRole('dialog', { name: 'Tạo tài khoản nhân viên' });
      await dlg.getByRole('textbox').nth(0).fill('Nhân Viên E2E');
      await dlg.getByRole('textbox').nth(1).fill(email);
      await dlg.getByRole('combobox').selectOption({ label: 'Lễ tân (RECEPTIONIST)' });
      const created = page.waitForResponse((r) => r.url().endsWith('/admin/staff') && r.request().method() === 'POST');
      await dlg.getByRole('button', { name: 'Tạo tài khoản' }).click();
      expect((await created).status()).toBeLessThan(300);
      // Chế độ dev (mail mode = log): mật khẩu tạm hiển thị trên modal thay vì chỉ gửi email
      const done = page.getByRole('dialog', { name: 'Đã tạo tài khoản nhân viên' });
      await expect(done.getByText(`Email đăng nhập: ${email}`)).toBeVisible();
      tempPassword = (await done.locator('code').innerText()).trim();
      expect(tempPassword).toHaveLength(12);
      await done.getByRole('button', { name: 'Đóng' }).last().click();
      await page.getByRole('textbox', { name: 'Email hoặc họ tên' }).fill(email);
      await page.getByRole('button', { name: 'Lọc' }).click();
      await expect(page.getByRole('row', { name: new RegExp(email.replace(/\./g, '\\.')) })).toBeVisible();
      await ctx.close();
    });

    await test.step('2. Nhân viên đăng nhập bằng mật khẩu tạm -> bị chuyển tới /change-password', async () => {
      const ctx = await browser.newContext();
      const page = await ctx.newPage();
      await loginUI(page, email, tempPassword);
      await page.waitForURL('**/change-password');
      await ctx.close();
    });
  });
});
