/**
 * Pure TypeScript OOXML (.docx and .xlsx) document generator & direct share helper.
 * Produces real standards-compliant ZIP/OOXML files with zero runtime dependencies.
 * All exported copies carry a non-certified informational disclaimer.
 */

export interface ExportTable {
  title?: string;
  headers: string[];
  rows: string[][];
}

export interface DocumentExportInput {
  title: string;
  sourceUrl?: string;
  metadataLine?: string;
  serverNotice?: string | null;
  bodyText?: string;
  tables: ExportTable[];
}

export const DOCX_MIME =
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
export const XLSX_MIME =
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';

const DISCLAIMER_TEXT =
  'Informational Copy Only — Not a certified government Nakal. Verify official land records at jamabandi.nic.in.';

function stripControlChars(raw: string, keepLineWhitespace: boolean): string {
  let out = '';
  for (let i = 0; i < raw.length; i++) {
    const code = raw.charCodeAt(i);
    const isAllowedWs = keepLineWhitespace && (code === 0x09 || code === 0x0a || code === 0x0d);
    if (code >= 0x20 || isAllowedWs) {
      out += raw[i];
    }
  }
  return out;
}

export function sanitizeExportFileName(raw: string, ext: string): string {
  const safeExt = ext.toLowerCase().replace(/[^a-z0-9]/g, '') || 'bin';
  const cleaned = stripControlChars(raw, false)
    .replace(/[\\/:*?"<>|]+/g, '_')
    .replace(/\s+/g, '_')
    .replace(/_+/g, '_')
    .replace(/^[._-]+|[._-]+$/g, '')
    .slice(0, 64);
  return `${cleaned || 'jamabandi_record'}.${safeExt}`;
}

export function escapeXml(raw: string): string {
  return stripControlChars(String(raw ?? ''), true)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

/**
 * Neutralizes spreadsheet formula injection (CWE-1236) when cells start with =, +, -, @, \t, or \r.
 */
export function sanitizeSpreadsheetCell(raw: string): string {
  const s = stripControlChars(String(raw ?? ''), true);
  if (/^[=+\-@\t\r]/.test(s)) {
    return `'${s}`;
  }
  return s;
}

function columnIndexToExcelRef(index: number): string {
  let n = index;
  let ref = '';
  while (n >= 0) {
    ref = String.fromCharCode((n % 26) + 65) + ref;
    n = Math.floor(n / 26) - 1;
  }
  return ref;
}

const CRC32_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let j = 0; j < 8; j++) {
      c = (c & 1) !== 0 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
    table[i] = c >>> 0;
  }
  return table;
})();

