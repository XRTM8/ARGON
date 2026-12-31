import { useEffect, useRef, useState } from 'react';
import {
  Trash2,
  FolderOpen,
  Copy,
  Check,
  RotateCcw,
  Eye,
  ShieldCheck,
  Share2
} from 'lucide-react';
import type { DownloadTask, QueueId } from '../../types/downloader';
import { writeClipboardText } from '../../core/clipboard';
import { downloadManager } from '../../core/downloadManager';

interface Props {
  task: DownloadTask;
  lang: 'ar' | 'en';
  android: boolean;
  active: boolean;
  completed: boolean;
  canPreview: boolean;
  confirmDelete: boolean;
  onToggleConfirmDelete: () => void;
  onRestart?: (id: string) => void;
  onAction: (op: () => Promise<unknown>) => Promise<void>;
  onActionError: (msg: string) => void;
}

export function TaskCardDetails({
  task,
  lang,
  android,
  active,
  completed,
  canPreview,
  confirmDelete,
  onToggleConfirmDelete,
  onRestart,
  onAction,
  onActionError
}: Props) {
  const ar = lang === 'ar';
  const [copied, setCopied] = useState(false);
  const [hashCopied, setHashCopied] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [showRefreshForm, setShowRefreshForm] = useState(false);
  const [replacementUrl, setReplacementUrl] = useState('');
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const hashTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => () => {
    if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
    if (hashTimerRef.current) clearTimeout(hashTimerRef.current);
  }, []);

  return (
    <div className="task-details" id={`details-${task.id}`}>
      <dl>
        <div>
          <dt>{ar ? 'الرابط' : 'Source'}</dt>
          <dd style={{ fontFamily: 'var(--font-mono)' }}><bdi dir="ltr">{task.originalUrl || task.url}</bdi></dd>
        </div>
        {task.savePath && (
          <div>
            <dt>{ar ? 'المسار' : 'Saved to'}</dt>
            <dd style={{ fontFamily: 'var(--font-mono)' }}><bdi dir="ltr">{task.savePath}</bdi></dd>
          </div>
        )}
        {task.probed && (
          <div>
            <dt>{ar ? 'الاتصالات' : 'Streams'}</dt>
            <dd>
              <bdi dir="ltr" className="tabular-nums">{task.chunks.length}</bdi>
              {task.acceptRanges === false ? (ar ? ' · لا يدعم الاستئناف' : ' · Single stream') : ''}
              {task.method && task.method !== 'GET' ? <> · <bdi dir="ltr">{task.method}</bdi></> : ''}
              {task.retryCount && task.retryCount > 0 ? (ar ? <> · محاولة <bdi dir="ltr" className="tabular-nums">{task.retryCount}</bdi></> : <> · Retry #<bdi dir="ltr" className="tabular-nums">{task.retryCount}</bdi></>) : ''}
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
              onActionError('');
              setShowRefreshForm(false);
            } catch (error) {
              onActionError(String(error));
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
          <button className="action-button" onClick={() => void onAction(() => downloadManager.openFile(task.savePath))}>
            <Eye size={14} />
            {ar ? 'معاينة أثناء التنزيل' : 'Preview in-progress'}
          </button>
        )}
        {completed && task.savePath && !android && (
          <button className="action-button" onClick={() => void onAction(() => downloadManager.openFolder(task.savePath))}>
            <FolderOpen size={14} />
            {ar ? 'عرض في المجلد' : 'Show in folder'}
          </button>
        )}
        {completed && task.savePath && android && (
          <button className="action-button" onClick={() => void onAction(() => downloadManager.shareFile(task.savePath))}>
            <Share2 size={14} />
            {ar ? 'مشاركة الملف' : 'Share file'}
          </button>
        )}
        <button
          className="action-button"
          onClick={() =>
            void onAction(async () => {
              await writeClipboardText(task.originalUrl || task.url);
              setCopied(true);
              if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
              copyTimerRef.current = setTimeout(() => setCopied(false), 1800);
            })
          }
        >
          {copied ? <Check size={14} /> : <Copy size={14} />}
          {ar ? (copied ? 'تم النسخ' : 'نسخ الرابط') : copied ? 'Copied' : 'Copy link'}
        </button>
        {(completed || task.status === 'error') && onRestart && (
          <button className="action-button" onClick={() => onRestart(task.id)}>
            <RotateCcw size={14} />
            {ar ? 'إعادة التنزيل' : 'Redownload'}
          </button>
        )}
        <button
          className="action-button danger-text"
          onClick={onToggleConfirmDelete}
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
              onClick={() =>
                void onAction(async () => {
                  await writeClipboardText(task.checksum!.actual!);
                  setHashCopied(true);
                  if (hashTimerRef.current) clearTimeout(hashTimerRef.current);
                  hashTimerRef.current = setTimeout(() => setHashCopied(false), 1800);
                })
              }
              title={ar ? 'اضغط لنسخ البصمة' : 'Click to copy full hash'}
            >
              <span className="hash-value" style={{ fontFamily: 'var(--font-mono)' }}>
                <bdi dir="ltr">
                  SHA-256: {task.checksum.actual.slice(0, 14)}…{task.checksum.actual.slice(-8)}
                  {task.checksum.verified ? ' · ✓' : ''}
                </bdi>
              </span>
              {hashCopied ? <Check size={12} className="status-ok" /> : <Copy size={12} />}
            </button>
          ) : (
            <button
              className="text-button"
              disabled={verifying}
              onClick={async () => {
                setVerifying(true);
                await onAction(async () => {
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
  );
}
