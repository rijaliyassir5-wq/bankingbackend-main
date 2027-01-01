import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { appConfig } from './app.config';
import { AppComponent } from './app.component';
import { AuthService } from './services/auth.service';

export const API = 'http://localhost:8085';

function token(scope: string): string {
  const part = (value: object) => btoa(JSON.stringify(value)).replace(/=+$/, '');
  return `${part({ alg: 'HS512' })}.${part({ sub: 'someone', scope })}.signature`;
}

/** The whole app with a fake server; used by the specs only. */
export function startApp(): HttpTestingController {
  localStorage.clear();
  TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
  return TestBed.inject(HttpTestingController);
}

export async function open(url: string, scope?: string) {
  if (scope) {
    TestBed.inject(AuthService).loadProfile({ 'access-token': token(scope) });
  }
  const fixture = TestBed.createComponent(AppComponent);
  await TestBed.inject(Router).navigateByUrl(url);
  fixture.detectChanges();
  return {
    page: fixture.nativeElement as HTMLElement,
    async settle() {
      await fixture.whenStable();
      fixture.detectChanges();
    }
  };
}

export function fill(page: HTMLElement, selector: string, value: string) {
  const field = page.querySelector<HTMLInputElement | HTMLSelectElement>(selector)!;
  field.value = value;
  field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input'));
}
