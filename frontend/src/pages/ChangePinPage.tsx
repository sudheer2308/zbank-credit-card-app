import { ChangeEvent, FormEvent, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { ChangePinResponse } from '../api/types';
import { ErrorBanner } from '../components/ErrorBanner';
import { Field } from '../components/Field';
import { emptyPinForm, PinFormValues, validatePin } from '../lib/validation';

export function ChangePinPage() {
  const [values, setValues] = useState<PinFormValues>(emptyPinForm);
  const [errors, setErrors] = useState<ReturnType<typeof validatePin>>({});
  const [submitError, setSubmitError] = useState<unknown>(null);
  const [result, setResult] = useState<ChangePinResponse | null>(null);
  const [busy, setBusy] = useState(false);

  const set = (name: keyof PinFormValues) => (e: ChangeEvent<HTMLInputElement>) =>
    setValues((v) => ({ ...v, [name]: e.target.value }));

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    const found = validatePin(values);
    setErrors(found);
    setSubmitError(null);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      setResult(await api.changePin({
        cardNumber: values.cardNumber.replace(/\s/g, ''),
        firstTimePin: values.firstTimePin,
        documentId: values.documentId.trim(),
        newPin: values.newPin,
        confirmPin: values.confirmPin,
      }));
      setValues(emptyPinForm);
    } catch (err) {
      setSubmitError(err);
    } finally {
      setBusy(false);
    }
  }

  if (result) {
    return (
      <div className="card narrow">
        <h1>PIN updated</h1>
        <div className="banner banner-ok" role="status">
          <strong>{result.message}</strong>
          <div>Card {result.cardNumberMasked}</div>
          <div>Audit: <code>{result.auditEvent}</code></div>
        </div>
        <p><Link className="button" to={`/cards/${encodeURIComponent(result.applicationId)}`}>View balance and manage card</Link></p>
      </div>
    );
  }

  return (
    <div className="card narrow">
      <h1>First-time login: change your PIN</h1>
      <ErrorBanner error={submitError} />
      <form onSubmit={onSubmit} noValidate>
        <Field label="Card number" name="cardNumber" error={errors.cardNumber}>
          <input id="cardNumber" inputMode="numeric" autoComplete="off" value={values.cardNumber} onChange={set('cardNumber')} />
        </Field>
        <Field label="First-time PIN" name="firstTimePin" error={errors.firstTimePin}>
          <input id="firstTimePin" type="password" inputMode="numeric" maxLength={4} autoComplete="off" value={values.firstTimePin} onChange={set('firstTimePin')} />
        </Field>
        <Field label="Document ID" name="documentId" error={errors.documentId} hint="The document number you gave when applying">
          <input id="documentId" autoComplete="off" value={values.documentId} onChange={set('documentId')} />
        </Field>
        <Field label="New PIN" name="newPin" error={errors.newPin}>
          <input id="newPin" type="password" inputMode="numeric" maxLength={4} autoComplete="new-password" value={values.newPin} onChange={set('newPin')} />
        </Field>
        <Field label="Confirm new PIN" name="confirmPin" error={errors.confirmPin}>
          <input id="confirmPin" type="password" inputMode="numeric" maxLength={4} autoComplete="new-password" value={values.confirmPin} onChange={set('confirmPin')} />
        </Field>
        <button type="submit" disabled={busy}>{busy ? 'Updating…' : 'Update PIN'}</button>
      </form>
    </div>
  );
}
