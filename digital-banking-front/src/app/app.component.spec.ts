import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { appConfig } from './app.config';
import { AppComponent } from './app.component';
import { AuthService } from './services/auth.service';

const API = 'http://localhost:8085';

function token(scope: string): string {
  const part = (value: object) => btoa(JSON.stringify(value)).replace(/=+$/, '');
  return `${part({ alg: 'HS512' })}.${part({ sub: 'someone', scope })}.signature`;
}

describe('Digital Banking', () => {
  let http: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });

  afterEach(() => localStorage.clear());

  async function open(url: string, scope?: string) {
    if (scope) {
      TestBed.inject(AuthService).loadProfile({ 'access-token': token(scope) });
    }
    const fixture = TestBed.createComponent(AppComponent);
    await router.navigateByUrl(url);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    return {
      page,
      async settle() {
        await fixture.whenStable();
        fixture.detectChanges();
      }
    };
  }

  const search = (keyword = '') =>
    http.expectOne(r => r.url.startsWith(API + '/customers/search') &&
      new URL(r.urlWithParams).searchParams.get('keyword') === keyword);

  it('sends visitors who are not logged in to the login page', async () => {
    const { page } = await open('/admin/customers');
    expect(router.url).toBe('/login');
    expect(page.querySelector('nav')).toBeNull();
  });

  it('lists the customers', async () => {
    const { page, settle } = await open('/admin/customers', 'USER');
    search().flush([{ id: 1, name: 'Amina', email: 'amina@example.com' }]);
    await settle();
    expect(page.textContent).toContain('amina@example.com');
    expect(page.querySelector('.btn-danger')).toBeNull();
  });

  it('says so when the customers cannot be loaded', async () => {
    const { page, settle } = await open('/admin/customers', 'USER');
    search().flush({ detail: 'Base de données indisponible' }, { status: 500, statusText: 'Error' });
    await settle();
    expect(page.textContent).toContain('Base de données indisponible');
    expect(page.textContent).not.toContain('Chargement');
  });

  it('searches for text that contains special characters', async () => {
    const { page, settle } = await open('/admin/customers', 'USER');
    search().flush([]);
    await settle();
    const input = page.querySelector<HTMLInputElement>('input')!;
    input.value = 'A&B #1';
    input.dispatchEvent(new Event('input'));
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    await settle();
    search('A&B #1').flush([]);
    expect().nothing();
  });

  it('explains why a customer cannot be deleted', async () => {
    spyOn(window, 'confirm').and.returnValue(true);
    const { page, settle } = await open('/admin/customers', 'USER ADMIN');
    search().flush([{ id: 7, name: 'Amina', email: 'amina@example.com' }]);
    await settle();
    page.querySelector<HTMLButtonElement>('.btn-danger')!.click();
    http.expectOne(API + '/customers/7').flush({ detail: 'Ce client a des comptes' }, { status: 409, statusText: 'Conflict' });
    await settle();
    expect(page.textContent).toContain('Ce client a des comptes');
    expect(page.textContent).toContain('amina@example.com');
  });

  async function fillNewCustomer(page: HTMLElement) {
    const [name, email] = Array.from(page.querySelectorAll<HTMLInputElement>('input'));
    name.value = 'Karim';
    email.value = 'karim@example.com';
    [name, email].forEach(i => i.dispatchEvent(new Event('input')));
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('returns to the list after adding a customer', async () => {
    spyOn(window, 'alert');
    const { page, settle } = await open('/admin/new-customer', 'USER ADMIN');
    await fillNewCustomer(page);
    http.expectOne(API + '/customers').flush({ id: 2, name: 'Karim', email: 'karim@example.com' });
    await settle();
    expect(router.url).toBe('/admin/customers');
  });

  it('shows why a customer could not be added', async () => {
    const { page, settle } = await open('/admin/new-customer', 'USER ADMIN');
    await fillNewCustomer(page);
    http.expectOne(API + '/customers').flush({ detail: 'Email refusé' }, { status: 400, statusText: 'Bad Request' });
    await settle();
    expect(page.textContent).toContain('Email refusé');
  });

  it('keeps plain users away from the new customer page', async () => {
    await open('/admin/new-customer', 'USER');
    expect(router.url).toBe('/admin/notAuthorized');
  });

  it('logs out when the session has expired', async () => {
    const { settle } = await open('/admin/customers', 'USER');
    search().flush(null, { status: 401, statusText: 'Unauthorized' });
    await settle();
    expect(router.url).toBe('/login');
    expect(localStorage.getItem('jwt-token')).toBeNull();
  });

  it('ignores a damaged saved session', async () => {
    localStorage.setItem('jwt-token', 'damaged');
    const fixture = TestBed.createComponent(AppComponent);
    expect(() => fixture.detectChanges()).not.toThrow();
    expect(TestBed.inject(AuthService).isAuthenticated).toBeFalse();
  });
});
