import { useEffect, useRef, useState } from 'react';
import { Check, Copy, RefreshCw, Globe, Compass, Key, RotateCcw } from 'lucide-react';
import { nativeRuntime } from '../core/flowClient';
import { writeClipboardText } from '../core/clipboard';
import { BrowserExtensionSteps } from './browser/BrowserExtensionSteps';

export function BrowserView({ lang }: { lang: 'ar' | 'en' }) {
  const ar = lang === 'ar';
  const isAndroid = /android/i.test(navigator.userAgent);
  const desktop = nativeRuntime() && !isAndroid;
  const [status, setStatus] = useState<'checking' | 'ready' | 'offline'>('checking');
  const [bridgeToken, setBridgeToken] = useState('');
  const [error, setError] = useState('');
  const [copied, setCopied] = useState('');
  const [snifferUrl, setSnifferUrl] = useState('https://');
  const [customExtId, setCustomExtId] = useState('');
  const [extIdSaved, setExtIdSaved] = useState(false);
  const [registeredExtCount, setRegisteredExtCount] = useState(0);
  const mountedRef = useRef(true);
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const extTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
      if (extTimerRef.current) clearTimeout(extTimerRef.current);
    };
  }, []);

  const check = async () => {
    setStatus('checking');
    if (!desktop) {
      setStatus('offline');
      return;
    }
    try {
      const { invoke } = await import('@tauri-apps/api/core');
      const result = await invoke<{
        listening: boolean;
        ready: boolean;
        token?: string;
        registeredExtensionCount?: number;
      }>('browser_bridge_status');
      if (!mountedRef.current) return;
      setStatus(result.listening && result.ready ? 'ready' : 'offline');
      if (result.token) setBridgeToken(result.token);
      if (typeof result.registeredExtensionCount === 'number') {
        setRegisteredExtCount(result.registeredExtensionCount);
      }
    } catch {
      if (mountedRef.current) setStatus('offline');
    }
  };

  useEffect(() => {
    void check();
  }, []);

  const copy = async (value: string) => {
    try {
      await writeClipboardText(value);
      setCopied(value);
      if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
      copyTimerRef.current = setTimeout(() => setCopied(''), 1600);
    } catch {
      setError(ar ? 'تعذّر النسخ. انسخ القيمة المعروضة يدوياً.' : 'Could not copy. Copy the value manually.');
    }
  };

  const regenerateToken = async () => {
    setError('');
    try {
      const { invoke } = await import('@tauri-apps/api/core');
      const fresh = await invoke<string>('regenerate_bridge_token');
      setBridgeToken(fresh);
      setCopied('');
    } catch (err) {
      setError(String(err));
    }
  };

  const saveExtensionId = async () => {
    setError('');
    setExtIdSaved(false);
    const cleaned = customExtId.trim().toLowerCase();
    if (!/^[a-p]{32}$/.test(cleaned)) {
      setError(
        ar
          ? 'معرّف الإضافة غير صالح — يجب أن يتكون من 32 حرفاً (a-p). انسخه من نافذة الإضافة.'
          : 'Invalid extension ID — expected 32 characters (a-p). Copy it from the extension popup.'
      );
      return;
    }
    try {
      const { invoke } = await import('@tauri-apps/api/core');
      await invoke('set_extension_id', { id: cleaned });
      setExtIdSaved(true);
      setRegisteredExtCount((prev) => Math.max(prev, 1));
      setCustomExtId('');
      if (extTimerRef.current) clearTimeout(extTimerRef.current);
      extTimerRef.current = setTimeout(() => setExtIdSaved(false), 3000);
    } catch (err) {
      setError(String(err));
    }
  };

  const openTest = async () => {
    setError('');
    try {
      const { invoke } = await import('@tauri-apps/api/core');
      await invoke('open_browser_test');
    } catch (err) {
      setError(String(err));
    }
  };

  const launchSniffer = async (targetUrl?: string) => {
    setError('');
    const url = targetUrl || snifferUrl.trim();
    if (!url || url === 'https://') {
      setError(ar ? 'يرجى إدخال رابط صالح لفتحه.' : 'Please enter a valid URL.');
      return;
    }
    try {
      const parsed = new URL(url);
      if (!['http:', 'https:'].includes(parsed.protocol)) throw new Error();
    } catch {
      setError(ar ? 'يُسمح فقط بروابط HTTP أو HTTPS.' : 'Only HTTP and HTTPS URLs are allowed.');
      return;
    }
    try {
      const { invoke } = await import('@tauri-apps/api/core');
      await invoke('open_media_sniffer', { url });
    } catch (err) {
      setError(String(err));
    }
  };

  return (
    <div className="browser-view">
      <div className="view-header">
        <div className="view-heading">
          <h1>{isAndroid ? (ar ? 'متصفح اقتناص الوسائط' : 'Media Sniffer Browser') : ar ? 'إضافة المتصفح والوسائط' : 'Browser Extension & Media'}</h1>
        </div>
        <Compass size={24} className="accent-text" />
      </div>

      {isAndroid && (
      <div className="browser-setup glass-panel" style={{ marginTop: '1rem', marginBottom: '1.5rem' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem', marginBottom: '0.75rem' }}>
          <Globe size={20} className="accent-text" />
          <h2 style={{ margin: 0 }}>
            {ar ? 'متصفح اقتناص الوسائط والتدفقات المدمج' : 'Built-in Media Sniffer Browser'}
          </h2>
        </div>
        <p className="browser-lead">
          {ar
            ? 'افتح صفحة الفيديو داخل المتصفح المدمج لاعتراض روابط البث (.m3u8 / MP4) مباشرةً.'
            : 'Open the page in the built-in Android WebView sniffer to intercept HLS (.m3u8) and direct video streams.'}
        </p>

        <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '1rem', flexDirection: 'column' }}>
          <div style={{ display: 'flex', gap: '0.5rem' }}>
            <input
              type="url"
              value={snifferUrl}
              onChange={(e) => setSnifferUrl(e.target.value)}
              placeholder="https://..."
              className="argon-input"
              style={{ flex: 1, fontFamily: 'monospace' }}
              dir="ltr"
            />
            <button
              className="action-button primary"
              onClick={() => void launchSniffer()}
              style={{ whiteSpace: 'nowrap' }}
            >
              <Compass size={16} />
              {ar ? 'فتح واقتناص' : 'Sniff Page'}
            </button>
          </div>

          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', marginTop: '0.5rem', alignItems: 'center' }}>
            <span className="browser-shortcuts-label">
              {ar ? 'مواقع مقترحة:' : 'Quick shortcuts:'}
            </span>
            {[
              { name: 'Instagram', url: 'https://instagram.com' },
              { name: 'TikTok', url: 'https://tiktok.com' },
              { name: 'YouTube', url: 'https://m.youtube.com' },
              { name: 'Facebook', url: 'https://m.facebook.com' },
              { name: 'Pinterest', url: 'https://pinterest.com' },
              { name: 'Twitch', url: 'https://m.twitch.tv' }
            ].map((item) => (
              <button
                key={item.name}
                className="action-button"
                style={{ fontSize: '0.8rem', padding: '0.35rem 0.65rem' }}
                onClick={() => {
                  setSnifferUrl(item.url);
                  void launchSniffer(item.url);
                }}
              >
                {item.name}
              </button>
            ))}
          </div>
        </div>
      </div>
      )}

      {desktop && (
        <>
          <div className="browser-setup glass-panel" style={{ marginBottom: '1rem', display: 'grid', gap: 14 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
              <span className={`presence ${status === 'ready' ? 'online' : ''}`} />
              <div style={{ flex: 1 }}>
                <strong style={{ display: 'block' }}>
                  {status === 'checking'
                    ? ar
                      ? 'جارٍ فحص الجسر المحلي…'
                      : 'Checking local bridge…'
                    : status === 'ready'
                      ? ar
                        ? 'الجسر المحلي متصل (127.0.0.1:41523)'
                        : 'Local bridge connected (127.0.0.1:41523)'
                      : ar
                        ? 'الجسر المحلي غير متصل'
                        : 'Local bridge offline'}
                </strong>
                <span className="settings-subcopy">
                  {ar
                    ? 'تتواصل إضافة المتصفح مع التطبيق محلياً عبر مفتاح الربط أدناه.'
                    : 'The browser extension connects locally using the Bridge Key below.'}
                </span>
              </div>
              <button className="icon-button" onClick={() => void check()} aria-label={ar ? 'إعادة الفحص' : 'Check again'}>
                <RefreshCw size={16} />
              </button>
            </div>

            {bridgeToken && (
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10, flexWrap: 'wrap', paddingTop: 10, borderTop: '1px solid var(--argon-border)' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <Key size={15} className="accent-text" />
                  <strong>{ar ? 'مفتاح الربط' : 'Bridge Key'}</strong>
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                  <code className="bridge-token-code" dir="ltr">
                    {bridgeToken.slice(0, 8)}••••••••{bridgeToken.slice(-6)}
                  </code>
                  <button type="button" className="action-button primary" onClick={() => void copy(bridgeToken)}>
                    {copied === bridgeToken ? <Check size={14} /> : <Copy size={14} />}
                    <span>{copied === bridgeToken ? (ar ? 'تم النسخ' : 'Copied') : ar ? 'نسخ' : 'Copy'}</span>
                  </button>
                  <button
                    type="button"
                    className="action-button"
                    onClick={() => void regenerateToken()}
                    title={ar ? 'توليد مفتاح جديد (يتطلب إعادة لصقه في الإضافة)' : 'Generate a new Bridge Key'}
                  >
                    <RotateCcw size={14} />
                    <span>{ar ? 'تجديد' : 'Rotate'}</span>
                  </button>
                </div>
              </div>
            )}
          </div>

          <BrowserExtensionSteps
            lang={lang}
            desktop={desktop}
            status={status}
            copied={copied}
            onCopy={copy}
            onOpenTest={openTest}
            onError={setError}
          />

          <details className="settings-advanced" style={{ marginTop: '1rem' }}>
            <summary>
              {ar ? 'إعدادات متقدمة (معرّف الإضافة واختصارات المواقع)' : 'Advanced (Extension ID & Quick Links)'}
            </summary>
            <div className="settings-advanced-body">
              <div style={{ display: 'grid', gap: 8 }}>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8, flexWrap: 'wrap' }}>
                  <span style={{ fontSize: 12.5, fontWeight: 600 }}>
                    {ar ? 'معرّف الإضافة غير المضغوطة (اختياري)' : 'Unpacked extension ID (optional)'}
                  </span>
                  {registeredExtCount > 0 && (
                    <span className="queue-pill" style={{ color: 'var(--argon-emerald)' }}>
                      {ar ? `${registeredExtCount} مسجّل` : `${registeredExtCount} registered`}
                    </span>
                  )}
                </div>
                <span className="settings-subcopy">
                  {ar
                    ? 'لإيقاظ التطبيق تلقائياً عند استخدام إضافة مثبتة يدوياً عبر وضع المطوّر.'
                    : 'Enables Native Messaging auto-wake for manually loaded developer extensions.'}
                </span>
                <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                  <input
                    type="text"
                    className="argon-input"
                    dir="ltr"
                    style={{ flex: 1, minWidth: 220, fontFamily: 'monospace' }}
                    value={customExtId}
                    onChange={(e) => setCustomExtId(e.target.value)}
                    placeholder={ar ? 'معرّف الإضافة (32 حرفاً a-p)' : 'Extension ID (32 chars a-p)'}
                    spellCheck={false}
                  />
                  <button type="button" className="action-button primary" onClick={() => void saveExtensionId()}>
                    {extIdSaved ? <Check size={14} /> : null}
                    <span>{extIdSaved ? (ar ? 'تم التسجيل' : 'Registered') : ar ? 'تسجيل' : 'Register'}</span>
                  </button>
                </div>
              </div>

              <div style={{ display: 'grid', gap: 8, paddingTop: 12, borderTop: '1px solid var(--argon-border)' }}>
                <span style={{ fontSize: 12.5, fontWeight: 600 }}>
                  {ar ? 'فتح موقع في المتصفح الافتراضي' : 'Open site in default browser'}
                </span>
                <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                  {[
                    { name: 'Instagram', url: 'https://instagram.com' },
                    { name: 'TikTok', url: 'https://tiktok.com' },
                    { name: 'YouTube', url: 'https://m.youtube.com' },
                    { name: 'Facebook', url: 'https://m.facebook.com' },
                    { name: 'Pinterest', url: 'https://pinterest.com' },
                    { name: 'Twitch', url: 'https://m.twitch.tv' }
                  ].map((item) => (
                    <button
                      key={item.name}
                      className="action-button"
                      style={{ fontSize: '0.8rem', padding: '0.3rem 0.6rem' }}
                      onClick={() => void launchSniffer(item.url)}
                    >
                      {item.name}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </details>
        </>
      )}

      <div className="integration-notes">
        <div>
          <h3>{ar ? 'الالتقاط بالخلفية وإذن الكوكيز' : 'Background capture & optional cookies'}</h3>
          <p>
            {ar
              ? 'يعمل الجسر في الخلفية عبر شريط النظام. يمكنك تفعيل خيار تمرير الكوكيز داخل الإضافة عند الحاجة لتنزيل الملفات المقيدة بتسجيل الدخول.'
              : 'The bridge runs in the background via System Tray. You can opt in to cookie forwarding inside the extension for authenticated downloads.'}
          </p>
        </div>
        <div>
          <h3>{ar ? 'دعم الوسائط و HLS/DASH' : 'Media & HLS/DASH support'}</h3>
          <p>
            {ar
              ? 'يدعم تنزيل ملفات الصوت والفيديو المباشرة، وروابط المنصات المدعومة، وتدفقات HLS/DASH مع دمج المسارات عبر FFmpeg عند تثبيته من الإعدادات.'
              : 'Supports direct media, supported platforms, and HLS/DASH streams muxed via FFmpeg when installed from Settings.'}
          </p>
        </div>
      </div>

      {error && (
        <p className="inline-error" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}
