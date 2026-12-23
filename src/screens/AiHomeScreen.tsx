import { useEffect, useState } from 'react';
import {
  ArrowRight,
  BookOpen,
  Calendar,
  CheckCircle2,
  ChevronRight,
  FileSearch,
  FileText,
  Globe,
  History,
  MessageSquareText,
  Paperclip,
  RefreshCw,
  Scale,
  Send,
  ShieldCheck,
  Sparkles,
  User,
  Users,
  X,
  Zap,
} from 'lucide-react';
import { PORTAL_HOME_URL } from '../data/catalog.ts';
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
  onOpenAiNakal: () => void;
  onOpenAiCompare?: () => void;
  onOpenAiTools: () => void;
  onOpenSmartFetch: (section: PortalSectionId) => void;
  onOpenWebPortal: () => void;
  onOpenLandGuide: () => void;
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
  onOpenAiNakal,
  onOpenAiCompare,
  onOpenAiTools,
  onOpenSmartFetch,
  onOpenWebPortal,
  onOpenLandGuide,
  onOpenVaultRecord,
}: AiHomeScreenProps) {
  const isHindi = language === 'hi';
  const [draft, setDraft] = useState('');
  const [showSourceModal, setShowSourceModal] = useState(false);
  const [aiStatus, setAiStatus] = useState<{ label: string; ready: boolean }>({
    label: isHindi ? 'स्थिति जांच रहे हैं' : 'Checking',
    ready: false,
  });

  useEffect(() => {
    let active = true;
    fetch('/api/ai/status')
      .then((res) => (res.ok ? res.json() : null))
      .then((data: AiStatusResponse | null) => {
        if (!active) return;
        if (data?.available) {
          setAiStatus({ label: isHindi ? 'ऑनलाइन' : 'Online', ready: true });
        } else {
          setAiStatus({ label: isHindi ? 'AI सहायक' : 'Assistant', ready: false });
        }
      })
      .catch(() => {
        if (!active) return;
        setAiStatus({ label: isHindi ? 'ऑफ़लाइन' : 'Offline', ready: false });
      });
    return () => {
      active = false;
    };
  }, [isHindi]);

  useEffect(() => {
    if (!showSourceModal) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setShowSourceModal(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [showSourceModal]);

  const handleComposerSend = () => {
    const trimmed = draft.trim();
    setDraft('');
    onOpenAiChat({ draft: trimmed || undefined, autoFocus: !trimmed });
  };

  const recentRecords = vaultRecords.slice(0, 3);

  return (
    <div className="min-h-[calc(100dvh-66px)] bg-gradient-to-b from-[#DCEEFF] via-[#EAF4FF] to-[#E2F0FF] pb-[148px] dark:from-[#061124] dark:via-[#081730] dark:to-[#061124] lg:pb-[92px]">
      <div className="mx-auto max-w-xl space-y-3 px-3 pt-3 sm:px-4">
        {/* 1. Haryana Land-Record Hero Banner */}
        <button
          type="button"
          data-testid="home-hero-banner"
          onClick={() =>
            onOpenAiChat({
              draft: isHindi
                ? 'मैं अपने हरियाणा भूमि अभिलेख कैसे खोजूँ और समझूँ?'
                : 'How can I find and understand my Haryana land records?',
              autoFocus: true,
            })
          }
          className="group relative flex min-h-[108px] w-full items-center gap-3 overflow-hidden rounded-[22px] border border-[#15E0F5]/55 bg-gradient-to-r from-[#041A42] via-[#072D6B] to-[#0A4994] px-3.5 py-3 text-left shadow-[0_8px_24px_rgba(4,28,71,0.28)] transition-transform active:scale-[0.99]"
        >
          {/* Bundled rural Haryana farmland background image */}
          <img
            src="/assets/images/img_hero_land_records.jpg"
            alt=""
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 h-full w-full object-cover opacity-40 transition-transform duration-500 group-hover:scale-105"
          />
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 bg-gradient-to-r from-[#041A42]/92 via-[#072D6B]/80 to-[#07366E]/35"
          />

          {/* Glowing cyan Haryana state outline map vector */}
          <svg
            aria-hidden="true"
            viewBox="0 0 100 112"
            className="relative z-10 h-[78px] w-[70px] shrink-0 drop-shadow-[0_0_10px_rgba(21,224,245,0.72)]"
          >
            <path
              d="M52 7 L60 11 L65 20 L74 22 L76 31 L69 39 L70 50 L74 58 L69 65 L61 65 L62 72 L70 76 L72 86 L65 92 L58 103 L50 101 L46 93 L38 92 L35 84 L41 79 L36 74 L26 70 L20 63 L21 53 L14 48 L8 40 L11 33 L21 31 L30 33 L36 27 L42 22 L47 16 Z"
              fill="rgba(21,224,245,0.22)"
              stroke="#15E0F5"
              strokeWidth="2.8"
              strokeLinejoin="round"
            />
          </svg>

          <div className="relative z-10 min-w-0 flex-1 space-y-1 pr-1">
            <h1 className="font-display text-[18px] font-bold leading-[1.2] text-white sm:text-[20px]">
              {isHindi ? (
                <>
                  आपके भूमि अभिलेख,
                  <br />
                  अब AI के साथ और स्मार्ट
                </>
              ) : (
                <>
                  Your Land Records,
                  <br />
                  Now Smarter with AI
                </>
              )}
            </h1>
            <p className="text-[11.5px] font-medium tracking-wide text-[#CFE8FF]">
              {isHindi ? 'निकालें • समझें • विश्लेषण करें' : 'Fetch • Understand • Analyze'}
            </p>
          </div>
        </button>

        {/* 2. Jamabandi AI Assistant Card + 4 Quick-Action Tiles */}
        <section
          data-testid="home-ai-assistant-card"
          className="rounded-[24px] border border-[#CFE3FA] bg-white/90 p-3 shadow-[0_6px_22px_rgba(10,33,74,0.08)] backdrop-blur-sm dark:border-[#1F3C6B] dark:bg-[#0C1E3C]/95"
        >
          <div className="flex items-center gap-3">
            {/* Friendly offline SVG AI Robot Avatar */}
            <button
              type="button"
              aria-label="Open Jamabandi AI Assistant"
              onClick={() => onOpenAiChat({ autoFocus: false })}
              className="shrink-0 transition-transform active:scale-95"
            >
              <svg
                aria-hidden="true"
                viewBox="0 0 88 88"
                className="h-[68px] w-[68px] drop-shadow-[0_4px_10px_rgba(11,90,194,0.18)]"
              >
                <defs>
                  <radialGradient id="botBg" cx="50%" cy="42%" r="55%">
                    <stop offset="0%" stopColor="#C8F4FF" />
                    <stop offset="100%" stopColor="#EAF4FF" />
                  </radialGradient>
                </defs>
                <circle cx="44" cy="44" r="41" fill="url(#botBg)" stroke="#15E0F5" strokeWidth="2.2" />
                <line x1="44" y1="11" x2="44" y2="21" stroke="#7CB8E8" strokeWidth="3" strokeLinecap="round" />
                <circle cx="44" cy="10" r="3.6" fill="#15E0F5" />
                <rect x="24" y="60" width="40" height="19" rx="9" fill="#FFFFFF" stroke="#B5D4F2" strokeWidth="1.6" />
                <circle cx="44" cy="69" r="3.4" fill="#15E0F5" />
                <rect x="16" y="20" width="56" height="40" rx="17" fill="#FFFFFF" stroke="#9AC5EB" strokeWidth="1.8" />
                <rect x="11" y="34" width="6" height="13" rx="3" fill="#B5D4F2" />
                <rect x="71" y="34" width="6" height="13" rx="3" fill="#B5D4F2" />
                <rect x="22" y="27" width="44" height="23" rx="9" fill="#041A42" />
                <rect x="29" y="35" width="9.5" height="7.5" rx="3.5" fill="#15E0F5" />
                <rect x="49.5" y="35" width="9.5" height="7.5" rx="3.5" fill="#15E0F5" />
              </svg>
            </button>

            <button
              type="button"
              onClick={() => onOpenAiChat({ autoFocus: false })}
              className="min-w-0 flex-1 text-left"
            >
              <div className="flex items-center justify-between gap-2">
                <h2 className="font-display truncate text-[16px] font-bold text-[#0A214A] dark:text-white sm:text-[17px]">
                  {isHindi ? 'जमाबंदी AI सहायक' : 'Jamabandi AI Assistant'}
                </h2>
                <span
                  data-testid="home-ai-status-chip"
                  className={`inline-flex shrink-0 items-center gap-1.5 rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                    aiStatus.ready
                      ? 'bg-[#D5F7E5] text-[#0A6B3A]'
                      : 'bg-[#E3EEFB] text-[#0A214A] dark:bg-[#1A335C] dark:text-[#D5E6FF]'
                  }`}
                >
                  <span
                    aria-hidden="true"
                    className={`h-1.5 w-1.5 rounded-full ${
                      aiStatus.ready ? 'bg-[#0DA85B]' : 'bg-[#0B5AC2]'
                    }`}
                  />
                  {aiStatus.label}
                </span>
              </div>
              <p className="mt-1 text-[12px] leading-snug text-[#476082] dark:text-[#A9C3E5]">
                {isHindi
                  ? 'हिंदी, अंग्रेज़ी या हिंग्लिश में अपने भूमि रिकॉर्ड के बारे में पूछें'
                  : 'Ask anything about your land records in Hindi, English or Hinglish'}
              </p>
            </button>
          </div>

          {/* 4 Equal Quick-Action Tiles */}
          <div className="mt-3 grid grid-cols-4 gap-2">
            {[
              {
                id: 'fetch',
                testId: 'home-action-fetch-nakal',
                label: isHindi ? 'नकल\nनिकालें' : 'Fetch\nNakal',
                icon: FileSearch,
                onClick: () => onOpenSmartFetch('nakal'),
              },
              {
                id: 'read',
                testId: 'home-action-read-nakal',
                label: isHindi ? 'नकल\nपढ़ें' : 'Read\nNakal',
                icon: Sparkles,
                onClick: onOpenAiNakal,
              },
              {
                id: 'compare',
                testId: 'home-action-compare',
                label: isHindi ? 'रिकॉर्ड\nतुलना' : 'Compare\nRecords',
                icon: Scale,
                onClick: onOpenAiCompare ?? onOpenAiNakal,
              },
              {
                id: 'ask',
                testId: 'home-action-ask-ai',
                label: isHindi ? 'AI से\nपूछें' : 'Ask\nAI',
                icon: MessageSquareText,
                onClick: () => onOpenAiChat({ autoFocus: true }),
              },
            ].map((tile) => {
              const Icon = tile.icon;
              return (
                <button
                  key={tile.id}
                  type="button"
                  data-testid={tile.testId}
                  onClick={tile.onClick}
                  className="flex min-h-[76px] flex-col items-center justify-center gap-1 rounded-2xl border border-[#DCEBFC] bg-white px-1 py-2 text-center shadow-[0_2px_8px_rgba(11,90,194,0.06)] transition-all hover:border-[#15E0F5]/70 hover:bg-[#F4FAFF] active:scale-95 dark:border-[#1F3C6B] dark:bg-[#12284E] dark:hover:bg-[#173363]"
                >
                  <Icon className="h-[23px] w-[23px] text-[#0B5AC2] dark:text-[#55B3FF]" aria-hidden="true" />
                  <span className="whitespace-pre-line text-[11px] font-semibold leading-[1.18] text-[#0A214A] dark:text-[#EAF2FF]">
                    {tile.label}
                  </span>
                </button>
              );
            })}
          </div>
        </section>

        {/* 3. Quick Access Card (2x3 Rounded Pill Grid) */}
        <section className="rounded-[22px] border border-[#CFE3FA] bg-white/90 p-3 shadow-[0_4px_18px_rgba(10,33,74,0.06)] dark:border-[#1F3C6B] dark:bg-[#0C1E3C]/95">
          <div className="mb-2.5 flex items-center justify-between">
            <div className="flex items-center gap-1.5">
              <Zap className="h-4.5 w-4.5 fill-[#0B5AC2] text-[#0B5AC2] dark:fill-[#15E0F5] dark:text-[#15E0F5]" aria-hidden="true" />
              <h2 className="font-display text-[15px] font-bold text-[#0A214A] dark:text-white">
                {isHindi ? 'त्वरित पहुंच' : 'Quick Access'}
              </h2>
            </div>
            <button
              type="button"
              onClick={onOpenAiTools}
              className="inline-flex items-center gap-1 rounded-lg px-1.5 py-0.5 text-xs font-semibold text-[#0B5AC2] hover:bg-[#EAF3FF] dark:text-[#55B3FF]"
            >
              <span>{isHindi ? 'सभी देखें' : 'View All'}</span>
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>

          <div className="grid grid-cols-2 gap-2">
            {[
              {
                id: 'khewat',
                label: isHindi ? 'खेवट व खतौनी' : 'Khewat & Khatauni',
                icon: Users,
                onClick: () =>
                  onOpenAiChat({
                    draft: isHindi
                      ? 'खेवट और खतौनी को आसान भाषा में समझाएं।'
                      : 'Explain Khewat and Khatauni in simple terms.',
                    autoFocus: true,
                  }),
              },
              {
                id: 'girdawari',
                label: isHindi ? 'गिरदावरी' : 'Girdawari',
                icon: Calendar,
                onClick: () => onOpenSmartFetch('girdawari'),
              },
              {
                id: 'mutation',
                label: isHindi ? 'इंतकाल विवरण' : 'Mutation Details',
                icon: RefreshCw,
                onClick: () => onOpenSmartFetch('mutation'),
              },
              {
                id: 'guide',
                label: isHindi ? 'भूमि मार्गदर्शिका' : 'Land Guide',
                icon: BookOpen,
                onClick: onOpenLandGuide,
              },
              {
                id: 'portal',
                label: isHindi ? 'पोर्टल लॉगिन' : 'Portal Login',
                icon: Globe,
                onClick: onOpenWebPortal,
              },
              {
                id: 'citizen',
                label: isHindi ? 'सरल नागरिक' : 'Simple Citizen',
                icon: User,
                onClick: () => onOpenAiChat({ persona: 'simple_citizen', autoFocus: true }),
              },
            ].map((item) => {
              const Icon = item.icon;
              return (
                <button
                  key={item.id}
                  type="button"
                  data-testid={`home-quick-${item.id}`}
                  onClick={item.onClick}
                  className="flex min-h-[44px] items-center gap-1.5 rounded-2xl border border-[#DCEBFC] bg-white px-2 py-1.5 text-left shadow-[0_1px_4px_rgba(11,90,194,0.05)] transition-colors hover:border-[#15E0F5]/65 hover:bg-[#F3F9FF] active:scale-[0.98] dark:border-[#1F3C6B] dark:bg-[#12284E] dark:hover:bg-[#173363]"
                >
                  <Icon className="h-[16px] w-[16px] shrink-0 text-[#0B5AC2] dark:text-[#55B3FF]" aria-hidden="true" />
                  <span className="min-w-0 flex-1 whitespace-nowrap text-[11.2px] font-medium tracking-[-0.01em] text-[#0A214A] dark:text-[#EAF2FF] sm:text-[12px]">
                    {item.label}
                  </span>
                  <ChevronRight className="h-3.5 w-3.5 shrink-0 text-[#0B5AC2]/65 dark:text-[#55B3FF]" aria-hidden="true" />
                </button>
              );
            })}
          </div>
        </section>

        {/* 4. Secure & Trusted Official Source Banner */}
        <button
          type="button"
          data-testid="home-secure-banner"
          onClick={() => setShowSourceModal(true)}
          className="relative flex w-full items-center gap-2.5 overflow-hidden rounded-[20px] border border-[#15E0F5]/55 bg-gradient-to-r from-[#041A42] via-[#072D6B] to-[#0B4E9D] px-3.5 py-3 text-left shadow-[0_6px_18px_rgba(4,28,71,0.22)] transition-transform active:scale-[0.99]"
        >
          <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-[#15E0F5]/16">
            <ShieldCheck className="h-6 w-6 text-[#15E0F5]" aria-hidden="true" />
          </span>
          <div className="min-w-0 flex-1">
            <p className="font-display text-[14.5px] font-bold text-white">
              {isHindi ? 'सुरक्षित और विश्वसनीय' : 'Secure & Trusted'}
            </p>
            <p className="whitespace-nowrap text-[11.2px] text-[#CFE6FF] sm:text-[12px]">
              {isHindi ? 'आधिकारिक डेटा jamabandi.nic.in से' : 'Official Data from jamabandi.nic.in'}
            </p>
          </div>
          {/* Civic monument dome cyan vector line art */}
          <svg
            aria-hidden="true"
            viewBox="0 0 80 54"
            className="h-11 w-12 shrink-0 opacity-85"
          >
            <g fill="none" stroke="#15E0F5" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
              <line x1="4" y1="49" x2="76" y2="49" />
              <rect x="16" y="30" width="48" height="19" />
              <path d="M24 30 C24 12, 56 12, 56 30" />
              <line x1="40" y1="5" x2="40" y2="14" />
              <line x1="31" y1="49" x2="31" y2="38" />
              <line x1="49" y1="49" x2="49" y2="38" />
              <line x1="9" y1="49" x2="9" y2="23" />
              <line x1="71" y1="49" x2="71" y2="23" />
            </g>
          </svg>
        </button>

        {/* 5. Recent Activity Section (real saved records only — honest empty state when empty) */}
        <section
          data-testid="home-recent-activity"
          className="rounded-[20px] border border-[#CFE3FA] bg-white/90 p-3.5 shadow-[0_3px_14px_rgba(10,33,74,0.05)] dark:border-[#1F3C6B] dark:bg-[#0C1E3C]/95"
        >
          <div className="mb-2.5 flex items-center justify-between">
            <div className="flex items-center gap-1.5">
              <History className="h-4.5 w-4.5 text-[#0B5AC2] dark:text-[#15E0F5]" aria-hidden="true" />
              <h2 className="font-display text-[14px] font-bold text-[#0A214A] dark:text-white">
                {isHindi ? 'हाल की गतिविधि' : 'Recent Activity'}
              </h2>
            </div>
            {recentRecords.length > 0 && (
              <button
                type="button"
                onClick={() => onOpenVaultRecord(recentRecords[0].id)}
                className="inline-flex items-center gap-1 text-xs font-semibold text-[#0B5AC2] dark:text-[#55B3FF]"
              >
                <span>{isHindi ? 'सभी देखें' : 'View All'}</span>
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            )}
          </div>

          {recentRecords.length === 0 ? (
            <p className="py-1.5 text-xs text-[#476082] dark:text-[#A9C3E5]">
              {isHindi
                ? 'नकल निकालने या सहेजने के बाद आपकी हाल की गतिविधि यहाँ दिखाई देगी।'
                : 'Your recent activity will appear here after you fetch or save a record.'}
            </p>
          ) : (
            <div className="space-y-2">
              {recentRecords.map((rec) => {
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
                    onClick={() => onOpenVaultRecord(rec.id)}
                    className="flex w-full items-center gap-3 rounded-2xl border border-[#DCEBFC] bg-white px-3 py-2.5 text-left transition-colors hover:bg-[#F3F9FF] dark:border-[#1F3C6B] dark:bg-[#12284E]"
                  >
                    <CheckCircle2 className="h-5.5 w-5.5 shrink-0 fill-[#0DA85B] text-white" aria-hidden="true" />
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-[13px] font-semibold text-[#0A214A] dark:text-white">
                        {rec.title}
                      </p>
                      <p className="truncate text-[11px] text-[#476082] dark:text-[#A9C3E5]">
                        {details}
                      </p>
                    </div>
                    <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-[#EAF3FF] text-[#0B5AC2] dark:bg-[#1A335C] dark:text-[#55B3FF]">
                      <FileText className="h-4 w-4" aria-hidden="true" />
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </section>
      </div>

      {/* 6. Fixed AI Quick-Question Composer anchored above Bottom Navigation */}
      <div
        data-testid="home-ai-composer"
        className="fixed inset-x-0 bottom-[63.5px] z-20 border-t border-[#CFE3FA] bg-[#EAF4FF]/95 px-3 py-2 backdrop-blur-md dark:border-[#1F3C6B] dark:bg-[#081730]/95 lg:bottom-0"
      >
        <div className="mx-auto flex max-w-xl items-center gap-2">
          <button
            type="button"
            data-testid="home-composer-attach"
            aria-label={isHindi ? 'फ़ाइल संलग्न करें' : 'Attach document'}
            onClick={() => onOpenAiChat({ openAttachmentPicker: true })}
            className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl border border-[#CFE3FA] bg-white text-[#0B5AC2] shadow-sm transition-colors hover:bg-[#F3F9FF] dark:border-[#1F3C6B] dark:bg-[#12284E] dark:text-[#55B3FF]"
          >
            <Paperclip className="h-5 w-5" aria-hidden="true" />
          </button>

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
            placeholder={isHindi ? 'खेवट, नकल, ज़मीन के बारे में पूछें...' : 'Ask about Khewat, Nakal, Land...'}
            className="h-11 min-w-0 flex-1 rounded-full border border-[#CFE3FA] bg-white px-4 text-sm text-[#0A214A] placeholder-[#6B84A8] shadow-inner focus:border-[#0B5AC2] focus:outline-none dark:border-[#1F3C6B] dark:bg-[#12284E] dark:text-white dark:placeholder-[#89A8CE]"
          />

          <button
            type="button"
            data-testid="home-composer-send"
            aria-label={isHindi ? 'AI से पूछें' : 'Send to AI'}
            onClick={handleComposerSend}
            className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-[#0B66D6] to-[#08459E] text-white shadow-md transition-transform hover:brightness-110 active:scale-95"
          >
            <Send className="h-4.5 w-4.5" aria-hidden="true" />
          </button>
        </div>
      </div>

      {/* Official Source & Privacy Info Modal */}
      {showSourceModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Official Source"
        >
          <div
            className="fixed inset-0 bg-[#030E21]/55 backdrop-blur-[1px]"
            onClick={() => setShowSourceModal(false)}
          />
          <div className="relative z-10 w-full max-w-sm rounded-2xl border border-[#CFE3FA] bg-white p-5 text-[#0A214A] shadow-2xl dark:border-[#1F3C6B] dark:bg-[#0C1E3C] dark:text-white">
            <div className="mb-3 flex items-center justify-between">
              <div className="flex items-center gap-2">
                <ShieldCheck className="h-5 w-5 text-[#0B5AC2] dark:text-[#15E0F5]" aria-hidden="true" />
                <h2 className="font-display text-base font-bold">
                  {isHindi ? 'सुरक्षित और आधिकारिक स्रोत' : 'Secure & Official Source'}
                </h2>
              </div>
              <button
                type="button"
                aria-label="Close"
                onClick={() => setShowSourceModal(false)}
                className="flex h-8 w-8 items-center justify-center rounded-full hover:bg-[#EAF3FF] dark:hover:bg-white/10"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
            <p className="text-xs leading-relaxed text-[#476082] dark:text-[#A9C3E5]">
              {isHindi
                ? 'यह एक स्वतंत्र ऐप है और आधिकारिक सरकारी ऐप नहीं है। लाइव भूमि रिकॉर्ड आधिकारिक हरियाणा जमाबंदी पोर्टल (jamabandi.nic.in) से मैन्युअल CAPTCHA के साथ प्राप्त किए जाते हैं। सहेजी गई PDF आपके डिवाइस पर रहती हैं।'
                : 'This app is an independent land-records companion and is not an official government app. Live records come from Haryana’s official Jamabandi portal (jamabandi.nic.in) with manual user CAPTCHA entry. Imported documents and saved PDFs stay on your device.'}
            </p>
            <div className="mt-4 flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowSourceModal(false)}
                className="rounded-xl px-3 py-2 text-xs font-semibold text-[#476082] hover:bg-[#EAF3FF] dark:text-[#A9C3E5]"
              >
                {isHindi ? 'बंद करें' : 'Close'}
              </button>
              <a
                href={PORTAL_HOME_URL}
                target="_blank"
                rel="noopener noreferrer"
                className="rounded-xl bg-[#0B5AC2] px-4 py-2 text-xs font-semibold text-white hover:bg-[#094AA0]"
              >
                {isHindi ? 'आधिकारिक पोर्टल खोलें' : 'Open Official Portal'}
              </a>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
