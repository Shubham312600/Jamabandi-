import type { AiToolDefinition } from '../shared/aiTypes.ts';
import { PORTAL_MODULES } from '../data/catalog.ts';

const VALID_MODULE_IDS = PORTAL_MODULES.map((m) => m.id);
const VALID_SCREEN_IDS = ['portal', 'lookup', 'ai', 'tools', 'settings'];
const VALID_LAND_UNITS = [
  'acre',
  'kanal',
  'marla',
  'sq_yd',
  'sq_ft',
  'sq_m',
  'hectare',
  'bigha',
];
const VALID_BIGHA_BASES = ['pucca_bigha', 'kacha_bigha', 'custom_bigha'];

/**
 * Finite allowlisted Jamabandi AI tool registry covering Sections 7 and 16.7.
 * Never exposes arbitrary SQL, shell, reflection, arbitrary URLs, or arbitrary JS.
 */
export const JAMABANDI_TOOL_REGISTRY: AiToolDefinition[] = [
  // ---- Tier 0: Read-only ----
  {
    name: 'get_app_state',
    title: 'Read App State',
    description: 'Read current screen, language, theme, active service module, and safe session status.',
    category: 'navigation',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: { type: 'object', properties: {} },
  },
  {
    name: 'get_service_capabilities',
    title: 'Check Service Capability',
    description: 'Return real capability status (live, browser-only, CAPTCHA-required, offline calculator) for an allowlisted Jamabandi service module.',
    category: 'portal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        moduleId: { type: 'string', enum: VALID_MODULE_IDS, description: 'Allowlisted Jamabandi catalog module ID.' },
      },
      required: ['moduleId'],
    },
  },
  {
    name: 'get_current_portal_form',
    title: 'Read Current Form',
    description: 'Read sanitized dropdown fields, available option labels, and current status of the open Smart Fetch form (never cookies or CAPTCHA answers).',
    category: 'portal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: { type: 'object', properties: {} },
  },
  {
    name: 'get_nakal_fetch_status',
    title: 'Check Nakal Fetch Status',
    description: 'Report honest current live/cached/CAPTCHA-required/unavailable status for Nakal retrieval.',
    category: 'nakal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: { type: 'object', properties: {} },
  },
  {
    name: 'get_vault_records',
    title: 'Search Vault Metadata',
    description: 'Search saved local Vault record metadata (title, village, Khewat, Khasra, type). Does not read document bytes.',
    category: 'vault',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        query: { type: 'string', description: 'Optional keyword to filter saved record metadata.' },
        includeTrashed: { type: 'boolean', description: 'Whether to include trashed items.' },
      },
    },
  },
  {
    name: 'calculate_land_area',
    title: 'Calculate Plot Area',
    description: 'Deterministically compute rectangular plot area from length and width into Haryana units.',
    category: 'calculator',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        length: { type: 'string', description: 'Plot length as a positive number.' },
        width: { type: 'string', description: 'Plot width as a positive number.' },
        linearUnit: { type: 'string', enum: ['m', 'ft', 'yd'], description: 'Linear unit for length and width.' },
        bighaBasis: { type: 'string', enum: VALID_BIGHA_BASES, description: 'Optional Bigha standard.' },
      },
      required: ['length', 'width', 'linearUnit'],
    },
  },
  {
    name: 'estimate_stamp_duty',
    title: 'Estimate Stamp Duty',
    description: 'Run deterministic Haryana reference Stamp Duty & registration fee estimate (clearly marked unverified reference slabs).',
    category: 'calculator',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        propertyValue: { type: 'string', description: 'Declared transaction value in INR (e.g. 5000000).' },
        areaSqYd: { type: 'string', description: 'Optional plot area in square yards.' },
        collectorRate: { type: 'string', description: 'Optional collector rate per square yard in INR.' },
        locality: { type: 'string', enum: ['urban', 'rural'] },
        category: { type: 'string', enum: ['male', 'joint', 'female'] },
        customDutyRate: { type: 'string', description: 'Optional custom stamp duty percentage override.' },
      },
      required: ['locality', 'category'],
    },
  },
  {
    name: 'convert_land_units',
    title: 'Convert Land Units',
    description: 'Deterministically convert an area value across Acre, Kanal, Marla, Sq Yard/Gaj, Sq Foot, Sq Metre, Hectare, and Bigha.',
    category: 'calculator',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        value: { type: 'string', description: 'Positive area value to convert.' },
        fromUnit: { type: 'string', enum: VALID_LAND_UNITS },
        bighaBasis: { type: 'string', enum: VALID_BIGHA_BASES },
      },
      required: ['value', 'fromUnit'],
    },
  },
  {
    name: 'calculate_recorded_share',
    title: 'Calculate Share Area',
    description: 'Deterministically compute the area corresponding to a recorded share fraction (e.g. 3/1581) from a verified total area.',
    category: 'nakal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        totalArea: { type: 'string', description: 'Verified total area value from the Nakal.' },
        areaUnit: { type: 'string', enum: VALID_LAND_UNITS },
        shareFraction: { type: 'string', description: 'Recorded fraction such as 1/2 or 3/1581.' },
        bighaBasis: { type: 'string', enum: VALID_BIGHA_BASES },
      },
      required: ['totalArea', 'areaUnit', 'shareFraction'],
    },
  },
  {
    name: 'calculate_nakal_area_totals',
    title: 'Sum Nakal Area Rows',
    description: 'Deterministically sum compatible area rows in a chosen target unit and flag skipped/unrecognized rows.',
    category: 'nakal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        rows: {
          type: 'array',
          description: 'List of area rows from the selected Nakal.',
          items: {
            type: 'object',
            properties: {
              value: { type: 'string' },
              unit: { type: 'string' },
              label: { type: 'string' },
            },
            required: ['value', 'unit'],
          },
        },
        targetUnit: { type: 'string', enum: VALID_LAND_UNITS },
      },
      required: ['rows'],
    },
  },
  {
    name: 'explain_current_screen',
    title: 'Explain Current Screen',
    description: 'Provide safe guidance explaining the screen currently open in Jamabandi.',
    category: 'guide',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: { type: 'object', properties: {} },
  },
  {
    name: 'get_guide_topic',
    title: 'Look Up Revenue Glossary',
    description: 'Look up Haryana land record glossary terms such as Khewat, Khatauni, Khasra, Mutation/Intkal, Girdawari, or Jamabandi.',
    category: 'guide',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        topic: { type: 'string', description: 'Term or topic to look up (e.g. khewat, khatauni, khasra, mutation, girdawari).' },
      },
      required: ['topic'],
    },
  },
  {
    name: 'get_ai_preferences',
    title: 'Read AI Preferences',
    description: 'Read safe AI assistant settings (active persona, opt-in memory count, language).',
    category: 'preferences',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: { type: 'object', properties: {} },
  },
  {
    name: 'analyze_girdawari',
    title: 'Explain Girdawari Entry',
    description: 'Explain recorded Girdawari/cultivation entries present in the currently selected document without inventing legal conclusions.',
    category: 'nakal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        entryText: { type: 'string', description: 'Exact cultivation/Girdawari text quoted from the document.' },
      },
      required: ['entryText'],
    },
  },
  {
    name: 'explain_mutation_entry',
    title: 'Explain Mutation Entry',
    description: 'Explain a quoted mutation/intkal remark in simple Hindi or English without claiming legal validity.',
    category: 'nakal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        entryText: { type: 'string', description: 'Exact mutation remark quoted from the document.' },
      },
      required: ['entryText'],
    },
  },
  {
    name: 'answer_nakal_question',
    title: 'Answer About Selected Nakal',
    description: 'Retrieve structured rows and metadata from the currently selected Nakal record to ground an answer.',
    category: 'nakal',
    riskTier: 0,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        question: { type: 'string', description: 'Specific factual question about the selected Nakal.' },
      },
      required: ['question'],
    },
  },

  // ---- Tier 1: Reversible UI actions ----
  {
    name: 'navigate_to_screen',
    title: 'Navigate App Screen',
    description: 'Switch the user to a known Jamabandi app screen.',
    category: 'navigation',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        screen: { type: 'string', enum: VALID_SCREEN_IDS },
      },
      required: ['screen'],
    },
  },
  {
    name: 'open_land_record_service',
    title: 'Open Portal Service',
    description: 'Open an allowlisted Haryana Jamabandi service module inside Smart Fetch or Web Portal.',
    category: 'navigation',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        moduleId: { type: 'string', enum: VALID_MODULE_IDS },
        destination: { type: 'string', enum: ['lookup', 'portal'], description: 'Prefer Smart Fetch (lookup) or Web Portal (portal).' },
      },
      required: ['moduleId'],
    },
  },
  {
    name: 'open_vault_record',
    title: 'Open Saved Record',
    description: 'Select and open a specific saved Vault record by ID.',
    category: 'vault',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        recordId: { type: 'string', description: 'Exact ID of an existing saved Vault record.' },
      },
      required: ['recordId'],
    },
  },
  {
    name: 'open_retrieved_nakal',
    title: 'Open Retrieved Nakal',
    description: 'Switch to the current Nakal result view if a live or cached result is loaded.',
    category: 'nakal',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: { type: 'object', properties: {} },
  },
  {
    name: 'prepare_portal_lookup',
    title: 'Prepare Lookup Form',
    description: 'Open the target module and summarize required search fields without submitting.',
    category: 'portal',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        moduleId: { type: 'string', enum: VALID_MODULE_IDS },
      },
      required: ['moduleId'],
    },
  },
  {
    name: 'prepare_nakal_search',
    title: 'Prepare Nakal Search',
    description: 'Validate and preview requested Nakal search criteria (district, tehsil, village, year, search key) without submitting.',
    category: 'nakal',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        district: { type: 'string' },
        tehsil: { type: 'string' },
        village: { type: 'string' },
        jamabandiYear: { type: 'string' },
        searchBy: { type: 'string', enum: ['owner', 'khewat', 'khatauni', 'khasra'] },
        searchValue: { type: 'string' },
      },
    },
  },
  {
    name: 'select_portal_option',
    title: 'Select Dropdown Option',
    description: 'Select an option that already exists in the currently loaded Smart Fetch dropdown field.',
    category: 'portal',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        fieldName: { type: 'string', description: 'Exact field name from get_current_portal_form.' },
        optionValue: { type: 'string', description: 'Exact option value present in that field.' },
      },
      required: ['fieldName', 'optionValue'],
    },
  },
  {
    name: 'request_captcha_from_user',
    title: 'Request User CAPTCHA',
    description: 'Hand control back to the user so they can read and enter the live portal CAPTCHA manually. Never attempts to bypass CAPTCHA.',
    category: 'portal',
    riskTier: 1,
    requiresConfirmation: false,
    requiresUserAction: true,
    parameters: {
      type: 'object',
      properties: {
        reason: { type: 'string', description: 'Short explanation asking the user to enter the official CAPTCHA.' },
      },
    },
  },
  {
    name: 'set_app_language',
    title: 'Change App Language',
    description: 'Switch app interface language between English (en) and Hindi (hi).',
    category: 'preferences',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        language: { type: 'string', enum: ['en', 'hi'] },
      },
      required: ['language'],
    },
  },
  {
    name: 'set_theme',
    title: 'Change App Theme',
    description: 'Switch app appearance theme between light and dark.',
    category: 'preferences',
    riskTier: 1,
    requiresConfirmation: false,
    parameters: {
      type: 'object',
      properties: {
        theme: { type: 'string', enum: ['light', 'dark'] },
      },
      required: ['theme'],
    },
  },

  // ---- Tier 2: Network / Data modifications (Confirm) ----
  {
    name: 'run_portal_diagnostics',
    title: 'Run Portal Diagnostics',
    description: 'Run backend DNS/TCP/TLS/HTTPS reachability diagnostics against an allowlisted module URL.',
    category: 'portal',
    riskTier: 2,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        moduleId: { type: 'string', enum: VALID_MODULE_IDS },
      },
      required: ['moduleId'],
    },
  },
  {
    name: 'refresh_portal_page',
    title: 'Refresh Portal Page',
    description: 'Reload the active Smart Fetch portal module from jamabandi.nic.in.',
    category: 'portal',
    riskTier: 2,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        moduleId: { type: 'string', enum: VALID_MODULE_IDS },
      },
    },
  },
  {
    name: 'save_current_result_to_vault',
    title: 'Save Result PDF to Vault',
    description: 'Export the currently loaded Smart Fetch result table as a PDF and save it to the local Vault/Downloads.',
    category: 'vault',
    riskTier: 2,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        title: { type: 'string', description: 'Optional friendly title for the saved PDF.' },
      },
    },
  },
  {
    name: 'update_vault_record',
    title: 'Update Vault Record',
    description: 'Rename, favorite, or add tags/folder metadata on an existing saved Vault record.',
    category: 'vault',
    riskTier: 2,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        recordId: { type: 'string' },
        newTitle: { type: 'string' },
        folder: { type: 'string' },
        toggleFavorite: { type: 'boolean' },
      },
      required: ['recordId'],
    },
  },
  {
    name: 'compare_jamabandi_records',
    title: 'Compare Two Records',
    description: 'Compare two user-selected saved Vault records and highlight differences with uncertainty warnings.',
    category: 'nakal',
    riskTier: 2,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        recordAId: { type: 'string' },
        recordBId: { type: 'string' },
      },
      required: ['recordAId', 'recordBId'],
    },
  },
  {
    name: 'update_ai_preferences',
    title: 'Update AI Preferences',
    description: 'Update assistant persona or opt-in memory preference.',
    category: 'preferences',
    riskTier: 2,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        persona: {
          type: 'string',
          enum: [
            'simple_citizen',
            'land_guide',
            'registry_assistant',
            'doc_explainer',
            'deep_analysis',
            'hinglish_bilingual',
          ],
        },
      },
    },
  },

  // ---- Tier 3: Sensitive / Destructive (Explicit Confirmation) ----
  {
    name: 'resync_portal_session',
    title: 'Reset & Resync Session',
    description: 'Clear the current isolated portal cookies/tokens and start a fresh session with jamabandi.nic.in.',
    category: 'portal',
    riskTier: 3,
    requiresConfirmation: true,
    requiresUserAction: true,
    parameters: { type: 'object', properties: {} },
  },
  {
    name: 'submit_portal_lookup',
    title: 'Submit Portal Lookup',
    description: 'Hand off the prepared lookup for final user confirmation and user-entered CAPTCHA submission.',
    category: 'portal',
    riskTier: 3,
    requiresConfirmation: true,
    requiresUserAction: true,
    parameters: {
      type: 'object',
      properties: {
        summary: { type: 'string', description: 'Exact criteria summary to show the user before submitting.' },
      },
    },
  },
  {
    name: 'fetch_jamabandi_nakal',
    title: 'Fetch Official Nakal',
    description: 'Prepare and open the official Jamabandi Nakal workflow for explicit user confirmation and CAPTCHA completion.',
    category: 'nakal',
    riskTier: 3,
    requiresConfirmation: true,
    requiresUserAction: true,
    parameters: {
      type: 'object',
      properties: {
        district: { type: 'string' },
        tehsil: { type: 'string' },
        village: { type: 'string' },
        jamabandiYear: { type: 'string' },
        searchKey: { type: 'string' },
      },
    },
  },
  {
    name: 'trash_vault_record',
    title: 'Move Record to Trash',
    description: 'Move a saved local Vault record to Trash (recoverable).',
    category: 'vault',
    riskTier: 3,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        recordId: { type: 'string' },
      },
      required: ['recordId'],
    },
  },
  {
    name: 'restore_vault_record',
    title: 'Restore Trashed Record',
    description: 'Restore a trashed record from Vault Trash back to active records.',
    category: 'vault',
    riskTier: 3,
    requiresConfirmation: true,
    parameters: {
      type: 'object',
      properties: {
        recordId: { type: 'string' },
      },
      required: ['recordId'],
    },
  },
];

