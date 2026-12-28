import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Auth } from '../core/auth';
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
    vi.restoreAllMocks();
  });

  async function render(data = PRODUCTS) {
    const fixture = TestBed.createComponent(Products);
    httpMock.expectOne('/api/products/').flush({ success: true, message: 'ok', data });
    await fixture.whenStable();
    const element: HTMLElement = fixture.nativeElement;
    const click = async (label: string) => {
      Array.from(element.querySelectorAll('button'))
        .find((button) => button.textContent?.trim() === label)!
        .click();
      await fixture.whenStable();
    };
    const fill = (values: Record<string, string>) => {
      for (const [id, value] of Object.entries(values)) {
        const input = element.querySelector<HTMLInputElement>(`#${id}`)!;
        input.value = value;
        input.dispatchEvent(new Event('input'));
      }
    };
    const submit = async () => {
      element.querySelector('form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };
    return { fixture, element, click, fill, submit };
  }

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

  it('crea un producto y recarga la lista', async () => {
    const { fixture, element, click, fill, submit } = await render([]);
    await click('Create your first product');
    fill({ name: ' Monitor ', description: 'IPS', price: '99.9', stock: '4' });

    await submit();

    const req = httpMock.expectOne({ method: 'POST', url: '/api/products/' });
    expect(req.request.body).toEqual({
      name: 'Monitor',
      description: 'IPS',
      price: 99.9,
      stock: 4,
    });
    req.flush({ success: true, message: 'ok', data: {} });
    await fixture.whenStable();
    httpMock.expectOne('/api/products/').flush({ success: true, message: 'ok', data: PRODUCTS });
    await fixture.whenStable();
    expect(element.querySelector('.modal')).toBeNull();
    expect(element.querySelectorAll('tbody tr').length).toBe(2);
  });

  it('edita un producto con sus datos precargados', async () => {
    const { fixture, element, click, fill, submit } = await render();
    await click('Edit');
    expect(element.querySelector<HTMLInputElement>('#name')!.value).toBe('Teclado');
    fill({ stock: '7' });

    await submit();

    const req = httpMock.expectOne({ method: 'PUT', url: '/api/products/1' });
    expect(req.request.body.stock).toBe(7);
    req.flush({ success: true, message: 'ok', data: {} });
    await fixture.whenStable();
    httpMock.expectOne('/api/products/').flush({ success: true, message: 'ok', data: PRODUCTS });
  });

  it('valida el formulario antes de llamar a la API', async () => {
    const { element, click, fill, submit } = await render();
    await click('+ New Product');
    const formError = () => element.querySelector('.modal .alert-error')?.textContent?.trim();

    await submit();
    expect(formError()).toBe('Product name is required.');

    fill({ name: 'Monitor', price: '-1' });
    await submit();
    expect(formError()).toContain('valid price');

    fill({ price: '1', stock: '1.5' });
    await submit();
    expect(formError()).toContain('valid stock');
  });

  it('mantiene el formulario abierto si guardar falla y permite cancelar', async () => {
    const { fixture, element, click, fill, submit } = await render();
    await click('+ New Product');
    fill({ name: 'Monitor' });

    await submit();
    httpMock
      .expectOne({ method: 'POST', url: '/api/products/' })
      .flush({ message: 'El producto ya existe' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    fixture.detectChanges();
    expect(element.querySelector('.modal .alert-error')!.textContent).toContain('ya existe');
    await click('Cancel');
    expect(element.querySelector('.modal')).toBeNull();
  });

  it('elimina un producto solo si se confirma', async () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    const { fixture, click } = await render();

    await click('Delete');
    httpMock.expectNone('/api/products/1');

    confirm.mockReturnValue(true);
    await click('Delete');
    httpMock
      .expectOne({ method: 'DELETE', url: '/api/products/1' })
      .flush({ success: true, message: 'ok', data: null });
    await fixture.whenStable();
    httpMock.expectOne('/api/products/').flush({ success: true, message: 'ok', data: [] });
  });

  it('muestra un mensaje si eliminar falla', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const { fixture, element, click } = await render();

    await click('Delete');
    httpMock.expectOne('/api/products/1').flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    fixture.detectChanges();
    expect(element.querySelector('.alert-error')!.textContent).toContain(
      'Failed to delete product.',
    );
  });

  it('cierra la sesión si la lista responde 401', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.inject(Auth).login('token-123', 'ana', 'ROLE_USER');
    TestBed.createComponent(Products);

    httpMock.expectOne('/api/products/').flush({}, { status: 401, statusText: 'Unauthorized' });

    return vi.waitFor(() => {
      expect(TestBed.inject(Auth).isAuthenticated()).toBe(false);
      expect(navigate).toHaveBeenCalledWith(['/login']);
    });
  });
});
