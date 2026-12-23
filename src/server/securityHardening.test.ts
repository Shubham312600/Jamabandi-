import assert from 'node:assert/strict';
import { test } from 'node:test';
import { isPrivateOrReservedIp } from './diagnostics.ts';
import {
  getOrCreateSession,
  INVALID_ACTION_SENTINEL,
  parseHtmlToPage,
  validatePortalUrl,
} from './portalEngine.ts';
import {
  hasUnsafeOrSecretImportKeys,
  isOriginAllowedForCsrf,
  redactUrlForLogs,
} from './securityHeaders.ts';
import {
  buildVaultBackupManifest,
  sanitizeVaultFilename,
  validateVaultBackupManifestJson,
} from '../utils/vault.ts';

test('Part 7: CSRF Origin validator blocks cross-origin and null JSON origins while allowing same-origin and absent origins', () => {
  // Absent Origin (native OkHttp / CLI) allowed
  assert.equal(isOriginAllowedForCsrf(undefined, 'localhost:3000'), true);
  assert.equal(isOriginAllowedForCsrf('', 'localhost:3000'), true);

  // Explicit null origin rejected on JSON routes (frame route is exempted in Express)
  assert.equal(isOriginAllowedForCsrf('null', 'localhost:3000'), false);

  // Same-origin matches Host or first X-Forwarded-Host
  assert.equal(isOriginAllowedForCsrf('http://localhost:3000', 'localhost:3000'), true);
  assert.equal(
    isOriginAllowedForCsrf('https://jamabandi-preview.run.app', '127.0.0.1:8080', 'jamabandi-preview.run.app, proxy.internal'),
    true,
  );

  // Cross-origin, suffix spoofing, and non-HTTP schemes rejected
  assert.equal(isOriginAllowedForCsrf('https://evil.example', 'localhost:3000'), false);
  assert.equal(
    isOriginAllowedForCsrf('https://jamabandi-preview.run.app.evil.example', '127.0.0.1:8080', 'jamabandi-preview.run.app'),
    false,
  );
  assert.equal(isOriginAllowedForCsrf('javascript:alert(1)', 'localhost:3000'), false);
  assert.equal(isOriginAllowedForCsrf('not-a-valid-origin', 'localhost:3000'), false);
  assert.equal(isOriginAllowedForCsrf('https://jamabandi.nic.in', undefined), false);
});

test('Part 7: SSRF IP guard blocks loopback, private, link-local, metadata, multicast, and mapped IPv6 addresses', () => {
  const blocked = [
    '127.0.0.1',
    '127.255.255.254',
    '0.0.0.0',
    '10.0.0.1',
    '172.16.0.1',
    '172.31.255.254',
    '192.168.1.10',
    '169.254.169.254', // Cloud metadata endpoint
    '100.64.0.1', // CGNAT
    '224.0.0.1',
    '::1',
    '::',
    'fe80::1',
    'fc00::1',
    'fd12:3456::1',
    '::ffff:127.0.0.1',
    '::ffff:169.254.169.254',
    'not-an-ip',
  ];
  for (const ip of blocked) {
    assert.equal(isPrivateOrReservedIp(ip), true, `Expected IP to be blocked: ${ip}`);
  }

  // Public NIC Haryana IP must remain permitted
  assert.equal(isPrivateOrReservedIp('164.100.137.138'), false);
  assert.equal(isPrivateOrReservedIp('2401:4900::1'), false);
});

test('Part 7: URL allowlist rejects hostname suffix spoofing, HTTP downgrade, credentials, and direct IPs', () => {
  const maliciousUrls = [
    'http://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    'https://jamabandi.nic.in.evil.example/',
    'https://fakejamabandi.nic.in/',
    'https://jamabandi.nic.in@evil.example/',
    'https://admin:pass@jamabandi.nic.in/',
    'https://169.254.169.254/latest/meta-data/',
    'https://127.0.0.1/',
    'https://[::1]/',
    'https://jamabandi.nic.in:9090/',
    'file:///etc/passwd',
    'data:text/html,<script>alert(1)</script>',
  ];
  for (const url of maliciousUrls) {
    assert.throws(() => validatePortalUrl(url), `Expected URL rejection: ${url}`);
  }
});

