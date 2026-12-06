import type { ApplyPayload, DocumentType, EmploymentType } from '../api/types';

/** Mirrors the backend rules so users get instant feedback; the server still validates everything. */
export interface ApplyFormValues {
  firstName: string;
  lastName: string;
  dateOfBirth: string;
  email: string;
  phone: string;
  employmentType: EmploymentType;
  employerName: string;
  annualSalary: string;
  existingCardsCount: string;
  existingCreditScore: string;
  documentType: DocumentType;
  documentNumber: string;
}

export type Errors<T> = Partial<Record<keyof T, string>>;

export const emptyApplyForm: ApplyFormValues = {
  firstName: '', lastName: '', dateOfBirth: '', email: '', phone: '',
  employmentType: 'SALARIED', employerName: '', annualSalary: '',
  existingCardsCount: '', existingCreditScore: '',
  documentType: 'PASSPORT', documentNumber: '',
};

const NAME = /^[A-Za-z .'-]+$/;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE = /^\+?[0-9]{10,15}$/;
const DOCUMENT = /^[A-Za-z0-9]{6,20}$/;

export function ageInYears(isoDate: string, today: Date = new Date()): number {
  const dob = new Date(isoDate + 'T00:00:00');
  let age = today.getFullYear() - dob.getFullYear();
  const beforeBirthday =
    today.getMonth() < dob.getMonth() || (today.getMonth() === dob.getMonth() && today.getDate() < dob.getDate());
  if (beforeBirthday) age -= 1;
  return age;
}

export function validateApply(v: ApplyFormValues, today: Date = new Date()): Errors<ApplyFormValues> {
  const e: Errors<ApplyFormValues> = {};

  (['firstName', 'lastName'] as const).forEach((k) => {
    const value = v[k].trim();
    if (!value) e[k] = 'Required';
    else if (value.length > 50) e[k] = 'Maximum 50 characters';
    else if (!NAME.test(value)) e[k] = 'Letters only';
  });

  if (!v.dateOfBirth) e.dateOfBirth = 'Required';
  else if (new Date(v.dateOfBirth + 'T00:00:00') >= today) e.dateOfBirth = 'Must be in the past';
  else if (ageInYears(v.dateOfBirth, today) < 18) e.dateOfBirth = 'You must be at least 18 years old';

  if (!v.email.trim()) e.email = 'Required';
  else if (!EMAIL.test(v.email.trim())) e.email = 'Enter a valid email address';

  if (!v.phone.trim()) e.phone = 'Required';
  else if (!PHONE.test(v.phone.trim())) e.phone = '10–15 digits, optional leading +';

  if (!v.employerName.trim()) e.employerName = 'Required';
  else if (v.employerName.trim().length > 100) e.employerName = 'Maximum 100 characters';

  if (v.annualSalary.trim() === '') e.annualSalary = 'Required';
  else if (!/^\d{1,12}(\.\d{1,2})?$/.test(v.annualSalary.trim())) e.annualSalary = 'A positive amount with at most 2 decimals';

  if (v.existingCardsCount.trim() !== '') {
    if (!/^\d+$/.test(v.existingCardsCount.trim()) || Number(v.existingCardsCount) > 20) e.existingCardsCount = 'A whole number from 0 to 20';
  }
  if (v.existingCreditScore.trim() !== '') {
    if (!/^\d+$/.test(v.existingCreditScore.trim()) || Number(v.existingCreditScore) > 1000) e.existingCreditScore = 'A whole number from 0 to 1000';
  }

  if (!v.documentNumber.trim()) e.documentNumber = 'Required';
  else if (!DOCUMENT.test(v.documentNumber.trim())) e.documentNumber = '6–20 letters or digits';

  return e;
}

export function toPayload(v: ApplyFormValues): ApplyPayload {
  const optionalInt = (s: string) => (s.trim() === '' ? undefined : Number(s));
  return {
    firstName: v.firstName.trim(),
    lastName: v.lastName.trim(),
    dateOfBirth: v.dateOfBirth,
    email: v.email.trim(),
    phone: v.phone.trim(),
    employmentType: v.employmentType,
    employerName: v.employerName.trim(),
    annualSalary: Number(v.annualSalary),
    existingCardsCount: optionalInt(v.existingCardsCount),
    existingCreditScore: optionalInt(v.existingCreditScore),
    documentType: v.documentType,
    documentNumber: v.documentNumber.trim(),
  };
}

export interface PinFormValues {
  cardNumber: string;
  firstTimePin: string;
  documentId: string;
  newPin: string;
  confirmPin: string;
}

export const emptyPinForm: PinFormValues = { cardNumber: '', firstTimePin: '', documentId: '', newPin: '', confirmPin: '' };

export function isWeakPin(pin: string): boolean {
  if (!/^\d+$/.test(pin) || pin.length < 2) return false;
  const digits = [...pin].map(Number);
  const same = digits.every((d) => d === digits[0]);
  const ascending = digits.every((d, i) => i === 0 || d - digits[i - 1] === 1);
  const descending = digits.every((d, i) => i === 0 || d - digits[i - 1] === -1);
  return same || ascending || descending;
}

export function validatePin(v: PinFormValues): Errors<PinFormValues> {
  const e: Errors<PinFormValues> = {};
  const card = v.cardNumber.replace(/\s/g, '');
  if (!/^\d{16}$/.test(card)) e.cardNumber = 'Enter the 16-digit card number';
  if (!/^\d{4}$/.test(v.firstTimePin)) e.firstTimePin = 'Enter the 4-digit first-time PIN';
  if (!DOCUMENT.test(v.documentId.trim())) e.documentId = 'The document number used in your application (6–20 letters or digits)';
  if (!/^\d{4}$/.test(v.newPin)) e.newPin = 'Choose a 4-digit PIN';
  else if (v.newPin === v.firstTimePin) e.newPin = 'Must be different from the first-time PIN';
  else if (isWeakPin(v.newPin)) e.newPin = 'Too easy to guess (e.g. 1111, 1234)';
  if (!/^\d{4}$/.test(v.confirmPin)) e.confirmPin = 'Re-enter the new PIN';
  else if (v.confirmPin !== v.newPin) e.confirmPin = 'PINs do not match';
  return e;
}
