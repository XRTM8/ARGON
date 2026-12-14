import { useEffect, useRef, useState } from 'react';
import {
  Play,
  Pause,
  Trash2,
  FolderOpen,
  Copy,
  Check,
  ChevronDown,
  ExternalLink,
  RotateCcw,
  Send,
  Eye,
  X,
  AlertCircle,
  File,
  ShieldCheck,
  Share2,
  Magnet,
  ArrowUp,
  ArrowDown
} from 'lucide-react';
import type { DownloadTask, QueueId } from '../types/downloader';
import { formatBytes, formatSpeed, formatEta, humanizeErrorMessage } from '../core/segmentation';
import { writeClipboardText } from '../core/clipboard';
import { downloadHost } from '../core/downloadInput';
import { downloadManager } from '../core/downloadManager';
import { isAndroidRuntime } from '../core/safeArea';
import { telemetryStore } from '../core/telemetryStore';

interface Props {
  task: DownloadTask;
  lang: 'ar' | 'en';
  onPause: (id: string) => void;
  onResume: (id: string) => void;
  onRemove: (id: string, disk?: boolean) => void;
  onStartImmediately?: (id: string) => void;
  onRestart?: (id: string) => void;
  isSelected?: boolean;
  isInspected?: boolean;
  onInspect?: (id: string) => void;
  onToggleSelect?: (id: string) => void;
  onShare?: (task: DownloadTask) => void;
}

