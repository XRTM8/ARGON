import { useEffect, useRef, useState, useSyncExternalStore } from 'react';
import {
  AlertCircle,
  X,
  ArrowDownToLine,
  Pause,
  Play,
  Trash2
} from 'lucide-react';
import { Header, type MainViewTab } from './components/Header';
import { Topbar } from './components/Topbar';
import { QuickAddBar } from './components/QuickAddBar';
import { TaskList } from './components/TaskList';
import { FlowDialogs } from './components/flow/FlowDialogs';
import { SendDownloadDialog } from './components/flow/SendDownloadDialog';
import { ClipboardToast } from './components/ClipboardToast';
import { StatusBanner } from './components/StatusBanner';
import { TaskInspector } from './components/TaskInspector';
import { DownloadsSummaryRail } from './components/tasks/DownloadsSummaryRail';
import { CommandPalette } from './components/CommandPalette';
import { SettingsView, type SettingsTab } from './components/SettingsView';
import { BrowserView } from './components/BrowserView';
import { HistoryView } from './components/HistoryView';
import { MiniWidget } from './components/MiniWidget';
import { SharingView } from './components/flow/SharingView';
import { ClipboardView } from './components/flow/ClipboardView';
import { runFlow } from './components/flow/flowHelpers';
import { downloadManager } from './core/downloadManager';
import { haptics } from './core/haptics';
import { soundEngine } from './core/sound';
import { updateManager } from './core/updates/updateManager';
import { useFlow } from './core/useFlow';
import { useAppEvents } from './core/useAppEvents';
import { syncSystemBarTheme } from './core/safeArea';
import type { DownloadTask, MediaMetadata, QueueId } from './types/downloader';
import type { TorrentMetadata } from './core/torrent';

