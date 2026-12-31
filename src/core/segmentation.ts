import type { DownloadChunk, TaskCategory } from '../types/downloader';

/**
 * Calculates parallel chunks for segmented downloading.
 */
export function calculateSegments(totalBytes: number, segmentCount: number = 4): DownloadChunk[] {
  if (totalBytes <= 0) {
    return [{ index: 0, startByte: 0, endByte: 0, downloaded: 0, status: 'pending' }];
  }
  if (segmentCount <= 1 || totalBytes < 512) {
    return [{ index: 0, startByte: 0, endByte: totalBytes - 1, downloaded: 0, status: 'pending' }];
  }
  
  const count = Math.max(1, Math.min(segmentCount, Math.floor(totalBytes / 128)));
  const chunkSize = Math.floor(totalBytes / count);
  const chunks: DownloadChunk[] = [];

  for (let i = 0; i < count; i++) {
    const startByte = i * chunkSize;
    const endByte = i === count - 1 ? totalBytes - 1 : (i + 1) * chunkSize - 1;
    chunks.push({
      index: i,
      startByte,
      endByte,
      downloaded: 0,
      status: 'pending'
    });
  }

  return chunks;
}

/**
 * Recommends an optimal connection / segment count based on payload size and user preference.
 * Prevents connection overhead on smaller payloads while scaling throughput on multi-gigabyte transfers.
 */
export function recommendSegmentCount(totalBytes: number, preferred: number = 8): number {
  const clampPref = Math.max(1, Math.min(32, Math.floor(preferred) || 8));
  if (totalBytes <= 0) return Math.min(clampPref, 4);
  if (totalBytes < 1024 * 1024) return 1;
  if (totalBytes < 10 * 1024 * 1024) return Math.min(clampPref, 4);
  if (totalBytes < 50 * 1024 * 1024) return Math.min(clampPref, 8);
  return clampPref;
}

/**
 * Parses HTTP Content-Range header (e.g. "bytes 0-1023/2048").
 */
export function parseContentRange(header: string): { start: number; end: number; total: number } | null {
  if (!header) return null;
  const match = header.trim().match(/^bytes\s+(\d+)-(\d+)\/(\d+|\*)$/i);
  if (!match) return null;

  const start = parseInt(match[1], 10);
  const end = parseInt(match[2], 10);
  const total = match[3] === '*' ? -1 : parseInt(match[3], 10);

  if (isNaN(start) || isNaN(end) || end < start || (match[3] !== '*' && isNaN(total))) return null;
  if (total >= 0 && end >= total) return null;
  return { start, end, total };
}

const BYTE_UNITS = ['B', 'KB', 'MB', 'GB', 'TB'] as const;
const LOG_1024 = Math.log(1024);

/**
 * Formats byte size into human readable string.
 */
export function formatBytes(bytes: number, decimals: number = 2): string {
  if (bytes === 0) return '0 B';
  if (!Number.isFinite(bytes) || bytes < 0) return '—';
  const dm = decimals < 0 ? 0 : decimals;
  if (bytes < 1) return `${parseFloat(bytes.toFixed(dm))} B`;

  const i = Math.min(BYTE_UNITS.length - 1, Math.max(0, Math.floor(Math.log(bytes) / LOG_1024)));
  return `${parseFloat((bytes / (1024 ** i)).toFixed(dm))} ${BYTE_UNITS[i]}`;
}

/**
 * Formats network throughput speed.
 */
export function formatSpeed(bytesPerSec: number): string {
  if (!Number.isFinite(bytesPerSec) || bytesPerSec <= 0) return '0 B/s';
  return `${formatBytes(bytesPerSec, 1)}/s`;
}

/**
 * Middle-truncates long filenames while preserving the start, unique tail,
 * and file extension (e.g. "Screenshot_2026-12…athar.jpg").
 */
export function formatDisplayFilename(name: string, maxLen = 40): string {
  const clean = (name || '').trim();
  if (clean.length <= maxLen || maxLen < 12) return clean;
  const dot = clean.lastIndexOf('.');
  const hasExt = dot > 0 && clean.length - dot <= 10;
  const ext = hasExt ? clean.slice(dot) : '';
  const stem = hasExt ? clean.slice(0, dot) : clean;
  const tailLen = Math.min(8, Math.max(4, Math.floor((maxLen - ext.length - 1) * 0.28)));
  const headLen = Math.max(6, maxLen - ext.length - tailLen - 1);
  if (stem.length <= headLen + tailLen + 1) return clean;
  return `${stem.slice(0, headLen).trimEnd()}…${stem.slice(-tailLen).trimStart()}${ext}`;
}

/**
 * Formats remaining ETA in minutes / seconds.
 */
