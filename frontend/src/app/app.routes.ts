import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/login/login').then((m) => m.Login),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/register/register').then((m) => m.Register),
  },
  {
    path: 's/:token',
    loadComponent: () => import('./features/public-access/public-access').then((m) => m.PublicAccess),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell/shell').then((m) => m.Shell),
    children: [
      {
        path: 'documents',
        loadComponent: () =>
          import('./features/documents/document-list/document-list').then((m) => m.DocumentList),
      },
      {
        path: 'documents/:id',
        loadComponent: () =>
          import('./features/links/document-links/document-links').then((m) => m.DocumentLinks),
      },
      { path: '', pathMatch: 'full', redirectTo: 'documents' },
    ],
  },
  { path: '**', redirectTo: '' },
];
