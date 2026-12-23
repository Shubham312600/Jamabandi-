import test from 'node:test';
import assert from 'node:assert/strict';
import type { FormSelectField, NativePortalPage } from '../shared/types.ts';
import {
  isLanguageSelectField,
  shouldDisableSelectField,
  resetDependentSelectState,
} from './resilience.ts';
import { parseImportedOfficialDocument } from './documentImport.ts';
import { generatePdfDataUrlFromTables } from './storage.ts';
import { getOrCreateSession, parseHtmlToPage, PortalErrorPageError } from '../server/portalEngine.ts';

function buildSampleFormPage(): NativePortalPage {
  const selectFields: FormSelectField[] = [
    {
      name: 'ctl00$ContentPlaceHolder1$ddlLang',
      id: 'ddlLang',
      label: 'Language',
      options: [
        { value: 'en', label: 'English', selected: true },
        { value: 'hi', label: 'Hindi', selected: false },
      ],
      selectedValue: 'en',
      triggersPostBack: true,
    },
    {
      name: 'ctl00$ContentPlaceHolder1$ddldname',
      id: 'ddldname',
      label: 'District',
      options: [
        { value: '-1', label: 'Select District', selected: false },
        { value: '01', label: 'Sample District A', selected: true },
        { value: '02', label: 'Sample District B', selected: false },
      ],
      selectedValue: '01',
      triggersPostBack: true,
    },
    {
      name: 'ctl00$ContentPlaceHolder1$ddltname',
      id: 'ddltname',
      label: 'Tehsil',
      options: [
        { value: '-1', label: 'Select Tehsil', selected: false },
        { value: '10', label: 'Sample Tehsil 1', selected: true },
      ],
      selectedValue: '10',
      triggersPostBack: true,
    },
    {
      name: 'ctl00$ContentPlaceHolder1$ddlvname',
      id: 'ddlvname',
      label: 'Village',
      options: [
        { value: '-1', label: 'Select Village', selected: false },
        { value: '100', label: 'Sample Village Alpha', selected: true },
      ],
      selectedValue: '100',
      triggersPostBack: true,
    },
  ];

  return {
    currentUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    formActionUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    pageTitle: 'Sample Nakal Lookup',
    hiddenFields: { __VIEWSTATE: 'dummy' },
    selectFields,
    radioGroups: [],
    textFields: [],
    submitButtons: [],
    captchaImageDataUrl: 'data:image/png;base64,iVBORw0KGgo=',
    captchaImageUrl: 'https://jamabandi.nic.in/Captcha.ashx',
    captchaTextPrompt: 'Enter code',
    captchaRefreshTarget: null,
    captchaRefreshArgument: '',
    fetchDurationMs: 42,
    cachedDropdownCount: 0,
    tables: [
      {
        title: 'Sample Village Alpha Results',
        headers: ['Khewat', 'Khatauni', 'Khasra'],
        rows: [['101', '202', '0//12']],
      },
    ],
    actionLinks: [{ label: 'View Nakal', url: 'https://jamabandi.nic.in/land%20records/NakalPrint.aspx' }],
    serverNotice: null,
  };
}

test('isLanguageSelectField detects language dropdowns in English and Hindi', () => {
  assert.equal(isLanguageSelectField({ label: 'Language', id: 'ddlLang', name: 'lang' }), true);
  assert.equal(isLanguageSelectField({ label: 'भाषा चुनें', id: 'ddl1', name: 'ctl$1' }), true);
  assert.equal(isLanguageSelectField({ label: 'District', id: 'ddldname', name: 'ddldname' }), false);
  assert.equal(isLanguageSelectField({ label: 'Village', id: 'ddlvname', name: 'ddlvname' }), false);
});

test('shouldDisableSelectField disables empty dependent fields but keeps parent, language, and populated fields enabled', () => {
  const fields: FormSelectField[] = [
    {
      name: 'ddlLang',
      id: 'ddlLang',
      label: 'Language',
      options: [{ value: 'en', label: 'English', selected: true }],
      selectedValue: 'en',
      triggersPostBack: true,
    },
    {
      name: 'ddlDistrict',
      id: 'ddlDistrict',
      label: 'District',
      options: [
        { value: '-1', label: 'Select District', selected: true },
        { value: '01', label: 'Sample District', selected: false },
      ],
      selectedValue: '-1',
      triggersPostBack: true,
    },
    {
      name: 'ddlTehsil',
      id: 'ddlTehsil',
      label: 'Tehsil',
      options: [{ value: '-1', label: 'Select Tehsil', selected: true }],
      selectedValue: '-1',
      triggersPostBack: true,
    },
    {
      name: 'ddlVillage',
      id: 'ddlVillage',
      label: 'Village',
      options: [
        { value: '-1', label: 'Select Village', selected: true },
        { value: '10', label: 'Sample Village', selected: false },
      ],
      selectedValue: '-1',
      triggersPostBack: true,
    },
  ];

  // Language dropdown stays enabled even with 1 option when not busy
  assert.equal(shouldDisableSelectField(fields, 0, false), false);
  // First non-language dropdown (District) stays enabled
  assert.equal(shouldDisableSelectField(fields, 1, false), false);
  // Dependent empty dropdown (Tehsil, only placeholder) is disabled
  assert.equal(shouldDisableSelectField(fields, 2, false), true);
  // Dependent populated dropdown (Village, 2 options) is enabled
  assert.equal(shouldDisableSelectField(fields, 3, false), false);
  // Everything is disabled while busy/posting back
  assert.equal(shouldDisableSelectField(fields, 0, true), true);
  assert.equal(shouldDisableSelectField(fields, 1, true), true);
});

