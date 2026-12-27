import { useEffect, useMemo, useState } from 'react';
import { ArrowDownToLine, CheckSquare, Square } from 'lucide-react';
import { downloadHost, guessLinkCategory, guessLinkFilename, type GrabCategory } from '../../core/downloadInput';

interface Props {
  lang: 'ar' | 'en';
  urls: string[];
  onDownloadSelected: (selected: string[]) => void;
  onClear: () => void;
}

const CATEGORY_LABELS: Record<GrabCategory, { ar: string; en: string }> = {
  programs: { ar: 'برامج', en: 'Programs' },
  archives: { ar: 'أرشيفات', en: 'Archives' },
  media: { ar: 'وسائط', en: 'Media' },
  documents: { ar: 'مستندات', en: 'Docs' },
  torrents: { ar: 'تورنت', en: 'Torrents' },
  other: { ar: 'أخرى', en: 'Other' }
};

export function LinkGrabberPanel({ lang, urls, onDownloadSelected, onClear }: Props) {
  const ar = lang === 'ar';
  const [filter, setFilter] = useState<'all' | GrabCategory>('all');
  const [selected, setSelected] = useState<Set<string>>(() => new Set(urls));

  useEffect(() => {
    setSelected(new Set(urls));
    setFilter('all');
  }, [urls.join('\n')]);

  const items = useMemo(
    () =>
      urls.map((url) => ({
        url,
        name: guessLinkFilename(url),
        host: downloadHost(url),
        category: guessLinkCategory(url)
      })),
    [urls]
  );

  const counts = useMemo(() => {
    const map: Partial<Record<GrabCategory, number>> = {};
    for (const item of items) {
      map[item.category] = (map[item.category] ?? 0) + 1;
    }
    return map;
  }, [items]);

  const activeCategories = (Object.keys(counts) as GrabCategory[]).filter((c) => (counts[c] ?? 0) > 0);
  const visible = filter === 'all' ? items : items.filter((item) => item.category === filter);
  const visibleSelectedCount = visible.filter((item) => selected.has(item.url)).length;
  const allVisibleSelected = visible.length > 0 && visibleSelectedCount === visible.length;
  const totalSelected = items.filter((item) => selected.has(item.url)).map((item) => item.url);

  const toggleAllVisible = () => {
    setSelected((prev) => {
      const next = new Set(prev);
      if (allVisibleSelected) {
        for (const item of visible) next.delete(item.url);
      } else {
        for (const item of visible) next.add(item.url);
      }
      return next;
    });
  };

  const toggleOne = (url: string) => {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(url)) next.delete(url);
      else next.add(url);
      return next;
    });
  };

  return (
    <div className="media-probe-box" aria-label={ar ? 'معاينة الروابط' : 'Link grabber'}>
      <div className="media-probe-head" style={{ flexWrap: 'wrap', gap: 8 }}>
        <strong style={{ fontSize: 12.5 }}>
          {ar ? `الروابط المكتشفة (${urls.length})` : `Grabbed links (${urls.length})`}
        </strong>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
          <button type="button" className="text-button" onClick={toggleAllVisible}>
            {allVisibleSelected ? <CheckSquare size={13} /> : <Square size={13} />}
            <span>{allVisibleSelected ? (ar ? 'إلغاء الكل' : 'Deselect all') : (ar ? 'تحديد الكل' : 'Select all')}</span>
          </button>
          <button type="button" className="text-button" onClick={onClear}>
            {ar ? 'إلغاء' : 'Clear'}
          </button>
        </div>
      </div>

      {activeCategories.length > 1 && (
        <div className="quick-status-pills" role="tablist" aria-label={ar ? 'تصفية الروابط حسب الفئة' : 'Filter links by category'}>
          <button
            type="button"
            role="tab"
            aria-selected={filter === 'all'}
            className={`quick-status-pill ${filter === 'all' ? 'is-active' : ''}`}
            onClick={() => setFilter('all')}
          >
            <span>{ar ? 'الكل' : 'All'}</span>
            <b dir="ltr">{items.length}</b>
          </button>
          {activeCategories.map((cat) => (
            <button
              key={cat}
              type="button"
              role="tab"
              aria-selected={filter === cat}
              className={`quick-status-pill ${filter === cat ? 'is-active' : ''}`}
              onClick={() => setFilter(cat)}
            >
              <span>{ar ? CATEGORY_LABELS[cat].ar : CATEGORY_LABELS[cat].en}</span>
              <b dir="ltr">{counts[cat]}</b>
            </button>
          ))}
        </div>
      )}

      <div style={{ maxHeight: 200, overflowY: 'auto', display: 'grid', gap: 4 }}>
        {visible.map((item) => {
          const checked = selected.has(item.url);
          return (
            <label
              key={item.url}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                padding: '6px 8px',
                borderRadius: 6,
                background: checked ? 'var(--argon-panel)' : 'transparent',
                border: '1px solid var(--argon-border)',
                cursor: 'pointer',
                fontSize: 12
              }}
            >
              <input
                type="checkbox"
                checked={checked}
                onChange={() => toggleOne(item.url)}
              />
              <span dir="auto" style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap', color: 'var(--argon-bright)' }}>
                {item.name}
              </span>
              <span dir="ltr" style={{ fontSize: 10.5, color: 'var(--argon-subtle)', flexShrink: 0 }}>
                {item.host}
              </span>
              <span className="queue-pill" style={{ flexShrink: 0 }}>
                {ar ? CATEGORY_LABELS[item.category].ar : CATEGORY_LABELS[item.category].en}
              </span>
            </label>
          );
        })}
      </div>

      <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
        <button
          type="button"
          className="action-button primary"
          disabled={totalSelected.length === 0}
          onClick={() => onDownloadSelected(totalSelected)}
        >
          <ArrowDownToLine size={14} />
          <span>
            {ar ? `تنزيل المحدد (${totalSelected.length})` : `Download selected (${totalSelected.length})`}
          </span>
        </button>
      </div>
    </div>
  );
}
