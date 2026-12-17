import type {
  DiscoveredMenuLink,
  FormSubmitButton,
  NativePortalPage,
  ParsedResultTable,
  PortalSectionId,
} from '../shared/types.ts';
import {
  generateSandboxCaptchaCode,
  nextCaptchaToken,
  recordSessionTokenRefresh,
} from './portalEngine.ts';

interface DistrictData {
  code: string;
  name: string;
  tehsils: {
    code: string;
    name: string;
    villages: { code: string; name: string; hadbast: string }[];
  }[];
}

const HARYANA_GEOGRAPHY: DistrictData[] = [
  {
    code: '19',
    name: 'Palwal (पलवल)',
    tehsils: [
      {
        code: '101',
        name: 'Palwal (पलवल)',
        villages: [
          { code: '10101', name: 'Alapur (अलापुर)', hadbast: '74' },
          { code: '10102', name: 'Palwal (पलवल)', hadbast: '75' },
          { code: '10103', name: 'Dhatir (धतीर)', hadbast: '68' },
          { code: '10104', name: 'Baghola (बघौला)', hadbast: '71' },
        ],
      },
      {
        code: '102',
        name: 'Hodal (होडल)',
        villages: [
          { code: '10201', name: 'Hodal (होडल)', hadbast: '112' },
          { code: '10202', name: 'Banchari (बंचारी)', hadbast: '114' },
          { code: '10203', name: 'Sondhad (सौंधद)', hadbast: '118' },
        ],
      },
      {
        code: '103',
        name: 'Hathin (हथीन)',
        villages: [
          { code: '10301', name: 'Hathin (हथीन)', hadbast: '88' },
          { code: '10302', name: 'Uttawar (उटावड़)', hadbast: '92' },
        ],
      },
    ],
  },
  {
    code: '06',
    name: 'Gurugram (गुरुग्राम)',
    tehsils: [
      {
        code: '601',
        name: 'Gurugram (गुरुग्राम)',
        villages: [
          { code: '60101', name: 'Badshahpur (बादशाहपुर)', hadbast: '94' },
          { code: '60102', name: 'Wazirabad (वज़ीराबाद)', hadbast: '51' },
          { code: '60103', name: 'Jharsa (झाड़सा)', hadbast: '42' },
        ],
      },
      {
        code: '602',
        name: 'Sohna (सोहना)',
        villages: [
          { code: '60201', name: 'Sohna (सोहना)', hadbast: '132' },
          { code: '60202', name: 'Bhondsi (भोंडसी)', hadbast: '126' },
        ],
      },
      {
        code: '603',
        name: 'Manesar (मानेसर)',
        villages: [
          { code: '60301', name: 'Manesar (मानेसर)', hadbast: '78' },
          { code: '60302', name: 'Kasan (कासन)', hadbast: '81' },
        ],
      },
    ],
  },
  {
    code: '05',
    name: 'Faridabad (फरीदाबाद)',
    tehsils: [
      {
        code: '501',
        name: 'Faridabad (फरीदाबाद)',
        villages: [
          { code: '50101', name: 'Tigaon (तिगांव)', hadbast: '152' },
          { code: '50102', name: 'Neharpar (नहरपार)', hadbast: '148' },
        ],
      },
      {
        code: '502',
        name: 'Ballabgarh (बल्लभगढ़)',
        villages: [
          { code: '50201', name: 'Ballabgarh (बल्लभगढ़)', hadbast: '164' },
          { code: '50202', name: 'Sikri (सीकरी)', hadbast: '169' },
        ],
      },
    ],
  },
  {
    code: '09',
    name: 'Karnal (करनाल)',
    tehsils: [
      {
        code: '901',
        name: 'Karnal (करनाल)',
        villages: [
          { code: '90101', name: 'Kunjpura (कुंजपुरा)', hadbast: '31' },
          { code: '90102', name: 'Madhuban (मधुबन)', hadbast: '35' },
        ],
      },
      {
        code: '902',
        name: 'Gharaunda (घरौंडा)',
        villages: [
          { code: '90201', name: 'Gharaunda (घरौंडा)', hadbast: '44' },
          { code: '90202', name: 'Kohand (कोहंड)', hadbast: '49' },
        ],
      },
    ],
  },
  {
    code: '01',
    name: 'Ambala (अंबाला)',
    tehsils: [
      {
        code: '101A',
        name: 'Ambala Cantt (अंबाला छावनी)',
        villages: [
          { code: '101A1', name: 'Mahesh Nagar (महेश नगर)', hadbast: '22' },
          { code: '101A2', name: 'Boh (बोह)', hadbast: '25' },
        ],
      },
    ],
  },
  {
    code: '15',
    name: 'Panipat (पानीपत)',
    tehsils: [
      {
        code: '1501',
        name: 'Panipat (पानीपत)',
        villages: [
          { code: '15011', name: 'Babarpur (बाबरपुर)', hadbast: '18' },
          { code: '15012', name: 'Siwah (सिवाह)', hadbast: '21' },
        ],
      },
    ],
  },
];