test('resetDependentSelectState clears child options, stale tables, links, and CAPTCHA when parent changes', () => {
  const page = buildSampleFormPage();
  const initialValues: Record<string, string> = {
    ctl00$ContentPlaceHolder1$ddlLang: 'en',
    ctl00$ContentPlaceHolder1$ddldname: '01',
    ctl00$ContentPlaceHolder1$ddltname: '10',
    ctl00$ContentPlaceHolder1$ddlvname: '100',
  };

  // Changing District must reset Tehsil & Village to placeholder and wipe stale Village Alpha results
  const { updatedSelects, updatedPage } = resetDependentSelectState(
    page,
    initialValues,
    'ctl00$ContentPlaceHolder1$ddldname',
    '02',
  );

  assert.equal(updatedSelects.ctl00$ContentPlaceHolder1$ddlLang, 'en');
  assert.equal(updatedSelects.ctl00$ContentPlaceHolder1$ddldname, '02');
  assert.equal('ctl00$ContentPlaceHolder1$ddltname' in updatedSelects, false);
  assert.equal('ctl00$ContentPlaceHolder1$ddlvname' in updatedSelects, false);

  assert.equal(updatedPage.selectFields[2].options.length, 1);
  assert.equal(updatedPage.selectFields[2].options[0].label, 'Select Tehsil');
  assert.equal(updatedPage.selectFields[2].options[0].selected, true);
  assert.equal(updatedPage.selectFields[3].options.length, 1);
  assert.equal(updatedPage.selectFields[3].options[0].label, 'Select Village');

  assert.equal(updatedPage.tables.length, 0);
  assert.equal(updatedPage.actionLinks.length, 0);
  assert.equal(updatedPage.captchaImageDataUrl, null);
  assert.equal(updatedPage.captchaTextPrompt, null);
});

test('resetDependentSelectState preserves selections, tables, and CAPTCHA when only Language changes', () => {
  const page = buildSampleFormPage();
  const initialValues: Record<string, string> = {
    ctl00$ContentPlaceHolder1$ddlLang: 'en',
    ctl00$ContentPlaceHolder1$ddldname: '01',
    ctl00$ContentPlaceHolder1$ddltname: '10',
    ctl00$ContentPlaceHolder1$ddlvname: '100',
  };

  const { updatedSelects, updatedPage } = resetDependentSelectState(
    page,
    initialValues,
    'ctl00$ContentPlaceHolder1$ddlLang',
    'hi',
  );

  assert.equal(updatedSelects.ctl00$ContentPlaceHolder1$ddlLang, 'hi');
  assert.equal(updatedSelects.ctl00$ContentPlaceHolder1$ddlvname, '100');
  assert.equal(updatedPage.tables.length, 1);
  assert.equal(updatedPage.actionLinks.length, 1);
  assert.equal(updatedPage.captchaImageDataUrl, page.captchaImageDataUrl);
});

test('parseImportedOfficialDocument rejects unsupported, empty, oversized, and binary files', () => {
  assert.throws(
    () => parseImportedOfficialDocument({ fileName: 'record.pdf', content: 'data' }),
    /Unsupported file type/,
  );
  assert.throws(
    () => parseImportedOfficialDocument({ fileName: 'empty.html', content: '   ' }),
    /empty/,
  );
  assert.throws(
    () =>
      parseImportedOfficialDocument({
        fileName: 'huge.csv',
        content: 'a,b\n1,2',
        sizeBytes: 2 * 1024 * 1024 + 1,
      }),
    /2 MB/,
  );
  assert.throws(
    () => parseImportedOfficialDocument({ fileName: 'bad.txt', content: 'abc\u0000def' }),
    /Binary files/,
  );
});

