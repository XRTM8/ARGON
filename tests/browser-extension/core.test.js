import { describe, expect, it, vi } from 'vitest';
import { DEFAULTS, excludedHost, isMagnetUrl, mediaDescriptor, shouldCapture, parseUrls, platformVideo, scanPageLinks } from '../../browser-extension/core.js';

const download = { id: 1, url: 'https://files.example.com/file.zip', state: 'in_progress', danger: 'safe', totalBytes: 5000 };
const enabled = { ...DEFAULTS, autoIntercept: true };
describe('browser capture eligibility', () => {
  it('filters stream fragments from page scans and distinguishes media from file links', () => {
    const element = (tagName, value) => ({ tagName, [tagName === 'A' ? 'href' : 'src']: value, getAttribute: () => '', hasAttribute: () => false });
    vi.stubGlobal('document', { querySelectorAll: () => [element('SOURCE', 'https://example.com/part.m4s'), element('VIDEO', 'https://example.com/master.m3u8'), element('VIDEO', 'https://example.com/playback?id=3'), element('A', 'https://example.com/archive.zip')] });
    try {
      expect(scanPageLinks()).toEqual([expect.objectContaining({ url: 'https://example.com/playback?id=3', media: true }), expect.objectContaining({ url: 'https://example.com/archive.zip', media: false })]);
    } finally { vi.unstubAllGlobals(); }
  });
  it('uses the platform page for supported videos rather than separate CDN audio/video tracks', () => {
    expect(platformVideo('https://www.youtube.com/watch?v=abc', 'My video')).toMatchObject({ type: 'YouTube', platform: true, filename: 'My video' });
    expect(platformVideo('https://www.instagram.com/reel/C8r_6oIuGZz/', 'Reel')).toMatchObject({ type: 'Instagram', platform: true });
    expect(platformVideo('https://www.instagram.com/share/reel/C8r_6oIuGZz/', 'Shared Reel')).toMatchObject({ type: 'Instagram', platform: true });
    expect(platformVideo('https://www.instagram.com/creator/reel/C8r_6oIuGZz/', 'Creator Reel')).toMatchObject({ type: 'Instagram', platform: true });
    expect(platformVideo('https://www.facebook.com/share/r/abc123/', 'FB Reel')).toMatchObject({ type: 'Facebook', platform: true });
    expect(platformVideo('https://youtube.com/@channel')).toBeNull();
    expect(platformVideo('https://notyoutube.com/watch?v=abc')).toBeNull();
    expect(mediaDescriptor('https://cdn.example.com/part.m4s', 'video/mp4')).toBeNull();
    expect(mediaDescriptor('https://cdn.example.com/segment.ts', 'video/mp2t')).toBeNull();
  });
  it('respects autoIntercept toggle, hostname boundaries and source-site exclusions', () => {
    expect(shouldCapture(download, DEFAULTS)).toBe(true);
    expect(shouldCapture(download, { ...DEFAULTS, autoIntercept: false })).toBe(false);
    expect(excludedHost(download.url, ['example.com'])).toBe(true);
    expect(excludedHost('https://notexample.com/file', ['example.com'])).toBe(false);
    expect(shouldCapture({ ...download, referrer: 'https://private.example.org/page' }, { ...enabled, excludedHosts: ['example.org'] })).toBe(false);
  });
  it('leaves private, flagged, extension-created, local, finished and undersized transfers in the browser', () => {
    for (const changed of [{ incognito: true }, { danger: 'unwanted' }, { danger: 'url' }, { danger: 'host' }, { danger: 'content' }, { byExtensionId: 'other-extension' }, { url: 'blob:https://example.com/id' }, { state: 'complete' }]) expect(shouldCapture({ ...download, ...changed }, enabled)).toBe(false);
    expect(shouldCapture({ ...download, danger: 'file' }, enabled)).toBe(true);
    expect(shouldCapture({ ...download, danger: 'uncommon' }, enabled)).toBe(true);
    expect(shouldCapture(download, { ...enabled, minSizeBytes: 10000 })).toBe(false);
    expect(shouldCapture({ ...download, totalBytes: -1 }, { ...enabled, minSizeBytes: 100 })).toBe(true);
    expect(shouldCapture({ ...download, url: 'https://files.example.com/export', totalBytes: -1 }, { ...enabled, minSizeBytes: 100 })).toBe(false);
    expect(shouldCapture(download, enabled)).toBe(true);
  });
  it('distinguishes direct media from unsupported playlists using MIME as well as extension', () => {
    expect(mediaDescriptor('https://cdn.example.com/videoplayback?id=123', 'video/mp4')).toMatchObject({ supported: true, type: 'MP4' });
    expect(mediaDescriptor('https://cdn.example.com/master', 'application/vnd.apple.mpegurl')).toMatchObject({ supported: false, type: 'HLS' });
    expect(shouldCapture({ ...download, url: 'https://example.com/video.mpd' }, enabled)).toBe(false);
    expect(mediaDescriptor('https://example.com/segment.ts')).toBeNull();
  });
  it('keeps signed URLs byte-for-byte and rejects unsupported batch entries', () => {
    const url = 'https://example.com/file?sig=a%2Fb&x=1';
    expect(parseUrls(`${url}\n${url}\nmagnet:?xt=x\nhttps://example.com/master.m3u8`)).toEqual({ urls: [url], invalid: ['magnet:?xt=x', 'https://example.com/master.m3u8'] });
  });
  it('validates magnet uris accurately', () => {
    expect(isMagnetUrl('magnet:?xt=urn:btih:da39a3ee5e6b4b0d3255bfef95601890afd80709&dn=test')).toBe(true);
    expect(isMagnetUrl('magnet:?xt=urn:btih:abc')).toBe(true);
    expect(isMagnetUrl('https://example.com/file')).toBe(false);
    expect(isMagnetUrl('')).toBe(false);
  });
});
