import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import {
  assertSupportedSessionStoreConfig,
  decryptCookiesEnvelope,
  encryptCookiesEnvelope,
  InMemorySessionStore,
  resolveEncryptionKey,
  SessionOperationLock,
} from './sessionStore.ts';
import { deriveCaptchaState, getOrCreateSession, resetSessionTokens } from './portalEngine.ts';
import { classifyPortalError } from './diagnostics.ts';

describe('Session Store, Encryption, Locking & Truthful CAPTCHA State', () => {
  it('encrypts and decrypts portal cookies using AES-256-GCM and rejects tampering', () => {
    const key = crypto.randomBytes(32);
    const cookies = [
      {
        name: 'ASP.NET_SessionId',
        value: 'secret-value-123',
        domain: 'jamabandi.nic.in',
        hostOnly: true,
        path: '/',
        expiresAt: Date.now() + 60_000,
        secure: true,
        httpOnly: true,
      },
    ];
    const env = encryptCookiesEnvelope(cookies, key);
    assert.equal(env.v, 1);
    assert.ok(!env.ct.includes('secret-value-123'));

    const decrypted = decryptCookiesEnvelope(env, key);
    assert.equal(decrypted.length, 1);
    assert.equal(decrypted[0]?.value, 'secret-value-123');

    const wrongKey = crypto.randomBytes(32);
    assert.throws(() => decryptCookiesEnvelope(env, wrongKey));
  });

  it('evicts expired and oldest entries cleanly in InMemorySessionStore', () => {
    const store = new InMemorySessionStore<{ updatedAt: number }>(2);
    store.set('s1', { updatedAt: 100 });
    store.set('s2', { updatedAt: 200 });
    store.set('s3', { updatedAt: 300 });
    assert.equal(store.size, 2);
    assert.equal(store.get('s1'), undefined);
    assert.equal(store.evictExpired(150, 400), 1); // s2 expires (400-200=200>150)
    assert.equal(store.size, 1);
    assert.ok(store.get('s3'));
  });

  it('serializes concurrent operations on the same session while running distinct sessions in parallel', async () => {
    const lock = new SessionOperationLock();
    const order: string[] = [];

    const p1 = lock.runExclusive('user-a', async () => {
      order.push('a1-start');
      await new Promise((r) => setTimeout(r, 25));
      order.push('a1-end');
    });
    const p2 = lock.runExclusive('user-a', async () => {
      order.push('a2-start');
      order.push('a2-end');
    });
    const p3 = lock.runExclusive('user-b', async () => {
      order.push('b-start');
      await new Promise((r) => setTimeout(r, 5));
      order.push('b-end');
    });

    await Promise.all([p1, p2, p3]);
    assert.ok(order.indexOf('a1-end') < order.indexOf('a2-start'));
    assert.ok(order.indexOf('b-end') < order.indexOf('a1-end'));
    assert.equal(lock.activeKeyCount, 0);
  });

  it('enforces session ownership and never issues fake CAP tokens', () => {
    const created = getOrCreateSession();
    assert.ok(created.sessionToken);
    created.session.cookies.push({
      name: 'ASP.NET_SessionId',
      value: 'live',
      domain: 'jamabandi.nic.in',
      hostOnly: true,
      path: '/',
      expiresAt: Date.now() + 60_000,
      secure: true,
      httpOnly: true,
    });

    const hijackAttempt = getOrCreateSession(created.id);
    assert.equal(hijackAttempt.forbidden, true);

    const wrongToken = getOrCreateSession(created.id, 'wrong-token');
    assert.equal(wrongToken.forbidden, true);

    const legit = getOrCreateSession(created.id, created.sessionToken);
    assert.equal(legit.forbidden, undefined);

    const reset = resetSessionTokens(legit.session);
    assert.equal(reset.captchaState, 'not_requested');
    assert.equal(reset.challengePresent, false);
    assert.equal(reset.hasActiveSessionCookie, false);
  });

  it('derives explicit truthful CaptchaState transitions', () => {
    assert.equal(deriveCaptchaState(null), 'unknown');
    assert.equal(
      deriveCaptchaState(
        {
          captchaImageDataUrl: null,
          captchaImageUrl: null,
          captchaTextPrompt: null,
          textFields: [],
          tables: [],
          serverNotice: null,
        },
        { sessionExpired: true },
      ),
      'expired',
    );
    assert.equal(
      deriveCaptchaState({
        captchaImageDataUrl: null,
        captchaImageUrl: null,
        captchaTextPrompt: null,
        textFields: [{ name: 'txtCap', id: 'txtCap', label: 'Captcha', value: '', placeholder: '', isCaptchaField: true }],
        tables: [],
        serverNotice: 'Invalid CAPTCHA. Please try again.',
      }),
      'rejected',
    );
    assert.equal(
      deriveCaptchaState({
        captchaImageDataUrl: 'data:image/png;base64,AAAA',
        captchaImageUrl: 'https://jamabandi.nic.in/CImage.aspx',
        captchaTextPrompt: null,
        textFields: [],
        tables: [],
        serverNotice: null,
      }),
      'challenge_available',
    );
    assert.equal(
      deriveCaptchaState(
        {
          captchaImageDataUrl: null,
          captchaImageUrl: null,
          captchaTextPrompt: null,
          textFields: [],
          tables: [{ title: 'Nakal', headers: ['Khewat'], rows: [['12']] }],
          serverNotice: null,
        },
        { hadSubmittedCaptcha: true },
      ),
      'accepted',
    );
  });

  it('classifies all 5 newly added standard error codes accurately', () => {
    assert.equal(classifyPortalError(new Error('HTTP 429'), 'https', { httpStatus: 429 }).code, 'HTTP_RATE_LIMITED');
    assert.equal(classifyPortalError(new Error('Redirect loop detected'), 'redirect').code, 'REDIRECT_REJECTED');
    assert.equal(classifyPortalError(new Error('Invalid CAPTCHA. Please try again.'), 'content').code, 'CAPTCHA_REJECTED');
    assert.equal(classifyPortalError(new Error('Portal is under maintenance'), 'content').code, 'PORTAL_MAINTENANCE');
    assert.equal(
      classifyPortalError(Object.assign(new Error('Strange socket failure'), { code: 'EPROTO' }), 'https').code,
      'UNKNOWN_NETWORK_ERROR',
    );
  });

  it('fails closed on invalid SESSION_ENCRYPTION_KEY or unimplemented external store mode', () => {
    assert.throws(() => resolveEncryptionKey('too-short-key'));
    assert.throws(() => resolveEncryptionKey(undefined, true));
    assert.throws(() => resolveEncryptionKey('   ', true));
    const derived = resolveEncryptionKey('a'.repeat(32), true);
    assert.equal(derived.length, 32);

    assert.equal(assertSupportedSessionStoreConfig({}), 'in_memory_single_instance');
    assert.equal(
      assertSupportedSessionStoreConfig({ SESSION_STORE_MODE: 'in_memory' }),
      'in_memory_single_instance',
    );
    assert.throws(() => assertSupportedSessionStoreConfig({ SESSION_STORE_MODE: 'redis' }));
    assert.throws(() =>
      assertSupportedSessionStoreConfig({ REQUIRE_EXTERNAL_SESSION_STORE: 'true' }),
    );
  });
});
