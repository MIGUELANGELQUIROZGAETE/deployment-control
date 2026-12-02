import { Routes } from '@angular/router';
import { authGuard } from './core/auth-guard';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./login/login').then((m) => m.Login) },
  { path: 'register', loadComponent: () => import('./register/register').then((m) => m.Register) },
  {
    path: 'products',
    canActivate: [authGuard],
    loadComponent: () => import('./products/products').then((m) => m.Products),
  },
  { path: '**', redirectTo: 'products' },
];
