import { FolderOpen, Copy, Check, ArrowUpRight } from 'lucide-react';
import { downloadManager } from '../../core/downloadManager';

interface Props {
  lang: 'ar' | 'en';
  desktop: boolean;
  status: 'checking' | 'ready' | 'offline';
  copied: string;
  onCopy: (text: string) => Promise<void>;
  onOpenTest: () => Promise<void>;
  onError: (msg: string) => void;
}

export function BrowserExtensionSteps({
  lang,
  desktop,
  status,
  copied,
  onCopy,
  onOpenTest,
  onError
}: Props) {
  const ar = lang === 'ar';

  return (
    <div className="browser-setup glass-panel">
      <h2>{ar ? 'إعداد Chrome أو Edge أو Firefox' : 'Set up Chrome, Edge, or Firefox'}</h2>
      <ol className="setup-steps">
        <li>
          <span>01</span>
          <div>
            <h3>{ar ? 'افتح مجلد الإضافة' : 'Find the extension folder'}</h3>
            <p>
              {ar
                ? <>المجلد مرفق مع التطبيق ويحتوي <bdi dir="ltr">manifest.json</bdi> لـ <bdi dir="ltr">Chrome/Edge</bdi> و<bdi dir="ltr">manifest.firefox.json</bdi> لـ <bdi dir="ltr">Firefox</bdi>.</>
                : 'The folder ships with ARGON containing manifest.json (Chrome/Edge) and manifest.firefox.json (Firefox).'}
            </p>
            <button
              className="action-button"
              disabled={!desktop}
              onClick={async () => {
                try {
                  await downloadManager.openBrowserExtensionDir();
                } catch (err) {
                  onError(String(err));
                }
              }}
            >
              <FolderOpen size={15} />
              {ar ? 'فتح المجلد' : 'Open folder'}
            </button>
          </div>
        </li>
        <li>
          <span>02</span>
          <div>
            <h3>{ar ? 'افتح مدير إضافات متصفحك' : 'Open your browser’s extension manager'}</h3>
            <div className="browser-addresses">
              {['chrome://extensions', 'edge://extensions', 'about:debugging#/runtime/this-firefox'].map((address) => (
                <button className="action-button" key={address} onClick={() => void onCopy(address)} dir="ltr">
                  <code>{address}</code>
                  {copied === address ? <Check size={14} /> : <Copy size={14} />}
                </button>
              ))}
            </div>
            <p>{ar ? 'انسخ العنوان وافتحه في شريط المتصفح.' : 'Copy the address into your browser’s address bar.'}</p>
          </div>
        </li>
        <li>
          <span>03</span>
          <div>
            <h3>{ar ? 'حمّل الإضافة وثبّتها ثم الصق مفتاح الربط' : 'Load the extension and pair with the Bridge Key'}</h3>
            <p>
              {ar
                ? <>فعّل وضع المطوّر، اختر «تحميل إضافة غير مضغوطة»، حدد مجلد <bdi dir="ltr">browser-extension</bdi>، ثم افتح الإضافة والصق مفتاح الربط أعلاه.</>
                : 'Enable Developer mode, choose Load unpacked, select browser-extension, then paste the Bridge Key above into the extension popup.'}
            </p>
          </div>
        </li>
        <li>
          <span>04</span>
          <div>
            <h3>{ar ? 'جرّب أول تنزيل' : 'Try your first download'}</h3>
            <p>
              {ar
                ? <>فعّل الالتقاط التلقائي في الإضافة ثم افتح ملف الاختبار. ابحث عن <bdi dir="ltr">argon-browser-test.txt</bdi> في قائمة تنزيلات ARGON.</>
                : 'Enable browser capture in the extension, then open the test file. Look for argon-browser-test.txt in ARGON.'}
            </p>
            <button className="action-button" disabled={status !== 'ready'} onClick={() => void onOpenTest()}>
              <ArrowUpRight size={15} />
              {ar ? 'تنزيل ملف الاختبار' : 'Download test file'}
            </button>
          </div>
        </li>
      </ol>
    </div>
  );
}
