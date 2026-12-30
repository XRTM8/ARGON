export type ErrorRecovery = 'refresh_url' | 'retry' | 'storage' | 'none';

export type ErrorCode =
  | 'auth_expired'
  | 'not_found'
  | 'rate_limited'
  | 'disk_full'
  | 'permission_denied'
  | 'tls_error'
  | 'range_error'
  | 'network_error'
  | 'unknown';

export interface ErrorDiagnosis {
  code: ErrorCode;
  title: string;
  detail: string;
  recovery: ErrorRecovery;
  actionLabel?: string;
}

export function diagnoseDownloadError(rawError: string | undefined, lang: 'ar' | 'en' = 'en'): ErrorDiagnosis {
  const ar = lang === 'ar';
  const raw = (rawError || '').trim();
  const err = raw.toLowerCase();

  if (!raw) {
    return {
      code: 'unknown',
      title: ar ? 'خطأ غير معروف' : 'Unknown error',
      detail: ar ? 'تعذّر إكمال التنزيل.' : 'The download could not be completed.',
      recovery: 'none'
    };
  }

  if (/\b(401|403)\b/.test(err) || err.includes('unauthorized') || err.includes('forbidden') || err.includes('expired')) {
    return {
      code: 'auth_expired',
      title: ar ? 'الرابط منتهٍ أو يتطلب إذناً' : 'Link expired or access denied',
      detail: ar
        ? 'قد يكون الرابط الموقّع منتهي الصلاحية أو يتطلب تسجيل دخول أو كوكيز.'
        : 'The signed link may have expired or requires authentication/cookies.',
      recovery: 'refresh_url',
      actionLabel: ar ? 'استبدال الرابط' : 'Replace URL'
    };
  }

  if (/\b404\b/.test(err) || err.includes('not found')) {
    return {
      code: 'not_found',
      title: ar ? 'الملف غير موجود على الخادم' : 'File not found on server',
      detail: ar
        ? 'تم حذف الملف أو تغيّر رابطه. أدخل رابطاً محدثاً للمتابعة.'
        : 'The file may have been removed or moved. Provide an updated URL.',
      recovery: 'refresh_url',
      actionLabel: ar ? 'استبدال الرابط' : 'Replace URL'
    };
  }

  if (/\b429\b/.test(err) || err.includes('too many requests') || err.includes('rate limit')) {
    return {
      code: 'rate_limited',
      title: ar ? 'تم تجاوز حد الطلبات' : 'Rate limited by server',
      detail: ar
        ? 'الخادم يطلب التمهل. انتظر قليلاً ثم أعد المحاولة.'
        : 'The server is throttling requests. Wait a moment and retry.',
      recovery: 'retry',
      actionLabel: ar ? 'إعادة المحاولة' : 'Retry'
    };
  }

  if (
    err.includes('no space') ||
    err.includes('disk full') ||
    err.includes('enospc') ||
    err.includes('insufficient space') ||
    err.includes('device full')
  ) {
    return {
      code: 'disk_full',
      title: ar ? 'المساحة التخزينية غير كافية' : 'Not enough disk space',
      detail: ar
        ? 'حرّر مساحة على القرص أو غيّر مجلد الحفظ من الإعدادات.'
        : 'Free up space or choose a different download folder.',
      recovery: 'storage',
      actionLabel: ar ? 'مجلد الحفظ' : 'Check storage'
    };
  }

  if (
    err.includes('permission') ||
    err.includes('eacces') ||
    err.includes('eperm') ||
    err.includes('access is denied') ||
    err.includes('read-only')
  ) {
    return {
      code: 'permission_denied',
      title: ar ? 'تعذّرت الكتابة إلى مجلد الحفظ' : 'Write permission denied',
      detail: ar
        ? 'تحقق من صلاحيات مجلد الحفظ وأنه غير محمي للقراءة فقط.'
        : 'Check download folder permissions and ensure it is writable.',
      recovery: 'storage',
      actionLabel: ar ? 'مجلد الحفظ' : 'Check storage'
    };
  }

  if (
    err.includes('tls') ||
    err.includes('ssl') ||
    err.includes('certificate') ||
    err.includes('cert_') ||
    err.includes('handshake')
  ) {
    return {
      code: 'tls_error',
      title: ar ? 'خطأ في شهادة الأمان (TLS)' : 'TLS certificate error',
      detail: ar
        ? 'تعذّر التحقق من الاتصال الآمن. تأكد من تاريخ الجهاز والشبكة ثم أعد المحاولة.'
        : 'Could not verify the secure connection. Check system clock/network and retry.',
      recovery: 'retry',
      actionLabel: ar ? 'إعادة المحاولة' : 'Retry'
    };
  }

  if (
    err.includes('content-range') ||
    err.includes('does not support byte ranges') ||
    err.includes('200 instead of 206') ||
    err.includes('invalid range')
  ) {
    return {
      code: 'range_error',
      title: ar ? 'الخادم لا يدعم استئناف الأجزاء' : 'Range resume rejected',
      detail: ar
        ? 'رفض الخادم طلبات الأجزاء المتعددة. أعد التنزيل من البداية.'
        : 'The server rejected partial byte ranges. Restart from the beginning.',
      recovery: 'retry',
      actionLabel: ar ? 'إعادة المحاولة' : 'Retry'
    };
  }

  if (
    err.includes('timeout') ||
    err.includes('timed out') ||
    err.includes('stalled') ||
    err.includes('network') ||
    err.includes('connection reset') ||
    err.includes('econnreset') ||
    err.includes('dns') ||
    err.includes('enotfound') ||
    err.includes('broken pipe') ||
    err.includes('unexpected eof')
  ) {
    return {
      code: 'network_error',
      title: ar ? 'انقطع الاتصال بالشبكة' : 'Network connection interrupted',
      detail: ar
        ? 'انتهت مهلة الاتصال أو انقطع عن الخادم. أعد المحاولة عند استقرار الشبكة.'
        : 'The connection timed out or dropped. Retry once the network stabilizes.',
      recovery: 'retry',
      actionLabel: ar ? 'إعادة المحاولة' : 'Retry'
    };
  }

  return {
    code: 'unknown',
    title: ar ? 'تعذّر إكمال التنزيل' : 'Download failed',
    detail: raw,
    recovery: 'retry',
    actionLabel: ar ? 'إعادة المحاولة' : 'Retry'
  };
}
