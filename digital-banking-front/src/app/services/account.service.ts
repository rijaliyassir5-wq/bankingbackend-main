import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Account, Operation } from '../models/account.model';
import { environment } from '../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class AccountService {
  private readonly url = environment.backendHost + '/accounts';

  constructor(private http: HttpClient) { }

  getAccounts(): Observable<Account[]> {
    return this.http.get<Account[]>(this.url);
  }

  getAccount(id: string): Observable<Account> {
    return this.http.get<Account>(`${this.url}/${encodeURIComponent(id)}`);
  }

  getOperations(id: string): Observable<Operation[]> {
    return this.http.get<Operation[]>(`${this.url}/${encodeURIComponent(id)}/operations`);
  }

  openCurrent(customerId: number, initialBalance: number, overDraft: number): Observable<Account> {
    return this.http.post<Account>(this.url + '/current', null, { params: { initialBalance, customerId, overDraft } });
  }

  openSaving(customerId: number, initialBalance: number, interestRate: number): Observable<Account> {
    return this.http.post<Account>(this.url + '/saving', null, { params: { initialBalance, customerId, interestRate } });
  }

  record(kind: 'debit' | 'credit', accountId: string, amount: number, description: string): Observable<void> {
    return this.http.post<void>(`${this.url}/${kind}`, { accountId, amount, description });
  }

  transfer(accountSource: string, accountDestination: string, amount: number, description: string): Observable<void> {
    return this.http.post<void>(this.url + '/transfer', { accountSource, accountDestination, amount, description });
  }
}
