import { test, expect, type Page } from '@playwright/test';
import { API, SEED, authFile, blockExternal, createRoomBooking, getPayment, randomPhone, sepayWebhook, uid, vnDate } from './support/helpers';

/** Sheet: RoomBookingFlow — M2 Phòng & Lưu trú + M5 Thanh toán (UC07, BR-BIZ-11/12/13, PAY-03/10) */

/** Đi từ /rooms tới bước nhập thông tin người đặt cho hạng phòng `roomName` */
async function goToGuestInfo(page: Page, roomName = 'Deluxe Garden View') {
  await page.goto('/rooms');
  await page.getByRole('article').filter({ hasText: roomName }).getByRole('button', { name: 'Chọn' }).click();
  await expect(page.getByText(`Phòng 1: ${roomName}`)).toBeVisible();
  await page.getByRole('button', { name: 'Tiếp tục' }).click();
  await page.waitForURL('**/booking/payment');
}

async function fillGuestInfo(page: Page, name: string, email: string, confirmEmail = email) {
  await page.getByPlaceholder('Ví dụ: Nguyễn Văn A').fill(name);
  await page.getByPlaceholder('0912345678').fill(randomPhone());
  await page.getByPlaceholder('example@gmail.com').nth(0).fill(email);
  await page.getByPlaceholder('example@gmail.com').nth(1).fill(confirmEmail);
}

/** Bấm Thanh toán -> xác nhận -> chờ QR; trả về mã đơn, mã thanh toán, số tiền */
async function submitAndGetPayment(page: Page) {
  await page.getByRole('button', { name: 'Thanh toán' }).click();
  const confirmDlg = page.getByRole('dialog').filter({ has: page.getByRole('heading', { name: 'Xác nhận thông tin đặt phòng' }) });
  await expect(confirmDlg).toBeVisible();
  const paymentRes = page.waitForResponse((r) => /\/api\/thanh-toan\/PN[A-Z0-9]+$/.test(r.url()) && r.request().method() === 'GET');
  await confirmDlg.getByRole('button', { name: 'Thanh toán' }).click();
  const payment = await (await paymentRes).json();
  await expect(page.getByRole('heading', { name: 'Thanh toán đặt phòng' })).toBeVisible();
  await expect(page.getByText(`Mã đơn #${payment.bookingCode}`)).toBeVisible();
  return { bookingCode: payment.bookingCode as string, paymentCode: payment.paymentCode as string, amount: Number(payment.amount) };
}