function crc32(bytes: Uint8Array): number {
  let c = 0xffffffff;
  for (let i = 0; i < bytes.length; i++) {
    c = CRC32_TABLE[(c ^ bytes[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function writeU16(target: Uint8Array, offset: number, val: number): void {
  target[offset] = val & 0xff;
  target[offset + 1] = (val >>> 8) & 0xff;
}

function writeU32(target: Uint8Array, offset: number, val: number): void {
  target[offset] = val & 0xff;
  target[offset + 1] = (val >>> 8) & 0xff;
  target[offset + 2] = (val >>> 16) & 0xff;
  target[offset + 3] = (val >>> 24) & 0xff;
}

export function buildZipArchive(entries: Array<{ name: string; data: string | Uint8Array }>): Uint8Array {
  const encoder = new TextEncoder();
  const localParts: Uint8Array[] = [];
  const centralParts: Uint8Array[] = [];
  let offset = 0;

  for (const entry of entries) {
    const nameBytes = encoder.encode(entry.name);
    const contentBytes =
      typeof entry.data === 'string' ? encoder.encode(entry.data) : entry.data;
    const checksum = crc32(contentBytes);

    // Local file header (30 bytes + name)
    const localHeader = new Uint8Array(30 + nameBytes.length);
    writeU32(localHeader, 0, 0x04034b50); // PK\x03\x04
    writeU16(localHeader, 4, 20); // version needed
    writeU16(localHeader, 6, 0x0800); // UTF-8 flag
    writeU16(localHeader, 8, 0); // STORE (no compression)
    writeU16(localHeader, 10, 0); // mod time
    writeU16(localHeader, 12, 0x5421); // mod date
    writeU32(localHeader, 14, checksum);
    writeU32(localHeader, 18, contentBytes.length);
    writeU32(localHeader, 22, contentBytes.length);
    writeU16(localHeader, 26, nameBytes.length);
    writeU16(localHeader, 28, 0);
    localHeader.set(nameBytes, 30);

    localParts.push(localHeader, contentBytes);

    // Central directory header (46 bytes + name)
    const central = new Uint8Array(46 + nameBytes.length);
    writeU32(central, 0, 0x02014b50); // PK\x01\x02
    writeU16(central, 4, 20); // version made by
    writeU16(central, 6, 20); // version needed
    writeU16(central, 8, 0x0800); // UTF-8 flag
    writeU16(central, 10, 0); // STORE
    writeU16(central, 12, 0); // mod time
    writeU16(central, 14, 0x5421); // mod date
    writeU32(central, 16, checksum);
    writeU32(central, 20, contentBytes.length);
    writeU32(central, 24, contentBytes.length);
    writeU16(central, 28, nameBytes.length);
    writeU16(central, 30, 0);
    writeU16(central, 32, 0);
    writeU16(central, 34, 0);
    writeU16(central, 36, 0);
    writeU32(central, 38, 0);
    writeU32(central, 42, offset);
    central.set(nameBytes, 46);
    centralParts.push(central);

    offset += localHeader.length + contentBytes.length;
  }

  let centralSize = 0;
  for (const part of centralParts) centralSize += part.length;

  const endRecord = new Uint8Array(22);
  writeU32(endRecord, 0, 0x06054b50); // PK\x05\x06
  writeU16(endRecord, 4, 0);
  writeU16(endRecord, 6, 0);
  writeU16(endRecord, 8, entries.length);
  writeU16(endRecord, 10, entries.length);
  writeU32(endRecord, 12, centralSize);
  writeU32(endRecord, 16, offset);
  writeU16(endRecord, 20, 0);

  const totalSize = offset + centralSize + endRecord.length;
  const output = new Uint8Array(totalSize);
  let pos = 0;
  for (const p of localParts) {
    output.set(p, pos);
    pos += p.length;
  }
  for (const p of centralParts) {
    output.set(p, pos);
    pos += p.length;
  }
  output.set(endRecord, pos);
  return output;
}

function wParagraph(
  text: string,
  opts: { bold?: boolean; sizeHalfPt?: number; color?: string; spaceAfter?: number } = {},
): string {
  const { bold = false, sizeHalfPt = 21, color = '0F2F4C', spaceAfter = 100 } = opts;
  const bXml = bold ? '<w:b/>' : '';
  return `<w:p><w:pPr><w:spacing w:after="${spaceAfter}"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:cs="Nirmala UI"/>${bXml}<w:color w:val="${color}"/><w:sz w:val="${sizeHalfPt}"/><w:szCs w:val="${sizeHalfPt}"/></w:rPr><w:t xml:space="preserve">${escapeXml(text)}</w:t></w:r></w:p>`;
}

export function generateDocxBytes(input: DocumentExportInput): Uint8Array {
  const bodyParts: string[] = [];

  bodyParts.push(wParagraph(input.title || 'Jamabandi Land Record', { bold: true, sizeHalfPt: 30, color: '063B83', spaceAfter: 80 }));
  bodyParts.push(wParagraph(DISCLAIMER_TEXT, { bold: true, sizeHalfPt: 18, color: '92400E', spaceAfter: 100 }));
  if (input.metadataLine) {
    bodyParts.push(wParagraph(input.metadataLine, { sizeHalfPt: 18, color: '376385', spaceAfter: 80 }));
  }
  if (input.sourceUrl) {
    bodyParts.push(wParagraph(`Source: ${input.sourceUrl}`, { sizeHalfPt: 17, color: '4E7394', spaceAfter: 80 }));
  }
  if (input.serverNotice) {
    bodyParts.push(wParagraph(`Portal Notice: ${input.serverNotice}`, { sizeHalfPt: 18, color: '1F4F75', spaceAfter: 100 }));
  }
  if (input.bodyText?.trim()) {
    for (const line of input.bodyText.split('\n')) {
      const trimmed = line.trim();
      if (trimmed) {
        bodyParts.push(wParagraph(trimmed, { sizeHalfPt: 21, color: '0F2F4C', spaceAfter: 60 }));
      }
    }
  }

  for (const table of input.tables) {
    if (!table.headers.length && !table.rows.length) continue;
    if (table.title) {
      bodyParts.push(wParagraph(table.title, { bold: true, sizeHalfPt: 24, color: '063B83', spaceAfter: 60 }));
    }
    const tableXml: string[] = [
      '<w:tbl><w:tblPr><w:tblW w:w="0" w:type="auto"/><w:tblBorders><w:top w:val="single" w:sz="4" w:space="0" w:color="9FC5E8"/><w:left w:val="single" w:sz="4" w:space="0" w:color="9FC5E8"/><w:bottom w:val="single" w:sz="4" w:space="0" w:color="9FC5E8"/><w:right w:val="single" w:sz="4" w:space="0" w:color="9FC5E8"/><w:insideH w:val="single" w:sz="4" w:space="0" w:color="CFE2F3"/><w:insideV w:val="single" w:sz="4" w:space="0" w:color="CFE2F3"/></w:tblBorders></w:tblPr>',
    ];

    if (table.headers.length > 0) {
      tableXml.push('<w:tr>');
      for (const h of table.headers) {
        tableXml.push(
          `<w:tc><w:tcPr><w:shd w:val="clear" w:color="auto" w:fill="E3F3FD"/></w:tcPr>${wParagraph(h, { bold: true, sizeHalfPt: 19, color: '063B83', spaceAfter: 20 })}</w:tc>`,
        );
      }
      tableXml.push('</w:tr>');
    }

    for (const row of table.rows) {
      tableXml.push('<w:tr>');
      const colCount = Math.max(table.headers.length, row.length);
      for (let c = 0; c < colCount; c++) {
        tableXml.push(
          `<w:tc>${wParagraph(row[c] ?? '', { sizeHalfPt: 19, color: '0F2F4C', spaceAfter: 20 })}</w:tc>`,
        );
      }
      tableXml.push('</w:tr>');
    }

    tableXml.push('</w:tbl>');
    bodyParts.push(tableXml.join(''));
    bodyParts.push(wParagraph('', { sizeHalfPt: 12, spaceAfter: 80 }));
  }

  bodyParts.push(
    wParagraph(`Generated on ${new Date().toLocaleString('en-IN')} • ${DISCLAIMER_TEXT}`, {
      sizeHalfPt: 16,
      color: '64748B',
      spaceAfter: 40,
    }),
  );

  const documentXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    ${bodyParts.join('\n')}
    <w:sectPr>
      <w:pgSz w:w="16838" w:h="11906" w:orient="landscape"/>
      <w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720"/>
    </w:sectPr>
  </w:body>
</w:document>`;

  const contentTypes = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>`;

  const rootRels = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>`;

  const docRels = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>`;

  return buildZipArchive([
    { name: '[Content_Types].xml', data: contentTypes },
    { name: '_rels/.rels', data: rootRels },
    { name: 'word/document.xml', data: documentXml },
    { name: 'word/_rels/document.xml.rels', data: docRels },
  ]);
}

export function generateXlsxBytes(input: DocumentExportInput): Uint8Array {
  const sheetRows: Array<{ cells: string[]; styleIndex: number }> = [];
  sheetRows.push({ cells: [input.title || 'Jamabandi Land Record'], styleIndex: 1 });
  sheetRows.push({ cells: [DISCLAIMER_TEXT], styleIndex: 3 });
  if (input.metadataLine) {
    sheetRows.push({ cells: [input.metadataLine], styleIndex: 0 });
  }
  if (input.sourceUrl) {
    sheetRows.push({ cells: [`Source: ${input.sourceUrl}`], styleIndex: 0 });
  }
  if (input.serverNotice) {
    sheetRows.push({ cells: [`Notice: ${input.serverNotice}`], styleIndex: 0 });
  }
  if (input.bodyText?.trim()) {
    sheetRows.push({ cells: [''], styleIndex: 0 });
    for (const line of input.bodyText.split('\n')) {
      const trimmed = line.trim();
      if (trimmed) sheetRows.push({ cells: [trimmed], styleIndex: 0 });
    }
  }

  for (const table of input.tables) {
    sheetRows.push({ cells: [''], styleIndex: 0 });
    if (table.title) {
      sheetRows.push({ cells: [table.title], styleIndex: 1 });
    }
    if (table.headers.length > 0) {
      sheetRows.push({ cells: table.headers, styleIndex: 2 });
    }
    for (const row of table.rows) {
      sheetRows.push({ cells: row, styleIndex: 0 });
    }
  }

  const rowsXml = sheetRows
    .map((r, rowIdx) => {
      const rowNum = rowIdx + 1;
      const cellsXml = r.cells
        .map((cell, colIdx) => {
          const ref = `${columnIndexToExcelRef(colIdx)}${rowNum}`;
          const safe = escapeXml(sanitizeSpreadsheetCell(cell));
          return `<c r="${ref}" t="inlineStr" s="${r.styleIndex}"><is><t xml:space="preserve">${safe}</t></is></c>`;
        })
        .join('');
      return `<row r="${rowNum}">${cellsXml}</row>`;
    })
    .join('\n');

  const sheetXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    ${rowsXml}
  </sheetData>
</worksheet>`;

  const stylesXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="12"/><color rgb="FF063B83"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF92400E"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE3F3FD"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEF3C7"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>`;

  const workbookXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Jamabandi Nakal" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>`;

  const workbookRels = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>`;

  const contentTypes = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>`;

  const rootRels = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>`;

  return buildZipArchive([
    { name: '[Content_Types].xml', data: contentTypes },
    { name: '_rels/.rels', data: rootRels },
    { name: 'xl/workbook.xml', data: workbookXml },
    { name: 'xl/_rels/workbook.xml.rels', data: workbookRels },
    { name: 'xl/worksheets/sheet1.xml', data: sheetXml },
    { name: 'xl/styles.xml', data: stylesXml },
  ]);
}

export function downloadBytesAsFile(
  bytes: Uint8Array,
  filename: string,
  mimeType: string,
): boolean {
  try {
    const safeBytes = new Uint8Array(bytes.byteLength);
    safeBytes.set(bytes);
    const blob = new Blob([safeBytes.buffer], { type: mimeType });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    window.setTimeout(() => URL.revokeObjectURL(url), 1500);
    return true;
  } catch {
    return false;
  }
}

export function dataUrlToBytes(dataUrl: string): Uint8Array | null {
  try {
    const parts = dataUrl.split(',');
    if (parts.length < 2) return null;
    const binary = atob(parts[1]);
    const out = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      out[i] = binary.charCodeAt(i);
    }
    return out;
  } catch {
    return null;
  }
}

/**
 * Directly shares a generated file via the browser/OS share sheet (WhatsApp, Bluetooth, Quick Share, Gmail, etc.).
 * Falls back to downloading the file if Web Share with files is unavailable.
 */
export async function shareFileDirectly(params: {
  bytes: Uint8Array;
  filename: string;
  mimeType: string;
  title: string;
  text?: string;
}): Promise<'shared' | 'downloaded' | 'cancelled' | 'failed'> {
  try {
    const safeBytes = new Uint8Array(params.bytes.byteLength);
    safeBytes.set(params.bytes);
    const file = new File([safeBytes.buffer], params.filename, { type: params.mimeType });
    const nav = navigator as Navigator & {
      canShare?: (data: ShareData) => boolean;
    };
    if (typeof nav.share === 'function' && (!nav.canShare || nav.canShare({ files: [file] }))) {
      try {
        await nav.share({
          title: params.title,
          text: params.text ?? DISCLAIMER_TEXT,
          files: [file],
        });
        return 'shared';
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') {
          return 'cancelled';
        }
        // Fallback to download below
      }
    }
    return downloadBytesAsFile(params.bytes, params.filename, params.mimeType)
      ? 'downloaded'
      : 'failed';
  } catch {
    return 'failed';
  }
}
