import { DEFAULTS, httpUrl, isMagnetUrl, shouldCapture, mediaDescriptor, platformVideo, excludedHost } from './core.js';
import { browserHandoff, buildAuthHeaders, connection, sendDownload } from './bridge-client.js';

// Session storage survives MV3 worker suspension, but is cleared with the browser session.
const writes = new Map();
const handoffKey = (id) => `handoff:${id}`;
const handoffAlarm = 'argon-recover-handoffs';
const activeHandoffs = new Set();
let cachedSettings = null;
const pendingSettingChanges = new Map();
const settingsReady = chrome.storage.local.get(DEFAULTS).then((data) => {
  cachedSettings = { ...DEFAULTS, ...data };
  for (const [key, value] of pendingSettingChanges) cachedSettings[key] = value;
  pendingSettingChanges.clear();
  return cachedSettings;
}).catch(() => ({ ...DEFAULTS }));
chrome.storage.onChanged?.addListener((changes, area) => {
  if (area !== 'local') return;
  for (const [key, { newValue }] of Object.entries(changes)) {
    if (!(key in DEFAULTS)) continue;
    const value = newValue === undefined ? DEFAULTS[key] : newValue;
    if (cachedSettings) cachedSettings[key] = value;
    else pendingSettingChanges.set(key, value);
  }
});

async function getFastSettings() {
  return cachedSettings || settingsReady;
}

async function wakeAndConnect() {
  try {
    return await connection(true);
  } catch {
    return null;
  }
}

function retryRecovery() {
  chrome.alarms?.create(handoffAlarm, { delayInMinutes: 1 });
}

async function reconcileHandoff(key, record) {
  const [download] = await chrome.downloads.search({ id: record.id });
  const item = download?.startTime === record.startTime ? download : undefined;
  const inProgress = item?.state === 'in_progress';
  if (record.phase === 'committing') {
    let { status } = await browserHandoff('status', record.requestId);
    if (status === 'prepared') {
      ({ status } = await browserHandoff(inProgress && item.paused ? 'commit' : 'abort', record.requestId));
    }
    if (status === 'prepared') throw new Error('handoff_still_pending');
    if (status === 'accepted' && inProgress) {
      await chrome.downloads.cancel(item.id);
      const settings = await getFastSettings();
      if (settings.autoCancelBrowserDownload && typeof chrome.downloads?.erase === 'function') {
        await chrome.downloads.erase({ id: item.id }).catch(() => {});
      }
      await notify(['حُفظ التنزيل في ARGON.', 'Download saved in ARGON.']);
    }
    if (status === 'missing' && inProgress && item.paused) await chrome.downloads.resume(item.id);
  } else if (record.requestId) {
    // A prepare-only request cannot start a native transfer. Restore the browser first.
    if (inProgress && item.paused) await chrome.downloads.resume(item.id);
    await browserHandoff('abort', record.requestId);
  } else if (inProgress) {
    if (record.saved) await chrome.downloads.cancel(item.id);
    else if (item.paused) await chrome.downloads.resume(item.id);
  }
  await chrome.storage.local.remove(key);
}

async function recoverHandoffs() {
  const data = await chrome.storage.local.get(null);
  for (const [key, record] of Object.entries(data)) {
    if (!key.startsWith('handoff:') || !record?.id || activeHandoffs.has(key)) continue;
    activeHandoffs.add(key);
    try {
      await reconcileHandoff(key, record);
    } catch {
      retryRecovery();
    } finally {
      activeHandoffs.delete(key);
    }
  }
}

