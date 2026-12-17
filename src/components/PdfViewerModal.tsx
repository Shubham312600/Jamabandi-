import { useState } from 'react';
import { Download, Printer, X, ZoomIn, ZoomOut } from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { SavedRecord } from '../shared/types.ts';
import { downloadDataUrlAsPdf, generatePdfDataUrlFromTables } from '../utils/storage.ts';

interface PdfViewerModalProps {
  record: SavedRecord;
  strings: AppStrings;
  onClose: () => void;
}

export function PdfViewerModal({ record, strings, onClose }: PdfViewerModalProps) {
  const [zoom, setZoom] = useState(1);

  const handleDownload = () => {
    const dataUrl =
      record.pdfDataUrl ||
      generatePdfDataUrlFromTables({
        title: record.title,
        sourceUrl: record.sourceUrl,
        tables: record.tables || [],
        serverNotice: record.serverNotice,
      }).dataUrl;
    downloadDataUrlAsPdf(dataUrl, record.title);
  };

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-[var(--color-background)]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="pdf-viewer-title"
      data-testid="pdf-viewer-modal"
    >
      {/* Top Toolbar */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--color-outline)] bg-[var(--color-surface)] px-4 py-3">
        <div className="flex min-w-0 items-center gap-3">
          <button
            type="button"
            onClick={onClose}
            aria-label={strings.pdfViewerBack}
            data-testid="pdf-viewer-close"
            className="rounded-lg border border-[var(--color-outline)] p-2 text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <X className="h-4 w-4" />
          </button>
          <div className="min-w-0">
            <h2
              id="pdf-viewer-title"
              className="font-display truncate text-base font-bold text-[var(--color-primary)]"
            >
              {record.title}
            </h2>
            <p className="tabular-nums truncate text-xs text-[var(--color-on-surface-variant)]">
              {record.recordType} · {Math.max(1, Math.round(record.fileSizeBytes / 1024))} KB ·{' '}
              {new Date(record.savedAtMillis).toLocaleDateString('en-IN')}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            aria-label="Zoom out"
            onClick={() => setZoom((z) => Math.max(0.75, Number((z - 0.15).toFixed(2))))}
            className="rounded-lg border border-[var(--color-outline)] p-2 hover:bg-[var(--color-surface-variant)]"
          >
            <ZoomOut className="h-4 w-4" />
          </button>
          <span className="tabular-nums min-w-[3.2rem] text-center text-xs font-semibold">
            {Math.round(zoom * 100)}%
          </span>
          <button
            type="button"
            aria-label="Zoom in"
            onClick={() => setZoom((z) => Math.min(1.6, Number((z + 0.15).toFixed(2))))}
            className="rounded-lg border border-[var(--color-outline)] p-2 hover:bg-[var(--color-surface-variant)]"
          >
            <ZoomIn className="h-4 w-4" />
          </button>
          <button
            type="button"
            onClick={() => window.print()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] px-3 py-2 text-xs font-medium hover:bg-[var(--color-surface-variant)]"
          >
            <Printer className="h-4 w-4" />
            <span className="hidden sm:inline">{strings.printAction}</span>
          </button>
          <button
            type="button"
            data-testid="pdf-viewer-download"
            onClick={handleDownload}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
          >
            <Download className="h-4 w-4" />
            <span>{strings.downloadPdfAction}</span>
          </button>
        </div>
      </div>

      {/* Document Sheet Preview */}
      <div className="flex-1 overflow-auto p-4 sm:p-8">
        <div
          className="mx-auto max-w-4xl origin-top rounded-xl border border-[var(--color-outline)] bg-white p-6 text-[#1A241E] shadow-sm transition-transform"
          style={{ transform: `scale(${zoom})` }}
        >
          <div className="mb-4 border-b border-[#DDD4C5] pb-3">
            <p className="text-xs font-semibold uppercase tracking-wider text-[#145A32]">
              Jamabandi Haryana Offline Document
            </p>
            <h3 className="font-display mt-1 text-xl font-bold text-[#1A241E]">{record.title}</h3>
            <p className="mt-1 break-all text-xs text-[#526358]">
              Source: {record.sourceUrl}
            </p>
            {(record.village || record.khewatNumber || record.khasraNumber) && (
              <p className="mt-1 text-xs font-medium text-[#1A241E]">
                {[
                  record.district && `District: ${record.district}`,
                  record.tehsil && `Tehsil: ${record.tehsil}`,
                  record.village && `Village: ${record.village}`,
                  record.khewatNumber && `Khewat: ${record.khewatNumber}`,
                  record.khasraNumber && `Khasra: ${record.khasraNumber}`,
                ]
                  .filter(Boolean)
                  .join(' · ')}
              </p>
            )}
          </div>

          {record.serverNotice && (
            <p className="mb-4 rounded-lg bg-[#F6E7CA] px-3 py-2 text-xs text-[#362000]">
              {record.serverNotice}
            </p>
          )}

          {record.tables && record.tables.length > 0 ? (
            <div className="space-y-6">
              {record.tables.map((table, idx) => (
                <div key={idx} className="overflow-x-auto">
                  {table.title && (
                    <h4 className="mb-2 text-sm font-bold text-[#145A32]">{table.title}</h4>
                  )}
                  <table className="w-full border-collapse border border-[#DDD4C5] text-left text-xs">
                    <thead>
                      <tr className="bg-[#D5EDE0] text-[#0A331C]">
                        {table.headers.map((h, hIdx) => (
                          <th key={hIdx} className="border border-[#DDD4C5] px-2.5 py-2 font-semibold">
                            {h}
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {table.rows.map((row, rIdx) => (
                        <tr key={rIdx} className={rIdx % 2 === 1 ? 'bg-[#FAF7F0]' : 'bg-white'}>
                          {table.headers.map((_, cIdx) => (
                            <td key={cIdx} className="border border-[#DDD4C5] px-2.5 py-2">
                              {row[cIdx] || '-'}
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-sm text-[#526358]">
              Document saved cleanly. Use the Download PDF button above to open the generated PDF file.
            </p>
          )}
        </div>
      </div>
    </div>
  );
}
