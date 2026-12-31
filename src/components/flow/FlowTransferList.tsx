import {
  FileText,
  Clipboard,
  ArrowUpRight,
  ArrowDownLeft,
  X,
  FolderOpen,
  RotateCcw,
  ShieldCheck
} from 'lucide-react';
import { useFlow } from '../../core/useFlow';
import { downloadManager } from '../../core/downloadManager';
import { formatBytes, formatDisplayFilename, formatSpeed } from '../../core/segmentation';
import type { FlowTransfer } from '../../types/flow';
import { flowStatus, isAndroidClient, runFlow, type FlowLang } from './flowHelpers';

export function FlowTransferList({ lang, limit = 8, all = false }: { lang: FlowLang; limit?: number; all?: boolean }) {
  const { snapshot, client } = useFlow();
  const ar = lang === 'ar';
  const transfers = (snapshot?.transfers || []).slice(0, all ? 100 : limit);

  return (
    <div className="flow-transfers">
      {transfers.length === 0 ? (
        <div className="quiet-empty">
          <FileText size={20} />
          <p>{ar ? 'لا توجد عمليات نقل حالية.' : 'No active transfers.'}</p>
        </div>
      ) : (
        transfers.map((transfer) => (
          <TransferRow
            key={transfer.id}
            transfer={transfer}
            lang={lang}
            onCancel={() => runFlow(client.execute('flow_cancel_transfer', { transferId: transfer.id }))}
          />
        ))
      )}
    </div>
  );
}

function TransferRow({
  transfer: t,
  lang,
  onCancel
}: {
  transfer: FlowTransfer;
  lang: FlowLang;
  onCancel: () => void;
}) {
  const { client } = useFlow();
  const ar = lang === 'ar';
  const active = !['completed', 'error', 'cancelled'].includes(t.status);
  const percent = t.total > 0 ? Math.min(100, (t.bytes / t.total) * 100) : 0;

  return (
    <article className={`flow-transfer ${t.status === 'error' ? 'has-error' : ''}`}>
      <div className="file-symbol">
        {t.kind === 'text' ? (
          <Clipboard size={16} />
        ) : t.direction === 'send' ? (
          <ArrowUpRight size={16} />
        ) : (
          <ArrowDownLeft size={16} />
        )}
      </div>

      <div className="transfer-detail">
        <div className="row-between">
          <strong title={t.kind === 'file' ? t.name : undefined} dir={t.kind === 'file' ? 'auto' : undefined}>
            {t.kind === 'text' ? (ar ? 'نص الحافظة' : 'Clipboard text') : formatDisplayFilename(t.name, 42)}
          </strong>
          <span className={`transfer-state state-${t.status}`}>{flowStatus(t.status, lang)}</span>
        </div>

        <div className="transfer-meta">
          <span>
            {t.direction === 'send' ? (ar ? 'إلى' : 'To') : ar ? 'من' : 'From'} {t.peerName}
          </span>
          <bdi dir="ltr">
            {formatBytes(t.bytes)} / {formatBytes(t.total)}
          </bdi>
          {t.speed > 0 && <bdi dir="ltr">{formatSpeed(t.speed)}</bdi>}
        </div>

        {active && t.kind === 'file' && (
          <div
            className="titanium-progress"
            role="progressbar"
            aria-label={ar ? 'تقدم النقل' : 'Transfer progress'}
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={Math.round(percent)}
          >
            <div style={{ width: `${percent}%` }} />
          </div>
        )}

        {t.error && (
          <p className="transfer-error" dir="auto">
            {ar && (t.error.toLowerCase().includes('stall') || t.error.toLowerCase().includes('time') || t.error.toLowerCase().includes('respond') || t.error.toLowerCase().includes('eof'))
              ? 'توقف النقل بسبب انقطاع الاتصال أو خمول الجهاز الآخر. تم حفظ الجزء المستلم بأمان ويمكن استئنافه.'
              : t.error}
          </p>
        )}
      </div>

      <div className="transfer-actions">
        {active ? (
          <button className="icon-button" onClick={onCancel} aria-label={ar ? 'إلغاء النقل' : 'Cancel transfer'}>
            <X size={15} />
          </button>
        ) : t.status === 'completed' && t.path ? (
          <button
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
            aria-label={isAndroidClient() ? (ar ? 'فتح الملف' : 'Open file') : ar ? 'فتح مجلد الملف' : 'Open file folder'}
          >
            <FolderOpen size={15} />
          </button>
        ) : (t.status === 'error' || t.status === 'cancelled') && t.direction === 'send' && t.path ? (
          <button
            className="icon-button"
            onClick={() => runFlow(client.retryTransfer(t.id))}
            aria-label={ar ? 'إعادة المحاولة / استئناف' : 'Retry / Resume'}
            title={ar ? 'استئناف النقل من حيث توقف' : 'Resume transfer from where it stopped'}
          >
            <RotateCcw size={15} />
          </button>
        ) : null}

        {t.status === 'completed' && t.sha256 && (
          <ShieldCheck size={16} className="status-ok" aria-label="SHA-256 verified" />
        )}
      </div>
    </article>
  );
}