const recovered = recoverHandoffs().catch(retryRecovery);
chrome.alarms?.onAlarm.addListener((alarm) => {
  if (alarm.name === handoffAlarm) void recoverHandoffs().catch(retryRecovery);
});
const keyFor = (id) => `media:${id}`;
const mediaNotifyTimers = new Map();
function scheduleMediaChanged(id) {
  if (typeof chrome.tabs.sendMessage !== 'function') return;
  const existing = mediaNotifyTimers.get(id);
  if (existing) clearTimeout(existing);
  const timer = setTimeout(() => {
    mediaNotifyTimers.delete(id);
    void chrome.tabs.sendMessage(id, { type: 'ARGON_MEDIA_CHANGED' }).catch(() => {});
  }, 150);
  mediaNotifyTimers.set(id, timer);
}
function updateTab(id, operation) {
  const previous = writes.get(id) || Promise.resolve();
  const next = previous.catch(() => {}).then(async () => {
    const key = keyFor(id);
    const data = await chrome.storage.session.get(key);
    const list = operation(data[key] || []);
    if (list === null) {
      await chrome.storage.session.remove(key);
      const pending = mediaNotifyTimers.get(id);
      if (pending) { clearTimeout(pending); mediaNotifyTimers.delete(id); }
    } else {
      await chrome.storage.session.set({ [key]: list });
    }
    const count = list?.filter((item) => item.supported || item.playlist).length || 0;
    await chrome.action.setBadgeText({ tabId: id, text: count ? String(count) : '' }).catch(() => {});
    await chrome.action.setBadgeBackgroundColor({ tabId: id, color: '#242424' }).catch(() => {});
    if (list !== null) scheduleMediaChanged(id);
  });
  writes.set(id, next);
  void next.catch(() => {}).finally(() => { if (writes.get(id) === next) writes.delete(id); });
  return next;
}

chrome.runtime.onInstalled.addListener(() => {
  void chrome.storage.local.get(['autoIntercept', 'forwardCookies']).then((stored) => {
    const patch = {};
    if (stored.autoIntercept === undefined) patch.autoIntercept = true;
    if (stored.forwardCookies === undefined) patch.forwardCookies = true;
    if (Object.keys(patch).length > 0) return chrome.storage.local.set(patch);
  }).catch(() => {});
  chrome.contextMenus.removeAll(() => {
    for (const [id, title, contexts] of [
      ['argon-link', 'Download with ARGON / تنزيل بواسطة ARGON', ['link']],
      ['argon-media', 'Download media with ARGON / تنزيل الوسائط', ['image', 'video', 'audio']],
      ['argon-selection', 'Send selected URL to ARGON / إرسال الرابط المحدد', ['selection']]
    ]) chrome.contextMenus.create({ id, title, contexts });
  });
});

async function notify(message) {
  const { language } = await chrome.storage.local.get(DEFAULTS);
  await chrome.notifications.create({ type: 'basic', iconUrl: 'icons/icon48.png', title: 'ARGON', message: language === 'ar' ? message[0] : message[1] }).catch(() => {});
}

chrome.contextMenus.onClicked.addListener((info, tab) => {
  if (tab?.incognito) {
    void notify(['التصفح الخفي مستبعد من الإرسال إلى ARGON.', 'Incognito tabs are excluded from sending to ARGON.']);
    return;
  }
  const url = info.menuItemId === 'argon-link' ? info.linkUrl : info.menuItemId === 'argon-media' ? info.srcUrl : info.selectionText?.trim();
  if (!httpUrl(url) && !isMagnetUrl(url)) { void notify(['اختر رابط تنزيل مباشر أو رابط Magnet صالح.', 'Choose a direct HTTP/HTTPS URL or valid Magnet link.']); return; }
  void (async () => {
    const settings = await chrome.storage.local.get(DEFAULTS);
    const ping = await connection();
    if (ping.authRequired && !ping.authenticated) throw new Error('unauthorized_client');
    const allowPlaylists = !!ping.capabilities?.includes('ffmpeg-hls');
    const headers = isMagnetUrl(url) ? undefined : await buildAuthHeaders(url, info.frameUrl || tab?.url, settings, false);
    await sendDownload(url, undefined, info.frameUrl || tab?.url, headers, undefined, undefined, allowPlaylists);
  })().then(
    () => notify(['تمت إضافة الرابط إلى ARGON.', 'Link added to ARGON.']),
    (err) => err?.message === 'unauthorized_client'
      ? notify(['مفتاح الربط مطلوب. افتح أيقونة ARGON وأدخل مفتاح الربط.', 'Pairing required. Open the ARGON extension and enter your Bridge Key.'])
      : notify(['تعذّر تسليم الرابط. افتح ARGON وتحقق من دعم نوع الرابط.', 'Could not hand off this link. Open ARGON and check that the URL type is supported.'])
  );
});

