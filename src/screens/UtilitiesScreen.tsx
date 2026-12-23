import { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Calculator,
  Download,
  History,
  Plus,
  Ruler,
  Scale,
  Trash2,
} from 'lucide-react';
import type { AppLanguage } from '../shared/types.ts';
import {
  type BighaBasis,
  type BuyerCategory,
  calculatePlotShapesTotal,
  convertLandArea,
  estimateStampDutyDetailed,
  formatCalculationExportText,
  formatInr,
  HARYANA_STAMP_DUTY_RATE_SCHEDULE,
  LAND_UNIT_LABELS,
  type LandUnit,
  type LinearUnit,
  loadCalculationHistory,
  type LocalityType,
  type PlotMeasurementShape,
  saveCalculationHistory,
  type UtilityHistoryEntry,
} from '../utils/calculator.ts';

interface UtilitiesScreenProps {
  language: AppLanguage;
}

type UtilityTab = 'stamp' | 'convert' | 'measure' | 'history';

function createHistoryEntry(
  entry: Omit<UtilityHistoryEntry, 'id' | 'createdAtIso'>,
): UtilityHistoryEntry {
  return {
    ...entry,
    id: `calc_${Date.now()}`,
    createdAtIso: new Date().toISOString(),
  };
}

const ALL_UNITS: LandUnit[] = ['acre', 'kanal', 'marla', 'sq_yd', 'sq_ft', 'sq_m', 'hectare', 'bigha'];

const UNIT_LABELS_HI: Record<LandUnit, string> = {
  acre: 'एकड़ (Acre)',
  kanal: 'कनाल (Kanal)',
  marla: 'मरला (Marla)',
  sq_yd: 'वर्ग गज (Sq Yd)',
  sq_ft: 'वर्ग फुट (Sq Ft)',
  sq_m: 'वर्ग मीटर (Sq M)',
  hectare: 'हेक्टेयर (Hectare)',
  bigha: 'बीघा (Bigha)',
};

function localizeStampMessage(msg: string, isHi: boolean): string {
  if (!isHi) return msg;
  if (msg === 'Enter a declared property value OR both area and collector rate.') {
    return 'घोषित संपत्ति मूल्य दर्ज करें, या क्षेत्रफल और कलेक्टर रेट दोनों भरें।';
  }
  if (msg === 'Fix highlighted input errors to compute the estimate.') {
    return 'अनुमान देखने के लिए हाइलाइट की गई इनपुट त्रुटियां ठीक करें।';
  }
  if (msg === 'Enter collector rate to compute area-based value.') {
    return 'क्षेत्रफल-आधारित मूल्य की गणना के लिए कलेक्टर रेट दर्ज करें।';
  }
  if (msg === 'Enter area to compute area-based value.') {
    return 'क्षेत्रफल-आधारित मूल्य की गणना के लिए क्षेत्रफल दर्ज करें।';
  }
  if (msg === 'Area × Collector rate exceeds maximum supported value.') {
    return 'क्षेत्रफल × कलेक्टर रेट समर्थित अधिकतम सीमा से अधिक है।';
  }
  if (msg.includes('must be a valid positive number') || msg.includes('must be a valid number')) {
    return 'कृपया एक मान्य धनात्मक संख्या दर्ज करें।';
  }
  if (msg.includes('cannot be negative')) {
    return 'मान ऋणात्मक नहीं हो सकता।';
  }
  if (msg.includes('exceeds maximum')) {
    return 'दर्ज मान अधिकतम अनुमत सीमा से अधिक है।';
  }
  return msg;
}

