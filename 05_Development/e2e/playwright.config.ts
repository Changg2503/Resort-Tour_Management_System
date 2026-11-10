import { defineConfig, devices } from '@playwright/test';
import path from 'node:path';
// eslint-disable-next-line @typescript-eslint/no-require-imports
const env = require('./scripts/env');

const JAVA = process.env.JAVA_HOME
  ? path.join(process.env.JAVA_HOME, 'bin', 'java')
  : 'C:/Program Files/Java/jdk-21/bin/java.exe';

/**
 * System / functional test — chạy trên môi trường cô lập:
 *   backend  :8081  (DB hotel_management_e2e, mail mode = log, SePay webhook key giả)
 *   frontend :5174  (Vite, VITE_API_BASE_URL -> :8081)
 * Không đụng server dev :8080 / :5173 và DB hotel_management.
 * Các test chạy tuần tự (workers = 1) vì chia sẻ một bộ dữ liệu nghiệp vụ.
 */
export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 90_000,
  expect: { timeout: 10_000 },
  reporter: [
    ['list'],
    ['json', { outputFile: 'reports/results.json' }],
    ['html', { outputFolder: 'reports/html', open: 'never' }],
  ],
  use: {
    baseURL: `http://localhost:${env.WEB_PORT}`,
    locale: 'vi-VN',
    timezoneId: 'Asia/Ho_Chi_Minh',
    viewport: { width: 1440, height: 900 },
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure',
    actionTimeout: 15_000,
  },
  projects: [
    { name: 'setup', testMatch: /auth\.setup\.ts/ },
    {
      name: 'system',
      testMatch: /\.spec\.ts/,
      dependencies: ['setup'],
      use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } },
    },
  ],
  webServer: [
    {
      command: `"${JAVA}" -jar "${path.join(env.RUNTIME_DIR, 'backend.jar')}" ${env.backendArgs().map((a: string) => `"${a}"`).join(' ')}`,
      cwd: env.BACKEND_DIR, // đọc backend/.env (DB user, khóa dev); các tham số trên ghi đè phần cần cô lập
      url: `http://localhost:${env.API_PORT}/v3/api-docs`,
      timeout: 180_000,
      // Luôn khởi động mới sau khi `pretest` tạo lại DB (pool kết nối cũ trỏ vào schema đã bị drop)
      reuseExistingServer: false,
      stdout: 'ignore',
      stderr: 'pipe',
    },
    {
      command: `npx vite --port ${env.WEB_PORT} --strictPort`,
      cwd: env.FRONTEND_DIR,
      env: { VITE_API_BASE_URL: `http://localhost:${env.API_PORT}/api` },
      url: `http://localhost:${env.WEB_PORT}`,
      timeout: 120_000,
      reuseExistingServer: true,
    },
  ],
});
