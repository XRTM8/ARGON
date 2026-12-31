import { memo, useState, useEffect, useLayoutEffect, useMemo, useRef } from 'react';
import { Search, X, ArrowDownToLine, CheckCircle2, SlidersHorizontal, Copy, Check, CheckSquare, Rows3, ArrowUpDown, Send, Trash2, ClipboardPaste } from 'lucide-react';
import type { DownloadTask } from '../types/downloader';
import type { FlowTransfer } from '../types/flow';
import { TaskCard } from './TaskCard';
import { TaskSelectionBar } from './tasks/TaskSelectionBar';
import { FlowInlineTransferRow } from './flow/FlowInlineTransferRow';
import { downloadManager } from '../core/downloadManager';
import { readClipboardText, writeClipboardText } from '../core/clipboard';

interface Props {
  tasks: DownloadTask[];
  flowTransfers?: FlowTransfer[];
  lang: 'ar' | 'en';
  mode?: 'all' | 'downloads' | 'finished';
  inspectedId?: string | null;
  onInspect?: (id: string) => void;
  onPause: (id: string) => void;
  onResume: (id: string) => void;
  onRemove: (id: string, disk?: boolean) => void;
  onClearCompleted: () => void;
  onStartImmediately?: (id: string) => void;
  onRestart?: (id: string) => void;
  onPauseAll?: () => void;
  onResumeAll?: () => void;
  onShare?: (task: DownloadTask) => void;
}

