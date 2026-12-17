import { useState } from 'react';
import {
  Copy,
  Download,
  ExternalLink,
  FolderOpen,
  Monitor,
  Printer,
  RefreshCw,
  ShieldCheck,
  Smartphone,
  Timer,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import { getModuleMeta, PORTAL_MODULES } from '../data/catalog.ts';
import type { CaptchaTokenState, PlotPreset, PortalSectionId, RecordType } from '../shared/types.ts';
import { formatCountdownMmSs } from '../utils/calculator.ts';

interface PortalScreenProps {
  strings: AppStrings;
  currentUrl: string;
  activeSection: PortalSectionId;
  tokenState: CaptchaTokenState;
  syncTokenTimerSeconds: number;
  syncTokenRemainingSeconds: number | null;
  desktopViewport: boolean;
  presets: PlotPreset[];
  onToggleDesktopViewport: () => void;
  onSelectSection: (section: PortalSectionId) => void;
  onRefreshCaptchaToken: () => void;
  onResetSessionToken: () => void;
  onOpenInLiveFetch: (section: PortalSectionId) => void;
  onSaveManualRecord: (payload: {
    title: string;
    recordType: RecordType;
    district: string;
    tehsil: string;
    village: string;
    khewat: string;
    khasra: string;
    owner: string;
    sourceUrl: string;
  }) => void;
  onOpenVault: () => void;
  onCopyText: (text: string) => void;
}

export function PortalScreen({
  strings,
  currentUrl,
  activeSection,
  tokenState,
  syncTokenTimerSeconds,
  syncTokenRemainingSeconds,
  desktopViewport,
  presets,
  onToggleDesktopViewport,
  onSelectSection,
  onRefreshCaptchaToken,
  onResetSessionToken,
  onOpenInLiveFetch,
  onSaveManualRecord,
  onOpenVault,
  onCopyText,
}: PortalScreenProps) {
  const [showCaptureModal, setShowCaptureModal] = useState(false);
  const [title, setTitle] = useState('Jamabandi Portal Record');
  const [recordType, setRecordType] = useState<RecordType>(getModuleMeta(activeSection).recordType);
  const [district, setDistrict] = useState('');
  const [tehsil, setTehsil] = useState('');
  const [village, setVillage] = useState('');
  const [khewat, setKhewat] = useState('');
  const [khasra, setKhasra] = useState('');
  const [owner, setOwner] = useState('');

  const quickSections: PortalSectionId[] = ['nakal', 'mutation', 'map', 'deed'];

  const openCaptureModal = () => {
    const defaultTitle =
      activeSection === 'home'
        ? 'Jamabandi Portal Record'
        : strings.services[activeSection as Exclude<PortalSectionId, 'home'>]?.title ||
          'Jamabandi Portal Record';
    setTitle(defaultTitle);
    setRecordType(getModuleMeta(activeSection).recordType);
    setDistrict('');
    setTehsil('');
    setVillage('');
    setKhewat('');
    setKhasra('');
    setOwner('');
    setShowCaptureModal(true);
  };

  const handleCaptureSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onSaveManualRecord({
      title: title.trim() || 'Jamabandi Portal Snapshot',
      recordType,
      district,
      tehsil,
      village,
      khewat,
      khasra,
      owner,
      sourceUrl: currentUrl,
    });
    setShowCaptureModal(false);
  };

  return (
    <div className="mx-auto max-w-5xl space-y-5 px-4 py-6 pb-24 md:pb-10">
      {/* Header & Quick Tools */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-[var(--color-primary)]">
            {strings.navPortal}
          </h1>
          <p className="tabular-nums text-xs text-[var(--color-on-surface-variant)]">
            {strings.portalLiveBadge} · {strings.captchaTokenLabel}: {tokenState.token} (#
            {tokenState.refreshCount})
            {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null
              ? ` · ${strings.syncTokenTimerNextPrefix}: ${formatCountdownMmSs(syncTokenRemainingSeconds)}`
              : ''}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={onRefreshCaptchaToken}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <RefreshCw className="h-3.5 w-3.5 text-[var(--color-primary)]" />
            <span>{strings.portalRefreshCaptchaChip}</span>
          </button>
          <button
            type="button"
            onClick={onResetSessionToken}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <ShieldCheck className="h-3.5 w-3.5 text-[var(--color-secondary)]" />
            <span>{strings.resetSessionTokenAction}</span>
          </button>
          <button
            type="button"
            onClick={onToggleDesktopViewport}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            {desktopViewport ? <Monitor className="h-3.5 w-3.5" /> : <Smartphone className="h-3.5 w-3.5" />}
            <span>{desktopViewport ? strings.desktopViewOn : strings.desktopViewOff}</span>
          </button>
          <button
            type="button"
            onClick={() => window.print()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <Printer className="h-3.5 w-3.5" />
            <span>{strings.printAction}</span>
          </button>
          <button
            type="button"
            data-testid="portal-save-pdf-btn"
            onClick={openCaptureModal}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3.5 py-1.5 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
          >
            <Download className="h-3.5 w-3.5" />
            <span>{strings.savePdfAction}</span>
          </button>
        </div>
      </div>

      {/* Section Shortcuts */}
      <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1">
        {quickSections.map((sec) => {
          const copy = strings.services[sec as Exclude<PortalSectionId, 'home'>];
          const isActive = sec === activeSection;
          return (
            <button
              key={sec}
              type="button"
              onClick={() => onSelectSection(sec)}
              className={`shrink-0 rounded-lg border px-3 py-1.5 text-xs font-semibold ${
                isActive
                  ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                  : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]'
              }`}
            >
              {copy.title}
            </button>
          );
        })}
      </div>

      {/* Copy Presets Bar */}
      {presets.length > 0 && (
        <div className="no-scrollbar flex items-center gap-2 overflow-x-auto rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2">
          <span className="shrink-0 text-xs text-[var(--color-on-surface-variant)]">
            {strings.copyToPasteHint}
          </span>
          {presets.map((p) => {
            const tok = p.khasraNumber || p.khewatNumber || p.village || p.ownerName;
            if (!tok) return null;
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => onCopyText(tok)}
                className="inline-flex shrink-0 items-center gap-1 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-2.5 py-1 text-xs font-medium hover:border-[var(--color-primary)]"
              >
                <Copy className="h-3 w-3 text-[var(--color-primary)]" />
                <span>
                  {p.label}: {tok}
                </span>
              </button>
            );
          })}
        </div>
      )}

      {/* Portal Bridge Card */}
      <div className="rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="max-w-2xl space-y-2">
            <p className="text-xs font-semibold text-[var(--color-secondary)]">
              {currentUrl}
            </p>
            <h2 className="font-display text-lg font-bold text-[var(--color-on-surface)]">
              {strings.portalOfflineTitle}
            </h2>
            <p className="text-sm leading-relaxed text-[var(--color-on-surface-variant)]">
              {strings.portalOfflineBody}
            </p>
          </div>
          {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null && (
            <div className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-secondary-container)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-secondary-container)] tabular-nums">
              <Timer className="h-3.5 w-3.5" />
              <span>
                {strings.syncTokenTimerNextPrefix}: {formatCountdownMmSs(syncTokenRemainingSeconds)}
              </span>
            </div>
          )}
        </div>

        <div className="mt-5 flex flex-wrap gap-3">
          <button
            type="button"
            onClick={() =>
              onOpenInLiveFetch(
                getModuleMeta(activeSection).supportsNativeFetcher ? activeSection : 'nakal',
              )
            }
            className="inline-flex items-center gap-2 rounded-xl bg-[var(--color-primary)] px-4 py-2.5 text-sm font-semibold text-[var(--color-on-primary)] hover:opacity-95"
          >
            <span>{strings.openNativeLookupCta}</span>
          </button>

          <a
            href={currentUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-4 py-2.5 text-sm font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <ExternalLink className="h-4 w-4 text-[var(--color-primary)]" />
            <span>{strings.portalOpenExternal}</span>
          </a>

          <button
            type="button"
            onClick={onOpenVault}
            className="inline-flex items-center gap-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-4 py-2.5 text-sm font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
          >
            <FolderOpen className="h-4 w-4" />
            <span>{strings.openVaultInstead}</span>
          </button>
        </div>

        <div className="mt-6 grid gap-2.5 border-t border-[var(--color-outline-variant)] pt-5 sm:grid-cols-2 lg:grid-cols-3">
          {PORTAL_MODULES.filter((m) => !m.isOfflineCalculator).map((mod) => {
            const copy = strings.services[mod.id as Exclude<PortalSectionId, 'home'>];
            return (
              <a
                key={mod.id}
                href={mod.defaultUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="flex items-center justify-between rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:border-[var(--color-primary)] hover:text-[var(--color-primary)]"
              >
                <span className="truncate">{copy.title}</span>
                <ExternalLink className="h-3.5 w-3.5 shrink-0 opacity-70" />
              </a>
            );
          })}
        </div>
      </div>

      {/* Save Snapshot Dialog */}
      {showCaptureModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-md rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-xl">
            <h2 className="font-display text-lg font-bold text-[var(--color-primary)]">
              {strings.captureDialogTitle}
            </h2>
            <p className="mt-1 text-xs text-[var(--color-on-surface-variant)]">
              {strings.captureDialogSubtitle}
            </p>
            <form onSubmit={handleCaptureSubmit} className="mt-4 space-y-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                  {strings.recordTitleLabel}
                </label>
                <input
                  type="text"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                    {strings.recordTypeLabel}
                  </label>
                  <select
                    value={recordType}
                    onChange={(e) => setRecordType(e.target.value as RecordType)}
                    className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                  >
                    <option value="NAKAL">NAKAL</option>
                    <option value="MUTATION">MUTATION</option>
                    <option value="MAP">MAP</option>
                    <option value="DEED">DEED</option>
                    <option value="OTHER">OTHER</option>
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                    {strings.districtLabel}
                  </label>
                  <input
                    type="text"
                    value={district}
                    onChange={(e) => setDistrict(e.target.value)}
                    className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                    {strings.tehsilLabel}
                  </label>
                  <input
                    type="text"
                    value={tehsil}
                    onChange={(e) => setTehsil(e.target.value)}
                    className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                    {strings.villageLabel}
                  </label>
                  <input
                    type="text"
                    value={village}
                    onChange={(e) => setVillage(e.target.value)}
                    className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                    {strings.khewatLabel}
                  </label>
                  <input
                    type="text"
                    value={khewat}
                    onChange={(e) => setKhewat(e.target.value)}
                    className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                    {strings.khasraLabel}
                  </label>
                  <input
                    type="text"
                    value={khasra}
                    onChange={(e) => setKhasra(e.target.value)}
                    className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                  />
                </div>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                  {strings.ownerNameLabel}
                </label>
                <input
                  type="text"
                  value={owner}
                  onChange={(e) => setOwner(e.target.value)}
                  className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm"
                />
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowCaptureModal(false)}
                  className="rounded-lg border border-[var(--color-outline)] px-4 py-2 text-sm font-medium"
                >
                  {strings.cancelLabel}
                </button>
                <button
                  type="submit"
                  className="rounded-lg bg-[var(--color-primary)] px-4 py-2 text-sm font-semibold text-[var(--color-on-primary)]"
                >
                  {strings.saveRecordConfirm}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