export function App() {
  const [lang, setLang] = useState<'ar' | 'en'>(() => {
    try {
      return localStorage.getItem('argon_language') === 'en' ? 'en' : 'ar';
    } catch {
      return 'ar';
    }
  });

  const [activeView, setActiveView] = useState<MainViewTab>('downloads');
  const [tasks, setTasks] = useState(downloadManager.getTasks());
  const [stats, setStats] = useState(downloadManager.getStats());
  const [speedHistory, setSpeedHistory] = useState(downloadManager.getSpeedHistory());
  const [inspectedId, setInspectedId] = useState<string | null>(null);
  const [clipboardUrl, setClipboardUrl] = useState<{ text: string; key: number } | null>(null);
  const [dragging, setDragging] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [runtime, setRuntime] = useState(downloadManager.getRuntimeStatus());
  const [theme, setTheme] = useState<'dark' | 'light'>(() => downloadManager.getSettings().theme ?? 'dark');
  const [settingsTabRequest, setSettingsTabRequest] = useState<{ tab: SettingsTab; key: number } | null>(null);
  const [miniMode, setMiniMode] = useState(false);

  const toggleMiniMode = async (enable: boolean) => {
    const isAndroid = typeof navigator !== 'undefined' && /android/i.test(navigator.userAgent);
    if (isAndroid) return;
    setMiniMode(enable);
    const inTauri = typeof window !== 'undefined' && '__TAURI_INTERNALS__' in window;
    if (inTauri) {
      try {
        const { getCurrentWindow, LogicalSize } = await import('@tauri-apps/api/window');
        const appWindow = getCurrentWindow();
        if (enable) {
          await appWindow.setSize(new LogicalSize(380, 180));
          await appWindow.setAlwaysOnTop(true);
        } else {
          await appWindow.setSize(new LogicalSize(1180, 820));
          await appWindow.setAlwaysOnTop(false);
        }
      } catch {
        setMiniMode(false);
      }
    }
  };

  const openSettingsTab = (tab: SettingsTab) => {
    setSettingsTabRequest({ tab, key: performance.now() });
    setActiveView('settings');
  };

  const flow = useFlow();
  const [shareTask, setShareTask] = useState<DownloadTask | null>(null);
  const inspectedIdRef = useRef<string | null>(inspectedId);
  inspectedIdRef.current = inspectedId;
  const lastStructSigRef = useRef('');
  const update = useSyncExternalStore(updateManager.subscribe, updateManager.getState);
  const ar = lang === 'ar';

  useEffect(() => updateManager.start(), []);

  useEffect(() => {
    syncSystemBarTheme(theme);
  }, [theme]);

  const viewNames: Record<MainViewTab, string> = {
    downloads: ar ? 'التنزيلات' : 'Downloads',
    sharing: ar ? 'المشاركة المحلية' : 'Local Sharing',
    clipboard: ar ? 'الحافظة المشفرة' : 'Secure Clipboard',
    history: ar ? 'سجل العمليات' : 'Activity Log',
    browser: ar ? 'إضافة المتصفح' : 'Browser extension',
    settings: ar ? 'الإعدادات' : 'Settings'
  };

  useEffect(() => {
    const computeSig = (list: DownloadTask[]) => {
      let out = '';
      for (let i = 0; i < list.length; i++) {
        const t = list[i];
        const phase =
          t.status !== 'downloading'
            ? '0'
            : t.downloadedBytes === 0
              ? '1'
              : t.totalBytes > 0 && t.downloadedBytes >= t.totalBytes
                ? '3'
                : '2';
        out += `${t.id}:${t.status}:${phase}:${t.probed ? t.chunks.length : 0}:${t.filename}:${t.queueId}:${t.queuePriority}:${t.speedLimitBytesPerSec ?? ''}:${t.checksum?.actual ?? ''}:${t.checksum?.verified ?? ''}:${t.errorMessage || ''}:${t.resumeNotice || ''}:${t.mediaFinalizing ? 1 : 0};`;
      }
      return out;
    };

    const inTauri = typeof window !== 'undefined' && '__TAURI_INTERNALS__' in window;

    return downloadManager.subscribe(() => {
      const nextTasks = downloadManager.getTasks();
      const sig = computeSig(nextTasks);
      if (!inTauri || sig !== lastStructSigRef.current) {
        lastStructSigRef.current = sig;
        setTasks([...nextTasks]);
      }
      const nextStats = downloadManager.getStats();
      setStats((prev) =>
        prev.activeCount === nextStats.activeCount &&
        prev.queuedCount === nextStats.queuedCount &&
        prev.completedCount === nextStats.completedCount &&
        prev.totalBytesDownloaded === nextStats.totalBytesDownloaded &&
        prev.currentTotalSpeed === nextStats.currentTotalSpeed &&
        prev.speedLimitBytesPerSec === nextStats.speedLimitBytesPerSec
          ? prev
          : { ...nextStats }
      );
      const nextHistory = downloadManager.getSpeedHistory();
      setSpeedHistory((prev) =>
        prev.length === nextHistory.length &&
        prev[prev.length - 1] === nextHistory[nextHistory.length - 1]
          ? prev
          : nextHistory
      );
      const nextRuntime = downloadManager.getRuntimeStatus();
      setRuntime((prev) => (prev !== nextRuntime ? nextRuntime : prev));
      const nextTheme = downloadManager.getSettings().theme ?? 'dark';
      setTheme((prev) => (prev !== nextTheme ? nextTheme : prev));
    });
  }, []);

  useAppEvents({
    activeView,
    onSetClipboardUrl: setClipboardUrl,
    onSetActiveView: setActiveView,
    onTogglePalette: () => setPaletteOpen((v) => !v),
    onSetDragging: setDragging
  });

  useEffect(() => {
    document.documentElement.lang = lang;
    document.documentElement.dir = ar ? 'rtl' : 'ltr';
    try {
      localStorage.setItem('argon_language', lang);
    } catch {}
  }, [lang, ar]);

  useEffect(() => {
    if (!inspectedId) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return;
      if (paletteOpen || shareTask) return;
      if (document.querySelector('[role="dialog"], .dialog-backdrop, .speed-limit-popover, .sort-dropdown-menu')) return;
      setInspectedId(null);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [inspectedId, paletteOpen, shareTask]);

  const add = (
    url: string,
    filename?: string,
    segments?: number,
    expectedSha256?: string,
    mediaInfo?: MediaMetadata,
    queueId?: QueueId,
    mirrors?: string[],
    torrentMeta?: TorrentMetadata
  ) => {
    setActiveView('downloads');
    const settings = downloadManager.getSettings();
    if (settings.enableSound) {
      soundEngine.enabled = true;
      soundEngine.volume = settings.soundVolume ?? 0.5;
      soundEngine.playStartSweep();
    }
    haptics.light();
    void downloadManager.addTaskAsync(url, filename, segments, expectedSha256, undefined, mediaInfo, queueId, mirrors, torrentMeta);
  };

  const share = (task: DownloadTask) => {
    setShareTask(task);
  };

  const toggleTheme = () => {
    const next = theme === 'dark' ? 'light' : 'dark';
    setTheme(next);
    void downloadManager.updateSettings({ theme: next });
  };

  const inspectedTask = inspectedId ? tasks.find((t) => t.id === inspectedId) || null : null;

  const taskProps = {
    tasks,
    lang,
    inspectedId,
    onInspect: (id: string) => setInspectedId((prev) => (prev === id ? null : id)),
    onPause: (id: string) => downloadManager.pauseTask(id),
    onResume: (id: string) => downloadManager.resumeTask(id),
    onStartImmediately: (id: string) => downloadManager.startTaskImmediately(id),
    onRestart: (id: string) => downloadManager.restartTask(id),
    onRemove: (id: string, disk?: boolean) => {
      if (inspectedId === id) setInspectedId(null);
      void downloadManager.removeTask(id, disk);
    },
    onClearCompleted: () => downloadManager.clearCompleted(),
    onPauseAll: () => downloadManager.pauseAll(),
    onResumeAll: () => downloadManager.resumeAll(),
    onShare: share
  };

  if (miniMode) {
    return (
      <>
        <MiniWidget
          lang={lang}
          theme={theme}
          tasks={tasks}
          stats={stats}
          speedHistory={speedHistory}
          onToggleTheme={toggleTheme}
          onRestore={() => void toggleMiniMode(false)}
        />
        <FlowDialogs lang={lang} />
      </>
    );
  }

  return (
    <div className="argon-app">
      <Header lang={lang} activeTab={activeView} onTabChange={setActiveView} activeCount={stats.activeCount} runtime={runtime} stats={stats} />

      <div className="argon-content">
        <Topbar
          lang={lang}
          activeView={activeView}
          viewName={viewNames[activeView]}
          taskCount={tasks.length}
          stats={stats}
          speedHistory={speedHistory}
          onOpenPalette={() => setPaletteOpen(true)}
          onEnterMiniMode={() => void toggleMiniMode(true)}
        />

        <StatusBanner
          lang={lang}
          runtime={runtime}
          onRetry={() => void downloadManager.refreshFromNative()}
        />

        {(update.phase === 'ready' || update.phase === 'available') && activeView !== 'settings' && (
          <div className="update-ready-notice" role="status">
            <span>
              {update.phase === 'ready'
                ? ar
                  ? `تحديث ${update.version} جاهز للتثبيت عندما تنتهي عملياتك.`
                  : `Update ${update.version} is ready to install after your transfers finish.`
                : ar
                  ? `يتوفر إصدار جديد (${update.version}) للتنزيل والتثبيت.`
                  : `A new update (${update.version}) is available to download.`}
            </span>
            <button className="text-button" onClick={() => openSettingsTab('updates')}>
              {ar ? 'عرض التحديث' : 'View update'}
            </button>
          </div>
        )}

        {flow.error && (
          <div className="global-error" role="alert">
            <AlertCircle size={16} />
            <span dir="auto">{flow.error}</span>
            <button className="icon-button" aria-label={ar ? 'إغلاق التنبيه' : 'Dismiss notice'} onClick={flow.client.clearError}>
              <X size={14} />
            </button>
          </div>
        )}

        <main className="argon-main" id="main-content">
          {activeView === 'downloads' && (
            <>
              {runtime !== 'ready' && (
                <div className="runtime-notice" role="status">
                  <AlertCircle size={16} />
                  <span>
                    {runtime === 'preview'
                      ? ar
                        ? 'معاينة الواجهة فقط — التنزيل يتطلب تشغيل التطبيق.'
                        : 'Interface preview only — open ARGON app to download.'
                      : runtime === 'error'
                        ? ar
                          ? 'تعذّر بدء التطبيق. تحقق من مجلد الحفظ وأعد التشغيل.'
                          : 'Could not start. Check download folder and restart.'
                        : ar
                          ? 'جارٍ التشغيل…'
                          : 'Starting…'}
                  </span>
                </div>
              )}

              <div className={`workspace-split ${inspectedTask ? 'has-inspector' : ''}`}>
                <div className="workspace-primary">
                  <QuickAddBar
                    lang={lang}
                    onAdd={add}
                    detectedClipboardUrl={clipboardUrl?.text}
                    intakeKey={clipboardUrl?.key}
                    onClearClipboardUrl={() => setClipboardUrl(null)}
                  />

                  {tasks.length > 0 && (
                  <div className="download-toolbar">
                    <div className="stream-badge">
                      <ArrowDownToLine size={14} />
                      <span>
                        {stats.activeCount > 0
                          ? (ar ? `${stats.activeCount} تنزيل نشط` : `${stats.activeCount} active`)
                          : (ar ? `التنزيلات (${tasks.length})` : `Downloads (${tasks.length})`)}
                      </span>
                      {stats.completedCount > 0 && stats.activeCount > 0 && (
                        <span className="stream-completed-count">
                          · {ar ? `${stats.completedCount} مكتمل` : `${stats.completedCount} completed`}
                        </span>
                      )}
                    </div>

                    <div className="download-toolbar-actions">
                      {stats.activeCount > 0 ? (
                        <button
                          type="button"
                          className="text-button"
                          onClick={() => downloadManager.pauseAll()}
                          title={ar ? 'إيقاف مؤقت للكل' : 'Pause all'}
                        >
                          <Pause size={13} />
                          <span>{ar ? 'إيقاف الكل' : 'Pause all'}</span>
                        </button>
                      ) : (
                        tasks.some((t) => t.status === 'paused') && (
                          <button
                            type="button"
                            className="text-button"
                            onClick={() => downloadManager.resumeAll()}
                            title={ar ? 'استئناف الكل' : 'Resume all'}
                          >
                            <Play size={13} />
                            <span>{ar ? 'استئناف' : 'Resume'}</span>
                          </button>
                        )
                      )}

                      {stats.completedCount > 0 && (
                        <button
                          type="button"
                          className="text-button text-danger"
                          onClick={() => downloadManager.clearCompleted()}
                          title={ar ? 'مسح التنزيلات المكتملة من القائمة' : 'Clear completed from list'}
                        >
                          <Trash2 size={13} />
                          <span>{ar ? 'مسح المكتملة' : 'Clear'}</span>
                        </button>
                      )}
                    </div>
                  </div>
                  )}

                  <TaskList {...taskProps} flowTransfers={flow.snapshot?.transfers ?? []} mode="all" />
                </div>

                <div className="desktop-inspector-wrap">
                  {inspectedTask ? (
                    <TaskInspector
                      key={inspectedTask.id}
                      task={inspectedTask}
                      lang={lang}
                      onClose={() => setInspectedId(null)}
                      onOpenSharing={() => setActiveView('sharing')}
                      onOpenSettings={() => openSettingsTab('general')}
                    />
                  ) : (
                    <DownloadsSummaryRail
                      lang={lang}
                      stats={stats}
                      speedHistory={speedHistory}
                      tasks={tasks}
                      flowSnapshot={flow.snapshot}
                      onToggleFlow={() => runFlow(flow.client.execute(flow.snapshot?.enabled ? 'flow_stop' : 'flow_start'))}
                      onOpenSharing={() => setActiveView('sharing')}
                      onOpenSettings={() => openSettingsTab('general')}
                      onFocusNewLink={() => document.getElementById('download-url')?.focus()}
                      onPauseAll={() => downloadManager.pauseAll()}
                      onResumeAll={() => downloadManager.resumeAll()}
                    />
                  )}
                </div>
              </div>
            </>
          )}

          {activeView === 'sharing' && <SharingView lang={lang} onSwitchTab={setActiveView} />}
          {activeView === 'clipboard' && <ClipboardView lang={lang} onDownload={(url) => add(url)} onSwitchTab={setActiveView} />}
          {activeView === 'history' && <HistoryView lang={lang} tasks={tasks} />}
          {activeView === 'browser' && <BrowserView lang={lang} />}
          {activeView === 'settings' && (
            <SettingsView
              lang={lang}
              requestedTab={settingsTabRequest}
              onToggleLang={() => setLang(ar ? 'en' : 'ar')}
            />
          )}
        </main>
      </div>

      <FlowDialogs lang={lang} />
      {shareTask && !flow.snapshot?.pairings.length && !flow.snapshot?.incoming.length && (
        <SendDownloadDialog
          key={shareTask.id}
          lang={lang}
          task={shareTask}
          onClose={() => setShareTask(null)}
          onOpenSharing={() => { setShareTask(null); setActiveView('sharing'); }}
        />
      )}

      {paletteOpen && (
        <CommandPalette
          open={paletteOpen}
          onClose={() => setPaletteOpen(false)}
          lang={lang}
          theme={theme}
          onNavigate={setActiveView}
          onPauseAll={() => downloadManager.pauseAll()}
          onResumeAll={() => downloadManager.resumeAll()}
          onToggleTheme={toggleTheme}
          onToggleLang={() => setLang(ar ? 'en' : 'ar')}
          onSetSpeedLimit={(limit) => void downloadManager.updateSettings({ globalSpeedLimitBytes: limit })}
          onFocusIntake={() => setTimeout(() => document.getElementById('download-url')?.focus(), 40)}
          onEnterMiniMode={() => void toggleMiniMode(true)}
        />
      )}

      {clipboardUrl && activeView !== 'downloads' && (
        <ClipboardToast
          url={clipboardUrl.text}
          lang={lang}
          onDownload={(url) => {
            setClipboardUrl(null);
            add(url);
          }}
          onDismiss={() => setClipboardUrl(null)}
        />
      )}

      {dragging && (
        <div className="url-drop-overlay">
          <ArrowDownToLine size={32} />
          <strong>{ar ? 'أفلت الروابط لمراجعتها وإضافتها' : 'Drop links to review and add them'}</strong>
        </div>
      )}
    </div>
  );
}

export default App;
