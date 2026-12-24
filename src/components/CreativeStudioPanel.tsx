import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  CloudUpload,
  Download,
  FileSpreadsheet,
  FileText,
  Film,
  Image as ImageIcon,
  Info,
  Loader2,
  Palette,
  Share2,
  Sparkles,
} from 'lucide-react';
import {
  dataUrlToBytes,
  DOCX_MIME,
  downloadBytesAsFile,
  generateDocxBytes,
  generateXlsxBytes,
  sanitizeExportFileName,
  shareFileDirectly,
  XLSX_MIME,
} from '../utils/documentExport.ts';
import type { ParsedResultTable } from '../shared/types.ts';
import { downloadDataUrlAsPdf, generatePdfDataUrlFromTables } from '../utils/storage.ts';
import {
  DRIVE_FOLDER_NAME,
  getInMemoryDriveToken,
  getVerifiedAuthHeaders,
  uploadFileToJamabandiDrive,
} from '../services/googleAuthDrive.ts';
import type { AiGeneratedVisual, AiBuiltDocument } from '../server/aiBuilder.ts';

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
  vectorDesigner?: {
    configured: boolean;
    provider: string;
    aspectRatios: string[];
    exports: string[];
  };
  documentBuilder?: {
    configured: boolean;
    provider: string;
    docTypes: string[];
    formats: string[];
  };
  imageGeneration?: {
    configured: boolean;
    provider: string;
    aspectRatios: string[];
    reason: string;
  };
  videoGeneration?: {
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
  onNotify?: (message: string) => void;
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

const DOC_TYPES: Array<{ id: AiBuiltDocument['docType']; label: string; labelHi: string }> = [
  { id: 'report', label: 'Report', labelHi: 'रिपोर्ट' },
  { id: 'application', label: 'Application', labelHi: 'आवेदन' },
  { id: 'table', label: 'Spreadsheet', labelHi: 'तालिका' },
  { id: 'checklist', label: 'Checklist', labelHi: 'चेकलिस्ट' },
  { id: 'letter', label: 'Letter', labelHi: 'पत्र' },
  { id: 'summary', label: 'Summary', labelHi: 'सारांश' },
];

const VISUAL_STYLES = [
  'Modern flat infographic',
  'Clean architectural diagram',
  'Minimal poster layout',
  'Business chart & dashboard',
  'Hand-drawn blueprint sketch',
];

function svgToDataUrl(svg: string): string {
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}

async function rasterizeSvgToPngBytes(
  svg: string,
  width: number,
  height: number,
): Promise<Uint8Array | null> {
  return new Promise((resolve) => {
    const img = new Image();
    img.onload = () => {
      try {
        const canvas = document.createElement('canvas');
        canvas.width = width;
        canvas.height = height;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          resolve(null);
          return;
        }
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(0, 0, width, height);
        ctx.drawImage(img, 0, 0, width, height);
        canvas.toBlob((blob) => {
          if (!blob) {
            resolve(null);
            return;
          }
          blob
            .arrayBuffer()
            .then((buf) => resolve(new Uint8Array(buf)))
            .catch(() => resolve(null));
        }, 'image/png');
      } catch {
        resolve(null);
      }
    };
    img.onerror = () => resolve(null);
    img.src = svgToDataUrl(svg);
  });
}

function builtDocToExportTables(doc: AiBuiltDocument): ParsedResultTable[] {
  return doc.tables.map((t) => ({
    title: t.title || 'Data Table',
    headers: t.headers,
    rows: t.rows,
  }));
}

function builtDocToBodyText(doc: AiBuiltDocument): string {
  const lines: string[] = [];
  if (doc.subtitle) lines.push(doc.subtitle);
  for (const sec of doc.sections) {
    if (sec.heading) lines.push(`\n${sec.heading}`);
    for (const p of sec.paragraphs) lines.push(p);
    for (const b of sec.bullets) lines.push(`• ${b}`);
  }
  if (doc.footerNote) lines.push(`\n${doc.footerNote}`);
  return lines.join('\n').trim();
}