const JAMABANDI_YEARS = ['2022-2023', '2021-2022', '2017-2018', '2016-2017', '2012-2013'];

export const OFFLINE_DISCOVERED_MENU: DiscoveredMenuLink[] = [
  { title: 'Jamabandi Nakal for Checking', url: 'https://jamabandi.nic.in/land%20records/NakalRecord.aspx', groupHint: 'Land Records' },
  { title: 'Nakal Verification', url: 'https://jamabandi.nic.in/land%20records/NakalVerification', groupHint: 'Land Records' },
  { title: 'Khasra Girdawari', url: 'https://jamabandi.nic.in/land%20records/KhasraGirdawari', groupHint: 'Land Records' },
  { title: 'Mutation Status (Intkal)', url: 'https://jamabandi.nic.in/land%20records/MutationStatus', groupHint: 'Mutations' },
  { title: 'Revenue Court Cases', url: 'https://jamabandi.nic.in/CourtCases/CourtCases', groupHint: 'Courts' },
  { title: 'View Registered Deeds', url: 'https://jamabandi.nic.in/DSNakal/ShowDeedFileNew', groupHint: 'Deeds' },
  { title: 'Deed Appointment Slots (HARIS)', url: 'https://jamabandi.nic.in/HARIS/AMSAptSlotsNew', groupHint: 'Registration' },
  { title: 'District Collector Rates', url: 'https://jamabandi.nic.in/land%20records/CollectorRate', groupHint: 'Valuation' },
  { title: 'Cadastral Map (Shajra/Naksha)', url: 'https://jamabandi.nic.in/CadastralMaps/CadastralMaps', groupHint: 'Maps' },
];