test('parseImportedOfficialDocument handles Hindi/Devanagari, special chars, NA values, strips scripts, and caps rows at 250', () => {
  const html = `
    <html>
      <head><title>नकल नमूना</title><script>alert(1)</script><style>body{}</style></head>
      <body>
        <iframe src="https://evil.example"></iframe>
        <table>
          <caption>खसरा विवरण</caption>
          <tr><th>खेवट</th><th>खसरा</th><th>मालिक</th><th>शुल्क</th><th>रिमार्क</th></tr>
          <tr><td>101</td><td>0//745</td><td>नमूना मालिक क\nनमूना मालिक ख</td><td>₹0.00</td><td>NA</td></tr>
          <tr><td>102</td><td>12//3</td><td>नमूना इकाई</td><td>₹50.00</td><td></td></tr>
        </table>
      </body>
    </html>
  `;
  const parsed = parseImportedOfficialDocument({
    fileName: 'sample_nakal.html',
    content: html,
    now: 1700000000000,
  });

  assert.equal(parsed.title, 'नकल नमूना');
  assert.equal(parsed.tables.length, 1);
  assert.equal(parsed.tables[0].title, 'खसरा विवरण');
  assert.equal(parsed.tables[0].rows[0][1], '0//745');
  assert.equal(parsed.tables[0].rows[0][2], 'नमूना मालिक क नमूना मालिक ख');
  assert.equal(parsed.tables[0].rows[0][3], '₹0.00');
  assert.equal(parsed.tables[0].rows[0][4], 'NA');
  assert.equal(parsed.tables[0].rows[1][4], '');
  assert.equal(parsed.textPreview.includes('alert(1)'), false);

  // Over 250 rows should be capped at 250 cleanly
  const manyCsvRows = Array.from({ length: 300 }, (_, i) => `${i + 1},0//${i + 1},NA`).join('\n');
  const csvResult = parseImportedOfficialDocument({
    fileName: 'large_export.csv',
    content: `Khewat,Khasra,Remarks\n${manyCsvRows}`,
  });
  assert.equal(csvResult.tables.length, 1);
  assert.equal(csvResult.tables[0].rows.length, 250);

  // No-result HTML produces warning instead of fabricating rows
  const noTable = parseImportedOfficialDocument({
    fileName: 'empty_result.html',
    content: '<html><body><p>No record found for selected filters.</p></body></html>',
  });
  assert.equal(noTable.tables.length, 0);
  assert.equal(noTable.warnings.length > 0, true);
});

test('generatePdfDataUrlFromTables flags Devanagari font limits accurately and embeds non-certified notices across pages', () => {
  const asciiPdf = generatePdfDataUrlFromTables({
    title: 'Sample Nakal Summary',
    sourceUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    metadataLine: 'District: Sample | Village: Alpha | Local Export Test',
    tables: [
      {
        title: 'Ownership Table',
        headers: ['Khewat', 'Khatauni', 'Khasra', 'Remarks'],
        rows: Array.from({ length: 90 }, (_, idx) => [
          `${100 + idx}`,
          `${200 + idx}`,
          `0//${idx + 1}`,
          idx % 2 === 0 ? 'NA' : 'Sample record note',
        ]),
      },
    ],
  });

  assert.equal(asciiPdf.dataUrl.startsWith('data:application/pdf;'), true);
  assert.equal(asciiPdf.hasDevanagariWarning, false);
  assert.equal(asciiPdf.sizeBytes > 1000, true);

  const decodedAscii = Buffer.from(asciiPdf.dataUrl.split(',')[1] || '', 'base64').toString('latin1');
  assert.match(decodedAscii, /DRAFT/);
  assert.match(decodedAscii, /not a certified copy and not valid for legal use/i);
  assert.match(decodedAscii, /Page 2 of/);

  const hindiPdf = generatePdfDataUrlFromTables({
    title: 'जमाबंदी नकल नमूना',
    sourceUrl: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx',
    tables: [
      {
        title: 'मालिक विवरण',
        headers: ['खेवट', 'खसरा'],
        rows: [['101', '0//745']],
      },
    ],
  });

  assert.equal(hindiPdf.dataUrl.startsWith('data:application/pdf;'), true);
  assert.equal(hindiPdf.hasDevanagariWarning, true);
  const decodedHindi = Buffer.from(hindiPdf.dataUrl.split(',')[1] || '', 'base64').toString('latin1');
  assert.match(decodedHindi, /Helvetica supports Latin\/ASCII only/i);
});

test('parseHtmlToPage throws PortalErrorPageError on expired session / error page HTML', async () => {
  const { session } = getOrCreateSession('sess_p3_expired_01');
  const errorHtml = `
    <html>
      <head><title>Error Page</title></head>
      <body><h1>Sorry, an error occurred while processing your request.</h1></body>
    </html>
  `;
  await assert.rejects(
    () =>
      parseHtmlToPage(
        session,
        errorHtml,
        'https://jamabandi.nic.in/ErrorPage.aspx?aspxerrorpath=/land%20records/NakalRecord.aspx',
        25,
        false,
      ),
    (err: unknown) => err instanceof PortalErrorPageError,
  );
});
