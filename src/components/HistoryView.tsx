import { useState } from 'react';
import {
  Search,
  ArrowDownToLine,
  ArrowUpRight,
  ArrowDownLeft,
  FolderOpen,
  CheckCircle2
} from 'lucide-react';
import { useFlow } from '../core/useFlow';
import { downloadManager } from '../core/downloadManager';
import { formatBytes, formatDisplayFilename } from '../core/segmentation';
import { flowStatus } from './FlowPanels';
import type { DownloadTask } from '../types/downloader';

export function HistoryView({ lang, tasks }: { lang: 'ar' | 'en'; tasks: DownloadTask[] }) {
  const { snapshot } = useFlow();
  const ar = lang === 'ar';
  const [filter, setFilter] = useState('');
  const [actionError, setActionError] = useState('');

  const entries = [
    ...tasks.map((task) => ({
      id: task.id,
      name: task.filename,
      date: task.createdAt,
      kind: 'download' as const,
      peer: '',
      status: task.status,
      path: task.savePath,
      size: task.totalBytes
    })),
    ...(snapshot?.transfers || []).map((transfer) => ({
      id: `flow-${transfer.id}`,
      name: transfer.kind === 'text' ? (ar ? 'نص الحافظة' : 'Clipboard text') : transfer.name,
      date: transfer.createdAt,
      kind: transfer.direction as 'send' | 'receive',
      peer: transfer.peerName,
      status: transfer.status,
      path: transfer.path || undefined,
      size: transfer.total
    }))
  ]
    .sort((a, b) => b.date - a.date)
    .filter((e) => !filter.trim() || e.name.toLowerCase().includes(filter.toLowerCase()));

  const now = new Date();
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  const startOfYesterday = startOfToday - 24 * 60 * 60 * 1000;
  const startOfWeek = startOfToday - 7 * 24 * 60 * 60 * 1000;

  const grouped = [
    {
      label: ar ? 'اليوم' : 'Today',
      items: entries.filter((e) => e.date >= startOfToday)
    },
    {
      label: ar ? 'أمس' : 'Yesterday',
      items: entries.filter((e) => e.date >= startOfYesterday && e.date < startOfToday)
    },
    {
      label: ar ? 'هذا الأسبوع' : 'This week',
      items: entries.filter((e) => e.date >= startOfWeek && e.date < startOfYesterday)
    },
    {
      label: ar ? 'أقدم' : 'Earlier',
      items: entries.filter((e) => e.date < startOfWeek)
    }
  ].filter((g) => g.items.length > 0);

  return (
    <div className="history-view">
      <div className="view-header">
        <div className="view-header-title">
          <h1>{ar ? 'السجل' : 'History'}</h1>
        </div>

        <div className="search-field">
          <Search size={14} />
          <input
            type="text"
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
            placeholder={ar ? 'بحث في السجل…' : 'Search history…'}
          />
        </div>
      </div>

      {actionError && (
        <p className="inline-error" role="alert">
          {actionError}
        </p>
      )}
      {grouped.length > 0 ? (
        <div style={{ display: 'grid', gap: 18 }}>
          {grouped.map((group) => (
            <section key={group.label}>
              <h2 className="history-group-heading">
                {group.label}
              </h2>
              <div className="glass-panel">
                {group.items.map((entry) => (
                  <article key={entry.id} className="history-row">
                    <div className="file-symbol">
                      {entry.kind === 'download' ? (
                        <ArrowDownToLine size={16} />
                      ) : entry.kind === 'send' ? (
                        <ArrowUpRight size={16} />
                      ) : (
                        <ArrowDownLeft size={16} />
                      )}
                    </div>

                    <div className="history-identity">
                      <h3 title={entry.name} dir="auto"><bdi dir="auto">{formatDisplayFilename(entry.name, 46)}</bdi></h3>
                      <span className="history-meta">
                        {entry.kind === 'download'
                          ? ar ? 'تنزيل' : 'Download'
                          : <>{entry.kind === 'send' ? (ar ? 'إلى ' : 'To ') : ar ? 'من ' : 'From '}<bdi dir="auto">{entry.peer}</bdi></>}{' '}
                        · <bdi dir="ltr">{formatBytes(entry.size)}</bdi> ·{' '}
                        <bdi dir="ltr">
                          {new Date(entry.date).toLocaleString(ar ? 'ar-IQ' : 'en', {
                            hour: '2-digit',
                            minute: '2-digit'
                          })}
                        </bdi>
                      </span>
                    </div>

                    <small className={`history-status ${entry.status === 'error' ? 'status-danger' : ''}`}>
                      {entry.kind === 'download'
                        ? {
                            downloading: ar ? 'جارٍ التنزيل' : 'Downloading',
                            paused: ar ? 'متوقف' : 'Paused',
                            queued: ar ? 'في الانتظار' : 'Queued',
                            completed: ar ? 'مكتمل' : 'Complete',
                            error: ar ? 'خطأ' : 'Error'
                          }[entry.status] || entry.status
                        : flowStatus(entry.status, lang)}
                    </small>

                    <div className="row-actions">
                      {entry.status === 'completed' && entry.path ? (
                        <button
                          className="icon-button"
                          onClick={() => {
                            void downloadManager.openFolder(entry.path).catch((error) => setActionError(String(error)));
                          }}
                          aria-label={ar ? 'فتح المجلد' : 'Open folder'}
                        >
                          <FolderOpen size={15} />
                        </button>
                      ) : entry.status === 'completed' ? (
                        <CheckCircle2 size={15} className="status-ok" />
                      ) : (
                        <span />
                      )}
                    </div>
                  </article>
                ))}
              </div>
            </section>
          ))}
        </div>
      ) : (
        <div className="quiet-empty">
          <p>{ar ? 'لا توجد عمليات مسجلة.' : 'No activity yet.'}</p>
        </div>
      )}
    </div>
  );
}
