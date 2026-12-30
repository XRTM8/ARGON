import { memo } from 'react';
import {
  ArrowDownToLine,
  Send,
  History,
  Puzzle,
  Sliders
} from 'lucide-react';
import type { DownloadStats } from '../types/downloader';

export type MainViewTab = 'downloads' | 'sharing' | 'clipboard' | 'history' | 'browser' | 'settings';
export const CURRENT_VERSION = '3.4.6';

interface Props {
  lang: 'ar' | 'en';
  activeTab: MainViewTab;
  onTabChange: (tab: MainViewTab) => void;
  activeCount: number;
  runtime: 'preview' | 'starting' | 'ready' | 'error';
  stats?: DownloadStats;
}

export const Header = memo(function Header({ lang, activeTab, onTabChange, activeCount, runtime }: Props) {
  const ar = lang === 'ar';
  const isFlowActive = activeTab === 'sharing' || activeTab === 'clipboard';

  const links: Array<{
    id: MainViewTab;
    label: string;
    icon: typeof ArrowDownToLine;
    count?: number;
    active: boolean;
    hideOnMobile?: boolean;
  }> = [
    {
      id: 'downloads',
      label: ar ? 'التنزيلات' : 'Downloads',
      icon: ArrowDownToLine,
      count: activeCount,
      active: activeTab === 'downloads'
    },
    {
      id: 'sharing',
      label: ar ? 'المشاركة' : 'Share',
      icon: Send,
      active: isFlowActive
    },
    {
      id: 'history',
      label: ar ? 'السجل' : 'History',
      icon: History,
      active: activeTab === 'history'
    },
    {
      id: 'browser',
      label: ar ? 'المتصفح' : 'Extension',
      icon: Puzzle,
      active: activeTab === 'browser',
      hideOnMobile: true
    }
  ];

  return (
    <aside className="argon-sidebar">
      <div className="argon-brand" dir={ar ? 'rtl' : 'ltr'}>
        <div className="argon-brand-text">
          <strong>{ar ? 'آرغون' : 'ARGON'}</strong>
        </div>
      </div>

      <nav className="sidebar-navigation" aria-label={ar ? 'أقسام التطبيق' : 'Application sections'}>
        {links.map(({ id, label, icon: Icon, count, active, hideOnMobile }) => (
          <button
            key={id}
            type="button"
            className={`${active ? 'is-active' : ''} ${hideOnMobile ? 'hide-on-mobile' : ''}`.trim()}
            aria-current={active ? 'page' : undefined}
            onClick={() => onTabChange(id)}
          >
            <Icon size={17} />
            <span>{label}</span>
            {Boolean(count && count > 0) && <b>{count}</b>}
          </button>
        ))}
        <button
          type="button"
          className={`sidebar-mobile-settings ${activeTab === 'settings' ? 'is-active' : ''}`}
          aria-current={activeTab === 'settings' ? 'page' : undefined}
          onClick={() => onTabChange('settings')}
        >
          <Sliders size={17} />
          <span>{ar ? 'الإعدادات' : 'Settings'}</span>
        </button>
      </nav>

      <div className="sidebar-bottom">
        <button
          type="button"
          className={`sidebar-settings-btn ${activeTab === 'settings' ? 'is-active' : ''}`}
          aria-current={activeTab === 'settings' ? 'page' : undefined}
          onClick={() => onTabChange('settings')}
        >
          <Sliders size={17} />
          <span>{ar ? 'الإعدادات' : 'Settings'}</span>
        </button>
        {runtime !== 'ready' && (
          <div className="engine-status-pill">
            <span className="status-dot offline" />
            <span>
              {({
                preview: ar ? 'معاينة' : 'Preview',
                starting: ar ? 'جاري التشغيل…' : 'Starting…',
                ready: '',
                error: ar ? 'غير متصل' : 'Offline'
              })[runtime]}
            </span>
          </div>
        )}
      </div>
    </aside>
  );
});

export default Header;
