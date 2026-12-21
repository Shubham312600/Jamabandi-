import type { ImportedDocumentResult, ParsedResultTable } from '../shared/types.ts';

const MAX_IMPORT_BYTES = 2 * 1024 * 1024;
const ALLOWED_EXTENSIONS = new Map<string, 'html' | 'csv' | 'txt'>([
  ['.html', 'html'],
  ['.htm', 'html'],
  ['.csv', 'csv'],
  ['.txt', 'txt'],
]);

function detectExtension(fileName: string): 'html' | 'csv' | 'txt' | null {
  const lower = fileName.trim().toLowerCase();
  for (const [ext, type] of ALLOWED_EXTENSIONS.entries()) {
    if (lower.endsWith(ext)) return type;
  }
  return null;
}

function parseCsvLine(line: string): string[] {
  const out: string[] = [];
  let cur = '';
  let inQuotes = false;
  for (let i = 0; i < line.length; i += 1) {
    const ch = line[i];
    if (ch === '"') {
      if (inQuotes && line[i + 1] === '"') {
        cur += '"';
        i += 1;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === ',' && !inQuotes) {
      out.push(cur.trim());
      cur = '';
    } else {
      cur += ch;
    }
  }
  out.push(cur.trim());
  return out;
}

function decodeBasicEntities(text: string): string {
  return text
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"')
    .replace(/&#39;|&apos;/gi, "'")
    .replace(/&#(\d+);/g, (_, code) => {
      const n = Number(code);
      return Number.isFinite(n) && n > 0 && n <= 0x10ffff ? String.fromCodePoint(n) : '';
    });
}

function stripTagsToText(fragment: string): string {
  return decodeBasicEntities(fragment.replace(/<[^>]*>/g, ' '))
    .replace(/\s+/g, ' ')
    .trim();
}

function parseHtmlWithBrowserDomParser(content: string): {
  title: string;
  tables: ParsedResultTable[];
  textPreview: string;
} {
  // DOMParser creates an inert document: scripts do not execute and external resources do not load.
  const parser = new DOMParser();
  const doc = parser.parseFromString(content, 'text/html');
  for (const node of Array.from(doc.querySelectorAll('script, style, noscript, iframe, object, embed'))) {
    node.remove();
  }
  const title = (doc.title || '').replace(/\s+/g, ' ').trim() || 'Imported Official Document';
  const tables: ParsedResultTable[] = [];

  Array.from(doc.querySelectorAll('table')).forEach((table, idx) => {
    if (table.querySelector('table')) return;
    const rows = Array.from(table.querySelectorAll('tr'));
    if (rows.length < 2) return;

    const headers = Array.from(rows[0].querySelectorAll('th, td')).map((cell) =>
      (cell.textContent || '').replace(/\s+/g, ' ').trim(),
    );
    if (headers.length === 0 || headers.every((h) => !h)) return;

    const dataRows: string[][] = [];
    for (const tr of rows.slice(1)) {
      const cells = Array.from(tr.querySelectorAll('td, th')).map((cell) =>
        (cell.textContent || '').replace(/\s+/g, ' ').trim(),
      );
      if (cells.some((c) => Boolean(c))) {
        dataRows.push(cells);
      }
    }

    if (dataRows.length > 0) {
      const caption = (table.querySelector('caption')?.textContent || '').replace(/\s+/g, ' ').trim();
      tables.push({
        title: caption || `Table ${idx + 1}`,
        headers,
        rows: dataRows.slice(0, 250),
      });
    }
  });

  const textPreview = (doc.body?.textContent || '')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 1200);
  return { title, tables, textPreview };
}

