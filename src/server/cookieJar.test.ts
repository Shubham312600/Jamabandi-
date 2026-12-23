import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  applySetCookies,
  buildCookieHeader,
  computeDefaultCookiePath,
  hostsSharePortalSession,
  parseSetCookieHeader,
  pathMatchesCookie,
  splitCombinedSetCookieHeader,
} from './cookieJar.ts';

describe('RFC 6265 Cookie Jar (cookieJar.ts)', () => {
  it('computes default cookie paths and enforces path boundary matching', () => {
    assert.equal(computeDefaultCookiePath('/'), '/');
    assert.equal(computeDefaultCookiePath('/land%20records/NakalRecord.aspx'), '/land%20records');
    assert.equal(computeDefaultCookiePath('/NakalRecord.aspx'), '/');

    assert.equal(pathMatchesCookie('/land/nakal', '/land'), true);
    assert.equal(pathMatchesCookie('/land', '/land'), true);
    assert.equal(pathMatchesCookie('/landing', '/land'), false);
    assert.equal(pathMatchesCookie('/any/path', '/'), true);
  });

  it('splits combined Set-Cookie headers without splitting Expires dates', () => {
    const combined =
      'ASP.NET_SessionId=abc123; path=/; HttpOnly; Expires=Wed, 21 Oct 2026 07:28:00 GMT, Theme=light; Path=/; Max-Age=3600';
    const parts = splitCombinedSetCookieHeader(combined);
    assert.equal(parts.length, 2);
    assert.ok(parts[0]?.includes('Expires=Wed, 21 Oct 2026 07:28:00 GMT'));
    assert.ok(parts[1]?.startsWith('Theme=light'));
  });

  it('respects Domain matching, rejects public suffixes/foreign domains, and allows apex pair only', () => {
    const now = 1_700_000_000_000;
    assert.equal(hostsSharePortalSession('jamabandi.nic.in', 'www.jamabandi.nic.in'), true);
    assert.equal(hostsSharePortalSession('jamabandi.nic.in', 'evil.nic.in'), false);
    assert.equal(hostsSharePortalSession('jamabandi.nic.in', 'sub.jamabandi.nic.in'), false);

    assert.equal(
      parseSetCookieHeader('bad=1; Domain=nic.in; Path=/', 'https://jamabandi.nic.in/', now),
      null,
    );
    assert.equal(
      parseSetCookieHeader('bad=1; Domain=example.com; Path=/', 'https://jamabandi.nic.in/', now),
      null,
    );

    const valid = parseSetCookieHeader(
      'ASP.NET_SessionId=sess1; Path=/; Secure; HttpOnly; SameSite=Lax',
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      now,
    );
    assert.ok(valid);
    assert.equal(valid.cookie.secure, true);
    assert.equal(valid.cookie.httpOnly, true);
    assert.equal(valid.cookie.sameSite, 'Lax');
    assert.equal(valid.deleted, false);
  });

  it('handles Max-Age precedence, expiry, replacement, deletion, and Secure enforcement', () => {
    const now = 1_700_000_000_000;
    const h1 = new Headers();
    h1.append('set-cookie', 'ASP.NET_SessionId=v1; Path=/; Secure; Max-Age=300');
    h1.append('set-cookie', 'Legacy=old; Path=/; Expires=Thu, 01 Jan 1970 00:00:00 GMT');

    let jar = applySetCookies([], 'https://jamabandi.nic.in/', h1, now);
    assert.equal(jar.length, 1);
    assert.equal(jar[0]?.value, 'v1');

    // Secure cookie must not be sent over plain HTTP
    assert.equal(buildCookieHeader(jar, 'http://jamabandi.nic.in/', now).header, '');
    // Must be sent over HTTPS to both apex and www
    assert.equal(
      buildCookieHeader(jar, 'https://www.jamabandi.nic.in/', now).header,
      'ASP.NET_SessionId=v1',
    );
    // Must NOT leak to unrelated subdomain or foreign host
    assert.equal(buildCookieHeader(jar, 'https://other.jamabandi.nic.in/', now).header, '');
    assert.equal(buildCookieHeader(jar, 'https://evil.example.com/', now).header, '');

    // Replacement
    const h2 = new Headers();
    h2.append('set-cookie', 'ASP.NET_SessionId=v2; Path=/; Secure; Max-Age=300');
    jar = applySetCookies(jar, 'https://jamabandi.nic.in/', h2, now + 1000);
    assert.equal(jar.length, 1);
    assert.equal(jar[0]?.value, 'v2');

    // Max-Age=0 deletes even when Expires is in the future
    const h3 = new Headers();
    h3.append(
      'set-cookie',
      'ASP.NET_SessionId=gone; Path=/; Expires=Wed, 21 Oct 2099 07:28:00 GMT; Max-Age=0',
    );
    jar = applySetCookies(jar, 'https://jamabandi.nic.in/', h3, now + 2000);
    assert.equal(jar.length, 0);
  });

  it('drops expired cookies automatically when building request headers', () => {
    const now = 1_700_000_000_000;
    const h = new Headers();
    h.append('set-cookie', 'ShortLived=abc; Path=/; Max-Age=5');
    const jar = applySetCookies([], 'https://jamabandi.nic.in/', h, now);
    assert.equal(buildCookieHeader(jar, 'https://jamabandi.nic.in/', now + 1000).header, 'ShortLived=abc');
    const afterExpiry = buildCookieHeader(jar, 'https://jamabandi.nic.in/', now + 6000);
    assert.equal(afterExpiry.header, '');
    assert.equal(afterExpiry.activeCookies.length, 0);
  });

  it('enforces case-sensitive path matching and isolates sibling portal subdomains', () => {
    const now = 1_700_000_000_000;
    assert.equal(pathMatchesCookie('/Portal/Nakal', '/portal'), false);
    assert.equal(pathMatchesCookie('/portal/Nakal', '/portal'), true);
    assert.equal(pathMatchesCookie('/Land%20Records/NakalRecord.aspx', '/land%20records'), false);

    const h = new Headers();
    h.append('set-cookie', 'SubSess=haris1; Path=/; Secure; HttpOnly');
    const jar = applySetCookies([], 'https://haris.jamabandi.nic.in/', h, now);

    assert.equal(
      buildCookieHeader(jar, 'https://haris.jamabandi.nic.in/', now).header,
      'SubSess=haris1',
    );
    assert.equal(buildCookieHeader(jar, 'https://halris.jamabandi.nic.in/', now).header, '');
    assert.equal(buildCookieHeader(jar, 'https://jamabandi.nic.in/', now).header, '');
    assert.equal(buildCookieHeader(jar, 'https://www.jamabandi.nic.in/', now).header, '');
  });
});