export const TaskList = memo(function TaskList({
  tasks,
  flowTransfers = [],
  lang,
  mode = 'all',
  inspectedId,
  onInspect,
  onPause,
  onResume,
  onRemove,
  onClearCompleted,
  onStartImmediately,
  onRestart,
  onShare
}: Props) {
  const ar = lang === 'ar';
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('all');
  const [category, setCategory] = useState('all');
  const [queue, setQueue] = useState('all');
  const [sort, setSort] = useState('newest');
  const [showFilters, setShowFilters] = useState(false);
  const [sortOpen, setSortOpen] = useState(false);
  const sortWrapRef = useRef<HTMLDivElement | null>(null);
  const [selectMode, setSelectMode] = useState(false);

  useEffect(() => {
    if (!sortOpen) return;
    const onPointerDown = (e: MouseEvent) => {
      if (sortWrapRef.current && !sortWrapRef.current.contains(e.target as Node)) {
        setSortOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setSortOpen(false);
    };
    document.addEventListener('mousedown', onPointerDown);
    window.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      window.removeEventListener('keydown', onKeyDown);
    };
  }, [sortOpen]);

  const sortOptions: ReadonlyArray<readonly [string, string]> = [
    ['newest', ar ? 'الأحدث' : 'Newest'],
    ['oldest', ar ? 'الأقدم' : 'Oldest'],
    ['name', ar ? 'الاسم' : 'Name'],
    ['size', ar ? 'الحجم' : 'Size']
  ];
  const activeSortLabel = sortOptions.find(([v]) => v === sort)?.[1] ?? (ar ? 'الأحدث' : 'Newest');
  const [compact, setCompact] = useState(() => {
    try {
      return localStorage.getItem('argon_list_density') === 'compact';
    } catch {
      return false;
    }
  });
  const toggleDensity = () => {
    setCompact((prev) => {
      const next = !prev;
      try {
        localStorage.setItem('argon_list_density', next ? 'compact' : 'comfortable');
      } catch {}
      return next;
    });
  };
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [selectedFlowIds, setSelectedFlowIds] = useState<Set<string>>(new Set());
  const [dismissedFlowIds, setDismissedFlowIds] = useState<Set<string>>(() => {
    try {
      const raw = localStorage.getItem('argon_dismissed_flow_ids');
      const parsed = raw ? JSON.parse(raw) : [];
      return new Set(Array.isArray(parsed) ? parsed.filter((x): x is string => typeof x === 'string') : []);
    } catch {
      return new Set();
    }
  });
  const persistDismissedFlow = (next: Set<string>) => {
    setDismissedFlowIds(next);
    try {
      localStorage.setItem('argon_dismissed_flow_ids', JSON.stringify([...next].slice(-200)));
    } catch {}
  };
  const dismissFlowIds = (ids: string[]) => {
    if (!ids.length) return;
    const next = new Set(dismissedFlowIds);
    for (const id of ids) next.add(id);
    persistDismissedFlow(next);
    setSelectedFlowIds((prev) => {
      const updated = new Set(prev);
      for (const id of ids) updated.delete(id);
      return updated;
    });
  };
  const toggleFlowSelect = (id: string) => {
    setSelectedFlowIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };
  const [confirmRemove, setConfirmRemove] = useState(false);
  const [exported, setExported] = useState(false);
  const exportedTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const statusTabsRef = useRef<HTMLDivElement | null>(null);
  const [indicator, setIndicator] = useState<{ left: number; width: number } | null>(null);

  useEffect(() => () => {
    if (exportedTimerRef.current) clearTimeout(exportedTimerRef.current);
  }, []);

  const inMode = useMemo(
    () =>
      mode === 'all'
        ? tasks
        : tasks.filter((task) => (task.status === 'completed') === (mode === 'finished')),
    [mode, tasks]
  );
  const hasActiveFilter = status !== 'all' || category !== 'all' || queue !== 'all' || sort !== 'newest';

  const visibleFlowTransfers = useMemo(
    () => flowTransfers.filter((t) => !dismissedFlowIds.has(t.id)),
    [flowTransfers, dismissedFlowIds]
  );

  const statusCounts = useMemo(() => {
    const counts = { all: inMode.length, downloading: 0, queued: 0, paused: 0, completed: 0, error: 0, flow: visibleFlowTransfers.length };
    for (let i = 0; i < inMode.length; i++) {
      const s = inMode[i].status;
      if (s in counts) counts[s as keyof typeof counts] += 1;
    }
    return counts;
  }, [inMode, visibleFlowTransfers.length]);

  const cleanableFlowIds = useMemo(
    () => visibleFlowTransfers.filter((t) => ['completed', 'error', 'cancelled'].includes(t.status)).map((t) => t.id),
    [visibleFlowTransfers]
  );
  const canCleanup = statusCounts.completed > 0 || cleanableFlowIds.length > 0;

  const filteredFlowTransfers = useMemo(() => {
    if (!visibleFlowTransfers.length) return [];
    const q = query.trim().toLowerCase();
    return visibleFlowTransfers
      .filter((t) => !q || `${t.name} ${t.peerName}`.toLowerCase().includes(q))
      .slice(0, status === 'flow' ? 50 : 10);
  }, [visibleFlowTransfers, query, status]);

  const categoryCounts = useMemo(() => {
    const counts: Record<string, number> = {};
    for (let i = 0; i < inMode.length; i++) {
      const c = inMode[i].category || 'other';
      counts[c] = (counts[c] ?? 0) + 1;
    }
    return counts;
  }, [inMode]);

  const activeCategoryKeys = useMemo(
    () => Object.keys(categoryCounts).filter((k) => categoryCounts[k] > 0),
    [categoryCounts]
  );

  const categoryLabels: Record<string, string> = ar
    ? { programs: 'برامج', archives: 'أرشيفات', media: 'وسائط', documents: 'مستندات', torrents: 'تورنت', other: 'أخرى' }
    : { programs: 'Apps', archives: 'Archives', media: 'Media', documents: 'Docs', torrents: 'Torrents', other: 'Other' };

  const labels: Record<string, string> = ar
    ? {
        all: 'كل الحالات',
        downloading: 'جارٍ التنزيل',
        queued: 'في الانتظار',
        paused: 'متوقف',
        completed: 'مكتمل',
        error: 'يحتاج انتباهك',
        flow: 'Flow'
      }
    : {
        all: 'All statuses',
        downloading: 'Downloading',
        queued: 'Queued',
        paused: 'Paused',
        completed: 'Completed',
        error: 'Needs attention',
        flow: 'Flow'
      };

  const filtered = useMemo(
    () =>
      inMode
        .filter(
          (task) =>
            (status === 'all' || task.status === status) &&
            (category === 'all' || task.category === category) &&
            (queue === 'all' || (task.queueId || 'main') === queue) &&
            (!query.trim() ||
              `${task.filename} ${task.originalUrl || task.url}`
                .toLowerCase()
                .includes(query.trim().toLowerCase()))
        )
        .sort((a, b) => {
          if (sort === 'name') return a.filename.localeCompare(b.filename, lang);
          if (sort === 'size') return b.totalBytes - a.totalBytes;
          if (sort === 'oldest') return a.createdAt - b.createdAt;

          // Default: 'newest'
          // When in 'all' mode, keep active (non-completed) downloads pinned to top
          if (mode === 'all') {
            const aCompleted = a.status === 'completed';
            const bCompleted = b.status === 'completed';
            if (aCompleted !== bCompleted) {
              return aCompleted ? 1 : -1;
            }
            if (!aCompleted && !bCompleted) {
              if (a.status === 'downloading' && b.status !== 'downloading') return -1;
              if (b.status === 'downloading' && a.status !== 'downloading') return 1;
              if (a.status === 'queued' && b.status === 'queued') {
                const pA = a.queuePriority ?? 0;
                const pB = b.queuePriority ?? 0;
                if (pA !== pB) return pB - pA;
                return a.createdAt - b.createdAt;
              }
            }
          }

          if (a.status === 'queued' && b.status === 'queued') {
            const pA = a.queuePriority ?? 0;
            const pB = b.queuePriority ?? 0;
            if (pA !== pB) return pB - pA;
            return a.createdAt - b.createdAt;
          }

          return b.createdAt - a.createdAt;
        }),
    [inMode, status, category, queue, query, sort, lang, mode]
  );

  const [visibleLimit, setVisibleLimit] = useState(50);
  const sentinelRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    setVisibleLimit(50);
  }, [query, status, category, queue, sort, mode]);

  useLayoutEffect(() => {
    const container = statusTabsRef.current;
    if (!container) {
      setIndicator(null);
      return;
    }
    const update = () => {
      const activeEl = container.querySelector<HTMLButtonElement>('[aria-selected="true"]');
      if (!activeEl) {
        setIndicator(null);
        return;
      }
      setIndicator({ left: activeEl.offsetLeft, width: activeEl.offsetWidth });
    };
    update();
    if (typeof ResizeObserver === 'undefined') return;
    const ro = new ResizeObserver(update);
    ro.observe(container);
    return () => ro.disconnect();
  }, [status, statusCounts.error, statusCounts.paused, statusCounts.flow, inMode.length, mode, lang]);

  useEffect(() => {
    if (visibleLimit >= filtered.length) return;
    const el = sentinelRef.current;
    if (!el || typeof IntersectionObserver === 'undefined') return;

    const observer = new IntersectionObserver(
      (entries) => {
        if (entries[0]?.isIntersecting) {
          setVisibleLimit((prev) => prev + 50);
        }
      },
      { rootMargin: '300px' }
    );

    observer.observe(el);
    return () => observer.disconnect();
  }, [visibleLimit, filtered.length]);

  const visibleTasks = filtered.slice(0, visibleLimit);

  const selection = filtered.filter((task) => selected.has(task.id));
  const allSelected = filtered.length > 0 && selection.length === filtered.length;
  const toggle = (id: string) => {
    setConfirmRemove(false);
    setSelected((previous) => {
      const next = new Set(previous);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  return (
    <section className="download-list" aria-label={ar ? 'قائمة التنزيلات' : 'Download list'}>
      {(inMode.length > 0 || visibleFlowTransfers.length > 0) && (
        <div className="list-tools">
          {(mode === 'all' || mode === 'downloads') && (
            <div
              ref={statusTabsRef}
              className={`quick-status-pills ${indicator ? 'has-indicator' : ''}`}
              role="tablist"
              aria-label={ar ? 'تصفية سريعة بالحالة' : 'Quick status filter'}
            >
              {indicator && (
                <span
                  className="sliding-pill-indicator"
                  aria-hidden="true"
                  style={{
                    transform: `translateX(${indicator.left}px)`,
                    width: `${indicator.width}px`
                  }}
                />
              )}
              {(['all', 'downloading', 'paused', 'completed', 'error', 'flow'] as const).map((key) => {
                const count = statusCounts[key];
                if (key === 'error' && count === 0 && status !== 'error') return null;
                if (key === 'paused' && count === 0 && status !== 'paused') return null;
                if (key === 'flow' && count === 0 && status !== 'flow') return null;
                const activePill = status === key;
                return (
                  <button
                    key={key}
                    type="button"
                    role="tab"
                    aria-selected={activePill}
                    className={`quick-status-pill ${activePill ? 'is-active' : ''}`}
                    onClick={() => setStatus(key)}
                  >
                    <span>{labels[key]}</span>
                    {count > 0 && <b dir="ltr" className="tabular-nums">{count}</b>}
                  </button>
                );
              })}
            </div>
          )}

          {inMode.length > 2 && activeCategoryKeys.length >= 2 && (
            <div className="quick-status-pills" role="tablist" aria-label={ar ? 'تصفية سريعة بالفئة' : 'Quick category filter'}>
              <button
                type="button"
                role="tab"
                aria-selected={category === 'all'}
                className={`quick-status-pill ${category === 'all' ? 'is-active' : ''}`}
                onClick={() => setCategory('all')}
              >
                <span>{ar ? 'كل الأنواع' : 'All types'}</span>
              </button>
              {activeCategoryKeys.map((key) => (
                <button
                  key={key}
                  type="button"
                  role="tab"
                  aria-selected={category === key}
                  className={`quick-status-pill ${category === key ? 'is-active' : ''}`}
                  onClick={() => setCategory(category === key ? 'all' : key)}
                >
                  <span>{categoryLabels[key] || key}</span>
                  <b dir="ltr" className="tabular-nums">{categoryCounts[key]}</b>
                </button>
              ))}
            </div>
          )}

          <div className="list-search-row">
            <div className="search-field">
              <Search size={14} />
              <input
                id="download-search"
                aria-label={ar ? 'بحث في التنزيلات' : 'Search downloads'}
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder={ar ? 'بحث…' : 'Search…'}
              />
              {query && (
                <button
                  className="icon-button"
                  style={{ width: 26, height: 26 }}
                  onClick={() => setQuery('')}
                  aria-label={ar ? 'مسح البحث' : 'Clear search'}
                >
                  <X size={13} />
                </button>
              )}
            </div>

            <div className="sort-dropdown-wrap" ref={sortWrapRef}>
              <button
                type="button"
                className={`action-button filter-toggle ${sortOpen || sort !== 'newest' ? 'is-active' : ''}`}
                aria-haspopup="menu"
                aria-expanded={sortOpen}
                onClick={() => setSortOpen((v) => !v)}
                title={ar ? 'ترتيب التنزيلات' : 'Sort downloads'}
              >
                <ArrowUpDown size={14} />
                <span>{activeSortLabel}</span>
              </button>
              {sortOpen && (
                <div className="sort-dropdown-menu" role="menu" aria-label={ar ? 'ترتيب التنزيلات' : 'Sort downloads'}>
                  {sortOptions.map(([value, label]) => {
                    const isSelected = sort === value;
                    return (
                      <button
                        key={value}
                        type="button"
                        role="menuitemradio"
                        aria-checked={isSelected}
                        className={`sort-dropdown-item ${isSelected ? 'is-selected' : ''}`}
                        onClick={() => {
                          setSort(value);
                          setSortOpen(false);
                        }}
                      >
                        <span>{label}</span>
                        {isSelected && <Check size={13} />}
                      </button>
                    );
                  })}
                </div>
              )}
            </div>

            <button
              type="button"
              className={`action-button filter-toggle ${showFilters || status !== 'all' || category !== 'all' || queue !== 'all' ? 'is-active' : ''}`}
              aria-expanded={showFilters}
              onClick={() => setShowFilters((v) => !v)}
              title={ar ? 'تصفية وترتيب' : 'Filter & sort'}
            >
              <SlidersHorizontal size={14} />
              <span>{ar ? 'تصفية' : 'Filter'}</span>
            </button>

            <button
              type="button"
              className={`action-button filter-toggle ${compact ? 'is-active' : ''}`}
              aria-pressed={compact}
              onClick={toggleDensity}
              title={ar ? 'تبديل الكثافة (مضغوط / مريح)' : 'Toggle compact density'}
              aria-label={ar ? 'تبديل الكثافة' : 'Toggle compact density'}
            >
              <Rows3 size={14} />
            </button>

            {canCleanup && !selectMode && (
              <button
                type="button"
                className="action-button"
                onClick={() => {
                  if (statusCounts.completed > 0) onClearCompleted();
                  if (cleanableFlowIds.length > 0) dismissFlowIds(cleanableFlowIds);
                }}
                title={ar ? 'تنظيف التنزيلات المكتملة وتحويلات Flow الفاشلة/الملغاة/المكتملة' : 'Clean up completed downloads and finished/failed Flow transfers'}
              >
                <Trash2 size={14} />
                <span>{ar ? 'تنظيف' : 'Clean up'}</span>
              </button>
            )}

            <button
              type="button"
              className={`action-button filter-toggle ${selectMode ? 'is-active' : ''}`}
              aria-pressed={selectMode}
              onClick={() => {
                setSelectMode((v) => {
                  if (v) {
                    setSelected(new Set());
                    setSelectedFlowIds(new Set());
                    setConfirmRemove(false);
                  }
                  return !v;
                });
              }}
              title={ar ? 'تحديد متعدد' : 'Select items'}
            >
              <CheckSquare size={14} />
              <span>{ar ? 'تحديد' : 'Select'}</span>
            </button>
          </div>

          {showFilters && (
            <div className="list-filters">
              {(mode === 'all' || mode === 'downloads') && (
                <select aria-label={ar ? 'الحالة' : 'Status'} value={status} onChange={(event) => setStatus(event.target.value)}>
                  {Object.entries(labels).map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              )}
              <select aria-label={ar ? 'النوع' : 'Type'} value={category} onChange={(event) => setCategory(event.target.value)}>
                {[
                  ['all', ar ? 'كل الأنواع' : 'All types'],
                  ['programs', ar ? 'برامج' : 'Apps'],
                  ['archives', ar ? 'أرشيف' : 'Archives'],
                  ['media', ar ? 'وسائط' : 'Media'],
                  ['documents', ar ? 'مستندات' : 'Docs'],
                  ['torrents', ar ? 'تورنت' : 'Torrents'],
                  ['other', ar ? 'أخرى' : 'Other']
                ].map(([value, label]) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
              <select aria-label={ar ? 'الطابور' : 'Queue'} value={queue} onChange={(event) => setQueue(event.target.value)}>
                <option value="all">{ar ? 'كل الطوابير' : 'All queues'}</option>
                <option value="main">{ar ? 'رئيسي' : 'Main'}</option>
                <option value="night">{ar ? 'ليلي' : 'Night'}</option>
                <option value="media">{ar ? 'وسائط' : 'Media'}</option>
              </select>
              <button
                type="button"
                className="text-button"
                onClick={() => {
                  const text = downloadManager.exportUrls(mode === 'finished' ? 'completed' : 'active');
                  void writeClipboardText(text)
                    .then(() => {
                      setExported(true);
                      if (exportedTimerRef.current) clearTimeout(exportedTimerRef.current);
                      exportedTimerRef.current = setTimeout(() => setExported(false), 1600);
                    })
                    .catch(() => {});
                }}
              >
                {exported ? <Check size={13} className="status-ok" /> : <Copy size={13} />}
                <span>{exported ? (ar ? 'نُسخت' : 'Copied') : ar ? 'نسخ الروابط' : 'Copy URLs'}</span>
              </button>
            </div>
          )}
        </div>
      )}

      <TaskSelectionBar
        lang={lang}
        selection={selection}
        confirmRemove={confirmRemove}
        onToggleConfirmRemove={() => setConfirmRemove(!confirmRemove)}
        onPause={onPause}
        onResume={onResume}
        onRemove={onRemove}
        onClearSelection={() => {
          setSelected(new Set());
          setConfirmRemove(false);
        }}
      />

      {selectMode && selectedFlowIds.size > 0 && (
        <div className="list-selection-bar" role="status">
          <span>
            {ar
              ? <>تم تحديد <bdi dir="ltr" className="tabular-nums">{selectedFlowIds.size}</bdi> من تحويلات Flow</>
              : <><bdi dir="ltr" className="tabular-nums">{selectedFlowIds.size}</bdi> Flow transfer(s) selected</>}
          </span>
          <div className="list-selection-bar-actions">
            <button
              type="button"
              className="action-button text-danger"
              onClick={() => dismissFlowIds([...selectedFlowIds])}
            >
              <Trash2 size={14} />
              <span>{ar ? 'إزالة المحدد' : 'Remove selected'}</span>
            </button>
            <button
              type="button"
              className="action-button"
              onClick={() => setSelectedFlowIds(new Set())}
            >
              {ar ? 'إلغاء' : 'Clear'}
            </button>
          </div>
        </div>
      )}

      {(status === 'flow' ? filteredFlowTransfers.length > 0 : (filtered.length > 0 || (status === 'all' && filteredFlowTransfers.length > 0))) ? (
        <div className={`download-table ${selectMode ? 'is-select-mode' : ''} ${compact ? 'is-compact' : ''}`.trim()}>
          {status !== 'flow' && selectMode && (
            <div className="list-column-head">
              <label>
                <input
                  type="checkbox"
                  checked={allSelected}
                  onChange={() => {
                    setSelected(allSelected ? new Set() : new Set(filtered.map((task) => task.id)));
                    setConfirmRemove(false);
                  }}
                  aria-label={ar ? 'تحديد الكل' : 'Select all'}
                />
                <span>{ar ? 'تحديد الكل' : 'Select all'}</span>
              </label>
              <span />
              <span />
              <span />
            </div>
          )}
          {status !== 'flow' && visibleTasks.map((task, index) => {
            const showCompletedDivider =
              mode === 'all' &&
              task.status === 'completed' &&
              index > 0 &&
              visibleTasks[index - 1].status !== 'completed';

            return (
              <div key={task.id} style={{ display: 'contents' }}>
                {showCompletedDivider && (
                  <div className="list-section-divider">
                    <CheckCircle2 size={13} />
                    <span>{ar ? 'التنزيلات المكتملة' : 'Completed downloads'}</span>
                  </div>
                )}
                <TaskCard
                  task={task}
                  lang={lang}
                  onPause={onPause}
                  onResume={onResume}
                  onRemove={onRemove}
                  onStartImmediately={onStartImmediately}
                  onRestart={onRestart}
                  onShare={onShare}
                  isSelected={selected.has(task.id)}
                  isInspected={inspectedId === task.id}
                  onInspect={onInspect}
                  onToggleSelect={toggle}
                />
              </div>
            );
          })}
          {(status === 'flow' || (status === 'all' && mode === 'all' && filteredFlowTransfers.length > 0)) && (
            <div style={{ display: 'contents' }}>
              {status === 'all' && filtered.length > 0 && (
                <div className="list-section-divider flow-section-divider">
                  <Send size={12} />
                  <span>{ar ? 'تحويلات Flow المحلية' : 'Local Flow transfers'}</span>
                </div>
              )}
              {filteredFlowTransfers.map((transfer) => (
                <FlowInlineTransferRow
                  key={`flow-${transfer.id}`}
                  transfer={transfer}
                  lang={lang}
                  isSelected={selectedFlowIds.has(transfer.id)}
                  onToggleSelect={toggleFlowSelect}
                  onDismiss={(id) => dismissFlowIds([id])}
                />
              ))}
            </div>
          )}
          {status !== 'flow' && visibleLimit < filtered.length && (
            <div ref={sentinelRef} style={{ display: 'flex', justifyContent: 'center', padding: '16px' }}>
              <button
                type="button"
                className="action-button"
                onClick={() => setVisibleLimit((prev) => prev + 50)}
              >
                {ar
                  ? <>عرض المزيد (<bdi dir="ltr" className="tabular-nums">{filtered.length - visibleLimit}</bdi> متبقية)</>
                  : <>Show more (<bdi dir="ltr" className="tabular-nums">{filtered.length - visibleLimit}</bdi> remaining)</>}
              </button>
            </div>
          )}
        </div>
      ) : (
        <div className="download-empty">
          <div className="empty-file" aria-hidden="true">
            {mode === 'finished' ? <CheckCircle2 size={24} /> : <ArrowDownToLine size={24} />}
          </div>
          <h2>
            {inMode.length > 0
              ? ar ? 'لا توجد نتائج مطابقة' : 'No matching downloads'
              : mode === 'finished'
                ? ar ? 'لا توجد تنزيلات مكتملة' : 'No completed downloads'
                : ar ? 'لا توجد تنزيلات' : 'No downloads'}
          </h2>
          {inMode.length > 0 ? (
            <p className="empty-subtitle">
              {ar ? 'جرب تغيير خيارات التصفية أو البحث' : 'Try changing your search or filter criteria'}
            </p>
          ) : (
            <>
              <p className="empty-subtitle">
                {ar
                  ? 'الصق رابطاً أو أسقط ملفاً أو ملف .torrent لبدء التنزيل.'
                  : 'Paste a URL or drop a file or .torrent to start downloading.'}
              </p>
              {mode !== 'finished' && (
                <>
                  <button
                    type="button"
                    className="action-button primary"
                    style={{ marginTop: 14 }}
                    onClick={() => {
                      const input = document.getElementById('download-url') as HTMLInputElement | HTMLTextAreaElement | null;
                      void readClipboardText().then((text) => {
                        const clean = text?.trim();
                        if (clean && input) {
                          const proto = input instanceof HTMLTextAreaElement
                            ? HTMLTextAreaElement.prototype
                            : HTMLInputElement.prototype;
                          const setter = Object.getOwnPropertyDescriptor(proto, 'value')?.set;
                          setter?.call(input, clean);
                          input.dispatchEvent(new Event('input', { bubbles: true }));
                        }
                        input?.focus();
                      }).catch(() => input?.focus());
                    }}
                  >
                    <ClipboardPaste size={15} />
                    <span>{ar ? 'لصق من الحافظة' : 'Paste from clipboard'}</span>
                  </button>
                  <div className="empty-shortcuts" aria-hidden="true">
                    <span><kbd dir="ltr">Ctrl+V</kbd> {ar ? 'لصق' : 'Paste'}</span>
                    <span><kbd dir="ltr">Ctrl+N</kbd> {ar ? 'رابط جديد' : 'New link'}</span>
                    <span><kbd dir="ltr">Ctrl+K</kbd> {ar ? 'الأوامر' : 'Commands'}</span>
                  </div>
                </>
              )}
            </>
          )}
          {(hasActiveFilter || query.trim().length > 0) && (
            <button
              type="button"
              className="action-button"
              style={{ marginTop: 12 }}
              onClick={() => {
                setQuery('');
                setStatus('all');
                setCategory('all');
                setQueue('all');
                setSort('newest');
              }}
            >
              {ar ? 'مسح التصفية' : 'Clear filters'}
            </button>
          )}
        </div>
      )}
    </section>
  );
}, (prev, next) => (
  prev.tasks === next.tasks
  && prev.flowTransfers === next.flowTransfers
  && prev.lang === next.lang
  && prev.mode === next.mode
  && prev.inspectedId === next.inspectedId
));
