import { useEffect, useRef } from 'react';
import { extractSharedUrl } from './downloadInput';
import { consumeInitialAndroidSharedUrl } from './safeArea';
import { parseTorrentFile } from './torrent';
import type { MainViewTab } from '../components/Header';

interface Options {
  activeView: MainViewTab;
  onSetClipboardUrl: (next: { text: string; key: number } | null) => void;
  onSetActiveView: (tab: MainViewTab) => void;
  onTogglePalette: () => void;
  onSetDragging: (dragging: boolean) => void;
}

export function useAppEvents({
  activeView,
  onSetClipboardUrl,
  onSetActiveView,
  onTogglePalette,
  onSetDragging
}: Options) {
  const callbacksRef = useRef({ onSetClipboardUrl, onSetActiveView, onTogglePalette, onSetDragging });
  callbacksRef.current = { onSetClipboardUrl, onSetActiveView, onTogglePalette, onSetDragging };

  useEffect(() => {
    const initial = consumeInitialAndroidSharedUrl();
    if (initial) {
      callbacksRef.current.onSetClipboardUrl({ text: extractSharedUrl(initial), key: performance.now() });
      callbacksRef.current.onSetActiveView('downloads');
    }
    const onShared = (event: Event) => {
      const text = (event as CustomEvent<string>).detail?.trim();
      if (text) {
        callbacksRef.current.onSetClipboardUrl({ text: extractSharedUrl(text), key: performance.now() });
        callbacksRef.current.onSetActiveView('downloads');
      }
    };
    window.addEventListener('argon-share-url', onShared);
    return () => window.removeEventListener('argon-share-url', onShared);
  }, []);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        callbacksRef.current.onTogglePalette();
      } else if (activeView === 'downloads' && (event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'f') {
        event.preventDefault();
        document.getElementById('download-search')?.focus();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [activeView]);

  useEffect(() => {
    const handlePaste = (event: ClipboardEvent) => {
      if ((event.target as HTMLElement)?.closest('input,textarea,[contenteditable="true"]')) return;
      const raw = event.clipboardData?.getData('text/plain')?.trim();
      const text = raw ? extractSharedUrl(raw) : '';
      if (text && (/^https?:\/\//i.test(text) || /^magnet:\?/i.test(text))) {
        event.preventDefault();
        callbacksRef.current.onSetClipboardUrl({ text, key: performance.now() });
        callbacksRef.current.onSetActiveView('downloads');
      }
    };

    const handleDragOver = (event: DragEvent) => {
      const types = event.dataTransfer?.types;
      if (types?.includes('text/plain') || types?.includes('text/uri-list') || types?.includes('Files')) {
        event.preventDefault();
        callbacksRef.current.onSetDragging(true);
      }
    };

    const resetDragging = () => callbacksRef.current.onSetDragging(false);

    const handleDragLeave = (event: DragEvent) => {
      if (!event.relatedTarget) resetDragging();
    };

    const handleDrop = async (event: DragEvent) => {
      event.preventDefault();
      resetDragging();
      const files = event.dataTransfer?.files;
      if (files && files.length > 0) {
        const file = files[0];
        if (file.name.toLowerCase().endsWith('.torrent') || file.type === 'application/x-bittorrent') {
          try {
            const buffer = await file.arrayBuffer();
            const meta = await parseTorrentFile(new Uint8Array(buffer));
            const magnet = `magnet:?xt=urn:btih:${meta.infoHash}&dn=${encodeURIComponent(meta.name)}`;
            callbacksRef.current.onSetClipboardUrl({ text: magnet, key: performance.now() });
            callbacksRef.current.onSetActiveView('downloads');
            return;
          } catch {
            // fallback to text extraction
          }
        }
      }
      const rawText = (event.dataTransfer?.getData('text/uri-list') || event.dataTransfer?.getData('text/plain') || '').trim();
      if (/^magnet:\?[\s\S]*xt=urn:btih:/i.test(rawText)) {
        callbacksRef.current.onSetClipboardUrl({ text: rawText, key: performance.now() });
        callbacksRef.current.onSetActiveView('downloads');
        return;
      }
      const urls = rawText
        .split(/\r?\n/)
        .filter((line) => /^https?:\/\//i.test(line))
        .join('\n');
      if (urls) {
        callbacksRef.current.onSetClipboardUrl({ text: urls, key: performance.now() });
        callbacksRef.current.onSetActiveView('downloads');
      }
    };

    window.addEventListener('paste', handlePaste);
    window.addEventListener('dragover', handleDragOver);
    window.addEventListener('dragleave', handleDragLeave);
    window.addEventListener('dragend', resetDragging);
    window.addEventListener('blur', resetDragging);
    window.addEventListener('drop', handleDrop);

    return () => {
      window.removeEventListener('paste', handlePaste);
      window.removeEventListener('dragover', handleDragOver);
      window.removeEventListener('dragleave', handleDragLeave);
      window.removeEventListener('dragend', resetDragging);
      window.removeEventListener('blur', resetDragging);
      window.removeEventListener('drop', handleDrop);
    };
  }, []);
}
