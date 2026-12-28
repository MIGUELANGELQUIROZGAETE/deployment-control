import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  provideRouter,
} from '@angular/router';
import { Auth } from './auth';
import { authGuard } from './auth-guard';

describe('authGuard', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  afterEach(() => localStorage.clear());

  const runGuard = () =>
    TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    );

  it('redirige a /login cuando no hay sesión', () => {
    expect(runGuard()).toEqual(TestBed.inject(Router).createUrlTree(['/login']));
  });

  it('deja pasar cuando hay sesión', () => {
    TestBed.inject(Auth).login('token-123', 'ana', 'ROLE_USER');

    expect(runGuard()).toBe(true);
  });
});
