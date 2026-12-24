import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Bot,
  Building2,
  Calculator,
  Calendar,
  Check,
  CheckCheck,
  CheckCircle2,
  ChevronDown,
  ClipboardList,
  Copy,
  Download,
  FileSearch,
  FileSpreadsheet,
  FileText,
  GitCompare,
  History,
  Home,
  Info,
  MapPin,
  Maximize2,
  MessageSquareText,
  Mic,
  MicOff,
  Minimize2,
  Paperclip,
  PieChart,
  Plus,
  Ruler,
  Search,
  Send,
  Share2,
  ShieldAlert,
  Sparkles,
  Trash2,
  User,
  Users,
  Wrench,
  X,
  XCircle,
} from 'lucide-react';
import {
  AiRobotAvatar,
  GoogleGMark,
  SoftBlueBackgroundCurve,
} from '../components/JamabandiHomeArtwork.tsx';
import { downloadDataUrlAsPdf, generatePdfDataUrlFromTables } from '../utils/storage.ts';
import { getVerifiedAuthHeaders } from '../services/googleAuthDrive.ts';
import {
  dataUrlToBytes,
  DOCX_MIME,
  downloadBytesAsFile,
  generateDocxBytes,
  generateXlsxBytes,
  sanitizeExportFileName,
  shareFileDirectly,
  XLSX_MIME,
} from '../utils/documentExport.ts';
import type {
  AiAppContextSnapshot,
  AiAttachment,
  AiChatApiResponse,
  AiChatMessage,
  AiChatSession,
  AiMemoryItem,
  AiModelId,
  AiModelOption,
  AiPendingToolCall,
  AiPersonaId,
  AiStatusResponse,
  AiToolCategory,
  AiToolExecutionResult,
  NakalComparisonResult,
  NakalStructuredDocument,
} from '../shared/aiTypes.ts';
import type { AppLanguage, SavedRecord } from '../shared/types.ts';
import { JAMABANDI_TOOL_REGISTRY } from '../server/aiTools.ts';
import {
  AI_ALLOWED_ATTACHMENT_MIMES,
  AI_MAX_ATTACHMENT_BYTES,
  AI_MAX_ATTACHMENTS,
  calculateRecordedShare,
  compareJamabandiRecords,
  describeToolRiskTier,
} from '../utils/nakalIntelligence.ts';
import { executeJamabandiTool, type AiExecutorRuntime } from '../utils/aiExecutor.ts';
import { RichMessageRenderer } from '../components/RichMessageRenderer.tsx';
import {
  CreativeStudioPanel,
  type CharacterPersonaMode,
} from '../components/CreativeStudioPanel.tsx';

const AI_CHARACTER_MODE_KEY = 'jamabandi_character_mode_v1';
const AI_REDUCED_MOTION_KEY = 'jamabandi_reduced_motion_v1';

type AiSubTab = 'chat' | 'nakal' | 'tools' | 'activity' | 'memory';

let localMsgCounter = 1;
function makeChatMessage(
  prefix: string,
  role: AiChatMessage['role'],
  text: string,
  persona: AiPersonaId,
  extra?: Partial<AiChatMessage>,
): AiChatMessage {
  const ts = Date.now();
  return {
    id: `${prefix}_${ts}_${localMsgCounter++}`,
    role,
    text,
    persona,
    createdAtMillis: ts,
    ...extra,
  };
}

interface AiAssistantScreenProps {
  language: AppLanguage;
  appContext: AiAppContextSnapshot;
  vaultRecords: SavedRecord[];
  selectedRecordId: string | null;
  executorRuntimeBase: Omit<
    AiExecutorRuntime,
    'persona' | 'memoryEnabled' | 'memoryItems' | 'onSetPersona'
  >;
  onSelectVaultRecord: (recordId: string) => void;
  onSaveExtractedRecord: (record: SavedRecord) => void;
  onNotify: (message: string) => void;
  launchIntent?: {
    id: number;
    subTab?: AiSubTab;
    draft?: string;
    persona?: AiPersonaId;
    autoFocus?: boolean;
    openAttachmentPicker?: boolean;
    focusSection?: 'extract' | 'compare';
  } | null;
}

const AI_SESSIONS_KEY = 'jamabandi_ai_sessions_v1';
const AI_MEMORY_KEY = 'jamabandi_ai_memory_v1';
const AI_PREFS_KEY = 'jamabandi_ai_prefs_v1';

const PERSONAS: Array<{ id: AiPersonaId; label: string; desc: string }> = [
  { id: 'land_guide', label: 'Land Guide', desc: 'Jamabandi, Nakal, Mutation & Girdawari steps' },
  { id: 'simple_citizen', label: 'Simple Citizen', desc: 'Plain everyday Hindi/English explanations' },
  { id: 'registry_assistant', label: 'Registry Assistant', desc: 'Stamp Duty & Collector Rate checklist' },
  { id: 'doc_explainer', label: 'Document Explainer', desc: 'Read & explain uploaded Nakal rows' },
  { id: 'deep_analysis', label: 'Deep Analysis', desc: 'Detailed comparisons & formula audits' },
  { id: 'hinglish_bilingual', label: 'Hinglish', desc: 'Simple mixed Hindi + English guidance' },
];

const DEFAULT_MODELS: AiModelOption[] = [
  {
    id: 'gemini-helium',
    label: 'Gemini Helium',
    description: 'Balanced reasoning & tool calling',
  },
  {
    id: 'gemini-3.5-flash-lite',
    label: 'Gemini 3.5 Flash Lite',
    description: 'Fastest lightweight responses',
  },
];

function sanitizeSelectedModel(raw: unknown): AiModelId {
  return raw === 'gemini-3.5-flash-lite' ? 'gemini-3.5-flash-lite' : 'gemini-helium';
}

const QUICK_PROMPTS = [
  'Estimate stamp duty for ₹50L urban female buyer',
  'Convert 2 kanal 5 marla to sq yd and sq m',
  'Calculate 3/1581 share of 12 kanal land',
  'Explain Khewat, Khatauni, and Khasra simply',
  'Open Jamabandi Nakal Smart Fetch',
  'Search my saved Vault records',
];

function createEmptySession(persona: AiPersonaId): AiChatSession {
  const now = Date.now();
  return {
    id: `ai_sess_${now}_${Math.random().toString(36).slice(2, 7)}`,
    title: 'New Conversation',
    persona,
    messages: [],
    createdAtMillis: now,
    updatedAtMillis: now,
  };
}

function loadJson<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function fileToBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const result = typeof reader.result === 'string' ? reader.result : '';
      const stripped = result.replace(/^data:[^;]+;base64,/i, '');
      resolve(stripped);
    };
    reader.onerror = () => reject(new Error('Failed to read selected file.'));
    reader.readAsDataURL(file);
  });
}

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function formatChatTimestamp(millis: number): string {
  try {
    return new Date(millis).toLocaleTimeString([], {
      hour: '2-digit',
      minute: '2-digit',
    });
  } catch {
    return '';
  }
}

function isNamasteGreeting(text: string): boolean {
  return /\b(namaste|namaskar)\b|नमस्ते|नमस्कार/i.test(text);
}

interface StructuredRowItem {
  label: string;
  value: string;
}

function pickFieldIcon(label: string) {
  const lower = label.toLowerCase();
  if (lower.includes('khewat') || lower.includes('खेवट')) return FileText;
  if (lower.includes('khatauni') || lower.includes('खतौनी') || lower.includes('owner') || lower.includes('buyer') || lower.includes('category')) return Users;
  if (lower.includes('village') || lower.includes('गांव') || lower.includes('locality')) return Home;
  if (lower.includes('tehsil') || lower.includes('तहसील')) return MapPin;
  if (lower.includes('district') || lower.includes('जिला')) return Building2;
  if (lower.includes('area') || lower.includes('kanal') || lower.includes('marla') || lower.includes('sq') || lower.includes('acre')) return Ruler;
  if (lower.includes('share') || lower.includes('हिस्सा') || lower.includes('rate') || lower.includes('%')) return PieChart;
  if (lower.includes('year') || lower.includes('date') || lower.includes('साल')) return Calendar;
  if (lower.includes('duty') || lower.includes('stamp') || lower.includes('fee') || lower.includes('total') || lower.includes('value') || lower.includes('₹')) return Calculator;
  return CheckCircle2;
}

function extractStructuredRows(msg: AiChatMessage): StructuredRowItem[] {
  const rows: StructuredRowItem[] = [];
  if (!msg.toolResults || msg.toolResults.length === 0) return rows;

  for (const res of msg.toolResults) {
    const data = res.data as
      | {
          kind?: string;
          rows?: Array<{ label: string; value: string }>;
          comparison?: NakalComparisonResult;
        }
      | undefined;

    if (data?.kind === 'calculation_card' && Array.isArray(data.rows)) {
      for (const r of data.rows) {
        if (r?.label && r?.value) {
          rows.push({ label: r.label, value: r.value });
        }
      }
    } else if (data?.comparison && Array.isArray(data.comparison.diffs)) {
      for (const d of data.comparison.diffs.slice(0, 8)) {
        rows.push({
          label: d.key,
          value: `${d.beforeText || '—'} → ${d.afterText || '—'}`,
        });
      }
    }
  }
  return rows;
}

function getCardNoteText(msg: AiChatMessage, isHindi: boolean): string {
  if (msg.error) {
    return isHindi
      ? 'यह उत्तर पूरा नहीं हो सका। आप नीचे AI टूल्स या ऑफ़लाइन कैलकुलेटर भी उपयोग कर सकते हैं।'
      : 'This reply could not be completed. You can retry or use AI Tools and offline calculators.';
  }
  if (msg.provenanceNote) return msg.provenanceNote;
  const cardWithNote = msg.toolResults?.find(
    (tr) => typeof (tr.data as { note?: string } | undefined)?.note === 'string',
  );
  const toolNote = (cardWithNote?.data as { note?: string } | undefined)?.note;
  if (toolNote) return toolNote;
  return isHindi
    ? 'सूचनात्मक AI सारांश — कृपया किसी भी कानूनी उपयोग से पहले आधिकारिक जमाबंदी नकल से सत्यापित करें।'
    : 'Informational AI summary — always verify against the official Jamabandi Nakal before legal use.';
}

async function parseJsonSafe<T>(res: Response): Promise<{ ok: true; data: T } | { ok: false; error: string }> {
  const raw = await res.text();
  if (!raw) {
    return { ok: false, error: `Empty server response (HTTP ${res.status}).` };
  }
  try {
    return { ok: true, data: JSON.parse(raw) as T };
  } catch {
    return { ok: false, error: `Server returned an unexpected response (HTTP ${res.status}).` };
  }
}

