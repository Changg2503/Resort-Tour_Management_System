// Build backend.jar từ bản sao mã nguồn trong .runtime/ — không ghi vào backend/target
// (tránh làm server dev đang chạy bằng devtools tự restart).
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { BACKEND_DIR, RUNTIME_DIR } = require('./env');

const buildDir = path.join(RUNTIME_DIR, 'backend-build');
fs.rmSync(buildDir, { recursive: true, force: true });
fs.mkdirSync(buildDir, { recursive: true });
for (const item of ['pom.xml', 'mvnw', 'mvnw.cmd', '.mvn', 'src']) {
  fs.cpSync(path.join(BACKEND_DIR, item), path.join(buildDir, item), { recursive: true });
}

const isWin = process.platform === 'win32';
const res = spawnSync(`"${path.join(buildDir, isWin ? 'mvnw.cmd' : 'mvnw')}"`,['-B', '-q', 'package', '-DskipTests'], {
  cwd: buildDir, stdio: 'inherit', shell: isWin,
  env: { ...process.env, JAVA_HOME: process.env.JAVA_HOME || 'C:\\Program Files\\Java\\jdk-21' },
});
if (res.status !== 0) process.exit(res.status || 1);

const jar = fs.readdirSync(path.join(buildDir, 'target')).find((f) => /^backend-.*\.jar$/.test(f) && !f.endsWith('.original'));
fs.copyFileSync(path.join(buildDir, 'target', jar), path.join(RUNTIME_DIR, 'backend.jar'));
console.log(`[build-backend] ${jar} -> .runtime/backend.jar`);
