import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import {
  LucideCircleAlert,
  LucideLoaderCircle,
  LucidePencil,
  LucidePlus,
  LucideRefreshCw,
  LucideSearch,
  LucideTrash2,
} from '@lucide/angular';
import {
  Subject,
  catchError,
  debounceTime,
  distinctUntilChanged,
  finalize,
  map,
  of,
  switchMap,
  tap,
} from 'rxjs';
import { PermissionApiService } from '../../core/api/permission.api.service';
import { IdentityContextService } from '../../core/context/identity-context.service';
import { LanguageService } from '../../core/services/language.service';
import { DialogFactoryService } from '../../shared/components/dialogs/dialog-factory.service';
import { ModalComponent } from '../../shared/components/modal/modal.component';
import { ToastService } from '../../shared/components/toast/toast.service';
import { EmptyStateComponent } from '../../shared/components/ui/empty-state.component';
import { PageHeaderComponent } from '../../shared/components/ui/page-header.component';
import { PaginationComponent } from '../../shared/components/ui/pagination.component';
import { PermissionDto } from '../../shared/models/role.model';
import { AppDatePipe } from '../../shared/pipes/date-time.pipe';
import {
  roleBadgeClass as badgeClassForRole,
  statusDotClass as dotClassForStatus,
  statusPillClass as pillClassForStatus,
} from '../../shared/utils/badge.util';
import {
  mergeCatalogOptions,
  permissionCode,
  validatePermissionForm,
} from './permission-form.util';

