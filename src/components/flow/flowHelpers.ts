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
    error: ['توقف / تعذر النقل', 'Interrupted / Failed'],
    cancelled: ['ملغى', 'Cancelled']
  };
  return names[status]?.[lang === 'ar' ? 0 : 1] || status;
}
