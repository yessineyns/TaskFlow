import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/auth.guards';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Sign in · TaskFlow',
    loadComponent: () => import('./features/auth/login/login').then((m) => m.Login),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    title: 'Create account · TaskFlow',
    loadComponent: () => import('./features/auth/register/register').then((m) => m.Register),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        title: 'Dashboard · TaskFlow',
        loadComponent: () => import('./features/home/home').then((m) => m.Home),
      },
      {
        path: 'projects',
        title: 'Projects · TaskFlow',
        data: { heading: 'Projects', milestone: 7 },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.Placeholder),
      },
      {
        path: 'admin',
        canMatch: [roleGuard('ADMIN')],
        title: 'Users · TaskFlow',
        data: { heading: 'User management', milestone: 9 },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.Placeholder),
      },
      {
        path: '**',
        title: 'Not found · TaskFlow',
        loadComponent: () => import('./features/not-found/not-found').then((m) => m.NotFound),
      },
    ],
  },
];
