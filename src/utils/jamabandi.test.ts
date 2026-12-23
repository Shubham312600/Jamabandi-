import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import * as cheerio from 'cheerio';
import {
  calculateHaryanaRegFee,
  calculateStampDuty,
  clampSyncTokenTimerSeconds,
  formatCountdownMmSs,
  sanitizeDecimalInput,
} from './calculator.ts';
import {
  isErrorPageUrl,
  PORTAL_MODULES,
  PORTAL_NAKAL_URL,
  resolvePortalUrl,
} from '../data/catalog.ts';
import { stringsFor } from '../i18n/strings.ts';
import {
  cookieHeaderForUrl,
  escapeHtml,
  fetchLiveEmbedFrame,
  fetchLiveFormPage,
  fetchLivePortalAsset,
  getOrCreateSession,
  hostsSharePortalSession,
  isDynamicPortalAssetUrl,
  isNakalPriorityUrl,
  isOfficialMenuUrl,
  isPortalErrorPage,
  parseHtmlToPage,
  PortalErrorPageError,
  renderFrameUnavailableHtml,
  resyncPortalSession,
  rewriteHtmlForEmbed,
  submitLivePostBack,
  validatePortalUrl,
} from '../server/portalEngine.ts';
import {
  DEFAULT_PREFERENCES,
  loadPlotPresets,
  loadPreferences,
  savePreferences,
} from './storage.ts';

describe('Haryana Stamp Duty & Calculator Utilities', () => {
  it('sanitizes malformed decimal inputs without dropping leading decimals', () => {
    assert.equal(sanitizeDecimalInput('12.34.56'), '12.3456');
    assert.equal(sanitizeDecimalInput('₹45,000.75'), '45000.75');
    assert.equal(sanitizeDecimalInput('abc'), '');
  });

  it('computes statutory Haryana registration fee slabs up to ₹50,000 cap', () => {
    assert.equal(calculateHaryanaRegFee(0), 0);
    assert.equal(calculateHaryanaRegFee(50_000), 100);
    assert.equal(calculateHaryanaRegFee(500_000), 1_000);
    assert.equal(calculateHaryanaRegFee(1_000_000), 5_000);
    assert.equal(calculateHaryanaRegFee(2_000_000), 10_000);
    assert.equal(calculateHaryanaRegFee(2_500_000), 12_500);
    assert.equal(calculateHaryanaRegFee(3_000_000), 15_000);
    assert.equal(calculateHaryanaRegFee(4_000_000), 20_000);
    assert.equal(calculateHaryanaRegFee(5_000_000), 25_000);
    assert.equal(calculateHaryanaRegFee(6_000_000), 30_000);
    assert.equal(calculateHaryanaRegFee(6_500_000), 35_000);
    assert.equal(calculateHaryanaRegFee(8_000_000), 40_000);
    assert.equal(calculateHaryanaRegFee(9_000_000), 45_000);
    assert.equal(calculateHaryanaRegFee(9_500_000), 50_000);
  });

  it('uses max of consideration value and collector value by locality and buyer category', () => {
    const urbanMale = calculateStampDuty({
      propertyValueInput: '1000000',
      areaInput: '50',
      collectorRateInput: '10000',
      locality: 'urban',
      category: 'male',
    });
    assert.equal(urbanMale.effectiveValue, 1_000_000);
    assert.equal(urbanMale.dutyRatePercent, 7);
    assert.equal(urbanMale.stampDuty, 70_000);
    assert.equal(urbanMale.registrationFee, 5_000);
    assert.equal(urbanMale.totalPayable, 75_000);

    const higherCollector = calculateStampDuty({
      propertyValueInput: '800000',
      areaInput: '100',
      collectorRateInput: '10000',
      locality: 'rural',
      category: 'female',
    });
    assert.equal(higherCollector.effectiveValue, 1_000_000);
    assert.equal(higherCollector.dutyRatePercent, 3);
    assert.equal(higherCollector.stampDuty, 30_000);
    assert.equal(higherCollector.registrationFee, 5_000);
  });
});

