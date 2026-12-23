import type {
  DiscoveredMenuLink,
  ModuleCapabilityStatus,
  PortalSectionId,
  RecordType,
  ServiceCategory,
} from '../shared/types.ts';

export const PORTAL_HOME_URL = 'https://jamabandi.nic.in/';
export const PORTAL_NAKAL_URL = 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx';

export function isErrorPageUrl(rawUrl?: string | null): boolean {
  if (!rawUrl) return false;
  const lower = rawUrl.toLowerCase();
  return (
    lower.includes('/errorpage') ||
    lower.includes('/error.aspx') ||
    lower.includes('/customerror') ||
    lower.includes('aspxerrorpath=')
  );
}

export interface PortalModuleMeta {
  id: PortalSectionId;
  defaultUrl: string;
  recordType: RecordType;
  category: ServiceCategory;
  supportsNativeFetcher: boolean;
  capabilityStatus: ModuleCapabilityStatus;
  requiresCaptcha: boolean;
  requiresAuth: boolean;
  lastVerifiedAt: string | null;
  statusNote?: string;
  isOfflineCalculator?: boolean;
  isHighestPriority?: boolean;
  discoveryKeywords: string[];
  excludedKeywords: string[];
}

export const PORTAL_MODULES: PortalModuleMeta[] = [
  {
    id: 'nakal',
    defaultUrl: PORTAL_NAKAL_URL,
    recordType: 'NAKAL',
    category: 'LAND_RECORDS',
    supportsNativeFetcher: true,
    capabilityStatus: 'captcha_required',
    requiresCaptcha: true,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'ASP.NET WebForms with manual CAPTCHA. Backend TCP :443 blocked from Cloud Run; use Official Web Portal or Local Import.',
    isHighestPriority: true,
    discoveryKeywords: ['nakalrecord', 'jamabandi nakal', 'nakal for checking', 'fard'],
    excludedKeywords: ['verification', 'verify'],
  },
  {
    id: 'nakal_verify',
    defaultUrl: 'https://jamabandi.nic.in/land%20records/NakalVerification',
    recordType: 'NAKAL',
    category: 'LAND_RECORDS',
    supportsNativeFetcher: true,
    capabilityStatus: 'captcha_required',
    requiresCaptcha: true,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Requires manual CAPTCHA verification; not verified live from cloud backend.',
    discoveryKeywords: ['nakalverification', 'nakal verification', 'verify nakal'],
    excludedKeywords: [],
  },
  {
    id: 'girdawari',
    defaultUrl: 'https://jamabandi.nic.in/land%20records/KhasraGirdawari',
    recordType: 'NAKAL',
    category: 'LAND_RECORDS',
    supportsNativeFetcher: true,
    capabilityStatus: 'captcha_required',
    requiresCaptcha: true,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Requires active ASP.NET session and manual CAPTCHA; not verified live from cloud backend.',
    discoveryKeywords: ['girdawari', 'khasragirdawari'],
    excludedKeywords: [],
  },
  {
    id: 'mutation',
    defaultUrl: 'https://jamabandi.nic.in/land%20records/MutationStatus',
    recordType: 'MUTATION',
    category: 'MUTATION_COURTS',
    supportsNativeFetcher: true,
    capabilityStatus: 'captcha_required',
    requiresCaptcha: true,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Requires manual CAPTCHA; not verified live from cloud backend.',
    discoveryKeywords: ['mutation', 'intkal', 'mutationstatus'],
    excludedKeywords: [],
  },
  {
    id: 'court_cases',
    defaultUrl: 'https://jamabandi.nic.in/CourtCases/CourtCases',
    recordType: 'OTHER',
    category: 'MUTATION_COURTS',
    supportsNativeFetcher: true,
    capabilityStatus: 'captcha_required',
    requiresCaptcha: true,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Requires manual CAPTCHA; not verified live from cloud backend.',
    discoveryKeywords: ['courtcases', 'court case', 'revenue court'],
    excludedKeywords: [],
  },
  {
    id: 'deed',
    defaultUrl: 'https://jamabandi.nic.in/DSNakal/ShowDeedFileNew',
    recordType: 'DEED',
    category: 'REGISTRATION_VALUATION',
    supportsNativeFetcher: true,
    capabilityStatus: 'captcha_required',
    requiresCaptcha: true,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Requires manual CAPTCHA; not verified live from cloud backend.',
    discoveryKeywords: ['showdeedfilenew', 'registered deeds', 'view registered deed'],
    excludedKeywords: ['template', 'appointment', 'slot'],
  },
  {
    id: 'appointment_slots',
    defaultUrl: 'https://jamabandi.nic.in/HARIS/AMSAptSlotsNew',
    recordType: 'DEED',
    category: 'REGISTRATION_VALUATION',
    supportsNativeFetcher: true,
    capabilityStatus: 'captcha_required',
    requiresCaptcha: true,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Requires active portal session; not verified live from cloud backend.',
    discoveryKeywords: ['amsaptslots', 'appointment', 'deed appointment'],
    excludedKeywords: [],
  },
  {
    id: 'collector_rates',
    defaultUrl: 'https://jamabandi.nic.in/land%20records/CollectorRate',
    recordType: 'OTHER',
    category: 'REGISTRATION_VALUATION',
    supportsNativeFetcher: true,
    capabilityStatus: 'not_tested',
    requiresCaptcha: false,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Not verified live from cloud backend (TCP :443 timeout).',
    discoveryKeywords: ['collectorrate', 'collector rate'],
    excludedKeywords: [],
  },
  {
    id: 'stamp_duty',
    defaultUrl: PORTAL_HOME_URL,
    recordType: 'OTHER',
    category: 'REGISTRATION_VALUATION',
    supportsNativeFetcher: false,
    capabilityStatus: 'offline_calculator',
    requiresCaptcha: false,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Offline local calculator — estimates computed on-device using statutory Haryana slabs; not fetched from jamabandi.nic.in.',
    isOfflineCalculator: true,
    discoveryKeywords: [],
    excludedKeywords: [],
  },
  {
    id: 'map',
    defaultUrl: 'https://jamabandi.nic.in/CadastralMaps/CadastralMaps',
    recordType: 'MAP',
    category: 'MAPS_TEMPLATES',
    supportsNativeFetcher: false,
    capabilityStatus: 'browser_only',
    requiresCaptcha: false,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Interactive cadastral map viewer requires a full browser session.',
    discoveryKeywords: ['cadastralmaps', 'cadastral map', 'naksha', 'shajra'],
    excludedKeywords: [],
  },
  {
    id: 'deed_templates',
    defaultUrl: 'https://jamabandi.nic.in/DefaultPages/DeedTemplates',
    recordType: 'DEED',
    category: 'MAPS_TEMPLATES',
    supportsNativeFetcher: true,
    capabilityStatus: 'not_tested',
    requiresCaptcha: false,
    requiresAuth: false,
    lastVerifiedAt: null,
    statusNote: 'Not verified live from cloud backend (TCP :443 timeout).',
    discoveryKeywords: ['deedtemplate', 'deed template'],
    excludedKeywords: [],
  },
];

