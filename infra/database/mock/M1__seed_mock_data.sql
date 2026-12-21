-- ============================================================
-- M1__seed_mock_data.sql
-- MOCK-ONLY seed for VAOPS IAM System (PostgreSQL 17)
--
-- Applied ONLY by backend/scripts/run_mock.py. This file is NOT
-- in infra/database/migrations and must never be applied to a
-- production database (it creates known-password accounts).
--
-- Prerequisite: Flyway migrations V1..V5 (catalogue roles and
-- permissions) have already been applied.
--
-- Contents:
--   1. 21 mock users: 20 live (18 active, 2 inactive) + 1
--      soft-deleted former employee
--   2. user_roles for every seeded user
--
-- Demo accounts (bcrypt cost 10, prefix "$2a$"):
--   admin      / Admin@123     / SUPER_ADMIN
--   manager    / Manager@123   / ADMIN
--   operator   / Operator@123  / OPERATIONS
--   user       / User@123      / USER
--
-- All other mock accounts (including the soft-deleted
-- cuu.nhanvien) use password: User@123
--   * ngoc.tran        -> ADMIN
--   * phuc.le, lananh.vu, huy.dang, oanh.bui, thanh.do
--                      -> OPERATIONS
--   * remaining live users -> USER
--
-- Inactive accounts: han.ly, khoa.mai (USER)
-- Live role distribution: SUPER_ADMIN 1, ADMIN 2,
--   OPERATIONS 6, USER 11 (plus 1 soft-deleted USER)
-- ============================================================

