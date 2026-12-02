import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormField, form, minLength, required } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthApi } from '../core/api';

@Component({
  selector: 'app-register',
  imports: [FormField, RouterLink],
  templateUrl: './register.html',
})
export class Register {
  private readonly router = inject(Router);
  private readonly authApi = inject(AuthApi);

  protected readonly model = signal({ username: '', email: '', password: '' });
  protected readonly registerForm = form(this.model, (p) => {
    required(p.username);
    required(p.email);
    required(p.password);
    minLength(p.password, 6);
  });
  protected readonly error = signal('');
  protected readonly loading = signal(false);

  protected async onSubmit(event: Event): Promise<void> {
    event.preventDefault();
    const { username, email, password } = this.model();
    if (!username || !email || !password) {
      this.error.set('Please fill in all fields.');
      return;
    }
    if (password.length < 6) {
      this.error.set('Password must be at least 6 characters.');
      return;
    }
    this.error.set('');
    this.loading.set(true);
    try {
      await firstValueFrom(this.authApi.register(username, email, password));
      await this.router.navigate(['/login']);
    } catch (err) {
      const e = err as HttpErrorResponse;
      this.error.set(
        e.status === 409
          ? 'Username or email already exists.'
          : (e.error?.message ?? 'Registration failed. Please try again.'),
      );
    } finally {
      this.loading.set(false);
    }
  }
}
