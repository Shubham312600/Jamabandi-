import { useState } from 'react';
import { Calculator, Globe, Landmark, Languages, Settings, Sparkles, UserCircle2, Zap } from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';

export type WebTab = 'portal' | 'lookup' | 'ai' | 'tools' | 'settings';

interface TopNavProps {
  activeTab: WebTab;
  strings: AppStrings;
  userEmail?: string | null;
  onSelectTab: (tab: WebTab) => void;
  onToggleLanguage: () => void;
  onOpenAccount?: () => void;
}

export function TopNav({
  activeTab,
  strings,
  userEmail,
  onSelectTab,
  onToggleLanguage,
  onOpenAccount,
}: TopNavProps) {
  const [emblemFailed, setEmblemFailed] = useState(false);

  const navItems: { id: WebTab; label: string; icon: typeof Globe; accent?: boolean }[] = [
    { id: 'portal', label: strings.navPortal, icon: Globe },
    { id: 'lookup', label: strings.navLookup, icon: Zap },
    { id: 'ai', label: strings.navAi, icon: Sparkles, accent: true },
    { id: 'tools', label: strings.navTools, icon: Calculator },
    { id: 'settings', label: strings.navSettings, icon: Settings },
  ];

  return (
    <>
      <header className="no-print sticky top-0 z-30 border-b border-[var(--color-outline)] bg-[var(--color-surface)]/95 backdrop-blur-sm">
        <div className="mx-auto flex h-14 max-w-7xl items-center justify-between gap-8 px-4">
          {/* Zone 1: Brand Identity */}
          <button
            type="button"
            onClick={() => onSelectTab('portal')}
            className="flex min-w-0 items-center gap-2.5 rounded-md py-1 text-left transition-opacity hover:opacity-90"
          >
            {emblemFailed ? (
              <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-[var(--color-outline)] bg-[var(--color-primary-container)] text-[var(--color-primary)]">
                <Landmark className="h-4 w-4" aria-hidden="true" />
              </span>
            ) : (
              <img
                src="/assets/images/ic_jamabandi_emblem.jpg"
                alt="Jamabandi Haryana"
                referrerPolicy="no-referrer"
                onError={() => setEmblemFailed(true)}
                className="h-8 w-8 shrink-0 rounded-lg border border-[var(--color-outline)] object-cover"
              />
            )}
            <span className="font-display whitespace-nowrap shrink-0 text-base font-bold tracking-tight text-[var(--color-primary)] sm:text-lg">
              {strings.appTitle}
            </span>
          </button>

          {/* Zone 2: Desktop Primary Navigation */}
          <nav aria-label="Primary" className="hidden h-full items-stretch gap-2 md:flex">
            {navItems.map((item) => {
              const Icon = item.icon;
              const isActive = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  data-testid={`nav-${item.id}`}
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => onSelectTab(item.id)}
                  className={`relative flex items-center gap-2 whitespace-nowrap shrink-0 px-3.5 text-sm font-semibold transition-colors ${
                    item.accent
                      ? isActive
                        ? 'text-[#0B4A9E] dark:text-[#20C7C2]'
                        : 'text-[#0E7490] hover:text-[#0B4A9E] dark:text-[#20C7C2]'
                      : isActive
                        ? 'text-[var(--color-primary)]'
                        : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
                  }`}
                >
                  {item.accent ? (
                    <span className="flex h-6 w-6 items-center justify-center rounded-full bg-gradient-to-br from-[#0B4A9E] to-[#20C7C2] text-white shadow-sm">
                      <Icon className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                    </span>
                  ) : (
                    <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                  )}
                  <span>{item.label}</span>
                  {isActive && (
                    <span
                      aria-hidden="true"
                      className={`absolute inset-x-2 bottom-0 h-0.5 rounded-t-full ${
                        item.accent ? 'bg-[#20C7C2]' : 'bg-[var(--color-primary)]'
                      }`}
                    />
                  )}
                </button>
              );
            })}
          </nav>

          {/* Zone 3: Quick Account & Language Actions */}
          <div className="flex shrink-0 items-center gap-2">
            {onOpenAccount && (
              <button
                type="button"
                data-testid="topnav-account-btn"
                onClick={onOpenAccount}
                title={userEmail || 'Sign in with Google'}
                className="inline-flex h-8 max-w-[160px] items-center gap-1.5 whitespace-nowrap shrink-0 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-2.5 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:border-[var(--color-primary)] hover:text-[var(--color-primary)]"
              >
                <UserCircle2 className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
                <span className="hidden truncate sm:inline">
                  {userEmail ? userEmail.split('@')[0] : 'Sign in'}
                </span>
              </button>
            )}
            <button
              type="button"
              data-testid="topnav-language-btn"
              onClick={onToggleLanguage}
              className="inline-flex h-8 items-center gap-1.5 whitespace-nowrap shrink-0 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 text-xs font-semibold text-[var(--color-on-surface)] transition-colors hover:border-[var(--color-primary)] hover:text-[var(--color-primary)]"
            >
              <Languages className="h-3.5 w-3.5 text-[var(--color-primary)]" aria-hidden="true" />
              <span>{strings.languageToggleLabel}</span>
            </button>
          </div>
        </div>
      </header>

      {/* Mobile Bottom Navigation Bar */}
      <nav
        aria-label="Mobile Primary"
        className="no-print fixed inset-x-0 bottom-0 z-30 h-16 border-t border-[var(--color-outline)] bg-[var(--color-surface)] md:hidden"
      >
        <div className="mx-auto flex h-full max-w-lg items-center justify-around px-2">
          {navItems.map((item) => {
            const Icon = item.icon;
            const isActive = activeTab === item.id;
            if (item.accent) {
              return (
                <button
                  key={item.id}
                  type="button"
                  data-testid={`mobile-nav-${item.id}`}
                  aria-current={isActive ? 'page' : undefined}
                  aria-label={item.label}
                  onClick={() => onSelectTab(item.id)}
                  className="-mt-4 flex h-12 w-12 shrink-0 flex-col items-center justify-center rounded-full border-2 border-[var(--color-surface)] bg-gradient-to-br from-[#0B4A9E] to-[#20C7C2] text-white shadow-lg transition-transform active:scale-95"
                >
                  <Icon className="h-5 w-5" aria-hidden="true" />
                </button>
              );
            }
            return (
              <button
                key={item.id}
                type="button"
                data-testid={`mobile-nav-${item.id}`}
                aria-current={isActive ? 'page' : undefined}
                onClick={() => onSelectTab(item.id)}
                className={`relative flex h-full min-w-0 flex-1 flex-col items-center justify-center gap-0.5 text-[11px] font-semibold transition-colors ${
                  isActive
                    ? 'text-[var(--color-primary)]'
                    : 'text-[var(--color-on-surface-variant)]'
                }`}
              >
                {isActive && (
                  <span
                    aria-hidden="true"
                    className="absolute top-0 h-0.5 w-10 rounded-b-full bg-[var(--color-primary)]"
                  />
                )}
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span className="truncate">{item.label}</span>
              </button>
            );
          })}
        </div>
      </nav>
    </>
  );
}
