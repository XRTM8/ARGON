import { memo, useEffect, useRef, useState } from 'react';
import {
  Play,
  Pause,
  ChevronDown,
  ExternalLink,
  Send,
  Eye,
  X,
  AlertCircle,
  File,
  Share2,
  Magnet,
  ArrowUp,
  ArrowDown
} from 'lucide-react';
import type { DownloadTask } from '../types/downloader';
import { formatBytes, formatSpeed, formatEta, formatDisplayFilename, humanizeErrorMessage } from '../core/segmentation';
import { diagnoseDownloadError } from '../core/errorDiagnostics';
import { downloadHost } from '../core/downloadInput';
import { downloadManager } from '../core/downloadManager';
import { isAndroidRuntime } from '../core/safeArea';
import { telemetryStore } from '../core/telemetryStore';
import { TaskCardDetails } from './tasks/TaskCardDetails';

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

export const TaskCard = memo(function TaskCard({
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
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [execWarning, setExecWarning] = useState(false);
  const [actionError, setActionError] = useState('');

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
    queued: task.queueId === 'night' ? (ar ? 'بانتظار الجدول الليلي' : 'Awaiting night window') : (ar ? 'في الانتظار' : 'Queued'),
    paused: ar ? 'متوقف مؤقتاً' : 'Paused',
    completed: ar ? 'مكتمل' : 'Completed',
    error: ar ? 'يحتاج انتباهك' : 'Needs attention',
    downloading: task.mediaFinalizing
      ? (ar ? 'جارٍ دمج الوسائط…' : 'Merging media…')
      : task.downloadedBytes === 0 && !task.probed && task.queueId === 'media'
        ? (ar ? 'جارٍ استخراج الرابط…' : 'Extracting media…')
        : task.downloadedBytes === 0
          ? (ar ? 'جارٍ الاتصال…' : 'Connecting…')
          : known && task.downloadedBytes >= task.totalBytes
            ? (ar ? 'جارٍ الحفظ…' : 'Finalizing…')
            : (ar ? 'جارٍ التنزيل' : 'Downloading')
  }[task.status];

  const queueLabel = task.queueId === 'night' ? (ar ? 'ليلي' : 'Night') : task.queueId === 'media' ? (ar ? 'وسائط' : 'Media') : '';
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
          <h3 title={task.filename} dir="auto">{formatDisplayFilename(task.filename, 42)}</h3>
          <div className="download-source">
            <bdi dir="ltr">{downloadHost(task.originalUrl || task.url)}</bdi>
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
          <span className="task-status"><i />{status}</span>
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
            <button className="icon-button" onClick={() => onPause(task.id)} aria-label={ar ? 'إيقاف مؤقت' : 'Pause'} title={ar ? 'إيقاف مؤقت' : 'Pause'}>
              <Pause size={16} />
            </button>
          )}
          {(task.status === 'paused' || task.status === 'error') && (
            <button className="icon-button" onClick={() => onResume(task.id)} aria-label={ar ? 'إعادة المحاولة' : 'Resume or retry'} title={ar ? 'استئناف / إعادة المحاولة' : 'Resume / retry'}>
              <Play size={16} />
            </button>
          )}
          {task.status === 'queued' && (
            <>
              <button className="icon-button" onClick={() => downloadManager.bumpTaskQueue(task.id, true)} aria-label={ar ? 'تقديم للأعلى في الطابور' : 'Move to top of queue'} title={ar ? 'تقديم للأعلى في الطابور' : 'Move to top of queue'}>
                <ArrowUp size={15} />
              </button>
              <button className="icon-button" onClick={() => downloadManager.bumpTaskQueue(task.id, false)} aria-label={ar ? 'تأخير في الطابور' : 'Move to bottom of queue'} title={ar ? 'تأخير في الطابور' : 'Move to bottom of queue'}>
                <ArrowDown size={15} />
              </button>
            </>
          )}
          {task.status === 'queued' && onStartImmediately && (
            <button className="icon-button" onClick={() => onStartImmediately(task.id)} aria-label={ar ? 'بدء الآن' : 'Start now'} title={ar ? 'بدء الآن' : 'Start now'}>
              <Play size={16} />
            </button>
          )}
          {canPreview && (
            <button className="icon-button" onClick={() => void action(() => downloadManager.openFile(task.savePath))} aria-label={ar ? 'معاينة الوسائط أثناء التنزيل' : 'Preview media in-progress'} title={ar ? 'معاينة الوسائط أثناء التنزيل' : 'Preview media in-progress'}>
              <Eye size={16} />
            </button>
          )}
          {completed && (
            <button className="icon-button" onClick={open} aria-label={ar ? 'فتح الملف' : 'Open file'} title={ar ? 'فتح الملف' : 'Open file'}>
              <ExternalLink size={16} />
            </button>
          )}
          {completed && android && task.savePath && (
            <button className="icon-button" onClick={() => void action(() => downloadManager.shareFile(task.savePath))} aria-label={ar ? 'مشاركة الملف' : 'Share file'} title={ar ? 'مشاركة الملف' : 'Share file'}>
              <Share2 size={16} />
            </button>
          )}
          {completed && task.savePath && onShare && (
            <button className="icon-button hide-on-mobile-action" onClick={() => onShare(task)} aria-label={ar ? 'إرسال لجهاز' : 'Send to device'} title={ar ? 'إرسال لجهاز' : 'Send to device'}>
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

      {task.errorMessage && (() => {
        const diag = diagnoseDownloadError(task.errorMessage, lang);
        return (
          <div className="task-error" role="alert">
            <AlertCircle size={14} />
            <span style={{ flex: 1 }}>
              <strong>{diag.title}</strong>
              {diag.code === 'unknown' && diag.detail !== diag.title ? ` — ${diag.detail}` : ''}
            </span>
            {!expanded && (
              <button
                type="button"
                className="text-button"
                style={{ flexShrink: 0, color: 'var(--argon-accent)' }}
                onClick={() => setExpanded(true)}
              >
                {diag.recovery === 'refresh_url'
                  ? (ar ? 'استبدال الرابط' : 'Replace URL')
                  : (ar ? 'التفاصيل' : 'Details')}
              </button>
            )}
          </div>
        );
      })()}

      {task.resumeNotice && (
        <p className="task-resume-notice" role="status">
          {task.resumeNotice === 'range-rejected'
            ? (ar ? 'أُعيد التنزيل من البداية لأن الخادم رفض طلب الأجزاء.' : 'Restarted from the beginning because the server rejected the byte ranges.')
            : (ar ? 'أُعيد التنزيل من البداية لتعذّر التحقق من تطابق الملف.' : 'Restarted from the beginning because the existing data could not be verified against the remote file.')}
        </p>
      )}

      {expanded && (
        <TaskCardDetails
          task={task}
          lang={lang}
          android={android}
          active={active}
          completed={completed}
          canPreview={canPreview}
          confirmDelete={confirmDelete}
          onToggleConfirmDelete={() => setConfirmDelete(!confirmDelete)}
          onRestart={onRestart}
          onAction={action}
          onActionError={setActionError}
        />
      )}

      {confirmDelete && (
        <div className="row-confirm" role="group" aria-label={ar ? 'خيارات الإزالة' : 'Removal options'}>
          <span>{ar ? 'إزالة من القائمة أم حذف الملف من القرص؟' : 'Remove from the list or delete the file from disk?'}</span>
          <button className="action-button" onClick={() => onRemove(task.id, false)}>{ar ? 'من القائمة فقط' : 'List only'}</button>
          {task.savePath && (
            <button className="action-button danger-text" onClick={() => onRemove(task.id, true)}>{ar ? 'حذف الملف نهائياً' : 'Delete file permanently'}</button>
          )}
          <button className="icon-button" aria-label={ar ? 'إلغاء' : 'Cancel'} onClick={() => setConfirmDelete(false)}><X size={14} /></button>
        </div>
      )}

      {execWarning && (
        <div className="row-confirm" role="alert">
          <AlertCircle size={16} />
          <span>{ar ? 'هذا ملف تنفيذي. افتحه فقط إذا كنت تثق بمصدره.' : 'This is an executable. Open it only if you trust its source.'}</span>
          <button className="action-button" onClick={() => { setExecWarning(false); void action(() => downloadManager.openFile(task.savePath)); }}>{ar ? 'فتح الملف' : 'Open file'}</button>
          <button className="action-button" onClick={() => setExecWarning(false)}>{ar ? 'إلغاء' : 'Cancel'}</button>
        </div>
      )}

      {actionError && (
        <div className="task-action-error-banner" role="alert">
          <AlertCircle size={14} className="error-icon" />
          <span className="error-text">{humanizeErrorMessage(actionError, lang)}</span>
          <button type="button" className="icon-button error-dismiss" onClick={() => setActionError('')} aria-label={ar ? 'إغلاق' : 'Dismiss'}><X size={12} /></button>
        </div>
      )}
    </article>
  );
});
