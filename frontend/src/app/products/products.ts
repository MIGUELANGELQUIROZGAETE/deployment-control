import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormField, form } from '@angular/forms/signals';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Product, ProductApi } from '../core/api';
import { Auth } from '../core/auth';

const EMPTY_FORM = { name: '', description: '', price: 0, stock: 0 };

@Component({
  selector: 'app-products',
  imports: [FormField],
  templateUrl: './products.html',
})
export class Products {
  private readonly router = inject(Router);
  private readonly productApi = inject(ProductApi);
  protected readonly auth = inject(Auth);

  protected readonly products = signal<Product[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');

  protected readonly showModal = signal(false);
  protected readonly editingProduct = signal<Product | null>(null);
  protected readonly model = signal({ ...EMPTY_FORM });
  protected readonly productForm = form(this.model);
  protected readonly formError = signal('');
  protected readonly formLoading = signal(false);

  constructor() {
    this.fetchProducts();
  }

  protected async fetchProducts(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const response = await firstValueFrom(this.productApi.getAll());
      this.products.set(response.data);
    } catch (err) {
      if ((err as HttpErrorResponse).status === 401) {
        this.handleLogout();
      } else {
        this.error.set('Failed to load products. Please try again.');
      }
    } finally {
      this.loading.set(false);
    }
  }

  protected handleLogout(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }

  protected openCreateModal(): void {
    this.editingProduct.set(null);
    this.model.set({ ...EMPTY_FORM });
    this.formError.set('');
    this.showModal.set(true);
  }

  protected openEditModal(product: Product): void {
    this.editingProduct.set(product);
    this.model.set({
      name: product.name ?? '',
      description: product.description ?? '',
      price: product.price ?? 0,
      stock: product.stock ?? 0,
    });
    this.formError.set('');
    this.showModal.set(true);
  }

  protected closeModal(): void {
    this.showModal.set(false);
    this.editingProduct.set(null);
    this.model.set({ ...EMPTY_FORM });
    this.formError.set('');
  }

  private validateForm(): string | null {
    const { name, price, stock } = this.model();
    if (!name.trim()) return 'Product name is required.';
    if (!Number.isFinite(price) || price < 0) return 'Please enter a valid price (0 or more).';
    if (!Number.isInteger(stock) || stock < 0)
      return 'Please enter a valid stock quantity (whole number, 0 or more).';
    return null;
  }

  protected async onSubmit(event: Event): Promise<void> {
    event.preventDefault();
    const validationError = this.validateForm();
    if (validationError) {
      this.formError.set(validationError);
      return;
    }
    this.formLoading.set(true);
    const { name, description, price, stock } = this.model();
    const payload = { name: name.trim(), description: description.trim(), price, stock };
    try {
      const editing = this.editingProduct();
      await firstValueFrom(
        editing ? this.productApi.update(editing.id, payload) : this.productApi.create(payload),
      );
      this.closeModal();
      await this.fetchProducts();
    } catch (err) {
      this.formError.set(
        (err as HttpErrorResponse).error?.message ?? 'Operation failed. Please try again.',
      );
    } finally {
      this.formLoading.set(false);
    }
  }

  protected async onDelete(product: Product): Promise<void> {
    if (!window.confirm(`Are you sure you want to delete "${product.name}"?`)) return;
    try {
      await firstValueFrom(this.productApi.delete(product.id));
      await this.fetchProducts();
    } catch (err) {
      this.error.set((err as HttpErrorResponse).error?.message ?? 'Failed to delete product.');
    }
  }
}
