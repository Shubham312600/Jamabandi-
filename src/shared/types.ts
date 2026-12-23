export type AppLanguage = 'en' | 'hi';

export type RecordType = 'NAKAL' | 'MUTATION' | 'MAP' | 'DEED' | 'OTHER';

export type ServiceCategory =
  | 'LAND_RECORDS'
  | 'MUTATION_COURTS'
  | 'REGISTRATION_VALUATION'
  | 'MAPS_TEMPLATES';

export type PortalSectionId =
  | 'home'
  | 'nakal'
  | 'nakal_verify'
  | 'girdawari'
  | 'mutation'
  | 'court_cases'
  | 'deed'
  | 'appointment_slots'
  | 'collector_rates'
  | 'stamp_duty'
  | 'map'
  | 'deed_templates';

export interface DiscoveredMenuLink {
  title: string;
  url: string;
  groupHint?: string;
}

export interface SelectOption {
  value: string;
  label: string;
  selected: boolean;
}

export interface FormSelectField {
  name: string;
  id: string;
  label: string;
  options: SelectOption[];
  selectedValue: string;
  triggersPostBack: boolean;
  postBackTarget?: string;
  postBackArgument?: string;
}

export interface FormRadioOption {
  value: string;
  label: string;
  checked: boolean;
  triggersPostBack: boolean;
  postBackTarget?: string;
  postBackArgument?: string;
}

export interface FormRadioGroup {
  name: string;
  label: string;
  options: FormRadioOption[];
  selectedValue: string;
}

export interface FormTextField {
  name: string;
  id: string;
  label: string;
  value: string;
  placeholder: string;
  isCaptchaField: boolean;
}

export interface FormSubmitButton {
  name: string;
  value: string;
  label: string;
  isPostBackLink?: boolean;
  postBackTarget?: string;
  postBackArgument?: string;
}

export interface ParsedActionLink {
  label: string;
  url: string;
}

export interface ParsedResultTable {
  title: string;
  headers: string[];
  rows: string[][];
  rowLinks?: ParsedActionLink[];
}

export type CaptchaState =
  | 'not_requested'
  | 'challenge_available'
  | 'user_input_required'
  | 'submitted'
  | 'accepted'
  | 'rejected'
  | 'expired'
  | 'unknown';

export type ModuleCapabilityStatus =
  | 'verified_live'
  | 'offline_calculator'
  | 'browser_only'
  | 'authentication_required'
  | 'captcha_required'
  | 'permission_required'
  | 'temporarily_unavailable'
  | 'unsupported'
  | 'not_tested';

export interface NativePortalPage {
  currentUrl: string;
  formActionUrl: string;
  pageTitle: string;
  hiddenFields: Record<string, string>;
  selectFields: FormSelectField[];
  radioGroups: FormRadioGroup[];
  textFields: FormTextField[];
  submitButtons: FormSubmitButton[];
  captchaImageDataUrl: string | null;
  captchaImageUrl: string | null;
  captchaTextPrompt: string | null;
  captchaRefreshTarget: string | null;
  captchaRefreshArgument: string;
  /** Explicit server-derived CAPTCHA workflow state; never a fabricated token. */
  captchaState?: CaptchaState;
  /** Monotonic integer bumped when a fresh real portal challenge/page is fetched. */
  captchaChallengeRevision?: number;
  fetchDurationMs: number;
  cachedDropdownCount: number;
  tables: ParsedResultTable[];
  actionLinks: ParsedActionLink[];
  serverNotice: string | null;
}

export interface CaptchaTokenState {
  captchaState: CaptchaState;
  challengePresent: boolean;
  refreshCount: number;
  lastRefreshedAtMillis: number;
  hasActiveSessionCookie: boolean;
}

export interface SavedRecord {
  id: string;
  title: string;
  recordType: RecordType;
  district: string;
  tehsil: string;
  village: string;
  khewatNumber: string;
  khasraNumber: string;
  ownerName: string;
  sourceUrl: string;
  fileSizeBytes: number;
  savedAtMillis: number;
  /** Optional organization fields added in Part 4 */
  folder?: string;
  isFavorite?: boolean;
  notes?: string;
  tags?: string[];
  trashedAtMillis?: number | null;
  updatedAtMillis?: number;
  fileKey?: string;
  /** Structured tables or summary rendered into PDF and built-in document reader */
  tables?: ParsedResultTable[];
  serverNotice?: string | null;
  pdfDataUrl?: string;
}

export interface PlotPreset {
  id: string;
  label: string;
  district: string;
  tehsil: string;
  village: string;
  khewatNumber: string;
  khasraNumber: string;
  ownerName: string;
  createdAtMillis: number;
}

export type CircuitState = 'closed' | 'half_open' | 'open';

export type FetchSource = 'live' | 'stale_cache' | 'browser_cache';

