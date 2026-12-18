import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  calculateHaryanaRegFee,
  calculateStampDuty,
  clampSyncTokenTimerSeconds,
  formatCountdownMmSs,
  sanitizeDecimalInput,
} from './calculator.ts';
import * as cheerio from 'cheerio';
import {
  isErrorPageUrl,
  PORTAL_MODULES,
  PORTAL_NAKAL_URL,
  resolvePortalUrl,
} from '../data/catalog.ts';
import { stringsFor } from '../i18n/strings.ts';
import {
  fetchLiveFormPage,
  getOrCreateSession,
  isNakalPriorityUrl,
  isOfficialMenuUrl,
  isPortalErrorPage,
  parseHtmlToPage,
  PortalErrorPageError,
  resyncPortalSession,
  validatePortalUrl,
} from '../server/portalEngine.ts';
import { loadPlotPresets } from './storage.ts';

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

describe('Zero Dummy Data & Catalog Verification', () => {
  it('returns empty plot presets when storage is empty and strips legacy demo preset', () => {
    const store = new Map<string, string>();
    (globalThis as unknown as { window?: unknown }).window = {
      localStorage: {
        getItem: (k: string) => store.get(k) ?? null,
        setItem: (k: string, v: string) => store.set(k, v),
      },
    };
    assert.deepEqual(loadPlotPresets(), []);

    store.set(
      'jamabandi_plot_presets_v1',
      JSON.stringify([
        { id: 'preset_demo_palwal', label: 'Demo', district: 'Palwal' },
        { id: 'preset_user_1', label: 'North Field', village: 'Sector 4', district: 'Karnal' },
      ]),
    );
    const loaded = loadPlotPresets();
    assert.equal(loaded.length, 1);
    assert.equal(loaded[0].id, 'preset_user_1');
    delete (globalThis as unknown as { window?: unknown }).window;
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
    assert.throws(() => validatePortalUrl('http://127.0.0.1/internal'), /Direct IP/i);
    assert.throws(() => validatePortalUrl('https://evil.example.com/phish'), /allowlist/i);

    assert.equal(isOfficialMenuUrl('https://jamabandi.nic.in/DefaultPages/Default.aspx'), true);
    assert.equal(isOfficialMenuUrl('https://halris.haryana.gov.in/'), true);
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
        path: '/',
        expiresAt: 0,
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
        path: '/',
        expiresAt: 0,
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