chrome.downloads.onCreated.addListener((item) => { void capture(item).catch(() => {}); });
// Intercept before Chrome/Brave opens the "Save As" dialog when server filename/finalUrl arrive.
chrome.downloads.onDeterminingFilename?.addListener((item, suggest) => {
  try { suggest(); } catch { /* noop */ }
  void capture(item).catch(() => {});
});

const lastFallbackNotify = new Map();
function notifyFallbackOnce(code, message) {
  const now = Date.now();
  const prev = lastFallbackNotify.get(code) || 0;
  if (now - prev < 15000) return;
  lastFallbackNotify.set(code, now);
  void notify(message);
}

async function capture(item) {
  if (item.state !== 'in_progress' || item.paused || item.incognito || item.byExtensionId) return;
  const settings = await getFastSettings();
  if (!shouldCapture(item, settings)) return;
  const key = handoffKey(item.id);
  if (activeHandoffs.has(key)) return;
  activeHandoffs.add(key);
  let pausedEarly = false;
  try {
    // Pause immediately before any network/recovery wait so small fast files do not finish in the browser.
    try {
      await chrome.downloads.pause(item.id);
      pausedEarly = true;
    } catch {
      return;
    }
    await recovered;
    const ping = await wakeAndConnect();
    if (!ping || !ping.capabilities?.includes('persisted-handoff') || (ping.authRequired && !ping.authenticated)) {
      if (pausedEarly) await chrome.downloads.resume(item.id).catch(() => {});
      if (ping?.authRequired && !ping.authenticated) {
        notifyFallbackOnce('unpaired', ['مفتاح الربط مطلوب: افتح إضافة ARGON وأدخل Bridge Key.', 'Pairing required: open the ARGON extension and enter your Bridge Key.']);
      } else {
        notifyFallbackOnce('offline', ['تم إكمال التحميل في المتصفح لأن ARGON غير متصل أو يحتاج تحديثاً.', 'Continuing in browser because ARGON is offline or needs an update.']);
      }
      return;
    }
    const [current] = await chrome.downloads.search({ id: item.id });
    if (!current) return;
    if (!shouldCapture({ ...current, paused: false }, settings)) {
      if (pausedEarly && current.paused) await chrome.downloads.resume(item.id).catch(() => {});
      return;
    }
    if (ping.capabilities?.includes('staged-handoff')) {
      let chosenFilename;
      if (settings.askBeforeDownload && typeof chrome.tabs?.query === 'function') {
        try {
          const [activeTab] = await chrome.tabs.query({ active: true, currentWindow: true });
          if (activeTab?.id !== undefined && httpUrl(activeTab.url)) {
            const url = current.finalUrl || current.url;
            const rawName = current.filename?.split(/[\\/]+/).pop() || '';
            const bytes = current.fileSize > 0 ? current.fileSize : current.totalBytes;
            const choice = await chrome.tabs.sendMessage(activeTab.id, {
              type: 'ARGON_CONFIRM_DOWNLOAD',
              payload: {
                url,
                filename: rawName,
                fileSize: bytes,
                language: settings.language
              }
            }).catch(() => null);
            if (choice?.action === 'exclude') {
              const targetHost = httpUrl(url)?.hostname?.toLowerCase();
              if (targetHost) {
                const existing = Array.isArray(settings.excludedHosts) ? settings.excludedHosts : [];
                if (!excludedHost(url, existing)) {
                  const nextHosts = [...existing, targetHost];
                  settings.excludedHosts = nextHosts;
                  await chrome.storage.local.set({ excludedHosts: nextHosts }).catch(() => {});
                }
              }
              if (pausedEarly && current.paused) await chrome.downloads.resume(item.id).catch(() => {});
              await notify([`تم استثناء ${targetHost || 'الموقع'} من الالتقاط التلقائي.`, `Excluded ${targetHost || 'site'} from auto-capture.`]);
              return;
            }
            if (choice?.action === 'browser') {
              if (pausedEarly && current.paused) await chrome.downloads.resume(item.id).catch(() => {});
              return;
            }
            if (choice?.action === 'cancel') {
              await chrome.downloads.cancel(item.id).catch(() => {});
              if (settings.autoCancelBrowserDownload && typeof chrome.downloads?.erase === 'function') {
                await chrome.downloads.erase({ id: item.id }).catch(() => {});
              }
              return;
            }
            if (choice?.filename) chosenFilename = choice.filename;
          }
        } catch {
          // If the page cannot display the overlay, continue directly to ARGON.
        }
      }
      await captureStaged(key, current, settings, ping, pausedEarly, chosenFilename);
    } else {
      await captureLegacy(key, current, settings, ping, pausedEarly);
    }
  } finally {
    activeHandoffs.delete(key);
  }
}

