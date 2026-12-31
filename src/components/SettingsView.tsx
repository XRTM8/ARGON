import React, { useEffect, useRef, useState } from 'react';
import { Sliders, Cpu, Film, Shield } from 'lucide-react';
import { downloadManager } from '../core/downloadManager';
import { UpdatesPanel } from './UpdatesPanel';
import { SharingSettings } from './FlowPanels';
import { CookieModal } from './CookieModal';
import { GeneralSettingsTab } from './settings/GeneralSettingsTab';
import { EngineSettingsTab } from './settings/EngineSettingsTab';
import { MediaToolsSettingsBlock } from './settings/MediaToolsSettingsBlock';
import { isAndroidRuntime } from '../core/safeArea';
import type { AppSettings, MediaToolsStatus } from '../types/downloader';

export type SettingsTab = 'general' | 'engine' | 'media' | 'updates';

interface SettingsViewProps {
  lang: 'ar' | 'en';
  requestedTab?: { tab: SettingsTab; key: number } | null;
  onToggleLang?: () => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({ lang, requestedTab, onToggleLang }) => {
  const ar = lang === 'ar';
  const android = isAndroidRuntime();

  const resolveTab = (next: SettingsTab): SettingsTab => (android && next === 'media' ? 'engine' : next);

  const [s, setS] = useState<AppSettings>(() => downloadManager.getSettings());
  const [tab, setTab] = useState<SettingsTab>(() => resolveTab(requestedTab?.tab ?? 'general'));
  const [directoryDraft, setDirectoryDraft] = useState(s.defaultDirectory);
  const [directoryDirty, setDirectoryDirty] = useState(false);
  const [debridKeyDraft, setDebridKeyDraft] = useState(s.debridApiKey ?? '');
  const [mediaTools, setMediaTools] = useState<MediaToolsStatus | null>(null);
  const [toolBusy, setToolBusy] = useState<'ffmpeg' | 'yt-dlp' | null>(null);
  const [toolProgress, setToolProgress] = useState<{ downloaded: number; total?: number } | null>(null);
  const [toolMessage, setToolMessage] = useState<string | null>(null);
  const [showCookieModal, setShowCookieModal] = useState(false);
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
    if (requestedTab) setTab(resolveTab(requestedTab.tab));
  }, [requestedTab, android]);

  useEffect(() => {
    return downloadManager.subscribe(() => {
      const latest = downloadManager.getSettings();
      setS(latest);
      if (!directoryDirty) setDirectoryDraft(latest.defaultDirectory);
      if (!debridDirty) setDebridKeyDraft(latest.debridApiKey ?? '');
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
        if (disposed) fn();
        else unlisten = fn;
      })
    );
    return () => {
      disposed = true;
      unlisten?.();
    };
  }, [android]);

  const patch = (next: Partial<AppSettings>) => {
    setS((prev) => ({ ...prev, ...next }));
    return downloadManager.updateSettings(next);
  };

  const activeTab: SettingsTab = resolveTab(tab);

  return (
    <div className="settings-shell">
      <div className="view-header" style={{ marginBottom: 4 }}>
        <div className="view-header-title">
          <h1>{ar ? 'الإعدادات' : 'Settings'}</h1>
        </div>
      </div>

      <div className="settings-layout">
        <div className="settings-tabs" role="tablist" aria-label={ar ? 'أقسام الإعدادات' : 'Settings sections'}>
          <button type="button" role="tab" aria-selected={activeTab === 'general'} onClick={() => setTab('general')}>
            <Sliders size={14} />
            <span>{ar ? 'عام' : 'General'}</span>
          </button>
          <button type="button" role="tab" aria-selected={activeTab === 'engine'} onClick={() => setTab('engine')}>
            <Cpu size={14} />
            <span>{ar ? 'التحميل' : 'Downloads'}</span>
          </button>
          {!android && (
            <button type="button" role="tab" aria-selected={activeTab === 'media'} onClick={() => setTab('media')}>
              <Film size={14} />
              <span>{ar ? 'أدوات الوسائط' : 'Media Tools'}</span>
            </button>
          )}
          <button type="button" role="tab" aria-selected={activeTab === 'updates'} onClick={() => setTab('updates')}>
            <Shield size={14} />
            <span>{ar ? 'التحديثات' : 'Updates'}</span>
          </button>
        </div>

        <div className="settings-content">
          {activeTab === 'general' && (
            <div style={{ display: 'grid', gap: 16 }}>
              <GeneralSettingsTab
                lang={lang}
                android={android}
                s={s}
                directoryDraft={directoryDraft}
                onDirectoryDraftChange={(val) => {
                  setDirectoryDirty(true);
                  setDirectoryDraft(val);
                }}
                onDirectorySaved={() => setDirectoryDirty(false)}
                patch={patch}
                onToggleLang={onToggleLang}
              />
              <SharingSettings lang={lang} />
            </div>
          )}

          {activeTab === 'engine' && (
            <EngineSettingsTab
              lang={lang}
              android={android}
              s={s}
              debridKeyDraft={debridKeyDraft}
              onDebridKeyChange={(val) => {
                setDebridDirty(true);
                setDebridKeyDraft(val);
                patchDebounced('debridApiKey', { debridApiKey: val.trim() });
              }}
              patch={patch}
              patchDebounced={patchDebounced}
            />
          )}

          {!android && activeTab === 'media' && (
            <section className="settings-card">
              <MediaToolsSettingsBlock
                lang={lang}
                mediaTools={mediaTools}
                toolBusy={toolBusy}
                toolProgress={toolProgress}
                toolMessage={toolMessage}
                onSetMediaTools={setMediaTools}
                onSetToolBusy={setToolBusy}
                onSetToolProgress={setToolProgress}
                onSetToolMessage={setToolMessage}
                onOpenCookieModal={() => setShowCookieModal(true)}
              />
            </section>
          )}

          {activeTab === 'updates' && <UpdatesPanel lang={lang} />}
        </div>
      </div>

      <CookieModal open={showCookieModal} lang={lang} onClose={() => setShowCookieModal(false)} />
    </div>
  );
};

export default SettingsView;
