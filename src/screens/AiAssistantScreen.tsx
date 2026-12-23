import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Bot,
  Calculator,
  CheckCircle2,
  ClipboardList,
  Download,
  FileSearch,
  FileText,
  GitCompare,
  History,
  Mic,
  MicOff,
  Paperclip,
  Plus,
  RefreshCw,
  Send,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  Trash2,
  Wrench,
  X,
  XCircle,
} from 'lucide-react';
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

type AiSubTab = 'chat' | 'nakal' | 'tools' | 'memory';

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
  'Estimate stamp duty for ₹50,00,000 urban female buyer',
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

function renderInlineFormatting(text: string): React.ReactNode[] {
  const tokens = text.split(/(\*\*[^*]+\*\*|\*[^*\n]+\*|`[^`]+`)/g);
  return tokens.map((tok, i) => {
    if (tok.startsWith('**') && tok.endsWith('**') && tok.length > 4) {
      return (
        <strong key={i} className="font-semibold">
          {tok.slice(2, -2)}
        </strong>
      );
    }
    if (tok.startsWith('*') && tok.endsWith('*') && tok.length > 2) {
      return (
        <em key={i} className="italic opacity-90">
          {tok.slice(1, -1)}
        </em>
      );
    }
    if (tok.startsWith('`') && tok.endsWith('`') && tok.length > 2) {
      return (
        <code key={i} className="rounded bg-black/10 px-1 py-0.5 text-[11px] dark:bg-white/10">
          {tok.slice(1, -1)}
        </code>
      );
    }
    return <React.Fragment key={i}>{tok}</React.Fragment>;
  });
}

function renderFormattedMessage(text: string): React.ReactNode {
  const lines = text.split('\n');
  const blocks: React.ReactNode[] = [];
  let listItems: React.ReactNode[] = [];

  const flushList = (key: string) => {
    if (listItems.length > 0) {
      blocks.push(
        <ul key={key} className="my-1 ml-4 list-disc space-y-0.5">
          {listItems}
        </ul>,
      );
      listItems = [];
    }
  };

  lines.forEach((rawLine, idx) => {
    const line = rawLine.trim();
    if (!line) {
      flushList(`ul_${idx}`);
      return;
    }
    if (/^-{3,}$/.test(line)) {
      flushList(`ul_${idx}`);
      blocks.push(<hr key={`hr_${idx}`} className="my-1.5 border-[var(--color-outline)]" />);
      return;
    }
    const headingMatch = line.match(/^#{1,4}\s+(.+)$/);
    if (headingMatch) {
      flushList(`ul_${idx}`);
      blocks.push(
        <p key={`h_${idx}`} className="mt-1 font-bold text-[var(--color-on-surface)]">
          {renderInlineFormatting(headingMatch[1])}
        </p>,
      );
      return;
    }
    const bulletMatch = line.match(/^(?:[-*•])\s+(.+)$/);
    if (bulletMatch) {
      listItems.push(<li key={`li_${idx}`}>{renderInlineFormatting(bulletMatch[1])}</li>);
      return;
    }
    flushList(`ul_${idx}`);
    blocks.push(
      <p key={`p_${idx}`} className="whitespace-pre-wrap">
        {renderInlineFormatting(rawLine)}
      </p>,
    );
  });
  flushList('ul_end');

  return <div className="space-y-1">{blocks}</div>;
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

  const [draftInput, setDraftInput] = useState('');
  const [attachments, setAttachments] = useState<AiAttachment[]>([]);
  const [uploadConsent, setUploadConsent] = useState(false);
  const [isSending, setIsSending] = useState(false);
  const [activeTurnToken, setActiveTurnToken] = useState<string | null>(null);
  const [executedIds, setExecutedIds] = useState<Record<string, AiToolExecutionResult>>({});
  const [deniedIds, setDeniedIds] = useState<Set<string>>(new Set());
  const [isListening, setIsListening] = useState(false);
  const [voiceNote, setVoiceNote] = useState<string | null>(null);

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
  const chatEndRef = useRef<HTMLDivElement | null>(null);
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
    };
  }, []);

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
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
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
          headers: { 'Content-Type': 'application/json' },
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
        headers: { 'Content-Type': 'application/json' },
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
        headers: { 'Content-Type': 'application/json' },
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

  return (
    <div className="mx-auto max-w-6xl px-3 pb-24 pt-4 sm:px-6 md:pb-10">
      {/* Header Banner */}
      <div className="mb-3 overflow-hidden rounded-2xl border border-[#20C7C2]/25 bg-gradient-to-br from-[#071426] via-[#0B2344] to-[#0E3B63] px-4 py-3.5 text-white shadow-md sm:px-5 sm:py-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#20C7C2]/40 bg-[#20C7C2]/15 text-[#20C7C2]">
              <Sparkles className="h-5 w-5" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <h1 className="truncate text-base font-bold tracking-tight sm:text-lg">
                {language === 'hi' ? 'AI सहायक और नकल इंटेलिजेंस' : 'AI Assistant & Nakal Intelligence'}
              </h1>
              <p className="mt-0.5 flex flex-wrap items-center gap-x-1.5 gap-y-0.5 text-[11px] text-slate-300">
                <span
                  data-testid="ai-status-badge"
                  className={status?.available ? 'font-medium text-[#7AF0EB]' : 'font-medium text-amber-200'}
                >
                  {isCheckingStatus
                    ? 'Checking AI status...'
                    : status?.available
                      ? `Ready · ${selectedModel}`
                      : 'AI Key Not Set'}
                </span>
                {status?.accessMode === 'public_anonymous' && (
                  <>
                    <span aria-hidden="true" className="text-slate-400">·</span>
                    <span data-testid="ai-access-badge" className="text-[#BFF8F5]">
                      {language === 'hi' ? 'सार्वजनिक एक्सेस' : 'Public Access'}
                    </span>
                  </>
                )}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={() => void fetchStatus()}
            className="inline-flex h-8 shrink-0 items-center gap-1 rounded-lg border border-white/20 bg-white/10 px-2.5 text-xs font-medium text-white transition-colors hover:bg-white/20"
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Refresh
          </button>
        </div>

        {statusError && (
          <p className="mt-2.5 text-xs text-red-200">
            Unable to reach `/api/ai/status`: {statusError}
          </p>
        )}
        {!status?.available && !statusError && status?.note && (
          <p className="mt-2 text-xs text-amber-100/90">
            {status.note}
          </p>
        )}
      </div>

      {/* Sub-navigation */}
      <div className="mb-4 flex flex-wrap gap-2">
        {(
          [
            { id: 'chat', label: language === 'hi' ? 'चैट' : 'Chat', icon: Bot },
            { id: 'nakal', label: language === 'hi' ? 'नकल इंटेलिजेंस' : 'Nakal Intelligence', icon: FileSearch },
            { id: 'tools', label: `${language === 'hi' ? 'AI टूल्स' : 'AI Tools'} (${JAMABANDI_TOOL_REGISTRY.length})`, icon: Wrench },
            { id: 'memory', label: language === 'hi' ? 'मेमोरी' : 'Memory', icon: ShieldCheck },
          ] as Array<{ id: AiSubTab; label: string; icon: typeof Bot }>
        ).map((tab) => {
          const Icon = tab.icon;
          const active = subTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              data-testid={`ai-subtab-${tab.id}`}
              onClick={() => setSubTab(tab.id)}
              className={`inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-semibold transition-colors ${
                active
                  ? 'border-[#20C7C2] bg-[#0B2344] text-[#20C7C2] shadow-sm'
                  : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
              }`}
            >
              <Icon className="h-3.5 w-3.5" aria-hidden="true" />
              {tab.label}
            </button>
          );
        })}
      </div>

      {/* -------------------- CHAT TAB -------------------- */}
      {subTab === 'chat' && (
        <div className="space-y-3">
          {/* Compact Single-Row Control Bar (Model, Persona, Sessions) */}
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2">
            <div className="flex flex-wrap items-center gap-2">
              <div
                className="inline-flex rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] p-0.5"
                role="radiogroup"
                aria-label="Gemini model"
              >
                {(status?.availableModels?.length ? status.availableModels : DEFAULT_MODELS).map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    role="radio"
                    aria-checked={selectedModel === m.id}
                    data-testid={`ai-model-${m.id}`}
                    title={m.description}
                    onClick={() => setSelectedModel(m.id)}
                    className={`rounded-md px-2.5 py-1 text-[11px] font-semibold whitespace-nowrap transition-colors ${
                      selectedModel === m.id
                        ? 'bg-[#0B2344] text-white shadow-sm'
                        : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
                    }`}
                  >
                    {m.label}
                  </button>
                ))}
              </div>

              <label className="inline-flex items-center gap-1.5 text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                <span className="sr-only">Assistant persona</span>
                <select
                  aria-label="Assistant persona"
                  value={persona}
                  onChange={(e) => setPersona(e.target.value as typeof persona)}
                  className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-2.5 py-1.5 text-xs font-medium text-[var(--color-on-surface)] focus:border-[#20C7C2] focus:outline-none"
                >
                  {PERSONAS.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.label}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                aria-expanded={showSessions}
                onClick={() => setShowSessions((v) => !v)}
                className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-semibold transition-colors ${
                  showSessions
                    ? 'border-[#20C7C2] bg-[#0B2344] text-[#20C7C2]'
                    : 'border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface)] hover:border-[var(--color-primary)]'
                }`}
              >
                <History className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Chats ({sessions.length})</span>
              </button>
              <button
                type="button"
                title="New conversation"
                onClick={() => {
                  const next = createEmptySession(persona);
                  setSessions((prev) => [next, ...prev]);
                  setActiveSessionId(next.id);
                }}
                className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-[#20C7C2]/50 bg-[#0B2344] text-[#20C7C2] hover:opacity-90"
              >
                <Plus className="h-4 w-4" aria-hidden="true" />
              </button>
              <button
                type="button"
                title="Export current chat"
                onClick={exportSessionJson}
                className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface-variant)] hover:text-[var(--color-primary)]"
              >
                <Download className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            </div>
          </div>

          {/* Collapsible Sessions Drawer */}
          {showSessions && (
            <div className="rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-3">
              <div className="grid max-h-48 gap-1.5 overflow-y-auto sm:grid-cols-2 lg:grid-cols-3">
                {sessions.map((s) => (
                  <div
                    key={s.id}
                    className={`flex items-center justify-between rounded-lg border px-2.5 py-1.5 text-xs ${
                      s.id === activeSession?.id
                        ? 'border-[#20C7C2] bg-[#20C7C2]/10 font-semibold text-[var(--color-on-surface)]'
                        : 'border-[var(--color-outline-variant)] hover:bg-[var(--color-background)]'
                    }`}
                  >
                    <button
                      type="button"
                      onClick={() => {
                        setActiveSessionId(s.id);
                        setShowSessions(false);
                      }}
                      className="min-w-0 flex-1 truncate text-left"
                    >
                      {s.title}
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
                        className="ml-1.5 text-[var(--color-on-surface-variant)] hover:text-red-500"
                      >
                        <Trash2 className="h-3 w-3" aria-hidden="true" />
                      </button>
                    )}
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Main Chat Column */}
          <section className="flex min-h-[420px] flex-col rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] sm:min-h-[500px]">
            {/* Message Stream */}
            <div className="flex-1 space-y-3 overflow-y-auto p-4">
              {(!activeSession || activeSession.messages.length === 0) && (
                <div className="py-6 text-center">
                  <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#0B2344] text-[#20C7C2]">
                    <Bot className="h-6 w-6" />
                  </div>
                  <h3 className="text-sm font-bold text-[var(--color-on-surface)]">
                    Ask Jamabandi AI or run a safe tool
                  </h3>
                  <p className="mx-auto mt-1 max-w-md text-xs text-[var(--color-on-surface-variant)]">
                    Official land records always come from jamabandi.nic.in with manual CAPTCHA entry. Deterministic calculators never guess.
                  </p>
                  <div className="mt-4 flex flex-wrap justify-center gap-2">
                    {QUICK_PROMPTS.map((prompt) => (
                      <button
                        key={prompt}
                        type="button"
                        onClick={() => void handleSendMessage(prompt)}
                        className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-xs font-medium text-[var(--color-on-surface)] transition-colors hover:border-[#20C7C2] hover:text-[var(--color-primary)]"
                      >
                        {prompt}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {activeSession?.messages.map((msg) => (
                <div
                  key={msg.id}
                  className={`flex flex-col ${msg.role === 'user' ? 'items-end' : 'items-start'}`}
                >
                  <div
                    className={`max-w-[90%] rounded-2xl px-3.5 py-2.5 text-xs leading-relaxed sm:max-w-[82%] ${
                      msg.role === 'user'
                        ? 'bg-[#0B4A9E] text-white'
                        : msg.error
                          ? 'border border-red-400/40 bg-red-500/10 text-[var(--color-on-surface)]'
                          : 'border border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface)]'
                    }`}
                  >
                    {msg.role === 'assistant' ? (
                      renderFormattedMessage(msg.text)
                    ) : (
                      <p className="whitespace-pre-wrap">{msg.text}</p>
                    )}
                    {msg.attachments && msg.attachments.length > 0 && (
                      <div className="mt-2 flex flex-wrap gap-1.5">
                        {msg.attachments.map((att) => (
                          <span
                            key={att.id}
                            className="inline-flex items-center gap-1 rounded-md bg-white/15 px-2 py-0.5 text-[10px]"
                          >
                            <Paperclip className="h-3 w-3" />
                            {att.name} ({formatBytes(att.sizeBytes)})
                          </span>
                        ))}
                      </div>
                    )}
                    {msg.provenanceNote && (
                      <p className="mt-1.5 text-[10px] opacity-70">{msg.provenanceNote}</p>
                    )}
                  </div>

                  {/* Tool execution cards */}
                  {msg.toolResults && msg.toolResults.length > 0 && (
                    <div className="mt-2 w-full max-w-[90%] space-y-2 sm:max-w-[82%]">
                      {msg.toolResults.map((res, idx) => {
                        const cardData = res.data as
                          | {
                              kind?: string;
                              title?: string;
                              rows?: Array<{ label: string; value: string }>;
                              note?: string;
                              comparison?: NakalComparisonResult;
                            }
                          | undefined;
                        return (
                          <div
                            key={`${msg.id}_tr_${idx}`}
                            className="rounded-xl border border-[#20C7C2]/30 bg-[#071426] p-3 text-xs text-slate-100"
                          >
                            <div className="mb-1 flex items-center justify-between gap-2">
                              <span className="inline-flex items-center gap-1.5 font-semibold text-[#20C7C2]">
                                {res.ok ? (
                                  <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" />
                                ) : (
                                  <XCircle className="h-3.5 w-3.5 text-red-400" />
                                )}
                                {res.tool}
                              </span>
                              <span className="text-[10px] text-slate-400">
                                {res.ok ? 'Verified ok:true' : res.errorCode || 'Failed'}
                              </span>
                            </div>
                            <p className="text-slate-200">{res.summary}</p>
                            {cardData?.kind === 'calculation_card' && cardData.rows && (
                              <div className="mt-2 rounded-lg border border-white/10 bg-white/5 p-2.5">
                                <div className="mb-1.5 flex items-center gap-1 text-[11px] font-bold text-[#7AF0EB]">
                                  <Calculator className="h-3.5 w-3.5" />
                                  {cardData.title}
                                </div>
                                <dl className="space-y-1 text-[11px]">
                                  {cardData.rows.map((r) => (
                                    <div key={r.label} className="flex justify-between gap-3">
                                      <dt className="text-slate-400">{r.label}</dt>
                                      <dd className="font-semibold text-white">{r.value}</dd>
                                    </div>
                                  ))}
                                </dl>
                                {cardData.note && (
                                  <p className="mt-2 text-[10px] text-amber-200">{cardData.note}</p>
                                )}
                              </div>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  )}

                  {/* Pending Approval Cards (Tier 2-3) */}
                  {msg.pendingToolCalls && msg.pendingToolCalls.length > 0 && (
                    <div className="mt-2 w-full max-w-[90%] space-y-2 sm:max-w-[82%]">
                      {msg.pendingToolCalls.map((call) => {
                        const executed = executedIds[call.callId];
                        const denied = deniedIds.has(call.callId);
                        return (
                          <div
                            key={call.callId}
                            className="rounded-xl border border-amber-400/50 bg-amber-500/10 p-3 text-xs text-[var(--color-on-surface)]"
                          >
                            <div className="flex items-center justify-between gap-2">
                              <span className="inline-flex items-center gap-1.5 font-bold">
                                <ShieldAlert className="h-4 w-4 text-amber-500" />
                                {call.title}
                              </span>
                              <span className="rounded-md bg-amber-500/20 px-2 py-0.5 text-[10px] font-semibold">
                                Tier {call.riskTier} • {describeToolRiskTier(call.riskTier)}
                              </span>
                            </div>
                            <pre className="mt-1.5 overflow-x-auto rounded-lg bg-black/10 p-2 text-[10px]">
                              {JSON.stringify(call.arguments, null, 2)}
                            </pre>
                            {executed ? (
                              <p className="mt-2 text-[11px] font-semibold text-emerald-600 dark:text-emerald-400">
                                {executed.ok ? 'Executed:' : 'Failed:'} {executed.summary}
                              </p>
                            ) : denied ? (
                              <p className="mt-2 text-[11px] font-semibold text-[var(--color-on-surface-variant)]">
                                Denied by user.
                              </p>
                            ) : (
                              <div className="mt-2 flex gap-2">
                                <button
                                  type="button"
                                  disabled={isSending}
                                  onClick={() => void handleApproveCall(call)}
                                  className="rounded-lg bg-[#0B2344] px-3 py-1.5 text-[11px] font-semibold text-[#20C7C2] hover:bg-[#12345e]"
                                >
                                  Approve & Run
                                </button>
                                <button
                                  type="button"
                                  disabled={isSending}
                                  onClick={() => handleDenyCall(call)}
                                  className="rounded-lg border border-[var(--color-outline)] px-3 py-1.5 text-[11px] font-semibold text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface)]"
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
              ))}

              {isSending && (
                <div className="inline-flex items-center gap-2 rounded-xl border border-[#20C7C2]/30 bg-[#0B2344] px-3 py-2 text-xs text-[#20C7C2]">
                  <RefreshCw className="h-3.5 w-3.5 animate-spin" />
                  Thinking with Gemini ({selectedModel})...
                </div>
              )}
              <div ref={chatEndRef} />
            </div>

            {/* Composer */}
            <div className="border-t border-[var(--color-outline)] p-3">
              {attachments.length > 0 && (
                <div className="mb-2 space-y-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] p-2.5">
                  <div className="flex flex-wrap gap-1.5">
                    {attachments.map((att) => (
                      <span
                        key={att.id}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2 py-1 text-[11px]"
                      >
                        <FileText className="h-3.5 w-3.5 text-[#20C7C2]" />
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
                  <label className="flex cursor-pointer items-center gap-2 text-[11px] text-[var(--color-on-surface-variant)]">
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
                <p className="mb-2 text-[11px] text-amber-600 dark:text-amber-300">{voiceNote}</p>
              )}
              <div className="flex items-end gap-2">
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
                  onClick={() => fileInputRef.current?.click()}
                  className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface-variant)] hover:text-[#20C7C2]"
                >
                  <Paperclip className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  title="Voice dictation"
                  onClick={handleVoiceToggle}
                  className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border ${
                    isListening
                      ? 'border-red-400 bg-red-500/15 text-red-500'
                      : 'border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface-variant)] hover:text-[#20C7C2]'
                  }`}
                >
                  {isListening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
                </button>
                <textarea
                  ref={chatInputRef}
                  rows={1}
                  data-testid="ai-chat-input"
                  value={draftInput}
                  onChange={(e) => setDraftInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' && !e.shiftKey) {
                      e.preventDefault();
                      void handleSendMessage();
                    }
                  }}
                  placeholder={
                    language === 'hi'
                      ? 'कुछ भी पूछें या कैलकुलेशन/नकल काम बताएं...'
                      : 'Ask about Nakal, Stamp Duty, Khewat/Khasra, or land math...'
                  }
                  className="max-h-28 min-h-10 flex-1 resize-y rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-xs text-[var(--color-on-surface)] focus:border-[#20C7C2] focus:outline-none"
                />
                <button
                  type="button"
                  data-testid="ai-send-btn"
                  disabled={isSending}
                  onClick={() => void handleSendMessage()}
                  className="flex h-10 shrink-0 items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#0B4A9E] to-[#1397B8] px-4 text-xs font-bold text-white shadow hover:opacity-95 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  <span className="hidden sm:inline">Send</span>
                </button>
              </div>
            </div>
          </section>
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
        </div>
      )}

      {/* -------------------- MEMORY TAB -------------------- */}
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
        <div className="mt-4 flex items-center justify-between rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 py-2 text-[11px] text-[var(--color-on-surface-variant)]">
          <span>
            Grounded Record:{' '}
            <strong className="text-[var(--color-on-surface)]">
              {vaultRecords.find((r) => r.id === selectedRecordId)?.title ?? selectedRecordId}
            </strong>
          </span>
          <button
            type="button"
            onClick={() => onSelectVaultRecord('')}
            className="font-semibold text-[var(--color-primary)] hover:underline"
          >
            Clear
          </button>
        </div>
      )}
    </div>
  );
}
