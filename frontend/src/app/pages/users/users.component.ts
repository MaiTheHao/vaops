import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { Observable, Subject, forkJoin, of } from 'rxjs';
import {
  catchError,
  debounceTime,
  distinctUntilChanged,
  finalize,
  map,
  switchMap,
  tap,
} from 'rxjs/operators';
import {
  LucideCircleAlert,
  LucideEye,
  LucideLoaderCircle,
  LucidePencil,
  LucidePlus,
  LucideRefreshCw,
  LucideSearch,
  LucideShieldCheck,
  LucideTrash2,
  LucideUserCheck,
  LucideUserX,
} from '@lucide/angular';

import { RoleApiService } from '../../core/api/role.api.service';
import { UserApiService } from '../../core/api/user.api.service';
import { IdentityContextService } from '../../core/context/identity-context.service';
import type { TranslateKey } from '../../core/constants/translate-key.const';
import { AuthService } from '../../core/services/auth.service';
import { LanguageService } from '../../core/services/language.service';
import { DialogFactoryService } from '../../shared/components/dialogs/dialog-factory.service';
import { ModalComponent } from '../../shared/components/modal/modal.component';
import { ToastService } from '../../shared/components/toast/toast.service';
import { AvatarComponent } from '../../shared/components/ui/avatar.component';
import { EmptyStateComponent } from '../../shared/components/ui/empty-state.component';
import { PageHeaderComponent } from '../../shared/components/ui/page-header.component';
import { PaginationComponent } from '../../shared/components/ui/pagination.component';
import { PageDto } from '../../shared/models/page.model';
import { RoleDto } from '../../shared/models/role.model';
import { CreateUserReq, UpdateUserReq, UserDto } from '../../shared/models/user.model';
import { AppDatePipe } from '../../shared/pipes/date-time.pipe';
import {
  roleBadgeClass as roleBadgeClassUtil,
  statusDotClass as statusDotClassUtil,
  statusPillClass as statusPillClassUtil,
} from '../../shared/utils/badge.util';
import {
  UserFormField,
  UserFormValues,
  diffRoleSelection,
  validateUserForm,
} from './user-form.util';

type UserStatusFilter = 'all' | 'active' | 'inactive';
type UserSortKey = 'newest' | 'oldest' | 'name' | 'lastLogin';

interface SortConfig {
  sortBy: string;
  sortDirection: 'ASC' | 'DESC';
}

const SORT_CONFIG: Record<UserSortKey, SortConfig> = {
  newest: { sortBy: 'createdAt', sortDirection: 'DESC' },
  oldest: { sortBy: 'createdAt', sortDirection: 'ASC' },
  name: { sortBy: 'accountName', sortDirection: 'ASC' },
  lastLogin: { sortBy: 'lastLoginAt', sortDirection: 'DESC' },
};

interface UsersQuery {
  keyword: string;
  isActive: boolean | null;
  page: number;
  size: number;
  sortKey: UserSortKey;
  tick: number;
}

interface SearchSuccess {
  ok: true;
  page: PageDto<UserDto>;
}

interface SearchFailure {
  ok: false;
}

type SearchResult = SearchSuccess | SearchFailure;

type TouchedState = Record<UserFormField, boolean>;

