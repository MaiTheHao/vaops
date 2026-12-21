import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { AppConfigService } from '../services/app-config.service';
import { PageResponse } from '../../shared/models/page.model';
import {
  CreateRoleReq,
  PermissionDto,
  RoleDto,
  RoleSearchParams,
  UpdateRoleReq,
} from '../../shared/models/role.model';
import { toHttpParams } from './http-params.util';

@Injectable({ providedIn: 'root' })
export class RoleApiService {
  private readonly http = inject(HttpClient);
  private readonly configService = inject(AppConfigService);

  private get apiUrl(): string {
    return `${this.configService.apiUrl()}/v1/iam/roles`;
  }

  searchRoles(params: RoleSearchParams): Observable<PageResponse<RoleDto>> {
    const httpParams = toHttpParams({
      keyword: params.keyword,
      code: params.code,
      isActive: params.isActive,
      page: params.page ?? 0,
      size: params.size ?? 20,
      sortBy: params.sortBy ?? 'code',
      sortDirection: params.sortDirection ?? 'ASC',
    });
    return this.http
      .get<PageResponse<RoleDto>>(this.apiUrl, { params: httpParams, withCredentials: true })
      .pipe(map((page) => ({ ...page, content: (page.content ?? []).map((r) => this.mapRole(r)) })));
  }

  listAllRoles(): Observable<RoleDto[]> {
    return this.http
      .get<RoleDto[]>(`${this.apiUrl}/all`, { withCredentials: true })
      .pipe(map((roles) => (roles ?? []).map((r) => this.mapRole(r))));
  }

  getRole(roleId: string): Observable<RoleDto> {
    return this.http
      .get<RoleDto>(`${this.apiUrl}/${roleId}`, { withCredentials: true })
      .pipe(map((role) => this.mapRole(role)));
  }

  createRole(req: CreateRoleReq): Observable<RoleDto> {
    return this.http
      .post<RoleDto>(this.apiUrl, req, { withCredentials: true })
      .pipe(map((role) => this.mapRole(role)));
  }

  updateRole(roleId: string, req: UpdateRoleReq): Observable<RoleDto> {
    return this.http
      .put<RoleDto>(`${this.apiUrl}/${roleId}`, req, { withCredentials: true })
      .pipe(map((role) => this.mapRole(role)));
  }

  deleteRole(roleId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${roleId}`, { withCredentials: true });
  }

  assignPermissions(roleId: string, permissionIds: string[]): Observable<void> {
    return this.http.post<void>(
      `${this.apiUrl}/${roleId}/permissions`,
      { permissionIds },
      { withCredentials: true },
    );
  }

  revokePermissions(roleId: string, permissionIds: string[]): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${roleId}/permissions`, {
      body: { permissionIds },
      withCredentials: true,
    });
  }

  private mapRole(role: RoleDto): RoleDto {
    return {
      ...role,
      description: role.description ?? null,
      active: role.active !== false,
      permissions: this.mapPermissions(role.permissions),
    };
  }

  private mapPermissions(permissions: PermissionDto[] | null | undefined): PermissionDto[] {
    if (!Array.isArray(permissions)) return [];
    return permissions.map((permission) => ({
      ...permission,
      code: permission.code || `${permission.resource}:${permission.action}`,
      description: permission.description ?? null,
    }));
  }
}
