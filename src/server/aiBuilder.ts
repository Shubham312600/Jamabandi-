/**
 * Pure helpers for the general-purpose AI Visual (SVG Vector Designer)
 * and Structured Document Builder (PDF / DOCX / Excel) endpoints.
 * Keeps all sanitization, validation, and JSON normalization deterministic & unit-testable.
 */

export interface AiGeneratedVisual {
  title: string;
  svg: string;
  aspectRatio: '1:1' | '4:3' | '16:9' | '3:4';
  width: number;
  height: number;
  description: string;
  model: string;
}

export interface AiBuiltDocumentTable {
  title: string;
  headers: string[];
  rows: string[][];
}

export interface AiBuiltDocumentSection {
  heading: string;
  paragraphs: string[];
  bullets: string[];
}

export interface AiBuiltDocument {
  title: string;
  subtitle: string;
  docType: 'report' | 'application' | 'table' | 'checklist' | 'summary' | 'letter';
  metadataLine: string;
  sections: AiBuiltDocumentSection[];
  tables: AiBuiltDocumentTable[];
  footerNote: string;
  model: string;
}

const ASPECT_DIMENSIONS: Record<'1:1' | '4:3' | '16:9' | '3:4', { width: number; height: number }> = {
  '1:1': { width: 800, height: 800 },
  '4:3': { width: 960, height: 720 },
  '16:9': { width: 1280, height: 720 },
  '3:4': { width: 720, height: 960 },
};

export function resolveVisualDimensions(raw: unknown): {
  aspectRatio: '1:1' | '4:3' | '16:9' | '3:4';
  width: number;
  height: number;
} {
  const key =
    raw === '4:3' || raw === '16:9' || raw === '3:4' || raw === '1:1'
      ? raw
      : '1:1';
  return { aspectRatio: key, ...ASPECT_DIMENSIONS[key] };
}

export function extractRawSvgMarkup(raw: string): string | null {
  const text = String(raw ?? '').trim();
  if (!text) return null;

  // Strip fenced markdown code blocks if the model wrapped the SVG
  const fencedMatch = text.match(/```(?:svg|xml|html)?\s*([\s\S]*?)```/i);
  const candidate = fencedMatch?.[1]?.trim() ?? text;

  const startIdx = candidate.search(/<svg\b/i);
  if (startIdx < 0) return null;
  const endMatch = candidate.slice(startIdx).search(/<\/svg\s*>/i);
  if (endMatch < 0) return null;
  const closeEnd = candidate.indexOf('>', startIdx + endMatch);
  if (closeEnd < 0) return null;
  return candidate.slice(startIdx, closeEnd + 1);
}

/**
 * Strictly sanitizes AI-generated SVG markup so it is safe to preview in an <img> data URL
 * or download as a standalone .svg file (no scripts, event handlers, foreignObject, or external URLs).
 */
