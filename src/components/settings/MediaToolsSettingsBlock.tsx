import { Film, Download, RefreshCw, Key, ExternalLink } from 'lucide-react';
import { downloadManager } from '../../core/downloadManager';
import type { MediaToolsStatus } from '../../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  mediaTools: MediaToolsStatus | null;
  toolBusy: 'ffmpeg' | 'yt-dlp' | null;
  toolProgress: { downloaded: number; total?: number } | null;
  toolMessage: string | null;
  onSetMediaTools: (status: MediaToolsStatus) => void;
  onSetToolBusy: (busy: 'ffmpeg' | 'yt-dlp' | null) => void;
  onSetToolProgress: (progress: { downloaded: number; total?: number } | null) => void;
  onSetToolMessage: (msg: string | null) => void;
  onOpenCookieModal: () => void;
}

export function MediaToolsSettingsBlock({
  lang,
  mediaTools,
  toolBusy,
  toolProgress,
  toolMessage,
  onSetMediaTools,
  onSetToolBusy,
  onSetToolProgress,
  onSetToolMessage,
  onOpenCookieModal
}: Props) {
  const ar = lang === 'ar';

  return (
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
              onSetToolBusy('ffmpeg');
              onSetToolMessage(null);
              onSetToolProgress(null);
              try {
                const status = await downloadManager.installFfmpegTool();
                onSetMediaTools(status);
                onSetToolMessage(ar ? 'تم تنزيل وتفعيل FFmpeg بنجاح بعد التحقق من SHA-256.' : 'FFmpeg verified and installed.');
              } catch (err) {
                onSetToolMessage(String(err));
              } finally {
                onSetToolBusy(null);
                onSetToolProgress(null);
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
              onSetToolBusy('yt-dlp');
              onSetToolMessage(null);
              onSetToolProgress(null);
              try {
                const status = await downloadManager.updateYtdlpTool();
                onSetMediaTools(status);
                onSetToolMessage(ar ? 'تم تحديث yt-dlp والتحقق من SHA-256.' : 'yt-dlp updated and verified.');
              } catch (err) {
                onSetToolMessage(String(err));
              } finally {
                onSetToolBusy(null);
                onSetToolProgress(null);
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
          <button type="button" className="action-button primary" onClick={onOpenCookieModal}>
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
  );
}
