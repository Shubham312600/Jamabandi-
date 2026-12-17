import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import type { FormSubmitButton, PortalSectionId } from './src/shared/types.ts';
import {
  buildTokenState,
  fetchCaptchaImageAsDataUrl,
  fetchLiveFormPage,
  fetchLivePortalMenu,
  generateSandboxCaptchaCode,
  getOrCreateSession,
  nextCaptchaToken,
  PORTAL_HOME_URL,
  recordSessionTokenRefresh,
  resetSessionTokens,
  submitLivePostBack,
  validatePortalUrl,
} from './src/server/portalEngine.ts';
import {
  buildSandboxPage,
  OFFLINE_DISCOVERED_MENU,
  renderSandboxCaptchaSvgDataUrl,
} from './src/server/portalSandbox.ts';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
app.use(express.json({ limit: '1mb' }));

// Simple health endpoint
app.get('/api/health', (_req, res) => {
  res.json({ ok: true, service: 'jamabandi-companion', timestamp: Date.now() });
});

// Live menu discovery from jamabandi.nic.in with graceful fallback
app.get('/api/portal/menu', async (_req, res) => {
  const result = await fetchLivePortalMenu();
  if (result.reachable && result.links.length > 0) {
    res.json({
      reachable: true,
      isSimulated: false,
      links: result.links,
    });
    return;
  }
  res.json({
    reachable: false,
    isSimulated: true,
    links: OFFLINE_DISCOVERED_MENU,
    errorMessage:
      result.errorMessage ||
      'jamabandi.nic.in is unreachable from this server network. Showing verified Haryana portal catalog links.',
  });
});

// Load an ASP.NET portal page (or sandbox fallback if jamabandi.nic.in blocks/times out)
app.post('/api/portal/page', async (req, res) => {
  const { sectionId = 'nakal', url = PORTAL_HOME_URL, sessionId } = req.body as {
    sectionId?: PortalSectionId;
    url?: string;
    sessionId?: string;
  };
  const { id, session } = getOrCreateSession(sessionId);

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(url);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  try {
    const page = await fetchLiveFormPage(session, safeUrl);
    res.json({
      sessionId: id,
      page,
      tokenState: buildTokenState(session),
    });
  } catch {
    const sandboxPage = buildSandboxPage(sectionId, safeUrl, session);
    res.json({
      sessionId: id,
      page: sandboxPage,
      tokenState: buildTokenState(session),
    });
  }
});

// Submit ASP.NET postback (cascading dropdown, radio, captcha refresh, or search submit)
app.post('/api/portal/postback', async (req, res) => {
  const {
    sessionId,
    sectionId = 'nakal',
    page,
    eventTarget = '',
    eventArgument = '',
    selectValues = {},
    radioValues = {},
    textValues = {},
    submitButton = null,
    fetchCaptchaImage = false,
    refreshCaptchaOnly = false,
  } = req.body as {
    sessionId?: string;
    sectionId?: PortalSectionId;
    page?: any;
    eventTarget?: string;
    eventArgument?: string;
    selectValues?: Record<string, string>;
    radioValues?: Record<string, string>;
    textValues?: Record<string, string>;
    submitButton?: FormSubmitButton | null;
    fetchCaptchaImage?: boolean;
    refreshCaptchaOnly?: boolean;
  };

  if (!page || typeof page.currentUrl !== 'string') {
    res.status(400).json({ error: 'Missing page context for postback' });
    return;
  }

  let safeUrl: string;
  try {
    safeUrl = validatePortalUrl(page.currentUrl);
  } catch (err) {
    res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid portal URL' });
    return;
  }

  const { id, session } = getOrCreateSession(sessionId);

  if (page.isSimulated) {
    const updated = buildSandboxPage(sectionId, safeUrl, session, {
      selectValues,
      radioValues,
      textValues,
      submitButton,
      refreshCaptcha: Boolean(refreshCaptchaOnly),
    });
    res.json({
      sessionId: id,
      page: updated,
      tokenState: buildTokenState(session),
    });
    return;
  }

  try {
    const updated = await submitLivePostBack(session, page, {
      eventTarget,
      eventArgument,
      selectValues,
      radioValues,
      textValues,
      submitButton,
      fetchCaptchaImage,
    });
    res.json({
      sessionId: id,
      page: updated,
      tokenState: buildTokenState(session),
    });
  } catch {
    const fallback = buildSandboxPage(sectionId, safeUrl, session, {
      selectValues,
      radioValues,
      textValues,
      submitButton,
      refreshCaptcha: Boolean(refreshCaptchaOnly),
    });
    res.json({
      sessionId: id,
      page: fallback,
      tokenState: buildTokenState(session),
    });
  }
});

// Refresh CAPTCHA image for active session
app.post('/api/portal/captcha', async (req, res) => {
  const { sessionId, imageUrl, refererUrl = PORTAL_HOME_URL, isSimulated = true } = req.body as {
    sessionId?: string;
    imageUrl?: string | null;
    refererUrl?: string;
    isSimulated?: boolean;
  };
  const { id, session } = getOrCreateSession(sessionId);
  const token = nextCaptchaToken();
  const tokenState = recordSessionTokenRefresh(session, token);

  if (!isSimulated && imageUrl) {
    try {
      const safeRef = validatePortalUrl(refererUrl);
      const dataUrl = await fetchCaptchaImageAsDataUrl(session, imageUrl, safeRef);
      if (dataUrl) {
        res.json({ sessionId: id, captchaImageDataUrl: dataUrl, tokenState });
        return;
      }
    } catch {
      // Fall through to sandbox captcha
    }
  }

  session.sandboxCaptchaCode = generateSandboxCaptchaCode();
  res.json({
    sessionId: id,
    captchaImageDataUrl: renderSandboxCaptchaSvgDataUrl(session.sandboxCaptchaCode),
    tokenState,
  });
});

// Reset session & CAPTCHA tokens
app.post('/api/portal/reset-session', (req, res) => {
  const { sessionId } = (req.body || {}) as { sessionId?: string };
  const { id, session } = getOrCreateSession(sessionId);
  const tokenState = resetSessionTokens(session);
  res.json({ sessionId: id, tokenState });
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
