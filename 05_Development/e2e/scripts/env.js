// Cấu hình môi trường system test dùng chung cho scripts/ và playwright.config.ts
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const BACKEND_DIR = path.resolve(ROOT, '../backend');
const FRONTEND_DIR = path.resolve(ROOT, '../frontend');
const RUNTIME_DIR = path.join(ROOT, '.runtime');

const E2E_DB = 'hotel_management_e2e';
const API_PORT = 8081;
const WEB_PORT = 5174;
/** Khóa webhook giả để test luồng SePay mà không gọi dịch vụ thật */
const SEPAY_WEBHOOK_KEY = 'e2e-sepay-webhook-key';

function readBackendEnv() {
  const file = path.join(BACKEND_DIR, '.env');
  if (!fs.existsSync(file)) return {};
  return Object.fromEntries(fs.readFileSync(file, 'utf8').split(/\r?\n/)
    .map((line) => line.match(/^\s*([A-Z0-9_]+)\s*=\s*(.*)\s*$/))
    .filter(Boolean)
    .map(([, k, v]) => [k, v.replace(/^["']|["']$/g, '')]));
}

function findMysql() {
  const candidates = [
    process.env.MYSQL_BIN,
    'C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe',
    'C:/Program Files/MySQL/MySQL Server 8.4/bin/mysql.exe',
  ].filter(Boolean);
  return candidates.find((p) => fs.existsSync(p)) || 'mysql';
}

/** Tham số dòng lệnh (ưu tiên cao nhất trong Spring) để cô lập backend test khỏi dịch vụ thật */
function backendArgs() {
  return [
    `--server.port=${API_PORT}`,
    `--spring.datasource.url=jdbc:mysql://localhost:3306/${E2E_DB}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8`,
    '--app.mail.mode=log',
    '--app.payment.sepay.api-token=',
    `--app.payment.sepay.webhook-api-key=${SEPAY_WEBHOOK_KEY}`,
    `--app.storage.id-documents-dir=${path.join(RUNTIME_DIR, 'storage').replace(/\\/g, '/')}`,
    `--app.frontend-url=http://localhost:${WEB_PORT}`,
    '--logging.level.org.hibernate.SQL=WARN',
    '--logging.level.com.dev.backend=INFO',
    '--spring.jpa.show-sql=false',
  ];
}

module.exports = {
  ROOT, BACKEND_DIR, FRONTEND_DIR, RUNTIME_DIR, E2E_DB, API_PORT, WEB_PORT, SEPAY_WEBHOOK_KEY,
  readBackendEnv, findMysql, backendArgs,
};
