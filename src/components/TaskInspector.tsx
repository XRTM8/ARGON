import { useEffect, useRef, useState } from 'react';
import {
  X,
  FolderOpen,
  Copy,
  Check,
  ShieldCheck,
  Gauge,
  Layers,
  Share2,
  ExternalLink,
  AlertCircle,
  Magnet,
  Archive,
  Send
} from 'lucide-react';
import type { DownloadTask, QueueId, RemoteZipEntry } from '../types/downloader';
import { formatBytes, formatSpeed, formatEta, humanizeErrorMessage } from '../core/segmentation';
import { diagnoseDownloadError } from '../core/errorDiagnostics';
import { writeClipboardText } from '../core/clipboard';
import { downloadManager } from '../core/downloadManager';
import { useFlow } from '../core/useFlow';
import { isAndroidRuntime } from '../core/safeArea';
import { InspectorZipExplorer } from './tasks/InspectorZipExplorer';

interface Props {
  task: DownloadTask;
  lang: 'ar' | 'en';
  onClose: () => void;
  onOpenSharing?: () => void;
  onOpenSettings?: () => void;
}

export function TaskInspector({ task: taskProp, lang, onClose, onOpenSharing, onOpenSettings }: Props) {
  const ar = lang === 'ar';
  const android = isAndroidRuntime();
  const flow = useFlow();
  const [liveTask, setLiveTask] = useState<DownloadTask>(taskProp);
  const [copied, setCopied] = useState(false);
  const [hashCopied, setHashCopied] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [actionError, setActionError] = useState('');
  const [replacementUrl, setReplacementUrl] = useState('');
  const [customSpeedKbps, setCustomSpeedKbps] = useState('');
  const [zipEntries, setZipEntries] = useState<RemoteZipEntry[] | null>(null);
  const [zipLoading, setZipLoading] = useState(false);
  const [zipStatus, setZipStatus] = useState('');
  const [peerMenuOpen, setPeerMenuOpen] = useState(false);
  const [selectedPeerIds, setSelectedPeerIds] = useState<Set<string>>(new Set());
  const [sendBusy, setSendBusy] = useState(false);
  const [sendStatus, setSendStatus] = useState('');
  const refreshInputRef = useRef<HTMLInputElement | null>(null);
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const hashTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const sendTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => () => {
    if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
    if (hashTimerRef.current) clearTimeout(hashTimerRef.current);
    if (sendTimerRef.current) clearTimeout(sendTimerRef.current);
  }, []);

  const readyPeers = (flow.snapshot?.enabled ? flow.snapshot.peers : []).filter(
    (peer) => peer.trusted && peer.online
  );
  const selectedReadyPeers = readyPeers.filter((peer) => selectedPeerIds.has(peer.id));

  useEffect(() => {
    if (!peerMenuOpen) return;
    if (readyPeers.length < 2) {
      setPeerMenuOpen(false);
      return;
    }
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setPeerMenuOpen(false);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [peerMenuOpen, readyPeers.length]);

  const sendToPeers = async (targets: Array<{ id: string; name: string }>) => {
    if (!targets.length) return;
    setPeerMenuOpen(false);
    setSendBusy(true);
    setActionError('');
    setSendStatus('');
    try {
      const results = await Promise.allSettled(
        targets.map((peer) => flow.client.sendDownload(taskProp.id, peer.id))
      );
      const succeeded: string[] = [];
      const failed: string[] = [];
      results.forEach((res, idx) => {
        if (res.status === 'fulfilled') succeeded.push(targets[idx].name);
        else failed.push(targets[idx].name);
      });

      if (succeeded.length === targets.length) {
        setSelectedPeerIds(new Set());
        setSendStatus(
          targets.length === 1
            ? (ar ? `تم الإرسال إلى ${succeeded[0]}` : `Sent to ${succeeded[0]}`)
            : (ar ? `تم الإرسال إلى ${succeeded.length}/${targets.length} أجهزة` : `Sent to ${succeeded.length}/${targets.length} devices`)
        );
        if (sendTimerRef.current) clearTimeout(sendTimerRef.current);
        sendTimerRef.current = setTimeout(() => setSendStatus(''), 4000);
      } else if (succeeded.length > 0) {
        setSendStatus(
          ar
            ? `أُرسل إلى ${succeeded.length}/${targets.length} · تعذّر الإرسال إلى: ${failed.join(', ')}`
            : `Sent to ${succeeded.length}/${targets.length} · Failed: ${failed.join(', ')}`
        );
      } else {
        setActionError(
          ar
            ? `تعذّر إرسال الملف إلى: ${failed.join(', ')}`
            : `Could not send file to: ${failed.join(', ')}`
        );
      }
    } finally {
      setSendBusy(false);
    }
  };

  const togglePeerSelection = (peerId: string) => {
    setSelectedPeerIds((prev) => {
      const next = new Set(prev);
      if (next.has(peerId)) next.delete(peerId);
      else next.add(peerId);
      return next;
    });
  };

  useEffect(() => {
    setLiveTask(taskProp);
  }, [taskProp]);

  useEffect(() => {
    return downloadManager.subscribe(() => {
      const updated = downloadManager.getTasks().find((t) => t.id === taskProp.id);
      if (updated) {
        setLiveTask({ ...updated });
      }
    });
  }, [taskProp.id]);

  const task = liveTask;
  const diagnosis = task.errorMessage ? diagnoseDownloadError(task.errorMessage, lang) : null;

  const known = task.totalBytes > 0;
  const completed = task.status === 'completed';
  const pct = completed
    ? 100
    : known
      ? Math.min(100, Math.round((task.downloadedBytes / task.totalBytes) * 100))
      : 0;

  return (
    <aside className="task-inspector" aria-label={ar ? 'فاحص المهمة' : 'Task inspector'}>
      <div className="inspector-head">
        <div>
          <h2 dir="auto">{task.filename}</h2>
          <span dir="ltr">
            {formatBytes(task.downloadedBytes)}
            {known ? ` / ${formatBytes(task.totalBytes)} (${pct}%)` : ''}
            {task.speedBytesPerSec > 0 ? ` · ${formatSpeed(task.speedBytesPerSec)}` : ''}
            {task.etaSeconds > 0 ? ` · ${formatEta(task.etaSeconds)}` : ''}
          </span>
        </div>
        <button className="icon-button" onClick={onClose} aria-label={ar ? 'إغلاق الفاحص' : 'Close inspector'}>
          <X size={15} />
        </button>
      </div>

      {/* Actionable Error Diagnosis */}
      {diagnosis && (
        <div className="inspector-diagnosis" role="alert">
          <div className="inspector-diagnosis-head">
            <AlertCircle size={14} className="status-danger" />
            <strong>{diagnosis.title}</strong>
          </div>
          <p>{diagnosis.detail}</p>
          {diagnosis.recovery === 'refresh_url' && (
            <button
              type="button"
              className="action-button"
              onClick={() => refreshInputRef.current?.focus()}
            >
              {diagnosis.actionLabel}
            </button>
          )}
          {diagnosis.recovery === 'retry' && (
            <button
              type="button"
              className="action-button"
              onClick={() => downloadManager.resumeTask(task.id)}
            >
              {diagnosis.actionLabel}
            </button>
          )}
          {diagnosis.recovery === 'storage' && onOpenSettings && (
            <button
              type="button"
              className="action-button"
              onClick={onOpenSettings}
            >
              {diagnosis.actionLabel}
            </button>
          )}
        </div>
      )}

      {/* Live Segment Connection Matrix */}
      <div>
        <div className="section-title inspector-section-title">
          <span className="inspector-section-label">
            <Layers size={14} className="accent-text" />
            {ar ? 'خريطة المسارات الحية' : 'Live Segment Map'}
          </span>
          <bdi dir="ltr">{task.chunks.length} conn</bdi>
        </div>
        <div className="segment-matrix">
          {task.chunks.map((chunk) => {
            const span = Math.max(1, chunk.endByte - chunk.startByte + 1);
            const rawPct = Number.isFinite(chunk.downloaded) ? (chunk.downloaded / span) * 100 : 0;
            const segPct = chunk.status === 'completed' ? 100 : Math.max(0, Math.min(100, Math.round(rawPct)));
            return (
              <div key={chunk.index} className="segment-row" dir="ltr">
                <span>#{chunk.index + 1}</span>
                <div className="segment-bar">
                  <i style={{ width: `${segPct}%` }} />
                </div>
                <span style={{ textAlign: 'end' }}>{segPct}%</span>
              </div>
            );
          })}
        </div>
      </div>

      {/* Queue & Per-Task Speed Cap */}
      <div className="inspector-grid">
        <div className="inspector-field">
          <label htmlFor={`ins-q-${task.id}`}>{ar ? 'الطابور' : 'Queue'}</label>
          <select
            id={`ins-q-${task.id}`}
            className="argon-select"
            value={task.queueId || 'main'}
            onChange={(e) => downloadManager.setTaskQueue(task.id, e.target.value as QueueId)}
          >
            <option value="main">{ar ? 'رئيسي' : 'Main'}</option>
            <option value="night">{ar ? 'ليلي' : 'Night'}</option>
            <option value="media">{ar ? 'وسائط' : 'Media'}</option>
          </select>
        </div>

        <div className="inspector-field">
          <label htmlFor={`ins-spd-${task.id}`} style={{ display: 'inline-flex', alignItems: 'center', gap: 5 }}>
            <Gauge size={12} />
            <span>{ar ? 'سقف سرعة المهمة' : 'Task speed cap'}</span>
          </label>
          <select
            id={`ins-spd-${task.id}`}
            className="argon-select"
            value={
              [0, 512 * 1024, 1024 * 1024, 2 * 1024 * 1024, 5 * 1024 * 1024].includes(
                task.speedLimitBytesPerSec || 0
              )
                ? task.speedLimitBytesPerSec || 0
                : -1
            }
            onChange={(e) => {
              const val = Number(e.target.value);
              if (val >= 0) {
                void downloadManager.setTaskSpeedLimit(task.id, val);
              }
            }}
          >
            <option value={0}>{ar ? 'غير محدود' : 'Unlimited'}</option>
            <option value={512 * 1024}>512 KB/s</option>
            <option value={1024 * 1024}>1 MB/s</option>
            <option value={2 * 1024 * 1024}>2 MB/s</option>
            <option value={5 * 1024 * 1024}>5 MB/s</option>
            {![0, 512 * 1024, 1024 * 1024, 2 * 1024 * 1024, 5 * 1024 * 1024].includes(
              task.speedLimitBytesPerSec || 0
            ) && (
              <option value={-1}>
                {Math.round((task.speedLimitBytesPerSec || 0) / 1024)} KB/s
              </option>
            )}
          </select>
          <div className="inspector-custom-speed">
            <input
              type="number"
              min={0}
              aria-label={ar ? 'حد السرعة المخصص بالكيلوبايت' : 'Custom speed limit in KB/s'}
              placeholder={ar ? 'مخصص KB/s' : 'Custom KB/s'}
              value={customSpeedKbps}
              onChange={(e) => setCustomSpeedKbps(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  const kbps = Math.max(0, Math.floor(Number(customSpeedKbps) || 0));
                  void downloadManager.setTaskSpeedLimit(task.id, kbps * 1024);
                  setCustomSpeedKbps('');
                }
              }}
            />
            <button
              type="button"
              className="text-button"
              onClick={() => {
                const kbps = Math.max(0, Math.floor(Number(customSpeedKbps) || 0));
                void downloadManager.setTaskSpeedLimit(task.id, kbps * 1024);
                setCustomSpeedKbps('');
              }}
            >
              {ar ? 'تطبيق' : 'Set'}
            </button>
          </div>
        </div>
      </div>

      {/* Metadata */}
      <dl className="inspector-meta">
        {task.torrentInfo && (
          <>
            <div className="inspector-meta-row">
              <dt>
                <Magnet size={11} className="torrent-accent" />
                <bdi dir="ltr">BTIH</bdi>
              </dt>
              <dd className="torrent-accent inspector-meta-mono" dir="ltr">
                <bdi dir="ltr">{task.torrentInfo.infoHash}</bdi>
              </dd>
            </div>
            {task.torrentInfo.files.length > 0 && (
              <div className="inspector-meta-row">
                <dt>{ar ? 'المحتوى' : 'Contents'}</dt>
                <dd dir="auto">
                  <details>
                    <summary style={{ cursor: 'pointer', userSelect: 'none' }}>
                      {task.torrentInfo.files.length} {ar ? 'ملف' : 'files'} (<bdi dir="ltr">{formatBytes(task.torrentInfo.totalLength)}</bdi>)
                    </summary>
                    <div className="inspector-torrent-files">
                      {task.torrentInfo.files.map((file, idx) => (
                        <div key={`${file.path}-${idx}`} className="inspector-torrent-file">
                          <span dir="ltr" className="inspector-torrent-file-name">
                            {file.path}
                          </span>
                          <bdi dir="ltr" className="inspector-torrent-file-size">
                            {formatBytes(file.length)}
                          </bdi>
                        </div>
                      ))}
                    </div>
                  </details>
                </dd>
              </div>
            )}
          </>
        )}
        <div className="inspector-meta-row">
          <dt>{ar ? 'النطاقات' : 'Ranges'}</dt>
          <dd>
            {task.probed
              ? task.acceptRanges
                ? ar ? 'مدعوم (متعدد)' : 'Supported (Segmented)'
                : ar ? 'اتصال واحد فقط' : 'Single-stream only'
              : ar ? 'قيد الفحص' : 'Pending probe'}
          </dd>
        </div>
        {task.etag && (
          <div className="inspector-meta-row">
            <dt>ETag</dt>
            <dd className="inspector-meta-mono" dir="ltr">
              {task.etag}
            </dd>
          </div>
        )}
        {task.savePath && (
          <div className="inspector-meta-row">
            <dt>{ar ? 'المسار' : 'Path'}</dt>
            <dd className="inspector-meta-mono" dir="ltr">
              {task.savePath}
            </dd>
          </div>
        )}
      </dl>

      {/* Replace expired URL */}
      {(task.status === 'paused' || task.status === 'error') && (
        <form
          className="refresh-url inspector-refresh-url"
          onSubmit={async (e) => {
            e.preventDefault();
            try {
              await downloadManager.refreshTaskUrl(task.id, replacementUrl);
              setReplacementUrl('');
              setActionError('');
            } catch (err) {
              setActionError(String(err));
            }
          }}
        >
          <label htmlFor={`ins-ref-${task.id}`}>{ar ? 'استبدال رابط منتهٍ' : 'Replace expired URL'}</label>
          <div>
            <input
              ref={refreshInputRef}
              id={`ins-ref-${task.id}`}
              type="url"
              dir="ltr"
              required
              value={replacementUrl}
              onChange={(e) => setReplacementUrl(e.target.value)}
              placeholder="https://example.com/file.zip?new-token"
            />
            <button className="action-button" disabled={!replacementUrl.trim()}>
              {ar ? 'استئناف' : 'Resume'}
            </button>
          </div>
        </form>
      )}

      {/* Actions */}
      <div className="detail-actions">
        <button
          className="action-button"
          onClick={() => {
            void writeClipboardText(task.originalUrl || task.url)
              .then(() => {
                setCopied(true);
                if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
                copyTimerRef.current = setTimeout(() => setCopied(false), 1600);
              })
              .catch((e) => setActionError(String(e)));
          }}
        >
          {copied ? <Check size={14} /> : <Copy size={14} />}
          <span>{copied ? (ar ? 'تم النسخ' : 'Copied') : ar ? 'نسخ الرابط' : 'Copy link'}</span>
        </button>

        {completed && task.savePath && !android && (
          <button className="action-button" onClick={() => void downloadManager.openFolder(task.savePath).catch((e) => setActionError(String(e)))}>
            <FolderOpen size={14} />
            <span>{ar ? 'فتح المجلد' : 'Open folder'}</span>
          </button>
        )}

        {completed && task.savePath && (
          <button
            type="button"
            className="action-button"
            disabled={sendBusy}
            onClick={() => {
              if (readyPeers.length === 0) {
                onOpenSharing?.();
              } else if (readyPeers.length === 1) {
                void sendToPeers([readyPeers[0]]);
              } else {
                setPeerMenuOpen((v) => {
                  const next = !v;
                  if (next && selectedPeerIds.size === 0) {
                    setSelectedPeerIds(new Set(readyPeers.map((p) => p.id)));
                  }
                  return next;
                });
              }
            }}
          >
            <Send size={14} />
            <span>
              {sendBusy
                ? (ar ? 'جارٍ الإرسال…' : 'Sending…')
                : readyPeers.length === 0
                  ? (ar ? 'اقتران جهاز' : 'Pair device')
                  : (ar ? 'إرسال لجهاز' : 'Send to device')}
            </span>
          </button>
        )}

        {completed && task.savePath && android && (
          <>
            <button className="action-button" onClick={() => void downloadManager.openFile(task.savePath).catch((e) => setActionError(String(e)))}>
              <ExternalLink size={14} />
              <span>{ar ? 'فتح' : 'Open'}</span>
            </button>
            <button className="action-button" onClick={() => void downloadManager.shareFile(task.savePath).catch((e) => setActionError(String(e)))}>
              <Share2 size={14} />
              <span>{ar ? 'مشاركة' : 'Share'}</span>
            </button>
          </>
        )}

        {!android && task.filename.toLowerCase().endsWith('.zip') && task.url.startsWith('http') && (
          <button
            className="action-button"
            disabled={zipLoading}
            onClick={async () => {
              setZipLoading(true);
              setZipStatus('');
              try {
                const entries = await downloadManager.zipPeekList(task.url, task.headers);
                setZipEntries(entries);
              } catch (e) {
                setActionError(String(e));
              } finally {
                setZipLoading(false);
              }
            }}
          >
            <Archive size={14} />
            <span>{zipLoading ? (ar ? 'جارٍ القراءة…' : 'Peeking…') : ar ? 'معاينة محتوى ZIP' : 'Peek ZIP'}</span>
          </button>
        )}
      </div>

      {peerMenuOpen && readyPeers.length > 1 && (
        <div className="inspector-peer-menu" role="group" aria-label={ar ? 'اختر الأجهزة المستقبلة' : 'Select recipient devices'}>
          {readyPeers.map((peer) => {
            const checked = selectedPeerIds.has(peer.id);
            return (
              <label key={peer.id} className="inspector-peer-item">
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8, minWidth: 0 }}>
                  <input
                    type="checkbox"
                    checked={checked}
                    onChange={() => togglePeerSelection(peer.id)}
                  />
                  <span dir="auto">{peer.name}</span>
                </span>
              </label>
            );
          })}
          <button
            type="button"
            className="action-button primary"
            style={{ marginTop: 4, minHeight: 32, fontSize: 12 }}
            disabled={sendBusy || selectedReadyPeers.length === 0}
            onClick={() => void sendToPeers(selectedReadyPeers)}
          >
            <Send size={13} />
            <span>
              {ar
                ? `إرسال إلى المحدد (${selectedReadyPeers.length})`
                : `Send to selected (${selectedReadyPeers.length})`}
            </span>
          </button>
        </div>
      )}

      {sendStatus && (
        <p className="inspector-send-status" role="status">{sendStatus}</p>
      )}

      {zipEntries && (
        <InspectorZipExplorer
          lang={lang}
          task={task}
          zipEntries={zipEntries}
          zipStatus={zipStatus}
          onSetZipStatus={setZipStatus}
          onActionError={setActionError}
        />
      )}

      {/* SHA-256 Checksum */}
      {completed && (
        <div className="checksum-line">
          <ShieldCheck size={14} className="accent-text" />
          {task.checksum?.actual ? (
            <button
              type="button"
              className="text-button inspector-hash-btn"
              dir="ltr"
              title={ar ? 'اضغط لنسخ البصمة الكاملة' : 'Click to copy full SHA-256'}
              onClick={() => {
                void writeClipboardText(task.checksum!.actual!)
                  .then(() => {
                    setHashCopied(true);
                    if (hashTimerRef.current) clearTimeout(hashTimerRef.current);
                    hashTimerRef.current = setTimeout(() => setHashCopied(false), 1600);
                  })
                  .catch((e) => setActionError(String(e)));
              }}
            >
              <span className="hash-value" style={{ fontFamily: 'var(--font-mono)' }}>
                {hashCopied
                  ? (ar ? 'تم نسخ البصمة' : 'Copied SHA-256')
                  : <bdi dir="ltr">{`SHA-256: ${task.checksum.actual.slice(0, 18)}…${task.checksum.actual.slice(-6)}${task.checksum.verified ? ' · ✓' : ''}`}</bdi>}
              </span>
              {hashCopied ? <Check size={12} className="status-ok" /> : <Copy size={12} />}
            </button>
          ) : (
            <button
              className="text-button"
              disabled={verifying}
              onClick={async () => {
                setVerifying(true);
                try {
                  const res = await downloadManager.verifyHash(task.id);
                  if (!res) {
                    setActionError(ar ? 'تعذّر التحقق من بصمة الملف.' : 'Could not verify file checksum.');
                  }
                } catch (e) {
                  setActionError(String(e));
                } finally {
                  setVerifying(false);
                }
              }}
            >
              {verifying ? (ar ? 'جارٍ الحساب…' : 'Calculating…') : ar ? 'فحص بصمة SHA-256' : 'Verify SHA-256'}
            </button>
          )}
        </div>
      )}

      {actionError && (
        <div className="task-action-error-banner" role="alert">
          <AlertCircle size={14} className="error-icon" />
          <span className="error-text">{humanizeErrorMessage(actionError, lang)}</span>
          <button
            type="button"
            className="icon-button error-dismiss"
            onClick={() => setActionError('')}
            aria-label={ar ? 'إغلاق' : 'Dismiss'}
          >
            <X size={12} />
          </button>
        </div>
      )}
    </aside>
  );
}
