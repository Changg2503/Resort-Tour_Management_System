// Xuất kết quả Playwright (reports/results.json) ra báo cáo System Test theo mẫu 03_Design/Report5_System_Tests.xlsx.
// Giữ nguyên style của mẫu: tái dùng 6 sheet chức năng đầu (đổi tên), xóa sheet thừa, ghi Round 1 = kết quả chạy.
// exceljs không giữ chart -> sau khi ghi, chép lại chart "Test Statistics" từ file mẫu vào gói xlsx (JSZip).
const fs = require('fs');
const path = require('path');
const ExcelJS = require('exceljs');
const JSZip = require('jszip');
const { SHEETS, CASES } = require('../cases/catalog');

const ROOT = path.resolve(__dirname, '..');
const REPO = path.resolve(ROOT, '../..');
const TEMPLATE = path.join(REPO, '03_Design', 'Report5_System_Tests.xlsx');
const OUTPUT = process.argv[2] || path.join(REPO, '03_Design', 'Report5_System_Tests_PhucNguyenResort.xlsx');
const RESULTS = path.join(ROOT, 'reports', 'results.json');

const PROJECT = {
  name: 'PhucNguyen Resort & Tour Hub — Hệ thống quản lý nghỉ dưỡng, nhà hàng & tour',
  code: 'SWP391-HOS-02',
  creator: 'khoiht2004',
  tester: 'khoiht2004',
  environment: [
    'Môi trường system test cô lập, khởi tạo tự động bởi Playwright (05_Development/e2e):',
    '- Backend Spring Boot 4.0.6 / JDK 21 tại http://localhost:8081, DB MySQL riêng "hotel_management_e2e" tạo lại từ database/hotel_management.sql trước mỗi lần chạy (golden dataset, ngày neo theo CURDATE()).',
    '- Frontend React + Vite tại http://localhost:5174 (VITE_API_BASE_URL -> :8081).',
    '- Email ở chế độ log (không gửi thật); SePay dùng khóa webhook test, thanh toán được giả lập qua POST /api/webhooks/sepay.',
    '- Trình duyệt Chromium (Playwright 1.56, viewport 1440x900, locale vi-VN, múi giờ Asia/Ho_Chi_Minh); tài nguyên ngoài (Google Maps, QR SePay, OpenWeather) bị chặn.',
    'Lệnh chạy: cd 05_Development/e2e && npm test && npm run export:xlsx',
  ].join('\n'),
};

