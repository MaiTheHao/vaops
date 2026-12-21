import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { AppConfigService } from '../services/app-config.service';
import { DashboardSummary } from '../../shared/models/dashboard.model';
import { normalizeRoleSummaries } from '../mappers/profile.mapper';
import { UserDto } from '../../shared/models/user.model';

@Injectable({ providedIn: 'root' })
export class DashboardApiService {
  private readonly http = inject(HttpClient);
  private readonly configService = inject(AppConfigService);

  getSummary(): Observable<DashboardSummary> {
    const url = `${this.configService.apiUrl()}/v1/iam/dashboard/summary`;
    return this.http.get<DashboardSummary>(url, { withCredentials: true }).pipe(
      map((summary) => {
        const userStats = summary.userStats ?? { total: 0, active: 0, inactive: 0 };
        return {
          userStats: {
            total: userStats.total ?? 0,
            active: userStats.active ?? 0,
            inactive: userStats.inactive ?? 0,
          },
          roleCount: summary.roleCount ?? 0,
          permissionCount: summary.permissionCount ?? 0,
          roleDistribution: (summary.roleDistribution ?? []).map((item) => ({
            ...item,
            roleCode: item.roleCode ?? '',
            roleName: item.roleName || item.roleCode || '',
            userCount: item.userCount ?? 0,
            percentage: item.percentage ?? 0,
          })),
          recentUsers: (summary.recentUsers ?? []).map((user) => this.mapUser(user)),
          recentLogins: (summary.recentLogins ?? []).map((user) => this.mapUser(user)),
        };
      }),
    );
  }

  private mapUser(user: UserDto): UserDto {
    return {
      ...user,
      displayName: user.displayName ?? null,
      avatarUrl: user.avatarUrl || null,
      active: user.active !== false,
      roles: normalizeRoleSummaries(user.roles),
      lastLoginAt: user.lastLoginAt ?? null,
    };
  }
}
