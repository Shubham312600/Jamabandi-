import { useEffect, useState } from 'react';
import {
  Film,
  Image as ImageIcon,
  Info,
  Palette,
  Sparkles,
  Wand2,
} from 'lucide-react';

export type CharacterPersonaMode =
  | 'friendly'
  | 'professional'
  | 'tutor'
  | 'creative'
  | 'concise';

export interface AiCapabilitiesPayload {
  text?: {
    available: boolean;
    models: Array<{ id: string; label: string }>;
  };
  imageGeneration?: {
    configured: boolean;
    provider: string;
    aspectRatios: string[];
    reason: string;
  };
  imageEditing?: {
    configured: boolean;
    provider: string;
    reason: string;
  };
  videoGeneration?: {
    configured: boolean;
    provider: string;
    reason: string;
  };
  imageToVideo?: {
    configured: boolean;
    provider: string;
    reason: string;
  };
}

interface CreativeStudioPanelProps {
  isHindi: boolean;
  characterMode: CharacterPersonaMode;
  reducedMotion: boolean;
  onChangeCharacterMode: (mode: CharacterPersonaMode) => void;
  onToggleReducedMotion: (next: boolean) => void;
}

const CHARACTER_MODES: Array<{
  id: CharacterPersonaMode;
  label: string;
  labelHi: string;
  desc: string;
}> = [
  { id: 'friendly', label: 'Friendly', labelHi: 'मित्रवत', desc: 'Warm everyday tone' },
  { id: 'professional', label: 'Professional', labelHi: 'पेशेवर', desc: 'Formal revenue focus' },
  { id: 'tutor', label: 'Tutor', labelHi: 'शिक्षक', desc: 'Step-by-step guidance' },
  { id: 'creative', label: 'Creative', labelHi: 'रचनात्मक', desc: 'Visual brainstorming' },
  { id: 'concise', label: 'Concise', labelHi: 'संक्षिप्त', desc: 'Short direct replies' },
];

