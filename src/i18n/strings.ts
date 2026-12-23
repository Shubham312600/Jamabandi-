import type { AppLanguage, PortalSectionId, ServiceCategory } from '../shared/types.ts';

export interface GlossaryTerm {
  term: string;
  regionalTerm: string;
  summary: string;
}

export interface ServiceCopy {
  title: string;
  desc: string;
}

export interface AppStrings {
  appTitle: string;
  appSubtitle: string;
  navHome: string;
  navHomeTab: string;
  navLookup: string;
  navPortal: string;
  navTools: string;
  navVault: string;
  navGuide: string;
  navSettings: string;
  navAi: string;
  headerSubtitle: string;
  openMenuDesc: string;
  closeMenuDesc: string;
  headerNotificationsDesc: string;
  notificationsTitle: string;
  notificationsEmptyTitle: string;
  notificationsEmptyBody: string;
  notificationsClearAll: string;
  notificationsClose: string;
  languageToggleLabel: string;
  heroBadge: string;
  heroTitle: string;
  heroSubtitle: string;
  openLivePortalCta: string;
  openNativeLookupCta: string;
  servicesSectionTitle: string;
  servicesSectionSubtitle: string;
  categories: Record<ServiceCategory, string>;
  services: Record<Exclude<PortalSectionId, 'home'>, ServiceCopy>;
  liveMenuSectionTitle: string;
  liveMenuSectionSubtitle: string;
  refreshLiveMenuButton: string;
  liveMenuLoading: string;
  liveMenuError: string;
  plotPresetsTitle: string;
  plotPresetsSubtitle: string;
  addPresetButton: string;
  noPresetsTitle: string;
  noPresetsSubtitle: string;
  recentVaultTitle: string;
  viewAllButton: string;
  transparencyTitle: string;
  transparencyBody: string;
  // Live Fetcher
  lookupTitle: string;
  lookupSubtitle: string;
  lookupLiveBadge: string;
  lookupLoadingPage: string;
  lookupPostBackProgress: string;
  lookupErrorTitle: string;
  lookupNetworkNote: string;
  lookupErrorFallbackCta: string;
  lookupSwitchServiceHint: string;
  lookupCaptchaTitle: string;
  lookupCaptchaRefresh: string;
  lookupCaptchaPaste: string;
  lookupCaptchaPasteEmpty: string;
  lookupCaptchaPasteDenied: string;
  lookupCaptchaUnavailable: string;
  lookupCaptchaInputHint: string;
  captchaTokenLabel: string;
  captchaTokenRefreshedToast: string;
  resetSessionTokenAction: string;
  sessionTokenResetToast: string;
  resyncApiAction: string;
  resyncApiSuccessToast: string;
  priorityFastestBadge: string;
  lookupResultsTitle: string;
  lookupExportPdfCta: string;
  lookupOpenWebViewCta: string;
  lookupActionLinksTitle: string;
  lookupNoTablesYet: string;
  lookupSelectPlaceholder: string;
  lookupClearForm: string;
  lookupCachedBadge: string;
  lookupClearCacheAction: string;
  lookupSearchFilterHint: string;
  // Stamp Duty Calculator
  stampTitle: string;
  stampSubtitle: string;
  stampFetchCollectorBtn: string;
  stampPropertyValueLabel: string;
  stampAreaSqYdLabel: string;
  stampRatePerSqYdLabel: string;
  stampLocalityLabel: string;
  stampUrbanLabel: string;
  stampRuralLabel: string;
  stampOwnerCategoryLabel: string;
  stampMaleLabel: string;
  stampFemaleLabel: string;
  stampJointLabel: string;
  stampSummaryTitle: string;
  stampEffectiveValueLabel: string;
  stampDutyPayableLabel: string;
  stampRegFeeLabel: string;
  stampTotalPayableLabel: string;
  stampFormulaNote: string;
  // Web Portal
  portalLiveBadge: string;
  portalOfflineTitle: string;
  portalOfflineBody: string;
  retryConnection: string;
  openVaultInstead: string;
  quickToolsToggle: string;
  savePdfAction: string;
  printAction: string;
  desktopViewOn: string;
  desktopViewOff: string;
  copyToPasteHint: string;
  copiedToastPrefix: string;
  portalRefreshDesc: string;
  portalHomeShortcut: string;
  portalRefreshCaptchaChip: string;
  portalOpenExternal: string;
  portalReloadFrame: string;
  portalLoadingFrame: string;
  portalProxyMode: string;
  portalDirectMode: string;
  portalDirectFrameHint: string;
  portalSwitchToProxy: string;
  portalSessionMeta: string;
  captureDialogTitle: string;
  captureDialogSubtitle: string;
  recordTitleLabel: string;
  recordTypeLabel: string;
  districtLabel: string;
  tehsilLabel: string;
  villageLabel: string;
  khewatLabel: string;
  khasraLabel: string;
  ownerNameLabel: string;
  presetLabelHint: string;
  saveRecordConfirm: string;
  savingPdfProgress: string;
  cancelLabel: string;
  deleteLabel: string;
  closeLabel: string;
  // Vault
  vaultTitle: string;
  vaultSubtitle: string;
  searchRecordsPlaceholder: string;
  filterAll: string;
  filterNakal: string;
  filterMutation: string;
  filterMap: string;
  filterDeed: string;
  emptyVaultTitle: string;
  emptyVaultSubtitle: string;
  goToPortalCta: string;
  openRecordAction: string;
  downloadPdfAction: string;
  deleteRecordConfirmTitle: string;
  deleteRecordConfirmBody: string;
  pdfViewerError: string;
  pdfViewerBack: string;
  savedDatePrefix: string;
  savedSnapshotToast: string;
  saveErrorToast: string;
  // Guide & Settings
  guideTitle: string;
  guideSubtitle: string;
  settingsTitle: string;
  settingsSubtitle: string;
  languageSettingTitle: string;
  languageSettingSubtitle: string;
  themeSettingTitle: string;
  themeSettingSubtitle: string;
  themeLightLabel: string;
  themeDarkLabel: string;
  desktopSettingTitle: string;
  desktopSettingSubtitle: string;
  layoutWideLabel: string;
  layoutCompactLabel: string;
  webPortalSettingTitle: string;
  webPortalSettingSubtitle: string;
  webPortalDisabledToast: string;
  // Custom Sync Token Refresh Timer
  syncTokenTimerTitle: string;
  syncTokenTimerSubtitle: string;
  syncTokenTimerOff: string;
  syncTokenTimerCustomHint: string;
  syncTokenTimerRangeHint: string;
  syncTokenTimerApply: string;
  syncTokenTimerSavedToast: string;
  syncTokenTimerNextPrefix: string;
  syncTokenPopupTitle: string;
  syncTokenPopupBody: string;
  syncTokenPopupRefreshNow: string;
  syncTokenPopupSnooze: string;
  syncTokenPopupSettings: string;
  settingsResetDefaults: string;
  settingsResetDefaultsSubtitle: string;
  settingsResetDefaultsToast: string;
  howToLookupTitle: string;
  howToSteps: string[];
  glossaryTitle: string;
  glossaryTerms: GlossaryTerm[];
  officialSourceLabel: string;
  // Traffic-Resilient Fetching & Auto-Retry Queue
  resilienceLiveReady: string;
  resilienceFailoverPrefix: string;
  resilienceSnapshotTitle: string;
  resilienceSnapshotBody: string;
  resilienceSnapshotReadOnlyHint: string;
  resilienceSnapshotBadge: string;
  resilienceQueueBtn: string;
  resilienceStopQueueBtn: string;
  resilienceQueueActiveTitle: string;
  resilienceQueuePausedTitle: string;
  resilienceQueueFailedTitle: string;
  resilienceQueueNextIn: string;
  resilienceQueueAttemptPrefix: string;
  resilienceQueueTryNow: string;
  resilienceQueuePause: string;
  resilienceQueueResume: string;
  resilienceQueueCancel: string;
  resilienceQueueRecoveredToast: string;
  resilienceQueueStartedToast: string;
  resilienceCircuitOpenNote: string;
  resilienceMenuSnapshotNote: string;
  resilienceFallbackSettingTitle: string;
  resilienceFallbackSettingSubtitle: string;
  resilienceAutoQueueSettingTitle: string;
  resilienceAutoQueueSettingSubtitle: string;
  // Fetch Modes, Diagnostics & Document Import
  fetchModeOfficial: string;
  fetchModeOfficialDesc: string;
  fetchModeAssisted: string;
  fetchModeAssistedDesc: string;
  fetchModeBackend: string;
  fetchModeBackendDesc: string;
  statusConnectionLabel: string;
  statusFetchModeLabel: string;
  statusBackendLabel: string;
  statusPortalLabel: string;
  statusSessionLabel: string;
  statusLastSuccessLabel: string;
  statusErrorExplanationLabel: string;
  statusOnline: string;
  statusOffline: string;
  statusChecking: string;
  statusConnected: string;
  statusDisconnected: string;
  statusUnreachable: string;
  statusNeverLabel: string;
  sessionStatusUninitialized: string;
  sessionStatusActive: string;
  sessionStatusExpired: string;
  sessionStatusCaptcha: string;
  sessionStatusReset: string;
  sessionCookieActiveLabel: string;
  sessionCookieNoneLabel: string;
  actionRetry: string;
  actionOpenOfficialPortal: string;
  actionRunDiagnostics: string;
  actionImportRecord: string;
  diagRunningLabel: string;
  diagReportTitle: string;
  diagFailingStageLabel: string;
  diagColStage: string;
  diagColResult: string;
  diagColTime: string;
  diagColDetail: string;
  diagPass: string;
  diagFail: string;
  diagStageDns: string;
  diagStageTcp: string;
  diagStageTls: string;
  diagStageHttps: string;
  diagStageRedirect: string;
  diagStageContent: string;
  modeAInstructionsTitle: string;
  modeAInstructionsBody: string;
  modeBTitle: string;
  modeBBody: string;
  modeBChooseFileBtn: string;
  modeBSupportedFormats: string;
  modeBImportedLabel: string;
  modeBClearImport: string;
  modeBNoTablesWarning: string;
  modeBPreviewTitle: string;
  privacyCardTitle: string;
  privacyCardBody: string;
  privacyLocalStorageNote: string;
  privacyBackendNote: string;
  privacyNoAnalyticsNote: string;
  privacyClearHistoryHint: string;
}

