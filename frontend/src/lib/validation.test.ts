import { describe, expect, it } from 'vitest';
import {
  ageInYears, ApplyFormValues, emptyApplyForm, isWeakPin, PinFormValues, toPayload, validateApply, validatePin,
} from './validation';

const today = new Date('2026-12-07T00:00:00');
const valid: ApplyFormValues = {
  ...emptyApplyForm, firstName: 'John', lastName: 'Doe', dateOfBirth: '1990-05-10', email: 'john@example.com',
  phone: '+911234567890', employerName: 'Acme', annualSalary: '250000', documentNumber: 'P1234567',
};

describe('validateApply', () => {
  it('accepts a valid form', () => expect(validateApply(valid, today)).toEqual({}));

  it('requires the mandatory fields', () => {
    const errors = validateApply(emptyApplyForm, today);
    expect(Object.keys(errors).sort()).toEqual(
      ['annualSalary', 'dateOfBirth', 'documentNumber', 'email', 'employerName', 'firstName', 'lastName', 'phone']);
  });

  it('rejects digits in names and bad email/phone/document formats', () => {
    const errors = validateApply({ ...valid, firstName: 'J0hn', email: 'nope', phone: '12-34', documentNumber: 'ab' }, today);
    expect(Object.keys(errors).sort()).toEqual(['documentNumber', 'email', 'firstName', 'phone']);
  });

  it('rejects applicants under 18 and future dates', () => {
    expect(validateApply({ ...valid, dateOfBirth: '2010-01-01' }, today).dateOfBirth).toMatch(/18/);
    expect(validateApply({ ...valid, dateOfBirth: '2027-01-01' }, today).dateOfBirth).toMatch(/past/);
  });

  it('checks salary format, card count and credit score ranges', () => {
    expect(validateApply({ ...valid, annualSalary: '-5' }, today).annualSalary).toBeDefined();
    expect(validateApply({ ...valid, annualSalary: '10.123' }, today).annualSalary).toBeDefined();
    expect(validateApply({ ...valid, annualSalary: '10.5' }, today).annualSalary).toBeUndefined();
    expect(validateApply({ ...valid, existingCardsCount: '21' }, today).existingCardsCount).toBeDefined();
    expect(validateApply({ ...valid, existingCreditScore: '1001' }, today).existingCreditScore).toBeDefined();
    expect(validateApply({ ...valid, existingCardsCount: '2', existingCreditScore: '500' }, today)).toEqual({});
  });
});

describe('ageInYears', () => {
  it('handles birthdays that have not happened yet this year', () => {
    expect(ageInYears('2008-12-08', today)).toBe(17);
    expect(ageInYears('2008-12-07', today)).toBe(18);
  });
});

describe('toPayload', () => {
  it('converts numbers and omits empty optionals', () => {
    const p = toPayload({ ...valid, firstName: '  John ' });
    expect(p.firstName).toBe('John');
    expect(p.annualSalary).toBe(250000);
    expect(p.existingCardsCount).toBeUndefined();
    expect(p.existingCreditScore).toBeUndefined();
  });

  it('keeps provided optionals as numbers', () => {
    const p = toPayload({ ...valid, existingCardsCount: '2', existingCreditScore: '500' });
    expect(p.existingCardsCount).toBe(2);
    expect(p.existingCreditScore).toBe(500);
  });
});

describe('PIN validation', () => {
  const pin: PinFormValues = { cardNumber: '5300001234567893', firstTimePin: '4821', documentId: 'P1234567', newPin: '7391', confirmPin: '7391' };

  it('accepts a valid change', () => expect(validatePin(pin)).toEqual({}));
  it('accepts spaces in the card number', () => expect(validatePin({ ...pin, cardNumber: '5300 0012 3456 7893' })).toEqual({}));
  it('rejects malformed fields', () => {
    const e = validatePin({ cardNumber: '123', firstTimePin: '48a1', documentId: 'x', newPin: '73', confirmPin: '' });
    expect(Object.keys(e).sort()).toEqual(['cardNumber', 'confirmPin', 'documentId', 'firstTimePin', 'newPin']);
  });
  it('rejects mismatching confirmation', () => expect(validatePin({ ...pin, confirmPin: '7392' }).confirmPin).toMatch(/match/));
  it('rejects reusing the first-time PIN', () => expect(validatePin({ ...pin, newPin: '4821', confirmPin: '4821' }).newPin).toMatch(/different/));
  it('rejects weak PINs', () => {
    ['1111', '0000', '1234', '4321'].forEach((w) => expect(validatePin({ ...pin, newPin: w, confirmPin: w }).newPin).toMatch(/easy/));
    expect(isWeakPin('7391')).toBe(false);
  });
});