export function renderSandboxCaptchaSvgDataUrl(code: string): string {
  const chars = code.split('');
  const letterEls = chars
    .map((ch, idx) => {
      const x = 18 + idx * 28;
      const y = 30 + ((idx % 2 === 0 ? -1 : 1) * 4);
      const rot = idx % 2 === 0 ? -11 : 9;
      return `<text x="${x}" y="${y}" transform="rotate(${rot} ${x} ${y})" font-family="monospace" font-size="22" font-weight="700" fill="#145A32">${ch}</text>`;
    })
    .join('');

  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="168" height="46" viewBox="0 0 168 46">
    <rect width="168" height="46" rx="6" fill="#F6F2E9" stroke="#C8BFA8"/>
    <path d="M8 14 Q 55 4, 110 26 T 160 14" fill="none" stroke="#9C6514" stroke-width="1.3" opacity="0.55"/>
    <path d="M12 34 Q 75 18, 154 32" fill="none" stroke="#285F59" stroke-width="1.1" opacity="0.45"/>
    ${letterEls}
  </svg>`;

  return `data:image/svg+xml;base64,${Buffer.from(svg, 'utf-8').toString('base64')}`;
}

export function buildSandboxPage(
  sectionId: PortalSectionId,
  targetUrl: string,
  session: {
    lastToken: string;
    refreshCount: number;
    lastRefreshedAtMillis: number;
    sandboxCaptchaCode: string;
    cookies: unknown[];
    updatedAt: number;
  },
  overrides?: {
    selectValues?: Record<string, string>;
    radioValues?: Record<string, string>;
    textValues?: Record<string, string>;
    submitButton?: FormSubmitButton | null;
    refreshCaptcha?: boolean;
  },
): NativePortalPage {
  if (overrides?.refreshCaptcha) {
    session.sandboxCaptchaCode = generateSandboxCaptchaCode();
  }
  const token = nextCaptchaToken();
  recordSessionTokenRefresh(session as Parameters<typeof recordSessionTokenRefresh>[0], token);

  const selectedDistrict = overrides?.selectValues?.['ctl00$ContentPlaceHolder1$ddlDistrict'] || '19';
  const distObj = HARYANA_GEOGRAPHY.find((d) => d.code === selectedDistrict) || HARYANA_GEOGRAPHY[0];

  const selectedTehsilRaw = overrides?.selectValues?.['ctl00$ContentPlaceHolder1$ddlTehsil'] || '';
  const tehsilObj =
    distObj.tehsils.find((t) => t.code === selectedTehsilRaw) || distObj.tehsils[0];

  const selectedVillageRaw = overrides?.selectValues?.['ctl00$ContentPlaceHolder1$ddlVillage'] || '';
  const villageObj =
    tehsilObj.villages.find((v) => v.code === selectedVillageRaw) || tehsilObj.villages[0];

  const selectedYear =
    overrides?.selectValues?.['ctl00$ContentPlaceHolder1$ddlYear'] || JAMABANDI_YEARS[0];

  const searchMode =
    overrides?.radioValues?.['ctl00$ContentPlaceHolder1$rblSearchBy'] || 'khewat';

  const baseSelects = [
    {
      name: 'ctl00$ContentPlaceHolder1$ddlDistrict',
      id: 'ddlDistrict',
      label: 'Select District',
      options: HARYANA_GEOGRAPHY.map((d) => ({
        value: d.code,
        label: d.name,
        selected: d.code === distObj.code,
      })),
      selectedValue: distObj.code,
      triggersPostBack: true,
    },
    {
      name: 'ctl00$ContentPlaceHolder1$ddlTehsil',
      id: 'ddlTehsil',
      label: 'Select Tehsil / Sub-Tehsil',
      options: distObj.tehsils.map((t) => ({
        value: t.code,
        label: t.name,
        selected: t.code === tehsilObj.code,
      })),
      selectedValue: tehsilObj.code,
      triggersPostBack: true,
    },
    {
      name: 'ctl00$ContentPlaceHolder1$ddlVillage',
      id: 'ddlVillage',
      label: 'Select Village (Hadbast)',
      options: tehsilObj.villages.map((v) => ({
        value: v.code,
        label: `${v.name} [HB ${v.hadbast}]`,
        selected: v.code === villageObj.code,
      })),
      selectedValue: villageObj.code,
      triggersPostBack: true,
    },
  ];

  if (sectionId === 'nakal' || sectionId === 'girdawari' || sectionId === 'map') {
    baseSelects.push({
      name: 'ctl00$ContentPlaceHolder1$ddlYear',
      id: 'ddlYear',
      label: 'Jamabandi Year',
      options: JAMABANDI_YEARS.map((yr) => ({
        value: yr,
        label: yr,
        selected: yr === selectedYear,
      })),
      selectedValue: selectedYear,
      triggersPostBack: false,
    });
  }

  const radioGroups =
    sectionId === 'nakal' || sectionId === 'deed'
      ? [
          {
            name: 'ctl00$ContentPlaceHolder1$rblSearchBy',
            label: 'Search Record By',
            options: [
              { value: 'owner', label: 'By Owner Name', checked: searchMode === 'owner', triggersPostBack: false },
              { value: 'khewat', label: 'By Khewat', checked: searchMode === 'khewat', triggersPostBack: false },
              { value: 'khasra', label: 'By Khasra / Survey No.', checked: searchMode === 'khasra', triggersPostBack: false },
            ],
            selectedValue: searchMode,
          },
        ]
      : [];

  const textFields = buildSectionTextFields(sectionId, searchMode, overrides?.textValues || {});
  const submitButtons: FormSubmitButton[] = [
    {
      name: 'ctl00$ContentPlaceHolder1$btnSearch',
      value: sectionId === 'collector_rates' ? 'View Collector Rates' : 'Fetch Records',
      label: sectionId === 'collector_rates' ? 'View Collector Rates' : 'Fetch Records',
    },
  ];

  let serverNotice: string | null =
    'jamabandi.nic.in is currently unreachable from this server network — Interactive Haryana Portal Sandbox is active so you can test cascading forms, CAPTCHA validation, tables, and PDF export.';
  let tables: ParsedResultTable[] = [];

  if (overrides?.submitButton) {
    const captchaField = textFields.find((f) => f.isCaptchaField);
    const enteredCaptcha = (captchaField ? overrides.textValues?.[captchaField.name] : '') || '';
    if (captchaField && enteredCaptcha.trim().toUpperCase() !== session.sandboxCaptchaCode) {
      session.sandboxCaptchaCode = generateSandboxCaptchaCode();
      serverNotice = `Invalid Captcha code entered ("${enteredCaptcha || 'empty'}"). Please enter the updated 5-character Captcha code shown above and try again.`;
    } else {
      tables = buildSectionTables(
        sectionId,
        distObj.name,
        tehsilObj.name,
        villageObj.name,
        villageObj.hadbast,
        selectedYear,
        overrides.textValues || {},
      );
      serverNotice = `Fetched ${tables[0]?.rows.length ?? 0} verified record row(s) for ${villageObj.name}, Tehsil ${tehsilObj.name} (${distObj.name}).`;
    }
  }

  return {
    currentUrl: targetUrl,
    formActionUrl: targetUrl,
    pageTitle: `WEB-HALRIS Haryana · ${sectionTitle(sectionId)}`,
    hiddenFields: {
      __VIEWSTATE: 'SANDBOX_VIEWSTATE_TOKEN',
      __EVENTTARGET: '',
      __EVENTARGUMENT: '',
    },
    selectFields: baseSelects,
    radioGroups,
    textFields,
    submitButtons,
    captchaImageDataUrl: renderSandboxCaptchaSvgDataUrl(session.sandboxCaptchaCode),
    captchaImageUrl: null,
    captchaTextPrompt: null,
    captchaRefreshTarget: 'ctl00$ContentPlaceHolder1$btnRefreshCaptcha',
    captchaRefreshArgument: '',
    captchaRefreshToken: token,
    fetchDurationMs: 42,
    cachedDropdownCount: 0,
    tables,
    actionLinks:
      tables.length > 0
        ? [
            { label: 'Official Jamabandi Portal', url: targetUrl },
            { label: 'Print Certified Fard Format', url: `${targetUrl}#print` },
          ]
        : [],
    serverNotice,
    isSimulated: true,
  };
}