const ENGLISH_STRINGS: AppStrings = {
  appTitle: 'Jamabandi',
  appSubtitle: 'Haryana Land Record Documents',
  navHome: 'Services',
  navHomeTab: 'Home',
  navLookup: 'Smart Fetch',
  navPortal: 'Web Portal',
  navTools: 'Tools',
  navVault: 'Vault',
  navGuide: 'Guide',
  navSettings: 'Settings',
  navAi: 'AI',
  headerSubtitle: 'Haryana Land Record Documents',
  openMenuDesc: 'Open navigation drawer',
  closeMenuDesc: 'Close navigation drawer',
  headerNotificationsDesc: 'Notifications',
  notificationsTitle: 'Notifications',
  notificationsEmptyTitle: 'No notifications yet',
  notificationsEmptyBody:
    'Session updates, saved PDF confirmations, and portal alerts will appear here.',
  notificationsClearAll: 'Clear all',
  notificationsClose: 'Close',
  languageToggleLabel: 'हिन्दी',
  heroBadge: 'LIVE HARYANA BACKEND',
  heroTitle: 'Every Jamabandi Service in One Place',
  heroSubtitle:
    'Fetch live District, Tehsil, and Village forms directly from jamabandi.nic.in, calculate stamp duty, and store PDFs in your offline Vault.',
  openLivePortalCta: 'Web Portal',
  openNativeLookupCta: 'Backend Fetch',
  servicesSectionTitle: 'All Haryana Portal Services',
  servicesSectionSubtitle: 'Every jamabandi.nic.in module with live portal routing and zero dummy data',
  categories: {
    LAND_RECORDS: 'Land & Crop Records',
    MUTATION_COURTS: 'Mutations & Court Cases',
    REGISTRATION_VALUATION: 'Property Registration & Valuation',
    MAPS_TEMPLATES: 'Cadastral Maps & Templates',
  },
  services: {
    nakal: {
      title: 'Jamabandi Nakal',
      desc: 'Fetch Record of Rights (Fard) by Owner, Khewat, or Khasra number.',
    },
    nakal_verify: {
      title: 'Nakal Verification',
      desc: 'Verify official issued Jamabandi Nakal records against server records.',
    },
    girdawari: {
      title: 'Khasra Girdawari',
      desc: 'Check crop cultivation logs and seasonal Girdawari parcel entries.',
    },
    mutation: {
      title: 'Mutation (Intkal)',
      desc: 'Track Intkal status, sanctioned orders, and ownership updates.',
    },
    court_cases: {
      title: 'Court Case Status',
      desc: 'Check Revenue Court and Civil Court dispute status on land parcels.',
    },
    deed: {
      title: 'Registered Deeds',
      desc: 'Search property sale/lease deeds by Vasika No., Date, or Khasra.',
    },
    appointment_slots: {
      title: 'Deed Appointment Slots',
      desc: 'Check Sub-Tehsil deed registration appointment slot availability.',
    },
    collector_rates: {
      title: 'Collector Rates',
      desc: 'Fetch district and tehsil minimum circle rates from the portal.',
    },
    stamp_duty: {
      title: 'Stamp Duty Calculator',
      desc: 'Calculate Haryana Stamp Duty & registration fees by locality and buyer.',
    },
    map: {
      title: 'Cadastral Map (Naksha)',
      desc: 'Explore village-wise spatial parcel maps and boundary layouts.',
    },
    deed_templates: {
      title: 'Deed Templates & SOPs',
      desc: 'Open model property deed formats and registration checklists.',
    },
  },
  liveMenuSectionTitle: 'Live Menu Links from jamabandi.nic.in',
  liveMenuSectionSubtitle: 'Discovered directly from the official Haryana portal navigation',
  refreshLiveMenuButton: 'Refresh Live Menu',
  liveMenuLoading: 'Fetching live menu from jamabandi.nic.in...',
  liveMenuError: 'Could not reach jamabandi.nic.in menu right now. Use Service cards above or tap Refresh when connected.',
  plotPresetsTitle: 'Saved Plot Presets',
  plotPresetsSubtitle: 'Save your own plots to copy Khewat/Khasra numbers or autofill Live Fetch',
  addPresetButton: 'Add Plot',
  noPresetsTitle: 'No plot presets saved yet',
  noPresetsSubtitle:
    'Save your Village, Khewat, or Khasra numbers once to autofill and paste quickly during lookups.',
  recentVaultTitle: 'Recent Saved PDFs',
  viewAllButton: 'View All',
  transparencyTitle: 'Independent Civic Utility',
  transparencyBody:
    'Connects directly to the official Haryana Revenue Department portal (jamabandi.nic.in). Not an official government app.',
  lookupTitle: 'Live Backend Fetcher',
  lookupSubtitle: 'Fetch real-time data from jamabandi.nic.in',
  lookupLiveBadge: 'ASP.NET WebForms Session',
  lookupLoadingPage: 'Priority connecting to jamabandi.nic.in...',
  lookupPostBackProgress: 'Syncing cascading options & server response...',
  lookupErrorTitle: 'Could not reach jamabandi.nic.in directly',
  lookupNetworkNote:
    'NIC Haryana (jamabandi.nic.in) may restrict non-Indian cloud server IPs or be temporarily down. Retry on an Indian network or open the official site directly.',
  lookupErrorFallbackCta: 'Open in Web Portal',
  lookupSwitchServiceHint: 'Select a module to fetch:',
  lookupCaptchaTitle: 'Live Security Captcha',
  lookupCaptchaRefresh: 'Refresh Captcha',
  lookupCaptchaPaste: 'Paste',
  lookupCaptchaPasteEmpty: 'Clipboard is empty.',
  lookupCaptchaPasteDenied: 'Clipboard access blocked — long-press and paste manually.',
  lookupCaptchaUnavailable: 'Captcha image unavailable — tap Refresh Captcha or Refresh Session Token',
  lookupCaptchaInputHint: 'Enter Captcha text shown above',
  captchaTokenLabel: 'Captcha Token',
  captchaTokenRefreshedToast: 'Captcha & session token refreshed',
  resetSessionTokenAction: 'Reset Session',
  sessionTokenResetToast: 'Portal session & captcha tokens reset',
  resyncApiAction: 'Resync API',
  resyncApiSuccessToast: 'Reconnected & resynced with jamabandi.nic.in',
  priorityFastestBadge: 'Priority • Fastest',
  lookupResultsTitle: 'Live Results',
  lookupExportPdfCta: 'Save Result PDF',
  lookupOpenWebViewCta: 'Open in Web Portal',
  lookupActionLinksTitle: 'Portal Document Links',
  lookupNoTablesYet: 'Select options above, solve the Captcha, and submit to fetch live records.',
  lookupSelectPlaceholder: 'Select option',
  lookupClearForm: 'Reset Form',
  lookupCachedBadge: 'Cached',
  lookupClearCacheAction: 'Refresh Lists',
  lookupSearchFilterHint: 'Filter rows...',
  stampTitle: 'Haryana Stamp Duty Calculator',
  stampSubtitle: 'Estimate Stamp Duty & Registration Fees using Collector Rates',
  stampFetchCollectorBtn: 'Lookup Live Collector Rates',
  stampPropertyValueLabel: 'Total Property / Consideration Value (INR)',
  stampAreaSqYdLabel: 'Area (Sq. Yards / Units) — optional',
  stampRatePerSqYdLabel: 'Collector Rate per Unit (INR) — optional',
  stampLocalityLabel: 'Property Locality',
  stampUrbanLabel: 'Urban / Municipal (MC)',
  stampRuralLabel: 'Rural Area',
  stampOwnerCategoryLabel: 'Buyer Ownership Category',
  stampMaleLabel: 'Male',
  stampFemaleLabel: 'Female',
  stampJointLabel: 'Joint (Male + Female)',
  stampSummaryTitle: 'Estimated Duty & Fee Breakdown',
  stampEffectiveValueLabel: 'Assessed Property Value',
  stampDutyPayableLabel: 'Stamp Duty Payable',
  stampRegFeeLabel: 'Registration Fee (Slab)',
  stampTotalPayableLabel: 'Total Stamp + Registration',
  stampFormulaNote:
    'Based on Haryana Stamp Duty rates (Urban: Male 7%, Joint 6%, Female 5%; Rural: Male 5%, Joint 4%, Female 3%) plus Haryana registration fee slabs up to ₹50,000.',
  portalLiveBadge: 'jamabandi.nic.in',
  portalOfflineTitle: 'Portal Bridge Mode',
  portalOfflineBody:
    'Official jamabandi.nic.in restricts direct embedding in third-party browser frames. Select a service shortcut above or open directly on jamabandi.nic.in.',
  retryConnection: 'Retry Live Portal',
  openVaultInstead: 'Open Offline Vault',
  quickToolsToggle: 'Tools',
  savePdfAction: 'Save PDF',
  printAction: 'Print',
  desktopViewOn: 'Wide Portal Layout',
  desktopViewOff: 'Compact Layout',
  copyToPasteHint: 'Tap a preset to copy:',
  copiedToastPrefix: 'Copied to clipboard:',
  portalRefreshDesc: 'Reload portal page',
  portalHomeShortcut: 'Portal Home',
  portalRefreshCaptchaChip: 'Refresh Captcha',
  portalOpenExternal: 'Open in New Tab',
  portalReloadFrame: 'Reload Website',
  portalLoadingFrame: 'Loading jamabandi.nic.in...',
  portalProxyMode: 'Embedded Proxy',
  portalDirectMode: 'Direct Frame',
  portalDirectFrameHint:
    'Direct Frame loads jamabandi.nic.in directly without proxying. If the official site blocks framing or stays blank, switch to Embedded Proxy or Open in New Tab.',
  portalSwitchToProxy: 'Use Embedded Proxy',
  portalSessionMeta: 'Session Token',
  captureDialogTitle: 'Save Record as Offline PDF',
  captureDialogSubtitle: 'Stores the record metadata and downloadable PDF in your local Vault.',
  recordTitleLabel: 'Record Title',
  recordTypeLabel: 'Category',
  districtLabel: 'District',
  tehsilLabel: 'Tehsil / Sub-Tehsil',
  villageLabel: 'Village',
  khewatLabel: 'Khewat No.',
  khasraLabel: 'Khasra / Killa No.',
  ownerNameLabel: 'Owner Name (Optional)',
  presetLabelHint: 'Preset Label (Optional)',
  saveRecordConfirm: 'Save PDF to Vault',
  savingPdfProgress: 'Rendering PDF...',
  cancelLabel: 'Cancel',
  deleteLabel: 'Delete',
  closeLabel: 'Close',
  vaultTitle: 'Offline Record Vault',
  vaultSubtitle: 'Search, preview, print, and download saved Jamabandi PDFs offline',
  searchRecordsPlaceholder: 'Search village, Khewat, Khasra, or title...',
  filterAll: 'All',
  filterNakal: 'Nakal',
  filterMutation: 'Mutation',
  filterMap: 'Map',
  filterDeed: 'Deed',
  emptyVaultTitle: 'Your offline Vault is empty',
  emptyVaultSubtitle:
    'Fetch any record in Live Fetch and click Save Result PDF to keep it ready offline.',
  goToPortalCta: 'Open Live Fetch',
  openRecordAction: 'View PDF',
  downloadPdfAction: 'Download PDF',
  deleteRecordConfirmTitle: 'Remove Saved Record?',
  deleteRecordConfirmBody:
    'This removes the saved record from your local Vault. You can always fetch it again later.',
  pdfViewerError: 'Unable to render preview. Try downloading the PDF directly.',
  pdfViewerBack: 'Close PDF viewer',
  savedDatePrefix: 'Saved',
  savedSnapshotToast: 'Saved PDF to offline Vault',
  saveErrorToast: 'Could not save PDF right now.',
  guideTitle: 'Haryana Land Guide & Settings',
  guideSubtitle: 'Bilingual revenue terms, sync token refresh timer, and display preferences',
  settingsTitle: 'Settings',
  settingsSubtitle: 'Language, appearance theme, portal layout width, and token refresh timer',
  languageSettingTitle: 'App Language / भाषा',
  languageSettingSubtitle: 'Switch interface labels between English and हिन्दी',
  themeSettingTitle: 'Appearance Theme',
  themeSettingSubtitle: 'Switch between Royal Navy Light and Deep Navy Turquoise Dark mode',
  themeLightLabel: 'Light',
  themeDarkLabel: 'Dark',
  desktopSettingTitle: 'Portal Layout Width',
  desktopSettingSubtitle: 'Expand the embedded portal workspace across wide desktop screens',
  layoutWideLabel: 'Wide',
  layoutCompactLabel: 'Compact',
  webPortalSettingTitle: 'Enable Web Portal Tab',
  webPortalSettingSubtitle:
    'Turn off to keep navigation focused on Live Fetch, Stamp Duty Calculator, and Vault',
  webPortalDisabledToast: 'Web Portal tab is turned off in Guide & Settings.',
  syncTokenTimerTitle: 'Sync Token Refresh Timer',
  syncTokenTimerSubtitle:
    'Set how often the token refresh pop-up appears while using the Web Portal',
  syncTokenTimerOff: 'Off',
  syncTokenTimerCustomHint: 'Seconds (10–3600)',
  syncTokenTimerRangeHint: 'Valid range: 10 to 3600 seconds',
  syncTokenTimerApply: 'Apply',
  syncTokenTimerSavedToast: 'Sync token refresh timer updated',
  syncTokenTimerNextPrefix: 'Next prompt',
  syncTokenPopupTitle: 'Sync Token Refresh Due',
  syncTokenPopupBody:
    'Your configured timer elapsed for the web portal session. Refresh your portal session token now to keep ASP.NET views active.',
  syncTokenPopupRefreshNow: 'Refresh Token Now',
  syncTokenPopupSnooze: 'Remind Later',
  syncTokenPopupSettings: 'Timer Settings',
  settingsResetDefaults: 'Reset to Defaults',
  settingsResetDefaultsSubtitle:
    'Restore English language, Light theme, Wide portal layout, and Off token timer',
  settingsResetDefaultsToast: 'Settings restored to defaults',
  howToLookupTitle: 'How to Fetch Live Jamabandi Records',
  howToSteps: [
    'Choose any module (Nakal, Mutation, Collector Rates, Court Cases, Deeds, or Slots) from Services.',
    'Use Live Fetch to load Districts, Tehsils, Villages, and Jamabandi Years directly from jamabandi.nic.in.',
    'Click a Saved Plot Preset to autofill or copy Khewat/Khasra numbers, then enter the live Captcha code.',
    'Click Save Result PDF to store fetched records offline in your Vault and download PDF copies.',
  ],
  glossaryTitle: 'Revenue Terminology Glossary',
  glossaryTerms: [
    {
      term: 'Jamabandi (Fard)',
      regionalTerm: 'जमाबंदी (फ़र्द)',
      summary:
        'Official Record of Rights (ROR) updated every 5 years showing landowners, shares, cultivation, and land classification.',
    },
    {
      term: 'Khewat Number',
      regionalTerm: 'खेवट नंबर',
      summary:
        'Account number assigned to a group of co-owners (landholders) who hold land jointly in a village.',
    },
    {
      term: 'Khatauni Number',
      regionalTerm: 'खतौनी नंबर',
      summary:
        'Sub-account identifying the cultivators or tenants holding specific parcels within a Khewat.',
    },
    {
      term: 'Khasra / Killa No.',
      regionalTerm: 'खसरा / किला नंबर',
      summary:
        'Unique survey/parcel number assigned to a specific piece of agricultural or residential land in a village.',
    },
    {
      term: 'Mutation (Intkal)',
      regionalTerm: 'इंतकाल (दाखिल-खारिज)',
      summary:
        'Official update in the Jamabandi register recording transfer of ownership due to sale, inheritance, gift, or court decree.',
    },
    {
      term: 'Khasra Girdawari',
      regionalTerm: 'खसरा गिरदावरी',
      summary:
        'Seasonal harvest/cultivation register updated twice a year showing crop grown and cultivator possession.',
    },
    {
      term: 'Collector Rate',
      regionalTerm: 'कलेक्टर रेट',
      summary:
        'Minimum government-notified land valuation rate per unit fixed by the District Collector for stamp duty.',
    },
    {
      term: 'Shajra / Naksha',
      regionalTerm: 'शजरा / नक्शा',
      summary:
        'Village cadastral map showing exact parcel boundaries, paths, water channels, and neighbouring Khasra numbers.',
    },
  ],
  officialSourceLabel: 'Official Portal: https://jamabandi.nic.in/',
  resilienceLiveReady: 'Live portal connected',
  resilienceFailoverPrefix: 'Routed via mirror',
  resilienceSnapshotTitle: 'Traffic Protection Active • Saved Snapshot',
  resilienceSnapshotBody:
    'jamabandi.nic.in is busy or temporarily unreachable. Showing your last saved form snapshot so you can keep reviewing fields and dropdowns.',
  resilienceSnapshotReadOnlyHint:
    'Snapshot preview only — live CAPTCHA and fresh submissions unlock automatically when traffic clears.',
  resilienceSnapshotBadge: 'Saved snapshot',
  resilienceQueueBtn: 'Auto-Retry When Online',
  resilienceStopQueueBtn: 'Stop Auto-Retry',
  resilienceQueueActiveTitle: 'Waiting for traffic to clear',
  resilienceQueuePausedTitle: 'Auto-retry paused',
  resilienceQueueFailedTitle: 'Auto-retry reached limit',
  resilienceQueueNextIn: 'Next check in',
  resilienceQueueAttemptPrefix: 'Attempt',
  resilienceQueueTryNow: 'Try Now',
  resilienceQueuePause: 'Pause',
  resilienceQueueResume: 'Resume',
  resilienceQueueCancel: 'Cancel',
  resilienceQueueRecoveredToast: 'Portal is back online — fresh live form loaded',
  resilienceQueueStartedToast: 'Queued for auto-retry when portal traffic clears',
  resilienceCircuitOpenNote: 'Portal is overloaded right now — pausing rapid requests briefly to avoid errors.',
  resilienceMenuSnapshotNote: 'Showing saved menu links while jamabandi.nic.in is busy.',
  resilienceFallbackSettingTitle: 'Saved Snapshot Fallback',
  resilienceFallbackSettingSubtitle:
    'Display last-known-good form layouts and menu links if jamabandi.nic.in is down due to traffic',
  resilienceAutoQueueSettingTitle: 'Auto-Queue on High Traffic',
  resilienceAutoQueueSettingSubtitle:
    'Automatically queue a gentle background retry when the portal times out or returns busy errors',
  fetchModeOfficial: 'Official Web Portal',
  fetchModeOfficialDesc: 'Open jamabandi.nic.in directly in the browser or embedded portal tab.',
  fetchModeAssisted: 'Browser-Assisted Import',
  fetchModeAssistedDesc: 'Download your record in Chrome/browser, then parse & view it locally.',
  fetchModeBackend: 'Backend Integration',
  fetchModeBackendDesc: 'Attempt server-side Smart Fetch with strict session & network diagnostics.',
  statusConnectionLabel: 'Connection status',
  statusFetchModeLabel: 'Active fetch mode',
  statusBackendLabel: 'Backend connectivity',
  statusPortalLabel: 'Portal connectivity',
  statusSessionLabel: 'Session status',
  statusLastSuccessLabel: 'Last successful connection',
  statusErrorExplanationLabel: 'Diagnosis',
  statusOnline: 'Online',
  statusOffline: 'Unavailable',
  statusChecking: 'Checking...',
  statusConnected: 'Connected',
  statusDisconnected: 'Disconnected',
  statusUnreachable: 'Unreachable from backend',
  statusNeverLabel: 'None yet',
  sessionStatusUninitialized: 'Uninitialized',
  sessionStatusActive: 'Active cookie',
  sessionStatusExpired: 'Expired',
  sessionStatusCaptcha: 'CAPTCHA required',
  sessionStatusReset: 'Reset',
  sessionCookieActiveLabel: 'Active session cookie',
  sessionCookieNoneLabel: 'No active portal cookie',
  actionRetry: 'Retry',
  actionOpenOfficialPortal: 'Open Official Portal',
  actionRunDiagnostics: 'Run Diagnostics',
  actionImportRecord: 'Import Downloaded Record',
  diagRunningLabel: 'Running Diagnostics...',
  diagReportTitle: 'Backend Network Diagnostics Report',
  diagFailingStageLabel: 'Failing stage',
  diagColStage: 'Stage',
  diagColResult: 'Result',
  diagColTime: 'Duration',
  diagColDetail: 'Detail',
  diagPass: 'PASS',
  diagFail: 'FAIL',
  diagStageDns: 'DNS',
  diagStageTcp: 'TCP :443',
  diagStageTls: 'TLS',
  diagStageHttps: 'HTTPS',
  diagStageRedirect: 'Redirect',
  diagStageContent: 'Content',
  modeAInstructionsTitle: 'Mode A • Official Web Portal',
  modeAInstructionsBody:
    'If the backend runtime cannot reach jamabandi.nic.in, open the official Haryana portal directly in your browser using your normal network connection. Complete CAPTCHA manually on the official site.',
  modeBTitle: 'Mode B • Browser-Assisted Local Import',
  modeBBody:
    'Open the official portal in your browser, save or export the record page (.html, .htm, .csv, or .txt), and import it here. Parsing runs locally in memory with no scripts executed and no fabricated data.',
  modeBChooseFileBtn: 'Select Downloaded File',
  modeBSupportedFormats: 'Supported: .html, .htm, .csv, .txt (max 2 MB, local only)',
  modeBImportedLabel: 'Imported document',
  modeBClearImport: 'Clear Import',
  modeBNoTablesWarning: 'No structured tables found — showing extracted text preview.',
  modeBPreviewTitle: 'Extracted Text Preview',
  privacyCardTitle: 'Privacy & Data Protection',
  privacyCardBody:
    'Your preferences, saved plot presets, calculation history, and downloaded record previews stay on this device. No analytics, advertising, or crash-reporting SDKs are bundled.',
  privacyLocalStorageNote: 'Local only: Theme, language, presets, and utility history.',
  privacyBackendNote: 'Backend relay: Strictly allowlisted HTTPS requests to jamabandi.nic.in with isolated session cookies.',
  privacyNoAnalyticsNote: 'Not end-to-end encrypted — do not rely on browser storage as a certified legal archive.',
  privacyClearHistoryHint: 'Use Reset Session to clear server cookies, or Clear All in Tools → History.',
};

