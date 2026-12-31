import { memo } from 'react';
import {
  Activity,
  Pause,
  Play,
  Power,
  Send,
  Sliders
} from 'lucide-react';
import { ThroughputSparkline } from '../ThroughputSparkline';
import { formatSpeed } from '../../core/segmentation';
import type { DownloadStats, DownloadTask } from '../../types/downloader';
import type { FlowSnapshot } from '../../types/flow';

interface Props {
  lang: 'ar' | 'en';
  stats: DownloadStats;
  speedHistory: number[];
  tasks: DownloadTask[];
  flowSnapshot: FlowSnapshot | null;
  onToggleFlow: () => void;
  onOpenSharing: () => void;
  onOpenSettings: () => void;
  onFocusNewLink: () => void;
  onPauseAll: () => void;
  onResumeAll: () => void;
}

export const DownloadsSummaryRail = memo(function DownloadsSummaryRail({
  lang,
  stats,
  speedHistory,
  tasks,
  flowSnapshot,
  onToggleFlow,
  onOpenSharing,
  onOpenSettings,
  onPauseAll,
  onResumeAll
}: Props) {
  const ar = lang === 'ar';
  const errorCount = tasks.reduce((acc, t) => acc + (t.status === 'error' ? 1 : 0), 0);
  const hasPaused = tasks.some((t) => t.status === 'paused');

  const flowEnabled = Boolean(flowSnapshot?.enabled);
  const onlinePeers = flowEnabled
    ? flowSnapshot!.peers.filter((peer) => peer.trusted && peer.online).length
    : 0;
  const activeFlowTransfers = flowSnapshot
    ? flowSnapshot.transfers.filter((t) => !['completed', 'error', 'cancelled'].includes(t.status)).length
    : 0;

  return (
    <aside
      className="task-inspector downloads-summary-rail"
      aria-label={ar ? 'ملخص التنزيلات والشبكة' : 'Downloads & network summary'}
    >
      {/* 1. Live Throughput */}
      <section className="summary-rail-section summary-rail-divider">
        <div className="summary-rail-head">
          <span className="summary-rail-title">
            <Activity size={13} />
            <span>{ar ? 'معدل النقل المباشر' : 'Live throughput'}</span>
          </span>
        </div>

        <strong className="summary-speed-value tabular-nums">
          <bdi dir="ltr">{formatSpeed(stats.currentTotalSpeed)}</bdi>
        </strong>

        <div className="summary-sparkline-wrap">
          <ThroughputSparkline
            history={speedHistory}
            width={280}
            height={36}
            className="summary-sparkline"
            showBaseline
          />
        </div>
      </section>

      {/* 2. Queue Breakdown */}
      <section className="summary-rail-section summary-rail-divider">
        <div className="summary-section-label">{ar ? 'حالة الطابور' : 'Queue breakdown'}</div>
        <div className="summary-kpi-grid">
          <div className="summary-kpi-tile">
            <span>{ar ? 'نشط' : 'Active'}</span>
            <b className="tabular-nums"><bdi dir="ltr">{stats.activeCount}</bdi></b>
          </div>

          <div className="summary-kpi-tile">
            <span>{ar ? 'بالانتظار' : 'Queued'}</span>
            <b className="tabular-nums"><bdi dir="ltr">{stats.queuedCount}</bdi></b>
          </div>

          <div className="summary-kpi-tile">
            <span>{ar ? 'مكتمل' : 'Completed'}</span>
            <b className="tabular-nums"><bdi dir="ltr">{stats.completedCount}</bdi></b>
          </div>

          <div className={`summary-kpi-tile ${errorCount > 0 ? 'is-danger' : ''}`}>
            <span>{errorCount > 0 ? (ar ? 'تحتاج انتباه' : 'Attention') : 'Flow'}</span>
            <b className="tabular-nums"><bdi dir="ltr">{errorCount > 0 ? errorCount : activeFlowTransfers}</bdi></b>
          </div>
        </div>
      </section>

      {/* 3. Flow LAN Status */}
      <section className="summary-rail-section">
        <div className="summary-rail-head">
          <span className="summary-flow-title">
            <span className={`summary-flow-dot ${flowEnabled ? 'is-online' : ''}`} aria-hidden="true" />
            <bdi dir="ltr">Flow LAN</bdi>
          </span>
          <span className={`summary-flow-state ${flowEnabled ? 'is-online' : ''}`}>
            {flowEnabled ? (ar ? 'نشط' : 'Active') : (ar ? 'متوقف' : 'Off')}
          </span>
        </div>

        <div className="summary-flow-meta">
          {flowSnapshot?.name && (
            <div className="summary-flow-row">
              <span>{ar ? 'الجهاز' : 'Device'}</span>
              <bdi className="ellipsis" dir="auto">{flowSnapshot.name}</bdi>
            </div>
          )}
          <div className="summary-flow-row">
            <span>{ar ? 'أجهزة متصلة' : 'Online peers'}</span>
            <bdi className="summary-flow-val tabular-nums" dir="ltr">{onlinePeers}</bdi>
          </div>
          <div className="summary-flow-row">
            <span>{ar ? 'تحويلات نشطة' : 'Active transfers'}</span>
            <bdi className="summary-flow-val tabular-nums" dir="ltr">{activeFlowTransfers}</bdi>
          </div>
        </div>

        <div className="summary-flow-actions">
          <button type="button" className="action-button" onClick={onToggleFlow}>
            <Power size={14} />
            <span>{flowEnabled ? (ar ? 'إيقاف' : 'Stop') : (ar ? 'تشغيل' : 'Start')}</span>
          </button>
          <button type="button" className="action-button" onClick={onOpenSharing}>
            <Send size={14} />
            <span>{ar ? 'الأجهزة' : 'Devices'}</span>
          </button>
        </div>

        {stats.activeCount > 0 ? (
          <button type="button" className="action-button" onClick={onPauseAll}>
            <Pause size={14} />
            <span>{ar ? 'إيقاف الكل مؤقتاً' : 'Pause all'}</span>
          </button>
        ) : hasPaused ? (
          <button type="button" className="action-button" onClick={onResumeAll}>
            <Play size={14} />
            <span>{ar ? 'استئناف الكل' : 'Resume all'}</span>
          </button>
        ) : null}

        <button type="button" className="action-button" onClick={onOpenSettings}>
          <Sliders size={14} />
          <span>{ar ? 'الإعدادات' : 'Settings'}</span>
        </button>
      </section>
    </aside>
  );
});
