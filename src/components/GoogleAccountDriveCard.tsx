import { useRef, useState } from 'react';
import type { User } from 'firebase/auth';
import {
  AlertTriangle,
  Cloud,
  ExternalLink,
  FileText,
  FolderOpen,
  FolderSearch,
  HardDrive,
  LogOut,
  RefreshCw,
  Trash2,
  Upload,
} from 'lucide-react';
import type { AppLanguage } from '../shared/types.ts';
import type { PickedDriveFile } from '../utils/cloudValidation.ts';
import {
  DRIVE_FOLDER_NAME,
  formatDriveBytes,
  getInMemoryDriveToken,
  type DriveFileItem,
} from '../services/googleAuthDrive.ts';

interface GoogleAccountDriveCardProps {
  language: AppLanguage;
  user: User | null;
  isCheckingAuth: boolean;
  isSigningIn: boolean;
  authNotice: string | null;
  driveFiles: DriveFileItem[];
  pickedDriveFiles: PickedDriveFile[];
  isLoadingFiles: boolean;
  driveError: string | null;
  isUploading: boolean;
  isOpeningPicker: boolean;
  isSyncingCloud: boolean;
  cloudSyncStatus: string | null;
  cloudSyncError: string | null;
  onSignIn: () => Promise<void>;
  onSignOut: () => Promise<void>;
  onRefreshFiles: () => Promise<void>;
  onUploadFile: (file: File) => Promise<void>;
  onDeleteFile: (fileId: string) => Promise<void>;
  onOpenPicker: () => Promise<void>;
  onRemovePickedFile: (linkId: string) => Promise<void>;
  onSyncCloudNow: () => Promise<void>;
}

function GoogleSignInButton({
  label,
  disabled,
  onClick,
}: {
  label: string;
  disabled: boolean;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      data-testid="google-signin-btn"
      disabled={disabled}
      onClick={onClick}
      className="inline-flex h-10 items-center justify-center gap-3 rounded-lg border border-[#747775]/40 bg-white px-4 text-sm font-medium text-[#1f1f1f] shadow-sm transition-colors hover:bg-[#f8f9fa] disabled:cursor-not-allowed disabled:opacity-60"
    >
      <svg
        version="1.1"
        xmlns="http://www.w3.org/2000/svg"
        viewBox="0 0 48 48"
        className="h-4 w-4 shrink-0"
        aria-hidden="true"
      >
        <path
          fill="#EA4335"
          d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
        />
        <path
          fill="#4285F4"
          d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
        />
        <path
          fill="#FBBC05"
          d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
        />
        <path
          fill="#34A853"
          d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
        />
        <path fill="none" d="M0 0h48v48H0z" />
      </svg>
      <span>{label}</span>
    </button>
  );
}

