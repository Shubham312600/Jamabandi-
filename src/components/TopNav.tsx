import { useState } from 'react';
import {
  Bell,
  Calculator,
  Globe,
  Home,
  Landmark,
  Languages,
  Menu,
  Settings,
  Sparkles,
  UserCircle2,
  X,
  Zap,
} from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';

export type WebTab = 'home' | 'portal' | 'lookup' | 'ai' | 'tools' | 'settings';

export interface WebNotificationItem {
  id: string;
  title: string;
  message: string;
  timeLabel: string;
  isRead: boolean;
}

interface TopNavProps {
  activeTab: WebTab;
  strings: AppStrings;
  userEmail?: string | null;
  notifications?: WebNotificationItem[];
  onSelectTab: (tab: WebTab) => void;
  onToggleLanguage: () => void;
  onOpenAccount?: () => void;
  onMarkNotificationsRead?: () => void;
  onClearNotifications?: () => void;
}

function formatBadgeCount(count: number): string | null {
  if (count <= 0) return null;
  return count > 99 ? '99+' : String(count);
}

export function TopNav({
  activeTab,
  strings,
  userEmail,
  notifications = [],
  onSelectTab,
  onToggleLanguage,
  onOpenAccount,
  onMarkNotificationsRead,
  onClearNotifications,
}: TopNavProps) {
  const [emblemFailed, setEmblemFailed] = useState(false);
  const [isDrawerOpen, setIsDrawerOpen] = useState(false);
  const [isNotificationsOpen, setIsNotificationsOpen] = useState(false);

  const unreadCount = notifications.filter((n) => !n.isRead).length;
  const badgeText = formatBadgeCount(unreadCount);

  // Exact 4 bottom-nav tabs matching approved spec: Home | Smart Fetch | Web Portal | Settings
  const primaryTabs: { id: WebTab; label: string; icon: typeof Home }[] = [
    { id: 'home', label: strings.navHomeTab, icon: Home },
    { id: 'lookup', label: strings.navLookup, icon: Zap },
    { id: 'portal', label: strings.navPortal, icon: Globe },
    { id: 'settings', label: strings.navSettings, icon: Settings },
  ];

  const handleOpenNotifications = () => {
    onMarkNotificationsRead?.();
    setIsNotificationsOpen(true);
  };

  const handleDrawerNav = (tab: WebTab) => {
    setIsDrawerOpen(false);
    onSelectTab(tab);
  };

  return (
    <>
      <header className="no-print sticky top-0 z-30 bg-gradient-to-r from-[#041C47] via-[#062E70] to-[#073E8F] text-white shadow-md">
        <div className="mx-auto flex h-16 max-w-7xl items-center gap-1 px-1.5 sm:gap-2 sm:px-4">
          {/* 1. Hamburger menu button (opens left drawer without reloading portal iframe) */}
          <button
            type="button"
            data-testid="header-menu-btn"
            aria-label={strings.openMenuDesc}
            onClick={() => setIsDrawerOpen(true)}
            className="flex h-10 w-9 shrink-0 items-center justify-center rounded-full text-white transition-colors hover:bg-white/10 active:bg-white/20 sm:h-11 sm:w-11"
          >
            <Menu className="h-5 w-5 sm:h-6 sm:w-6" aria-hidden="true" />
          </button>

          {/* 2. Emblem / App mark + 3. Thin vertical divider + 4. Two-line title */}
          <button
            type="button"
            onClick={() => onSelectTab('home')}
            className="flex min-w-0 flex-1 items-center gap-1.5 rounded-lg py-1 text-left transition-opacity hover:opacity-95 sm:gap-2.5"
          >
            <span className="flex h-8 w-8 shrink-0 items-center justify-center overflow-hidden rounded-full border border-[#13D9F2]/55 bg-white/95 sm:h-9 sm:w-9">
              {emblemFailed ? (
                <Landmark className="h-4 w-4 text-[#062E70] sm:h-5 sm:w-5" aria-hidden="true" />
              ) : (
                <img
                  src="/assets/images/ic_jamabandi_emblem.jpg"
                  alt="Jamabandi"
                  referrerPolicy="no-referrer"
                  onError={() => setEmblemFailed(true)}
                  className="h-full w-full object-cover"
                />
              )}
            </span>

            <span aria-hidden="true" className="h-7 w-px shrink-0 bg-white/50 sm:h-8" />

            <span className="min-w-0 flex-1">
              <span className="font-display block truncate text-[16px] font-bold leading-tight text-white sm:text-lg">
                {strings.appTitle}
              </span>
              <span className="block truncate text-[10px] leading-tight text-[#D5E6FF] sm:text-[11px]">
                {strings.headerSubtitle}
              </span>
            </span>
          </button>

          {/* Desktop Primary Navigation (4 tabs matching reference, Tools accessible via drawer or compact action) */}
          <nav aria-label="Primary" className="hidden h-full items-center gap-1 lg:flex">
            {primaryTabs.map((item) => {
              const Icon = item.icon;
              const isActive = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  data-testid={`nav-${item.id}`}
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => onSelectTab(item.id)}
                  className={`flex h-10 items-center gap-2 whitespace-nowrap rounded-xl px-3.5 text-sm font-semibold transition-all ${
                    isActive
                      ? 'border border-white/40 bg-gradient-to-b from-[#13D9F2] via-[#0D9CE0] to-[#0A62C4] text-white shadow-[0_0_16px_rgba(19,217,242,0.38)]'
                      : 'text-[#C2D6F0] hover:bg-white/10 hover:text-white'
                  }`}
                >
                  <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </nav>

          {/* 5. Circular Home icon button + 6. Circular Notification Bell (real unread count only; hidden at 0) */}
          <div className="flex shrink-0 items-center gap-1 sm:gap-1.5">
            <button
              type="button"
              data-testid="header-home-btn"
              aria-label={strings.navHomeTab}
              onClick={() => onSelectTab('home')}
              className="flex h-9 w-9 items-center justify-center rounded-full border border-[#13D9F2]/55 bg-gradient-to-b from-[#1466C4] to-[#0B4899] text-white transition-transform hover:brightness-110 active:scale-95 sm:h-10 sm:w-10"
            >
              <Home className="h-[18px] w-[18px] sm:h-5 sm:w-5" aria-hidden="true" />
            </button>

            <button
              type="button"
              data-testid="header-notifications-btn"
              aria-label={
                badgeText
                  ? `${strings.headerNotificationsDesc} (${badgeText})`
                  : strings.headerNotificationsDesc
              }
              onClick={handleOpenNotifications}
              className="relative flex h-9 w-9 items-center justify-center rounded-full border border-[#13D9F2]/55 bg-gradient-to-b from-[#1466C4] to-[#0B4899] text-white transition-transform hover:brightness-110 active:scale-95 sm:h-10 sm:w-10"
            >
              <Bell className="h-[18px] w-[18px] sm:h-5 sm:w-5" aria-hidden="true" />
              {badgeText && (
                <span
                  data-testid="header-notifications-badge"
                  className="absolute -right-0.5 -top-0.5 flex min-w-[18px] items-center justify-center rounded-full border border-[#041C47] bg-[#E53935] px-1 text-[10px] font-bold leading-[16px] text-white"
                >
                  {badgeText}
                </span>
              )}
            </button>
          </div>
        </div>
        {/* Thin bright cyan bottom divider */}
        <div
          aria-hidden="true"
          className="h-[2px] w-full bg-gradient-to-r from-[#0A66C2] via-[#13D9F2] to-[#0A66C2]"
        />
      </header>

      {/* Slide-out Navy Navigation Drawer (matches Android JamabandiSwipeDrawerOverlay) */}
      {isDrawerOpen && (
        <div className="no-print fixed inset-0 z-50 flex" role="dialog" aria-modal="true" aria-label={strings.appTitle}>
          <div
            className="fixed inset-0 bg-[#030E21]/60 backdrop-blur-[1px]"
            onClick={() => setIsDrawerOpen(false)}
          />
          <aside className="relative z-10 flex h-full w-80 max-w-[84vw] flex-col border-r border-[#13D9F2]/40 bg-gradient-to-b from-[#041C47] via-[#062E70] to-[#073B82] text-white shadow-2xl">
            <div className="flex items-center gap-3 border-b border-[#13D9F2]/35 px-4 py-3.5">
              <span className="flex h-11 w-11 shrink-0 items-center justify-center overflow-hidden rounded-full border border-[#13D9F2]/70 bg-white/95">
                {emblemFailed ? (
                  <Landmark className="h-5 w-5 text-[#062E70]" aria-hidden="true" />
                ) : (
                  <img
                    src="/assets/images/ic_jamabandi_emblem.jpg"
                    alt="Jamabandi"
                    referrerPolicy="no-referrer"
                    onError={() => setEmblemFailed(true)}
                    className="h-10 w-10 rounded-full object-cover"
                  />
                )}
              </span>
              <div className="min-w-0 flex-1">
                <p className="font-display truncate text-base font-bold">{strings.appTitle}</p>
                <p className="truncate text-[11px] text-[#D5E6FF]">{strings.headerSubtitle}</p>
              </div>
              <button
                type="button"
                aria-label={strings.closeMenuDesc}
                onClick={() => setIsDrawerOpen(false)}
                className="flex h-9 w-9 items-center justify-center rounded-full text-white/90 hover:bg-white/10"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto px-3 py-3">
              <p className="px-2.5 pb-1.5 pt-1 text-[10px] font-bold uppercase tracking-wider text-[#8FB8E8]">
                {strings.navHomeTab === 'होम' ? 'पोर्टल' : 'Portal'}
              </p>
              <div className="space-y-0.5">
                {primaryTabs
                  .filter((item) => item.id !== 'settings')
                  .map((item) => {
                    const Icon = item.icon;
                    const isActive = activeTab === item.id;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => handleDrawerNav(item.id)}
                        className={`flex min-h-[48px] w-full items-center gap-2.5 rounded-xl px-1.5 py-1.5 text-left text-sm transition-colors ${
                          isActive
                            ? 'bg-[#13D9F2]/16 font-semibold text-white'
                            : 'font-medium text-[#EAF2FF] hover:bg-white/8'
                        }`}
                      >
                        <span
                          aria-hidden="true"
                          className={`h-6 w-[3px] shrink-0 rounded-full ${
                            isActive ? 'bg-[#13D9F2]' : 'bg-transparent'
                          }`}
                        />
                        <span
                          className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] ${
                            isActive ? 'bg-[#13D9F2]/20 text-[#13D9F2]' : 'bg-white/8 text-[#DCEBFF]'
                          }`}
                        >
                          <Icon className="h-4.5 w-4.5" aria-hidden="true" />
                        </span>
                        <span className="truncate">{item.label}</span>
                      </button>
                    );
                  })}

                <button
                  type="button"
                  data-testid="drawer-ai-btn"
                  onClick={() => handleDrawerNav('ai')}
                  className={`flex min-h-[48px] w-full items-center gap-2.5 rounded-xl px-1.5 py-1.5 text-left text-sm transition-colors ${
                    activeTab === 'ai'
                      ? 'bg-[#13D9F2]/16 font-semibold text-white'
                      : 'font-medium text-[#EAF2FF] hover:bg-white/8'
                  }`}
                >
                  <span
                    aria-hidden="true"
                    className={`h-6 w-[3px] shrink-0 rounded-full ${
                      activeTab === 'ai' ? 'bg-[#13D9F2]' : 'bg-transparent'
                    }`}
                  />
                  <span
                    className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] ${
                      activeTab === 'ai' ? 'bg-[#13D9F2]/20 text-[#13D9F2]' : 'bg-white/8 text-[#DCEBFF]'
                    }`}
                  >
                    <Sparkles className="h-4.5 w-4.5" aria-hidden="true" />
                  </span>
                  <span className="truncate">{strings.navAi}</span>
                </button>
              </div>

              <div className="my-3 h-px bg-[#1E5399]" />

              <p className="px-2.5 pb-1.5 text-[10px] font-bold uppercase tracking-wider text-[#8FB8E8]">
                {strings.navHomeTab === 'होम' ? 'ऐप' : 'App'}
              </p>
              <div className="space-y-0.5">
                {primaryTabs
                  .filter((item) => item.id === 'settings')
                  .map((item) => {
                    const Icon = item.icon;
                    const isActive = activeTab === item.id;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => handleDrawerNav(item.id)}
                        className={`flex min-h-[48px] w-full items-center gap-2.5 rounded-xl px-1.5 py-1.5 text-left text-sm transition-colors ${
                          isActive
                            ? 'bg-[#13D9F2]/16 font-semibold text-white'
                            : 'font-medium text-[#EAF2FF] hover:bg-white/8'
                        }`}
                      >
                        <span
                          aria-hidden="true"
                          className={`h-6 w-[3px] shrink-0 rounded-full ${
                            isActive ? 'bg-[#13D9F2]' : 'bg-transparent'
                          }`}
                        />
                        <span
                          className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] ${
                            isActive ? 'bg-[#13D9F2]/20 text-[#13D9F2]' : 'bg-white/8 text-[#DCEBFF]'
                          }`}
                        >
                          <Icon className="h-4.5 w-4.5" aria-hidden="true" />
                        </span>
                        <span className="truncate">{item.label}</span>
                      </button>
                    );
                  })}

                <button
                  type="button"
                  data-testid="drawer-tools-btn"
                  onClick={() => handleDrawerNav('tools')}
                  className={`flex min-h-[48px] w-full items-center gap-2.5 rounded-xl px-1.5 py-1.5 text-left text-sm transition-colors ${
                    activeTab === 'tools'
                      ? 'bg-[#13D9F2]/16 font-semibold text-white'
                      : 'font-medium text-[#EAF2FF] hover:bg-white/8'
                  }`}
                >
                  <span
                    aria-hidden="true"
                    className={`h-6 w-[3px] shrink-0 rounded-full ${
                      activeTab === 'tools' ? 'bg-[#13D9F2]' : 'bg-transparent'
                    }`}
                  />
                  <span
                    className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] ${
                      activeTab === 'tools' ? 'bg-[#13D9F2]/20 text-[#13D9F2]' : 'bg-white/8 text-[#DCEBFF]'
                    }`}
                  >
                    <Calculator className="h-4.5 w-4.5" aria-hidden="true" />
                  </span>
                  <span className="truncate">{strings.navTools}</span>
                </button>

                {onOpenAccount && (
                  <button
                    type="button"
                    data-testid="topnav-account-btn"
                    onClick={() => {
                      setIsDrawerOpen(false);
                      onOpenAccount();
                    }}
                    className="flex min-h-[48px] w-full items-center gap-2.5 rounded-xl px-1.5 py-1.5 text-left text-sm font-medium text-[#EAF2FF] transition-colors hover:bg-white/8"
                  >
                    <span aria-hidden="true" className="h-6 w-[3px] shrink-0 rounded-full bg-transparent" />
                    <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] bg-white/8 text-[#13D9F2]">
                      <UserCircle2 className="h-4.5 w-4.5" aria-hidden="true" />
                    </span>
                    <span className="truncate">{userEmail || 'Sign in with Google'}</span>
                  </button>
                )}

                <button
                  type="button"
                  data-testid="topnav-language-btn"
                  onClick={onToggleLanguage}
                  className="flex min-h-[48px] w-full items-center gap-2.5 rounded-xl px-1.5 py-1.5 text-left text-sm font-medium text-[#EAF2FF] transition-colors hover:bg-white/8"
                >
                  <span aria-hidden="true" className="h-6 w-[3px] shrink-0 rounded-full bg-transparent" />
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] bg-white/8 text-[#13D9F2]">
                    <Languages className="h-4.5 w-4.5" aria-hidden="true" />
                  </span>
                  <span className="truncate">{strings.languageToggleLabel}</span>
                </button>
              </div>
            </div>

            <div className="border-t border-[#1E5399] px-4 py-3 text-[11px] font-medium tracking-wide text-[#B6D2F2]">
              Haryana Land Records
            </div>
          </aside>
        </div>
      )}

      {/* Real Notifications Modal (honest empty state when 0 alerts — never hardcoded fake badge) */}
      {isNotificationsOpen && (
        <div
          className="no-print fixed inset-0 z-50 flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
          aria-label={strings.notificationsTitle}
        >
          <div
            className="fixed inset-0 bg-[#030E21]/55 backdrop-blur-[1px]"
            onClick={() => setIsNotificationsOpen(false)}
          />
          <div className="relative z-10 w-full max-w-sm overflow-hidden rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] shadow-2xl">
            <div className="flex items-center justify-between border-b border-[var(--color-outline)] px-4 py-3">
              <h2 className="font-display text-base font-bold">{strings.notificationsTitle}</h2>
              <button
                type="button"
                aria-label={strings.notificationsClose}
                onClick={() => setIsNotificationsOpen(false)}
                className="flex h-8 w-8 items-center justify-center rounded-full hover:bg-[var(--color-surface-variant)]"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>

            <div className="max-h-72 overflow-y-auto p-4">
              {notifications.length === 0 ? (
                <div
                  data-testid="notifications-empty-state"
                  className="flex flex-col items-center justify-center gap-2 py-6 text-center"
                >
                  <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[var(--color-primary-container)] text-[var(--color-primary)]">
                    <Bell className="h-6 w-6" aria-hidden="true" />
                  </span>
                  <p className="text-sm font-semibold">{strings.notificationsEmptyTitle}</p>
                  <p className="max-w-xs text-xs text-[var(--color-on-surface-variant)]">
                    {strings.notificationsEmptyBody}
                  </p>
                </div>
              ) : (
                <div className="space-y-2">
                  {notifications.map((item) => (
                    <div
                      key={item.id}
                      className="rounded-xl border border-[var(--color-outline-variant)] bg-[var(--color-background)] p-3"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <p className="truncate text-xs font-bold">{item.title}</p>
                        <span className="shrink-0 text-[10px] text-[var(--color-on-surface-variant)]">
                          {item.timeLabel}
                        </span>
                      </div>
                      <p className="mt-0.5 text-xs text-[var(--color-on-surface-variant)]">
                        {item.message}
                      </p>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="flex items-center justify-end gap-2 border-t border-[var(--color-outline)] px-4 py-2.5">
              {notifications.length > 0 && onClearNotifications && (
                <button
                  type="button"
                  onClick={onClearNotifications}
                  className="rounded-lg px-3 py-1.5 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)]"
                >
                  {strings.notificationsClearAll}
                </button>
              )}
              <button
                type="button"
                onClick={() => setIsNotificationsOpen(false)}
                className="rounded-lg bg-[var(--color-primary)] px-4 py-1.5 text-xs font-semibold text-[var(--color-on-primary)] hover:opacity-95"
              >
                {strings.notificationsClose}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Slim Bottom Navigation Bar — Exact 4 equal-width tabs: Home | Smart Fetch | Web Portal | Settings */}
      <nav
        aria-label="Mobile Primary"
        className="no-print fixed inset-x-0 bottom-0 z-30 bg-gradient-to-b from-[#073E8F] via-[#062E70] to-[#041C47] lg:hidden"
      >
        <div
          aria-hidden="true"
          className="h-[1.5px] w-full bg-gradient-to-r from-[#0A66C2]/65 via-[#13D9F2] to-[#0A66C2]/65"
        />
        <div className="mx-auto flex h-[62px] max-w-lg items-center px-2 py-1.5">
          {primaryTabs.map((item, idx) => {
            const Icon = item.icon;
            const isActive = activeTab === item.id;
            const nextIsActive = idx < primaryTabs.length - 1 && activeTab === primaryTabs[idx + 1].id;
            const showDivider = idx < primaryTabs.length - 1 && !isActive && !nextIsActive;
            return (
              <div key={item.id} className="flex h-full min-w-0 flex-1 items-center">
                <button
                  type="button"
                  data-testid={`mobile-nav-${item.id}`}
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => onSelectTab(item.id)}
                  className={`flex h-full min-w-0 flex-1 flex-col items-center justify-center gap-0.5 rounded-2xl px-1 text-[11px] transition-all ${
                    isActive
                      ? 'border border-white/55 bg-gradient-to-b from-[#13D9F2] via-[#0D9CE0] to-[#0A62C4] font-bold text-white shadow-[0_0_16px_rgba(19,217,242,0.45)]'
                      : 'font-medium text-[#C2D6F0] hover:bg-white/5 hover:text-white'
                  }`}
                >
                  <Icon className="h-[20px] w-[20px] shrink-0" aria-hidden="true" />
                  <span className="truncate">{item.label}</span>
                </button>
                {showDivider && (
                  <span
                    aria-hidden="true"
                    className="mx-0.5 h-7 w-px shrink-0 bg-white/15"
                  />
                )}
              </div>
            );
          })}
        </div>
      </nav>
    </>
  );
}
