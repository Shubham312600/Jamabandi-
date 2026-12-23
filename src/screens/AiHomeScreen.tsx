import { useEffect, useRef, useState } from 'react';
import {
  ArrowRight,
  Check,
  FileText,
  History,
  Paperclip,
  Sparkles,
  X,
} from 'lucide-react';
import { AiRobotAvatar, SoftBlueBackgroundCurve } from '../components/JamabandiHomeArtwork.tsx';
import type { AppLanguage, PortalSectionId, SavedRecord } from '../shared/types.ts';
import type { AiStatusResponse } from '../shared/aiTypes.ts';

interface AiHomeScreenProps {
  language: AppLanguage;
  vaultRecords: SavedRecord[];
  onOpenAiChat: (opts?: {
    draft?: string;
    persona?: 'land_guide' | 'simple_citizen';
    autoFocus?: boolean;
    openAttachmentPicker?: boolean;
  }) => void;
  onOpenAiNakal?: () => void;
  onOpenAiCompare?: () => void;
  onOpenAiTools?: () => void;
  onOpenSmartFetch?: (section: PortalSectionId) => void;
  onOpenWebPortal?: () => void;
  onOpenLandGuide?: () => void;
  onOpenVaultRecord: (recordId: string) => void;
}

function formatActivityDate(millis: number): string {
  try {
    return new Date(millis).toLocaleString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });
  } catch {
    return '';
  }
}

