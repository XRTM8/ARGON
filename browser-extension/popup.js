import { DEFAULTS, httpUrl, isMagnetUrl, excludedHost, platformVideo, scanPageLinks } from './core.js';
import { buildAuthHeaders, connection, sendDownload, setBridgeToken } from './bridge-client.js';
const $ = id => document.getElementById(id);
let settings = await chrome.storage.local.get(DEFAULTS), language = settings.language === 'en' ? 'en' : 'ar', theme = settings.theme === 'light' ? 'light' : 'dark';
setBridgeToken(settings.bridgeToken || '');
let tab, media = [], pageFiles = [], online = false, hasFfmpeg = false, needsPairing = false, busy = false, filterKind = 'all';
const sent = new Set();
const t = (ar,en) => language === 'ar' ? ar : en;
function applyTheme(){
 document.documentElement.dataset.theme=theme;
 $('themeToggle').textContent=theme==='dark'?'☀':'☾';
 $('themeToggle').setAttribute('aria-label',theme==='dark'?t('التبديل إلى الوضع الأبيض','Switch to Light theme'):t('التبديل إلى الوضع الداكن','Switch to Dark theme'));
}
function message(text='',error=false){$('feedback').textContent=text;$('feedback').className=error?'error':'';}
function labels(){
 applyTheme();
 document.documentElement.lang=language;document.documentElement.dir=language==='ar'?'rtl':'ltr';$('language').textContent=t('EN','عربي');
 for(const [id,ar,en]of [['optionsLabel','خيارات','Options'],['captureLabel','التقاط التنزيلات تلقائياً','Capture browser downloads'],['askBeforeLabel','نافذة تأكيد قبل التحميل','Ask before download'],['autoCancelLabel','منع وإخفاء تحميل المتصفح','Cancel & hide browser download'],['videoLabel','إظهار زر التنزيل على الفيديو','Show video download button'],['cookiesLabel','تمرير الكوكيز للمواقع المحمية','Forward cookies for gated sites'],['minSizeLabel','أقل حجم للالتقاط','Minimum capture size'],['anySize','أي حجم','Any size'],['manualLabel','رابط يدوي','Manual link'],['sendBtn','تنزيل','Download'],['pairLabel','أدخل مفتاح الربط من صفحة «المتصفح» داخل ARGON','Enter Bridge Key from ARGON Extension page'],['saveTokenBtn','ربط','Pair']])$(id).textContent=t(ar,en);
 const extId=chrome.runtime?.id||'';
 $('copyExtId').hidden=!extId;
 if(extId)$('copyExtId').textContent=t(`نسخ معرّف الإضافة · ${extId.slice(0,8)}…`,`Copy Extension ID · ${extId.slice(0,8)}…`);
 $('checkStatus').setAttribute('aria-label',t('فحص الاتصال','Check connection'));$('scanPage').setAttribute('aria-label',t('تحديث الملفات المكتشفة','Refresh detected files'));
 const host=httpUrl(tab?.url)?.hostname;$('excludeSite').hidden=!host;
 if(host)$('excludeSite').textContent=t(excludedHost(tab.url,settings.excludedHosts)?'إلغاء استثناء الموقع':'استثناء الموقع',excludedHost(tab.url,settings.excludedHosts)?'Enable this site':'Exclude this site')+` · ${host}`;
 render();
}
function allItems(){
 const platform=platformVideo(tab?.url,tab?.title);
 const found=new Map();
 for(const item of [...(platform?[platform]:media.filter(item=>item.supported||item.playlist)),...pageFiles.filter(item=>!platform||!item.media)])if(!found.has(item.url))found.set(item.url,item);
 return [...found.values()];
}
function items(){
 return allItems().slice(0,40);
}
function itemCategory(item){
 const ext = (item.filename || item.url || '').toLowerCase();
 if (item.playlist || item.platform || item.media || /\.(mp4|webm|mkv|mov|mp3|m4a|ogg|wav|flac|aac)(?:$|[?#])/.test(ext)) return 'media';
 if (/\.(zip|rar|7z|tar|gz|iso)(?:$|[?#])/.test(ext)) return 'archive';
 return 'other';
}
function filteredItems(){
 const all = items();
 return filterKind === 'all' ? all : all.filter(item => itemCategory(item) === filterKind);
}
function render(){
 const totalFound=allItems().length;
 const allFiles=items();
 const files=filteredItems();
 $('filesHeading').textContent=t('ملفات الصفحة','Page downloads')+(allFiles.length?` (${totalFound>allFiles.length?`${allFiles.length}/${totalFound}`:allFiles.length})`:'');
 const grabCount=files.filter(i=>!sent.has(i.url)&&(!i.playlist||hasFfmpeg)).length;
 $('grabAllBtn').hidden=grabCount<2;
 $('grabAllBtn').textContent=t(`تحميل الكل (${grabCount})`,`Grab all (${grabCount})`);
 $('grabAllBtn').disabled=busy||!online||needsPairing;
 $('filterRow').hidden=allFiles.length<2;
 $('filterRow').replaceChildren();
 if(allFiles.length>=2){
  for(const [key,ar,en] of [['all','الكل','All'],['media','وسائط','Media'],['archive','مضغوط','Archives'],['other','ملفات','Files']]){
   const cnt=key==='all'?allFiles.length:allFiles.filter(i=>itemCategory(i)===key).length;
   if(key!=='all'&&cnt===0)continue;
   const pill=document.createElement('button');
   pill.type='button';pill.className=`filter-pill${filterKind===key?' is-active':''}`;
   pill.textContent=`${t(ar,en)} (${cnt})`;
   pill.addEventListener('click',()=>{filterKind=key;render();});
   $('filterRow').append(pill);
  }
 }
 $('mediaList').replaceChildren();$('emptyMedia').hidden=!!files.length;
 $('emptyMedia').textContent=httpUrl(tab?.url)?t('شغّل الفيديو أو افتح صفحة فيها ملفات. تظهر التنزيلات هنا تلقائياً.','Play a video or open a page with file links. Downloads appear here automatically.'):t('افتح صفحة فيديو أو ملفات؛ هذه صفحة إعدادات المتصفح.','Open a video or file page. Browser settings cannot be scanned.');
 for(const item of files){
  const row=document.createElement('div');row.className='file-item';const info=document.createElement('div');info.className='file-info';const title=document.createElement('span');title.className='file-title';title.dir='auto';title.textContent=item.filename;title.title=item.filename;
  const meta=document.createElement('span');meta.className='file-type';meta.textContent=`${item.type}${item.playlist?' · FFmpeg':''} · ${httpUrl(item.url)?.hostname||''}`;info.append(title,meta);
  const needsTool=item.playlist&&!hasFfmpeg;const button=document.createElement('button');button.className='primary';button.textContent=needsTool?t('ثبّت FFmpeg','Install FFmpeg'):sent.has(item.url)?t('أُضيف','Added'):t('تنزيل','Download');button.disabled=busy||!online||needsPairing||sent.has(item.url);button.addEventListener('click',()=>needsTool?message(t('ثبّت FFmpeg من إعدادات الوسائط داخل ARGON.','Install FFmpeg from media settings in ARGON.'),true):void send(item));row.append(info,button);$('mediaList').append(row);
 }
}
async function check(){
 $('checkStatus').disabled=true;$('statusText').textContent=t('جارٍ الاتصال…','Connecting…');
 try{
  const ping=await connection();online=true;hasFfmpeg=!!ping.capabilities?.includes('ffmpeg-hls');
  needsPairing=!!ping.authRequired&&!ping.authenticated;
  $('pairBox').hidden=!needsPairing;
  if(needsPairing){$('statusText').textContent=t('بانتظار مفتاح الربط','Pairing required');$('statusDot').className='dot';setTimeout(()=>{if(!$('pairBox').hidden)try{$('bridgeTokenInput').focus();}catch{}},40);}
  else{$('statusText').textContent=t('متصل بـ ARGON','Connected to ARGON');$('statusDot').className='dot online';}
  $('statusHelp').hidden=true;
 }
 catch(error){online=false;hasFfmpeg=false;needsPairing=false;$('pairBox').hidden=true;$('statusText').textContent=t('شغّل ARGON للتنزيل','Open ARGON to download');$('statusDot').className='dot';$('statusHelp').hidden=error.message!=='update_required';$('statusHelp').textContent=t('حدّث تطبيق ARGON أولاً.','Update the ARGON app first.');}
 finally{$('checkStatus').disabled=false;render();}
}
async function ensureBridgeReady(){
 try{return await connection();}
 catch(err){
  if(err?.message==='update_required'||err?.message==='invalid_bridge'||err?.message==='forbidden_origin'||err?.message==='unauthorized_client')throw err;
  message(t('جارٍ تشغيل ARGON…','Starting ARGON…'));
  const woke=await chrome.runtime.sendMessage({type:'WAKE_APP'}).catch(()=>({ok:false}));
  if(!woke?.ok)throw new Error('offline');
  return await connection();
 }
}
async function sendOne(item,ping){
 if(ping.authRequired&&!ping.authenticated)throw new Error('unauthorized_client');
 const allowPlaylists=!!ping.capabilities?.includes('ffmpeg-hls');
 const headers=await buildAuthHeaders(item.url,tab?.url,settings,!!tab?.incognito);
 await sendDownload(item.url,item.platform?undefined:item.filename,tab?.url,headers,undefined,undefined,allowPlaylists,{streamKind:item.playlist?item.type:undefined});
 sent.add(item.url);
}
async function send(item,onSuccess){
 if(busy)return;busy=true;render();
 try{
  const ping=await ensureBridgeReady();
  await sendOne(item,ping);
  if(onSuccess)onSuccess();
  message(t('أُضيف إلى ARGON.','Added to ARGON.'));
 }
 catch(err){
  if(err?.message==='unauthorized_client'){needsPairing=true;$('pairBox').hidden=false;message(t('مفتاح الربط غير صحيح أو مفقود.','Bridge Key is missing or invalid.'),true);}
  else if(err?.message==='update_required'){message(t('حدّث تطبيق ARGON أولاً.','Update the ARGON app first.'),true);}
  else{message(t('تعذّر التسليم؛ شغّل ARGON وأعد المحاولة.','Could not hand off. Open ARGON and try again.'),true);}
 }
 finally{busy=false;render();void check();}
}
async function scan(){
 if(tab?.id===undefined||!httpUrl(tab.url))return;
 try{const result=await chrome.scripting.executeScript({target:{tabId:tab.id},func:scanPageLinks});pageFiles=result[0]?.result||[];render();}catch{/* Restricted browser pages cannot be scanned. */}
}
$('checkStatus').addEventListener('click',check);$('scanPage').addEventListener('click',()=>void scan());
$('grabAllBtn').addEventListener('click',async()=>{
 const targets=filteredItems().filter(i=>!sent.has(i.url)&&(!i.playlist||hasFfmpeg));
 if(!targets.length||busy||!online||needsPairing)return;
 busy=true;render();
 let added=0,failed=0;
 try{
  const ping=await ensureBridgeReady();
  for(const item of targets){
   try{await sendOne(item,ping);added++;}
   catch(err){
    failed++;
    if(err?.message==='unauthorized_client'){needsPairing=true;$('pairBox').hidden=false;break;}
    if(err?.message==='update_required'){break;}
   }
  }
  if(needsPairing){message(t('مفتاح الربط غير صحيح أو مفقود.','Bridge Key is missing or invalid.'),true);}
  else if(failed>0&&added===0){message(t('تعذّر التسليم؛ شغّل ARGON وأعد المحاولة.','Could not hand off. Open ARGON and try again.'),true);}
  else if(failed>0){message(t(`تمت إضافة ${added} من ${targets.length} رابطاً (فشل ${failed}).`,`Added ${added} of ${targets.length} links (${failed} failed).`),true);}
  else{message(t(`تمت إضافة ${added} رابطاً إلى ARGON.`,`Added ${added} links to ARGON.`));}
 }
 catch{
  message(t('تعذّر التسليم؛ شغّل ARGON وأعد المحاولة.','Could not hand off. Open ARGON and try again.'),true);
 }
 finally{busy=false;render();void check();}
});
$('bridgeTokenInput').addEventListener('keydown',event=>{if(event.key==='Enter'){event.preventDefault();$('saveTokenBtn').click();}});
$('saveTokenBtn').addEventListener('click',async()=>{
 const token=$('bridgeTokenInput').value.trim();
 if(!token){message(t('أدخل مفتاح الربط أولاً.','Enter a Bridge Key first.'),true);return;}
 $('saveTokenBtn').disabled=true;
 try{
  settings.bridgeToken=token;setBridgeToken(token);
  await chrome.storage.local.set({bridgeToken:token});
  message('');await check();
  if(!needsPairing&&online){
   $('bridgeTokenInput').value='';
   if(!settings.autoIntercept){settings.autoIntercept=true;$('interceptToggle').checked=true;await chrome.storage.local.set({autoIntercept:true});}
   message(t('تم ربط الإضافة وتفعيل الالتقاط التلقائي بنجاح.','Extension paired and auto-capture enabled.'));
  }
  else if(online){message(t('مفتاح الربط غير صحيح.','Invalid Bridge Key.'),true);}
 }finally{$('saveTokenBtn').disabled=false;}
});
$('themeToggle').addEventListener('click',async()=>{theme=theme==='dark'?'light':'dark';await chrome.storage.local.set({theme});applyTheme();});
$('language').addEventListener('click',async()=>{language=language==='ar'?'en':'ar';await chrome.storage.local.set({language});labels();void check();});
$('interceptToggle').checked=settings.autoIntercept;$('askBeforeToggle').checked=settings.askBeforeDownload!==false;$('autoCancelToggle').checked=settings.autoCancelBrowserDownload!==false;$('videoToggle').checked=settings.showVideoButton;$('cookiesToggle').checked=!!settings.forwardCookies;
for(const[id,key]of [['interceptToggle','autoIntercept'],['askBeforeToggle','askBeforeDownload'],['autoCancelToggle','autoCancelBrowserDownload'],['videoToggle','showVideoButton']])$(id).addEventListener('change',async()=>{settings[key]=$(id).checked;await chrome.storage.local.set({[key]:settings[key]});});
$('copyExtId').addEventListener('click',async()=>{try{await navigator.clipboard.writeText(chrome.runtime.id);message(t('تم نسخ معرّف الإضافة.','Extension ID copied.'));}catch{message(chrome.runtime.id);}});
$('cookiesToggle').addEventListener('change',async()=>{
 const want=$('cookiesToggle').checked;
 if(want && chrome.permissions?.request){
  const granted=await chrome.permissions.request({permissions:['cookies']}).catch(()=>false);
  if(!granted){$('cookiesToggle').checked=false;settings.forwardCookies=false;await chrome.storage.local.set({forwardCookies:false});return;}
 }
 settings.forwardCookies=want;await chrome.storage.local.set({forwardCookies:want});
});
$('minSize').value=String(settings.minSizeBytes);$('minSize').addEventListener('change',async()=>{settings.minSizeBytes=Number($('minSize').value);await chrome.storage.local.set({minSizeBytes:settings.minSizeBytes});});
$('excludeSite').addEventListener('click',async()=>{const host=httpUrl(tab?.url)?.hostname;if(!host)return;const currentHosts=Array.isArray(settings.excludedHosts)?settings.excludedHosts:[];settings.excludedHosts=excludedHost(tab.url,currentHosts)?currentHosts.filter(rule=>!excludedHost(tab.url,[rule])):[...currentHosts,host];await chrome.storage.local.set({excludedHosts:settings.excludedHosts});labels();});
$('manualForm').addEventListener('submit',event=>{event.preventDefault();const url=$('manualUrl').value.trim();if(httpUrl(url)||isMagnetUrl(url)){void send({url},()=>{$('manualUrl').value='';});}else if(url){message(t('أدخل رابط HTTP/HTTPS أو Magnet صالحاً.','Enter a valid HTTP/HTTPS or Magnet URL.'),true);}});
try{[tab]=await chrome.tabs.query({active:true,currentWindow:true});}catch{/* No web tab is available. */}
labels();void check();void scan();
if(tab?.id!==undefined){
 try{media=(await chrome.runtime.sendMessage({type:'GET_TAB_MEDIA',tabId:tab.id}))?.media||[];render();}catch{}
 chrome.storage.onChanged.addListener((changes,area)=>{if(area==='session'&&changes[`media:${tab.id}`]){media=changes[`media:${tab.id}`].newValue||[];render();}});
}
