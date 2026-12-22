import type { AppSettings, MediaToolsStatus } from '../../types/downloader';
import { MediaToolsSettingsBlock } from './MediaToolsSettingsBlock';
import { DesktopEngineExtras } from './DesktopEngineExtras';

interface Props {
  lang: 'ar' | 'en';
  android: boolean;
  s: AppSettings;
  debridKeyDraft: string;
  onDebridKeyChange: (val: string) => void;
  mediaTools: MediaToolsStatus | null;
  toolBusy: 'ffmpeg' | 'yt-dlp' | null;
  toolProgress: { downloaded: number; total?: number } | null;
  toolMessage: string | null;
  onSetMediaTools: (status: MediaToolsStatus) => void;
  onSetToolBusy: (busy: 'ffmpeg' | 'yt-dlp' | null) => void;
  onSetToolProgress: (progress: { downloaded: number; total?: number } | null) => void;
  onSetToolMessage: (msg: string | null) => void;
  onOpenCookieModal: () => void;
  patch: (next: Partial<AppSettings>) => Promise<unknown>;
  patchDebounced: (key: string, next: Partial<AppSettings>, delay?: number) => void;
}

export function EngineSettingsTab({
  lang,
  android,
  s,
  debridKeyDraft,
  onDebridKeyChange,
  mediaTools,
  toolBusy,
  toolProgress,
  toolMessage,
  onSetMediaTools,
  onSetToolBusy,
  onSetToolProgress,
  onSetToolMessage,
  onOpenCookieModal,
  patch,
  patchDebounced
}: Props) {
  const ar = lang === 'ar';
  const maxConcurrent = s.maxConcurrentDownloads;
  const maxPerHost = s.maxConnectionsPerHost ?? 4;
  const defaultSegments = s.defaultSegmentCount ?? 8;
  const speedLimit = s.globalSpeedLimitBytes;
  const workStealing = s.dynamicWorkStealing ?? true;
  const autoVerify = s.autoVerifyIntegrity ?? false;
  const autoRetry = s.autoRetryEnabled ?? true;
  const clipboardMonitor = s.clipboardMonitorEnabled ?? false;
  const nightScheduler = s.nightSchedulerEnabled ?? false;
  const nightStart = s.nightSchedulerStartHour ?? 2;
  const nightEnd = s.nightSchedulerEndHour ?? 8;
  const debridEnabled = s.debridEnabled ?? false;

  return (
    <div style={{ display: 'grid', gap: 16 }}>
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
            <strong>{ar ? 'إعادة تقسيم الأجزاء تلقائياً' : 'Dynamic Segment Splitting'}</strong>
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
      </section>

      {!android && (
        <section className="settings-card">
          <MediaToolsSettingsBlock
            lang={lang}
            mediaTools={mediaTools}
            toolBusy={toolBusy}
            toolProgress={toolProgress}
            toolMessage={toolMessage}
            onSetMediaTools={onSetMediaTools}
            onSetToolBusy={onSetToolBusy}
            onSetToolProgress={onSetToolProgress}
            onSetToolMessage={onSetToolMessage}
            onOpenCookieModal={onOpenCookieModal}
          />
        </section>
      )}

      <details className="settings-advanced">
        <summary>{ar ? 'إعدادات متقدمة' : 'Advanced Settings'}</summary>
        <div className="settings-advanced-body">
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
              <strong>{ar ? 'مراقبة الحافظة عند التركيز' : 'Clipboard Link Detection'}</strong>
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

          <div className="settings-row">
            <div className="settings-label">
              <strong>{ar ? 'تكامل Real-Debrid للتورنت والروابط المقيدة' : 'Real-Debrid Cloud Unrestriction'}</strong>
              <span>
                {android
                  ? ar
                    ? 'فك روابط التورنت (Magnet / .torrent) ومواقع الاستضافة عبر Real-Debrid'
                    : 'Resolve Magnet/.torrent files and locked filehosts via Real-Debrid'
                  : ar
                    ? 'تسريع التورنت (Magnet / .torrent) ومواقع الاستضافة عبر Real-Debrid بدلاً من P2P المحلي'
                    : 'Unrestrict Magnet/.torrent files and locked filehosts via Real-Debrid instead of local P2P'}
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
                onChange={(e) => onDebridKeyChange(e.target.value)}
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

          {!android && <DesktopEngineExtras lang={lang} s={s} patch={patch} patchDebounced={patchDebounced} />}
        </div>
      </details>
    </div>
  );
}
