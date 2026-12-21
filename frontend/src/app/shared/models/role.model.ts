import { PageQuery } from './page.model';

export interface PermissionDto {
  id: string;
  code: string;
  resource: string;
  action: string;
  description: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface RoleDto {
  id: string;
  code: string;
  description: string | null;
  active: boolean;
  permissions: PermissionDto[];
  createdAt: string;
  updatedAt: string;
}

export interface RoleSearchParams extends PageQuery {
  keyword?: string;
  code?: string;
  isActive?: boolean | null;
}

export interface CreateRoleReq {
  code: string;
  description?: string;
}

export interface UpdateRoleReq {
  code: string;
  description?: string;
}

export interface PermissionSearchParams extends PageQuery {
  keyword?: string;
  resource?: string;
  action?: string;
  isActive?: boolean | null;
}

export interface CreatePermissionReq {
  resource: string;
  action: string;
  description?: string;
}

export interface UpdatePermissionReq {
  resource: string;
  action: string;
  description?: string;
}
