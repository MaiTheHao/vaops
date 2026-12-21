import { computed, Injectable, signal } from '@angular/core';
import {
  normalizePermissionCodes,
  normalizeRoleSummaries,
} from '../mappers/profile.mapper';
import { RoleSummary, UserProfile } from '../../shared/models/profile.model';

@Injectable({
  providedIn: 'root',
})
export class IdentityContextService {
  readonly userProfile = signal<UserProfile | null>(null);
  readonly lastSyncedAt = signal<Date | null>(null);

  readonly isAuthenticated = computed(() => this.userProfile() !== null);
  readonly active = computed(() => this.userProfile()?.active !== false);
  readonly displayName = computed(() => {
    const profile = this.userProfile();
    if (!profile) return '';
    return profile.displayName?.trim() || profile.accountName || '';
  });
  readonly accountName = computed(() => this.userProfile()?.accountName ?? '');
  readonly avatarUrl = computed(() => this.userProfile()?.avatarUrl || null);
  readonly roles = computed<RoleSummary[]>(() =>
    normalizeRoleSummaries(this.userProfile()?.roles),
  );
  readonly roleCodes = computed<string[]>(() => this.roles().map((role) => role.code));
  readonly primaryRole = computed<RoleSummary | null>(() => {
    const roles = this.roles();
    if (roles.length === 0) return null;
    const priority = ['SUPER_ADMIN', 'ADMIN', 'OPERATIONS'];
    for (const code of priority) {
      const match = roles.find((role) => role.code.toUpperCase() === code);
      if (match) return match;
    }
    return roles[0];
  });
  readonly isSuperAdmin = computed(() =>
    this.roleCodes().some((code) => code.toUpperCase() === 'SUPER_ADMIN'),
  );
  /**
   * Normalized permission codes. `null` means the backend profile payload did
   * not include permissions at all (older backend / partial response) and the
   * UI falls back to optimistic visibility while the backend remains the
   * authority. An empty array means "known: no permissions".
   */
  readonly permissions = computed<string[] | null>(() => {
    const raw = this.userProfile()?.permissions;
    return Array.isArray(raw) ? normalizePermissionCodes(raw) : null;
  });
  readonly permissionsKnown = computed(() => this.permissions() !== null);

  setProfile(profile: UserProfile): void {
    this.userProfile.set(profile);
    this.lastSyncedAt.set(new Date());
  }

  clearProfile(): void {
    this.userProfile.set(null);
    this.lastSyncedAt.set(null);
  }

  hasRole(roleCode: string): boolean {
    const target = roleCode.trim().toUpperCase();
    return this.roleCodes().some((code) => code.toUpperCase() === target);
  }

  /**
   * Permission check used for UI affordances. SUPER_ADMIN always passes;
   * wildcard grants (`*`, `USER:*`) are honoured. Backend still enforces all
   * authorization rules.
   */
  can(permission: string | string[], mode: 'any' | 'all' = 'any'): boolean {
    if (!this.userProfile()) return false;
    if (this.isSuperAdmin()) return true;
    const granted = this.permissions();
    if (granted === null) return true;

    const required = (Array.isArray(permission) ? permission : [permission])
      .map((item) => item.trim().toUpperCase())
      .filter(Boolean);
    if (required.length === 0) return true;

    const normalized = new Set(granted.map((item) => item.trim().toUpperCase()));
    const matches = (code: string): boolean => {
      if (normalized.has('*') || normalized.has(code)) return true;
      const [resource] = code.split(':');
      return resource !== undefined && normalized.has(`${resource}:*`);
    };
    return mode === 'all' ? required.every(matches) : required.some(matches);
  }
}