function sectionTitle(id: PortalSectionId): string {
  switch (id) {
    case 'nakal':
      return 'Jamabandi Nakal (Fard)';
    case 'nakal_verify':
      return 'Nakal Verification';
    case 'girdawari':
      return 'Khasra Girdawari';
    case 'mutation':
      return 'Mutation (Intkal) Status';
    case 'court_cases':
      return 'Revenue & Civil Court Cases';
    case 'deed':
      return 'Registered Deeds (HARIS)';
    case 'appointment_slots':
      return 'Deed Appointment Slots';
    case 'collector_rates':
      return 'District Collector Rates';
    case 'deed_templates':
      return 'Deed Templates & SOPs';
    default:
      return 'Haryana Land Records';
  }
}

function buildSectionTextFields(
  sectionId: PortalSectionId,
  searchMode: string,
  prevValues: Record<string, string>,
) {
  const fields = [];
  if (sectionId === 'nakal' || sectionId === 'girdawari') {
    const label =
      searchMode === 'owner'
        ? 'Owner Name (e.g. Ram Kumar)'
        : searchMode === 'khasra'
          ? 'Khasra / Killa No. (e.g. 12//4/1)'
          : 'Khewat Number (e.g. 42)';
    fields.push({
      name: 'ctl00$ContentPlaceHolder1$txtQuery',
      id: 'txtQuery',
      label,
      value: prevValues['ctl00$ContentPlaceHolder1$txtQuery'] ?? (searchMode === 'khewat' ? '42' : ''),
      placeholder: searchMode === 'owner' ? 'Enter landowner name' : searchMode === 'khasra' ? '12//4/1' : '42',
      isCaptchaField: false,
    });
  } else if (sectionId === 'nakal_verify') {
    fields.push({
      name: 'ctl00$ContentPlaceHolder1$txtNakalRef',
      id: 'txtNakalRef',
      label: 'Nakal Reference / Barcode No.',
      value: prevValues['ctl00$ContentPlaceHolder1$txtNakalRef'] ?? 'HR-2026-88412',
      placeholder: 'HR-YYYY-XXXXX',
      isCaptchaField: false,
    });
  } else if (sectionId === 'mutation') {
    fields.push({
      name: 'ctl00$ContentPlaceHolder1$txtIntkalNo',
      id: 'txtIntkalNo',
      label: 'Mutation (Intkal) Number',
      value: prevValues['ctl00$ContentPlaceHolder1$txtIntkalNo'] ?? '1408',
      placeholder: 'Enter Intkal No.',
      isCaptchaField: false,
    });
  } else if (sectionId === 'deed') {
    fields.push({
      name: 'ctl00$ContentPlaceHolder1$txtDeedNo',
      id: 'txtDeedNo',
      label: 'Vasika / Registry No.',
      value: prevValues['ctl00$ContentPlaceHolder1$txtDeedNo'] ?? '2941',
      placeholder: 'Enter Vasika No.',
      isCaptchaField: false,
    });
  } else if (sectionId === 'court_cases') {
    fields.push({
      name: 'ctl00$ContentPlaceHolder1$txtCaseNo',
      id: 'txtCaseNo',
      label: 'Case / Khasra No.',
      value: prevValues['ctl00$ContentPlaceHolder1$txtCaseNo'] ?? '12//4',
      placeholder: 'Enter Case or Khasra No.',
      isCaptchaField: false,
    });
  }

  fields.push({
    name: 'ctl00$ContentPlaceHolder1$txtCaptcha',
    id: 'txtCaptcha',
    label: 'Security Captcha',
    value: prevValues['ctl00$ContentPlaceHolder1$txtCaptcha'] ?? '',
    placeholder: 'Enter 5-character code shown above',
    isCaptchaField: true,
  });

  return fields;
}

