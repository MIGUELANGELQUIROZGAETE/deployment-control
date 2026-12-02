import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormField, form, required } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthApi } from '../core/api';
import { Auth } from '../core/auth';

@Component({
  selector: 'app-login',
  imports: [FormField, RouterLink],
  templateUrl: './login.html',
})
export class Login {
  private readonly router = inject(Router);
  private readonly auth = inject(Auth);
  private readonly authApi = inject(AuthApi);

  protected readonly model = signal({ username: '', password: '' });
  protected readonly loginForm = form(this.model, (p) => {
    required(p.username);
    required(p.password);
  });
  protected readonly error = signal('');
  protected readonly loading = signal(false);

  protected async onSubmit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.loginForm().invalid()) {
      this.error.set('Please fill in all fields.');
      return;
    }
    this.error.set('');
    this.loading.set(true);
    const { username, password } = this.model();
    try {
      const response = await firstValueFrom(this.authApi.login(username, password));
      const { token, role } = response.data;
      this.auth.login(token, response.data.username || username, role);
      await this.router.navigate(['/products']);
    } catch (err) {
      const e = err as HttpErrorResponse;
      this.error.set(
        e.status === 401
          ? 'Invalid username or password.'
          : (e.error?.message ?? 'Login failed. Please try again.'),
      );
    } finally {
      this.loading.set(false);
    }
  }
}
