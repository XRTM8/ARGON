import { describe, expect, it } from 'vitest';
import { expandWildcardPattern, extractAllLinks, extractSharedUrl, guessLinkCategory, guessLinkFilename, parseDownloadInput } from './downloadInput';

describe('batch download input', () => {
  it('preserves signed query strings and removes exact duplicates', () => {
    const url = 'https://cdn.example.com/file.zip?sig=a%2Bb&token=X%2FY';
    expect(parseDownloadInput(` ${url}\r\n${url}\nhttps://example.com/ملف.pdf`)).toEqual({
      urls: [url, 'https://example.com/ملف.pdf'],
      invalid: [],
      duplicates: 1
    });
  });

  it('reports invalid lines without dropping them or permitting local protocols', () => {
    const input = parseDownloadInput('file:///C:/secret\nhttps://\nmagnet:?xt=abc\nhttps://example.com/ok\nnot a link');
    expect(input.urls).toEqual(['https://example.com/ok']);
    expect(input.invalid).toHaveLength(4);
  });

  it('expands numeric and alphabetic wildcard ranges cleanly up to 100 links', () => {
    expect(expandWildcardPattern('https://cdn.example.com/part_[01..03].zip')).toEqual({
      urls: [
        'https://cdn.example.com/part_01.zip',
        'https://cdn.example.com/part_02.zip',
        'https://cdn.example.com/part_03.zip'
      ]
    });
    expect(expandWildcardPattern('https://cdn.example.com/vol_[a..c].bin')).toEqual({
      urls: [
        'https://cdn.example.com/vol_a.bin',
        'https://cdn.example.com/vol_b.bin',
        'https://cdn.example.com/vol_c.bin'
      ]
    });
    expect(expandWildcardPattern('https://cdn.example.com/part_[001..200].zip').error).toBe('range_too_large');
  });

  it('extracts URL from Android social share text', () => {
    expect(extractSharedUrl('شاهد هذا المقطع! https://www.instagram.com/reel/Dfj5LzrMWup/?igsh=abc.')).toBe(
      'https://www.instagram.com/reel/Dfj5LzrMWup/?igsh=abc'
    );
  });

  it('parses valid BitTorrent magnet URIs', () => {
    const magnet = 'magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=Test';
    expect(parseDownloadInput(magnet)).toEqual({
      urls: [magnet],
      invalid: [],
      duplicates: 0
    });
    expect(extractSharedUrl(`Check this torrent: ${magnet}`)).toBe(magnet);
  });

  it('extracts multiple unique links from arbitrary pasted text or HTML', () => {
    const sample = '<a href="https://example.com/a.zip">A</a> and see https://example.com/b.mp4, plus https://example.com/a.zip';
    expect(extractAllLinks(sample)).toEqual(['https://example.com/a.zip', 'https://example.com/b.mp4']);
  });

  it('infers filenames and categories for Link Grabber filtering', () => {
    expect(guessLinkFilename('https://example.com/files/My%20Video.mp4?token=1')).toBe('My Video.mp4');
    expect(guessLinkFilename('magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=Ubuntu.iso')).toBe('Ubuntu.iso');
    expect(guessLinkCategory('https://example.com/setup.exe')).toBe('programs');
    expect(guessLinkCategory('https://example.com/backup.tar.gz')).toBe('archives');
    expect(guessLinkCategory('https://example.com/clip.mp4')).toBe('media');
    expect(guessLinkCategory('https://example.com/report.pdf')).toBe('documents');
    expect(guessLinkCategory('magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567')).toBe('torrents');
    expect(guessLinkCategory('https://example.com/data.bin')).toBe('other');
  });
});
