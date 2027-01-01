import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { API, fill, open, startApp } from '../testing';

const amina = { id: 1, name: 'Amina', email: 'amina@example.com' };
const karim = { id: 2, name: 'Karim', email: 'karim@example.com' };
const current = { id: 'cur-1', type: 'CurrentAccount', balance: 1500.5, overDraft: 200, interestRate: 0, createdAt: '2026-01-05T10:00:00Z', customer: amina };
const saving = { id: 'sav-2', type: 'SavingAccount', balance: 900, overDraft: 0, interestRate: 2.5, createdAt: '2026-01-06T10:00:00Z', customer: karim };
const operations = [
  { id: 1, operationDate: '2026-01-07T10:00:00Z', amount: 100, type: 'CREDIT', description: 'Salaire' },
  { id: 2, operationDate: '2026-01-08T10:00:00Z', amount: 30, type: 'DEBIT', description: 'Courses' }
];
const text = (page: HTMLElement) => page.textContent!.replace(/\s/g, ' ');

describe('Accounts', () => {
  let http: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    http = startApp();
    router = TestBed.inject(Router);
  });
  afterEach(() => localStorage.clear());

  const list = () => http.expectOne(API + '/accounts').flush([current, saving]);
  const details = (balance = current.balance) => {
    http.expectOne(API + '/accounts/cur-1').flush({ ...current, balance });
    http.expectOne(API + '/accounts/cur-1/operations').flush(operations);
  };
  const submit = (page: HTMLElement) => page.querySelector('form')!.dispatchEvent(new Event('submit'));

  it('lists every account with its owner, type and balance', async () => {
    const { page, settle } = await open('/admin/accounts', 'USER');
    list();
    await settle();
    expect(page.querySelectorAll('tbody tr').length).toBe(2);
    expect(text(page)).toContain('Amina');
    expect(text(page)).toContain('Épargne');
    expect(text(page)).toContain('1 500,50');
    expect(text(page)).not.toContain('Ouvrir un compte');
  });

  it('can show the accounts of one customer', async () => {
    const { page, settle } = await open('/admin/accounts?customer=2', 'USER');
    list();
    await settle();
    expect(page.querySelectorAll('tbody tr').length).toBe(1);
    expect(text(page)).toContain('Karim');
  });

  it('says so when the accounts cannot be loaded', async () => {
    const { page, settle } = await open('/admin/accounts', 'USER');
    http.expectOne(API + '/accounts').flush({ detail: 'Panne' }, { status: 500, statusText: 'Error' });
    await settle();
    expect(text(page)).toContain('Panne');
    expect(text(page)).not.toContain('Chargement');
  });

  it('shows an account and its history, newest first, without the form for plain users', async () => {
    const { page, settle } = await open('/admin/accounts/cur-1', 'USER');
    details();
    await settle();
    const rows = Array.from(page.querySelectorAll('tbody tr')).map(r => r.textContent!);
    expect(rows[0]).toContain('Courses');
    expect(rows[1]).toContain('Salaire');
    expect(text(page)).toContain('1 500,50');
    expect(page.querySelector('form')).toBeNull();
  });

  it('says so when the account does not exist', async () => {
    const { page, settle } = await open('/admin/accounts/cur-1', 'USER');
    const gone = { status: 404, statusText: 'Not Found' };
    const requests = http.match(() => true);
    requests.filter(r => !r.cancelled).forEach(r => r.cancelled || r.flush({ detail: 'Compte introuvable' }, gone));
    await settle();
    expect(text(page)).toContain('Compte introuvable');
  });

  it('records a deposit once, then refreshes the balance', async () => {
    const { page, settle } = await open('/admin/accounts/cur-1', 'USER ADMIN');
    details();
    list();
    await settle();
    fill(page, '#kind', 'credit');
    fill(page, '#amount', '50.25');
    fill(page, '#description', 'Prime');
    submit(page);
    submit(page);
    const request = http.expectOne(API + '/accounts/credit');
    expect(request.request.body).toEqual({ accountId: 'cur-1', amount: 50.25, description: 'Prime' });
    request.flush(null);
    details(1550.75);
    http.match(API + '/accounts').forEach(r => r.flush([current, saving]));
    await settle();
    expect(text(page)).toContain('1 550,75');
    expect(page.querySelector<HTMLInputElement>('#amount')!.value).toBe('');
  });

  it('transfers to another account, and never offers the same one', async () => {
    const { page, settle } = await open('/admin/accounts/cur-1', 'USER ADMIN');
    details();
    list();
    await settle();
    fill(page, '#kind', 'transfer');
    await settle();
    const values = Array.from(page.querySelectorAll<HTMLOptionElement>('#destination option')).map(o => o.value);
    expect(values).toContain('sav-2');
    expect(values).not.toContain('cur-1');
    fill(page, '#amount', '10');
    await settle();
    expect(page.querySelector<HTMLButtonElement>('form button')!.disabled).toBeTrue();
    fill(page, '#destination', 'sav-2');
    submit(page);
    expect(http.expectOne(API + '/accounts/transfer').request.body)
      .toEqual({ accountSource: 'cur-1', accountDestination: 'sav-2', amount: 10, description: '' });
  });

  it('explains a refused withdrawal and keeps what was typed', async () => {
    const { page, settle } = await open('/admin/accounts/cur-1', 'USER ADMIN');
    details();
    list();
    await settle();
    fill(page, '#kind', 'debit');
    fill(page, '#amount', '99999');
    submit(page);
    http.expectOne(API + '/accounts/debit').flush({ detail: 'Solde insuffisant' }, { status: 400, statusText: 'Bad Request' });
    await settle();
    expect(text(page)).toContain('Solde insuffisant');
    expect(page.querySelector<HTMLInputElement>('#amount')!.value).toBe('99999');
    expect(page.querySelector<HTMLButtonElement>('form button')!.disabled).toBeFalse();
  });

  it('does not accept zero, negative or sub-cent amounts', async () => {
    const { page, settle } = await open('/admin/accounts/cur-1', 'USER ADMIN');
    details();
    list();
    await settle();
    for (const amount of ['0', '-5', '1.005', '']) {
      fill(page, '#amount', amount);
      submit(page);
      http.expectNone(r => r.method === 'POST');
    }
    expect().nothing();
  });

  it('opens a savings account and goes to it', async () => {
    const { page, settle } = await open('/admin/new-account?customer=2', 'USER ADMIN');
    http.expectOne(API + '/customers').flush([amina, karim]);
    await settle();
    fill(page, '#type', 'saving');
    await settle();
    fill(page, '#balance', '300');
    fill(page, '#rate', '3.5');
    submit(page);
    const request = http.expectOne(r => r.url === API + '/accounts/saving');
    expect(request.request.params.toString()).toBe('initialBalance=300&customerId=2&interestRate=3.5');
    request.flush({ id: 'new-9' });
    await settle();
    expect(router.url).toBe('/admin/accounts/new-9');
  });

  it('keeps plain users away from the new account page', async () => {
    await open('/admin/new-account', 'USER');
    expect(router.url).toBe('/admin/notAuthorized');
  });
});
