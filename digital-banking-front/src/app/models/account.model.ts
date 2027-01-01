import { Customer } from './customer.model';

export interface Account {
  id: string;
  type: 'CurrentAccount' | 'SavingAccount';
  balance: number;
  overDraft: number;
  interestRate: number;
  createdAt: string;
  customer: Customer;
}

export interface Operation {
  id: number;
  operationDate: string;
  amount: number;
  type: 'DEBIT' | 'CREDIT';
  description: string | null;
}

export function accountTypeLabel(account: Account): string {
  return account.type === 'SavingAccount' ? 'Épargne' : 'Courant';
}
