export interface RichTextSpan {
  text: string;
  bold?: boolean;
  italic?: boolean;
  strike?: boolean;
  code?: boolean;
  href?: string;
}

export interface RichCardField {
  label: string;
  value: string;
  sourceId?: string;
}

export interface RichChartPoint {
  label: string;
  value: number;
  unit?: string;
}

export interface RichSourceRef {
  id: string;
  label: string;
  page?: number;
  kind?: string;
}

export type RichBlock =
  | { type: 'heading'; level: 1 | 2 | 3; text: string }
  | { type: 'paragraph'; spans: RichTextSpan[] }
  | { type: 'bullet_list'; items: RichTextSpan[][] }
  | { type: 'numbered_list'; items: RichTextSpan[][] }
  | { type: 'quote'; text: string }
  | { type: 'callout'; variant: 'info' | 'warning' | 'success' | 'danger'; title: string; body: string }
  | { type: 'divider' }
  | { type: 'table'; title?: string; columns: string[]; rows: string[][]; sourceIds?: string[] }
  | { type: 'info_card'; title: string; subtitle?: string; fields: RichCardField[] }
  | { type: 'metric_card'; label: string; value: string; unit?: string; caption?: string }
  | { type: 'chart'; title: string; chartType: 'bar' | 'progress' | 'donut'; unit: string; points: RichChartPoint[]; summary?: string }
  | { type: 'workflow'; title?: string; steps: string[] }
  | { type: 'timeline'; title?: string; events: Array<{ time: string; description: string }> }
  | { type: 'code'; language?: string; code: string }
  | { type: 'source'; sourceId: string; label: string; page?: number }
  | { type: 'disclaimer'; text: string }
  | { type: 'fallback'; text: string };

export interface RichParsedResponse {
  blocks: RichBlock[];
  sources: RichSourceRef[];
  isRichLayout: boolean;
}

const MAX_BLOCKS = 48;
const MAX_TABLE_ROWS = 40;
const MAX_TABLE_COLS = 8;
const MAX_CHART_POINTS = 16;
const MAX_WORKFLOW_STEPS = 12;
const MAX_TEXT_LENGTH = 2400;

