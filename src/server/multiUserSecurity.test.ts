import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import { describe, it, beforeEach } from 'node:test';
import {
  clearCertCacheForTest,
  stripUntrustedIdentityFields,
  verifyFirebaseIdToken,
} from './auth.ts';
import { AiQuotaGuard } from './aiQuota.ts';
import {
  continueAiToolTurn,
  resetPendingTurnsForTest,
  runAiChatTurn,
  type InteractionsClientLike,
} from './aiAgent.ts';
import {
  buildTruthfulPortalStatusSnapshot,
  getOrCreateSession,
} from './portalEngine.ts';

function base64UrlEncode(input: string | Buffer): string {
  return Buffer.from(input)
    .toString('base64')
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/g, '');
}

const { privateKey: testPrivateKey, publicKey: testPublicKey } = crypto.generateKeyPairSync('rsa', {
  modulusLength: 2048,
});
const TEST_PUBLIC_PEM = testPublicKey.export({ type: 'spki', format: 'pem' }).toString();
const TEST_PROJECT_ID = 'test-jamabandi-proj';
const TEST_KID = 'test-kid-1';

function signJwt(
  payload: Record<string, unknown>,
  options?: { kid?: string; alg?: string; privateKey?: crypto.KeyObject },
): string {
  const header = {
    alg: options?.alg ?? 'RS256',
    kid: options?.kid ?? TEST_KID,
    typ: 'JWT',
  };
  const encodedHeader = base64UrlEncode(JSON.stringify(header));
  const encodedPayload = base64UrlEncode(JSON.stringify(payload));
  const signingInput = `${encodedHeader}.${encodedPayload}`;
  const signer = crypto.createSign('RSA-SHA256');
  signer.update(signingInput);
  signer.end();
  const sig = signer.sign(options?.privateKey ?? testPrivateKey);
  return `${signingInput}.${base64UrlEncode(sig)}`;
}

function makeValidPayload(uid: string, nowSec: number, overrides?: Record<string, unknown>) {
  return {
    iss: `https://securetoken.google.com/${TEST_PROJECT_ID}`,
    aud: TEST_PROJECT_ID,
    auth_time: nowSec - 60,
    user_id: uid,
    sub: uid,
    iat: nowSec - 30,
    exp: nowSec + 3600,
    email: `${uid}@example.com`,
    email_verified: true,
    ...overrides,
  };
}

describe('verifyFirebaseIdToken (RS256)', () => {
  beforeEach(() => {
    clearCertCacheForTest();
  });

  const baseOpts = (nowMs: number) => ({
    projectId: TEST_PROJECT_ID,
    nowMs: () => nowMs,
    fetchCerts: async () => ({ [TEST_KID]: TEST_PUBLIC_PEM }),
  });

  it('accepts valid RS256 tokens for distinct users Alice and Bob', async () => {
    const nowMs = Date.now();
    const nowSec = Math.floor(nowMs / 1000);
    const aliceToken = signJwt(makeValidPayload('uid_alice', nowSec));
    const bobToken = signJwt(makeValidPayload('uid_bob', nowSec));

    const resA = await verifyFirebaseIdToken(aliceToken, baseOpts(nowMs));
    const resB = await verifyFirebaseIdToken(bobToken, baseOpts(nowMs));

    assert.equal(resA.ok, true);
    assert.equal(resA.user?.uid, 'uid_alice');
    assert.equal(resB.ok, true);
    assert.equal(resB.user?.uid, 'uid_bob');
  });

  it('rejects missing, malformed, expired, not-yet-valid, wrong-iss, wrong-aud, unknown-kid, bad-sig, bad-sub, and revoked tokens', async () => {
    const nowMs = Date.now();
    const nowSec = Math.floor(nowMs / 1000);

    const missing = await verifyFirebaseIdToken('', baseOpts(nowMs));
    assert.equal(missing.ok, false);
    assert.equal(missing.errorCode, 'AUTH_MISSING');

    const malformed = await verifyFirebaseIdToken('not.a.jwt.with.parts', baseOpts(nowMs));
    assert.equal(malformed.ok, false);
    assert.equal(malformed.errorCode, 'AUTH_MALFORMED');

    const wrongAlg = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec), { alg: 'HS256' }),
      baseOpts(nowMs),
    );
    assert.equal(wrongAlg.ok, false);
    assert.equal(wrongAlg.errorCode, 'AUTH_MALFORMED');

    const unknownKid = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec), { kid: 'missing-kid' }),
      baseOpts(nowMs),
    );
    assert.equal(unknownKid.ok, false);
    assert.equal(unknownKid.errorCode, 'AUTH_UNKNOWN_KID');

    const { privateKey: otherKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
    const badSig = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec), { privateKey: otherKey }),
      baseOpts(nowMs),
    );
    assert.equal(badSig.ok, false);
    assert.equal(badSig.errorCode, 'AUTH_INVALID_SIGNATURE');

    const expired = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec, { exp: nowSec - 120 })),
      baseOpts(nowMs),
    );
    assert.equal(expired.ok, false);
    assert.equal(expired.errorCode, 'AUTH_EXPIRED');

    const futureIat = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec, { iat: nowSec + 600 })),
      baseOpts(nowMs),
    );
    assert.equal(futureIat.ok, false);
    assert.equal(futureIat.errorCode, 'AUTH_NOT_YET_VALID');

    const wrongIss = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec, { iss: 'https://evil.example/other' })),
      baseOpts(nowMs),
    );
    assert.equal(wrongIss.ok, false);
    assert.equal(wrongIss.errorCode, 'AUTH_WRONG_ISSUER');

    const wrongAud = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec, { aud: 'other-project' })),
      baseOpts(nowMs),
    );
    assert.equal(wrongAud.ok, false);
    assert.equal(wrongAud.errorCode, 'AUTH_WRONG_AUDIENCE');

    const badSub = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec, { sub: '   ' })),
      baseOpts(nowMs),
    );
    assert.equal(badSub.ok, false);
    assert.equal(badSub.errorCode, 'AUTH_INVALID_SUBJECT');

    const revoked = await verifyFirebaseIdToken(
      signJwt(makeValidPayload('uid_alice', nowSec)),
      {
        ...baseOpts(nowMs),
        isRevoked: async (uid) => uid === 'uid_alice',
      },
    );
    assert.equal(revoked.ok, false);
    assert.equal(revoked.errorCode, 'AUTH_REVOKED');
  });
});

