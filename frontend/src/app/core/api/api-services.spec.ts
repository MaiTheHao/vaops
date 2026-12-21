import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AppConfigService } from '../services/app-config.service';
import { UserApiService } from './user.api.service';
import { RoleApiService } from './role.api.service';
import { PermissionApiService } from './permission.api.service';
import { DashboardApiService } from './dashboard.api.service';

const rawUser = {
  id: 'u-1',
  accountName: 'jane',
  displayName: 'Jane Doe',
  avatarUrl: '',
  active: true,
  roles: [{ id: 'r-1', code: 'ADMIN', description: 'Administrator' }],
  lastLoginAt: null,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-02T00:00:00Z',
};

const rawPermission = {
  id: 'p-1',
  code: 'USER:READ',
  resource: 'USER',
  action: 'READ',
  description: 'Read users',
  active: true,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-02T00:00:00Z',
};

const rawRole = {
  id: 'r-1',
  code: 'ADMIN',
  description: 'Administrator',
  active: true,
  permissions: [rawPermission],
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-02T00:00:00Z',
};

describe('IAM API services', () => {
  let http: HttpTestingController;
  let users: UserApiService;
  let roles: RoleApiService;
  let permissions: PermissionApiService;
  let dashboard: DashboardApiService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AppConfigService, useValue: { apiUrl: () => '/api' } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    users = TestBed.inject(UserApiService);
    roles = TestBed.inject(RoleApiService);
    permissions = TestBed.inject(PermissionApiService);
    dashboard = TestBed.inject(DashboardApiService);
  });

  afterEach(() => http.verify());

  it('searches users with filters, paging, sorting and credentials', () => {
    let result: unknown;
    users
      .searchUsers({
        keyword: 'jane',
        isActive: false,
        page: 2,
        size: 10,
        sortBy: 'createdAt',
        sortDirection: 'DESC',
      })
      .subscribe((page) => (result = page));

    const req = http.expectOne(
      (request) =>
        request.url === '/api/v1/iam/users' &&
        request.params.get('keyword') === 'jane' &&
        request.params.get('isActive') === 'false' &&
        request.params.get('page') === '2' &&
        request.params.get('size') === '10' &&
        request.params.get('sortBy') === 'createdAt' &&
        request.params.get('sortDirection') === 'DESC',
    );
    expect(req.request.method).toBe('GET');
    expect(req.request.withCredentials).toBe(true);

    req.flush({
      content: [rawUser],
      page: 2,
      size: 10,
      totalElements: 21,
      totalPages: 3,
      hasNext: true,
      hasPrevious: true,
    });

    const page = result as {
      content: Array<{ avatarUrl: string | null; roles: Array<{ code: string }> }>;
      totalElements: number;
    };
    expect(page.totalElements).toBe(21);
    expect(page.content[0].avatarUrl).toBeNull();
    expect(page.content[0].roles[0].code).toBe('ADMIN');
  });

  it('omits blank search filters', () => {
    users.searchUsers({ keyword: '   ', isActive: null, page: 0, size: 20 }).subscribe();
    const req = http.expectOne(
      (request) => request.url === '/api/v1/iam/users' && !request.params.has('keyword'),
    );
    expect(req.request.params.has('isActive')).toBe(false);
    req.flush({
      content: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
      hasNext: false,
      hasPrevious: false,
    });
  });

  it('creates users with the agreed payload', () => {
    let createdId: string | undefined;
    users
      .createUser({
        accountName: 'jane',
        password: 'P@ssw0rd123',
        displayName: 'Jane Doe',
        avatarUrl: '',
        roleIds: ['r-1'],
        active: true,
      })
      .subscribe((user) => (createdId = user.id));

    const req = http.expectOne('/api/v1/iam/users');
    expect(req.request.method).toBe('POST');
    expect(req.request.withCredentials).toBe(true);
    expect(req.request.body).toEqual({
      accountName: 'jane',
      password: 'P@ssw0rd123',
      displayName: 'Jane Doe',
      avatarUrl: '',
      roleIds: ['r-1'],
      active: true,
    });
    req.flush(rawUser);
    expect(createdId).toBe('u-1');
  });

  it('updates, toggles status and deletes users', () => {
    users.updateUser('u-1', { displayName: 'Jane', avatarUrl: '' }).subscribe();
    const put = http.expectOne('/api/v1/iam/users/u-1');
    expect(put.request.method).toBe('PUT');
    expect(put.request.body).toEqual({ displayName: 'Jane', avatarUrl: '' });
    put.flush(rawUser);

    users.toggleUserStatus('u-1', false).subscribe();
    const patch = http.expectOne('/api/v1/iam/users/u-1/status');
    expect(patch.request.method).toBe('PATCH');
    expect(patch.request.body).toEqual({ active: false });
    patch.flush(null, { status: 204, statusText: 'No Content' });

    users.deleteUser('u-1').subscribe();
    const del = http.expectOne('/api/v1/iam/users/u-1');
    expect(del.request.method).toBe('DELETE');
    del.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('assigns and revokes user roles including DELETE bodies', () => {
    users.assignRoles('u-1', ['r-1']).subscribe();
    const assign = http.expectOne('/api/v1/iam/users/u-1/roles');
    expect(assign.request.method).toBe('POST');
    expect(assign.request.body).toEqual({ roleIds: ['r-1'] });
    assign.flush(null, { status: 204, statusText: 'No Content' });

    users.revokeRoles('u-1', ['r-2']).subscribe();
    const revoke = http.expectOne('/api/v1/iam/users/u-1/roles');
    expect(revoke.request.method).toBe('DELETE');
    expect(revoke.request.body).toEqual({ roleIds: ['r-2'] });
    revoke.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('loads user roles and user details', () => {
    let codes: string[] = [];
    users.getUserRoles('u-1').subscribe((items) => (codes = items.map((item) => item.code)));
    http
      .expectOne('/api/v1/iam/users/u-1/roles')
      .flush([{ id: 'r-1', code: 'ADMIN', description: 'Administrator' }]);
    expect(codes).toEqual(['ADMIN']);

    let displayName: string | null = null;
    users.getUser('u-1').subscribe((user) => (displayName = user.displayName));
    http.expectOne('/api/v1/iam/users/u-1').flush(rawUser);
    expect(displayName).toBe('Jane Doe');
  });

  it('searches roles with default sorting and loads all roles', () => {
    let total = 0;
    roles.searchRoles({ page: 0, size: 10 }).subscribe((page) => (total = page.totalElements));
    const req = http.expectOne(
      (request) =>
        request.url === '/api/v1/iam/roles' &&
        request.params.get('sortBy') === 'code' &&
        request.params.get('sortDirection') === 'ASC',
    );
    req.flush({
      content: [rawRole],
      page: 0,
      size: 10,
      totalElements: 5,
      totalPages: 1,
      hasNext: false,
      hasPrevious: false,
    });
    expect(total).toBe(5);

    let allCount = 0;
    roles.listAllRoles().subscribe((items) => (allCount = items.length));
    http.expectOne('/api/v1/iam/roles/all').flush([rawRole]);
    expect(allCount).toBe(1);
  });

  it('creates, updates and deletes roles', () => {
    roles.createRole({ code: 'OPS', description: 'Operations' }).subscribe();
    const create = http.expectOne('/api/v1/iam/roles');
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual({ code: 'OPS', description: 'Operations' });
    create.flush({ ...rawRole, code: 'OPS' });

    roles.updateRole('r-1', { code: 'OPS', description: '' }).subscribe();
    const update = http.expectOne('/api/v1/iam/roles/r-1');
    expect(update.request.method).toBe('PUT');
    expect(update.request.body).toEqual({ code: 'OPS', description: '' });
    update.flush({ ...rawRole, code: 'OPS' });

    roles.deleteRole('r-1').subscribe();
    const del = http.expectOne('/api/v1/iam/roles/r-1');
    expect(del.request.method).toBe('DELETE');
    del.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('assigns and revokes role permissions', () => {
    roles.assignPermissions('r-1', ['p-1']).subscribe();
    const assign = http.expectOne('/api/v1/iam/roles/r-1/permissions');
    expect(assign.request.method).toBe('POST');
    expect(assign.request.body).toEqual({ permissionIds: ['p-1'] });
    assign.flush(null, { status: 204, statusText: 'No Content' });

    roles.revokePermissions('r-1', ['p-2']).subscribe();
    const revoke = http.expectOne('/api/v1/iam/roles/r-1/permissions');
    expect(revoke.request.method).toBe('DELETE');
    expect(revoke.request.body).toEqual({ permissionIds: ['p-2'] });
    revoke.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('searches permissions with filters and loads all permissions', () => {
    permissions
      .searchPermissions({
        keyword: 'read',
        resource: 'USER',
        action: 'READ',
        page: 1,
        size: 10,
      })
      .subscribe();

    const req = http.expectOne(
      (request) =>
        request.url === '/api/v1/iam/permissions' &&
        request.params.get('keyword') === 'read' &&
        request.params.get('resource') === 'USER' &&
        request.params.get('action') === 'READ' &&
        request.params.get('page') === '1' &&
        request.params.get('size') === '10' &&
        request.params.get('sortBy') === 'resource' &&
        request.params.get('sortDirection') === 'ASC',
    );
    expect(req.request.withCredentials).toBe(true);
    req.flush({
      content: [rawPermission],
      page: 1,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      hasNext: false,
      hasPrevious: true,
    });

    let all: unknown[] = [];
    permissions.listAllPermissions().subscribe((items) => (all = items));
    http.expectOne('/api/v1/iam/permissions/all').flush([rawPermission]);
    expect(all).toHaveLength(1);
  });

  it('creates, updates and deletes permissions', () => {
    permissions.createPermission({ resource: 'USER', action: 'READ' }).subscribe();
    const create = http.expectOne('/api/v1/iam/permissions');
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual({ resource: 'USER', action: 'READ' });
    create.flush(rawPermission);

    permissions
      .updatePermission('p-1', { resource: 'USER', action: 'WRITE', description: 'Write' })
      .subscribe();
    const update = http.expectOne('/api/v1/iam/permissions/p-1');
    expect(update.request.method).toBe('PUT');
    expect(update.request.body).toEqual({
      resource: 'USER',
      action: 'WRITE',
      description: 'Write',
    });
    update.flush({ ...rawPermission, action: 'WRITE', code: 'USER:WRITE' });

    permissions.deletePermission('p-1').subscribe();
    const del = http.expectOne('/api/v1/iam/permissions/p-1');
    expect(del.request.method).toBe('DELETE');
    del.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('loads and maps the dashboard summary', () => {
    let summary: unknown;
    dashboard.getSummary().subscribe((value) => (summary = value));

    const req = http.expectOne('/api/v1/iam/dashboard/summary');
    expect(req.request.method).toBe('GET');
    expect(req.request.withCredentials).toBe(true);
    req.flush({
      userStats: { total: 20, active: 18, inactive: 2 },
      roleCount: 4,
      permissionCount: 27,
      roleDistribution: [
        {
          roleId: 'r-1',
          roleCode: 'ADMIN',
          roleName: 'Administrator',
          userCount: 3,
          percentage: 15.0,
        },
      ],
      recentUsers: [rawUser],
      recentLogins: [{ ...rawUser, lastLoginAt: '2026-12-19T10:00:00Z' }],
    });

    const value = summary as {
      userStats: { total: number; active: number; inactive: number };
      roleCount: number;
      permissionCount: number;
      roleDistribution: Array<{ roleCode: string; percentage: number }>;
      recentUsers: Array<{ avatarUrl: string | null; roles: Array<{ code: string }> }>;
      recentLogins: Array<{ lastLoginAt: string | null }>;
    };
    expect(value.userStats).toEqual({ total: 20, active: 18, inactive: 2 });
    expect(value.roleCount).toBe(4);
    expect(value.permissionCount).toBe(27);
    expect(value.roleDistribution[0].roleCode).toBe('ADMIN');
    expect(value.recentUsers[0].avatarUrl).toBeNull();
    expect(value.recentLogins[0].lastLoginAt).toBe('2026-12-19T10:00:00Z');
  });
});
