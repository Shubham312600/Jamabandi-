import { useState } from 'react';
import { X } from 'lucide-react';
import type { AppStrings } from '../i18n/strings.ts';
import type { PlotPreset } from '../shared/types.ts';

interface PlotPresetModalProps {
  strings: AppStrings;
  onClose: () => void;
  onSave: (preset: Omit<PlotPreset, 'id' | 'createdAtMillis'>) => void;
}

export function PlotPresetModal({ strings, onClose, onSave }: PlotPresetModalProps) {
  const [label, setLabel] = useState('');
  const [district, setDistrict] = useState('');
  const [tehsil, setTehsil] = useState('');
  const [village, setVillage] = useState('');
  const [khewat, setKhewat] = useState('');
  const [khasra, setKhasra] = useState('');
  const [owner, setOwner] = useState('');
  const [error, setError] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!village.trim() && !khewat.trim() && !khasra.trim() && !owner.trim()) {
      setError('Enter at least Village, Khewat, Khasra, or Owner Name.');
      return;
    }
    onSave({
      label: label.trim() || village.trim() || khewat.trim() || khasra.trim() || 'Saved Plot',
      district: district.trim(),
      tehsil: tehsil.trim(),
      village: village.trim(),
      khewatNumber: khewat.trim(),
      khasraNumber: khasra.trim(),
      ownerName: owner.trim(),
    });
    onClose();
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="preset-modal-title"
    >
      <div className="w-full max-w-md rounded-2xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 id="preset-modal-title" className="font-display text-lg font-bold text-[var(--color-primary)]">
            {strings.addPresetButton}
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label={strings.closeLabel}
            className="rounded-lg p-1.5 text-[var(--color-on-surface-variant)] hover:bg-[var(--color-surface-variant)]"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-3">
          <div>
            <label htmlFor="preset-label" className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
              {strings.presetLabelHint}
            </label>
            <input
              id="preset-label"
              type="text"
              value={label}
              onChange={(e) => setLabel(e.target.value)}
              placeholder={strings.presetLabelHint}
              className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm text-[var(--color-on-surface)] focus:border-[var(--color-primary)] focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="preset-district" className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                {strings.districtLabel}
              </label>
              <input
                id="preset-district"
                type="text"
                value={district}
                onChange={(e) => setDistrict(e.target.value)}
                placeholder={strings.districtLabel}
                className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="preset-tehsil" className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                {strings.tehsilLabel}
              </label>
              <input
                id="preset-tehsil"
                type="text"
                value={tehsil}
                onChange={(e) => setTehsil(e.target.value)}
                placeholder={strings.tehsilLabel}
                className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label htmlFor="preset-village" className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
              {strings.villageLabel}
            </label>
            <input
              id="preset-village"
              type="text"
              value={village}
              onChange={(e) => setVillage(e.target.value)}
              placeholder={strings.villageLabel}
              className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm focus:border-[var(--color-primary)] focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="preset-khewat" className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                {strings.khewatLabel}
              </label>
              <input
                id="preset-khewat"
                type="text"
                value={khewat}
                onChange={(e) => setKhewat(e.target.value)}
                placeholder={strings.khewatLabel}
                className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>
            <div>
              <label htmlFor="preset-khasra" className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
                {strings.khasraLabel}
              </label>
              <input
                id="preset-khasra"
                type="text"
                value={khasra}
                onChange={(e) => setKhasra(e.target.value)}
                placeholder={strings.khasraLabel}
                className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label htmlFor="preset-owner" className="mb-1 block text-xs font-medium text-[var(--color-on-surface-variant)]">
              {strings.ownerNameLabel}
            </label>
            <input
              id="preset-owner"
              type="text"
              value={owner}
              onChange={(e) => setOwner(e.target.value)}
              placeholder={strings.ownerNameLabel}
              className="w-full rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] px-3 py-2 text-sm focus:border-[var(--color-primary)] focus:outline-none"
            />
          </div>

          {error && <p className="text-xs font-medium text-[var(--color-error)]">{error}</p>}

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-[var(--color-outline)] px-4 py-2 text-sm font-medium text-[var(--color-on-surface)] hover:bg-[var(--color-surface-variant)]"
            >
              {strings.cancelLabel}
            </button>
            <button
              type="submit"
              data-testid="save-preset-submit"
              className="rounded-lg bg-[var(--color-primary)] px-4 py-2 text-sm font-semibold text-[var(--color-on-primary)] hover:opacity-95"
            >
              {strings.addPresetButton}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
