import { PageQuery } from './page.model';
import { RoleSummary } from './profile.model';

export interface UserDto {
  id: string;
  accountName: string;
  displayName: string | null;
  avatarUrl: string | null;
  active: boolean;
  roles: RoleSummary[];
  lastLoginAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface UserSearchParams extends PageQuery {
  keyword?: string;
  isActive?: boolean | null;
}

export interface CreateUserReq {
  accountName: string;
  password: string;
  displayName?: string;
  avatarUrl?: string;
  roleIds?: string[];
  active?: boolean;
}

export interface UpdateUserReq {
  displayName?: string;
  avatarUrl?: string;
  active?: boolean;
}
