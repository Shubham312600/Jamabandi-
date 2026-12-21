import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import type { FormSubmitButton, NativePortalPage } from './src/shared/types.ts';
import {
  buildTokenState,
  fetchCaptchaImageAsDataUrl,
  fetchLiveEmbedFrame,
  fetchLiveFormPageResilient,
  fetchLivePortalAsset,
  fetchLivePortalMenu,
  getOrCreateSession,
  getPortalResilienceStatus,
  nextCaptchaToken,
  PORTAL_HOME_URL,
  PORTAL_NAKAL_URL,
  recordSessionTokenRefresh,
  renderFrameUnavailableHtml,
  resetSessionTokens,
  resyncPortalSession,
  submitLivePostBack,
  validatePortalUrl,
  warmupNakalForSession,
} from './src/server/portalEngine.ts';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
app.use(express.json({ limit: '1mb' }));

function sanitizeFieldRecord(input: unknown): Record<string, string> {
  if (!input || typeof input !== 'object' || Array.isArray(input)) return {};
  const entries = Object.entries(input as Record<string, unknown>).slice(0, 80);
  const out: Record<string, string> = {};
  for (const [k, v] of entries) {
    if (typeof k === 'string' && typeof v === 'string' && k.length <= 200 && v.length <= 2000) {
      out[k] = v;
    }
  }
  return out;
}

// Simple health endpoint
app.get('/api/health', (_req, res) => {
  res.json({ ok: true, service: 'jamabandi-companion', timestamp: Date.now() });
});

// Traffic resilience & circuit breaker status endpoint
app.get('/api/portal/status', (_req, res) => {
  res.json(getPortalResilienceStatus());
});

// Initialize or retrieve real server session token state + pre-warm highest-priority Jamabandi Nakal
app.get('/api/portal/session', (req, res) => {
  const sessionId = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  const { id, session } = getOrCreateSession(sessionId);
  void warmupNakalForSession(session);
  res.json({
    sessionId: id,
    tokenState: buildTokenState(session),
  });
});

// Live menu discovery from jamabandi.nic.in (with resilient stale-while-error fallback)
app.get('/api/portal/menu', async (_req, res) => {
  const result = await fetchLivePortalMenu();
  if (result.reachable && result.links.length > 0) {
    res.json({
      reachable: true,
      links: result.links,
      resilience: result.resilience,
    });
    return;
  }
  res.json({
    reachable: false,
    links: result.links,
    resilience: result.resilience,
    errorMessage:
      result.errorMessage ||
      'jamabandi.nic.in is currently unreachable from this network. Check your connection or open the official service links below.',
  });
});

// Load an ASP.NET portal page directly from jamabandi.nic.in (with failover, backoff & snapshot cache)
app.post('/api/portal/page', async (req, res) => {
  const {
    url = PORTAL_HOME_URL,
    sessionId,
    forceFresh = false,
    allowStaleCache = true,
  } = (req.body || {}) as {
    url?: string;
    sessionId?: string;
    forceFresh?: boolean;
    allowStaleCache?: boolean;
  };
  const { id, session } = getOrCreateSession(sessionId);

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(typeof url === 'string' ? url : PORTAL_HOME_URL);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  try {
    const result = await fetchLiveFormPageResilient(session, safeUrl, {
      forceFresh: Boolean(forceFresh),
      allowStaleCache: Boolean(allowStaleCache),
    });
    res.json({
      reachable: result.reachable,
      sessionId: id,
      page: result.page,
      tokenState: buildTokenState(session),
      resilience: result.resilience,
      ...(result.errorMessage ? { errorMessage: result.errorMessage } : {}),
    });
  } catch (err) {
    res.json({
      reachable: false,
      sessionId: id,
      page: null,
      tokenState: buildTokenState(session),
      errorMessage:
        err instanceof Error
          ? err.message
          : 'Unable to reach jamabandi.nic.in from this server network.',
    });
  }
});

// Force hard API resync: abort stale requests, reset cookies & token, bypass circuit cooldown cleanly
app.post('/api/portal/resync', async (req, res) => {
  const { url = PORTAL_NAKAL_URL, sessionId } = (req.body || {}) as {
    url?: string;
    sessionId?: string;
  };
  const { id, session } = getOrCreateSession(sessionId);

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(typeof url === 'string' ? url : PORTAL_NAKAL_URL);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  try {
    const { page, tokenState, resilience } = await resyncPortalSession(session, safeUrl);
    res.json({
      reachable: true,
      sessionId: id,
      page,
      tokenState,
      resilience,
    });
  } catch (err) {
    res.json({
      reachable: false,
      sessionId: id,
      page: null,
      tokenState: buildTokenState(session),
      errorMessage:
        err instanceof Error
          ? err.message
          : 'Resync with jamabandi.nic.in failed right now.',
    });
  }
});

