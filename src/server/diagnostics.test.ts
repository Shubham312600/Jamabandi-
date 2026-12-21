import assert from 'node:assert/strict';
import { test } from 'node:test';
import { classifyPortalError, isPrivateOrReservedIp } from './diagnostics.ts';
import {
  getOrCreateSession,
  parseHtmlToPage,
  resetSessionTokens,
  validatePortalUrl,
} from './portalEngine.ts';
import { parseImportedOfficialDocument } from '../utils/documentImport.ts';

test('classifyPortalError distinguishes all 16 required error codes', () => {
  assert.equal(
    classifyPortalError(Object.assign(new Error('getaddrinfo ENOTFOUND jamabandi.nic.in'), { code: 'ENOTFOUND' }), 'dns').code,
    'DNS_FAILURE',
  );
  assert.equal(
    classifyPortalError(Object.assign(new Error('connect ECONNREFUSED 164.100.137.138:443'), { code: 'ECONNREFUSED' }), 'tcp').code,
    'TCP_CONNECTION_FAILED',
  );
  assert.equal(
    classifyPortalError(Object.assign(new Error('TCP timeout'), { code: 'ETIMEDOUT' }), 'tcp').code,
    'TCP_CONNECTION_FAILED',
  );
  assert.equal(
    classifyPortalError(Object.assign(new Error('certificate has expired'), { code: 'CERT_HAS_EXPIRED' }), 'tls').code,
    'TLS_HANDSHAKE_FAILED',
  );
  assert.equal(
    classifyPortalError(Object.assign(new Error('read ECONNRESET'), { code: 'ECONNRESET' }), 'https').code,
    'CONNECTION_RESET',
  );
  assert.equal(
    classifyPortalError(Object.assign(new Error('Request timed out'), { code: 'ETIMEDOUT' }), 'https').code,
    'REQUEST_TIMEOUT',
  );
  assert.equal(
    classifyPortalError(new Error('HTTP 403'), 'https', { httpStatus: 403 }).code,
    'HTTP_ACCESS_DENIED',
  );
  assert.equal(
    classifyPortalError(new Error('HTTP 429'), 'https', { httpStatus: 429 }).code,
    'HTTP_RATE_LIMITED',
  );
  assert.equal(
    classifyPortalError(new Error('HTTP 502'), 'https', { httpStatus: 502 }).code,
    'HTTP_SERVER_ERROR',
  );
  assert.equal(
    classifyPortalError(new Error('Detected redirect loop'), 'redirect').code,
    'REDIRECT_REJECTED',
  );
  assert.equal(
    classifyPortalError(new Error('ASP.NET session expired — ViewState missing'), 'content').code,
    'SESSION_EXPIRED',
  );
  assert.equal(
    classifyPortalError(new Error('CAPTCHA required before form submit'), 'content').code,
    'CAPTCHA_REQUIRED',
  );
  assert.equal(
    classifyPortalError(new Error('Invalid CAPTCHA verification code'), 'content').code,
    'CAPTCHA_REJECTED',
  );
  assert.equal(
    classifyPortalError(new Error('Portal is under maintenance'), 'content').code,
    'PORTAL_MAINTENANCE',
  );
  assert.equal(
    classifyPortalError(new Error('Unsupported content-type: application/octet-stream'), 'content', {
      contentType: 'application/octet-stream',
    }).code,
    'UNSUPPORTED_PORTAL_RESPONSE',
  );
  assert.equal(
    classifyPortalError(new Error('Empty response from portal'), 'content').code,
    'INVALID_PORTAL_RESPONSE',
  );
  assert.equal(
    classifyPortalError(Object.assign(new Error('fetch failed'), { code: 'EPROTO_CUSTOM' }), 'https').code,
    'UNKNOWN_NETWORK_ERROR',
  );
});

test('isPrivateOrReservedIp blocks loopback, RFC1918, metadata, ULA, and mapped IPv6 while allowing public IPs', () => {
  assert.equal(isPrivateOrReservedIp('127.0.0.1'), true);
  assert.equal(isPrivateOrReservedIp('10.0.0.5'), true);
  assert.equal(isPrivateOrReservedIp('172.16.10.2'), true);
  assert.equal(isPrivateOrReservedIp('192.168.1.1'), true);
  assert.equal(isPrivateOrReservedIp('169.254.169.254'), true);
  assert.equal(isPrivateOrReservedIp('100.64.0.1'), true);
  assert.equal(isPrivateOrReservedIp('::1'), true);
  assert.equal(isPrivateOrReservedIp('fe80::1'), true);
  assert.equal(isPrivateOrReservedIp('fd12:3456::1'), true);
  assert.equal(isPrivateOrReservedIp('::ffff:127.0.0.1'), true);
  assert.equal(isPrivateOrReservedIp('164.100.137.138'), false);
  assert.equal(isPrivateOrReservedIp('8.8.8.8'), false);
});

test('validatePortalUrl allows official Jamabandi domains and blocks non-government hosts', () => {
  assert.equal(validatePortalUrl('https://jamabandi.nic.in/'), 'https://jamabandi.nic.in/');
  assert.equal(validatePortalUrl('https://www.jamabandi.nic.in/land%20records/NakalRecord.aspx'), 'https://www.jamabandi.nic.in/land%20records/NakalRecord.aspx');
  assert.throws(() => validatePortalUrl('http://127.0.0.1/admin'));
  assert.throws(() => validatePortalUrl('https://evil.example.com/'));
});

