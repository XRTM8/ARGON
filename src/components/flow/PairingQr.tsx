import { useEffect, useState } from 'react';
import { QrCode, Camera } from 'lucide-react';
import { useFlow } from '../../core/useFlow';
import { createPairingInvite, parsePairingInvite } from '../../core/pairingInvite';
import type { FlowLang } from './flowHelpers';

export function PairingQr({ lang }: { lang: FlowLang }) {
  const ar = lang === 'ar';
  const { snapshot, client } = useFlow();
  const [code, setCode] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const available = snapshot?.enabled;

  useEffect(() => {
    if (!code) return;
    const expiry = setTimeout(() => setCode(''), 120_000);
    return () => clearTimeout(expiry);
  }, [code]);

  const showCode = async () => {
    if (!snapshot) return;
    setError('');
    const invite = createPairingInvite(snapshot);
    if (!invite) {
      setError(ar ? 'اتصل أولاً بشبكة محلية ثم أعد المحاولة.' : 'Connect to a local network first.');
      return;
    }
    const { default: makeQrCode } = await import('qrcode-generator');
    const qr = makeQrCode(0, 'M');
    qr.addData(invite);
    qr.make();
    setCode(qr.createDataURL(5, 20));
  };

  const readCode = async (file: File) => {
    setBusy(true);
    setError('');
    try {
      if (file.size > 30 * 1024 * 1024) throw new Error('Image is too large');
      const bitmap = await createImageBitmap(file);
      const canvas = document.createElement('canvas');
      const scale = Math.min(1, 1600 / Math.max(bitmap.width, bitmap.height));
      canvas.width = Math.max(1, Math.round(bitmap.width * scale));
      canvas.height = Math.max(1, Math.round(bitmap.height * scale));
      const ctx = canvas.getContext('2d');
      try {
        if (!ctx) throw new Error('Cannot read image');
        ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
      } finally {
        bitmap.close();
      }
      const { default: decodeQr } = await import('jsqr');
      const pixels = ctx.getImageData(0, 0, canvas.width, canvas.height);
      const decoded = decodeQr(pixels.data, pixels.width, pixels.height);
      const invite = decoded && parsePairingInvite(decoded.data);
      if (!invite) throw new Error('Invalid invitation');
      await client.execute('flow_connect_invited', invite);
    } catch {
      setError(ar ? 'تعذّرت قراءة دعوة اقتران صالحة. أنشئ رمزاً جديداً وأعد المحاولة.' : 'Could not read a valid pairing invitation. Generate a fresh code and try again.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="pairing-qr">
      <div className="detail-actions">
        <button
          type="button"
          className="action-button"
          disabled={!available}
          onClick={() => void showCode().catch(() => {
            setError(ar ? 'تعذّر إنشاء رمز الاقتران.' : 'Could not create a pairing code.');
          })}
        >
          <QrCode size={15} />{ar ? 'عرض رمز QR' : 'Show pairing QR'}
        </button>
        <label className={`action-button pairing-qr-reader${!available || busy ? ' is-disabled' : ''}`}>
          <Camera size={15} />{ar ? 'قراءة رمز QR' : 'Read pairing QR'}
          <input
            type="file"
            accept="image/*"
            capture="environment"
            disabled={!available || busy}
            onChange={(event) => {
              const file = event.currentTarget.files?.[0];
              event.currentTarget.value = '';
              if (file) void readCode(file);
            }}
          />
        </label>
      </div>
      {available && code && (
        <div className="pairing-qr-code">
          <img src={code} alt={ar ? 'رمز QR لدعوة اقتران محلية' : 'Local pairing invitation QR code'} />
          <p className="dialog-caption">
            {ar
              ? 'اقرأ الرمز من الجهاز الثاني خلال دقيقتين، ثم قارن رمز التأكيد على الجهازين.'
              : 'Read this code from the other device within two minutes, then verify the confirmation code on both devices.'}
          </p>
        </div>
      )}
      {error && <p className="task-error" role="alert">{error}</p>}
    </div>
  );
}