const TOOL_MAP = new Map(JAMABANDI_TOOL_REGISTRY.map((t) => [t.name, t]));

export function getRegisteredTool(name: string): AiToolDefinition | undefined {
  return TOOL_MAP.get(name);
}

export function getGeminiFunctionDeclarations() {
  return JAMABANDI_TOOL_REGISTRY.map((tool) => ({
    type: 'function' as const,
    name: tool.name,
    description: tool.description,
    parameters: tool.parameters,
  }));
}

export function validateToolArguments(
  name: string,
  rawArgs: unknown,
): { ok: boolean; tool?: AiToolDefinition; args: Record<string, unknown>; error: string | null } {
  const tool = TOOL_MAP.get(name);
  if (!tool) {
    return {
      ok: false,
      args: {},
      error: `Tool "${name}" is not in the Jamabandi allowlist.`,
    };
  }
  const obj =
    rawArgs && typeof rawArgs === 'object' && !Array.isArray(rawArgs)
      ? (rawArgs as Record<string, unknown>)
      : {};
  const allowedProps = tool.parameters.properties ?? {};
  const sanitized: Record<string, unknown> = {};

  for (const key of tool.parameters.required ?? []) {
    if (obj[key] === undefined || obj[key] === null || obj[key] === '') {
      return {
        ok: false,
        tool,
        args: {},
        error: `Missing required argument "${key}" for ${tool.name}.`,
      };
    }
  }

  for (const [k, v] of Object.entries(obj)) {
    const schema = allowedProps[k];
    if (!schema) continue; // drop unknown fields strictly
    if (schema.type === 'string') {
      if (typeof v !== 'string') {
        return { ok: false, tool, args: {}, error: `Argument "${k}" must be a string.` };
      }
      if (v.length > 2000) {
        return { ok: false, tool, args: {}, error: `Argument "${k}" exceeds max length.` };
      }
      if (schema.enum && !schema.enum.includes(v)) {
        return {
          ok: false,
          tool,
          args: {},
          error: `Argument "${k}" must be one of: ${schema.enum.join(', ')}.`,
        };
      }
      sanitized[k] = v;
    } else if (schema.type === 'boolean') {
      if (typeof v !== 'boolean') {
        return { ok: false, tool, args: {}, error: `Argument "${k}" must be boolean.` };
      }
      sanitized[k] = v;
    } else if (schema.type === 'number' || schema.type === 'integer') {
      if (typeof v !== 'number' || !Number.isFinite(v)) {
        return { ok: false, tool, args: {}, error: `Argument "${k}" must be a finite number.` };
      }
      sanitized[k] = schema.type === 'integer' ? Math.round(v) : v;
    } else if (schema.type === 'array') {
      if (!Array.isArray(v)) {
        return { ok: false, tool, args: {}, error: `Argument "${k}" must be an array.` };
      }
      sanitized[k] = v.slice(0, 100);
    }
  }

  return { ok: true, tool, args: sanitized, error: null };
}
