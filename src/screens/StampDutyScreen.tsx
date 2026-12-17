import { useState } from 'react';
import { ArrowRight, X } from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import {
  calculateStampDuty,
  formatInr,
  sanitizeDecimalInput,
  type BuyerCategory,
  type LocalityType,
} from '../utils/calculator.ts';

interface StampDutyScreenProps {
  strings: AppStrings;
  onClose: () => void;
  onLookupCollectorRates: () => void;
}

export function StampDutyScreen({
  strings,
  onClose,
  onLookupCollectorRates,
}: StampDutyScreenProps) {
  const [propertyValueInput, setPropertyValueInput] = useState('2500000');
  const [areaInput, setAreaInput] = useState('');
  const [collectorRateInput, setCollectorRateInput] = useState('');
  const [locality, setLocality] = useState<LocalityType>('urban');
  const [category, setCategory] = useState<BuyerCategory>('male');

  const breakdown = calculateStampDuty({
    propertyValueInput,
    areaInput,
    collectorRateInput,
    locality,
    category,
  });

  return (
    <div
      className="fixed inset-0 z-50 overflow-y-auto bg-[var(--color-background)]/95 p-4 backdrop-blur-sm sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-labelledby="stamp-calc-title"
      data-testid="stamp-duty-modal"
    >
      <div className="mx-auto max-w-2xl space-y-5 rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-xl sm:p-6">
        <div className="flex items-start justify-between gap-3">
          <div>
            <h1 id="stamp-calc-title" className="font-display text-xl font-bold text-[var(--color-primary)]">
              {strings.stampTitle}
            </h1>
            <p className="text-xs text-[var(--color-on-surface-variant)]">{strings.stampSubtitle}</p>
          </div>
          <button
            type="button"
            data-testid="stamp-close-btn"
            onClick={onClose}
            aria-label={strings.closeLabel}
            className="rounded-lg border border-[var(--color-outline)] p-2 hover:bg-[var(--color-surface-variant)]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <button
          type="button"
          onClick={onLookupCollectorRates}
          className="inline-flex items-center gap-2 rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-surface-variant)]"
        >
          <span>{strings.stampFetchCollectorBtn}</span>
          <ArrowRight className="h-3.5 w-3.5" />
        </button>

        {/* Inputs */}
        <div className="space-y-4">
          <div>
            <label htmlFor="stamp-prop-val" className="mb-1 block text-xs font-semibold text-[var(--color-on-surface-variant)]">
              {strings.stampPropertyValueLabel}
            </label>
            <input
              id="stamp-prop-val"
              data-testid="stamp-value-input"
              type="text"
              inputMode="decimal"
              value={propertyValueInput}
              onChange={(e) => setPropertyValueInput(sanitizeDecimalInput(e.target.value))}
              placeholder="2500000"
              className="tabular-nums w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2.5 text-sm font-semibold focus:border-[var(--color-primary)] focus:outline-none"
            />
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="stamp-area" className="mb-1 block text-xs font-semibold text-[var(--color-on-surface-variant)]">
                {strings.stampAreaSqYdLabel}
              </label>
              <input
                id="stamp-area"
                type="text"
                inputMode="decimal"
                value={areaInput}
                onChange={(e) => {
                  setAreaInput(sanitizeDecimalInput(e.target.value));
                  if (e.target.value && propertyValueInput) setPropertyValueInput('');
                }}
                placeholder="200"
                className="tabular-nums w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2.5 text-sm focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="stamp-rate" className="mb-1 block text-xs font-semibold text-[var(--color-on-surface-variant)]">
                {strings.stampRatePerSqYdLabel}
              </label>
              <input
                id="stamp-rate"
                type="text"
                inputMode="decimal"
                value={collectorRateInput}
                onChange={(e) => {
                  setCollectorRateInput(sanitizeDecimalInput(e.target.value));
                  if (e.target.value && propertyValueInput) setPropertyValueInput('');
                }}
                placeholder="28500"
                className="tabular-nums w-full rounded-xl border border-[var(--color-outline)] bg-[var(--color-background)] px-3.5 py-2.5 text-sm focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>
          </div>

          {/* Locality */}
          <div className="space-y-2">
            <p className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
              {strings.stampLocalityLabel}
            </p>
            <div className="grid grid-cols-2 gap-2">
              {(['urban', 'rural'] as LocalityType[]).map((loc) => (
                <button
                  key={loc}
                  type="button"
                  data-testid={`stamp-loc-${loc}`}
                  onClick={() => setLocality(loc)}
                  className={`rounded-xl border px-3 py-2 text-xs font-semibold transition-colors ${
                    locality === loc
                      ? 'border-[var(--color-primary)] bg-[var(--color-primary-container)] text-[var(--color-on-primary-container)]'
                      : 'border-[var(--color-outline)] bg-[var(--color-background)]'
                  }`}
                >
                  {loc === 'urban' ? strings.stampUrbanLabel : strings.stampRuralLabel}
                </button>
              ))}
            </div>
          </div>

          {/* Owner Category */}
          <div className="space-y-2">
            <p className="text-xs font-semibold text-[var(--color-on-surface-variant)]">
              {strings.stampOwnerCategoryLabel}
            </p>
            <div className="grid grid-cols-3 gap-2">
              {(
                [
                  { id: 'male', label: strings.stampMaleLabel },
                  { id: 'joint', label: strings.stampJointLabel },
                  { id: 'female', label: strings.stampFemaleLabel },
                ] as { id: BuyerCategory; label: string }[]
              ).map((cat) => (
                <button
                  key={cat.id}
                  type="button"
                  data-testid={`stamp-cat-${cat.id}`}
                  onClick={() => setCategory(cat.id)}
                  className={`rounded-xl border px-3 py-2 text-xs font-semibold transition-colors ${
                    category === cat.id
                      ? 'border-[var(--color-primary)] bg-[var(--color-primary-container)] text-[var(--color-on-primary-container)]'
                      : 'border-[var(--color-outline)] bg-[var(--color-background)]'
                  }`}
                >
                  {cat.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Summary Card */}
        <div className="space-y-3 rounded-xl border border-[var(--color-outline)] bg-[var(--color-primary-container)]/60 p-4">
          <h2 className="font-display text-sm font-bold text-[var(--color-on-primary-container)]">
            {strings.stampSummaryTitle}
          </h2>
          <div className="space-y-2 text-sm">
            <div className="flex justify-between">
              <span className="text-[var(--color-on-surface-variant)]">{strings.stampEffectiveValueLabel}</span>
              <span className="tabular-nums font-semibold">{formatInr(breakdown.effectiveValue)}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-[var(--color-on-surface-variant)]">
                {strings.stampDutyPayableLabel} ({breakdown.dutyRatePercent}%)
              </span>
              <span className="tabular-nums font-semibold">{formatInr(breakdown.stampDuty)}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-[var(--color-on-surface-variant)]">{strings.stampRegFeeLabel}</span>
              <span className="tabular-nums font-semibold">{formatInr(breakdown.registrationFee)}</span>
            </div>
            <div className="flex justify-between border-t border-[var(--color-outline)] pt-2 text-base font-bold text-[var(--color-primary)]">
              <span>{strings.stampTotalPayableLabel}</span>
              <span data-testid="stamp-total-payable" className="tabular-nums">
                {formatInr(breakdown.totalPayable)}
              </span>
            </div>
          </div>
        </div>

        <p className="text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
          {strings.stampFormulaNote}
        </p>
      </div>
    </div>
  );
}
