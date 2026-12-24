# Multi-User Security & Isolation Architecture

This app is a **public multi-user product**. Each user has an independent identity, saved records, Drive space, AI turn state, portal session, and usage quota.

## Core Safeguards

1. **Verified User Identity (`src/server/auth.ts`)**
   - Protected `/api/ai/*` and private `/api/portal/*` JSON routes verify Firebase ID tokens (RS256 against Google's `securetoken@system.gserviceaccount.com` X.509 certificates with cached TTL) using Node's built-in `crypto` module.
   - Any supplied Bearer token is strictly validated — invalid, expired, wrong-project, or malformed tokens are rejected with HTTP `401` and never downgraded to anonymous access.
   - Client-supplied identity fields (`userId`, `ownerId`, `ownerUserId`, `uid`, `email`, `role`, `isAdmin`) are stripped from request bodies before handlers run.
   - The frontend attaches Firebase ID tokens via `getVerifiedAuthHeaders()` (`src/services/googleAuthDrive.ts`) rather than Google Drive OAuth access tokens.

2. **Cross-User Isolation**
   - **AI Tool Turns (`src/server/aiAgent.ts`)**: Pending `turnStateToken` entries store `ownerUserId`. A different user probing or continuing another user's token receives `TURN_NOT_FOUND` without reading, disclosing, or deleting the owner's pending turn.
   - **Portal Sessions (`src/server/portalEngine.ts`)**: Each `SessionRecord` is bound to `ownerUserId` on creation. Even with a leaked `sessionId` and `sessionToken`, another user or anonymous caller is rejected (`forbidden: true` → HTTP `403`).
   - **Browser Account Switching (`src/App.tsx`)**: Signing out or switching Firebase accounts clears local portal state, session tokens, and rotates the browser `sessionId`.
   - **Firestore Security Rules (`firestore.rules`)**: Existing owner-scoped rules remain unchanged.

3. **Per-User AI Quotas & Kill Switch (`src/server/aiQuota.ts`)**
   - Signed-in users are metered under isolated `uid:<firebaseUid>` keys; anonymous beta callers (when `REQUIRE_USER_AUTH` is not `true`) use `ip:<addr>`.
   - Enforces per-minute, per-day, per-month (`AI_MONTHLY_LIMIT_PER_USER`, default `1200`), per-user concurrency (`AI_MAX_CONCURRENT_PER_USER`, default `2`), global concurrency, and global daily spend limits.
   - Setting `AI_KILL_SWITCH=true` immediately pauses AI generation across all callers with HTTP `503`.
   - Client disconnects abort in-flight AI turns via `AbortController`.

4. **Truthful Portal Status & Anonymized Logs**
   - `buildTruthfulPortalStatusSnapshot()` separates `implementationStatus`, `networkStatus`, `sessionStatus`, `captchaStatus`, `lastCheckedAt`, `lastSuccessfulFetchAt`, `lastErrorCode`, `sourceUrl`, and `requiresManualUserAction`. Fresh unverified sessions report `networkStatus: 'unknown'` and `sessionStatus: 'not_started'`.
   - `[ai-audit]` logs hash actor identifiers via `anonymizeActorForLogs()` and never log prompts, tokens, cookies, or CAPTCHA text.

## Configuration (`.env.example`)

| Variable | Purpose |
| --- | --- |
| `FIREBASE_PROJECT_ID` | Expected Firebase project audience/issuer for ID token verification |
| `REQUIRE_USER_AUTH` | Set to `true` to require verified Firebase sign-in on all private API routes |
| `AI_KILL_SWITCH` | Set to `true` to pause AI endpoints immediately |
| `AI_MONTHLY_LIMIT_PER_USER` | Monthly per-user AI request cap (default `1200`) |
| `AI_MAX_CONCURRENT_PER_USER` | Concurrent in-flight AI calls per user (default `2`) |
| `GEMINI_API_KEY` | Server-side only; never committed or exposed to clients |

## Known Limitations & Remaining Work

- **Single-instance session store**: Portal sessions and AI turn states currently live in process memory (`InMemorySessionStore`). Before scaling horizontally across multiple server instances, move session, quota, and turn state storage to a shared encrypted database or Redis instance.
- **Live upstream portal checks**: Live `jamabandi.nic.in` reachability, postback behavior, and CAPTCHA rendering cannot be verified inside offline/sandboxed CI; `docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` remains an unsubmitted draft.
- **Media providers**: Raster image and video generation providers remain unconfigured until server-side keys are intentionally added.
- **Android tests**: Gradle/Compose instrumentation tests must be run in an Android CI environment (not available in this web sandbox).
