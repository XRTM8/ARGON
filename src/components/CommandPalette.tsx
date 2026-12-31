import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import {
  Search,
  Pause,
  Play,
  Sun,
  Moon,
  Globe,
  Gauge,
  ArrowDownToLine,
  Send,
  Sliders,
  History,
  Puzzle,
  Minimize2,
  CornerDownLeft
} from 'lucide-react';
import type { MainViewTab } from './Header';

type CommandGroup = 'actions' | 'navigation' | 'preferences';

interface CommandItem {
  id: string;
  group: CommandGroup;
  label: string;
  displayLabel?: ReactNode;
  hint?: string;
  icon: typeof Search;
  run: () => void;
}

interface Props {
  open: boolean;
  onClose: () => void;
  lang: 'ar' | 'en';
  theme: 'dark' | 'light';
  onNavigate: (tab: MainViewTab) => void;
  onPauseAll: () => void;
  onResumeAll: () => void;
  onToggleTheme: () => void;
  onToggleLang: () => void;
  onSetSpeedLimit: (bytesPerSec: number) => void;
  onFocusIntake: () => void;
  onEnterMiniMode?: () => void;
}

export function CommandPalette({
  open,
  onClose,
  lang,
  theme,
  onNavigate,
  onPauseAll,
  onResumeAll,
  onToggleTheme,
  onToggleLang,
  onSetSpeedLimit,
  onFocusIntake,
  onEnterMiniMode
}: Props) {
  const ar = lang === 'ar';
  const [query, setQuery] = useState('');
  const [activeIndex, setActiveIndex] = useState(0);
  const inputRef = useRef<HTMLInputElement>(null);
  const listRef = useRef<HTMLDivElement>(null);

  const items: CommandItem[] = useMemo(
    () => [
      {
        id: 'new-download',
        group: 'actions',
        label: ar ? 'إضافة رابط تنزيل جديد' : 'New download link',
        hint: 'Ctrl+N',
        icon: ArrowDownToLine,
        run: () => { onNavigate('downloads'); onFocusIntake(); }
      },
      {
        id: 'pause-all',
        group: 'actions',
        label: ar ? 'إيقاف جميع التنزيلات مؤقتاً' : 'Pause all active downloads',
        icon: Pause,
        run: onPauseAll
      },
      {
        id: 'resume-all',
        group: 'actions',
        label: ar ? 'استئناف جميع التنزيلات' : 'Resume all paused downloads',
        icon: Play,
        run: onResumeAll
      },
      {
        id: 'speed-unlimited',
        group: 'actions',
        label: ar ? 'سرعة التنزيل: غير محدودة' : 'Speed limit: Unlimited',
        icon: Gauge,
        run: () => onSetSpeedLimit(0)
      },
      {
        id: 'speed-2m',
        group: 'actions',
        label: ar ? 'تقييد السرعة إلى 2 MB/s' : 'Throttle speed to 2 MB/s',
        displayLabel: ar ? (
          <>تقييد السرعة إلى <bdi dir="ltr">2 MB/s</bdi></>
        ) : (
          'Throttle speed to 2 MB/s'
        ),
        icon: Gauge,
        run: () => onSetSpeedLimit(2 * 1024 * 1024)
      },
      {
        id: 'speed-5m',
        group: 'actions',
        label: ar ? 'تقييد السرعة إلى 5 MB/s' : 'Throttle speed to 5 MB/s',
        displayLabel: ar ? (
          <>تقييد السرعة إلى <bdi dir="ltr">5 MB/s</bdi></>
        ) : (
          'Throttle speed to 5 MB/s'
        ),
        icon: Gauge,
        run: () => onSetSpeedLimit(5 * 1024 * 1024)
      },
      ...(onEnterMiniMode
        ? [
            {
              id: 'mini-mode',
              group: 'actions' as CommandGroup,
              label: ar ? 'الوضع المصغّر' : 'Mini Mode',
              icon: Minimize2,
              run: onEnterMiniMode
            }
          ]
        : []),
      {
        id: 'nav-sharing',
        group: 'navigation',
        label: ar ? 'الانتقال إلى المشاركة المحلية' : 'Open Local Sharing',
        icon: Send,
        run: () => onNavigate('sharing')
      },
      {
        id: 'nav-history',
        group: 'navigation',
        label: ar ? 'الانتقال إلى سجل العمليات' : 'Open Activity Log',
        icon: History,
        run: () => onNavigate('history')
      },
      {
        id: 'nav-browser',
        group: 'navigation',
        label: ar ? 'إعداد إضافة المتصفح' : 'Open Browser Extension Setup',
        icon: Puzzle,
        run: () => onNavigate('browser')
      },
      {
        id: 'nav-settings',
        group: 'navigation',
        label: ar ? 'فتح الإعدادات' : 'Open Settings',
        icon: Sliders,
        run: () => onNavigate('settings')
      },
      {
        id: 'toggle-theme',
        group: 'preferences',
        label:
          theme === 'dark'
            ? ar ? 'التبديل إلى المظهر الفاتح' : 'Switch to Light theme'
            : ar ? 'التبديل إلى المظهر الداكن' : 'Switch to Dark theme',
        icon: theme === 'dark' ? Sun : Moon,
        run: onToggleTheme
      },
      {
        id: 'toggle-lang',
        group: 'preferences',
        label: ar ? 'تغيير اللغة إلى English' : 'Switch language to العربية',
        icon: Globe,
        run: onToggleLang
      }
    ],
    [ar, theme, onNavigate, onFocusIntake, onPauseAll, onResumeAll, onSetSpeedLimit, onToggleTheme, onToggleLang, onEnterMiniMode]
  );

  const groupLabels: Record<CommandGroup, string> = {
    actions: ar ? 'إجراءات سريعة' : 'Quick Actions',
    navigation: ar ? 'التنقل' : 'Navigation',
    preferences: ar ? 'التفضيلات' : 'Preferences'
  };

  const filtered = items.filter((item) =>
    !query.trim() || item.label.toLowerCase().includes(query.trim().toLowerCase())
  );

  useEffect(() => {
    if (!open) return;
    setQuery('');
    setActiveIndex(0);
    const timer = setTimeout(() => inputRef.current?.focus(), 20);
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => {
      clearTimeout(timer);
      window.removeEventListener('keydown', onKeyDown);
    };
  }, [open, onClose]);

  useEffect(() => {
    if (!open) return;
    const el = listRef.current?.querySelector<HTMLElement>(`[data-cmd-index="${activeIndex}"]`);
    el?.scrollIntoView({ block: 'nearest' });
  }, [activeIndex, open, filtered.length]);

  if (!open) return null;

  return (
    <div className="dialog-backdrop command-backdrop" onClick={onClose}>
      <div
        className="command-palette"
        role="dialog"
        aria-modal="true"
        aria-label={ar ? 'لوحة الأوامر السريعة' : 'Command Palette'}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="command-search">
          <Search size={16} />
          <input
            ref={inputRef}
            role="combobox"
            aria-expanded="true"
            aria-controls="command-palette-listbox"
            aria-activedescendant={filtered[activeIndex] ? `cmd-opt-${filtered[activeIndex].id}` : undefined}
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setActiveIndex(0);
            }}
            onKeyDown={(e) => {
              if (e.key === 'Escape') onClose();
              else if (e.key === 'ArrowDown') {
                e.preventDefault();
                setActiveIndex((i) => Math.min(filtered.length - 1, i + 1));
              } else if (e.key === 'ArrowUp') {
                e.preventDefault();
                setActiveIndex((i) => Math.max(0, i - 1));
              } else if (e.key === 'Enter' && filtered[activeIndex]) {
                e.preventDefault();
                filtered[activeIndex].run();
                onClose();
              }
            }}
            placeholder={ar ? 'اكتب أمراً أو انتقل إلى قسم…' : 'Type a command or jump to a view…'}
          />
          <kbd dir="ltr">ESC</kbd>
        </div>

        <div className="command-list" id="command-palette-listbox" role="listbox" aria-label={ar ? 'الأوامر' : 'Commands'} ref={listRef}>
          {filtered.length > 0 ? (
            filtered.map((item, idx) => {
              const Icon = item.icon;
              const isFocused = idx === activeIndex;
              const showGroupHeader = idx === 0 || filtered[idx - 1].group !== item.group;
              return (
                <div key={item.id} role="presentation">
                  {showGroupHeader && (
                    <div className="command-group-label" role="presentation" aria-hidden="true">
                      {groupLabels[item.group]}
                    </div>
                  )}
                  <button
                    type="button"
                    id={`cmd-opt-${item.id}`}
                    role="option"
                    aria-selected={isFocused}
                    data-cmd-index={idx}
                    className={`command-item ${isFocused ? 'is-focused' : ''}`}
                    onMouseEnter={() => setActiveIndex(idx)}
                    onClick={() => {
                      item.run();
                      onClose();
                    }}
                  >
                    <span className="command-item-meta">
                      <Icon size={15} className="accent-text" />
                      <span>{item.displayLabel ?? item.label}</span>
                    </span>
                    <span className="command-item-trailing">
                      {item.hint && <kbd dir="ltr">{item.hint}</kbd>}
                      {isFocused && <CornerDownLeft size={13} className="command-enter-icon" aria-hidden="true" />}
                    </span>
                  </button>
                </div>
              );
            })
          ) : (
            <div className="quiet-empty" style={{ padding: 28 }}>
              <p>{ar ? 'لا توجد أوامر مطابقة.' : 'No matching commands.'}</p>
            </div>
          )}
        </div>

        <div className="command-footer" aria-hidden="true">
          <span>
            <kbd dir="ltr">↑↓</kbd> {ar ? 'للتنقل' : 'Navigate'}
          </span>
          <span>
            <kbd dir="ltr">Enter</kbd> {ar ? 'للتنفيذ' : 'Run'}
          </span>
          <span>
            <kbd dir="ltr">Esc</kbd> {ar ? 'للإغلاق' : 'Close'}
          </span>
        </div>
      </div>
    </div>
  );
}
