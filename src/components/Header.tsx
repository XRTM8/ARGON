import {
  ArrowDownToLine,
  Send,
  History,
  Puzzle,
  Sliders
} from 'lucide-react';
import { ArgonMark } from './ArgonMark';
import type { DownloadStats } from '../types/downloader';

export type MainViewTab = 'downloads' | 'sharing' | 'clipboard' | 'history' | 'browser' | 'settings';
export const CURRENT_VERSION = '3.2.10';

interface Props {
  lang: 'ar' | 'en';
  activeTab: MainViewTab;
  onTabChange: (tab: MainViewTab) => void;
  stats: DownloadStats;
  runtime: 'preview' | 'starting' | 'ready' | 'error';
}

export function Header({ lang, activeTab, onTabChange, stats, runtime }: Props) {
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
      count: stats.activeCount,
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
    },
    {
      id: 'settings',
      label: ar ? 'الإعدادات' : 'Settings',
      icon: Sliders,
      active: activeTab === 'settings'
    }
  ];

  return (
    <aside className="argon-sidebar">
      <div className="argon-brand" dir={ar ? 'rtl' : 'ltr'}>
        <div className="argon-emblem-wrap">
          <ArgonMark size={22} />
        </div>
        <div className="argon-brand-text">
          <div className="argon-brand-title-row">
            <strong>{ar ? 'آرغون' : 'ARGON'}</strong>
            <span className="argon-version-pill" dir="ltr">v{CURRENT_VERSION}</span>
          </div>
          <span>{ar ? 'استوديو التنزيلات' : 'DOWNLOAD STUDIO'}</span>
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
      </nav>

      <div className="sidebar-bottom">
        <div className="engine-status-pill">
          <span className={`status-dot ${runtime !== 'ready' ? 'offline' : ''}`} />
          <span>
            {({
              preview: ar ? 'معاينة' : 'Preview',
              starting: ar ? 'جاري التشغيل…' : 'Starting…',
              ready: ar ? 'المحرك جاهز' : 'Engine ready',
              error: ar ? 'متوقف' : 'Offline'
            })[runtime]}
          </span>
        </div>
      </div>
    </aside>
  );
}

export default Header;
