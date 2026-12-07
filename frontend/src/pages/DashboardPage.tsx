import { FormEvent, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, ApiError } from '../api/client';
import { ApplicationSummary } from '../api/types';
import { useAuth } from '../auth/AuthContext';

export function DashboardPage() {
  const { session, isCustomer, isAdmin } = useAuth();
  const navigate = useNavigate();
  const [lookup, setLookup] = useState('');
  const [applications, setApplications] = useState<ApplicationSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState<unknown>(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [rejectId, setRejectId] = useState<string | null>(null);
  const [rejectMessage, setRejectMessage] = useState('');
  const [rejectError, setRejectError] = useState<unknown>(null);
  const [rejecting, setRejecting] = useState(false);

  useEffect(() => {
    if (!session || (!isCustomer && !isAdmin)) return;
    let active = true;
    setLoading(true);
    setLoadError(null);
    api.listApplications()
      .then((items) => {
        if (!active) return;
        if (Array.isArray(items)) setApplications(items);
        else setLoadError(new Error('Unexpected applications response'));
      })
      .catch((error) => { if (active) setLoadError(error); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [session, isCustomer, isAdmin, refreshKey]);

  function onLookup(e: FormEvent) {
    e.preventDefault();
    if (lookup.trim()) navigate(`/applications/${lookup.trim()}`);
  }

  const forbidden = loadError instanceof ApiError && loadError.status === 403;

  async function submitRejection(e: FormEvent) {
    e.preventDefault();
    if (!rejectId || !rejectMessage.trim()) return;
    setRejecting(true);
    setRejectError(null);
    try {
      await api.rejectApplication(rejectId, rejectMessage.trim());
      setApplications((items) => items.map((item) =>
        item.applicationId === rejectId ? { ...item, status: 'REJECTED', editable: true } : item));
      setRejectId(null);
      setRejectMessage('');
    } catch (error) {
      setRejectError(error);
    } finally {
      setRejecting(false);
    }
  }

  return (
    <div className="dashboard">
      <section className="welcome-panel">
        <div>
          <span className="eyebrow">Z BANK · CREDIT CARD SERVICES</span>
          <h1>Welcome, {session?.username}</h1>
          <p>{isAdmin ? "Review and manage customer applications from your administrator workspace." : "Manage your card application and keep track of every update in one place."}</p>
        </div>
        {(isCustomer || isAdmin) && <Link className="button button-light" to="/apply">{isAdmin ? 'Create application' : 'Apply for a credit card'} <span aria-hidden="true">→</span></Link>}
      </section>

      {(isCustomer || isAdmin) && (
        <div className="quick-actions">
          <Link to="/apply" className="action-card">
            <span className="action-icon">＋</span>
            <span><strong>{isAdmin ? 'Create an application' : 'Apply for a card'}</strong><small>{isAdmin ? 'Enter an application for a customer' : 'Submit a new credit card application'}</small></span>
            <span className="action-arrow">→</span>
          </Link>
          {isCustomer && <Link to="/cards" className="action-card">
            <span className="action-icon action-icon-alt">⌁</span>
            <span><strong>Manage your cards</strong><small>Activate a new card or manage an active card</small></span>
            <span className="action-arrow">→</span>
          </Link>}
        </div>
      )}

      <section className="panel lookup-panel">
        <div className="section-heading">
          <div><span className="eyebrow">QUICK LOOKUP</span><h2>Find an application</h2></div>
        </div>
        <form onSubmit={onLookup} className="lookup-form">
          <label className="search-field">
            <span aria-hidden="true" className="search-icon">⌕</span>
            <input aria-label="Application ID" placeholder="Enter your application ID" value={lookup} onChange={(e) => setLookup(e.target.value)} />
          </label>
          <button type="submit" disabled={!lookup.trim()}>View status <span aria-hidden="true">→</span></button>
        </form>
      </section>

      {(isCustomer || isAdmin) && (
        <section className="panel applications-panel">
          <div className="section-heading">
            <div><span className="eyebrow">YOUR ACCOUNT</span><h2>{isAdmin ? "All applications" : "Your applications"} <span className="count">{applications.length}</span></h2></div>
            <button className="button-text" onClick={() => setRefreshKey((key) => key + 1)} disabled={loading}>Refresh</button>
          </div>

          {forbidden ? (
            <div className="notice notice-error" role="alert">
              <div><strong>We couldn’t load your applications.</strong>
                <p>Restart the application service so it picks up the new list permission, then sign in again and refresh.</p>
              </div>
              <button className="secondary" onClick={() => setRefreshKey((key) => key + 1)}>Try again</button>
            </div>
          ) : loadError ? (
            <div className="notice notice-error" role="alert">
              <div><strong>Applications are temporarily unavailable.</strong><p>Please try again in a moment.</p></div>
              <button className="secondary" onClick={() => setRefreshKey((key) => key + 1)}>Try again</button>
            </div>
          ) : loading ? (
            <div className="application-skeleton" aria-label="Loading applications">
              <span /><span /><span />
            </div>
          ) : applications.length === 0 ? (
            <div className="empty-state">
              <span className="empty-icon" aria-hidden="true">▤</span>
              <h3>No applications yet</h3>
              <p>When you apply for a card, its status and updates will appear here.</p>
              {isCustomer && <Link className="button" to="/apply">Apply for a credit card</Link>}
            </div>
          ) : (
            <ul className="application-list">
              {applications.map((application) => (
                <li key={application.applicationId} className="application-row">
                  <div className="application-mark" aria-hidden="true">Z</div>
                  <div className="application-main">
                    <Link to={`/applications/${application.applicationId}`} className="application-name">
                      {application.firstName} {application.lastName}
                    </Link>
                    <span className="application-meta">ID {application.applicationId} · {new Date(application.createdAt).toLocaleDateString()} · Workflow {application.sagaState || 'SUBMITTED'}</span>
                  </div>
                  <span className={`status-pill status-${application.status.toLowerCase()}`}>{application.status.replace(/_/g, ' ')}</span>
                  {isAdmin && application.editable && <Link className="row-action" to={`/applications/${application.applicationId}/edit`}>Edit</Link>}
                  {isAdmin && application.status === 'SUBMITTED' && <button className="row-action" onClick={() => {
                    setRejectId(application.applicationId); setRejectMessage(''); setRejectError(null);
                  }}>Reject</button>}
                  {isAdmin && <button className="row-delete" disabled={deletingId === application.applicationId} onClick={async () => {
                    if (!window.confirm(`Delete application ${application.applicationId}? This cannot be undone.`)) return;
                    setDeletingId(application.applicationId);
                    try {
                      await api.deleteApplication(application.applicationId);
                      setApplications((items) => items.filter((item) => item.applicationId !== application.applicationId));
                    } catch (error) { setLoadError(error); }
                    finally { setDeletingId(null); }
                  }}>{deletingId === application.applicationId ? 'Deleting…' : 'Delete'}</button>}
                  {!isAdmin && <Link aria-label={`View application ${application.applicationId}`} className="row-arrow" to={`/applications/${application.applicationId}`}>→</Link>}
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
      {rejectId && (
        <div className="modal-backdrop" role="presentation" onMouseDown={(event) => {
          if (event.target === event.currentTarget && !rejecting) setRejectId(null);
        }}>
          <section className="reject-modal" role="dialog" aria-modal="true" aria-labelledby="reject-title">
            <span className="eyebrow">ADMIN REVIEW</span>
            <h2 id="reject-title">Reject application</h2>
            <p className="hint">This message will appear to the customer on their application status page.</p>
            <form onSubmit={submitRejection}>
              <label htmlFor="rejection-message">Message to customer</label>
              <textarea id="rejection-message" maxLength={1000} required value={rejectMessage}
                onChange={(event) => setRejectMessage(event.target.value)}
                placeholder="Explain why this application was rejected…" />
              <div className="char-count">{rejectMessage.length}/1000</div>
              {!!rejectError && <div className="inline-error" role="alert">{rejectError instanceof Error ? rejectError.message : 'Could not reject application.'}</div>}
              <div className="form-actions">
                <button type="button" className="secondary" disabled={rejecting} onClick={() => setRejectId(null)}>Cancel</button>
                <button type="submit" className="danger-button" disabled={rejecting || !rejectMessage.trim()}>{rejecting ? 'Sending…' : 'Reject and send message'}</button>
              </div>
            </form>
          </section>
        </div>
      )}
    </div>
  );
}
