import { useEffect, useRef, useState, type FormEvent } from 'react';
import {
  ArrowDownToLine,
  Check,
  Command,
  Gauge
} from 'lucide-react';
import { ThroughputSparkline } from './ThroughputSparkline';
import { formatSpeed } from '../core/segmentation';
import { downloadManager } from '../core/downloadManager';
import type { DownloadStats } from '../types/downloader';
import type { MainViewTab } from './Header';

const SPEED_PRESETS = [
  0,
  500 * 1024,
  1024 * 1024,
  2 * 1024 * 1024,
  5 * 1024 * 1024,
  10 * 1024 * 1024,
  25 * 1024 * 1024,
  50 * 1024 * 1024
];

interface Props {
  lang: 'ar' | 'en';
  activeView: MainViewTab;
  viewName: string;
  taskCount: number;
  stats: DownloadStats;
  speedHistory: number[];
  onOpenPalette: () => void;
  onEnterMiniMode?: () => void;
}

export function Topbar({
  lang,
  activeView,
  viewName,
  taskCount,
  stats,
  speedHistory,
  onOpenPalette
}: Props) {
  const ar = lang === 'ar';
  const currentLimit = stats.speedLimitBytesPerSec || 0;
  const [limitOpen, setLimitOpen] = useState(false);
  const [customValue, setCustomValue] = useState('');
  const [customUnit, setCustomUnit] = useState<'KB' | 'MB'>('MB');
  const wrapRef = useRef<HTMLDivElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (!limitOpen) return;
    if (currentLimit > 0) {
      if (currentLimit >= 1024 * 1024 && currentLimit % (1024 * 1024) === 0) {
        setCustomUnit('MB');
        setCustomValue(String(currentLimit / (1024 * 1024)));
      } else {
        setCustomUnit('KB');
        setCustomValue(String(Math.round(currentLimit / 1024)));
      }
    } else {
      setCustomValue('');
    }
    const timer = setTimeout(() => inputRef.current?.focus(), 20);
    const onPointerDown = (e: MouseEvent) => {
      if (wrapRef.current && !wrapRef.current.contains(e.target as Node)) {
        setLimitOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setLimitOpen(false);
    };
    document.addEventListener('mousedown', onPointerDown);
    window.addEventListener('keydown', onKeyDown);
    return () => {
      clearTimeout(timer);
      document.removeEventListener('mousedown', onPointerDown);
      window.removeEventListener('keydown', onKeyDown);
    };
  }, [limitOpen, currentLimit]);

  const applyLimit = (bytesPerSec: number) => {
    const safe = Number.isFinite(bytesPerSec) && bytesPerSec > 0 ? Math.floor(bytesPerSec) : 0;
    void downloadManager.updateSettings({ globalSpeedLimitBytes: safe });
    setLimitOpen(false);
  };

  const submitCustom = (e: FormEvent) => {
    e.preventDefault();
    const num = Number(customValue.trim());
    if (!customValue.trim() || !Number.isFinite(num) || num <= 0) {
      applyLimit(0);
      return;
    }
    const multiplier = customUnit === 'MB' ? 1024 * 1024 : 1024;
    applyLimit(num * multiplier);
  };

  const limitLabel =
    currentLimit > 0
      ? formatSpeed(currentLimit)
      : ar
        ? 'بلا حد'
        : 'Max';

  return (
    <header className="argon-topbar">
      <div className="topbar-leading">
        <div className="mobile-brand-pill" dir={ar ? 'rtl' : 'ltr'}>
          <span className="brand-title" dir="ltr">ARGON</span>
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
          title={ar ? 'السرعة الحالية' : 'Current download speed'}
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

        <div className="speed-limit-wrap hide-on-mobile" ref={wrapRef}>
          <button
            type="button"
            className={`topbar-chip ${currentLimit > 0 || limitOpen ? 'is-active' : ''}`}
            onClick={() => setLimitOpen((v) => !v)}
            aria-haspopup="dialog"
            aria-expanded={limitOpen}
            aria-label={ar ? 'حد السرعة العام' : 'Global speed limit'}
            title={ar ? 'حد السرعة العام' : 'Global speed limit'}
            dir="ltr"
          >
            <Gauge size={13} />
            <span className="tabular-nums">{limitLabel}</span>
          </button>

          {limitOpen && (
            <div
              className="speed-limit-popover"
              role="dialog"
              aria-label={ar ? 'تحديد سقف السرعة' : 'Set speed limit'}
            >
              <div className="speed-limit-head">
                <strong className="speed-limit-title">
                  {ar ? 'سقف السرعة العام' : 'Global speed limit'}
                </strong>
                <span className="speed-limit-badge" dir="ltr">
                  {limitLabel}
                </span>
              </div>

              <form className="speed-limit-form" onSubmit={submitCustom} dir="ltr">
                <div className="speed-limit-input-wrap">
                  <input
                    ref={inputRef}
                    type="number"
                    min={0}
                    step="any"
                    inputMode="decimal"
                    value={customValue}
                    onChange={(e) => setCustomValue(e.target.value)}
                    placeholder="0 = ∞"
                    aria-label={ar ? 'قيمة سقف السرعة' : 'Custom speed limit value'}
                  />
                  <div className="speed-limit-units" role="group" aria-label={ar ? 'وحدة السرعة' : 'Speed limit unit'}>
                    <button
                      type="button"
                      className={customUnit === 'KB' ? 'is-active' : ''}
                      onClick={() => setCustomUnit('KB')}
                    >
                      KB/s
                    </button>
                    <button
                      type="button"
                      className={customUnit === 'MB' ? 'is-active' : ''}
                      onClick={() => setCustomUnit('MB')}
                    >
                      MB/s
                    </button>
                  </div>
                </div>
                <button type="submit" className="action-button primary speed-limit-apply">
                  {ar ? 'تطبيق' : 'Apply'}
                </button>
              </form>

              <div className="speed-limit-presets" role="menu">
                {SPEED_PRESETS.map((preset) => {
                  const selected = currentLimit === preset;
                  const label = preset === 0 ? (ar ? 'غير محدود' : 'Unlimited') : formatSpeed(preset);
                  return (
                    <button
                      key={preset}
                      type="button"
                      role="menuitemradio"
                      aria-checked={selected}
                      className={`speed-limit-preset ${selected ? 'is-selected' : ''}`}
                      onClick={() => applyLimit(preset)}
                    >
                      {selected && <Check size={12} />}
                      <span dir={preset === 0 ? undefined : 'ltr'}>{label}</span>
                    </button>
                  );
                })}
              </div>
            </div>
          )}
        </div>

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
      </div>
    </header>
  );
}
