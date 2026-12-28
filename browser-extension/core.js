export const DEFAULTS = { autoIntercept: true, askBeforeDownload: true, autoCancelBrowserDownload: true, showVideoButton: true, forwardCookies: true, excludedHosts: [], minSizeBytes: 0, language: 'ar', theme: 'dark', bridgeToken: '' };

export function platformVideo(value, title) {
  const url = httpUrl(value);
  if (!url) return null;
  const host = url.hostname.replace(/^www\.|^m\./g, '');
  let platform;
  if ((host === 'youtube.com' && ((url.pathname === '/watch' && url.searchParams.has('v')) || url.pathname.startsWith('/shorts/') || url.pathname.startsWith('/live/'))) || (host === 'youtu.be' && url.pathname.length > 1)) platform = 'YouTube';
  else if ((host === 'tiktok.com' || host.endsWith('.tiktok.com')) && (url.pathname.includes('/video/') || url.pathname.startsWith('/@') || host.startsWith('vt.'))) platform = 'TikTok';
  else if ((host === 'instagram.com' || host.endsWith('.instagram.com') || host === 'instagr.am' || host === 'ig.me') && (/^\/(?:[^/]+\/)?(reel|reels|p|tv|stories)\//.test(url.pathname) || /^\/share\/(?:reel|p)\//.test(url.pathname))) platform = 'Instagram';
  else if (['x.com', 'twitter.com', 't.co'].includes(host) && (url.pathname.includes('/status/') || (host === 't.co' && url.pathname.length > 1))) platform = 'X';
  else if (['facebook.com', 'fb.watch', 'fb.com'].some(h => host === h || host.endsWith('.' + h)) && (url.pathname.includes('/watch') || url.pathname.includes('/reel') || url.pathname.includes('/videos') || url.pathname.includes('/story.php') || url.pathname.includes('/share/r/') || url.pathname.includes('/share/v/') || host === 'fb.watch')) platform = 'Facebook';
  else if (['reddit.com', 'redd.it', 'v.redd.it'].some(h => host === h || host.endsWith('.' + h)) && (url.pathname.includes('/comments/') || host === 'v.redd.it')) platform = 'Reddit';
  else if ((['pinterest.com', 'pin.it'].some(h => host === h || host.endsWith('.' + h)) || /^pinterest\.[a-z.]+$/.test(host)) && (url.pathname.includes('/pin/') || host === 'pin.it')) platform = 'Pinterest';
  else if (host === 'snapchat.com' && (url.pathname.includes('/spotlight/') || url.pathname.includes('/p/'))) platform = 'Snapchat';
  else if (host === 'linkedin.com' && (url.pathname.includes('/posts/') || url.pathname.includes('/feed/update/'))) platform = 'LinkedIn';
  else if (host === 'twitch.tv' && (url.pathname.includes('/videos/') || url.pathname.includes('/clip/'))) platform = 'Twitch';
  else if (host === 'kick.com' && (url.pathname.includes('/video/') || url.pathname.includes('/clip/'))) platform = 'Kick';
  else if (((host === 'dailymotion.com' || host.endsWith('.dailymotion.com')) && url.pathname.includes('/video/')) || (host === 'dai.ly' && url.pathname.length > 1)) platform = 'Dailymotion';
  else if (((host === 'bilibili.com' || host.endsWith('.bilibili.com')) && (url.pathname.includes('/video/') || url.pathname.includes('/bangumi/play/'))) || (host === 'b23.tv' && url.pathname.length > 1)) platform = 'Bilibili';
  else if (['threads.net', 'threads.com'].includes(host) && url.pathname.includes('/post/')) platform = 'Threads';
  else if (host === 'vimeo.com' && /^\/\d+/.test(url.pathname)) platform = 'Vimeo';
  else if (host === 'soundcloud.com' && /^\/[^/]+\/[^/]+/.test(url.pathname)) platform = 'SoundCloud';
  else if (host === 'bsky.app' && url.pathname.includes('/post/')) platform = 'Bluesky';
  return platform ? { url: value, filename: title || platform, type: platform, platform: true, supported: true } : null;
}

export function httpUrl(value) {
  if (typeof value !== 'string') return null;
  try { const url = new URL(value); return ['http:', 'https:'].includes(url.protocol) && !!url.hostname ? url : null; }
  catch { return null; }
}

export function isMagnetUrl(value) {
  return typeof value === 'string' && /^magnet:\?[\s\S]*xt=urn:(?:btih|btmh):/i.test(value.trim());
}

export function excludedHost(value, hosts = []) {
  const host = httpUrl(value)?.hostname.toLowerCase();
  return !!host && hosts.some((raw) => {
    const rule = String(raw).trim().toLowerCase().replace(/^\.+|\.+$/g, '');
    return rule && (host === rule || host.endsWith(`.${rule}`));
  });
}

const IGNORED_MEDIA_EXTS = new Set(['m4s', 'ts', 'cmfv', 'cmfa']);
const PLAYLIST_EXTS = new Set(['m3u8', 'mpd']);
const DIRECT_MEDIA_EXTS = new Set(['mp4', 'webm', 'mkv', 'mov', 'mp3', 'm4a', 'ogg', 'wav', 'flac', 'aac', 'opus', 'm4v', 'avi', 'wmv', 'flv', '3gp']);
const BLOCKED_DANGERS = new Set(['url', 'host', 'content', 'unwanted', 'dangerous', 'malware', 'deep_scanned_failed']);
const DOWNLOADABLE_EXT_RE = /\.(zip|rar|7z|tar|gz|iso|exe|msi|dmg|apk|deb|rpm|pdf|epub|mp4|webm|mkv|mov|mp3|m4a|flac|wav)(?:$|[?#])/i;

export function mediaDescriptor(value, contentType = '') {
  const url = httpUrl(value);
  if (!url) return null;
  const mime = contentType.toLowerCase().split(';')[0].trim();
  const ext = /\.([a-z0-9]+)$/i.exec(url.pathname)?.[1]?.toLowerCase();
  if (ext && IGNORED_MEDIA_EXTS.has(ext)) return null;
  const playlist = (ext && PLAYLIST_EXTS.has(ext)) || /mpegurl|dash\+xml/.test(mime);
  const direct = /^(video|audio)\//.test(mime) || (ext && DIRECT_MEDIA_EXTS.has(ext));
  if (!playlist && !direct) return null;
  let filename = url.pathname.split('/').pop() || 'media';
  try { filename = decodeURIComponent(filename); } catch { /* Keep malformed escaped filenames. */ }
  return { url: value, filename: filename.slice(0, 220), type: playlist ? (/dash|mpd/.test(`${mime} ${ext}`) ? 'DASH' : 'HLS') : (ext || mime.split('/')[1] || 'MEDIA').toUpperCase(), supported: !playlist, playlist: !!playlist };
}

export function shouldCapture(item, settings) {
  if (!settings.autoIntercept || item.state !== 'in_progress' || item.paused || item.incognito || item.byExtensionId) return false;
  if (item.danger && BLOCKED_DANGERS.has(item.danger)) return false;
  const url = item.finalUrl || item.url;
  if (!httpUrl(url) || excludedHost(url, settings.excludedHosts) || excludedHost(item.referrer, settings.excludedHosts)) return false;
  if (mediaDescriptor(url, item.mime)?.supported === false) return false;
  const bytes = item.fileSize > 0 ? item.fileSize : item.totalBytes;
  if (!settings.minSizeBytes) return true;
  if (bytes > 0) return bytes >= settings.minSizeBytes;
  // Unknown-size direct files with common downloadable extensions are still captured.
  return DOWNLOADABLE_EXT_RE.test(url);
}

export function parseUrls(text) {
  const urls = [], invalid = [], seen = new Set();
  for (const raw of text.split(/\r?\n/)) {
    const value = raw.trim();
    if (!value) continue;
    if (!httpUrl(value) || mediaDescriptor(value)?.supported === false) invalid.push(value);
    else if (!seen.has(value)) { seen.add(value); urls.push(value); }
  }
  return { urls, invalid };
}

// Self-contained so executeScript can run it only after the user requests a scan.
export function scanPageLinks() {
  const found = new Map();
  const extensions = /\.(zip|rar|7z|tar|gz|iso|exe|msi|dmg|apk|deb|rpm|pdf|epub|docx?|xlsx?|pptx?|csv|mp4|webm|mkv|mov|mp3|m4a|ogg|wav|flac)(?:$|[?#])/i;
  for (const element of document.querySelectorAll('a[href],video[src],audio[src],source[src]')) {
    const rawHref = typeof element.href === 'string' ? element.href : element.href?.baseVal;
    const value = rawHref || element.src;
    if (!value || !/^https?:\/\//i.test(value) || found.has(value)) continue;
    let parsed;
    try { parsed = new URL(value); } catch { continue; }
    if (!parsed.hostname) continue;
    if (!extensions.test(value) && !element.hasAttribute('download') && element.tagName === 'A') continue;
    if (/\.(m3u8|mpd|m4s|ts|cmfv|cmfa)(?:$|[?#])/i.test(value)) continue;
    let name = element.getAttribute('download') || element.textContent?.replace(/\s+/g, ' ').trim().slice(0, 100) || '';
    if (!name) { try { name = decodeURIComponent(parsed.pathname.split('/').pop()) || 'File'; } catch { name = 'File'; } }
    const media = element.tagName !== 'A' || /\.(mp4|webm|mkv|mov|mp3|m4a|ogg|wav|flac)(?:$|[?#])/i.test(value);
    found.set(value, { url: value, filename: name, supported: true, type: 'FILE', media });
    if (found.size >= 100) break;
  }
  return [...found.values()];
}