export function formatEta(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds < 0 || seconds === Infinity) return '—';
  const sec = Math.floor(seconds);
  if (sec < 60) return `${sec}s`;
  const min = Math.floor(sec / 60);
  const remSec = sec % 60;
  if (min < 60) return `${min}m ${remSec}s`;
  const hrs = Math.floor(min / 60);
  const remMin = min % 60;
  return `${hrs}h ${remMin}m`;
}

function safeDecodeURIComponent(value: string): string {
  try {
    return decodeURIComponent(value);
  } catch {
    return value;
  }
}

/**
 * Extracts a sane filename from a URL or Content-Disposition.
 */
export function extractFilename(rawUrl: string, contentDisposition?: string): string {
  if (contentDisposition) {
    const filenameMatch = contentDisposition.match(/filename\*?=(?:UTF-8'')?["']?([^"';]+)["']?/i);
    if (filenameMatch && filenameMatch[1]) {
      const decoded = safeDecodeURIComponent(filenameMatch[1].trim());
      if (decoded.length > 0) return sanitizeFilename(decoded);
    }
  }

  try {
    const url = new URL(rawUrl);
    const pathname = url.pathname;
    const base = pathname.split('/').filter(Boolean).pop();
    if (base && base.trim().length > 0) {
      return sanitizeFilename(safeDecodeURIComponent(base));
    }
  } catch {
    // URL parsing fallback
  }

  return 'download_' + Date.now();
}

/**
 * Strict filename sanitizer protecting against Directory Traversal and Windows reserved device names.
 */