export interface ResilienceMeta {
  source: FetchSource;
  attempts: number;
  circuitState: CircuitState;
  failoverHostUsed?: string | null;
  cachedAtMillis?: number | null;
  cacheAgeSeconds?: number | null;
  retryAfterSeconds?: number | null;
  isTrafficBusy?: boolean;
  lastError?: string | null;
}

export type PortalErrorCode =
  | 'DNS_FAILURE'
  | 'TCP_CONNECTION_FAILED'
  | 'TLS_HANDSHAKE_FAILED'
  | 'CONNECTION_RESET'
  | 'REQUEST_TIMEOUT'
  | 'HTTP_ACCESS_DENIED'
  | 'HTTP_RATE_LIMITED'
  | 'HTTP_SERVER_ERROR'
  | 'REDIRECT_REJECTED'
  | 'SESSION_EXPIRED'
  | 'CAPTCHA_REQUIRED'
  | 'CAPTCHA_REJECTED'
  | 'INVALID_PORTAL_RESPONSE'
  | 'UNSUPPORTED_PORTAL_RESPONSE'
  | 'PORTAL_MAINTENANCE'
  | 'UNSAFE_DESTINATION'
  | 'SUBMISSION_UNCERTAIN'
  | 'UNKNOWN_NETWORK_ERROR';

export type FetchMode = 'official_portal' | 'browser_assisted' | 'backend_integration';

export type SessionStatus =
  | 'uninitialized'
  | 'active'
  | 'expired'
  | 'captcha_required'
  | 'reset';

export type DiagnosticStageName =
  | 'dns'
  | 'tcp'
  | 'tls'
  | 'https'
  | 'redirect'
  | 'content';

export interface DiagnosticStageResult {
  stage: DiagnosticStageName;
  ok: boolean;
  durationMs: number;
  detail: string;
  errorCode?: PortalErrorCode;
}

export interface PortalDiagnosticsReport {
  correlationId?: string;
  targetUrl: string;
  host: string;
  checkedAtMillis: number;
  runtime: string;
  overallOk: boolean;
  primaryErrorCode: PortalErrorCode | null;
  failingStage: DiagnosticStageName | null;
  explanation: string;
  dnsAddresses: string[];
  redirectChain: string[];
  httpStatus: number | null;
  contentType: string | null;
  tlsProtocol: string | null;
  tlsAuthorized: boolean | null;
  totalDurationMs: number;
  stages: DiagnosticStageResult[];
}

export interface ImportedDocumentResult {
  fileName: string;
  fileType: 'html' | 'csv' | 'txt';
  fileSizeBytes: number;
  importedAtMillis: number;
  title: string;
  tables: ParsedResultTable[];
  textPreview: string;
  warnings: string[];
}

export interface PortalStatusResponse {
  circuitState: CircuitState;
  consecutiveFailures: number;
  cooldownRemainingSeconds: number;
  cachedPageCount: number;
  cachedMenuCount: number;
  cachedMenuAtMillis: number | null;
  inFlightRequests: number;
  lastLiveSuccessAtMillis: number | null;
  lastFailureAtMillis: number | null;
  lastFailureMessage: string | null;
  lastErrorCode?: PortalErrorCode | null;
}

export interface PortalMenuResponse {
  reachable: boolean;
  links: DiscoveredMenuLink[];
  errorMessage?: string;
  errorCode?: PortalErrorCode | null;
  resilience?: ResilienceMeta;
}

export interface PortalPageResponse {
  reachable: boolean;
  correlationId?: string;
  sessionId: string;
  sessionToken?: string;
  sessionStatus?: SessionStatus;
  captchaState?: CaptchaState;
  fetchMode?: FetchMode;
  page: NativePortalPage | null;
  tokenState: CaptchaTokenState;
  errorMessage?: string;
  errorCode?: PortalErrorCode | null;
  errorStage?: DiagnosticStageName | null;
  lastLiveSuccessAtMillis?: number | null;
  httpStatus?: number | null;
  contentType?: string | null;
  durationMs?: number | null;
  resilience?: ResilienceMeta;
}

export interface PortalCaptchaResponse {
  reachable: boolean;
  correlationId?: string;
  sessionId: string;
  sessionStatus?: SessionStatus;
  captchaState?: CaptchaState;
  captchaImageDataUrl: string | null;
  tokenState: CaptchaTokenState;
  errorMessage?: string;
  errorCode?: PortalErrorCode | null;
}

export interface RetryQueueItem {
  id: string;
  sectionId: PortalSectionId;
  url: string;
  label: string;
  attempts: number;
  maxAttempts: number;
  nextRetryAtMillis: number;
  status: 'waiting' | 'probing' | 'paused' | 'succeeded' | 'failed';
  lastError: string | null;
}
