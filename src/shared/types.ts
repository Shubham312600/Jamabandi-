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
}

export interface FormRadioOption {
  value: string;
  label: string;
  checked: boolean;
  triggersPostBack: boolean;
  postBackTarget?: string;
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
  captchaRefreshToken: string;
  fetchDurationMs: number;
  cachedDropdownCount: number;
  tables: ParsedResultTable[];
  actionLinks: ParsedActionLink[];
  serverNotice: string | null;
}

export interface CaptchaTokenState {
  token: string;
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

export interface PortalMenuResponse {
  reachable: boolean;
  links: DiscoveredMenuLink[];
  errorMessage?: string;
}

export interface PortalPageResponse {
  reachable: boolean;
  sessionId: string;
  page: NativePortalPage | null;
  tokenState: CaptchaTokenState;
  errorMessage?: string;
}

export interface PortalCaptchaResponse {
  reachable: boolean;
  sessionId: string;
  captchaImageDataUrl: string | null;
  tokenState: CaptchaTokenState;
  errorMessage?: string;
}
