import {
  Globe,
  ArrowDownToLine,
  Sun,
  Moon,
  Command,
  Minimize2,
  Gauge
} from 'lucide-react';
import { ArgonMark } from './ArgonMark';
import { ThroughputSparkline } from './ThroughputSparkline';
import { formatSpeed } from '../core/segmentation';
import { downloadManager } from '../core/downloadManager';
import type { DownloadStats } from '../types/downloader';
import type { MainViewTab } from './Header';

const SPEED_PRESETS = [0, 5 * 1024 * 1024, 2 * 1024 * 1024, 1024 * 1024, 512 * 1024];

interface Props {
  lang: 'ar' | 'en';
  theme: 'dark' | 'light';
  activeView: MainViewTab;
  viewName: string;
  taskCount: number;
  stats: DownloadStats;
  speedHistory: number[];
  onOpenPalette: () => void;
  onEnterMiniMode: () => void;
  onToggleTheme: () => void;
  onToggleLang: () => void;
}

export function Topbar({
  lang,
  theme,
  activeView,
  viewName,
  taskCount,
  stats,
  speedHistory,
  onOpenPalette,
  onEnterMiniMode,
  onToggleTheme,
  onToggleLang
}: Props) {
  const ar = lang === 'ar';
  const currentLimit = stats.speedLimitBytesPerSec || 0;
  const cycleSpeedLimit = () => {
    const idx = SPEED_PRESETS.indexOf(currentLimit);
    const next = SPEED_PRESETS[(idx + 1) % SPEED_PRESETS.length];
    void downloadManager.updateSettings({ globalSpeedLimitBytes: next });
  };
  const limitLabel =
    currentLimit > 0
      ? formatSpeed(currentLimit).replace('/s', '')
      : ar
        ? '∞'
        : 'Max';

  return (
    <header className="argon-topbar">
      <div className="topbar-leading">
        <div className="mobile-brand-pill" dir={ar ? 'rtl' : 'ltr'}>
          <ArgonMark size={22} />
          <span className="brand-title">{ar ? 'آرغون' : 'ARGON'}</span>
        </div>
        <div className="breadcrumb">
          <strong>{viewName}</strong>
          {activeView === 'downloads' && taskCount > 0 && (
            <span className="count-badge" dir="ltr">
              {taskCount}
            </span>
          )}
        </div>
      </div>

      <div className="topbar-actions">
        <div
          className={`topbar-sparkline-pill ${stats.activeCount > 0 ? 'is-live' : ''}`}
          dir="ltr"
          title={ar ? 'مراقب الأداء الحي' : 'Live throughput HUD'}
        >
          <span className={`hud-dot ${stats.activeCount > 0 ? 'is-active' : ''}`} />
          {stats.currentTotalSpeed > 0 && (
            <ThroughputSparkline history={speedHistory} width={48} height={16} />
          )}
          <span className="download-speed">
            <ArrowDownToLine size={12} />
            {formatSpeed(stats.currentTotalSpeed)}
          </span>
          {stats.activeCount > 0 && (
            <span className="hud-count">{stats.activeCount}</span>
          )}
        </div>

        <button
          type="button"
          className={`topbar-chip hide-on-mobile ${currentLimit > 0 ? 'is-active' : ''}`}
          onClick={cycleSpeedLimit}
          aria-label={ar ? 'حد السرعة العام' : 'Global speed limit'}
          title={ar ? 'انقر لتغيير حد السرعة العام (غير محدود / 5 / 2 / 1 MB/s)' : 'Cycle global speed limit (Max / 5 / 2 / 1 MB/s / 512 KB/s)'}
          dir="ltr"
          style={currentLimit > 0 ? { borderColor: 'var(--argon-border-active)', color: 'var(--argon-accent)' } : undefined}
        >
          <Gauge size={13} />
          <span className="tabular-nums">{limitLabel}</span>
        </button>

        <button
          type="button"
          className="topbar-chip command-trigger"
          onClick={onOpenPalette}
          aria-label={ar ? 'لوحة الأوامر' : 'Command Palette'}
        >
          <Command size={13} />
          <span>{ar ? 'أوامر' : 'Commands'}</span>
          <kbd dir="ltr">Ctrl+K</kbd>
        </button>

        <button
          type="button"
          className="topbar-chip hide-on-mobile"
          onClick={onEnterMiniMode}
          aria-label={ar ? 'الوضع المصغر' : 'Mini Mode'}
          title={ar ? 'الوضع المصغر' : 'Mini Mode'}
        >
          <Minimize2 size={13} />
          <span>{ar ? 'مصغر' : 'Mini'}</span>
        </button>

        <button
          type="button"
          className="topbar-chip"
          onClick={onToggleTheme}
          aria-label={ar ? 'تبديل المظهر' : 'Toggle theme'}
          title={ar ? 'تبديل المظهر' : 'Toggle theme'}
        >
          {theme === 'dark' ? <Sun size={14} /> : <Moon size={14} />}
        </button>

        <button
          type="button"
          className="language-button"
          onClick={onToggleLang}
          aria-label={ar ? 'Switch to English' : 'التبديل إلى العربية'}
        >
          <Globe size={14} />
          <span>{ar ? 'EN' : 'عربي'}</span>
        </button>
      </div>
    </header>
  );
}
