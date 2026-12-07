import { useCallback, useEffect, useState } from 'react';
import { api } from '../api/client';
import { FraudReport, ServiceRequest, SupportCallback } from '../api/types';
import { ErrorBanner } from '../components/ErrorBanner';

export function AdminCardServicePage() {
  const [requests, setRequests] = useState<ServiceRequest[]>([]);
  const [reports, setReports] = useState<FraudReport[]>([]);
  const [callbacks, setCallbacks] = useState<SupportCallback[]>([]);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const load = useCallback(async () => {
    try {
      const [serviceRequests, fraudReports, supportCallbacks] = await Promise.all([api.getCardServiceRequests(), api.getFraudReports(), api.getSupportCallbacks()]);
      setRequests(serviceRequests); setReports(fraudReports); setCallbacks(supportCallbacks); setError(null);
    } catch (e) { setError(e); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  const decide = async (request: ServiceRequest, decision: 'APPROVE' | 'REJECT') => {
    const fallback = decision === 'APPROVE' ? 'Request approved' : 'Request declined';
    const message = window.prompt('Add a note for the customer', fallback);
    if (message === null) return;
    setBusy(true); setError(null); setNotice('');
    try {
      await api.decideCardServiceRequest(request.id, decision, message);
      setNotice(`Request #${request.id} updated.`); await load();
    } catch (e) { setError(e); }
    finally { setBusy(false); }
  };

  const resolve = async (report: FraudReport) => {
    const resolution = window.prompt('Enter investigation outcome');
    if (!resolution?.trim()) return;
    setBusy(true); setError(null); setNotice('');
    try { await api.resolveFraudReport(report.id, resolution); setNotice(`Fraud report #${report.id} marked reviewed.`); await load(); }
    catch (e) { setError(e); }
    finally { setBusy(false); }
  };

  return <div className="card-management">
    <div className="card-management-heading"><div><span className="eyebrow">Z BANK · OPERATIONS</span><h1>Card service requests</h1>
      <p className="hint">Review credit limit increases, replacement cards, and reported transactions.</p></div></div>
    <ErrorBanner error={error} />{notice && <div className="banner banner-ok" role="status">{notice}</div>}
    <section className="panel"><div className="section-heading"><div><span className="eyebrow">CUSTOMER REQUESTS</span><h2>Service requests</h2></div></div>
      {requests.length === 0 ? <p className="hint">No service requests have been submitted.</p> : <div className="table-scroll"><table className="transaction-table"><thead><tr><th>Request</th><th>Application</th><th>Card</th><th>Details</th><th>Status</th><th>Review</th></tr></thead><tbody>
        {requests.map((request) => <tr key={request.id}><td>#{request.id} · {request.type.replace(/_/g, ' ')}</td><td>{request.applicationId}</td><td>{request.cardNumberMasked}</td>
          <td>{request.type === 'CREDIT_LIMIT_INCREASE' ? `New salary ${request.annualSalary}, requested limit ${request.requestedLimit}` : request.replacementRequested ? 'Lost card; replacement requested' : 'Lost card; block only'}<br />{request.message}</td>
          <td><span className="status-pill">{request.status}</span></td><td>{request.status === 'OPEN' ? <div className="form-actions"><button disabled={busy} onClick={() => void decide(request, 'APPROVE')}>{request.type === 'LOST_CARD' && request.replacementRequested ? 'Issue replacement' : 'Approve'}</button><button className="secondary" disabled={busy} onClick={() => void decide(request, 'REJECT')}>Reject</button></div> : '—'}</td></tr>)}
      </tbody></table></div>}
    </section>
    <section className="panel"><div className="section-heading"><div><span className="eyebrow">ACCOUNT PROTECTION</span><h2>Fraud reports</h2></div></div>
      {reports.length === 0 ? <p className="hint">No fraud reports have been submitted.</p> : <div className="table-scroll"><table className="transaction-table"><thead><tr><th>Report</th><th>Transaction</th><th>Merchant</th><th>Customer statement</th><th>Status</th><th>Resolution</th></tr></thead><tbody>
        {reports.map((report) => <tr key={report.id}><td>#{report.id}<br />{new Date(report.reportedAt).toLocaleString()}</td><td>#{report.transactionId}</td><td>{report.merchantName}</td><td>{report.reason}</td><td><span className="status-pill">{report.status}</span></td><td>{report.status === 'OPEN' ? <button disabled={busy} onClick={() => void resolve(report)}>Mark reviewed</button> : report.resolution}</td></tr>)}
      </tbody></table></div>}
    </section>
    <section className="panel"><div className="section-heading"><div><span className="eyebrow">CUSTOMER SUPPORT</span><h2>Callback requests</h2></div></div>
      {callbacks.length === 0 ? <p className="hint">No callback requests have been submitted.</p> : <div className="table-scroll"><table className="transaction-table"><thead><tr><th>Request</th><th>Customer</th><th>Phone</th><th>Preferred time</th><th>Topic</th><th>Status</th></tr></thead><tbody>
        {callbacks.map((callback) => <tr key={callback.id}><td>#{callback.id}<br />{new Date(callback.createdAt).toLocaleString()}</td><td>{callback.customerId}</td><td>{callback.phone}</td><td>{callback.preferredTime}</td><td>{callback.topic}</td><td><span className="status-pill">{callback.status}</span></td></tr>)}
      </tbody></table></div>}
    </section>
  </div>;
}
