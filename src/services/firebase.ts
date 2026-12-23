import { getApp, getApps, initializeApp } from 'firebase/app';
import { getAuth } from 'firebase/auth';
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocFromServer,
  getDocs,
  getFirestore,
  limit,
  query,
  serverTimestamp,
  setDoc,
  where,
} from 'firebase/firestore';
import firebaseConfig from '../../firebase-applet-config.json';
import type { PlotPreset, SavedRecord } from '../shared/types.ts';
import type { AppPreferences } from '../utils/storage.ts';
import {
  sanitizeCloudId,
  sanitizePickedDriveFileForCloud,
  sanitizePlotPresetForCloud,
  sanitizePreferencesForCloud,
  sanitizeRecordMetaForCloud,
  type PickedDriveFile,
} from '../utils/cloudValidation.ts';

export enum OperationType {
  CREATE = 'create',
  UPDATE = 'update',
  DELETE = 'delete',
  LIST = 'list',
  GET = 'get',
  WRITE = 'write',
}

export interface FirestoreErrorInfo {
  error: string;
  operationType: OperationType;
  path: string | null;
  authInfo: {
    userId?: string | null;
    email?: string | null;
    emailVerified?: boolean | null;
    isAnonymous?: boolean | null;
    tenantId?: string | null;
    providerInfo?: {
      providerId?: string | null;
      email?: string | null;
    }[];
  };
}

export const firebaseApp = getApps().length > 0 ? getApp() : initializeApp(firebaseConfig);
export const auth = getAuth(firebaseApp);
export const db = getFirestore(firebaseApp, firebaseConfig.firestoreDatabaseId);

export function handleFirestoreError(
  error: unknown,
  operationType: OperationType,
  path: string | null,
): never {
  const errInfo: FirestoreErrorInfo = {
    error: error instanceof Error ? error.message : String(error),
    authInfo: {
      userId: auth.currentUser?.uid,
      email: auth.currentUser?.email,
      emailVerified: auth.currentUser?.emailVerified,
      isAnonymous: auth.currentUser?.isAnonymous,
      tenantId: auth.currentUser?.tenantId,
      providerInfo:
        auth.currentUser?.providerData?.map((provider) => ({
          providerId: provider.providerId,
          email: provider.email,
        })) || [],
    },
    operationType,
    path,
  };
  console.error('Firestore Error: ', JSON.stringify(errInfo));
  throw new Error(JSON.stringify(errInfo));
}

let connectionTested = false;

export async function testFirestoreConnection(): Promise<boolean> {
  if (connectionTested) return true;
  connectionTested = true;
  try {
    await getDocFromServer(doc(db, 'test', 'connection'));
    return true;
  } catch (error) {
    if (error instanceof Error && error.message.includes('the client is offline')) {
      console.error('Please check your Firebase configuration.');
      return false;
    }
    // Permission denied confirms the Firestore backend is reachable and rules are enforced.
    return true;
  }
}

export function isQuotaExceededError(err: unknown): boolean {
  const msg = err instanceof Error ? err.message : String(err);
  return msg.toLowerCase().includes('quota exceeded') || msg.toLowerCase().includes('resource-exhausted');
}

export async function loadCloudPreferences(userId: string): Promise<Partial<AppPreferences> | null> {
  const uid = sanitizeCloudId(userId, 'user');
  const path = `users/${uid}/preferences/settings`;
  try {
    const snap = await getDoc(doc(db, 'users', uid, 'preferences', 'settings'));
    if (!snap.exists()) return null;
    const data = snap.data();
    return {
      language: data.language === 'hi' ? 'hi' : 'en',
      theme: data.theme === 'dark' ? 'dark' : 'light',
      desktopViewport: Boolean(data.desktopViewport),
      webPortalEnabled: Boolean(data.webPortalEnabled),
      syncTokenTimerSeconds:
        typeof data.syncTokenTimerSeconds === 'number' ? data.syncTokenTimerSeconds : 0,
      autoFallbackSnapshot: Boolean(data.autoFallbackSnapshot),
      autoQueueOnTraffic: Boolean(data.autoQueueOnTraffic),
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.GET, path);
  }
}

