import type {
  AppLanguage,
  CaptchaState,
  FetchMode,
  NativePortalPage,
  ParsedResultTable,
  PortalSectionId,
  SessionStatus,
} from './types.ts';

export type AiPersonaId =
  | 'simple_citizen'
  | 'land_guide'
  | 'registry_assistant'
  | 'doc_explainer'
  | 'deep_analysis'
  | 'hinglish_bilingual';

export type AiModelId = 'gemini-helium' | 'gemini-3.5-flash-lite';

export interface AiModelOption {
  id: AiModelId;
  label: string;
  description: string;
}

export type AiToolRiskTier = 0 | 1 | 2 | 3;

export type AiToolCategory =
  | 'navigation'
  | 'portal'
  | 'nakal'
  | 'vault'
  | 'calculator'
  | 'guide'
  | 'preferences';

export type AiJsonSchemaType =
  | 'object'
  | 'array'
  | 'string'
  | 'number'
  | 'integer'
  | 'boolean';

export interface AiJsonSchema {
  type: AiJsonSchemaType;
  description?: string;
  enum?: string[];
  items?: AiJsonSchema;
  properties?: Record<string, AiJsonSchema>;
  required?: string[];
}

export interface AiToolDefinition {
  name: string;
  title: string;
  description: string;
  category: AiToolCategory;
  riskTier: AiToolRiskTier;
  requiresConfirmation: boolean;
  requiresUserAction?: boolean;
  parameters: AiJsonSchema;
}

export interface AiAttachment {
  id: string;
  name: string;
  mimeType: string;
  sizeBytes: number;
  base64Data: string;
}

export interface AiPendingToolCall {
  callId: string;
  name: string;
  arguments: Record<string, unknown>;
  riskTier: AiToolRiskTier;
  requiresConfirmation: boolean;
  requiresUserAction: boolean;
  category: AiToolCategory;
  title: string;
  pageRevision?: number | null;
}

export interface AiToolExecutionResult {
  callId?: string;
  ok: boolean;
  tool: string;
  summary: string;
  data?: Record<string, unknown>;
  requiresUserAction: boolean;
  errorCode: string | null;
  executedAtMillis?: number;
}

export interface AiMemoryItem {
  id: string;
  category: 'preference' | 'terminology' | 'note';
  text: string;
  createdAtMillis: number;
}

export interface AiSanitizedFormField {
  name: string;
  label: string;
  selectedValue: string;
  optionCount: number;
  sampleOptions: Array<{ value: string; label: string }>;
  triggersPostBack: boolean;
}

export interface AiAppContextSnapshot {
  currentScreen: 'home' | 'portal' | 'lookup' | 'ai' | 'tools' | 'settings';
  language: AppLanguage;
  theme: 'light' | 'dark';
  activeModuleId: PortalSectionId;
  fetchMode: FetchMode;
  sessionStatus: SessionStatus;
  captchaState: CaptchaState;
  captchaChallengePresent: boolean;
  pageRevision: number;
  formFields: AiSanitizedFormField[];
  hasResultTables: boolean;
  resultTableTitles: string[];
  vaultCount: number;
  vaultSummary?: Array<{
    id: string;
    title: string;
    recordType: string;
    village: string;
    khewatNumber: string;
    khasraNumber: string;
    savedAtMillis: number;
    trashed: boolean;
  }>;
  selectedRecord?: {
    id: string;
    title: string;
    district: string;
    tehsil: string;
    village: string;
    khewatNumber: string;
    khasraNumber: string;
    tables?: ParsedResultTable[];
  } | null;
}

export interface AiTurnStep {
  type: string;
  [key: string]: unknown;
}

export interface AiChatMessage {
  id: string;
  role: 'user' | 'assistant';
  text: string;
  persona: AiPersonaId;
  createdAtMillis: number;
  attachments?: Array<{ id: string; name: string; mimeType: string; sizeBytes: number }>;
  toolResults?: AiToolExecutionResult[];
  pendingToolCalls?: AiPendingToolCall[];
  modelUsed?: string;
  provenanceNote?: string;
  error?: string | null;
}

export interface AiChatSession {
  id: string;
  title: string;
  persona: AiPersonaId;
  messages: AiChatMessage[];
  createdAtMillis: number;
  updatedAtMillis: number;
}

