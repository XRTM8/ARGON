import { useState } from 'react';
import { FolderOpen, Bell, Volume2 } from 'lucide-react';
import type { AppSettings } from '../../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  android: boolean;
  s: AppSettings;
  directoryDraft: string;
  onDirectoryDraftChange: (val: string) => void;
  onDirectorySaved: () => void;
  patch: (next: Partial<AppSettings>) => Promise<unknown>;
  onToggleLang?: () => void;
}

export function GeneralSettingsTab({
  lang,
  android,
  s,
  directoryDraft,
  onDirectoryDraftChange,
  onDirectorySaved,
  patch,
  onToggleLang
}: Props) {
  const ar = lang === 'ar';
  const [directoryMessage, setDirectoryMessage] = useState<string | null>(null);
  const notifications = s.enableNotifications;
  const sound = s.enableSound ?? true;
  const soundVolume = s.soundVolume ?? 0.5;
  const theme = s.theme ?? 'dark';
  const minimizeToTray = s.minimizeToTray ?? true;
  const startWithWindows = s.startWithWindows ?? false;

  return (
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
                onChange={(e) => onDirectoryDraftChange(e.target.value)}
                className="argon-input"
                style={{ flex: 1, minWidth: 200, fontFamily: 'var(--font-mono)' }}
              />
              <button
                className="action-button primary"
                onClick={async () => {
                  try {
                    await patch({ defaultDirectory: directoryDraft });
                    onDirectorySaved();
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
            <span>{ar ? 'داكن أو فاتح' : 'Dark or light interface'}</span>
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

        {onToggleLang && (
          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'اللغة' : 'Language'}</strong>
              <span>{ar ? 'لغة الواجهة والاتجاه (RTL / LTR)' : 'Interface language and direction'}</span>
            </div>
            <div className="intake-mode-tabs">
              <button type="button" aria-pressed={ar} onClick={() => { if (!ar) onToggleLang(); }}>
                العربية
              </button>
              <button type="button" aria-pressed={!ar} onClick={() => { if (ar) onToggleLang(); }}>
                English
              </button>
            </div>
          </div>
        )}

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
            <span>{ar ? 'أصوات تنبيه عند البدء والانتهاء' : 'Audio cues on start and finish'}</span>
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
            <div className="settings-label">
              <strong>{ar ? 'مستوى الصوت' : 'Sound Volume'}</strong>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, width: 'min(260px, 100%)' }}>
              <input
                type="range"
                min="0"
                max="1"
                step="0.05"
                value={soundVolume}
                onChange={(e) => void patch({ soundVolume: parseFloat(e.target.value) })}
                aria-label={ar ? 'مستوى الصوت' : 'Sound volume'}
                style={{ flex: 1, accentColor: 'var(--argon-accent)' }}
              />
              <span dir="ltr" style={{ fontSize: 12.5, color: 'var(--argon-muted)', fontFamily: 'var(--font-mono)', minWidth: 38, textAlign: 'end' }}>
                {Math.round(soundVolume * 100)}%
              </span>
            </div>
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
                  void patch({ startWithWindows: !startWithWindows }).catch((err) => {
                    setDirectoryMessage(String(err));
                  });
                }}
              >
                <span className="argon-switch-thumb" />
              </button>
            </div>
          </>
        )}
      </section>
    </>
  );
}
