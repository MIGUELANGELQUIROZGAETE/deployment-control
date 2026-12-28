import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Register } from './register';

describe('Register', () => {
  let fixture: ComponentFixture<Register>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Register);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpMock.verify();
    vi.restoreAllMocks();
  });

  async function submit(username: string, email: string, password: string): Promise<void> {
    for (const [id, value] of Object.entries({ username, email, password })) {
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
    await submit('ana', '', 'secreto');

    httpMock.expectNone('/api/auth/register');
    expect(await errorText()).toBe('Please fill in all fields.');
  });

  it('exige una contraseña de al menos 6 caracteres', async () => {
    await submit('ana', 'ana@example.com', '123');

    httpMock.expectNone('/api/auth/register');
    expect(await errorText()).toBe('Password must be at least 6 characters.');
  });

  it('registra la cuenta y navega a /login', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    await submit('ana', 'ana@example.com', 'secreto');
    const req = httpMock.expectOne({ method: 'POST', url: '/api/auth/register' });
    expect(req.request.body).toEqual({
      username: 'ana',
      email: 'ana@example.com',
      password: 'secreto',
    });
    req.flush({ success: true, message: 'ok', data: 'ok' });
    await fixture.whenStable();

    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('avisa cuando el usuario o el correo ya existen', async () => {
    await submit('ana', 'ana@example.com', 'secreto');
    httpMock.expectOne('/api/auth/register').flush({}, { status: 409, statusText: 'Conflict' });

    expect(await errorText()).toBe('Username or email already exists.');
  });

  it('muestra un mensaje genérico ante otra falla', async () => {
    await submit('ana', 'ana@example.com', 'secreto');
    httpMock
      .expectOne('/api/auth/register')
      .flush(null, { status: 500, statusText: 'Server Error' });

    expect(await errorText()).toBe('Registration failed. Please try again.');
  });
});