// Submit ASP.NET postback (cascading dropdown, radio, captcha refresh, or search submit)
app.post('/api/portal/postback', async (req, res) => {
  const {
    sessionId,
    page,
    eventTarget = '',
    eventArgument = '',
    selectValues,
    radioValues,
    textValues,
    submitButton = null,
    fetchCaptchaImage = false,
    sourceModuleUrl,
  } = (req.body || {}) as {
    sessionId?: string;
    page?: NativePortalPage;
    eventTarget?: string;
    eventArgument?: string;
    selectValues?: unknown;
    radioValues?: unknown;
    textValues?: unknown;
    submitButton?: FormSubmitButton | null;
    fetchCaptchaImage?: boolean;
    sourceModuleUrl?: string;
  };

  if (!page || typeof page !== 'object' || typeof page.currentUrl !== 'string') {
    res.status(400).json({ error: 'Missing page context for postback' });
    return;
  }

  try {
    validatePortalUrl(page.currentUrl);
    if (page.formActionUrl) validatePortalUrl(page.formActionUrl);
    if (sourceModuleUrl) validatePortalUrl(sourceModuleUrl);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  const { id, session } = getOrCreateSession(sessionId);

  try {
    const updated = await submitLivePostBack(session, page, {
      eventTarget: typeof eventTarget === 'string' ? eventTarget.slice(0, 200) : '',
      eventArgument: typeof eventArgument === 'string' ? eventArgument.slice(0, 200) : '',
      selectValues: sanitizeFieldRecord(selectValues),
      radioValues: sanitizeFieldRecord(radioValues),
      textValues: sanitizeFieldRecord(textValues),
      submitButton:
        submitButton && typeof submitButton === 'object' ? submitButton : null,
      fetchCaptchaImage: Boolean(fetchCaptchaImage),
      sourceModuleUrl: typeof sourceModuleUrl === 'string' ? sourceModuleUrl : undefined,
    });
    res.json({
      reachable: true,
      sessionId: id,
      page: updated,
      tokenState: buildTokenState(session),
    });
  } catch (err) {
    res.json({
      reachable: false,
      sessionId: id,
      page: null,
      tokenState: buildTokenState(session),
      errorMessage:
        err instanceof Error
          ? err.message
          : 'jamabandi.nic.in postback failed or timed out.',
    });
  }
});

// Refresh CAPTCHA image for active session
app.post('/api/portal/captcha', async (req, res) => {
  const {
    sessionId,
    imageUrl,
    refererUrl = PORTAL_HOME_URL,
    page,
    selectValues,
    radioValues,
    textValues,
  } = (req.body || {}) as {
    sessionId?: string;
    imageUrl?: string | null;
    refererUrl?: string;
    page?: NativePortalPage;
    selectValues?: unknown;
    radioValues?: unknown;
    textValues?: unknown;
  };

  let safeRef: string;
  try {
    safeRef = validatePortalUrl(typeof refererUrl === 'string' ? refererUrl : PORTAL_HOME_URL);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid referer URL' });
    return;
  }

  const { id, session } = getOrCreateSession(sessionId);

  // If the ASP.NET page exposes a __doPostBack refresh button/link, execute real postback
  if (page && page.captchaRefreshTarget && typeof page.currentUrl === 'string') {
    try {
      validatePortalUrl(page.currentUrl);
      const updated = await submitLivePostBack(session, page, {
        eventTarget: page.captchaRefreshTarget,
        eventArgument: page.captchaRefreshArgument || '',
        selectValues: sanitizeFieldRecord(selectValues),
        radioValues: sanitizeFieldRecord(radioValues),
        textValues: sanitizeFieldRecord(textValues),
        fetchCaptchaImage: true,
      });
      res.json({
        reachable: true,
        sessionId: id,
        captchaImageDataUrl: updated.captchaImageDataUrl,
        page: updated,
        tokenState: buildTokenState(session),
      });
      return;
    } catch (err) {
      const tokenState = recordSessionTokenRefresh(session, nextCaptchaToken());
      res.json({
        reachable: false,
        sessionId: id,
        captchaImageDataUrl: null,
        tokenState,
        errorMessage:
          err instanceof Error ? err.message : 'Unable to refresh live captcha right now.',
      });
      return;
    }
  }

  const token = nextCaptchaToken();
  const tokenState = recordSessionTokenRefresh(session, token);

  if (imageUrl && typeof imageUrl === 'string') {
    try {
      const dataUrl = await fetchCaptchaImageAsDataUrl(session, imageUrl, safeRef, {
        cacheBust: true,
      });
      if (dataUrl) {
        res.json({
          reachable: true,
          sessionId: id,
          captchaImageDataUrl: dataUrl,
          tokenState,
        });
        return;
      }
    } catch {
      // Handled honestly below
    }
  }

  res.json({
    reachable: false,
    sessionId: id,
    captchaImageDataUrl: null,
    tokenState,
    errorMessage: 'Live captcha image is unavailable from jamabandi.nic.in right now.',
  });
});

// Reset session & CAPTCHA tokens
app.post('/api/portal/reset-session', (req, res) => {
  const { sessionId } = (req.body || {}) as { sessionId?: string };
  const { id, session } = getOrCreateSession(sessionId);
  const tokenState = resetSessionTokens(session);
  res.json({ sessionId: id, tokenState });
});

// Embedded proxy frame (GET & ASP.NET POST postbacks) with strict host allowlist and safe fallback HTML
async function handlePortalFrameRequest(
  req: express.Request,
  res: express.Response,
  method: 'GET' | 'POST',
) {
  const queryUrl = typeof req.query.url === 'string' ? req.query.url : PORTAL_HOME_URL;
  const querySid = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  const lang = req.query.lang === 'hi' ? 'hi' : 'en';
  const theme = req.query.theme === 'dark' ? 'dark' : 'light';
  const { id, session } = getOrCreateSession(querySid);

  // Append non-proxy query parameters for HTML GET forms (which strip query strings from action)
  let targetRaw = queryUrl;
  if (method === 'GET') {
    try {
      const targetObj = new URL(queryUrl);
      for (const [key, val] of Object.entries(req.query)) {
        if (key === 'sessionId' || key === 'url' || key === 'lang' || key === 'theme' || key === '_r') {
          continue;
        }
        if (typeof val === 'string') {
          targetObj.searchParams.set(key, val);
        }
      }
      targetRaw = targetObj.toString();
    } catch {
      targetRaw = queryUrl;
    }
  }

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(targetRaw);
  } catch (err) {
    res
      .status(400)
      .set('X-Content-Type-Options', 'nosniff')
      .set('Cache-Control', 'no-store')
      .type('text/html; charset=utf-8')
      .send(
        renderFrameUnavailableHtml({
          targetUrl: PORTAL_HOME_URL,
          sessionId: id,
          errorMessage: err instanceof Error ? err.message : 'Invalid portal URL',
          lang,
          theme,
        }),
      );
    return;
  }

  try {
    const encodedBody =
      method === 'POST' && req.body && typeof req.body === 'object'
        ? new URLSearchParams(
            Object.entries(req.body as Record<string, unknown>).flatMap(([k, v]) =>
              Array.isArray(v)
                ? v.map((item) => [k, String(item)] as [string, string])
                : v !== undefined
                  ? [[k, String(v)] as [string, string]]
                  : [],
            ),
          ).toString()
        : undefined;

    const frame = await fetchLiveEmbedFrame({
      session,
      sessionId: id,
      targetUrl: safeUrl,
      method,
      body: encodedBody,
    });
    res
      .status(200)
      .set('Content-Type', frame.contentType)
      .set('X-Content-Type-Options', 'nosniff')
      .set('Cache-Control', 'no-store')
      .send(frame.body);
  } catch (err) {
    const message =
      err instanceof Error
        ? err.message
        : 'jamabandi.nic.in is currently busy or unreachable from this network.';
    res
      .status(502)
      .set('X-Content-Type-Options', 'nosniff')
      .set('Cache-Control', 'no-store')
      .type('text/html; charset=utf-8')
      .send(
        renderFrameUnavailableHtml({
          targetUrl: safeUrl,
          sessionId: id,
          errorMessage: message,
          lang,
          theme,
        }),
      );
  }
}