export function sanitizeSvgMarkup(rawSvg: string, fallbackWidth = 800, fallbackHeight = 800): string | null {
  const extracted = extractRawSvgMarkup(rawSvg);
  if (!extracted) return null;
  if (extracted.length > 180_000) return null;

  let svg = extracted
    // Remove XML declarations / comments / doctypes
    .replace(/<\?xml[\s\S]*?\?>/gi, '')
    .replace(/<!DOCTYPE[\s\S]*?>/gi, '')
    .replace(/<!--[\s\S]*?-->/g, '')
    // Remove dangerous container elements completely
    .replace(/<script\b[\s\S]*?<\/script\s*>/gi, '')
    .replace(/<script\b[^>]*\/?>/gi, '')
    .replace(/<foreignObject\b[\s\S]*?<\/foreignObject\s*>/gi, '')
    .replace(/<iframe\b[\s\S]*?<\/iframe\s*>/gi, '')
    .replace(/<object\b[\s\S]*?<\/object\s*>/gi, '')
    .replace(/<embed\b[^>]*\/?>/gi, '')
    .replace(/<audio\b[\s\S]*?<\/audio\s*>/gi, '')
    .replace(/<video\b[\s\S]*?<\/video\s*>/gi, '')
    // Remove inline event handlers (onClick, onload, onerror, etc.)
    .replace(/\s+on[a-z]+\s*=\s*"[^"]*"/gi, '')
    .replace(/\s+on[a-z]+\s*=\s*'[^']*'/gi, '')
    .replace(/\s+on[a-z]+\s*=\s*[^\s>]+/gi, '')
    // Strip javascript:, vbscript:, data:text/html or external http(s) href/xlink:href inside attributes
    .replace(/\s+(?:xlink:)?href\s*=\s*(?:"(?:javascript:|vbscript:|data:|https?:|\/\/)[^"]*"|'(?:javascript:|vbscript:|data:|https?:|\/\/)[^']*')/gi, '')
    // Strip url(http...) or url(javascript...) in style/fill/filter attributes
    .replace(/url\(\s*['"]?\s*(?:javascript:|vbscript:|data:|https?:|\/\/)[^)]*\)/gi, 'none');

  // Ensure root <svg> tag contains xmlns
  const openTagMatch = svg.match(/^<svg\b([^>]*)>/i);
  if (!openTagMatch) return null;
  let attrs = openTagMatch[1];
  if (!/\bxmlns\s*=/i.test(attrs)) {
    attrs += ' xmlns="http://www.w3.org/2000/svg"';
  }
  if (!/\bviewBox\s*=/i.test(attrs)) {
    attrs += ` viewBox="0 0 ${fallbackWidth} ${fallbackHeight}"`;
  }
  if (!/\bwidth\s*=/i.test(attrs)) {
    attrs += ` width="${fallbackWidth}"`;
  }
  if (!/\bheight\s*=/i.test(attrs)) {
    attrs += ` height="${fallbackHeight}"`;
  }
  svg = `<svg${attrs}>${svg.slice(openTagMatch[0].length)}`;

  return svg;
}

export function normalizeBuiltDocumentType(
  raw: unknown,
): AiBuiltDocument['docType'] {
  if (
    raw === 'report' ||
    raw === 'application' ||
    raw === 'table' ||
    raw === 'checklist' ||
    raw === 'summary' ||
    raw === 'letter'
  ) {
    return raw;
  }
  return 'report';
}

export function normalizeBuiltDocumentPayload(
  rawJson: unknown,
  fallbackTitle: string,
  docType: AiBuiltDocument['docType'],
  model: string,
): AiBuiltDocument | null {
  if (!rawJson || typeof rawJson !== 'object') return null;
  const obj = rawJson as Record<string, unknown>;

  const title =
    typeof obj.title === 'string' && obj.title.trim().length > 0
      ? obj.title.trim().slice(0, 140)
      : fallbackTitle.trim().slice(0, 140) || 'AI Built Document';

  const subtitle =
    typeof obj.subtitle === 'string' ? obj.subtitle.trim().slice(0, 220) : '';

  const metadataLine =
    typeof obj.metadataLine === 'string'
      ? obj.metadataLine.trim().slice(0, 220)
      : `Generated ${new Date().toLocaleDateString('en-IN')}`;

  const sectionsRaw = Array.isArray(obj.sections) ? obj.sections.slice(0, 20) : [];
  const sections: AiBuiltDocumentSection[] = [];
  for (const s of sectionsRaw) {
    if (!s || typeof s !== 'object') continue;
    const sec = s as Record<string, unknown>;
    const heading = typeof sec.heading === 'string' ? sec.heading.trim().slice(0, 140) : '';
    const paragraphs = Array.isArray(sec.paragraphs)
      ? sec.paragraphs
          .map((p) => String(p ?? '').trim().slice(0, 2000))
          .filter(Boolean)
          .slice(0, 12)
      : [];
    const bullets = Array.isArray(sec.bullets)
      ? sec.bullets
          .map((b) => String(b ?? '').trim().slice(0, 400))
          .filter(Boolean)
          .slice(0, 24)
      : [];
    if (heading || paragraphs.length > 0 || bullets.length > 0) {
      sections.push({ heading, paragraphs, bullets });
    }
  }

  const tablesRaw = Array.isArray(obj.tables) ? obj.tables.slice(0, 8) : [];
  const tables: AiBuiltDocumentTable[] = [];
  for (const t of tablesRaw) {
    if (!t || typeof t !== 'object') continue;
    const tbl = t as Record<string, unknown>;
    const tTitle = typeof tbl.title === 'string' ? tbl.title.trim().slice(0, 120) : '';
    const headers = Array.isArray(tbl.headers)
      ? tbl.headers.map((h) => String(h ?? '').trim().slice(0, 100)).slice(0, 16)
      : [];
    const rows = Array.isArray(tbl.rows)
      ? tbl.rows
          .slice(0, 100)
          .map((r) =>
            Array.isArray(r)
              ? r.map((cell) => String(cell ?? '').trim().slice(0, 400)).slice(0, 16)
              : [],
          )
          .filter((r) => r.some((cell) => cell.length > 0))
      : [];
    if (headers.length > 0 || rows.length > 0) {
      tables.push({ title: tTitle, headers, rows });
    }
  }

  if (sections.length === 0 && tables.length === 0) {
    return null;
  }

  const footerNote =
    typeof obj.footerNote === 'string' && obj.footerNote.trim().length > 0
      ? obj.footerNote.trim().slice(0, 260)
      : 'AI-generated draft — review all details before official use.';

  return {
    title,
    subtitle,
    docType,
    metadataLine,
    sections,
    tables,
    footerNote,
    model,
  };
}
