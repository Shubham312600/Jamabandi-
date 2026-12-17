import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  calculateHaryanaRegFee,
  calculateStampDuty,
  clampSyncTokenTimerSeconds,
  formatCountdownMmSs,
  sanitizeDecimalInput,
} from './calculator.ts';
import { resolvePortalUrl } from '../data/catalog.ts';
import { stringsFor } from '../i18n/strings.ts';
import { getOrCreateSession, parseHtmlToPage, validatePortalUrl } from '../server/portalEngine.ts';
import { buildSandboxPage } from '../server/portalSandbox.ts';

describe('Haryana Stamp Duty & Calculator Utilities', () => {
  it('sanitizes malformed decimal inputs without dropping leading decimals', () => {
    assert.equal(sanitizeDecimalInput('12.34.56'), '12.3456');
    assert.equal(sanitizeDecimalInput('₹45,000.75'), '45000.75');
    assert.equal(sanitizeDecimalInput('abc'), '');
  });

  it('computes Haryana registration fee slabs accurately', () => {
    assert.equal(calculateHaryanaRegFee(0), 0);
    assert.equal(calculateHaryanaRegFee(50_000), 100);
    assert.equal(calculateHaryanaRegFee(400_000), 1_000);
    assert.equal(calculateHaryanaRegFee(900_000), 5_000);
    assert.equal(calculateHaryanaRegFee(1_800_000), 10_000);
    assert.equal(calculateHaryanaRegFee(2_400_000), 12_500);
    assert.equal(calculateHaryanaRegFee(4_500_000), 25_000);
    assert.equal(calculateHaryanaRegFee(7_500_000), 50_000);
  });

  it('computes stamp duty correctly by locality and buyer category', () => {
    const urbanMale = calculateStampDuty({
      propertyValueInput: '1000000',
      areaInput: '',
      collectorRateInput: '',
      locality: 'urban',
      category: 'male',
    });
    assert.equal(urbanMale.dutyRatePercent, 7);
    assert.equal(urbanMale.stampDuty, 70_000);
    assert.equal(urbanMale.registrationFee, 5_000);
    assert.equal(urbanMale.totalPayable, 75_000);

    const ruralFemale = calculateStampDuty({
      propertyValueInput: '',
      areaInput: '100',
      collectorRateInput: '10000',
      locality: 'rural',
      category: 'female',
    });
    assert.equal(ruralFemale.effectiveValue, 1_000_000);
    assert.equal(ruralFemale.dutyRatePercent, 3);
    assert.equal(ruralFemale.stampDuty, 30_000);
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

describe('Catalog URL Discovery & Bilingual Completeness', () => {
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
  it('allows only official Haryana jamabandi.nic.in hosts', () => {
    assert.equal(
      validatePortalUrl('https://jamabandi.nic.in/land%20records/NakalRecord.aspx'),
      'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    );
    assert.throws(() => validatePortalUrl('http://127.0.0.1:8080/internal'), /allowlist/i);
    assert.throws(() => validatePortalUrl('https://evil.example.com/phish'), /allowlist/i);
  });

  it('parses result tables inside outer layout containers and ASP.NET $ names cleanly', async () => {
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
                    <option value="19" selected>Palwal</option>
                  </select>
                </td>
              </tr>
              <tr>
                <td>
                  <table class="result-grid">
                    <caption>Jamabandi Result</caption>
                    <tr><th>Khewat</th><th>Owner</th></tr>
                    <tr><td>42</td><td>Rajeev Sharma</td></tr>
                  </table>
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
      false,
    );
    assert.equal(parsed.selectFields.length, 1);
    assert.equal(parsed.selectFields[0].label, 'District');
    assert.equal(parsed.selectFields[0].triggersPostBack, true);
    assert.equal(parsed.tables.length, 1);
    assert.equal(parsed.tables[0].rows[0][1], 'Rajeev Sharma');
  });

  it('sandbox validates captcha and regenerates updated code cleanly on mismatch', () => {
    const { session } = getOrCreateSession('sandbox-test-5678');
    const expectedCode = session.sandboxCaptchaCode;
    const mismatchPage = buildSandboxPage('nakal', 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx', session, {
      textValues: { 'ctl00$ContentPlaceHolder1$txtCaptcha': 'WRONG' },
      submitButton: { name: 'btn', value: 'Go', label: 'Go' },
    });
    assert.equal(mismatchPage.tables.length, 0);
    assert.ok(mismatchPage.serverNotice?.includes('Invalid Captcha'));
    assert.notEqual(session.sandboxCaptchaCode, expectedCode);

    const validPage = buildSandboxPage('nakal', 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx', session, {
      textValues: { 'ctl00$ContentPlaceHolder1$txtCaptcha': session.sandboxCaptchaCode },
      submitButton: { name: 'btn', value: 'Go', label: 'Go' },
    });
    assert.ok(validPage.tables.length > 0);
  });
});
