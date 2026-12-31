import { useEffect, useRef, useState } from 'react';
import {
  Send,
  Clipboard,
  ClipboardCheck,
  Copy,
  ArrowDownToLine,
  ArrowDownLeft,
  Check
} from 'lucide-react';
import { useFlow } from '../../core/useFlow';
import { nativeRuntime } from '../../core/flowClient';
import { readClipboardText } from '../../core/clipboard';
import { formatBytes } from '../../core/segmentation';
import { extractSharedUrl } from '../../core/downloadInput';
import { isMagnetUri } from '../../core/torrent';
import type { MainViewTab } from '../Header';
import { runFlow, type FlowLang } from './flowHelpers';

export function ClipboardView({
  lang,
  onDownload,
  onSwitchTab
}: {
  lang: FlowLang;
  onDownload: (url: string) => void;
  onSwitchTab?: (tab: MainViewTab) => void;
}) {
  const { snapshot, selectedPeerId, pending, client } = useFlow();
  const ar = lang === 'ar';
  const [text, setText] = useState('');
  const [clean, setClean] = useState<string | null>(null);
  const [copied, setCopied] = useState('');
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => () => {
    if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
  }, []);

  const peer = snapshot?.peers.find((p) => p.id === selectedPeerId);
  const size = new TextEncoder().encode(text).length;
  const MAX_CLIP_BYTES = 16 * 1024;
  const nearLimit = size >= MAX_CLIP_BYTES * 0.8 && size <= MAX_CLIP_BYTES;
  const overLimit = size > MAX_CLIP_BYTES;

  const read = async () => {
    const value = await readClipboardText();
    setText(value);
    setClean(null);
  };

  const preview = async () => {
    const [value] = await client.execute<[string, boolean]>('flow_clean_text', { text });
    setClean(value);
  };

  const extractUrl = (value: string) => {
    const candidate = extractSharedUrl(value);
    if (!candidate) return null;
    if (isMagnetUri(candidate)) return candidate;
    try {
      const parsed = new URL(candidate);
      return ['http:', 'https:'].includes(parsed.protocol) ? parsed.toString() : null;
    } catch {
      return null;
    }
  };

  return (
    <div className="clipboard-view">
      {onSwitchTab && (
        <div className="mobile-flow-switch">
          <button type="button" onClick={() => onSwitchTab('sharing')}>
            {ar ? 'مشاركة الملفات' : 'Local Sharing'}
          </button>
          <button type="button" className="is-active" onClick={() => onSwitchTab('clipboard')}>
            {ar ? 'الحافظة المشفرة' : 'Clipboard'}
          </button>
        </div>
      )}

      <div className="view-header">
        <div className="view-header-title">
          <h1>{ar ? 'الحافظة المشفرة' : 'Secure Clipboard'}</h1>
          <span
            className="count-badge"
            dir="ltr"
            style={overLimit ? { color: 'var(--argon-rose)', borderColor: 'var(--argon-danger-border)' } : nearLimit ? { color: 'var(--argon-amber-text)' } : undefined}
          >
            {formatBytes(size)} / 16 KB
          </span>
        </div>

        <button
          className="action-button"
          disabled={!nativeRuntime() || pending.includes('flow_read_clipboard')}
          onClick={() => runFlow(read())}
        >
          <Clipboard size={14} />
          <span>{ar ? 'قراءة الحافظة' : 'Read Clipboard'}</span>
        </button>
      </div>

      <div className="clipboard-grid">
        <div className="clipboard-primary">
          <div className="clipboard-compose glass-panel">
            <div className="section-title">
              <label htmlFor="flow-clipboard-text">{ar ? 'محتوى النص للمشاركة' : 'Text to Transfer'}</label>
              <span>{peer ? <>{ar ? 'الوجهة:' : 'Destination:'} <bdi dir="auto">{peer.name}</bdi></> : ''}</span>
            </div>

            <textarea
              id="flow-clipboard-text"
              value={text}
              onChange={(e) => {
                setText(e.target.value);
                setClean(null);
              }}
              placeholder={ar ? 'الصق نصاً أو رابطاً هنا لإرساله إلى جهازك الآخر...' : 'Paste text or links here to send to a paired device...'}
              dir="auto"
            />

            <div className="compose-controls">
              <select aria-label={ar ? 'جهاز استقبال النص' : 'Recipient device'} value={selectedPeerId} onChange={(e) => client.selectPeer(e.target.value)}>
                <option value="">{ar ? 'اختر الجهاز المستقبل...' : 'Select Target Device...'}</option>
                {snapshot?.peers
                  .filter((p) => p.trusted)
                  .map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name}
                    </option>
                  ))}
              </select>

              <button
                className="action-button"
                disabled={!text.trim() || size > 16 * 1024 || pending.includes('flow_clean_text')}
                onClick={() => runFlow(preview())}
                title={ar ? 'إزالة معلمات التتبع من الروابط' : 'Strip tracking parameters from URLs'}
              >
                <span>{ar ? 'تنظيف الروابط' : 'Clean URLs'}</span>
              </button>

              <button
                className="action-button primary"
                disabled={!snapshot?.enabled || !peer?.trusted || !text.trim() || size > 16 * 1024 || pending.includes('flow_send_text')}
                onClick={() => runFlow(client.execute('flow_send_text', { peerId: selectedPeerId, text }))}
              >
                <Send size={14} />
                <span>{ar ? 'إرسال النص' : 'Send Text'}</span>
              </button>
            </div>

            {clean !== null && (
              <div className="clean-preview">
                <span style={{ fontSize: 11.5, color: 'var(--argon-accent)', fontWeight: 600 }}>
                  {ar ? 'معاينة النص بعد إزالة التتبع:' : 'Cleaned Text Preview:'}
                </span>
                <pre dir="auto">{clean}</pre>
                <button
                  className="text-button"
                  onClick={() => {
                    setText(clean);
                    setClean(null);
                  }}
                >
                  <Check size={13} className="status-ok" />
                  <span>{ar ? 'تطبيق النص المنظف' : 'Apply Cleaned Text'}</span>
                </button>
              </div>
            )}

            {overLimit && (
              <p className="inline-error" role="alert" style={{ marginTop: 8 }}>
                {ar ? 'النص يتجاوز الحد الأقصى للحافظة (16 KB). اختصر النص أو أرسله كملف.' : 'Text exceeds the 16 KB clipboard limit. Shorten it or send as a file.'}
              </p>
            )}

            <p className="privacy-caption">
              {ar
                ? 'تُرسل محتويات الحافظة مشفرة وتبقى في الذاكرة فقط دون حفظها على القرص.'
                : 'Clipboard items are sent encrypted and kept in memory only, never saved to disk.'}
            </p>
          </div>
        </div>

        <aside className="clipboard-rail">
          <div className="section-title" style={{ marginBottom: 0 }}>
            <h2>{ar ? 'النصوص المستلمة' : 'Received Snippets'}</h2>
            <span className="count-badge" dir="ltr"><bdi dir="ltr">{snapshot?.clipboard.length || 0}</bdi></span>
          </div>

          {snapshot?.clipboard.length ? (
            <div className="received-clips">
              {snapshot.clipboard.map((item) => {
                const itemUrl = extractUrl(item.text);
                return (
                <article className="received-clip glass-panel" key={item.id}>
                  <div className="section-title">
                    <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                      <ArrowDownLeft size={13} className="accent-text" /> <bdi dir="auto">{item.peerName}</bdi>
                    </span>
                    <time style={{ fontFamily: 'var(--font-mono)', fontSize: 11, fontVariantNumeric: 'tabular-nums' }}>
                      <bdi dir="ltr">
                        {new Date(item.receivedAt).toLocaleTimeString(ar ? 'ar-IQ' : 'en', {
                          hour: '2-digit',
                          minute: '2-digit'
                        })}
                      </bdi>
                    </time>
                  </div>

                  <pre dir="auto">{item.text}</pre>

                  <div className="clip-actions">
                    <button
                      className="action-button"
                      onClick={() =>
                        runFlow(
                          client.execute('flow_copy_received', { itemId: item.id }).then(() => {
                            setCopied(item.id);
                            if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
                            copyTimerRef.current = setTimeout(() => setCopied(''), 1600);
                          })
                        )
                      }
                    >
                      {copied === item.id ? <ClipboardCheck size={14} className="status-ok" /> : <Copy size={14} />}
                      <span>{copied === item.id ? (ar ? 'تم النسخ' : 'Copied') : ar ? 'نسخ للحافظة' : 'Copy'}</span>
                    </button>

                    {itemUrl && (
                      <button className="action-button primary" onClick={() => onDownload(itemUrl)}>
                        <ArrowDownToLine size={14} />
                        <span>{ar ? 'تنزيل الرابط' : 'Download Link'}</span>
                      </button>
                    )}
                  </div>
                </article>
                );
              })}
            </div>
          ) : (
            <div className="quiet-empty glass-panel">
              <Clipboard size={20} />
              <p>{ar ? 'لا توجد نصوص مستلمة في هذه الجلسة.' : 'No snippets received in this session.'}</p>
            </div>
          )}
        </aside>
      </div>
    </div>
  );
}
