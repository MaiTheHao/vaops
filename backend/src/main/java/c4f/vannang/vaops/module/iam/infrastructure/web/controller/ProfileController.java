package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ChangePasswordWebRequest;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ProfileWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.PutUpdateProfileWebRequest;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.IdentityWebMapper;
import c4f.vannang.vaops.module.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ProfileDetails;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateProfileCommand;
import c4f.vannang.vaops.module.iam.internal.service.UserProfileService;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.shared.feature.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/iam/profile")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "User profile management operations")
public class ProfileController {

    private final UserProfileService userProfileService;
    private final UserService userService;
    private final IdentityWebMapper identityWebMapper;

    @GetMapping
    @PreAuthorize("hasAuthority('PROFILE:READ')")
    @Operation(summary = "Get current authenticated user profile with roles and permissions")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Profile retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthenticated"),
        @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<ProfileWebResponse> getMyProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        ProfileDetails details = userProfileService.getProfile(new FindByIdCommand(principal.userId()));
        return ResponseEntity.ok(identityWebMapper.toProfileWebResponse(details));
    }

    @PutMapping
    @PreAuthorize("hasAuthority('PROFILE:UPDATE')")
    @Operation(summary = "Update current user profile information")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Profile updated successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid request body"),
        @ApiResponse(responseCode = "401", description = "Unauthenticated"),
        @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<ProfileWebResponse> putUpdateProfile(
            @Valid @RequestBody PutUpdateProfileWebRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        ProfileDetails details = userProfileService.updateProfile(
            new UpdateProfileCommand(principal.userId(), request.displayName(), request.avatarUrl()));
        return ResponseEntity.ok(identityWebMapper.toProfileWebResponse(details));
    }

    @PutMapping("/password")
    @PreAuthorize("hasAuthority('PROFILE:UPDATE')")
    @Operation(summary = "Change user account password")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Password changed successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid password data or current password incorrect"),
        @ApiResponse(responseCode = "401", description = "Unauthenticated")
    })
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordWebRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        userProfileService.changePassword(
            new ChangePasswordCommand(principal.userId(), request.oldPassword(), request.newPassword()));
        return ResponseEntity.ok().build();
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('PROFILE:DELETE')")
    @Operation(summary = "Delete current user account (soft delete)")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Account deleted successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthenticated"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "422", description = "Cannot delete the last SUPER_ADMIN account")
    })
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {

        userService.deleteOwnAccount(principal.userId());

        return ResponseEntity.noContent().build();
    }
}
