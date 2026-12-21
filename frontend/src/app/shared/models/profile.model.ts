export interface RoleSummary {
  id: string;
  code: string;
  description?: string | null;
}

export interface UserProfile {
  id: string;
  accountName: string | null;
  displayName: string | null;
  avatarUrl: string | null;
  active?: boolean;
  roles?: Array<RoleSummary | string> | null;
  permissions?: Array<string> | null;
  lastLoginAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface UpdateProfileReq {
  displayName: string;
  avatarUrl: string;
}

export interface ChangePasswordReq {
  oldPassword: string;
  newPassword: string;
}