const SAFE_HTTPS_URL = /^https:\/\/[A-Za-z0-9.-]+(?::\d+)?(?:\/.*)?$/;
const TABLE_SEP_RE = /^\|?\s*:?-{2,}:?(\s*\|\s*:?-{2,}:?)+\s*\|?$/;
const DIVIDER_RE = /^\s*(-{3,}|\*{3,}|_{3,})\s*$/;
const HEADING_RE = /^(#{1,4})\s+(.+)$/;
const BULLET_RE = /^\s*[-*•]\s+(.+)$/;
const NUMBERED_RE = /^\s*\d+[.)]\s+(.+)$/;
const INLINE_RE = /(\[([^\]]+)]\((https:\/\/[^\s)]+)\)|\*\*([^*]+)\*\*|__([^_]+)__|~~([^~]+)~~|`([^`]+)`|\*([^*\n]+)\*)/g;

export function isSafeHttpsUrl(raw?: string): boolean {
  if (!raw) return false;
  return SAFE_HTTPS_URL.test(raw.trim());
}

export function stripInlineMarkers(text: string): string {
  return text
    .replace(/\[([^\]]+)]\(([^)]+)\)/g, '$1')
    .replace(/\*\*([^*]+)\*\*/g, '$1')
    .replace(/__([^_]+)__/g, '$1')
    .replace(/~~([^~]+)~~/g, '$1')
    .replace(/`([^`]+)`/g, '$1')
    .replace(/(?<!\*)\*([^*\n]+)\*(?!\*)/g, '$1')
    .replace(/^#{1,4}\s+/, '')
    .trim();
}

export function parseInlineSpans(text: string): RichTextSpan[] {
  const spans: RichTextSpan[] = [];
  let cursor = 0;
  const re = new RegExp(INLINE_RE.source, 'g');
  let match: RegExpExecArray | null;
  while ((match = re.exec(text)) !== null) {
    if (match.index > cursor) {
      spans.push({ text: text.slice(cursor, match.index) });
    }
    if (match[2] && match[3]) {
      spans.push({
        text: match[2],
        href: isSafeHttpsUrl(match[3]) ? match[3] : undefined,
      });
    } else if (match[4]) {
      spans.push({ text: match[4], bold: true });
    } else if (match[5]) {
      spans.push({ text: match[5], bold: true });
    } else if (match[6]) {
      spans.push({ text: match[6], strike: true });
    } else if (match[7]) {
      spans.push({ text: match[7], code: true });
    } else if (match[8]) {
      spans.push({ text: match[8], italic: true });
    } else {
      spans.push({ text: match[0] });
    }
    cursor = match.index + match[0].length;
  }
  if (cursor < text.length) {
    spans.push({ text: text.slice(cursor) });
  }
  return spans.length > 0 ? spans : [{ text: stripInlineMarkers(text) }];
}

function splitTableRow(line: string): string[] {
  return line
    .trim()
    .replace(/^\|/, '')
    .replace(/\|$/, '')
    .split('|')
    .map((c) => c.trim());
}

function extractJsonCandidate(text: string): string | null {
  if (text.startsWith('{') && text.endsWith('}')) return text;
  const m = text.match(/^```(?:json)?\s*(\{[\s\S]*})\s*```$/i);
  return m?.[1] ?? null;
}

function parseStructuredJson(raw: string): RichParsedResponse | null {
  try {
    const root = JSON.parse(raw) as Record<string, unknown>;
    if (root.schemaVersion !== 1 || !Array.isArray(root.blocks)) return null;

    const sources: RichSourceRef[] = [];
    const sourceMap = new Map<string, RichSourceRef>();
    if (Array.isArray(root.sources)) {
      for (const item of root.sources) {
        if (!item || typeof item !== 'object') continue;
        const s = item as Record<string, unknown>;
        const id = typeof s.id === 'string' ? s.id.trim() : '';
        const label =
          typeof s.displayName === 'string' && s.displayName.trim()
            ? s.displayName.trim()
            : typeof s.label === 'string'
              ? s.label.trim()
              : '';
        if (id && label) {
          const ref: RichSourceRef = {
            id,
            label: label.slice(0, 120),
            page: typeof s.page === 'number' && Number.isFinite(s.page) ? s.page : undefined,
            kind: typeof s.kind === 'string' ? s.kind : 'reference',
          };
          sources.push(ref);
          sourceMap.set(id, ref);
        }
      }
    }

    const blocks: RichBlock[] = [];
    for (const rawBlock of root.blocks.slice(0, MAX_BLOCKS)) {
      if (!rawBlock || typeof rawBlock !== 'object') continue;
      const b = rawBlock as Record<string, unknown>;
      const type = typeof b.type === 'string' ? b.type.toLowerCase().trim() : '';

      switch (type) {
        case 'heading': {
          const text = typeof b.text === 'string' ? b.text.trim().slice(0, 240) : '';
          if (text) {
            const lvl = typeof b.level === 'number' ? Math.min(3, Math.max(1, Math.round(b.level))) : 2;
            blocks.push({ type: 'heading', level: lvl as 1 | 2 | 3, text });
          }
          break;
        }
        case 'paragraph': {
          if (Array.isArray(b.spans)) {
            const spans: RichTextSpan[] = [];
            for (const rawSp of b.spans) {
              if (!rawSp || typeof rawSp !== 'object') continue;
              const sp = rawSp as Record<string, unknown>;
              if (typeof sp.text === 'string' && sp.text.length > 0) {
                spans.push({
                  text: sp.text.slice(0, MAX_TEXT_LENGTH),
                  bold: Boolean(sp.bold),
                  italic: Boolean(sp.italic),
                  strike: Boolean(sp.strike),
                  code: Boolean(sp.code),
                  href: typeof sp.href === 'string' && isSafeHttpsUrl(sp.href) ? sp.href : undefined,
                });
              }
            }
            if (spans.length > 0) blocks.push({ type: 'paragraph', spans });
          } else if (typeof b.text === 'string' && b.text.trim()) {
            blocks.push({ type: 'paragraph', spans: parseInlineSpans(b.text.trim().slice(0, MAX_TEXT_LENGTH)) });
          }
          break;
        }
        case 'bullet_list':
        case 'numbered_list': {
          if (Array.isArray(b.items)) {
            const items = b.items
              .slice(0, 25)
              .map((it) => (typeof it === 'string' ? it.trim() : ''))
              .filter(Boolean)
              .map((it) => parseInlineSpans(it.slice(0, 400)));
            if (items.length > 0) blocks.push({ type, items });
          }
          break;
        }
        case 'quote': {
          const text = typeof b.text === 'string' ? b.text.trim().slice(0, MAX_TEXT_LENGTH) : '';
          if (text) blocks.push({ type: 'quote', text });
          break;
        }
        case 'callout': {
          const rawV = typeof b.variant === 'string' ? b.variant.toLowerCase() : 'info';
          const variant =
            rawV === 'warning' || rawV === 'success' || rawV === 'danger' ? rawV : 'info';
          const title = typeof b.title === 'string' && b.title.trim() ? b.title.trim().slice(0, 120) : 'Note';
          const body =
            typeof b.body === 'string' && b.body.trim()
              ? b.body.trim().slice(0, MAX_TEXT_LENGTH)
              : typeof b.text === 'string'
                ? b.text.trim().slice(0, MAX_TEXT_LENGTH)
                : '';
          if (body) blocks.push({ type: 'callout', variant, title, body });
          break;
        }
        case 'divider':
          blocks.push({ type: 'divider' });
          break;
        case 'table': {
          if (Array.isArray(b.columns) && Array.isArray(b.rows)) {
            const columns = b.columns
              .slice(0, MAX_TABLE_COLS)
              .map((c) => String(c ?? '').trim().slice(0, 80));
            const rows = b.rows
              .slice(0, MAX_TABLE_ROWS)
              .filter((r): r is unknown[] => Array.isArray(r))
              .map((r) =>
                columns.map((_, idx) => {
                  const val = String(r[idx] ?? '').trim();
                  return (val || 'Not available').slice(0, 200);
                }),
              );
            if (columns.length > 0 && rows.length > 0) {
              const sourceIds = Array.isArray(b.sourceIds)
                ? b.sourceIds.filter((sid): sid is string => typeof sid === 'string' && sourceMap.has(sid))
                : undefined;
              blocks.push({
                type: 'table',
                title: typeof b.title === 'string' && b.title.trim() ? b.title.trim().slice(0, 120) : undefined,
                columns,
                rows,
                sourceIds,
              });
            }
          }
          break;
        }
        case 'info_card': {
          const title = typeof b.title === 'string' ? b.title.trim().slice(0, 120) : '';
          if (title && Array.isArray(b.fields)) {
            const fields: RichCardField[] = [];
            for (const rawF of b.fields.slice(0, 16)) {
              if (!rawF || typeof rawF !== 'object') continue;
              const f = rawF as Record<string, unknown>;
              const label = typeof f.label === 'string' ? f.label.trim().slice(0, 80) : '';
              const value = typeof f.value === 'string' ? f.value.trim().slice(0, 240) : '';
              const sourceId =
                typeof f.sourceId === 'string' && sourceMap.has(f.sourceId) ? f.sourceId : undefined;
              if (label && value) fields.push({ label, value, sourceId });
            }
            if (fields.length > 0) {
              blocks.push({
                type: 'info_card',
                title,
                subtitle:
                  typeof b.subtitle === 'string' && b.subtitle.trim() ? b.subtitle.trim().slice(0, 160) : undefined,
                fields,
              });
            }
          }
          break;
        }
        case 'metric_card': {
          const label = typeof b.label === 'string' ? b.label.trim().slice(0, 80) : '';
          const value = typeof b.value === 'string' ? b.value.trim().slice(0, 60) : '';
          if (label && value) {
            blocks.push({
              type: 'metric_card',
              label,
              value,
              unit: typeof b.unit === 'string' && b.unit.trim() ? b.unit.trim().slice(0, 32) : undefined,
              caption: typeof b.caption === 'string' && b.caption.trim() ? b.caption.trim().slice(0, 160) : undefined,
            });
          }
          break;
        }
        case 'chart': {
          const rawPts = Array.isArray(b.data) ? b.data : Array.isArray(b.points) ? b.points : null;
          if (rawPts) {
            const unit = typeof b.unit === 'string' ? b.unit.trim().slice(0, 24) : '';
            const points: RichChartPoint[] = [];
            for (const rawP of rawPts.slice(0, MAX_CHART_POINTS)) {
              if (!rawP || typeof rawP !== 'object') continue;
              const p = rawP as Record<string, unknown>;
              const label = typeof p.label === 'string' ? p.label.trim().slice(0, 40) : '';
              const val = typeof p.value === 'number' ? p.value : Number.NaN;
              if (label && Number.isFinite(val)) {
                points.push({
                  label,
                  value: val,
                  unit: typeof p.unit === 'string' ? p.unit.slice(0, 20) : unit,
                });
              }
            }
            if (points.length >= 2) {
              const rawType = typeof b.chartType === 'string' ? b.chartType.toLowerCase() : 'bar';
              const chartType = rawType === 'progress' || rawType === 'donut' ? rawType : 'bar';
              blocks.push({
                type: 'chart',
                title: typeof b.title === 'string' && b.title.trim() ? b.title.trim().slice(0, 120) : 'Data Summary',
                chartType,
                unit,
                points,
                summary: typeof b.summary === 'string' && b.summary.trim() ? b.summary.trim().slice(0, 240) : undefined,
              });
            }
          }
          break;
        }
        case 'workflow': {
          if (Array.isArray(b.steps)) {
            const steps = b.steps
              .slice(0, MAX_WORKFLOW_STEPS)
              .map((s) => String(s ?? '').trim().slice(0, 180))
              .filter(Boolean);
            if (steps.length > 0) {
              blocks.push({
                type: 'workflow',
                title: typeof b.title === 'string' && b.title.trim() ? b.title.trim().slice(0, 120) : undefined,
                steps,
              });
            }
          }
          break;
        }
        case 'timeline': {
          if (Array.isArray(b.events)) {
            const events = b.events
              .slice(0, MAX_WORKFLOW_STEPS)
              .map((rawEv) => {
                if (!rawEv || typeof rawEv !== 'object') return null;
                const ev = rawEv as Record<string, unknown>;
                const time =
                  typeof ev.time === 'string' && ev.time.trim()
                    ? ev.time.trim()
                    : typeof ev.label === 'string'
                      ? ev.label.trim()
                      : '';
                const description =
                  typeof ev.description === 'string' && ev.description.trim()
                    ? ev.description.trim()
                    : typeof ev.text === 'string'
                      ? ev.text.trim()
                      : '';
                return time && description ? { time: time.slice(0, 40), description: description.slice(0, 200) } : null;
              })
              .filter((e): e is { time: string; description: string } => e !== null);
            if (events.length > 0) {
              blocks.push({
                type: 'timeline',
                title: typeof b.title === 'string' && b.title.trim() ? b.title.trim().slice(0, 120) : undefined,
                events,
              });
            }
          }
          break;
        }
        case 'code': {
          const code =
            typeof b.code === 'string' ? b.code : typeof b.text === 'string' ? b.text : '';
          if (code.trim()) {
            blocks.push({
              type: 'code',
              language: typeof b.language === 'string' && b.language.trim() ? b.language.trim().slice(0, 24) : undefined,
              code: code.slice(0, MAX_TEXT_LENGTH),
            });
          }
          break;
        }
        case 'source': {
          const sourceId = typeof b.sourceId === 'string' ? b.sourceId.trim() : '';
          const known = sourceMap.get(sourceId);
          if (known) {
            blocks.push({
              type: 'source',
              sourceId,
              label: typeof b.label === 'string' && b.label.trim() ? b.label.trim().slice(0, 120) : known.label,
              page: typeof b.page === 'number' && Number.isFinite(b.page) ? b.page : known.page,
            });
          }
          break;
        }
        case 'disclaimer': {
          const text = typeof b.text === 'string' ? b.text.trim().slice(0, 400) : '';
          if (text) blocks.push({ type: 'disclaimer', text });
          break;
        }
        default: {
          const fallback =
            typeof b.text === 'string' && b.text.trim()
              ? b.text.trim()
              : typeof b.body === 'string' && b.body.trim()
                ? b.body.trim()
                : typeof b.title === 'string'
                  ? b.title.trim()
                  : '';
          if (fallback) blocks.push({ type: 'fallback', text: fallback.slice(0, MAX_TEXT_LENGTH) });
        }
      }
    }

    if (blocks.length === 0) return null;
    return {
      blocks,
      sources,
      isRichLayout: blocks.some((bl) => bl.type !== 'paragraph' && bl.type !== 'fallback') || blocks.length > 1,
    };
  } catch {
    return null;
  }
}

export function parseRichResponse(rawText: string): RichParsedResponse {
  const cleaned = rawText.replace(/\r\n/g, '\n').trim();
  if (!cleaned) return { blocks: [], sources: [], isRichLayout: false };

  const jsonCandidate = extractJsonCandidate(cleaned);
  if (jsonCandidate) {
    const parsedJson = parseStructuredJson(jsonCandidate);
    if (parsedJson) return parsedJson;
  }

  const lines = cleaned.split('\n');
  const blocks: RichBlock[] = [];
  let i = 0;

  while (i < lines.length && blocks.length < MAX_BLOCKS) {
    const line = lines[i];
    const trimmed = line.trim();
    if (!trimmed) {
      i += 1;
      continue;
    }

    if (trimmed.startsWith('```')) {
      const language = trimmed.slice(3).trim() || undefined;
      const codeLines: string[] = [];
      i += 1;
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        codeLines.push(lines[i]);
        i += 1;
      }
      if (i < lines.length) i += 1;
      if (codeLines.length > 0) {
        blocks.push({ type: 'code', language, code: codeLines.join('\n').slice(0, MAX_TEXT_LENGTH) });
      }
      continue;
    }

    if (DIVIDER_RE.test(line)) {
      blocks.push({ type: 'divider' });
      i += 1;
      continue;
    }

    const headingMatch = trimmed.match(HEADING_RE);
    if (headingMatch) {
      const level = Math.min(3, Math.max(1, headingMatch[1].length)) as 1 | 2 | 3;
      const text = stripInlineMarkers(headingMatch[2]);
      if (text) blocks.push({ type: 'heading', level, text });
      i += 1;
      continue;
    }

    if (line.includes('|') && i + 1 < lines.length && TABLE_SEP_RE.test(lines[i + 1].trim())) {
      const columns = splitTableRow(line).slice(0, MAX_TABLE_COLS).map(stripInlineMarkers);
      i += 2;
      const rows: string[][] = [];
      while (i < lines.length && lines[i].includes('|') && lines[i].trim() && rows.length < MAX_TABLE_ROWS) {
        const cells = splitTableRow(lines[i]);
        if (cells.length > 0) {
          rows.push(columns.map((_, idx) => stripInlineMarkers(cells[idx] || 'Not available')));
        }
        i += 1;
      }
      if (columns.length > 0 && rows.length > 0) {
        blocks.push({ type: 'table', columns, rows });
      }
      continue;
    }

    if (trimmed.startsWith('>')) {
      const quoteLines: string[] = [];
      while (i < lines.length && lines[i].trim().startsWith('>')) {
        quoteLines.push(stripInlineMarkers(lines[i].trim().replace(/^>\s?/, '')));
        i += 1;
      }
      const qText = quoteLines.join('\n').trim();
      if (qText) blocks.push({ type: 'quote', text: qText });
      continue;
    }

    if (BULLET_RE.test(line)) {
      const items: RichTextSpan[][] = [];
      while (i < lines.length && BULLET_RE.test(lines[i])) {
        const m = lines[i].match(BULLET_RE);
        if (m) items.push(parseInlineSpans(m[1].trim()));
        i += 1;
      }
      if (items.length > 0) blocks.push({ type: 'bullet_list', items });
      continue;
    }

    if (NUMBERED_RE.test(line)) {
      const items: RichTextSpan[][] = [];
      while (i < lines.length && NUMBERED_RE.test(lines[i])) {
        const m = lines[i].match(NUMBERED_RE);
        if (m) items.push(parseInlineSpans(m[1].trim()));
        i += 1;
      }
      if (items.length > 0) blocks.push({ type: 'numbered_list', items });
      continue;
    }

    const lower = trimmed.toLowerCase();
    if (
      lower.startsWith('note:') ||
      lower.startsWith('warning:') ||
      lower.startsWith('important:') ||
      lower.startsWith('tip:') ||
      lower.startsWith('caution:')
    ) {
      const colonIdx = trimmed.indexOf(':');
      const title = stripInlineMarkers(trimmed.slice(0, colonIdx)).trim();
      const body = stripInlineMarkers(trimmed.slice(colonIdx + 1)).trim();
      const variant =
        lower.startsWith('warning') || lower.startsWith('caution')
          ? 'warning'
          : lower.startsWith('important')
            ? 'danger'
            : lower.startsWith('tip')
              ? 'success'
              : 'info';
      if (body) {
        blocks.push({ type: 'callout', variant, title, body });
        i += 1;
        continue;
      }
    }

    if ((trimmed.includes('→') || trimmed.includes('->')) && trimmed.split(/→|->/).length >= 3) {
      const steps = trimmed
        .split(/→|->/)
        .map((s) => stripInlineMarkers(s))
        .filter(Boolean)
        .slice(0, MAX_WORKFLOW_STEPS);
      if (steps.length >= 3) {
        blocks.push({ type: 'workflow', steps });
        i += 1;
        continue;
      }
    }

    const paraLines: string[] = [];
    while (i < lines.length) {
      const l = lines[i];
      const lt = l.trim();
      if (
        !lt ||
        lt.startsWith('```') ||
        lt.startsWith('>') ||
        DIVIDER_RE.test(l) ||
        HEADING_RE.test(lt) ||
        BULLET_RE.test(l) ||
        NUMBERED_RE.test(l) ||
        (l.includes('|') && i + 1 < lines.length && TABLE_SEP_RE.test(lines[i + 1].trim()))
      ) {
        break;
      }
      paraLines.push(lt);
      i += 1;
    }
    const paraText = paraLines.join('\n').trim();
    if (paraText) {
      blocks.push({ type: 'paragraph', spans: parseInlineSpans(paraText) });
    }
  }

  return {
    blocks,
    sources: [],
    isRichLayout: blocks.some((b) => b.type !== 'paragraph') || blocks.length > 1,
  };
}
