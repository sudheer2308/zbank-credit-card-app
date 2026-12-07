import { FormEvent, useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { CardBalance, CardPayment, CardResponse, CardTransaction, FraudReport, ServiceRequest, TransactionChannel, TransactionControl, TransactionRegion } from '../api/types';
import { ErrorBanner } from '../components/ErrorBanner';

const regions: TransactionRegion[] = ['DOMESTIC', 'INTERNATIONAL'];
const channels: TransactionChannel[] = ['POS', 'TAP', 'ONLINE', 'ATM'];
const channelLabel: Record<TransactionChannel, string> = {
  POS: 'Point of sale', TAP: 'Tap and pay', ONLINE: 'Online merchants', ATM: 'ATM withdrawals',
};
const money = (amount: number) => new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(amount);
const dateTime = (value: string) => new Date(value).toLocaleString();

export function CardControlsPage() {
  const { applicationId = '' } = useParams();
  const [card, setCard] = useState<CardResponse | null>(null);
  const [balance, setBalance] = useState<CardBalance | null>(null);
  const [controls, setControls] = useState<TransactionControl[]>([]);
  const [transactions, setTransactions] = useState<CardTransaction[]>([]);
  const [payments, setPayments] = useState<CardPayment[]>([]);
  const [fraudReports, setFraudReports] = useState<FraudReport[]>([]);
  const [serviceRequests, setServiceRequests] = useState<ServiceRequest[]>([]);
  const [paymentAmount, setPaymentAmount] = useState('');
  const [salary, setSalary] = useState('');
  const [requestedLimit, setRequestedLimit] = useState('');
  const [fraudTransaction, setFraudTransaction] = useState<number | null>(null);
  const [fraudReason, setFraudReason] = useState('');
  const [replacementRequested, setReplacementRequested] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [transactionForm, setTransactionForm] = useState({
    region: 'DOMESTIC' as TransactionRegion,
    channel: 'POS' as TransactionChannel,
    amount: '',
    merchantName: '',
  });

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const currentCard = await api.getCardByApplication(applicationId);
      setCard(currentCard);
      if (!currentCard.activated) {
        setBalance(null);
        setControls([]);
        setTransactions([]);
        setPayments([]);
        return;
      }
      const [currentBalance, currentControls, currentTransactions, currentPayments, currentFraudReports, currentRequests] = await Promise.all([
        api.getCardBalance(applicationId), api.getCardControls(applicationId), api.getCardTransactions(applicationId),
        api.getCardPayments(applicationId), api.getFraudReports(), api.getCardServiceRequests(),
      ]);
      setBalance(currentBalance);
      setControls(currentControls);
      setTransactions(currentTransactions);
      setPayments(currentPayments);
      setFraudReports(currentFraudReports);
      setServiceRequests(currentRequests);
      setPaymentAmount(currentBalance.currentBalance.toFixed(2));
      setError(null);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, [applicationId]);

  useEffect(() => { void load(); }, [load]);

  const updateControl = (region: TransactionRegion, channel: TransactionChannel, patch: Partial<TransactionControl>) => {
    setControls((items) => items.map((item) => item.region === region && item.channel === channel ? { ...item, ...patch } : item));
  };

  const saveControls = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true); setError(null); setNotice('');
    try {
      const updated = await api.updateCardControls(applicationId, controls);
      setControls(updated);
      setNotice('Transaction controls saved. New transactions will use these limits.');
    } catch (err) { setError(err); }
    finally { setSaving(false); }
  };

  const authorize = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true); setError(null); setNotice('');
    try {
      const transaction = await api.authorizeCardTransaction(applicationId, {
        region: transactionForm.region,
        channel: transactionForm.channel,
        amount: Number(transactionForm.amount),
        merchantName: transactionForm.merchantName,
      });
      setNotice(`${money(transaction.amount)} approved for ${transaction.merchantName}.`);
      setTransactionForm((form) => ({ ...form, amount: '', merchantName: '' }));
      await load();
    } catch (err) { setError(err); }
    finally { setSaving(false); }
  };

  const download = async (format: 'pdf' | 'xlsx') => {
    setError(null);
    try { await api.downloadStatement(applicationId, format); }
    catch (err) { setError(err); }
  };

  const payNow = async (event: FormEvent) => {
    event.preventDefault(); setSaving(true); setError(null); setNotice('');
    try {
      const payment = await api.payCardBalance(applicationId, Number(paymentAmount));
      setNotice(`Payment of ${money(payment.amount)} recorded. Reference ${payment.reference.slice(0, 8)}.`);
      await load();
    } catch (err) { setError(err); }
    finally { setSaving(false); }
  };

  const reportFraud = async (event: FormEvent, transactionId: number) => {
    event.preventDefault(); setSaving(true); setError(null); setNotice('');
    try {
      await api.reportCardFraud(applicationId, transactionId, fraudReason);
      setNotice('Fraud report submitted for review.'); setFraudReason(''); setFraudTransaction(null); await load();
    } catch (err) { setError(err); }
    finally { setSaving(false); }
  };

  const reportLost = async (event: FormEvent) => {
    event.preventDefault();
    if (!window.confirm('This blocks the card immediately. Continue?')) return;
    setSaving(true); setError(null); setNotice('');
    try {
      const request = await api.reportLostCard(applicationId, replacementRequested,
        replacementRequested ? 'Reported lost/stolen; replacement requested' : 'Reported lost/stolen; block only');
      setNotice(`Card blocked immediately. Request #${request.id} submitted${replacementRequested ? ' for replacement' : ''}.`);
      await load();
    } catch (err) { setError(err); }
    finally { setSaving(false); }
  };

  const requestLimitIncrease = async (event: FormEvent) => {
    event.preventDefault(); setSaving(true); setError(null); setNotice('');
    try {
      const request = await api.requestCreditLimitIncrease(applicationId, Number(requestedLimit), Number(salary), 'Annual salary increased');
      setNotice(`Credit limit request #${request.id} submitted for review.`);
      setRequestedLimit(''); setSalary(''); await load();
    } catch (err) { setError(err); }
    finally { setSaving(false); }
  };

  return (
    <div className="card-management">
      <div className="card-management-heading">
        <div><span className="eyebrow">Z BANK · CARD SERVICES</span><h1>Card controls</h1>
          <p className="hint">Application <code>{applicationId}</code>{card ? ` · ${card.cardNumberMasked} · ${card.cardType}` : ''}</p>
        </div>
        <Link className="button secondary" to={`/applications/${encodeURIComponent(applicationId)}`}>Back to application</Link>
      </div>
      <ErrorBanner error={error} />
      {notice && <div className="banner banner-ok" role="status">{notice}</div>}
      {loading && <p className="hint">Loading card details…</p>}

      {!loading && card && !card.activated && (
        <section className="panel activation-panel">
          <h2>Activate your card to continue</h2>
          <p>Change the first-time PIN to activate the card. Your balance, transaction controls, and statements will be available afterward.</p>
          <Link className="button" to="/change-pin">Change first-time PIN</Link>
        </section>
      )}

      {!loading && card?.activated && balance && (
        <>
          {card.status === 'BLOCKED' && <div className="banner banner-error" role="alert">This card is blocked. New purchases are disabled. You can still pay any outstanding balance.</div>}
          <section className="balance-grid" aria-label="Card balance summary">
            <div className="balance-card balance-primary"><span>Current balance</span><strong>{money(balance.currentBalance)}</strong><small>Posted purchases</small></div>
            <div className="balance-card"><span>Available credit</span><strong>{money(balance.availableCredit)}</strong><small>Of {money(balance.creditLimit)} total limit</small></div>
            <div className="balance-card"><span>Card activation</span><strong className="balance-status">Active</strong><small>{balance.activatedAt ? dateTime(balance.activatedAt) : 'First-time PIN changed'}</small></div>
          </section>

          <section className="panel card-controls-panel">
            <div className="section-heading"><div><span className="eyebrow">SPENDING SAFETY</span><h2>Transaction controls</h2></div>
              <span className="hint">Limits apply to each transaction, including each tap.</span>
            </div>
            <form onSubmit={saveControls}>
              <div className="control-regions">
                {regions.map((region) => (
                  <div className="control-region" key={region}>
                    <h3>{region === 'DOMESTIC' ? 'Domestic transactions' : 'International transactions'}</h3>
                    {channels.map((channel) => {
                      const item = controls.find((control) => control.region === region && control.channel === channel);
                      if (!item) return null;
                      const inputId = `${region}-${channel}-limit`;
                      return <div className="control-row" key={channel}>
                        <label className="control-toggle" htmlFor={`${region}-${channel}-enabled`}>
                          <input id={`${region}-${channel}-enabled`} type="checkbox" checked={item.enabled} disabled={card.status === 'BLOCKED'}
                            onChange={(e) => updateControl(region, channel, { enabled: e.target.checked })} />
                          <span><strong>{channelLabel[channel]}</strong><small>{channel}</small></span>
                        </label>
                        <label className="limit-input" htmlFor={inputId}><span>Max / transaction</span>
                          <span className="currency-input"><b>$</b><input id={inputId} type="number" min="0.01" max={balance.creditLimit} step="0.01"
                            value={item.perTransactionLimit} disabled={card.status === 'BLOCKED'} onChange={(e) => updateControl(region, channel, { perTransactionLimit: Number(e.target.value || 0) })} /></span>
                        </label>
                      </div>;
                    })}
                  </div>
                ))}
              </div>
              <div className="form-actions"><button type="submit" disabled={saving || controls.length !== 8 || card.status === 'BLOCKED'}>{saving ? 'Saving…' : 'Save controls'}</button></div>
            </form>
          </section>

          <section className="panel demo-transaction-panel">
            <div className="section-heading"><div><span className="eyebrow">DEMO AUTHORIZATION</span><h2>Try a transaction</h2></div>
              <span className="hint">The service checks your controls and available credit before posting.</span>
            </div>
            <form className="transaction-form" onSubmit={authorize}>
              <div className="field"><label htmlFor="transaction-region">Region</label><select id="transaction-region" value={transactionForm.region}
                onChange={(e) => setTransactionForm({ ...transactionForm, region: e.target.value as TransactionRegion })}>
                {regions.map((r) => <option key={r} value={r}>{r === 'DOMESTIC' ? 'Domestic' : 'International'}</option>)}
              </select></div>
              <div className="field"><label htmlFor="transaction-channel">Transaction type</label><select id="transaction-channel" value={transactionForm.channel}
                onChange={(e) => setTransactionForm({ ...transactionForm, channel: e.target.value as TransactionChannel })}>
                {channels.map((c) => <option key={c} value={c}>{channelLabel[c]}</option>)}
              </select></div>
              <div className="field"><label htmlFor="transaction-merchant">Merchant</label><input id="transaction-merchant" required maxLength={120} value={transactionForm.merchantName}
                onChange={(e) => setTransactionForm({ ...transactionForm, merchantName: e.target.value })} placeholder="Example Store" /></div>
              <div className="field"><label htmlFor="transaction-amount">Amount</label><input id="transaction-amount" required type="number" min="0.01" step="0.01" value={transactionForm.amount}
                onChange={(e) => setTransactionForm({ ...transactionForm, amount: e.target.value })} placeholder="0.00" /></div>
              <button type="submit" disabled={saving || card.status === 'BLOCKED'}>{saving ? 'Checking…' : 'Authorize demo transaction'}</button>
            </form>
          </section>

          <section className="panel">
            <div className="section-heading"><div><span className="eyebrow">PAYMENT CENTER</span><h2>Pay your current balance</h2></div>
              <span className="hint">Demo payment records a payment against this card balance.</span></div>
            <form className="transaction-form" onSubmit={payNow}>
              <div className="field"><label htmlFor="payment-amount">Payment amount</label><input id="payment-amount" required type="number" min="0.01" max={balance.currentBalance} step="0.01"
                value={paymentAmount} onChange={(e) => setPaymentAmount(e.target.value)} disabled={balance.currentBalance <= 0} /></div>
              <p className="hint">Outstanding balance: <strong>{money(balance.currentBalance)}</strong></p>
              <button type="submit" disabled={saving || balance.currentBalance <= 0}>{saving ? 'Processing…' : 'Pay now'}</button>
            </form>
            {payments.length > 0 && <div className="table-scroll"><table className="transaction-table"><thead><tr><th>Payment date</th><th>Reference</th><th>Amount</th></tr></thead><tbody>
              {payments.map((payment) => <tr key={payment.id}><td>{dateTime(payment.paymentAt)}</td><td>{payment.reference.slice(0, 12)}</td><td>{money(payment.amount)}</td></tr>)}
            </tbody></table></div>}
          </section>

          <section className="panel">
            <div className="section-heading"><div><span className="eyebrow">CARD SECURITY</span><h2>Lost or stolen card</h2></div>
              <span className="hint">Reporting blocks the current card immediately.</span></div>
            {card.status === 'BLOCKED' ? <p className="hint">Your card is blocked. {serviceRequests.some((r) => r.applicationId === applicationId && r.type === 'LOST_CARD' && r.status === 'OPEN') ? 'A service request is under review.' : 'Contact support if you need help.'}</p> :
              <form className="transaction-form" onSubmit={reportLost}>
                <label className="control-toggle"><input type="checkbox" checked={replacementRequested} onChange={(e) => setReplacementRequested(e.target.checked)} />
                  <span><strong>Request a replacement card</strong><small>Admin review required; your old card is blocked now.</small></span></label>
                <button type="submit" className="danger" disabled={saving}>{saving ? 'Submitting…' : 'Block card and submit request'}</button>
              </form>}
          </section>

          <section className="panel">
            <div className="section-heading"><div><span className="eyebrow">CREDIT PROFILE</span><h2>Request a higher credit limit</h2></div>
              <span className="hint">An increase in salary can support a limit review.</span></div>
            <form className="transaction-form" onSubmit={requestLimitIncrease}>
              <div className="field"><label htmlFor="annual-salary">Updated annual salary</label><input id="annual-salary" type="number" min="1" step="0.01" required value={salary} onChange={(e) => setSalary(e.target.value)} /></div>
              <div className="field"><label htmlFor="requested-limit">Requested total limit</label><input id="requested-limit" type="number" min={balance.creditLimit + 0.01} step="0.01" required value={requestedLimit} onChange={(e) => setRequestedLimit(e.target.value)} /></div>
              <button type="submit" disabled={saving || card.status === 'BLOCKED'}>{saving ? 'Submitting…' : 'Submit for review'}</button>
            </form>
            {serviceRequests.length > 0 && <div className="service-request-list"><h3>Your card service requests</h3>
              {serviceRequests.filter((request) => request.applicationId === applicationId).map((request) => <div className="service-request-item" key={request.id}>
                <span><strong>{request.type === 'CREDIT_LIMIT_INCREASE' ? 'Credit limit increase' : 'Lost card / replacement'}</strong>
                  <small>Request #{request.id} · {dateTime(request.createdAt)}</small></span>
                <span className="status-pill">{request.status}</span>
                {request.message && <p>{request.message}</p>}
              </div>)}
            </div>}
          </section>

          <section className="panel statement-panel">
            <div className="section-heading"><div><span className="eyebrow">ACCOUNT ACTIVITY</span><h2>Statement & transactions</h2></div>
              <div className="statement-actions"><button type="button" className="secondary" onClick={() => void download('pdf')}>Download PDF</button>
                <button type="button" className="secondary" onClick={() => void download('xlsx')}>Download Excel</button></div>
            </div>
            {transactions.length === 0 ? <p className="hint">No posted transactions yet. Statements will include your balance and an empty transaction list.</p> :
              <div className="table-scroll"><table className="transaction-table"><thead><tr><th>Date</th><th>Merchant</th><th>Region</th><th>Type</th><th>Amount</th><th>Fraud report</th></tr></thead>
                <tbody>{transactions.map((tx) => { const report = fraudReports.find((item) => item.transactionId === tx.id); return <tr key={tx.id}><td>{dateTime(tx.transactionAt)}</td><td>{tx.merchantName}</td><td>{tx.region}</td><td>{channelLabel[tx.channel]}</td><td>{money(tx.amount)}</td><td>
                  {report ? <span className="status-pill">Reported · {report.status.toLowerCase()}</span> : fraudTransaction === tx.id ? <form onSubmit={(event) => void reportFraud(event, tx.id)}>
                    <input aria-label={`Reason for reporting ${tx.merchantName}`} required maxLength={500} value={fraudReason} onChange={(e) => setFraudReason(e.target.value)} placeholder="Why is this fraudulent?" />
                    <button type="submit" disabled={saving}>Send</button><button type="button" className="secondary" onClick={() => { setFraudTransaction(null); setFraudReason(''); }}>Cancel</button>
                  </form> : <button type="button" className="secondary" onClick={() => setFraudTransaction(tx.id)}>Report fraud</button>}
                </td></tr>; })}</tbody>
              </table></div>}
          </section>
        </>
      )}
    </div>
  );
}
