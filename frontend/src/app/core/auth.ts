import { Injectable, computed, signal } from '@angular/core';

export interface User {
  token: string;
  username: string;
  role: string;
}

@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly _user = signal<User | null>(this.load());

  readonly user = this._user.asReadonly();
  readonly isAuthenticated = computed(() => !!this._user()?.token);

  login(token: string, username: string, role: string): void {
    localStorage.setItem('token', token);
    localStorage.setItem('username', username);
    localStorage.setItem('role', role);
    this._user.set({ token, username, role });
  }

  logout(): void {
    localStorage.removeItem('token');
    localStorage.removeItem('username');
    localStorage.removeItem('role');
    this._user.set(null);
  }

  private load(): User | null {
    const token = localStorage.getItem('token');
    const username = localStorage.getItem('username');
    if (token && username) {
      return { token, username, role: localStorage.getItem('role') ?? '' };
    }
    return null;
  }
}
