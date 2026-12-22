import { NgComponentOutlet } from '@angular/common';
import { Component, DestroyRef, Type, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import {
  LucideArrowRight,
  LucideCircleAlert,
  LucideClock,
  LucideKeyRound,
  LucideRefreshCw,
  LucideShieldCheck,
  LucideUserCheck,
  LucideUserRound,
  LucideUsers,
} from '@lucide/angular';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';

import { DashboardApiService } from '../../core/api/dashboard.api.service';
import { IdentityContextService } from '../../core/context/identity-context.service';
import { LanguageService } from '../../core/services/language.service';
import { AvatarComponent } from '../../shared/components/ui/avatar.component';
import { DashboardSummary, UserStats } from '../../shared/models/dashboard.model';
import { AppDatePipe } from '../../shared/pipes/date-time.pipe';
import { clampPercent, roleBadgeClass, statusPillClass } from '../../shared/utils/badge.util';
import {
  activeRatePercent,
  barClass,
  formatPercent,
  greetingKeyForHour,
  sumUserCounts,
} from './home.util';

type QuickActionKey = 'profile' | 'users' | 'roles' | 'permissions';

interface QuickAction {
  key: QuickActionKey;
  route: string;
  titleKey: string;
  descKey: string;
  icon: Type<unknown>;
  tint: string;
}

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [
    NgComponentOutlet,
    RouterLink,
    TranslatePipe,
    AvatarComponent,
    AppDatePipe,
    LucideArrowRight,
    LucideCircleAlert,
    LucideClock,
    LucideKeyRound,
    LucideRefreshCw,
    LucideShieldCheck,
    LucideUserCheck,
    LucideUsers,
  ],
  templateUrl: './home.component.html',
})
export class HomeComponent {
  private readonly dashApi = inject(DashboardApiService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly identity = inject(IdentityContextService);
  protected readonly language = inject(LanguageService);

  protected readonly summary = signal<DashboardSummary | null>(null);
  protected readonly loading = signal(false);
  protected readonly loadError = signal(false);
  protected readonly lastUpdated = signal<Date | null>(null);

  protected readonly skeletonItems = [1, 2, 3, 4];

  protected readonly roleBadgeClass = roleBadgeClass;
  protected readonly statusPillClass = statusPillClass;
  protected readonly barClass = barClass;
  protected readonly formatPercent = formatPercent;
  protected readonly clampedPercent = clampPercent;

  protected readonly greetingKey = computed(() => greetingKeyForHour(new Date().getHours()));

  protected readonly greeting = computed(() =>
    this.language.translate(this.greetingKey(), {
      name: this.identity.displayName() || this.identity.accountName() || 'VAOPS',
    }),
  );

  protected readonly stats = computed<UserStats>(() => {
    const current = this.summary()?.userStats;
    if (!current) return { total: 0, active: 0, inactive: 0 };
    return { total: current.total, active: current.active, inactive: current.inactive };
  });

  protected readonly activeRate = computed(() =>
    activeRatePercent(this.stats().active, this.stats().total),
  );

  protected readonly roleCount = computed(() => this.summary()?.roleCount ?? 0);
  protected readonly permissionCount = computed(() => this.summary()?.permissionCount ?? 0);

  protected readonly distribution = computed(() => this.summary()?.roleDistribution ?? []);
  protected readonly distributionTotal = computed(() => sumUserCounts(this.distribution()));

  protected readonly recentUsers = computed(() => (this.summary()?.recentUsers ?? []).slice(0, 5));
  protected readonly recentLogins = computed(() =>
    (this.summary()?.recentLogins ?? []).filter((user) => !!user.lastLoginAt).slice(0, 5),
  );

  protected readonly canReadUsers = computed(() => this.identity.can('USER:READ'));
  protected readonly canReadRoles = computed(() => this.identity.can('ROLE:READ'));
  protected readonly canReadPermissions = computed(() => this.identity.can('PERMISSION:READ'));

  protected readonly quickActions = computed<QuickAction[]>(() => {
    const actions: QuickAction[] = [
      {
        key: 'profile',
        route: '/profile',
        titleKey: 'home.quickActions.profileTitle',
        descKey: 'home.quickActions.profileDesc',
        icon: LucideUserRound,
        tint: 'bg-primary-container/10 text-primary-container',
      },
    ];
    if (this.canReadUsers()) {
      actions.push({
        key: 'users',
        route: '/users',
        titleKey: 'home.quickActions.usersTitle',
        descKey: 'home.quickActions.usersDesc',
        icon: LucideUsers,
        tint: 'bg-sky-500/10 text-sky-700',
      });
    }
    if (this.canReadRoles()) {
      actions.push({
        key: 'roles',
        route: '/roles',
        titleKey: 'home.quickActions.rolesTitle',
        descKey: 'home.quickActions.rolesDesc',
        icon: LucideShieldCheck,
        tint: 'bg-amber-500/10 text-amber-700',
      });
    }
    if (this.canReadPermissions()) {
      actions.push({
        key: 'permissions',
        route: '/permissions',
        titleKey: 'home.quickActions.permissionsTitle',
        descKey: 'home.quickActions.permissionsDesc',
        icon: LucideKeyRound,
        tint: 'bg-emerald-500/10 text-emerald-700',
      });
    }
    return actions;
  });

  protected readonly lastUpdatedText = computed(() => {
    const date = this.lastUpdated();
    if (!date) return '';
    const locale = this.language.currentLang() === 'en' ? 'en-US' : 'vi-VN';
    try {
      return new Intl.DateTimeFormat(locale, {
        hour: '2-digit',
        minute: '2-digit',
      }).format(date);
    } catch {
      return date.toLocaleTimeString();
    }
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.loadError.set(false);
    this.dashApi
      .getSummary()
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (summary) => {
          this.summary.set(summary);
          this.lastUpdated.set(new Date());
        },
        error: () => this.loadError.set(true),
      });
  }
}