export function CreativeStudioPanel({
  isHindi,
  characterMode,
  reducedMotion,
  onChangeCharacterMode,
  onToggleReducedMotion,
}: CreativeStudioPanelProps) {
  const [studioTab, setStudioTab] = useState<'image' | 'edit' | 'video' | 'animate'>('image');
  const [prompt, setPrompt] = useState('');
  const [aspectRatio, setAspectRatio] = useState('1:1');
  const [capabilities, setCapabilities] = useState<AiCapabilitiesPayload | null>(null);
  const [statusNotice, setStatusNotice] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    fetch('/api/ai/capabilities')
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (active && data) setCapabilities(data as AiCapabilitiesPayload);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const currentCap =
    studioTab === 'image'
      ? capabilities?.imageGeneration
      : studioTab === 'edit'
        ? capabilities?.imageEditing
        : studioTab === 'video'
          ? capabilities?.videoGeneration
          : capabilities?.imageToVideo;

  const isConfigured = Boolean(currentCap?.configured);

  const handleGenerateClick = () => {
    if (!isConfigured) {
      setStatusNotice(
        currentCap?.reason ||
          (isHindi
            ? 'यह मीडिया जनरेशन सेवा अभी सर्वर पर कॉन्फ़िगर नहीं है।'
            : 'This media generation provider is not configured on the server yet.'),
      );
      return;
    }
    setStatusNotice(null);
  };

  return (
    <div className="space-y-3">
      {/* Persistent AI Character Card (Jamabandi Mitra) */}
      <div className="rounded-2xl border border-[#C6E4F5] bg-white/95 p-3.5 shadow-sm">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-[#007CE0]" />
            <div>
              <div className="text-[13px] font-extrabold text-[#003C71]">
                {isHindi ? 'जमाबंदी मित्र (AI कैरेक्टर)' : 'Jamabandi Mitra (AI Character)'}
              </div>
              <div className="text-[11px] text-[#376385]">
                {isHindi
                  ? 'व्यक्तित्व टोन और एनिमेशन वरीयता चुनें'
                  : 'Consistent assistant tone & motion preferences'}
              </div>
            </div>
          </div>
          <label className="inline-flex cursor-pointer items-center gap-1.5 text-[11px] font-semibold text-[#376385]">
            <input
              type="checkbox"
              checked={reducedMotion}
              onChange={(e) => onToggleReducedMotion(e.target.checked)}
              className="accent-[#007CE0]"
            />
            {isHindi ? 'कम एनिमेशन' : 'Reduce motion'}
          </label>
        </div>

        <div className="mt-2.5 flex flex-wrap gap-1.5">
          {CHARACTER_MODES.map((m) => {
            const active = m.id === characterMode;
            return (
              <button
                key={m.id}
                type="button"
                onClick={() => onChangeCharacterMode(m.id)}
                className={`rounded-full border px-2.5 py-1 text-[11px] font-bold transition ${
                  active
                    ? 'border-[#007CE0] bg-[#007CE0] text-white'
                    : 'border-[#C6E4F5] bg-[#F5FBFF] text-[#0A4675] hover:bg-[#E7F5FE]'
                }`}
                title={m.desc}
              >
                {isHindi ? m.labelHi : m.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Creative Studio Workspace */}
      <div className="rounded-2xl border border-[#C6E4F5] bg-white/95 p-3.5 shadow-sm">
        <div className="flex items-center gap-2">
          <Palette className="h-4 w-4 text-[#007CE0]" />
          <div className="text-[13.5px] font-extrabold text-[#003C71]">
            {isHindi ? 'क्रिएटिव स्टूडियो' : 'Creative Studio'}
          </div>
        </div>

        <div className="mt-2.5 grid grid-cols-4 gap-1.5">
          {(
            [
              { id: 'image', label: isHindi ? 'इमेज' : 'Image', Icon: ImageIcon },
              { id: 'edit', label: isHindi ? 'संपादन' : 'Edit', Icon: Wand2 },
              { id: 'video', label: isHindi ? 'वीडियो' : 'Video', Icon: Film },
              { id: 'animate', label: isHindi ? 'एनिमेट' : 'Animate', Icon: Sparkles },
            ] as const
          ).map(({ id, label, Icon }) => {
            const active = studioTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => {
                  setStudioTab(id);
                  setStatusNotice(null);
                }}
                className={`inline-flex items-center justify-center gap-1 rounded-xl border py-1.5 text-[11px] font-bold transition ${
                  active
                    ? 'border-[#007CE0] bg-[#007CE0] text-white'
                    : 'border-[#C6E4F5] bg-[#F5FBFF] text-[#0A4675]'
                }`}
              >
                <Icon className="h-3.5 w-3.5" />
                {label}
              </button>
            );
          })}
        </div>

        {/* Honest Capability Status Banner (zero fake generation) */}
        <div
          className={`mt-2.5 flex items-start gap-2 rounded-xl border px-3 py-2 text-[11.5px] ${
            isConfigured
              ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
              : 'border-amber-200 bg-amber-50 text-amber-900'
          }`}
        >
          <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
          <span>
            {isConfigured
              ? isHindi
                ? 'प्रोवाइडर सक्रिय है — आप रचनात्मक प्रॉम्प्ट बना सकते हैं।'
                : 'Provider connected and ready for real generation.'
              : currentCap?.reason ||
                (isHindi
                  ? 'इस सर्वर पर इमेज/वीडियो जनरेशन के लिए पेड मॉडल API कुंजी अभी कॉन्फ़िगर नहीं है। कोई नकली मीडिया नहीं दिखाया जाता।'
                  : 'Image/video generation requires a configured billing-enabled provider key on the server. No simulated media is shown.')}
          </span>
        </div>

        <textarea
          value={prompt}
          onChange={(e) => setPrompt(e.target.value)}
          rows={3}
          placeholder={
            studioTab === 'video' || studioTab === 'animate'
              ? isHindi
                ? 'दृश्य या गति का वर्णन लिखें...'
                : 'Describe the scene or camera motion...'
              : isHindi
                ? 'आप जो चित्र बनाना या संपादित करना चाहते हैं उसका वर्णन लिखें...'
                : 'Describe the image you want to create or edit...'
          }
          className="mt-2.5 w-full rounded-xl border border-[#C6E4F5] bg-[#F5FBFF] px-3 py-2 text-[12.5px] text-[#003C71] outline-none focus:border-[#007CE0]"
        />

        <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-1.5">
            {['1:1', '4:3', '16:9', '9:16'].map((ratio) => (
              <button
                key={ratio}
                type="button"
                onClick={() => setAspectRatio(ratio)}
                className={`rounded-full border px-2.5 py-1 text-[10.5px] font-bold ${
                  aspectRatio === ratio
                    ? 'border-[#007CE0] bg-[#E5F4FE] text-[#003C71]'
                    : 'border-[#DCEEF9] bg-white text-[#54758A]'
                }`}
              >
                {ratio}
              </button>
            ))}
          </div>

          <button
            type="button"
            onClick={handleGenerateClick}
            className={`rounded-full px-4 py-1.5 text-[11.5px] font-bold text-white transition ${
              isConfigured
                ? 'bg-[#007CE0] hover:bg-[#0066CC]'
                : 'bg-[#64748B] hover:bg-[#475569]'
            }`}
          >
            {isConfigured
              ? isHindi
                ? 'जनरेट करें'
                : 'Generate'
              : isHindi
                ? 'सेटअप स्थिति देखें'
                : 'Check Provider Status'}
          </button>
        </div>

        {statusNotice && (
          <div className="mt-2 rounded-lg bg-[#F0F8FE] px-2.5 py-1.5 text-[11px] font-medium text-[#376385]">
            {statusNotice}
          </div>
        )}

        <p className="mt-2 text-[10.5px] text-[#54758A]">
          {isHindi
            ? 'नोट: कभी भी नकली सरकारी नकल, मुहर, या हस्ताक्षर जनरेट न करें।'
            : 'Safety note: Never generate fake official Jamabandi records, government seals, or signatures.'}
        </p>
      </div>
    </div>
  );
}
