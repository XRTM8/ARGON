import { memo } from 'react';
import {
  Activity,
  ArrowDownToLine,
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
  onFocusNewLink,
  onPauseAll,
  onResumeAll
}: Props) {
  const ar = lang === 'ar';
  const currentLimit = stats.speedLimitBytesPerSec || 0;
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
      {/* 1. Live Throughput Card */}
      <section className="summary-rail-section" style={{ display: 'grid', gap: 10, paddingBottom: 14, borderBottom: '1px solid var(--argon-border)' }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: 12, fontWeight: 600, color: 'var(--argon-muted)' }}>
            <Activity size={13} />
            <span>{ar ? 'معدل النقل المباشر' : 'Live throughput'}</span>
          </span>
          <span
            style={{
              fontSize: 11,
              fontWeight: 600,
              color: currentLimit > 0 ? 'var(--argon-bright)' : 'var(--argon-subtle)',
              background: 'var(--argon-surface)',
              border: '1px solid var(--argon-border)',
              borderRadius: 999,
              padding: '2px 8px',
              fontFamily: 'var(--font-mono)',
              fontVariantNumeric: 'tabular-nums'
            }}
          >
            <bdi dir="ltr">{currentLimit > 0 ? formatSpeed(currentLimit) : (ar ? 'بلا حد' : 'Max')}</bdi>
          </span>
        </div>

        <strong
          className="tabular-nums"
          dir="ltr"
          style={{
            fontSize: 24,
            fontWeight: 700,
            lineHeight: 1.15,
            color: 'var(--argon-bright)',
            fontFamily: 'var(--font-mono)',
            textAlign: 'start'
          }}
        >
          {formatSpeed(stats.currentTotalSpeed)}
        </strong>

        <div style={{ width: '100%', height: 52 }}>
          <ThroughputSparkline
            history={speedHistory}
            width={280}
            height={52}
            className="summary-sparkline"
            showBaseline
          />
        </div>
      </section>

      {/* 2. Queue & Transfer Breakdown (2x2) */}
      <section className="summary-rail-section" style={{ display: 'grid', gap: 8, paddingBottom: 14, borderBottom: '1px solid var(--argon-border)' }}>
        <div style={{ fontSize: 12, fontWeight: 600, color: 'var(--argon-muted)' }}>
          {ar ? 'حالة الطابور' : 'Queue breakdown'}
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: 8 }}>
          <div
            style={{
              padding: '10px 12px',
              borderRadius: 'var(--argon-radius-sm)',
              border: '1px solid var(--argon-border)',
              background: 'var(--argon-surface)',
              display: 'grid',
              gap: 3
            }}
          >
            <span style={{ fontSize: 11.5, color: 'var(--argon-subtle)' }}>{ar ? 'نشط' : 'Active'}</span>
            <b className="tabular-nums" dir="ltr" style={{ fontSize: 18, fontWeight: 700, color: 'var(--argon-bright)', fontFamily: 'var(--font-mono)', textAlign: 'start' }}>
              {stats.activeCount}
            </b>
          </div>

          <div
            style={{
              padding: '10px 12px',
              borderRadius: 'var(--argon-radius-sm)',
              border: '1px solid var(--argon-border)',
              background: 'var(--argon-surface)',
              display: 'grid',
              gap: 3
            }}
          >
            <span style={{ fontSize: 11.5, color: 'var(--argon-subtle)' }}>{ar ? 'بالانتظار' : 'Queued'}</span>
            <b className="tabular-nums" dir="ltr" style={{ fontSize: 18, fontWeight: 700, color: 'var(--argon-bright)', fontFamily: 'var(--font-mono)', textAlign: 'start' }}>
              {stats.queuedCount}
            </b>
          </div>

          <div
            style={{
              padding: '10px 12px',
              borderRadius: 'var(--argon-radius-sm)',
              border: '1px solid var(--argon-border)',
              background: 'var(--argon-surface)',
              display: 'grid',
              gap: 3
            }}
          >
            <span style={{ fontSize: 11.5, color: 'var(--argon-subtle)' }}>{ar ? 'مكتمل' : 'Completed'}</span>
            <b className="tabular-nums" dir="ltr" style={{ fontSize: 18, fontWeight: 700, color: 'var(--argon-bright)', fontFamily: 'var(--font-mono)', textAlign: 'start' }}>
              {stats.completedCount}
            </b>
          </div>

          <div
            style={{
              padding: '10px 12px',
              borderRadius: 'var(--argon-radius-sm)',
              border: `1px solid ${errorCount > 0 ? 'var(--argon-danger-border)' : 'var(--argon-border)'}`,
              background: errorCount > 0 ? 'var(--argon-danger-bg)' : 'var(--argon-surface)',
              display: 'grid',
              gap: 3
            }}
          >
            <span style={{ fontSize: 11.5, color: errorCount > 0 ? 'var(--argon-danger-text)' : 'var(--argon-subtle)' }}>
              {errorCount > 0 ? (ar ? 'تحتاج انتباه' : 'Attention') : 'Flow'}
            </span>
            <b
              className="tabular-nums"
              dir="ltr"
              style={{
                fontSize: 18,
                fontWeight: 700,
                color: errorCount > 0 ? 'var(--argon-danger-text)' : 'var(--argon-bright)',
                fontFamily: 'var(--font-mono)',
                textAlign: 'start'
              }}
            >
              {errorCount > 0 ? errorCount : activeFlowTransfers}
            </b>
          </div>
        </div>
      </section>

      {/* 3. Flow LAN & Devices Status */}
      <section className="summary-rail-section" style={{ display: 'grid', gap: 10, paddingBottom: 14, borderBottom: '1px solid var(--argon-border)' }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 7, fontSize: 12.5, fontWeight: 600, color: 'var(--argon-bright)' }}>
            <span
              aria-hidden="true"
              style={{
                width: 8,
                height: 8,
                borderRadius: '999px',
                flexShrink: 0,
                background: flowEnabled ? 'var(--argon-bright)' : 'transparent',
                border: flowEnabled ? 'none' : '1.5px solid var(--argon-subtle)'
              }}
            />
            <span dir="ltr">Flow LAN</span>
          </span>
          <span style={{ fontSize: 11.5, color: flowEnabled ? 'var(--argon-text)' : 'var(--argon-subtle)' }}>
            {flowEnabled ? (ar ? 'نشط' : 'Active') : (ar ? 'متوقف' : 'Off')}
          </span>
        </div>

        <div style={{ display: 'grid', gap: 4, fontSize: 12, color: 'var(--argon-muted)' }}>
          {flowSnapshot?.name && (
            <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
              <span style={{ color: 'var(--argon-subtle)' }}>{ar ? 'الجهاز' : 'Device'}</span>
              <bdi dir="auto" style={{ color: 'var(--argon-text)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                {flowSnapshot.name}
              </bdi>
            </div>
          )}
          <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
            <span style={{ color: 'var(--argon-subtle)' }}>{ar ? 'أجهزة متصلة' : 'Online peers'}</span>
            <bdi className="tabular-nums" dir="ltr" style={{ fontFamily: 'var(--font-mono)', color: 'var(--argon-text)' }}>
              {onlinePeers}
            </bdi>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
            <span style={{ color: 'var(--argon-subtle)' }}>{ar ? 'تحويلات نشطة' : 'Active transfers'}</span>
            <bdi className="tabular-nums" dir="ltr" style={{ fontFamily: 'var(--font-mono)', color: 'var(--argon-text)' }}>
              {activeFlowTransfers}
            </bdi>
          </div>
        </div>

        <div style={{ display: 'flex', gap: 8 }}>
          <button
            type="button"
            className="action-button"
            style={{ flex: 1, justifyContent: 'center' }}
            onClick={onToggleFlow}
          >
            <Power size={14} />
            <span>{flowEnabled ? (ar ? 'إيقاف' : 'Stop') : (ar ? 'تشغيل' : 'Start')}</span>
          </button>
          <button
            type="button"
            className="action-button"
            style={{ flex: 1, justifyContent: 'center' }}
            onClick={onOpenSharing}
          >
            <Send size={14} />
            <span>{ar ? 'فتح المشاركة' : 'Open Sharing'}</span>
          </button>
        </div>
      </section>

      {/* 4. Quick Actions & Keyboard Legend */}
      <section className="summary-rail-section" style={{ display: 'grid', gap: 10 }}>
        <div style={{ fontSize: 12, fontWeight: 600, color: 'var(--argon-muted)' }}>
          {ar ? 'إجراءات سريعة' : 'Quick actions'}
        </div>

        <div style={{ display: 'grid', gap: 6 }}>
          <button type="button" className="action-button primary" style={{ width: '100%', justifyContent: 'center' }} onClick={onFocusNewLink}>
            <ArrowDownToLine size={14} />
            <span>{ar ? 'إضافة رابط جديد' : 'New link'}</span>
          </button>

          {stats.activeCount > 0 ? (
            <button type="button" className="action-button" style={{ width: '100%', justifyContent: 'center' }} onClick={onPauseAll}>
              <Pause size={14} />
              <span>{ar ? 'إيقاف الكل مؤقتاً' : 'Pause all'}</span>
            </button>
          ) : hasPaused ? (
            <button type="button" className="action-button" style={{ width: '100%', justifyContent: 'center' }} onClick={onResumeAll}>
              <Play size={14} />
              <span>{ar ? 'استئناف الكل' : 'Resume all'}</span>
            </button>
          ) : null}

          <button type="button" className="action-button" style={{ width: '100%', justifyContent: 'center' }} onClick={onOpenSettings}>
            <Sliders size={14} />
            <span>{ar ? 'فتح الإعدادات' : 'Open settings'}</span>
          </button>
        </div>

        <div
          aria-hidden="true"
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            gap: '6px 12px',
            paddingTop: 6,
            fontSize: 11.5,
            color: 'var(--argon-subtle)'
          }}
        >
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
            <kbd dir="ltr">Ctrl+N</kbd>
            <span>{ar ? 'جديد' : 'New'}</span>
          </span>
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
            <kbd dir="ltr">Ctrl+K</kbd>
            <span>{ar ? 'الأوامر' : 'Palette'}</span>
          </span>
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
            <kbd dir="ltr">Ctrl+F</kbd>
            <span>{ar ? 'بحث' : 'Find'}</span>
          </span>
        </div>
      </section>
    </aside>
  );
});
