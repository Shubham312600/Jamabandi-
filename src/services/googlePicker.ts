import type { PickedDriveFile } from '../utils/cloudValidation.ts';

declare global {
  interface Window {
    gapi?: {
      load: (api: string, config: { callback: () => void; onerror?: () => void }) => void;
    };
    google?: {
      picker?: {
        ViewId: {
          DOCS: string;
          DOCUMENTS: string;
          PDFS: string;
        };
        Action: {
          PICKED: string;
          CANCEL: string;
        };
        DocsView: new (viewId?: string) => {
          setIncludeFolders: (include: boolean) => any;
          setSelectFolderEnabled: (enabled: boolean) => any;
          setMimeTypes: (mimeTypes: string) => any;
        };
        DocsUploadView: new () => any;
        PickerBuilder: new () => {
          addView: (view: any) => any;
          setOAuthToken: (token: string) => any;
          setCallback: (cb: (data: any) => void) => any;
          setOrigin: (origin: string) => any;
          setTitle: (title: string) => any;
          build: () => { setVisible: (visible: boolean) => void };
        };
      };
    };
  }
}

let pickerScriptPromise: Promise<void> | null = null;

export function loadGooglePickerApi(): Promise<void> {
  if (typeof window === 'undefined') {
    return Promise.reject(new Error('Google Picker is only available in the browser.'));
  }
  if (window.google?.picker) {
    return Promise.resolve();
  }
  if (pickerScriptPromise) {
    return pickerScriptPromise;
  }

  pickerScriptPromise = new Promise<void>((resolve, reject) => {
    const loadPickerModule = () => {
      if (!window.gapi) {
        pickerScriptPromise = null;
        reject(new Error('Google API loader did not initialize.'));
        return;
      }
      window.gapi.load('picker', {
        callback: () => {
          if (window.google?.picker) {
            resolve();
          } else {
            pickerScriptPromise = null;
            reject(new Error('Google Picker module failed to load.'));
          }
        },
        onerror: () => {
          pickerScriptPromise = null;
          reject(new Error('Unable to load Google Picker. Please check your connection and try again.'));
        },
      });
    };

    if (window.gapi) {
      loadPickerModule();
      return;
    }

    const existing = document.querySelector('script[src="https://apis.google.com/js/api.js"]');
    if (existing) {
      existing.addEventListener('load', loadPickerModule, { once: true });
      existing.addEventListener(
        'error',
        () => {
          pickerScriptPromise = null;
          reject(new Error('Failed to load Google API script.'));
        },
        { once: true },
      );
      return;
    }

    const script = document.createElement('script');
    script.src = 'https://apis.google.com/js/api.js';
    script.async = true;
    script.defer = true;
    script.onload = loadPickerModule;
    script.onerror = () => {
      pickerScriptPromise = null;
      reject(new Error('Failed to load Google API script.'));
    };
    document.head.appendChild(script);
  });

  return pickerScriptPromise;
}

export async function openGoogleDrivePicker(params: {
  accessToken: string;
  title?: string;
  onPicked: (files: PickedDriveFile[]) => void;
  onCancel?: () => void;
}): Promise<void> {
  await loadGooglePickerApi();
  const pickerNs = window.google?.picker;
  if (!pickerNs) {
    throw new Error('Google Picker is unavailable right now.');
  }

  const pickerOrigin =
    window.location.ancestorOrigins && window.location.ancestorOrigins.length > 0
      ? window.location.ancestorOrigins[window.location.ancestorOrigins.length - 1]
      : window.location.origin;

  const builder = new pickerNs.PickerBuilder()
    .addView(pickerNs.ViewId.DOCS)
    .addView(new pickerNs.DocsUploadView())
    .setOAuthToken(params.accessToken)
    .setOrigin(pickerOrigin)
    .setTitle(params.title ?? 'Select land record file from Google Drive')
    .setCallback((data: any) => {
      if (data?.action === pickerNs.Action.PICKED && Array.isArray(data.docs)) {
        const picked: PickedDriveFile[] = data.docs
          .filter((d: any) => d && typeof d.id === 'string')
          .map((d: any) => ({
            id: String(d.id),
            name: String(d.name ?? 'Drive File'),
            mimeType: String(d.mimeType ?? 'application/octet-stream'),
            url: typeof d.url === 'string' ? d.url : '',
            sizeBytes: typeof d.sizeBytes === 'number' ? d.sizeBytes : null,
            pickedAtMillis: Date.now(),
          }));
        if (picked.length > 0) {
          params.onPicked(picked);
        }
      } else if (data?.action === pickerNs.Action.CANCEL) {
        params.onCancel?.();
      }
    });

  // Deliberately NO developer key per workspace-integration picker pattern
  const picker = builder.build();
  picker.setVisible(true);
}
