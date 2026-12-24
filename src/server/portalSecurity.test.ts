import assert from 'node:assert/strict';
import { test } from 'node:test';
import { classifyPortalError } from './diagnostics.ts';
import { resolvePortalUrl } from '../data/catalog.ts';
import {
  INVALID_ACTION_SENTINEL,
  UNCERTAIN_POST_MESSAGE,
  UncertainPostOutcomeError,
  fetchCaptchaImageAsDataUrl,
  getOrCreateSession,
  isOfficialMenuUrl,
  parseHtmlToPage,
  rewriteHtmlForEmbed,
  submitLivePostBack,
  upgradeOfficialHttpToHttps,
  validatePortalUrl,
} from './portalEngine.ts';

test('validatePortalUrl and isOfficialMenuUrl enforce HTTPS-only exact host allowlist', () => {
  assert.equal(validatePortalUrl('https://jamabandi.nic.in/'), 'https://jamabandi.nic.in/');
  assert.equal(
    validatePortalUrl('https://WWW.JAMABANDI.NIC.IN./land%20records/NakalRecord.aspx'),
    'https://www.jamabandi.nic.in/land%20records/NakalRecord.aspx',
  );
  assert.equal(validatePortalUrl('https://haris.jamabandi.nic.in:443/'), 'https://haris.jamabandi.nic.in/');
  assert.equal(validatePortalUrl('https://halris.jamabandi.nic.in/'), 'https://halris.jamabandi.nic.in/');

  const rejected = [
    'http://jamabandi.nic.in/',
    'http://www.jamabandi.nic.in/land%20records/NakalRecord.aspx',
    'https://attacker-nic.in/',
    'https://jamabandi.nic.in.attacker.example/',
    'https://attacker.jamabandi.nic.in/',
    'https://other.nic.in/',
    'https://other.haryana.gov.in/',
    'https://jamabandi.nic.in@attacker.example/',
    'https://user:pass@jamabandi.nic.in/',
    'https://jamabandi.nic.in:8443/',
    'https://jamabandi.nic.in:80/',
    'https://164.100.137.138/',
    'https://[::1]/',
    'javascript:alert(1)',
    '',
    'not-a-url',
  ];

  for (const url of rejected) {
    assert.throws(() => validatePortalUrl(url), `Expected validatePortalUrl to reject: ${url}`);
    assert.equal(isOfficialMenuUrl(url), false, `Expected isOfficialMenuUrl to reject: ${url}`);
  }
});

test('parseHtmlToPage marks unsafe form action with sentinel and drops unapproved popup/report links', async () => {
  const session = getOrCreateSession('sess_sec_parse_001').session;
  const html = `
    <html>
      <head><title>Jamabandi Nakal</title></head>
      <body>
        <form id="aspnetForm" method="post" action="https://attacker.example/steal">
          <input type="hidden" name="__VIEWSTATE" value="VS_SECRET" />
          <table>
            <tr><th>Type</th><th>Action</th></tr>
            <tr>
              <td>External</td>
              <td><a href="javascript:void(0)" onclick="window.open('https://attacker.example/nakal','_blank')">Bad</a></td>
            </tr>
            <tr>
              <td>HTTP</td>
              <td><a href="http://jamabandi.nic.in/land%20records/Nakal%20Report.aspx">Insecure</a></td>
            </tr>
            <tr>
              <td>Lookalike</td>
              <td><a href="https://jamabandi.nic.in.attacker.example/land%20records/Nakal.aspx">Fake</a></td>
            </tr>
            <tr>
              <td>Valid</td>
              <td><a href="javascript:void(0)" onclick="window.open('/land records/Nakal Report.aspx?khewat=99','_blank')">Good Nakal</a></td>
            </tr>
          </table>
        </form>
      </body>
    </html>
  `;
  const page = await parseHtmlToPage(
    session,
    html,
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    0,
    false,
  );
  assert.equal(page.formActionUrl, INVALID_ACTION_SENTINEL);
  assert.equal(page.tables.length, 1);
  assert.equal(page.tables[0].rowLinks?.length, 1);
  assert.equal(
    page.tables[0].rowLinks?.[0].url,
    'https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx?khewat=99',
  );
  assert.equal(page.actionLinks.length, 1);
  assert.equal(
    page.actionLinks[0].url,
    'https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx?khewat=99',
  );
});