-- -----------------------------------------------------------
-- 1. Seed 21 mock users
--    (20 live: 18 active / 2 inactive, + 1 soft-deleted)
-- -----------------------------------------------------------
INSERT INTO users (
    id, account_name, password_hash, display_name, avatar_url,
    failed_login_count, locked_until, last_login_at,
    is_active, deleted_at, deleted_by,
    created_at, updated_at, created_by, updated_by
)
VALUES
    -- Demo accounts
    ('c0000000-0000-0000-0000-000000000001', 'admin',
     '{bcrypt}$2a$10$Eg6B5bALJt2C33ODkmGniuBzVavBbEepYd8hAzti5iT9DPbrLXMl.',
     'Quản trị viên',
     'https://api.dicebear.com/9.x/initials/svg?seed=admin',
     0, NULL, NOW() - INTERVAL '25 minutes',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '400 days', NOW() - INTERVAL '400 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000002', 'manager',
     '{bcrypt}$2a$10$/iN/ORtw/sagsjb17BRt3Oni93vTEktBuBUigqAlE.lG6WGIpjImi',
     'Trần Quốc Bảo',
     'https://api.dicebear.com/9.x/initials/svg?seed=manager',
     0, NULL, NOW() - INTERVAL '2 hours',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '380 days', NOW() - INTERVAL '380 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000003', 'operator',
     '{bcrypt}$2a$10$Avn9gAKrcPLUQ5Q4PxmJ7e7bYAYut2nOde0fN6vAimO64TzUy/oNe',
     'Lê Thị Thu Hằng',
     'https://api.dicebear.com/9.x/initials/svg?seed=operator',
     0, NULL, NOW() - INTERVAL '5 hours',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '360 days', NOW() - INTERVAL '360 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000004', 'user',
     '{bcrypt}$2a$10$ENdZ7mY.Mob6vKrr9uDhwer3NmIXd4qgKnrPI/djVUxPFzHHQeKnm',
     'Phạm Văn Đức',
     'https://api.dicebear.com/9.x/initials/svg?seed=user',
     0, NULL, NOW() - INTERVAL '1 day',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '350 days', NOW() - INTERVAL '350 days', NULL, NULL),

    -- Additional live accounts
    ('c0000000-0000-0000-0000-000000000005', 'ngoc.tran',
     '{bcrypt}$2a$10$TRC2R8w2MlU.n1Xb21V4wO40pqkIySj6XETfuNOCS6X2Kb424cepu',
     'Trần Thị Bích Ngọc',
     'https://api.dicebear.com/9.x/initials/svg?seed=ngoc.tran',
     0, NULL, NOW() - INTERVAL '4 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '340 days', NOW() - INTERVAL '340 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000006', 'phuc.le',
     '{bcrypt}$2a$10$jVdCl3JBYsJNchlgYfmmHefAvfmZK06gdXTUOa2efUFPid1fFesVK',
     'Lê Hoàng Phúc',
     'https://api.dicebear.com/9.x/initials/svg?seed=phuc.le',
     0, NULL, NOW() - INTERVAL '8 hours',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '330 days', NOW() - INTERVAL '330 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000007', 'lananh.vu',
     '{bcrypt}$2a$10$fqxOQKAEdysGKREJGH8rEeL0mjDdMJY3kd.4j/Wy7Pa5AWo6bmO.K',
     'Vũ Thị Lan Anh',
     'https://api.dicebear.com/9.x/initials/svg?seed=lananh.vu',
     0, NULL, NOW() - INTERVAL '15 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '320 days', NOW() - INTERVAL '320 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000008', 'huy.dang',
     '{bcrypt}$2a$10$rkhkmYHz61VaJ11TZy6wBerK6hfPc22JC2Fzcosdzi8QvWTcZL.WK',
     'Đặng Quốc Huy',
     'https://api.dicebear.com/9.x/initials/svg?seed=huy.dang',
     0, NULL, NOW() - INTERVAL '30 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '310 days', NOW() - INTERVAL '310 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000009', 'oanh.bui',
     '{bcrypt}$2a$10$JcS/rpDmMe1Z.BIKZ4u6fubQvjG33vu7qMGcKjmJan/WvBOheujwe',
     'Bùi Thị Kim Oanh',
     'https://api.dicebear.com/9.x/initials/svg?seed=oanh.bui',
     0, NULL, NOW() - INTERVAL '3 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '300 days', NOW() - INTERVAL '300 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000010', 'thanh.do',
     '{bcrypt}$2a$10$NhjHeHI67swTYZH7kAyLSe/VnTu3picQouYnI65qIaps7imNWE0jW',
     'Đỗ Văn Thành',
     'https://api.dicebear.com/9.x/initials/svg?seed=thanh.do',
     0, NULL, NOW() - INTERVAL '20 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '290 days', NOW() - INTERVAL '290 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000011', 'an.nguyen',
     '{bcrypt}$2a$10$Nvwz2/crKMohHzjS4jQeS.2v6WWZ8IdqBrK7Up/DPXcgaAKUabYTW',
     'Nguyễn Văn An',
     NULL,
     0, NULL, NULL,
     TRUE, NULL, NULL,
     NOW() - INTERVAL '280 days', NOW() - INTERVAL '280 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000012', 'trang.ngo',
     '{bcrypt}$2a$10$lAzqNMIkUwecBaRx.f3p4ubndO/oqGVYggF/HFJ71TXixjOsSdyHy',
     'Ngô Thị Thu Trang',
     'https://api.dicebear.com/9.x/initials/svg?seed=trang.ngo',
     0, NULL, NOW() - INTERVAL '6 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '270 days', NOW() - INTERVAL '270 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000013', 'son.duong',
     '{bcrypt}$2a$10$h1ihDJNP2ZyR57ZDKC4Zx.bjilK6Ka9oRqlQ1gciBvasbeRNl18v2',
     'Dương Hồng Sơn',
     NULL,
     0, NULL, NOW() - INTERVAL '2 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '260 days', NOW() - INTERVAL '260 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000014', 'han.ly',
     '{bcrypt}$2a$10$v1XKxH.T/2HmJwHnO4ElBe8ssBCJXTVJy5.qHj3gQvbY8Cn11/2Bu',
     'Lý Thị Ngọc Hân',
     NULL,
     0, NULL, NOW() - INTERVAL '90 days',
     FALSE, NULL, NULL,
     NOW() - INTERVAL '250 days', NOW() - INTERVAL '250 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000015', 'anh.trinh',
     '{bcrypt}$2a$10$xS4sgHHbG./KEn7oZN5S8Oo5/7AcmxG9RI8NbBMmXs9SwTYltTGsS',
     'Trịnh Đức Anh',
     'https://api.dicebear.com/9.x/initials/svg?seed=anh.trinh',
     0, NULL, NOW() - INTERVAL '50 minutes',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '20 days', NOW() - INTERVAL '20 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000016', 'thu.phan',
     '{bcrypt}$2a$10$3KX7SjgIP7HKAKxJ/BMVzOlV2UWtZj.vAJCkjWhzvrNm8hKJzk8Su',
     'Phan Thị Minh Thư',
     NULL,
     0, NULL, NULL,
     TRUE, NULL, NULL,
     NOW() - INTERVAL '45 days', NOW() - INTERVAL '45 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000017', 'hung.cao',
     '{bcrypt}$2a$10$UsCz5APgaU3qv2cVPc9kHeXxZ17RHoplXabirJxUuarkGUM9YO/4O',
     'Cao Văn Hùng',
     'https://api.dicebear.com/9.x/initials/svg?seed=hung.cao',
     0, NULL, NOW() - INTERVAL '10 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '60 days', NOW() - INTERVAL '60 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000018', 'giang.dinh',
     '{bcrypt}$2a$10$aFmHzCZmS95RNAyWqlb5DOHYiAO2.wDsd.ytoFoDWER7WsbEHgfYW',
     'Đinh Thị Hương Giang',
     'https://api.dicebear.com/9.x/initials/svg?seed=giang.dinh',
     0, NULL, NOW() - INTERVAL '4 hours',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '12 days', NOW() - INTERVAL '12 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000019', 'khoa.mai',
     '{bcrypt}$2a$10$JRy30795gv8omv4ZhXqRoOzb6vIEXfi.Zp5v58TApj9P5UDUVG1t2',
     'Mai Đăng Khoa',
     NULL,
     0, NULL, NULL,
     FALSE, NULL, NULL,
     NOW() - INTERVAL '30 days', NOW() - INTERVAL '30 days', NULL, NULL),

    ('c0000000-0000-0000-0000-000000000020', 'linh.ho',
     '{bcrypt}$2a$10$BgrEfQK6WrncfsxAis/et.IsUt7mU7B2A7TvyKWasD8ziw1btszi.',
     'Hoàng Thị Mỹ Linh',
     'https://api.dicebear.com/9.x/initials/svg?seed=linh.ho',
     0, NULL, NOW() - INTERVAL '45 days',
     TRUE, NULL, NULL,
     NOW() - INTERVAL '4 days', NOW() - INTERVAL '4 days', NULL, NULL),

    -- Soft-deleted former employee
    ('c0000000-0000-0000-0000-000000000021', 'cuu.nhanvien',
     '{bcrypt}$2a$10$XTvc6lhTjhLANpAzCP3dk.8urLAZ7i6LEVFXLPrgmHOU7QZJdZpNO',
     'Nguyễn Văn Cựu',
     NULL,
     0, NULL, NULL,
     TRUE, NOW() - INTERVAL '60 days', NULL,
     NOW() - INTERVAL '200 days', NOW() - INTERVAL '200 days', NULL, NULL)