export function GoogleAccountDriveCard({
  language,
  user,
  isCheckingAuth,
  isSigningIn,
  authNotice,
  driveFiles,
  pickedDriveFiles,
  isLoadingFiles,
  driveError,
  isUploading,
  isOpeningPicker,
  isSyncingCloud,
  cloudSyncStatus,
  cloudSyncError,
  onSignIn,
  onSignOut,
  onRefreshFiles,
  onUploadFile,
  onDeleteFile,
  onOpenPicker,
  onRemovePickedFile,
  onSyncCloudNow,
}: GoogleAccountDriveCardProps) {
  const isHi = language === 'hi';
  const isDriveConnected = Boolean(user && getInMemoryDriveToken());
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<DriveFileItem | null>(null);
  const [confirmRemovePicked, setConfirmRemovePicked] = useState<PickedDriveFile | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const handleConfirmDelete = async () => {
    if (!confirmDelete) return;
    setIsDeleting(true);
    try {
      await onDeleteFile(confirmDelete.id);
      setConfirmDelete(null);
    } finally {
      setIsDeleting(false);
    }
  };

  const handleConfirmRemovePicked = async () => {
    if (!confirmRemovePicked) return;
    setIsDeleting(true);
    try {
      await onRemovePickedFile(confirmRemovePicked.id);
      setConfirmRemovePicked(null);
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <section
      id="account-drive"
      data-testid="google-drive-card"
      className="rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5"
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex items-start gap-3">
          <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg border border-[var(--color-outline)] bg-[var(--color-primary-container)] text-[var(--color-primary)]">
            <HardDrive className="h-5 w-5" aria-hidden="true" />
          </span>
          <div>
            <h2 className="font-display text-base font-semibold text-[var(--color-on-surface)]">
              {isHi
                ? 'Google खाता, क्लाउड सिंक और ड्राइव पिकर'
                : 'Google Account, Cloud Sync & Drive Picker'}
            </h2>
            <p className="mt-0.5 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
              {isHi
                ? `अपने Google खाते से साइन इन करें ताकि जमाबंदी रिकॉर्ड मेटाडेटा Firebase में सिंक हो, PDF फ़ाइलें Google Drive के "${DRIVE_FOLDER_NAME}" फ़ोल्डर में सहेजी जाएं और Google Picker से मौजूदा फ़ाइलें चुनी जा सकें।`
                : `Sign in with Google to sync saved land record metadata with Firebase, back up PDFs to "${DRIVE_FOLDER_NAME}" in Google Drive, and select existing files with Google Picker.`}
            </p>
          </div>
        </div>
      </div>

      {isCheckingAuth ? (
        <div className="mt-4 h-12 animate-pulse rounded-lg bg-[var(--color-background)]" />
      ) : !user ? (
        <div className="mt-4 rounded-lg border border-[var(--color-outline-variant)] bg-[var(--color-background)] p-4">
          <p className="mb-3 text-xs text-[var(--color-on-surface-variant)]">
            {isHi
              ? 'साइन इन करने पर Google Drive फ़ाइलों, Google Picker चयन और आपके व्यक्तिगत Firebase क्लाउड सिंक की सुविधा मिलती है। टोकन केवल मेमोरी में रहता है और साइन आउट करते ही हट जाता है।'
              : 'Signing in unlocks Google Drive backups, the Google Picker file selector, and your private Firebase cloud sync. Tokens stay in memory only and clear immediately when you sign out.'}
          </p>
          <GoogleSignInButton
            label={
              isSigningIn
                ? isHi
                  ? 'साइन इन हो रहा है...'
                  : 'Signing in...'
                : isHi
                  ? 'Google से साइन इन करें'
                  : 'Sign in with Google'
            }
            disabled={isSigningIn}
            onClick={() => void onSignIn()}
          />
          {authNotice && (
            <p className="mt-2.5 flex items-center gap-1.5 text-xs text-red-600 dark:text-red-400">
              <AlertTriangle className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              <span>{authNotice}</span>
            </p>
          )}
        </div>
      ) : (
        <div className="mt-4 space-y-4">
          {/* Verified Signed-in User Bar */}
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)] p-3">
            <div className="flex min-w-0 items-center gap-3">
              {user.photoURL ? (
                <img
                  src={user.photoURL}
                  alt={user.displayName || user.email || 'Account'}
                  referrerPolicy="no-referrer"
                  className="h-9 w-9 shrink-0 rounded-full border border-[var(--color-outline)] object-cover"
                />
              ) : (
                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[var(--color-primary)] text-sm font-bold text-white">
                  {(user.email || user.displayName || 'U').slice(0, 1).toUpperCase()}
                </span>
              )}
              <div className="min-w-0">
                <p className="truncate text-sm font-semibold text-[var(--color-on-surface)]">
                  {user.displayName || (isHi ? 'Google उपयोगकर्ता' : 'Google Account')}
                </p>
                <p
                  className="truncate text-xs text-[var(--color-on-surface-variant)]"
                  data-testid="signed-in-email"
                >
                  {user.email}
                </p>
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                data-testid="firebase-sync-now-btn"
                disabled={isSyncingCloud}
                onClick={() => void onSyncCloudNow()}
                className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 text-xs font-semibold text-[var(--color-on-surface)] hover:border-[var(--color-primary)] disabled:opacity-60"
              >
                <Cloud
                  className={`h-3.5 w-3.5 text-[var(--color-primary)] ${isSyncingCloud ? 'animate-pulse' : ''}`}
                  aria-hidden="true"
                />
                {isSyncingCloud
                  ? isHi
                    ? 'सिंक हो रहा है...'
                    : 'Syncing...'
                  : isHi
                    ? 'क्लाउड सिंक'
                    : 'Sync Cloud'}
              </button>
              <button
                type="button"
                onClick={() => void onSignOut()}
                className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 text-xs font-semibold text-[var(--color-on-surface)] hover:border-red-400 hover:text-red-600"
              >
                <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                {isHi ? 'साइन आउट' : 'Sign Out'}
              </button>
            </div>
          </div>

          {(cloudSyncStatus || cloudSyncError) && (
            <div
              className={`rounded-lg border px-3 py-2 text-xs ${
                cloudSyncError
                  ? 'border-red-400/50 bg-red-500/10 text-red-700 dark:text-red-300'
                  : 'border-[var(--color-outline-variant)] bg-[var(--color-background)] text-[var(--color-on-surface-variant)]'
              }`}
              data-testid="cloud-sync-feedback"
            >
              {cloudSyncError || cloudSyncStatus}
            </div>
          )}

          {/* Drive Toolbar */}
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--color-on-surface)]">
                <FolderOpen className="h-4 w-4 text-[var(--color-primary)]" aria-hidden="true" />
                <span>{DRIVE_FOLDER_NAME}</span>
              </div>
              <span
                data-testid="google-drive-status-badge"
                className={`inline-flex items-center rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                  isDriveConnected
                    ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300'
                    : 'bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300'
                }`}
              >
                {isDriveConnected
                  ? isHi
                    ? 'Drive कनेक्ट है'
                    : 'Drive Connected'
                  : isHi
                    ? 'Drive कनेक्ट नहीं'
                    : 'Drive Not Connected'}
              </span>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <input
                ref={fileInputRef}
                type="file"
                accept=".pdf,.docx,.xlsx,.svg,.png,.jpg,.jpeg,.txt,.csv,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,image/svg+xml,image/png,image/jpeg,text/plain,text/csv"
                className="hidden"
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  e.target.value = '';
                  if (file) void onUploadFile(file);
                }}
              />
              <button
                type="button"
                data-testid="google-picker-btn"
                disabled={isOpeningPicker}
                onClick={() => void onOpenPicker()}
                className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-[var(--color-primary)] bg-[var(--color-surface)] px-3 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-primary-container)] disabled:opacity-60"
              >
                <FolderSearch className="h-3.5 w-3.5" aria-hidden="true" />
                {isOpeningPicker
                  ? isHi
                    ? 'खुल रहा है...'
                    : 'Opening Picker...'
                  : isHi
                    ? 'Drive से चुनें'
                    : 'Pick from Drive'}
              </button>
              <button
                type="button"
                disabled={isUploading}
                onClick={() => fileInputRef.current?.click()}
                className="inline-flex h-8 items-center gap-1.5 rounded-lg bg-[var(--color-primary)] px-3 text-xs font-semibold text-white hover:opacity-90 disabled:opacity-60"
              >
                <Upload className="h-3.5 w-3.5" aria-hidden="true" />
                {isUploading
                  ? isHi
                    ? 'अपलोड हो रहा है...'
                    : 'Uploading...'
                  : isHi
                    ? 'फ़ाइल अपलोड करें'
                    : 'Upload to Drive'}
              </button>
              <button
                type="button"
                disabled={isLoadingFiles}
                onClick={() => void onRefreshFiles()}
                className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-[var(--color-outline)] bg-[var(--color-surface)] px-3 text-xs font-semibold text-[var(--color-on-surface)] hover:border-[var(--color-primary)] disabled:opacity-60"
              >
                <RefreshCw
                  className={`h-3.5 w-3.5 ${isLoadingFiles ? 'animate-spin' : ''}`}
                  aria-hidden="true"
                />
                {isHi ? 'रिफ़्रेश' : 'Refresh'}
              </button>
            </div>
          </div>

          {driveError && (
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-red-400/50 bg-red-500/10 px-3 py-2 text-xs text-red-700 dark:text-red-300">
              <span className="flex items-center gap-1.5">
                <AlertTriangle className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                {driveError}
              </span>
              <button
                type="button"
                onClick={() => void onSignIn()}
                className="font-semibold underline"
              >
                {isHi ? 'पुनः साइन इन करें' : 'Reconnect'}
              </button>
            </div>
          )}

          {/* Picked Files from Google Picker (stored in Firestore) */}
          {pickedDriveFiles.length > 0 && (
            <div className="space-y-2" data-testid="picked-drive-files-list">
              <h3 className="text-xs font-semibold text-[var(--color-on-surface)]">
                {isHi ? 'Google Picker से चुनी गई फ़ाइलें' : 'Selected via Google Picker'}
              </h3>
              <div className="divide-y divide-[var(--color-outline-variant)] rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)]">
                {pickedDriveFiles.map((file) => (
                  <div
                    key={file.id}
                    className="flex flex-wrap items-center justify-between gap-2 px-3 py-2.5 text-xs"
                  >
                    <div className="flex min-w-0 items-center gap-2.5">
                      <FolderSearch
                        className="h-4 w-4 shrink-0 text-[var(--color-secondary)]"
                        aria-hidden="true"
                      />
                      <div className="min-w-0">
                        <p className="truncate font-semibold text-[var(--color-on-surface)]">
                          {file.name}
                        </p>
                        <p className="text-[11px] text-[var(--color-on-surface-variant)]">
                          {formatDriveBytes(file.sizeBytes ?? null)} ·{' '}
                          {new Date(file.pickedAtMillis).toLocaleDateString()}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center gap-1.5">
                      {file.url && (
                        <a
                          href={file.url}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex h-7 items-center gap-1 rounded-md border border-[var(--color-outline)] bg-[var(--color-surface)] px-2 text-[11px] font-semibold text-[var(--color-on-surface)] hover:border-[var(--color-primary)]"
                        >
                          <ExternalLink className="h-3 w-3" aria-hidden="true" />
                          {isHi ? 'खोलें' : 'Open'}
                        </a>
                      )}
                      <button
                        type="button"
                        onClick={() => setConfirmRemovePicked(file)}
                        className="inline-flex h-7 items-center gap-1 rounded-md border border-[var(--color-outline)] bg-[var(--color-surface)] px-2 text-[11px] font-semibold text-red-600 hover:border-red-400"
                        aria-label={`Remove linked file ${file.name}`}
                      >
                        <Trash2 className="h-3 w-3" aria-hidden="true" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Real Drive File List */}
          {isLoadingFiles ? (
            <div className="space-y-2">
              <div className="h-11 animate-pulse rounded-lg bg-[var(--color-background)]" />
              <div className="h-11 animate-pulse rounded-lg bg-[var(--color-background)]" />
            </div>
          ) : driveFiles.length === 0 ? (
            <div className="rounded-lg border border-dashed border-[var(--color-outline)] bg-[var(--color-background)] px-4 py-6 text-center text-xs text-[var(--color-on-surface-variant)]">
              {isHi
                ? `"${DRIVE_FOLDER_NAME}" फ़ोल्डर में अभी कोई फ़ाइल सहेजी नहीं गई है। Smart Fetch, PDF अपलोड या Google Picker से शुरुआत करें।`
                : `No files saved in "${DRIVE_FOLDER_NAME}" yet. Use Upload PDF to Drive, Pick from Drive, or Save to Drive from Smart Fetch results.`}
            </div>
          ) : (
            <div className="divide-y divide-[var(--color-outline-variant)] rounded-lg border border-[var(--color-outline)] bg-[var(--color-background)]">
              {driveFiles.map((file) => (
                <div
                  key={file.id}
                  className="flex flex-wrap items-center justify-between gap-2 px-3 py-2.5 text-xs"
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <FileText
                      className="h-4 w-4 shrink-0 text-[var(--color-primary)]"
                      aria-hidden="true"
                    />
                    <div className="min-w-0">
                      <p className="truncate font-semibold text-[var(--color-on-surface)]">
                        {file.name}
                      </p>
                      <p className="text-[11px] text-[var(--color-on-surface-variant)]">
                        {formatDriveBytes(file.sizeBytes)}
                        {file.modifiedTime
                          ? ` · ${new Date(file.modifiedTime).toLocaleDateString()}`
                          : ''}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-1.5">
                    {file.webViewLink && (
                      <a
                        href={file.webViewLink}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="inline-flex h-7 items-center gap-1 rounded-md border border-[var(--color-outline)] bg-[var(--color-surface)] px-2 text-[11px] font-semibold text-[var(--color-on-surface)] hover:border-[var(--color-primary)]"
                      >
                        <ExternalLink className="h-3 w-3" aria-hidden="true" />
                        {isHi ? 'खोलें' : 'Open'}
                      </a>
                    )}
                    <button
                      type="button"
                      onClick={() => setConfirmDelete(file)}
                      className="inline-flex h-7 items-center gap-1 rounded-md border border-[var(--color-outline)] bg-[var(--color-surface)] px-2 text-[11px] font-semibold text-red-600 hover:border-red-400"
                      aria-label={`Delete ${file.name}`}
                    >
                      <Trash2 className="h-3 w-3" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Mandatory Confirmation Modal before Deleting Drive Files */}
      {confirmDelete && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
        >
          <div className="w-full max-w-sm rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-xl">
            <h3 className="font-display text-base font-semibold text-[var(--color-on-surface)]">
              {isHi ? 'Google Drive से फ़ाइल हटाएं?' : 'Delete file from Google Drive?'}
            </h3>
            <p className="mt-2 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
              {isHi
                ? `क्या आप वाकई "${confirmDelete.name}" को Google Drive से हटाना चाहते हैं? यह क्रिया पूर्ववत नहीं की जा सकती।`
                : `Are you sure you want to permanently delete "${confirmDelete.name}" from Google Drive? This cannot be undone.`}
            </p>
            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                disabled={isDeleting}
                onClick={() => setConfirmDelete(null)}
                className="h-8 rounded-lg border border-[var(--color-outline)] px-3 text-xs font-semibold text-[var(--color-on-surface)]"
              >
                {isHi ? 'रद्द करें' : 'Cancel'}
              </button>
              <button
                type="button"
                disabled={isDeleting}
                onClick={() => void handleConfirmDelete()}
                className="h-8 rounded-lg bg-red-600 px-3 text-xs font-semibold text-white hover:bg-red-700 disabled:opacity-60"
              >
                {isDeleting
                  ? isHi
                    ? 'हटाया जा रहा है...'
                    : 'Deleting...'
                  : isHi
                    ? 'हटाएं'
                    : 'Delete'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Mandatory Confirmation Modal before Removing Picked File Link from Cloud */}
      {confirmRemovePicked && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
        >
          <div className="w-full max-w-sm rounded-xl border border-[var(--color-outline)] bg-[var(--color-surface)] p-5 shadow-xl">
            <h3 className="font-display text-base font-semibold text-[var(--color-on-surface)]">
              {isHi ? 'लिंक की गई फ़ाइल हटाएं?' : 'Remove linked Drive file?'}
            </h3>
            <p className="mt-2 text-xs leading-relaxed text-[var(--color-on-surface-variant)]">
              {isHi
                ? `"${confirmRemovePicked.name}" का लिंक इस ऐप से हटाया जाएगा (मूल फ़ाइल Google Drive में सुरक्षित रहेगी)।`
                : `This removes "${confirmRemovePicked.name}" from your saved Picker list in this app. Your original file in Google Drive will not be deleted.`}
            </p>
            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                disabled={isDeleting}
                onClick={() => setConfirmRemovePicked(null)}
                className="h-8 rounded-lg border border-[var(--color-outline)] px-3 text-xs font-semibold text-[var(--color-on-surface)]"
              >
                {isHi ? 'रद्द करें' : 'Cancel'}
              </button>
              <button
                type="button"
                disabled={isDeleting}
                onClick={() => void handleConfirmRemovePicked()}
                className="h-8 rounded-lg bg-red-600 px-3 text-xs font-semibold text-white hover:bg-red-700 disabled:opacity-60"
              >
                {isDeleting
                  ? isHi
                    ? 'हटाया जा रहा है...'
                    : 'Removing...'
                  : isHi
                    ? 'हटाएं'
                    : 'Remove'}
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
