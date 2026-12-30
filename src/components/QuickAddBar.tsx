import { memo, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import {
  ArrowDownToLine,
  Clipboard,
  SlidersHorizontal,
  Loader2,
  Film,
  CheckCircle2,
  AlertCircle,
  Magnet,
  Cpu,
  X
} from 'lucide-react';
import { HuggingFaceModal } from './HuggingFaceModal';
import { MediaProbePanel } from './quick-add/MediaProbePanel';
import { LinkGrabberPanel } from './quick-add/LinkGrabberPanel';
import { QuickAddOptions } from './quick-add/QuickAddOptions';
import { PLATFORM_NAMES } from './quick-add/platformNames';
import { downloadManager } from '../core/downloadManager';
import { expandWildcardPattern, extractAllLinks, extractSharedUrl, parseDownloadInput } from '../core/downloadInput';
import { readClipboardText } from '../core/clipboard';
import { detectPlatform, listMediaFormats } from '../core/mediaResolver';
import { isMagnetUri, parseTorrentFile, type TorrentMetadata } from '../core/torrent';
import { formatBytes } from '../core/segmentation';
import { isAndroidRuntime } from '../core/safeArea';
import type { MediaFormatInfo, MediaMetadata, MediaMetadataInfo, QueueId } from '../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  onAdd: (
    url: string,
    filename?: string,
    segments?: number,
    expectedSha256?: string,
    mediaInfo?: MediaMetadata,
    queueId?: QueueId,
    mirrors?: string[],
    torrentMeta?: TorrentMetadata
  ) => void;
  detectedClipboardUrl?: string | null;
  intakeKey?: number;
  onClearClipboardUrl?: () => void;
}

