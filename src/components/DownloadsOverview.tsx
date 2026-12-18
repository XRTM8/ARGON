import { ArrowDownToLine, CheckCircle2, Clock3 } from 'lucide-react';
import type { DownloadStats } from '../types/downloader';

export function DownloadsOverview({ lang, stats }: { lang: 'ar' | 'en'; stats: DownloadStats }) {
  const ar = lang === 'ar';
  const metrics = [
    { label: ar ? 'قيد التنزيل' : 'Downloading', value: stats.activeCount, Icon: ArrowDownToLine, tone: 'active' },
    { label: ar ? 'في الانتظار' : 'Queued', value: stats.queuedCount, Icon: Clock3, tone: 'queued' },
    { label: ar ? 'مكتملة' : 'Completed', value: stats.completedCount, Icon: CheckCircle2, tone: 'completed' }
  ];
  return (
    <section className="downloads-overview" aria-label={ar ? 'نظرة عامة على التنزيلات' : 'Downloads overview'}>
      <div className="downloads-overview-heading">
        <span className="overview-eyebrow">ARGON</span>
        <h1>{ar ? 'التنزيلات' : 'Downloads'}</h1>
        <p>{ar ? 'أضف روابطك وتابع ملفاتك من مكان واحد.' : 'Add links and manage your files in one place.'}</p>
      </div>
      <div className="overview-metrics">
        {metrics.map(({ label, value, Icon, tone }) => (
          <div className={`overview-metric is-${tone}`} key={tone}>
            <span className="overview-icon" aria-hidden="true"><Icon size={17} /></span>
            <div><strong>{value.toLocaleString(lang === 'ar' ? 'ar' : 'en')}</strong><span>{label}</span></div>
          </div>
        ))}
      </div>
    </section>
  );
}
