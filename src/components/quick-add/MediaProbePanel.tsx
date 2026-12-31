import { Film, Music, Image as ImageIcon } from 'lucide-react';
import { formatBytes } from '../../core/segmentation';
import type { MediaFormatInfo, MediaMetadataInfo } from '../../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  mediaMeta: MediaMetadataInfo;
  videoFormats: MediaFormatInfo[];
  audioFormats: MediaFormatInfo[];
  imageFormats: MediaFormatInfo[];
  bestVideoId: string;
  bestAudioId: string;
  mediaTab: 'video' | 'audio' | 'image';
  selectedFormatId: string;
  onSelectTab: (tab: 'video' | 'audio' | 'image') => void;
  onSelectFormat: (id: string) => void;
}

export function MediaProbePanel({
  lang,
  mediaMeta,
  videoFormats,
  audioFormats,
  imageFormats,
  bestVideoId,
  bestAudioId,
  mediaTab,
  selectedFormatId,
  onSelectTab,
  onSelectFormat
}: Props) {
  const ar = lang === 'ar';
  const activeList =
    mediaTab === 'video'
      ? (videoFormats.length ? videoFormats : (audioFormats.length ? audioFormats : imageFormats))
      : mediaTab === 'audio'
        ? (audioFormats.length ? audioFormats : (videoFormats.length ? videoFormats : imageFormats))
        : (imageFormats.length ? imageFormats : (videoFormats.length ? videoFormats : audioFormats));

  const safeThumbnail = (() => {
    if (!mediaMeta.thumbnail) return '';
    try {
      const parsed = new URL(mediaMeta.thumbnail);
      return parsed.protocol === 'https:' || parsed.protocol === 'http:' ? parsed.toString() : '';
    } catch {
      return '';
    }
  })();

  return (
    <div className="media-probe-box">
      <div className="media-probe-head">
        {safeThumbnail && (
          <img
            src={safeThumbnail}
            alt=""
            className="media-probe-thumb"
            loading="lazy"
            referrerPolicy="no-referrer"
          />
        )}
        <div style={{ minWidth: 0, flex: 1 }}>
          <strong dir="auto">{mediaMeta.title}</strong>
          {mediaMeta.uploader && (
            <span style={{ display: 'block', fontSize: 11, color: 'var(--argon-muted)' }} dir="auto">
              {mediaMeta.uploader}
            </span>
          )}
        </div>
        {mediaMeta.hasFfmpeg && <span className="queue-pill">FFmpeg</span>}
      </div>

      {[videoFormats.length > 0, audioFormats.length > 0, imageFormats.length > 0].filter(Boolean).length > 1 && (
        <div className="media-category-tabs" role="tablist">
          {videoFormats.length > 0 && (
            <button
              type="button"
              role="tab"
              aria-selected={mediaTab === 'video'}
              className={`media-tab-btn ${mediaTab === 'video' ? 'is-active' : ''}`}
              onClick={() => {
                onSelectTab('video');
                if (bestVideoId && !videoFormats.some((f) => f.id === selectedFormatId)) {
                  onSelectFormat(bestVideoId);
                }
              }}
            >
              <Film size={13} />
              <span>{ar ? 'فيديو' : 'Video'}</span>
              <bdi dir="ltr" className="media-tab-count tabular-nums">{videoFormats.length}</bdi>
            </button>
          )}
          {audioFormats.length > 0 && (
            <button
              type="button"
              role="tab"
              aria-selected={mediaTab === 'audio'}
              className={`media-tab-btn ${mediaTab === 'audio' ? 'is-active' : ''}`}
              onClick={() => {
                onSelectTab('audio');
                if (bestAudioId && !audioFormats.some((f) => f.id === selectedFormatId)) {
                  onSelectFormat(bestAudioId);
                }
              }}
            >
              <Music size={13} />
              <span>{ar ? 'صوت' : 'Audio'}</span>
              <bdi dir="ltr" className="media-tab-count tabular-nums">{audioFormats.length}</bdi>
            </button>
          )}
          {imageFormats.length > 0 && (
            <button
              type="button"
              role="tab"
              aria-selected={mediaTab === 'image'}
              className={`media-tab-btn ${mediaTab === 'image' ? 'is-active' : ''}`}
              onClick={() => {
                onSelectTab('image');
                if (!imageFormats.some((f) => f.id === selectedFormatId)) {
                  onSelectFormat(imageFormats[0]?.id || '');
                }
              }}
            >
              <ImageIcon size={13} />
              <span>{ar ? 'صور' : 'Images'}</span>
              <bdi dir="ltr" className="media-tab-count tabular-nums">{imageFormats.length}</bdi>
            </button>
          )}
        </div>
      )}

      <div className="media-format-grid">
        {activeList.slice(0, 16).map((fmt) => {
          const isBest = (mediaTab === 'video' && fmt.id === bestVideoId) || (mediaTab === 'audio' && fmt.id === bestAudioId);
          const isSelected = selectedFormatId === fmt.id;
          const resText = fmt.hasVideo
            ? fmt.resolution
            : fmt.hasAudio
              ? (fmt.resolution !== 'Audio' ? fmt.resolution : fmt.ext.toUpperCase())
              : (fmt.label || (ar ? 'صورة' : 'Image'));

          return (
            <button
              key={fmt.id}
              type="button"
              className={`format-card-pill ${isSelected ? 'is-active' : ''}`}
              onClick={() => onSelectFormat(fmt.id)}
            >
              <div className="format-card-left">
                <bdi dir="ltr" className="format-res-badge">{resText}</bdi>
                <bdi dir="ltr" className="format-ext-badge">{fmt.ext.toUpperCase()}</bdi>
                {isBest && (
                  <span className="format-best-badge">
                    <span>{ar ? 'الأفضل' : 'Best'}</span>
                  </span>
                )}
                {fmt.hasVideo && !fmt.hasAudio && !mediaMeta.hasFfmpeg && (
                  <span className="format-video-only-badge">
                    {ar ? 'فيديو فقط' : 'video only'}
                  </span>
                )}
              </div>
              <div className="format-card-right">
                {fmt.filesize ? (
                  <bdi dir="ltr" className="format-filesize tabular-nums">{formatBytes(fmt.filesize, 1)}</bdi>
                ) : null}
              </div>
            </button>
          );
        })}
      </div>
    </div>
  );
}
