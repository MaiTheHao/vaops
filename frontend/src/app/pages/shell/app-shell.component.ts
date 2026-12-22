import { Component, Type, computed, inject, signal } from '@angular/core';
import { NgComponentOutlet, NgTemplateOutlet } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { filter, map, startWith } from 'rxjs';
import {
  LucideChevronDown,
  LucideKeyRound,
  LucideLayoutDashboard,
  LucideLogOut,
  LucideMenu,
  LucideShieldCheck,
  LucideUserRound,
  LucideUsers,
  LucideX,
} from '@lucide/angular';

import { IdentityContextService } from '../../core/context/identity-context.service';
import type { TranslateKey } from '../../core/constants/translate-key.const';
import { AuthService } from '../../core/services/auth.service';
import { LanguageService } from '../../core/services/language.service';
import { AvatarComponent } from '../../shared/components/ui/avatar.component';
import { roleBadgeClass } from '../../shared/utils/badge.util';

interface NavItem {
  labelKey: TranslateKey;
  route: string;
  icon: Type<unknown>;
}

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [
    NgComponentOutlet,
    NgTemplateOutlet,
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    TranslatePipe,
    AvatarComponent,
    LucideChevronDown,
    LucideLogOut,
    LucideMenu,
    LucideUserRound,
    LucideX,
  ],
  templateUrl: './app-shell.component.html',
})
export class AppShellComponent {
  protected readonly identity = inject(IdentityContextService);
  protected readonly language = inject(LanguageService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly mobileOpen = signal(false);
  protected readonly userMenuOpen = signal(false);

  private readonly mainItems: NavItem[] = [
    { labelKey: 'nav.home', route: '/home', icon: LucideLayoutDashboard },
    { labelKey: 'nav.profile', route: '/profile', icon: LucideUserRound },
  ];

  private readonly adminItems: Array<NavItem & { permission: string }> = [
    { labelKey: 'nav.users', route: '/users', icon: LucideUsers, permission: 'USER:READ' },
    { labelKey: 'nav.roles', route: '/roles', icon: LucideShieldCheck, permission: 'ROLE:READ' },
    {
      labelKey: 'nav.permissions',
      route: '/permissions',
      icon: LucideKeyRound,
      permission: 'PERMISSION:READ',
    },
  ];

  protected readonly mainNav = computed(() => this.mainItems);
  protected readonly adminNav = computed(() =>
    this.adminItems.filter((item) => this.identity.can(item.permission)),
  );

  private readonly routeTitleKey = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      map(() => this.resolveTitleKey()),
      startWith(this.resolveTitleKey()),
    ),
    { initialValue: this.resolveTitleKey() },
  );

  protected readonly pageTitle = computed(() => this.language.translate(this.routeTitleKey()));

  protected navLinkClass(active: boolean): string {
    return (
      'group relative flex items-center gap-3 rounded-sm px-3 py-2.5 text-sm font-medium transition-colors ' +
      (active ? 'bg-white/10 text-white' : 'text-slate-300 hover:bg-white/5 hover:text-white')
    );
  }

  protected iconWrapClass(active: boolean): string {
    return (
      'flex h-5 w-5 shrink-0 items-center justify-center [&_svg]:size-[18px] ' +
      (active ? 'text-sky-300' : 'text-slate-400 group-hover:text-white')
    );
  }

  protected langButtonClass(active: boolean): string {
    return (
      'min-w-8 rounded-sm px-2 py-1 font-button text-[11px] font-semibold tracking-wider transition-colors cursor-pointer ' +
      (active ? 'bg-primary text-white' : 'text-secondary hover:text-primary')
    );
  }

  protected badgeClass(roleCode: string): string {
    return `pill ${roleBadgeClass(roleCode)}`;
  }

  protected closeMobile(): void {
    this.mobileOpen.set(false);
  }

  protected toggleUserMenu(): void {
    this.userMenuOpen.update((open) => !open);
  }

  protected logout(): void {
    this.userMenuOpen.set(false);
    this.auth.logout();
  }

  private resolveTitleKey(): TranslateKey {
    let child = this.router.routerState.snapshot.root.firstChild;
    let titleKey: TranslateKey = 'nav.home';
    while (child) {
      const candidate = child.data['titleKey'];
      if (typeof candidate === 'string' && candidate.length > 0) {
        titleKey = candidate as TranslateKey;
      }
      child = child.firstChild;
    }
    return titleKey;
  }
}