const INITIAL_TOUCHED: TouchedState = {
  accountName: false,
  password: false,
  displayName: false,
  avatarUrl: false,
};

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [
    FormsModule,
    TranslatePipe,
    AppDatePipe,
    AvatarComponent,
    EmptyStateComponent,
    ModalComponent,
    PageHeaderComponent,
    PaginationComponent,
    LucideCircleAlert,
    LucideEye,
    LucideLoaderCircle,
    LucidePencil,
    LucidePlus,
    LucideRefreshCw,
    LucideSearch,
    LucideShieldCheck,
    LucideTrash2,
    LucideUserCheck,
    LucideUserX,
  ],
  templateUrl: './users.component.html',
})
export class UsersComponent {
  private readonly userApi = inject(UserApiService);
  private readonly roleApi = inject(RoleApiService);
  private readonly identity = inject(IdentityContextService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly dialogFactory = inject(DialogFactoryService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly language = inject(LanguageService);

  protected readonly pageSize = 10;
  protected readonly skeletonRows = [1, 2, 3, 4, 5, 6];

  protected readonly roleBadgeClass = roleBadgeClassUtil;
  protected readonly statusPillClass = statusPillClassUtil;
  protected readonly statusDotClass = statusDotClassUtil;

  // Permissions
  protected readonly canCreate = computed(() => this.identity.can('USER:CREATE'));
  protected readonly canUpdate = computed(() => this.identity.can('USER:UPDATE'));
  protected readonly canDelete = computed(() => this.identity.can('USER:DELETE'));
  protected readonly canManageRoles = computed(() => this.identity.can('USER:MANAGE_ROLE'));
  protected readonly canReadRoles = computed(() => this.identity.can('ROLE:READ'));

  protected readonly currentUserId = computed(() => this.identity.userProfile()?.id ?? null);

  // Filters & list state
  protected readonly keyword = signal('');
  protected readonly debouncedKeyword = signal('');
  protected readonly statusFilter = signal<UserStatusFilter>('all');
  protected readonly sortKey = signal<UserSortKey>('newest');
  protected readonly page = signal(0);
  protected readonly refreshTick = signal(0);

  protected readonly loading = signal(true);
  protected readonly loadError = signal(false);
  protected readonly users = signal<UserDto[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly totalPages = signal(0);

  private readonly keywordInput$ = new Subject<string>();

  private readonly isActiveFilter = computed<boolean | null>(() => {
    const status = this.statusFilter();
    if (status === 'active') return true;
    if (status === 'inactive') return false;
    return null;
  });

  private readonly query = computed<UsersQuery>(() => ({
    keyword: this.debouncedKeyword(),
    isActive: this.isActiveFilter(),
    page: this.page(),
    size: this.pageSize,
    sortKey: this.sortKey(),
    tick: this.refreshTick(),
  }));

  protected readonly hasActiveFilters = computed(
    () =>
      this.keyword().trim().length > 0 ||
      this.statusFilter() !== 'all' ||
      this.sortKey() !== 'newest',
  );

  // Create / edit form state
  protected readonly formOpen = signal(false);
  protected readonly editingUser = signal<UserDto | null>(null);
  protected readonly accountName = signal('');
  protected readonly password = signal('');
  protected readonly displayName = signal('');
  protected readonly avatarUrl = signal('');
  protected readonly active = signal(true);
  protected readonly selectedRoleIds = signal<string[]>([]);
  protected readonly formSubmitted = signal(false);
  protected readonly formSaving = signal(false);
  protected readonly touched = signal<TouchedState>({ ...INITIAL_TOUCHED });

  protected readonly isEditMode = computed(() => this.editingUser() !== null);
  protected readonly isCreateMode = computed(() => this.editingUser() === null);

  private readonly formValues = computed<UserFormValues>(() => ({
    accountName: this.accountName(),
    password: this.password(),
    displayName: this.displayName(),
    avatarUrl: this.avatarUrl(),
  }));

  protected readonly formErrors = computed(() =>
    validateUserForm(this.isEditMode() ? 'edit' : 'create', this.formValues()),
  );

  protected readonly formTitle = computed(() =>
    this.language.translate(this.isEditMode() ? 'users.edit.title' : 'users.create.title'),
  );

  protected readonly formSubtitle = computed(() => {
    const editing = this.editingUser();
    if (editing) {
      return this.language.translate('users.edit.subtitle', { name: this.userName(editing) });
    }
    return this.language.translate('users.create.subtitle');
  });

  protected readonly displayNameLabelKey = computed(() =>
    this.isEditMode() ? 'users.edit.displayName' : 'users.create.displayName',
  );

  protected readonly displayNamePlaceholderKey = computed(() =>
    this.isEditMode() ? 'users.edit.displayNamePlaceholder' : 'users.create.displayNamePlaceholder',
  );

  protected readonly avatarUrlLabelKey = computed(() =>
    this.isEditMode() ? 'users.edit.avatarUrl' : 'users.create.avatarUrl',
  );

  protected readonly avatarUrlPlaceholderKey = computed(() =>
    this.isEditMode() ? 'users.edit.avatarUrlPlaceholder' : 'users.create.avatarUrlPlaceholder',
  );

  protected readonly formSubmitLabel = computed(() =>
    this.language.translate(this.formActionKey(this.formSaving() ? 'submitting' : 'submit')),
  );

  // Role assignment modal state
  protected readonly rolesOpen = signal(false);
  protected readonly rolesTarget = signal<UserDto | null>(null);
  protected readonly roleSearch = signal('');
  protected readonly originalRoleIds = signal<string[]>([]);
  protected readonly rolesSaving = signal(false);

  protected readonly roleOptions = signal<RoleDto[]>([]);
  protected readonly roleOptionsLoading = signal(false);
  protected readonly roleOptionsError = signal(false);

  protected readonly filteredRoles = computed<RoleDto[]>(() => {
    const term = this.roleSearch().trim().toLowerCase();
    const roles = this.roleOptions();
    if (!term) return roles;
    return roles.filter(
      (role) =>
        role.code.toLowerCase().includes(term) ||
        (role.description ?? '').toLowerCase().includes(term),
    );
  });

  protected readonly roleDiff = computed(() =>
    diffRoleSelection(this.originalRoleIds(), this.selectedRoleIds()),
  );

  protected readonly dirtyRoles = computed(() => {
    const diff = this.roleDiff();
    return diff.toAdd.length > 0 || diff.toRemove.length > 0;
  });

  protected readonly rolesModalSubtitle = computed(() => {
    const target = this.rolesTarget();
    if (!target) return '';
    return this.language.translate('users.rolesModal.subtitle', { name: this.userName(target) });
  });

  protected readonly rolesSubmitLabel = computed(() =>
    this.language.translate(
      this.rolesSaving() ? 'users.rolesModal.submitting' : 'users.rolesModal.submit',
    ),
  );

  // Row busy state for status toggling
  protected readonly statusBusyId = signal<string | null>(null);

  // Detail modal state
  protected readonly detailOpen = signal(false);
  protected readonly detailUser = signal<UserDto | null>(null);
  protected readonly detailLoading = signal(false);
  protected readonly detailError = signal(false);

  constructor() {
    this.keywordInput$
      .pipe(
        debounceTime(350),
        distinctUntilChanged(),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((value) => {
        this.debouncedKeyword.set(value.trim());
        this.page.set(0);
      });

    toObservable(this.query)
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.loadError.set(false);
        }),
        switchMap((q) => {
          const sort = SORT_CONFIG[q.sortKey];
          return this.userApi
            .searchUsers({
              keyword: q.keyword.trim() || undefined,
              isActive: q.isActive,
              page: q.page,
              size: q.size,
              sortBy: sort.sortBy,
              sortDirection: sort.sortDirection,
            })
            .pipe(
              map((page): SearchResult => ({ ok: true, page })),
              catchError(() => of<SearchResult>({ ok: false })),
            );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.loading.set(false);
        if (result.ok) {
          this.users.set(result.page.content);
          this.totalElements.set(result.page.totalElements);
          this.totalPages.set(result.page.totalPages);
          if (result.page.totalPages > 0 && this.page() >= result.page.totalPages) {
            this.page.set(result.page.totalPages - 1);
          }
        } else {
          this.loadError.set(true);
        }
      });
  }

  protected userName(user: UserDto): string {
    return user.displayName?.trim() || user.accountName;
  }

  protected isSelf(user: UserDto): boolean {
    const currentId = this.currentUserId();
    return currentId !== null && currentId === user.id;
  }

  protected toggleActionLabelKey(user: UserDto): TranslateKey {
    return user.active ? 'users.actions.deactivate' : 'users.actions.activate';
  }

  protected toggleButtonTitle(user: UserDto): string {
    if (this.isSelf(user)) {
      return this.language.translate('users.actions.self');
    }
    return this.language.translate(this.toggleActionLabelKey(user));
  }

  protected onKeywordInput(value: string): void {
    this.keyword.set(value);
    this.keywordInput$.next(value);
  }

  protected onStatusFilterChange(value: UserStatusFilter): void {
    this.statusFilter.set(value);
    this.page.set(0);
  }

  protected onSortChange(value: UserSortKey): void {
    this.sortKey.set(value);
    this.page.set(0);
  }

  protected refresh(): void {
    this.refreshTick.update((n) => n + 1);
  }

  protected clearFilters(): void {
    this.keyword.set('');
    this.debouncedKeyword.set('');
    this.keywordInput$.next('');
    this.statusFilter.set('all');
    this.sortKey.set('newest');
    this.page.set(0);
  }

  protected showFieldError(field: UserFormField): boolean {
    if (!this.formSubmitted() && !this.touched()[field]) return false;
    return Boolean(this.formErrors()[field]);
  }

  protected markTouched(field: UserFormField): void {
    this.touched.update((state) => (state[field] ? state : { ...state, [field]: true }));
  }

  protected isRoleSelected(roleId: string): boolean {
    return this.selectedRoleIds().includes(roleId);
  }

  protected onRoleCheckbox(roleId: string, event: Event): void {
    const checked = (event.target as HTMLInputElement).checked;
    this.selectedRoleIds.update((ids) => {
      if (checked) {
        return ids.includes(roleId) ? ids : [...ids, roleId];
      }
      return ids.filter((id) => id !== roleId);
    });
  }

  protected openCreate(): void {
    this.editingUser.set(null);
    this.accountName.set('');
    this.password.set('');
    this.displayName.set('');
    this.avatarUrl.set('');
    this.active.set(true);
    this.selectedRoleIds.set([]);
    this.formSubmitted.set(false);
    this.formSaving.set(false);
    this.touched.set({ ...INITIAL_TOUCHED });
    this.ensureRolesLoaded();
    this.formOpen.set(true);
  }

  protected openEdit(user: UserDto): void {
    this.editingUser.set(user);
    this.accountName.set('');
    this.password.set('');
    this.displayName.set(user.displayName ?? '');
    this.avatarUrl.set(user.avatarUrl ?? '');
    this.active.set(user.active);
    this.selectedRoleIds.set([]);
    this.formSubmitted.set(false);
    this.formSaving.set(false);
    this.touched.set({ ...INITIAL_TOUCHED });
    this.formOpen.set(true);
  }

  protected closeForm(): void {
    if (this.formSaving()) return;
    this.formOpen.set(false);
    this.editingUser.set(null);
  }

  protected submitForm(): void {
    if (this.formSaving()) return;
    this.formSubmitted.set(true);
    if (Object.keys(this.formErrors()).length > 0) return;

    this.formSaving.set(true);
    const editing = this.editingUser();
    if (editing) {
      this.submitEdit(editing);
      return;
    }
    this.submitCreate();
  }

  private submitCreate(): void {
    const selectedRoles = this.selectedRoleIds();
    const payload: CreateUserReq = {
      accountName: this.accountName().trim(),
      password: this.password(),
      displayName: this.displayName().trim(),
      avatarUrl: this.avatarUrl().trim(),
      active: this.active(),
      roleIds: selectedRoles.length > 0 ? [...selectedRoles] : undefined,
    };
    this.userApi
      .createUser(payload)
      .pipe(
        finalize(() => this.formSaving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (created) => {
          this.toast.show(
            this.language.translate('users.create.success', { name: this.userName(created) }),
            { severity: 'success' },
          );
          this.formOpen.set(false);
          this.editingUser.set(null);
          this.refreshTick.update((n) => n + 1);
        },
        error: () => {
          // Error feedback is handled globally by the HTTP error interceptor.
        },
      });
  }

  private submitEdit(editing: UserDto): void {
    const payload: UpdateUserReq = {
      displayName: this.displayName().trim(),
      avatarUrl: this.avatarUrl().trim(),
    };
    this.userApi
      .updateUser(editing.id, payload)
      .pipe(
        finalize(() => this.formSaving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => {
          this.toast.show(
            this.language.translate('users.edit.success', { name: this.userName(updated) }),
            { severity: 'success' },
          );
          if (editing.id === this.currentUserId()) {
            this.auth
              .fetchProfileOnce({ silent: false })
              .pipe(takeUntilDestroyed(this.destroyRef))
              .subscribe({ error: () => {} });
          }
          this.formOpen.set(false);
          this.editingUser.set(null);
          this.refreshTick.update((n) => n + 1);
        },
        error: () => {
          // Error feedback is handled globally by the HTTP error interceptor.
        },
      });
  }

  private formActionKey(action: 'submit' | 'submitting'): TranslateKey {
    return `${this.isEditMode() ? 'users.edit' : 'users.create'}.${action}`;
  }

  protected ensureRolesLoaded(force = false): void {
    if (!this.canReadRoles()) return;
    if (this.roleOptionsLoading()) return;
    if (!force && this.roleOptions().length > 0) return;
    this.roleOptionsLoading.set(true);
    this.roleOptionsError.set(false);
    this.roleApi
      .listAllRoles()
      .pipe(
        finalize(() => this.roleOptionsLoading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (roles) => {
          this.roleOptions.set([...roles].sort((a, b) => a.code.localeCompare(b.code)));
        },
        error: () => {
          this.roleOptionsError.set(true);
        },
      });
  }

  protected openRoles(user: UserDto): void {
    const original = user.roles.map((role) => role.id).filter((id): id is string => Boolean(id));
    this.roleSearch.set('');
    this.rolesSaving.set(false);
    this.originalRoleIds.set(original);
    this.selectedRoleIds.set([...original]);
    this.rolesTarget.set(user);
    this.rolesOpen.set(true);
    this.ensureRolesLoaded();

    this.userApi
      .getUserRoles(user.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
      next: (roles) => {
        if (!this.rolesOpen() || this.rolesTarget()?.id !== user.id) return;
        const fetched = roles.map((role) => role.id).filter((id): id is string => Boolean(id));
        const previous = this.originalRoleIds();
        const selectionUntouched =
          this.selectedRoleIds().length === previous.length &&
          this.selectedRoleIds().every((id) => previous.includes(id));
        if (!selectionUntouched) return;
        this.originalRoleIds.set(fetched);
        this.selectedRoleIds.set([...fetched]);
      },
      error: () => {
        // Keep the role summary from the table row; errors are surfaced globally.
      },
    });
  }

  protected isCurrentRole(roleId: string): boolean {
    return this.originalRoleIds().includes(roleId);
  }

  protected selectAllVisibleRoles(): void {
    const visibleIds = this.filteredRoles().map((role) => role.id);
    this.selectedRoleIds.update((ids) => {
      const merged = [...ids];
      for (const id of visibleIds) {
        if (!merged.includes(id)) merged.push(id);
      }
      return merged;
    });
  }

  protected clearAllRoles(): void {
    this.selectedRoleIds.set([]);
  }

  protected closeRoles(): void {
    if (this.rolesSaving()) return;
    this.rolesOpen.set(false);
    this.rolesTarget.set(null);
  }

  protected saveRoles(): void {
    if (!this.canReadRoles()) return;
    const target = this.rolesTarget();
    if (!target || this.rolesSaving()) return;
    const diff = this.roleDiff();
    if (diff.toAdd.length === 0 && diff.toRemove.length === 0) return;

    this.rolesSaving.set(true);
    const requests: Observable<unknown>[] = [];
    if (diff.toAdd.length > 0) {
      requests.push(this.userApi.assignRoles(target.id, diff.toAdd));
    }
    if (diff.toRemove.length > 0) {
      requests.push(this.userApi.revokeRoles(target.id, diff.toRemove));
    }

    forkJoin(requests)
      .pipe(
        finalize(() => this.rolesSaving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.toast.show(
            this.language.translate('users.rolesModal.success', { name: this.userName(target) }),
            { severity: 'success' },
          );
          if (target.id === this.currentUserId()) {
            this.auth
              .fetchProfileOnce({ silent: false })
              .pipe(takeUntilDestroyed(this.destroyRef))
              .subscribe({ error: () => {} });
          }
          this.rolesOpen.set(false);
          this.rolesTarget.set(null);
          this.refreshTick.update((n) => n + 1);
        },
        error: () => {
          // Error feedback is handled globally by the HTTP error interceptor.
        },
      });
  }