describe('Sync Token Refresh Timer Calculations', () => {
  it('clamps off and custom timer seconds within 0 or 10..3600', () => {
    assert.equal(clampSyncTokenTimerSeconds(0), 0);
    assert.equal(clampSyncTokenTimerSeconds(-5), 0);
    assert.equal(clampSyncTokenTimerSeconds(4), 10);
    assert.equal(clampSyncTokenTimerSeconds(45), 45);
    assert.equal(clampSyncTokenTimerSeconds(9999), 3600);
  });

  it('formats countdowns cleanly as mm:ss', () => {
    assert.equal(formatCountdownMmSs(0), '00:00');
    assert.equal(formatCountdownMmSs(65), '01:05');
    assert.equal(formatCountdownMmSs(120), '02:00');
  });
});

describe('Preferences Storage, Strings & Catalog Verification', () => {
  it('loads default preferences, clamps persisted values, and saves safely', () => {
    const store = new Map<string, string>();
    (globalThis as unknown as { window?: unknown }).window = {
      localStorage: {
        getItem: (k: string) => store.get(k) ?? null,
        setItem: (k: string, v: string) => store.set(k, v),
      },
    };
    try {
      assert.deepEqual(loadPreferences(), DEFAULT_PREFERENCES);

      savePreferences({
        ...DEFAULT_PREFERENCES,
        language: 'hi',
        theme: 'dark',
        desktopViewport: false,
        syncTokenTimerSeconds: 45,
      });
      const loaded = loadPreferences();
      assert.equal(loaded.language, 'hi');
      assert.equal(loaded.theme, 'dark');
      assert.equal(loaded.desktopViewport, false);
      assert.equal(loaded.syncTokenTimerSeconds, 45);

      store.set(
        'jamabandi_preferences_v1',
        JSON.stringify({
          language: 'fr',
          theme: 'unknown',
          syncTokenTimerSeconds: 99999,
        }),
      );
      const clamped = loadPreferences();
      assert.equal(clamped.language, 'en');
      assert.equal(clamped.theme, 'light');
      assert.equal(clamped.desktopViewport, true);
      assert.equal(clamped.syncTokenTimerSeconds, 3600);
    } finally {
      delete (globalThis as unknown as { window?: unknown }).window;
    }
  });

  it('resolves NAKAL URL without accidentally matching Nakal Verification', () => {
    const resolved = resolvePortalUrl('nakal', [
      { title: 'Nakal Verification', url: 'https://jamabandi.nic.in/land%20records/NakalVerification' },
      { title: 'Jamabandi Nakal for Checking', url: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx' },
    ]);
    assert.equal(resolved, 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx');
  });

  it('maintains parity between English and Hindi glossary and guide steps', () => {
    const en = stringsFor('en');
    const hi = stringsFor('hi');
    assert.equal(en.glossaryTerms.length, hi.glossaryTerms.length);
    assert.equal(en.howToSteps.length, hi.howToSteps.length);
    assert.ok(en.syncTokenTimerTitle.length > 0 && hi.syncTokenTimerTitle.length > 0);
    assert.ok(en.settingsResetDefaults.length > 0 && hi.settingsResetDefaults.length > 0);
  });
});

describe('Portal Security & ASP.NET HTML Parser', () => {
  it('enforces strict official host, port, credential, and IP SSRF guards', () => {
    assert.equal(
      validatePortalUrl('https://jamabandi.nic.in/land%20records/NakalRecord.aspx'),
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    );
    assert.throws(() => validatePortalUrl('https://user:pass@jamabandi.nic.in/'), /credentials/i);
    assert.throws(() => validatePortalUrl('https://jamabandi.nic.in:8443/'), /ports/i);
    assert.throws(() => validatePortalUrl('https://127.0.0.1/internal'), /Direct IP/i);
    assert.throws(() => validatePortalUrl('http://jamabandi.nic.in/'), /HTTPS/i);
    assert.throws(() => validatePortalUrl('https://evil.example.com/phish'), /allowlist/i);

    assert.equal(isOfficialMenuUrl('https://jamabandi.nic.in/DefaultPages/Default.aspx'), true);
    assert.equal(isOfficialMenuUrl('https://halris.jamabandi.nic.in/'), true);
    assert.equal(isOfficialMenuUrl('https://halris.haryana.gov.in/'), false);
    assert.equal(isOfficialMenuUrl('https://jamabandi.nic.in.evil.com/'), false);
    assert.equal(isOfficialMenuUrl('https://evil.com/?q=nic.in'), false);
  });

  it('parses ASP.NET form controls, proximity captcha, refresh controls, action links, and result tables', async () => {
    const { session } = getOrCreateSession('test-session-1234');
    const html = `
      <html>
        <head><title>Nakal Record</title></head>
        <body>
          <form id="form1" action="NakalRecord.aspx" method="post">
            <input type="hidden" name="__VIEWSTATE" value="abc123" />
            <table class="layout-wrapper">
              <tr>
                <td>
                  <label for="ctl00_ContentPlaceHolder1_ddlDistrict">District</label>
                  <select id="ctl00_ContentPlaceHolder1_ddlDistrict" name="ctl00$ContentPlaceHolder1$ddlDistrict" onchange="__doPostBack('ctl00$ContentPlaceHolder1$ddlDistrict','')">
                    <option value="01" selected>Ambala</option>
                  </select>
                </td>
              </tr>
              <tr>
                <td>
                  <div class="cap-box">
                    <img id="imgSecurity" src="data:image/png;base64,AAAA" />
                    <input type="text" id="txtCap" name="ctl00$ContentPlaceHolder1$txtCaptcha" />
                    <a href="javascript:__doPostBack('ctl00$ContentPlaceHolder1$lnkRefreshCap','')">Refresh Captcha</a>
                  </div>
                  <a href="javascript:__doPostBack('ctl00$ContentPlaceHolder1$lnkSearch','')">View Nakal</a>
                </td>
              </tr>
              <tr>
                <td>
                  <h3>Owner Parcel Summary</h3>
                  <table class="result-grid">
                    <tr><th>Khewat</th><th>Khasra</th></tr>
                    <tr><td>10</td><td>14//2</td></tr>
                  </table>
                  <a href="/reports/NakalCopy.pdf">Download Official Nakal PDF</a>
                </td>
              </tr>
            </table>
          </form>
        </body>
      </html>
    `;
    const parsed = await parseHtmlToPage(
      session,
      html,
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      25,
      true,
    );
    assert.equal(parsed.selectFields.length, 1);
    assert.equal(parsed.selectFields[0].label, 'District');
    assert.equal(parsed.selectFields[0].triggersPostBack, true);
    assert.equal(parsed.captchaRefreshTarget, 'ctl00$ContentPlaceHolder1$lnkRefreshCap');
    assert.equal(parsed.captchaImageDataUrl, 'data:image/png;base64,AAAA');
    assert.equal(parsed.submitButtons[0]?.label, 'View Nakal');
    assert.equal(parsed.submitButtons[0]?.isPostBackLink, true);
    assert.equal(parsed.tables.length, 1);
    assert.equal(parsed.tables[0].title, 'Owner Parcel Summary');
    assert.equal(parsed.tables[0].rows[0][1], '14//2');
    assert.equal(parsed.actionLinks.length, 1);
    assert.equal(parsed.actionLinks[0].url, 'https://jamabandi.nic.in/reports/NakalCopy.pdf');
  });

  it('gives Jamabandi Nakal highest priority and filters out ErrorPage URLs', () => {
    assert.equal(PORTAL_MODULES[0].id, 'nakal');
    assert.equal(PORTAL_MODULES[0].isHighestPriority, true);
    assert.equal(isNakalPriorityUrl(PORTAL_NAKAL_URL), true);
    assert.equal(
      isNakalPriorityUrl('https://jamabandi.nic.in/land%20records/NakalVerification'),
      false,
    );

    assert.equal(isErrorPageUrl('https://jamabandi.nic.in/ErrorPage.aspx'), true);
    assert.equal(isErrorPageUrl('https://jamabandi.nic.in/land%20records/NakalRecord.aspx'), false);

    const resolved = resolvePortalUrl('nakal', [
      { title: 'Jamabandi Nakal for Checking', url: 'https://jamabandi.nic.in/ErrorPage.aspx' },
    ]);
    assert.equal(resolved, PORTAL_NAKAL_URL);
  });

  it('rejects ASP.NET Error Page HTML and serves warm Nakal cache on fast path', async () => {
    const errorHtml = `
      <html>
        <head><title>Error Page</title></head>
        <body><div>An unexpected error occurred on jamabandi.nic.in.</div></body>
      </html>
    `;
    const $err = cheerio.load(errorHtml);
    assert.equal(isPortalErrorPage($err, 'https://jamabandi.nic.in/ErrorPage.aspx'), true);
    assert.equal(isPortalErrorPage($err, PORTAL_NAKAL_URL), true);

    const { session } = getOrCreateSession('test-priority-nakal-session');
    await assert.rejects(
      () => parseHtmlToPage(session, errorHtml, PORTAL_NAKAL_URL, 10, false),
      (err: unknown) => err instanceof PortalErrorPageError,
    );

    const warmPage = await parseHtmlToPage(
      session,
      '<html><head><title>Jamabandi Nakal</title></head><body><form><select name="ddlDist"><option value="01">Ambala</option></select></form></body></html>',
      PORTAL_NAKAL_URL,
      12,
      false,
    );
    session.cookies = [
      {
        name: 'ASP.NET_SessionId',
        value: 'warm123',
        domain: 'jamabandi.nic.in',
        hostOnly: true,
        path: '/',
        expiresAt: Date.now() + 60_000,
        secure: true,
        httpOnly: true,
      },
    ];
    session.warmNakalPage = { fetchedAt: Date.now(), page: warmPage };

    const servedFromWarm = await fetchLiveFormPage(session, PORTAL_NAKAL_URL);
    assert.equal(servedFromWarm.pageTitle, 'Jamabandi Nakal');
    assert.equal(servedFromWarm.selectFields[0].name, 'ddlDist');
    assert.equal(session.warmNakalPage, null);

    // Calling resyncPortalSession resets cookies even if target fetch fails afterward
    session.cookies = [
      {
        name: 'ASP.NET_SessionId',
        value: 'stale999',
        domain: 'jamabandi.nic.in',
        hostOnly: true,
        path: '/',
        expiresAt: Date.now() + 60_000,
        secure: true,
        httpOnly: true,
      },
    ];
    const originalFetch = globalThis.fetch;
    globalThis.fetch = async () => new Response(errorHtml, { status: 200 });
    try {
      await assert.rejects(
        () => resyncPortalSession(session, 'https://jamabandi.nic.in/ErrorPage.aspx'),
        (err: unknown) => err instanceof PortalErrorPageError,
      );
      assert.equal(session.cookies.length, 0);
    } finally {
      globalThis.fetch = originalFetch;
    }
  });
});

describe('Embedded Portal Frame Rewriter & Safety', () => {
  it('rewrites allowlisted links, POST/GET forms, assets, and inline CSS urls cleanly', () => {
    const html = `
      <html>
        <head>
          <meta http-equiv="X-Frame-Options" content="SAMEORIGIN" />
          <base href="https://jamabandi.nic.in/" />
          <link rel="stylesheet" href="/css/site.css" />
          <style>.hero { background: url('/images/bg.png'); }</style>
        </head>
        <body>
          <form id="postForm" method="post" action="NakalRecord.aspx">
            <img src="/images/cap.png" />
            <a href="/land%20records/MutationStatus" target="_top">Mutations</a>
            <a href="https://external.example.org/help">External</a>
          </form>
          <form id="getForm" method="get" action="/search">
            <input type="text" name="q" value="ambala" />
          </form>
        </body>
      </html>
    `;
    const rewritten = rewriteHtmlForEmbed(
      html,
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      'sess-abc-123',
    );
    const $ = cheerio.load(rewritten);
    assert.equal($('meta[http-equiv="X-Frame-Options"]').length, 0);
    assert.equal($('base').length, 0);
    assert.equal(
      $('link[rel="stylesheet"]').attr('href'),
      '/api/portal/asset?sessionId=sess-abc-123&url=https%3A%2F%2Fjamabandi.nic.in%2Fcss%2Fsite.css',
    );
    assert.equal(
      $('style').html()?.includes(
        '/api/portal/asset?sessionId=sess-abc-123&url=https%3A%2F%2Fjamabandi.nic.in%2Fimages%2Fbg.png',
      ),
      true,
    );
    assert.equal(
      $('img').attr('src'),
      '/api/portal/asset?sessionId=sess-abc-123&url=https%3A%2F%2Fjamabandi.nic.in%2Fimages%2Fcap.png',
    );
    assert.equal(
      $('#postForm').attr('action'),
      '/api/portal/frame?sessionId=sess-abc-123&url=https%3A%2F%2Fjamabandi.nic.in%2Fland%2520records%2FNakalRecord.aspx',
    );
    assert.equal($('#getForm').attr('action'), '/api/portal/frame');
    assert.equal($('#getForm input[name="sessionId"]').attr('value'), 'sess-abc-123');
    assert.equal($('#getForm input[name="url"]').attr('value'), 'https://jamabandi.nic.in/search');
    assert.equal(
      $('a').first().attr('href'),
      '/api/portal/frame?sessionId=sess-abc-123&url=https%3A%2F%2Fjamabandi.nic.in%2Fland%2520records%2FMutationStatus',
    );
    assert.equal($('a').first().attr('target'), '_self');
    assert.equal($('a').eq(1).attr('href'), 'https://external.example.org/help');
    assert.equal($('a').eq(1).attr('target'), '_blank');
  });

  it('escapes untrusted error text and honors Hindi + dark theme in fallback embed page', () => {
    assert.equal(escapeHtml('<script>alert(1)</script>'), '&lt;script&gt;alert(1)&lt;/script&gt;');
    const html = renderFrameUnavailableHtml({
      targetUrl: 'https://evil.example.com/<script>',
      sessionId: 'sess-12345678',
      errorMessage: '<img src=x onerror=alert(1)>',
      lang: 'hi',
      theme: 'dark',
    });
    assert.equal(html.includes('<img src=x'), false);
    assert.equal(html.includes('&lt;img src=x onerror=alert(1)&gt;'), true);
    assert.equal(html.includes('https://jamabandi.nic.in/'), true);
    assert.equal(html.includes('नए टैब में आधिकारिक साइट खोलें'), true);
    assert.equal(html.includes('#071426'), true);
  });

  it('rewrites input[src], inline styles, and injects XHR/fetch/CAPTCHA runtime shim', () => {
    const html = `
      <html>
        <head><title>Nakal Form</title></head>
        <body>
          <div style="background-image: url('/images/crest.png')"></div>
          <input type="image" src="/images/btn_refresh.png" alt="Refresh" />
        </body>
      </html>
    `;
    const rewritten = rewriteHtmlForEmbed(
      html,
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
      'sess-shim-001',
    );
    const $ = cheerio.load(rewritten);
    assert.equal($('script[data-jamabandi-shim="1"]').length, 1);
    assert.equal(
      $('input[type="image"]').attr('src'),
      '/api/portal/asset?sessionId=sess-shim-001&url=https%3A%2F%2Fjamabandi.nic.in%2Fimages%2Fbtn_refresh.png',
    );
    assert.equal(
      $('div[style]').attr('style')?.includes(
        '/api/portal/asset?sessionId=sess-shim-001&url=https%3A%2F%2Fjamabandi.nic.in%2Fimages%2Fcrest.png',
      ),
      true,
    );
  });
});

describe('Jamabandi Nakal ASP.NET Session & CAPTCHA End-to-End Lookup', () => {
  it('completes Nakal lookup with preserved ASP.NET_SessionId and distinguishes invalid vs valid CAPTCHA', async () => {
    const { id, session } = getOrCreateSession('nakal-e2e-session-01');
    const expectedSessionId = 'ASPNET_PALWAL_7788';
    const expectedCaptcha = '7K9P2';
    const pngStub = Buffer.from(
      'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
      'base64',
    );
    const observedCookieHeaders: string[] = [];

    const buildNakalHtml = (opts: {
      district: string;
      tehsil: string;
      notice?: string;
      showResult?: boolean;
    }) => `
      <html>
        <head><title>Jamabandi Nakal</title></head>
        <body>
          <form id="form1" action="NakalRecord.aspx" method="post">
            <input type="hidden" name="__VIEWSTATE" value="VS_${opts.district}_${opts.tehsil}" />
            <input type="hidden" name="__EVENTVALIDATION" value="EV_001" />
            <select name="ctl00$ContentPlaceHolder1$ddlDistrict" onchange="__doPostBack('ctl00$ContentPlaceHolder1$ddlDistrict','')">
              <option value="-1"${opts.district === '-1' ? ' selected' : ''}>--Select--</option>
              <option value="19"${opts.district === '19' ? ' selected' : ''}>पलवल</option>
            </select>
            <select name="ctl00$ContentPlaceHolder1$ddlTehsil" onchange="__doPostBack('ctl00$ContentPlaceHolder1$ddlTehsil','')">
              <option value="-1"${opts.tehsil === '-1' ? ' selected' : ''}>--Select--</option>
              ${opts.district === '19' ? `<option value="101"${opts.tehsil === '101' ? ' selected' : ''}>पलवल</option>` : ''}
            </select>
            <img id="imgCaptcha" src="/land%20records/CImage.aspx" />
            <input type="text" id="txtCaptcha" name="ctl00$ContentPlaceHolder1$txtCaptcha" value="" />
            <input type="submit" name="ctl00$ContentPlaceHolder1$btnSearch" value="Nakal" />
            ${opts.notice ? `<span id="lblError" style="color:red">${opts.notice}</span>` : ''}
            ${
              opts.showResult
                ? `<table id="gvNakal">
                     <tr><th>Khewat</th><th>Khasra</th><th>Owner</th></tr>
                     <tr><td>42</td><td>18//4</td><td>Ramesh Kumar</td></tr>
                   </table>`
                : ''
            }
          </form>
        </body>
      </html>
    `;

    const originalFetch = globalThis.fetch;
    globalThis.fetch = async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof Request ? input.url : String(input);
      const headers = new Headers(init?.headers);
      const cookie = headers.get('cookie') || '';
      observedCookieHeaders.push(`${init?.method || 'GET'} ${new URL(url).pathname} :: ${cookie}`);

      if (url.includes('CImage.aspx')) {
        assert.ok(cookie.includes(`ASP.NET_SessionId=${expectedSessionId}`));
        return new Response(pngStub, {
          status: 200,
          headers: { 'content-type': 'image/png' },
        });
      }

      if ((init?.method || 'GET').toUpperCase() === 'GET') {
        return new Response(buildNakalHtml({ district: '-1', tehsil: '-1' }), {
          status: 200,
          headers: {
            'content-type': 'text/html; charset=utf-8',
            'set-cookie': `ASP.NET_SessionId=${expectedSessionId}; path=/; HttpOnly`,
          },
        });
      }

      const rawBody = typeof init?.body === 'string' ? init.body : '';
      const params = new URLSearchParams(rawBody);
      const district = params.get('ctl00$ContentPlaceHolder1$ddlDistrict') || '-1';
      const tehsil = params.get('ctl00$ContentPlaceHolder1$ddlTehsil') || '-1';
      const target = params.get('__EVENTTARGET') || '';
      const captchaInput = params.get('ctl00$ContentPlaceHolder1$txtCaptcha') || '';

      if (!cookie.includes(`ASP.NET_SessionId=${expectedSessionId}`)) {
        return new Response(
          buildNakalHtml({ district, tehsil, notice: 'Invalid CAPTCHA. Please try again.' }),
          { status: 200, headers: { 'content-type': 'text/html; charset=utf-8' } },
        );
      }

      if (target) {
        return new Response(buildNakalHtml({ district, tehsil }), {
          status: 200,
          headers: { 'content-type': 'text/html; charset=utf-8' },
        });
      }

      if (captchaInput !== expectedCaptcha) {
        return new Response(
          buildNakalHtml({ district, tehsil, notice: 'Invalid CAPTCHA. Please try again.' }),
          { status: 200, headers: { 'content-type': 'text/html; charset=utf-8' } },
        );
      }

      return new Response(
        buildNakalHtml({ district, tehsil, showResult: true }),
        { status: 200, headers: { 'content-type': 'text/html; charset=utf-8' } },
      );
    };

    try {
      // 1. Initial GET via proxy frame + CAPTCHA asset load share the exact same ASP.NET_SessionId
      const frameRes = await fetchLiveEmbedFrame({
        session,
        sessionId: id,
        targetUrl: PORTAL_NAKAL_URL,
        method: 'GET',
      });
      assert.ok(typeof frameRes.body === 'string' && frameRes.body.includes('/api/portal/asset'));

      const capRes = await fetchLivePortalAsset(
        session,
        'https://jamabandi.nic.in/land%20records/CImage.aspx',
      );
      assert.equal(capRes.contentType, 'image/png');
      assert.ok(capRes.buffer.length > 0);

      // 2. Native ASP.NET form + cascading District -> Tehsil -> Wrong Captcha -> Valid Captcha Nakal search
      const initialPage = await fetchLiveFormPage(session, PORTAL_NAKAL_URL, { forceFresh: true });
      assert.ok(initialPage.captchaImageDataUrl?.startsWith('data:image/png;base64,'));

      const afterDistrict = await submitLivePostBack(session, initialPage, {
        eventTarget: 'ctl00$ContentPlaceHolder1$ddlDistrict',
        eventArgument: '',
        selectValues: { 'ctl00$ContentPlaceHolder1$ddlDistrict': '19' },
        radioValues: {},
        textValues: {},
      });
      assert.equal(afterDistrict.selectFields[1].options.length, 2);

      const wrongCaptchaPage = await submitLivePostBack(session, afterDistrict, {
        eventTarget: '',
        eventArgument: '',
        selectValues: {
          'ctl00$ContentPlaceHolder1$ddlDistrict': '19',
          'ctl00$ContentPlaceHolder1$ddlTehsil': '101',
        },
        radioValues: {},
        textValues: { 'ctl00$ContentPlaceHolder1$txtCaptcha': 'WRONG1' },
        submitButton: afterDistrict.submitButtons[0],
        fetchCaptchaImage: true,
      });
      assert.equal(wrongCaptchaPage.serverNotice, 'Invalid CAPTCHA. Please try again.');
      assert.equal(wrongCaptchaPage.tables.length, 0);

      const nakalResultPage = await submitLivePostBack(session, wrongCaptchaPage, {
        eventTarget: '',
        eventArgument: '',
        selectValues: {
          'ctl00$ContentPlaceHolder1$ddlDistrict': '19',
          'ctl00$ContentPlaceHolder1$ddlTehsil': '101',
        },
        radioValues: {},
        textValues: { 'ctl00$ContentPlaceHolder1$txtCaptcha': expectedCaptcha },
        submitButton: wrongCaptchaPage.submitButtons[0],
        fetchCaptchaImage: false,
      });
      assert.equal(nakalResultPage.serverNotice, null);
      assert.equal(nakalResultPage.tables.length, 1);
      assert.deepEqual(nakalResultPage.tables[0].rows[0], ['42', '18//4', 'Ramesh Kumar']);
      assert.ok(observedCookieHeaders.length >= 6);
    } finally {
      globalThis.fetch = originalFetch;
    }
  });

  it('shares ASP.NET session cookies between jamabandi.nic.in and www.jamabandi.nic.in without leaking to subdomains', () => {
    assert.equal(hostsSharePortalSession('jamabandi.nic.in', 'www.jamabandi.nic.in'), true);
    assert.equal(hostsSharePortalSession('www.jamabandi.nic.in', 'jamabandi.nic.in'), true);
    assert.equal(hostsSharePortalSession('jamabandi.nic.in', 'haris.jamabandi.nic.in'), false);

    const { session } = getOrCreateSession('sess_apex_cookie_test');
    session.cookies = [
      {
        name: 'ASP.NET_SessionId',
        value: 'node-www-sid-1',
        domain: 'www.jamabandi.nic.in',
        hostOnly: true,
        path: '/',
        expiresAt: Date.now() + 60_000,
        secure: true,
        httpOnly: true,
      },
    ];
    assert.equal(
      cookieHeaderForUrl(session, 'https://jamabandi.nic.in/land%20records/CImage.aspx'),
      'ASP.NET_SessionId=node-www-sid-1',
    );
  });

  it('marks CAPTCHA and dynamic ASP.NET endpoints as non-cacheable while keeping static assets cacheable', () => {
    assert.equal(isDynamicPortalAssetUrl('https://jamabandi.nic.in/land%20records/CImage.aspx'), true);
    assert.equal(isDynamicPortalAssetUrl('https://jamabandi.nic.in/Captcha.ashx?id=1'), true);
    assert.equal(isDynamicPortalAssetUrl('https://jamabandi.nic.in/styles/site.css'), false);
    assert.equal(isDynamicPortalAssetUrl('https://jamabandi.nic.in/images/emblem.png'), false);
  });

  it('never replays a user CAPTCHA submission into a fresh session after an error page', async () => {
    const { session } = getOrCreateSession('sess_captcha_no_replay');
    const originalFetch = globalThis.fetch;
    let fetchCount = 0;

    globalThis.fetch = async () => {
      fetchCount += 1;
      return new Response('<html><head><title>Error Page</title></head><body>Session has expired</body></html>', {
        status: 200,
        headers: { 'content-type': 'text/html; charset=utf-8' },
      });
    };

    try {
      await assert.rejects(
        () =>
          submitLivePostBack(
            session,
            {
              currentUrl: PORTAL_NAKAL_URL,
              formActionUrl: PORTAL_NAKAL_URL,
              pageTitle: 'Nakal Record',
              hiddenFields: { __VIEWSTATE: 'vs1' },
              selectFields: [],
              radioGroups: [],
              textFields: [
                {
                  name: 'ctl00$ContentPlaceHolder1$txtCaptcha',
                  id: 'txtCaptcha',
                  label: 'Captcha',
                  value: '',
                  placeholder: '',
                  isCaptchaField: true,
                },
              ],
              submitButtons: [],
              captchaImageDataUrl: null,
              captchaImageUrl: 'https://jamabandi.nic.in/land%20records/CImage.aspx',
              captchaTextPrompt: null,
              captchaRefreshTarget: null,
              captchaRefreshArgument: '',
              captchaState: 'user_input_required',
              captchaChallengeRevision: 1,
              fetchDurationMs: 1,
              cachedDropdownCount: 0,
              tables: [],
              actionLinks: [],
              serverNotice: null,
            },
            {
              eventTarget: '',
              eventArgument: '',
              selectValues: {},
              radioValues: {},
              textValues: { 'ctl00$ContentPlaceHolder1$txtCaptcha': 'AB12CD' },
              fetchCaptchaImage: true,
            },
          ),
        PortalErrorPageError,
      );
      assert.equal(fetchCount, 1);
    } finally {
      globalThis.fetch = originalFetch;
    }
  });

  it('purges legacy dummy presets from localStorage on read', () => {
    const store = new Map<string, string>();
    store.set(
      'jamabandi_plot_presets_v1',
      JSON.stringify([
        { id: 'preset_demo_palwal', label: 'Legacy Demo', village: 'Palwal' },
        { id: 'user_plot_1', label: 'My Field', village: 'Karnal' },
      ]),
    );
    const prevWindow = (globalThis as unknown as { window?: unknown }).window;
    (globalThis as unknown as { window?: unknown }).window = {
      localStorage: {
        getItem: (k: string) => store.get(k) ?? null,
        setItem: (k: string, v: string) => store.set(k, v),
      },
    };
    try {
      const loaded = loadPlotPresets();
      assert.equal(loaded.length, 1);
      assert.equal(loaded[0].id, 'user_plot_1');
      const persisted = JSON.parse(store.get('jamabandi_plot_presets_v1') || '[]') as Array<{ id: string }>;
      assert.equal(persisted.length, 1);
      assert.equal(persisted[0].id, 'user_plot_1');
    } finally {
      (globalThis as unknown as { window?: unknown }).window = prevWindow;
    }
  });
});


