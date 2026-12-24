import { useEffect, useRef, useState } from 'react';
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
import { HaryanaBlueEmblem } from './JamabandiHomeArtwork.tsx';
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
  const [emblemCelebrate, setEmblemCelebrate] = useState(false);
  const [easterToast, setEasterToast] = useState<string | null>(null);
  const emblemTapsRef = useRef<{ count: number; lastAt: number }>({ count: 0, lastAt: 0 });
  const easterTimerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (easterTimerRef.current !== null) {
        window.clearTimeout(easterTimerRef.current);
      }
    };
  }, []);

  const handleEmblemBrandClick = () => {
    const now = Date.now();
    if (now - emblemTapsRef.current.lastAt > 1800) {
      emblemTapsRef.current = { count: 1, lastAt: now };
    } else {
      emblemTapsRef.current = { count: emblemTapsRef.current.count + 1, lastAt: now };
    }

    if (emblemTapsRef.current.count >= 5) {
      emblemTapsRef.current = { count: 0, lastAt: 0 };
      setEmblemCelebrate(false);
      window.setTimeout(() => setEmblemCelebrate(true), 10);
      setEasterToast(
        strings.navHomeTab === 'होम'
          ? 'जमाबंदी v3.0.8 • हरियाणा भूमि रिकॉर्ड सहायक'
          : 'Jamabandi v3.0.8 • Independent Land Record Companion',
      );
      if (easterTimerRef.current !== null) window.clearTimeout(easterTimerRef.current);
      easterTimerRef.current = window.setTimeout(() => {
        setEasterToast(null);
        setEmblemCelebrate(false);
      }, 2800);
    }
    onSelectTab('home');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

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
      <header className="no-print sticky top-0 z-30 overflow-hidden border-b border-[#C6E4F5]/75 bg-gradient-to-r from-[#D5F0FD] via-[#DDF3FF] to-[#CBEBFB] text-[#003C71] shadow-[0_2px_10px_rgba(14,82,135,0.06)] dark:border-[#1E3B63] dark:from-[#061830] dark:via-[#082242] dark:to-[#0A2C52] dark:text-white">
        {/* Scenic green agricultural field backdrop integrated seamlessly on the right side */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-y-0 right-0 w-[52%] max-w-[300px] overflow-hidden [mask-image:linear-gradient(to_right,transparent_0%,rgba(0,0,0,0.45)_38%,black_78%)] [-webkit-mask-image:linear-gradient(to_right,transparent_0%,rgba(0,0,0,0.45)_38%,black_78%)] lg:w-[260px]"
        >
          <img
            src="/assets/images/img_hero_land_records.jpg"
            alt=""
            className="h-full w-full scale-125 object-cover object-[76%_54%] saturate-[1.3] brightness-[1.03] dark:opacity-30"
          />
          <div className="animate-farmland-shimmer pointer-events-none absolute inset-y-0 left-0 w-24 bg-gradient-to-r from-transparent via-white/45 to-transparent" />
          <div className="absolute inset-0 bg-gradient-to-b from-[#D5F0FD]/35 via-transparent to-[#4B9F3B]/15 dark:from-[#061830]/55 dark:to-transparent" />
        </div>

        <div className="relative z-10 mx-auto flex h-16 max-w-7xl items-center gap-1.5 px-2.5 sm:gap-2.5 sm:px-4">
          {/* 1. Hamburger menu button (opens left drawer without reloading portal iframe) */}
          <button
            type="button"
            data-testid="header-menu-btn"
            aria-label={strings.openMenuDesc}
            onClick={() => setIsDrawerOpen(true)}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-[#003C71] transition-colors hover:bg-[#007CE0]/10 active:bg-[#007CE0]/20 dark:text-white dark:hover:bg-white/10"
          >
            <Menu className="h-[23px] w-[23px] stroke-[2.3]" aria-hidden="true" />
          </button>

          {/* 2. Blue civic emblem + 3. Thin vertical blue divider + 4. Two-line title */}
          <button
            type="button"
            data-testid="header-brand-btn"
            onClick={handleEmblemBrandClick}
            className="btn-press flex min-w-0 flex-1 items-center gap-2 rounded-lg py-1 text-left transition-opacity hover:opacity-90 sm:gap-2.5"
          >
            <HaryanaBlueEmblem className="h-10 w-10 shrink-0 sm:h-11 sm:w-11" celebrate={emblemCelebrate} />

            <span aria-hidden="true" className="h-8 w-[1.5px] shrink-0 rounded-full bg-[#1C92EA]/80 dark:bg-[#55BEFF]/60" />

            <span className="min-w-0 flex-1">
              <span className="font-display block truncate text-[18px] font-bold leading-[1.1] tracking-[-0.01em] text-[#003C71] dark:text-white sm:text-[19px]">
                {strings.appTitle}
              </span>
              <span className="block truncate text-[10.5px] font-medium leading-tight text-[#0A3E6C] dark:text-[#C8E4FF] sm:text-[11px]">
                {strings.headerSubtitle}
              </span>
            </span>
          </button>

          {/* Desktop Primary Navigation (exact 4 tabs) */}
          <nav aria-label="Primary" className="hidden h-full items-center gap-1 lg:flex">
            {primaryTabs.map((item) => {
              const Icon = item.icon;
              const isActive = item.id === 'home' ? (activeTab === 'home' || activeTab === 'ai') : activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  data-testid={`nav-${item.id}`}
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => onSelectTab(item.id)}
                  className={`flex h-10 items-center gap-2 whitespace-nowrap rounded-xl px-3.5 text-sm font-semibold transition-all ${
                    isActive
                      ? 'border border-[#B3DDF7] bg-white/95 text-[#007CE0] shadow-sm dark:border-[#2B6BA8] dark:bg-[#0E315C] dark:text-[#66C4FF]'
                      : 'text-[#0A3E6C] hover:bg-white/60 dark:text-[#C2D6F0] dark:hover:bg-white/10'
                  }`}
                >
                  <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </nav>

          {/* 5. Circular white Home icon button + 6. Circular white Notification Bell */}
          <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
            <button
              type="button"
              data-testid="header-home-btn"
              aria-label={strings.navHomeTab}
              onClick={() => {
                onSelectTab('home');
                window.scrollTo({ top: 0, behavior: 'smooth' });
              }}
              className="flex h-10 w-10 items-center justify-center rounded-full border border-white bg-white/95 text-[#007CE0] shadow-[0_3px_12px_rgba(0,60,113,0.18)] transition-transform hover:brightness-105 active:scale-95 dark:border-[#2D5584] dark:bg-[#0F2747]/95 dark:text-[#55BEFF]"
            >
              <Home className="h-[21px] w-[21px] fill-[#007CE0] dark:fill-[#55BEFF]" aria-hidden="true" />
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
              className="relative flex h-10 w-10 items-center justify-center rounded-full border border-white bg-white/95 text-[#007CE0] shadow-[0_3px_12px_rgba(0,60,113,0.18)] transition-transform hover:brightness-105 active:scale-95 dark:border-[#2D5584] dark:bg-[#0F2747]/95 dark:text-[#55BEFF]"
            >
              <Bell className="h-[21px] w-[21px] fill-[#007CE0] dark:fill-[#55BEFF]" aria-hidden="true" />
              {badgeText && (
                <span
                  data-testid="header-notifications-badge"
                  className="absolute -right-0.5 -top-0.5 flex min-w-[18px] items-center justify-center rounded-full border border-white bg-[#E53935] px-1 text-[10px] font-bold leading-[16px] text-white shadow-sm"
                >
                  {badgeText}
                </span>
              )}
            </button>
          </div>
        </div>
      </header>

      {/* Slide-out Navy Navigation Drawer (matches Android JamabandiSwipeDrawerOverlay) */}
      {isDrawerOpen && (
        <div className="no-print fixed inset-0 z-50 flex" role="dialog" aria-modal="true" aria-label={strings.appTitle}>
          <div
            className="animate-backdrop-in fixed inset-0 bg-[#030E21]/60 backdrop-blur-[1px]"
            onClick={() => setIsDrawerOpen(false)}
          />
          <aside className="animate-drawer-in relative z-10 flex h-full w-80 max-w-[84vw] flex-col border-r border-[#13D9F2]/40 bg-gradient-to-b from-[#041C47] via-[#062E70] to-[#073B82] text-white shadow-2xl">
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
                    const isActive = item.id === 'home' ? (activeTab === 'home' || activeTab === 'ai') : activeTab === item.id;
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
                  onClick={() => handleDrawerNav('home')}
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
            className="animate-backdrop-in fixed inset-0 bg-[#030E21]/55 backdrop-blur-[1px]"
            onClick={() => setIsNotificationsOpen(false)}
          />
          <div className="animate-modal-in relative z-10 w-full max-w-sm overflow-hidden rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] shadow-2xl">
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

      {/* Crisp White Rounded Bottom Navigation Bar — Exact 4 equal-width tabs: Home | Smart Fetch | Web Portal | Settings */}
      <nav
        aria-label="Mobile Primary"
        className="no-print fixed inset-x-0 bottom-0 z-30 px-2.5 pb-1.5 lg:hidden"
      >
        <div className="mx-auto flex h-[62px] max-w-lg items-center rounded-[22px] border border-[#C6E4F5] bg-white/95 px-1.5 shadow-[0_-4px_20px_rgba(14,82,135,0.08)] backdrop-blur-md dark:border-[#1E3B63] dark:bg-[#0C1E3C]/95">
          {primaryTabs.map((item, idx) => {
            const Icon = item.icon;
            const isActive = item.id === 'home' ? (activeTab === 'home' || activeTab === 'ai') : activeTab === item.id;
            const showDivider = idx < primaryTabs.length - 1;
            return (
              <div key={item.id} className="flex h-full min-w-0 flex-1 items-center">
                <button
                  type="button"
                  data-testid={`mobile-nav-${item.id}`}
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => {
                    onSelectTab(item.id);
                    if (item.id === 'home') {
                      window.scrollTo({ top: 0, behavior: 'smooth' });
                    }
                  }}
                  className={`relative flex h-full min-w-0 flex-1 flex-col items-center justify-center gap-0.5 rounded-2xl px-1 text-[11px] transition-colors ${
                    isActive
                      ? 'font-bold text-[#007CE0] dark:text-[#55BEFF]'
                      : 'font-semibold text-[#0A3D6E] hover:bg-[#F2FAFF] dark:text-[#A9C6E4] dark:hover:bg-white/5'
                  }`}
                >
                  <Icon
                    className={`h-[21px] w-[21px] shrink-0 ${
                      isActive && item.id === 'home'
                        ? 'fill-[#007CE0] dark:fill-[#55BEFF]'
                        : isActive && item.id === 'lookup'
                          ? 'fill-[#007CE0] dark:fill-[#55BEFF]'
                          : ''
                    }`}
                    aria-hidden="true"
                  />
                  <span className="truncate">{item.label}</span>
                  {isActive && (
                    <span
                      aria-hidden="true"
                      className="absolute bottom-1 h-[3px] w-12 rounded-full bg-[#007CE0] dark:bg-[#55BEFF]"
                    />
                  )}
                </button>
                {showDivider && (
                  <span
                    aria-hidden="true"
                    className="h-7 w-px shrink-0 bg-[#CFE4F2] dark:bg-[#234368]"
                  />
                )}
              </div>
            );
          })}
        </div>
      </nav>

      {easterToast && (
        <div
          role="status"
          data-testid="emblem-easter-toast"
          className="no-print animate-toast-in fixed left-1/2 top-[72px] z-50 flex max-w-[92vw] -translate-x-1/2 items-center gap-2 rounded-full border border-[#8AD1F6] bg-white/95 px-4 py-1.5 text-xs font-bold text-[#003C71] shadow-[0_8px_24px_rgba(14,82,135,0.18)] backdrop-blur-md dark:border-[#2B5889] dark:bg-[#0D2140]/95 dark:text-white"
        >
          <Sparkles className="h-3.5 w-3.5 shrink-0 text-[#007CE0]" aria-hidden="true" />
          <span className="truncate">{easterToast}</span>
        </div>
      )}
    </>
  );
}
