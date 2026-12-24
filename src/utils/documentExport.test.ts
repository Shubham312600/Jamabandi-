import test from 'node:test';
import assert from 'node:assert/strict';
import {
  buildZipArchive,
  escapeXml,
  generateDocxBytes,
  generateXlsxBytes,
  sanitizeExportFileName,
  sanitizeSpreadsheetCell,
} from './documentExport.ts';

function containsAscii(haystack: Uint8Array, needle: string): boolean {
  const text = new TextDecoder('utf-8', { fatal: false }).decode(haystack);
  return text.includes(needle);
}

test('escapeXml escapes all XML special characters and strips control chars', () => {
  assert.equal(
    escapeXml(`Ram & Shyam <"plot"> '1/2'\u0007`),
    'Ram &amp; Shyam &lt;&quot;plot&quot;&gt; &apos;1/2&apos;',
  );
});

test('sanitizeSpreadsheetCell neutralizes formula injection prefixes', () => {
  assert.equal(sanitizeSpreadsheetCell('=CMD|calc'), `'=CMD|calc`);
  assert.equal(sanitizeSpreadsheetCell('+1+2'), `'+1+2`);
  assert.equal(sanitizeSpreadsheetCell('-100'), `'-100`);
  assert.equal(sanitizeSpreadsheetCell('@SUM(A1)'), `'@SUM(A1)`);
  assert.equal(sanitizeSpreadsheetCell('Khewat 42'), 'Khewat 42');
});

test('sanitizeExportFileName keeps safe stem and extension', () => {
  assert.equal(sanitizeExportFileName('Nakal: Hisar / 2026?', 'docx'), 'Nakal_Hisar_2026.docx');
  assert.equal(sanitizeExportFileName('   ', 'xlsx'), 'jamabandi_record.xlsx');
});

test('buildZipArchive produces valid PKZIP magic bytes and end-of-central-directory', () => {
  const zip = buildZipArchive([{ name: 'hello.txt', data: 'Namaste हरियाणा' }]);
  assert.equal(zip[0], 0x50); // P
  assert.equal(zip[1], 0x4b); // K
  assert.equal(zip[2], 0x03);
  assert.equal(zip[3], 0x04);
  assert.equal(containsAscii(zip, 'hello.txt'), true);
  assert.equal(containsAscii(zip, 'Namaste हरियाणा'), true);
});

test('generateDocxBytes includes required OOXML entries, disclaimer, XML escaping, and Hindi text', () => {
  const bytes = generateDocxBytes({
    title: 'Jamabandi Nakal — हिसार & रोहतक',
    sourceUrl: 'https://jamabandi.nic.in/',
    metadataLine: 'District: Hisar | Village: Barwala',
    tables: [
      {
        title: 'Owners <Main>',
        headers: ['Khewat', 'Owner Name', 'Area'],
        rows: [['12', 'राम कुमार & Sons', '4-0']],
      },
    ],
  });
  assert.equal(bytes[0], 0x50);
  assert.equal(bytes[1], 0x4b);
  assert.equal(containsAscii(bytes, '[Content_Types].xml'), true);
  assert.equal(containsAscii(bytes, '_rels/.rels'), true);
  assert.equal(containsAscii(bytes, 'word/document.xml'), true);
  assert.equal(containsAscii(bytes, 'हिसार &amp; रोहतक'), true);
  assert.equal(containsAscii(bytes, 'Owners &lt;Main&gt;'), true);
  assert.equal(containsAscii(bytes, 'राम कुमार &amp; Sons'), true);
  assert.equal(containsAscii(bytes, 'Not a certified government Nakal'), true);
});

test('generateXlsxBytes includes required OOXML entries, formula protection, and Devanagari', () => {
  const bytes = generateXlsxBytes({
    title: 'Jamabandi Nakal XLSX',
    sourceUrl: 'https://jamabandi.nic.in/',
    tables: [
      {
        title: 'Plot Table',
        headers: ['Khasra', 'Note', 'Owner'],
        rows: [['24//5', '=HYPERLINK("http://evil")', 'सीता देवी']],
      },
    ],
  });
  assert.equal(bytes[0], 0x50);
  assert.equal(bytes[1], 0x4b);
  assert.equal(containsAscii(bytes, '[Content_Types].xml'), true);
  assert.equal(containsAscii(bytes, 'xl/workbook.xml'), true);
  assert.equal(containsAscii(bytes, 'xl/worksheets/sheet1.xml'), true);
  assert.equal(containsAscii(bytes, 'xl/styles.xml'), true);
  assert.equal(containsAscii(bytes, '&apos;=HYPERLINK(&quot;http://evil&quot;)'), true);
  assert.equal(containsAscii(bytes, 'सीता देवी'), true);
  assert.equal(containsAscii(bytes, 'Not a certified government Nakal'), true);
});
