import type { RoleSummary } from '../../shared/models/profile.model';

export function normalizeRoleSummaries(
  roles: ReadonlyArray<RoleSummary | string> | null | undefined,
): RoleSummary[] {
  if (!Array.isArray(roles)) return [];
  const result: RoleSummary[] = [];
  const seen = new Set<string>();
  for (const role of roles) {
    const code = (typeof role === 'string' ? role : role?.code ?? '').trim();
    if (!code) continue;
    const key = code.toUpperCase();
    if (seen.has(key)) continue;
    seen.add(key);
    result.push(
      typeof role === 'string'
        ? { id: '', code }
        : { id: role.id ?? '', code, description: role.description ?? null },
    );
  }
  return result;
}

export function normalizePermissionCodes(
  permissions: ReadonlyArray<
    string | { code?: string | null; resource?: string; action?: string }
  > | null | undefined,
): string[] {
  if (!Array.isArray(permissions)) return [];
  const codes = new Set<string>();
  for (const permission of permissions) {
    if (typeof permission === 'string') {
      const code = permission.trim();
      if (code) codes.add(code);
      continue;
    }
    if (!permission) continue;
    const code = (
      permission.code ?? `${permission.resource ?? ''}:${permission.action ?? ''}`
    ).trim();
    if (code && code !== ':') codes.add(code);
  }
  return [...codes];
}