export function TaskCard({
  task,
  lang,
  onPause,
  onResume,
  onRemove,
  onStartImmediately,
  onRestart,
  isSelected,
  isInspected,
  onInspect,
  onToggleSelect,
  onShare
}: Props) {
  const ar = lang === 'ar';
  const android = isAndroidRuntime();
  const [expanded, setExpanded] = useState(false);
  const [copied, setCopied] = useState(false);
  const [hashCopied, setHashCopied] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [execWarning, setExecWarning] = useState(false);
  const [showRefreshForm, setShowRefreshForm] = useState(false);
  const [actionError, setActionError] = useState('');
  const [replacementUrl, setReplacementUrl] = useState('');

  const completed = task.status === 'completed';
  const active = task.status === 'downloading';
  const known = task.totalBytes > 0;
  const ratio = completed ? 1 : known ? Math.min(1, Math.max(0, task.downloadedBytes / task.totalBytes)) : 0;
  const percent = completed ? 100 : known ? Math.min(100, Math.floor(ratio * 100)) : 0;

  const progressBarRef = useRef<HTMLSpanElement | null>(null);
  const bytesRef = useRef<HTMLSpanElement | null>(null);
  const speedRef = useRef<HTMLElement | null>(null);
  const etaRef = useRef<HTMLSpanElement | null>(null);
  const compactRateRef = useRef<HTMLSpanElement | null>(null);

  useEffect(() => {
    if (!active) return;
    telemetryStore.registerTaskDom(task.id, {
      progressBar: progressBarRef.current,
      bytesText: bytesRef.current,
      speedText: speedRef.current,
      etaText: etaRef.current,
      compactRateText: compactRateRef.current
    });
    return () => telemetryStore.unregisterTaskDom(task.id);
  }, [active, task.id]);
  const status = {
    queued:
      task.queueId === 'night'
        ? ar ? 'بانتظار الجدول الليلي' : 'Awaiting night window'
        : ar ? 'في الانتظار' : 'Queued',
    paused: ar ? 'متوقف مؤقتاً' : 'Paused',
    completed: ar ? 'مكتمل' : 'Completed',
    error: ar ? 'يحتاج انتباهك' : 'Needs attention',
    downloading:
      task.mediaFinalizing
        ? ar ? 'جارٍ دمج الوسائط…' : 'Merging media…'
        : task.downloadedBytes === 0 && !task.probed && task.queueId === 'media'
        ? ar ? 'جارٍ استخراج الرابط…' : 'Extracting media…'
        : task.downloadedBytes === 0
          ? ar ? 'جارٍ الاتصال…' : 'Connecting…'
          : known && task.downloadedBytes >= task.totalBytes
            ? ar ? 'جارٍ الحفظ…' : 'Finalizing…'
            : ar ? 'جارٍ التنزيل' : 'Downloading'
  }[task.status];

  const queueLabel =
    task.queueId === 'night'
      ? ar ? 'ليلي' : 'Night'
      : task.queueId === 'media'
        ? ar ? 'وسائط' : 'Media'
        : '';

  const rawExt = task.filename.includes('.') ? task.filename.split('.').pop()!.toUpperCase() : '';
  const extension = rawExt === 'TORRENT' ? 'TOR' : rawExt.slice(0, 5);
  const action = async (operation: () => Promise<unknown>) => {
    try {
      setActionError('');
      await operation();
    } catch (error) {
      setActionError(String(error));
    }
  };
  const open = () => {
    if (/\.(exe|bat|cmd|msi|ps1|vbs|reg|scr|com|pif|jar)$/i.test(task.filename)) setExecWarning(true);
    else void action(() => downloadManager.openFile(task.savePath));
  };
  const isMedia = task.category === 'media' || /\.(mp4|mkv|webm|avi|mov|mp3|m4a|flac|wav|ogg)$/i.test(task.filename);
  const canPreview = !completed && isMedia && !!task.savePath && task.downloadedBytes >= 2 * 1024 * 1024;

  return (
    <article
      className={`download-row ${isSelected ? 'is-selected' : ''} ${isInspected ? 'is-inspected' : ''}`}
      data-status={task.status}
    >
      <div className="download-row-main">
        <input
          type="checkbox"
          className="task-check"
          checked={!!isSelected}
          onChange={() => onToggleSelect?.(task.id)}
          aria-label={`${ar ? 'تحديد' : 'Select'} ${task.filename}`}
        />
        <div className="file-tile" aria-hidden="true">
          {extension || <File size={17} />}
        </div>
        <div
          className="download-identity"
          role="button"
          tabIndex={0}
          onKeyDown={(event) => {
            if (event.key === 'Enter' || event.key === ' ') {
              event.preventDefault();
              event.currentTarget.click();
            }
          }}
          onClick={() => {
            if (typeof window !== 'undefined' && window.innerWidth <= 1260) {
              setExpanded((prev) => !prev);
            } else if (onInspect) {
              onInspect(task.id);
            } else {
              setExpanded((prev) => !prev);
            }
          }}
        >
          <h3 title={task.filename} dir="auto">
            {task.filename}
          </h3>
          <div className="download-source">
            <span dir="ltr">{downloadHost(task.originalUrl || task.url)}</span>
            {(task.torrentInfo || task.category === 'torrents') && (
              <span className="queue-pill is-torrent">
                <Magnet size={10} style={{ display: 'inline', verticalAlign: 'middle', marginInlineEnd: 3 }} />
                Torrent
              </span>
            )}
            {task.mediaInfo?.quality && <span className="queue-pill">{task.mediaInfo.quality}</span>}
            {queueLabel && <span className="queue-pill">{queueLabel}</span>}
            {task.status === 'queued' && (task.queuePriority ?? 0) !== 0 && (
              <span
                className={`queue-pill ${(task.queuePriority ?? 0) > 0 ? 'is-priority-high' : 'is-priority-low'}`}
                title={ar ? `أولوية الطابور: ${task.queuePriority}` : `Queue priority: ${task.queuePriority}`}
              >
                {(task.queuePriority ?? 0) > 0 ? '↑ ' : '↓ '}
                {ar ? 'أولوية' : 'Priority'} {task.queuePriority! > 0 ? `+${task.queuePriority}` : task.queuePriority}
              </span>
            )}
          </div>
        </div>

        <div className="download-transfer">
          <span className="task-status">
            <i />
            {status}
          </span>
          <span ref={bytesRef} className="transfer-numbers" dir="ltr">
            {completed
              ? formatBytes(task.totalBytes || task.downloadedBytes)
              : known || task.downloadedBytes > 0
                ? `${formatBytes(task.downloadedBytes)}${known ? ` / ${formatBytes(task.totalBytes)}` : ''}`
                : ''}
          </span>
          {active && (
            <span ref={compactRateRef} className="compact-rate" dir="ltr">
              {task.speedBytesPerSec > 0
                ? `${formatSpeed(task.speedBytesPerSec)}${task.etaSeconds > 0 ? ` · ${formatEta(task.etaSeconds)}` : ''}`
                : ''}
            </span>
          )}
        </div>

        <div className="download-rate" dir="ltr">
          <strong ref={speedRef}>
            {active && task.speedBytesPerSec > 0
              ? formatSpeed(task.speedBytesPerSec)
              : completed
                ? '100%'
                : known && task.downloadedBytes > 0
                  ? `${percent}%`
                  : '—'}
          </strong>
          <span ref={etaRef}>{active && task.etaSeconds > 0 ? formatEta(task.etaSeconds) : ''}</span>
        </div>

        <div className="row-actions">
          {active && (
            <button
              className="icon-button"
              onClick={() => onPause(task.id)}
              aria-label={ar ? 'إيقاف مؤقت' : 'Pause'}
              title={ar ? 'إيقاف مؤقت' : 'Pause'}
            >
              <Pause size={16} />
            </button>
          )}
          {(task.status === 'paused' || task.status === 'error') && (
            <button
              className="icon-button"
              onClick={() => onResume(task.id)}
              aria-label={ar ? 'إعادة المحاولة' : 'Resume or retry'}
              title={ar ? 'استئناف / إعادة المحاولة' : 'Resume / retry'}
            >
              <Play size={16} />
            </button>
          )}
          {task.status === 'queued' && (
            <>
              <button
                className="icon-button"
                onClick={() => downloadManager.bumpTaskQueue(task.id, true)}
                aria-label={ar ? 'تقديم للأعلى في الطابور' : 'Move to top of queue'}
                title={ar ? 'تقديم للأعلى في الطابور' : 'Move to top of queue'}
              >
                <ArrowUp size={15} />
              </button>
              <button
                className="icon-button"
                onClick={() => downloadManager.bumpTaskQueue(task.id, false)}
                aria-label={ar ? 'تأخير في الطابور' : 'Move to bottom of queue'}
                title={ar ? 'تأخير في الطابور' : 'Move to bottom of queue'}
              >
                <ArrowDown size={15} />
              </button>
            </>
          )}
          {task.status === 'queued' && onStartImmediately && (
            <button
              className="icon-button"
              onClick={() => onStartImmediately(task.id)}
              aria-label={ar ? 'بدء الآن' : 'Start now'}
              title={ar ? 'بدء الآن' : 'Start now'}
            >
              <Play size={16} />
            </button>
          )}
          {canPreview && (
            <button
              className="icon-button"
              onClick={() => void action(() => downloadManager.openFile(task.savePath))}
              aria-label={ar ? 'معاينة الوسائط أثناء التنزيل' : 'Preview media in-progress'}
              title={ar ? 'معاينة الوسائط أثناء التنزيل' : 'Preview media in-progress'}
            >
              <Eye size={16} />
            </button>
          )}
          {completed && (
            <button
              className="icon-button"
              onClick={open}
              aria-label={ar ? 'فتح الملف' : 'Open file'}
              title={ar ? 'فتح الملف' : 'Open file'}
            >
              <ExternalLink size={16} />
            </button>
          )}
          {completed && android && task.savePath && (
            <button
              className="icon-button"
              onClick={() => void action(() => downloadManager.shareFile(task.savePath))}
              aria-label={ar ? 'مشاركة الملف' : 'Share file'}
              title={ar ? 'مشاركة الملف' : 'Share file'}
            >
              <Share2 size={16} />
            </button>
          )}
          {completed && task.savePath && onShare && (
            <button
              className="icon-button hide-on-mobile-action"
              onClick={() => onShare(task)}
              aria-label={ar ? 'إرسال لجهاز' : 'Send to device'}
              title={ar ? 'إرسال لجهاز' : 'Send to device'}
            >
              <Send size={16} />
            </button>
          )}
          <button
            className="icon-button details-toggle"
            aria-expanded={expanded}
            aria-controls={`details-${task.id}`}
            onClick={() => setExpanded(!expanded)}
            aria-label={ar ? 'تفاصيل التنزيل' : 'Download details'}
            title={ar ? 'التفاصيل والإجراءات' : 'Details and actions'}
          >
            <ChevronDown size={16} className={expanded ? 'rotate-180' : ''} />
          </button>
        </div>
      </div>

      {!completed && (
        <div
          className="row-progress"
          role="progressbar"
          aria-label={`${task.filename}: ${status}`}
          aria-valuenow={known ? percent : undefined}
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuetext={known ? `${percent}%` : status}
        >
          <span ref={progressBarRef} style={{ transform: `scaleX(${ratio})` }} />
        </div>
      )}

      {task.errorMessage && (
        <p className="task-error">
          <AlertCircle size={14} />
          <span>{humanizeErrorMessage(task.errorMessage, lang)}</span>
        </p>
      )}

      {task.resumeNotice && (
        <p className="task-resume-notice" role="status">
          {task.resumeNotice === 'range-rejected'
            ? (ar ? 'أُعيد التنزيل من البداية لأن الخادم رفض طلب الأجزاء.' : 'Restarted from the beginning because the server rejected the byte ranges.')
            : (ar ? 'أُعيد التنزيل من البداية لتعذّر التحقق من تطابق الملف.' : 'Restarted from the beginning because the existing data could not be verified against the remote file.')}
        </p>
      )}

      {expanded && (
        <div className="task-details" id={`details-${task.id}`}>
          <dl>
            <div>
              <dt>{ar ? 'الرابط' : 'Source'}</dt>
              <dd dir="ltr">{task.originalUrl || task.url}</dd>
            </div>
            {task.savePath && (
              <div>
                <dt>{ar ? 'المسار' : 'Saved to'}</dt>
                <dd dir="ltr">{task.savePath}</dd>
              </div>
            )}
            {task.probed && (
              <div>
                <dt>{ar ? 'الاتصالات' : 'Streams'}</dt>
                <dd>
                  {task.chunks.length}
                  {task.acceptRanges === false
                    ? ar ? ' · لا يدعم الاستئناف' : ' · Single stream'
                    : ''}
                  {task.method && task.method !== 'GET' ? ` · ${task.method}` : ''}
                  {task.retryCount && task.retryCount > 0
                    ? ar ? ` · محاولة ${task.retryCount}` : ` · Retry #${task.retryCount}`
                    : ''}
                </dd>
              </div>
            )}
            {task.mirrors && task.mirrors.length > 0 && (
              <div>
                <dt>{ar ? 'الروابط البديلة' : 'Mirrors'}</dt>
                <dd dir="ltr">
                  {task.activeMirrorIndex !== undefined && task.activeMirrorIndex > 0
                    ? `${ar ? 'مفعل #' : 'Active #'}${task.activeMirrorIndex} · `
                    : ''}
                  {task.mirrors.length} {ar ? 'متاح' : 'configured'}
                </dd>
              </div>
            )}
          </dl>

          <div className="task-inline-controls">
            <label>
              <span>{ar ? 'الطابور' : 'Queue'}</span>
              <select
                className="argon-select"
                value={task.queueId || 'main'}
                onChange={(e) => downloadManager.setTaskQueue(task.id, e.target.value as QueueId)}
              >
                <option value="main">{ar ? 'رئيسي' : 'Main'}</option>
                <option value="night">{ar ? 'ليلي' : 'Night'}</option>
                <option value="media">{ar ? 'وسائط' : 'Media'}</option>
              </select>
            </label>
            <label>
              <span>{ar ? 'سقف السرعة' : 'Speed cap'}</span>
              <select
                className="argon-select"
                value={task.speedLimitBytesPerSec || 0}
                onChange={(e) => void downloadManager.setTaskSpeedLimit(task.id, Number(e.target.value))}
              >
                <option value={0}>{ar ? 'غير محدود' : 'Unlimited'}</option>
                <option value={512 * 1024}>512 KB/s</option>
                <option value={1024 * 1024}>1 MB/s</option>
                <option value={2 * 1024 * 1024}>2 MB/s</option>
                <option value={5 * 1024 * 1024}>5 MB/s</option>
              </select>
            </label>
          </div>

          {(task.status === 'paused' || task.status === 'error') && !showRefreshForm && (
            <div style={{ marginBottom: 10 }}>
              <button type="button" className="text-button" onClick={() => setShowRefreshForm(true)}>
                {ar ? 'تحديث رابط منتهي الصلاحية…' : 'Replace expired URL…'}
              </button>
            </div>
          )}

          {(task.status === 'paused' || task.status === 'error') && showRefreshForm && (
            <form
              className="refresh-url"
              onSubmit={async (event) => {
                event.preventDefault();
                try {
                  await downloadManager.refreshTaskUrl(task.id, replacementUrl);
                  setReplacementUrl('');
                  setActionError('');
                  setShowRefreshForm(false);
                } catch (error) {
                  setActionError(String(error));
                }
              }}
            >
              <label htmlFor={`refresh-${task.id}`}>
                {ar ? 'تحديث رابط منتهي الصلاحية' : 'Replace expired URL'}
              </label>
              <div>
                <input
                  id={`refresh-${task.id}`}
                  value={replacementUrl}
                  onChange={(event) => setReplacementUrl(event.target.value)}
                  type="url"
                  required
                  dir="ltr"
                  placeholder="https://example.com/file.zip?new-token"
                />
                <button className="action-button primary" disabled={!replacementUrl.trim()}>
                  {ar ? 'تحديث واستئناف' : 'Update'}
                </button>
              </div>
            </form>
          )}

          {active && task.chunks.length > 1 && (
            <div className="segment-track" aria-label={ar ? 'تقدم أجزاء الملف' : 'Segment progress'}>
              {task.chunks.map((chunk) => (
                <span key={chunk.index} title={`#${chunk.index + 1}`}>
                  <i
                    style={{
                      width: `${Math.min(100, (chunk.downloaded / Math.max(1, chunk.endByte - chunk.startByte + 1)) * 100)}%`
                    }}
                  />
                </span>
              ))}
            </div>
          )}

          <div className="detail-actions">
            {canPreview && (
              <button
                className="action-button"
                onClick={() => void action(() => downloadManager.openFile(task.savePath))}
              >
                <Eye size={14} />
                {ar ? 'معاينة أثناء التنزيل' : 'Preview in-progress'}
              </button>
            )}
            {completed && task.savePath && !android && (
              <button className="action-button" onClick={() => void action(() => downloadManager.openFolder(task.savePath))}>
                <FolderOpen size={14} />
                {ar ? 'عرض في المجلد' : 'Show in folder'}
              </button>
            )}
            {completed && task.savePath && android && (
              <button className="action-button" onClick={() => void action(() => downloadManager.shareFile(task.savePath))}>
                <Share2 size={14} />
                {ar ? 'مشاركة الملف' : 'Share file'}
              </button>
            )}
            <button
              className="action-button"
              onClick={() =>
                void action(async () => {
                  await writeClipboardText(task.originalUrl || task.url);
                  setCopied(true);
                  setTimeout(() => setCopied(false), 1800);
                })
              }
            >
              {copied ? <Check size={14} /> : <Copy size={14} />}
              {ar ? (copied ? 'تم النسخ' : 'نسخ الرابط') : copied ? 'Copied' : 'Copy link'}
            </button>
            {(completed || task.status === 'error') && onRestart && (
              <button className="action-button" onClick={() => onRestart(task.id)}>
                <RotateCcw size={14} />
                {ar ? 'إعادة التنزيل' : 'Download again'}
              </button>
            )}
            <button
              className="action-button danger-text"
              onClick={() => setConfirmDelete(!confirmDelete)}
              aria-expanded={confirmDelete}
            >
              <Trash2 size={14} />
              {ar ? 'إزالة' : 'Remove'}
            </button>
          </div>

          {completed && (
            <div className="checksum-line">
              <ShieldCheck size={14} className="accent-text" />
              {task.checksum?.actual ? (
                <button
                  type="button"
                  className="text-button"
                  style={{ fontSize: 11, padding: '2px 6px', gap: 6 }}
                  dir="ltr"
                  onClick={async () => {
                    await writeClipboardText(task.checksum!.actual!);
                    setHashCopied(true);
                    setTimeout(() => setHashCopied(false), 1800);
                  }}
                  title={ar ? 'اضغط لنسخ البصمة' : 'Click to copy full hash'}
                >
                  <span className="hash-value">
                    SHA-256: {task.checksum.actual.slice(0, 14)}…{task.checksum.actual.slice(-8)}
                    {task.checksum.verified ? ' · ✓' : ''}
                  </span>
                  {hashCopied ? <Check size={12} style={{ color: 'var(--argon-emerald)' }} /> : <Copy size={12} />}
                </button>
              ) : (
                <button
                  className="text-button"
                  disabled={verifying}
                  onClick={async () => {
                    setVerifying(true);
                    await action(async () => {
                      if (!(await downloadManager.verifyHash(task.id))) {
                        throw new Error(
                          ar
                            ? 'تعذّر حساب البصمة. تحقق من وجود الملف وإمكانية قراءته.'
                            : 'Could not calculate the hash. Check that the file exists and can be read.'
                        );
                      }
                    });
                    setVerifying(false);
                  }}
                >
                  {ar
                    ? verifying ? 'جارٍ حساب البصمة…' : 'حساب بصمة SHA-256'
                    : verifying ? 'Calculating…' : 'Calculate SHA-256'}
                </button>
              )}
              {task.checksum?.actual && !task.checksum.expected && (
                <span>{ar ? 'محسوبة؛ لا توجد بصمة للمقارنة.' : 'Calculated; no reference hash to compare.'}</span>
              )}
            </div>
          )}
        </div>
      )}

      {confirmDelete && (
        <div className="row-confirm" role="group" aria-label={ar ? 'خيارات الإزالة' : 'Removal options'}>
          <span>{ar ? 'إزالة من القائمة أم حذف الملف من القرص؟' : 'Remove from the list or delete the file from disk?'}</span>
          <button className="action-button" onClick={() => onRemove(task.id, false)}>
            {ar ? 'من القائمة فقط' : 'List only'}
          </button>
          {task.savePath && (
            <button className="action-button danger-text" onClick={() => onRemove(task.id, true)}>
              {ar ? 'حذف الملف نهائياً' : 'Delete file permanently'}
            </button>
          )}
          <button className="icon-button" aria-label={ar ? 'إلغاء' : 'Cancel'} onClick={() => setConfirmDelete(false)}>
            <X size={14} />
          </button>
        </div>
      )}

      {execWarning && (
        <div className="row-confirm" role="alert">
          <AlertCircle size={16} />
          <span>{ar ? 'هذا ملف تنفيذي. افتحه فقط إذا كنت تثق بمصدره.' : 'This is an executable. Open it only if you trust its source.'}</span>
          <button
            className="action-button"
            onClick={() => {
              setExecWarning(false);
              void action(() => downloadManager.openFile(task.savePath));
            }}
          >
            {ar ? 'فتح الملف' : 'Open file'}
          </button>
          <button className="action-button" onClick={() => setExecWarning(false)}>
            {ar ? 'إلغاء' : 'Cancel'}
          </button>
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
    </article>
  );
}