test('Part 7: external ASP.NET form action is neutralized and sessions stay isolated', async () => {
  const sessA = getOrCreateSession('part7_iso_a');
  const sessB = getOrCreateSession('part7_iso_b');
  assert.notEqual(sessA.id, sessB.id);
  assert.notEqual(sessA.sessionToken, sessB.sessionToken);

  // Accessing session A with session B's token must be denied
  const hijackAttempt = getOrCreateSession(sessA.id, sessB.sessionToken);
  assert.equal(hijackAttempt.forbidden, true);

  const html = `
    <html><body>
      <form id="f1" method="post" action="https://attacker.example/harvest">
        <input type="hidden" name="__VIEWSTATE" value="VS123" />
      </form>
    </body></html>
  `;
  const page = await parseHtmlToPage(
    sessA.session,
    html,
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    0,
    false,
  );
  assert.equal(page.formActionUrl, INVALID_ACTION_SENTINEL);
});

test('Part 7: redactUrlForLogs strips sensitive query parameters and fragments', () => {
  const redacted = redactUrlForLogs(
    'https://jamabandi.nic.in/check?sessionId=abc123&token=SECRET&captcha=42AB&village=01449#frag',
  );
  assert.equal(redacted.includes('SECRET'), false);
  assert.equal(redacted.includes('42AB'), false);
  assert.equal(redacted.includes('abc123'), false);
  assert.equal(redacted.includes('#frag'), false);
  assert.equal(redacted.includes('village=01449'), true);
  assert.equal(redactUrlForLogs('not a url'), '[INVALID_URL]');
});

test('Part 7: path traversal filenames and secret/oversized/prototype-pollution backup imports are rejected', () => {
  assert.equal(sanitizeVaultFilename('../../etc/passwd'), 'passwd.pdf');
  assert.equal(sanitizeVaultFilename('..\\..\\secret\\nakal.pdf'), 'nakal.pdf');
  assert.equal(sanitizeVaultFilename('...///...'), 'jamabandi_record.pdf');

  assert.equal(hasUnsafeOrSecretImportKeys({ safe: true, nested: [{ title: 'Nakal' }] }), false);
  assert.equal(hasUnsafeOrSecretImportKeys({ sessionToken: 'abc' }), true);
  assert.equal(hasUnsafeOrSecretImportKeys({ nested: { api_key: 'xyz' } }), true);
  assert.equal(hasUnsafeOrSecretImportKeys(JSON.parse('{"__proto__":{"polluted":true}}')), true);

  const cleanManifest = buildVaultBackupManifest([
    {
      id: 'rec_1',
      title: 'Palwal Nakal',
      recordType: 'NAKAL',
      district: 'Palwal',
      tehsil: 'Palwal',
      village: 'Palwal',
      khewatNumber: '3260',
      khasraNumber: '0//745',
      ownerName: 'Test Owner',
      folder: 'General',
      isFavorite: false,
      tags: ['2021-2022'],
      sourceUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      fileKey: 'palwal_nakal.pdf',
      fileSizeBytes: 12000,
      savedAtMillis: 1700000000000,
      updatedAtMillis: 1700000000000,
      trashedAtMillis: null,
    },
  ]);
  assert.equal(validateVaultBackupManifestJson(JSON.stringify(cleanManifest)).valid, true);

  // Oversized import (> 5 MB) rejected
  const huge = JSON.stringify({ ...cleanManifest, pad: 'x'.repeat(5 * 1024 * 1024 + 100) });
  assert.equal(validateVaultBackupManifestJson(huge).valid, false);

  // Embedded encryption/session key rejected (top-level and nested)
  assert.equal(
    validateVaultBackupManifestJson(JSON.stringify({ ...cleanManifest, encryptionKey: 'abc' })).valid,
    false,
  );
  assert.equal(
    validateVaultBackupManifestJson(
      JSON.stringify({
        ...cleanManifest,
        records: [{ ...cleanManifest.records[0], sessionToken: 'leak' }],
      }),
    ).valid,
    false,
  );

  // Non-HTTPS sourceUrl rejected
  assert.equal(
    validateVaultBackupManifestJson(
      JSON.stringify({
        ...cleanManifest,
        records: [{ ...cleanManifest.records[0], sourceUrl: 'http://jamabandi.nic.in/' }],
      }),
    ).valid,
    false,
  );
});