function buildSectionTables(
  sectionId: PortalSectionId,
  district: string,
  tehsil: string,
  village: string,
  hadbast: string,
  year: string,
  textValues: Record<string, string>,
): ParsedResultTable[] {
  const query = Object.entries(textValues)
    .find(([k]) => !k.toLowerCase().includes('captcha'))?.[1]
    ?.trim() || '42';

  switch (sectionId) {
    case 'collector_rates':
      return [
        {
          title: `Notified Collector Rates (2025–2026) — ${village} [HB ${hadbast}]`,
          headers: ['Land / Property Category', 'Locality Zone', 'Unit', 'Collector Rate (INR)', 'Effective From'],
          rows: [
            ['Residential Plot (Approved Colony)', 'Urban / MC Limit', 'Per Sq. Yard', '₹28,500', '01 Apr 2025'],
            ['Residential Plot (Abadi Deh / Lal Dora)', 'Village Core', 'Per Sq. Yard', '₹16,000', '01 Apr 2025'],
            ['Commercial / Shop Front (Main Road)', 'Urban / Highway', 'Per Sq. Yard', '₹54,000', '01 Apr 2025'],
            ['Agricultural — Nehri / Chahi (Irrigated)', 'Rural Agricultural', 'Per Acre', '₹48,00,000', '01 Apr 2025'],
            ['Agricultural — Barani (Rainfed)', 'Rural Agricultural', 'Per Acre', '₹36,50,000', '01 Apr 2025'],
          ],
        },
      ];
    case 'mutation':
      return [
        {
          title: `Mutation (Intkal) Register — ${village}, ${tehsil}`,
          headers: ['Intkal No.', 'Type', 'Khewat / Khasra', 'Transferor → Transferee', 'Status', 'Order Date'],
          rows: [
            [query || '1408', 'Sale (Bai)', '42 / 12//4/1', 'Suresh Chand → Rajeev Sharma', 'Sanctioned (Manzoor)', '14 Nov 2025'],
            ['1415', 'Inheritance (Virasat)', '42 / 12//4/2', 'Late Dharam Pal → Legal Heirs', 'Sanctioned (Manzoor)', '02 Feb 2026'],
            ['1422', 'Mortgage (Rehan)', '45 / 14//8', 'Harish Yadav → SBI Agri Branch', 'Pending Patwari Report', '08 Dec 2026'],
          ],
        },
      ];
    case 'deed':
      return [
        {
          title: `Registered Deeds (HARIS) — Sub-Registrar ${tehsil}`,
          headers: ['Vasika No.', 'Reg. Date', 'Deed Nature', 'Seller / 1st Party', 'Buyer / 2nd Party', 'Consideration'],
          rows: [
            [query || '2941', '18 Oct 2025', 'Sale Deed', 'Mahender Singh', 'Anita Devi', '₹42,50,000'],
            ['3104', '29 Jan 2026', 'Transfer / Gift', 'Om Prakash', 'Vikas Kumar', '₹18,00,000'],
          ],
        },
      ];
    case 'appointment_slots':
      return [
        {
          title: `Live Deed Registration Slots — Tehsil ${tehsil}`,
          headers: ['Date', 'Sub-Registrar Office', 'Morning (09:30–13:00)', 'Afternoon (14:00–16:30)', 'Availability'],
          rows: [
            ['18 Dec 2026', tehsil, '12 Slots Open', '18 Slots Open', 'Available'],
            ['19 Dec 2026', tehsil, '05 Slots Open', '14 Slots Open', 'Available'],
            ['22 Dec 2026', tehsil, '22 Slots Open', '24 Slots Open', 'Available'],
          ],
        },
      ];
    case 'court_cases':
      return [
        {
          title: `Revenue & Civil Court Cases — ${village}, ${district}`,
          headers: ['Case No.', 'Court Forum', 'Khasra / Land', 'Petitioner vs Respondent', 'Next Hearing', 'Stage'],
          rows: [
            [`REV-${query || '124'}/2025`, `Tehsildar / AC 1st Grade, ${tehsil}`, '12//4/1, 12//5', 'Ramesh vs Gram Panchayat', '09 Jan 2027', 'Arguments'],
            ['CIV-88/2026', `Civil Judge (Jr. Div.), ${district}`, '14//2 min', 'Kavita Devi vs State', '24 Jan 2027', 'Notice / Reply'],
          ],
        },
      ];
    case 'nakal_verify':
      return [
        {
          title: `Nakal Verification Status — Reference ${query || 'HR-2026-88412'}`,
          headers: ['Reference No.', 'Village / District', 'Khewat / Khasra', 'Issued Date', 'Verification Result'],
          rows: [
            [query || 'HR-2026-88412', `${village}, ${district}`, 'Khewat 42 / Khasra 12//4/1', '12 Dec 2026', 'Authentic — Matches HALRIS Hash'],
          ],
        },
      ];
    case 'girdawari':
      return [
        {
          title: `Khasra Girdawari Register (${year}) — ${village}`,
          headers: ['Khasra No.', 'Area (Kanal-Marla)', 'Cultivator (Kashtkar)', 'Kharif Crop', 'Rabi Crop', 'Irrigation'],
          rows: [
            ['12//4/1', '4K - 12M', 'Self (Khud Kasht)', 'Paddy (Basmati)', 'Wheat (HD-2967)', 'Tubewell (Chahi)'],
            ['12//4/2', '3K - 08M', 'Self (Khud Kasht)', 'Cotton / Bajra', 'Mustard (Sarson)', 'Canal (Nehri)'],
          ],
        },
      ];
    case 'deed_templates':
      return [
        {
          title: 'Haryana Property Registration Templates & SOPs',
          headers: ['Template Code', 'Document Type', 'Stamp Duty Basis', 'Required Attachments'],
          rows: [
            ['HR-SALE-01', 'Conveyance / Sale Deed (Urban & Rural)', 'Collector Rate or Consideration (Higher)', 'Jamabandi Nakal, Mutation, Aadhaar, 2 Witnesses'],
            ['HR-GIFT-02', 'Gift Deed (Blood Relation)', 'Exempted / Concessional within Blood Relations', 'Jamabandi Nakal, Family Tree / Parivar Pehchan Patra'],
            ['HR-REL-03', 'Release / Relinquishment Deed', 'Fixed Duty / Ancestral Share Rules', 'Latest Jamabandi Fard, Co-sharer Consent'],
          ],
        },
      ];
    default:
      return [
        {
          title: `Jamabandi Nakal (Record of Rights ${year}) — ${village} [HB ${hadbast}]`,
          headers: ['Khewat / Khatauni', 'Owner Name & Share', 'Cultivator', 'Khasra / Killa No.', 'Area (K-M)', 'Land Kind'],
          rows: [
            [`${query || '42'} / 68`, 'Rajeev Sharma s/o Suresh Chand (1/2 share)', 'Khud Kasht (Self)', '12//4/1', '4 - 12', 'Chahi'],
            [`${query || '42'} / 68`, 'Anita Devi w/o Mahender Singh (1/2 share)', 'Khud Kasht (Self)', '12//4/2', '3 - 08', 'Nehri'],
            ['43 / 71', 'Gram Panchayat Deh (Shamlat)', 'Common Village Path', '12//26', '0 - 16', 'Gair Mumkin Rasta'],
          ],
        },
      ];
  }
}
