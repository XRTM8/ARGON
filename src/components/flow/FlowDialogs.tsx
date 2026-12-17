import { ShieldCheck, Clipboard, ArrowDownLeft, Loader2, Check } from 'lucide-react';
import { useFlow } from '../../core/useFlow';
import { formatBytes } from '../../core/segmentation';
import { runFlow, type FlowLang } from './flowHelpers';

export function FlowDialogs({ lang }: { lang: FlowLang }) {
  const { snapshot, pending, client } = useFlow();
  const ar = lang === 'ar';
  const pairing = snapshot?.pairings[0];
  const incoming = snapshot?.incoming[0];

  if (!pairing && !incoming) return null;

  const pair = !!pairing;
  const busy = pending.includes(pair ? 'flow_confirm_pairing' : 'flow_respond_incoming');
  const respond = (accepted: boolean) =>
    runFlow(client.execute(pair ? 'flow_confirm_pairing' : 'flow_respond_incoming', { requestId: pairing?.id || incoming!.id, accepted }));

  return (
    <div className="dialog-backdrop">
      <section className="flow-dialog glass-panel" role="dialog" aria-modal="true" aria-labelledby="flow-dialog-title">
        <div className="dialog-symbol">
          {pair ? <ShieldCheck size={24} /> : incoming?.kind === 'text' ? <Clipboard size={24} /> : <ArrowDownLeft size={24} />}
        </div>

        <h2 id="flow-dialog-title">
          {pair ? (ar ? 'تأكيد اقتران الجهاز' : 'Device Pairing Verification') : ar ? 'طلب استقبال وارد' : 'Incoming Transfer Request'}
        </h2>

        <p className="dialog-peer" dir="auto">
          {pairing?.peerName || incoming?.peerName}
        </p>

        {pairing ? (
          <>
            <p className="dialog-caption">
              {ar ? 'قارن الرمز المكوّن من 6 أرقام على كلا الجهازين:' : 'Verify that this 6-digit code matches on both screens:'}
            </p>
            <div className="pairing-code" dir="ltr">
              {pairing.code.slice(0, 3)} <span>{pairing.code.slice(3)}</span>
            </div>
            <p className="fingerprint" dir="ltr">
              {pairing.peerId.match(/.{1,8}/g)?.join(' ')}
            </p>
          </>
        ) : (
          <div style={{ padding: '12px 0' }}>
            <strong dir="auto" style={{ fontSize: 13.5, display: 'block' }}>
              {incoming!.kind === 'text' ? (ar ? 'نص حافظة' : 'Clipboard payload') : incoming!.name}
            </strong>
            <span dir="ltr" style={{ fontFamily: 'monospace', color: 'var(--argon-accent)', fontSize: 12 }}>
              {formatBytes(incoming!.size)}
            </span>
          </div>
        )}

        <div className="dialog-buttons">
          <button className="action-button" disabled={busy} onClick={() => respond(false)}>
            {ar ? 'رفض' : 'Decline'}
          </button>
          <button className="action-button primary" disabled={busy} onClick={() => respond(true)}>
            {busy ? <Loader2 size={15} className="animate-spin" /> : <Check size={15} />}
            <span>{pair ? (ar ? 'الرمز متطابق (موافقة)' : 'Code Matches') : ar ? 'قبول الاستقبال' : 'Accept'}</span>
          </button>
        </div>
      </section>
    </div>
  );
}
