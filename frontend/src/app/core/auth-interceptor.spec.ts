import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Auth } from './auth';
import { authInterceptor } from './auth-interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('no agrega Authorization cuando no hay sesión (lectura pública del catálogo)', () => {
    http.get('/api/products/').subscribe();

    const req = httpMock.expectOne('/api/products/');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('agrega el JWT como Bearer cuando hay sesión', () => {
    TestBed.inject(Auth).login('token-123', 'ana', 'ROLE_USER');

    http.get('/api/products/').subscribe();

    const req = httpMock.expectOne('/api/products/');
    expect(req.request.headers.get('Authorization')).toBe('Bearer token-123');
    req.flush({});
  });
});
