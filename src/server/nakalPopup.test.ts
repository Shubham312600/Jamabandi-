import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { test } from 'node:test';
import { getOrCreateSession, parseHtmlToPage, resolveAbsUrl, rewriteHtmlForEmbed } from './portalEngine.ts';

test('resolveAbsUrl encodes unencoded spaces in Jamabandi paths', () => {
  const resolved = resolveAbsUrl(
    'https://jamabandi.nic.in/land records/NakalRecord.aspx',
    '/land records/Nakal Report.aspx?khewat=2895',
  );
  assert.equal(
    resolved,
    'https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx?khewat=2895',
  );
});

test('rewriteHtmlForEmbed wraps window.open to route jamabandi popups through proxy', () => {
  const html = `
    <html>
      <head><title>Nakal</title></head>
      <body>
        <a href="javascript:void(0)" onclick="window.open('/land records/Nakal Report.aspx?id=1','_blank')">Nakal</a>
      </body>
    </html>
  `;
  const rewritten = rewriteHtmlForEmbed(
    html,
    'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    'sess-123',
  );
  assert.match(rewritten, /var origWinOpen=window\.open;/);
  assert.match(rewritten, /window\.open=function\(url,name,specs\)/);
  assert.match(rewritten, /toProxy\(url,true\)/);
  assert.match(rewritten, /var ep=isFrame\?'\/api\/portal\/frame':'\/api\/portal\/asset';/);
  assert.match(rewritten, /ep\+'\?sessionId='\+encodeURIComponent\(SID\)/);
});

test('parseHtmlToPage extracts window.open Nakal links into rowLinks and actionLinks', async () => {
  const session = getOrCreateSession('sess_nakal_popup_test_001').session;
  const html = `
    <html>
      <head><title>Jamabandi Nakal</title></head>
      <body>
        <form id="aspnetForm" method="post" action="NakalRecord.aspx">
          <input type="hidden" name="__VIEWSTATE" value="xyz" />
          <table>
            <tr><th></th><th>Khewat</th><th>Khatoni</th></tr>
            <tr>
              <td><a href="javascript:void(0);" onclick="window.open('/land records/Nakal Report.aspx?khewat=2895','_blank');">Nakal</a></td>
              <td>2895</td>
              <td>2938</td>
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
  assert.equal(page.tables.length, 1);
  const rowLinks = page.tables[0].rowLinks ?? [];
  assert.equal(rowLinks.length, 1);
  assert.equal(
    rowLinks[0].url,
    'https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx?khewat=2895',
  );
  assert.equal(page.actionLinks.length, 1);
  assert.equal(page.actionLinks[0].label, 'Nakal');
  assert.equal(
    page.actionLinks[0].url,
    'https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx?khewat=2895',
  );
});

test('PortalScreen iframe sandbox enables modals and popup escape for Nakal reports', () => {
  const srcPath = path.resolve(process.cwd(), 'src/screens/PortalScreen.tsx');
  const src = fs.readFileSync(srcPath, 'utf8');
  const sandboxMatch = src.match(/sandbox="([^"]+)"/);
  assert.ok(sandboxMatch, 'Expected iframe sandbox attribute in src/screens/PortalScreen.tsx');
  const tokens = sandboxMatch[1].split(/\s+/);
  assert.ok(tokens.includes('allow-forms'));
  assert.ok(tokens.includes('allow-scripts'));
  assert.ok(tokens.includes('allow-modals'));
  assert.ok(tokens.includes('allow-popups'));
  assert.ok(tokens.includes('allow-popups-to-escape-sandbox'));
  assert.ok(tokens.includes('allow-downloads'));
});