export function AiAssistantScreen({
  language,
  appContext,
  vaultRecords,
  selectedRecordId,
  executorRuntimeBase,
  onSelectVaultRecord,
  onSaveExtractedRecord,
  onNotify,
  launchIntent,
}: AiAssistantScreenProps) {
  const [subTab, setSubTab] = useState<AiSubTab>('chat');
  const [status, setStatus] = useState<AiStatusResponse | null>(null);
  const [statusError, setStatusError] = useState<string | null>(null);
  const [isCheckingStatus, setIsCheckingStatus] = useState(false);

  const [savedPrefs] = useState<{
    persona: AiPersonaId;
    memoryEnabled: boolean;
    model?: AiModelId;
  }>(() => loadJson(AI_PREFS_KEY, { persona: 'land_guide', memoryEnabled: false, model: 'gemini-helium' }));
  const [persona, setPersona] = useState<AiPersonaId>(savedPrefs.persona);
  const [selectedModel, setSelectedModel] = useState<AiModelId>(() =>
    sanitizeSelectedModel(savedPrefs.model),
  );
  const [memoryEnabled, setMemoryEnabled] = useState<boolean>(savedPrefs.memoryEnabled);
  const [memoryItems, setMemoryItems] = useState<AiMemoryItem[]>(() =>
    loadJson(AI_MEMORY_KEY, []),
  );
  const [newMemoryText, setNewMemoryText] = useState('');
  const [newMemoryCategory, setNewMemoryCategory] = useState<AiMemoryItem['category']>('preference');

  const [sessions, setSessions] = useState<AiChatSession[]>(() => {
    const loaded = loadJson<AiChatSession[]>(AI_SESSIONS_KEY, []);
    return loaded.length > 0 ? loaded : [createEmptySession(savedPrefs.persona)];
  });
  const [activeSessionId, setActiveSessionId] = useState<string>(() => sessions[0]?.id ?? '');
  const [showSessions, setShowSessions] = useState(false);
  const [showModelMenu, setShowModelMenu] = useState(false);
  const modelMenuRef = useRef<HTMLDivElement | null>(null);

  const [draftInput, setDraftInput] = useState('');
  const [attachments, setAttachments] = useState<AiAttachment[]>([]);
  const [uploadConsent, setUploadConsent] = useState(false);
  const [isSending, setIsSending] = useState(false);
  const [activeTurnToken, setActiveTurnToken] = useState<string | null>(null);
  const [executedIds, setExecutedIds] = useState<Record<string, AiToolExecutionResult>>({});
  const [deniedIds, setDeniedIds] = useState<Set<string>>(new Set());
  const [isListening, setIsListening] = useState(false);
  const [voiceNote, setVoiceNote] = useState<string | null>(null);
  const [copiedMsgId, setCopiedMsgId] = useState<string | null>(null);
  const [detailModalMsg, setDetailModalMsg] = useState<AiChatMessage | null>(null);
  const [robotCelebrate, setRobotCelebrate] = useState(false);
  const [isFullScreen, setIsFullScreen] = useState(false);
  const [sonarBurstId, setSonarBurstId] = useState(0);
  const [sendLaunchId, setSendLaunchId] = useState(0);
  const [namasteGlowId, setNamasteGlowId] = useState(0);
  const [characterMode, setCharacterMode] = useState<CharacterPersonaMode>(() => {
    const stored = loadJson<string>(AI_CHARACTER_MODE_KEY, 'friendly');
    return stored === 'friendly' ||
      stored === 'professional' ||
      stored === 'tutor' ||
      stored === 'creative' ||
      stored === 'concise'
      ? stored
      : 'friendly';
  });
  const [reducedMotion, setReducedMotion] = useState<boolean>(() =>
    loadJson<boolean>(AI_REDUCED_MOTION_KEY, false),
  );
  const handleChangeCharacterMode = useCallback((mode: CharacterPersonaMode) => {
    setCharacterMode(mode);
    try {
      localStorage.setItem(AI_CHARACTER_MODE_KEY, JSON.stringify(mode));
    } catch {
      // ignore storage quota errors
    }
  }, []);
  const handleToggleReducedMotion = useCallback((next: boolean) => {
    setReducedMotion(next);
    try {
      localStorage.setItem(AI_REDUCED_MOTION_KEY, JSON.stringify(next));
    } catch {
      // ignore storage quota errors
    }
  }, []);
  const robotTapsRef = useRef<{ count: number; lastAt: number }>({ count: 0, lastAt: 0 });
  const celebrateTimerRef = useRef<number | null>(null);
  const copyTimerRef = useRef<number | null>(null);

  useEffect(() => {
    if (!showModelMenu) return;
    const onPointerDown = (e: MouseEvent) => {
      if (modelMenuRef.current && !modelMenuRef.current.contains(e.target as Node)) {
        setShowModelMenu(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setShowModelMenu(false);
    };
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [showModelMenu]);

  useEffect(() => {
    if (!showSessions) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setShowSessions(false);
    };
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [showSessions]);

  // Tools filter
  const [toolFilter, setToolFilter] = useState<'all' | AiToolCategory>('all');

  // Nakal Intelligence state
  const [extracting, setExtracting] = useState(false);
  const [extractError, setExtractError] = useState<string | null>(null);
  const [extractedDoc, setExtractedDoc] = useState<NakalStructuredDocument | null>(null);
  const [extractConsent, setExtractConsent] = useState(false);
  const [compareA, setCompareA] = useState<string>('');
  const [compareB, setCompareB] = useState<string>('');
  const [comparisonResult, setComparisonResult] = useState<NakalComparisonResult | null>(null);

  // Quick deterministic share calculator inside Nakal tab
  const [shareArea, setShareArea] = useState('');
  const [shareUnit, setShareUnit] = useState<'kanal' | 'marla' | 'acre' | 'sq_yd'>('kanal');
  const [shareFraction, setShareFraction] = useState('');

  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const extractFileInputRef = useRef<HTMLInputElement | null>(null);
  const extractConsentRef = useRef<HTMLInputElement | null>(null);
  const chatInputRef = useRef<HTMLTextAreaElement | null>(null);
  const chatStreamRef = useRef<HTMLElement | null>(null);
  const chatEndRef = useRef<HTMLDivElement | null>(null);
  const isNearBottomRef = useRef(true);
  const recognitionRef = useRef<{ stop: () => void } | null>(null);
  const pendingAutoRunResultsRef = useRef<Record<string, AiToolExecutionResult[]>>({});

  const [lastLaunchIntentId, setLastLaunchIntentId] = useState<number | null>(null);
  if (launchIntent && launchIntent.id !== lastLaunchIntentId) {
    setLastLaunchIntentId(launchIntent.id);
    if (launchIntent.subTab) {
      setSubTab(launchIntent.subTab);
    }
    if (launchIntent.persona) {
      setPersona(launchIntent.persona);
    }
    if (launchIntent.draft !== undefined) {
      setDraftInput(launchIntent.draft);
    }
  }

  useEffect(() => {
    if (!launchIntent) return;
    const timers: number[] = [];
    if (launchIntent.openAttachmentPicker) {
      timers.push(window.setTimeout(() => fileInputRef.current?.click(), 120));
    }
    if (launchIntent.autoFocus && (!launchIntent.subTab || launchIntent.subTab === 'chat')) {
      timers.push(window.setTimeout(() => chatInputRef.current?.focus(), 80));
    }
    if (launchIntent.subTab === 'nakal' && launchIntent.focusSection) {
      const targetId =
        launchIntent.focusSection === 'compare' ? 'nakal-compare' : 'nakal-extract';
      timers.push(
        window.setTimeout(() => {
          document.getElementById(targetId)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }, 120),
      );
    }
    return () => {
      for (const t of timers) window.clearTimeout(t);
    };
  }, [launchIntent]);

  useEffect(() => {
    return () => {
      try {
        recognitionRef.current?.stop();
      } catch {
        // ignore stop errors on unmount
      }
      recognitionRef.current = null;
      if (celebrateTimerRef.current !== null) window.clearTimeout(celebrateTimerRef.current);
      if (copyTimerRef.current !== null) window.clearTimeout(copyTimerRef.current);
    };
  }, []);

  useEffect(() => {
    if (!detailModalMsg) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setDetailModalMsg(null);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [detailModalMsg]);

  const activeSession = useMemo(
    () => sessions.find((s) => s.id === activeSessionId) ?? sessions[0],
    [sessions, activeSessionId],
  );

  useEffect(() => {
    try {
      window.localStorage.setItem(AI_SESSIONS_KEY, JSON.stringify(sessions.slice(0, 20)));
    } catch {
      // ignore quota errors
    }
  }, [sessions]);

  useEffect(() => {
    try {
      window.localStorage.setItem(AI_MEMORY_KEY, JSON.stringify(memoryItems));
    } catch {
      // ignore quota errors
    }
  }, [memoryItems]);

  useEffect(() => {
    try {
      window.localStorage.setItem(
        AI_PREFS_KEY,
        JSON.stringify({ persona, memoryEnabled, model: selectedModel }),
      );
    } catch {
      // ignore quota errors
    }
  }, [persona, memoryEnabled, selectedModel]);

  useEffect(() => {
    if (isNearBottomRef.current) {
      chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [activeSession?.messages.length, isSending]);

  const fetchStatus = useCallback(async () => {
    setIsCheckingStatus(true);
    setStatusError(null);
    try {
      const res = await fetch('/api/ai/status');
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as AiStatusResponse;
      setStatus(data);
    } catch (err) {
      setStatusError(err instanceof Error ? err.message : 'Unable to check AI server status.');
    } finally {
      setIsCheckingStatus(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    fetch('/api/ai/status')
      .then(async (res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = (await res.json()) as AiStatusResponse;
        if (!cancelled) {
          setStatus(data);
          setStatusError(null);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setStatusError(err instanceof Error ? err.message : 'Unable to check AI server status.');
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const runtime = useMemo<AiExecutorRuntime>(
    () => ({
      ...executorRuntimeBase,
      persona,
      memoryEnabled,
      memoryItems: memoryEnabled ? memoryItems : [],
      onSetPersona: setPersona,
    }),
    [executorRuntimeBase, persona, memoryEnabled, memoryItems],
  );

  const updateActiveSession = useCallback(
    (updater: (session: AiChatSession) => AiChatSession) => {
      setSessions((prev) =>
        prev.map((s) => (s.id === activeSession?.id ? updater(s) : s)),
      );
    },
    [activeSession?.id],
  );

  const appendMessage = useCallback(
    (msg: AiChatMessage) => {
      updateActiveSession((s) => ({
        ...s,
        title:
          s.messages.length === 0 && msg.role === 'user'
            ? msg.text.slice(0, 42) || 'Document query'
            : s.title,
        updatedAtMillis: Date.now(),
        messages: [...s.messages, msg],
      }));
    },
    [updateActiveSession],
  );

  const handleAttachFiles = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(e.target.files ?? []);
    e.target.value = '';
    if (files.length === 0) return;
    if (attachments.length + files.length > AI_MAX_ATTACHMENTS) {
      onNotify(`You can attach up to ${AI_MAX_ATTACHMENTS} files per message.`);
      return;
    }
    const added: AiAttachment[] = [];
    for (const file of files) {
      const mime = file.type.toLowerCase();
      if (!AI_ALLOWED_ATTACHMENT_MIMES.has(mime)) {
        onNotify(`Skipped "${file.name}": only PDF, PNG, JPEG, or WebP supported.`);
        continue;
      }
      if (file.size > AI_MAX_ATTACHMENT_BYTES) {
        onNotify(`Skipped "${file.name}": exceeds 5 MB limit.`);
        continue;
      }
      try {
        const base64Data = await fileToBase64(file);
        added.push({
          id: `att_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
          name: file.name,
          mimeType: mime,
          sizeBytes: file.size,
          base64Data,
        });
      } catch {
        onNotify(`Could not read "${file.name}".`);
      }
    }
    if (added.length > 0) {
      setAttachments((prev) => [...prev, ...added]);
    }
  };

  const runToolBatchAndContinue = useCallback(
    async (
      turnToken: string | null,
      callsToRun: AiPendingToolCall[],
    ) => {
      const results: AiToolExecutionResult[] = [];
      for (const call of callsToRun) {
        const res = await executeJamabandiTool(call.name, call.arguments, runtime, call.callId);
        results.push(res);
        setExecutedIds((prev) => ({ ...prev, [call.callId]: res }));
      }
      appendMessage({
        id: `msg_tools_${Date.now()}`,
        role: 'assistant',
        text: results.map((r) => `${r.ok ? '✓' : '✕'} ${r.summary}`).join('\n'),
        persona,
        createdAtMillis: Date.now(),
        toolResults: results,
      });

      if (!turnToken || results.length === 0) return;

      const bufferedAutoRun = pendingAutoRunResultsRef.current[turnToken] ?? [];
      delete pendingAutoRunResultsRef.current[turnToken];
      const mergedToolResults =
        bufferedAutoRun.length > 0 ? [...bufferedAutoRun, ...results] : results;

      setIsSending(true);
      try {
        const res = await fetch('/api/ai/continue', {
          method: 'POST',
          headers: await getVerifiedAuthHeaders({ 'Content-Type': 'application/json' }),
          body: JSON.stringify({
            turnStateToken: turnToken,
            toolResults: mergedToolResults,
            persona,
            model: selectedModel,
            appContext,
            memoryNotes: memoryEnabled ? memoryItems : [],
          }),
        });
        const parsed = await parseJsonSafe<AiChatApiResponse>(res);
        if (!parsed.ok) {
          appendMessage({
            id: `msg_err_${Date.now()}`,
            role: 'assistant',
            text: parsed.error,
            persona,
            createdAtMillis: Date.now(),
            error: 'AI_INVALID_RESPONSE',
          });
          setActiveTurnToken(null);
          return;
        }
        const data = parsed.data;
        if (!data.ok) {
          appendMessage({
            id: `msg_err_${Date.now()}`,
            role: 'assistant',
            text: data.errorMessage || 'Could not continue after tool execution.',
            persona,
            createdAtMillis: Date.now(),
            error: data.errorCode ?? 'AI_ERROR',
          });
          setActiveTurnToken(null);
          return;
        }
        const nextPending = data.pendingToolCalls ?? [];
        setActiveTurnToken(data.turnStateToken ?? null);
        appendMessage({
          id: `msg_ai_${Date.now()}`,
          role: 'assistant',
          text: data.reply || 'Done.',
          persona,
          createdAtMillis: Date.now(),
          modelUsed: data.model,
          pendingToolCalls: nextPending.length > 0 ? nextPending : undefined,
        });
      } catch {
        appendMessage({
          id: `msg_err_${Date.now()}`,
          role: 'assistant',
          text: 'Network error while sending tool results back to the AI server.',
          persona,
          createdAtMillis: Date.now(),
          error: 'NETWORK_ERROR',
        });
      } finally {
        setIsSending(false);
      }
    },
    [appContext, appendMessage, memoryEnabled, memoryItems, persona, runtime, selectedModel],
  );

  const handleSendMessage = async (overrideText?: string) => {
    const text = (overrideText ?? draftInput).trim();
    if (!text && attachments.length === 0) return;
    if (attachments.length > 0 && !uploadConsent) {
      onNotify('Please tick the consent box before sending uploaded PDF/image files.');
      return;
    }

    const userMsg = makeChatMessage(
      'msg_u',
      'user',
      text || 'Inspect the attached document(s).',
      persona,
      {
        attachments: attachments.map((a) => ({
          id: a.id,
          name: a.name,
          mimeType: a.mimeType,
          sizeBytes: a.sizeBytes,
        })),
      },
    );
    const sendingAttachments = [...attachments];
    setSendLaunchId((id) => id + 1);
    if (isNamasteGreeting(text)) {
      setNamasteGlowId((id) => id + 1);
    }
    appendMessage(userMsg);
    setDraftInput('');
    setAttachments([]);
    setUploadConsent(false);
    setIsSending(true);

    try {
      const historyPayload = (activeSession?.messages ?? []).slice(-8).map((m) => ({
        role: m.role,
        text: m.text,
      }));
      const res = await fetch('/api/ai/chat', {
        method: 'POST',
        headers: await getVerifiedAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          message: text,
          persona,
          model: selectedModel,
          history: historyPayload,
          appContext,
          attachments: sendingAttachments,
          memoryNotes: memoryEnabled ? memoryItems : [],
        }),
      });
      const parsed = await parseJsonSafe<AiChatApiResponse>(res);
      if (!parsed.ok) {
        appendMessage(
          makeChatMessage('msg_err', 'assistant', parsed.error, persona, {
            error: 'AI_INVALID_RESPONSE',
          }),
        );
        return;
      }
      const data = parsed.data;
      if (!data.ok) {
        appendMessage(
          makeChatMessage(
            'msg_err',
            'assistant',
            data.errorMessage ||
              'AI service is unavailable right now. Use AI Tools or offline Calculators directly.',
            persona,
            { error: data.errorCode ?? 'AI_ERROR' },
          ),
        );
        return;
      }

      const pending = data.pendingToolCalls ?? [];
      const autoRunnable = pending.filter((c) => !c.requiresConfirmation && c.riskTier <= 1);
      const needsApproval = pending.filter((c) => c.requiresConfirmation || c.riskTier >= 2);
      setActiveTurnToken(data.turnStateToken ?? null);

      appendMessage(
        makeChatMessage('msg_ai', 'assistant', data.reply || '', persona, {
          modelUsed: data.model,
          provenanceNote: 'AI response — verify critical land record details on official jamabandi.nic.in.',
          pendingToolCalls: needsApproval.length > 0 ? needsApproval : undefined,
        }),
      );

      if (autoRunnable.length > 0 && needsApproval.length === 0) {
        await runToolBatchAndContinue(data.turnStateToken ?? null, autoRunnable);
      } else if (autoRunnable.length > 0) {
        const autoResults: AiToolExecutionResult[] = [];
        for (const call of autoRunnable) {
          const result = await executeJamabandiTool(call.name, call.arguments, runtime, call.callId);
          autoResults.push(result);
          setExecutedIds((prev) => ({ ...prev, [call.callId]: result }));
        }
        appendMessage(
          makeChatMessage(
            'msg_tools',
            'assistant',
            autoResults.map((r) => `${r.ok ? '✓' : '✕'} ${r.summary}`).join('\n'),
            persona,
            { toolResults: autoResults },
          ),
        );
        if (data.turnStateToken) {
          pendingAutoRunResultsRef.current[data.turnStateToken] = autoResults;
        }
      }
    } catch {
      appendMessage(
        makeChatMessage(
          'msg_err',
          'assistant',
          'Could not reach the backend AI endpoint. Check your server connection.',
          persona,
          { error: 'NETWORK_ERROR' },
        ),
      );
    } finally {
      setIsSending(false);
    }
  };

  const handleApproveCall = async (call: AiPendingToolCall) => {
    await runToolBatchAndContinue(activeTurnToken, [call]);
  };

  const handleDenyCall = (call: AiPendingToolCall) => {
    setDeniedIds((prev) => new Set(prev).add(call.callId));
    onNotify(`Denied "${call.title}".`);
  };

  const handleVoiceToggle = () => {
    setVoiceNote(null);
    if (isListening && recognitionRef.current) {
      try {
        recognitionRef.current.stop();
      } catch {
        // ignore
      }
      recognitionRef.current = null;
      setIsListening(false);
      return;
    }
    type SpeechRecInstance = {
      lang: string;
      interimResults: boolean;
      onresult: (e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void;
      onerror: () => void;
      onend: () => void;
      start: () => void;
      stop: () => void;
    };
    const w = window as unknown as {
      SpeechRecognition?: new () => SpeechRecInstance;
      webkitSpeechRecognition?: new () => SpeechRecInstance;
    };
    const Rec = w.SpeechRecognition || w.webkitSpeechRecognition;
    if (!Rec) {
      setVoiceNote('Voice dictation is not supported in this browser. Type your message instead.');
      return;
    }
    try {
      const rec = new Rec();
      rec.lang = language === 'hi' ? 'hi-IN' : 'en-IN';
      rec.interimResults = false;
      recognitionRef.current = rec;
      setIsListening(true);
      rec.onresult = (event) => {
        const transcript = event.results?.[0]?.[0]?.transcript ?? '';
        if (transcript) {
          setDraftInput((prev) => (prev ? `${prev} ${transcript}` : transcript));
        }
      };
      rec.onerror = () => {
        recognitionRef.current = null;
        setVoiceNote('Voice recognition stopped or microphone permission was denied.');
        setIsListening(false);
      };
      rec.onend = () => {
        recognitionRef.current = null;
        setIsListening(false);
      };
      rec.start();
    } catch {
      recognitionRef.current = null;
      setVoiceNote('Could not start voice dictation.');
      setIsListening(false);
    }
  };

  const handleOpenExtractPicker = () => {
    if (!extractConsent) {
      setExtractError(
        language === 'hi'
          ? 'फ़ाइल चुनने से पहले कृपया नीचे सहमति बॉक्स पर टिक करें।'
          : 'Please tick the consent box below before choosing a Nakal PDF or image.',
      );
      document.getElementById('nakal-extract')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      window.setTimeout(() => extractConsentRef.current?.focus(), 180);
      return;
    }
    setExtractError(null);
    extractFileInputRef.current?.click();
  };

  const handleExtractNakalFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!extractConsent) {
      setExtractError('Please confirm consent to send this PDF/image for structured extraction.');
      return;
    }
    const mime = file.type.toLowerCase();
    if (!AI_ALLOWED_ATTACHMENT_MIMES.has(mime)) {
      setExtractError('Only PDF, PNG, JPEG, or WebP files are supported.');
      return;
    }
    if (file.size > AI_MAX_ATTACHMENT_BYTES) {
      setExtractError('File exceeds the 5 MB limit.');
      return;
    }
    setExtracting(true);
    setExtractError(null);
    setExtractedDoc(null);
    try {
      const base64Data = await fileToBase64(file);
      const res = await fetch('/api/ai/extract-nakal', {
        method: 'POST',
        headers: await getVerifiedAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          model: selectedModel,
          attachment: {
            id: `nakal_up_${Date.now()}`,
            name: file.name,
            mimeType: mime,
            sizeBytes: file.size,
            base64Data,
          },
        }),
      });
      const parsed = await parseJsonSafe<{
        ok: boolean;
        document?: NakalStructuredDocument;
        errorMessage?: string;
      }>(res);
      if (!parsed.ok) {
        setExtractError(parsed.error);
        return;
      }
      const data = parsed.data;
      if (!data.ok || !data.document) {
        setExtractError(data.errorMessage || 'Extraction failed.');
        return;
      }
      setExtractedDoc(data.document);
    } catch {
      setExtractError('Network error during extraction.');
    } finally {
      setExtracting(false);
    }
  };

  const handleRunCompare = () => {
    const a = vaultRecords.find((r) => r.id === compareA);
    const b = vaultRecords.find((r) => r.id === compareB);
    if (!a || !b) {
      onNotify('Select two saved Vault records to compare.');
      return;
    }
    setComparisonResult(compareJamabandiRecords(a, b));
  };

  const handleSaveExtractionToVault = () => {
    if (!extractedDoc) return;
    const now = Date.now();
    const rec: SavedRecord = {
      id: `vault_ai_${now}`,
      title: `Nakal Review - ${extractedDoc.recordIdentity.village.normalizedValue || extractedDoc.source.fileName || 'Uploaded'}`,
      recordType: 'NAKAL',
      district: extractedDoc.recordIdentity.district.normalizedValue || '',
      tehsil: extractedDoc.recordIdentity.tehsil.normalizedValue || '',
      village: extractedDoc.recordIdentity.village.normalizedValue || '',
      khewatNumber: extractedDoc.recordIdentity.khewat.normalizedValue || '',
      khasraNumber: extractedDoc.khasraRows[0]?.khasraNumber || '',
      ownerName: extractedDoc.owners[0]?.rawOwnerText || '',
      sourceUrl: 'https://jamabandi.nic.in/',
      savedAtMillis: now,
      fileSizeBytes: 0,
      folder: 'AI Reviews',
      tags: ['ai-reviewed', 'needs-verification'],
      notes: 'Structured fields extracted by AI and confirmed by user for reference only.',
      tables: [
        {
          title: 'Owners & Shares',
          headers: ['Owner (Raw)', 'Share', 'Area', 'Confidence'],
          rows: extractedDoc.owners.map((o) => [
            o.rawOwnerText,
            o.shareFraction || '-',
            o.areaText || '-',
            o.confidence,
          ]),
        },
        {
          title: 'Khasra Rows',
          headers: ['Khasra', 'Area', 'Unit', 'Land Type', 'Confidence'],
          rows: extractedDoc.khasraRows.map((k) => [
            k.khasraNumber,
            k.areaValue || '-',
            k.areaUnit || '-',
            k.landType || '-',
            k.confidence,
          ]),
        },
      ],
    };
    onSaveExtractedRecord(rec);
    onNotify('Saved reviewed Nakal summary to local Vault.');
  };

  const shareCalc = useMemo(() => {
    if (!shareArea.trim() || !shareFraction.trim()) return null;
    return calculateRecordedShare({
      totalAreaInput: shareArea,
      areaUnit: shareUnit,
      shareInput: shareFraction,
    });
  }, [shareArea, shareUnit, shareFraction]);

  const filteredTools = useMemo(() => {
    if (toolFilter === 'all') return JAMABANDI_TOOL_REGISTRY;
    return JAMABANDI_TOOL_REGISTRY.filter((t) => t.category === toolFilter);
  }, [toolFilter]);

  const activeVaultRecords = useMemo(
    () => vaultRecords.filter((r) => r.trashedAtMillis == null),
    [vaultRecords],
  );

  const exportSessionJson = () => {
    if (!activeSession) return;
    const blob = new Blob([JSON.stringify(activeSession, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `jamabandi_ai_chat_${activeSession.id}.json`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 5000);
  };

  const isHindi = language === 'hi';

  const handleRobotTap = () => {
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
      onNotify(
        isHindi ? 'नमस्ते! आज क्या भूमि रिकॉर्ड देखें?' : 'Namaste! Ready to explore your land records.',
      );
      if (celebrateTimerRef.current !== null) window.clearTimeout(celebrateTimerRef.current);
      celebrateTimerRef.current = window.setTimeout(() => setRobotCelebrate(false), 1800);
    }
  };

  const handleCopyMessage = async (msg: AiChatMessage) => {
    const structured = extractStructuredRows(msg);
    const parts = [msg.text];
    if (structured.length > 0) {
      parts.push('', ...structured.map((r) => `${r.label}: ${r.value}`));
    }
    const note = getCardNoteText(msg, isHindi);
    if (note) parts.push('', `Note: ${note}`);
    const payload = parts.join('\n').trim();
    try {
      await navigator.clipboard.writeText(payload);
      setCopiedMsgId(msg.id);
      if (copyTimerRef.current !== null) window.clearTimeout(copyTimerRef.current);
      copyTimerRef.current = window.setTimeout(() => setCopiedMsgId(null), 1800);
    } catch {
      onNotify(isHindi ? 'कॉपी करने में असमर्थ।' : 'Unable to copy to clipboard.');
    }
  };

  const handleDownloadMessagePdf = (msg: AiChatMessage) => {
    const structured = extractStructuredRows(msg);
    const note = getCardNoteText(msg, isHindi);
    const tables =
      structured.length > 0
        ? [
            {
              title: 'Structured Summary',
              headers: ['Field', 'Value'],
              rows: structured.map((r) => [r.label, r.value]),
            },
          ]
        : [
            {
              title: 'AI Response Summary',
              headers: ['Detail'],
              rows: msg.text
                .split('\n')
                .map((line) => line.trim())
                .filter(Boolean)
                .slice(0, 60)
                .map((line) => [line]),
            },
          ];

    const { dataUrl, hasDevanagariWarning } = generatePdfDataUrlFromTables({
      title: 'Jamabandi AI Summary (Informational Only - Not Valid for Legal Use)',
      sourceUrl: 'https://jamabandi.nic.in/',
      tables,
      serverNotice: note,
      metadataLine: `Generated: ${new Date(msg.createdAtMillis).toLocaleString('en-IN')}  |  Model: ${msg.modelUsed || selectedModel}  |  Not an official certified copy`,
    });
    const ok = downloadDataUrlAsPdf(dataUrl, `jamabandi_ai_${msg.id}`);
    if (!ok) {
      onNotify(isHindi ? 'इस ब्राउज़र में PDF डाउनलोड विफल रहा।' : 'Unable to download PDF in this browser.');
      return;
    }
    onNotify(
      hasDevanagariWarning
        ? isHindi
          ? 'PDF डाउनलोड हुई (पूर्ण हिंदी स्क्रिप्ट के लिए Print-to-PDF उपयोग करें)।'
          : 'PDF downloaded (use Print-to-PDF for full Devanagari script).'
        : isHindi
          ? 'सूचनात्मक PDF डाउनलोड हो गई।'
          : 'Informational PDF downloaded.',
    );
  };

  const buildMessageExportPayload = (msg: AiChatMessage) => {
    const structured = extractStructuredRows(msg);
    const tables =
      structured.length > 0
        ? [
            {
              title: 'Structured Summary',
              headers: ['Field', 'Value'],
              rows: structured.map((row) => [row.label, row.value]),
            },
          ]
        : [
            {
              title: 'AI Response Summary',
              headers: ['Detail'],
              rows: msg.text
                .split('\n')
                .map((line) => line.trim())
                .filter(Boolean)
                .slice(0, 60)
                .map((line) => [line]),
            },
          ];
    return {
      title: 'Jamabandi AI Summary (Informational Only)',
      sourceUrl: 'https://jamabandi.nic.in/',
      tables,
      bodyText: msg.text,
      serverNotice:
        msg.provenanceNote ||
        'Informational AI response only. Verify official records on jamabandi.nic.in.',
      metadataLine: `Generated: ${new Date(msg.createdAtMillis).toLocaleString('en-IN')}  |  Model: ${msg.modelUsed || selectedModel}`,
    };
  };

  const handleDownloadMessageDocx = (msg: AiChatMessage) => {
    const payload = buildMessageExportPayload(msg);
    const bytes = generateDocxBytes(payload);
    const filename = sanitizeExportFileName(`jamabandi_ai_${msg.id}`, 'docx');
    const ok = downloadBytesAsFile(bytes, filename, DOCX_MIME);
    onNotify(
      ok
        ? isHindi
          ? `DOCX डाउनलोड हो गई (${filename})`
          : `Downloaded ${filename}`
        : isHindi
          ? 'DOCX डाउनलोड विफल रहा।'
          : 'Unable to download DOCX.',
    );
  };

  const handleDownloadMessageXlsx = (msg: AiChatMessage) => {
    const payload = buildMessageExportPayload(msg);
    const bytes = generateXlsxBytes(payload);
    const filename = sanitizeExportFileName(`jamabandi_ai_${msg.id}`, 'xlsx');
    const ok = downloadBytesAsFile(bytes, filename, XLSX_MIME);
    onNotify(
      ok
        ? isHindi
          ? `Excel डाउनलोड हो गई (${filename})`
          : `Downloaded ${filename}`
        : isHindi
          ? 'Excel डाउनलोड विफल रहा।'
          : 'Unable to download Excel.',
    );
  };

  const handleShareMessage = (msg: AiChatMessage, format: 'pdf' | 'docx' | 'xlsx' = 'docx') => {
    const payload = buildMessageExportPayload(msg);
    void (async () => {
      let bytes: Uint8Array | null;
      let mime = 'application/pdf';
      if (format === 'docx') {
        bytes = generateDocxBytes(payload);
        mime = DOCX_MIME;
      } else if (format === 'xlsx') {
        bytes = generateXlsxBytes(payload);
        mime = XLSX_MIME;
      } else {
        const { dataUrl } = generatePdfDataUrlFromTables(payload);
        bytes = dataUrlToBytes(dataUrl);
      }
      if (!bytes) {
        onNotify(isHindi ? 'फ़ाइल साझा नहीं हो सकी।' : 'Unable to prepare file to share.');
        return;
      }
      const filename = sanitizeExportFileName(`jamabandi_ai_${msg.id}`, format);
      const status = await shareFileDirectly({
        bytes,
        filename,
        mimeType: mime,
        title: payload.title,
      });
      if (status === 'shared') {
        onNotify(isHindi ? `साझा किया गया: ${filename}` : `Shared ${filename}`);
      } else if (status === 'downloaded') {
        onNotify(
          isHindi
            ? `सीधा शेयर उपलब्ध नहीं — ${filename} डाउनलोड हुई।`
            : `Direct share unavailable — downloaded ${filename}`,
        );
      } else if (status === 'failed') {
        onNotify(isHindi ? 'फ़ाइल साझा नहीं हो सकी।' : 'Unable to share file.');
      }
    })();
  };

  const aiStatusState: 'checking' | 'online' | 'offline' = isCheckingStatus
    ? 'checking'
    : status?.available
      ? 'online'
      : 'offline';
  const aiStatusLabel = isCheckingStatus
    ? isHindi
      ? 'जांच...'
      : 'Checking'
    : status?.available
      ? isHindi
        ? 'ऑनलाइन'
        : 'Online'
      : isHindi
        ? 'अनुपलब्ध'
        : 'Offline';

  const isChatView = subTab === 'chat';
  const availableModels = status?.availableModels?.length ? status.availableModels : DEFAULT_MODELS;
  const activeModelObj =
    availableModels.find((m) => m.id === selectedModel) ?? availableModels[0];
  const recentActiveRecords = useMemo(
    () => vaultRecords.filter((rec) => rec.trashedAtMillis == null),
    [vaultRecords],
  );
  const formatActivityTime = (millis: number): string => {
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
  };

  return (
    <div
      className={`relative bg-gradient-to-b from-[#D7F0FD] via-[#E5F6FE] to-[#DCF2FD] dark:from-[#06152B] dark:via-[#081D3A] dark:to-[#071831] ${
        isChatView
          ? 'flex h-[calc(100dvh-64px)] flex-col overflow-hidden pb-[74px] lg:pb-2.5'
          : 'min-h-[calc(100dvh-64px)] overflow-x-clip pb-[96px] lg:pb-8'
      }`}
    >
      <SoftBlueBackgroundCurve />

      <div
        className={`relative z-10 mx-auto w-full px-3 pt-2.5 sm:px-4 ${
          isChatView ? 'flex min-h-0 max-w-xl flex-1 flex-col' : 'max-w-5xl'
        }`}
      >
        {/* 1. Jamabandi AI Assistant Identity Card (hidden in full-screen chat mode to expand conversation) */}
        <div
          data-testid="ai-assistant-identity-card"
          aria-hidden={isFullScreen}
          className={`shrink-0 overflow-hidden transition-[max-height,opacity,margin] duration-250 ease-out ${
            isFullScreen ? 'pointer-events-none mb-0 max-h-0 opacity-0' : 'mb-2 max-h-40 opacity-100'
          }`}
        >
        <div className="animate-card-enter relative overflow-hidden rounded-[22px] border border-[#C6E4F5] bg-white/95 px-3 py-2 shadow-[0_6px_22px_rgba(14,82,135,0.08)] backdrop-blur-sm dark:border-[#1E3B63] dark:bg-[#0D2140]/95 sm:px-3.5 sm:py-2.5">
          {namasteGlowId > 0 && (
            <div
              key={namasteGlowId}
              aria-hidden="true"
              className="animate-namaste-glow pointer-events-none absolute inset-y-0 left-0 w-2/3 bg-gradient-to-r from-transparent via-[#52EEFF]/35 to-transparent"
            />
          )}
          <div className="relative z-10 flex items-center gap-2.5 sm:gap-3.5">
            <button
              type="button"
              data-testid="ai-robot-avatar-btn"
              aria-label={isHindi ? 'जमाबंदी AI रोबोट' : 'Jamabandi AI Robot'}
              onClick={handleRobotTap}
              className="btn-press shrink-0 rounded-full focus:outline-none"
            >
              <AiRobotAvatar
                className="h-[60px] w-[60px] sm:h-[70px] sm:w-[70px]"
                celebrate={robotCelebrate}
              />
            </button>

            <div className="min-w-0 flex-1">
              <div className="flex items-center justify-between gap-1.5">
                <h1 className="font-display whitespace-nowrap text-[14.5px] font-bold leading-tight tracking-[-0.02em] text-[#003C71] dark:text-white sm:text-[17.5px] sm:tracking-[-0.01em]">
                  {isHindi ? 'जमाबंदी AI सहायक' : 'Jamabandi AI Assistant'}
                </h1>

                <button
                  type="button"
                  data-testid="ai-status-badge"
                  title={isHindi ? 'स्थिति जांचने के लिए टैप करें' : 'Tap to refresh status'}
                  onClick={() => {
                    setSonarBurstId((id) => id + 1);
                    void fetchStatus();
                  }}
                  className={`relative inline-flex shrink-0 items-center gap-1 rounded-full border px-2 py-0.5 text-[10.5px] font-semibold sm:gap-1.5 sm:px-2.5 sm:text-[11px] ${
                    aiStatusState === 'online'
                      ? 'border-[#BCEBD0] bg-[#D9F8E5] text-[#0E8F47]'
                      : aiStatusState === 'checking'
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
                          aiStatusState === 'online'
                            ? 'bg-[#12B75A]'
                            : aiStatusState === 'checking'
                              ? 'bg-[#2C8CE0]'
                              : 'bg-[#D9535D]'
                        }`}
                      />
                    )}
                    <span
                      aria-hidden="true"
                      className={`h-2 w-2 rounded-full sm:h-2.5 sm:w-2.5 ${
                        aiStatusState === 'online'
                          ? 'bg-[#12B75A]'
                          : aiStatusState === 'checking'
                            ? 'bg-[#2C8CE0]'
                            : 'bg-[#D9535D]'
                      }`}
                    />
                  </span>
                  {aiStatusLabel}
                </button>
              </div>

              <p className="mt-0.5 text-[11.5px] font-medium leading-[1.3] text-[#0A4675] dark:text-[#BDD7F2] sm:text-[13px]">
                {isHindi
                  ? 'हिंदी, अंग्रेज़ी या हिंग्लिश में अपने भूमि रिकॉर्ड के बारे में पूछें'
                  : 'Ask anything about your land records in Hindi, English or Hinglish'}
              </p>
            </div>
          </div>

          {statusError && (
            <p className="mt-1.5 rounded-lg border border-red-200 bg-red-50 px-2.5 py-1 text-[10.5px] text-red-700 dark:border-red-900/50 dark:bg-red-950/30 dark:text-red-200">
              Unable to reach AI status: {statusError}
            </p>
          )}
          {!status?.available && !statusError && status?.note && (
            <p className="mt-1.5 rounded-lg border border-amber-200 bg-amber-50 px-2.5 py-1 text-[10.5px] text-amber-800 dark:border-amber-900/50 dark:bg-amber-950/30 dark:text-amber-200">
              {status.note}
            </p>
          )}
        </div>
        </div>

        {/* 2. Compact 4-Pill Feature Tab Row: Chat | Nakal | AI Tools | Recent Activity */}
        <div
          role="tablist"
          aria-label={isHindi ? 'सहायक अनुभाग' : 'Assistant sections'}
          className="mb-2 flex shrink-0 items-center justify-between gap-1 sm:gap-2"
        >
          {(
            [
              { id: 'chat', label: isHindi ? 'चैट' : 'Chat', icon: MessageSquareText },
              { id: 'nakal', label: isHindi ? 'नकल' : 'Nakal', icon: FileText },
              { id: 'tools', label: isHindi ? 'AI टूल्स' : 'AI Tools', icon: Wrench },
              { id: 'activity', label: isHindi ? 'गतिविधि' : 'Recent Activity', icon: History },
            ] as Array<{ id: AiSubTab; label: string; icon: typeof Bot }>
          ).map((tab) => {
            const Icon = tab.icon;
            const active = subTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={active}
                data-testid={`ai-subtab-${tab.id}`}
                onClick={() => {
                  setShowModelMenu(false);
                  setSubTab(tab.id);
                }}
                className={`btn-press inline-flex shrink-0 items-center justify-center gap-1 whitespace-nowrap rounded-full border px-2.5 py-1.5 text-[10.5px] font-bold shadow-[0_2px_8px_rgba(14,82,135,0.08)] transition-all sm:flex-1 sm:gap-1.5 sm:px-3.5 sm:text-[12px] ${
                  active
                    ? 'border-[#0070E0] bg-gradient-to-r from-[#1895F6] to-[#0068D8] text-white shadow-[0_4px_12px_rgba(0,104,216,0.3)]'
                    : 'border-[#C6E4F5] bg-white/95 text-[#003C71] hover:border-[#8AD1F6] hover:bg-white dark:border-[#1E3B63] dark:bg-[#0D2140]/95 dark:text-[#CBE6FF]'
                }`}
              >
                <Icon
                  className={`h-3.5 w-3.5 shrink-0 ${
                    active ? 'text-white' : 'text-[#007CE0] dark:text-[#55BEFF]'
                  }`}
                  aria-hidden="true"
                />
                <span>{tab.label}</span>
              </button>
            );
          })}
        </div>

        {/* -------------------- CHAT TAB (Exact Open Airy Soft Blue Screenshot UI) -------------------- */}
        {isChatView && (
          <div className="flex min-h-0 flex-1 flex-col">
            {/* 3. Utility Row: Left Compact Gemini Pill Dropdown | Right Chat History > */}
            <div className="relative z-20 mb-2 flex shrink-0 items-center justify-between gap-2 px-0.5">
              <div ref={modelMenuRef} className="relative">
                <button
                  type="button"
                  data-testid="ai-model-dropdown-btn"
                  aria-haspopup="menu"
                  aria-expanded={showModelMenu}
                  onClick={() => setShowModelMenu((v) => !v)}
                  className="btn-press inline-flex items-center gap-1.5 rounded-full border border-[#CBE6F7] bg-white/95 px-3 py-1.5 text-[12.5px] font-bold text-[#003C71] shadow-[0_3px_10px_rgba(14,82,135,0.08)] hover:border-[#8AD1F6] dark:border-[#244670] dark:bg-[#0D2140]/95 dark:text-white"
                >
                  <GoogleGMark className="h-[17px] w-[17px]" />
                  <span>Gemini</span>
                  <ChevronDown
                    className={`h-3.5 w-3.5 text-[#003C71] transition-transform dark:text-[#A9C6E4] ${
                      showModelMenu ? 'rotate-180' : ''
                    }`}
                    aria-hidden="true"
                  />
                </button>

                {showModelMenu && (
                  <div
                    role="menu"
                    aria-label={isHindi ? 'Gemini मॉडल चुनें' : 'Select Gemini model'}
                    data-testid="ai-model-menu"
                    className="animate-modal-in absolute left-0 top-full z-40 mt-1.5 w-60 overflow-hidden rounded-2xl border border-[#C6E4F5] bg-white/98 p-1.5 shadow-[0_12px_32px_rgba(14,82,135,0.18)] backdrop-blur-md dark:border-[#1E3B63] dark:bg-[#0D2140]"
                  >
                    <p className="px-2.5 pb-1 pt-1 text-[10px] font-bold uppercase tracking-wider text-[#54758A] dark:text-[#8FB0CE]">
                      {isHindi ? 'मॉडल' : 'Supported Models'}
                    </p>
                    {availableModels.map((m) => {
                      const active = selectedModel === m.id;
                      return (
                        <button
                          key={m.id}
                          type="button"
                          role="menuitemradio"
                          aria-checked={active}
                          data-testid={`ai-model-${m.id}`}
                          onClick={() => {
                            setSelectedModel(m.id);
                            setShowModelMenu(false);
                          }}
                          className={`flex w-full items-start gap-2 rounded-xl px-2.5 py-2 text-left transition-colors ${
                            active
                              ? 'bg-[#E5F4FE] text-[#003C71] dark:bg-[#17355B] dark:text-white'
                              : 'text-[#0A4675] hover:bg-[#F3FAFF] dark:text-[#CBE6FF] dark:hover:bg-white/5'
                          }`}
                        >
                          <GoogleGMark className="mt-0.5 h-4 w-4" />
                          <span className="min-w-0 flex-1">
                            <span className="block truncate text-[12px] font-bold">{m.label}</span>
                            <span className="block truncate text-[10.5px] text-[#54758A] dark:text-[#8FB0CE]">
                              {m.description}
                            </span>
                          </span>
                          {active && (
                            <Check className="mt-0.5 h-4 w-4 shrink-0 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                          )}
                        </button>
                      );
                    })}
                    <div className="mt-1 border-t border-[#E4F1FA] pt-1.5 px-2.5 pb-1 dark:border-[#1E3B63]">
                      <label className="block text-[10px] font-bold uppercase tracking-wider text-[#54758A] dark:text-[#8FB0CE]">
                        {isHindi ? 'असिस्टेंट शैली' : 'Persona'}
                      </label>
                      <select
                        aria-label="Assistant persona"
                        value={persona}
                        onChange={(e) => setPersona(e.target.value as typeof persona)}
                        className="mt-1 w-full rounded-lg border border-[#CBE6F7] bg-[#F4FAFF] px-2 py-1 text-[11px] font-semibold text-[#003C71] focus:border-[#007CE0] focus:outline-none dark:border-[#244670] dark:bg-[#0A1D38] dark:text-white"
                      >
                        {PERSONAS.map((p) => (
                          <option key={p.id} value={p.id}>
                            {p.label}
                          </option>
                        ))}
                      </select>
                      <p className="mt-1 truncate text-[10px] text-[#54758A] dark:text-[#8FB0CE]">
                        {activeModelObj?.label} • {isHindi ? 'चैट सुरक्षित रहेगी' : 'Context preserved'}
                      </p>
                    </div>
                  </div>
                )}
              </div>

              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  data-testid="ai-chat-history-btn"
                  onClick={() => {
                    setShowModelMenu(false);
                    setShowSessions(true);
                  }}
                  className="btn-press inline-flex items-center gap-1.5 rounded-full px-2 py-1 text-[12.5px] font-bold text-[#003C71] transition-colors hover:bg-white/60 dark:text-[#66C4FF] dark:hover:bg-white/10"
                >
                  <History className="h-[17px] w-[17px] text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                  <span className="whitespace-nowrap">{isHindi ? 'चैट इतिहास' : 'Chat History'}</span>
                </button>

                <span
                  aria-hidden="true"
                  className="h-5 w-px bg-[#B7DBF2] dark:bg-[#244670]"
                />

                <button
                  type="button"
                  data-testid="ai-fullscreen-btn"
                  aria-pressed={isFullScreen}
                  aria-label={
                    isFullScreen
                      ? isHindi
                        ? 'सामान्य दृश्य पर लौटें'
                        : 'Exit full-screen chat'
                      : isHindi
                        ? 'पूर्ण स्क्रीन चैट'
                        : 'Expand chat to full screen'
                  }
                  title={
                    isFullScreen
                      ? isHindi
                        ? 'सामान्य दृश्य'
                        : 'Exit Full Screen'
                      : isHindi
                        ? 'पूर्ण स्क्रीन'
                        : 'Full Screen'
                  }
                  onClick={() => {
                    setShowModelMenu(false);
                    setIsFullScreen((v) => !v);
                  }}
                  className={`btn-press flex h-9 w-9 shrink-0 items-center justify-center rounded-[11px] border shadow-[0_2px_8px_rgba(14,82,135,0.08)] transition-colors ${
                    isFullScreen
                      ? 'border-[#0070E0] bg-[#0074E0] text-white'
                      : 'border-[#C8E5F4] bg-[#E3F3FD] text-[#0074E0] hover:bg-[#D4EDFC] dark:border-[#244670] dark:bg-[#133157] dark:text-[#55BEFF]'
                  }`}
                >
                  {isFullScreen ? (
                    <Minimize2 className="h-[17px] w-[17px]" aria-hidden="true" />
                  ) : (
                    <Maximize2 className="h-[17px] w-[17px]" aria-hidden="true" />
                  )}
                </button>
              </div>
            </div>

            {/* 4. Open Airy Soft Blue Conversation Area (no heavy outer box!) */}
            <section
              ref={chatStreamRef}
              onScroll={(e) => {
                const el = e.currentTarget;
                isNearBottomRef.current = el.scrollHeight - el.scrollTop - el.clientHeight < 120;
              }}
              aria-label={isHindi ? 'AI बातचीत' : 'AI conversation'}
              data-testid="chat-message-stream"
              className="no-scrollbar min-h-0 flex-1 space-y-3.5 overflow-y-auto px-0.5 py-2"
            >
              {/* Fresh-chat friendly greeting bubble when no messages exist yet */}
              {(!activeSession || activeSession.messages.length === 0) && (
                <div className="space-y-3">
                  <div className="animate-msg-ai flex items-end gap-2">
                    <button
                      type="button"
                      aria-label="Jamabandi AI Avatar"
                      onClick={handleRobotTap}
                      className="btn-press shrink-0 rounded-full focus:outline-none"
                    >
                      <AiRobotAvatar className="h-10 w-10" />
                    </button>
                    <div className="max-w-[74%] rounded-[18px] rounded-tl-[6px] bg-[#CBE6FB] px-3.5 py-2.5 text-[13.5px] font-medium leading-snug text-[#003C71] shadow-[0_2px_8px_rgba(14,82,135,0.06)] dark:bg-[#15365E] dark:text-white">
                      {isHindi
                        ? 'नमस्ते! 👋\nआज मैं आपकी क्या मदद कर सकता हूँ?'
                        : 'Hello! 👋\nHow can I help you today?'}
                    </div>
                  </div>
                  <div className="flex flex-wrap gap-1.5 pl-12">
                    {QUICK_PROMPTS.map((prompt) => (
                      <button
                        key={prompt}
                        type="button"
                        onClick={() => void handleSendMessage(prompt)}
                        className="btn-press rounded-full border border-[#BFE2F6] bg-white/85 px-2.5 py-1 text-[11px] font-semibold text-[#003C71] shadow-sm hover:border-[#6CC4F2] hover:bg-white dark:border-[#244670] dark:bg-[#112A4A] dark:text-[#DCEEFF]"
                      >
                        {prompt}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {activeSession?.messages.map((msg) => {
                if (msg.role === 'user') {
                  return (
                    <div
                      key={msg.id}
                      data-testid="chat-user-bubble"
                      className="animate-msg-user flex flex-col items-end"
                    >
                      <div className="flex max-w-[92%] items-center justify-end gap-2">
                        <div className="rounded-full bg-gradient-to-r from-[#0074E0] to-[#0064D0] px-4 py-2.5 text-white shadow-[0_4px_14px_rgba(0,100,208,0.28)]">
                          <p className="whitespace-pre-wrap text-[13px] font-semibold leading-snug sm:text-[13.5px]">
                            {msg.text}
                          </p>
                          {msg.attachments && msg.attachments.length > 0 && (
                            <div className="mt-1.5 flex flex-wrap gap-1">
                              {msg.attachments.map((att) => (
                                <span
                                  key={att.id}
                                  className="inline-flex items-center gap-1 rounded-full bg-white/20 px-2 py-0.5 text-[10px] font-medium text-white"
                                >
                                  <Paperclip className="h-2.5 w-2.5" aria-hidden="true" />
                                  {att.name} ({formatBytes(att.sizeBytes)})
                                </span>
                              ))}
                            </div>
                          )}
                        </div>
                        <span
                          aria-hidden="true"
                          className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full border-2 border-white/80 bg-[#1B92F5] text-white shadow-[0_3px_10px_rgba(0,116,224,0.26)]"
                        >
                          <User className="h-4.5 w-4.5 fill-current" />
                        </span>
                      </div>
                      <div className="mr-10 mt-1 flex items-center gap-1 text-[10.5px] font-medium text-[#3C6687] dark:text-[#A9C9E8]">
                        <span>{formatChatTimestamp(msg.createdAtMillis)}</span>
                        <CheckCheck className="h-3.5 w-3.5 text-[#007CE0] dark:text-[#55BEFF]" aria-label="Sent" />
                      </div>
                    </div>
                  );
                }

                const structuredRows = extractStructuredRows(msg);
                const noteText = getCardNoteText(msg, isHindi);
                const isCopied = copiedMsgId === msg.id;
                const looksLikeStructuredBlock =
                  /^(?:#{1,3}\s|\|.*\|)|```|(?:^|\n)(?:Note|Warning|Tip|Important|Caution):|\s(?:->|→)\s/m.test(
                    msg.text,
                  ) || msg.text.trimStart().startsWith('{');
                const isRichReply =
                  Boolean(msg.error) ||
                  structuredRows.length > 0 ||
                  Boolean(msg.pendingToolCalls?.length) ||
                  Boolean(msg.toolResults?.length) ||
                  looksLikeStructuredBlock;

                if (!isRichReply) {
                  return (
                    <div
                      key={msg.id}
                      data-testid="chat-assistant-card"
                      className={`${reducedMotion ? '' : 'animate-msg-ai'} flex items-end gap-2`}
                    >
                      <button
                        type="button"
                        aria-label="Jamabandi AI Avatar"
                        onClick={handleRobotTap}
                        className="btn-press shrink-0 rounded-full focus:outline-none"
                      >
                        <AiRobotAvatar className="h-10 w-10" />
                      </button>
                      <div className="max-w-[72%] rounded-[18px] rounded-tl-[6px] bg-[#CBE6FB] px-3.5 py-2.5 text-[13px] font-medium leading-relaxed text-[#003C71] shadow-[0_2px_8px_rgba(14,82,135,0.06)] dark:bg-[#15365E] dark:text-white sm:text-[13.5px]">
                        <RichMessageRenderer
                          rawText={msg.text}
                          isHindi={isHindi}
                          onCopyFeedback={onNotify}
                        />
                      </div>
                      <span className="mb-0.5 shrink-0 text-[10.5px] font-medium text-[#3C6687] dark:text-[#8FB0CE]">
                        {formatChatTimestamp(msg.createdAtMillis)}
                      </span>
                    </div>
                  );
                }

                return (
                  <div
                    key={msg.id}
                    data-testid="chat-assistant-card"
                    className={`${reducedMotion ? '' : 'animate-msg-ai'} flex items-start gap-2`}
                  >
                    <button
                      type="button"
                      aria-label="Jamabandi AI Avatar"
                      onClick={handleRobotTap}
                      className="btn-press mt-0.5 shrink-0 rounded-full focus:outline-none"
                    >
                      <AiRobotAvatar className="h-9 w-9 sm:h-10 sm:w-10" />
                    </button>

                    <div className="min-w-0 flex-1 space-y-2">
                      <div
                        className={`rounded-[20px] rounded-tl-[6px] border p-3.5 shadow-[0_5px_18px_rgba(14,82,135,0.08)] backdrop-blur-sm ${
                          msg.error
                            ? 'border-red-300/80 bg-[#FFF5F5] text-[#4A1C1C] dark:border-red-700/50 dark:bg-[#2B1519] dark:text-red-100'
                            : 'border-[#C8E5F4] bg-white/95 text-[#245778] dark:border-[#1E3B63] dark:bg-[#0D2140]/95 dark:text-[#DCEEFF]'
                        }`}
                      >
                        <div className="text-[13px] font-medium leading-relaxed text-[#003C71] dark:text-white">
                          <RichMessageRenderer
                            rawText={msg.text}
                            isHindi={isHindi}
                            onCopyFeedback={onNotify}
                          />
                        </div>

                        {structuredRows.length > 0 && (
                          <div className="mt-2.5 border-t border-[#DCEEF9] pt-2.5 dark:border-[#1E3B63]">
                            <dl className="space-y-1.5">
                              {structuredRows.map((row, idx) => {
                                const RowIcon = pickFieldIcon(row.label);
                                return (
                                  <div
                                    key={`${msg.id}_row_${idx}`}
                                    style={{ animationDelay: `${Math.min(idx * 45, 360)}ms` }}
                                    className="animate-row-enter flex items-baseline gap-2 text-[12px]"
                                  >
                                    <span
                                      aria-hidden="true"
                                      className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-md bg-[#E6F4FE] text-[#007CE0] dark:bg-[#17355B] dark:text-[#55BEFF]"
                                    >
                                      <RowIcon className="h-3.5 w-3.5" />
                                    </span>
                                    <dt className="w-[40%] max-w-[132px] shrink-0 font-semibold text-[#245778] dark:text-[#A9C6E4]">
                                      {row.label}
                                    </dt>
                                    <span aria-hidden="true" className="text-[#54758A]">:</span>
                                    <dd className="min-w-0 flex-1 break-words font-bold text-[#003C71] dark:text-white">
                                      {row.value}
                                    </dd>
                                  </div>
                                );
                              })}
                            </dl>
                          </div>
                        )}

                        <div className="mt-2.5 flex items-start gap-2 rounded-[12px] border border-[#C8E5F4] bg-[#E3F3FD] px-2.5 py-2 text-[11px] leading-snug text-[#245778] dark:border-[#244D7A] dark:bg-[#122D4E] dark:text-[#CBE6FF]">
                          <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                          <div>
                            <span className="font-bold text-[#003C71] dark:text-white">
                              {isHindi ? 'नोट:' : 'Note:'}
                            </span>{' '}
                            <span>{noteText}</span>
                          </div>
                        </div>

                        <div className="mt-2 flex items-center justify-end gap-2 text-[10.5px] font-medium text-[#54758A] dark:text-[#8FB0CE]">
                          {msg.modelUsed && (
                            <span className="opacity-80">
                              {msg.modelUsed === 'gemini-3.5-flash-lite' ? 'Flash Lite' : 'Helium'}
                            </span>
                          )}
                          <span>{formatChatTimestamp(msg.createdAtMillis)}</span>
                        </div>

                        <div className="mt-2 flex flex-wrap items-center gap-1 border-t border-[#E6F2FA] pt-2 dark:border-[#1E3B63] sm:gap-1.5">
                          <button
                            type="button"
                            data-testid="ai-action-copy"
                            onClick={() => void handleCopyMessage(msg)}
                            className="btn-press inline-flex items-center gap-1 whitespace-nowrap rounded-full border border-[#BFE2F6] bg-white px-2.5 py-1 text-[10.5px] font-semibold text-[#003C71] hover:bg-[#F1F9FF] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                          >
                            {isCopied ? (
                              <Check className="animate-pop-check h-3 w-3 text-[#0EB05B]" aria-hidden="true" />
                            ) : (
                              <Copy className="h-3 w-3 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                            )}
                            <span>{isCopied ? (isHindi ? 'कॉपी हुआ' : 'Copied') : (isHindi ? 'कॉपी' : 'Copy')}</span>
                          </button>

                          <button
                            type="button"
                            data-testid="ai-action-pdf"
                            onClick={() => handleDownloadMessagePdf(msg)}
                            className="btn-press inline-flex items-center gap-1 whitespace-nowrap rounded-full border border-[#BFE2F6] bg-white px-2.5 py-1 text-[10.5px] font-semibold text-[#003C71] hover:bg-[#F1F9FF] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                          >
                            <Download className="h-3 w-3 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                            <span>{isHindi ? 'PDF' : 'PDF'}</span>
                          </button>

                          <button
                            type="button"
                            data-testid="ai-action-docx"
                            onClick={() => handleDownloadMessageDocx(msg)}
                            className="btn-press inline-flex items-center gap-1 whitespace-nowrap rounded-full border border-[#BFE2F6] bg-white px-2.5 py-1 text-[10.5px] font-semibold text-[#003C71] hover:bg-[#F1F9FF] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                          >
                            <FileText className="h-3 w-3 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                            <span>DOCX</span>
                          </button>

                          <button
                            type="button"
                            data-testid="ai-action-xlsx"
                            onClick={() => handleDownloadMessageXlsx(msg)}
                            className="btn-press inline-flex items-center gap-1 whitespace-nowrap rounded-full border border-[#BCEBD0] bg-[#ECFDF5] px-2.5 py-1 text-[10.5px] font-semibold text-[#065F46] hover:bg-[#D1FAE5] dark:border-[#1E6E4F] dark:bg-[#0D2E23] dark:text-[#A7F3D0]"
                          >
                            <FileSpreadsheet className="h-3 w-3" aria-hidden="true" />
                            <span>Excel</span>
                          </button>

                          <button
                            type="button"
                            data-testid="ai-action-share"
                            onClick={() => handleShareMessage(msg, 'docx')}
                            className="btn-press inline-flex items-center gap-1 whitespace-nowrap rounded-full border border-[#BFE2F6] bg-white px-2.5 py-1 text-[10.5px] font-semibold text-[#003C71] hover:bg-[#F1F9FF] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                          >
                            <Share2 className="h-3 w-3 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                            <span>{isHindi ? 'शेयर' : 'Share'}</span>
                          </button>

                          <button
                            type="button"
                            data-testid="ai-action-details"
                            onClick={() => setDetailModalMsg(msg)}
                            className="btn-press inline-flex items-center gap-1 whitespace-nowrap rounded-full border border-[#BFE2F6] bg-white px-2.5 py-1 text-[10.5px] font-semibold text-[#003C71] hover:bg-[#F1F9FF] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                          >
                            <Search className="h-3 w-3 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                            <span>{isHindi ? 'विवरण देखें' : 'View Details'}</span>
                          </button>
                        </div>
                      </div>

                      {msg.toolResults && msg.toolResults.length > 0 && (
                        <div className="flex flex-wrap gap-1.5 pl-1">
                          {msg.toolResults.map((res, idx) => (
                            <span
                              key={`${msg.id}_tb_${idx}`}
                              className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[10.5px] font-semibold ${
                                res.ok
                                  ? 'border-[#BCEBD0] bg-[#D9F8E5] text-[#0E8F47]'
                                  : 'border-[#F2C7CB] bg-[#FDEEEF] text-[#B8323E]'
                              }`}
                            >
                              {res.ok ? (
                                <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                              ) : (
                                <XCircle className="h-3 w-3" aria-hidden="true" />
                              )}
                              <span>{res.tool}</span>
                            </span>
                          ))}
                        </div>
                      )}

                      {msg.pendingToolCalls && msg.pendingToolCalls.length > 0 && (
                        <div className="space-y-2">
                          {msg.pendingToolCalls.map((call) => {
                            const executed = executedIds[call.callId];
                            const denied = deniedIds.has(call.callId);
                            return (
                              <div
                                key={call.callId}
                                className="animate-card-enter rounded-[18px] border border-amber-300 bg-[#FFF9EB] p-3 text-xs text-[#4B3200] shadow-sm dark:border-amber-600/50 dark:bg-[#2F2410] dark:text-amber-100"
                              >
                                <div className="flex items-center justify-between gap-2">
                                  <span className="inline-flex items-center gap-1.5 font-bold">
                                    <ShieldAlert className="h-4 w-4 text-amber-500" aria-hidden="true" />
                                    {call.title}
                                  </span>
                                  <span className="rounded-full bg-amber-500/20 px-2 py-0.5 text-[10px] font-semibold">
                                    Tier {call.riskTier} • {describeToolRiskTier(call.riskTier)}
                                  </span>
                                </div>
                                <pre className="mt-1.5 overflow-x-auto rounded-lg bg-black/5 p-2 text-[10px] dark:bg-black/25">
                                  {JSON.stringify(call.arguments, null, 2)}
                                </pre>
                                {executed ? (
                                  <p className="mt-2 text-[11px] font-semibold text-emerald-700 dark:text-emerald-400">
                                    {executed.ok ? 'Executed:' : 'Failed:'} {executed.summary}
                                  </p>
                                ) : denied ? (
                                  <p className="mt-2 text-[11px] font-semibold opacity-75">
                                    Denied by user.
                                  </p>
                                ) : (
                                  <div className="mt-2 flex gap-2">
                                    <button
                                      type="button"
                                      disabled={isSending}
                                      onClick={() => void handleApproveCall(call)}
                                      className="btn-press rounded-full bg-[#007CE0] px-3.5 py-1.5 text-[11px] font-semibold text-white shadow-sm hover:brightness-105 disabled:opacity-50"
                                    >
                                      Approve &amp; Run
                                    </button>
                                    <button
                                      type="button"
                                      disabled={isSending}
                                      onClick={() => handleDenyCall(call)}
                                      className="btn-press rounded-full border border-[#BFE2F6] bg-white px-3.5 py-1.5 text-[11px] font-semibold text-[#003C71] hover:bg-[#F1F9FF] disabled:opacity-50"
                                    >
                                      Deny
                                    </button>
                                  </div>
                                )}
                              </div>
                            );
                          })}
                        </div>
                      )}
                    </div>
                  </div>
                );
              })}

              {/* 5. Soft Pale-Blue 3-Dot Typing Indicator */}
              {isSending && (
                <div
                  role="status"
                  aria-label="Jamabandi AI is preparing a response"
                  data-testid="ai-typing-indicator"
                  className="animate-msg-ai flex items-center gap-2"
                >
                  <AiRobotAvatar className="h-10 w-10" />
                  <div className="inline-flex items-center gap-1.5 rounded-[18px] rounded-tl-[6px] bg-[#CBE6FB] px-4 py-3 shadow-[0_2px_8px_rgba(14,82,135,0.06)] dark:bg-[#15365E]">
                    <span className="typing-dot h-2 w-2 rounded-full bg-[#0074E0]" style={{ animationDelay: '0ms' }} />
                    <span className="typing-dot h-2 w-2 rounded-full bg-[#0074E0]" style={{ animationDelay: '160ms' }} />
                    <span className="typing-dot h-2 w-2 rounded-full bg-[#0074E0]" style={{ animationDelay: '320ms' }} />
                  </div>
                </div>
              )}
              <div ref={chatEndRef} />
            </section>

            {/* 6. Anchored Message Composer immediately above Bottom Nav */}
            <div data-testid="home-ai-composer" className="shrink-0 space-y-1.5 pb-1 pt-2">
              {attachments.length > 0 && (
                <div className="animate-card-enter space-y-1.5 rounded-2xl border border-[#C6E4F5] bg-white/95 p-2.5 shadow-md dark:border-[#1E3B63] dark:bg-[#0D2140]/95">
                  <div className="flex flex-wrap gap-1.5">
                    {attachments.map((att) => (
                      <span
                        key={att.id}
                        className="inline-flex items-center gap-1.5 rounded-full border border-[#BFE2F6] bg-[#EFF8FE] px-2.5 py-0.5 text-[11px] font-medium text-[#003C71] dark:border-[#244670] dark:bg-[#102747] dark:text-[#DCEEFF]"
                      >
                        <FileText className="h-3 w-3 text-[#007CE0]" aria-hidden="true" />
                        {att.name} ({formatBytes(att.sizeBytes)})
                        <button
                          type="button"
                          aria-label={`Remove ${att.name}`}
                          onClick={() =>
                            setAttachments((prev) => prev.filter((item) => item.id !== att.id))
                          }
                        >
                          <X className="h-3 w-3" />
                        </button>
                      </span>
                    ))}
                  </div>
                  <label className="flex cursor-pointer items-center gap-2 text-[11px] text-[#316083] dark:text-[#A9C6E4]">
                    <input
                      type="checkbox"
                      checked={uploadConsent}
                      onChange={(e) => setUploadConsent(e.target.checked)}
                    />
                    I consent to sending these selected document(s) to the server Gemini AI for this reply.
                  </label>
                </div>
              )}

              {voiceNote && (
                <p className="rounded-xl border border-amber-200 bg-amber-50/95 px-3 py-1 text-[11px] text-amber-800 shadow-sm dark:border-amber-800/50 dark:bg-amber-950/80 dark:text-amber-200">
                  {voiceNote}
                </p>
              )}

              <div className="flex items-center gap-2">
                <input
                  ref={fileInputRef}
                  type="file"
                  multiple
                  accept=".pdf,image/png,image/jpeg,image/webp"
                  className="hidden"
                  onChange={(e) => void handleAttachFiles(e)}
                />
                <button
                  type="button"
                  title="Attach PDF or image (max 4, 5 MB each)"
                  aria-label={isHindi ? 'फ़ाइल संलग्न करें' : 'Attach document'}
                  onClick={() => fileInputRef.current?.click()}
                  className="btn-press flex h-[48px] w-[48px] shrink-0 items-center justify-center rounded-full border border-[#C6E4F5] bg-white/95 text-[#007CE0] shadow-[0_4px_16px_rgba(14,82,135,0.1)] hover:bg-[#F2FAFF] dark:border-[#244670] dark:bg-[#102747] dark:text-[#55BEFF]"
                >
                  <Paperclip className="h-[20px] w-[20px] -rotate-12" aria-hidden="true" />
                </button>

                <div className="flex h-[50px] min-w-0 flex-1 items-center rounded-full border border-[#BEE0F4] bg-white/95 pl-4 pr-2 shadow-[0_4px_18px_rgba(14,82,135,0.1)] focus-within:border-[#3AA4ED] dark:border-[#244670] dark:bg-[#102747]">
                  <textarea
                    ref={chatInputRef}
                    rows={1}
                    data-testid="ai-chat-input"
                    value={draftInput}
                    onChange={(e) => setDraftInput(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && !e.shiftKey) {
                        e.preventDefault();
                        isNearBottomRef.current = true;
                        void handleSendMessage();
                      }
                    }}
                    placeholder={
                      isHindi
                        ? 'खेवट, नकल, ज़मीन के बारे में पूछें...'
                        : 'Ask about Khewat, Nakal, Land...'
                    }
                    className="h-9 min-w-0 flex-1 resize-none overflow-hidden whitespace-nowrap bg-transparent py-0 text-[12.5px] font-medium leading-[36px] text-[#003C71] placeholder-[#6B8AA3] focus:outline-none dark:text-white dark:placeholder-[#89A8C7] sm:text-[13.5px]"
                  />

                  <button
                    type="button"
                    title="Voice dictation"
                    aria-label={isListening ? 'Stop voice dictation' : 'Voice dictation'}
                    onClick={handleVoiceToggle}
                    className={`btn-press flex h-8 w-8 shrink-0 items-center justify-center rounded-full ${
                      isListening
                        ? 'bg-red-500/15 text-red-500'
                        : 'text-[#54758A] hover:bg-[#EFF8FE] hover:text-[#007CE0] dark:text-[#A9C6E4]'
                    }`}
                  >
                    {isListening ? <MicOff className="h-4 w-4" aria-hidden="true" /> : <Mic className="h-4 w-4" aria-hidden="true" />}
                  </button>
                </div>

                <button
                  type="button"
                  data-testid="ai-send-btn"
                  aria-label={isHindi ? 'AI को भेजें' : 'Send to AI'}
                  disabled={isSending || (!draftInput.trim() && attachments.length === 0)}
                  onClick={() => {
                    isNearBottomRef.current = true;
                    void handleSendMessage();
                  }}
                  className="btn-press flex h-[48px] w-[48px] shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-[#1895F6] to-[#0068D8] text-white shadow-[0_4px_14px_rgba(0,104,216,0.34)] hover:brightness-105 disabled:cursor-not-allowed disabled:opacity-65"
                >
                  <Send
                    key={sendLaunchId}
                    className={`h-[20px] w-[20px] -translate-x-[1px] ${sendLaunchId > 0 ? 'animate-send-launch' : ''}`}
                    aria-hidden="true"
                  />
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Chat History Modal (saved AI conversations — distinct from Recent Activity) */}
        {showSessions && (
          <div
            role="dialog"
            aria-modal="true"
            aria-label={isHindi ? 'चैट इतिहास' : 'Chat History'}
            data-testid="ai-chat-history-modal"
            className="fixed inset-0 z-50 flex items-center justify-center p-4"
          >
            <div
              className="animate-backdrop-in fixed inset-0 bg-[#051B36]/45 backdrop-blur-[1px]"
              onClick={() => setShowSessions(false)}
            />
            <div className="animate-modal-in relative z-10 flex max-h-[78vh] w-full max-w-md flex-col overflow-hidden rounded-[24px] border border-[#C6E4F5] bg-white shadow-2xl dark:border-[#1E3B63] dark:bg-[#0D2140]">
              <div className="flex items-center justify-between border-b border-[#DCEEF9] px-4 py-3 dark:border-[#1E3B63]">
                <div className="flex items-center gap-2">
                  <History className="h-5 w-5 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                  <h2 className="font-display text-base font-bold text-[#003C71] dark:text-white">
                    {isHindi ? 'चैट इतिहास' : 'Chat History'}
                  </h2>
                </div>
                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    aria-label="Export current chat"
                    title="Export current chat"
                    onClick={exportSessionJson}
                    className="flex h-8 w-8 items-center justify-center rounded-full border border-[#CBE6F7] bg-[#EFF8FE] text-[#003C71] hover:bg-[#DFF1FD] dark:border-[#244670] dark:bg-[#102747] dark:text-[#A9C6E4]"
                  >
                    <Download className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    data-testid="ai-new-chat-btn"
                    onClick={() => {
                      const next = createEmptySession(persona);
                      setSessions((prev) => [next, ...prev]);
                      setActiveSessionId(next.id);
                      setShowSessions(false);
                      setSubTab('chat');
                    }}
                    className="inline-flex items-center gap-1 rounded-full bg-[#007CE0] px-2.5 py-1 text-[11px] font-bold text-white hover:brightness-105"
                  >
                    <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>{isHindi ? 'नई चैट' : 'New Chat'}</span>
                  </button>
                  <button
                    type="button"
                    aria-label={isHindi ? 'बंद करें' : 'Close'}
                    onClick={() => setShowSessions(false)}
                    className="flex h-8 w-8 items-center justify-center rounded-full text-[#376385] hover:bg-[#EAF5FE] dark:text-[#A9C6E4] dark:hover:bg-white/10"
                  >
                    <X className="h-4 w-4" aria-hidden="true" />
                  </button>
                </div>
              </div>

              <div className="flex-1 space-y-1.5 overflow-y-auto p-3.5">
                {sessions.map((s) => {
                  const isActiveSession = s.id === activeSession?.id;
                  return (
                    <div
                      key={s.id}
                      className={`flex items-center justify-between gap-2 rounded-2xl border px-3 py-2.5 text-xs ${
                        isActiveSession
                          ? 'border-[#8AD1F6] bg-[#E3F3FD] font-semibold text-[#003C71] dark:border-[#2B5889] dark:bg-[#17355B] dark:text-white'
                          : 'border-[#DCEEF9] bg-[#F6FBFF] text-[#316083] hover:bg-[#EAF6FE] dark:border-[#1E3B63] dark:bg-[#102747] dark:text-[#A9C6E4]'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => {
                          setActiveSessionId(s.id);
                          setShowSessions(false);
                          setSubTab('chat');
                        }}
                        className="min-w-0 flex-1 text-left"
                      >
                        <span className="block truncate text-[12.5px] font-bold">{s.title}</span>
                        <span className="block truncate text-[10.5px] opacity-75">
                          {s.messages.length} {isHindi ? 'संदेश' : 'messages'} • {formatActivityTime(s.updatedAtMillis || s.createdAtMillis)}
                        </span>
                      </button>
                      {sessions.length > 1 && (
                        <button
                          type="button"
                          aria-label={`Delete ${s.title}`}
                          onClick={() => {
                            setSessions((prev) => prev.filter((item) => item.id !== s.id));
                            if (activeSessionId === s.id) {
                              const fallback = sessions.find((item) => item.id !== s.id);
                              if (fallback) setActiveSessionId(fallback.id);
                            }
                          }}
                          className="rounded-full p-1.5 text-[#54758A] hover:bg-red-50 hover:text-red-500"
                        >
                          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        )}

      {/* -------------------- NAKAL INTELLIGENCE TAB -------------------- */}
      {subTab === 'nakal' && (
        <div className="space-y-4">
          {/* 4 Primary Action Cards */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <button
              type="button"
              onClick={() => executorRuntimeBase.onOpenService('nakal', 'lookup')}
              className="rounded-2xl border border-[#20C7C2]/30 bg-gradient-to-br from-[#071426] to-[#0D2F53] p-4 text-left text-white transition hover:border-[#20C7C2]"
            >
              <FileSearch className="mb-2 h-6 w-6 text-[#20C7C2]" />
              <div className="text-sm font-bold">Fetch Nakal</div>
              <p className="mt-1 text-[11px] text-slate-300">
                Open Smart Fetch with manual CAPTCHA & PDF export to Jamabandi folder.
              </p>
            </button>
            <button
              type="button"
              onClick={handleOpenExtractPicker}
              className="rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4 text-left transition hover:border-[#20C7C2]"
            >
              <ClipboardList className="mb-2 h-6 w-6 text-[#0B4A9E] dark:text-[#20C7C2]" />
              <div className="text-sm font-bold text-[var(--color-on-surface)]">Read Nakal</div>
              <p className="mt-1 text-[11px] text-[var(--color-on-surface-variant)]">
                Upload a PDF or photo (≤5 MB) for structured review & unclear-row flags.
              </p>
            </button>
            <button
              type="button"
              onClick={() =>
                document.getElementById('nakal-compare')?.scrollIntoView({
                  behavior: 'smooth',
                  block: 'start',
                })
              }
              className="rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4 text-left transition hover:border-[#20C7C2]"
            >
              <GitCompare className="mb-2 h-6 w-6 text-[#0B4A9E] dark:text-[#20C7C2]" />
              <div className="text-sm font-bold text-[var(--color-on-surface)]">Compare Records</div>
              <p className="mt-1 text-[11px] text-[var(--color-on-surface-variant)]">
                Highlight differences across two saved Vault records safely.
              </p>
            </button>
            <button
              type="button"
              onClick={() => {
                setSubTab('chat');
                setDraftInput('Explain my selected Jamabandi Nakal owners, shares, and Khasra entries carefully.');
                window.setTimeout(() => chatInputRef.current?.focus(), 80);
              }}
              className="rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4 text-left transition hover:border-[#20C7C2]"
            >
              <Sparkles className="mb-2 h-6 w-6 text-[#0B4A9E] dark:text-[#20C7C2]" />
              <div className="text-sm font-bold text-[var(--color-on-surface)]">Ask About Nakal</div>
              <p className="mt-1 text-[11px] text-[var(--color-on-surface-variant)]">
                Ask grounded follow-up questions in Chat using your selected record.
              </p>
            </button>
          </div>

          {/* Read Nakal Structured Extractor */}
          <div
            id="nakal-extract"
            className="scroll-mt-20 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4"
          >
            <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
              Read Nakal (PDF / Image Structured Extraction)
            </h2>
            <p className="mt-1 text-xs text-[var(--color-on-surface-variant)]">
              Extracted values are always marked <strong>needs_user_review</strong>. Compare every field with the official Nakal before relying on it.
            </p>
            <label className="mt-3 flex cursor-pointer items-center gap-2 text-xs text-[var(--color-on-surface)]">
              <input
                ref={extractConsentRef}
                type="checkbox"
                checked={extractConsent}
                onChange={(e) => {
                  setExtractConsent(e.target.checked);
                  if (e.target.checked) setExtractError(null);
                }}
              />
              I consent to send the selected file (max 5 MB) to the server Gemini AI for extraction.
            </label>
            <div className="mt-3 flex flex-wrap items-center gap-2">
              <input
                ref={extractFileInputRef}
                type="file"
                accept=".pdf,image/png,image/jpeg,image/webp"
                className="hidden"
                onChange={(e) => void handleExtractNakalFile(e)}
              />
              <button
                type="button"
                disabled={extracting}
                onClick={handleOpenExtractPicker}
                className="inline-flex items-center gap-1.5 rounded-xl bg-[#0B2344] px-4 py-2 text-xs font-bold text-[#20C7C2] hover:bg-[#12345e] disabled:opacity-50"
              >
                <FileSearch className="h-4 w-4" />
                {extracting ? 'Reading document...' : 'Upload Nakal PDF / Image'}
              </button>
            </div>

            {extractError && (
              <div className="mt-3 rounded-xl border border-red-400/40 bg-red-500/10 p-3 text-xs text-red-700 dark:text-red-200">
                {extractError}
              </div>
            )}

            {extractedDoc && (
              <div className="mt-4 space-y-3 rounded-xl border border-[#20C7C2]/30 bg-[var(--color-background)] p-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-1.5 text-xs font-bold text-amber-600 dark:text-amber-300">
                    <AlertTriangle className="h-4 w-4" />
                    Draft Extraction • {extractedDoc.extraction.reviewStatus}
                  </span>
                  <button
                    type="button"
                    onClick={handleSaveExtractionToVault}
                    className="rounded-lg bg-[#0B4A9E] px-3 py-1.5 text-xs font-semibold text-white hover:opacity-95"
                  >
                    Confirm & Save Summary to Vault
                  </button>
                </div>

                <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
                  {Object.values(extractedDoc.recordIdentity).map((field) => (
                    <div
                      key={field.key}
                      className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] p-2 text-xs"
                    >
                      <div className="text-[10px] font-semibold uppercase text-[var(--color-on-surface-variant)]">
                        {field.label}
                      </div>
                      <div className="font-semibold text-[var(--color-on-surface)]">
                        {field.normalizedValue || 'Unreadable / Missing'}
                      </div>
                    </div>
                  ))}
                </div>

                {extractedDoc.owners.length > 0 && (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="border-b border-[var(--color-outline)] text-[10px] uppercase text-[var(--color-on-surface-variant)]">
                        <tr>
                          <th className="py-1.5 pr-2">Owner (Raw)</th>
                          <th className="py-1.5 pr-2">Share</th>
                          <th className="py-1.5 pr-2">Area</th>
                          <th className="py-1.5">Confidence</th>
                        </tr>
                      </thead>
                      <tbody>
                        {extractedDoc.owners.map((o, i) => (
                          <tr key={i} className="border-b border-[var(--color-outline)]/50">
                            <td className="py-1.5 pr-2">{o.rawOwnerText}</td>
                            <td className="py-1.5 pr-2">{o.shareFraction || '-'}</td>
                            <td className="py-1.5 pr-2">{o.areaText || '-'}</td>
                            <td className="py-1.5">{o.confidence}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                {extractedDoc.unclearRegions.length > 0 && (
                  <div className="rounded-lg border border-amber-400/40 bg-amber-500/10 p-2 text-xs text-amber-800 dark:text-amber-200">
                    <strong>Unclear regions flagged:</strong> {extractedDoc.unclearRegions.join('; ')}
                  </div>
                )}
              </div>
            )}
          </div>

          {/* Deterministic Share Fraction Calculator */}
          <div className="rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4">
            <h2 className="flex items-center gap-2 text-sm font-bold text-[var(--color-on-surface)]">
              <Calculator className="h-4 w-4 text-[#20C7C2]" />
              Deterministic Share Fraction Calculator (Offline)
            </h2>
            <div className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-3">
              <input
                type="text"
                placeholder="Total area (e.g. 12)"
                value={shareArea}
                onChange={(e) => setShareArea(e.target.value)}
                className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
              />
              <select
                value={shareUnit}
                onChange={(e) => setShareUnit(e.target.value as 'kanal' | 'marla' | 'acre' | 'sq_yd')}
                className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
              >
                <option value="kanal">Kanal</option>
                <option value="marla">Marla</option>
                <option value="acre">Acre</option>
                <option value="sq_yd">Sq Yard (Gaj)</option>
              </select>
              <input
                type="text"
                placeholder="Share fraction (e.g. 3/1581)"
                value={shareFraction}
                onChange={(e) => setShareFraction(e.target.value)}
                className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
              />
            </div>
            {shareCalc && (
              <div className="mt-3 rounded-xl border border-[#20C7C2]/30 bg-[#071426] p-3 text-xs text-slate-100">
                {shareCalc.valid ? (
                  <>
                    <div className="font-semibold text-[#20C7C2]">{shareCalc.formula}</div>
                    <div className="mt-1 text-[11px] text-slate-300">
                      Share %: {shareCalc.sharePercent}% • Kanal: {shareCalc.shareKanal} • Marla: {shareCalc.shareMarla} • Sq Yd: {shareCalc.shareSqYards}
                    </div>
                  </>
                ) : (
                  <div className="text-amber-300">{shareCalc.error}</div>
                )}
              </div>
            )}
          </div>

          {/* Compare Records */}
          <div
            id="nakal-compare"
            className="scroll-mt-20 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4"
          >
            <h2 className="flex items-center gap-2 text-sm font-bold text-[var(--color-on-surface)]">
              <GitCompare className="h-4 w-4 text-[#20C7C2]" />
              Compare Saved Vault Records
            </h2>
            {activeVaultRecords.length < 2 ? (
              <p className="mt-2 text-xs text-[var(--color-on-surface-variant)]">
                Save at least two Jamabandi records in your local Vault (from Smart Fetch or Read Nakal review) to compare them side by side.
              </p>
            ) : (
              <>
                <div className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-3">
                  <select
                    value={compareA}
                    onChange={(e) => setCompareA(e.target.value)}
                    className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
                  >
                    <option value="">Select Record A...</option>
                    {activeVaultRecords.map((r) => (
                      <option key={r.id} value={r.id}>
                        {r.title}
                      </option>
                    ))}
                  </select>
                  <select
                    value={compareB}
                    onChange={(e) => setCompareB(e.target.value)}
                    className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
                  >
                    <option value="">Select Record B...</option>
                    {activeVaultRecords.map((r) => (
                      <option key={r.id} value={r.id}>
                        {r.title}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    onClick={handleRunCompare}
                    className="rounded-xl bg-[#0B2344] px-4 py-2 text-xs font-bold text-[#20C7C2]"
                  >
                    Compare Now
                  </button>
                </div>
                {comparisonResult && (
                  <div className="mt-3 space-y-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] p-3 text-xs">
                    <div className="font-bold">{comparisonResult.summary}</div>
                    {comparisonResult.warnings.map((w, i) => (
                      <p key={i} className="text-amber-700 dark:text-amber-300">
                        {w}
                      </p>
                    ))}
                    <div className="space-y-1">
                      {comparisonResult.diffs.map((d) => (
                        <div key={d.key} className="flex flex-wrap justify-between gap-2 border-b border-[var(--color-outline)]/40 py-1">
                          <span className="font-semibold">{d.key}</span>
                          <span className="text-[11px] uppercase opacity-75">{d.status}</span>
                          <span className="w-full text-[11px] text-[var(--color-on-surface-variant)]">
                            A: {d.beforeText || '—'} → B: {d.afterText || '—'}
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </>
            )}
          </div>
        </div>
      )}

      {/* -------------------- AI TOOLS TAB -------------------- */}
      {subTab === 'tools' && (
        <div className="space-y-3">
          <CreativeStudioPanel
            isHindi={isHindi}
            characterMode={characterMode}
            reducedMotion={reducedMotion}
            onChangeCharacterMode={handleChangeCharacterMode}
            onToggleReducedMotion={handleToggleReducedMotion}
            onNotify={onNotify}
          />
          <div className="flex flex-wrap gap-1.5">
            {(['all', 'navigation', 'portal', 'nakal', 'vault', 'calculator', 'guide', 'preferences'] as const).map(
              (cat) => (
                <button
                  key={cat}
                  type="button"
                  onClick={() => setToolFilter(cat)}
                  className={`rounded-xl border px-3 py-1.5 text-xs font-semibold capitalize ${
                    toolFilter === cat
                      ? 'border-[#20C7C2] bg-[#0B2344] text-[#20C7C2]'
                      : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface-variant)]'
                  }`}
                >
                  {cat}
                </button>
              ),
            )}
          </div>
          <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
            {filteredTools.map((tool) => (
              <div
                key={tool.name}
                className="flex flex-col justify-between rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-3.5"
              >
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="text-xs font-bold text-[var(--color-on-surface)]">{tool.title}</h3>
                    <span
                      className={`shrink-0 rounded-md px-2 py-0.5 text-[10px] font-semibold ${
                        tool.riskTier === 0
                          ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300'
                          : tool.riskTier === 1
                            ? 'bg-sky-500/15 text-sky-700 dark:text-sky-300'
                            : tool.riskTier === 2
                              ? 'bg-amber-500/15 text-amber-700 dark:text-amber-300'
                              : 'bg-red-500/15 text-red-700 dark:text-red-300'
                      }`}
                    >
                      T{tool.riskTier}
                    </span>
                  </div>
                  <p className="mt-1 text-[11px] text-[var(--color-on-surface-variant)]">
                    {tool.description}
                  </p>
                </div>
                <div className="mt-3 flex items-center justify-between text-[10px] text-[var(--color-on-surface-variant)]">
                  <code>{tool.name}</code>
                  <span>{describeToolRiskTier(tool.riskTier)}</span>
                </div>
              </div>
            ))}
          </div>
          <div className="mt-4 flex items-center justify-between rounded-2xl border border-[#C6E4F5] bg-white/90 px-3.5 py-2.5 text-xs dark:border-[#1E3B63] dark:bg-[#0D2140]/90">
            <div className="min-w-0">
              <p className="font-bold text-[#003C71] dark:text-white">
                {isHindi ? 'सहायक मेमोरी (वैकल्पिक)' : 'Assistant Memory (Opt-in)'}
              </p>
              <p className="text-[11px] text-[#54758A] dark:text-[#8FB0CE]">
                {memoryEnabled ? (isHindi ? 'सक्रिय' : 'Enabled') : (isHindi ? 'बंद' : 'Off')} • {memoryItems.length}{' '}
                {isHindi ? 'नोट्स' : 'notes'}
              </p>
            </div>
            <button
              type="button"
              onClick={() => setSubTab('memory')}
              className="btn-press shrink-0 rounded-full border border-[#BFE2F6] bg-[#EFF8FE] px-3 py-1.5 text-[11px] font-bold text-[#003C71] hover:bg-[#DFF1FD] dark:border-[#244670] dark:bg-[#102747] dark:text-[#CBE6FF]"
            >
              {isHindi ? 'प्रबंधित करें' : 'Manage'}
            </button>
          </div>
        </div>
      )}

      {/* -------------------- RECENT ACTIVITY TAB (real vaultRecords — distinct from Chat History) -------------------- */}
      {subTab === 'activity' && (
        <div
          data-testid="ai-recent-activity-panel"
          className="animate-card-enter rounded-[24px] border border-[#C6E4F5] bg-white/95 p-4 shadow-[0_6px_22px_rgba(14,82,135,0.08)] dark:border-[#1E3B63] dark:bg-[#0D2140]/95"
        >
          <div className="mb-3 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <History className="h-5 w-5 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
              <h2 className="font-display text-[15.5px] font-bold text-[#003C71] dark:text-white">
                {isHindi ? 'हाल की गतिविधि' : 'Recent Activity'}
              </h2>
            </div>
            <span className="text-[11px] font-semibold text-[#54758A] dark:text-[#8FB0CE]">
              {recentActiveRecords.length} {isHindi ? 'रिकॉर्ड' : 'records'}
            </span>
          </div>

          {recentActiveRecords.length === 0 ? (
            <div className="flex flex-col items-center justify-center gap-2 py-8 text-center">
              <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#E5F4FE] text-[#007CE0] dark:bg-[#17355B] dark:text-[#55BEFF]">
                <History className="h-6 w-6" aria-hidden="true" />
              </span>
              <p className="text-sm font-bold text-[#003C71] dark:text-white">
                {isHindi ? 'अभी कोई हालिया गतिविधि नहीं है' : 'No recent activity yet'}
              </p>
              <p className="max-w-xs text-xs text-[#477191] dark:text-[#A9C6E4]">
                {isHindi
                  ? 'जब आप कोई नकल निकालेंगे या रिकॉर्ड सहेजेंगे, वह यहाँ दिखाई देगा।'
                  : 'Fetched Nakals and saved land records will appear here automatically.'}
              </p>
            </div>
          ) : (
            <div className="space-y-2">
              {recentActiveRecords.map((rec) => {
                const details = [
                  rec.village ? (isHindi ? `गांव: ${rec.village}` : `Village: ${rec.village}`) : null,
                  formatActivityTime(rec.savedAtMillis),
                ]
                  .filter(Boolean)
                  .join(' • ');
                return (
                  <button
                    key={rec.id}
                    type="button"
                    onClick={() => {
                      onSelectVaultRecord(rec.id);
                      setSubTab('nakal');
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
                      <p className="truncate text-[13.5px] font-bold leading-snug text-[#003C71] dark:text-white">
                        {rec.title}
                      </p>
                      <p className="truncate text-[11.5px] font-medium text-[#376385] dark:text-[#A9C6E4]">
                        {details}
                      </p>
                    </div>
                    <span
                      aria-hidden="true"
                      className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full border border-[#B5E0FA] bg-[#CFEBFD] text-[#007CE0] dark:border-[#2B5889] dark:bg-[#183C66] dark:text-[#66C4FF]"
                    >
                      <FileText className="h-4 w-4" />
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* -------------------- MEMORY TAB (preserved — accessible via AI Tools > Manage) -------------------- */}
      {subTab === 'memory' && (
        <div className="rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
                Opt-in Assistant Memory
              </h2>
              <p className="text-xs text-[var(--color-on-surface-variant)]">
                Off by default for privacy. Never stores cookies, passwords, CAPTCHA answers, or full PDF bytes.
              </p>
            </div>
            <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-semibold">
              <input
                type="checkbox"
                checked={memoryEnabled}
                onChange={(e) => setMemoryEnabled(e.target.checked)}
              />
              {memoryEnabled ? 'Enabled' : 'Disabled'}
            </label>
          </div>

          <div className="mt-4 flex flex-wrap gap-2">
            <select
              value={newMemoryCategory}
              onChange={(e) => setNewMemoryCategory(e.target.value as AiMemoryItem['category'])}
              className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
            >
              <option value="preference">Preference</option>
              <option value="terminology">Terminology</option>
              <option value="note">Note</option>
            </select>
            <input
              type="text"
              value={newMemoryText}
              onChange={(e) => setNewMemoryText(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  const text = newMemoryText.trim();
                  if (!text) return;
                  setMemoryItems((prev) => [
                    {
                      id: `mem_${Date.now()}`,
                      category: newMemoryCategory,
                      text: text.slice(0, 200),
                      createdAtMillis: Date.now(),
                    },
                    ...prev,
                  ]);
                  setNewMemoryText('');
                }
              }}
              placeholder="e.g. Prefer Kanal & Marla units in replies"
              className="min-w-[200px] flex-1 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
            />
            <button
              type="button"
              onClick={() => {
                const text = newMemoryText.trim();
                if (!text) return;
                setMemoryItems((prev) => [
                  {
                    id: `mem_${Date.now()}`,
                    category: newMemoryCategory,
                    text: text.slice(0, 200),
                    createdAtMillis: Date.now(),
                  },
                  ...prev,
                ]);
                setNewMemoryText('');
              }}
              className="rounded-xl bg-[#0B2344] px-4 py-2 text-xs font-bold text-[#20C7C2]"
            >
              Add Note
            </button>
          </div>

          <div className="mt-4 space-y-2">
            {memoryItems.length === 0 ? (
              <p className="text-xs text-[var(--color-on-surface-variant)]">No saved memory notes.</p>
            ) : (
              <>
                {memoryItems.map((item) => (
                  <div
                    key={item.id}
                    className="flex items-center justify-between gap-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs"
                  >
                    <div>
                      <span className="mr-2 rounded bg-[#20C7C2]/15 px-1.5 py-0.5 text-[10px] font-semibold uppercase text-[#0B4A9E] dark:text-[#20C7C2]">
                        {item.category}
                      </span>
                      {item.text}
                    </div>
                    <button
                      type="button"
                      aria-label={`Delete memory note: ${item.text}`}
                      onClick={() => setMemoryItems((prev) => prev.filter((m) => m.id !== item.id))}
                      className="text-[var(--color-on-surface-variant)] hover:text-red-500"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                ))}
                <button
                  type="button"
                  onClick={() => setMemoryItems([])}
                  className="text-xs font-semibold text-red-600 hover:underline dark:text-red-400"
                >
                  Clear All Memory
                </button>
              </>
            )}
          </div>
        </div>
      )}

      {/* Selected record footer indicator for Nakal grounding */}
      {selectedRecordId && (
        <div className="mt-4 flex items-center justify-between rounded-[18px] border border-[#C6E4F5] bg-white/95 px-3.5 py-2 text-[11px] text-[#316083] shadow-sm dark:border-[#1E3B63] dark:bg-[#0D2140] dark:text-[#A9C6E4]">
          <span>
            Grounded Record:{' '}
            <strong className="text-[#003C71] dark:text-white">
              {vaultRecords.find((r) => r.id === selectedRecordId)?.title ?? selectedRecordId}
            </strong>
          </span>
          <button
            type="button"
            onClick={() => onSelectVaultRecord('')}
            className="font-semibold text-[#007CE0] hover:underline dark:text-[#55BEFF]"
          >
            Clear
          </button>
        </div>
      )}
      </div>

      {/* Animated View Details Modal for AI Response Card */}
      {detailModalMsg && (() => {
        const rows = extractStructuredRows(detailModalMsg);
        const noteText = getCardNoteText(detailModalMsg, isHindi);
        const isCopied = copiedMsgId === detailModalMsg.id;
        return (
          <div
            className="fixed inset-0 z-50 flex items-center justify-center p-4"
            role="dialog"
            aria-modal="true"
            aria-label={isHindi ? 'उत्तर विवरण' : 'Response Details'}
          >
            <div
              className="animate-backdrop-in fixed inset-0 bg-[#051B36]/45 backdrop-blur-[1px]"
              onClick={() => setDetailModalMsg(null)}
            />
            <div
              data-testid="ai-details-modal"
              className="animate-modal-in relative z-10 flex max-h-[82dvh] w-full max-w-lg flex-col overflow-hidden rounded-[24px] border border-[#C6E4F5] bg-white shadow-2xl dark:border-[#1E3B63] dark:bg-[#0D2140]"
            >
              <div className="flex items-center justify-between border-b border-[#DCEEF9] bg-gradient-to-r from-[#EFF8FE] to-white px-4 py-3.5 dark:border-[#1E3B63] dark:from-[#122D4E] dark:to-[#0D2140]">
                <div className="flex items-center gap-2">
                  <Sparkles className="h-4.5 w-4.5 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                  <h2 className="font-display text-base font-bold text-[#003C71] dark:text-white">
                    {isHindi ? 'AI उत्तर विवरण' : 'Response Details'}
                  </h2>
                </div>
                <button
                  type="button"
                  aria-label={isHindi ? 'बंद करें' : 'Close'}
                  onClick={() => setDetailModalMsg(null)}
                  className="btn-press flex h-8 w-8 items-center justify-center rounded-full text-[#376385] hover:bg-[#E3F3FD] dark:text-[#A9C6E4] dark:hover:bg-white/10"
                >
                  <X className="h-4.5 w-4.5" aria-hidden="true" />
                </button>
              </div>

              <div className="flex-1 space-y-3 overflow-y-auto p-4 text-[13px] text-[#245778] dark:text-[#DCEEFF]">
                <div className="rounded-[16px] border border-[#DCEEF9] bg-[#F7FCFF] p-3 text-[#003C71] dark:border-[#1E3B63] dark:bg-[#102747] dark:text-white">
                  <RichMessageRenderer
                    rawText={detailModalMsg.text}
                    isHindi={isHindi}
                    onCopyFeedback={onNotify}
                  />
                </div>

                {rows.length > 0 && (
                  <div className="rounded-[16px] border border-[#C8E5F4] bg-white p-3 dark:border-[#1E3B63] dark:bg-[#0B1E38]">
                    <p className="mb-2 text-[11px] font-bold uppercase tracking-wide text-[#007CE0] dark:text-[#55BEFF]">
                      {isHindi ? 'संरचित फ़ील्ड' : 'Structured Fields'}
                    </p>
                    <dl className="space-y-1.5">
                      {rows.map((r, i) => (
                        <div key={i} className="flex justify-between gap-3 border-b border-[#EEF6FC] pb-1 text-[12px] last:border-b-0 last:pb-0 dark:border-[#1E3B63]/60">
                          <dt className="font-semibold text-[#316083] dark:text-[#A9C6E4]">{r.label}</dt>
                          <dd className="text-right font-bold text-[#003C71] dark:text-white">{r.value}</dd>
                        </div>
                      ))}
                    </dl>
                  </div>
                )}

                <div className="flex items-start gap-2 rounded-[14px] border border-[#C8E5F4] bg-[#E3F3FD] px-3 py-2 text-[11.5px] dark:border-[#244D7A] dark:bg-[#122D4E]">
                  <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#007CE0] dark:text-[#55BEFF]" aria-hidden="true" />
                  <div>
                    <span className="font-bold text-[#003C71] dark:text-white">
                      {isHindi ? 'स्रोत और नोट:' : 'Source & Note:'}
                    </span>{' '}
                    <span>{noteText}</span>
                    <p className="mt-1 text-[10.5px] text-[#54758A] dark:text-[#8FB0CE]">
                      {new Date(detailModalMsg.createdAtMillis).toLocaleString('en-IN')}
                      {detailModalMsg.modelUsed ? ` • Model: ${detailModalMsg.modelUsed}` : ''}
                    </p>
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-end gap-2 border-t border-[#DCEEF9] bg-[#F7FCFF] px-4 py-2.5 dark:border-[#1E3B63] dark:bg-[#0B1E38]">
                <button
                  type="button"
                  onClick={() => void handleCopyMessage(detailModalMsg)}
                  className="btn-press inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-xs font-semibold text-[#003C71] hover:bg-[#EFF8FE] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                >
                  {isCopied ? <Check className="h-3.5 w-3.5 text-[#0EB05B]" /> : <Copy className="h-3.5 w-3.5 text-[#007CE0]" />}
                  <span>{isCopied ? (isHindi ? 'कॉपी हुआ' : 'Copied') : (isHindi ? 'कॉपी' : 'Copy')}</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleDownloadMessagePdf(detailModalMsg)}
                  className="btn-press inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-xs font-semibold text-[#003C71] hover:bg-[#EFF8FE] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                >
                  <Download className="h-3.5 w-3.5 text-[#007CE0]" />
                  <span>PDF</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleDownloadMessageDocx(detailModalMsg)}
                  className="btn-press inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-xs font-semibold text-[#003C71] hover:bg-[#EFF8FE] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                >
                  <FileText className="h-3.5 w-3.5 text-[#007CE0]" />
                  <span>DOCX</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleDownloadMessageXlsx(detailModalMsg)}
                  className="btn-press inline-flex items-center gap-1 rounded-full border border-[#BCEBD0] bg-[#ECFDF5] px-3 py-1.5 text-xs font-semibold text-[#065F46] hover:bg-[#D1FAE5] dark:border-[#1E6E4F] dark:bg-[#0D2E23] dark:text-[#A7F3D0]"
                >
                  <FileSpreadsheet className="h-3.5 w-3.5" />
                  <span>Excel</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleShareMessage(detailModalMsg, 'docx')}
                  className="btn-press inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-xs font-semibold text-[#003C71] hover:bg-[#EFF8FE] dark:border-[#29517D] dark:bg-[#102747] dark:text-white"
                >
                  <Share2 className="h-3.5 w-3.5 text-[#007CE0]" />
                  <span>{isHindi ? 'शेयर' : 'Share'}</span>
                </button>
                <button
                  type="button"
                  onClick={() => setDetailModalMsg(null)}
                  className="btn-press rounded-full bg-[#007CE0] px-4 py-1.5 text-xs font-semibold text-white hover:brightness-105"
                >
                  {isHindi ? 'बंद करें' : 'Close'}
                </button>
              </div>
            </div>
          </div>
        );
      })()}
    </div>
  );
}
