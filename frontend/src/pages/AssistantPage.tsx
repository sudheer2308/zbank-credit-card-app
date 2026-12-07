import { FormEvent, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, ApiError } from '../api/client';

type Turn = { role: 'user' | 'assistant'; content: string };
type Action = 'NONE' | 'START_APPLICATION' | 'REPORT_FRAUD' | 'REQUEST_CALLBACK';

const welcome: Turn = {
  role: 'assistant',
  content: 'Hi! I’m the ZBank assistant. I can answer questions, guide you through a credit-card application, help report a suspicious transaction, or request a callback from support. What can I help with?',
};

export function AssistantPage() {
  const [turns, setTurns] = useState<Turn[]>([welcome]);
  const [draft, setDraft] = useState('');
  const [action, setAction] = useState<Action>('NONE');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  async function send(text = draft) {
    const content = text.trim();
    if (!content || busy) return;
    const next = [...turns, { role: 'user' as const, content }];
    setTurns(next); setDraft(''); setAction('NONE'); setError(''); setSuccess(''); setBusy(true);
    try {
      const answer = await api.chatAssistant(next.slice(-12));
      const citations = answer.sources?.length ? `\n\nSources: ${answer.sources.map((source) => `${source.title} — ${source.section}`).join('; ')}` : '';
      setTurns([...next, { role: 'assistant', content: `${answer.reply}${citations}` }]);
      setAction(answer.action);
    } catch (e) {
      const message = e instanceof ApiError ? e.message : 'The assistant could not respond. Please try again.';
      setError(message);
    } finally { setBusy(false); }
  }

  async function reportFraud(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setBusy(true); setError('');
    try {
      await api.reportCardFraud(String(data.get('applicationId')), Number(data.get('transactionId')), String(data.get('reason')));
      setSuccess('Your fraud report was submitted to ZBank for review.'); setAction('NONE');
    } catch (e) { setError(e instanceof ApiError ? e.message : 'Could not submit the fraud report.'); }
    finally { setBusy(false); }
  }

  async function requestCallback(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setBusy(true); setError('');
    try {
      const result = await api.requestSupportCallback(String(data.get('phone')), String(data.get('preferredTime')), String(data.get('topic')));
      setSuccess(`Callback request #${result.id} was sent to ZBank support.`); setAction('NONE');
    } catch (e) { setError(e instanceof ApiError ? e.message : 'Could not request a callback.'); }
    finally { setBusy(false); }
  }

  const actionCard = useMemo(() => {
    if (action === 'START_APPLICATION') return <div className="assistant-action"><span>Next step</span><p>Continue in the secure application form. Your information is sent only when you submit that form.</p><Link className="button" to="/apply">Open application form →</Link></div>;
    if (action === 'REPORT_FRAUD') return <form className="assistant-action assistant-form" onSubmit={(e) => void reportFraud(e)}>
      <span>Submit a fraud report</span><p>Enter the application ID and transaction ID shown in your ZBank account. ZBank verifies access before accepting the report.</p>
      <label>Application ID<input name="applicationId" required maxLength={80} /></label>
      <label>Transaction ID<input name="transactionId" required type="number" min="1" /></label>
      <label>What happened?<textarea name="reason" required maxLength={500} rows={3} /></label>
      <button disabled={busy}>{busy ? 'Sending…' : 'Submit fraud report'}</button>
    </form>;
    if (action === 'REQUEST_CALLBACK') return <form className="assistant-action assistant-form" onSubmit={(e) => void requestCallback(e)}>
      <span>Request a support callback</span><p>Share a phone number and a good time to call. Avoid including card or identity-document numbers.</p>
      <label>Phone<input name="phone" required maxLength={24} placeholder="+1 555 010 1234" /></label>
      <label>Best time to call<input name="preferredTime" required maxLength={100} placeholder="Weekdays, 9 AM–noon" /></label>
      <label>How can support help?<textarea name="topic" required maxLength={500} rows={3} /></label>
      <button disabled={busy}>{busy ? 'Sending…' : 'Request callback'}</button>
    </form>;
    return null;
  }, [action, busy]);

  return <section className="assistant-shell">
    <header className="assistant-heading"><div><span className="eyebrow">ZBANK SUPPORT</span><h1>AI assistant</h1><p>Ask a question or choose a task. Secure actions require your confirmation.</p></div><Link className="button secondary" to="/">Back to dashboard</Link></header>
    <div className="assistant-card">
      <div className="assistant-status"><span className="assistant-dot" /> ZBank assistant <small>Online</small></div>
      <div className="assistant-messages" aria-live="polite">{turns.map((turn, i) => <div className={`assistant-message ${turn.role}`} key={`${i}-${turn.role}`}><span>{turn.role === 'assistant' ? 'ZB' : 'You'}</span><p>{turn.content}</p></div>)}{busy && <div className="assistant-thinking">Thinking…</div>}</div>
      {actionCard}
      {success && <p role="status" className="assistant-success">{success}</p>}{error && <p role="alert" className="assistant-error">{error}</p>}
      <form className="assistant-compose" onSubmit={(e) => { e.preventDefault(); void send(); }}><textarea aria-label="Message the ZBank assistant" rows={2} maxLength={2000} placeholder="Ask about your card, application, or account…" value={draft} onChange={(e) => setDraft(e.target.value)} /><button disabled={busy || !draft.trim()}>{busy ? 'Sending…' : 'Send'}</button></form>
      <p className="assistant-disclaimer">Messages are sent to OpenAI to generate replies. AI can make mistakes. Never share your password, PIN, CVV, full card number, or full identity-document number.</p>
    </div>
    <div className="assistant-shortcuts"><strong>Start with a task</strong><button className="secondary" onClick={() => void send('I want to apply for a credit card.')}>Apply for a card</button><button className="secondary" onClick={() => void send('I need to report a suspicious card transaction.')}>Report fraud</button><button className="secondary" onClick={() => void send('Please have support call me.')}>Request a callback</button></div>
  </section>;
}
