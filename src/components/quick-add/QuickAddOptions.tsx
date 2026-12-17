import type { QueueId } from '../../types/downloader';

interface Props {
  lang: 'ar' | 'en';
  filename: string;
  segments: number;
  queueId: QueueId;
  expectedHash: string;
  mirrorsText: string;
  disableSingleOnly: boolean;
  onFilenameChange: (val: string) => void;
  onSegmentsChange: (val: number) => void;
  onQueueChange: (val: QueueId) => void;
  onExpectedHashChange: (val: string) => void;
  onMirrorsChange: (val: string) => void;
}

export function QuickAddOptions({
  lang,
  filename,
  segments,
  queueId,
  expectedHash,
  mirrorsText,
  disableSingleOnly,
  onFilenameChange,
  onSegmentsChange,
  onQueueChange,
  onExpectedHashChange,
  onMirrorsChange
}: Props) {
  const ar = lang === 'ar';

  return (
    <div className="download-options" id="download-options">
      <label>
        {ar ? 'اسم الملف' : 'Filename'}
        <input
          value={filename}
          onChange={(event) => onFilenameChange(event.target.value)}
          disabled={disableSingleOnly}
          placeholder="filename.ext"
          dir="ltr"
        />
      </label>
      <label>
        {ar ? 'الاتصالات المتوازية' : 'Connections'}
        <select value={segments} onChange={(event) => onSegmentsChange(Number(event.target.value))}>
          {[1, 4, 8, 16, 32].map((count) => (
            <option key={count} value={count}>
              {count}
            </option>
          ))}
        </select>
      </label>
      <label>
        {ar ? 'الطابور' : 'Queue'}
        <select value={queueId} onChange={(event) => onQueueChange(event.target.value as QueueId)}>
          <option value="main">{ar ? 'رئيسي' : 'Main'}</option>
          <option value="night">{ar ? 'ليلي' : 'Night'}</option>
          <option value="media">{ar ? 'وسائط' : 'Media'}</option>
        </select>
      </label>
      <label>
        {ar ? 'بصمة SHA-256 (اختياري)' : 'Expected SHA-256'}
        <input
          value={expectedHash}
          onChange={(event) => onExpectedHashChange(event.target.value)}
          disabled={disableSingleOnly}
          placeholder="64 hex chars"
          dir="ltr"
        />
      </label>
      <label style={{ gridColumn: '1 / -1' }}>
        {ar ? 'روابط المرايا البديلة (اختياري — رابط في كل سطر)' : 'Mirror URLs (optional, one per line)'}
        <textarea
          rows={2}
          value={mirrorsText}
          onChange={(event) => onMirrorsChange(event.target.value)}
          disabled={disableSingleOnly}
          placeholder={'https://mirror1.example.com/file.zip\nhttps://mirror2.example.com/file.zip'}
          dir="ltr"
        />
      </label>
    </div>
  );
}
