import { ChangeEvent, FormEvent, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { ErrorBanner } from '../components/ErrorBanner';
import { Field } from '../components/Field';
import { addRecent } from '../lib/recent';
import { ApplyFormValues, emptyApplyForm, toPayload, validateApply } from '../lib/validation';

export function ApplyPage() {
  const { session, isAdmin } = useAuth();
  const navigate = useNavigate();
  const [values, setValues] = useState<ApplyFormValues>(emptyApplyForm);
  const [errors, setErrors] = useState<ReturnType<typeof validateApply>>({});
  const [submitError, setSubmitError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const [customerId, setCustomerId] = useState('');
  const [customerError, setCustomerError] = useState('');

  const set = (name: keyof ApplyFormValues) => (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setValues((v) => ({ ...v, [name]: e.target.value }));

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    const found = validateApply(values);
    setErrors(found);
    setSubmitError(null);
    setCustomerError(isAdmin && !customerId ? 'Select the customer account for this application.' : '');
    if (Object.keys(found).length > 0 || (isAdmin && !customerId)) return;

    setBusy(true);
    try {
      const created = await api.apply(toPayload(values), isAdmin ? customerId : undefined);
      if (session) {
        addRecent(session.username, {
          id: created.applicationId,
          name: `${values.firstName.trim()} ${values.lastName.trim()}`,
          createdAt: new Date().toISOString(),
        });
      }
      navigate(`/applications/${created.applicationId}`);
    } catch (err) {
      setSubmitError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="card">
      <h1>{isAdmin ? 'Create a customer application' : 'Apply for a Z Bank credit card'}</h1>
      {isAdmin && <p className="hint">Select the customer account that should own this application.</p>}
      <ErrorBanner error={submitError} />
      <form onSubmit={onSubmit} noValidate>
        {isAdmin && <fieldset><legend>Customer account</legend><div className="grid">
          <Field label="Customer username" name="customerId" error={customerError} hint="The application will appear in this customer's account.">
            <select id="customerId" required value={customerId} onChange={(e) => { setCustomerId(e.target.value); setCustomerError(''); }}>
              <option value="">Select a customer</option>
              <option value="customer1">customer1</option>
              <option value="customer2">customer2</option>
            </select>
          </Field>
        </div></fieldset>}
        <fieldset>
          <legend>Basic information</legend>
          <div className="grid">
            <Field label="First name" name="firstName" error={errors.firstName}>
              <input id="firstName" value={values.firstName} onChange={set('firstName')} />
            </Field>
            <Field label="Last name" name="lastName" error={errors.lastName}>
              <input id="lastName" value={values.lastName} onChange={set('lastName')} />
            </Field>
            <Field label="Date of birth" name="dateOfBirth" error={errors.dateOfBirth}>
              <input id="dateOfBirth" type="date" value={values.dateOfBirth} onChange={set('dateOfBirth')} />
            </Field>
            <Field label="Email" name="email" error={errors.email}>
              <input id="email" type="email" value={values.email} onChange={set('email')} />
            </Field>
            <Field label="Phone" name="phone" error={errors.phone} hint="e.g. +911234567890">
              <input id="phone" value={values.phone} onChange={set('phone')} />
            </Field>
          </div>
        </fieldset>

        <fieldset>
          <legend>Employment information</legend>
          <div className="grid">
            <Field label="Employment type" name="employmentType">
              <select id="employmentType" value={values.employmentType} onChange={set('employmentType')}>
                <option value="SALARIED">Salaried</option>
                <option value="SELF_EMPLOYED">Self employed</option>
                <option value="BUSINESS_OWNER">Business owner</option>
              </select>
            </Field>
            <Field label="Employer name" name="employerName" error={errors.employerName}>
              <input id="employerName" value={values.employerName} onChange={set('employerName')} />
            </Field>
            <Field label="Annual salary ($)" name="annualSalary" error={errors.annualSalary}>
              <input id="annualSalary" inputMode="decimal" value={values.annualSalary} onChange={set('annualSalary')} />
            </Field>
            <Field label="Credit cards you already hold" name="existingCardsCount" error={errors.existingCardsCount} hint="Optional, 0 if empty">
              <input id="existingCardsCount" inputMode="numeric" value={values.existingCardsCount} onChange={set('existingCardsCount')} />
            </Field>
            <Field label="Existing credit score" name="existingCreditScore" error={errors.existingCreditScore} hint="Optional. If given, it is used as is">
              <input id="existingCreditScore" inputMode="numeric" value={values.existingCreditScore} onChange={set('existingCreditScore')} />
            </Field>
          </div>
        </fieldset>

        <fieldset>
          <legend>Identity document</legend>
          <div className="grid">
            <Field label="Document type" name="documentType">
              <select id="documentType" value={values.documentType} onChange={set('documentType')}>
                <option value="PASSPORT">Passport</option>
                <option value="NATIONAL_ID">National ID</option>
                <option value="DRIVING_LICENSE">Driving license</option>
              </select>
            </Field>
            <Field label="Document number" name="documentNumber" error={errors.documentNumber} hint="You will need this again to change your PIN">
              <input id="documentNumber" value={values.documentNumber} onChange={set('documentNumber')} />
            </Field>
          </div>
        </fieldset>

        <button type="submit" disabled={busy}>{busy ? 'Submitting…' : 'Submit application'}</button>
      </form>
    </div>
  );
}
