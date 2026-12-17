import { BookOpen, Calculator, FolderOpen, Globe, Home, Search } from 'lucide-react';
import type { AppLanguage } from '../shared/types.ts';
import type { AppStrings } from '../i18n/strings.ts';

export type WebTab = 'home' | 'lookup' | 'portal' | 'vault' | 'guide';

interface TopNavProps {
  activeTab: WebTab;
  webPortalEnabled: boolean;
  language: AppLanguage;
  strings: AppStrings;
  onSelectTab: (tab: WebTab) => void;
  onToggleLanguage: () => void;
  onOpenStampCalculator: () => void;
}

export function TopNav({
  activeTab,
  webPortalEnabled,
  strings,
  onSelectTab,
  onToggleLanguage,
  onOpenStampCalculator,
}: TopNavProps) {
  const navItems: { id: WebTab; label: string; icon: typeof Home }[] = [
    { id: 'home', label: strings.navHome, icon: Home },
    { id: 'lookup', label: strings.navLookup, icon: Search },
    ...(webPortalEnabled ? [{ id: 'portal' as WebTab, label: strings.navPortal, icon: Globe }] : []),
    { id: 'vault', label: strings.navVault, icon: FolderOpen },
    { id: 'guide', label: strings.navGuide, icon: BookOpen },
  ];

  return (
    <>
      <header className="sticky top-0 z-30 border-b border-[var(--color-outline)] bg-[var(--color-surface)]/95 backdrop-blur-sm">
        <div className="mx-auto flex h-14 max-w-6xl items-center justify-between gap-3 px-4">
          {/* Left: Brand Identity */}
          <button
            type="button"
            onClick={() => onSelectTab('home')}
            className="flex min-w-0 items-center gap-2.5 text-left focus:outline-none"
          >
            <img
              src="/assets/images/ic_jamabandi_emblem.jpg"
              alt="Jamabandi Haryana"
              className="h-8 w-8 shrink-0 rounded-lg border border-[var(--color-outline)] object-cover"
            />
            <span className="font-display truncate text-base font-bold tracking-tight text-[var(--color-primary)] sm:text-lg">
              {strings.appTitle}
            </span>
          </button>

          {/* Center: Desktop Primary Navigation */}
          <nav aria-label="Primary" className="hidden items-center gap-1 md:flex">
            {navItems.map((item) => {
              const Icon = item.icon;
              const isActive = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  data-testid={`nav-${item.id}`}
                  onClick={() => onSelectTab(item.id)}
                  className={`flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium transition-colors ${
                    isActive
                      ? 'bg-[var(--color-primary-container)] text-[var(--color-on-primary-container)]'
                      : 'text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)] hover:text-[var(--color-on-surface)]'
                  }`}
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </nav>

          {/* Right: Two compact utility actions */}
          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              data-testid="nav-stamp-calc"
              onClick={onOpenStampCalculator}
              aria-label={strings.services.stamp_duty.title}
              className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 py-1.5 text-xs font-medium text-[var(--color-on-surface)] transition-colors hover:bg-[var(--color-surface-variant)]"
            >
              <Calculator className="h-3.5 w-3.5 text-[var(--color-secondary)]" />
              <span className="hidden sm:inline">{strings.services.stamp_duty.title}</span>
            </button>
            <button
              type="button"
              data-testid="lang-toggle-btn"
              onClick={onToggleLanguage}
              className="inline-flex items-center rounded-lg border border-[var(--color-outline)] bg-[var(--color-primary-container)] px-2.5 py-1.5 text-xs font-semibold text-[var(--color-on-primary-container)] transition-colors hover:opacity-90"
            >
              {strings.languageToggleLabel}
            </button>
          </div>
        </div>
      </header>

      {/* Mobile Bottom Navigation Bar */}
      <nav
        aria-label="Mobile Primary"
        className="fixed inset-x-0 bottom-0 z-30 border-t border-[var(--color-outline)] bg-[var(--color-surface)] md:hidden"
      >
        <div className="mx-auto flex max-w-lg items-center justify-around px-1 py-1.5">
          {navItems.map((item) => {
            const Icon = item.icon;
            const isActive = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                data-testid={`mobile-nav-${item.id}`}
                onClick={() => onSelectTab(item.id)}
                className={`flex min-w-0 flex-1 flex-col items-center gap-0.5 rounded-lg py-1 text-[11px] font-medium transition-colors ${
                  isActive
                    ? 'text-[var(--color-primary)]'
                    : 'text-[var(--color-on-surface-variant)]'
                }`}
              >
                <span
                  className={`flex h-7 w-12 items-center justify-center rounded-full transition-colors ${
                    isActive ? 'bg-[var(--color-primary-container)]' : ''
                  }`}
                >
                  <Icon className="h-4 w-4" />
                </span>
                <span className="truncate">{item.label}</span>
              </button>
            );
          })}
        </div>
      </nav>
    </>
  );
}
