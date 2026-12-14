import React, { useEffect, useRef, useState } from 'react';
import { FolderOpen, Bell, Volume2, Sliders, Cpu, Shield, Film, Download, RefreshCw, Key, ExternalLink } from 'lucide-react';
import { downloadManager } from '../core/downloadManager';
import { UpdatesPanel } from './UpdatesPanel';
import { SharingSettings } from './FlowPanels';
import { CookieModal } from './CookieModal';
import { isAndroidRuntime } from '../core/safeArea';
import type { AppSettings, MediaToolsStatus } from '../types/downloader';

export type SettingsTab = 'general' | 'engine' | 'updates';

interface SettingsViewProps {
  lang: 'ar' | 'en';
  requestedTab?: { tab: SettingsTab; key: number } | null;
}

export const SettingsView: React.FC<SettingsViewProps> = ({ lang, requestedTab }) => {
  const ar = lang === 'ar';
  const android = isAndroidRuntime();

  const [s, setS] = useState<AppSettings>(() => downloadManager.getSettings());
  const [tab, setTab] = useState<SettingsTab>(requestedTab?.tab ?? 'general');
  const [directoryDraft, setDirectoryDraft] = useState(s.defaultDirectory);
  const [directoryDirty, setDirectoryDirty] = useState(false);
  const [directoryMessage, setDirectoryMessage] = useState<string | null>(null);
  const [debridKeyDraft, setDebridKeyDraft] = useState(s.debridApiKey ?? '');
  const [mediaTools, setMediaTools] = useState<MediaToolsStatus | null>(null);
  const [toolBusy, setToolBusy] = useState<'ffmpeg' | 'yt-dlp' | null>(null);
  const [toolProgress, setToolProgress] = useState<{ downloaded: number; total?: number } | null>(null);
  const [toolMessage, setToolMessage] = useState<string | null>(null);
  const [showCookieModal, setShowCookieModal] = useState(false);
  const [bridgeRepairMsg, setBridgeRepairMsg] = useState<string | null>(null);
  const [debridDirty, setDebridDirty] = useState(false);
  const debounceTimers = useRef<Record<string, ReturnType<typeof setTimeout>>>({});
  const patchDebounced = (key: string, next: Partial<AppSettings>, delay = 350) => {
    setS((prev) => ({ ...prev, ...next }));
    if (debounceTimers.current[key]) clearTimeout(debounceTimers.current[key]);
    debounceTimers.current[key] = setTimeout(() => {
      void downloadManager.updateSettings(next).catch((err) => {
        setToolMessage(String(err));
      });
    }, delay);
  };

  useEffect(() => {
    return () => {
      Object.values(debounceTimers.current).forEach((timer) => clearTimeout(timer));
    };
  }, []);

  useEffect(() => {
    if (requestedTab) setTab(requestedTab.tab);
  }, [requestedTab]);

  useEffect(() => {
    return downloadManager.subscribe(() => {
      const latest = downloadManager.getSettings();
      setS(latest);
      if (!directoryDirty) {
        setDirectoryDraft(latest.defaultDirectory);
      }
      if (!debridDirty) {
        setDebridKeyDraft(latest.debridApiKey ?? '');
      }
    });
  }, [directoryDirty, debridDirty]);

  useEffect(() => {
    if (android || typeof window === 'undefined' || !('__TAURI_INTERNALS__' in window)) return;
    void downloadManager.mediaToolsStatus().then(setMediaTools).catch(() => {});
    let disposed = false;
    let unlisten: (() => void) | undefined;
    void import('@tauri-apps/api/event').then(({ listen }) =>
      listen<{ tool: string; phase: string; downloaded: number; total?: number }>('media-tool-progress', (ev) => {
        setToolProgress({ downloaded: ev.payload.downloaded, total: ev.payload.total });
      }).then((fn) => {
        if (disposed) {
          fn();
        } else {
          unlisten = fn;
        }
      })
    );
    return () => {
      disposed = true;
      unlisten?.();
    };
  }, [android]);

  const maxConcurrent = s.maxConcurrentDownloads;
  const maxPerHost = s.maxConnectionsPerHost ?? 4;
  const defaultSegments = s.defaultSegmentCount ?? 8;
  const speedLimit = s.globalSpeedLimitBytes;
  const notifications = s.enableNotifications;
  const sound = s.enableSound ?? true;
  const soundVolume = s.soundVolume ?? 0.5;
  const theme = s.theme ?? 'dark';
  const workStealing = s.dynamicWorkStealing ?? true;
  const autoVerify = s.autoVerifyIntegrity ?? false;
  const autoRetry = s.autoRetryEnabled ?? true;
  const minimizeToTray = s.minimizeToTray ?? true;
  const startWithWindows = s.startWithWindows ?? false;
  const clipboardMonitor = s.clipboardMonitorEnabled ?? false;
  const nightScheduler = s.nightSchedulerEnabled ?? false;
  const nightStart = s.nightSchedulerStartHour ?? 2;
  const nightEnd = s.nightSchedulerEndHour ?? 8;
  const autoShutdown = s.autoShutdownOnComplete ?? false;
  const completionAction = s.completionAction ?? 'shutdown';
  const debridEnabled = s.debridEnabled ?? false;

  const patch = (next: Partial<AppSettings>) => {
    setS((prev) => ({ ...prev, ...next }));
    return downloadManager.updateSettings(next);
  };

  return (
    <div className="settings-shell">
      <div className="view-header" style={{ marginBottom: 4 }}>
        <div className="view-header-title">
          <h1>{ar ? 'الإعدادات' : 'Settings'}</h1>
        </div>
      </div>

      <div className="settings-tabs" role="tablist" aria-label={ar ? 'أقسام الإعدادات' : 'Settings sections'}>
        <button type="button" role="tab" aria-selected={tab === 'general'} onClick={() => setTab('general')}>
          <Sliders size={14} style={{ display: 'inline', marginInlineEnd: 6 }} />
          {ar ? 'عام' : 'General'}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'engine'} onClick={() => setTab('engine')}>
          <Cpu size={14} style={{ display: 'inline', marginInlineEnd: 6 }} />
          {ar ? 'التحميل' : 'Downloads'}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'updates'} onClick={() => setTab('updates')}>
          <Shield size={14} style={{ display: 'inline', marginInlineEnd: 6 }} />
          {ar ? 'التحديثات' : 'Updates'}
        </button>
      </div>

      {tab === 'general' && (
        <>
          <section className="settings-card">
            <div className="settings-label">
              <strong style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                <FolderOpen size={15} className="accent-text" />
                {ar ? 'مجلد الحفظ' : 'Download Folder'}
              </strong>
              <span>
                {android
                  ? ar
                    ? 'تُحفظ التنزيلات وتُصدَّر تلقائياً إلى التنزيلات (Downloads/ARGON) وإلى المعرض للمقاطع والصور.'
                    : 'Downloads are published automatically to Downloads/ARGON and Gallery for media.'
                  : ar
                    ? 'المسار الكامل لحفظ التنزيلات على جهازك.'
                    : 'Directory path for saved downloads.'}
              </span>
            </div>

            {!android && (
              <>
                <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                  <input
                    aria-label={ar ? 'مسار مجلد الحفظ' : 'Download directory'}
                    dir="ltr"
                    value={directoryDraft}
                    placeholder={s.defaultDirectory || 'Downloads'}
                    onChange={(e) => {
                      setDirectoryDirty(true);
                      setDirectoryDraft(e.target.value);
                    }}
                    className="argon-input"
                    style={{ flex: 1, minWidth: 200, fontFamily: 'monospace' }}
                  />
                  <button
                    className="action-button primary"
                    onClick={async () => {
                      try {
                        await patch({ defaultDirectory: directoryDraft });
                        setDirectoryDirty(false);
                        setDirectoryMessage(ar ? 'تم حفظ المجلد والتحقق من صلاحية الكتابة.' : 'Directory saved.');
                      } catch (error) {
                        setDirectoryMessage(String(error));
                      }
                    }}
                  >
                    {ar ? 'حفظ' : 'Save'}
                  </button>
                </div>
                {directoryMessage && <p style={{ margin: 0, fontSize: 12, color: 'var(--argon-accent)' }}>{directoryMessage}</p>}
              </>
            )}
          </section>

          <section className="settings-card">
            <div className="settings-row">
              <div className="settings-label">
                <strong>{ar ? 'مظهر الواجهة' : 'Interface Theme'}</strong>
                <span>{ar ? 'أسود AMOLED عميق أو أبيض AMOLED نقي' : 'Pure AMOLED Black or Pure AMOLED White'}</span>
              </div>
              <div className="intake-mode-tabs">
                <button type="button" aria-pressed={theme === 'dark'} onClick={() => void patch({ theme: 'dark' })}>
                  {ar ? 'داكن' : 'Dark'}
                </button>
                <button type="button" aria-pressed={theme === 'light'} onClick={() => void patch({ theme: 'light' })}>
                  {ar ? 'فاتح' : 'Light'}
                </button>
              </div>
            </div>

            <div className="settings-row">
              <div className="settings-label">
                <strong style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                  <Bell size={14} className="accent-text" />
                  {ar ? 'إشعارات النظام' : 'System Notifications'}
                </strong>
                <span>{ar ? 'إشعار فوري عند اكتمال التحميل' : 'Notify when downloads complete'}</span>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={notifications}
                className="argon-switch"
                onClick={() => void patch({ enableNotifications: !notifications })}
              >
                <span className="argon-switch-thumb" />
              </button>
            </div>

            <div className="settings-row">
              <div className="settings-label">
                <strong style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                  <Volume2 size={14} className="accent-text" />
                  {ar ? 'المؤثرات الصوتية' : 'Sound Effects'}
                </strong>
                <span>{ar ? 'نغمات رصينة عند البدء والانتهاء' : 'Subtle audio cues on start and finish'}</span>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={sound}
                className="argon-switch"
                onClick={() => void patch({ enableSound: !sound })}
              >
                <span className="argon-switch-thumb" />
              </button>
            </div>

            {sound && (
              <div className="settings-row">
                <span style={{ fontSize: 12, color: 'var(--argon-muted)', fontFamily: 'monospace', minWidth: 42 }}>
                  {Math.round(soundVolume * 100)}%
                </span>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.05"
                  value={soundVolume}
                  onChange={(e) => void patch({ soundVolume: parseFloat(e.target.value) })}
                  style={{ flex: 1, accentColor: 'var(--argon-accent)' }}
                />
              </div>
            )}

            {!android && (
              <>
                <div className="settings-row">
                  <div className="settings-label">
                    <strong>{ar ? 'البقاء في شريط النظام (Tray) عند الإغلاق' : 'Minimize to System Tray on Close'}</strong>
                    <span>{ar ? 'استمرار التقاط روابط المتصفح وإدارة الطوابير بالخلفية عند إغلاق النافذة' : 'Keep browser capture and downloads running in background'}</span>
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={minimizeToTray}
                    className="argon-switch"
                    onClick={() => void patch({ minimizeToTray: !minimizeToTray })}
                  >
                    <span className="argon-switch-thumb" />
                  </button>
                </div>

                <div className="settings-row">
                  <div className="settings-label">
                    <strong>{ar ? 'التشغيل التلقائي مع بدء Windows' : 'Start ARGON with Windows'}</strong>
                    <span>{ar ? 'تشغيل ARGON مصغراً في شريط النظام عند تسجيل الدخول' : 'Launch ARGON minimized to tray on Windows sign-in'}</span>
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={startWithWindows}
                    className="argon-switch"
                    onClick={() => {
                      const next = !startWithWindows;
                      void patch({ startWithWindows: next }).catch((err) => {
                        setDirectoryMessage(String(err));
                      });
                    }}
                  >
                    <span className="argon-switch-thumb" />
                  </button>
                </div>
              </>
            )}

            {android && (
              <div className="settings-row">
                <div className="settings-label">
                  <strong style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                    <Shield size={14} className="accent-text" />
                    {ar ? 'استثناء توفير طاقة البطارية' : 'Battery Optimization Exemption'}
                  </strong>
                  <span>{ar ? 'حماية تنزيلات الخلفية من القتل المفاجئ عند إطفاء الشاشة' : 'Prevent the OS from terminating background downloads when screen is off'}</span>
                </div>
                <button
                  type="button"
                  className="action-button primary"
                  onClick={async () => {
                    try {
                      const { invoke } = await import('@tauri-apps/api/core');
                      await invoke('request_battery_exemption');
                    } catch {
                      // Handled
                    }
                  }}
                >
                  {ar ? 'استثناء التطبيق' : 'Exempt ARGON'}
                </button>
              </div>
            )}
          </section>
        </>
      )}

      {tab === 'engine' && (
        <section className="settings-card">
          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'التحميلات المتزامنة' : 'Max Concurrent Downloads'}</strong>
              <span>{ar ? 'عدد الملفات التي تُنزّل في وقت واحد' : 'Simultaneous active downloads'}</span>
            </div>
            <div className="segment-pills" style={{ width: 'min(260px, 100%)' }}>
              {[1, 2, 3, 5].map((count) => (
                <button
                  key={count}
                  type="button"
                  className={`segment-pill-btn ${maxConcurrent === count ? 'is-active' : ''}`}
                  onClick={() => void patch({ maxConcurrentDownloads: count })}
                >
                  {count}
                </button>
              ))}
            </div>
          </div>

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'عدد المسارات الافتراضي' : 'Default Connections per File'}</strong>
              <span>{ar ? 'تقسيم الملف إلى اتصالات متوازية لتسريع التنزيل' : 'Parallel byte-range streams per download'}</span>
            </div>
            <div className="segment-pills" style={{ width: 'min(280px, 100%)' }}>
              {[1, 4, 8, 16].map((seg) => (
                <button
                  key={seg}
                  type="button"
                  className={`segment-pill-btn ${defaultSegments === seg ? 'is-active' : ''}`}
                  onClick={() => void patch({ defaultSegmentCount: seg })}
                >
                  {seg}
                </button>
              ))}
            </div>
          </div>

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'سقف السرعة العام' : 'Global Speed Limit'}</strong>
              <span>{ar ? 'تقييد سرعة الشبكة الكلية للبرنامج' : 'Cap aggregate bandwidth used by ARGON'}</span>
            </div>
            <div className="segment-pills" style={{ width: 'min(300px, 100%)' }}>
              {[
                { label: ar ? 'بلا حد' : 'MAX', val: 0 },
                { label: '2 MB/s', val: 2 * 1024 * 1024 },
                { label: '5 MB/s', val: 5 * 1024 * 1024 },
                { label: '10 MB/s', val: 10 * 1024 * 1024 }
              ].map((opt) => (
                <button
                  key={opt.val}
                  type="button"
                  className={`segment-pill-btn ${speedLimit === opt.val ? 'is-active' : ''}`}
                  onClick={() => void patch({ globalSpeedLimitBytes: opt.val })}
                >
                  {opt.label}
                </button>
              ))}
            </div>
          </div>

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'التقسيم الديناميكي الذكي (Work-Stealing)' : 'Dynamic Segment Splitting'}</strong>
              <span>{ar ? 'إعادة توزيع الأجزاء المتبقية تلقائياً عند انتهاء المسارات الأسرع' : 'Automatically split remaining slow ranges among idle fast connections'}</span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={workStealing}
              className="argon-switch"
              onClick={() => void patch({ dynamicWorkStealing: !workStealing })}
            >
              <span className="argon-switch-thumb" />
            </button>
          </div>

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'فحص SHA-256 التلقائي عند الاكتمال' : 'Auto-Verify SHA-256 on Complete'}</strong>
              <span>{ar ? 'حساب البصمة التشفيرية لكل ملف فور انتهائه' : 'Automatically compute file SHA-256 checksum on completion'}</span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={autoVerify}
              className="argon-switch"
              onClick={() => void patch({ autoVerifyIntegrity: !autoVerify })}
            >
              <span className="argon-switch-thumb" />
            </button>
          </div>

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'الحد الأقصى للمهام المتزامنة لكل موقع' : 'Max Downloads per Domain'}</strong>
              <span>{ar ? 'حماية من الحظر المؤقت (429) عند تحميل عدة ملفات من نفس الخادم' : 'Prevent rate-limiting (HTTP 429) on the same host'}</span>
            </div>
            <div className="segment-pills" style={{ width: 'min(260px, 100%)' }}>
              {[1, 2, 4, 8].map((count) => (
                <button
                  key={count}
                  type="button"
                  className={`segment-pill-btn ${maxPerHost === count ? 'is-active' : ''}`}
                  onClick={() => void patch({ maxConnectionsPerHost: count })}
                >
                  {count}
                </button>
              ))}
            </div>
          </div>

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'إعادة المحاولة التلقائية عند الانقطاع' : 'Auto-Retry Failed Transfers'}</strong>
              <span>{ar ? 'إعادة جدولة التنزيل تلقائياً مع تراجع أسي عند انقطاع الشبكة' : 'Automatically retry transient network drops with exponential backoff'}</span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={autoRetry}
              className="argon-switch"
              onClick={() => void patch({ autoRetryEnabled: !autoRetry })}
            >
              <span className="argon-switch-thumb" />
            </button>
          </div>

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'مراقبة الحافظة عند التركيز' : 'Smart Clipboard Detection'}</strong>
              <span>{ar ? 'التقاط روابط الملفات المنسوخة تلقائياً عند فتح التطبيق' : 'Suggest direct download URLs from clipboard when focused'}</span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={clipboardMonitor}
              className="argon-switch"
              onClick={() => void patch({ clipboardMonitorEnabled: !clipboardMonitor })}
            >
              <span className="argon-switch-thumb" />
            </button>
          </div>

          {!android && (
            <div className="settings-media-block">
              <div className="settings-row">
                <div className="settings-label">
                  <strong style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                    <Film size={15} className="accent-text" />
                    {ar ? 'محرك الوسائط و FFmpeg (1080p/4K و HLS/DASH)' : 'Media Engine & FFmpeg (HD Mux & HLS/DASH)'}
                  </strong>
                  <span>
                    {mediaTools
                      ? `yt-dlp: ${mediaTools.hasYtdlp ? '✓' : '✗'} · Node: ${mediaTools.hasNode ? '✓' : '✗'} · FFmpeg: ${mediaTools.hasFfmpeg ? '✓' : '✗'}`
                      : ar
                        ? 'تفعيل دمج الصوت والصورة للجودات العالية وقوائم البث'
                        : 'Enable audio/video muxing for high resolutions and HLS/DASH playlists'}
                  </span>
                </div>
                <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="action-button primary"
                    disabled={toolBusy !== null}
                    onClick={async () => {
                      setToolBusy('ffmpeg');
                      setToolMessage(null);
                      setToolProgress(null);
                      try {
                        const status = await downloadManager.installFfmpegTool();
                        setMediaTools(status);
                        setToolMessage(ar ? 'تم تنزيل وتفعيل FFmpeg بنجاح بعد التحقق من SHA-256.' : 'FFmpeg verified and installed.');
                      } catch (err) {
                        setToolMessage(String(err));
                      } finally {
                        setToolBusy(null);
                        setToolProgress(null);
                      }
                    }}
                  >
                    <Download size={14} />
                    <span>
                      {toolBusy === 'ffmpeg'
                        ? ar ? 'جارٍ التنزيل…' : 'Installing…'
                        : mediaTools?.hasFfmpeg
                          ? ar ? 'تحديث FFmpeg' : 'Reinstall FFmpeg'
                          : ar ? 'تنزيل وتفعيل FFmpeg' : 'Install FFmpeg'}
                    </span>
                  </button>
                  <button
                    type="button"
                    className="action-button"
                    disabled={toolBusy !== null}
                    onClick={async () => {
                      setToolBusy('yt-dlp');
                      setToolMessage(null);
                      setToolProgress(null);
                      try {
                        const status = await downloadManager.updateYtdlpTool();
                        setMediaTools(status);
                        setToolMessage(ar ? 'تم تحديث yt-dlp والتحقق من SHA-256.' : 'yt-dlp updated and verified.');
                      } catch (err) {
                        setToolMessage(String(err));
                      } finally {
                        setToolBusy(null);
                        setToolProgress(null);
                      }
                    }}
                  >
                    <RefreshCw size={14} className={toolBusy === 'yt-dlp' ? 'animate-spin' : ''} />
                    <span>{ar ? 'تحديث yt-dlp' : 'Update yt-dlp'}</span>
                  </button>
                </div>
              </div>
              {toolProgress && (
                <progress
                  value={toolProgress.total ? toolProgress.downloaded : undefined}
                  max={toolProgress.total || undefined}
                  style={{ width: '100%' }}
                />
              )}
              {toolMessage && <p style={{ margin: 0, fontSize: 12, color: 'var(--argon-accent)' }}>{toolMessage}</p>}
              <div className="settings-cookies-box">
                <div style={{ display: 'flex', alignItems: 'flex-start', gap: 8 }}>
                  <Key size={15} style={{ flexShrink: 0, marginTop: 2 }} className="accent-text" />
                  <div>
                    <strong style={{ display: 'block', marginBottom: 2 }}>
                      {ar ? 'كوكيز الحسابات المقيدة (cookies.txt)' : 'Account Cookies (cookies.txt)'}
                    </strong>
                    <span className="settings-subcopy">
                      {ar
                        ? 'للتنزيل من الحسابات أو المنشورات التي تتطلب تسجيل دخول عبر yt-dlp.'
                        : 'Save Netscape cookies.txt or an Instagram sessionid for authenticated yt-dlp media extraction.'}
                    </span>
                  </div>
                </div>
                <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                  <button type="button" className="action-button primary" onClick={() => setShowCookieModal(true)}>
                    <Key size={13} />
                    <span>{ar ? 'إدارة كوكيز cookies.txt' : 'Manage cookies.txt'}</span>
                  </button>
                  <button
                    type="button"
                    className="action-button"
                    onClick={() => void downloadManager.openMediaSniffer('https://www.instagram.com').catch(() => {})}
                  >
                    <ExternalLink size={13} />
                    <span>{ar ? 'فتح Instagram في المتصفح' : 'Open Instagram in Browser'}</span>
                  </button>
                </div>
              </div>
            </div>
          )}

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'تكامل Real-Debrid للتورنت والروابط المقيدة' : 'Real-Debrid Cloud Unrestriction'}</strong>
              <span>
                {ar
                  ? 'فك روابط التورنت (Magnet / .torrent) ومواقع الاستضافة عبر Real-Debrid (لا يوجد عميل P2P محلي)'
                  : 'Resolve Magnet/.torrent files and locked filehosts via Real-Debrid (no local P2P BitTorrent client)'}
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={debridEnabled}
              className="argon-switch"
              onClick={() => void patch({ debridEnabled: !debridEnabled })}
            >
              <span className="argon-switch-thumb" />
            </button>
          </div>

          {debridEnabled && (
            <div className="settings-row">
              <div className="settings-label">
                <strong>{ar ? 'مفتاح API الخاص بـ Real-Debrid' : 'Real-Debrid API Token'}</strong>
                <span>{ar ? 'من إعدادات حسابك في real-debrid.com/apitoken' : 'From real-debrid.com/apitoken'}</span>
              </div>
              <input
                type="password"
                className="argon-input"
                style={{ width: 'min(300px, 100%)', fontSize: '0.85rem' }}
                placeholder={ar ? 'أدخل مفتاح API هنا...' : 'Enter API token...'}
                value={debridKeyDraft}
                onChange={(e) => {
                  setDebridDirty(true);
                  setDebridKeyDraft(e.target.value);
                  patchDebounced('debridApiKey', { debridApiKey: e.target.value.trim() });
                }}
              />
            </div>
          )}

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'الجدول الليلي للتنزيلات' : 'Night Scheduler Window'}</strong>
              <span>{ar ? 'حصر التنزيلات المجدولة خلال الساعات المحددة' : 'Restrict queued downloads to configured hours'}</span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={nightScheduler}
              className="argon-switch"
              onClick={() => void patch({ nightSchedulerEnabled: !nightScheduler })}
            >
              <span className="argon-switch-thumb" />
            </button>
          </div>

          {nightScheduler && (
            <div className="settings-row">
              <div className="settings-label">
                <strong>{ar ? 'ساعات النشاط' : 'Active Hours'}</strong>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                <select
                  className="argon-select"
                  value={nightStart}
                  onChange={(e) => void patch({ nightSchedulerStartHour: Number(e.target.value) })}
                >
                  {Array.from({ length: 24 }, (_, h) => (
                    <option key={h} value={h}>
                      {String(h).padStart(2, '0')}:00
                    </option>
                  ))}
                </select>
                <span>→</span>
                <select
                  className="argon-select"
                  value={nightEnd}
                  onChange={(e) => void patch({ nightSchedulerEndHour: Number(e.target.value) })}
                >
                  {Array.from({ length: 24 }, (_, h) => (
                    <option key={h} value={h}>
                      {String(h).padStart(2, '0')}:00
                    </option>
                  ))}
                </select>
              </div>
            </div>
          )}

          {!android && (
            <>
              <div className="settings-row">
                <div className="settings-label">
                  <strong>{ar ? 'إجراء بعد اكتمال التنزيلات' : 'Action When Complete'}</strong>
                  <span>{ar ? 'تنفيذ إجراء على الجهاز عند الانتهاء من جميع التنزيلات في الطابور' : 'Execute a system action once all downloads in queue complete'}</span>
                </div>
                <button
                  type="button"
                  role="switch"
                  aria-checked={autoShutdown}
                  className="argon-switch"
                  onClick={() => void patch({ autoShutdownOnComplete: !autoShutdown })}
                >
                  <span className="argon-switch-thumb" />
                </button>
              </div>

              {autoShutdown && (
                <div className="settings-row" style={{ paddingTop: 0 }}>
                  <div className="settings-label">
                    <span className="settings-subcopy">{ar ? 'نوع الإجراء المطلوب' : 'Target Action'}</span>
                  </div>
                  <div className="intake-mode-tabs">
                    {(['shutdown', 'sleep', 'hibernate'] as const).map((act) => (
                      <button
                        key={act}
                        type="button"
                        aria-pressed={completionAction === act}
                        onClick={() => void patch({ completionAction: act })}
                      >
                        {act === 'shutdown'
                          ? ar ? 'إيقاف تشغيل' : 'Shut down'
                          : act === 'sleep'
                            ? ar ? 'سكون (Sleep)' : 'Sleep'
                            : ar ? 'إسبات (Hibernate)' : 'Hibernate'}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              <div className="settings-row">
                <div className="settings-label">
                  <strong>{ar ? 'البروكسي (Proxy)' : 'Network Proxy'}</strong>
                  <span>{ar ? 'توجيه التنزيلات عبر بروكسي النظام أو HTTP/SOCKS5' : 'Route downloads through system, HTTP, or SOCKS5 proxy'}</span>
                </div>
                <select
                  className="argon-select"
                  value={s.proxyMode ?? 'system'}
                  onChange={(e) => void patch({ proxyMode: e.target.value as AppSettings['proxyMode'] })}
                >
                  <option value="system">{ar ? 'النظام' : 'System'}</option>
                  <option value="none">{ar ? 'مباشر (بدون)' : 'Direct (None)'}</option>
                  <option value="http">HTTP/HTTPS</option>
                  <option value="socks5">SOCKS5</option>
                </select>
              </div>

              {(s.proxyMode === 'http' || s.proxyMode === 'socks5') && (
                <div className="settings-row" style={{ paddingTop: 0 }}>
                  <input
                    className="argon-input"
                    dir="ltr"
                    placeholder={s.proxyMode === 'socks5' ? 'socks5h://127.0.0.1:1080' : 'http://127.0.0.1:8080'}
                    value={s.proxyUrl ?? ''}
                    onChange={(e) => patchDebounced('proxyUrl', { proxyUrl: e.target.value })}
                  />
                </div>
              )}

              <div className="settings-row">
                <div className="settings-label">
                  <strong>{ar ? 'فحص الفيروسات بعد الاكتمال' : 'Post-Download Antivirus Scan'}</strong>
                  <span>{ar ? 'فحص البرامج والمضغوطات تلقائياً عبر Windows Defender أو ClamAV' : 'Automatically scan executables and archives with Windows Defender or ClamAV'}</span>
                </div>
                <button
                  type="button"
                  role="switch"
                  aria-checked={Boolean(s.antivirusEnabled)}
                  className="argon-switch"
                  onClick={() => void patch({ antivirusEnabled: !s.antivirusEnabled })}
                >
                  <span className="argon-switch-thumb" />
                </button>
              </div>

              {s.antivirusEnabled && (
                <div className="settings-row">
                  <div className="settings-label">
                    <strong>{ar ? 'محرك فحص الفيروسات' : 'Antivirus Engine'}</strong>
                    <span>{ar ? 'اختر أداة الفحص المستخدمة بعد اكتمال التنزيل' : 'Select scanner used after download completes'}</span>
                  </div>
                  <select
                    className="argon-select"
                    value={s.antivirusKind ?? 'auto'}
                    onChange={(e) => void patch({ antivirusKind: e.target.value as 'auto' | 'defender' | 'clamav' })}
                  >
                    <option value="auto">{ar ? 'تلقائي' : 'Auto'}</option>
                    <option value="defender">Windows Defender</option>
                    <option value="clamav">ClamAV</option>
                  </select>
                </div>
              )}

              <div className="settings-row">
                <div className="settings-label">
                  <strong>{ar ? 'مجلدات الحفظ حسب الفئة' : 'Category Save Folders'}</strong>
                  <span>{ar ? 'توجيه الملفات تلقائياً إلى مجلدات مخصصة (اتركه فارغاً لاستخدام المجلد الافتراضي)' : 'Route downloads by category (leave blank for default folder)'}</span>
                </div>
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: 8, paddingBottom: 12 }}>
                {(['programs', 'media', 'archives', 'documents', 'torrents'] as const).map((cat) => (
                  <div key={cat} style={{ display: 'grid', gap: 4 }}>
                    <label style={{ fontSize: 11, opacity: 0.75, textTransform: 'capitalize' }}>{cat}</label>
                    <input
                      dir="ltr"
                      className="argon-input"
                      placeholder={ar ? 'المجلد الافتراضي' : 'Default folder'}
                      value={s.categoryDirectories?.[cat] ?? ''}
                      onChange={(e) =>
                        patchDebounced(`cat_${cat}`, {
                          categoryDirectories: {
                            ...(s.categoryDirectories ?? {}),
                            [cat]: e.target.value
                          }
                        })
                      }
                    />
                  </div>
                ))}
              </div>

              <div className="settings-row">
                <div className="settings-label">
                  <strong>{ar ? 'تكامل المتصفح' : 'Browser Integration'}</strong>
                  <span>{bridgeRepairMsg ?? (ar ? 'إصلاح ربط إضافة المتصفح (Chrome, Edge, Brave, Vivaldi, Firefox)' : 'Repair Native Messaging for Chrome, Edge, Brave, Vivaldi & Firefox')}</span>
                </div>
                <button
                  type="button"
                  className="argon-btn-secondary"
                  onClick={async () => {
                    try {
                      const keys = await downloadManager.repairBrowserIntegration();
                      setBridgeRepairMsg(
                        ar ? `تم تسجيل ${keys.length} متصفحات بنجاح` : `Registered ${keys.length} browser hosts`
                      );
                    } catch {
                      setBridgeRepairMsg(ar ? 'تعذر الإصلاح' : 'Repair failed');
                    }
                  }}
                >
                  <RefreshCw size={14} />
                  <span>{ar ? 'إصلاح الآن' : 'Repair'}</span>
                </button>
              </div>
            </>
          )}
        </section>
      )}

      {tab === 'updates' && (
        <div style={{ display: 'grid', gap: 16 }}>
          <UpdatesPanel lang={lang} />
          <SharingSettings lang={lang} />
        </div>
      )}

      <CookieModal open={showCookieModal} lang={lang} onClose={() => setShowCookieModal(false)} />
    </div>
  );
};
