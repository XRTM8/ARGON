import { formatBytes } from '../../core/segmentation';
import { downloadManager } from '../../core/downloadManager';
import type { DownloadTask, RemoteZipEntry } from '../../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  task: DownloadTask;
  zipEntries: RemoteZipEntry[];
  zipStatus: string;
  onSetZipStatus: (status: string) => void;
  onActionError: (msg: string) => void;
}

export function InspectorZipExplorer({
  lang,
  task,
  zipEntries,
  zipStatus,
  onSetZipStatus,
  onActionError
}: Props) {
  const ar = lang === 'ar';

  return (
    <div className="segment-matrix" style={{ maxHeight: 160, overflowY: 'auto', marginTop: 8 }}>
      <div style={{ fontSize: 12, fontWeight: 600, marginBottom: 4 }}>
        {ar ? `محتويات الأرشيف (${zipEntries.length} ملف)` : `Archive Contents (${zipEntries.length} files)`}
        {zipStatus && <span style={{ marginInlineStart: 8, opacity: 0.8 }}>{zipStatus}</span>}
      </div>
      {zipEntries.slice(0, 50).map((entry) => (
        <div
          key={entry.index}
          style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8, fontSize: 11, padding: '2px 0' }}
        >
          <span dir="ltr" className="ellipsis" style={{ flex: 1, fontFamily: 'var(--font-mono)' }}>{entry.path}</span>
          <span dir="ltr" style={{ opacity: 0.7, fontVariantNumeric: 'tabular-nums' }}>{formatBytes(entry.size)}</span>
          {entry.extractable && (
            <button
              type="button"
              className="text-button"
              onClick={async () => {
                const baseDir = downloadManager.getSettings().defaultDirectory;
                const sep = baseDir.includes('/') && !baseDir.includes('\\') ? '/' : '\\';
                const leaf = entry.path.split('/').pop() || `file_${entry.index}`;
                const dest = `${baseDir.replace(/[\\/]+$/, '')}${sep}${leaf}`;
                onSetZipStatus(ar ? `جارٍ استخراج ${leaf}…` : `Extracting ${leaf}…`);
                try {
                  await downloadManager.zipPeekExtract(task.url, entry, dest, task.headers);
                  onSetZipStatus(ar ? `تم استخراج ${leaf}` : `Extracted ${leaf}`);
                } catch (e) {
                  onActionError(String(e));
                }
              }}
            >
              {ar ? 'استخراج' : 'Extract'}
            </button>
          )}
        </div>
      ))}
    </div>
  );
}
