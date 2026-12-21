package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.CreateUserWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.RoleSummaryWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ToggleUserStatusWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UpdateUserWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserWebResponseDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.IdentityWebMapper;
import c4f.vannang.vaops.module.iam.internal.dto.ToggleUserStatusCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UserSearchCriteria;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.shared.dto.PageResponse;
import c4f.vannang.vaops.shared.feature.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/iam/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "User CRUD, role lookup, status toggle, and soft deletion")
public class UserController {

  private final UserService userService;
  private final IdentityWebMapper mapper;

  @PostMapping
  @PreAuthorize("(hasAuthority('USER:CREATE') or hasRole('SUPER_ADMIN'))"
      + " and (#request == null or #request.roleIds() == null or #request.roleIds().isEmpty()"
      + " or hasAuthority('USER:MANAGE_ROLE') or hasRole('SUPER_ADMIN'))")
  @Operation(summary = "Create a new user account with optional roles and active status;"
      + " assigning roles also requires USER:MANAGE_ROLE")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "User created successfully"),
      @ApiResponse(responseCode = "400", description = "Invalid request payload"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden"),
      @ApiResponse(responseCode = "404", description = "One or more roles not found"),
      @ApiResponse(responseCode = "409", description = "Account name already exists")
  })
  public ResponseEntity<UserWebResponseDto> createUser(
      @Valid @RequestBody CreateUserWebRequestDto request,
      @AuthenticationPrincipal AuthenticatedPrincipal principal) {
    UserWithRoles created = userService.createUser(
        mapper.toCreateUserCommand(request, principal != null ? principal.userId() : null));
    return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toUserWebResponseDto(created));
  }

  @PutMapping("/{userId}")
  @PreAuthorize("(hasAuthority('USER:UPDATE') or hasRole('SUPER_ADMIN'))"
      + " and (#request == null or #request.roleIds() == null"
      + " or hasAuthority('USER:MANAGE_ROLE') or hasRole('SUPER_ADMIN'))")
  @Operation(summary = "Update user profile fields, active status and/or replace assigned roles;"
      + " changing roles also requires USER:MANAGE_ROLE")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "User updated successfully"),
      @ApiResponse(responseCode = "400", description = "Invalid request payload"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden"),
      @ApiResponse(responseCode = "404", description = "User or role not found"),
      @ApiResponse(responseCode = "422", description = "Business rule violation (self-disable or last SUPER_ADMIN)")
  })
  public ResponseEntity<UserWebResponseDto> updateUser(
      @Parameter(description = "Target user UUID", example = "123e4567-e89b-12d3-a456-426614174000") @PathVariable UUID userId,
      @Valid @RequestBody UpdateUserWebRequestDto request,
      @AuthenticationPrincipal AuthenticatedPrincipal principal) {
    UserWithRoles updated = userService.updateUser(
        mapper.toUpdateUserCommand(userId, request, principal != null ? principal.userId() : null));
    return ResponseEntity.ok(mapper.toUserWebResponseDto(updated));
  }

  @DeleteMapping("/{userId}")
  @PreAuthorize("hasAuthority('USER:DELETE') or hasRole('SUPER_ADMIN')")
  @Operation(summary = "Soft delete user account by ID")
  @ApiResponses({
      @ApiResponse(responseCode = "204", description = "User soft deleted successfully"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden"),
      @ApiResponse(responseCode = "404", description = "User not found"),
      @ApiResponse(responseCode = "422", description = "Business rule violation (self-delete or last SUPER_ADMIN)")
  })
  public ResponseEntity<Void> deleteUser(
      @Parameter(description = "Target user UUID", example = "123e4567-e89b-12d3-a456-426614174000") @PathVariable UUID userId,
      @AuthenticationPrincipal AuthenticatedPrincipal principal) {
    userService.softDeleteUser(userId, principal != null ? principal.userId() : null);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{userId}/roles")
  @PreAuthorize("hasAuthority('USER:READ') or hasRole('SUPER_ADMIN')")
  @Operation(summary = "Get active roles assigned to a user")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "User roles retrieved successfully"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden"),
      @ApiResponse(responseCode = "404", description = "User not found")
  })
  public ResponseEntity<List<RoleSummaryWebResponse>> getUserRoles(
      @Parameter(description = "Target user UUID", example = "123e4567-e89b-12d3-a456-426614174000") @PathVariable UUID userId) {
    return ResponseEntity.ok(mapper.toRoleSummaryWebResponses(userService.getUserRoles(userId)));
  }

  @GetMapping("/{userId}")
  @PreAuthorize("hasAuthority('USER:READ') or hasRole('SUPER_ADMIN')")
  @Operation(summary = "Get user details with roles by ID")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "User details retrieved successfully"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden"),
      @ApiResponse(responseCode = "404", description = "User not found")
  })
  public ResponseEntity<UserWebResponseDto> getUser(
      @Parameter(description = "Target user UUID", example = "123e4567-e89b-12d3-a456-426614174000") @PathVariable UUID userId) {
    UserWithRoles details = userService.getUserDetails(userId);
    return ResponseEntity.ok(mapper.toUserWebResponseDto(details));
  }

  @GetMapping
  @PreAuthorize("hasAuthority('USER:READ') or hasRole('SUPER_ADMIN')")
  @Operation(summary = "Search users with pagination, filters, sorting and assigned roles")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Paginated users search results"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden")
  })
  public ResponseEntity<PageResponse<UserWebResponseDto>> searchUsers(
      @Parameter(name = "keyword", description = "Search keyword (matches account name or display name)") @RequestParam(name = "keyword", required = false) String keyword,
      @Parameter(name = "isActive", description = "Filter by active status") @RequestParam(name = "isActive", required = false) Boolean isActive,
      @Parameter(name = "page", description = "Page number (0-based)") @RequestParam(name = "page", defaultValue = "0") int page,
      @Parameter(name = "size", description = "Page size limit") @RequestParam(name = "size", defaultValue = "20") int size,
      @Parameter(name = "sortBy", description = "Sort field") @RequestParam(name = "sortBy", required = false) String sortBy,
      @Parameter(name = "sortDirection", description = "Sort direction (ASC or DESC)") @RequestParam(name = "sortDirection", required = false) String sortDirection) {
    UserSearchCriteria criteria = new UserSearchCriteria(
        page,
        size,
        sortBy,
        "DESC".equalsIgnoreCase(sortDirection) ? Sort.Direction.DESC : Sort.Direction.ASC,
        keyword,
        isActive);
    Page<UserWithRoles> users = userService.searchUsers(criteria);
    return ResponseEntity.ok(mapper.toUserPageResponse(users));
  }

  @PatchMapping("/{userId}/status")
  @PreAuthorize("hasAuthority('USER:UPDATE') or hasRole('SUPER_ADMIN')")
  @Operation(summary = "Enable or disable user status")
  @ApiResponses({
      @ApiResponse(responseCode = "204", description = "User status updated successfully"),
      @ApiResponse(responseCode = "400", description = "Invalid request payload"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden"),
      @ApiResponse(responseCode = "404", description = "User not found"),
      @ApiResponse(responseCode = "422", description = "Business rule violation (self-disable or last SUPER_ADMIN)")
  })
  public ResponseEntity<Void> toggleUserStatus(
      @Parameter(description = "Target user UUID", example = "123e4567-e89b-12d3-a456-426614174000") @PathVariable UUID userId,
      @Valid @RequestBody ToggleUserStatusWebRequestDto request,
      @AuthenticationPrincipal AuthenticatedPrincipal principal) {
    userService.toggleStatus(new ToggleUserStatusCommand(
        userId, request.active(), principal != null ? principal.userId() : null));
    return ResponseEntity.noContent().build();
  }
}
