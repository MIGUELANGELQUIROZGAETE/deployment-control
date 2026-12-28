import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Auth } from '../core/auth';
import { Login } from './login';

describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
    vi.restoreAllMocks();
  });

  async function submit(username: string, password: string): Promise<void> {
    for (const [id, value] of Object.entries({ username, password })) {
      const input = fixture.nativeElement.querySelector(`#${id}`);
      input.value = value;
      input.dispatchEvent(new Event('input'));
    }
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  async function errorText(): Promise<string> {
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement.querySelector('.alert-error').textContent.trim();
  }

  it('no llama a la API si faltan campos', async () => {
    await submit('ana', '');

    httpMock.expectNone('/api/auth/login');
    expect(await errorText()).toBe('Please fill in all fields.');
  });

  it('abre la sesión y navega a /products', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    await submit('ana', 'secreto');
    const req = httpMock.expectOne({ method: 'POST', url: '/api/auth/login' });
    expect(req.request.body).toEqual({ username: 'ana', password: 'secreto' });
    req.flush({
      success: true,
      message: 'ok',
      data: { token: 'token-123', username: 'ana', email: 'ana@example.com', role: 'ROLE_USER' },
    });
    await fixture.whenStable();

    expect(TestBed.inject(Auth).user()).toEqual({
      token: 'token-123',
      username: 'ana',
      role: 'ROLE_USER',
    });
    expect(navigate).toHaveBeenCalledWith(['/products']);
  });

  it('avisa cuando las credenciales son inválidas', async () => {
    await submit('ana', 'mala');
    httpMock.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(await errorText()).toBe('Invalid username or password.');
    expect(TestBed.inject(Auth).isAuthenticated()).toBe(false);
  });

  it('muestra un mensaje genérico ante otra falla', async () => {
    await submit('ana', 'secreto');
    httpMock.expectOne('/api/auth/login').flush(null, { status: 500, statusText: 'Server Error' });

    expect(await errorText()).toBe('Login failed. Please try again.');
  });
});