async function captureStaged(key, item, settings, ping, alreadyPaused = false, overrideFilename = undefined) {
  const requestId = crypto.randomUUID();
  const record = { id: item.id, startTime: item.startTime, requestId, phase: 'preparing' };
  await chrome.storage.local.set({ [key]: record });
  try {
    if (!alreadyPaused) await chrome.downloads.pause(item.id);
    const url = item.finalUrl || item.url;
    const headers = await buildAuthHeaders(url, item.referrer, settings, !!item.incognito);
    const filename = overrideFilename || item.filename?.split(/[\\/]+/).pop();
    try {
      await sendDownload(url, filename, item.referrer, headers, undefined, undefined, !!ping.capabilities?.includes('ffmpeg-hls'), { requestId });
    } catch (error) {
      const { status } = await browserHandoff('status', requestId);
      if (status === 'missing') throw error;
    }
    await chrome.storage.local.set({ [key]: { ...record, phase: 'committing' } });
    record.phase = 'committing';
    await reconcileHandoff(key, record);
  } catch {
    try {
      await reconcileHandoff(key, record);
    } catch {
      retryRecovery();
      if (record.phase === 'committing') await notify([
        'توقف تنزيل المتصفح مؤقتاً بانتظار التحقق من تسليمه إلى ARGON.',
        'The browser download is paused while ARGON verifies the handoff.'
      ]);
    }
  }
}

async function captureLegacy(key, current, settings, ping, alreadyPaused = false) {
  const id = current.id;
  await chrome.storage.local.set({ [key]: { id, startTime: current.startTime, saved: false } });
  // Pause, then send: prevents small files completing while ARGON takes over.
  if (!alreadyPaused) {
    try { await chrome.downloads.pause(id); } catch { await chrome.storage.local.remove(key); return; }
  }
  try {
    const targetUrl = current.finalUrl || current.url;
    const headers = await buildAuthHeaders(targetUrl, current.referrer, settings, !!current.incognito);
    await sendDownload(
      targetUrl,
      current.filename?.split(/[\\/]/).pop(),
      current.referrer,
      headers,
      undefined,
      undefined,
      !!ping.capabilities?.includes('ffmpeg-hls')
    );
  } catch {
    try { await chrome.downloads.resume(id); await chrome.storage.local.remove(key); } catch { retryRecovery(); }
    return;
  }
  // Only an acknowledgement of a saved task permits cancellation. Keep browser history.
  try {
    await chrome.storage.local.set({ [key]: { id, startTime: current.startTime, saved: true } });
    await chrome.downloads.cancel(id);
    await chrome.storage.local.remove(key);
    await notify(['حُفظ التنزيل في ARGON.', 'Download saved in ARGON.']);
  } catch {
    retryRecovery();
    await notify(['حُفظ التنزيل في ARGON؛ تحقق من تنزيل المتصفح أيضاً.', 'Saved in ARGON; also check the browser download.']);
  }
}

const IGNORED_REQUEST_TYPES = new Set(['stylesheet', 'script', 'image', 'font', 'websocket', 'ping', 'csp_report', 'object']);

