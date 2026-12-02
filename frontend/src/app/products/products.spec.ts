import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Products } from './products';

const PRODUCTS = [
  { id: 1, name: 'Teclado', description: 'Mecánico', price: 10.5, stock: 3 },
  { id: 2, name: 'Ratón', description: '', price: 5, stock: 10 },
];

describe('Products', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('carga y muestra la lista desde GET /api/products/', async () => {
    const fixture = TestBed.createComponent(Products);

    httpMock
      .expectOne({ method: 'GET', url: '/api/products/' })
      .flush({ success: true, message: 'ok', data: PRODUCTS });
    await fixture.whenStable();
    fixture.detectChanges();

    const rows = fixture.nativeElement.querySelectorAll('tbody tr');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Teclado');
    expect(rows[0].textContent).toContain('10.50');
    expect(rows[1].textContent).toContain('Ratón');
  });

  it('muestra un mensaje cuando la lista falla', async () => {
    const fixture = TestBed.createComponent(Products);

    httpMock
      .expectOne('/api/products/')
      .flush({ success: false, message: 'error' }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.alert-error').textContent).toContain(
      'Failed to load products',
    );
  });
});