app.get('/api/portal/frame', (req, res) => {
  void handlePortalFrameRequest(req, res, 'GET');
});

app.post(
  '/api/portal/frame',
  express.urlencoded({ extended: false, limit: '2mb' }),
  (req, res) => {
    void handlePortalFrameRequest(req, res, 'POST');
  },
);

// Proxied official assets (CSS, JS, CAPTCHA images, fonts, PDFs) with strict allowlist & MIME checks
app.get('/api/portal/asset', async (req, res) => {
  const rawUrl = typeof req.query.url === 'string' ? req.query.url : '';
  const rawReferer = typeof req.query.referer === 'string' ? req.query.referer : undefined;
  const querySid = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  let safeUrl: string;
  let safeReferer: string | undefined;
  try {
    safeUrl = validatePortalUrl(rawUrl);
    if (rawReferer) {
      safeReferer = validatePortalUrl(rawReferer);
    }
  } catch (err) {
    res
      .status(400)
      .set('X-Content-Type-Options', 'nosniff')
      .send(err instanceof Error ? err.message : 'Invalid asset URL');
    return;
  }

  const { session } = getOrCreateSession(querySid);
  try {
    const asset = await fetchLivePortalAsset(session, safeUrl, safeReferer);
    res
      .status(200)
      .set('Content-Type', asset.contentType)
      .set('X-Content-Type-Options', 'nosniff')
      .set(
        'Cache-Control',
        asset.isDynamic
          ? 'no-store, no-cache, must-revalidate'
          : 'private, max-age=300',
      );
    if (asset.isDynamic) {
      res.set('Pragma', 'no-cache').set('Expires', '0');
    }
    res.send(asset.buffer);
  } catch {
    res.status(502).set('X-Content-Type-Options', 'nosniff').send('Asset unavailable');
  }
});

async function startServer() {
  const port = Number(process.env.PORT) || 3000;

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.join(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('/{*path}', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(port, '0.0.0.0', () => {
    console.log(`Jamabandi Companion server listening on http://localhost:${port}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start server:', err);
  process.exit(1);
});