test('getOrCreateSession enforces strict per-user ownership and resetSessionTokens clears state', () => {
  const sidA = 'sess_user_alpha_001';
  const sidB = 'sess_user_bravo_002';
  const createdA = getOrCreateSession(sidA);
  const createdB = getOrCreateSession(sidB);
  assert.ok(createdA.sessionToken);
  assert.ok(createdB.sessionToken);
  assert.notEqual(createdA.sessionToken, createdB.sessionToken);

  // Add a cookie to User A's jar and verify User B does not see it and cannot hijack without token
  createdA.session.cookies.push({
    name: 'ASP.NET_SessionId',
    value: 'opaque-session-alpha',
    domain: 'jamabandi.nic.in',
    hostOnly: true,
    path: '/',
    expiresAt: Date.now() + 60_000,
    secure: true,
    httpOnly: true,
  });
  assert.equal(createdB.session.cookies.length, 0);

  const wrongTokenAttempt = getOrCreateSession(sidA, createdB.sessionToken);
  assert.equal(wrongTokenAttempt.forbidden, true);

  const missingTokenAttempt = getOrCreateSession(sidA);
  assert.equal(missingTokenAttempt.forbidden, true);

  const legitimate = getOrCreateSession(sidA, createdA.sessionToken);
  assert.equal(legitimate.forbidden, undefined);

  const afterReset = resetSessionTokens(legitimate.session);
  assert.equal(afterReset.hasActiveSessionCookie, false);
  assert.equal(legitimate.session.cookies.length, 0);
  assert.equal(legitimate.session.sessionStatus, 'reset');
});

test('parseHtmlToPage preserves ASP.NET hidden fields and detects CAPTCHA and error pages', async () => {
  const session = getOrCreateSession('sess_parse_test_001').session;
  const sampleForm = `<!doctype html>
    <html>
      <head><title>Jamabandi Nakal</title></head>
      <body>
        <form id="aspnetForm" method="post" action="NakalRecord.aspx">
          <input type="hidden" name="__VIEWSTATE" value="VS_TEST_123" />
          <input type="hidden" name="__EVENTVALIDATION" value="EV_TEST_456" />
          <input type="hidden" name="__RequestVerificationToken" value="CSRF_TEST_789" />
          <select name="ctl00$ContentPlaceHolder1$ddlDistrict" id="ddlDistrict">
            <option value="0">--Select District--</option>
            <option value="01" selected="selected">Ambala</option>
          </select>
          <input type="text" name="ctl00$ContentPlaceHolder1$txtCaptcha" id="txtCaptcha" placeholder="Enter Captcha" />
          <input type="submit" name="ctl00$ContentPlaceHolder1$btnSubmit" value="Submit" />
        </form>
      </body>
    </html>`;
  const page = await parseHtmlToPage(
    session,
    sampleForm,
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    120,
    false,
  );
  assert.equal(page.hiddenFields.__VIEWSTATE, 'VS_TEST_123');
  assert.equal(page.hiddenFields.__EVENTVALIDATION, 'EV_TEST_456');
  assert.equal(page.hiddenFields.__RequestVerificationToken, 'CSRF_TEST_789');
  assert.equal(page.selectFields.length, 1);
  assert.equal(page.textFields.some((f) => f.isCaptchaField), true);

  const errorHtml = '<html><head><title>Error Page</title></head><body>Session has expired</body></html>';
  await assert.rejects(
    () => parseHtmlToPage(session, errorHtml, 'https://jamabandi.nic.in/ErrorPage.aspx', 50, false),
  );
});

test('parseImportedOfficialDocument safely parses HTML/CSV/TXT and strips scripts without mock data', () => {
  const htmlDoc = parseImportedOfficialDocument({
    fileName: 'nakal.html',
    content: `<html><head><title>Nakal Record</title></head><body>
      <script>window.alert('xss')</script>
      <iframe src="https://evil.example"></iframe>
      <table><caption>Owner Table</caption><tr><th>Khewat</th><th>Owner</th></tr><tr><td>12</td><td>Sample Owner</td></tr></table>
    </body></html>`,
  });
  assert.equal(htmlDoc.fileType, 'html');
  assert.equal(htmlDoc.tables.length, 1);
  assert.deepEqual(htmlDoc.tables[0]?.headers, ['Khewat', 'Owner']);
  assert.equal(htmlDoc.textPreview.includes('alert'), false);

  const csvDoc = parseImportedOfficialDocument({
    fileName: 'records.csv',
    content: 'Khewat,Khasra,Note\n10,25,"East, Road"\n11,26,Clear',
  });
  assert.equal(csvDoc.fileType, 'csv');
  assert.deepEqual(csvDoc.tables[0]?.rows[0], ['10', '25', 'East, Road']);

  const txtDoc = parseImportedOfficialDocument({
    fileName: 'record.txt',
    content: 'Village: Ambala\nKhewat: 14\nKhasra: 22/1',
  });
  assert.equal(txtDoc.fileType, 'txt');
  assert.equal(txtDoc.tables[0]?.rows.length, 3);

  assert.throws(() => parseImportedOfficialDocument({ fileName: 'bad.exe', content: 'MZ' }));
  assert.throws(() => parseImportedOfficialDocument({ fileName: 'empty.txt', content: '   ' }));
  assert.throws(() => parseImportedOfficialDocument({ fileName: 'bin.txt', content: 'a\u0000b' }));
  assert.throws(() =>
    parseImportedOfficialDocument({ fileName: 'huge.txt', content: 'x', sizeBytes: 3 * 1024 * 1024 }),
  );
});
