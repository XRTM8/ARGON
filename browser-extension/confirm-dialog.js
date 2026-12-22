(() => {
  if (window.top !== window || window.__argonConfirmDialogReady) return;
  window.__argonConfirmDialogReady = true;

  let activeRoot = null;
  let activeCleanup = null;

  function formatBytes(bytes) {
    if (!Number.isFinite(bytes) || bytes <= 0) return '';
    const units = ['B', 'KB', 'MB', 'GB', 'TB'];
    let value = bytes;
    let idx = 0;
    while (value >= 1024 && idx < units.length - 1) {
      value /= 1024;
      idx += 1;
    }
    return `${value >= 10 || idx === 0 ? value.toFixed(0) : value.toFixed(1)} ${units[idx]}`;
  }

  function closeCurrent() {
    if (activeCleanup) {
      const fn = activeCleanup;
      activeCleanup = null;
      fn();
    }
    if (activeRoot) {
      activeRoot.remove();
      activeRoot = null;
    }
  }

  function showConfirmDialog(payload) {
    return new Promise((resolve) => {
      closeCurrent();

      const lang = payload.language === 'en' ? 'en' : 'ar';
      const ar = lang === 'ar';
      const hostEl = document.createElement('div');
      hostEl.style.cssText = 'all:initial;position:fixed;inset:0;z-index:2147483647;pointer-events:auto;';
      const shadow = hostEl.attachShadow({ mode: 'closed' });

      let hostname = '';
      try { hostname = new URL(payload.url).hostname; } catch { hostname = ''; }
      const sizeText = formatBytes(Number(payload.fileSize || 0));

      const style = document.createElement('style');
      style.textContent = `
        @keyframes argonPopIn {
          0% { opacity: 0; transform: translateY(12px) scale(0.95); }
          100% { opacity: 1; transform: translateY(0) scale(1); }
        }
        @keyframes argonFadeIn {
          0% { opacity: 0; }
          100% { opacity: 1; }
        }
        * { box-sizing: border-box; font-family: "Tajawal", "Plus Jakarta Sans", "Segoe UI", Tahoma, system-ui, sans-serif; }
        .backdrop {
          position: fixed; inset: 0;
          background: rgba(0, 0, 0, 0.72);
          backdrop-filter: blur(8px);
          -webkit-backdrop-filter: blur(8px);
          display: flex; align-items: center; justify-content: center;
          padding: 16px;
          animation: argonFadeIn 0.16s ease-out;
        }
        .card {
          width: min(440px, 100%);
          border-radius: 16px;
          background: linear-gradient(180deg, #151A25 0%, #0A0D13 100%);
          border: 1px solid rgba(255, 255, 255, 0.14);
          box-shadow: 0 24px 64px rgba(0, 0, 0, 0.78), 0 0 0 1px rgba(92, 157, 255, 0.14), inset 0 1px 0 rgba(255, 255, 255, 0.08);
          color: #F3F4F6;
          padding: 18px 20px;
          animation: argonPopIn 0.22s cubic-bezier(0.16, 1, 0.3, 1);
        }
        .head {
          display: flex; align-items: center; justify-content: space-between; gap: 10px;
          margin-bottom: 14px;
        }
        .brand { display: flex; align-items: center; gap: 9px; }
        .badge {
          width: 30px; height: 30px; border-radius: 9px;
          background: rgba(92, 157, 255, 0.14);
          border: 1px solid rgba(92, 157, 255, 0.42);
          color: #5C9DFF;
          display: grid; place-items: center;
          font-weight: 800; font-size: 14px;
        }
        .title { font-size: 15px; font-weight: 700; color: #FFFFFF; margin: 0; }
        .subtitle { font-size: 11px; color: #9CA3AF; margin: 2px 0 0; }
        .close {
          width: 28px; height: 28px; border-radius: 8px;
          border: 1px solid transparent; background: transparent;
          color: #9CA3AF; font-size: 18px; line-height: 1; cursor: pointer;
          transition: background .14s ease, color .14s ease;
        }
        .close:hover { background: #1E2534; color: #FFFFFF; }
        label { display: block; font-size: 11.5px; font-weight: 600; color: #9CA3AF; margin-bottom: 6px; }
        input {
          width: 100%; padding: 9px 11px;
          border-radius: 9px;
          background: #000000;
          border: 1px solid rgba(255, 255, 255, 0.12);
          color: #FFFFFF;
          font-size: 13px;
          outline: none;
          transition: border-color .15s ease, box-shadow .15s ease;
        }
        input:focus {
          border-color: #5C9DFF;
          box-shadow: 0 0 0 3px rgba(92, 157, 255, 0.22);
        }
        .meta {
          margin-top: 10px;
          padding: 9px 11px;
          border-radius: 9px;
          background: rgba(0, 0, 0, 0.45);
          border: 1px solid rgba(255, 255, 255, 0.08);
          display: flex; flex-direction: column; gap: 4px;
          font-size: 11.5px; color: #9CA3AF;
        }
        .meta-row { display: flex; justify-content: space-between; gap: 10px; align-items: center; }
        .url {
          direction: ltr; text-align: left;
          overflow: hidden; white-space: nowrap; text-overflow: ellipsis;
          color: #7BB1FF; font-family: ui-monospace, Menlo, Consolas, monospace; font-size: 11px;
        }
        .size {
          color: #10B981; font-weight: 700; font-family: ui-monospace, Menlo, Consolas, monospace;
          white-space: nowrap;
        }
        .actions {
          display: flex; align-items: center; gap: 8px;
          margin-top: 16px;
        }
        button {
          cursor: pointer; border-radius: 9px; font-size: 12.5px; font-weight: 600;
          padding: 9px 13px; border: 1px solid transparent;
          transition: transform .12s ease, background .14s ease, border-color .14s ease, box-shadow .14s ease;
        }
        button:active { transform: scale(0.96); }
        .btn-primary {
          flex: 1;
          background: linear-gradient(135deg, #5C9DFF 0%, #3B82F6 100%);
          border-color: #2563EB;
          color: #060A12;
          font-weight: 700;
          box-shadow: 0 4px 16px rgba(92, 157, 255, 0.34);
        }
        .btn-primary:hover {
          background: linear-gradient(135deg, #7BB1FF 0%, #5C9DFF 100%);
          box-shadow: 0 6px 20px rgba(92, 157, 255, 0.45);
        }
        .btn-secondary {
          background: #171C28;
          border-color: rgba(255, 255, 255, 0.12);
          color: #F3F4F6;
        }
        .btn-secondary:hover { background: #1E2534; border-color: rgba(255, 255, 255, 0.2); }
        .btn-ghost {
          background: transparent; color: #9CA3AF; padding-inline: 10px;
        }
        .btn-ghost:hover { color: #EF4444; background: rgba(239, 68, 68, 0.10); }
        .hint { margin-top: 10px; font-size: 10.5px; color: #6B7280; text-align: center; }
      `;

      const backdrop = document.createElement('div');
      backdrop.className = 'backdrop';
      backdrop.dir = ar ? 'rtl' : 'ltr';

      const card = document.createElement('div');
      card.className = 'card';
      card.setAttribute('role', 'dialog');
      card.setAttribute('aria-modal', 'true');

      const head = document.createElement('div');
      head.className = 'head';
      const brand = document.createElement('div');
      brand.className = 'brand';
      const badge = document.createElement('div');
      badge.className = 'badge';
      badge.textContent = '↓';
      const titleWrap = document.createElement('div');
      const title = document.createElement('h2');
      title.className = 'title';
      title.textContent = ar ? 'التقط ARGON رابط تنزيل' : 'ARGON captured a download';
      const subtitle = document.createElement('p');
      subtitle.className = 'subtitle';
      subtitle.textContent = ar ? 'تم إيقاف تنزيل المتصفح مؤقتاً بانتظار اختيارك' : 'Browser download is paused awaiting your choice';
      titleWrap.append(title, subtitle);
      brand.append(badge, titleWrap);

      const closeBtn = document.createElement('button');
      closeBtn.type = 'button';
      closeBtn.className = 'close';
      closeBtn.textContent = '×';
      closeBtn.setAttribute('aria-label', ar ? 'إغلاق' : 'Close');
      head.append(brand, closeBtn);

      const label = document.createElement('label');
      label.textContent = ar ? 'اسم الملف' : 'File name';
      const input = document.createElement('input');
      input.type = 'text';
      input.dir = 'auto';
      input.value = payload.filename || '';
      input.spellcheck = false;

      const meta = document.createElement('div');
      meta.className = 'meta';
      const row1 = document.createElement('div');
      row1.className = 'meta-row';
      const hostSpan = document.createElement('span');
      hostSpan.textContent = hostname || (ar ? 'رابط مباشر' : 'Direct link');
      const sizeSpan = document.createElement('span');
      sizeSpan.className = 'size';
      sizeSpan.textContent = sizeText || (ar ? 'حجم غير معروف' : 'Unknown size');
      row1.append(hostSpan, sizeSpan);
      const urlSpan = document.createElement('div');
      urlSpan.className = 'url';
      urlSpan.textContent = payload.url || '';
      urlSpan.title = payload.url || '';
      meta.append(row1, urlSpan);

      const actions = document.createElement('div');
      actions.className = 'actions';
      const btnDownload = document.createElement('button');
      btnDownload.type = 'button';
      btnDownload.className = 'btn-primary';
      btnDownload.textContent = ar ? '↓ تحميل بواسطة ARGON' : '↓ Download with ARGON';
      const btnBrowser = document.createElement('button');
      btnBrowser.type = 'button';
      btnBrowser.className = 'btn-secondary';
      btnBrowser.textContent = ar ? 'المتصفح' : 'Browser';
      const btnCancel = document.createElement('button');
      btnCancel.type = 'button';
      btnCancel.className = 'btn-ghost';
      btnCancel.textContent = ar ? 'إلغاء' : 'Cancel';
      actions.append(btnDownload, btnBrowser, btnCancel);

      const foot = document.createElement('div');
      foot.className = 'hint';
      foot.style.display = 'flex';
      foot.style.alignItems = 'center';
      foot.style.justifyContent = 'space-between';
      foot.style.gap = '8px';
      const hint = document.createElement('span');
      hint.textContent = ar ? 'Enter للتحميل · Esc للإكمال بالمتصفح' : 'Enter: ARGON · Esc: browser';
      const excludeBtn = document.createElement('button');
      excludeBtn.type = 'button';
      excludeBtn.className = 'btn-ghost';
      excludeBtn.style.padding = '2px 6px';
      excludeBtn.style.fontSize = '10.5px';
      excludeBtn.style.color = '#9CA3AF';
      excludeBtn.textContent = hostname
        ? (ar ? `استثناء ${hostname}` : `Exclude ${hostname}`)
        : (ar ? 'استثناء الموقع' : 'Exclude site');
      excludeBtn.hidden = !hostname;
      foot.append(hint, excludeBtn);

      card.append(head, label, input, meta, actions, foot);
      backdrop.append(card);
      shadow.append(style, backdrop);
      document.documentElement.append(hostEl);
      activeRoot = hostEl;

      let settled = false;
      const timer = setTimeout(() => finish('download'), 45000);
      const onKey = (ev) => {
        if (ev.key === 'Escape') {
          ev.preventDefault();
          finish('browser');
        } else if (ev.key === 'Enter' && ev.target === input) {
          ev.preventDefault();
          finish('download');
        }
      };

      const finish = (action) => {
        if (settled) return;
        settled = true;
        clearTimeout(timer);
        window.removeEventListener('keydown', onKey, true);
        const filename = input.value.trim();
        closeCurrent();
        resolve({ action, filename: filename || undefined });
      };

      activeCleanup = () => {
        settled = true;
        clearTimeout(timer);
        window.removeEventListener('keydown', onKey, true);
      };

      window.addEventListener('keydown', onKey, true);
      btnDownload.addEventListener('click', () => finish('download'));
      btnBrowser.addEventListener('click', () => finish('browser'));
      btnCancel.addEventListener('click', () => finish('cancel'));
      excludeBtn.addEventListener('click', () => finish('exclude'));
      closeBtn.addEventListener('click', () => finish('browser'));
      backdrop.addEventListener('click', (ev) => {
        if (ev.target === backdrop) finish('browser');
      });

      setTimeout(() => {
        try {
          input.focus();
          const dot = input.value.lastIndexOf('.');
          if (dot > 0) input.setSelectionRange(0, dot);
          else input.select();
        } catch {}
      }, 30);
    });
  }

  chrome.runtime.onMessage.addListener((request, _sender, sendResponse) => {
    if (request?.type !== 'ARGON_CONFIRM_DOWNLOAD') return false;
    void showConfirmDialog(request.payload || {}).then(
      (result) => sendResponse(result),
      () => sendResponse({ action: 'download' })
    );
    return true;
  });
})();
