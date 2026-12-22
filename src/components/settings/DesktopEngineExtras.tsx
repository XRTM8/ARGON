import { useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { downloadManager } from '../../core/downloadManager';
import type { AppSettings } from '../../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  s: AppSettings;
  patch: (next: Partial<AppSettings>) => Promise<unknown>;
  patchDebounced: (key: string, next: Partial<AppSettings>, delay?: number) => void;
}

export function DesktopEngineExtras({ lang, s, patch, patchDebounced }: Props) {
  const ar = lang === 'ar';
  const [bridgeRepairMsg, setBridgeRepairMsg] = useState<string | null>(null);
  const autoShutdown = s.autoShutdownOnComplete ?? false;
  const completionAction = s.completionAction ?? 'shutdown';

  return (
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
            <strong>{ar ? 'أداة الفحص' : 'Scanner'}</strong>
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
        {(
          [
            ['programs', ar ? 'البرامج' : 'Programs'],
            ['media', ar ? 'الوسائط' : 'Media'],
            ['archives', ar ? 'الأرشيفات' : 'Archives'],
            ['documents', ar ? 'المستندات' : 'Documents'],
            ['torrents', ar ? 'التورنت' : 'Torrents']
          ] as const
        ).map(([cat, label]) => (
          <div key={cat} style={{ display: 'grid', gap: 4 }}>
            <label style={{ fontSize: 11, opacity: 0.75 }}>{label}</label>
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
  );
}