ON CONFLICT (account_name) DO NOTHING;

-- -----------------------------------------------------------
-- 2. Assign roles to seeded users (user_roles)
--    assigned_at = user's created_at, assigned_by = admin
-- -----------------------------------------------------------

-- Admin first (assigned_by references admin user)
INSERT INTO user_roles (user_id, role_id, assigned_at, assigned_by, revoked_at, revoked_by)
SELECT u.id, r.id, u.created_at,
       'c0000000-0000-0000-0000-000000000001', NULL, NULL
FROM users u
JOIN roles r ON r.code = 'SUPER_ADMIN'
WHERE u.id = 'c0000000-0000-0000-0000-000000000001'
ON CONFLICT (user_id, role_id) DO NOTHING;

-- Remaining users
INSERT INTO user_roles (user_id, role_id, assigned_at, assigned_by, revoked_at, revoked_by)
SELECT u.id, r.id, u.created_at,
       'c0000000-0000-0000-0000-000000000001', NULL, NULL
FROM (VALUES
    ('c0000000-0000-0000-0000-000000000002', 'ADMIN'),
    ('c0000000-0000-0000-0000-000000000003', 'OPERATIONS'),
    ('c0000000-0000-0000-0000-000000000004', 'USER'),
    ('c0000000-0000-0000-0000-000000000005', 'ADMIN'),
    ('c0000000-0000-0000-0000-000000000006', 'OPERATIONS'),
    ('c0000000-0000-0000-0000-000000000007', 'OPERATIONS'),
    ('c0000000-0000-0000-0000-000000000008', 'OPERATIONS'),
    ('c0000000-0000-0000-0000-000000000009', 'OPERATIONS'),
    ('c0000000-0000-0000-0000-000000000010', 'OPERATIONS'),
    ('c0000000-0000-0000-0000-000000000011', 'USER'),
    ('c0000000-0000-0000-0000-000000000012', 'USER'),
    ('c0000000-0000-0000-0000-000000000013', 'USER'),
    ('c0000000-0000-0000-0000-000000000014', 'USER'),
    ('c0000000-0000-0000-0000-000000000015', 'USER'),
    ('c0000000-0000-0000-0000-000000000016', 'USER'),
    ('c0000000-0000-0000-0000-000000000017', 'USER'),
    ('c0000000-0000-0000-0000-000000000018', 'USER'),
    ('c0000000-0000-0000-0000-000000000019', 'USER'),
    ('c0000000-0000-0000-0000-000000000020', 'USER'),
    ('c0000000-0000-0000-0000-000000000021', 'USER')
) AS mapping (user_id, role_code)
JOIN users u ON u.id = mapping.user_id::UUID
JOIN roles r ON r.code = mapping.role_code
ON CONFLICT (user_id, role_id) DO NOTHING;
