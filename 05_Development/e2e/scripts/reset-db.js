// Tạo lại DB riêng cho system test từ database/hotel_management.sql (golden dataset, ngày neo theo CURDATE()).
// Đổi tên schema -> hotel_management_e2e để không đụng DB dev. Mật khẩu MySQL đọc từ backend/.env, truyền qua MYSQL_PWD.
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { E2E_DB, readBackendEnv, findMysql } = require('./env');

const sqlFile = path.resolve(__dirname, '../../database/hotel_management.sql');
const sql = fs.readFileSync(sqlFile, 'utf8')
  .replace(/DROP DATABASE IF EXISTS hotel_management;/, `DROP DATABASE IF EXISTS ${E2E_DB};`)
  .replace(/CREATE DATABASE hotel_management\b/, `CREATE DATABASE ${E2E_DB}`)
  .replace(/USE hotel_management;/, `USE ${E2E_DB};`);
if (/\bhotel_management\b(?!_e2e)/.test(sql)) throw new Error('SQL còn tham chiếu schema hotel_management — kiểm tra lại trước khi chạy');

const env = readBackendEnv();
const started = Date.now();
const res = spawnSync(findMysql(), ['-u', env.DB_USERNAME || 'root', '--default-character-set=utf8mb4'], {
  input: sql,
  env: { ...process.env, MYSQL_PWD: env.DB_PASSWORD || '' },
  encoding: 'utf8',
  maxBuffer: 64 * 1024 * 1024,
});
if (res.status !== 0) {
  console.error(res.stderr);
  process.exit(res.status || 1);
}
console.log(`[reset-db] ${E2E_DB} đã được tạo lại từ ${path.basename(sqlFile)} (${Date.now() - started} ms)`);