describe('stripUntrustedIdentityFields', () => {
  it('removes client-supplied identity and privilege fields while preserving payload fields', () => {
    const cleaned = stripUntrustedIdentityFields({
      message: 'Hello',
      userId: 'spoofed',
      ownerId: 'spoofed',
      ownerUserId: 'spoofed',
      uid: 'spoofed',
      email: 'admin@example.com',
      role: 'superadmin',
      isAdmin: true,
    });
    assert.deepEqual(cleaned, { message: 'Hello' });
  });
});

describe('AiQuotaGuard multi-user isolation & kill switch', () => {
  it('isolates per-user quotas and concurrency so Alice cannot block Bob, while honoring global limits and kill switch', () => {
    let killSwitch = false;
    const guard = new AiQuotaGuard(() => ({
      perMinutePerIp: 10,
      perDayPerIp: 10,
      perMonthPerUser: 2,
      maxConcurrentPerUser: 1,
      globalDaily: 4,
      maxConcurrent: 4,
      killSwitchEnabled: killSwitch,
    }));
    const now = Date.UTC(2026, 11, 24, 12, 0, 0);

    // Alice holds her 1 allowed concurrent slot
    const a1 = guard.acquire('uid:uid_alice', 1, now);
    assert.equal(a1.allowed, true);
    const aConcurrent = guard.acquire('uid:uid_alice', 1, now);
    assert.equal(aConcurrent.allowed, false);
    assert.equal(aConcurrent.reason, 'USER_CONCURRENCY_LIMIT');

    // Bob is unaffected by Alice's concurrency slot
    const b1 = guard.acquire('uid:uid_bob', 1, now);
    assert.equal(b1.allowed, true);

    // Release Alice once (double release must be idempotent)
    a1.release();
    a1.release();
    assert.equal(guard.getActiveConcurrentForActor('uid:uid_alice'), 0);
    assert.equal(guard.getActiveConcurrentForActor('uid:uid_bob'), 1);

    // Alice uses her 2nd (final) monthly request
    const a2 = guard.acquire('uid:uid_alice', 1, now);
    assert.equal(a2.allowed, true);
    a2.release();

    const a3 = guard.acquire('uid:uid_alice', 1, now);
    assert.equal(a3.allowed, false);
    assert.equal(a3.reason, 'RATE_LIMIT_MONTHLY_USER');

    // Bob can still use his own 2nd request (global count goes 3 -> 4)
    b1.release();
    const b2 = guard.acquire('uid:uid_bob', 1, now);
    assert.equal(b2.allowed, true);
    b2.release();

    // Global daily limit (4) now blocks Carol
    const c1 = guard.acquire('uid:uid_carol', 1, now);
    assert.equal(c1.allowed, false);
    assert.equal(c1.reason, 'GLOBAL_DAILY_BUDGET');

    // Kill switch blocks everyone immediately
    killSwitch = true;
    const blockedByKill = guard.acquire('uid:uid_carol', 1, now);
    assert.equal(blockedByKill.allowed, false);
    assert.equal(blockedByKill.reason, 'KILL_SWITCH_ACTIVE');
  });
});

