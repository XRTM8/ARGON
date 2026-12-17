import { Pause, Play, Trash2 } from 'lucide-react';
import type { DownloadTask } from '../../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  selection: DownloadTask[];
  confirmRemove: boolean;
  onToggleConfirmRemove: () => void;
  onPause: (id: string) => void;
  onResume: (id: string) => void;
  onRemove: (id: string, disk?: boolean) => void;
  onClearSelection: () => void;
}

export function TaskSelectionBar({
  lang,
  selection,
  confirmRemove,
  onToggleConfirmRemove,
  onPause,
  onResume,
  onRemove,
  onClearSelection
}: Props) {
  const ar = lang === 'ar';
  if (selection.length === 0) return null;

  return (
    <div className="selection-bar" role="group" aria-label={ar ? 'إجراءات المحددة' : 'Selected download actions'}>
      <span>
        {selection.length} {ar ? 'محددة' : 'selected'}
      </span>
      {selection.some((task) => ['downloading', 'queued'].includes(task.status)) && (
        <button className="text-button" onClick={() => selection.forEach((task) => onPause(task.id))}>
          <Pause size={14} />
          {ar ? 'إيقاف مؤقت' : 'Pause'}
        </button>
      )}
      {selection.some((task) => ['paused', 'error', 'queued'].includes(task.status)) && (
        <button className="text-button" onClick={() => selection.forEach((task) => onResume(task.id))}>
          <Play size={14} />
          {ar ? 'استئناف' : 'Resume'}
        </button>
      )}
      <button className="text-button danger-text" onClick={onToggleConfirmRemove}>
        <Trash2 size={14} />
        {ar ? 'إزالة' : 'Remove'}
      </button>
      <button className="text-button" onClick={onClearSelection}>
        {ar ? 'إلغاء' : 'Clear'}
      </button>
      {confirmRemove && (
        <div className="selection-confirm">
          <span>{ar ? 'ستبقى الملفات على القرص.' : 'Files stay on disk.'}</span>
          <button
            className="action-button"
            onClick={() => {
              selection.forEach((task) => onRemove(task.id, false));
              onClearSelection();
            }}
          >
            {ar ? 'تأكيد الإزالة' : 'Confirm'}
          </button>
        </div>
      )}
    </div>
  );
}
