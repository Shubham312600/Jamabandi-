import { useState } from 'react';
import { Download, Eye, Search, Trash2 } from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { RecordType, SavedRecord } from '../shared/types.ts';
import { downloadDataUrlAsPdf, generatePdfDataUrlFromTables } from '../utils/storage.ts';

interface VaultScreenProps {
  strings: AppStrings;
  records: SavedRecord[];
  onOpenRecord: (record: SavedRecord) => void;
  onDeleteRecord: (id: string) => void;
  onGoToLiveFetch: () => void;
}

export function VaultScreen({
  strings,
  records,
  onOpenRecord,
  onDeleteRecord,
  onGoToLiveFetch,
}: VaultScreenProps) {
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedFilter, setSelectedFilter] = useState<RecordType | 'ALL'>('ALL');
  const [pendingDelete, setPendingDelete] = useState<SavedRecord | null>(null);

  const normalized = searchQuery.trim().toLowerCase();
  const filtered = records.filter((item) => {
    const matchesType = selectedFilter === 'ALL' || item.recordType === selectedFilter;
    const matchesQuery =
      !normalized ||
      [
        item.title,
        item.district,
        item.tehsil,
        item.village,
        item.khewatNumber,
        item.khasraNumber,
        item.ownerName,
      ].some((v) => v.toLowerCase().includes(normalized));
    return matchesType && matchesQuery;
  });

  const filters: { id: RecordType | 'ALL'; label: string }[] = [
    { id: 'ALL', label: strings.filterAll },
    { id: 'NAKAL', label: strings.filterNakal },
    { id: 'MUTATION', label: strings.filterMutation },
    { id: 'MAP', label: strings.filterMap },
    { id: 'DEED', label: strings.filterDeed },
  ];

  const handleDownload = (rec: SavedRecord) => {
    const dataUrl =
      rec.pdfDataUrl ||
      generatePdfDataUrlFromTables({
        title: rec.title,
        sourceUrl: rec.sourceUrl,
        tables: rec.tables || [],
        serverNotice: rec.serverNotice,
      }).dataUrl;
    downloadDataUrlAsPdf(dataUrl, rec.title);
  };

  return (
    <div className="mx-auto max-w-5xl space-y-5 px-4 py-6 pb-24 md:pb-10">
      <div>
        <h1 className="font-display text-2xl font-bold text-[var(--color-primary)]">
          {strings.vaultTitle}
        </h1>
        <p className="text-sm text-[var(--color-on-surface-variant)]">{strings.vaultSubtitle}</p>
      </div>

      {/* Search & Category Filters */}
      <div className="space-y-3">
        <div className="relative">
          <Search className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[var(--color-on-surface-variant)]" />
          <input
            type="text"
            data-testid="vault-search-input"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={strings.searchRecordsPlaceholder}
            aria-label={strings.searchRecordsPlaceholder}
            className="w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] py-2.5 pr-4 pl-10 text-sm text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
          />
        </div>

        <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1">
          {filters.map((f) => {
            const active = selectedFilter === f.id;
            return (
              <button
                key={f.id}
                type="button"
                data-testid={`vault-filter-${f.id}`}
                onClick={() => setSelectedFilter(f.id)}
                className={`shrink-0 rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                  active
                    ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                    : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
                }`}
              >
                {f.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Empty State or Record Grid */}
      {filtered.length === 0 ? (
        <div className="flex flex-col items-center rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-8 text-center">
          <img
            src="/assets/images/img_empty_vault.jpg"
            alt="Empty Record Vault"
            className="mb-4 h-36 w-52 rounded-xl border border-[var(--color-outline)] object-cover"
          />
          <h2 className="font-display text-lg font-bold text-[var(--color-on-surface)]">
            {strings.emptyVaultTitle}
          </h2>
          <p className="mt-1 max-w-md text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
            {strings.emptyVaultSubtitle}
          </p>
          <button
            type="button"
            onClick={onGoToLiveFetch}
            className="mt-4 rounded-xl bg-[var(--color-primary)] px-5 py-2.5 text-sm font-semibold text-[var(--color-on-primary)] hover:opacity-95"
          >
            {strings.goToPortalCta}
          </button>
        </div>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2">
          {filtered.map((rec) => {
            const metaLine = [
              rec.recordType,
              rec.village || rec.district,
              rec.khewatNumber && `Khewat ${rec.khewatNumber}`,
              rec.khasraNumber && `Khasra ${rec.khasraNumber}`,
              `${Math.max(1, Math.round(rec.fileSizeBytes / 1024))} KB`,
              `${strings.savedDatePrefix} ${new Date(rec.savedAtMillis).toLocaleDateString('en-IN')}`,
            ]
              .filter(Boolean)
              .join(' · ');

            return (
              <div
                key={rec.id}
                data-testid={`vault-record-${rec.id}`}
                className="flex flex-col justify-between gap-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4"
              >
                <div>
                  <h3 className="font-display text-base font-bold text-[var(--color-on-surface)]">
                    {rec.title}
                  </h3>
                  <p className="tabular-nums mt-1 text-xs text-[var(--color-on-surface-variant)]">
                    {metaLine}
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2 border-t border-[var(--color-outline-variant)] pt-3">
                  <button
                    type="button"
                    data-testid={`vault-open-${rec.id}`}
                    onClick={() => onOpenRecord(rec)}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
                  >
                    <Eye className="h-3.5 w-3.5" />
                    <span>{strings.openRecordAction}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => handleDownload(rec)}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
                  >
                    <Download className="h-3.5 w-3.5" />
                    <span>{strings.downloadPdfAction}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setPendingDelete(rec)}
                    aria-label={`${strings.deleteLabel} ${rec.title}`}
                    className="ml-auto rounded-lg p-1.5 text-[var(--color-on-surface-variant)] hover:bg-[var(--color-error-container)] hover:text-[var(--color-error)]"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Delete Confirmation Modal */}
      {pendingDelete && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-sm rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-xl">
            <h2 className="font-display text-lg font-bold text-[var(--color-on-surface)]">
              {strings.deleteRecordConfirmTitle}
            </h2>
            <p className="mt-2 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
              {strings.deleteRecordConfirmBody}
            </p>
            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setPendingDelete(null)}
                className="rounded-lg border border-[var(--color-outline)] px-3.5 py-2 text-xs font-semibold"
              >
                {strings.cancelLabel}
              </button>
              <button
                type="button"
                onClick={() => {
                  onDeleteRecord(pendingDelete.id);
                  setPendingDelete(null);
                }}
                className="rounded-lg bg-[var(--color-error)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-error)]"
              >
                {strings.deleteLabel}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
