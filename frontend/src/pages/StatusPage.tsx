import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { ApplicationResponse, CardResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ErrorBanner } from '../components/ErrorBanner';

const POLL_MS = 2000;
const MAX_POLLS = 30;

export const STATUS_TEXT: Record<string, string> = {
  SUBMITTED: 'Processing your application…',
  APPROVED: 'Approved',
  ADDITIONAL_DOCUMENTS_REQUIRED: 'Additional documents required',
  REJECTED: 'Rejected',
};

export function StatusPage() {
  const { id = '' } = useParams();
  const { isCustomer } = useAuth();
  const [app, setApp] = useState<ApplicationResponse | null>(null);
  const [card, setCard] = useState<CardResponse | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [timedOut, setTimedOut] = useState(false);

  useEffect(() => {
    let stopped = false;
    let timer: number | undefined;
    let polls = 0;

    async function load() {
      try {
        const current = await api.getApplication(id);
        if (stopped) return;
        setApp(current);
        setError(null);
        if (current.status === 'SUBMITTED') {
          if (++polls < MAX_POLLS) timer = window.setTimeout(load, POLL_MS);
          else setTimedOut(true);
        } else if (current.status === 'APPROVED') {
          api.getCardByApplication(id).then((c) => !stopped && setCard(c)).catch(() => undefined);
        }
      } catch (err) {
        if (!stopped) setError(err);
      }
    }
    load();
    return () => {
      stopped = true;
      window.clearTimeout(timer);
    };
  }, [id]);

  const scored = app?.creditScore != null;
  const decided = !!app && app.status !== 'SUBMITTED';

  return (
    <div className="card">
      <h1>Application status</h1>
      <p className="hint">Application ID: <code>{id}</code></p>
      <ErrorBanner error={error} />

      {app && (
        <>
          <ol className="steps" aria-label="Progress">
            <li className="done">Submitted</li>
            <li className={scored ? 'done' : 'active'}>Credit check</li>
            <li className={decided ? 'done' : scored ? 'active' : ''}>Decision</li>
          </ol>

          <div className={`banner ${app.status === 'APPROVED' ? 'banner-ok' : app.status === 'SUBMITTED' ? 'banner-info' : 'banner-warn'}`}>
            <strong data-testid="status-text">{STATUS_TEXT[app.status] ?? app.status}</strong>
            {app.remarks && decided && <div>{app.remarks}</div>}
          </div>

          {timedOut && <p className="hint">Still processing. Check that credit-rating-service and card-service are running, then refresh.</p>}

          <dl className="details">
            <dt>Credit score</dt><dd>{app.creditScore ?? '—'}</dd>
            {app.status === 'APPROVED' && (
              <>
                <dt>Card type</dt><dd>{app.cardType}</dd>
                <dt>Credit limit</dt><dd>${app.creditLimit?.toLocaleString()}</dd>
                <dt>Card number</dt><dd>{app.cardNumberMasked}</dd>
                {card && <><dt>PIN</dt><dd>{card.pinChanged ? 'Changed – card is ready to use' : 'Default PIN – please change it'}</dd></>}
              </>
            )}
          </dl>

          {app.status === 'APPROVED' && isCustomer && !card?.pinChanged && (
            <p><Link className="button" to="/change-pin" aria-label="Change my PIN">Activate card: change first-time PIN</Link></p>
          )}
          {app.status === 'APPROVED' && isCustomer && card?.activated && (
            <p><Link className="button" to={`/cards/${encodeURIComponent(id)}`}>Manage card, limits & statements</Link></p>
          )}
          {app.status === 'ADDITIONAL_DOCUMENTS_REQUIRED' && (
            <p className="hint">The additional-documents workflow is out of scope for this demo.</p>
          )}
        </>
      )}
    </div>
  );
}