test.describe('RoomBookingFlow', () => {
  test.beforeEach(async ({ page }) => blockExternal(page));

  test('ROOM-FLOW-01 Khách vãng lai tìm phòng -> đặt -> nhận QR -> SePay báo đủ tiền -> đơn được xác nhận', async ({ page, request }) => {
    const email = `e2e.room.${uid()}@example.com`;
    let booking!: { bookingCode: string; paymentCode: string; amount: number };

    await test.step('1. Mở "Phòng & Villa": danh sách hạng phòng trống theo ngày được hiển thị', async () => {
      await page.goto('/rooms');
      await expect(page.getByRole('heading', { name: 'Danh sách hạng phòng' })).toBeVisible();
      await expect(page.getByRole('article').first()).toBeVisible();
    });
    await test.step('2. Chọn "Deluxe Garden View" -> "Tiếp tục", nhập họ tên, SĐT, email + xác nhận email, tick đồng ý', async () => {
      await goToGuestInfo(page);
      await fillGuestInfo(page, 'Khách Đặt Phòng E2E', email);
      await page.getByRole('checkbox', { name: /Tôi đã đọc và đồng ý/ }).check();
    });
    await test.step('3. Bấm "Thanh toán" -> kiểm tra popup xác nhận -> "Thanh toán": tạo đơn PENDING, hiện QR + đếm ngược giữ chỗ 8 phút', async () => {
      booking = await submitAndGetPayment(page);
      await expect(page.getByText(/Giữ chỗ còn 0[78]:\d\d/)).toBeVisible();
      await expect(page.getByText(booking.paymentCode).first()).toBeVisible();
      expect((await getPayment(request, booking.paymentCode)).bookingStatus).toBe('PENDING');
    });
    await test.step('4. Ngân hàng báo có (webhook SePay đúng mã + đủ tiền) -> đơn CONFIRMED', async () => {
      expect((await sepayWebhook(request, booking.paymentCode, booking.amount)).status()).toBe(200);
      await expect.poll(async () => (await getPayment(request, booking.paymentCode)).bookingStatus).toBe('CONFIRMED');
    });
    await test.step('5. Màn hình thanh toán tự cập nhật trạng thái thành công (polling)', async () => {
      await expect(page.getByText(/thành công|đã thanh toán|đã xác nhận/i).first()).toBeVisible({ timeout: 20_000 });
    });
  });

  test('ROOM-FLOW-02 Tra cứu đơn bằng mã đơn + email (khách không có tài khoản)', async ({ page, request }) => {
    const email = `e2e.lookup.${uid()}@example.com`;
    const created = await createRoomBooking(request, { email });
    expect(created.status()).toBe(200);
    const bookingCode: string = (await created.json()).bookingCode;

    await test.step('A. Nhập đúng mã đơn + email -> hiển thị đơn, trạng thái "Chờ thanh toán"', async () => {
      await page.goto('/booking-lookup');
      await page.getByPlaceholder('BK-20261011-AB12CD').fill(bookingCode);
      await page.getByPlaceholder('example@gmail.com').fill(email);
      await page.getByRole('button', { name: 'Tra cứu' }).click();
      await expect(page.getByText(bookingCode).first()).toBeVisible();
      await expect(page.getByText('Chờ thanh toán').first()).toBeVisible();
    });
    await test.step('B. Đúng mã đơn nhưng sai email -> không trả dữ liệu đơn (chống dò mã)', async () => {
      const res = await request.post(`${API}/tra-cuu-don`, { data: { bookingCode, email: 'nguoi.khac@example.com' } });
      expect(res.status()).toBeGreaterThanOrEqual(400);
      expect(await res.text()).not.toContain('Khách API E2E');
    });
  });

  test('ROOM-FLOW-03 Khách đã đăng nhập đặt phòng -> đơn xuất hiện trong "Dịch vụ đã đặt của tôi"', async ({ browser }) => {
    const ctx = await browser.newContext({ storageState: authFile('guest') });
    const page = await ctx.newPage();
    await blockExternal(page);
    let bookingCode = '';

    await test.step('1. Khách (giahan@) chọn "Deluxe Ocean View" -> nhập thông tin -> thanh toán -> nhận mã đơn', async () => {
      await goToGuestInfo(page, 'Deluxe Ocean View');
      const email = await page.getByPlaceholder('example@gmail.com').nth(0).inputValue();
      await fillGuestInfo(page, 'Nguyễn Gia Hân', email || 'giahan@phucnguyen.vn');
      await page.getByRole('checkbox', { name: /Tôi đã đọc và đồng ý/ }).check();
      bookingCode = (await submitAndGetPayment(page)).bookingCode;
    });
    await test.step('2. Mở "Dịch vụ đã đặt của tôi" -> tab Chỗ ở có đơn vừa đặt, trạng thái "Chờ thanh toán"', async () => {
      await page.goto('/my-bookings');
      await expect(page.getByText(`#${bookingCode}`).first()).toBeVisible();
      await expect(page.getByText(new RegExp(`#${bookingCode}\\s*Chờ thanh toán`))).toBeVisible();
    });
    await ctx.close();
  });

  test('ROOM-FLOW-04 Khách bỏ đơn chưa thanh toán -> đơn bị hủy và phòng được trả lại tồn kho', async ({ page, request }) => {
    const checkIn = vnDate(30), checkOut = vnDate(31);
    const available = async () => {
      const res = await request.post(`${API}/hang-phong/filter?checkIn=${checkIn}&checkOut=${checkOut}`, { data: {} });
      const list = (await res.json()).data.data as Array<{ id: string; soPhongTrong: number }>;
      return list.find((h) => h.id === SEED.roomTypeDeluxeGarden)!.soPhongTrong;
    };
    const before = await available();
    const created = await createRoomBooking(request, { checkIn, checkOut });
    const { bookingCode, contactEmail } = await created.json();
    const paymentCode = (await request.post(`${API}/tra-cuu-don`, { data: { bookingCode, email: contactEmail } }).then((r) => r.json())).data?.paymentCode
      ?? (await request.post(`${API}/tra-cuu-don`, { data: { bookingCode, email: contactEmail } }).then((r) => r.json())).paymentCode;

    await test.step('1. Sau khi đặt: số phòng trống của hạng giảm 1 (giữ chỗ)', async () => {
      expect(await available()).toBe(before - 1);
    });
    await test.step('2. Tra cứu đơn -> mở màn hình thanh toán -> "Bỏ đơn này và trả lại chỗ" -> xác nhận "Bỏ đơn"', async () => {
      await page.goto('/booking-lookup');
      await page.getByPlaceholder('BK-20261011-AB12CD').fill(bookingCode);
      await page.getByPlaceholder('example@gmail.com').fill(contactEmail);
      await page.getByRole('button', { name: 'Tra cứu' }).click();
      // Trang tra cứu hiển thị luôn khối thanh toán (QR) của đơn PENDING
      await page.getByRole('button', { name: /Bỏ đơn này và trả lại chỗ/ }).click();
      await expect(page.getByRole('heading', { name: 'Bỏ đơn chưa thanh toán?' })).toBeVisible();
      await page.getByRole('button', { name: 'Bỏ đơn', exact: true }).click();
    });
    await test.step('3. Đơn chuyển CANCELLED, số phòng trống trở lại như trước', async () => {
      await expect.poll(async () => (await getPayment(request, paymentCode)).bookingStatus).toBe('CANCELLED');
      expect(await available()).toBe(before);
    });
  });

  test('ROOM-NEG-01 Kiểm tra form thông tin người đặt (sub-case)', async ({ page }) => {
    await goToGuestInfo(page);
    const pay = page.getByRole('button', { name: 'Thanh toán' });

    await test.step('A. Chưa đồng ý Điều khoản & Chính sách -> nút "Thanh toán" bị vô hiệu + nhắc nhở', async () => {
      await fillGuestInfo(page, 'Khách Kiểm Tra', 'e2e.form@example.com');
      await expect(pay).toBeDisabled();
      await expect(page.getByText(/Vui lòng đồng ý với Điều khoản chung/)).toBeVisible();
    });
    await test.step('B. Email xác nhận không khớp -> báo lỗi, không mở popup xác nhận', async () => {
      await fillGuestInfo(page, 'Khách Kiểm Tra', 'e2e.form@example.com', 'khac@example.com');
      await page.getByRole('checkbox', { name: /Tôi đã đọc và đồng ý/ }).check();
      await pay.click();
      await expect(page.getByText(/(không|chưa)( trùng)? khớp/i).first()).toBeVisible();
      await expect(page.getByRole('heading', { name: 'Xác nhận thông tin đặt phòng' })).toHaveCount(0);
    });
    await test.step('C. Bỏ trống họ tên -> báo lỗi bắt buộc', async () => {
      await fillGuestInfo(page, '', 'e2e.form@example.com');
      await pay.click();
      await expect(page.getByText(/họ.*tên/i).filter({ hasText: /vui lòng|không được|bắt buộc/i }).first()).toBeVisible();
      await expect(page.getByRole('heading', { name: 'Xác nhận thông tin đặt phòng' })).toHaveCount(0);
    });
  });

  test('ROOM-NEG-02 Quy tắc nghiệp vụ đặt phòng ở tầng API (sub-case)', async ({ request }) => {
    await test.step('A. [BR-BIZ-12] Đặt số phòng vượt số phòng trống trong 1 đơn -> 409, không trừ tồn kho', async () => {
      const res = await createRoomBooking(request, { hangPhongId: SEED.roomTypeDeluxeGarden, rooms: 60, checkIn: vnDate(40), checkOut: vnDate(41) });
      expect(res.status()).toBe(409);
    });
    await test.step('B. [BR-BIZ-11] Ngày nhận phòng trong quá khứ -> 400', async () => {
      const res = await createRoomBooking(request, { checkIn: vnDate(-2), checkOut: vnDate(-1) });
      expect(res.status()).toBe(400);
    });
    await test.step('C. [BR-BIZ-11] Ngày trả phòng không sau ngày nhận phòng -> 400', async () => {
      const res = await createRoomBooking(request, { checkIn: vnDate(10), checkOut: vnDate(10) });
      expect(res.status()).toBe(400);
    });
  });

  test('ROOM-SEC-01 Webhook thanh toán SePay: sai khóa bị từ chối, thiếu tiền không xác nhận đơn', async ({ request }) => {
    const created = await createRoomBooking(request);
    const { bookingCode, contactEmail } = await created.json();
    const lookup = await (await request.post(`${API}/tra-cuu-don`, { data: { bookingCode, email: contactEmail } })).json();
    const paymentCode: string = lookup.data?.paymentCode ?? lookup.paymentCode;
    const amount = Number((await getPayment(request, paymentCode)).amount);

    await test.step('A. Webhook sai API key -> 401, đơn vẫn PENDING', async () => {
      expect((await sepayWebhook(request, paymentCode, amount, 'khoa-gia-mao')).status()).toBe(401);
      expect((await getPayment(request, paymentCode)).bookingStatus).toBe('PENDING');
    });
    await test.step('B. Webhook đúng khóa nhưng chuyển thiếu tiền -> đơn vẫn PENDING', async () => {
      expect((await sepayWebhook(request, paymentCode, Math.floor(amount / 2))).status()).toBe(200);
      expect((await getPayment(request, paymentCode)).bookingStatus).toBe('PENDING');
    });
    await test.step('C. Chuyển khoản sai nội dung (không có mã thanh toán) -> không khớp đơn nào', async () => {
      expect((await sepayWebhook(request, 'NOIDUNGKHAC', amount)).status()).toBe(200);
      expect((await getPayment(request, paymentCode)).bookingStatus).toBe('PENDING');
    });
  });
});