  protected openDetail(user: UserDto): void {
    this.detailUser.set(user);
    this.detailOpen.set(true);
    this.fetchDetail(user.id);
  }

  private fetchDetail(userId: string): void {
    this.detailLoading.set(true);
    this.detailError.set(false);
    this.userApi
      .getUser(userId)
      .pipe(
        finalize(() => {
          if (this.detailUser()?.id === userId) {
            this.detailLoading.set(false);
          }
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (detail) => {
          if (this.detailOpen() && this.detailUser()?.id === userId) {
            this.detailUser.set(detail);
          }
        },
        error: () => {
          if (this.detailOpen() && this.detailUser()?.id === userId) {
            this.detailError.set(true);
          }
        },
      });
  }

  protected retryDetail(): void {
    const user = this.detailUser();
    if (!user) return;
    this.fetchDetail(user.id);
  }

  protected closeDetail(): void {
    this.detailOpen.set(false);
    this.detailUser.set(null);
    this.detailLoading.set(false);
    this.detailError.set(false);
  }

  protected requestToggleStatus(user: UserDto): void {
    if (!this.canUpdate() || this.isSelf(user) || this.statusBusyId() === user.id) {
      return;
    }
    const nextActive = !user.active;
    const name = this.userName(user);
    const titleKey = nextActive
      ? 'users.statusModal.activateTitle'
      : 'users.statusModal.deactivateTitle';
    const messageKey = nextActive
      ? 'users.statusModal.activateMessage'
      : 'users.statusModal.deactivateMessage';
    const confirmKey = nextActive
      ? 'users.statusModal.activateYes'
      : 'users.statusModal.deactivateYes';

    this.dialogFactory
      .open(
        'confirm',
        this.language.translate(titleKey),
        this.language.translate(messageKey, { name }),
        {
          confirmText: this.language.translate(confirmKey),
          cancelText: this.language.translate('common.cancel'),
        },
      )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed: boolean) => {
        if (!confirmed) return;
        this.statusBusyId.set(user.id);
        this.userApi
          .toggleUserStatus(user.id, nextActive)
          .pipe(
            finalize(() => this.statusBusyId.update((id) => (id === user.id ? null : id))),
            takeUntilDestroyed(this.destroyRef),
          )
          .subscribe({
            next: () => {
              const successKey = nextActive
                ? 'users.statusModal.activateSuccess'
                : 'users.statusModal.deactivateSuccess';
              this.toast.show(this.language.translate(successKey, { name }), {
                severity: 'success',
              });
              this.refreshTick.update((n) => n + 1);
            },
            error: () => {
              // Error feedback is handled globally by the HTTP error interceptor.
            },
          });
      });
  }

  protected requestDelete(user: UserDto): void {
    if (this.isSelf(user)) return;
    const name = this.userName(user);
    this.dialogFactory
      .open(
        'confirm',
        this.language.translate('users.delete.title'),
        this.language.translate('users.delete.message', { name }),
        {
          confirmText: this.language.translate('users.delete.confirm'),
          cancelText: this.language.translate('users.delete.cancel'),
        },
      )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed: boolean) => {
        if (!confirmed) return;
        this.userApi
          .deleteUser(user.id)
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
          next: () => {
            this.toast.show(this.language.translate('users.delete.success', { name }), {
              severity: 'success',
            });
            if (this.users().length === 1 && this.page() > 0) {
              this.page.update((p) => p - 1);
            } else {
              this.refreshTick.update((n) => n + 1);
            }
          },
          error: () => {
            // Error feedback is handled globally by the HTTP error interceptor.
          },
        });
      });
  }
}
