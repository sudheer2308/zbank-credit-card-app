import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { ApplicationSummary, CardResponse } from '../api/types';
import { ErrorBanner } from '../components/ErrorBanner';

type CardRow = { application: ApplicationSummary; card: CardResponse | null };

export function MyCardsPage() {
  const [rows, setRows] = useState<CardRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);

    api.listApplications()
      .then(async (applications) => {
        const approved = applications.filter((application) => application.status === 'APPROVED');
        const cards = await Promise.all(approved.map(async (application) => {
          try {
            return { application, card: await api.getCardByApplication(application.applicationId) };
          } catch {
            // The application can be approved a little before the card-issuance event is consumed.
            return { application, card: null };
          }
        }));
        if (active) setRows(cards);
      })
      .catch((cause) => { if (active) setError(cause); })
      .finally(() => { if (active) setLoading(false); });

    return () => { active = false; };
  }, [refreshKey]);

  return (
    <section className="panel my-cards-page">
      <div className="section-heading">
        <div><span className="eyebrow">YOUR ACCOUNT</span><h1>My cards</h1></div>
        <button className="button-text" onClick={() => setRefreshKey((value) => value + 1)} disabled={loading}>Refresh</button>
      </div>
      <ErrorBanner error={error} />
      {loading && <p role="status">Loading your cards…</p>}
      {!loading && !error && rows.length === 0 && (
        <div className="empty-state"><h2>No approved cards yet</h2><p>When an application is approved, your card will appear here.</p><Link className="button secondary" to="/">View applications</Link></div>
      )}
      {!loading && rows.length > 0 && (
        <div className="my-card-list">
          {rows.map(({ application, card }) => (
            <article className="my-card-row" key={application.applicationId}>
              <div>
                <span className="eyebrow">{application.firstName} {application.lastName}</span>
                <h2>{card?.cardType ?? 'Credit card'}</h2>
                <p>{card?.cardNumberMasked ?? 'Card is being prepared'}</p>
                <p className={card?.pinChanged ? 'card-ready' : 'card-pending'}>
                  {card?.pinChanged ? 'PIN set · Card active' : card ? 'First-time PIN setup required' : 'Card issuance is still processing'}
                </p>
              </div>
              {card?.pinChanged ? (
                <Link className="button secondary" to={`/cards/${encodeURIComponent(application.applicationId)}`}>Manage card</Link>
              ) : card ? (
                <Link className="button" to="/change-pin">Activate card</Link>
              ) : (
                <button className="button secondary" onClick={() => setRefreshKey((value) => value + 1)}>Check again</button>
              )}
            </article>
          ))}
        </div>
      )}
    </section>
  );
}
