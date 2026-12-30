import { memo } from 'react';
import {
  ArrowDownToLine,
  Send,
  History,
  Puzzle,
  Sliders,
  Gauge
} from 'lucide-react';
import { ArgonMark } from './ArgonMark';
import { formatSpeed } from '../core/segmentation';
import { downloadManager } from '../core/downloadManager';
import type { DownloadStats } from '../types/downloader';

export type MainViewTab = 'downloads' | 'sharing' | 'clipboard' | 'history' | 'browser' | 'settings';
export const CURRENT_VERSION = '3.4.5';

const SPEED_PRESETS = [0, 5 * 1024 * 1024, 2 * 1024 * 1024, 1024 * 1024, 512 * 1024];

interface Props {
  lang: 'ar' | 'en';
  activeTab: MainViewTab;
  onTabChange: (tab: MainViewTab) => void;
  activeCount: number;
  runtime: 'preview' | 'starting' | 'ready' | 'error';
  stats?: DownloadStats;
}

export const Header = memo(function Header({ lang, activeTab, onTabChange, activeCount, runtime, stats }: Props) {
  const ar = lang === 'ar';
  const isFlowActive = activeTab === 'sharing' || activeTab === 'clipboard';
  const currentLimit = stats?.speedLimitBytesPerSec || 0;
  const showSpeedBlock = (stats?.activeCount ?? 0) > 0 || currentLimit > 0;

  const cycleSpeedLimit = () => {
    const idx = SPEED_PRESETS.indexOf(currentLimit);
    const next = SPEED_PRESETS[(idx + 1) % SPEED_PRESETS.length];
    void downloadManager.updateSettings({ globalSpeedLimitBytes: next });
  };

  const links: Array<{
    id: MainViewTab;
    label: string;
    icon: typeof ArrowDownToLine;
    count?: number;
    active: boolean;
    hideOnMobile?: boolean;
  }> = [
    {
      id: 'downloads',
      label: ar ? 'التنزيلات' : 'Downloads',
      icon: ArrowDownToLine,
      count: activeCount,
      active: activeTab === 'downloads'
    },
    {
      id: 'sharing',
      label: ar ? 'المشاركة' : 'Share',
      icon: Send,
      active: isFlowActive
    },
    {
      id: 'history',
      label: ar ? 'السجل' : 'History',
      icon: History,
      active: activeTab === 'history'
    },
    {
      id: 'browser',
      label: ar ? 'المتصفح' : 'Extension',
      icon: Puzzle,
      active: activeTab === 'browser',
      hideOnMobile: true
    }
  ];

  return (
    <aside className="argon-sidebar">
      <div className="argon-brand" dir={ar ? 'rtl' : 'ltr'}>
        <div className="argon-emblem-wrap">
          <ArgonMark size={20} />
        </div>
        <div className="argon-brand-text">
          <strong>{ar ? 'آرغون' : 'ARGON'}</strong>
        </div>
      </div>

      <nav className="sidebar-navigation" aria-label={ar ? 'أقسام التطبيق' : 'Application sections'}>
        {links.map(({ id, label, icon: Icon, count, active, hideOnMobile }) => (
          <button
            key={id}
            type="button"
            className={`${active ? 'is-active' : ''} ${hideOnMobile ? 'hide-on-mobile' : ''}`.trim()}
            aria-current={active ? 'page' : undefined}
            onClick={() => onTabChange(id)}
          >
            <Icon size={17} />
            <span>{label}</span>
            {Boolean(count && count > 0) && <b>{count}</b>}
          </button>
        ))}
        <button
          type="button"
          className={`sidebar-mobile-settings ${activeTab === 'settings' ? 'is-active' : ''}`}
          aria-current={activeTab === 'settings' ? 'page' : undefined}
          onClick={() => onTabChange('settings')}
        >
          <Sliders size={17} />
          <span>{ar ? 'الإعدادات' : 'Settings'}</span>
        </button>
      </nav>

      <div className="sidebar-bottom">
        <button
          type="button"
          className={`sidebar-settings-btn ${activeTab === 'settings' ? 'is-active' : ''}`}
          aria-current={activeTab === 'settings' ? 'page' : undefined}
          onClick={() => onTabChange('settings')}
        >
          <Sliders size={17} />
          <span>{ar ? 'الإعدادات' : 'Settings'}</span>
        </button>
        {showSpeedBlock && stats && (
          <button
            type="button"
            className="engine-status-pill"
            onClick={cycleSpeedLimit}
            title={ar ? 'انقر لتغيير سقف السرعة' : 'Click to cycle speed limit'}
            dir="ltr"
            style={{ width: '100%', justifyContent: 'space-between', cursor: 'pointer' }}
          >
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: stats.activeCount > 0 ? 'var(--argon-telemetry)' : 'var(--argon-muted)', fontFamily: 'var(--font-mono)', fontSize: 11.5 }}>
              <ArrowDownToLine size={12} />
              {formatSpeed(stats.currentTotalSpeed)}
            </span>
            {currentLimit > 0 && (
              <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4, color: 'var(--argon-accent)', fontFamily: 'var(--font-mono)', fontSize: 10.5 }}>
                <Gauge size={11} />
                {formatSpeed(currentLimit)}
              </span>
            )}
          </button>
        )}
        {runtime !== 'ready' && (
          <div className="engine-status-pill">
            <span className="status-dot offline" />
            <span>
              {({
                preview: ar ? 'معاينة' : 'Preview',
                starting: ar ? 'جاري التشغيل…' : 'Starting…',
                ready: '',
                error: ar ? 'غير متصل' : 'Offline'
              })[runtime]}
            </span>
          </div>
        )}
      </div>
    </aside>
  );
});

export default Header;