function parseHtmlPureTs(content: string): {
  title: string;
  tables: ParsedResultTable[];
  textPreview: string;
} {
  // Remove active/embedded elements inertly using non-executing string scanning.
  const cleaned = content.replace(
    /<(script|style|noscript|iframe|object|embed)\b[^>]*>[\s\S]*?<\/\1>/gi,
    ' ',
  );
  const titleMatch = /<title\b[^>]*>([\s\S]*?)<\/title>/i.exec(cleaned);
  const title = titleMatch ? stripTagsToText(titleMatch[1]) || 'Imported Official Document' : 'Imported Official Document';

  const tables: ParsedResultTable[] = [];
  const tableRegex = /<table\b[^>]*>([\s\S]*?)<\/table>/gi;
  let tableIdx = 0;
  let match: RegExpExecArray | null;
  while ((match = tableRegex.exec(cleaned)) !== null) {
    tableIdx += 1;
    const inner = match[1];
    if (/<table\b/i.test(inner)) continue;

    const rowMatches = inner.match(/<tr\b[^>]*>[\s\S]*?<\/tr>/gi) || [];
    if (rowMatches.length < 2) continue;

    const extractCells = (trHtml: string): string[] => {
      const cellMatches = trHtml.match(/<(th|td)\b[^>]*>[\s\S]*?<\/\1>/gi) || [];
      return cellMatches.map((c) => stripTagsToText(c));
    };

    const firstRow = rowMatches[0];
    if (!firstRow) continue;
    const headers = extractCells(firstRow);
    if (headers.length === 0 || headers.every((h) => !h)) continue;

    const dataRows: string[][] = [];
    for (const trHtml of rowMatches.slice(1)) {
      const cells = extractCells(trHtml);
      if (cells.some((c) => Boolean(c))) {
        dataRows.push(cells);
      }
    }

    if (dataRows.length > 0) {
      const capMatch = /<caption\b[^>]*>([\s\S]*?)<\/caption>/i.exec(inner);
      tables.push({
        title: (capMatch ? stripTagsToText(capMatch[1]) : '') || `Table ${tableIdx}`,
        headers,
        rows: dataRows.slice(0, 250),
      });
    }
  }

  const bodyMatch = /<body\b[^>]*>([\s\S]*?)<\/body>/i.exec(cleaned);
  const textPreview = stripTagsToText(bodyMatch ? bodyMatch[1] : cleaned).slice(0, 1200);
  return { title, tables, textPreview };
}

function parseHtmlTables(content: string): {
  title: string;
  tables: ParsedResultTable[];
  textPreview: string;
} {
  if (typeof DOMParser !== 'undefined') {
    return parseHtmlWithBrowserDomParser(content);
  }
  return parseHtmlPureTs(content);
}

function parseCsvTables(content: string): ParsedResultTable[] {
  const lines = content
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0);
  if (lines.length < 2) return [];
  const headers = parseCsvLine(lines[0]);
  if (headers.every((h) => !h)) return [];
  const rows = lines
    .slice(1, 251)
    .map(parseCsvLine)
    .filter((r) => r.some((c) => Boolean(c)));
  if (rows.length === 0) return [];
  return [{ title: 'Imported CSV Data', headers, rows }];
}

function parsePlainTextKeyValues(content: string): ParsedResultTable[] {
  const lines = content
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0);
  const kvRows: string[][] = [];
  for (const line of lines.slice(0, 200)) {
    const sepIdx = line.indexOf(':');
    if (sepIdx > 0 && sepIdx < 60) {
      const key = line.slice(0, sepIdx).trim();
      const val = line.slice(sepIdx + 1).trim();
      if (key && val) kvRows.push([key, val]);
    }
  }
  if (kvRows.length === 0) return [];
  return [{ title: 'Extracted Document Fields', headers: ['Field', 'Value'], rows: kvRows }];
}

/**
 * Safely validates and parses an official document downloaded by the user in their
 * authorized browser session. Runs locally without scripts, innerHTML, or fabricated data.
 */
export function parseImportedOfficialDocument(params: {
  fileName: string;
  content: string;
  sizeBytes?: number;
  now?: number;
}): ImportedDocumentResult {
  const safeName = params.fileName.trim() || 'imported_document';
  const extType = detectExtension(safeName);
  if (!extType) {
    throw new Error(
      'Unsupported file type. Import an official downloaded .html, .htm, .csv, or .txt document.',
    );
  }
  const actualBytes = params.sizeBytes ?? params.content.length;
  if (actualBytes <= 0 || params.content.trim().length === 0) {
    throw new Error('The selected file is empty.');
  }
  if (actualBytes > MAX_IMPORT_BYTES) {
    throw new Error('Document exceeds the 2 MB local import safety limit.');
  }
  if (params.content.includes('\u0000')) {
    throw new Error('Binary files cannot be parsed as text. Export the record as HTML, CSV, or TXT.');
  }

  const warnings: string[] = [];
  let title = safeName;
  let tables: ParsedResultTable[];
  let textPreview: string;

  if (extType === 'html') {
    const parsed = parseHtmlTables(params.content);
    title = parsed.title;
    tables = parsed.tables;
    textPreview = parsed.textPreview;
    if (tables.length === 0) {
      warnings.push('No structured HTML tables were detected — showing extracted text preview only.');
    }
  } else if (extType === 'csv') {
    tables = parseCsvTables(params.content);
    textPreview = params.content.slice(0, 1200);
    if (tables.length === 0) {
      warnings.push('No multi-row CSV table detected — showing raw text preview only.');
    }
  } else {
    tables = parsePlainTextKeyValues(params.content);
    textPreview = params.content.slice(0, 1200);
    if (tables.length === 0) {
      warnings.push('No labeled key:value fields detected — showing text preview only.');
    }
  }

  return {
    fileName: safeName,
    fileType: extType,
    fileSizeBytes: actualBytes,
    importedAtMillis: params.now ?? Date.now(),
    title,
    tables,
    textPreview,
    warnings,
  };
}
