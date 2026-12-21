import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { AppConfigService } from '../services/app-config.service';
import { PageResponse } from '../../shared/models/page.model';
import {
  CreatePermissionReq,
  PermissionDto,
  PermissionSearchParams,
  UpdatePermissionReq,
} from '../../shared/models/role.model';
import { toHttpParams } from './http-params.util';

@Injectable({ providedIn: 'root' })
export class PermissionApiService {
  private readonly http = inject(HttpClient);
  private readonly configService = inject(AppConfigService);

  private get apiUrl(): string {
    return `${this.configService.apiUrl()}/v1/iam/permissions`;
  }

  searchPermissions(params: PermissionSearchParams): Observable<PageResponse<PermissionDto>> {
    const httpParams = toHttpParams({
      keyword: params.keyword,
      resource: params.resource,
      action: params.action,
      isActive: params.isActive,
      page: params.page ?? 0,
      size: params.size ?? 20,
      sortBy: params.sortBy ?? 'resource',
      sortDirection: params.sortDirection ?? 'ASC',
    });
    return this.http
      .get<PageResponse<PermissionDto>>(this.apiUrl, {
        params: httpParams,
        withCredentials: true,
      })
      .pipe(
        map((page) => ({
          ...page,
          content: (page.content ?? []).map((p) => this.mapPermission(p)),
        })),
      );
  }

  listAllPermissions(): Observable<PermissionDto[]> {
    return this.http
      .get<PermissionDto[]>(`${this.apiUrl}/all`, { withCredentials: true })
      .pipe(map((items) => (items ?? []).map((p) => this.mapPermission(p))));
  }

  getPermission(permissionId: string): Observable<PermissionDto> {
    return this.http
      .get<PermissionDto>(`${this.apiUrl}/${permissionId}`, { withCredentials: true })
      .pipe(map((permission) => this.mapPermission(permission)));
  }

  createPermission(req: CreatePermissionReq): Observable<PermissionDto> {
    return this.http
      .post<PermissionDto>(this.apiUrl, req, { withCredentials: true })
      .pipe(map((permission) => this.mapPermission(permission)));
  }

  updatePermission(permissionId: string, req: UpdatePermissionReq): Observable<PermissionDto> {
    return this.http
      .put<PermissionDto>(`${this.apiUrl}/${permissionId}`, req, { withCredentials: true })
      .pipe(map((permission) => this.mapPermission(permission)));
  }

  deletePermission(permissionId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${permissionId}`, { withCredentials: true });
  }

  private mapPermission(permission: PermissionDto): PermissionDto {
    return {
      ...permission,
      code: permission.code || `${permission.resource}:${permission.action}`,
      description: permission.description ?? null,
    };
  }
}
