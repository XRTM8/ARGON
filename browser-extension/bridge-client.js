import { httpUrl, isMagnetUrl, mediaDescriptor } from './core.js';
const BASE = 'http://127.0.0.1:41523';
let bridgeToken = '';

export function setBridgeToken(token) {
  bridgeToken = typeof token === 'string' ? token.trim() : '';
}

if (typeof chrome !== 'undefined' && chrome.storage?.onChanged?.addListener) {
  chrome.storage.onChanged.addListener((changes, area) => {
    if (area === 'local' && changes.bridgeToken) {
      setBridgeToken(changes.bridgeToken.newValue || '');
    }
  });
}

async function resolveToken() {
  if (bridgeToken) return bridgeToken;
  if (typeof chrome !== 'undefined' && chrome.storage?.local?.get) {
    try {
      const stored = await chrome.storage.local.get({ bridgeToken: '' });
      if (typeof stored?.bridgeToken === 'string' && stored.bridgeToken.trim()) {
        bridgeToken = stored.bridgeToken.trim();
      }
    } catch {
      // Ignore storage read failure
    }
  }
  return bridgeToken;
}

async function request(path, payload, timeout = 6000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeout);
  const token = await resolveToken();
  try {
    const response = await fetch(`${BASE}${path}`, {
      method: payload ? 'POST' : 'GET',
      signal: controller.signal,
      headers: {
        'X-Otium-Client': 'browser-extension',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
        ...(payload ? { 'Content-Type': 'application/json' } : {})
      },
      ...(payload ? { body: JSON.stringify(payload) } : {})
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.error || `bridge_${response.status}`);
    return data;
  } finally {
    clearTimeout(timer);
  }
}

export async function connection(allowWake = true) {
  try {
    const data = await request('/ping', null, 1800);
    if (data.app !== 'ARGON' || data.status !== 'ok') throw new Error('invalid_bridge');
    if (!data.capabilities?.includes('persisted-handoff')) throw new Error('update_required');
    return data;
  } catch (err) {
    if (err?.message === 'update_required' || err?.message === 'invalid_bridge' || err?.message === 'forbidden_origin' || err?.message === 'unauthorized_client') throw err;
    if (allowWake && typeof chrome !== 'undefined' && chrome.runtime?.sendNativeMessage) {
      try {
        await new Promise((resolve) => {
          chrome.runtime.sendNativeMessage('com.otium.downloader', { action: 'wake' }, () => {
            void chrome.runtime.lastError;
            resolve();
          });
        });
        for (let i = 0; i < 5; i++) {
          await new Promise((r) => setTimeout(r, 600));
          try {
            const data = await request('/ping', null, 1000);
            if (data.app === 'ARGON' && data.status === 'ok' && data.capabilities?.includes('persisted-handoff')) return data;
          } catch {
            // Keep polling
          }
        }
      } catch {
        // Native messaging wake fallback ignored
      }
    }
    throw err;
  }
}

export async function buildAuthHeaders(url, referer, settings, incognito = false) {
  const headers = {};
  if (httpUrl(referer)) headers.Referer = referer;
  if (!incognito && typeof navigator !== 'undefined' && typeof navigator.userAgent === 'string') {
    const ua = navigator.userAgent.replace(/[\r\n]/g, '').trim();
    if (ua) headers['User-Agent'] = ua;
  }
  if (!incognito && settings?.forwardCookies && typeof chrome !== 'undefined' && chrome.cookies?.getAll) {
    try {
      const seen = new Map();
      const urls = [url];
      // Include parent/referer cookies for multi-host CDNs (e.g. node41.datanodes.to:8443 <- datanodes.to).
      if (httpUrl(referer) && referer !== url) urls.push(referer);
      for (const candidate of urls) {
        const cookies = await chrome.cookies.getAll({ url: candidate }).catch(() => []);
        if (!Array.isArray(cookies)) continue;
        for (const c of cookies) {
          if (!c?.name || /[\r\n]/.test(c.name) || /[\r\n]/.test(c.value ?? '')) continue;
          if (!seen.has(c.name)) seen.set(c.name, c.value ?? '');
        }
      }
      if (seen.size > 0) {
        headers.Cookie = [...seen.entries()].map(([k, v]) => `${k}=${v}`).join('; ');
      }
    } catch {
      // Optional cookies permission not granted yet.
    }
  }
  return Object.keys(headers).length ? headers : undefined;
}

export async function sendDownload(
  url,
  filename,
  referer,
  extraHeaders,
  method,
  postBody,
  allowPlaylists = false,
  { requestId, streamKind } = {}
) {
  const isMagnet = isMagnetUrl(url);
  const desc = mediaDescriptor(url);
  if ((!httpUrl(url) && !isMagnet) || ((desc?.playlist || streamKind) && !allowPlaylists)) {
    throw new Error('unsupported_url');
  }
  const merged = { ...(httpUrl(referer) ? { Referer: referer } : {}), ...(extraHeaders || {}) };
  const headers = Object.keys(merged).length ? merged : undefined;
  const result = await request('/add', {
    url,
    filename: filename || null,
    headers,
    ...(requestId ? { requestId } : {}),
    ...(streamKind ? { streamKind } : {}),
    ...(method ? { method } : {}),
    ...(postBody ? { postBody } : {})
  });
  if (result.status !== 'accepted' && !(requestId && result.status === 'prepared')) throw new Error('handoff_not_saved');
  return result;
}

export async function browserHandoff(action, requestId) {
  if (!['status', 'commit', 'abort'].includes(action)) throw new Error('invalid_handoff_action');
  if (typeof requestId !== 'string' || !requestId.trim()) throw new Error('invalid_request_id');
  const result = await request(`/handoff/${action}`, { requestId });
  if (!['prepared', 'accepted', 'missing'].includes(result.status)) throw new Error('invalid_handoff_status');
  return result;
}