export function UtilitiesScreen({ language }: UtilitiesScreenProps) {
  const isHi = language === 'hi';
  const [subTab, setSubTab] = useState<UtilityTab>('stamp');
  const [history, setHistory] = useState<UtilityHistoryEntry[]>(() => loadCalculationHistory());
  const [confirmClearAll, setConfirmClearAll] = useState(false);
  const [toast, setToast] = useState<string | null>(null);
  const [historyPulse, setHistoryPulse] = useState(0);
  const toastTimerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (toastTimerRef.current !== null) {
        window.clearTimeout(toastTimerRef.current);
      }
    };
  }, []);

  // Stamp Duty state
  const [propertyValueInput, setPropertyValueInput] = useState('');
  const [areaInput, setAreaInput] = useState('');
  const [collectorRateInput, setCollectorRateInput] = useState('');
  const [customDutyRateInput, setCustomDutyRateInput] = useState('');
  const [extraFeesInput, setExtraFeesInput] = useState('');
  const [locality, setLocality] = useState<LocalityType>('urban');
  const [category, setCategory] = useState<BuyerCategory>('male');

  // Converter state
  const [convertInput, setConvertInput] = useState('1');
  const [fromUnit, setFromUnit] = useState<LandUnit>('kanal');
  const [bighaBasis, setBighaBasis] = useState<BighaBasis>('pucca_bigha');
  const [customBighaSqYdInput, setCustomBighaSqYdInput] = useState('3025');

  // Rough measurement state
  const [shapes, setShapes] = useState<PlotMeasurementShape[]>([
    {
      id: 'shape_1',
      label: 'Plot A',
      operation: 'add',
      mode: 'dimensions',
      lengthInput: '',
      widthInput: '',
      linearUnit: 'ft',
      areaInput: '',
      areaUnit: 'sq_yd',
    },
  ]);

  const unitLabel = (u: LandUnit) => (isHi ? UNIT_LABELS_HI[u] : LAND_UNIT_LABELS[u]);

  const localityLabel = (loc: LocalityType) =>
    loc === 'urban' ? (isHi ? 'शहरी' : 'Urban') : isHi ? 'ग्रामीण' : 'Rural';

  const categoryLabel = (cat: BuyerCategory) => {
    if (cat === 'male') return isHi ? 'पुरुष' : 'Male';
    if (cat === 'joint') return isHi ? 'संयुक्त' : 'Joint';
    return isHi ? 'महिला' : 'Female';
  };

  const stampEstimate = useMemo(
    () =>
      estimateStampDutyDetailed({
        propertyValueInput,
        areaInput,
        collectorRateInput,
        locality,
        category,
        customDutyRateInput,
        extraFeesInput,
      }),
    [propertyValueInput, areaInput, collectorRateInput, locality, category, customDutyRateInput, extraFeesInput],
  );

  const conversion = useMemo(
    () =>
      convertLandArea(convertInput, fromUnit, {
        bighaBasis,
        customBighaSqYdInput,
      }),
    [convertInput, fromUnit, bighaBasis, customBighaSqYdInput],
  );

  const customBighaNumeric = Number.parseFloat(customBighaSqYdInput.replace(/,/g, '')) || 3025;
  const measurement = useMemo(
    () => calculatePlotShapesTotal(shapes, bighaBasis, customBighaNumeric),
    [shapes, bighaBasis, customBighaNumeric],
  );

  const showNotice = (msg: string) => {
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    setToast(msg);
    toastTimerRef.current = window.setTimeout(() => {
      setToast(null);
      toastTimerRef.current = null;
    }, 2600);
  };

  const hasAnyMeasureInput = shapes.some(
    (s) => s.lengthInput.trim().length > 0 || s.widthInput.trim().length > 0 || s.areaInput.trim().length > 0,
  );

  const shapeDisplayLabel = (shape: PlotMeasurementShape, idx: number): string => {
    if (idx === 0 && shape.id === 'shape_1') {
      return isHi ? 'भूखंड A' : 'Plot A';
    }
    if (isHi && shape.label.startsWith('Plot ')) {
      return `भूखंड ${shape.label.slice(5)}`;
    }
    if (!isHi && shape.label.startsWith('भूखंड ')) {
      return `Plot ${shape.label.slice(6)}`;
    }
    return shape.label;
  };

  const pushHistory = (entry: Omit<UtilityHistoryEntry, 'id' | 'createdAtIso'>) => {
    const next: UtilityHistoryEntry[] = [createHistoryEntry(entry), ...history].slice(0, 50);
    setHistory(next);
    saveCalculationHistory(next);
    setHistoryPulse((p) => p + 1);
    showNotice(isHi ? 'इतिहास में सहेजा गया।' : 'Saved to calculation history.');
  };

  const exportTextFile = (entry: UtilityHistoryEntry) => {
    try {
      const content = formatCalculationExportText(entry);
      const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${entry.kind}_${entry.id}.txt`;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
    } catch {
      showNotice(isHi ? 'फ़ाइल निर्यात विफल रहा।' : 'Unable to export file.');
    }
  };

  return (
    <div className="mx-auto max-w-4xl space-y-5 px-4 py-6 pb-24 md:pb-10">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold tracking-tight text-[var(--color-primary)]">
            {isHi ? 'भूमि और संपत्ति उपकरण' : 'Land & Property Utilities'}
          </h1>
          <p className="mt-0.5 text-xs text-[var(--color-on-surface-variant)]">
            {isHi
              ? 'केवल ऑफ़लाइन अनुमान — आधिकारिक मूल्यांकन, सर्वेक्षण या कानूनी सलाह नहीं।'
              : 'Offline estimates only — not an official valuation, legal survey, or tax demand.'}
          </p>
        </div>
        {toast && (
          <span
            role="status"
            className="rounded-lg border border-[var(--color-primary)]/30 bg-[var(--color-primary-container)] px-3 py-1.5 text-xs font-semibold text-[var(--color-on-primary-container)]"
          >
            {toast}
          </span>
        )}
      </div>

      {/* Sub-navigation */}
      <div
        role="tablist"
        aria-label={isHi ? 'उपकरण अनुभाग' : 'Utility sections'}
        className="flex flex-wrap gap-2"
      >
        {(
          [
            { id: 'stamp', label: isHi ? 'स्टाम्प शुल्क' : 'Stamp Duty', icon: Calculator },
            { id: 'convert', label: isHi ? 'इकाई रूपांतरण' : 'Land Converter', icon: Scale },
            { id: 'measure', label: isHi ? 'कच्ची माप' : 'Rough Area', icon: Ruler },
            { id: 'history', label: isHi ? `इतिहास (${history.length})` : `History (${history.length})`, icon: History },
          ] as const
        ).map((item) => {
          const Icon = item.icon;
          const active = subTab === item.id;
          return (
            <button
              key={`${item.id}-${item.id === 'history' ? historyPulse : 0}`}
              type="button"
              role="tab"
              aria-selected={active}
              data-testid={`utilities-tab-${item.id}`}
              onClick={() => {
                setConfirmClearAll(false);
                setSubTab(item.id);
              }}
              className={`btn-press inline-flex items-center gap-1.5 whitespace-nowrap rounded-lg border px-3.5 py-2 text-xs font-semibold transition-colors ${
                active
                  ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                  : 'border-[var(--color-outline)] bg-[var(--color-surface)] text-[var(--color-on-surface)] hover:border-[var(--color-primary)]'
              } ${item.id === 'history' && historyPulse > 0 ? 'animate-badge-bounce' : ''}`}
            >
              <Icon className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              <span>{item.label}</span>
            </button>
          );
        })}
      </div>

      {subTab === 'stamp' && (
        <div className="animate-card-enter space-y-4">
          <div
            role="note"
            className="flex items-start gap-2.5 rounded-xl border border-[var(--color-secondary)]/35 bg-[var(--color-secondary-container)]/55 p-3.5 text-xs text-[var(--color-on-secondary-container)]"
          >
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-secondary)]" aria-hidden="true" />
            <div className="space-y-0.5">
              <p className="font-semibold">
                {stampEstimate.verificationStatus === 'user_override'
                  ? isHi
                    ? 'उपयोगकर्ता द्वारा कस्टम दर सक्रिय है'
                    : 'User Custom Rate Override Active'
                  : isHi
                    ? 'असत्यापित ऐतिहासिक संदर्भ स्लैब (लाइव प्राप्त नहीं)'
                    : 'Unverified Historical Reference Slabs (Not Live-Fetched)'}
              </p>
              <p className="leading-relaxed opacity-90">
                {isHi
                  ? 'घोषित सौदा मूल्य और (क्षेत्रफल × कलेक्टर रेट) में से अधिकतम मूल्य को मानक आधार मानता है; सब-रजिस्ट्रार से वर्तमान दर सत्यापित करें।'
                  : HARYANA_STAMP_DUTY_RATE_SCHEDULE.comparisonRuleNote}
              </p>
            </div>
          </div>

          <section className="space-y-4 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5">
            <div className="grid gap-3.5 sm:grid-cols-2">
              <label className="space-y-1 text-xs font-semibold text-[var(--color-on-surface)]">
                <span>{isHi ? 'घोषित संपत्ति मूल्य (₹)' : 'Declared Property Value (₹)'}</span>
                <input
                  type="text"
                  inputMode="decimal"
                  data-testid="stamp-declared-value-input"
                  value={propertyValueInput}
                  onChange={(e) => setPropertyValueInput(e.target.value)}
                  placeholder={isHi ? 'जैसे 25,00,000' : 'e.g. 25,00,000'}
                  className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
                />
                {stampEstimate.fieldErrors.propertyValue &&
                  (propertyValueInput.trim() ||
                    areaInput.trim() ||
                    collectorRateInput.trim() ||
                    customDutyRateInput.trim() ||
                    extraFeesInput.trim()) && (
                  <p className="text-[11px] font-medium text-[var(--color-error)]">
                    {localizeStampMessage(stampEstimate.fieldErrors.propertyValue, isHi)}
                  </p>
                )}
              </label>

              <label className="space-y-1 text-xs font-semibold text-[var(--color-on-surface)]">
                <span>{isHi ? 'कस्टम शुल्क दर % (वैकल्पिक)' : 'Custom Duty Rate % (optional override)'}</span>
                <input
                  type="text"
                  inputMode="decimal"
                  value={customDutyRateInput}
                  onChange={(e) => setCustomDutyRateInput(e.target.value)}
                  placeholder={isHi ? 'संदर्भ स्लैब के लिए खाली छोड़ें' : 'Leave blank for reference slab'}
                  className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
                />
                {stampEstimate.fieldErrors.customDutyRate && (
                  <p className="text-[11px] font-medium text-[var(--color-error)]">
                    {localizeStampMessage(stampEstimate.fieldErrors.customDutyRate, isHi)}
                  </p>
                )}
              </label>

              <label className="space-y-1 text-xs font-semibold text-[var(--color-on-surface)]">
                <span>{isHi ? 'क्षेत्रफल (वर्ग गज)' : 'Area (Sq Yard / Gaj)'}</span>
                <input
                  type="text"
                  inputMode="decimal"
                  value={areaInput}
                  onChange={(e) => setAreaInput(e.target.value)}
                  placeholder={isHi ? 'जैसे 100' : 'e.g. 100'}
                  className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
                />
                {stampEstimate.fieldErrors.area && (
                  <p className="text-[11px] font-medium text-[var(--color-error)]">
                    {localizeStampMessage(stampEstimate.fieldErrors.area, isHi)}
                  </p>
                )}
              </label>

              <label className="space-y-1 text-xs font-semibold text-[var(--color-on-surface)]">
                <span>{isHi ? 'कलेक्टर रेट (₹ / वर्ग गज)' : 'Collector Rate (₹ / Sq Yard)'}</span>
                <input
                  type="text"
                  inputMode="decimal"
                  value={collectorRateInput}
                  onChange={(e) => setCollectorRateInput(e.target.value)}
                  placeholder={isHi ? 'जैसे 15,000' : 'e.g. 15,000'}
                  className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
                />
                {stampEstimate.fieldErrors.collectorRate && (
                  <p className="text-[11px] font-medium text-[var(--color-error)]">
                    {localizeStampMessage(stampEstimate.fieldErrors.collectorRate, isHi)}
                  </p>
                )}
              </label>

              <label className="space-y-1 text-xs font-semibold text-[var(--color-on-surface)] sm:col-span-2">
                <span>
                  {isHi
                    ? 'अन्य शुल्क (₹, उपयोगकर्ता द्वारा दर्ज — कानूनी/डीड/इंतकाल)'
                    : 'Other Fees (₹, user-entered — legal/deed/mutation)'}
                </span>
                <input
                  type="text"
                  inputMode="decimal"
                  value={extraFeesInput}
                  onChange={(e) => setExtraFeesInput(e.target.value)}
                  placeholder={isHi ? 'वैकल्पिक (खाली होने पर 0)' : 'Optional (0 if omitted)'}
                  className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
                />
                {stampEstimate.fieldErrors.extraFees && (
                  <p className="text-[11px] font-medium text-[var(--color-error)]">
                    {localizeStampMessage(stampEstimate.fieldErrors.extraFees, isHi)}
                  </p>
                )}
              </label>
            </div>

            <div className="flex flex-wrap gap-5 pt-1">
              <div className="space-y-1.5">
                <p className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
                  {isHi ? 'क्षेत्र' : 'Locality'}
                </p>
                <div
                  role="group"
                  aria-label={isHi ? 'क्षेत्र' : 'Locality'}
                  className="inline-flex rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] p-0.5"
                >
                  {(['urban', 'rural'] as LocalityType[]).map((loc) => (
                    <button
                      key={loc}
                      type="button"
                      aria-pressed={locality === loc}
                      onClick={() => setLocality(loc)}
                      className={`whitespace-nowrap rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
                        locality === loc
                          ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                          : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
                      }`}
                    >
                      {localityLabel(loc)}
                    </button>
                  ))}
                </div>
              </div>

              <div className="space-y-1.5">
                <p className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
                  {isHi ? 'खरीदार श्रेणी' : 'Buyer Category'}
                </p>
                <div
                  role="group"
                  aria-label={isHi ? 'खरीदार श्रेणी' : 'Buyer Category'}
                  className="inline-flex rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] p-0.5"
                >
                  {(['male', 'joint', 'female'] as BuyerCategory[]).map((cat) => (
                    <button
                      key={cat}
                      type="button"
                      aria-pressed={category === cat}
                      onClick={() => setCategory(cat)}
                      className={`whitespace-nowrap rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
                        category === cat
                          ? 'bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                          : 'text-[var(--color-on-surface-variant)] hover:text-[var(--color-on-surface)]'
                      }`}
                    >
                      {categoryLabel(cat)}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </section>

          <section className="space-y-2.5 rounded-xl border border-[var(--color-primary)]/35 bg-[var(--color-primary-container)]/40 p-5">
            <div className="flex justify-between text-sm">
              <span className="text-[var(--color-on-surface-variant)]">
                {isHi ? 'आकलित आधार मूल्य' : 'Assessed Basis Value'}
              </span>
              <span className="font-semibold tabular-nums text-[var(--color-on-surface)]">
                {formatInr(stampEstimate.assessedBasisValue)}
              </span>
            </div>
            <div className="flex justify-between text-sm">
              <span className="text-[var(--color-on-surface-variant)]">
                {isHi
                  ? `स्टाम्प शुल्क (${stampEstimate.dutyRatePercent}%)`
                  : `Stamp Duty (${stampEstimate.dutyRatePercent}%)`}
              </span>
              <span className="font-semibold tabular-nums text-[var(--color-on-surface)]">
                {formatInr(stampEstimate.stampDuty)}
              </span>
            </div>
            <div className="flex justify-between text-sm">
              <span className="text-[var(--color-on-surface-variant)]">
                {isHi ? 'पंजीकरण शुल्क (स्लैब)' : 'Registration Fee (slab)'}
              </span>
              <span className="font-semibold tabular-nums text-[var(--color-on-surface)]">
                {formatInr(stampEstimate.registrationFee)}
              </span>
            </div>
            {stampEstimate.extraFees > 0 && (
              <div className="flex justify-between text-sm">
                <span className="text-[var(--color-on-surface-variant)]">
                  {isHi ? 'अन्य दर्ज शुल्क' : 'User-Entered Extra Fees'}
                </span>
                <span className="font-semibold tabular-nums text-[var(--color-on-surface)]">
                  {formatInr(stampEstimate.extraFees)}
                </span>
              </div>
            )}
            <div className="flex items-center justify-between border-t border-[var(--color-outline)] pt-2.5">
              <span className="text-sm font-bold text-[var(--color-on-surface)]">
                {isHi ? 'कुल अनुमानित लागत' : 'Total Estimated Cost'}
              </span>
              <span className="text-xl font-bold tabular-nums text-[var(--color-primary)]">
                {formatInr(stampEstimate.totalEstimatedCost)}
              </span>
            </div>
            <p className="text-[11px] leading-relaxed text-[var(--color-on-surface-variant)]">
              {!propertyValueInput.trim() &&
              !areaInput.trim() &&
              !collectorRateInput.trim() &&
              !customDutyRateInput.trim() &&
              !extraFeesInput.trim()
                ? isHi
                  ? 'अनुमान देखने के लिए संपत्ति मूल्य या (क्षेत्रफल × कलेक्टर रेट) दर्ज करें।'
                  : 'Enter a declared property value or both area and collector rate to see the estimate.'
                : localizeStampMessage(stampEstimate.formulaExplanation, isHi)}
            </p>
            <p className="text-[11px] leading-relaxed text-[var(--color-on-surface-variant)]">
              <strong>{isHi ? 'स्रोत:' : 'Source:'}</strong>{' '}
              {isHi
                ? 'ऐतिहासिक संदर्भ स्लैब — भुगतान से पहले jamabandi.nic.in या स्थानीय सब-रजिस्ट्रार से वर्तमान दर सत्यापित करें।'
                : stampEstimate.rateSource}
            </p>
            <p className="text-[11px] font-medium text-[var(--color-error)]">
              {isHi
                ? 'केवल ऑफ़लाइन अनुमान — आधिकारिक मूल्यांकन, मांग नोटिस या कानूनी सलाह नहीं।'
                : stampEstimate.disclaimer}
            </p>
            {stampEstimate.valid && (
              <div className="flex flex-wrap gap-2 pt-1.5">
                <button
                  type="button"
                  onClick={() =>
                    pushHistory({
                      kind: 'stamp_duty',
                      title: isHi
                        ? `स्टाम्प शुल्क अनुमान (${formatInr(stampEstimate.assessedBasisValue)})`
                        : `Stamp Duty Estimate (${formatInr(stampEstimate.assessedBasisValue)})`,
                      summary: `${isHi ? 'कुल' : 'Total'}: ${formatInr(stampEstimate.totalEstimatedCost)} | ${stampEstimate.formulaExplanation}`,
                      inputsSnapshot: {
                        DeclaredValue: propertyValueInput || 'blank',
                        AreaSqYd: areaInput || 'blank',
                        CollectorRate: collectorRateInput || 'blank',
                        Locality: locality,
                        Category: category,
                        DutyRatePercent: String(stampEstimate.dutyRatePercent),
                        Verification: stampEstimate.verificationStatus,
                      },
                    })
                  }
                  className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-primary)] transition-opacity hover:opacity-95"
                >
                  {isHi ? 'इतिहास में सहेजें' : 'Save to History'}
                </button>
              </div>
            )}
          </section>
        </div>
      )}

      {subTab === 'convert' && (
        <section className="space-y-4 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5">
          <div className="grid gap-3.5 sm:grid-cols-2">
            <label className="space-y-1 text-xs font-semibold text-[var(--color-on-surface)]">
              <span>{isHi ? 'क्षेत्रफल मान' : 'Area Value'}</span>
              <input
                type="text"
                inputMode="decimal"
                value={convertInput}
                onChange={(e) => setConvertInput(e.target.value)}
                placeholder={isHi ? 'जैसे 2.5' : 'e.g. 2.5'}
                className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
              />
            </label>
            <label className="space-y-1 text-xs font-semibold text-[var(--color-on-surface)]">
              <span>{isHi ? 'स्रोत इकाई' : 'From Unit'}</span>
              <select
                value={fromUnit}
                onChange={(e) => setFromUnit(e.target.value as LandUnit)}
                className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm text-[var(--color-on-surface)]"
              >
                {ALL_UNITS.map((u) => (
                  <option key={u} value={u}>
                    {unitLabel(u)}
                  </option>
                ))}
              </select>
            </label>
          </div>

          <div className="space-y-1.5">
            <p className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
              {isHi
                ? 'बीघा आधार (स्पष्ट चुनें — सर्वव्यापी नहीं)'
                : 'Bigha Basis (explicit — never universal)'}
            </p>
            <div
              role="group"
              aria-label={isHi ? 'बीघा आधार' : 'Bigha Basis'}
              className="flex flex-wrap gap-2"
            >
              {(
                [
                  {
                    id: 'pucca_bigha',
                    label: isHi ? 'पक्का बीघा (3,025 वर्ग गज)' : 'Pucca Bigha (3,025 sq yd)',
                  },
                  {
                    id: 'kacha_bigha',
                    label: isHi ? 'कच्चा बीघा (1,008.33 वर्ग गज)' : 'Kacha Bigha (1,008.33 sq yd)',
                  },
                  {
                    id: 'custom_bigha',
                    label: isHi ? 'कस्टम बीघा' : 'Custom Bigha',
                  },
                ] as const
              ).map((b) => (
                <button
                  key={b.id}
                  type="button"
                  aria-pressed={bighaBasis === b.id}
                  onClick={() => setBighaBasis(b.id)}
                  className={`whitespace-nowrap rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                    bighaBasis === b.id
                      ? 'border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--color-on-primary)]'
                      : 'border-[var(--color-outline)] bg-[var(--color-background)] text-[var(--color-on-surface)]'
                  }`}
                >
                  {b.label}
                </button>
              ))}
            </div>
            {bighaBasis === 'custom_bigha' && (
              <input
                type="text"
                inputMode="decimal"
                value={customBighaSqYdInput}
                onChange={(e) => setCustomBighaSqYdInput(e.target.value)}
                placeholder={isHi ? 'प्रति बीघा वर्ग गज' : 'Sq yd per Bigha'}
                className="mt-2 w-56 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-1.5 text-sm tabular-nums text-[var(--color-on-surface)]"
              />
            )}
          </div>

          {!conversion.valid ? (
            <p className="text-xs font-medium text-[var(--color-error)]">
              {localizeStampMessage(conversion.error || 'Enter a valid positive number.', isHi)}
            </p>
          ) : (
            <div className="space-y-3">
              <div className="grid gap-2 sm:grid-cols-2">
                {ALL_UNITS.map((u) => (
                  <div
                    key={u}
                    className="flex items-center justify-between rounded-lg border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3.5 py-2.5 text-xs"
                  >
                    <span className="font-medium text-[var(--color-on-surface-variant)]">
                      {unitLabel(u)}
                    </span>
                    <span className="font-bold tabular-nums text-[var(--color-on-surface)]">
                      {conversion.values[u].toLocaleString('en-IN', { maximumFractionDigits: 4 })}
                    </span>
                  </div>
                ))}
              </div>
              <p className="text-[11px] text-[var(--color-on-surface-variant)]">
                {isHi
                  ? 'बीघा मान ज़िले/राज्य के अनुसार बदलता है — स्थानीय पटवारी या राजस्व कार्यालय से सत्यापित करें।'
                  : conversion.basisAssumptionNote}
              </p>
              <button
                type="button"
                onClick={() =>
                  pushHistory({
                    kind: 'area_conversion',
                    title: `${convertInput} ${unitLabel(fromUnit)}`,
                    summary: `${conversion.values.sq_yd.toFixed(2)} sq yd | ${conversion.values.kanal.toFixed(4)} kanal | ${conversion.values.marla.toFixed(3)} marla | ${conversion.values.sq_m.toFixed(2)} sq m`,
                    inputsSnapshot: {
                      InputValue: convertInput,
                      FromUnit: fromUnit,
                      BighaBasis: bighaBasis,
                    },
                  })
                }
                className="whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-primary)] transition-opacity hover:opacity-95"
              >
                {isHi ? 'इतिहास में सहेजें' : 'Save to History'}
              </button>
            </div>
          )}
        </section>
      )}

      {subTab === 'measure' && (
        <section className="space-y-4 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5">
          <p className="rounded-lg border border-[var(--color-secondary)]/35 bg-[var(--color-secondary-container)]/50 p-3 text-xs font-medium text-[var(--color-on-secondary-container)]">
            {isHi
              ? 'यह केवल योजना हेतु कच्ची गणना है — कानूनी सीमा या आधिकारिक सर्वेक्षण के लिए मान्य नहीं।'
              : measurement.disclaimer}
          </p>

          <div className="space-y-3">
            {shapes.map((shape, idx) => {
              const displayLabel = shapeDisplayLabel(shape, idx);
              const shapeHasInput =
                shape.lengthInput.trim().length > 0 ||
                shape.widthInput.trim().length > 0 ||
                shape.areaInput.trim().length > 0;
              return (
              <div
                key={shape.id}
                className="space-y-2.5 rounded-lg border border-[var(--color-outline-variant)] bg-[var(--color-background)] p-3.5"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-xs font-bold text-[var(--color-on-surface)]">{displayLabel}</span>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() =>
                        setShapes((prev) =>
                          prev.map((s) =>
                            s.id === shape.id
                              ? { ...s, operation: s.operation === 'add' ? 'subtract' : 'add' }
                              : s,
                          ),
                        )
                      }
                      className="rounded-md border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 py-1 text-[11px] font-semibold text-[var(--color-on-surface)]"
                    >
                      {shape.operation === 'add'
                        ? isHi
                          ? '+ जोड़ें'
                          : '+ Add'
                        : isHi
                          ? '− घटाएं'
                          : '− Subtract'}
                    </button>
                    {shapes.length > 1 && (
                      <button
                        type="button"
                        aria-label={isHi ? `${displayLabel} हटाएं` : `Remove ${displayLabel}`}
                        onClick={() => setShapes((prev) => prev.filter((_, i) => i !== idx))}
                        className="rounded-md p-1.5 text-[var(--color-error)] hover:bg-[var(--color-error-container)]"
                      >
                        <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                      </button>
                    )}
                  </div>
                </div>
                <div className="grid gap-2 sm:grid-cols-3">
                  <input
                    type="text"
                    inputMode="decimal"
                    aria-label={isHi ? 'लंबाई' : 'Length'}
                    placeholder={isHi ? 'लंबाई' : 'Length'}
                    value={shape.lengthInput}
                    onChange={(e) =>
                      setShapes((prev) =>
                        prev.map((s) => (s.id === shape.id ? { ...s, lengthInput: e.target.value } : s)),
                      )
                    }
                    className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
                  />
                  <input
                    type="text"
                    inputMode="decimal"
                    aria-label={isHi ? 'चौड़ाई' : 'Width'}
                    placeholder={isHi ? 'चौड़ाई' : 'Width'}
                    value={shape.widthInput}
                    onChange={(e) =>
                      setShapes((prev) =>
                        prev.map((s) => (s.id === shape.id ? { ...s, widthInput: e.target.value } : s)),
                      )
                    }
                    className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 py-2 text-sm tabular-nums text-[var(--color-on-surface)]"
                  />
                  <select
                    aria-label={isHi ? 'माप इकाई' : 'Linear unit'}
                    value={shape.linearUnit}
                    onChange={(e) =>
                      setShapes((prev) =>
                        prev.map((s) =>
                          s.id === shape.id ? { ...s, linearUnit: e.target.value as LinearUnit } : s,
                        ),
                      )
                    }
                    className="rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-2.5 py-2 text-sm text-[var(--color-on-surface)]"
                  >
                    <option value="ft">{isHi ? 'फुट (ft)' : 'Feet (ft)'}</option>
                    <option value="yd">{isHi ? 'गज (yd)' : 'Yards / Gaj (yd)'}</option>
                    <option value="m">{isHi ? 'मीटर (m)' : 'Metres (m)'}</option>
                  </select>
                </div>
                {hasAnyMeasureInput && (shapeHasInput || idx > 0) && measurement.errors[shape.id] && (
                  <p className="text-[11px] font-medium text-[var(--color-error)]">
                    {isHi
                      ? `${displayLabel}: कृपया मान्य धनात्मक लंबाई और चौड़ाई दर्ज करें।`
                      : measurement.errors[shape.id]}
                  </p>
                )}
              </div>
              );
            })}
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() =>
                setShapes((prev) => [
                  ...prev,
                  {
                    id: `shape_${Date.now()}`,
                    label: `Plot ${prev.length + 1}`,
                    operation: 'add',
                    mode: 'dimensions',
                    lengthInput: '',
                    widthInput: '',
                    linearUnit: 'ft',
                    areaInput: '',
                    areaUnit: 'sq_yd',
                  },
                ])
              }
              className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-surface)] hover:border-[var(--color-primary)]"
            >
              <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{isHi ? 'भूखंड / आकृति जोड़ें' : 'Add Plot / Shape'}</span>
            </button>
          </div>

          {!hasAnyMeasureInput ? (
            <p className="text-xs text-[var(--color-on-surface-variant)]">
              {isHi
                ? 'कुल अनुमानित क्षेत्रफल देखने के लिए लंबाई और चौड़ाई दर्ज करें।'
                : 'Enter length and width dimensions above to calculate the rough total area.'}
            </p>
          ) : measurement.isNegativeNetArea ? (
            <p className="text-xs font-semibold text-[var(--color-error)]">
              {isHi
                ? `कुल क्षेत्रफल ऋणात्मक है (${measurement.totalSqMeters.toFixed(2)} m²)। घटाए गए आकार की जांच करें।`
                : `Net area is negative (${measurement.totalSqMeters.toFixed(2)} m²). Adjust subtracted shapes.`}
            </p>
          ) : (
            measurement.valid && (
              <div className="space-y-3">
                <div className="grid gap-2 sm:grid-cols-2">
                  {(['sq_m', 'sq_yd', 'sq_ft', 'marla', 'kanal', 'acre'] as LandUnit[]).map((u) => (
                    <div
                      key={u}
                      className="flex justify-between rounded-lg border border-[var(--color-outline-variant)] bg-[var(--color-background)] px-3.5 py-2 text-xs"
                    >
                      <span className="text-[var(--color-on-surface-variant)]">{unitLabel(u)}</span>
                      <span className="font-bold tabular-nums text-[var(--color-on-surface)]">
                        {measurement.convertedTotals[u].toFixed(3)}
                      </span>
                    </div>
                  ))}
                </div>
                <button
                  type="button"
                  data-testid="measure-save-history-btn"
                  onClick={() =>
                    pushHistory({
                      kind: 'plot_measurement',
                      title: isHi
                        ? `कच्ची माप (${shapes.length} आकृति)`
                        : `Rough Plot Measurement (${shapes.length} shape${shapes.length > 1 ? 's' : ''})`,
                      summary: `${measurement.convertedTotals.sq_yd.toFixed(2)} sq yd | ${measurement.convertedTotals.sq_ft.toFixed(2)} sq ft | ${measurement.convertedTotals.marla.toFixed(3)} marla | ${measurement.totalSqMeters.toFixed(2)} sq m`,
                      inputsSnapshot: {
                        Shapes: String(shapes.length),
                        TotalSqMeters: measurement.totalSqMeters.toFixed(3),
                        TotalSqYards: measurement.convertedTotals.sq_yd.toFixed(3),
                      },
                    })
                  }
                  className="whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--color-on-primary)] transition-opacity hover:opacity-95"
                >
                  {isHi ? 'इतिहास में सहेजें' : 'Save to History'}
                </button>
              </div>
            )
          )}
        </section>
      )}

      {subTab === 'history' && (
        <section className="space-y-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-bold text-[var(--color-on-surface)]">
              {isHi ? 'सहेजा गया गणना इतिहास' : 'Saved Calculation History'}
            </h2>
            {history.length > 0 && !confirmClearAll && (
              <button
                type="button"
                onClick={() => setConfirmClearAll(true)}
                className="text-xs font-semibold text-[var(--color-error)] hover:underline"
              >
                {isHi ? 'सभी हटाएं' : 'Clear All'}
              </button>
            )}
            {confirmClearAll && (
              <div className="flex items-center gap-2 text-xs">
                <span className="text-[var(--color-on-surface-variant)]">
                  {isHi ? 'सभी प्रविष्टियां हटाएं?' : 'Delete all entries?'}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setHistory([]);
                    saveCalculationHistory([]);
                    setConfirmClearAll(false);
                  }}
                  className="rounded-md bg-[var(--color-error)] px-2.5 py-1 font-semibold text-[var(--color-on-error)]"
                >
                  {isHi ? 'हटाएं' : 'Confirm'}
                </button>
                <button
                  type="button"
                  onClick={() => setConfirmClearAll(false)}
                  className="rounded-md border border-[var(--color-outline)] px-2.5 py-1 font-semibold text-[var(--color-on-surface)]"
                >
                  {isHi ? 'रद्द करें' : 'Cancel'}
                </button>
              </div>
            )}
          </div>
          {history.length === 0 ? (
            <p className="text-xs text-[var(--color-on-surface-variant)]">
              {isHi
                ? 'अभी कोई सहेजी गई गणना नहीं है। किसी भी स्टाम्प शुल्क या भूमि रूपांतरण परिणाम को स्थानीय रूप से रखने के लिए सहेजें।'
                : 'No saved calculations yet. Save any Stamp Duty or Land Conversion result to keep it here locally.'}
            </p>
          ) : (
            <div className="space-y-2">
              {history.map((item) => (
                <div
                  key={item.id}
                  className="flex flex-wrap items-start justify-between gap-2 rounded-lg border border-[var(--color-outline-variant)] bg-[var(--color-background)] p-3 text-xs"
                >
                  <div className="space-y-1">
                    <p className="font-bold text-[var(--color-on-surface)]">{item.title}</p>
                    <p className="text-[var(--color-on-surface-variant)]">{item.summary}</p>
                    <p className="tabular-nums text-[11px] text-[var(--color-on-surface-variant)]">
                      {new Date(item.createdAtIso).toLocaleString(isHi ? 'hi-IN' : 'en-IN')}
                    </p>
                  </div>
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => exportTextFile(item)}
                      aria-label={isHi ? `${item.title} निर्यात करें` : `Export ${item.title}`}
                      className="rounded-md border border-[var(--color-outline)] bg-[var(--color-surface)] p-1.5 text-[var(--color-on-surface)] hover:border-[var(--color-primary)]"
                    >
                      <Download className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        const next = history.filter((h) => h.id !== item.id);
                        setHistory(next);
                        saveCalculationHistory(next);
                      }}
                      aria-label={isHi ? `${item.title} हटाएं` : `Delete ${item.title}`}
                      className="rounded-md border border-[var(--color-outline)] bg-[var(--color-surface)] p-1.5 text-[var(--color-error)] hover:bg-[var(--color-error-container)]"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>
      )}
    </div>
  );
}
