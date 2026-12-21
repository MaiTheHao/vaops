import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { guestGuard } from './core/guards/guest.guard';
import { permissionGuard } from './core/guards/permission.guard';

export const routes: Routes = [
  {
    path: 'auth',
    canActivate: [guestGuard],
    loadComponent: () => import('./pages/auth/auth.component').then((m) => m.AuthComponent),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./shared/components/layout/app-shell.component').then((m) => m.AppShellComponent),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'home' },
      {
        path: 'home',
        loadComponent: () => import('./pages/home/home.component').then((m) => m.HomeComponent),
        data: { titleKey: 'nav.home' },
      },
      {
        path: 'profile',
        loadComponent: () =>
          import('./pages/profile/profile.component').then((m) => m.ProfileComponent),
        data: { titleKey: 'nav.profile' },
      },
      {
        path: 'users',
        canActivate: [permissionGuard('USER:READ')],
        loadComponent: () => import('./pages/users/users.component').then((m) => m.UsersComponent),
        data: { titleKey: 'nav.users' },
      },
      {
        path: 'roles',
        canActivate: [permissionGuard('ROLE:READ')],
        loadComponent: () => import('./pages/roles/roles.component').then((m) => m.RolesComponent),
        data: { titleKey: 'nav.roles' },
      },
      {
        path: 'permissions',
        canActivate: [permissionGuard('PERMISSION:READ')],
        loadComponent: () =>
          import('./pages/permissions/permissions.component').then((m) => m.PermissionsComponent),
        data: { titleKey: 'nav.permissions' },
      },
    ],
  },
  { path: '**', redirectTo: 'auth' },
];