const HINDI_STRINGS: AppStrings = {
  appTitle: 'जमाबंदी',
  appSubtitle: 'हरियाणा भूमि अभिलेख दस्तावेज़',
  navHome: 'सेवाएं',
  navHomeTab: 'होम',
  navLookup: 'स्मार्ट फ़ेच',
  navPortal: 'वेब पोर्टल',
  navTools: 'उपकरण',
  navVault: 'वॉल्ट',
  navGuide: 'गाइड',
  navSettings: 'सेटिंग्स',
  navAi: 'AI',
  headerSubtitle: 'हरियाणा भूमि अभिलेख दस्तावेज़',
  openMenuDesc: 'नेविगेशन मेनू खोलें',
  closeMenuDesc: 'नेविगेशन मेनू बंद करें',
  headerNotificationsDesc: 'सूचनाएं',
  notificationsTitle: 'सूचनाएं',
  notificationsEmptyTitle: 'अभी कोई सूचना नहीं है',
  notificationsEmptyBody:
    'सत्र अपडेट, सेव की गई PDF की पुष्टि और पोर्टल सूचनाएं यहाँ दिखाई देंगी।',
  notificationsClearAll: 'सभी साफ़ करें',
  notificationsClose: 'बंद करें',
  languageToggleLabel: 'English',
  heroBadge: 'लाइव हरियाणा बैकएंड',
  heroTitle: 'जमाबंदी की हर सेवा अब एक स्थान पर',
  heroSubtitle:
    'jamabandi.nic.in से सीधे लाइव ज़िला, तहसील और गाँव के फॉर्म प्राप्त करें, स्टाम्प ड्यूटी जोड़ें और PDF ऑफ़लाइन वॉल्ट में सहेजें।',
  openLivePortalCta: 'वेब पोर्टल',
  openNativeLookupCta: 'बैकएंड फ़ेच',
  servicesSectionTitle: 'सभी हरियाणा पोर्टल सेवाएं',
  servicesSectionSubtitle: 'jamabandi.nic.in के हर मॉड्यूल तक वास्तविक और लाइव पहुंच',
  categories: {
    LAND_RECORDS: 'भूमि और फसल अभिलेख',
    MUTATION_COURTS: 'इंतकाल और न्यायालय मामले',
    REGISTRATION_VALUATION: 'संपत्ति पंजीकरण और मूल्यांकन',
    MAPS_TEMPLATES: 'नक्शा और डीड टेम्पलेट',
  },
  services: {
    nakal: {
      title: 'जमाबंदी नकल',
      desc: 'मालिक के नाम, खेवट या खसरा नंबर से फ़र्द / नकल देखें।',
    },
    nakal_verify: {
      title: 'नकल सत्यापन',
      desc: 'जारी की गई जमाबंदी नकल की ऑनलाइन प्रामाणिकता जांचें।',
    },
    girdawari: {
      title: 'खसरा गिरदावरी',
      desc: 'मौसमी फसल और काश्तकार गिरदावरी प्रविष्टियां देखें।',
    },
    mutation: {
      title: 'इंतकाल (Mutation)',
      desc: 'इंतकाल की स्थिति, स्वीकृत आदेश और मालिकाना बदलाव देखें।',
    },
    court_cases: {
      title: 'कोर्ट केस स्थिति',
      desc: 'राजस्व और सिविल कोर्ट में भूमि विवाद के मामलों की स्थिति देखें।',
    },
    deed: {
      title: 'रजिस्टर्ड डीड',
      desc: 'वसीका नंबर, तारीख या खसरा से डीड खोजें।',
    },
    appointment_slots: {
      title: 'रजिस्ट्री अपॉइंटमेंट स्लॉट',
      desc: 'तहसील में डीड रजिस्ट्रेशन के खाली स्लॉट की जांच करें।',
    },
    collector_rates: {
      title: 'कलेक्टर रेट',
      desc: 'पोर्टल से ज़िला और गाँव के न्यूनतम सर्कल रेट देखें।',
    },
    stamp_duty: {
      title: 'स्टाम्प ड्यूटी कैलकुलेटर',
      desc: 'कलेक्टर रेट और क्षेत्र के अनुसार हरियाणा स्टाम्प व पंजीकरण शुल्क निकालें।',
    },
    map: {
      title: 'शजरा / नक्शा',
      desc: 'गाँव के अनुसार भूमि मानचित्र और खसरा सीमाएं देखें।',
    },
    deed_templates: {
      title: 'डीड टेम्पलेट और SOP',
      desc: 'संपत्ति पंजीकरण के मानक डीड प्रारूप और दिशानिर्देश देखें।',
    },
  },
  liveMenuSectionTitle: 'jamabandi.nic.in का लाइव मेनू',
  liveMenuSectionSubtitle: 'आधिकारिक वेबसाइट नेविगेशन से प्राप्त सक्रिय लिंक',
  refreshLiveMenuButton: 'लाइव मेनू रीफ़्रेश करें',
  liveMenuLoading: 'jamabandi.nic.in से लाइव मेनू लोड हो रहा है...',
  liveMenuError: 'अभी jamabandi.nic.in का लाइव मेनू लोड नहीं हो सका। ऊपर के सेवा कार्ड उपयोग करें या रीफ़्रेश करें।',
  plotPresetsTitle: 'सेव किए गए प्लॉट प्रीसेट',
  plotPresetsSubtitle: 'खेवट/खसरा कॉपी करने या लाइव फ़ेच में भरने के लिए अपने प्लॉट सेव करें',
  addPresetButton: 'प्लॉट जोड़ें',
  noPresetsTitle: 'अभी कोई प्लॉट प्रीसेट सेव नहीं है',
  noPresetsSubtitle: 'बार-बार टाइप करने से बचने के लिए गाँव, खेवट या खसरा नंबर एक बार सेव करें।',
  recentVaultTitle: 'हाल ही में सेव PDF',
  viewAllButton: 'सभी देखें',
  transparencyTitle: 'स्वतंत्र नागरिक उपयोगिता ऐप',
  transparencyBody:
    'यह ऐप सीधे हरियाणा राजस्व विभाग के आधिकारिक पोर्टल (jamabandi.nic.in) से जुड़ता है। यह सरकारी ऐप नहीं है।',
  lookupTitle: 'स्मार्ट फ़ेच सिस्टम',
  lookupSubtitle:
    'वेबसाइट व्यस्त या डाउन होने पर मिरर फ़ेलओवर, सेव स्नैपशॉट और ऑटो-रीट्राई के साथ लाइव रिकॉर्ड',
  lookupLiveBadge: 'ASP.NET WebForms सत्र',
  lookupLoadingPage: 'jamabandi.nic.in से तेज़ प्राथमिकता कनेक्शन...',
  lookupPostBackProgress: 'विकल्प और सर्वर परिणाम सिंक हो रहे हैं...',
  lookupErrorTitle: 'jamabandi.nic.in से सीधा संपर्क नहीं हो सका',
  lookupNetworkNote:
    'NIC हरियाणा (jamabandi.nic.in) विदेशी क्लाउड सर्वर IP को ब्लॉक कर सकता है या अस्थायी रूप से अनुपलब्ध हो सकता है। भारतीय नेटवर्क से पुनः प्रयास करें या सीधे आधिकारिक वेबसाइट खोलें।',
  lookupErrorFallbackCta: 'वेब पोर्टल में खोलें',
  lookupSwitchServiceHint: 'फ़ेच करने के लिए मॉड्यूल चुनें:',
  lookupCaptchaTitle: 'लाइव सुरक्षा कैप्चा',
  lookupCaptchaRefresh: 'कैप्चा बदलें',
  lookupCaptchaPaste: 'पेस्ट',
  lookupCaptchaPasteEmpty: 'क्लिपबोर्ड खाली है।',
  lookupCaptchaPasteDenied: 'क्लिपबोर्ड अनुमति नहीं मिली — बॉक्स में लॉन्ग-प्रेस करके पेस्ट करें।',
  lookupCaptchaUnavailable: 'कैप्चा छवि अभी उपलब्ध नहीं है — कैप्चा बदलें या सत्र टोकन रीसेट दबाएं',
  lookupCaptchaInputHint: 'ऊपर दिख रहा कैप्चा कोड लिखें',
  captchaTokenLabel: 'कैप्चा टोकन',
  captchaTokenRefreshedToast: 'कैप्चा और सत्र टोकन रीफ़्रेश हो गया',
  resetSessionTokenAction: 'सत्र रीसेट',
  sessionTokenResetToast: 'पोर्टल सत्र और कैप्चा टोकन रीसेट हो गए',
  resyncApiAction: 'रीसिंक API',
  resyncApiSuccessToast: 'jamabandi.nic.in से नया सत्र जुड़ गया',
  priorityFastestBadge: 'प्राथमिकता • सबसे तेज़',
  lookupResultsTitle: 'पोर्टल प्रतिक्रिया परिणाम',
  lookupExportPdfCta: 'परिणाम PDF सेव करें',
  lookupOpenWebViewCta: 'वेब पोर्टल में खोलें',
  lookupActionLinksTitle: 'पोर्टल दस्तावेज़ लिंक',
  lookupNoTablesYet: 'ऊपर के विकल्प चुनें, कैप्चा भरें और लाइव रिकॉर्ड देखने के लिए सबमिट करें।',
  lookupSelectPlaceholder: 'विकल्प चुनें',
  lookupClearForm: 'फ़ॉर्म रीसेट',
  lookupCachedBadge: 'कैश से तैयार',
  lookupClearCacheAction: 'सूची रीफ़्रेश',
  lookupSearchFilterHint: 'पंक्तियां खोजें...',
  stampTitle: 'हरियाणा स्टाम्प ड्यूटी कैलकुलेटर',
  stampSubtitle: 'कलेक्टर रेट के आधार पर स्टाम्प ड्यूटी और पंजीकरण शुल्क की गणना',
  stampFetchCollectorBtn: 'लाइव कलेक्टर रेट देखें',
  stampPropertyValueLabel: 'कुल संपत्ति / सौदा मूल्य (₹)',
  stampAreaSqYdLabel: 'क्षेत्रफल (वर्ग गज / इकाई) — वैकल्पिक',
  stampRatePerSqYdLabel: 'कलेक्टर रेट प्रति इकाई (₹) — वैकल्पिक',
  stampLocalityLabel: 'संपत्ति का क्षेत्र',
  stampUrbanLabel: 'शहरी / नगर पालिका (MC)',
  stampRuralLabel: 'ग्रामीण क्षेत्र',
  stampOwnerCategoryLabel: 'खरीदार श्रेणी',
  stampMaleLabel: 'पुरुष',
  stampFemaleLabel: 'महिला',
  stampJointLabel: 'संयुक्त (पुरुष + महिला)',
  stampSummaryTitle: 'अनुमानित शुल्क विवरण',
  stampEffectiveValueLabel: 'आकलित संपत्ति मूल्य',
  stampDutyPayableLabel: 'देय स्टाम्प ड्यूटी',
  stampRegFeeLabel: 'पंजीकरण शुल्क (स्लैब)',
  stampTotalPayableLabel: 'कुल स्टाम्प + पंजीकरण',
  stampFormulaNote:
    'मानक हरियाणा स्टाम्प ड्यूटी दरों (शहरी: पुरुष 7%, संयुक्त 6%, महिला 5%; ग्रामीण: पुरुष 5%, संयुक्त 4%, महिला 3%) व अधिकतम ₹50,000 पंजीकरण शुल्क स्लैब पर आधारित।',
  portalLiveBadge: 'jamabandi.nic.in',
  portalOfflineTitle: 'पोर्टल ब्रिज मोड',
  portalOfflineBody:
    'आधिकारिक jamabandi.nic.in थर्ड-पार्टी फ़्रेम में सीधे एम्बेड होने से रोकता है। ऊपर से सेवा चुनें या सीधे jamabandi.nic.in खोलें।',
  retryConnection: 'पुनः प्रयास करें',
  openVaultInstead: 'वॉल्ट खोलें',
  quickToolsToggle: 'टूल',
  savePdfAction: 'PDF सेव',
  printAction: 'प्रिंट',
  desktopViewOn: 'चौड़ा पोर्टल लेआउट',
  desktopViewOff: 'कॉम्पैक्ट लेआउट',
  copyToPasteHint: 'कॉपी करने के लिए प्रीसेट टैप करें:',
  copiedToastPrefix: 'क्लिपबोर्ड पर कॉपी हुआ:',
  portalRefreshDesc: 'पेज रीलोड करें',
  portalHomeShortcut: 'पोर्टल होम',
  portalRefreshCaptchaChip: 'कैप्चा बदलें',
  portalOpenExternal: 'नए टैब में खोलें',
  portalReloadFrame: 'वेबसाइट रीलोड',
  portalLoadingFrame: 'jamabandi.nic.in लोड हो रहा है...',
  portalProxyMode: 'एम्बेडेड प्रॉक्सी',
  portalDirectMode: 'डायरेक्ट फ़्रेम',
  portalDirectFrameHint:
    'डायरेक्ट फ़्रेम बिना प्रॉक्सी के सीधे jamabandi.nic.in लोड करता है। यदि साइट ब्लॉक करे या खाली दिखे, तो एम्बेडेड प्रॉक्सी चुनें या नए टैब में खोलें।',
  portalSwitchToProxy: 'एम्बेडेड प्रॉक्सी चुनें',
  portalSessionMeta: 'सत्र टोकन',
  captureDialogTitle: 'रिकॉर्ड को ऑफ़लाइन PDF में सेव करें',
  captureDialogSubtitle: 'मौजूदा रिकॉर्ड विवरण और PDF को आपके लोकल वॉल्ट में सुरक्षित करता है।',
  recordTitleLabel: 'रिकॉर्ड का नाम',
  recordTypeLabel: 'श्रेणी',
  districtLabel: 'ज़िला',
  tehsilLabel: 'तहसील / उप-तहसील',
  villageLabel: 'गाँव',
  khewatLabel: 'खेवट नं.',
  khasraLabel: 'खसरा / किला नं.',
  ownerNameLabel: 'मालिक का नाम (वैकल्पिक)',
  presetLabelHint: 'प्रीसेट नाम (वैकल्पिक)',
  saveRecordConfirm: 'वॉल्ट में PDF सेव करें',
  savingPdfProgress: 'PDF बन रही है...',
  cancelLabel: 'रद्द करें',
  deleteLabel: 'हटाएं',
  closeLabel: 'बंद करें',
  vaultTitle: 'ऑफ़लाइन रिकॉर्ड वॉल्ट',
  vaultSubtitle: 'बिना इंटरनेट के भी सेव जमाबंदी PDF कभी भी देखें और डाउनलोड करें',
  searchRecordsPlaceholder: 'गाँव, खेवट, खसरा या नाम खोजें...',
  filterAll: 'सभी',
  filterNakal: 'नकल',
  filterMutation: 'इंतकाल',
  filterMap: 'नक्शा',
  filterDeed: 'डीड',
  emptyVaultTitle: 'आपका ऑफ़लाइन वॉल्ट खाली है',
  emptyVaultSubtitle: 'लाइव फ़ेच से कोई रिकॉर्ड लाएं और "परिणाम PDF सेव करें" दबाएं।',
  goToPortalCta: 'लाइव फ़ेच खोलें',
  openRecordAction: 'PDF देखें',
  downloadPdfAction: 'PDF डाउनलोड',
  deleteRecordConfirmTitle: 'सेव रिकॉर्ड हटाएं?',
  deleteRecordConfirmBody: 'यह रिकॉर्ड आपके वॉल्ट से हट जाएगा। आप इसे बाद में फिर से फ़ेच कर सकते हैं।',
  pdfViewerError: 'प्रीव्यू लोड नहीं हो सका। कृपया PDF डाउनलोड करें।',
  pdfViewerBack: 'PDF व्यूअर बंद करें',
  savedDatePrefix: 'सेव किया गया',
  savedSnapshotToast: 'ऑफ़लाइन PDF वॉल्ट में सेव हुई',
  saveErrorToast: 'अभी PDF सेव नहीं हो सकी।',
  guideTitle: 'हरियाणा भूमि गाइड व सेटिंग्स',
  guideSubtitle: 'राजस्व शब्दावली, सिंक टोकन रीफ़्रेश टाइमर और दृश्य सेटिंग्स',
  settingsTitle: 'सेटिंग्स',
  settingsSubtitle: 'भाषा, थीम, पोर्टल लेआउट और सिंक टोकन रीफ़्रेश टाइमर',
  languageSettingTitle: 'ऐप भाषा / App Language',
  languageSettingSubtitle: 'English और हिन्दी के बीच तुरंत बदलें',
  themeSettingTitle: 'ऐप थीम',
  themeSettingSubtitle: 'रॉयल नेवी लाइट और डीप नेवी टरक्वॉइज़ डार्क मोड के बीच चुनें',
  themeLightLabel: 'लाइट',
  themeDarkLabel: 'डार्क',
  desktopSettingTitle: 'पोर्टल लेआउट चौड़ाई',
  desktopSettingSubtitle: 'बड़ी स्क्रीन पर एम्बेडेड पोर्टल कार्यक्षेत्र को चौड़ा रखें',
  layoutWideLabel: 'चौड़ा',
  layoutCompactLabel: 'कॉम्पैक्ट',
  webPortalSettingTitle: 'वेब पोर्टल टैब सक्षम करें',
  webPortalSettingSubtitle: 'बंद करने पर केवल लाइव फ़ेच, कैलकुलेटर और वॉल्ट दिखेंगे',
  webPortalDisabledToast: 'वेब पोर्टल टैब गाइड और सेटिंग्स में बंद है।',
  syncTokenTimerTitle: 'सिंक टोकन रीफ़्रेश टाइमर',
  syncTokenTimerSubtitle:
    'वेब पोर्टल उपयोग करते समय टोकन रीफ़्रेश पॉप-अप कितनी देर में दिखे, यह समय तय करें',
  syncTokenTimerOff: 'बंद',
  syncTokenTimerCustomHint: 'कस्टम सेकंड (10–3600)',
  syncTokenTimerRangeHint: 'मान्य सीमा: 10 से 3600 सेकंड',
  syncTokenTimerApply: 'लागू करें',
  syncTokenTimerSavedToast: 'सिंक टोकन रीफ़्रेश टाइमर अपडेट हो गया',
  syncTokenTimerNextPrefix: 'अगला पॉप-अप',
  syncTokenPopupTitle: 'सिंक टोकन रीफ़्रेश समय',
  syncTokenPopupBody:
    'वेब पोर्टल सत्र के लिए तय टाइमर पूरा हो गया है। ASP.NET सत्र सक्रिय रखने के लिए अभी टोकन रीफ़्रेश करें।',
  syncTokenPopupRefreshNow: 'अभी रीफ़्रेश करें',
  syncTokenPopupSnooze: 'बाद में याद दिलाएं',
  syncTokenPopupSettings: 'टाइमर सेटिंग्स',
  settingsResetDefaults: 'डिफ़ॉल्ट रीसेट करें',
  settingsResetDefaultsSubtitle:
    'डिफ़ॉल्ट अंग्रेजी भाषा, लाइट थीम, चौड़ा लेआउट और बंद टाइमर वापस लागू करें',
  settingsResetDefaultsToast: 'सेटिंग्स डिफ़ॉल्ट पर रीसेट हो गई हैं',
  howToLookupTitle: 'लाइव जमाबंदी रिकॉर्ड कैसे प्राप्त करें',
  howToSteps: [
    'सेवाएं टैब से कोई भी मॉड्यूल (नकल, इंतकाल, कलेक्टर रेट, कोर्ट केस, डीड या स्लॉट) चुनें।',
    'लाइव फ़ेच में सीधे jamabandi.nic.in से ज़िला, तहसील, गाँव और वर्ष के लाइव विकल्प चुनें।',
    'खेवट/खसरा तुरंत भरने के लिए सेव किए गए प्लॉट प्रीसेट पर क्लिक करें और लाइव कैप्चा कोड दर्ज करें।',
    'परिणाम तालिकाओं को "परिणाम PDF सेव करें" से वॉल्ट में रखें और PDF डाउनलोड करें।',
  ],
  glossaryTitle: 'राजस्व शब्दावली (Glossary)',
  glossaryTerms: [
    {
      term: 'जमाबंदी (फ़र्द)',
      regionalTerm: 'Jamabandi / ROR',
      summary:
        'हर 5 साल में अपडेट होने वाला अधिकार अभिलेख जिसमें भूमि मालिकों, हिस्सेदारी और भूमि प्रकार का विवरण होता है।',
    },
    {
      term: 'खेवट नंबर',
      regionalTerm: 'Khewat Number',
      summary: 'गाँव में संयुक्त रूप से भूमि रखने वाले मालिकों के समूह को दिया गया खाता क्रमांक।',
    },
    {
      term: 'खतौनी नंबर',
      regionalTerm: 'Khatauni Number',
      summary: 'खेवट के अंतर्गत विशेष भूमि जोतने वाले काश्तकारों या हिस्सेदारों की उप-सूची।',
    },
    {
      term: 'खसरा / किला नंबर',
      regionalTerm: 'Khasra / Killa No.',
      summary: 'गाँव के किसी विशिष्ट खेत या भूमि भूखंड का अद्वितीय सर्वेक्षण क्रमांक।',
    },
    {
      term: 'इंतकाल (दाखिल-खारिज)',
      regionalTerm: 'Mutation',
      summary:
        'बिक्री, विरासत, दान या कोर्ट आदेश से मालिकाना हक बदलने पर जमाबंदी में किया जाने वाला आधिकारिक संशोधन।',
    },
    {
      term: 'खसरा गिरदावरी',
      regionalTerm: 'Khasra Girdawari',
      summary: 'साल में दो बार दर्ज होने वाला फसल बुआई और काश्तकार कब्ज़ा रजिस्टर।',
    },
    {
      term: 'कलेक्टर रेट',
      regionalTerm: 'Collector Rate',
      summary: 'स्टाम्प ड्यूटी आकलन हेतु ज़िला कलेक्टर द्वारा निर्धारित न्यूनतम सरकारी भूमि दर।',
    },
    {
      term: 'शजरा / नक्शा',
      regionalTerm: 'Cadastral Map',
      summary:
        'गाँव का भूमि मानचित्र जिसमें खेतों की सीमाएं, रास्ते, नहरें और पड़ोसी खसरा नंबर दिखते हैं।',
    },
  ],
  officialSourceLabel: 'आधिकारिक पोर्टल: https://jamabandi.nic.in/',
  resilienceLiveReady: 'लाइव पोर्टल जुड़ा हुआ है',
  resilienceFailoverPrefix: 'मिरर सर्वर से जुड़ा',
  resilienceSnapshotTitle: 'ट्रैफ़िक सुरक्षा सक्रिय • सेव स्नैपशॉट',
  resilienceSnapshotBody:
    'jamabandi.nic.in अभी व्यस्त या अस्थायी रूप से बंद है। आप फ़ील्ड और विकल्प देख सकें इसलिए आखिरी सेव फ़ॉर्म स्नैपशॉट दिखाया जा रहा है।',
  resilienceSnapshotReadOnlyHint:
    'यह केवल स्नैपशॉट पूर्वावलोकन है — ट्रैफ़िक सामान्य होते ही लाइव कैप्चा और सबमिट अपने आप शुरू होंगे।',
  resilienceSnapshotBadge: 'सेव स्नैपशॉट',
  resilienceQueueBtn: 'ऑनलाइन होते ही ऑटो-फ़ेच',
  resilienceStopQueueBtn: 'ऑटो-रीट्राई रोकें',
  resilienceQueueActiveTitle: 'पोर्टल ट्रैफ़िक कम होने की प्रतीक्षा',
  resilienceQueuePausedTitle: 'ऑटो-रीट्राई रुका हुआ है',
  resilienceQueueFailedTitle: 'ऑटो-रीट्राई सीमा पूरी हो गई',
  resilienceQueueNextIn: 'अगला प्रयास',
  resilienceQueueAttemptPrefix: 'प्रयास',
  resilienceQueueTryNow: 'अभी जांचें',
  resilienceQueuePause: 'रोकें',
  resilienceQueueResume: 'जारी रखें',
  resilienceQueueCancel: 'हटाएं',
  resilienceQueueRecoveredToast: 'पोर्टल फिर से चालू है — लाइव फ़ॉर्म लोड हो गया',
  resilienceQueueStartedToast: 'ट्रैफ़िक कम होते ही अपने आप फ़ेच करने के लिए कतार में जोड़ा गया',
  resilienceCircuitOpenNote: 'पोर्टल पर अभी अधिक ट्रैफ़िक है — त्रुटि से बचने के लिए अनुरोधों को थोड़ी देर रोका गया है।',
  resilienceMenuSnapshotNote: 'jamabandi.nic.in व्यस्त होने के कारण सेव मेनू लिंक दिखाए जा रहे हैं।',
  resilienceFallbackSettingTitle: 'सेव स्नैपशॉट फ़ॉलबैक',
  resilienceFallbackSettingSubtitle:
    'ट्रैफ़िक के कारण पोर्टल बंद होने पर आखिरी सेव फ़ॉर्म और मेनू लिंक दिखाएं',
  resilienceAutoQueueSettingTitle: 'अधिक ट्रैफ़िक पर ऑटो-रीट्राई',
  resilienceAutoQueueSettingSubtitle:
    'टाइमआउट या व्यस्त त्रुटि होने पर अपने आप सुरक्षित पृष्ठभूमि रीट्राई कतार शुरू करें',
  fetchModeOfficial: 'आधिकारिक वेब पोर्टल',
  fetchModeOfficialDesc: 'सीधे ब्राउज़र या वेब पोर्टल टैब में jamabandi.nic.in खोलें।',
  fetchModeAssisted: 'ब्राउज़र-सहायता आयात',
  fetchModeAssistedDesc: 'ब्राउज़र से डाउनलोड किया गया आधिकारिक रिकॉर्ड यहाँ सुरक्षित रूप से देखें।',
  fetchModeBackend: 'बैकएंड एकीकरण',
  fetchModeBackendDesc: 'सत्र व नेटवर्क डायग्नोस्टिक्स के साथ सर्वर-साइड स्मार्ट फ़ेच प्रयास करें।',
  statusConnectionLabel: 'कनेक्शन स्थिति',
  statusFetchModeLabel: 'सक्रिय फ़ेच मोड',
  statusBackendLabel: 'बैकएंड कनेक्टिविटी',
  statusPortalLabel: 'पोर्टल कनेक्टिविटी',
  statusSessionLabel: 'सत्र स्थिति',
  statusLastSuccessLabel: 'अंतिम सफल कनेक्शन',
  statusErrorExplanationLabel: 'जांच विवरण',
  statusOnline: 'ऑनलाइन',
  statusOffline: 'अनुपलब्ध',
  statusChecking: 'जांच जारी...',
  statusConnected: 'जुड़ा हुआ',
  statusDisconnected: 'डिस्कनेक्टेड',
  statusUnreachable: 'बैकएंड से अप्राप्य',
  statusNeverLabel: 'अभी तक नहीं',
  sessionStatusUninitialized: 'प्रारंभ नहीं हुआ',
  sessionStatusActive: 'सक्रिय कुकी',
  sessionStatusExpired: 'समाप्त',
  sessionStatusCaptcha: 'कैप्चा आवश्यक',
  sessionStatusReset: 'रीसेट किया गया',
  sessionCookieActiveLabel: 'सक्रिय पोर्टल कुकी मौजूद',
  sessionCookieNoneLabel: 'कोई सक्रिय पोर्टल कुकी नहीं',
  actionRetry: 'पुनः प्रयास करें',
  actionOpenOfficialPortal: 'आधिकारिक पोर्टल खोलें',
  actionRunDiagnostics: 'डायग्नोस्टिक्स चलाएं',
  actionImportRecord: 'डाउनलोड रिकॉर्ड आयात करें',
  diagRunningLabel: 'डायग्नोस्टिक्स चल रहे हैं...',
  diagReportTitle: 'बैकएंड नेटवर्क डायग्नोस्टिक्स रिपोर्ट',
  diagFailingStageLabel: 'विफल चरण',
  diagColStage: 'चरण',
  diagColResult: 'परिणाम',
  diagColTime: 'समय',
  diagColDetail: 'विवरण',
  diagPass: 'सफल',
  diagFail: 'विफल',
  diagStageDns: 'DNS',
  diagStageTcp: 'TCP :443',
  diagStageTls: 'TLS',
  diagStageHttps: 'HTTPS',
  diagStageRedirect: 'रीडायरेक्ट',
  diagStageContent: 'सामग्री',
  modeAInstructionsTitle: 'मोड A • आधिकारिक वेब पोर्टल',
  modeAInstructionsBody:
    'यदि बैकएंड सर्वर jamabandi.nic.in तक नहीं पहुंच पा रहा है, तो अपने सामान्य नेटवर्क पर ब्राउज़र में आधिकारिक पोर्टल खोलें और कैप्चा स्वयं पूरा करें।',
  modeBTitle: 'मोड B • ब्राउज़र-सहायता स्थानीय आयात',
  modeBBody:
    'आधिकारिक पोर्टल से डाउनलोड की गई फ़ाइल (.html, .htm, .csv, या .txt) यहाँ चुनें। पार्सिंग सुरक्षित रूप से स्थानीय रूप से होती है और कोई भी नकली डेटा नहीं बनाया जाता।',
  modeBChooseFileBtn: 'डाउनलोड की गई फ़ाइल चुनें',
  modeBSupportedFormats: 'समर्थित: .html, .htm, .csv, .txt (अधिकतम 2 MB, केवल स्थानीय)',
  modeBImportedLabel: 'आयातित दस्तावेज़',
  modeBClearImport: 'आयात हटाएं',
  modeBNoTablesWarning: 'कोई तालिका नहीं मिली — केवल निकाला गया टेक्स्ट पूर्वावलोकन दिखाया जा रहा है।',
  modeBPreviewTitle: 'निकाला गया टेक्स्ट पूर्वावलोकन',
  privacyCardTitle: 'गोपनीयता और डेटा सुरक्षा',
  privacyCardBody:
    'आपकी प्राथमिकताएं, प्लॉट प्रीसेट, गणना इतिहास और स्थानीय पूर्वावलोकन इसी डिवाइस पर रहते हैं। ऐप में कोई विज्ञापन, एनालिटिक्स या क्रैश-रिपोर्टिंग SDK शामिल नहीं है।',
  privacyLocalStorageNote: 'केवल स्थानीय: थीम, भाषा, प्रीसेट और उपकरण इतिहास।',
  privacyBackendNote: 'बैकएंड रिले: अलग-अलग सत्र कुकी के साथ केवल स्वीकृत HTTPS jamabandi.nic.in अनुरोध।',
  privacyNoAnalyticsNote: 'यह एंड-टू-एंड एन्क्रिप्टेड नहीं है — ब्राउज़र संग्रहण को प्रमाणित कानूनी संग्रह न मानें।',
  privacyClearHistoryHint: 'सत्र कुकी साफ़ करने के लिए सत्र रीसेट करें या उपकरण → इतिहास में सभी हटाएं।',
};

export function stringsFor(language: AppLanguage): AppStrings {
  return language === 'hi' ? HINDI_STRINGS : ENGLISH_STRINGS;
}