export function getModuleMeta(id: PortalSectionId): PortalModuleMeta {
  return PORTAL_MODULES.find((m) => m.id === id) ?? PORTAL_MODULES[0];
}

const ALLOWED_CATALOG_HOSTS = new Set([
  'jamabandi.nic.in',
  'www.jamabandi.nic.in',
  'haris.jamabandi.nic.in',
  'halris.jamabandi.nic.in',
]);

export function isAllowedCatalogUrl(rawUrl?: string | null): boolean {
  if (!rawUrl) return false;
  try {
    const parsed = new URL(rawUrl.trim().replace(/ /g, '%20'));
    if (parsed.protocol !== 'https:') return false;
    if (parsed.username || parsed.password) return false;
    if (parsed.port && parsed.port !== '443') return false;
    const host = parsed.hostname.toLowerCase().replace(/\.$/, '');
    return ALLOWED_CATALOG_HOSTS.has(host);
  } catch {
    return false;
  }
}

export function resolvePortalUrl(
  sectionId: PortalSectionId,
  discoveredMenu: DiscoveredMenuLink[] = [],
): string {
  if (sectionId === 'home') {
    return PORTAL_HOME_URL;
  }
  const mod = getModuleMeta(sectionId);
  if (mod.discoveryKeywords.length === 0 || discoveredMenu.length === 0) {
    return mod.defaultUrl;
  }

  let bestUrl: string | null = null;
  let bestScore = 0;

  for (const link of discoveredMenu) {
    if (!isAllowedCatalogUrl(link.url) || isErrorPageUrl(link.url)) continue;
    const titleLower = link.title.toLowerCase();
    const urlLower = link.url.toLowerCase();
    const isExcluded = mod.excludedKeywords.some(
      (kw) => titleLower.includes(kw) || urlLower.includes(kw),
    );
    if (isExcluded) continue;

    let score = 0;
    for (const kw of mod.discoveryKeywords) {
      if (urlLower.includes(kw) || titleLower.includes(kw)) {
        score = Math.max(score, kw.length);
      }
    }
    if (score > bestScore) {
      bestScore = score;
      bestUrl = link.url;
    }
  }

  return bestUrl ?? mod.defaultUrl;
}