/* ------------------------------ Đọc kết quả ------------------------------ */
function collectTests(report) {
  const out = [];
  const walk = (suite, file) => {
    for (const spec of suite.specs || []) {
      const t = spec.tests[0];
      const r = t.results[t.results.length - 1] || {};
      out.push({
        file: path.basename(spec.file || file || ''),
        line: spec.line,
        title: spec.title,
        status: t.status === 'expected' ? 'Passed' : t.status === 'skipped' ? 'N/A' : 'Failed',
        duration: r.duration || 0,
        startTime: r.startTime ? new Date(r.startTime) : new Date(),
        error: r.error ? String(r.error.message || '').replace(/\u001b\[[0-9;]*m/g, '').split('\n').find((l) => l.trim()) : null,
        steps: (r.steps || []).map((s) => ({ title: s.title, error: !!s.error })).filter((s) => /^[0-9A-Z]+\.\s/.test(s.title)),
        annotations: (t.annotations || []).map((a) => `${a.type}: ${a.description}`),
      });
    }
    for (const child of suite.suites || []) walk(child, suite.file || file);
  };
  for (const s of report.suites) walk(s, s.file);
  return out;
}

/** "1. Thao tác -> Kết quả" | "1. Thao tác: Kết quả" -> {marker, action, expected} */
function splitStep(title) {
  const m = title.match(/^([0-9A-Z]+)\.\s+(.*)$/s);
  const [marker, body] = [m[1], m[2]];
  const arrow = body.lastIndexOf(' -> ');
  const colon = body.lastIndexOf(': ');
  const cut = Math.max(arrow, colon);
  if (cut < 0) return { marker, action: body, expected: body };
  return { marker, action: body.slice(0, cut).trim(), expected: body.slice(cut + (cut === arrow ? 4 : 2)).trim() };
}

function toCaseRow(test, sheetMeta) {
  const id = test.title.split(' ')[0];
  const extra = CASES[id] || {};
  const parts = test.steps.map((s) => splitStep(s.title));
  const lettered = parts.length && /^[A-Z]$/.test(parts[0].marker);
  const procedure = extra.procedure || parts.map((p) => `${p.marker}. ${p.action}`).join('\n');
  const expected = extra.expected || parts.map((p) => `${lettered ? p.marker + ':' : 'Bước ' + p.marker + ':'} ${p.expected}`).join('\n');
  const noteParts = [`Tự động: ${test.file}:${test.line} (${(test.duration / 1000).toFixed(1)}s)`, ...test.annotations];
  if (test.status === 'Failed') {
    const failedStep = test.steps.find((s) => s.error);
    noteParts.push(`LỖI${failedStep ? ` tại bước "${failedStep.title.slice(0, 80)}"` : ''}: ${test.error || 'xem reports/html'}`);
  }
  return {
    id,
    description: test.title.slice(id.length).trim(),
    procedure,
    expected,
    precondition: extra.precondition || 'Như điều kiện chung của sheet.',
    result: test.status,
    date: test.startTime,
    note: noteParts.join('\n'),
    sheet: sheetMeta.sheet,
  };
}

/* ------------------------------ Ghi workbook ------------------------------ */
const cloneStyle = (cell) => JSON.parse(JSON.stringify(cell.style || {}));
const lines = (text, width) => String(text || '').split('\n').reduce((n, l) => n + Math.max(1, Math.ceil(l.length / Math.max(8, width * 1.15))), 0);

async function build() {
  const report = JSON.parse(fs.readFileSync(RESULTS, 'utf8'));
  const tests = collectTests(report);
  const runDate = tests.length ? tests[0].startTime : new Date();

  const wb = new ExcelJS.Workbook();
  await wb.xlsx.readFile(TEMPLATE);
  wb.creator = PROJECT.creator;
  wb.calcProperties = { ...(wb.calcProperties || {}), fullCalcOnLoad: true };

  // --- Cover
  const cover = wb.getWorksheet('Cover');
  cover.getCell('B4').value = PROJECT.name;
  cover.getCell('B5').value = PROJECT.code;
  cover.getCell('F4').value = PROJECT.creator;
  cover.getCell('F5').value = runDate.toLocaleDateString('en-GB', { timeZone: 'Asia/Ho_Chi_Minh' });
  cover.getCell('B6').value = { formula: 'B5&"_"&"System Test Report"&"_"&"v1.0"', result: `${PROJECT.code}_System Test Report_v1.0` };
  const changeRows = [[cover.getCell('F5').value, '1.0', 'Doc', 'A', 'Tạo báo cáo System Test (Playwright) — Round 1 cho 6 luồng nghiệp vụ M1–M6', '05_Development/e2e']];
  for (let r = 11; r <= 13; r++) {
    const row = changeRows[r - 11];
    ['A', 'B', 'C', 'D', 'E', 'F'].forEach((c, i) => { cover.getCell(`${c}${r}`).value = row ? row[i] : null; });
  }

  // --- Feature sheets: đổi tên 6 sheet chức năng đầu của mẫu, xóa phần còn lại
  const templateFeature = wb.worksheets.slice(3);
  templateFeature.slice(SHEETS.length).forEach((ws) => wb.removeWorksheet(ws.id));
  const sheetStats = [];
  SHEETS.forEach((meta, i) => {
    const ws = templateFeature[i];
    ws.name = meta.sheet;
    const rows = tests.filter((t) => t.file === meta.spec).map((t) => toCaseRow(t, meta));
    ws.getCell('B2').value = meta.feature;
    ws.getCell('B3').value = meta.requirement;
    ws.getCell('B4').value = { formula: 'COUNTA(A11:A300)', result: rows.length };
    const labels = ['Passed', 'Failed', 'Pending', 'N/A'];
    [6, 7, 8].forEach((r, round) => {
      const col = ['F', 'I', 'L'][round];
      ['B', 'C', 'D', 'E'].forEach((c, k) => {
        const result = round === 0 ? rows.filter((x) => x.result === labels[k]).length : 0;
        ws.getCell(`${c}${r}`).value = { formula: `COUNTIF($${col}11:$${col}300,${c}$5)`, result };
      });
    });

    const styles = {};
    for (let c = 1; c <= 15; c++) styles[c] = cloneStyle(ws.getRow(11).getCell(c));
    const dateStyle = { ...styles[7], numFmt: 'dd/mm/yyyy' };
    for (let r = 11; r <= 300; r++) {
      const row = ws.getRow(r);
      for (let c = 1; c <= 15; c++) { const cell = row.getCell(c); cell.value = null; if (r > 10 + rows.length) cell.style = {}; }
    }
    rows.forEach((tc, k) => {
      const row = ws.getRow(11 + k);
      const values = [tc.id, tc.description, tc.procedure, tc.expected, tc.precondition, tc.result, tc.date, PROJECT.tester, null, null, null, null, null, null, tc.note];
      values.forEach((v, c) => {
        const cell = row.getCell(c + 1);
        cell.style = c === 6 ? dateStyle : JSON.parse(JSON.stringify(styles[c + 1]));
        cell.value = v;
        cell.alignment = { ...(cell.alignment || {}), wrapText: true, vertical: 'top' };
      });
      const widths = [2, 3, 4, 5, 15].map((c) => ws.getColumn(c).width || 20);
      row.height = Math.min(409, 15 * Math.max(...[tc.description, tc.procedure, tc.expected, tc.precondition, tc.note].map((t, j) => lines(t, widths[j]))) + 6);
    });
    sheetStats.push({ meta, rows });
  });

  // --- Test Cases (danh mục module)
  const list = wb.getWorksheet('Test Cases');
  list.getCell('D5').value = PROJECT.environment;
  list.getRow(5).height = 120;
  const listStyle = {}; ['B', 'C', 'D', 'E', 'F'].forEach((c) => { listStyle[c] = cloneStyle(list.getCell(`${c}9`)); });
  for (let r = 9; r <= 21; r++) {
    const s = sheetStats[r - 9];
    ['B', 'C', 'D', 'E', 'F'].forEach((c) => {
      const cell = list.getCell(`${c}${r}`);
      if (!s) { cell.value = null; cell.style = {}; return; }
      cell.style = JSON.parse(JSON.stringify(listStyle[c]));
      cell.value = { B: r - 8, C: s.meta.module, D: s.meta.sheet, E: s.meta.description, F: s.meta.precondition }[c];
      cell.alignment = { ...(cell.alignment || {}), wrapText: true, vertical: 'top' };
    });
    if (s) list.getRow(r).height = 15 * Math.max(lines(s.meta.description, 57), lines(s.meta.precondition, 52)) + 8;
  }

  // --- Test Statistics (giữ nguyên vùng C30:D33 mà chart tham chiếu)
  const stat = wb.getWorksheet('Test Statistics');
  stat.getCell('F3').value = PROJECT.creator;
  stat.getCell('F4').value = null;
  stat.getCell('C6').value = `Round 1 chạy tự động bằng Playwright ngày ${cover.getCell('F5').value}; Round 2/3 để trống cho các lần kiểm thử lại.`;
  const statStyle = {}; ['B', 'C', 'D', 'E', 'F', 'G', 'H'].forEach((c) => { statStyle[c] = cloneStyle(stat.getCell(`${c}11`)); });
  const totals = { Passed: 0, Failed: 0, Pending: 0, 'N/A': 0, all: 0 };
  for (let r = 11; r <= 23; r++) {
    const s = sheetStats[r - 11];
    ['B', 'C', 'D', 'E', 'F', 'G', 'H'].forEach((c) => {
      const cell = stat.getCell(`${c}${r}`);
      if (!s) { cell.value = null; cell.style = {}; return; }
      cell.style = JSON.parse(JSON.stringify(statStyle[c]));
      const count = (label) => s.rows.filter((x) => x.result === label).length;
      const ref = `'${s.meta.sheet}'!`;
      cell.value = {
        B: r - 10,
        C: { formula: `${ref}B2`, result: s.meta.feature },
        D: { formula: `${ref}B6`, result: count('Passed') },
        E: { formula: `${ref}C6`, result: count('Failed') },
        F: { formula: `${ref}D6`, result: count('Pending') },
        G: { formula: `${ref}E6`, result: count('N/A') },
        H: { formula: `${ref}B4`, result: s.rows.length },
      }[c];
    });
    if (s) {
      s.rows.forEach((x) => { totals[x.result] += 1; totals.all += 1; });
      stat.getCell(`C${r}`).alignment = { ...(stat.getCell(`C${r}`).alignment || {}), wrapText: true };
    }
  }
  [['D', 'Passed'], ['E', 'Failed'], ['F', 'Pending'], ['G', 'N/A'], ['H', 'all']].forEach(([c, k]) => {
    stat.getCell(`${c}25`).value = { formula: `SUM(${c}11:${c}23)`, result: totals[k] };
  });
  const executed = totals.all - totals['N/A'];
  stat.getCell('E27').value = { formula: '(D25+E25)*100/(H25-G25)', result: executed ? ((totals.Passed + totals.Failed) * 100) / executed : 0 };
  stat.getCell('E28').value = { formula: 'D25*100/(H25-G25)', result: executed ? (totals.Passed * 100) / executed : 0 };
  [['D30', 'D25', 'Passed'], ['D31', 'E25', 'Failed'], ['D32', 'F25', 'Pending'], ['D33', 'G25', 'N/A']].forEach(([cell, f, k]) => {
    stat.getCell(cell).value = { formula: f, result: totals[k] };
  });

  const buffer = await wb.xlsx.writeBuffer();
  const final = await reattachChart(buffer);
  fs.writeFileSync(OUTPUT, final);
  return { totals, sheets: sheetStats.map((s) => `${s.meta.sheet}: ${s.rows.length} TC (${s.rows.filter((x) => x.result === 'Passed').length} passed)`) };
}

/* ------------------- Gắn lại chart "Test Statistics" từ mẫu ------------------- */
async function reattachChart(buffer) {
  const tpl = await JSZip.loadAsync(fs.readFileSync(TEMPLATE));
  const zip = await JSZip.loadAsync(buffer);

  // Tìm file XML của sheet "Test Statistics" trong gói mới
  const wbXml = await zip.file('xl/workbook.xml').async('string');
  const rid = wbXml.match(/<sheet [^>]*name="Test Statistics"[^>]*r:id="([^"]+)"/)[1];
  const wbRels = await zip.file('xl/_rels/workbook.xml.rels').async('string');
  const target = wbRels.match(new RegExp(`<Relationship [^>]*Id="${rid}"[^>]*Target="([^"]+)"`))
    || wbRels.match(new RegExp(`<Relationship [^>]*Target="([^"]+)"[^>]*Id="${rid}"`));
  const sheetPath = 'xl/' + target[1].replace(/^\/?xl\//, '');
  const sheetName = path.posix.basename(sheetPath);
  const relsPath = `xl/worksheets/_rels/${sheetName}.rels`;

  // Chart (bỏ cache số liệu cũ của mẫu -> Excel đọc lại từ ô C30:D33)
  let chartXml = await tpl.file('xl/charts/chart1.xml').async('string');
  chartXml = chartXml.replace(/<c:(str|num)Cache>[\s\S]*?<\/c:\1Cache>/g, '');
  zip.file('xl/charts/chartStats.xml', chartXml);

  const drawingXml = await tpl.file('xl/drawings/drawing3.xml').async('string');
  zip.file('xl/drawings/drawingStats.xml', drawingXml);
  zip.file('xl/drawings/_rels/drawingStats.xml.rels',
    (await tpl.file('xl/drawings/_rels/drawing3.xml.rels').async('string')).replace('../charts/chart1.xml', '../charts/chartStats.xml'));

  let sheetXml = await zip.file(sheetPath).async('string');
  if (/<drawing /.test(sheetXml)) throw new Error('Sheet Test Statistics đã có drawing — cần gộp thủ công');
  const relId = 'rIdChartStats';
  const insertBefore = ['<legacyDrawing', '<legacyDrawingHF', '<picture', '<oleObjects', '<controls', '<webPublishItems', '<tableParts', '<extLst', '</worksheet>']
    .map((tag) => sheetXml.indexOf(tag)).filter((i) => i >= 0).sort((a, b) => a - b)[0];
  sheetXml = sheetXml.slice(0, insertBefore) + `<drawing r:id="${relId}"/>` + sheetXml.slice(insertBefore);
  if (!/xmlns:r=/.test(sheetXml.slice(0, 500))) {
    sheetXml = sheetXml.replace('<worksheet ', '<worksheet xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" ');
  }
  zip.file(sheetPath, sheetXml);

  const rel = `<Relationship Id="${relId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawingStats.xml"/>`;
  const rels = zip.file(relsPath)
    ? (await zip.file(relsPath).async('string')).replace('</Relationships>', `${rel}</Relationships>`)
    : `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>\n<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">${rel}</Relationships>`;
  zip.file(relsPath, rels);

  let ct = await zip.file('[Content_Types].xml').async('string');
  ct = ct.replace('</Types>',
    '<Override PartName="/xl/charts/chartStats.xml" ContentType="application/vnd.openxmlformats-officedocument.drawingml.chart+xml"/>'
    + '<Override PartName="/xl/drawings/drawingStats.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/></Types>');
  zip.file('[Content_Types].xml', ct);

  return zip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });
}

build().then(({ totals, sheets }) => {
  console.log(`[export-xlsx] ${path.relative(REPO, OUTPUT)}`);
  sheets.forEach((s) => console.log('  ' + s));
  console.log(`  Tổng: ${totals.all} TC — Passed ${totals.Passed}, Failed ${totals.Failed}, N/A ${totals['N/A']}`);
}).catch((e) => { console.error(e); process.exit(1); });
