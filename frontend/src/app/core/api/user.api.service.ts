import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { AppConfigService } from '../services/app-config.service';
import { PageResponse } from '../../shared/models/page.model';
import { RoleSummary } from '../../shared/models/profile.model';
import { normalizeRoleSummaries } from '../mappers/profile.mapper';
import {
  CreateUserReq,
  UpdateUserReq,
  UserDto,
  UserSearchParams,
} from '../../shared/models/user.model';
import { toHttpParams } from './http-params.util';

@Injectable({ providedIn: 'root' })
export class UserApiService {
  private readonly http = inject(HttpClient);
  private readonly configService = inject(AppConfigService);

  private get apiUrl(): string {
    return `${this.configService.apiUrl()}/v1/iam/users`;
  }

  searchUsers(params: UserSearchParams): Observable<PageResponse<UserDto>> {
    const httpParams = toHttpParams({
      keyword: params.keyword,
      isActive: params.isActive,
      page: params.page ?? 0,
      size: params.size ?? 20,
      sortBy: params.sortBy,
      sortDirection: params.sortDirection,
    });
    return this.http
      .get<PageResponse<UserDto>>(this.apiUrl, { params: httpParams, withCredentials: true })
      .pipe(map((page) => this.mapPage(page)));
  }

  getUser(userId: string): Observable<UserDto> {
    return this.http
      .get<UserDto>(`${this.apiUrl}/${userId}`, { withCredentials: true })
      .pipe(map((user) => this.mapUser(user)));
  }

  createUser(req: CreateUserReq): Observable<UserDto> {
    return this.http
      .post<UserDto>(this.apiUrl, req, { withCredentials: true })
      .pipe(map((user) => this.mapUser(user)));
  }

  updateUser(userId: string, req: UpdateUserReq): Observable<UserDto> {
    return this.http
      .put<UserDto>(`${this.apiUrl}/${userId}`, req, { withCredentials: true })
      .pipe(map((user) => this.mapUser(user)));
  }

  toggleUserStatus(userId: string, active: boolean): Observable<void> {
    return this.http.patch<void>(
      `${this.apiUrl}/${userId}/status`,
      { active },
      { withCredentials: true },
    );
  }

  deleteUser(userId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${userId}`, { withCredentials: true });
  }

  getUserRoles(userId: string): Observable<RoleSummary[]> {
    return this.http
      .get<Array<RoleSummary | string>>(`${this.apiUrl}/${userId}/roles`, { withCredentials: true })
      .pipe(map((roles) => normalizeRoleSummaries(roles)));
  }

  assignRoles(userId: string, roleIds: string[]): Observable<void> {
    return this.http.post<void>(
      `${this.apiUrl}/${userId}/roles`,
      { roleIds },
      { withCredentials: true },
    );
  }

  revokeRoles(userId: string, roleIds: string[]): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${userId}/roles`, {
      body: { roleIds },
      withCredentials: true,
    });
  }

  private mapPage(page: PageResponse<UserDto>): PageResponse<UserDto> {
    return {
      ...page,
      content: (page.content ?? []).map((user) => this.mapUser(user)),
    };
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
