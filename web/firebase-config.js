/**
 * Firebase Web Client Configuration (Storage Only — Read-Only Website)
 *
 * Security Notes:
 * - Contains ONLY public Firebase Web client routing metadata (projectId, storageBucket).
 * - NEVER place Firebase Admin SDK credentials or private service account keys here.
 * - Write protection is enforced server-side in `storage.rules`:
 *     - Public visitors can ONLY read `backups/MesserHisab_Backup_December_2026.json`.
 *     - Only authenticated Android app users can overwrite the single backup file.
 * - No database (Firestore, Realtime DB, SQL, MongoDB) is used.
 */

import { initializeApp, getApps } from "https://www.gstatic.com/firebasejs/11.6.1/firebase-app.js";
import { getStorage, ref, getDownloadURL } from "https://www.gstatic.com/firebasejs/11.6.1/firebase-storage.js";

export const BACKUP_FILE_NAME = "MesserHisab_Backup_December_2026.json";
export const BACKUP_STORAGE_PATH = `backups/${BACKUP_FILE_NAME}`;

/**
 * Public Firebase project configuration for Messer Hisab.
 * If you host this site under a different Firebase project, update projectId and storageBucket.
 */
export const firebaseConfig = {
  projectId: "gen-lang-client-0943705773",
  authDomain: "gen-lang-client-0943705773.firebaseapp.com",
  storageBucket: "gen-lang-client-0943705773.firebasestorage.app",
  messagingSenderId: "348457055821",
};

export class BackupLoadError extends Error {
  /**
   * @param {"NOT_FOUND" | "CONNECTION" | "INVALID_JSON" | "FAILED"} code
   * @param {string} userMessage
   * @param {string} [detail]
   */
  constructor(code, userMessage, detail = "") {
    super(userMessage);
    this.name = "BackupLoadError";
    this.code = code;
    this.userMessage = userMessage;
    this.detail = detail;
  }
}

let cachedStorage = null;

function initFirebaseStorage() {
  if (cachedStorage) return cachedStorage;
  if (!firebaseConfig.projectId || !firebaseConfig.storageBucket) {
    throw new BackupLoadError(
      "CONNECTION",
      "Unable to connect to Firebase.",
      "Firebase projectId or storageBucket is not configured."
    );
  }
  try {
    const app = getApps().length > 0 ? getApps()[0] : initializeApp(firebaseConfig);
    cachedStorage = getStorage(app, `gs://${firebaseConfig.storageBucket}`);
    return cachedStorage;
  } catch (err) {
    throw new BackupLoadError(
      "CONNECTION",
      "Unable to connect to Firebase.",
      err?.message || "Firebase initialization failed."
    );
  }
}

/**
 * Retrieves the single fixed JSON backup file from Firebase Storage:
 *   backups/MesserHisab_Backup_December_2026.json
 *
 * Uses cache-busting query params + `cache: "no-store"` so every refresh fetches
 * the latest overwritten file immediately after the Android app uploads an update.
 */
export async function fetchLatestBackupFromFirebase() {
  if (typeof navigator !== "undefined" && navigator.onLine === false) {
    throw new BackupLoadError(
      "CONNECTION",
      "Unable to connect to Firebase.",
      "No internet connection detected."
    );
  }

  let downloadUrl;
  try {
    const storage = initFirebaseStorage();
    const fileRef = ref(storage, BACKUP_STORAGE_PATH);
    downloadUrl = await getDownloadURL(fileRef);
  } catch (err) {
    if (err instanceof BackupLoadError) throw err;
    const code = err?.code || "";
    if (code === "storage/object-not-found") {
      throw new BackupLoadError(
        "NOT_FOUND",
        "No backup file available.",
        `File not found at ${BACKUP_STORAGE_PATH}.`
      );
    }
    if (
      code === "storage/unauthorized" ||
      code === "storage/unauthenticated" ||
      code === "storage/project-not-found" ||
      code === "storage/bucket-not-found" ||
      code === "storage/retry-limit-exceeded" ||
      code === "storage/unknown"
    ) {
      throw new BackupLoadError(
        "CONNECTION",
        "Unable to connect to Firebase.",
        err?.message || code
      );
    }
    throw new BackupLoadError(
      "CONNECTION",
      "Unable to connect to Firebase.",
      err?.message || "Could not reach Firebase Storage."
    );
  }

  // Append cache-buster so browser/CDN always serves the latest overwritten backup
  const separator = downloadUrl.includes("?") ? "&" : "?";
  const freshUrl = `${downloadUrl}${separator}_ts=${Date.now()}`;

  let response;
  try {
    response = await fetch(freshUrl, {
      method: "GET",
      cache: "no-store",
      headers: { Accept: "application/json" },
    });
  } catch (err) {
    throw new BackupLoadError(
      "CONNECTION",
      "Unable to connect to Firebase.",
      err?.message || "Network error while downloading JSON."
    );
  }

  if (response.status === 404) {
    throw new BackupLoadError(
      "NOT_FOUND",
      "No backup file available.",
      `HTTP 404 for ${BACKUP_STORAGE_PATH}.`
    );
  }

  if (!response.ok) {
    throw new BackupLoadError(
      "FAILED",
      "Failed to load data.",
      `HTTP ${response.status} ${response.statusText}`
    );
  }

  let rawText;
  try {
    rawText = await response.text();
  } catch (err) {
    throw new BackupLoadError("FAILED", "Failed to load data.", err?.message || "");
  }

  if (!rawText || !rawText.trim()) {
    throw new BackupLoadError("INVALID_JSON", "Invalid JSON file.", "Backup file is empty.");
  }

  let parsed;
  try {
    parsed = JSON.parse(rawText);
  } catch (err) {
    throw new BackupLoadError(
      "INVALID_JSON",
      "Invalid JSON file.",
      err?.message || "Malformed JSON syntax."
    );
  }

  return parsed;
}
