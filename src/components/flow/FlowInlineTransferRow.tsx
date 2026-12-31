import { ArrowDownLeft, ArrowUpRight, Clipboard, FolderOpen, RotateCcw, ShieldCheck, Trash2, X } from 'lucide-react';
import { downloadManager } from '../../core/downloadManager';
import { useFlow } from '../../core/useFlow';
import { formatBytes, formatDisplayFilename, formatSpeed } from '../../core/segmentation';
import type { FlowTransfer } from '../../types/flow';
import { flowErrorMessage, flowStatus, isAndroidClient, runFlow } from './flowHelpers';

interface Props {
  transfer: FlowTransfer;
  lang: 'ar' | 'en';
  isSelected?: boolean;
  onToggleSelect?: (id: string) => void;
  onDismiss?: (id: string) => void;
}

export function FlowInlineTransferRow({
  transfer: t,
  lang,
  isSelected = false,
  onToggleSelect,
  onDismiss
}: Props) {
  const { client } = useFlow();
  const ar = lang === 'ar';
  const active = !['completed', 'error', 'cancelled'].includes(t.status);
  const completed = t.status === 'completed';
  const ratio = completed ? 1 : t.total > 0 ? Math.min(1, Math.max(0, t.bytes / t.total)) : 0;
  const statusAttr = completed ? 'completed' : t.status === 'error' ? 'error' : t.status === 'cancelled' ? 'paused' : 'downloading';

  return (
    <article className={`download-row flow-inline-row ${isSelected ? 'is-selected' : ''}`} data-status={statusAttr}>
      <div className="download-row-main">
        <input
          type="checkbox"
          className="task-check"
          checked={isSelected}
          onChange={() => onToggleSelect?.(t.id)}
          aria-label={ar ? `تحديد ${t.name}` : `Select ${t.name}`}
        />

        <div className="file-tile is-flow-tile" aria-hidden="true">
          {t.kind === 'text' ? (
            <Clipboard size={15} />
          ) : t.direction === 'send' ? (
            <ArrowUpRight size={15} />
          ) : (
            <ArrowDownLeft size={15} />
          )}
        </div>

        <div className="download-identity">
          <h3 title={t.kind === 'file' ? t.name : undefined} dir={t.kind === 'file' ? 'auto' : undefined}>
            <bdi dir={t.kind === 'file' ? 'auto' : undefined}>
              {t.kind === 'text' ? (ar ? 'نص الحافظة' : 'Clipboard text') : formatDisplayFilename(t.name, 42)}
            </bdi>
          </h3>
          <div className="download-source">
            <span className="queue-pill is-flow">Flow</span>
            <span dir="auto">
              {t.direction === 'send' ? (ar ? 'إلى' : 'To') : (ar ? 'من' : 'From')} <bdi dir="auto">{t.peerName}</bdi>
            </span>
          </div>
        </div>

        <div className="download-transfer">
          <span className="task-status"><i />{flowStatus(t.status, lang)}</span>
          <bdi className="transfer-numbers" dir="ltr">
            {formatBytes(t.bytes)}{t.total > 0 ? ` / ${formatBytes(t.total)}` : ''}
          </bdi>
          <span className="compact-rate" dir="ltr">
            {active && t.speed > 0
              ? formatSpeed(t.speed)
              : completed
                ? '100%'
                : t.total > 0
                  ? `${Math.round(ratio * 100)}%`
                  : ''}
          </span>
        </div>

        <div className="download-rate" dir="ltr">
          <strong>
            {active && t.speed > 0
              ? formatSpeed(t.speed)
              : completed
                ? '100%'
                : t.total > 0
                  ? `${Math.round(ratio * 100)}%`
                  : '—'}
          </strong>
          {completed && t.sha256 ? (
            <span className="flow-verified-label">
              <ShieldCheck size={11} /> <bdi dir="ltr">SHA-256</bdi>
            </span>
          ) : <span />}
        </div>

        <div className="row-actions">
          {active ? (
            <button
              type="button"
              className="icon-button"
              onClick={() => runFlow(client.execute('flow_cancel_transfer', { transferId: t.id }))}
              aria-label={ar ? 'إلغاء النقل' : 'Cancel transfer'}
              title={ar ? 'إلغاء النقل' : 'Cancel transfer'}
            >
              <X size={15} />
            </button>
          ) : (
            <>
              {completed && t.path && (
                <button
                  type="button"
                  className="icon-button"
                  onClick={() =>
                    runFlow(
                      t.direction === 'receive'
                        ? client.execute('flow_open_received', { transferId: t.id })
                        : isAndroidClient()
                          ? downloadManager.openFile(t.path!)
                          : downloadManager.openFolder(t.path!)
                    )
                  }
                  aria-label={isAndroidClient() ? (ar ? 'فتح الملف' : 'Open file') : (ar ? 'فتح مجلد الملف' : 'Open file folder')}
                  title={isAndroidClient() ? (ar ? 'فتح الملف' : 'Open file') : (ar ? 'فتح مجلد الملف' : 'Open file folder')}
                >
                  <FolderOpen size={15} />
                </button>
              )}
              {(t.status === 'error' || t.status === 'cancelled') && t.direction === 'send' && t.path && (
                <button
                  type="button"
                  className="icon-button"
                  onClick={() => runFlow(client.retryTransfer(t.id))}
                  aria-label={ar ? 'إعادة المحاولة' : 'Retry'}
                  title={ar ? 'إعادة المحاولة' : 'Retry'}
                >
                  <RotateCcw size={15} />
                </button>
              )}
              {onDismiss && (
                <button
                  type="button"
                  className="icon-button"
                  onClick={() => onDismiss(t.id)}
                  aria-label={ar ? 'إزالة من القائمة' : 'Remove from list'}
                  title={ar ? 'إزالة من القائمة' : 'Remove from list'}
                >
                  <Trash2 size={15} />
                </button>
              )}
            </>
          )}
        </div>
      </div>

      {active && t.kind === 'file' && (
        <div
          className="row-progress"
          role="progressbar"
          aria-label={ar ? 'تقدم نقل Flow' : 'Flow transfer progress'}
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={Math.round(ratio * 100)}
        >
          <span style={{ transform: `scaleX(${ratio})` }} />
        </div>
      )}

      {t.error && (
        <p className="task-error" dir="auto">{flowErrorMessage(t.error, lang)}</p>
      )}
    </article>
  );
}