export function CreativeStudioPanel({
  isHindi,
  characterMode,
  reducedMotion,
  onChangeCharacterMode,
  onToggleReducedMotion,
  onNotify,
}: CreativeStudioPanelProps) {
  const [studioTab, setStudioTab] = useState<'visual' | 'document' | 'media'>('visual');
  const [capabilities, setCapabilities] = useState<AiCapabilitiesPayload | null>(null);

  // Vector Visual Designer state
  const [visualPrompt, setVisualPrompt] = useState('');
  const [aspectRatio, setAspectRatio] = useState<'1:1' | '4:3' | '16:9' | '3:4'>('4:3');
  const [visualStyle, setVisualStyle] = useState(VISUAL_STYLES[0]);
  const [isGeneratingVisual, setIsGeneratingVisual] = useState(false);
  const [visualError, setVisualError] = useState<string | null>(null);
  const [visualResult, setVisualResult] = useState<AiGeneratedVisual | null>(null);

  // Document Builder state
  const [docPrompt, setDocPrompt] = useState('');
  const [docType, setDocType] = useState<AiBuiltDocument['docType']>('report');
  const [isBuildingDoc, setIsBuildingDoc] = useState(false);
  const [docError, setDocError] = useState<string | null>(null);
  const [docResult, setDocResult] = useState<AiBuiltDocument | null>(null);

  const [isSavingDrive, setIsSavingDrive] = useState(false);

  const notify = (msg: string) => {
    onNotify?.(msg);
  };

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

  const handleGenerateVisual = async () => {
    const trimmed = visualPrompt.trim();
    if (!trimmed) {
      setVisualError(
        isHindi
          ? 'कृपया बताएं कि आप कौन-सा डायग्राम, चार्ट या पोस्टर बनाना चाहते हैं।'
          : 'Please describe the diagram, chart, poster, or graphic you want to create.',
      );
      return;
    }
    setIsGeneratingVisual(true);
    setVisualError(null);
    try {
      const res = await fetch('/api/ai/generate-visual', {
        method: 'POST',
        headers: await getVerifiedAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          prompt: trimmed,
          aspectRatio,
          style: visualStyle,
        }),
      });
      const data = (await res.json()) as {
        ok?: boolean;
        visual?: AiGeneratedVisual;
        errorMessage?: string;
      };
      if (!res.ok || !data.ok || !data.visual) {
        setVisualError(data.errorMessage || 'Unable to generate SVG visual right now.');
        return;
      }
      setVisualResult(data.visual);
      notify(isHindi ? 'SVG ग्राफ़िक तैयार हो गया!' : 'Vector graphic generated!');
    } catch {
      setVisualError(isHindi ? 'नेटवर्क त्रुटि। पुनः प्रयास करें।' : 'Network error. Please retry.');
    } finally {
      setIsGeneratingVisual(false);
    }
  };

  const handleBuildDocument = async () => {
    const trimmed = docPrompt.trim();
    if (!trimmed) {
      setDocError(
        isHindi
          ? 'कृपया अपने दस्तावेज़, रिपोर्ट या तालिका का विवरण लिखें।'
          : 'Please describe the document, report, letter, or spreadsheet to build.',
      );
      return;
    }
    setIsBuildingDoc(true);
    setDocError(null);
    try {
      const res = await fetch('/api/ai/build-document', {
        method: 'POST',
        headers: await getVerifiedAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          prompt: trimmed,
          docType,
          language: isHindi ? 'hi' : 'en',
        }),
      });
      const data = (await res.json()) as {
        ok?: boolean;
        document?: AiBuiltDocument;
        errorMessage?: string;
      };
      if (!res.ok || !data.ok || !data.document) {
        setDocError(data.errorMessage || 'Unable to build document right now.');
        return;
      }
      setDocResult(data.document);
      notify(isHindi ? 'दस्तावेज़ तैयार! PDF, DOCX या Excel डाउनलोड करें।' : 'Document built! Export as PDF, DOCX, or Excel.');
    } catch {
      setDocError(isHindi ? 'नेटवर्क त्रुटि। पुनः प्रयास करें।' : 'Network error. Please retry.');
    } finally {
      setIsBuildingDoc(false);
    }
  };

  const saveBytesToDrive = async (bytes: Uint8Array, filename: string, mimeType: string) => {
    const token = getInMemoryDriveToken();
    if (!token) {
      notify(
        isHindi
          ? 'Google Drive में सहेजने के लिए Settings में Google से साइन इन करें।'
          : 'Sign in with Google in Settings to save files directly to Google Drive.',
      );
      return;
    }
    setIsSavingDrive(true);
    try {
      const safe = new Uint8Array(bytes.byteLength);
      safe.set(bytes);
      const blob = new Blob([safe.buffer], { type: mimeType });
      const created = await uploadFileToJamabandiDrive(token, filename, blob, mimeType);
      notify(`Saved "${created.name}" to Drive (${DRIVE_FOLDER_NAME})`);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Unable to save file to Google Drive.');
    } finally {
      setIsSavingDrive(false);
    }
  };

  const handleExportVisual = async (mode: 'svg' | 'png' | 'share_png' | 'drive_png') => {
    if (!visualResult) return;
    if (mode === 'svg') {
      const bytes = new TextEncoder().encode(visualResult.svg);
      const name = sanitizeExportFileName(visualResult.title, 'svg');
      downloadBytesAsFile(bytes, name, 'image/svg+xml');
      notify(`Downloaded ${name}`);
      return;
    }
    const pngBytes = await rasterizeSvgToPngBytes(
      visualResult.svg,
      visualResult.width,
      visualResult.height,
    );
    if (!pngBytes) {
      notify('Unable to render PNG on this browser. Try downloading SVG instead.');
      return;
    }
    const name = sanitizeExportFileName(visualResult.title, 'png');
    if (mode === 'png') {
      downloadBytesAsFile(pngBytes, name, 'image/png');
      notify(`Downloaded ${name}`);
    } else if (mode === 'share_png') {
      await shareFileDirectly({
        bytes: pngBytes,
        filename: name,
        mimeType: 'image/png',
        title: visualResult.title,
      });
    } else {
      await saveBytesToDrive(pngBytes, name, 'image/png');
    }
  };

  const handleExportDoc = async (format: 'pdf' | 'docx' | 'xlsx' | 'share_docx' | 'drive_docx' | 'drive_xlsx') => {
    if (!docResult) return;
    const input = {
      title: docResult.title,
      metadataLine: docResult.metadataLine,
      bodyText: builtDocToBodyText(docResult),
      tables: builtDocToExportTables(docResult),
    };
    if (format === 'pdf') {
      const { dataUrl } = generatePdfDataUrlFromTables({
        title: docResult.title,
        sourceUrl: 'AI Builder Studio (Draft)',
        metadataLine: docResult.metadataLine,
        serverNotice: builtDocToBodyText(docResult).slice(0, 600),
        tables: builtDocToExportTables(docResult),
      });
      const filename = sanitizeExportFileName(docResult.title, 'pdf');
      downloadDataUrlAsPdf(dataUrl, filename);
      notify(`Downloaded ${filename}`);
      return;
    }
    if (format === 'docx' || format === 'share_docx' || format === 'drive_docx') {
      const bytes = generateDocxBytes(input);
      const filename = sanitizeExportFileName(docResult.title, 'docx');
      if (format === 'docx') {
        downloadBytesAsFile(bytes, filename, DOCX_MIME);
        notify(`Downloaded ${filename}`);
      } else if (format === 'share_docx') {
        await shareFileDirectly({
          bytes,
          filename,
          mimeType: DOCX_MIME,
          title: docResult.title,
        });
      } else {
        await saveBytesToDrive(bytes, filename, DOCX_MIME);
      }
      return;
    }
    const bytes = generateXlsxBytes(input);
    const filename = sanitizeExportFileName(docResult.title, 'xlsx');
    if (format === 'xlsx') {
      downloadBytesAsFile(bytes, filename, XLSX_MIME);
      notify(`Downloaded ${filename}`);
    } else {
      await saveBytesToDrive(bytes, filename, XLSX_MIME);
    }
  };

  const handleSaveDocPdfToDrive = async () => {
    if (!docResult) return;
    const { dataUrl } = generatePdfDataUrlFromTables({
      title: docResult.title,
      sourceUrl: 'AI Builder Studio (Draft)',
      metadataLine: docResult.metadataLine,
      serverNotice: builtDocToBodyText(docResult).slice(0, 600),
      tables: builtDocToExportTables(docResult),
    });
    const bytes = dataUrlToBytes(dataUrl);
    if (!bytes) return;
    await saveBytesToDrive(bytes, sanitizeExportFileName(docResult.title, 'pdf'), 'application/pdf');
  };

  return (
    <div className="space-y-3">
      {/* Persistent AI Character Card */}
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
                  ? 'सामान्य AI सहायक + डॉक्यूमेंट और विज़ुअल बिल्डर'
                  : 'General-purpose AI assistant, document & visual builder'}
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

      {/* Complete AI Builder Workspace */}
      <div className="rounded-2xl border border-[#C6E4F5] bg-white/95 p-3.5 shadow-sm">
        <div className="flex items-center gap-2">
          <Palette className="h-4 w-4 text-[#007CE0]" />
          <div className="text-[13.5px] font-extrabold text-[#003C71]">
            {isHindi ? 'AI बिल्डर स्टूडियो' : 'AI Builder Studio'}
          </div>
        </div>

        <div className="mt-2.5 grid grid-cols-3 gap-1.5">
          {(
            [
              { id: 'visual', label: isHindi ? 'ग्राफ़िक (SVG/PNG)' : 'Visual (SVG/PNG)', Icon: ImageIcon },
              { id: 'document', label: isHindi ? 'दस्तावेज़ बिल्डर' : 'Doc Builder', Icon: FileText },
              { id: 'media', label: isHindi ? 'फ़ोटो/वीडियो स्थिति' : 'Photo/Video', Icon: Film },
            ] as const
          ).map(({ id, label, Icon }) => {
            const active = studioTab === id;
            return (
              <button
                key={id}
                type="button"
                data-testid={`studio-tab-${id}`}
                onClick={() => setStudioTab(id)}
                className={`inline-flex items-center justify-center gap-1 rounded-xl border px-2 py-2 text-[11px] font-bold transition ${
                  active
                    ? 'border-[#007CE0] bg-[#007CE0] text-white'
                    : 'border-[#C6E4F5] bg-[#F5FBFF] text-[#0A4675]'
                }`}
              >
                <Icon className="h-3.5 w-3.5 shrink-0" />
                <span className="truncate">{label}</span>
              </button>
            );
          })}
        </div>

        {/* Tab 1: Vector Visual Designer (SVG -> PNG, Free Tier) */}
        {studioTab === 'visual' && (
          <div className="mt-3 space-y-2.5">
            <p className="text-[11.5px] text-[#376385]">
              {isHindi
                ? 'डायग्राम, फ़ार्म प्लॉट लेआउट, इन्फ़ोग्राफ़िक, चार्ट, पोस्टर या आइकन बनाएं — सीधे SVG/PNG डाउनलोड, शेयर या Google Drive में सेव करें।'
                : 'Create diagrams, land-plot layouts, infographics, charts, posters, or icons — export as crisp SVG or PNG, share directly, or save to Google Drive.'}
            </p>
            <textarea
              data-testid="studio-visual-prompt"
              value={visualPrompt}
              onChange={(e) => setVisualPrompt(e.target.value)}
              rows={3}
              placeholder={
                isHindi
                  ? 'उदाहरण: 4 खसरा ब्लॉक और सिंचाई नहर दिखाता हुआ आधुनिक खेत का नक्शा डायग्राम'
                  : 'Example: Clean modern farm layout diagram showing 4 khasra blocks, tube well, and north arrow'
              }
              className="w-full rounded-xl border border-[#C6E4F5] bg-[#F5FBFF] px-3 py-2 text-[12.5px] text-[#003C71] outline-none focus:border-[#007CE0]"
            />
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-1.5">
                {(['1:1', '4:3', '16:9', '3:4'] as const).map((ratio) => (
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
                <select
                  aria-label="Visual style"
                  value={visualStyle}
                  onChange={(e) => setVisualStyle(e.target.value)}
                  className="rounded-full border border-[#C6E4F5] bg-[#F5FBFF] px-2.5 py-1 text-[11px] font-semibold text-[#0A4675] outline-none"
                >
                  {VISUAL_STYLES.map((st) => (
                    <option key={st} value={st}>
                      {st}
                    </option>
                  ))}
                </select>
              </div>
              <button
                type="button"
                data-testid="studio-visual-generate-btn"
                disabled={isGeneratingVisual}
                onClick={() => void handleGenerateVisual()}
                className="inline-flex items-center gap-1.5 rounded-full bg-[#007CE0] px-4 py-1.5 text-[11.5px] font-bold text-white transition hover:bg-[#0066CC] disabled:opacity-60"
              >
                {isGeneratingVisual && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                {isGeneratingVisual
                  ? isHindi
                    ? 'बन रहा है...'
                    : 'Generating...'
                  : isHindi
                    ? 'ग्राफ़िक बनाएं'
                    : 'Generate Visual'}
              </button>
            </div>

            {visualError && (
              <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-[11.5px] text-red-700">
                <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                <span>{visualError}</span>
              </div>
            )}

            {visualResult && (
              <div
                data-testid="studio-visual-preview"
                className="space-y-2.5 rounded-xl border border-[#C6E4F5] bg-[#F8FCFF] p-3"
              >
                <div className="overflow-hidden rounded-lg border border-[#DCEEF9] bg-white">
                  <img
                    src={svgToDataUrl(visualResult.svg)}
                    alt={visualResult.title}
                    className="mx-auto max-h-80 w-full object-contain"
                  />
                </div>
                <div className="flex flex-wrap gap-1.5">
                  <button
                    type="button"
                    onClick={() => void handleExportVisual('png')}
                    className="inline-flex items-center gap-1 rounded-full bg-[#007CE0] px-3 py-1.5 text-[11px] font-bold text-white hover:bg-[#0066CC]"
                  >
                    <Download className="h-3.5 w-3.5" /> PNG
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleExportVisual('svg')}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-[11px] font-bold text-[#003C71]"
                  >
                    <Download className="h-3.5 w-3.5" /> SVG
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleExportVisual('share_png')}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-[11px] font-bold text-[#003C71]"
                  >
                    <Share2 className="h-3.5 w-3.5" /> {isHindi ? 'शेयर' : 'Share'}
                  </button>
                  <button
                    type="button"
                    disabled={isSavingDrive}
                    onClick={() => void handleExportVisual('drive_png')}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BCEBD0] bg-[#ECFDF5] px-3 py-1.5 text-[11px] font-bold text-[#065F46] disabled:opacity-60"
                  >
                    <CloudUpload className="h-3.5 w-3.5" /> Drive
                  </button>
                </div>
              </div>
            )}
          </div>
        )}

        {/* Tab 2: Structured Document Builder (PDF / DOCX / Excel) */}
        {studioTab === 'document' && (
          <div className="mt-3 space-y-2.5">
            <p className="text-[11.5px] text-[#376385]">
              {isHindi
                ? 'कोई भी रिपोर्ट, आवेदन पत्र, प्रोजेक्ट प्लान, बजट या चेकलिस्ट बनाएं — एक टैप में PDF, Word (.docx), और Excel (.xlsx) में डाउनलोड या Drive में सेव करें।'
                : 'Build any report, application, letter, project plan, budget, or checklist — export in one tap to PDF, Word (.docx), and Excel (.xlsx), share, or save to Google Drive.'}
            </p>
            <div className="flex flex-wrap gap-1.5">
              {DOC_TYPES.map((dt) => (
                <button
                  key={dt.id}
                  type="button"
                  onClick={() => setDocType(dt.id)}
                  className={`rounded-full border px-2.5 py-1 text-[10.5px] font-bold ${
                    docType === dt.id
                      ? 'border-[#007CE0] bg-[#E5F4FE] text-[#003C71]'
                      : 'border-[#DCEEF9] bg-white text-[#54758A]'
                  }`}
                >
                  {isHindi ? dt.labelHi : dt.label}
                </button>
              ))}
            </div>
            <textarea
              data-testid="studio-doc-prompt"
              value={docPrompt}
              onChange={(e) => setDocPrompt(e.target.value)}
              rows={3}
              placeholder={
                isHindi
                  ? 'उदाहरण: खरीद सीजन के लिए फसल बजट रिपोर्ट और खर्च तालिका बनाएं'
                  : 'Example: Create a seasonal crop budget report with an itemized expense table and action checklist'
              }
              className="w-full rounded-xl border border-[#C6E4F5] bg-[#F5FBFF] px-3 py-2 text-[12.5px] text-[#003C71] outline-none focus:border-[#007CE0]"
            />
            <div className="flex justify-end">
              <button
                type="button"
                data-testid="studio-doc-build-btn"
                disabled={isBuildingDoc}
                onClick={() => void handleBuildDocument()}
                className="inline-flex items-center gap-1.5 rounded-full bg-[#007CE0] px-4 py-1.5 text-[11.5px] font-bold text-white transition hover:bg-[#0066CC] disabled:opacity-60"
              >
                {isBuildingDoc && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                {isBuildingDoc
                  ? isHindi
                    ? 'बन रहा है...'
                    : 'Building...'
                  : isHindi
                    ? 'दस्तावेज़ बनाएं'
                    : 'Build Document'}
              </button>
            </div>

            {docError && (
              <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-[11.5px] text-red-700">
                <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                <span>{docError}</span>
              </div>
            )}

            {docResult && (
              <div
                data-testid="studio-doc-preview"
                className="space-y-2.5 rounded-xl border border-[#C6E4F5] bg-[#F8FCFF] p-3"
              >
                <div>
                  <h4 className="text-[13px] font-extrabold text-[#003C71]">{docResult.title}</h4>
                  {docResult.subtitle && (
                    <p className="text-[11px] text-[#376385]">{docResult.subtitle}</p>
                  )}
                  <p className="mt-0.5 text-[10px] text-[#54758A]">
                    {docResult.sections.length} section(s) · {docResult.tables.length} table(s)
                  </p>
                </div>
                <div className="flex flex-wrap gap-1.5">
                  <button
                    type="button"
                    onClick={() => void handleExportDoc('pdf')}
                    className="inline-flex items-center gap-1 rounded-full bg-[#007CE0] px-3 py-1.5 text-[11px] font-bold text-white hover:bg-[#0066CC]"
                  >
                    <Download className="h-3.5 w-3.5" /> PDF
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleExportDoc('docx')}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-[11px] font-bold text-[#003C71]"
                  >
                    <FileText className="h-3.5 w-3.5 text-[#007CE0]" /> DOCX
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleExportDoc('xlsx')}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BCEBD0] bg-[#ECFDF5] px-3 py-1.5 text-[11px] font-bold text-[#065F46]"
                  >
                    <FileSpreadsheet className="h-3.5 w-3.5" /> Excel
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleExportDoc('share_docx')}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BFE2F6] bg-white px-3 py-1.5 text-[11px] font-bold text-[#003C71]"
                  >
                    <Share2 className="h-3.5 w-3.5" /> {isHindi ? 'शेयर' : 'Share'}
                  </button>
                  <button
                    type="button"
                    disabled={isSavingDrive}
                    onClick={() => void handleSaveDocPdfToDrive()}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BCEBD0] bg-[#ECFDF5] px-3 py-1.5 text-[11px] font-bold text-[#065F46] disabled:opacity-60"
                  >
                    <CloudUpload className="h-3.5 w-3.5" /> PDF → Drive
                  </button>
                  <button
                    type="button"
                    disabled={isSavingDrive}
                    onClick={() => void handleExportDoc('drive_docx')}
                    className="inline-flex items-center gap-1 rounded-full border border-[#BCEBD0] bg-[#ECFDF5] px-3 py-1.5 text-[11px] font-bold text-[#065F46] disabled:opacity-60"
                  >
                    <CloudUpload className="h-3.5 w-3.5" /> DOCX → Drive
                  </button>
                </div>
                <div className="max-h-56 space-y-2 overflow-y-auto rounded-lg border border-[#DCEEF9] bg-white p-2.5 text-[11.5px] text-[#0F2F4C]">
                  {docResult.sections.map((sec, idx) => (
                    <div key={`sec_${idx}`}>
                      {sec.heading && (
                        <div className="font-bold text-[#003C71]">{sec.heading}</div>
                      )}
                      {sec.paragraphs.map((p, pIdx) => (
                        <p key={`p_${pIdx}`} className="mt-0.5 leading-relaxed">
                          {p}
                        </p>
                      ))}
                      {sec.bullets.length > 0 && (
                        <ul className="mt-1 list-disc pl-4">
                          {sec.bullets.map((b, bIdx) => (
                            <li key={`b_${bIdx}`}>{b}</li>
                          ))}
                        </ul>
                      )}
                    </div>
                  ))}
                  {docResult.tables.map((t, tIdx) => (
                    <div key={`tbl_${tIdx}`} className="overflow-x-auto pt-1">
                      {t.title && <div className="mb-1 font-bold text-[#003C71]">{t.title}</div>}
                      <table className="w-full border-collapse text-[10.5px]">
                        {t.headers.length > 0 && (
                          <thead>
                            <tr className="bg-[#E3F3FD]">
                              {t.headers.map((h, hIdx) => (
                                <th
                                  key={`h_${hIdx}`}
                                  className="border border-[#BFE2F6] px-1.5 py-1 text-left font-bold text-[#003C71]"
                                >
                                  {h}
                                </th>
                              ))}
                            </tr>
                          </thead>
                        )}
                        <tbody>
                          {t.rows.map((r, rIdx) => (
                            <tr key={`r_${rIdx}`}>
                              {r.map((cell, cIdx) => (
                                <td
                                  key={`c_${cIdx}`}
                                  className="border border-[#DCEEF9] px-1.5 py-1"
                                >
                                  {cell}
                                </td>
                              ))}
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}

        {/* Tab 3: Honest Raster Photo/Video Status */}
        {studioTab === 'media' && (
          <div className="mt-3 space-y-2">
            <div className="flex items-start gap-2 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2.5 text-[11.5px] text-amber-900">
              <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              <span>
                {capabilities?.imageGeneration?.reason ||
                  (isHindi
                    ? 'फ़ोटोरियलिस्टिक इमेज/वीडियो जनरेशन के लिए पेड Gemini मीडिया API कुंजी आवश्यक है (जो अभी सक्रिय नहीं है)। मुफ़्त Vector/Diagram SVG→PNG डिज़ाइनर और PDF/DOCX/Excel बिल्डर पूरी तरह सक्रिय हैं!'
                    : 'Photorealistic raster image/video generation requires a paid Gemini media API key (not enabled). Free Vector / Diagram SVG→PNG Designer and PDF/DOCX/Excel Document Builder are active!')}
              </span>
            </div>
            <button
              type="button"
              onClick={() => setStudioTab('visual')}
              className="rounded-full bg-[#007CE0] px-4 py-1.5 text-[11.5px] font-bold text-white hover:bg-[#0066CC]"
            >
              {isHindi ? 'Vector ग्राफ़िक डिज़ाइनर खोलें' : 'Open Vector Designer (SVG/PNG)'}
            </button>
          </div>
        )}

        <p className="mt-2.5 text-[10.5px] text-[#54758A]">
          {isHindi
            ? 'नोट: कभी भी नकली सरकारी नकल, मुहर, या हस्ताक्षर जनरेट न करें।'
            : 'Safety note: Never generate fake official Jamabandi records, government seals, or signatures.'}
        </p>
      </div>
    </div>
  );
}
