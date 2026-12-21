import { UserDto } from './user.model';

export interface UserStats {
  total: number;
  active: number;
  inactive: number;
}

export interface RoleDistributionItem {
  roleId: string;
  roleCode: string;
  roleName: string;
  userCount: number;
  percentage: number;
}

export interface DashboardSummary {
  userStats: UserStats;
  roleCount: number;
  permissionCount: number;
  roleDistribution: RoleDistributionItem[];
  recentUsers: UserDto[];
  recentLogins: UserDto[];
}