export const QuickAddBar = memo(function QuickAddBar({ lang, onAdd, detectedClipboardUrl, intakeKey, onClearClipboardUrl }: Props) {
  const ar = lang === 'ar';
  const [value, setValue] = useState('');
  const [advanced, setAdvanced] = useState(false);
  const [filename, setFilename] = useState('');
  const [expectedHash, setExpectedHash] = useState('');
  const [mirrorsText, setMirrorsText] = useState('');
  const [queueId, setQueueId] = useState<QueueId>('main');
  const [segments, setSegments] = useState(() => downloadManager.getSettings().defaultSegmentCount || 8);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [probingMedia, setProbingMedia] = useState(false);
  const [mediaMeta, setMediaMeta] = useState<MediaMetadataInfo | null>(null);
  const [selectedFormatId, setSelectedFormatId] = useState<string>('');
  const [mediaTab, setMediaTab] = useState<'video' | 'audio' | 'image'>('video');
  const [torrentMeta, setTorrentMeta] = useState<TorrentMetadata | null>(null);
  const [showHfModal, setShowHfModal] = useState(false);
  const [isDragOver, setIsDragOver] = useState(false);
  const input = useRef<HTMLTextAreaElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const inspectSeqRef = useRef(0);
  const noticeTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const showNotice = (msg: string, ms = 3500) => {
    setNotice(msg);
    if (noticeTimerRef.current) clearTimeout(noticeTimerRef.current);
    noticeTimerRef.current = setTimeout(() => {
      noticeTimerRef.current = null;
      setNotice((curr) => (curr === msg ? '' : curr));
    }, ms);
  };

  useEffect(() => () => {
    if (noticeTimerRef.current) clearTimeout(noticeTimerRef.current);
  }, []);

  const { videoFormats, audioFormats, imageFormats, bestVideoId, bestAudioId } = useMemo(() => {
    if (!mediaMeta || !mediaMeta.formats.length) {
      return { videoFormats: [] as MediaFormatInfo[], audioFormats: [] as MediaFormatInfo[], imageFormats: [] as MediaFormatInfo[], bestVideoId: '', bestAudioId: '' };
    }
    const videos = mediaMeta.formats.filter((f) => f.hasVideo);
    const audios = mediaMeta.formats.filter((f) => !f.hasVideo && f.hasAudio);
    const images = mediaMeta.formats.filter((f) => !f.hasVideo && !f.hasAudio);
    const rankVideo = (f: MediaFormatInfo) => {
      const hMatch = f.resolution.match(/(\d+)p?/i);
      const height = hMatch ? parseInt(hMatch[1], 10) : 0;
      return height * 100 + (f.hasAudio ? 500 : 0) + (f.ext === 'mp4' ? 50 : 0) + (f.fps && f.fps >= 60 ? 10 : 0) + (f.filesize ? Math.min(f.filesize / (1024 * 1024), 200) : 0);
    };
    const rankAudio = (f: MediaFormatInfo) => {
      const bMatch = `${f.resolution} ${f.label}`.match(/(\d+)\s*kbps/i);
      const kbps = bMatch ? parseInt(bMatch[1], 10) : 0;
      return kbps * 100 + (f.ext === 'm4a' || f.ext === 'mp3' ? 50 : 0) + (f.filesize ? Math.min(f.filesize / 1024, 500) : 0);
    };
    const bestV = videos.reduce((best, cur) => (!best || rankVideo(cur) > rankVideo(best) ? cur : best), null as MediaFormatInfo | null)?.id || '';
    const bestA = audios.reduce((best, cur) => (!best || rankAudio(cur) > rankAudio(best) ? cur : best), null as MediaFormatInfo | null)?.id || '';
    return { videoFormats: videos, audioFormats: audios, imageFormats: images, bestVideoId: bestV, bestAudioId: bestA };
  }, [mediaMeta]);

  const handleTorrentFile = async (file: File) => {
    setError('');
    try {
      const meta = await parseTorrentFile(new Uint8Array(await file.arrayBuffer()));
      setValue(`magnet:?xt=urn:btih:${meta.infoHash}&dn=${encodeURIComponent(meta.name)}`);
      setFilename(meta.name);
      setTorrentMeta(meta);
      showNotice(ar ? `تم استيراد ملف تورنت: ${meta.name} (${formatBytes(meta.totalLength)})` : `Loaded .torrent: ${meta.name} (${formatBytes(meta.totalLength)})`, 4500);
    } catch (err) {
      setError(ar ? `ملف تورنت غير صالح: ${String(err)}` : `Invalid .torrent file: ${String(err)}`);
    }
  };

  const trimmed = value.trim();
  const isMultiline = value.includes('\n');
  const looksLikeWildcard = !isMultiline && /\[(\d+(?:\.\.|-)\d+|[a-zA-Z](?:\.\.|-)[a-zA-Z])\]/.test(trimmed);
  const wildcard = looksLikeWildcard ? expandWildcardPattern(trimmed) : null;
  const parsed = parseDownloadInput(value);
  const singleUrl = !isMultiline && !looksLikeWildcard && parsed.urls.length === 1 ? parsed.urls[0] : '';
  const isMagnet = !!singleUrl && isMagnetUri(singleUrl);
  const platform = singleUrl && !isMagnet ? detectPlatform(singleUrl) : 'other';
  let streamManifest = false;
  if (singleUrl && !isMagnet) {
    try { streamManifest = /\.(?:m3u8|mpd)$/i.test(new URL(singleUrl).pathname); } catch { streamManifest = false; }
  }
  const isMediaPlatform = !isMagnet && (streamManifest || !['direct', 'other'].includes(platform));

  useEffect(() => {
    if (detectedClipboardUrl) {
      setValue(detectedClipboardUrl);
      setError(''); setMediaMeta(null); setSelectedFormatId(''); setTorrentMeta(null);
      input.current?.focus();
    }
  }, [detectedClipboardUrl, intakeKey]);

  useEffect(() => {
    const focus = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'n') {
        event.preventDefault();
        input.current?.focus();
      }
    };
    window.addEventListener('keydown', focus);
    return () => window.removeEventListener('keydown', focus);
  }, []);

  useEffect(() => {
    if (!singleUrl || !isMediaPlatform) {
      inspectSeqRef.current += 1;
      setProbingMedia(false); setMediaMeta(null); setSelectedFormatId('');
      return;
    }
    const timer = setTimeout(() => void inspectMedia(), 200);
    return () => clearTimeout(timer);
  }, [singleUrl, isMediaPlatform]);

  const inspectMedia = async () => {
    if (!singleUrl) return;
    const seq = ++inspectSeqRef.current;
    setProbingMedia(true); setError('');
    try {
      const info = await listMediaFormats(singleUrl);
      if (seq !== inspectSeqRef.current) return;
      setMediaMeta(info);
      const hasV = info.formats.some((f) => f.hasVideo);
      const hasA = info.formats.some((f) => !f.hasVideo && f.hasAudio);
      if (hasV) {
        setMediaTab('video');
        setSelectedFormatId((info.formats.find((f) => f.hasVideo && f.hasAudio) || info.formats.find((f) => f.hasVideo))?.id || info.formats[0]?.id || '');
      } else if (hasA) {
        setMediaTab('audio');
        setSelectedFormatId(info.formats.find((f) => !f.hasVideo && f.hasAudio)?.id || info.formats[0]?.id || '');
      } else {
        setMediaTab('image');
        setSelectedFormatId(info.formats[0]?.id || '');
      }
    } catch (err) {
      if (seq === inspectSeqRef.current) { setError(String(err)); setMediaMeta(null); }
    } finally {
      if (seq === inspectSeqRef.current) setProbingMedia(false);
    }
  };

  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (looksLikeWildcard) {
      if (!wildcard || wildcard.error || !wildcard.urls.length) {
        setError(wildcard?.error === 'range_too_large'
          ? (ar ? 'الحد الأقصى للنمط المتسلسل 100 رابط.' : 'Pattern range is limited to 100 links.')
          : (ar ? 'نمط غير صالح. مثال: https://example.com/part_[01..10].zip' : 'Invalid pattern. Example: https://example.com/part_[01..10].zip'));
        return;
      }
      wildcard.urls.forEach((url) => onAdd(url, undefined, segments, undefined, undefined, queueId));
      setNotice(ar ? `تمت إضافة ${wildcard.urls.length} روابط.` : `Added ${wildcard.urls.length} links.`);
      setValue(''); setError(''); onClearClipboardUrl?.();
      return;
    }

    const candidateList = !isMultiline && !parsed.urls.length && trimmed ? parseDownloadInput(extractSharedUrl(trimmed)) : parsed;
    if (candidateList.invalid.length || !candidateList.urls.length) {
      setError(ar ? 'أدخل رابط HTTP أو HTTPS أو Magnet صحيح.' : 'Enter a valid HTTP, HTTPS, or Magnet URL.');
      return;
    }
    if (candidateList.urls.length > 100) {
      setError(ar ? 'الحد الأقصى 100 رابط في الدفعة.' : 'Maximum 100 links at once.');
      return;
    }

    const chosenFormat = mediaMeta?.formats.find((f) => f.id === selectedFormatId);
    const mediaInfo: MediaMetadata | undefined = chosenFormat
      ? {
          title: mediaMeta?.title, author: mediaMeta?.uploader, thumbnail: mediaMeta?.thumbnail, duration: mediaMeta?.duration,
          platform: platform === 'direct' || platform === 'other' ? undefined : platform, quality: chosenFormat.resolution,
          isAudioOnly: !chosenFormat.hasVideo && chosenFormat.hasAudio,
          selectedFormatId: chosenFormat.hasVideo && !chosenFormat.hasAudio && mediaMeta?.hasFfmpeg ? `${chosenFormat.id}+bestaudio/best` : chosenFormat.id,
          useYtdlpMux: streamManifest || !!(chosenFormat.hasVideo && !chosenFormat.hasAudio && mediaMeta?.hasFfmpeg)
        }
      : (isMediaPlatform && platform !== 'direct' && platform !== 'other' ? { platform } : undefined);

    const mirrors = candidateList.urls.length === 1 && mirrorsText.trim()
      ? mirrorsText.split(/\r?\n/).map((u) => u.trim()).filter((u) => /^https?:\/\/.+/i.test(u))
      : undefined;

    for (const url of candidateList.urls) {
      onAdd(
        url,
        candidateList.urls.length === 1 ? filename.trim() || undefined : undefined,
        segments,
        candidateList.urls.length === 1 ? expectedHash.trim() || undefined : undefined,
        candidateList.urls.length === 1 ? mediaInfo : undefined,
        queueId,
        mirrors?.length ? mirrors : undefined,
        candidateList.urls.length === 1 ? torrentMeta || undefined : undefined
      );
    }

    const msg = ar ? `تمت الإضافة (${candidateList.urls.length}).` : `Added (${candidateList.urls.length}).`;
    showNotice(msg, 3500);
    setValue(''); setFilename(''); setExpectedHash(''); setMirrorsText('');
    setMediaMeta(null); setSelectedFormatId(''); setTorrentMeta(null); setError('');
    onClearClipboardUrl?.(); input.current?.focus();
  };

  const countToSubmit = looksLikeWildcard ? wildcard?.urls.length || 0 : parsed.urls.length;
  const embeddedLinks = useMemo(
    () => (trimmed && !looksLikeWildcard && parsed.urls.length <= 1 ? extractAllLinks(trimmed) : []),
    [trimmed, looksLikeWildcard, parsed.urls.length]
  );
  const grabberUrls = looksLikeWildcard
    ? (wildcard && !wildcard.error ? wildcard.urls : [])
    : parsed.urls.length > 1
      ? parsed.urls.slice(0, 100)
      : embeddedLinks.length > 1
        ? embeddedLinks
        : [];

  const queueGrabbed = (selectedUrls: string[]) => {
    selectedUrls.forEach((url) => onAdd(url, undefined, segments, undefined, undefined, queueId));
    const msg = ar ? `تمت إضافة ${selectedUrls.length} روابط.` : `Added ${selectedUrls.length} links.`;
    showNotice(msg, 3500);
    setValue(''); setError(''); onClearClipboardUrl?.();
    input.current?.focus();
  };

  return (
    <section
      className={`quick-add ${isDragOver ? 'drag-active' : ''}`}
      aria-label={ar ? 'إضافة تنزيل' : 'Add download'}
      onDragOver={(e) => { e.preventDefault(); e.stopPropagation(); setIsDragOver(true); }}
      onDragEnter={(e) => { e.preventDefault(); e.stopPropagation(); setIsDragOver(true); }}
      onDragLeave={(e) => {
        e.preventDefault();
        e.stopPropagation();
        if (!e.currentTarget.contains(e.relatedTarget as Node | null)) {
          setIsDragOver(false);
        }
      }}
      onDrop={async (e) => {
        e.preventDefault(); e.stopPropagation(); setIsDragOver(false);
        const file = e.dataTransfer.files?.[0];
        if (file && (file.name.toLowerCase().endsWith('.torrent') || file.type === 'application/x-bittorrent')) {
          await handleTorrentFile(file);
          return;
        }
        const text = (e.dataTransfer.getData('text/uri-list') || e.dataTransfer.getData('text/plain') || '').trim();
        if (text) { setValue(text); setError(''); setNotice(''); }
      }}
    >
      <input
        ref={fileInputRef}
        type="file"
        accept=".torrent,application/x-bittorrent"
        style={{ display: 'none' }}
        onChange={async (e) => {
          const file = e.target.files?.[0];
          if (file) { await handleTorrentFile(file); e.target.value = ''; }
        }}
      />
      <form onSubmit={submit}>
        <div className="quick-add-row">
          <div className="url-field">
            <textarea
              ref={input}
              id="download-url"
              dir={value ? 'ltr' : (ar ? 'rtl' : 'ltr')}
              rows={isMultiline ? 3 : 1}
              value={value}
              spellCheck={false}
              autoCapitalize="off"
              autoComplete="off"
              placeholder={ar ? 'أدخل رابط التحميل أو أسقط ملفاً' : 'Enter URL or drop a file'}
              aria-invalid={!!error}
              onChange={(event) => {
                setValue(event.target.value);
                setError(''); setNotice(''); setMediaMeta(null); setTorrentMeta(null);
              }}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && (!isMultiline || event.ctrlKey || event.metaKey)) {
                  event.preventDefault(); submit(event);
                }
              }}
            />
            <button
              type="button"
              className="icon-button"
              aria-label={ar ? 'لصق' : 'Paste'}
              title={ar ? 'لصق' : 'Paste'}
              onClick={async () => {
                try {
                  const text = await readClipboardText();
                  setValue(text.includes('\n') ? text.trim() : extractSharedUrl(text));
                  setError(''); setNotice(''); setMediaMeta(null); setTorrentMeta(null);
                  input.current?.focus();
                } catch {
                  input.current?.focus();
                  setError(ar ? 'تعذّرت قراءة الحافظة تلقائياً. اضغط مطولاً داخل الحقل ثم اختر "لصق".' : 'Clipboard unavailable. Long-press the input field and select Paste.');
                }
              }}
            >
              <Clipboard size={15} />
            </button>
          </div>
          <button type="submit" className="action-button primary" disabled={!trimmed}>
            <ArrowDownToLine size={16} />
            <span>
              {ar ? (countToSubmit > 1 ? `تنزيل (${countToSubmit})` : 'تنزيل') : (countToSubmit > 1 ? `Download (${countToSubmit})` : 'Download')}
            </span>
          </button>
        </div>

        <div className="quick-add-foot">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
            <button type="button" className="text-button" aria-expanded={advanced} aria-controls="download-options" onClick={() => setAdvanced(!advanced)}>
              <SlidersHorizontal size={13} /><span>{ar ? 'خيارات' : 'Options'}</span>
            </button>
            <button type="button" className="text-button" title={isAndroidRuntime() ? (ar ? 'استيراد ملف .torrent (يُنزّل سحابياً عبر Real-Debrid)' : 'Import a .torrent file (resolved via Real-Debrid)') : (ar ? 'استيراد ملف .torrent (P2P محلي أو Real-Debrid)' : 'Import a .torrent file (Local P2P or Real-Debrid)')} onClick={() => fileInputRef.current?.click()}>
              <Magnet size={13} /><span>{ar ? 'تورنت' : 'Torrent'}</span>
            </button>
            {!isAndroidRuntime() && advanced && (
              <button type="button" className="text-button" onClick={() => setShowHfModal(true)} title={ar ? 'تنزيل نموذج من Hugging Face' : 'Download model from Hugging Face'}>
                <Cpu size={13} /><span>Hugging Face</span>
              </button>
            )}
            {isMediaPlatform && (
              <button type="button" className="media-pill-btn" disabled={probingMedia} onClick={() => void inspectMedia()}>
                {probingMedia ? <Loader2 size={13} className="animate-spin" /> : <Film size={13} />}
                <span>{probingMedia ? (ar ? `جاري فحص ${PLATFORM_NAMES[platform] || 'الفيديو'}…` : `Inspecting ${PLATFORM_NAMES[platform] || 'media'}…`) : (ar ? `${PLATFORM_NAMES[platform] || 'وسائط'} · اختيار الجودة` : `${PLATFORM_NAMES[platform] || 'Media'} · Quality`)}</span>
              </button>
            )}
            {torrentMeta && (
              <div className="media-pill-btn is-torrent" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.35rem' }} title={torrentMeta.infoHash}>
                <Magnet size={13} />
                <span dir="auto">{torrentMeta.name} · {formatBytes(torrentMeta.totalLength)}{torrentMeta.files.length > 1 ? ` (${torrentMeta.files.length} ${ar ? 'ملف' : 'files'})` : ''}</span>
                <button type="button" style={{ background: 'none', border: 'none', color: 'inherit', cursor: 'pointer', display: 'flex', alignItems: 'center', padding: 0, marginInlineStart: 3 }} onClick={() => { setTorrentMeta(null); setValue(''); setFilename(''); }} title={ar ? 'إلغاء' : 'Clear'}>
                  <X size={12} />
                </button>
              </div>
            )}
            {!torrentMeta && isMagnet && (
              <div className="media-pill-btn is-torrent" style={{ display: 'flex', alignItems: 'center', gap: '0.35rem' }}>
                <Magnet size={13} /><span>{isAndroidRuntime() ? (ar ? 'ماغنت · يتطلب Real-Debrid' : 'Magnet · Requires Real-Debrid') : (ar ? 'ماغنت · P2P / Real-Debrid' : 'Magnet · P2P / Debrid')}</span>
              </div>
            )}
          </div>
          {(isMultiline || looksLikeWildcard) && trimmed && (
            <span>{looksLikeWildcard ? (wildcard?.urls.length ? (ar ? `${wildcard.urls.length} رابط متسلسل` : `${wildcard.urls.length} pattern links`) : (ar ? 'نمط غير مكتمل' : 'Incomplete pattern')) : (ar ? `${parsed.urls.length} روابط` : `${parsed.urls.length} links`)}</span>
          )}
        </div>

        {grabberUrls.length > 1 && (
          <LinkGrabberPanel
            lang={lang}
            urls={grabberUrls}
            onDownloadSelected={queueGrabbed}
            onClear={() => {
              setValue('');
              setError('');
              input.current?.focus();
            }}
          />
        )}

        {probingMedia && !mediaMeta && (
          <div className="media-probe-skeleton" aria-busy="true" aria-label={ar ? 'جارٍ فحص الوسائط…' : 'Inspecting media…'}>
            <div className="media-probe-skeleton-head">
              <div className="media-probe-skeleton-thumb argon-shimmer" />
              <div className="media-probe-skeleton-lines">
                <div className="media-probe-skeleton-line argon-shimmer" />
                <div className="media-probe-skeleton-line is-short argon-shimmer" />
              </div>
            </div>
            <div className="media-probe-skeleton-grid">
              <div className="media-probe-skeleton-chip argon-shimmer" />
              <div className="media-probe-skeleton-chip argon-shimmer" />
              <div className="media-probe-skeleton-chip argon-shimmer" />
            </div>
          </div>
        )}

        {mediaMeta && mediaMeta.formats.length > 0 && (
          <MediaProbePanel
            lang={lang}
            mediaMeta={mediaMeta}
            videoFormats={videoFormats}
            audioFormats={audioFormats}
            imageFormats={imageFormats}
            bestVideoId={bestVideoId}
            bestAudioId={bestAudioId}
            mediaTab={mediaTab}
            selectedFormatId={selectedFormatId}
            onSelectTab={setMediaTab}
            onSelectFormat={setSelectedFormatId}
          />
        )}

        {advanced && (
          <QuickAddOptions
            lang={lang}
            filename={filename}
            segments={segments}
            queueId={queueId}
            expectedHash={expectedHash}
            mirrorsText={mirrorsText}
            disableSingleOnly={parsed.urls.length > 1 || looksLikeWildcard}
            onFilenameChange={setFilename}
            onSegmentsChange={setSegments}
            onQueueChange={setQueueId}
            onExpectedHashChange={setExpectedHash}
            onMirrorsChange={setMirrorsText}
          />
        )}

        {error && (
          <div className="inline-error" role="alert" style={{ display: 'flex', flexDirection: 'column', gap: 6, width: '100%' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
              <AlertCircle size={14} style={{ flexShrink: 0 }} /><span>{error}</span>
            </div>
            {singleUrl && (error.includes('تسجيل الدخول') || error.includes('cookies') || error.includes('خاص') || error.includes('login') || error.includes('private')) && (
              <div style={{ display: 'flex', gap: 8, marginTop: 4 }}>
                <button type="button" className="action-button compact primary" onClick={() => void downloadManager.openMediaSniffer(singleUrl)} style={{ fontSize: 11, padding: '4px 10px', width: 'fit-content' }}>
                  {isAndroidRuntime() ? (ar ? 'اقتناص الرابط عبر متصفح ARGON' : 'Open in ARGON media sniffer') : (ar ? 'فتح الصفحة في المتصفح' : 'Open page in browser')}
                </button>
              </div>
            )}
          </div>
        )}
        {notice && (
          <output className="inline-notice" aria-live="polite">
            <CheckCircle2 size={14} className="status-ok" /><span>{notice}</span>
          </output>
        )}
      </form>

      <HuggingFaceModal
        open={showHfModal}
        lang={lang}
        onClose={() => setShowHfModal(false)}
        onQueueFiles={(files) => {
          files.forEach((f) => onAdd(f.url, f.filename, segments, f.sha256, undefined, queueId));
          setNotice(ar ? `تمت إضافة ${files.length} ملفات نموذج إلى الطابور` : `Queued ${files.length} model files`);
        }}
      />
    </section>
  );
});