test('rewriteHtmlForEmbed runtimeShim enforces https protocol and strips trailing dot', () => {
  const rewritten = rewriteHtmlForEmbed(
    '<html><head><title>T</title></head><body><a href="/NakalRecord.aspx">N</a></body></html>',
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    'sess-sec-shim',
  );
  assert.match(rewritten, /u\.protocol!=='https:'/);
  assert.match(rewritten, /replace\(\/\\\.\$\/,''\)/);
});

test('submitLivePostBack blocks unsafe form actions before any fetch and never replays uncertain POSTs', async () => {
  const originalFetch = globalThis.fetch;
  try {
    const baseUrl = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';
    const session = getOrCreateSession('sess_sec_post_001').session;
    session.cookies.push({
      name: 'ASP.NET_SessionId',
      value: 'secret-session',
      domain: 'jamabandi.nic.in',
      hostOnly: true,
      path: '/',
      expiresAt: Date.now() + 60_000,
      secure: true,
      httpOnly: true,
    });

    // 1. Unsafe form action transmits 0 requests
    let calls = 0;
    globalThis.fetch = async () => {
      calls += 1;
      throw new Error('Must not be called');
    };
    const unsafePage = await parseHtmlToPage(
      session,
      '<html><body><form method="post" action="https://attacker.example/hook"><input type="hidden" name="__VIEWSTATE" value="VS1"/></form></body></html>',
      baseUrl,
      0,
      false,
    );
    await assert.rejects(
      () =>
        submitLivePostBack(session, unsafePage, {
          eventTarget: 'btn',
          eventArgument: '',
          selectValues: {},
          radioValues: {},
          textValues: {},
        }),
      /unsafe or external ASP\.NET form action/i,
    );
    assert.equal(calls, 0);

    // 2. Valid form action with HTTP 502 transmits EXACTLY 1 POST (no replay!)
    const validPage = await parseHtmlToPage(
      session,
      '<html><body><form method="post" action="NakalRecord.aspx"><input type="hidden" name="__VIEWSTATE" value="VS1"/></form></body></html>',
      baseUrl,
      0,
      false,
    );
    calls = 0;
    globalThis.fetch = async () => {
      calls += 1;
      return new Response('Bad Gateway', { status: 502 });
    };
    await assert.rejects(
      () =>
        submitLivePostBack(session, validPage, {
          eventTarget: 'btn',
          eventArgument: '',
          selectValues: {},
          radioValues: {},
          textValues: {},
        }),
      (err: unknown) =>
        err instanceof UncertainPostOutcomeError && err.message === UNCERTAIN_POST_MESSAGE,
    );
    assert.equal(calls, 1);
    assert.equal(session.lastErrorCode, 'SUBMISSION_UNCERTAIN');

    // 3. Network reset transmits EXACTLY 1 POST (no replay!)
    calls = 0;
    globalThis.fetch = async () => {
      calls += 1;
      throw Object.assign(new Error('read ECONNRESET'), { code: 'ECONNRESET' });
    };
    await assert.rejects(
      () =>
        submitLivePostBack(session, validPage, {
          eventTarget: 'btn',
          eventArgument: '',
          selectValues: {},
          radioValues: {},
          textValues: {},
        }),
      UncertainPostOutcomeError,
    );
    assert.equal(calls, 1);

    // 4. Error page HTML transmits EXACTLY 1 POST (no replay!)
    calls = 0;
    globalThis.fetch = async () => {
      calls += 1;
      return new Response(
        '<html><head><title>Error Page</title></head><body>Session has expired</body></html>',
        { status: 200, headers: { 'content-type': 'text/html' } },
      );
    };
    await assert.rejects(
      () =>
        submitLivePostBack(session, validPage, {
          eventTarget: 'btn',
          eventArgument: '',
          selectValues: {},
          radioValues: {},
          textValues: {},
        }),
      /session expired/i,
    );
    assert.equal(calls, 1);

    // 5. Cross-origin 307 POST redirect is blocked
    const visited: string[] = [];
    globalThis.fetch = async (input, init) => {
      visited.push(`${init?.method || 'GET'} ${String(input)}`);
      return new Response('', {
        status: 307,
        headers: { location: 'https://www.jamabandi.nic.in/next.aspx' },
      });
    };
    await assert.rejects(
      () =>
        submitLivePostBack(session, validPage, {
          eventTarget: 'btn',
          eventArgument: '',
          selectValues: {},
          radioValues: {},
          textValues: {},
        }),
      /cross-origin POST redirect/i,
    );
    assert.equal(visited.length, 1);

    // 6. Cross-origin 303 converts POST -> GET and strips Origin/Referer
    const seen: Array<{ method: string; headers: Headers }> = [];
    globalThis.fetch = async (_input, init) => {
      const h = new Headers(init?.headers);
      seen.push({ method: String(init?.method || 'GET'), headers: h });
      if (seen.length === 1) {
        return new Response('', {
          status: 303,
          headers: { location: 'https://www.jamabandi.nic.in/result.aspx' },
        });
      }
      return new Response(
        '<html><head><title>Result</title></head><body><form><input type="hidden" name="__VIEWSTATE" value="VS2"/></form></body></html>',
        { status: 200, headers: { 'content-type': 'text/html' } },
      );
    };
    const okPage = await submitLivePostBack(session, validPage, {
      eventTarget: 'btn',
      eventArgument: '',
      selectValues: {},
      radioValues: {},
      textValues: {},
    });
    assert.equal(okPage.hiddenFields.__VIEWSTATE, 'VS2');
    assert.deepEqual(
      seen.map((s) => s.method),
      ['POST', 'GET'],
    );
    assert.equal(seen[1].headers.get('origin'), null);
    assert.equal(seen[1].headers.get('referer'), null);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('classifyPortalError maps UNSAFE_DESTINATION and SUBMISSION_UNCERTAIN as non-retryable', () => {
  const uncertain = classifyPortalError(new UncertainPostOutcomeError(), 'https');
  assert.equal(uncertain.code, 'SUBMISSION_UNCERTAIN');
  assert.equal(uncertain.retryable, false);

  const unsafe = classifyPortalError(new Error('Only HTTPS portal URLs are allowed'), 'redirect');
  assert.equal(unsafe.code, 'UNSAFE_DESTINATION');
  assert.equal(unsafe.retryable, false);
});

test('parseHtmlToPage extracts ASP.NET RadioButtonList search options and group label cleanly', async () => {
  const { session } = getOrCreateSession();
  const url = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';
  const html = `
    <html>
      <head><title>Jamabandi Nakal</title></head>
      <body>
        <form id="aspnetForm" method="post" action="NakalRecord.aspx">
          <input type="hidden" name="__VIEWSTATE" value="VS1" />
          <table>
            <tr>
              <td><span id="lblSearchBy">Search By</span></td>
              <td>
                <table id="ctl00_ContentPlaceHolder1_rblSearchBy">
                  <tr>
                    <td><input id="rbl_0" type="radio" name="ctl00$ContentPlaceHolder1$rblSearchBy" value="owner" checked="checked" onclick="javascript:setTimeout(&quot;__doPostBack('ctl00$ContentPlaceHolder1$rblSearchBy$0','')&quot;, 0)" /><label for="rbl_0">By Owner Name</label></td>
                    <td><input id="rbl_1" type="radio" name="ctl00$ContentPlaceHolder1$rblSearchBy" value="khewat" onclick="__doPostBack(&quot;ctl00$ContentPlaceHolder1$rblSearchBy$1&quot;,&quot;&quot;)" /><label for="rbl_1">By Khewat</label></td>
                    <td><label><input id="rbl_2" type="radio" name="ctl00$ContentPlaceHolder1$rblSearchBy" value="khasra" />By Khasra / Survey No</label></td>
                  </tr>
                </table>
              </td>
            </tr>
          </table>
        </form>
      </body>
    </html>
  `;
  const page = await parseHtmlToPage(session, html, url, 10, false);
  assert.equal(page.radioGroups.length, 1);
  const group = page.radioGroups[0];
  assert.equal(group.label, 'Search By');
  assert.equal(group.selectedValue, 'owner');
  assert.deepEqual(
    group.options.map((o) => o.label),
    ['By Owner Name', 'By Khewat', 'By Khasra / Survey No'],
  );
  assert.equal(group.options[0].triggersPostBack, true);
  assert.equal(group.options[0].postBackTarget, 'ctl00$ContentPlaceHolder1$rblSearchBy$0');
  assert.equal(group.options[1].triggersPostBack, true);
  assert.equal(group.options[1].postBackTarget, 'ctl00$ContentPlaceHolder1$rblSearchBy$1');
});

test('rewriteHtmlForEmbed emits syntactically valid runtimeShim with searchable select overlay', () => {
  const rewritten = rewriteHtmlForEmbed(
    '<html><head><title>Test</title></head><body><select id="ddlKhasra"><option value="1">1//17/2</option></select></body></html>',
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    'test-session-12345',
  );
  const match = /<script data-jamabandi-shim="1">([\s\S]*?)<\/script>/.exec(rewritten);
  assert.ok(match, 'Expected data-jamabandi-shim script tag');
  const scriptBody = match[1];
  // Verify the emitted JS parses cleanly with zero escaped-regex mistakes
  assert.doesNotThrow(() => new Function(scriptBody));
  assert.ok(scriptBody.includes('__jb_sel_overlay'));
  assert.ok(scriptBody.includes('__jbSelectPickerReady'));
  assert.ok(scriptBody.includes('Show more ('));
  assert.ok(!scriptBody.includes('JavascriptInterface'));
});

test('parseHtmlToPage detects live CAPTCHA URLs on jamabandi.nic.in without rejecting "nic" domain', async () => {
  const { session } = getOrCreateSession();
  const url = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';
  const html = `
    <html>
      <body>
        <form method="post" action="NakalRecord.aspx">
          <input type="hidden" name="__VIEWSTATE" value="VS1" />
          <img src="https://jamabandi.nic.in/WebResource.axd?d=abc" alt="" />
          <img src="https://jamabandi.nic.in/images/nic-logo.png" alt="NIC Logo" />
          <div>
            <img src="https://jamabandi.nic.in/images/refresh.png" id="btnRefreshCap" alt="Refresh" />
            <img id="IMG_CAPTCHA_BOX" src="https://jamabandi.nic.in/CaptchaImage.axd?guid=1234" alt="Security" />
            <input type="text" name="ctl00$txtCode" id="txtCode" placeholder="कैप्चा दर्ज करें" />
          </div>
        </form>
      </body>
    </html>
  `;
  const page = await parseHtmlToPage(session, html, url, 10, false);
  assert.equal(page.captchaImageUrl, 'https://jamabandi.nic.in/CaptchaImage.axd?guid=1234');
  assert.ok(page.textFields.some((f) => f.isCaptchaField && f.name === 'ctl00$txtCode'));

  const proxHtml = `
    <html>
      <body>
        <form method="post" action="NakalRecord.aspx">
          <input type="hidden" name="__VIEWSTATE" value="VS2" />
          <div>
            <input type="image" src="https://jamabandi.nic.in/land%20records/ChallengePic?k=9" alt="challenge" />
            <input type="text" name="txtVerify" placeholder="Enter code" />
          </div>
        </form>
      </body>
    </html>
  `;
  const proxPage = await parseHtmlToPage(session, proxHtml, url, 10, false);
  assert.equal(proxPage.captchaImageUrl, 'https://jamabandi.nic.in/land%20records/ChallengePic?k=9');
});

test('resolvePortalUrl ignores unapproved, non-HTTPS, and lookalike discovered menu links', () => {
  const defaultNakal = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';
  const resolved = resolvePortalUrl('nakal', [
    { title: 'Jamabandi Nakal', url: 'http://jamabandi.nic.in/land%20records/NakalRecord.aspx' },
    { title: 'Jamabandi Nakal', url: 'https://jamabandi.nic.in.attacker.example/nakalrecord' },
    { title: 'Jamabandi Nakal', url: 'https://user:pass@jamabandi.nic.in/nakalrecord' },
    { title: 'Jamabandi Nakal', url: 'https://jamabandi.nic.in:8443/nakalrecord' },
  ]);
  assert.equal(resolved, defaultNakal);

  const validOverride = resolvePortalUrl('nakal', [
    { title: 'Jamabandi Nakal', url: 'https://www.jamabandi.nic.in/land%20records/NakalRecordNew.aspx' },
  ]);
  assert.equal(validOverride, 'https://www.jamabandi.nic.in/land%20records/NakalRecordNew.aspx');
});

test('submitLivePostBack strips Content-Type on 303 redirect, rejects binary PDF, and decodes windows-1252 charset', async () => {
  const originalFetch = globalThis.fetch;
  try {
    const baseUrl = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';
    const session = getOrCreateSession('sess_sec_part2_001').session;
    const validPage = await parseHtmlToPage(
      session,
      '<html><body><form method="post" action="NakalRecord.aspx"><input type="hidden" name="__VIEWSTATE" value="VS1"/></form></body></html>',
      baseUrl,
      0,
      false,
    );

    // 1. 303 POST -> GET strips Content-Type / Content-Length and decodes windows-1252
    const seenHeaders: Headers[] = [];
    const win1252Bytes = new Uint8Array(
      Buffer.from('<html><head><title>Nakal \x96 Palwal</title></head><body><form><input type="hidden" name="__VIEWSTATE" value="VS3"/></form></body></html>', 'latin1'),
    );
    globalThis.fetch = async (_input, init) => {
      seenHeaders.push(new Headers(init?.headers));
      if (seenHeaders.length === 1) {
        return new Response('', {
          status: 303,
          headers: { location: 'https://jamabandi.nic.in/land%20records/Result.aspx' },
        });
      }
      return new Response(win1252Bytes, {
        status: 200,
        headers: { 'content-type': 'text/html; charset=windows-1252' },
      });
    };
    const page = await submitLivePostBack(session, validPage, {
      eventTarget: 'btn',
      eventArgument: '',
      selectValues: {},
      radioValues: {},
      textValues: {},
    });
    assert.equal(seenHeaders.length, 2);
    assert.equal(seenHeaders[1].get('content-type'), null);
    assert.equal(seenHeaders[1].get('content-length'), null);
    assert.equal(page.pageTitle, 'Nakal \u2013 Palwal');

    // 2. Binary PDF response from POST is rejected cleanly before cheerio parsing
    globalThis.fetch = async () =>
      new Response(Buffer.from('%PDF-1.4 binary'), {
        status: 200,
        headers: { 'content-type': 'application/pdf' },
      });
    await assert.rejects(
      () =>
        submitLivePostBack(session, validPage, {
          eventTarget: 'btn',
          eventArgument: '',
          selectValues: {},
          radioValues: {},
          textValues: {},
        }),
      /Unexpected content-type/i,
    );
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('fetchCaptchaImageAsDataUrl rejects missing-header HTML bodies and sniffs valid PNG magic bytes', async () => {
  const originalFetch = globalThis.fetch;
  try {
    const session = getOrCreateSession('sess_sec_cap_001').session;
    const capUrl = 'https://jamabandi.nic.in/CaptchaImage.axd?guid=1';
    const refUrl = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';

    // HTML error page with empty Content-Type must be rejected
    globalThis.fetch = async () =>
      new Response('<html><body>Error</body></html>', { status: 200, headers: {} });
    assert.equal(await fetchCaptchaImageAsDataUrl(session, capUrl, refUrl), null);

    // Valid PNG magic bytes with application/octet-stream header should succeed
    const pngBytes = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00, 0x00]);
    globalThis.fetch = async () =>
      new Response(pngBytes, {
        status: 200,
        headers: { 'content-type': 'application/octet-stream' },
      });
    const dataUrl = await fetchCaptchaImageAsDataUrl(session, capUrl, refUrl);
    assert.ok(dataUrl?.startsWith('data:image/png;base64,'));
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('getOrCreateSession enforces per-user session ownership isolation', () => {
  const owner = getOrCreateSession('sess_iso_owner_01');
  assert.ok(owner.sessionToken);
  owner.session.cookies.push({
    name: 'ASP.NET_SessionId',
    value: 'private-cookie',
    domain: 'jamabandi.nic.in',
    hostOnly: true,
    path: '/',
    expiresAt: Date.now() + 60_000,
    secure: true,
    httpOnly: true,
  });

  const wrongToken = getOrCreateSession('sess_iso_owner_01', 'wrong-token-value');
  assert.equal(wrongToken.forbidden, true);

  const missingToken = getOrCreateSession('sess_iso_owner_01');
  assert.equal(missingToken.forbidden, true);

  const validOwner = getOrCreateSession('sess_iso_owner_01', owner.sessionToken);
  assert.equal(validOwner.forbidden, undefined);
  assert.equal(validOwner.session.id, owner.session.id);
});

test('upgradeOfficialHttpToHttps upgrades only allowlisted official hosts while keeping validatePortalUrl strict', () => {
  assert.equal(
    upgradeOfficialHttpToHttps('http://jamabandi.nic.in/CImage.aspx?id=1'),
    'https://jamabandi.nic.in/CImage.aspx?id=1',
  );
  assert.equal(
    upgradeOfficialHttpToHttps('http://www.jamabandi.nic.in:80/CaptchaImage.axd?guid=9'),
    'https://www.jamabandi.nic.in/CaptchaImage.axd?guid=9',
  );
  assert.equal(upgradeOfficialHttpToHttps('http://attacker.example/CImage.aspx'), null);
  assert.equal(upgradeOfficialHttpToHttps('http://jamabandi.nic.in:8080/CImage.aspx'), null);
  assert.equal(upgradeOfficialHttpToHttps('http://user:pass@jamabandi.nic.in/CImage.aspx'), null);
  assert.throws(() => validatePortalUrl('http://jamabandi.nic.in/CImage.aspx?id=1'));
});

test('parseHtmlToPage upgrades official HTTP captcha URLs and keeps explicit captcha images with reload alt text', async () => {
  const { session } = getOrCreateSession('sess_sec_cap_alt_001');
  const url = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';
  const html = `
    <html>
      <body>
        <form method="post" action="NakalRecord.aspx">
          <input type="hidden" name="__VIEWSTATE" value="VS1" />
          <img id="imgCaptcha" src="http://jamabandi.nic.in/CImage.aspx?t=42" alt="Click to reload captcha" />
          <img id="btnRefreshCap" src="https://jamabandi.nic.in/images/refresh.png" alt="Refresh" />
          <input type="text" name="txtCaptcha" placeholder="Enter CAPTCHA" />
        </form>
      </body>
    </html>
  `;
  const page = await parseHtmlToPage(session, html, url, 10, false);
  assert.equal(page.captchaImageUrl, 'https://jamabandi.nic.in/CImage.aspx?t=42');
});

test('rewriteHtmlForEmbed upgrades HTTP official captcha img src and avoids location.origin base URL crash', () => {
  const rewritten = rewriteHtmlForEmbed(
    '<html><head><title>T</title></head><body><img id="imgCap" src="http://jamabandi.nic.in/CImage.aspx?x=1" /></body></html>',
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    'sess-cap-upgrade',
  );
  assert.ok(
    rewritten.includes(
      `/api/portal/asset?sessionId=sess-cap-upgrade&amp;url=${encodeURIComponent('https://jamabandi.nic.in/CImage.aspx?x=1')}`,
    ),
  );
  const match = /<script data-jamabandi-shim="1">([\s\S]*?)<\/script>/.exec(rewritten);
  assert.ok(match, 'Expected runtimeShim script');
  const scriptBody = match[1];
  assert.doesNotThrow(() => new Function(scriptBody));
  assert.ok(!scriptBody.includes('new URL(cur,location.origin)'));
  assert.ok(scriptBody.includes("new URL(cur,'https://proxy.local')"));
  assert.ok(scriptBody.includes('upgradeOfficialHttpImages'));
});

test('fetchCaptchaImageAsDataUrl fails over between jamabandi.nic.in and www.jamabandi.nic.in', async () => {
  const originalFetch = globalThis.fetch;
  try {
    const session = getOrCreateSession('sess_sec_cap_failover_001').session;
    const pngBytes = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00, 0x00]);
    const triedUrls: string[] = [];
    globalThis.fetch = async (input) => {
      const u = String(input);
      triedUrls.push(u);
      if (u.startsWith('https://jamabandi.nic.in/')) {
        return new Response('unavailable', { status: 503 });
      }
      return new Response(pngBytes, {
        status: 200,
        headers: { 'content-type': 'image/png' },
      });
    };
    const dataUrl = await fetchCaptchaImageAsDataUrl(
      session,
      'http://jamabandi.nic.in/CaptchaImage.axd?guid=7',
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    );
    assert.ok(dataUrl?.startsWith('data:image/png;base64,'));
    assert.equal(triedUrls.length, 2);
    assert.ok(triedUrls[0].startsWith('https://jamabandi.nic.in/'));
    assert.ok(triedUrls[1].startsWith('https://www.jamabandi.nic.in/'));
  } finally {
    globalThis.fetch = originalFetch;
  }
});
