import { TestBed } from '@angular/core/testing';
import { Auth } from './auth';

describe('Auth', () => {
  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  it('recupera la sesión guardada', () => {
    localStorage.setItem('token', 'token-123');
    localStorage.setItem('username', 'ana');
    localStorage.setItem('role', 'ROLE_USER');

    const auth = TestBed.inject(Auth);

    expect(auth.user()).toEqual({ token: 'token-123', username: 'ana', role: 'ROLE_USER' });
    expect(auth.isAuthenticated()).toBe(true);
  });

  it('no abre sesión si falta el usuario guardado', () => {
    localStorage.setItem('token', 'token-123');

    expect(TestBed.inject(Auth).isAuthenticated()).toBe(false);
  });

  it('logout borra la sesión y lo guardado', () => {
    const auth = TestBed.inject(Auth);
    auth.login('token-123', 'ana', 'ROLE_USER');

    auth.logout();

    expect(auth.isAuthenticated()).toBe(false);
    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('username')).toBeNull();
    expect(localStorage.getItem('role')).toBeNull();
  });
});
