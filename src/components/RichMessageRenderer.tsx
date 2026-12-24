import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  Check,
  CheckCircle2,
  Copy,
  FileText,
  Info,
  ShieldAlert,
} from 'lucide-react';
import {
  parseRichResponse,
  type RichBlock,
  type RichTextSpan,
} from '../utils/richResponse.ts';

interface RichMessageRendererProps {
  rawText: string;
  isHindi?: boolean;
  onCopyFeedback?: (msg: string) => void;
}

function renderSpans(spans: RichTextSpan[], keyPrefix: string) {
  return spans.map((span, idx) => {
    const k = `${keyPrefix}-s-${idx}`;
    let node: React.ReactNode = span.text;
    if (span.code) {
      node = (
        <code
          key={k}
          className="rounded bg-[#E3F2FD] px-1.5 py-0.5 font-mono text-[12px] text-[#003C71]"
        >
          {node}
        </code>
      );
    }
    if (span.bold) {
      node = (
        <strong key={k} className="font-extrabold text-[#003C71]">
          {node}
        </strong>
      );
    }
    if (span.italic) {
      node = (
        <em key={k} className="italic">
          {node}
        </em>
      );
    }
    if (span.strike) {
      node = (
        <span key={k} className="line-through opacity-80">
          {node}
        </span>
      );
    }
    if (span.href) {
      node = (
        <a
          key={k}
          href={span.href}
          target="_blank"
          rel="noopener noreferrer"
          className="font-semibold text-[#007CE0] underline decoration-[#007CE0]/50 underline-offset-2 hover:text-[#005BB5]"
        >
          {node}
        </a>
      );
    }
    return <React.Fragment key={k}>{node}</React.Fragment>;
  });
}

function formatMetric(value: number): string {
  return Number.isInteger(value) ? String(value) : value.toFixed(2);
}