describe('aiAgent cross-user turn ownership & abort handling', () => {
  beforeEach(() => {
    resetPendingTurnsForTest();
  });

  it('prevents Bob from continuing or deleting Alice pending turnStateToken', async () => {
    let callCount = 0;
    const mockClient: InteractionsClientLike = {
      interactions: {
        create: async () => {
          callCount += 1;
          if (callCount === 1) {
            return {
              output_text: '',
              steps: [
                {
                  type: 'function_call',
                  id: 'call_alice_1',
                  name: 'estimate_stamp_duty',
                  arguments: { locality: 'urban', category: 'female', propertyValue: '5000000' },
                },
              ],
            };
          }
          return {
            output_text: 'Completed Alice turn cleanly.',
            steps: [],
          };
        },
      },
    };

    const aliceTurn = await runAiChatTurn(
      {
        message: 'Stamp duty for 50L urban female',
        ownerUserId: 'uid_alice',
      },
      mockClient,
    );
    assert.equal(aliceTurn.ok, true);
    assert.ok(aliceTurn.turnStateToken);

    // Bob tries to continue Alice's token — must fail with TURN_NOT_FOUND
    const bobAttempt = await continueAiToolTurn(
      {
        turnStateToken: aliceTurn.turnStateToken,
        toolResults: [
          {
            callId: 'call_alice_1',
            name: 'estimate_stamp_duty',
            ok: true,
            summary: 'Estimated',
          },
        ],
        ownerUserId: 'uid_bob',
      },
      mockClient,
    );
    assert.equal(bobAttempt.ok, false);
    assert.equal(bobAttempt.errorCode, 'TURN_NOT_FOUND');

    // Alice can STILL continue her own turn (Bob did not consume/delete it)
    const aliceContinue = await continueAiToolTurn(
      {
        turnStateToken: aliceTurn.turnStateToken,
        toolResults: [
          {
            callId: 'call_alice_1',
            name: 'estimate_stamp_duty',
            ok: true,
            summary: 'Estimated',
          },
        ],
        ownerUserId: 'uid_alice',
      },
      mockClient,
    );
    assert.equal(aliceContinue.ok, true);
    assert.equal(aliceContinue.reply, 'Completed Alice turn cleanly.');
  });

  it('aborts promptly when abortSignal is already aborted', async () => {
    const controller = new AbortController();
    controller.abort();

    const slowClient: InteractionsClientLike = {
      interactions: {
        create: async () =>
          new Promise((resolve) => {
            setTimeout(() => resolve({ output_text: 'late', steps: [] }), 5000);
          }),
      },
    };

    const res = await runAiChatTurn(
      {
        message: 'Hello',
        ownerUserId: 'uid_alice',
        abortSignal: controller.signal,
      },
      slowClient,
    );
    assert.equal(res.ok, false);
  });
});

describe('portalEngine session isolation & truthful status', () => {
  it('blocks Bob and anonymous callers even with Alice exact sessionId and sessionToken', () => {
    const aliceId = `alice_sess_${Date.now()}`;
    const bobId = `bob_sess_${Date.now()}`;

    const aliceCreated = getOrCreateSession(aliceId, undefined, 'uid_alice');
    assert.equal(aliceCreated.forbidden, undefined);
    assert.ok(aliceCreated.sessionToken);
    aliceCreated.session.cookies.push({
      name: 'ASP.NET_SessionId',
      value: 'alice-secret-cookie',
      domain: 'jamabandi.nic.in',
      path: '/',
      hostOnly: true,
      secure: true,
      httpOnly: true,
      sameSite: 'Lax',
      expiresAt: Date.now() + 3600_000,
    });

    const bobAttempt = getOrCreateSession(aliceId, aliceCreated.sessionToken, 'uid_bob');
    assert.equal(bobAttempt.forbidden, true);

    const anonAttempt = getOrCreateSession(aliceId, aliceCreated.sessionToken, null);
    assert.equal(anonAttempt.forbidden, true);

    const bobCreated = getOrCreateSession(bobId, undefined, 'uid_bob');
    assert.equal(bobCreated.forbidden, undefined);
    assert.equal(bobCreated.session.cookies.length, 0);

    const aliceAgain = getOrCreateSession(aliceId, aliceCreated.sessionToken, 'uid_alice');
    assert.equal(aliceAgain.forbidden, undefined);
    assert.equal(aliceAgain.session.cookies[0]?.value, 'alice-secret-cookie');
  });

  it('reports truthful status for unverified, live, and CAPTCHA-required portal sessions', () => {
    const created = getOrCreateSession(`truthful_sess_${Date.now()}`, undefined, 'uid_alice');
    const initial = buildTruthfulPortalStatusSnapshot(created.session);
    assert.equal(initial.implementationStatus, 'implemented');
    assert.equal(initial.networkStatus, 'unknown');
    assert.equal(initial.sessionStatus, 'not_started');
    assert.equal(initial.requiresManualUserAction, false);

    created.session.cookies.push({
      name: 'ASP.NET_SessionId',
      value: 'live-cookie',
      domain: 'jamabandi.nic.in',
      path: '/',
      hostOnly: true,
      secure: true,
      httpOnly: true,
      sameSite: 'Lax',
      expiresAt: Date.now() + 3600_000,
    });
    created.session.lastLiveSuccessAtMillis = Date.now();
    const live = buildTruthfulPortalStatusSnapshot(created.session, { reachable: true });
    assert.equal(live.networkStatus, 'reachable');
    assert.equal(live.sessionStatus, 'active');

    created.session.captchaState = 'challenge_available';
    const captchaReq = buildTruthfulPortalStatusSnapshot(created.session, { reachable: true });
    assert.equal(captchaReq.captchaStatus, 'required');
    assert.equal(captchaReq.requiresManualUserAction, true);
  });
});
