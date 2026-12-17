import { useEffect, useRef, useState } from 'react';
import { Send } from 'lucide-react';
import { useFlow } from '../../core/useFlow';
import type { DownloadTask } from '../../types/downloader';
import { flowStatus, type FlowLang } from './flowHelpers';

export function SendDownloadDialog({ lang, task, onClose, onOpenSharing }: {
  lang: FlowLang;
  task: DownloadTask;
  onClose: () => void;
  onOpenSharing: () => void;
}) {
  const { snapshot, selectedPeerId, client } = useFlow();
  const dialog = useRef<HTMLDialogElement>(null);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const [transferId, setTransferId] = useState('');
  const ar = lang === 'ar';
  const peers = (snapshot?.peers || []).filter((peer) => peer.trusted && peer.online);
  peers.sort((a, b) => Number(b.id === selectedPeerId) - Number(a.id === selectedPeerId));
  const transfer = snapshot?.transfers.find((entry) => entry.id === transferId);

  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);

  const send = async (peerId: string) => {
    setSending(true);
    setError('');
    try {
      const [id] = await client.sendDownload(task.id, peerId);
      setTransferId(id);
    } catch (cause) {
      setError(String(cause).includes('download_file_missing')
        ? (ar ? 'الملف المحفوظ غير متاح. ارجع إلى التنزيل لتنزيله مرة أخرى.' : 'The saved file is unavailable. Return to the download to download it again.')
        : (ar ? 'تعذّر إرسال الملف. تحقق من اتصال الجهاز وحاول مجدداً.' : 'Could not send the file. Check that the device is online and try again.'));
    } finally {
      setSending(false);
    }
  };

  return (
    <dialog ref={dialog} className="flow-dialog send-download-dialog" aria-labelledby="send-download-title" onCancel={onClose}>
      <h2 id="send-download-title">{ar ? 'إرسال إلى جهاز' : 'Send to device'}</h2>
      <p className="dialog-peer" dir="auto">{task.filename}</p>
      {transferId ? (
        <div className="send-download-status" role="status">
          <span>{transfer ? flowStatus(transfer.status, lang) : (ar ? 'في الانتظار' : 'Queued')}</span>
          {transfer && transfer.total > 0 && !['error', 'cancelled'].includes(transfer.status) && (
            <progress aria-label={ar ? 'تقدّم الإرسال' : 'Transfer progress'} value={transfer.bytes} max={transfer.total} />
          )}
          {transfer?.error && <p className="task-error" dir="auto">{transfer.error}</p>}
        </div>
      ) : snapshot?.enabled && peers.length ? (
        <div className="send-download-peers">
          {peers.map((peer) => (
            <button key={peer.id} type="button" className="action-button" disabled={sending} onClick={() => void send(peer.id)}>
              <Send size={15} /><span dir="auto">{peer.name}</span>
            </button>
          ))}
        </div>
      ) : (
        <>
          <p className="dialog-caption">{ar ? 'فعّل المشاركة واربط جهازاً متاحاً على نفس الشبكة.' : 'Enable sharing and pair an available device on the same network.'}</p>
          <button type="button" className="action-button primary" onClick={onOpenSharing}>{ar ? 'فتح المشاركة' : 'Open sharing'}</button>
        </>
      )}
      {error && <p className="task-error" role="alert">{error}</p>}
      <div className="dialog-buttons">
        <button type="button" className="action-button" onClick={onClose}>{ar ? 'إغلاق' : 'Close'}</button>
      </div>
    </dialog>
  );
}
