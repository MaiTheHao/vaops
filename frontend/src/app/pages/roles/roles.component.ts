import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { toObservable, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import {
  LucideCircleAlert,
  LucideKeyRound,
  LucideListChecks,
  LucideLoaderCircle,
  LucidePencil,
  LucidePlus,
  LucideRefreshCw,
  LucideSearch,
  LucideTrash2,
  LucideX,
} from '@lucide/angular';
import {
  Observable,
  Subject,
  catchError,
  debounceTime,
  distinctUntilChanged,
  finalize,
  forkJoin,
  map,
  of,
  switchMap,
  tap,
} from 'rxjs';
import { RoleApiService } from '../../core/api/role.api.service';
import { PermissionApiService } from '../../core/api/permission.api.service';
import { IdentityContextService } from '../../core/context/identity-context.service';
import { LanguageService } from '../../core/services/language.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { DialogFactoryService } from '../../shared/components/dialogs/dialog-factory.service';
import { PageHeaderComponent } from '../../shared/components/ui/page-header.component';
import { EmptyStateComponent } from '../../shared/components/ui/empty-state.component';
import { PaginationComponent } from '../../shared/components/ui/pagination.component';
import { ModalComponent } from '../../shared/components/modal/modal.component';
import { AppDatePipe } from '../../shared/pipes/date-time.pipe';
import { PageDto } from '../../shared/models/page.model';
import { PermissionDto, RoleDto } from '../../shared/models/role.model';
import {
  roleBadgeClass as resolveRoleBadgeClass,
  statusDotClass as resolveStatusDotClass,
  statusPillClass as resolveStatusPillClass,
} from '../../shared/utils/badge.util';
import {
  diffPermissionSelection,
  groupPermissions,
  validateRoleForm,
} from './role-form.util';

type RoleStatusFilter = 'all' | 'active' | 'inactive';
type RoleSortKey = 'codeAsc' | 'codeDesc' | 'newest';

type RoleLoadResult =
  | { ok: true; page: PageDto<RoleDto> }
  | { ok: false };

const SORT_PARAMS: Record<RoleSortKey, { sortBy: string; sortDirection: 'ASC' | 'DESC' }> = {
  codeAsc: { sortBy: 'code', sortDirection: 'ASC' },
  codeDesc: { sortBy: 'code', sortDirection: 'DESC' },
  newest: { sortBy: 'createdAt', sortDirection: 'DESC' },
};

@Component({
  selector: 'app-roles',
  standalone: true,
  imports: [
    FormsModule,
    TranslatePipe,
    LucideCircleAlert,
    LucideKeyRound,
    LucideListChecks,
    LucideLoaderCircle,
    LucidePencil,
    LucidePlus,
    LucideRefreshCw,
    LucideSearch,
    LucideTrash2,
    LucideX,
    PageHeaderComponent,
    EmptyStateComponent,
    PaginationComponent,
    ModalComponent,
    AppDatePipe,
  ],
  templateUrl: './roles.component.html',
})
export class RolesComponent {
  private readonly roleApi = inject(RoleApiService);
  private readonly permissionApi = inject(PermissionApiService);
  private readonly identity = inject(IdentityContextService);
  readonly language = inject(LanguageService);
  private readonly toast = inject(ToastService);
  private readonly dialog = inject(DialogFactoryService);
  private readonly destroyRef = inject(DestroyRef);

  readonly pageSize = 10;
  readonly skeletonRows = [0, 1, 2, 3, 4];
  readonly skeletonCells = [0, 1, 2, 3, 4, 5];

  // Permissions for UI affordances.
  readonly canCreate = computed(() => this.identity.can('ROLE:CREATE'));
  readonly canUpdate = computed(() => this.identity.can('ROLE:UPDATE'));
  readonly canDelete = computed(() => this.identity.can('ROLE:DELETE'));
  readonly canManagePermissions = computed(() =>
    this.identity.can('ROLE:MANAGE_PERMISSION'),
  );

  // List state.
  readonly keyword = signal('');
  private readonly debouncedKeyword = signal('');
  private readonly keywordChanges$ = new Subject<string>();
  readonly statusFilter = signal<RoleStatusFilter>('all');
  readonly sortKey = signal<RoleSortKey>('codeAsc');
  readonly page = signal(0);
  readonly refreshTick = signal(0);
  readonly loading = signal(true);
  readonly loadError = signal(false);
  readonly roles = signal<RoleDto[]>([]);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);

  readonly hasActiveFilters = computed(
    () =>
      this.keyword().trim().length > 0 ||
      this.debouncedKeyword().length > 0 ||
      this.statusFilter() !== 'all' ||
      this.sortKey() !== 'codeAsc',
  );

  private readonly query = computed(() => ({
    keyword: this.debouncedKeyword(),
    isActive: this.statusFilter() === 'all' ? null : this.statusFilter() === 'active',
    sortKey: this.sortKey(),
    page: this.page(),
    refreshTick: this.refreshTick(),
  }));

  // Create / edit form state.
  readonly formOpen = signal(false);
  readonly editingRole = signal<RoleDto | null>(null);
  readonly code = signal('');
  readonly description = signal('');
  readonly formSubmitted = signal(false);
  readonly formSaving = signal(false);
  readonly touchedCode = signal(false);
  readonly touchedDescription = signal(false);

  readonly formTitle = computed(() =>
    this.language.translate(
      this.editingRole() ? 'roles.form.editTitle' : 'roles.form.createTitle',
    ),
  );
  readonly formSubtitle = computed(() =>
    this.language.translate(
      this.editingRole() ? 'roles.form.editSubtitle' : 'roles.form.createSubtitle',
    ),
  );
  readonly formSubmitLabel = computed(() =>
    this.language.translate(
      this.formSaving()
        ? 'roles.form.submitting'
        : this.editingRole()
          ? 'roles.form.editSubmit'
          : 'roles.form.createSubmit',
    ),
  );
  private readonly formErrors = computed(() =>
    validateRoleForm({
      code: this.code().trim().toUpperCase(),
      description: this.description().trim(),
    }),
  );
  readonly codeError = computed<string | null>(() => {
    if (!this.touchedCode() && !this.formSubmitted()) return null;
    return this.formErrors().code ?? null;
  });
  readonly descriptionError = computed<string | null>(() => {
    if (!this.touchedDescription() && !this.formSubmitted()) return null;
    return this.formErrors().description ?? null;
  });

  // Permission matrix state.
  readonly matrixOpen = signal(false);
  readonly matrixRole = signal<RoleDto | null>(null);
  readonly matrixLoading = signal(false);
  readonly matrixError = signal(false);
  readonly matrixSearch = signal('');
  readonly allPermissions = signal<PermissionDto[]>([]);
  readonly originalPermissionIds = signal<string[]>([]);
  readonly selectedPermissionIds = signal<string[]>([]);
  readonly matrixSaving = signal(false);

  readonly matrixSubtitle = computed(() =>
    this.language.translate('roles.matrix.subtitle', {
      code: this.matrixRole()?.code ?? '',
    }),
  );
  readonly matrixSubmitLabel = computed(() =>
    this.language.translate(
      this.matrixSaving() ? 'roles.matrix.submitting' : 'roles.matrix.submit',
    ),
  );
  readonly filteredGroups = computed(() =>
    groupPermissions(this.allPermissions(), this.matrixSearch()),
  );
  readonly selectedSet = computed(() => new Set(this.selectedPermissionIds()));
  readonly filteredPermissionIds = computed<string[]>(() =>
    this.filteredGroups().flatMap((group) =>
      group.permissions.map((permission) => permission.id),
    ),
  );
  readonly selectedCount = computed(() => this.selectedPermissionIds().length);
  readonly totalCount = computed(() => this.allPermissions().length);
  readonly matrixDirty = computed(() => {
    const diff = diffPermissionSelection(
      this.originalPermissionIds(),
      this.selectedPermissionIds(),
    );
    return diff.toAdd.length > 0 || diff.toRemove.length > 0;
  });

  constructor() {
    this.keywordChanges$
      .pipe(
        debounceTime(350),
        map((value) => value.trim()),
        distinctUntilChanged(),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((value) => {
        this.debouncedKeyword.set(value);
        this.page.set(0);
      });

    toObservable(this.query)
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.loadError.set(false);
        }),
        switchMap((q) => {
          const sort = SORT_PARAMS[q.sortKey];
          return this.roleApi
            .searchRoles({
              keyword: q.keyword || undefined,
              isActive: q.isActive,
              page: q.page,
              size: this.pageSize,
              sortBy: sort.sortBy,
              sortDirection: sort.sortDirection,
            })
            .pipe(
              map((page): RoleLoadResult => ({ ok: true, page })),
              catchError(() => of<RoleLoadResult>({ ok: false })),
            );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.loading.set(false);
        if (result.ok) {
          const { content, totalElements, totalPages } = result.page;
          this.roles.set(content);
          this.totalElements.set(totalElements);
          this.totalPages.set(totalPages);
          if (this.page() >= totalPages && totalPages > 0) {
            this.page.set(totalPages - 1);
          }
        } else {
          this.loadError.set(true);
        }
      });
  }

  // ----- List handlers -----

  onKeywordChange(value: string): void {
    this.keyword.set(value);
    this.keywordChanges$.next(value);
  }

  onStatusFilterChange(value: RoleStatusFilter): void {
    this.statusFilter.set(value);
    this.page.set(0);
  }

  onSortChange(value: RoleSortKey): void {
    this.sortKey.set(value);
    this.page.set(0);
  }

  refresh(): void {
    this.refreshTick.update((tick) => tick + 1);
  }

  clearFilters(): void {
    this.keyword.set('');
    this.debouncedKeyword.set('');
    this.keywordChanges$.next('');
    this.statusFilter.set('all');
    this.sortKey.set('codeAsc');
    this.page.set(0);
  }

  // ----- Create / edit -----

  openCreate(): void {
    this.editingRole.set(null);
    this.code.set('');
    this.description.set('');
    this.resetFormState();
    this.formOpen.set(true);
  }

  openEdit(role: RoleDto): void {
    this.editingRole.set(role);
    this.code.set(role.code);
    this.description.set(role.description ?? '');
    this.resetFormState();
    this.formOpen.set(true);
  }

  closeForm(): void {
    this.formOpen.set(false);
    this.editingRole.set(null);
    this.formSubmitted.set(false);
    this.formSaving.set(false);
    this.touchedCode.set(false);
    this.touchedDescription.set(false);
  }

  onCodeBlur(): void {
    this.touchedCode.set(true);
    this.code.set(this.code().trim().toUpperCase());
  }

  onDescriptionBlur(): void {
    this.touchedDescription.set(true);
  }

  submitForm(): void {
    if (this.formSaving()) return;
    this.formSubmitted.set(true);
    const upperCode = this.code().trim().toUpperCase();
    const trimmedDescription = this.description().trim();
    const errors = validateRoleForm({
      code: upperCode,
      description: trimmedDescription,
    });
    if (errors.code || errors.description) return;

    const editing = this.editingRole();
    this.formSaving.set(true);

    const request$ = editing
      ? this.roleApi.updateRole(editing.id, {
          code: upperCode,
          description: trimmedDescription,
        })
      : this.roleApi.createRole({
          code: upperCode,
          description: trimmedDescription || undefined,
        });

    request$
      .pipe(
        finalize(() => this.formSaving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (result) => {
          const key = editing ? 'roles.form.editSuccess' : 'roles.form.createSuccess';
          this.toast.show(this.language.translate(key, { code: result.code }), {
            severity: 'success',
          });
          this.formSaving.set(false);
          this.closeForm();
          this.refreshTick.update((tick) => tick + 1);
        },
        error: () => {},
      });
  }

  // ----- Delete -----

  requestDelete(role: RoleDto): void {
    const title = this.language.translate('roles.delete.title');
    const message = this.language.translate('roles.delete.message', { code: role.code });
    const confirmText = this.language.translate('roles.delete.confirm');
    const cancelText = this.language.translate('roles.delete.cancel');
    this.dialog
      .open('confirm', title, message, { confirmText, cancelText })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((ok: boolean) => {
        if (ok) {
          this.deleteRole(role);
        }
      });
  }

  private deleteRole(role: RoleDto): void {
    this.roleApi
      .deleteRole(role.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
      next: () => {
        this.toast.show(
          this.language.translate('roles.delete.success', { code: role.code }),
          { severity: 'success' },
        );
        if (this.roles().length === 1 && this.page() > 0) {
          this.page.update((current) => current - 1);
        } else {
          this.refreshTick.update((tick) => tick + 1);
        }
      },
      error: () => {},
    });
  }

  // ----- Permission matrix -----

  openMatrix(role: RoleDto): void {
    this.matrixRole.set(role);
    this.matrixOpen.set(true);
    this.matrixSearch.set('');
    this.matrixError.set(false);
    this.matrixSaving.set(false);
    this.allPermissions.set([]);
    this.originalPermissionIds.set([]);
    this.selectedPermissionIds.set([]);
    this.loadMatrix(role);
  }

  retryMatrix(): void {
    const role = this.matrixRole();
    if (role) {
      this.loadMatrix(role);
    }
  }

  private loadMatrix(role: RoleDto): void {
    this.matrixLoading.set(true);
    this.matrixError.set(false);
    forkJoin({
      role: this.roleApi.getRole(role.id),
      permissions: this.permissionApi.listAllPermissions(),
    })
      .pipe(
        finalize(() => this.matrixLoading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ role: fresh, permissions }) => {
          this.allPermissions.set(permissions);
          const ids = fresh.permissions.map((permission) => permission.id).filter(Boolean);
          this.originalPermissionIds.set(ids);
          this.selectedPermissionIds.set([...ids]);
        },
        error: () => {
          this.matrixError.set(true);
        },
      });
  }

  closeMatrix(): void {
    if (this.matrixSaving()) return;
    this.matrixOpen.set(false);
    this.matrixRole.set(null);
  }

  isPermissionSelected(id: string): boolean {
    return this.selectedSet().has(id);
  }

  isGroupAllSelected(resource: string): boolean {
    const group = this.filteredGroups().find((item) => item.resource === resource);
    if (!group || group.permissions.length === 0) return false;
    return this.groupSelectedCount(resource) === group.permissions.length;
  }

  isGroupIndeterminate(resource: string): boolean {
    const group = this.filteredGroups().find((item) => item.resource === resource);
    if (!group || group.permissions.length === 0) return false;
    const count = this.groupSelectedCount(resource);
    return count > 0 && count < group.permissions.length;
  }

  groupSelectedCount(resource: string): number {
    const group = this.filteredGroups().find((item) => item.resource === resource);
    if (!group) return 0;
    const selected = this.selectedSet();
    return group.permissions.reduce(
      (count, permission) => count + (selected.has(permission.id) ? 1 : 0),
      0,
    );
  }

  togglePermission(id: string, checked: boolean): void {
    this.selectedPermissionIds.update((ids) => {
      const next = new Set(ids);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return Array.from(next);
    });
  }

  toggleGroup(resource: string, checked: boolean): void {
    const group = this.filteredGroups().find((item) => item.resource === resource);
    if (!group) return;
    const groupIds = group.permissions.map((permission) => permission.id);
    this.selectedPermissionIds.update((ids) => {
      const next = new Set(ids);
      for (const id of groupIds) {
        if (checked) {
          next.add(id);
        } else {
          next.delete(id);
        }
      }
      return Array.from(next);
    });
  }

  onPermissionCheckbox(id: string, event: Event): void {
    const checked = (event.target as HTMLInputElement).checked;
    this.togglePermission(id, checked);
  }

  onGroupCheckbox(resource: string, event: Event): void {
    const checked = (event.target as HTMLInputElement).checked;
    this.toggleGroup(resource, checked);
  }

  selectAll(): void {
    const filtered = this.filteredPermissionIds();
    this.selectedPermissionIds.update((ids) => {
      const next = new Set(ids);
      for (const id of filtered) {
        next.add(id);
      }
      return Array.from(next);
    });
  }

  clearAll(): void {
    const filtered = new Set(this.filteredPermissionIds());
    this.selectedPermissionIds.update((ids) => ids.filter((id) => !filtered.has(id)));
  }

  saveMatrix(): void {
    const role = this.matrixRole();
    if (!role) return;
    const { toAdd, toRemove } = diffPermissionSelection(
      this.originalPermissionIds(),
      this.selectedPermissionIds(),
    );
    if (toAdd.length === 0 && toRemove.length === 0) return;

    const operations: Observable<void>[] = [];
    if (toAdd.length > 0) {
      operations.push(this.roleApi.assignPermissions(role.id, toAdd));
    }
    if (toRemove.length > 0) {
      operations.push(this.roleApi.revokePermissions(role.id, toRemove));
    }

    this.matrixSaving.set(true);
    forkJoin(operations)
      .pipe(
        finalize(() => this.matrixSaving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.toast.show(
            this.language.translate('roles.matrix.success', { code: role.code }),
            { severity: 'success' },
          );
          this.matrixSaving.set(false);
          this.closeMatrix();
          this.refreshTick.update((tick) => tick + 1);
        },
        error: () => {},
      });
  }

  // ----- Template helpers -----

  permissionCount(role: RoleDto): number {
    return role.permissions?.length ?? 0;
  }

  statusLabelKey(active: boolean): string {
    return active ? 'common.active' : 'common.inactive';
  }

  roleBadgeClass(code: string): string {
    return resolveRoleBadgeClass(code);
  }

  statusPillClass(active: boolean): string {
    return resolveStatusPillClass(active);
  }

  statusDotClass(active: boolean): string {
    return resolveStatusDotClass(active);
  }

  private resetFormState(): void {
    this.formSubmitted.set(false);
    this.formSaving.set(false);
    this.touchedCode.set(false);
    this.touchedDescription.set(false);
  }
}