export interface AiStatusResponse {
  available: boolean;
  keyConfigured: boolean;
  authRequired: boolean;
  accessMode?: 'public_anonymous' | 'bearer_protected' | 'firebase_required';
  model: string;
  availableModels?: AiModelOption[];
  toolCount: number;
  maxAttachments: number;
  maxAttachmentBytes: number;
  maxToolCallsPerTurn: number;
  limits?: {
    perMinutePerIp: number;
    perDayPerIp: number;
    perMonthPerUser?: number;
    maxConcurrentPerUser?: number;
    globalDaily: number;
    maxConcurrent: number;
    killSwitchEnabled?: boolean;
  };
  note: string;
}

export interface AiChatApiResponse {
  ok: boolean;
  model?: string;
  reply?: string;
  thoughtSummary?: string;
  pendingToolCalls?: AiPendingToolCall[];
  turnStateToken?: string;
  turnSteps?: AiTurnStep[];
  errorCode?: string;
  errorMessage?: string;
}

export type NakalFieldReviewStatus =
  | 'unreviewed'
  | 'confirmed'
  | 'corrected'
  | 'uncertain';

export interface NakalExtractedField {
  key: string;
  label: string;
  rawText: string | null;
  normalizedValue: string | null;
  pageRef: string | null;
  confidence: 'high' | 'medium' | 'low' | 'unknown';
  reviewStatus: NakalFieldReviewStatus;
}

export interface NakalStructuredOwnerRow {
  rawOwnerText: string;
  transliteration?: string | null;
  shareFraction: string | null;
  areaText: string | null;
  pageRef: string | null;
  confidence: 'high' | 'medium' | 'low' | 'unknown';
  reviewStatus: NakalFieldReviewStatus;
}

export interface NakalStructuredKhasraRow {
  khasraNumber: string;
  areaValue: string | null;
  areaUnit: string | null;
  landType: string | null;
  cultivationNote: string | null;
  mutationNote: string | null;
  pageRef: string | null;
  confidence: 'high' | 'medium' | 'low' | 'unknown';
  reviewStatus: NakalFieldReviewStatus;
}

export interface NakalStructuredDocument {
  schemaVersion: 1;
  documentId: string;
  source: {
    kind: 'official_portal' | 'user_uploaded' | 'vault_record';
    retrievedAt: string;
    portalModule: string | null;
    status: 'live' | 'cached' | 'uploaded' | 'unavailable';
    fileName: string | null;
  };
  recordIdentity: {
    district: NakalExtractedField;
    tehsil: NakalExtractedField;
    village: NakalExtractedField;
    jamabandiYear: NakalExtractedField;
    khewat: NakalExtractedField;
    khatauni: NakalExtractedField;
  };
  owners: NakalStructuredOwnerRow[];
  khasraRows: NakalStructuredKhasraRow[];
  mutationEntries: NakalExtractedField[];
  girdawariEntries: NakalExtractedField[];
  warnings: string[];
  unclearRegions: string[];
  extraction: {
    engine: string;
    reviewStatus: 'needs_user_review' | 'reviewed';
  };
}

export interface NakalShareCalculationResult {
  valid: boolean;
  error: string | null;
  shareNumerator: number;
  shareDenominator: number;
  shareFractionText: string;
  sharePercent: number;
  totalAreaValue: number;
  areaUnit: string;
  shareAreaValue: number;
  shareSqMeters: number;
  shareSqYards: number;
  shareKanal: number;
  shareMarla: number;
  formula: string;
  warnings: string[];
}

export interface NakalAreaTotalResult {
  valid: boolean;
  targetUnit: string;
  totalAreaInTargetUnit: number;
  totalSqMeters: number;
  includedRowCount: number;
  skippedRows: Array<{ index: number; reason: string; rawText: string }>;
  formula: string;
  warnings: string[];
}

export interface NakalComparisonRowDiff {
  key: string;
  category: 'identity' | 'owner' | 'khasra' | 'mutation' | 'area';
  status: 'unchanged' | 'changed' | 'added' | 'removed' | 'uncertain';
  beforeText: string | null;
  afterText: string | null;
  note: string;
}

export interface NakalComparisonResult {
  comparable: boolean;
  recordATitle: string;
  recordBTitle: string;
  diffs: NakalComparisonRowDiff[];
  summary: string;
  warnings: string[];
}

export interface AiSanitizedPagePayload {
  page: NativePortalPage | null;
  pageRevision: number;
}