export function AiHomeScreen({
  language,
  vaultRecords,
  onOpenAiChat,
  onOpenVaultRecord,
}: AiHomeScreenProps) {
  const isHindi = language === 'hi';
  const [draft, setDraft] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [showAllActivity, setShowAllActivity] = useState(false);
  const [robotCelebrate, setRobotCelebrate] = useState(false);
  const [namasteToast, setNamasteToast] = useState<string | null>(null);
  const [sonarBurstId, setSonarBurstId] = useState(0);
  const [sendLaunchId, setSendLaunchId] = useState(0);
  const [skyRipples, setSkyRipples] = useState<Array<{ id: number; x: number; y: number }>>([]);
  const robotTapsRef = useRef<{ count: number; lastAt: number }>({ count: 0, lastAt: 0 });
  const celebrateTimerRef = useRef<number | null>(null);
  const [aiStatus, setAiStatus] = useState<{ label: string; state: 'checking' | 'online' | 'offline' }>({
    label: isHindi ? 'जांच...' : 'Checking',
    state: 'checking',
  });

  useEffect(() => {
    return () => {
      if (celebrateTimerRef.current !== null) {
        window.clearTimeout(celebrateTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    let active = true;
    fetch('/api/ai/status')
      .then((res) => (res.ok ? res.json() : null))
      .then((data: AiStatusResponse | null) => {
        if (!active) return;
        if (data?.available) {
          setAiStatus({ label: isHindi ? 'ऑनलाइन' : 'Online', state: 'online' });
        } else {
          setAiStatus({ label: isHindi ? 'अनुपलब्ध' : 'Unavailable', state: 'offline' });
        }
      })
      .catch(() => {
        if (!active) return;
        setAiStatus({ label: isHindi ? 'ऑफ़लाइन' : 'Offline', state: 'offline' });
      });
    return () => {
      active = false;
    };
  }, [isHindi]);

  useEffect(() => {
    if (!showAllActivity) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setShowAllActivity(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [showAllActivity]);

  const activeRecords = vaultRecords.filter((rec) => rec.trashedAtMillis == null);
  const recentRecords = activeRecords.slice(0, 3);
  const canSend = draft.trim().length > 0 && !isSubmitting;

  const handleComposerSend = () => {
    const trimmed = draft.trim();
    if (!trimmed || isSubmitting) return;
    setSendLaunchId((id) => id + 1);
    setIsSubmitting(true);
    setDraft('');
    onOpenAiChat({ draft: trimmed, autoFocus: true });
    setIsSubmitting(false);
  };

  const handleRobotTap = (e: React.MouseEvent | React.KeyboardEvent) => {
    e.stopPropagation();
    const now = Date.now();
    if (now - robotTapsRef.current.lastAt > 1400) {
      robotTapsRef.current = { count: 1, lastAt: now };
    } else {
      robotTapsRef.current = { count: robotTapsRef.current.count + 1, lastAt: now };
    }
    if (robotTapsRef.current.count >= 3) {
      robotTapsRef.current = { count: 0, lastAt: 0 };
      setRobotCelebrate(false);
      window.setTimeout(() => setRobotCelebrate(true), 10);
      setNamasteToast(
        isHindi ? 'नमस्ते! आज क्या भूमि रिकॉर्ड देखें?' : 'Namaste! Ready to explore your land records.',
      );
      if (celebrateTimerRef.current !== null) window.clearTimeout(celebrateTimerRef.current);
      celebrateTimerRef.current = window.setTimeout(() => {
        setNamasteToast(null);
        setRobotCelebrate(false);
      }, 2600);
    }
  };

  const handleSkyDoubleClick = (e: React.MouseEvent<HTMLDivElement>) => {
    if (e.target !== e.currentTarget) return;
    const rect = e.currentTarget.getBoundingClientRect();
    const ripple = {
      id: Date.now(),
      x: e.clientX - rect.left,
      y: e.clientY - rect.top,
    };
    setSkyRipples((prev) => [...prev.slice(-2), ripple]);
    window.setTimeout(() => {
      setSkyRipples((prev) => prev.filter((item) => item.id !== ripple.id));
    }, 900);
  };

  const renderActivityRow = (rec: SavedRecord) => {
    const details = [
      rec.village ? (isHindi ? `गांव: ${rec.village}` : `Village: ${rec.village}`) : null,
      formatActivityDate(rec.savedAtMillis),
    ]
      .filter(Boolean)
      .join(' • ');

    return (
      <button
        key={rec.id}
        type="button"
        onClick={() => {
          setShowAllActivity(false);
          onOpenVaultRecord(rec.id);
        }}
        className="flex w-full items-center gap-3 rounded-[18px] border border-[#DCF0FA] bg-[#F1F9FF] px-3 py-2.5 text-left transition-colors hover:border-[#A8D9F6] hover:bg-[#E7F5FE] active:scale-[0.99] dark:border-[#1E3B63] dark:bg-[#112A4A] dark:hover:bg-[#16345B]"
      >
        <span
          aria-hidden="true"
          className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#0EB05B] text-white shadow-[0_2px_8px_rgba(14,176,91,0.28)]"
        >
          <Check className="h-5 w-5 stroke-[2.8]" />
        </span>

        <div className="min-w-0 flex-1">
          <p className="truncate text-[14.5px] font-bold leading-snug text-[#003C71] dark:text-white">
            {rec.title}
          </p>
          <p className="truncate text-[12px] font-medium text-[#376385] dark:text-[#A9C6E4]">
            {details}
          </p>
        </div>

        <span
          aria-hidden="true"
          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full border border-[#B5E0FA] bg-[#CFEBFD] text-[#007CE0] dark:border-[#2B5889] dark:bg-[#183C66] dark:text-[#66C4FF]"
        >
          <FileText className="h-[18px] w-[18px] fill-[#007CE0]/15" />
        </span>
      </button>
    );
  };

  return (
    <div
      onDoubleClick={handleSkyDoubleClick}
      className="relative flex min-h-[calc(100dvh-64px)] flex-col overflow-x-clip bg-gradient-to-b from-[#D7F0FD] via-[#E5F6FE] to-[#DCF2FD] pb-[152px] dark:from-[#06152B] dark:via-[#081D3A] dark:to-[#071831] lg:pb-[96px]"
    >
      <SoftBlueBackgroundCurve />

      {/* Discoverable double-click sky ripple Easter egg */}
      {skyRipples.map((r) => (
        <span
          key={r.id}
          aria-hidden="true"
          style={{ left: `${r.x}px`, top: `${r.y}px` }}
          className="animate-sky-ripple pointer-events-none fixed z-0 h-28 w-28 rounded-full border-2 border-white/70 bg-[#52EEFF]/15"
        />
      ))}

      <div className="relative z-10 mx-auto w-full max-w-xl flex-1 space-y-3.5 px-3 pt-3 sm:px-4">
        {/* 1. Jamabandi AI Assistant Card */}
        <button
          type="button"
          data-testid="home-ai-assistant-card"
          aria-label={isHindi ? 'जमाबंदी AI सहायक खोलें' : 'Open Jamabandi AI Assistant'}
          onClick={() => onOpenAiChat({ autoFocus: false })}
          className="animate-card-enter btn-press flex w-full items-center gap-2.5 rounded-[24px] border border-[#C6E4F5] bg-white/95 px-3 py-3 text-left shadow-[0_6px_22px_rgba(14,82,135,0.08)] backdrop-blur-sm hover:border-[#9DD4F4] dark:border-[#1E3B63] dark:bg-[#0D2140]/95 sm:gap-3.5 sm:px-3.5"
        >
          <span
            role="presentation"
            onClick={handleRobotTap}
            className="shrink-0 cursor-pointer"
          >
            <AiRobotAvatar
              className="h-[72px] w-[72px] sm:h-[88px] sm:w-[88px]"
              celebrate={robotCelebrate}
            />
          </span>

          <div className="min-w-0 flex-1 py-0.5">
            <div className="flex items-center justify-between gap-1.5">
              <h2 className="font-display whitespace-nowrap text-[14.5px] font-bold leading-tight tracking-[-0.02em] text-[#003C71] dark:text-white sm:text-[18.5px] sm:tracking-[-0.01em]">
                {isHindi ? 'जमाबंदी AI सहायक' : 'Jamabandi AI Assistant'}
              </h2>
              <span
                role="presentation"
                data-testid="home-ai-status-chip"
                onClick={(e) => {
                  e.stopPropagation();
                  setSonarBurstId((id) => id + 1);
                }}
                className={`relative inline-flex shrink-0 cursor-pointer items-center gap-1 rounded-full border px-2 py-0.5 text-[10.5px] font-semibold sm:gap-1.5 sm:px-2.5 sm:text-[11.5px] ${
                  aiStatus.state === 'online'
                    ? 'border-[#BCEBD0] bg-[#D9F8E5] text-[#0E8F47]'
                    : aiStatus.state === 'checking'
                      ? 'border-[#CFE4F6] bg-[#E8F5FE] text-[#1A5888] dark:border-[#2C4E78] dark:bg-[#173359] dark:text-[#CBE6FF]'
                      : 'border-[#F2C7CB] bg-[#FDEEEF] text-[#B8323E] dark:border-[#5D2930] dark:bg-[#3B181E] dark:text-[#F9B7BE]'
                }`}
              >
                <span className="relative flex h-2 w-2 items-center justify-center sm:h-2.5 sm:w-2.5">
                  {sonarBurstId > 0 && (
                    <span
                      key={sonarBurstId}
                      aria-hidden="true"
                      className={`animate-sonar-ring pointer-events-none absolute inset-0 rounded-full ${
                        aiStatus.state === 'online'
                          ? 'bg-[#12B75A]'
                          : aiStatus.state === 'checking'
                            ? 'bg-[#2C8CE0]'
                            : 'bg-[#D9535D]'
                      }`}
                    />
                  )}
                  <span
                    aria-hidden="true"
                    className={`h-2 w-2 rounded-full sm:h-2.5 sm:w-2.5 ${
                      aiStatus.state === 'online'
                        ? 'bg-[#12B75A]'
                        : aiStatus.state === 'checking'
                          ? 'bg-[#2C8CE0]'
                          : 'bg-[#D9535D]'
                    }`}
                  />
                </span>
                {aiStatus.label}
              </span>
            </div>

            <p className="mt-1 text-[12.5px] font-medium leading-[1.35] text-[#0A4675] dark:text-[#BDD7F2] sm:mt-1.5 sm:text-[14px]">
              {isHindi
                ? 'हिंदी, अंग्रेज़ी या हिंग्लिश में अपने भूमि रिकॉर्ड के बारे में पूछें'
                : 'Ask anything about your land records in Hindi, English or Hinglish'}
            </p>
          </div>
        </button>

        {/* 2. Recent Activity Card (directly below AI Assistant) */}
        <section
          data-testid="home-recent-activity"
          style={{ animationDelay: '70ms' }}
          className="animate-card-enter rounded-[24px] border border-[#C6E4F5] bg-white/95 p-3.5 shadow-[0_6px_22px_rgba(14,82,135,0.08)] backdrop-blur-sm dark:border-[#1E3B63] dark:bg-[#0D2140]/95"
        >
          <div className="mb-2.5 flex items-center justify-between gap-2 px-0.5">
            <div className="flex items-center gap-2">
              <History
                className="h-[22px] w-[22px] text-[#007CE0] dark:text-[#55BEFF]"
                aria-hidden="true"
              />
              <h2 className="font-display text-[17px] font-bold tracking-[-0.01em] text-[#003C71] dark:text-white">
                {isHindi ? 'हाल की गतिविधि' : 'Recent Activity'}
              </h2>
            </div>

            <button
              type="button"
              data-testid="home-recent-view-all"
              onClick={() => setShowAllActivity(true)}
              className="inline-flex items-center gap-1 rounded-lg px-1.5 py-1 text-[13.5px] font-bold text-[#007CE0] transition-colors hover:bg-[#EAF5FE] dark:text-[#55BEFF] dark:hover:bg-[#173359]"
            >
              <span>{isHindi ? 'सभी देखें' : 'View All'}</span>
              <ArrowRight className="h-4 w-4 stroke-[2.5]" aria-hidden="true" />
            </button>
          </div>

          {recentRecords.length === 0 ? (
            <p className="rounded-[18px] border border-[#E1F1FA] bg-[#F4FAFF] px-3.5 py-3 text-[13px] font-medium text-[#477191] dark:border-[#1E3B63] dark:bg-[#112A4A] dark:text-[#A9C6E4]">
              {isHindi ? 'अभी कोई हालिया गतिविधि नहीं है' : 'No recent activity yet'}
            </p>
          ) : (
            <div className="space-y-2">{recentRecords.map(renderActivityRow)}</div>
          )}
        </section>
      </div>

      {/* 3. Fixed Bottom AI Query Composer above 4-item Bottom Navigation */}
      <div
        data-testid="home-ai-composer"
        className="fixed inset-x-0 bottom-[74px] z-20 px-3 pb-1.5 pt-1 lg:bottom-4"
      >
        <div className="mx-auto flex max-w-xl items-center gap-2.5">
          <button
            type="button"
            data-testid="home-composer-attach"
            aria-label={isHindi ? 'फ़ाइल संलग्न करें' : 'Attach document'}
            onClick={() => onOpenAiChat({ openAttachmentPicker: true })}
            className="flex h-[50px] w-[50px] shrink-0 items-center justify-center rounded-full border border-[#C6E4F5] bg-white/95 text-[#007CE0] shadow-[0_4px_16px_rgba(14,82,135,0.1)] transition-colors hover:bg-[#F2FAFF] active:scale-95 dark:border-[#244670] dark:bg-[#102747] dark:text-[#55BEFF]"
          >
            <Paperclip className="h-[22px] w-[22px] -rotate-12" aria-hidden="true" />
          </button>

          <div className="flex h-[52px] min-w-0 flex-1 items-center rounded-full border border-[#BEE0F4] bg-white/95 pl-5 pr-1.5 shadow-[0_4px_18px_rgba(14,82,135,0.1)] focus-within:border-[#3AA4ED] dark:border-[#244670] dark:bg-[#102747]">
            <input
              type="text"
              data-testid="home-composer-input"
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  handleComposerSend();
                }
              }}
              placeholder={
                isHindi
                  ? 'खेवट, नकल, ज़मीन के बारे में पूछें...'
                  : 'Ask about Khewat, Nakal, Land...'
              }
              className="min-w-0 flex-1 bg-transparent text-[14.5px] font-medium text-[#003C71] placeholder-[#6B8AA3] focus:outline-none dark:text-white dark:placeholder-[#89A8C7]"
            />

            <button
              type="button"
              data-testid="home-composer-send"
              aria-label={isHindi ? 'AI को भेजें' : 'Send to AI'}
              disabled={!canSend}
              onClick={handleComposerSend}
              className="btn-press flex h-[42px] w-[42px] shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-[#1B9BF7] to-[#0069D9] text-white shadow-[0_4px_12px_rgba(0,105,217,0.34)] hover:brightness-105 disabled:cursor-not-allowed disabled:opacity-55"
            >
              <ArrowRight
                key={sendLaunchId}
                className={`h-5 w-5 stroke-[2.6] ${sendLaunchId > 0 ? 'animate-send-launch' : ''}`}
                aria-hidden="true"
              />
            </button>
          </div>
        </div>
      </div>

      {/* View All Activity Modal (real persisted records only) */}
      {showAllActivity && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
          aria-label={isHindi ? 'हाल की गतिविधि' : 'Recent Activity'}
        >
          <div
            className="animate-backdrop-in fixed inset-0 bg-[#051B36]/45 backdrop-blur-[1px]"
            onClick={() => setShowAllActivity(false)}
          />
          <div className="animate-modal-in relative z-10 flex max-h-[78vh] w-full max-w-md flex-col overflow-hidden rounded-[24px] border border-[#C6E4F5] bg-white shadow-2xl dark:border-[#1E3B63] dark:bg-[#0D2140]">
            <div className="flex items-center justify-between border-b border-[#DCEEF9] px-4 py-3.5 dark:border-[#1E3B63]">
              <div className="flex items-center gap-2">
                <History className="h-5 w-5 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                <h2 className="font-display text-base font-bold text-[#003C71] dark:text-white">
                  {isHindi ? 'सभी हाल की गतिविधि' : 'All Recent Activity'}
                </h2>
              </div>
              <button
                type="button"
                aria-label={isHindi ? 'बंद करें' : 'Close'}
                onClick={() => setShowAllActivity(false)}
                className="flex h-8 w-8 items-center justify-center rounded-full text-[#376385] hover:bg-[#EAF5FE] dark:text-[#A9C6E4] dark:hover:bg-white/10"
              >
                <X className="h-4.5 w-4.5" aria-hidden="true" />
              </button>
            </div>

            <div className="flex-1 space-y-2 overflow-y-auto p-4">
              {activeRecords.length === 0 ? (
                <div className="flex flex-col items-center justify-center gap-2 py-8 text-center">
                  <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#E5F4FE] text-[#007CE0] dark:bg-[#17355B] dark:text-[#55BEFF]">
                    <History className="h-6 w-6" aria-hidden="true" />
                  </span>
                  <p className="text-sm font-bold text-[#003C71] dark:text-white">
                    {isHindi ? 'अभी कोई गतिविधि नहीं है' : 'No recent activity yet'}
                  </p>
                  <p className="max-w-xs text-xs text-[#477191] dark:text-[#A9C6E4]">
                    {isHindi
                      ? 'जब आप कोई नकल निकालेंगे या रिकॉर्ड सहेजेंगे, वह यहाँ दिखाई देगा।'
                      : 'Fetched Nakals and saved records will appear here automatically.'}
                  </p>
                </div>
              ) : (
                activeRecords.map(renderActivityRow)
              )}
            </div>
          </div>
        </div>
      )}

      {namasteToast && (
        <div
          role="status"
          data-testid="robot-easter-toast"
          className="animate-toast-in fixed left-1/2 top-[76px] z-40 flex max-w-[90vw] -translate-x-1/2 items-center gap-2 rounded-full border border-[#8AD1F6] bg-white/95 px-4 py-1.5 text-xs font-bold text-[#003C71] shadow-[0_8px_24px_rgba(14,82,135,0.18)] backdrop-blur-md dark:border-[#2B5889] dark:bg-[#0D2140]/95 dark:text-white"
        >
          <Sparkles className="h-3.5 w-3.5 shrink-0 text-[#007CE0]" aria-hidden="true" />
          <span className="truncate">{namasteToast}</span>
        </div>
      )}
    </div>
  );
}
