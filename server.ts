import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import type { FormSubmitButton, NativePortalPage } from './src/shared/types.ts';
import {
  buildTokenState,
  fetchCaptchaImageAsDataUrl,
  fetchLiveEmbedFrame,
  fetchLiveFormPage,
  fetchLivePortalAsset,
  fetchLivePortalMenu,
  getOrCreateSession,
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

// Live menu discovery from jamabandi.nic.in (no fabricated fallback links)
app.get('/api/portal/menu', async (_req, res) => {
  const result = await fetchLivePortalMenu();
  if (result.reachable && result.links.length > 0) {
    res.json({
      reachable: true,
      links: result.links,
    });
    return;
  }
  res.json({
    reachable: false,
    links: [],
    errorMessage:
      result.errorMessage ||
      'jamabandi.nic.in is currently unreachable from this network. Check your connection or open the official service links below.',
  });
});

// Load an ASP.NET portal page directly from jamabandi.nic.in
app.post('/api/portal/page', async (req, res) => {
  const { url = PORTAL_HOME_URL, sessionId, forceFresh = false } = (req.body || {}) as {
    url?: string;
    sessionId?: string;
    forceFresh?: boolean;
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
    const page = await fetchLiveFormPage(session, safeUrl, { forceFresh: Boolean(forceFresh) });
    res.json({
      reachable: true,
      sessionId: id,
      page,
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
          : 'Unable to reach jamabandi.nic.in from this server network.',
    });
  }
});

// Force hard API resync: abort stale requests, reset cookies & token, and reload canonical URL cleanly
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
    const { page, tokenState } = await resyncPortalSession(session, safeUrl);
    res.json({
      reachable: true,
      sessionId: id,
      page,
      tokenState,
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
      const dataUrl = await fetchCaptchaImageAsDataUrl(session, imageUrl, safeRef);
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

// Embedded web portal frame proxy (strips frame-blocking headers and rewrites portal links/forms)
async function handlePortalFrameRequest(req: express.Request, res: express.Response) {
  const rawUrl = typeof req.query.url === 'string' && req.query.url.trim()
    ? req.query.url.trim()
    : PORTAL_HOME_URL;
  const sessionId = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  const lang = req.query.lang === 'hi' ? 'hi' : 'en';
  const theme = req.query.theme === 'dark' ? 'dark' : 'light';
  const { id, session } = getOrCreateSession(sessionId);

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(rawUrl);
  } catch (err) {
    res.status(400).type('text/plain').send(err instanceof Error ? err.message : 'Invalid portal URL');
    return;
  }

  // Forward extra query parameters from rewritten GET forms to the upstream target URL
  if (req.method === 'GET') {
    const parsedTarget = new URL(safeUrl);
    for (const [k, v] of Object.entries(req.query)) {
      if (k === 'url' || k === 'sessionId' || k === '_r' || k === 'lang' || k === 'theme') continue;
      if (typeof v === 'string') {
        parsedTarget.searchParams.set(k, v);
      }
    }
    safeUrl = validatePortalUrl(parsedTarget.toString());
  }

  let encodedBody: string | undefined;
  if (req.method === 'POST' && req.body && typeof req.body === 'object') {
    const params = new URLSearchParams();
    for (const [k, v] of Object.entries(req.body as Record<string, unknown>)) {
      if (typeof v === 'string') {
        params.append(k, v);
      } else if (Array.isArray(v)) {
        for (const item of v) {
          if (typeof item === 'string') params.append(k, item);
        }
      }
    }
    encodedBody = params.toString();
  }

  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Content-Security-Policy', "frame-ancestors 'self'");

  const extraHeaders: Record<string, string> = {};
  const msAjax = req.get('x-microsoftajax');
  const reqWith = req.get('x-requested-with');
  if (msAjax) extraHeaders['X-MicrosoftAjax'] = msAjax;
  if (reqWith) extraHeaders['X-Requested-With'] = reqWith;

  try {
    const result = await fetchLiveEmbedFrame({
      session,
      sessionId: id,
      targetUrl: safeUrl,
      method: req.method === 'POST' ? 'POST' : 'GET',
      body: encodedBody,
      extraHeaders,
    });
    res.status(200).type(result.contentType).send(result.body);
  } catch (err) {
    const msg =
      err instanceof Error
        ? err.message
        : 'Unable to reach jamabandi.nic.in from this server network.';
    const fallbackHtml = renderFrameUnavailableHtml({
      targetUrl: safeUrl,
      sessionId: id,
      errorMessage: msg,
      lang,
      theme,
    });
    res.status(200).type('text/html; charset=utf-8').send(fallbackHtml);
  }
}

app.get('/api/portal/frame', handlePortalFrameRequest);
app.post(
  '/api/portal/frame',
  express.urlencoded({ extended: false, limit: '2mb', parameterLimit: 5000 }),
  handlePortalFrameRequest,
);

// Embedded portal static asset proxy (CSS, JS, images, fonts, PDFs from allowlisted hosts)
app.get('/api/portal/asset', async (req, res) => {
  const rawUrl = typeof req.query.url === 'string' ? req.query.url.trim() : '';
  const sessionId = typeof req.query.sessionId === 'string' ? req.query.sessionId : undefined;
  if (!rawUrl) {
    res.status(400).end();
    return;
  }

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(rawUrl);
  } catch {
    res.status(400).end();
    return;
  }

  const { session } = getOrCreateSession(sessionId);
  try {
    const asset = await fetchLivePortalAsset(session, safeUrl);
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.status(200).type(asset.contentType).send(asset.buffer);
  } catch {
    res.status(502).end();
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
