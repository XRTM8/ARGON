import { formatBytes, formatEta, formatSpeed } from './segmentation';

const MAGIC_ARG3 = 0x41524733;
const encoder = typeof TextEncoder !== 'undefined' ? new TextEncoder() : null;

/**
 * Matches Rust `dual_hash_id(id)` byte-for-byte without allocating objects.
 */
export function dualHashId(id: string): [number, number] {
  let h1 = 2166136261 >>> 0;
  let h2 = 5381 >>> 0;
  if (encoder) {
    const bytes = encoder.encode(id);
    for (let i = 0; i < bytes.length; i++) {
      const b = bytes[i];
      h1 ^= b;
      h1 = Math.imul(h1, 16777619) >>> 0;
      h2 = (Math.imul(h2, 33) + b) >>> 0;
    }
  } else {
    for (let i = 0; i < id.length; i++) {
      const b = id.charCodeAt(i) & 0xff;
      h1 ^= b;
      h1 = Math.imul(h1, 16777619) >>> 0;
      h2 = (Math.imul(h2, 33) + b) >>> 0;
    }
  }
  return [h1, h2];
}

/**
 * Parses a binary telemetry frame returned by Rust `poll_telemetry_binary`
 * using a single DataView without JSON parsing or intermediate heap allocations.
 */
export function parseBinaryTelemetryFrame(
  buffer: ArrayBuffer,
  onRecord: (h1: number, h2: number, downloaded: number, total: number, speedBps: number) => void
): number {
  if (!buffer || buffer.byteLength < 16) return 0;
  const view = new DataView(buffer);
  if (view.getUint32(0, true) !== MAGIC_ARG3) return 0;
  const count = view.getUint32(4, true);
  const globalSpeed = view.getFloat64(8, true);
  let offset = 16;
  for (let i = 0; i < count && offset + 32 <= buffer.byteLength; i++) {
    const h1 = view.getUint32(offset, true);
    const h2 = view.getUint32(offset + 4, true);
    const downloaded = view.getFloat64(offset + 8, true);
    const total = view.getFloat64(offset + 16, true);
    const speedBps = view.getFloat64(offset + 24, true);
    onRecord(h1, h2, downloaded, total, speedBps);
    offset += 32;
  }
  return globalSpeed;
}

export interface TaskDomBinding {
  progressBar: HTMLElement | null;
  progressWidthBar?: HTMLElement | null;
  percentText?: HTMLElement | null;
  bytesText: HTMLElement | null;
  speedText: HTMLElement | null;
  etaText: HTMLElement | null;
  compactRateText: HTMLElement | null;
}

class ZeroGcTelemetryStore {
  private bindings = new Map<string, TaskDomBinding>();
  private nativeToTask = new Map<string, { taskId: string; h1: number; h2: number }>();
  private hashBuckets = new Map<number, Set<{ taskId: string; h1: number; h2: number }>>();
  private taskToNative = new Map<string, string>();
  private timerId: ReturnType<typeof setTimeout> | null = null;
  private pollingInFlight = false;
  private cachedInvoke: ((cmd: string) => Promise<ArrayBuffer>) | null = null;
  private visibilityAttached = false;

