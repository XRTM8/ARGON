/** Parse without rewriting signed URLs or silently accepting invalid lines. Supports HTTP, HTTPS, and Magnet URIs. */
export function parseDownloadInput(text: string) {
  const urls: string[] = [];
  const invalid: string[] = [];
  let duplicates = 0;
  const seen = new Set<string>();
  for (const raw of text.split(/\r?\n/)) {
    const value = raw.trim();
    if (!value) continue;
    if (/^magnet:\?[\s\S]*xt=urn:btih:/i.test(value)) {
      if (seen.has(value)) { duplicates++; continue; }
      seen.add(value);
      urls.push(value);
      continue;
    }
    try {
      const url = new URL(value);
      if (!['http:', 'https:'].includes(url.protocol) || !url.hostname) throw new Error();
      if (seen.has(value)) { duplicates++; continue; }
      seen.add(value);
      urls.push(value);
    } catch { invalid.push(value); }
  }
  return { urls, invalid, duplicates };
}

/**
 * Expands IDM-style numeric or alphabetic wildcard patterns:
 * e.g. https://example.com/archive_[01..10].zip or https://example.com/part_[a..e].bin
 */
export function expandWildcardPattern(pattern: string, maxUrls = 100): { urls: string[]; error?: string } {
  const trimmed = pattern.trim();
  const numMatch = trimmed.match(/\[(\d+)(?:\.\.|-)(\d+)\]/);
  if (numMatch) {
    const startStr = numMatch[1];
    const endStr = numMatch[2];
    const start = parseInt(startStr, 10);
    const end = parseInt(endStr, 10);
    if (Number.isNaN(start) || Number.isNaN(end) || end < start) {
      return { urls: [], error: 'invalid_range' };
    }
    const count = end - start + 1;
    if (count > maxUrls) {
      return { urls: [], error: 'range_too_large' };
    }
    const padWidth = startStr.length;
    const urls: string[] = [];
    for (let i = start; i <= end; i++) {
      const token = String(i).padStart(padWidth, '0');
      const candidate = trimmed.replace(numMatch[0], token);
      try {
        const parsed = new URL(candidate);
        if (!['http:', 'https:'].includes(parsed.protocol)) return { urls: [], error: 'invalid_url' };
        urls.push(candidate);
      } catch {
        return { urls: [], error: 'invalid_url' };
      }
    }
    return { urls };
  }

  const alphaMatch = trimmed.match(/\[([a-zA-Z])(?:\.\.|-)([a-zA-Z])\]/);
  if (alphaMatch) {
    const startCode = alphaMatch[1].charCodeAt(0);
    const endCode = alphaMatch[2].charCodeAt(0);
    const sameCase = (startCode >= 97 && endCode >= 97) || (startCode <= 90 && endCode <= 90);
    if (!sameCase || endCode < startCode) {
      return { urls: [], error: 'invalid_range' };
    }
    const urls: string[] = [];
    for (let code = startCode; code <= endCode; code++) {
      const candidate = trimmed.replace(alphaMatch[0], String.fromCharCode(code));
      try {
        const parsed = new URL(candidate);
        if (!['http:', 'https:'].includes(parsed.protocol)) return { urls: [], error: 'invalid_url' };
        urls.push(candidate);
      } catch {
        return { urls: [], error: 'invalid_url' };
      }
    }
    return { urls };
  }

  return { urls: [], error: 'no_wildcard' };
}

export function extractSharedUrl(raw: string): string {
  const trimmed = raw.trim();
  const magnetMatch = trimmed.match(/magnet:\?[^\s<>"{}|\\^`\[\]]+/i);
  if (magnetMatch && /xt=urn:btih:/i.test(magnetMatch[0])) {
    return magnetMatch[0].replace(/[.,!?;:)'"]+$/, '');
  }
  const match = trimmed.match(/https?:\/\/[^\s<>"{}|\\^`\[\]]+/i);
  if (!match) return trimmed;
  return match[0].replace(/[.,!?;:)'"]+$/, '');
}

/** Extract unique HTTP/HTTPS and Magnet links embedded inside arbitrary pasted text or HTML. */
export function extractAllLinks(raw: string, maxUrls = 100): string[] {
  const found: string[] = [];
  const seen = new Set<string>();
  const pattern = /(magnet:\?[^\s<>"{}|\\^`\[\]]+|https?:\/\/[^\s<>"{}|\\^`\[\]]+)/gi;
  let match: RegExpExecArray | null;
  while ((match = pattern.exec(raw)) !== null && found.length < maxUrls) {
    const cleaned = match[1].replace(/[.,!?;:)'"]+$/, '');
    if (/^magnet:\?/i.test(cleaned)) {
      if (/xt=urn:btih:/i.test(cleaned) && !seen.has(cleaned)) {
        seen.add(cleaned);
        found.push(cleaned);
      }
      continue;
    }
    try {
      const parsed = new URL(cleaned);
      if (['http:', 'https:'].includes(parsed.protocol) && parsed.hostname && !seen.has(cleaned)) {
        seen.add(cleaned);
        found.push(cleaned);
      }
    } catch {}
  }
  return found;
}

export function downloadHost(url: string) {
  if (/^magnet:\?[\s\S]*xt=urn:btih:/i.test(url)) return 'BitTorrent Magnet';
  try { return new URL(url).hostname.replace(/^www\./, ''); }
  catch { return ''; }
}

export type GrabCategory = 'programs' | 'archives' | 'media' | 'documents' | 'torrents' | 'other';

export function guessLinkFilename(rawUrl: string): string {
  const trimmed = rawUrl.trim();
  if (/^magnet:\?/i.test(trimmed)) {
    try {
      const dn = new URL(trimmed).searchParams.get('dn');
      if (dn) return dn;
    } catch {}
    return 'Magnet link';
  }
  try {
    const parsed = new URL(trimmed);
    const segment = parsed.pathname.split('/').filter(Boolean).pop();
    if (!segment) return parsed.hostname.replace(/^www\./, '');
    return decodeURIComponent(segment);
  } catch {
    return trimmed;
  }
}

export function guessLinkCategory(rawUrl: string): GrabCategory {
  if (/^magnet:\?/i.test(rawUrl.trim())) return 'torrents';
  const name = guessLinkFilename(rawUrl).toLowerCase();
  if (/\.torrent$/.test(name)) return 'torrents';
  if (/\.(exe|msi|msix|appx|dmg|pkg|deb|rpm|appimage|apk|aab|bat|cmd|ps1)$/.test(name)) return 'programs';
  if (/\.(zip|rar|7z|tar|gz|bz2|xz|zst|iso|cab)$/.test(name)) return 'archives';
  if (/\.(mp4|mkv|webm|avi|mov|flv|wmv|m4v|mp3|m4a|flac|wav|ogg|opus|aac|m3u8|mpd|png|jpe?g|webp|gif|svg)$/.test(name)) return 'media';
  if (/\.(pdf|docx?|xlsx?|pptx?|txt|md|csv|epub|rtf|odt)$/.test(name)) return 'documents';
  return 'other';
}
