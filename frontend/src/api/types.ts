export type EmploymentType = 'SALARIED' | 'SELF_EMPLOYED' | 'BUSINESS_OWNER';
export type DocumentType = 'PASSPORT' | 'NATIONAL_ID' | 'DRIVING_LICENSE';
export type ApplicationStatus = 'SUBMITTED' | 'APPROVED' | 'ADDITIONAL_DOCUMENTS_REQUIRED' | 'REJECTED';

export interface ApplyPayload {
  firstName: string;
  lastName: string;
  dateOfBirth: string;
  email: string;
  phone: string;
  employmentType: EmploymentType;
  employerName: string;
  annualSalary: number;
  existingCardsCount?: number;
  existingCreditScore?: number;
  documentType: DocumentType;
  documentNumber: string;
}

export interface ApplicationSummary {
  applicationId: string;
  firstName: string;
  lastName: string;
  createdAt: string;
  status: ApplicationStatus;
  sagaState: string;
  editable: boolean;
}

export interface ApplicationEditData extends ApplyPayload {
  applicationId: string;
  status: ApplicationStatus;
  underwritingLocked: boolean;
}

export interface ApplicationResponse {
  applicationId: string;
  status: ApplicationStatus;
  creditScore: number | null;
  cardType: string | null;
  creditLimit: number | null;
  cardNumberMasked: string | null;
  remarks: string | null;
}

export interface CardResponse {
  applicationId: string;
  cardNumberMasked: string;
  cardType: string;
  creditLimit: number;
  status: string;
  pinChanged: boolean;
  activated: boolean;
  activatedAt: string | null;
  currentBalance: number;
  availableCredit: number;
}

export type TransactionRegion = 'DOMESTIC' | 'INTERNATIONAL';
export type TransactionChannel = 'POS' | 'TAP' | 'ONLINE' | 'ATM';

export interface TransactionControl {
  region: TransactionRegion;
  channel: TransactionChannel;
  enabled: boolean;
  perTransactionLimit: number;
}

export interface CardBalance {
  applicationId: string;
  cardNumberMasked: string;
  cardType: string;
  creditLimit: number;
  currentBalance: number;
  availableCredit: number;
  activated: boolean;
  activatedAt: string | null;
}

export interface CardTransaction {
  id: number;
  region: TransactionRegion;
  channel: TransactionChannel;
  amount: number;
  merchantName: string;
  transactionAt: string;
}

export interface CardPayment {
  id: number;
  amount: number;
  paymentAt: string;
  reference: string;
}

export interface ServiceRequest {
  id: number;
  applicationId: string;
  cardNumberMasked: string;
  type: 'LOST_CARD' | 'CREDIT_LIMIT_INCREASE';
  status: 'OPEN' | 'APPROVED' | 'REJECTED' | 'COMPLETED';
  replacementRequested: boolean;
  requestedLimit: number | null;
  annualSalary: number | null;
  message: string | null;
  createdAt: string;
  reviewedAt: string | null;
}

export interface SupportCallback {
  id: number;
  customerId: string;
  phone: string;
  preferredTime: string;
  topic: string;
  status: string;
  createdAt: string;
}

export interface FraudReport {
  id: number;
  transactionId: number;
  merchantName: string;
  reason: string;
  status: 'OPEN' | 'REVIEWED';
  reportedAt: string;
  resolution: string | null;
}

export interface AuthorizeTransactionPayload {
  region: TransactionRegion;
  channel: TransactionChannel;
  amount: number;
  merchantName: string;
}

export interface ChangePinPayload {
  cardNumber: string;
  firstTimePin: string;
  documentId: string;
  newPin: string;
  confirmPin: string;
}

export interface ChangePinResponse {
  cardNumberMasked: string;
  auditEvent: string;
  message: string;
  applicationId: string;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}
