import { HardDrive, FolderOpen } from 'lucide-react';
import { useFlow } from '../../core/useFlow';
import { nativeRuntime } from '../../core/flowClient';
import { isAndroidClient, readablePath, runFlow, type FlowLang } from './flowHelpers';

export function SharingSettings({ lang }: { lang: FlowLang }) {
  const { snapshot, pending, client } = useFlow();
  const ar = lang === 'ar';

  return (
    <section className="glass-panel" style={{ padding: 18 }}>
      <div className="section-title">
        <h2>
          <HardDrive size={16} className="accent-text" />
          <span>{ar ? 'مسار استلام ملفات المشاركة' : 'Sharing Storage'}</span>
        </h2>
        <span>Flow v2.0</span>
      </div>

      <label style={{ fontSize: 12, color: 'var(--argon-muted)', display: 'block', marginBottom: 8 }}>
        {ar ? 'مجلد حفظ الملفات المستلمة عبر الشبكة المحلية:' : 'Directory for files received over local network:'}
      </label>

      <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
        <code
          dir="ltr"
          style={{
            flex: 1,
            minWidth: 180,
            padding: '8px 11px',
            background: 'var(--argon-input-bg)',
            borderRadius: 7,
            border: '1px solid var(--argon-border)',
            fontSize: 11.5,
            color: 'var(--argon-bright)',
            fontFamily: 'monospace'
          }}
        >
          {readablePath(snapshot?.receiveDirectory || '—')}
        </code>

        {!isAndroidClient() && (
          <button
            className="action-button"
            disabled={!nativeRuntime() || pending.includes('flow_choose_receive_directory')}
            onClick={() => runFlow(client.execute('flow_choose_receive_directory'))}
          >
            <FolderOpen size={14} />
            <span>{ar ? 'تغيير المجلد' : 'Browse'}</span>
          </button>
        )}
      </div>

      <p className="privacy-caption">
        {isAndroidClient()
          ? ar
            ? 'على أندرويد يتم حفظ الملفات المستلمة داخل مساحة التطبيق لضمان الأمان.'
            : 'On Android, incoming transfers are stored within application sandbox for security.'
          : ar
            ? 'تُحفظ الملفات مع التأكد من عدم استبدال أي ملف قائم يحمل الاسم نفسه.'
            : 'Files are safely committed without overwriting pre-existing files.'}
      </p>
    </section>
  );
}