@Component({
  selector: 'app-permissions',
  standalone: true,
  imports: [
    FormsModule,
    TranslatePipe,
    AppDatePipe,
    PageHeaderComponent,
    EmptyStateComponent,
    PaginationComponent,
    ModalComponent,
    LucideSearch,
    LucidePlus,
    LucidePencil,
    LucideTrash2,
    LucideRefreshCw,
    LucideLoaderCircle,
    LucideCircleAlert,
  ],
  templateUrl: './permissions.component.html',
})
export class PermissionsComponent {
  private readonly permissionApi = inject(PermissionApiService);
  private readonly identity = inject(IdentityContextService);
  private readonly language = inject(LanguageService);
  private readonly toast = inject(ToastService);
  private readonly dialogFactory = inject(DialogFactoryService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly pageSize = 10;
  protected readonly skeletonRows = [1, 2, 3, 4, 5];

  protected readonly keyword = signal('');
  protected readonly debouncedKeyword = signal('');
  protected readonly resourceFilter = signal('');
  protected readonly actionFilter = signal('');
  protected readonly page = signal(0);
  protected readonly refreshTick = signal(0);
  protected readonly loading = signal(false);
  protected readonly loadError = signal(false);
  protected readonly permissions = signal<PermissionDto[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly totalPages = signal(0);

  private readonly allPermissions = signal<PermissionDto[]>([]);
  private readonly keywordInput$ = new Subject<string>();

  protected readonly canCreate = computed(() => this.identity.can('PERMISSION:CREATE'));
  protected readonly canUpdate = computed(() => this.identity.can('PERMISSION:UPDATE'));
  protected readonly canDelete = computed(() => this.identity.can('PERMISSION:DELETE'));

  private readonly catalogOptions = computed(() => mergeCatalogOptions(this.allPermissions()));
  protected readonly resourceOptions = computed(() => this.catalogOptions().resources);
  protected readonly actionOptions = computed(() => this.catalogOptions().actions);

  protected readonly hasActiveFilters = computed(
    () =>
      this.keyword().trim().length > 0 ||
      this.debouncedKeyword().trim().length > 0 ||
      this.resourceFilter().trim().length > 0 ||
      this.actionFilter().trim().length > 0,
  );

  // Create / edit modal state
  protected readonly formOpen = signal(false);
  protected readonly editingPermission = signal<PermissionDto | null>(null);
  protected readonly resource = signal('');
  protected readonly action = signal('');
  protected readonly description = signal('');
  protected readonly formSubmitted = signal(false);
  protected readonly formSaving = signal(false);
  protected readonly touchedResource = signal(false);
  protected readonly touchedAction = signal(false);
  protected readonly touchedDescription = signal(false);

  protected readonly formTitle = computed(() =>
    this.language.translate(
      this.editingPermission() ? 'permissions.form.editTitle' : 'permissions.form.createTitle',
    ),
  );

  protected readonly formSubtitle = computed(() =>
    this.language.translate(
      this.editingPermission()
        ? 'permissions.form.editSubtitle'
        : 'permissions.form.createSubtitle',
    ),
  );

  protected readonly submitLabel = computed(() => {
    if (this.formSaving()) return this.language.translate('permissions.form.submitting');
    return this.language.translate(
      this.editingPermission() ? 'permissions.form.editSubmit' : 'permissions.form.createSubmit',
    );
  });

  protected readonly permissionCodePreview = computed(
    () => permissionCode(this.resource(), this.action()) || '—',
  );

  private readonly validationErrors = computed(() =>
    validatePermissionForm({
      resource: this.resource(),
      action: this.action(),
      description: this.description(),
    }),
  );

  protected readonly resourceError = computed<string | null>(() => {
    if (!this.formSubmitted() && !this.touchedResource()) return null;
    return this.validationErrors().resource ?? null;
  });

  protected readonly actionError = computed<string | null>(() => {
    if (!this.formSubmitted() && !this.touchedAction()) return null;
    return this.validationErrors().action ?? null;
  });

  protected readonly descriptionError = computed<string | null>(() => {
    if (!this.formSubmitted() && !this.touchedDescription()) return null;
    return this.validationErrors().description ?? null;
  });

  protected readonly showResourceError = computed(() => this.resourceError() !== null);
  protected readonly showActionError = computed(() => this.actionError() !== null);
  protected readonly showDescriptionError = computed(() => this.descriptionError() !== null);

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

    const query = computed(() => ({
      keyword: this.debouncedKeyword(),
      resource: this.resourceFilter(),
      action: this.actionFilter(),
      page: this.page(),
      size: this.pageSize,
      tick: this.refreshTick(),
    }));

    toObservable(query)
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.loadError.set(false);
        }),
        switchMap((q) =>
          this.permissionApi
            .searchPermissions({
              keyword: q.keyword || undefined,
              resource: q.resource || undefined,
              action: q.action || undefined,
              page: q.page,
              size: q.size,
              sortBy: 'resource',
              sortDirection: 'ASC',
            })
            .pipe(
              map((response) => ({ ok: true as const, response })),
              catchError(() => of({ ok: false as const })),
            ),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.loading.set(false);
        if (result.ok) {
          const response = result.response;
          this.permissions.set(response.content ?? []);
          this.totalElements.set(response.totalElements ?? 0);
          this.totalPages.set(response.totalPages ?? 0);
          if (this.page() >= response.totalPages && response.totalPages > 0) {
            this.page.set(response.totalPages - 1);
          }
        } else {
          this.loadError.set(true);
        }
      });

    this.loadCatalog();
  }

  protected loadCatalog(): void {
    this.permissionApi
      .listAllPermissions()
      .pipe(
        finalize(() => undefined),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (items) => this.allPermissions.set(items ?? []),
        error: () => {},
      });
  }

  protected onKeywordInput(event: Event): void {
    const target = event.target;
    if (target instanceof HTMLInputElement) {
      this.onKeywordChange(target.value);
    }
  }

  protected onKeywordChange(value: string): void {
    this.keyword.set(value);
    this.keywordInput$.next(value);
  }

  protected onResourceChange(value: string): void {
    this.resourceFilter.set(value);
    this.page.set(0);
  }

  protected onActionChange(value: string): void {
    this.actionFilter.set(value);
    this.page.set(0);
  }

  protected clearFilters(): void {
    this.keyword.set('');
    this.debouncedKeyword.set('');
    this.resourceFilter.set('');
    this.actionFilter.set('');
    this.page.set(0);
    this.keywordInput$.next('');
  }

  protected refresh(): void {
    this.refreshTick.update((tick) => tick + 1);
  }

  protected roleBadgeClass(code: string): string {
    return badgeClassForRole(code);
  }

  protected statusPillClass(active: boolean): string {
    return pillClassForStatus(active);
  }

  protected statusDotClass(active: boolean): string {
    return dotClassForStatus(active);
  }

  protected permissionCodeLabel(permission: PermissionDto): string {
    const code = permission.code?.trim();
    if (code) return code;
    return permissionCode(permission.resource, permission.action) || '—';
  }

  protected descriptionLabel(permission: PermissionDto): string {
    const description = permission.description?.trim();
    return description || this.language.translate('permissions.table.noDescription');
  }

  protected statusLabel(active: boolean): string {
    return this.language.translate(active ? 'common.active' : 'common.inactive');
  }

  protected currentLanguage(): string {
    return this.language.currentLang();
  }

  protected openCreate(): void {
    this.editingPermission.set(null);
    this.resource.set('');
    this.action.set('');
    this.description.set('');
    this.resetFormMeta();
    this.formOpen.set(true);
  }

  protected openEdit(permission: PermissionDto): void {
    this.editingPermission.set(permission);
    this.resource.set(permission.resource);
    this.action.set(permission.action);
    this.description.set(permission.description ?? '');
    this.resetFormMeta();
    this.formOpen.set(true);
  }

  protected closeForm(): void {
    if (this.formSaving()) return;
    this.formOpen.set(false);
    this.editingPermission.set(null);
    this.resource.set('');
    this.action.set('');
    this.description.set('');
    this.resetFormMeta();
  }

  protected onResourceBlur(): void {
    this.touchedResource.set(true);
    this.resource.set(this.resource().trim().toUpperCase());
  }

  protected onActionBlur(): void {
    this.touchedAction.set(true);
    this.action.set(this.action().trim().toUpperCase());
  }

  protected onDescriptionBlur(): void {
    this.touchedDescription.set(true);
  }

  protected submitForm(): void {
    if (this.formSaving()) return;
    this.formSubmitted.set(true);

    const resource = this.resource().trim().toUpperCase();
    const action = this.action().trim().toUpperCase();
    const description = this.description().trim();
    const errors = validatePermissionForm({ resource, action, description });
    if (Object.keys(errors).length > 0) return;

    const editing = this.editingPermission();
    const payload = { resource, action, description: description || '' };
    this.formSaving.set(true);

    const request$ = editing
      ? this.permissionApi.updatePermission(editing.id, payload)
      : this.permissionApi.createPermission(payload);

    request$
      .pipe(
        finalize(() => this.formSaving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (result) => {
          this.toast.show(
            this.language.translate(
              editing ? 'permissions.form.editSuccess' : 'permissions.form.createSuccess',
              { code: result.code },
            ),
            { severity: 'success' },
          );
          this.formSaving.set(false);
          this.closeForm();
          this.refreshTick.update((tick) => tick + 1);
          this.loadCatalog();
        },
        error: () => {},
      });
  }

  protected requestDelete(permission: PermissionDto): void {
    this.dialogFactory
      .open(
        'confirm',
        this.language.translate('permissions.delete.title'),
        this.language.translate('permissions.delete.message', { code: permission.code }),
        {
          confirmText: this.language.translate('permissions.delete.confirm'),
          cancelText: this.language.translate('permissions.delete.cancel'),
        },
      )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed: boolean) => {
        if (!confirmed) return;
        this.permissionApi
          .deletePermission(permission.id)
          .pipe(
            finalize(() => undefined),
            takeUntilDestroyed(this.destroyRef),
          )
          .subscribe({
            next: () => {
              this.toast.show(
                this.language.translate('permissions.delete.success', { code: permission.code }),
                { severity: 'success' },
              );
              if (this.permissions().length === 1 && this.page() > 0) {
                this.page.update((current) => current - 1);
              } else {
                this.refreshTick.update((tick) => tick + 1);
              }
              this.loadCatalog();
            },
            error: () => {},
          });
      });
  }

  private resetFormMeta(): void {
    this.formSubmitted.set(false);
    this.touchedResource.set(false);
    this.touchedAction.set(false);
    this.touchedDescription.set(false);
  }
}
