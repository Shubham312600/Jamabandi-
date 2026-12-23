import type { FormSelectField, SelectOption } from '../shared/types.ts';

export interface ParsedAspNetPostBack {
  triggersPostBack: boolean;
  postBackTarget: string;
  postBackArgument: string;
}

const DO_POST_BACK_REGEX =
  /__doPostBack\(\s*\\?['"]([^'"\\]*)\\?['"]\s*(?:,\s*\\?['"]([^'"\\]*)\\?['"])?\s*\)/i;

const WEBFORM_POSTBACK_REGEX =
  /WebForm_DoPostBackWithOptions\(\s*new\s+WebForm_PostBackOptions\(\s*\\?['"]([^'"\\]*)\\?['"]\s*(?:,\s*\\?['"]([^'"\\]*)\\?['"])?/i;

/**
 * Extracts ASP.NET postback target/argument from inline JS handlers including
 * __doPostBack, setTimeout('__doPostBack(\'...\',\'\')', 0), and WebForm_DoPostBackWithOptions.
 */
export function extractAspNetPostBack(snippet: string | null | undefined): ParsedAspNetPostBack {
  const raw = (snippet || '').trim();
  if (!raw) {
    return { triggersPostBack: false, postBackTarget: '', postBackArgument: '' };
  }

  const directMatch = DO_POST_BACK_REGEX.exec(raw);
  if (directMatch) {
    return {
      triggersPostBack: true,
      postBackTarget: directMatch[1] || '',
      postBackArgument: directMatch[2] || '',
    };
  }

  const webFormMatch = WEBFORM_POSTBACK_REGEX.exec(raw);
  if (webFormMatch) {
    return {
      triggersPostBack: true,
      postBackTarget: webFormMatch[1] || '',
      postBackArgument: webFormMatch[2] || '',
    };
  }

  const lower = raw.toLowerCase();
  if (lower.includes('__dopostback') || lower.includes('webform_dopostbackwithoptions')) {
    return { triggersPostBack: true, postBackTarget: '', postBackArgument: '' };
  }

  return { triggersPostBack: false, postBackTarget: '', postBackArgument: '' };
}

/**
 * Normalizes an HTML <option> value per the HTML standard:
 * if the value attribute is absent, the option's visible text is its submitted value.
 */
export function normalizeSelectOptionValue(
  rawValueAttr: string | undefined | null,
  label: string,
): string {
  if (rawValueAttr === undefined || rawValueAttr === null) {
    return label.trim();
  }
  return rawValueAttr;
}

/**
 * Identifies Khasra/Khatra/Murabba/Killa/Khewat/Khatauni cascading record selectors
 * across English, Hinglish, and Hindi portal labels or ASP.NET IDs.
 */
export function isKhasraOrRecordSelectField(
  field: Pick<FormSelectField, 'label' | 'id' | 'name'>,
): boolean {
  const hay = `${field.label} ${field.id} ${field.name}`.toLowerCase();
  return (
    hay.includes('khasra') ||
    hay.includes('khatra') ||
    hay.includes('khesra') ||
    hay.includes('murabba') ||
    hay.includes('mustatil') ||
    hay.includes('killa') ||
    hay.includes('survey') ||
    hay.includes('khewat') ||
    hay.includes('khatoni') ||
    hay.includes('khatauni') ||
    hay.includes('खसरा') ||
    hay.includes('मुरब्बा') ||
    hay.includes('मुस्ततील') ||
    hay.includes('खेवट') ||
    hay.includes('खतौनी')
  );
}

/**
 * Returns true if the dropdown holds at least one real selectable option beyond placeholders.
 */
export function hasSelectableDropdownOptions(options: SelectOption[]): boolean {
  if (options.length > 1) return true;
  if (options.length === 0) return false;
  const only = options[0];
  const val = (only.value || '').trim().toLowerCase();
  const label = (only.label || '').trim().toLowerCase();
  if (!val || val === '-1' || val === '0' || label.startsWith('select') || label.startsWith('--')) {
    return false;
  }
  return true;
}

/**
 * Builds the exact postback event target & argument for a select field change,
 * honoring parsed __doPostBack/WebForm_DoPostBackWithOptions targets before falling back to field name.
 */
export function resolveSelectPostBackEvent(
  field: Pick<FormSelectField, 'name' | 'postBackTarget' | 'postBackArgument'>,
): { eventTarget: string; eventArgument: string } {
  return {
    eventTarget: (field.postBackTarget || '').trim() || field.name,
    eventArgument: field.postBackArgument || '',
  };
}
