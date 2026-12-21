-- ============================================================
-- V5__seed_catalogue_data.sql
-- Catalogue data for VAOPS IAM System (PostgreSQL 17 / Flyway)
--
-- Production-safe: roles, permissions and role-permission grants
-- only. NO users, passwords or password hashes are seeded here.
--
-- Contents:
--   1. OPERATIONS role
--   2. 10 additional permissions (DASHBOARD, REPORT, ORDER,
--      WORK_ITEM, ATTACHMENT) -> 27 permissions total
--   3. Explicit role_permissions for SUPER_ADMIN, ADMIN,
--      OPERATIONS, USER, plus DASHBOARD:READ for every existing
--      role so existing sessions keep working on /home after
--      DashboardController enforces DASHBOARD:READ.
--
-- Mock/demo users live in infra/database/mock/ and are applied
-- only by backend/scripts/run_mock.py (never by production Flyway).
-- ============================================================

-- -----------------------------------------------------------
-- 1. Add OPERATIONS role
-- -----------------------------------------------------------
INSERT INTO roles (id, code, description, is_active, version, created_at, updated_at)
VALUES
    ('a0000000-0000-0000-0000-000000000004', 'OPERATIONS', 'Operations staff with order and work-item management access', TRUE, 0, NOW(), NOW())
ON CONFLICT (code) DO NOTHING;

-- -----------------------------------------------------------
-- 2. Add 10 permissions (unique ids ...0041 .. ...004a)
-- -----------------------------------------------------------
INSERT INTO permissions (id, resource, action, description, is_active, created_at, updated_at)
VALUES
    ('b0000000-0000-0000-0000-000000000041', 'DASHBOARD', 'READ', 'View home dashboard summary', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000042', 'REPORT', 'READ', 'View operational reports', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000043', 'REPORT', 'EXPORT', 'Export operational reports', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000044', 'ORDER', 'READ', 'View customer orders', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000045', 'ORDER', 'CREATE', 'Create customer orders', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000046', 'ORDER', 'UPDATE', 'Update customer orders', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000047', 'ORDER', 'DELETE', 'Delete customer orders', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000048', 'WORK_ITEM', 'READ', 'View order work items', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-000000000049', 'WORK_ITEM', 'UPDATE', 'Update order work items', TRUE, NOW(), NOW()),
    ('b0000000-0000-0000-0000-00000000004a', 'ATTACHMENT', 'READ', 'Download order attachments', TRUE, NOW(), NOW())
ON CONFLICT (resource, action) DO NOTHING;

-- -----------------------------------------------------------
-- 3. Explicit role_permissions mapping
-- -----------------------------------------------------------

-- SUPER_ADMIN & ADMIN: every permission
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code IN ('SUPER_ADMIN', 'ADMIN')
  AND r.deleted_at IS NULL
  AND p.deleted_at IS NULL
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- Every existing role gets DASHBOARD:READ (the landing page calls
-- /dashboard/summary; custom roles created before this permission
-- existed must not suddenly receive 403 on login).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE p.resource = 'DASHBOARD'
  AND p.action = 'READ'
  AND r.deleted_at IS NULL
  AND p.deleted_at IS NULL
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- OPERATIONS: 12 permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p
  ON (p.resource, p.action) IN (
      ('DASHBOARD', 'READ'),
      ('PROFILE', 'READ'),
      ('PROFILE', 'UPDATE'),
      ('REPORT', 'READ'),
      ('REPORT', 'EXPORT'),
      ('ORDER', 'READ'),
      ('ORDER', 'CREATE'),
      ('ORDER', 'UPDATE'),
      ('ORDER', 'DELETE'),
      ('WORK_ITEM', 'READ'),
      ('WORK_ITEM', 'UPDATE'),
      ('ATTACHMENT', 'READ')
  )
WHERE r.code = 'OPERATIONS'
  AND r.deleted_at IS NULL
  AND p.deleted_at IS NULL
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- USER: profile permissions + dashboard
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p
  ON (p.resource, p.action) IN (
      ('PROFILE', 'READ'),
      ('PROFILE', 'UPDATE'),
      ('PROFILE', 'DELETE'),
      ('DASHBOARD', 'READ')
  )
WHERE r.code = 'USER'
  AND r.deleted_at IS NULL
  AND p.deleted_at IS NULL
ON CONFLICT (role_id, permission_id) DO NOTHING;