export async function saveCloudPreferences(userId: string, prefs: AppPreferences): Promise<void> {
  const uid = sanitizeCloudId(userId, 'user');
  const path = `users/${uid}/preferences/settings`;
  const ref = doc(db, 'users', uid, 'preferences', 'settings');
  try {
    const payload = sanitizePreferencesForCloud(uid, prefs);
    const existing = await getDoc(ref);
    if (existing.exists()) {
      await setDoc(
        ref,
        {
          ...payload,
          createdAt: existing.data().createdAt ?? serverTimestamp(),
          updatedAt: serverTimestamp(),
        },
        { merge: false },
      );
    } else {
      await setDoc(ref, {
        ...payload,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export async function listCloudRecords(userId: string): Promise<SavedRecord[]> {
  const uid = sanitizeCloudId(userId, 'user');
  const path = `users/${uid}/records`;
  try {
    const q = query(collection(db, 'users', uid, 'records'), where('ownerId', '==', uid), limit(100));
    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        id: String(data.id ?? d.id),
        title: String(data.title ?? 'Jamabandi Record'),
        recordType: data.recordType,
        district: String(data.district ?? ''),
        tehsil: String(data.tehsil ?? ''),
        village: String(data.village ?? ''),
        khewatNumber: String(data.khewatNumber ?? ''),
        khasraNumber: String(data.khasraNumber ?? ''),
        ownerName: String(data.ownerName ?? ''),
        sourceUrl: String(data.sourceUrl ?? ''),
        fileSizeBytes: Number(data.fileSizeBytes ?? 0),
        savedAtMillis: Number(data.savedAtMillis ?? Date.now()),
        folder: data.folder ?? undefined,
        isFavorite: Boolean(data.isFavorite),
        notes: data.notes ?? undefined,
        tags: Array.isArray(data.tags) ? data.tags.map(String) : undefined,
        trashedAtMillis:
          typeof data.trashedAtMillis === 'number' ? data.trashedAtMillis : null,
      } as SavedRecord;
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveCloudRecordMeta(
  userId: string,
  record: SavedRecord,
  driveMeta?: { fileId?: string; webViewLink?: string },
): Promise<void> {
  const uid = sanitizeCloudId(userId, 'user');
  const payload = sanitizeRecordMetaForCloud(uid, record, driveMeta);
  const path = `users/${uid}/records/${payload.id}`;
  const ref = doc(db, 'users', uid, 'records', payload.id);
  try {
    const existing = await getDoc(ref);
    if (existing.exists()) {
      await setDoc(ref, {
        ...payload,
        createdAt: existing.data().createdAt ?? serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } else {
      await setDoc(ref, {
        ...payload,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export async function deleteCloudRecordMeta(userId: string, recordId: string): Promise<void> {
  const uid = sanitizeCloudId(userId, 'user');
  const rid = sanitizeCloudId(recordId, 'rec');
  const path = `users/${uid}/records/${rid}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'records', rid));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

export async function listCloudPresets(userId: string): Promise<PlotPreset[]> {
  const uid = sanitizeCloudId(userId, 'user');
  const path = `users/${uid}/presets`;
  try {
    const q = query(collection(db, 'users', uid, 'presets'), where('ownerId', '==', uid), limit(50));
    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        id: String(data.id ?? d.id),
        label: String(data.label ?? 'Saved Plot'),
        district: String(data.district ?? ''),
        tehsil: String(data.tehsil ?? ''),
        village: String(data.village ?? ''),
        khewatNumber: String(data.khewatNumber ?? ''),
        khasraNumber: String(data.khasraNumber ?? ''),
        ownerName: String(data.ownerName ?? ''),
        createdAtMillis: Number(data.createdAtMillis ?? Date.now()),
      };
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveCloudPreset(userId: string, preset: PlotPreset): Promise<void> {
  const uid = sanitizeCloudId(userId, 'user');
  const payload = sanitizePlotPresetForCloud(uid, preset);
  const path = `users/${uid}/presets/${payload.id}`;
  const ref = doc(db, 'users', uid, 'presets', payload.id);
  try {
    const existing = await getDoc(ref);
    await setDoc(ref, {
      ...payload,
      createdAt: existing.exists()
        ? (existing.data().createdAt ?? serverTimestamp())
        : serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export async function listCloudPickedDriveFiles(userId: string): Promise<PickedDriveFile[]> {
  const uid = sanitizeCloudId(userId, 'user');
  const path = `users/${uid}/driveLinks`;
  try {
    const q = query(
      collection(db, 'users', uid, 'driveLinks'),
      where('ownerId', '==', uid),
      limit(50),
    );
    const snap = await getDocs(q);
    return snap.docs
      .map((d) => {
        const data = d.data();
        return {
          id: String(data.id ?? d.id),
          name: String(data.name ?? 'Drive File'),
          mimeType: String(data.mimeType ?? 'application/octet-stream'),
          url: String(data.url ?? ''),
          sizeBytes: typeof data.sizeBytes === 'number' ? data.sizeBytes : null,
          pickedAtMillis: Number(data.pickedAtMillis ?? Date.now()),
        };
      })
      .sort((a, b) => b.pickedAtMillis - a.pickedAtMillis);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveCloudPickedDriveFile(
  userId: string,
  file: PickedDriveFile,
): Promise<PickedDriveFile> {
  const uid = sanitizeCloudId(userId, 'user');
  const payload = sanitizePickedDriveFileForCloud(uid, file);
  const path = `users/${uid}/driveLinks/${payload.id}`;
  const ref = doc(db, 'users', uid, 'driveLinks', payload.id);
  try {
    const existing = await getDoc(ref);
    await setDoc(ref, {
      ...payload,
      createdAt: existing.exists()
        ? (existing.data().createdAt ?? serverTimestamp())
        : serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    return {
      id: payload.id,
      name: payload.name,
      mimeType: payload.mimeType,
      url: payload.url,
      sizeBytes: payload.sizeBytes,
      pickedAtMillis: payload.pickedAtMillis,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export async function deleteCloudPickedDriveFile(userId: string, linkId: string): Promise<void> {
  const uid = sanitizeCloudId(userId, 'user');
  const lid = sanitizeCloudId(linkId, 'drv');
  const path = `users/${uid}/driveLinks/${lid}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'driveLinks', lid));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}
