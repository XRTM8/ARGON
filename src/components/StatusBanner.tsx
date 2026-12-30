import { useEffect, useRef, useState } from 'react';
import { WifiOff, Wifi, AlertCircle, RotateCw } from 'lucide-react';

interface Props {
  lang: 'ar' | 'en';
  runtime: 'preview' | 'starting' | 'ready' | 'error';
  onRetry?: () => void;
}

type BannerMode = 'hidden' | 'offline' | 'engine-error' | 'reconnected';

export function StatusBanner({ lang, runtime, onRetry }: Props) {
  const ar = lang === 'ar';
  const [online, setOnline] = useState(() =>
    typeof navigator !== 'undefined' && typeof navigator.onLine === 'boolean' ? navigator.onLine : true
  );
  const [mode, setMode] = useState<BannerMode>(() => {
    if (runtime === 'error') return 'engine-error';
    return typeof navigator !== 'undefined' && navigator.onLine === false ? 'offline' : 'hidden';
  });
  const prevProblemRef = useRef(false);
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    const onOffline = () => setOnline(false);
    const onOnline = () => setOnline(true);
    window.addEventListener('offline', onOffline);
    window.addEventListener('online', onOnline);
    return () => {
      window.removeEventListener('offline', onOffline);
      window.removeEventListener('online', onOnline);
    };
  }, []);

  useEffect(() => {
    if (timerRef.current) {
      clearTimeout(timerRef.current);
      timerRef.current = null;
    }

    if (runtime === 'error') {
      prevProblemRef.current = true;
      setMode('engine-error');
      return;
    }
    if (!online) {
      prevProblemRef.current = true;
      setMode('offline');
      return;
    }
    if (prevProblemRef.current) {
      prevProblemRef.current = false;
      setMode('reconnected');
      timerRef.current = setTimeout(() => {
        timerRef.current = null;
        setMode('hidden');
      }, 2200);
      return;
    }
    setMode('hidden');
  }, [online, runtime]);

  useEffect(() => () => {
    if (timerRef.current) clearTimeout(timerRef.current);
  }, []);

  if (mode === 'hidden') return null;

  const isRestored = mode === 'reconnected';
  const isEngineErr = mode === 'engine-error';

  return (
    <div
      className={`status-banner-pill ${isRestored ? 'is-restored' : 'is-offline'}`}
      role="status"
      aria-live="polite"
    >
      {isRestored ? (
        <Wifi size={14} className="status-banner-icon" />
      ) : isEngineErr ? (
        <AlertCircle size={14} className="status-banner-icon" />
      ) : (
        <WifiOff size={14} className="status-banner-icon" />
      )}
      <span>
        {isRestored
          ? (ar ? 'تمت استعادة الاتصال' : 'Reconnected')
          : isEngineErr
            ? (ar ? 'تعذّر الاتصال بمحرك التنزيل' : 'Download engine unavailable')
            : (ar ? 'لا يوجد اتصال بالإنترنت' : 'You are offline')}
      </span>
      {!isRestored && onRetry && (
        <button type="button" className="status-banner-retry" onClick={onRetry}>
          <RotateCw size={12} />
          <span>{ar ? 'إعادة المحاولة' : 'Retry'}</span>
        </button>
      )}
    </div>
  );
}
