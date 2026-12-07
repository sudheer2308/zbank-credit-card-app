import { FormEvent, useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { CardBalance, CardResponse, CardTransaction, TransactionChannel, TransactionControl, TransactionRegion } from '../api/types';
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
        return;
      }
      const [currentBalance, currentControls, currentTransactions] = await Promise.all([
        api.getCardBalance(applicationId), api.getCardControls(applicationId), api.getCardTransactions(applicationId),
      ]);
      setBalance(currentBalance);
      setControls(currentControls);
      setTransactions(currentTransactions);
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
                          <input id={`${region}-${channel}-enabled`} type="checkbox" checked={item.enabled}
                            onChange={(e) => updateControl(region, channel, { enabled: e.target.checked })} />
                          <span><strong>{channelLabel[channel]}</strong><small>{channel}</small></span>
                        </label>
                        <label className="limit-input" htmlFor={inputId}><span>Max / transaction</span>
                          <span className="currency-input"><b>$</b><input id={inputId} type="number" min="0.01" max={balance.creditLimit} step="0.01"
                            value={item.perTransactionLimit} onChange={(e) => updateControl(region, channel, { perTransactionLimit: Number(e.target.value || 0) })} /></span>
                        </label>
                      </div>;
                    })}
                  </div>
                ))}
              </div>
              <div className="form-actions"><button type="submit" disabled={saving || controls.length !== 8}>{saving ? 'Saving…' : 'Save controls'}</button></div>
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
              <button type="submit" disabled={saving}>{saving ? 'Checking…' : 'Authorize demo transaction'}</button>
            </form>
          </section>

          <section className="panel statement-panel">
            <div className="section-heading"><div><span className="eyebrow">ACCOUNT ACTIVITY</span><h2>Statement & transactions</h2></div>
              <div className="statement-actions"><button type="button" className="secondary" onClick={() => void download('pdf')}>Download PDF</button>
                <button type="button" className="secondary" onClick={() => void download('xlsx')}>Download Excel</button></div>
            </div>
            {transactions.length === 0 ? <p className="hint">No posted transactions yet. Statements will include your balance and an empty transaction list.</p> :
              <div className="table-scroll"><table className="transaction-table"><thead><tr><th>Date</th><th>Merchant</th><th>Region</th><th>Type</th><th>Amount</th></tr></thead>
                <tbody>{transactions.map((tx) => <tr key={tx.id}><td>{dateTime(tx.transactionAt)}</td><td>{tx.merchantName}</td><td>{tx.region}</td><td>{channelLabel[tx.channel]}</td><td>{money(tx.amount)}</td></tr>)}</tbody>
              </table></div>}
          </section>
        </>
      )}
    </div>
  );
}