export function sanitizeFilename(name: string): string {
  let clean = name
    .replace(/[\\/:*?"<>|\r\n\t\0]/g, '_')
    .replace(/\.\.+/g, '_')
    .trim()
    .replace(/^[. ]+|[. ]+$/g, '');

  if (!clean) clean = 'download';

  const stem = clean.split('.')[0]?.toUpperCase() || '';
  const reserved = [
    'CON', 'PRN', 'AUX', 'NUL',
    'COM1', 'COM2', 'COM3', 'COM4', 'COM5', 'COM6', 'COM7', 'COM8', 'COM9',
    'LPT1', 'LPT2', 'LPT3', 'LPT4', 'LPT5', 'LPT6', 'LPT7', 'LPT8', 'LPT9'
  ];
  if (reserved.includes(stem)) {
    clean = '_' + clean;
  }

  return clean;
}

/**
 * Splits a filename into its stem and extension, preserving compound extensions
 * like .tar.gz, .tar.bz2, .tar.xz, .user.js, etc.
 */
export function splitFilename(filename: string): { stem: string; ext: string } {
  const clean = filename.trim();
  const compoundExtensions = [
    '.tar.gz', '.tar.bz2', '.tar.xz', '.tar.zst',
    '.user.js', '.user.css'
  ];

  for (const comp of compoundExtensions) {
    if (clean.toLowerCase().endsWith(comp)) {
      const stem = clean.slice(0, -comp.length);
      return { stem: stem || 'file', ext: comp };
    }
  }

  const dotIndex = clean.lastIndexOf('.');
  if (dotIndex > 0 && dotIndex < clean.length - 1) {
    return {
      stem: clean.slice(0, dotIndex),
      ext: clean.slice(dotIndex)
    };
  }

  return { stem: clean || 'download', ext: '' };
}

/**
 * Deduplicates filenames when conflicts exist, formatting as "name (1).ext", "name (2).ext".
 */
export function deduplicateFilename(desiredFilename: string, existingFilenames: Set<string> | string[]): string {
  const existingSet = new Set(
    Array.isArray(existingFilenames)
      ? existingFilenames.map((f) => f.toLowerCase())
      : Array.from(existingFilenames).map((f) => f.toLowerCase())
  );

  const clean = sanitizeFilename(desiredFilename);
  if (!existingSet.has(clean.toLowerCase())) {
    return clean;
  }

  const { stem, ext } = splitFilename(clean);
  let counter = 1;
  while (counter < 10000) {
    const candidate = `${stem} (${counter})${ext}`;
    if (!existingSet.has(candidate.toLowerCase())) {
      return candidate;
    }
    counter++;
  }

  return `${stem}_${Date.now()}${ext}`;
}

/**
 * Humanizes raw HTTP or network error messages into friendly, actionable advice.
 */
export function humanizeErrorMessage(rawError?: string, lang: 'ar' | 'en' = 'ar'): string {
  if (!rawError) return '';
  const err = rawError.toLowerCase();
  const isAr = lang === 'ar';

  if (err.includes('media_tools_required')) return isAr
    ? 'يتطلب تنزيل هذا البث تطبيق ARGON لسطح المكتب وFFmpeg. ثبّت FFmpeg من إعدادات الوسائط.'
    : 'This stream needs ARGON desktop and FFmpeg. Install FFmpeg in media settings.';

  if (err.includes('could not delete file')) return isAr
    ? 'تعذّر حذف الملف. تحقق من الصلاحيات وأن الملف غير مفتوح في برنامج آخر.'
    : 'Could not delete the file. Check permissions and close any app using it.';

  if (err.includes('failed to find configured root') || err.includes('fileprovider') || err.includes('activitynotfound') || err.includes('no activity found')) {
    return isAr
      ? 'تعذّر فتح هذا الملف: يرجى التأكد من تثبيت تطبيق مشغّل مناسب لهذا النوع من الملفات.'
      : 'Could not open file: Ensure an appropriate media player or viewer application is installed.';
  }

  if (err.includes('file does not exist on disk')) {
    return isAr
      ? 'الملف غير موجود على مساحة التخزين، ربما تم حذفه أو نقله.'
      : 'File does not exist on disk. It may have been moved or deleted.';
  }

  if (err.includes('android_install_permission_required')) {
    return isAr
      ? 'يرجى السماح بتثبيت التطبيقات من مصادر غير معروفة لتثبيت ملف APK.'
      : 'Please allow installing apps from unknown sources in Android settings.';
  }

  if (err.includes('معاينة') || err.includes('preview')) return isAr
    ? 'افتح تطبيق ARGON لسطح المكتب لبدء التنزيل. هذه معاينة للواجهة.'
    : 'Open the ARGON desktop app to download. This is an interface preview.';
  if (err.includes('401') || err.includes('403') || err.includes('forbidden') || err.includes('unauthorized')) {
    return isAr
      ? 'تم رفض الوصول: قد يكون الرابط منتهي الصلاحية أو يتطلب تسجيل دخول أو كوكيز'
      : 'Access denied: Link may have expired or requires authentication/cookies';
  }

  if (err.includes('404') || err.includes('not found')) {
    return isAr
      ? 'الملف غير موجود: تأكد من صحة الرابط أو أنه لم يُحذف من الخادم'
      : 'File not found: The link is invalid or the file was deleted from the server';
  }

  if (err.includes('429') || err.includes('too many requests')) {
    return isAr
      ? 'تم تجاوز حد الطلبات: الخادم يطلب تقليل الضغط، جرّب تقليل المسارات المتزامنة'
      : 'Rate limit exceeded: Server requested throttling. Reduce concurrent streams';
  }

  if (
    err.includes('500') ||
    err.includes('502') ||
    err.includes('503') ||
    err.includes('504') ||
    err.includes('bad gateway') ||
    err.includes('service unavailable')
  ) {
    return isAr
      ? 'خطأ في الخادم البعيد: الخادم يواجه تعطلاً مؤقتاً أو أعمال صيانة'
      : 'Remote server error: Host server is temporarily down or under maintenance';
  }

  if (err.includes('does not support byte ranges') || err.includes('200 instead of 206')) {
    return isAr
      ? 'الخادم لا يدعم تقسيم الملف أو استئناف التنزيل'
      : 'Server does not support partial byte ranges or resume';
  }

  if (err.includes('timed out') || err.includes('timeout') || err.includes('stalled')) {
    return isAr
      ? 'انتهت مهلة الاتصال بالخادم. تحقق من سرعة واستقرار شبكة الإنترنت'
      : 'Connection timed out. Check your internet connection or server availability';
  }

  if (err.includes('disk write') || err.includes('no space') || err.includes('device full')) {
    return isAr
      ? 'تعذر الكتابة على القرص: تأكد من وجود مساحة تخزين شاغرة كافية'
      : 'Disk write error: Ensure you have sufficient free storage space';
  }

  return rawError;
}

/**
 * Automatically classifies a file by its extension into functional categories.
 */
export function detectCategory(filename: string): TaskCategory {
  const ext = filename.split('.').pop()?.toLowerCase() || '';
  if (['torrent'].includes(ext)) {
    return 'torrents';
  }
  if (['exe', 'msi', 'apk', 'dmg', 'deb', 'rpm', 'iso', 'img', 'bin'].includes(ext)) {
    return 'programs';
  }
  if (['mp4', 'mkv', 'avi', 'mov', 'webm', 'mp3', 'flac', 'wav', 'aac', 'opus', 'ogg', 'm4a', 'm4v', 'flv', 'wmv', '3gp', 'jpg', 'jpeg', 'png', 'webp', 'gif', 'svg', 'avif', 'bmp', 'ico'].includes(ext)) {
    return 'media';
  }
  if (['pdf', 'docx', 'doc', 'xlsx', 'xls', 'pptx', 'ppt', 'txt', 'csv', 'epub', 'md'].includes(ext)) {
    return 'documents';
  }
  if (['zip', 'rar', '7z', 'tar', 'gz', 'bz2', 'xz', 'zst'].includes(ext)) {
    return 'archives';
  }
  return 'other';
}
