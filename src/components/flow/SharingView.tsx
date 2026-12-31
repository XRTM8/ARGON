import { useEffect, useMemo, useRef, useState } from 'react';
import {
  Send,
  Smartphone,
  Monitor,
  Power,
  Plus,
  Wifi,
  ShieldCheck,
  ShieldQuestion,
  Link2,
  X,
  FileText,
  Copy,
  Check,
  AlertCircle,
  Cable,
  Unplug
} from 'lucide-react';
import { useFlow } from '../../core/useFlow';
import { nativeRuntime } from '../../core/flowClient';
import { writeClipboardText } from '../../core/clipboard';
import { formatBytes } from '../../core/segmentation';
import type { MainViewTab } from '../Header';
import { PairingQr } from './PairingQr';
import { runFlow, type FlowLang } from './flowHelpers';

export function SharingView({ lang, onSwitchTab }: { lang: FlowLang; onSwitchTab?: (tab: MainViewTab) => void }) {
  const { snapshot, selectedFiles, selectedPeerId, pending, client } = useFlow();
  const ar = lang === 'ar';
  const [address, setAddress] = useState('');
  const [selectedAddr, setSelectedAddr] = useState('');
  const [copied, setCopied] = useState(false);
  const copyTimerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (copyTimerRef.current !== null) {
        window.clearTimeout(copyTimerRef.current);
      }
    };
  }, []);

  const sortedAddresses = useMemo(() => {
    const raw = snapshot?.addresses ?? [];
    const score = (addr: string) => {
      const host = addr.split(':')[0] || '';
      if (/^192\.168\./.test(host)) return 0;
      if (/^10\./.test(host)) return 1;
      if (/^172\.(1[6-9]|2\d|3[01])\./.test(host)) return 2;
      if (/^127\./.test(host)) return 4;
      return 3;
    };
    return [...raw].sort((a, b) => score(a) - score(b));
  }, [snapshot?.addresses]);

  const activeAddress =
    (selectedAddr && sortedAddresses.includes(selectedAddr) ? selectedAddr : sortedAddresses[0]) ||
    '127.0.0.1:54127';

  const peer = snapshot?.peers.find((p) => p.id === selectedPeerId);
  const enabled = !!snapshot?.enabled;

  const toggle = () => runFlow(client.execute(enabled ? 'flow_stop' : 'flow_start'));
  const connect = () => {
    const value = address.trim();
    if (!value) return;
    runFlow(client.execute('flow_connect', { address: value.includes(':') ? value : `${value}:54127` }));
  };

  const hasRailContent = enabled || selectedFiles.length > 0 || (snapshot?.transfers.length ?? 0) > 0;

  return (
    <div className="sharing-view">
      {onSwitchTab && (
        <div className="mobile-flow-switch">
          <button type="button" className="is-active" onClick={() => onSwitchTab('sharing')}>
            {ar ? 'مشاركة الملفات' : 'Local Sharing'}
          </button>
          <button type="button" onClick={() => onSwitchTab('clipboard')}>
            {ar ? 'الحافظة المشفرة' : 'Clipboard'}
          </button>
        </div>
      )}

      <div className="sharing-hero-header">
        <div className="sharing-hero-meta">
          <div className="view-header-title">
            <h1>{ar ? 'المشاركة المحلية' : 'Local Sharing'}</h1>
            {Boolean(snapshot?.peers.length) && (
              <span className="count-badge" dir="ltr">
                {snapshot?.peers.length}
              </span>
            )}
          </div>
          <p>
            {enabled
              ? ar ? 'المشاركة مفعّلة — الأجهزة القريبة على نفس الشبكة يمكنها الاقتران والإرسال.' : 'Sharing is active — nearby devices on this LAN can pair and send.'
              : ar ? 'فعّل المشاركة لاكتشاف الأجهزة القريبة وإرسال الملفات مشفرةً مباشرة.' : 'Enable sharing to discover nearby devices and send files directly.'}
          </p>
        </div>

        <button
          className={`action-button ${enabled ? '' : 'primary'}`}
          disabled={!nativeRuntime() || pending.includes('flow_start') || pending.includes('flow_stop')}
          onClick={toggle}
        >
          <Power size={15} />
          <span>{enabled ? (ar ? 'إيقاف المشاركة' : 'Turn off') : ar ? 'تشغيل المشاركة' : 'Enable sharing'}</span>
        </button>
      </div>

      {!nativeRuntime() && (
        <div className="runtime-notice" role="status">
          <AlertCircle size={16} />
          <span>
            {ar
              ? 'معاينة للواجهة: بروتوكول Flow يتطلب تشغيل تطبيق ARGON المكتبي أو المحمول.'
              : 'Preview mode: Flow protocol operates natively inside ARGON desktop and mobile builds.'}
          </span>
        </div>
      )}

      {enabled && snapshot && (
        <div className="connection-strip glass-panel">
          <div>
            <Wifi size={16} className="accent-text" />
            <span style={{ fontWeight: 600 }}>{snapshot.name}</span>
            <span style={{ color: 'var(--argon-subtle)' }}>·</span>
            {sortedAddresses.length > 1 ? (
              <select
                aria-label={ar ? 'عنوان الشبكة المحلية' : 'Local network address'}
                className="argon-select"
                value={activeAddress}
                onChange={(e) => setSelectedAddr(e.target.value)}
                dir="ltr"
                style={{ fontSize: 12, paddingBlock: 2 }}
              >
                {sortedAddresses.map((addr) => (
                  <option key={addr} value={addr}>
                    {addr}
                  </option>
                ))}
              </select>
            ) : (
              <code dir="ltr">{activeAddress}</code>
            )}
          </div>

          <button
            className="text-button"
            onClick={() => {
              void writeClipboardText(activeAddress)
                .then(() => setCopied(true))
                .catch(() => setCopied(false));
              if (copyTimerRef.current !== null) {
                window.clearTimeout(copyTimerRef.current);
              }
              copyTimerRef.current = window.setTimeout(() => setCopied(false), 1600);
            }}
          >
            {copied ? <Check size={13} className="status-ok" /> : <Copy size={13} />}
            <span>{copied ? (ar ? 'تم النسخ' : 'Copied') : ar ? 'نسخ العنوان' : 'Copy Address'}</span>
          </button>
        </div>
      )}

      <div className="sharing-grid" style={hasRailContent ? undefined : { gridTemplateColumns: 'minmax(0, 1fr)' }}>
        <div className="sharing-primary">
          <section className="sharing-workspace">
            {enabled && (
              <div className="section-title">
                <h2>{ar ? 'الأجهزة القريبة' : 'Nearby Devices'}</h2>
                <span>{ar ? 'Wi-Fi محلي' : 'Local Wi-Fi'}</span>
              </div>
            )}

            {snapshot?.peers.length ? (
              <div className="peer-grid">
                {snapshot.peers.map((device) => (
                  <article key={device.id} className={`peer-card ${device.id === selectedPeerId ? 'is-selected' : ''}`}>
                    <button
                      className="peer-select"
                      aria-pressed={device.id === selectedPeerId}
                      onClick={() => client.selectPeer(device.id)}
                    >
                      <span className="peer-icon">
                        {device.name.toLowerCase().includes('phone') || device.name.includes('هاتف') ? (
                          <Smartphone size={20} />
                        ) : (
                          <Monitor size={20} />
                        )}
                      </span>
                      <strong dir="auto">{device.name}</strong>
                      <span className="peer-status">
                        {device.trusted ? (
                          <ShieldCheck size={13} className="status-ok" />
                        ) : (
                          <ShieldQuestion size={13} className="status-warn" />
                        )}
                        <span>
                          {device.trusted
                            ? ar ? 'مقترن' : 'Paired'
                            : ar ? 'غير مقترن' : 'Not paired'}
                        </span>
                        <i className={`presence ${device.online ? 'online' : ''}`} />
                      </span>
                      <code dir="ltr">{device.address}</code>
                    </button>

                    <button
                      className="peer-pair text-button"
                      disabled={!enabled || pending.includes('flow_pair_peer')}
                      onClick={() =>
                        runFlow(client.execute(device.trusted ? 'flow_revoke_peer' : 'flow_pair_peer', { peerId: device.id }))
                      }
                    >
                      {device.trusted ? <Unplug size={13} /> : <Link2 size={13} />}
                      <span>{device.trusted ? (ar ? 'إلغاء الاقتران' : 'Unpair') : ar ? 'بدء الاقتران' : 'Pair Device'}</span>
                    </button>
                  </article>
                ))}
              </div>
            ) : (
              <div className="device-empty glass-panel">
                <Cable size={24} />
                <strong>{enabled ? (ar ? 'لم يتم العثور على أجهزة بعد' : 'Searching for local devices...') : ar ? 'المشاركة المحلية متوقفة' : 'Local Sharing is Off'}</strong>
                <p>
                  {enabled
                    ? ar
                      ? 'تأكد من فتح تطبيق ARGON على الجهاز الآخر والاتصال بنفس الشبكة.'
                      : 'Ensure ARGON is open on the target device and connected to the same LAN.'
                    : ar
                      ? 'اضغط "تشغيل المشاركة" أعلاه لبدء استقبال وإرسال الملفات بأمان.'
                      : 'Click "Enable Sharing" above to securely send and receive files.'}
                </p>
              </div>
            )}

            {enabled && (
              <div className="manual-connect">
                <label htmlFor="flow-address">{ar ? 'اتصال مباشر بعنوان IP' : 'Direct IP Connect'}</label>
                <div>
                  <input
                    id="flow-address"
                    dir="ltr"
                    value={address}
                    onChange={(e) => setAddress(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') connect();
                    }}
                    placeholder="192.168.1.5:54127"
                    autoComplete="off"
                  />
                  <button
                    className="action-button"
                    disabled={!address.trim() || pending.includes('flow_connect')}
                    onClick={connect}
                  >
                    <Link2 size={14} />
                    <span>{ar ? 'اتصال' : 'Connect'}</span>
                  </button>
                </div>
              </div>
            )}

            <p className="privacy-caption" style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
              <ShieldCheck size={14} className="status-ok" />
              <span>
                {ar
                  ? 'تشفير محلي مباشر عبر Noise XX مع تحقق SHA-256 ورمز تأكيد من 6 أرقام — بدون خوادم وسيطة.'
                  : 'Direct local Noise XX encryption with SHA-256 verification and a 6-digit confirmation code — no relay servers.'}
              </span>
            </p>
          </section>
        </div>

        {hasRailContent && (
        <aside className="sharing-rail">
          {enabled && (
            <>
              <PairingQr lang={lang} />

              <div className="send-drop glass-panel" style={{ marginTop: 0 }}>
                <div>
                  <h2>{peer ? (ar ? `إرسال إلى: ${peer.name}` : `Target: ${peer.name}`) : ar ? 'إرسال ملفات' : 'Send Files'}</h2>
                  <p>
                    {peer?.trusted
                      ? ar
                        ? 'اختر ملفات للإرسال المباشر المشفر.'
                        : 'Select files for encrypted direct transfer.'
                      : ar
                        ? 'اختر جهازاً مقترناً أولاً للبدء بالإرسال.'
                        : 'Pair with a device above to begin sending.'}
                  </p>
                </div>
                <button
                  className="action-button primary"
                  disabled={!nativeRuntime() || pending.includes('flow_choose_files')}
                  onClick={() => runFlow(client.chooseFiles())}
                >
                  <Plus size={15} />
                  <span>{ar ? 'اختيار ملفات' : 'Select Files'}</span>
                </button>
              </div>
            </>
          )}

          {selectedFiles.length > 0 && (
            <div className="glass-panel" style={{ padding: 16 }}>
              <div className="section-title">
                <h2>{ar ? 'الملفات المحددة' : 'Staged Files'}</h2>
                <span className="tabular-nums">
                  <bdi dir="ltr">{selectedFiles.length} · {formatBytes(selectedFiles.reduce((sum, f) => sum + f.size, 0))}</bdi>
                </span>
              </div>

              <div style={{ display: 'grid', gap: 6, margin: '10px 0' }}>
                {selectedFiles.map((file) => (
                  <div
                    key={file.id}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 10,
                      padding: '8px 10px',
                      background: 'var(--argon-surface)',
                      borderRadius: 7
                    }}
                  >
                    <FileText size={15} className="accent-text" />
                    <span dir="auto" style={{ flex: 1, fontSize: 12.5 }}>
                      <bdi dir="auto">{file.name}</bdi>
                    </span>
                    <small dir="ltr" style={{ color: 'var(--argon-subtle)', fontFamily: 'var(--font-mono)', fontVariantNumeric: 'tabular-nums' }}>
                      {formatBytes(file.size)}
                    </small>
                    <button className="icon-button" aria-label={ar ? 'إزالة' : 'Remove'} onClick={() => client.removeSelected(file.id)}>
                      <X size={13} />
                    </button>
                  </div>
                ))}
              </div>

              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10, flexWrap: 'wrap', paddingTop: 10, borderTop: '1px solid var(--argon-border)' }}>
                <span style={{ fontSize: 11.5, color: 'var(--argon-subtle)' }}>
                  {peer?.trusted
                    ? ar ? 'سيتلقى الطرف الآخر طلب قبول قبل الحفظ.' : 'Receiver must confirm prompt before transfer.'
                    : ar ? 'يلزم اقتران الجهاز أولاً.' : 'Pair device before sending.'}
                </span>

                <button
                  className="action-button primary"
                  disabled={!enabled || !peer?.trusted || pending.includes('flow_send_files')}
                  onClick={() => runFlow(client.sendFiles())}
                >
                  <Send size={14} />
                  <span>{ar ? 'إرسال الآن' : 'Send Files'}</span>
                </button>
              </div>
            </div>
          )}

          {(snapshot?.transfers.length ?? 0) > 0 && (
            <div className="sharing-transfers-note">
              <span>
                {ar
                  ? <>عمليات نقل Flow (<bdi dir="ltr">{snapshot?.transfers.length}</bdi>) تُعرض الآن مباشرةً داخل قائمة التنزيلات مع خيارات التحديد والتنظيف.</>
                  : `Flow transfers (${snapshot?.transfers.length}) appear directly inside Downloads with selection and cleanup.`}
              </span>
              {onSwitchTab && (
                <button type="button" className="action-button" onClick={() => onSwitchTab('downloads')}>
                  {ar ? 'فتح التنزيلات' : 'Open Downloads'}
                </button>
              )}
            </div>
          )}
        </aside>
        )}
      </div>
    </div>
  );
}