export function RichMessageRenderer({
  rawText,
  isHindi = false,
  onCopyFeedback,
}: RichMessageRendererProps) {
  const parsed = useMemo(() => parseRichResponse(rawText), [rawText]);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);

  const handleCopy = (key: string, text: string, label: string) => {
    if (typeof navigator !== 'undefined' && navigator.clipboard) {
      navigator.clipboard.writeText(text).catch(() => {});
    }
    setCopiedKey(key);
    onCopyFeedback?.(label);
    window.setTimeout(() => setCopiedKey((prev) => (prev === key ? null : prev)), 1800);
  };

  const renderBlock = (block: RichBlock, idx: number) => {
    const key = `rb-${idx}`;
    switch (block.type) {
      case 'heading': {
        const cls =
          block.level === 1
            ? 'text-[16px] font-extrabold leading-snug text-[#003C71]'
            : block.level === 2
              ? 'text-[14.5px] font-extrabold leading-snug text-[#007CE0]'
              : 'text-[13px] font-bold leading-snug text-[#0A4675]';
        return (
          <div key={key} className={cls}>
            {block.text}
          </div>
        );
      }

      case 'paragraph':
        return (
          <p
            key={key}
            className="whitespace-pre-wrap text-[13.5px] font-medium leading-[1.55] text-[#123D5E]"
          >
            {renderSpans(block.spans, key)}
          </p>
        );

      case 'bullet_list':
        return (
          <ul key={key} className="space-y-1.5 pl-1">
            {block.items.map((spans, i) => (
              <li
                key={`${key}-li-${i}`}
                className="flex items-start gap-2 text-[13px] font-medium leading-[1.5] text-[#123D5E]"
              >
                <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-[#007CE0]" />
                <span className="flex-1">{renderSpans(spans, `${key}-${i}`)}</span>
              </li>
            ))}
          </ul>
        );

      case 'numbered_list':
        return (
          <ol key={key} className="space-y-1.5 pl-1">
            {block.items.map((spans, i) => (
              <li
                key={`${key}-ol-${i}`}
                className="flex items-start gap-2 text-[13px] font-medium leading-[1.5] text-[#123D5E]"
              >
                <span className="min-w-[18px] text-[12.5px] font-bold text-[#007CE0]">
                  {i + 1}.
                </span>
                <span className="flex-1">{renderSpans(spans, `${key}-${i}`)}</span>
              </li>
            ))}
          </ol>
        );

      case 'quote':
        return (
          <blockquote
            key={key}
            className="rounded-lg border-l-[3.5px] border-[#007CE0] bg-[#F5FBFF] px-3 py-2 text-[12.5px] italic leading-[1.5] text-[#376385]"
          >
            {block.text}
          </blockquote>
        );

      case 'callout': {
        const style =
          block.variant === 'warning'
            ? {
                box: 'border-amber-300 bg-amber-50/90',
                title: 'text-amber-800',
                icon: <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />,
              }
            : block.variant === 'danger'
              ? {
                  box: 'border-rose-300 bg-rose-50/90',
                  title: 'text-rose-800',
                  icon: <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-rose-600" />,
                }
              : block.variant === 'success'
                ? {
                    box: 'border-emerald-300 bg-emerald-50/90',
                    title: 'text-emerald-800',
                    icon: <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />,
                  }
                : {
                    box: 'border-[#C7E4F5] bg-[#E8F4FE]',
                    title: 'text-[#007CE0]',
                    icon: <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#007CE0]" />,
                  };
        return (
          <div
            key={key}
            className={`flex items-start gap-2 rounded-xl border px-3 py-2 ${style.box}`}
          >
            {style.icon}
            <div className="min-w-0 flex-1 space-y-0.5">
              <div className={`text-[11.5px] font-extrabold ${style.title}`}>
                {block.title}
              </div>
              <div className="text-[12px] leading-[1.45] text-[#123D5E]">
                {block.body}
              </div>
            </div>
          </div>
        );
      }

      case 'divider':
        return <hr key={key} className="border-t border-[#CDE5F6]" />;

      case 'table': {
        const tsv = [block.columns.join('\t'), ...block.rows.map((r) => r.join('\t'))].join('\n');
        return (
          <div
            key={key}
            className="overflow-hidden rounded-xl border border-[#CDE5F6] bg-white"
          >
            <div className="flex items-center justify-between bg-[#E6F4FD] px-3 py-1.5">
              <span className="truncate text-[11px] font-extrabold text-[#003C71]">
                {block.title || (isHindi ? 'तालिका' : 'Data Table')}
              </span>
              <button
                type="button"
                onClick={() =>
                  handleCopy(key, tsv, isHindi ? 'तालिका कॉपी की गई' : 'Table copied')
                }
                className="inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[10.5px] font-bold text-[#007CE0] hover:bg-white/80"
              >
                {copiedKey === key ? (
                  <Check className="h-3 w-3" />
                ) : (
                  <Copy className="h-3 w-3" />
                )}
                {copiedKey === key
                  ? isHindi
                    ? 'कॉपी हुआ'
                    : 'Copied'
                  : isHindi
                    ? 'कॉपी'
                    : 'Copy'}
              </button>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[260px] border-collapse text-left text-[11.5px]">
                <thead>
                  <tr className="border-b border-[#CDE5F6] bg-[#F0F8FE] text-[#003C71]">
                    {block.columns.map((c, ci) => (
                      <th key={`${key}-th-${ci}`} className="px-3 py-2 font-extrabold">
                        {c}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {block.rows.map((row, ri) => (
                    <tr
                      key={`${key}-tr-${ri}`}
                      className={`border-b border-[#E3F1FB] last:border-b-0 ${
                        ri % 2 === 1 ? 'bg-[#F8FCFF]' : 'bg-white'
                      }`}
                    >
                      {row.map((cell, ci) => (
                        <td key={`${key}-td-${ri}-${ci}`} className="px-3 py-2 text-[#123D5E]">
                          {cell}
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        );
      }

      case 'info_card':
        return (
          <div
            key={key}
            className="rounded-xl border border-[#CDE5F6] bg-[#F5FBFF] p-3"
          >
            <div className="text-[12.5px] font-extrabold text-[#003C71]">{block.title}</div>
            {block.subtitle && (
              <div className="mt-0.5 text-[11px] text-[#376385]">{block.subtitle}</div>
            )}
            <div className="mt-2 divide-y divide-[#DCEEF9] border-t border-[#DCEEF9]">
              {block.fields.map((f, fi) => (
                <div
                  key={`${key}-f-${fi}`}
                  className="flex items-start justify-between gap-3 py-1.5 text-[11.5px]"
                >
                  <span className="shrink-0 font-semibold text-[#376385]">{f.label}</span>
                  <span className="text-right font-bold text-[#003C71]">{f.value}</span>
                </div>
              ))}
            </div>
          </div>
        );

      case 'metric_card':
        return (
          <div
            key={key}
            className="rounded-xl border border-[#CDE5F6] bg-[#F5FBFF] px-3.5 py-2.5"
          >
            <div className="text-[11px] font-semibold text-[#376385]">{block.label}</div>
            <div className="mt-0.5 flex items-baseline gap-1">
              <span className="text-[20px] font-extrabold text-[#007CE0]">{block.value}</span>
              {block.unit && (
                <span className="text-[11.5px] font-bold text-[#376385]">{block.unit}</span>
              )}
            </div>
            {block.caption && (
              <div className="mt-0.5 text-[10.5px] text-[#54758A]">{block.caption}</div>
            )}
          </div>
        );

      case 'chart': {
        const maxVal = Math.max(...block.points.map((p) => Math.abs(p.value)), 1);
        return (
          <div
            key={key}
            className="rounded-xl border border-[#CDE5F6] bg-[#F5FBFF] p-3"
          >
            <div className="text-[12px] font-extrabold text-[#003C71]">
              {block.title}
              {block.unit ? ` (${block.unit})` : ''}
            </div>
            <div className="mt-2 space-y-2">
              {block.points.map((pt, pi) => {
                const pct = Math.max(3, Math.min(100, (Math.abs(pt.value) / maxVal) * 100));
                return (
                  <div key={`${key}-pt-${pi}`} className="space-y-1">
                    <div className="flex items-center justify-between text-[11px]">
                      <span className="font-semibold text-[#123D5E]">{pt.label}</span>
                      <span className="font-bold text-[#003C71]">
                        {formatMetric(pt.value)} {pt.unit || ''}
                      </span>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-full bg-[#D9EEF9]">
                      <div
                        className="h-full rounded-full bg-[#007CE0]"
                        style={{ width: `${pct}%` }}
                      />
                    </div>
                  </div>
                );
              })}
            </div>
            {block.summary && (
              <div className="mt-2 text-[10.5px] text-[#376385]">{block.summary}</div>
            )}
          </div>
        );
      }

      case 'workflow':
        return (
          <div
            key={key}
            className="rounded-xl border border-[#CDE5F6] bg-[#F5FBFF] p-3"
          >
            {block.title && (
              <div className="mb-2 text-[12px] font-extrabold text-[#003C71]">
                {block.title}
              </div>
            )}
            <div className="space-y-2">
              {block.steps.map((step, si) => (
                <div key={`${key}-st-${si}`} className="flex items-start gap-2.5">
                  <span className="flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-[#007CE0] text-[10px] font-extrabold text-white">
                    {si + 1}
                  </span>
                  <span className="text-[12px] font-medium leading-[1.45] text-[#123D5E]">
                    {step}
                  </span>
                </div>
              ))}
            </div>
          </div>
        );

      case 'timeline':
        return (
          <div
            key={key}
            className="rounded-xl border border-[#CDE5F6] bg-[#F5FBFF] p-3"
          >
            {block.title && (
              <div className="mb-2 text-[12px] font-extrabold text-[#003C71]">
                {block.title}
              </div>
            )}
            <div className="space-y-1.5">
              {block.events.map((ev, ei) => (
                <div key={`${key}-ev-${ei}`} className="flex items-start gap-3 text-[11.5px]">
                  <span className="min-w-[56px] shrink-0 font-extrabold text-[#007CE0]">
                    {ev.time}
                  </span>
                  <span className="text-[#123D5E]">{ev.description}</span>
                </div>
              ))}
            </div>
          </div>
        );

      case 'code':
        return (
          <div
            key={key}
            className="overflow-hidden rounded-xl bg-[#0F2744] text-[#E2F1FF]"
          >
            <div className="flex items-center justify-between px-3 py-1.5 text-[10.5px]">
              <span className="font-bold text-[#93C5FD]">{block.language || 'code'}</span>
              <button
                type="button"
                onClick={() =>
                  handleCopy(key, block.code, isHindi ? 'कोड कॉपी किया गया' : 'Code copied')
                }
                className="font-bold text-white hover:underline"
              >
                {copiedKey === key ? 'Copied' : 'Copy'}
              </button>
            </div>
            <pre className="overflow-x-auto px-3 pb-3 font-mono text-[11.5px] leading-[1.5]">
              <code>{block.code}</code>
            </pre>
          </div>
        );

      case 'source':
        return (
          <span
            key={key}
            className="inline-flex items-center gap-1 rounded-full border border-[#CDE5F6] bg-[#EAF6FD] px-2.5 py-1 text-[10.5px] font-semibold text-[#376385]"
          >
            <FileText className="h-3 w-3 text-[#007CE0]" />
            {block.label}
            {typeof block.page === 'number' ? ` • p.${block.page}` : ''}
          </span>
        );

      case 'disclaimer':
        return (
          <p key={key} className="text-[11px] italic leading-[1.45] text-[#54758A]">
            {block.text}
          </p>
        );

      case 'fallback':
        return (
          <p key={key} className="whitespace-pre-wrap text-[13px] leading-[1.5] text-[#123D5E]">
            {block.text}
          </p>
        );
    }
  };

  if (parsed.blocks.length === 0) return null;

  return <div className="space-y-2.5">{parsed.blocks.map(renderBlock)}</div>;
}
