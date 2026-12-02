import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

export interface AuthResponse {
  token: string;
  username: string;
  email: string;
  role: string;
}

export interface Product {
  id: number;
  name: string;
  description: string;
  price: number;
  stock: number;
}

export type ProductInput = Omit<Product, 'id'>;

const BASE_URL = '/api';

@Injectable({ providedIn: 'root' })
export class AuthApi {
  private readonly http = inject(HttpClient);

  login(username: string, password: string) {
    return this.http.post<ApiResponse<AuthResponse>>(`${BASE_URL}/auth/login`, { username, password });
  }

  register(username: string, email: string, password: string) {
    return this.http.post<ApiResponse<string>>(`${BASE_URL}/auth/register`, { username, email, password });
  }
}

@Injectable({ providedIn: 'root' })
export class ProductApi {
  private readonly http = inject(HttpClient);

  getAll() {
    return this.http.get<ApiResponse<Product[]>>(`${BASE_URL}/products/`);
  }

  create(product: ProductInput) {
    return this.http.post<ApiResponse<Product>>(`${BASE_URL}/products/`, product);
  }

  update(id: number, product: ProductInput) {
    return this.http.put<ApiResponse<Product>>(`${BASE_URL}/products/${id}`, product);
  }

  delete(id: number) {
    return this.http.delete<ApiResponse<void>>(`${BASE_URL}/products/${id}`);
  }
}
