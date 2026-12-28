import { useEffect, useRef } from 'react';
import { ArrowDownToLine, Link2, X } from 'lucide-react';
import { downloadHost } from '../core/downloadInput';

interface Props {
  url: string;
  lang: 'ar' | 'en';
  onDownload: (url: string) => void;
  onDismiss: () => void;
}

export function ClipboardToast({ url, lang, onDownload, onDismiss }: Props) {
  const ar = lang === 'ar';
  const isMagnet = /^magnet:\?/i.test(url.trim());
  const host = isMagnet ? 'Magnet' : downloadHost(url);
  const dismissRef = useRef(onDismiss);
  dismissRef.current = onDismiss;

  useEffect(() => {
    const timer = setTimeout(() => dismissRef.current(), 8000);
    return () => clearTimeout(timer);
  }, [url]);

  return (
    <div className="clipboard-toast" role="status" aria-live="polite">
      <div className="clipboard-toast-icon" aria-hidden="true">
        <Link2 size={16} />
      </div>
      <div className="clipboard-toast-body">
        <strong>{ar ? 'تم اكتشاف رابط في الحافظة' : 'Download link detected'}</strong>
        <span dir="ltr" title={url}>
          {host || url}
        </span>
      </div>
      <button
        type="button"
        className="action-button primary clipboard-toast-btn"
        onClick={() => onDownload(url)}
      >
        <ArrowDownToLine size={14} />
        <span>{ar ? 'تحميل' : 'Download'}</span>
      </button>
      <button
        type="button"
        className="icon-button"
        onClick={onDismiss}
        aria-label={ar ? 'إغلاق' : 'Dismiss'}
      >
        <X size={14} />
      </button>
    </div>
  );
}
