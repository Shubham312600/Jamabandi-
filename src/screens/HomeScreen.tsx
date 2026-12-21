import {
  ArrowRight,
  BookOpen,
  Calculator,
  CalendarClock,
  CheckCircle2,
  Coins,
  Copy,
  FileCheck2,
  FileText,
  Gavel,
  Globe,
  Landmark,
  Map as MapIcon,
  Plus,
  RefreshCw,
  ScrollText,
  ShieldCheck,
  Sprout,
  Timer,
  Trash2,
  Zap,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import { PORTAL_HOME_URL, PORTAL_MODULES, type PortalModuleMeta } from '../data/catalog.ts';
import type {
  CaptchaTokenState,
  DiscoveredMenuLink,
  PlotPreset,
  PortalSectionId,
  ResilienceMeta,
  SavedRecord,
  ServiceCategory,
} from '../shared/types.ts';
import { formatCountdownMmSs } from '../utils/calculator.ts';

interface HomeScreenProps {
  strings: AppStrings;
  webPortalEnabled: boolean;
  tokenState: CaptchaTokenState;
  syncTokenTimerSeconds: number;
  syncTokenRemainingSeconds: number | null;
  presets: PlotPreset[];
  recentRecords: SavedRecord[];
  discoveredMenu: DiscoveredMenuLink[];
  menuResilience: ResilienceMeta | null;
  isMenuLoading: boolean;
  menuError: string | null;
  onOpenModule: (moduleId: PortalSectionId) => void;
  onOpenPortalUrl: (url: string, sectionId: PortalSectionId) => void;
  onOpenStampCalculator: () => void;
  onRefreshLiveMenu: () => void;
  onResetSessionToken: () => void;
  onAddPreset: () => void;
  onDeletePreset: (id: string) => void;
  onUsePresetInLookup: (preset: PlotPreset) => void;
  onOpenRecord: (record: SavedRecord) => void;
  onViewAllVault: () => void;
  onCopyText: (text: string) => void;
}

const SERVICE_ICONS: Record<Exclude<PortalSectionId, 'home'>, typeof FileText> = {
  nakal: ScrollText,
  nakal_verify: CheckCircle2,
  girdawari: Sprout,
  mutation: FileCheck2,
  court_cases: Gavel,
  deed: Landmark,
  appointment_slots: CalendarClock,
  collector_rates: Coins,
  stamp_duty: Calculator,
  map: MapIcon,
  deed_templates: BookOpen,
};

const CATEGORY_ORDER: ServiceCategory[] = [
  'LAND_RECORDS',
  'MUTATION_COURTS',
  'REGISTRATION_VALUATION',
  'MAPS_TEMPLATES',
];

export function HomeScreen({
  strings,
  webPortalEnabled,
  tokenState,
  syncTokenTimerSeconds,
  syncTokenRemainingSeconds,
  presets,
  recentRecords,
  discoveredMenu,
  menuResilience,
  isMenuLoading,
  menuError,
  onOpenModule,
  onOpenPortalUrl,
  onOpenStampCalculator,
  onRefreshLiveMenu,
  onResetSessionToken,
  onAddPreset,
  onDeletePreset,
  onUsePresetInLookup,
  onOpenRecord,
  onViewAllVault,
  onCopyText,
}: HomeScreenProps) {
  const handleServiceClick = (mod: PortalModuleMeta) => {
    if (mod.isOfflineCalculator) {
      onOpenStampCalculator();
    } else {
      onOpenModule(mod.id);
    }
  };

  return (
    <div className="mx-auto max-w-6xl space-y-8 px-4 py-6 pb-24 md:pb-10">
      {/* Hero Banner */}
      <section className="overflow-hidden rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] shadow-sm">
        <div className="grid items-center gap-6 md:grid-cols-12">
          <div className="space-y-4 p-6 md:col-span-7 md:p-8">
            <p className="text-xs font-bold uppercase tracking-wider text-[var(--color-secondary)]">
              {strings.heroBadge}
            </p>
            <h1 className="font-display text-2xl font-bold leading-tight text-[var(--color-on-surface)] sm:text-3xl">
              {strings.heroTitle}
            </h1>
            <p className="max-w-xl text-sm leading-relaxed text-[var(--color-on-surface-variant)]">
              {strings.heroSubtitle}
            </p>
            <div className="flex flex-wrap items-center gap-3 pt-1">
              <button
                type="button"
                data-testid="hero-open-lookup"
                onClick={() => onOpenModule('nakal')}
                className="inline-flex items-center gap-2 rounded-xl bg-[var(--color-primary)] px-5 py-2.5 text-sm font-semibold text-[var(--color-on-primary)] transition-opacity hover:opacity-95"
              >
                <span>{strings.openNativeLookupCta}</span>
                <ArrowRight className="h-4 w-4" />
              </button>
              {webPortalEnabled && (
                <button
                  type="button"
                  data-testid="hero-open-portal"
                  onClick={() => onOpenPortalUrl(PORTAL_HOME_URL, 'home')}
                  className="inline-flex items-center gap-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-4 py-2.5 text-sm font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)]"
                >
                  <Globe className="h-4 w-4 text-[var(--color-primary)]" />
                  <span>{strings.openLivePortalCta}</span>
                </button>
              )}
            </div>
          </div>

          <div className="relative h-48 overflow-hidden bg-[var(--color-primary-container)] md:col-span-5 md:h-full md:min-h-[250px]">
            <img
              src="/assets/images/img_hero_land_records.jpg"
              alt="Haryana Agricultural Land Parcels"
              className="h-full w-full object-cover"
            />
          </div>
        </div>
      </section>

      {/* Active Session Token & Timer Strip */}
      <section className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-4 py-3">
        <div className="flex flex-wrap items-center gap-3 text-xs sm:text-sm">
          <span className="inline-flex items-center gap-1.5 font-semibold text-[var(--color-primary)]">
            <ShieldCheck className="h-4 w-4" />
            <span className="tabular-nums">
              {tokenState.hasActiveSessionCookie
                ? strings.sessionCookieActiveLabel
                : strings.sessionCookieNoneLabel}
              {tokenState.captchaState && tokenState.captchaState !== 'not_requested'
                ? ` · ${tokenState.captchaState}`
                : ''}
            </span>
          </span>
          <span className="inline-flex items-center gap-1.5 text-[var(--color-on-surface-variant)] tabular-nums">
            <Timer className="h-3.5 w-3.5 text-[var(--color-secondary)]" />
            {syncTokenTimerSeconds > 0 && syncTokenRemainingSeconds !== null
              ? `${strings.syncTokenTimerNextPrefix}: ${formatCountdownMmSs(syncTokenRemainingSeconds)}`
              : `${strings.syncTokenTimerTitle}: ${strings.syncTokenTimerOff}`}
          </span>
        </div>

        <button
          type="button"
          data-testid="home-reset-token-btn"
          onClick={onResetSessionToken}
          className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)]"
        >
          <RefreshCw className="h-3.5 w-3.5" />
          <span>{strings.resetSessionTokenAction}</span>
        </button>
      </section>

      {/* All Haryana Portal Services grouped by category */}
      <section className="space-y-6">
        <div>
          <h2 className="font-display text-xl font-bold text-[var(--color-on-surface)]">
            {strings.servicesSectionTitle}
          </h2>
          <p className="text-sm text-[var(--color-on-surface-variant)]">
            {strings.servicesSectionSubtitle}
          </p>
        </div>

        <div className="space-y-6">
          {CATEGORY_ORDER.map((cat) => {
            const items = PORTAL_MODULES.filter((m) => m.category === cat);
            return (
              <div key={cat} className="space-y-3">
                <h3 className="text-xs font-bold uppercase tracking-wider text-[var(--color-primary)]">
                  {strings.categories[cat]}
                </h3>
                <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                  {items.map((mod) => {
                    const key = mod.id as Exclude<PortalSectionId, 'home'>;
                    const copy = strings.services[key];
                    const Icon = SERVICE_ICONS[key] || FileText;
                    return (
                      <button
                        key={mod.id}
                        type="button"
                        data-testid={`service-card-${mod.id}`}
                        onClick={() => handleServiceClick(mod)}
                        className="group flex items-start gap-3.5 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4 text-left transition-all hover:border-[var(--color-primary)] hover:shadow-sm"
                      >
                        <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-[var(--color-primary-container)] text-[var(--color-on-primary-container)]">
                          <Icon className="h-5 w-5" />
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-display text-sm font-bold text-[var(--color-on-surface)] group-hover:text-[var(--color-primary)]">
                              {copy.title}
                            </span>
                            {mod.isHighestPriority && (
                              <span
                                data-testid="home-nakal-priority-badge"
                                className="inline-flex items-center gap-1 rounded-md border border-[var(--color-primary)]/30 bg-[var(--color-primary-container)] px-1.5 py-0.5 text-[10px] font-bold text-[var(--color-on-primary-container)]"
                              >
                                <Zap className="h-2.5 w-2.5" />
                                <span>{strings.priorityFastestBadge}</span>
                              </span>
                            )}
                          </div>
                          <p className="mt-1 line-clamp-2 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
                            {copy.desc}
                          </p>
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>
            );
          })}
        </div>
      </section>

      {/* Saved Plot Presets */}
      <section className="space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h2 className="font-display text-lg font-bold text-[var(--color-on-surface)]">
              {strings.plotPresetsTitle}
            </h2>
            <p className="text-xs text-[var(--color-on-surface-variant)]">
              {strings.plotPresetsSubtitle}
            </p>
          </div>
          <button
            type="button"
            data-testid="add-preset-btn"
            onClick={onAddPreset}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
          >
            <Plus className="h-4 w-4" />
            <span>{strings.addPresetButton}</span>
          </button>
        </div>

        {presets.length === 0 ? (
          <div className="rounded-xl border border-dashed border-[var(--color-outline)] bg-[var(--color-surface)] p-5 text-center">
            <p className="text-sm font-semibold text-[var(--color-on-surface)]">{strings.noPresetsTitle}</p>
            <p className="mt-1 text-xs text-[var(--color-on-surface-variant)]">{strings.noPresetsSubtitle}</p>
          </div>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {presets.map((preset) => {
              const primaryToken = preset.khasraNumber || preset.khewatNumber || preset.village || preset.ownerName;
              const metaLine = [
                preset.district,
                preset.tehsil,
                preset.village,
                preset.khewatNumber && `Khewat ${preset.khewatNumber}`,
                preset.khasraNumber && `Khasra ${preset.khasraNumber}`,
              ]
                .filter(Boolean)
                .join(' · ');

              return (
                <div
                  key={preset.id}
                  data-testid={`preset-card-${preset.id}`}
                  className="flex flex-col justify-between gap-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4"
                >
                  <div>
                    <div className="flex items-start justify-between gap-2">
                      <h3 className="font-display text-sm font-bold text-[var(--color-on-surface)]">
                        {preset.label}
                      </h3>
                      <button
                        type="button"
                        onClick={() => onDeletePreset(preset.id)}
                        aria-label={`Delete ${preset.label}`}
                        className="rounded p-1 text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)] hover:text-[var(--color-error)]"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                    <p className="mt-1 text-xs text-[var(--color-on-surface-variant)]">{metaLine}</p>
                  </div>

                  <div className="flex items-center gap-2 pt-1">
                    {primaryToken && (
                      <button
                        type="button"
                        onClick={() => onCopyText(primaryToken)}
                        className="inline-flex items-center gap-1 rounded-lg border border-[var(--color-outline)] px-2.5 py-1.5 text-xs font-medium text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
                      >
                        <Copy className="h-3 w-3" />
                        <span>{primaryToken}</span>
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => onUsePresetInLookup(preset)}
                      className="ml-auto inline-flex items-center gap-1 rounded-lg bg-[var(--color-primary-container)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-primary-container)] hover:opacity-90"
                    >
                      <span>{strings.navLookup}</span>
                      <ArrowRight className="h-3 w-3" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Live Menu Links from jamabandi.nic.in */}
      <section className="space-y-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-display text-base font-bold text-[var(--color-on-surface)]">
              {strings.liveMenuSectionTitle}
            </h2>
            <p className="text-xs text-[var(--color-on-surface-variant)]">
              {menuResilience?.source === 'stale_cache' || menuResilience?.source === 'browser_cache'
                ? strings.resilienceMenuSnapshotNote
                : menuError
                  ? strings.liveMenuError
                  : strings.liveMenuSectionSubtitle}
            </p>
          </div>
          <button
            type="button"
            onClick={onRefreshLiveMenu}
            disabled={isMenuLoading}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)] disabled:opacity-50"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${isMenuLoading ? 'animate-spin' : ''}`} />
            <span>{strings.refreshLiveMenuButton}</span>
          </button>
        </div>

        {discoveredMenu.length > 0 ? (
          <div className="flex flex-wrap gap-2">
            {discoveredMenu.map((link) => (
              <button
                key={link.url + link.title}
                type="button"
                onClick={() => onOpenPortalUrl(link.url, 'nakal')}
                className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-xs font-medium text-[var(--color-on-surface)] transition-colors hover:border-[var(--color-primary)] hover:text-[var(--color-primary)]"
              >
                {link.title}
              </button>
            ))}
          </div>
        ) : (
          <div className="rounded-lg border border-dashed border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2.5 text-xs text-[var(--color-on-surface-variant)]">
            {isMenuLoading ? strings.liveMenuLoading : menuError || strings.liveMenuError}
          </div>
        )}
      </section>

      {/* Recent Vault PDFs */}
      {recentRecords.length > 0 && (
        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-lg font-bold text-[var(--color-on-surface)]">
              {strings.recentVaultTitle}
            </h2>
            <button
              type="button"
              onClick={onViewAllVault}
              className="text-xs font-semibold text-[var(--color-primary)] hover:underline"
            >
              {strings.viewAllButton}
            </button>
          </div>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {recentRecords.slice(0, 3).map((rec) => (
              <button
                key={rec.id}
                type="button"
                onClick={() => onOpenRecord(rec)}
                className="flex flex-col items-start gap-1 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4 text-left transition-colors hover:border-[var(--color-primary)]"
              >
                <span className="font-display line-clamp-1 text-sm font-bold text-[var(--color-on-surface)]">
                  {rec.title}
                </span>
                <span className="tabular-nums text-xs text-[var(--color-on-surface-variant)]">
                  {rec.recordType} · {Math.max(1, Math.round(rec.fileSizeBytes / 1024))} KB ·{' '}
                  {new Date(rec.savedAtMillis).toLocaleDateString('en-IN')}
                </span>
              </button>
            ))}
          </div>
        </section>
      )}

      {/* Transparency Notice */}
      <footer className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface-variant)]/60 p-4">
        <h3 className="text-xs font-bold text-[var(--color-on-surface)]">{strings.transparencyTitle}</h3>
        <p className="mt-1 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
          {strings.transparencyBody}
        </p>
      </footer>
    </div>
  );
}
