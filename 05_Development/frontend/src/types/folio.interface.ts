export type TransactionType =
  | 'ROOM'
  | 'FNB'
  | 'TOUR'
  | 'SERVICE_CHARGE'
  | 'VAT'
  | 'PAYMENT'
  | 'REFUND'
  | 'ADJUSTMENT';

export type TransactionDirection = 'DEBIT' | 'CREDIT';

export type SourceRefType = 'ROOM_NIGHT' | 'FOOD_ORDER' | 'TOUR_BOOKING' | 'PAYMENT' | 'MANUAL';

export interface FolioTransaction {
  id: string;
  soKhachId: string;
  transactionType: TransactionType;
  direction: TransactionDirection;
  amount: number;
  signedAmount: number;
  description: string;
  sourceRefType: SourceRefType;
  sourceRefId?: string;
  businessDate: string;
  postedAt: string;
  postedBy?: string;
}

export interface FolioItem {
  id: string;
  folioNumber: string;
  datPhongId: string;
  bookingCode: string;
  contactName: string;
  contactPhone: string;
  contactEmail?: string;
  roomNumber?: string;
  hangPhongName?: string;
  hangPhongCode?: string;
  status: 'OPEN' | 'CLOSED';
  openedAt: string;
  closedAt?: string;
  totalDebit: number;
  totalCredit: number;
  balance: number;
  transactions: FolioTransaction[];
}

export interface FolioPostChargePayload {
  transactionType: TransactionType;
  direction: TransactionDirection;
  amount: number;
  description: string;
}
