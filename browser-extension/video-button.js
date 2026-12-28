(() => {
  if (window.top !== window || window.__argonVideoButtonReady) return;
  window.__argonVideoButtonReady = true;
  const host = document.createElement('span');
  host.style.cssText = 'all:initial;position:fixed;z-index:2147483646;display:none;pointer-events:none;';
  const shadow = host.attachShadow({ mode: 'closed' });
  const style = document.createElement('style');
  style.textContent = '@keyframes argonBtnIn{0%{opacity:0;transform:translateY(-4px) scale(0.96)}100%{opacity:1;transform:translateY(0) scale(1)}}button{font:600 12px/1.3 "Tajawal","Segoe UI",Tahoma,system-ui,sans-serif;display:flex;align-items:center;gap:7px;background:rgba(16,20,30,0.92);backdrop-filter:blur(10px);-webkit-backdrop-filter:blur(10px);color:#F3F4F6;border:1px solid rgba(255,255,255,0.14);border-radius:8px;padding:6px 11px;cursor:pointer;pointer-events:auto;box-shadow:0 6px 18px rgba(0,0,0,0.4);transition:background-color .14s ease,border-color .14s ease,transform .12s ease;animation:argonBtnIn .16s cubic-bezier(0.16,1,0.3,1)}button:hover{background:#171D29;border-color:#5C9DFF;transform:translateY(-1px)}button:active{transform:scale(0.96)}button:focus-visible{outline:2px solid #5C9DFF;outline-offset:2px}button:disabled{opacity:.72;cursor:wait}button.is-ok{border-color:#10B981;color:#A7F3D0}button.is-err{border-color:#EF4444;color:#FCA5A5}.kind{font:700 9.5px/1 ui-monospace,Menlo,Consolas,monospace;padding:2px 5px;border-radius:5px;background:rgba(92,157,255,0.16);color:#7BB1FF;letter-spacing:.3px}';
  const button = document.createElement('button');
  button.type = 'button';
  const labelSpan = document.createElement('span');
  labelSpan.textContent = '↓ ARGON';
  const kindBadge = document.createElement('span');
  kindBadge.className = 'kind';
  kindBadge.hidden = true;
  button.append(labelSpan, kindBadge);
  shadow.append(style, button); document.documentElement.append(host);
  let video, available = false, language = 'ar', timer, refreshTimer, frame;
  function position() {
    if (!video || !available || !video.isConnected) { host.style.display = 'none'; return; }
    const bounds = video.getBoundingClientRect();
    if (bounds.width < 160 || bounds.height < 90 || bounds.bottom < 0 || bounds.top > innerHeight) { host.style.display = 'none'; return; }
    const width = button.offsetWidth || 140;
    host.style.left = `${Math.max(4, Math.min(innerWidth - width - 4, bounds.right - width - 10))}px`;
    host.style.top = `${Math.max(4, bounds.top + 10)}px`;
  }
  function getVideoSource(el) {
    if (!el) return '';
    return el.currentSrc || el.src || el.querySelector('source')?.src || '';
  }
  async function refresh() {
    if (!video) return;
    try {
      const response = await chrome.runtime.sendMessage({ type: 'GET_VIDEO_TARGET', source: getVideoSource(video) });
      available = !!response?.ok; language = response?.language || 'ar';
      button.className = '';
      labelSpan.textContent = language === 'ar' ? '↓ تنزيل بـ ARGON' : '↓ Download · ARGON';
      const kind = response?.target?.type || '';
      kindBadge.textContent = String(kind).slice(0, 10);
      kindBadge.hidden = !kind;
      if (!available) host.style.display = 'none';
    } catch { available = false; host.style.display = 'none'; }
  }
  function show(element) {
    video = element; clearTimeout(timer);
    void refresh().then(() => { if (video === element && available) { host.style.display = 'block'; position(); timer = setTimeout(() => { host.style.display = 'none'; }, 4000); } });
  }
  function findVideoAtPoint(event) {
    if (event.target instanceof HTMLVideoElement) return event.target;
    if (typeof document.elementsFromPoint === 'function') {
      const hit = document.elementsFromPoint(event.clientX, event.clientY).find((el) => el instanceof HTMLVideoElement);
      if (hit) return hit;
    }
    return null;
  }
  document.addEventListener('pointerover', event => { const v = findVideoAtPoint(event); if (v) show(v); }, { passive: true });
  document.addEventListener('play', event => { if (event.target instanceof HTMLVideoElement) show(event.target); }, true);
  document.addEventListener('loadedmetadata', event => { if (event.target instanceof HTMLVideoElement) show(event.target); }, true);
  const checkPlaying = () => {
    const active = [...document.querySelectorAll('video')].find((el) => !el.paused && el.readyState > 0);
    if (active) show(active);
  };
  window.addEventListener('popstate', () => setTimeout(checkPlaying, 400));
  if (/(^|\.)youtube\.com$/i.test(location.hostname)) {
    window.addEventListener('yt-navigate-finish', () => setTimeout(checkPlaying, 400));
  }
  for (const event of ['scroll', 'resize']) window.addEventListener(event, () => { if (!frame) frame = requestAnimationFrame(() => { frame = null; position(); }); }, { passive: true, capture: true });
  host.addEventListener('pointerenter', () => clearTimeout(timer));
  host.addEventListener('pointerleave', () => { timer = setTimeout(() => { host.style.display = 'none'; }, 1500); });
  button.addEventListener('click', async event => {
    if (!event.isTrusted || !video || button.disabled) return;
    button.disabled = true;
    try {
      const result = await chrome.runtime.sendMessage({ type: 'DOWNLOAD_VIDEO', source: getVideoSource(video) });
      button.className = result?.ok ? 'is-ok' : 'is-err';
      kindBadge.hidden = true;
      labelSpan.textContent = result?.ok ? (language === 'ar' ? '✓ أُضيف إلى ARGON' : '✓ Added to ARGON')
        : result?.error === 'media_tools_required' ? (language === 'ar' ? 'ثبّت FFmpeg من الإعدادات' : 'Install FFmpeg in Settings')
        : result?.error === 'unauthorized_client' ? (language === 'ar' ? 'اربط الإضافة أولاً' : 'Pair extension first')
        : (language === 'ar' ? 'شغّل ARGON أولاً' : 'Open ARGON first');
    } catch { button.className = 'is-err'; kindBadge.hidden = true; labelSpan.textContent = language === 'ar' ? 'أعد تحميل الصفحة' : 'Reload this page'; }
    finally { setTimeout(() => { button.disabled = false; button.className = ''; host.style.display = 'none'; }, 2500); }
  });
  chrome.runtime.onMessage.addListener((request, sender) => { if (sender.id === chrome.runtime.id && request?.type === 'ARGON_MEDIA_CHANGED' && video) { clearTimeout(refreshTimer); refreshTimer = setTimeout(() => void refresh(), 250); } });
  chrome.storage.onChanged.addListener((changes, area) => { if (area === 'local' && (changes.showVideoButton || changes.excludedHosts)) void refresh(); });
  const playing = [...document.querySelectorAll('video')].find(element => !element.paused);
  if (playing) show(playing);
})();
