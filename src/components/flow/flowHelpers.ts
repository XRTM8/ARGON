export type FlowLang = 'ar' | 'en';

export const runFlow = (promise: Promise<unknown>) => {
  void promise.catch(() => {});
};

export const readablePath = (path: string) => path.replace(/^\\\\\?\\/, '');

export const isAndroidClient = () => /android/i.test(globalThis.navigator?.userAgent || '');

export function flowStatus(status: string, lang: FlowLang) {
  const names: Record<string, [string, string]> = {
    queued: ['في الانتظار', 'Queued'],
    hashing: ['حساب البصمة', 'Hashing'],
    waiting: ['بانتظار موافقة الطرف الآخر', 'Waiting for peer'],
    sending: ['جارٍ الإرسال', 'Sending'],
    receiving: ['جارٍ الاستقبال', 'Receiving'],
    verifying: ['التحقق من البصمة', 'Verifying integrity'],
    completed: ['مكتمل', 'Complete'],
    error: ['فشل النقل', 'Transfer failed'],
    cancelled: ['ملغى', 'Cancelled']
  };
  return names[status]?.[lang === 'ar' ? 0 : 1] || status;
}

export function flowErrorMessage(raw: string, lang: FlowLang): string {
  const lower = raw.toLowerCase();
  const ar = lang === 'ar';
  if (lower.includes('unexpected end of file') || lower.includes('unexpected eof') || lower.includes('early eof')) {
    return ar
      ? 'انقطع الاتصال قبل اكتمال الملف.'
      : 'Connection closed before the file finished transferring.';
  }
  if (lower.includes('cancelled') || lower.includes('canceled')) {
    return ar ? 'تم إلغاء النقل.' : 'Transfer was cancelled.';
  }
  if (lower.includes('stall') || lower.includes('timed out') || lower.includes('timeout') || lower.includes('respond')) {
    return ar
      ? 'توقف النقل بسبب انقطاع الاتصال أو خمول الجهاز الآخر.'
      : 'Transfer stalled due to lost connection or peer inactivity.';
  }
  if (lower.includes('permission') || lower.includes('denied')) {
    return ar
      ? 'تعذّر الوصول إلى الملف أو حفظه (تحقق من الصلاحيات).'
      : 'Could not read or write the file (check permissions).';
  }
  return raw;
}
