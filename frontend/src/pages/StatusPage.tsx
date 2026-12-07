import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiError, api } from '../api/client';
import { ApplicationResponse, CardResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ErrorBanner } from '../components/ErrorBanner';

const POLL_MS = 2000;
const MAX_POLLS = 30;
const CARD_RETRY_MS = 2000;
const MAX_CARD_ATTEMPTS = 10;

function isTemporaryCardLookupError(error: unknown) {
  return error instanceof ApiError && [0, 404, 502, 503, 504].includes(error.status);
}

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
  const [cardLoading, setCardLoading] = useState(false);
  const [cardError, setCardError] = useState<unknown>(null);
  const [error, setError] = useState<unknown>(null);
  const [timedOut, setTimedOut] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    let stopped = false;
    let timer: number | undefined;
    let cardTimer: number | undefined;
    let polls = 0;
    setApp(null);
    setCard(null);
    setCardError(null);
    setCardLoading(false);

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
          setCardLoading(true);
          setCardError(null);
          const loadCard = async (attempt: number) => {
            try {
              const c = await api.getCardByApplication(id);
              if (!stopped) { setCard(c); setCardError(null); setCardLoading(false); }
            } catch (cause) {
              if (stopped) return;
              if (attempt < MAX_CARD_ATTEMPTS && isTemporaryCardLookupError(cause)) {
                cardTimer = window.setTimeout(() => { void loadCard(attempt + 1); }, CARD_RETRY_MS);
              } else {
                setCard(null);
                setCardError(cause);
                setCardLoading(false);
              }
            }
          };
          void loadCard(1);
        }
      } catch (err) {
        if (!stopped) setError(err);
      }
    }
    load();
    return () => {
      stopped = true;
      window.clearTimeout(timer);
      window.clearTimeout(cardTimer);
    };
  }, [id, refreshKey]);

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

          {app.status === 'APPROVED' && cardLoading && <p role="status" className="hint">Preparing your card and first-time PIN setup…</p>}
          {app.status === 'APPROVED' && cardError && (
            <div className="notice notice-error" role="alert">
              <div><strong>Couldn’t load your card yet.</strong><p>Card service may still be starting. Retry to check whether first-time PIN setup is ready.</p></div>
              <button className="secondary" onClick={() => setRefreshKey((key) => key + 1)} disabled={cardLoading}>Retry</button>
            </div>
          )}
          {app.status === 'APPROVED' && isCustomer && card && !card.pinChanged && (
            <p><Link className="button" to="/change-pin" aria-label="Change my PIN">Activate card: change first-time PIN</Link></p>
          )}
          {app.status === 'APPROVED' && isCustomer && card?.pinChanged && (
            <p><Link className="button" to={`/cards/${encodeURIComponent(id)}`}>Manage transactions & card</Link></p>
          )}
          {app.status === 'ADDITIONAL_DOCUMENTS_REQUIRED' && (
            <p className="hint">The additional-documents workflow is out of scope for this demo.</p>
          )}
        </>
      )}
    </div>
  );
}