  private ensureVisibilityListener() {
    if (this.visibilityAttached || typeof document === 'undefined') return;
    this.visibilityAttached = true;
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'hidden') {
        this.stopLoop();
      } else if (this.nativeToTask.size > 0) {
        this.ensureLoop();
      }
    });
  }

  private getInvoke(): Promise<(cmd: string) => Promise<ArrayBuffer>> {
    if (this.cachedInvoke) return Promise.resolve(this.cachedInvoke);
    return import('@tauri-apps/api/core').then(({ invoke }) => {
      this.cachedInvoke = invoke as (cmd: string) => Promise<ArrayBuffer>;
      return this.cachedInvoke;
    });
  }

  public bindNativeRun(taskId: string, nativeId: string | null) {
    const prev = this.taskToNative.get(taskId);
    if (prev) {
      const entry = this.nativeToTask.get(prev);
      if (entry) {
        const bucket = this.hashBuckets.get(entry.h1);
        bucket?.delete(entry);
        if (bucket?.size === 0) this.hashBuckets.delete(entry.h1);
      }
      this.nativeToTask.delete(prev);
      this.taskToNative.delete(taskId);
    }
    if (nativeId) {
      const [h1, h2] = dualHashId(nativeId);
      this.taskToNative.set(taskId, nativeId);
      const entry = { taskId, h1, h2 };
      this.nativeToTask.set(nativeId, entry);
      let bucket = this.hashBuckets.get(h1);
      if (!bucket) this.hashBuckets.set(h1, bucket = new Set());
      bucket.add(entry);
      this.ensureLoop();
    } else if (this.nativeToTask.size === 0) {
      this.stopLoop();
    }
  }

  public registerTaskDom(taskId: string, binding: TaskDomBinding) {
    this.bindings.set(taskId, binding);
  }

  public unregisterTaskDom(taskId: string) {
    this.bindings.delete(taskId);
  }

  public applyTaskMetrics(taskId: string, downloaded: number, total: number, speedBps: number) {
    const dom = this.bindings.get(taskId);
    if (!dom) return;

    const safeDownloaded = Number.isFinite(downloaded) && downloaded > 0 ? downloaded : 0;
    const safeTotal = Number.isFinite(total) && total > 0 ? total : 0;
    const safeSpeed = Number.isFinite(speedBps) && speedBps > 0 ? speedBps : 0;
    const known = safeTotal > 0;
    const ratio = known ? Math.min(1, Math.max(0, safeDownloaded / safeTotal)) : 0;
    const pct = known ? Math.min(100, Math.floor(ratio * 100)) : 0;
    const roundedPct = known ? Math.min(100, Math.max(0, Math.round(ratio * 100))) : 0;
    const eta = known && safeSpeed > 0 ? Math.ceil(Math.max(0, safeTotal - safeDownloaded) / safeSpeed) : 0;
    const speedLabel = safeSpeed > 0 ? formatSpeed(safeSpeed) : '';
    const etaLabel = eta > 0 ? formatEta(eta) : '';

    if (dom.progressBar) {
      const nextTransform = `scaleX(${ratio})`;
      if (dom.progressBar.style.transform !== nextTransform) dom.progressBar.style.transform = nextTransform;
    }
    if (dom.progressWidthBar) {
      const nextWidth = `${roundedPct}%`;
      if (dom.progressWidthBar.style.width !== nextWidth) dom.progressWidthBar.style.width = nextWidth;
    }
    if (dom.percentText) {
      const nextPctText = `${roundedPct}%`;
      if (dom.percentText.textContent !== nextPctText) dom.percentText.textContent = nextPctText;
    }
    if (dom.bytesText) {
      const nextBytesText = known
        ? `${formatBytes(safeDownloaded)} / ${formatBytes(safeTotal)}`
        : formatBytes(safeDownloaded);
      if (dom.bytesText.textContent !== nextBytesText) dom.bytesText.textContent = nextBytesText;
    }
    if (dom.speedText) {
      const nextSpeedText = speedLabel || (known && safeDownloaded > 0 ? `${pct}%` : '—');
      if (dom.speedText.textContent !== nextSpeedText) dom.speedText.textContent = nextSpeedText;
    }
    if (dom.etaText && dom.etaText.textContent !== etaLabel) {
      dom.etaText.textContent = etaLabel;
    }
    if (dom.compactRateText) {
      const nextCompact = speedLabel ? `${speedLabel}${etaLabel ? ` · ${etaLabel}` : ''}` : '';
      if (dom.compactRateText.textContent !== nextCompact) dom.compactRateText.textContent = nextCompact;
    }
  }

  private ensureLoop() {
    if (this.timerId !== null || typeof window === 'undefined') return;
    if (!('__TAURI_INTERNALS__' in window)) return;
    this.ensureVisibilityListener();
    if (typeof document !== 'undefined' && document.visibilityState === 'hidden') return;

    const scheduleNext = () => {
      if (this.nativeToTask.size === 0) {
        this.timerId = null;
        return;
      }
      if (typeof document !== 'undefined' && document.visibilityState === 'hidden') {
        this.timerId = null;
        return;
      }
      this.timerId = setTimeout(tick, 120);
    };

    const tick = () => {
      this.timerId = null;
      if (this.nativeToTask.size === 0) return;
      if (typeof document !== 'undefined' && document.visibilityState === 'hidden') return;
      if (this.pollingInFlight) {
        scheduleNext();
        return;
      }
      this.pollingInFlight = true;
      void this.getInvoke()
        .then((invoke) => invoke('poll_telemetry_binary'))
        .then((buffer) => {
          if (buffer instanceof ArrayBuffer) {
            parseBinaryTelemetryFrame(buffer, (h1, h2, downloaded, total, speedBps) => {
              const bucket = this.hashBuckets.get(h1);
              if (!bucket) return;
              for (const entry of bucket) {
                if (entry.h2 === h2) {
                  this.applyTaskMetrics(entry.taskId, downloaded, total, speedBps);
                  break;
                }
              }
            });
          }
        })
        .catch(() => {})
        .finally(() => {
          this.pollingInFlight = false;
          scheduleNext();
        });
    };

    this.timerId = setTimeout(tick, 0);
  }

  private stopLoop() {
    if (this.timerId !== null) {
      clearTimeout(this.timerId);
      this.timerId = null;
    }
  }
}

export const telemetryStore = new ZeroGcTelemetryStore();
