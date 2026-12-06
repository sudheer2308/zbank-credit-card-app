import { FormEvent, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { ErrorBanner } from '../components/ErrorBanner';
import { Field } from '../components/Field';
import { ApplyFormValues, emptyApplyForm, toPayload, validateApply } from '../lib/validation';

export function EditApplicationPage() {
  const { id = '' } = useParams();
  const { isAdmin } = useAuth();
  const navigate = useNavigate();
  const [values, setValues] = useState<ApplyFormValues>(emptyApplyForm);
  const [errors, setErrors] = useState<ReturnType<typeof validateApply>>({});
  const [loadError, setLoadError] = useState<unknown>(null);
  const [saveError, setSaveError] = useState<unknown>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [underwritingLocked, setUnderwritingLocked] = useState(false);

  useEffect(() => {
    let active = true;
    api.getEditableApplication(id).then((app) => {
      if (!active) return;
      if (app.status !== 'SUBMITTED') {
        setLoadError(new Error('Only applications awaiting review can be edited.'));
        return;
      }
      setUnderwritingLocked(app.underwritingLocked);
      setValues({
        firstName: app.firstName, lastName: app.lastName, dateOfBirth: app.dateOfBirth,
        email: app.email, phone: app.phone, employmentType: app.employmentType,
        employerName: app.employerName, annualSalary: String(app.annualSalary),
        existingCardsCount: app.existingCardsCount == null ? '' : String(app.existingCardsCount),
        existingCreditScore: app.existingCreditScore == null ? '' : String(app.existingCreditScore),
        documentType: app.documentType, documentNumber: app.documentNumber,
      });
    }).catch((error) => { if (active) setLoadError(error); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [id]);

  const set = (name: keyof ApplyFormValues) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setValues((current) => ({ ...current, [name]: e.target.value }));

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validateApply(values);
    setErrors(found);
    setSaveError(null);
    if (Object.keys(found).length) return;
    setSaving(true);
    try {
      await api.updateApplication(id, toPayload(values));
      navigate('/');
    } catch (error) {
      setSaveError(error);
    } finally {
      setSaving(false);
    }
  }

  if (!isAdmin) return <div className="panel"><h1>Administrator access required</h1><p>Only administrators can edit applications.</p><Link to="/">Return to dashboard</Link></div>;

  return (
    <div className="panel edit-panel">
      <div className="edit-heading"><div><span className="eyebrow">ADMIN CONSOLE · {id}</span><h1>Edit application</h1><p className="hint">{underwritingLocked ? 'Credit review has started. Name, email and phone can be corrected; credit decision fields are locked.' : 'You can update application details before credit review starts.'}</p></div><Link className="button secondary" to="/">Cancel</Link></div>
      <ErrorBanner error={loadError} />
      {loading ? <p className="hint">Loading application details…</p> : loadError ? null : (
        <form onSubmit={submit} noValidate>
          <ErrorBanner error={saveError} />
          <fieldset><legend>Applicant details</legend><div className="grid">
            <Field label="First name" name="firstName" error={errors.firstName}><input id="firstName" value={values.firstName} onChange={set('firstName')} /></Field>
            <Field label="Last name" name="lastName" error={errors.lastName}><input id="lastName" value={values.lastName} onChange={set('lastName')} /></Field>
            <Field label="Date of birth" name="dateOfBirth" error={errors.dateOfBirth}><input id="dateOfBirth" type="date" disabled={underwritingLocked} value={values.dateOfBirth} onChange={set('dateOfBirth')} /></Field>
            <Field label="Email" name="email" error={errors.email}><input id="email" type="email" value={values.email} onChange={set('email')} /></Field>
            <Field label="Phone" name="phone" error={errors.phone}><input id="phone" value={values.phone} onChange={set('phone')} /></Field>
          </div></fieldset>
          <fieldset><legend>Employment and credit details</legend><div className="grid">
            <Field label="Employment type" name="employmentType"><select id="employmentType" disabled={underwritingLocked} value={values.employmentType} onChange={set('employmentType')}><option value="SALARIED">Salaried</option><option value="SELF_EMPLOYED">Self employed</option><option value="BUSINESS_OWNER">Business owner</option></select></Field>
            <Field label="Employer name" name="employerName" error={errors.employerName}><input id="employerName" disabled={underwritingLocked} value={values.employerName} onChange={set('employerName')} /></Field>
            <Field label="Annual salary" name="annualSalary" error={errors.annualSalary}><input id="annualSalary" disabled={underwritingLocked} inputMode="decimal" value={values.annualSalary} onChange={set('annualSalary')} /></Field>
            <Field label="Existing cards" name="existingCardsCount" error={errors.existingCardsCount}><input id="existingCardsCount" disabled={underwritingLocked} inputMode="numeric" value={values.existingCardsCount} onChange={set('existingCardsCount')} /></Field>
            <Field label="Existing credit score" name="existingCreditScore" error={errors.existingCreditScore}><input id="existingCreditScore" disabled={underwritingLocked} inputMode="numeric" value={values.existingCreditScore} onChange={set('existingCreditScore')} /></Field>
          </div></fieldset>
          <fieldset><legend>Identity document</legend><div className="grid">
            <Field label="Document type" name="documentType"><select id="documentType" disabled={underwritingLocked} value={values.documentType} onChange={set('documentType')}><option value="PASSPORT">Passport</option><option value="NATIONAL_ID">National ID</option><option value="DRIVING_LICENSE">Driving license</option></select></Field>
            <Field label="Document number" name="documentNumber" error={errors.documentNumber}><input id="documentNumber" disabled={underwritingLocked} value={values.documentNumber} onChange={set('documentNumber')} /></Field>
          </div></fieldset>
          <div className="form-actions"><Link className="button secondary" to="/">Cancel</Link><button type="submit" disabled={saving}>{saving ? 'Saving…' : 'Save changes'}</button></div>
        </form>
      )}
    </div>
  );
}