chrome.webRequest.onHeadersReceived.addListener((details) => {
  if (details.tabId < 0 || details.incognito || details.statusCode < 200 || details.statusCode >= 300) return;
  if (details.type && IGNORED_REQUEST_TYPES.has(details.type)) return;
  const mime = details.responseHeaders?.find((header) => header.name.toLowerCase() === 'content-type')?.value || '';
  const descriptor = mediaDescriptor(details.url, mime);
  if (!descriptor) return;
  void updateTab(details.tabId, (previous) => {
    const list = previous.filter((item) => Date.now() - item.timestamp < 30 * 60 * 1000 && item.url !== descriptor.url);
    return [...list, { ...descriptor, timestamp: Date.now() }].slice(-40);
  }).catch(() => {});
}, { urls: ['http://*/*', 'https://*/*'] }, ['responseHeaders']);

chrome.tabs.onRemoved.addListener((id) => { void updateTab(id, () => null).catch(() => {}); });
chrome.tabs.onUpdated.addListener((id, change) => {
  if (change.status === 'loading') void updateTab(id, () => []).catch(() => {});
});

chrome.runtime.onMessage.addListener((request, sender, respond) => {
  if (sender.id !== chrome.runtime.id || !request || typeof request !== 'object') return false;
  if (request.type === 'WAKE_APP') {
    void wakeAndConnect().then(
      (ping) => respond({ ok: !!ping }),
      () => respond({ ok: false })
    );
    return true;
  }
  if (['GET_VIDEO_TARGET', 'DOWNLOAD_VIDEO'].includes(request.type) && Number.isInteger(sender.tab?.id) && !sender.tab.incognito) {
    void (async () => {
      const settings = await chrome.storage.local.get(DEFAULTS);
      if (!settings.showVideoButton || excludedHost(sender.tab.url, settings.excludedHosts)) return respond({ ok: false });
      const data = await chrome.storage.session.get(keyFor(sender.tab.id));
      const media = (data[keyFor(sender.tab.id)] || []).filter(item => Date.now() - item.timestamp < 30 * 60 * 1000);
      const streams = media.filter(item => item.playlist && !excludedHost(item.url, settings.excludedHosts));
      const source = typeof request.source === 'string' ? request.source : '';
      const direct = mediaDescriptor(source);
      const target = platformVideo(sender.tab.url, sender.tab.title) || direct
        || media.find(item => item.url === source)
        || (source.startsWith('blob:') ? (streams[0] || (media.length ? media[media.length - 1] : undefined)) : undefined);
      if (!target || excludedHost(target.url, settings.excludedHosts)) return respond({ ok: false });
      if (request.type === 'GET_VIDEO_TARGET') return respond({ ok: true, target, language: settings.language });
      try {
        const ping = await connection();
        if (ping.authRequired && !ping.authenticated) return respond({ ok: false, error: 'unauthorized_client' });
        const headers = await buildAuthHeaders(target.url, sender.tab.url, settings, false);
        if (target.playlist && !ping.capabilities?.includes('ffmpeg-hls')) return respond({ ok: false, error: 'media_tools_required' });
        await sendDownload(
          target.url,
          target.platform ? undefined : target.filename,
          sender.tab.url,
          headers,
          undefined,
          undefined,
          !!ping.capabilities?.includes('ffmpeg-hls'),
          { streamKind: target.playlist ? target.type : undefined }
        );
        respond({ ok: true });
      }
      catch (err) {
        const code = err instanceof Error ? err.message : 'offline';
        respond({ ok: false, error: code === 'unauthorized_client' || code === 'media_tools_required' ? code : 'offline' });
      }
    })().catch(() => respond({ ok: false }));
    return true;
  }
  if (sender.tab || request.type !== 'GET_TAB_MEDIA' || !Number.isInteger(request.tabId)) return false;
  const key = keyFor(request.tabId);
  void (writes.get(request.tabId) || Promise.resolve()).catch(() => {}).then(() => chrome.storage.session.get(key)).then((data) => respond({ media: (data[key] || []).filter((item) => Date.now() - item.timestamp < 30 * 60 * 1000) }), () => respond({ media: [] }));
  return true;
});
