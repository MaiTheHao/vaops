package c4f.vannang.vaops.module.iam.internal.service.impl;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.UserRole;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AvatarUrl;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.CreateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByAccountNameCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordFailedLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RegisterUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.SoftDeleteUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ToggleUserStatusCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UserSearchCriteria;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserRoleWriteRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserWriteRepository;
import c4f.vannang.vaops.shared.exception.AccountLockedException;
import c4f.vannang.vaops.shared.exception.BusinessRuleViolationException;
import c4f.vannang.vaops.shared.exception.ResourceAlreadyExistsException;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String DUMMY_RAW_PASSWORD = "vaops-timing-dummy-password";
    private static final String DUMMY_ARGON2_HASH
            = "{argon2}$argon2id$v=19$m=16384,t=2,p=1$ZHVtbXlzYWx0$ZHVtbXloYXNo";
    private static final String LEGACY_BCRYPT_HASH
            = "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi8Lh5W4YN8V8k9w9V3d5zP2Vx1bG0y";
    private static final String REHASHED_ARGON2_HASH
            = "{argon2}$argon2id$v=19$m=16384,t=2,p=1$cmVoYXNoc2FsdA$cmVoYXNoZWQ";

    @Mock
    private UserQueryRepository userQueryRepository;
    @Mock
    private UserWriteRepository userWriteRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RoleQueryRepository roleQueryRepository;
    @Mock
    private UserRoleWriteRepository userRoleWriteRepository;
    @Mock
    private AuthProperties authProperties;
    @Mock
    private SuperAdminGuard superAdminGuard;

    private UserServiceImpl userService;

    private UUID userId;
    private UUID actorId;
    private User user;
    private Role userRole;
    private Role adminRole;
    private Role superAdminRole;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(DUMMY_RAW_PASSWORD)).thenReturn(DUMMY_ARGON2_HASH);
        userService = new UserServiceImpl(userQueryRepository, userWriteRepository, passwordEncoder,
                roleQueryRepository, userRoleWriteRepository, authProperties, superAdminGuard);
        userId = UUID.randomUUID();
        actorId = UUID.randomUUID();
        user = User.register(
                new AccountName("john_doe"),
                new PasswordHash("encoded_pass"),
                null,
                null
        );
        user.setId(userId);
        userRole = Role.create(new RoleCode("USER"), "Standard User");
        userRole.setId(UUID.randomUUID());
        adminRole = Role.create(new RoleCode("ADMIN"), "Administrator");
        adminRole.setId(UUID.randomUUID());
        superAdminRole = Role.create(new RoleCode("SUPER_ADMIN"), "Super Administrator");
        superAdminRole.setId(UUID.randomUUID());
    }

    // ==================== register / credentials ====================

    @Test
    void register_ShouldSaveNewUser_WhenAccountNameIsAvailable() {
        RegisterUserCommand cmd = new RegisterUserCommand("john_doe", "Pass123!", "John", null);
        when(userQueryRepository.existsByAccountName(new AccountName("john_doe"))).thenReturn(false);
        when(passwordEncoder.encode("Pass123!")).thenReturn("encoded_pass");
        when(userWriteRepository.save(argThat(u -> u != null))).thenAnswer(inv -> inv.getArgument(0));

        User registered = userService.register(cmd);

        assertThat(registered).isNotNull();
        assertThat(registered.getAccountName().value()).isEqualTo("john_doe");
    }

    @Test
    void register_ShouldThrowResourceAlreadyExistsException_WhenAccountNameAlreadyExists() {
        RegisterUserCommand cmd = new RegisterUserCommand("john_doe", "Pass123!", "John", null);
        when(userQueryRepository.existsByAccountName(new AccountName("john_doe"))).thenReturn(true);

        assertThatThrownBy(() -> userService.register(cmd))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessage("Account name already exists");
    }

    @Test
    void checkAvailableUser_ShouldSucceed_WhenUserIsActiveAndUnlocked() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.checkAvailableUser(new CheckAvailableUserCommand(userId));

        assertThat(user.isActive()).isTrue();
        assertThat(user.isLocked()).isFalse();
    }

    @Test
    void checkAvailableUser_ShouldThrowUnauthenticatedException_WhenUserNotFound() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.checkAvailableUser(new CheckAvailableUserCommand(userId)))
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessage("Invalid credentials");
    }

    @Test
    void verifyCredentials_UsesDummyArgon2HashOnUserNotFound_andNoRehashOnWrongPassword() {
        when(userQueryRepository.findByAccountName(new AccountName("missing_user")))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.verifyCredentials(
                new FindByAccountNameCommand("missing_user"), "Pass123!"))
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessage("Invalid credentials");

        ArgumentCaptor<String> dummyHashCaptor = ArgumentCaptor.forClass(String.class);
        verify(passwordEncoder).matches(eq("Pass123!"), dummyHashCaptor.capture());
        assertThat(dummyHashCaptor.getValue()).startsWith("{argon2}$argon2id$");

        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded_pass")).thenReturn(false);

        assertThatThrownBy(() -> userService.verifyCredentials(
                new FindByAccountNameCommand("john_doe"), "wrong-password"))
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessage("Invalid credentials");

        verify(userWriteRepository).save(user);
        assertThat(user.getFailedLoginCount()).isEqualTo(1);
        verify(passwordEncoder, never()).encode("wrong-password");
        verify(passwordEncoder, never()).upgradeEncoding("encoded_pass");
    }

    @Test
    void verifyCredentials_ShouldRecordFailedLogin_WhenPasswordDoesNotMatch() {
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded_pass")).thenReturn(false);

        assertThatThrownBy(() -> userService.verifyCredentials(
                new FindByAccountNameCommand("john_doe"), "wrong-password"))
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessage("Invalid credentials");

        verify(userWriteRepository).save(user);
        assertThat(user.getFailedLoginCount()).isEqualTo(1);
    }

    @Test
    void verifyCredentials_ShouldThrowAccountLockedException_WhenPasswordMatchesAndUserLocked() {
        for (int i = 0; i < User.MAX_FAILED_ATTEMPTS; i++) {
            user.recordFailedLogin();
        }
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Pass123!", "encoded_pass")).thenReturn(true);

        assertThatThrownBy(() -> userService.verifyCredentials(
                new FindByAccountNameCommand("john_doe"), "Pass123!"))
                .isInstanceOf(AccountLockedException.class)
                .hasMessage("Account is locked");
    }

    @Test
    void verifyCredentials_ShouldReturnUser_WhenPasswordMatchesAndUserIsActive() {
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Pass123!", "encoded_pass")).thenReturn(true);

        User result = userService.verifyCredentials(new FindByAccountNameCommand("john_doe"), "Pass123!");

        assertThat(result).isSameAs(user);
    }

    @Test
    void verifyCredentials_RehashesLegacyHashOnSuccessfulLogin() {
        user = User.register(
                new AccountName("john_doe"),
                new PasswordHash(LEGACY_BCRYPT_HASH),
                null,
                null
        );
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Pass123!", LEGACY_BCRYPT_HASH)).thenReturn(true);
        when(passwordEncoder.upgradeEncoding(LEGACY_BCRYPT_HASH)).thenReturn(true);
        when(passwordEncoder.encode("Pass123!")).thenReturn(REHASHED_ARGON2_HASH);

        User result = userService.verifyCredentials(new FindByAccountNameCommand("john_doe"), "Pass123!");

        assertThat(result).isSameAs(user);
        verify(userWriteRepository).save(user);
        assertThat(user.getPasswordHash().value()).isEqualTo(REHASHED_ARGON2_HASH);
    }

    // ==================== create / update user ====================

    @Test
    @DisplayName("createUser assigns default USER role when roleIds omitted")
    void createUser_shouldAssignDefaultRole() {
        when(userQueryRepository.existsByAccountName(new AccountName("new_user"))).thenReturn(false);
        when(passwordEncoder.encode("NewUser@123")).thenReturn("encoded_new");
        when(authProperties.getDefaultRoleCode()).thenReturn("USER");
        when(roleQueryRepository.findActiveByCode(new RoleCode("USER"))).thenReturn(Optional.of(userRole));
        when(userWriteRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            saved.setId(userId);
            return saved;
        });

        UserWithRoles result = userService.createUser(new CreateUserCommand(
                "new_user", "NewUser@123", "New User", null, null, null, actorId));

        assertThat(result.user().getId()).isEqualTo(userId);
        assertThat(result.user().isActive()).isTrue();
        assertThat(result.roles()).containsExactly(userRole);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<UserRole>> captor = ArgumentCaptor.forClass(List.class);
        verify(userRoleWriteRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).getId().getUserId()).isEqualTo(userId);
        assertThat(captor.getValue().get(0).getId().getRoleId()).isEqualTo(userRole.getId());
        assertThat(captor.getValue().get(0).getAssignedBy()).isEqualTo(actorId);
    }

    @Test
    @DisplayName("createUser assigns explicit roles and inactive status")
    void createUser_shouldAssignExplicitRolesAndInactive() {
        when(userQueryRepository.existsByAccountName(new AccountName("ops_user"))).thenReturn(false);
        when(passwordEncoder.encode("OpsUser@123")).thenReturn("encoded_ops");
        when(roleQueryRepository.findAllActiveByIdIn(anyList())).thenReturn(List.of(adminRole));
        when(userWriteRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            saved.setId(userId);
            return saved;
        });

        UserWithRoles result = userService.createUser(new CreateUserCommand(
                "ops_user", "OpsUser@123", "Ops User", "https://example.com/a.png",
                Set.of(adminRole.getId()), false, actorId));

        assertThat(result.user().isActive()).isFalse();
        assertThat(result.roles()).containsExactly(adminRole);
        assertThat(result.user().getDisplayName().value()).isEqualTo("Ops User");
        verify(userRoleWriteRepository).saveAll(anyList());
    }

    @Test
    @DisplayName("createUser rejects duplicate account name")
    void createUser_shouldRejectDuplicateAccountName() {
        when(userQueryRepository.existsByAccountName(new AccountName("john_doe"))).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(new CreateUserCommand(
                "john_doe", "Pass12345", "Dup", null, null, null, actorId)))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessage("Account name already exists");
        verify(userWriteRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateUser updates profile fields and replaces roles")
    void updateUser_shouldUpdateProfileAndReplaceRoles() {
        user.updateProfile(null, new AvatarUrl("https://example.com/old.png"));
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleQueryRepository.findAllActiveByIdIn(anyList())).thenReturn(List.of(adminRole));
        when(roleQueryRepository.findAllActiveRoleIdsByUserId(userId)).thenReturn(List.of(userRole.getId()));
        when(userWriteRepository.save(user)).thenReturn(user);

        UserWithRoles result = userService.updateUser(new UpdateUserCommand(
                userId, "New Name", "", null, Set.of(adminRole.getId()), actorId));

        assertThat(result.user().getDisplayName().value()).isEqualTo("New Name");
        assertThat(result.user().getAvatarUrl()).isNull();
        assertThat(result.roles()).containsExactly(adminRole);
        verify(userRoleWriteRepository).deleteByUserIdAndRoleIdIn(userId, List.of(userRole.getId()));
        verify(superAdminGuard).assertNotLastSuperAdminAfterRemovingRoles(userId, List.of(userRole.getId()));
        verify(userRoleWriteRepository).saveAll(argThat(list -> {
            List<UserRole> roles = new java.util.ArrayList<>();
            list.forEach(roles::add);
            return roles.size() == 1 && roles.get(0).getId().getRoleId().equals(adminRole.getId());
        }));
    }

    @Test
    @DisplayName("updateUser keeps roles when roleIds is null")
    void updateUser_shouldKeepRolesWhenRoleIdsNull() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(userRole));
        when(userWriteRepository.save(user)).thenReturn(user);

        UserWithRoles result = userService.updateUser(new UpdateUserCommand(
                userId, "Only Name", null, null, null, actorId));

        assertThat(result.roles()).containsExactly(userRole);
        verify(userQueryRepository, never()).existsByAccountName(any());
        verify(userRoleWriteRepository, never()).saveAll(any());
        verify(userRoleWriteRepository, never()).deleteByUserIdAndRoleIdIn(any(), any());
    }

    @Test
    @DisplayName("updateUser blocks disabling own account")
    void updateUser_shouldRejectSelfDisable() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.updateUser(new UpdateUserCommand(
                userId, null, null, false, null, userId)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("You cannot disable your own account");
        verify(userWriteRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateUser blocks removing last SUPER_ADMIN role")
    void updateUser_shouldBlockRemovingLastSuperAdminRole() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleQueryRepository.findAllActiveRoleIdsByUserId(userId)).thenReturn(List.of(superAdminRole.getId()));
        doThrow(new BusinessRuleViolationException("Cannot remove the last SUPER_ADMIN role"))
                .when(superAdminGuard).assertNotLastSuperAdminAfterRemovingRoles(userId, List.of(superAdminRole.getId()));

        assertThatThrownBy(() -> userService.updateUser(new UpdateUserCommand(
                userId, null, null, null, Set.of(), actorId)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Cannot remove the last SUPER_ADMIN role");
        verify(userRoleWriteRepository, never()).deleteByUserIdAndRoleIdIn(any(), any());
        verify(userWriteRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateUser activates an inactive user")
    void updateUser_shouldActivateInactiveUser() {
        user.deactivate();
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(userRole));
        when(userWriteRepository.save(user)).thenReturn(user);

        UserWithRoles result = userService.updateUser(new UpdateUserCommand(
                userId, null, null, true, null, actorId));

        assertThat(result.user().isActive()).isTrue();
    }

    // ==================== read / search ====================

    @Test
    @DisplayName("getUserDetails returns user with active roles")
    void getUserDetails_shouldAttachRoles() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(userRole));

        UserWithRoles details = userService.getUserDetails(userId);

        assertThat(details.user()).isSameAs(user);
        assertThat(details.roles()).containsExactly(userRole);
    }

    @Test
    @DisplayName("getUserDetails throws 404 when user missing")
    void getUserDetails_shouldThrowWhenMissing() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserDetails(userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found");
    }

    @Test
    @DisplayName("searchUsers attaches roles to each user in page")
    @SuppressWarnings("unchecked")
    void searchUsers_shouldAttachRoles() {
        Page<User> page = new PageImpl<>(List.of(user), PageRequest.of(0, 20), 1);
        when(userQueryRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);
        when(roleQueryRepository.findActiveRoleAssignmentsByUserIds(List.of(userId)))
                .thenReturn(List.<Object[]>of(new Object[] { userId, userRole }));

        Page<UserWithRoles> result = userService.searchUsers(new UserSearchCriteria(0, 20, null, null, null, null));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).user()).isSameAs(user);
        assertThat(result.getContent().get(0).roles()).containsExactly(userRole);
    }

    // ==================== delete / status guards ====================

    @Test
    void softDelete_ShouldSoftDeleteUser_WhenUserExists() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.softDelete(new SoftDeleteUserCommand(userId, actorId));

        verify(userWriteRepository).save(user);
        assertThat(user.isDeleted()).isTrue();
    }

    @Test
    void softDeleteUser_ShouldSoftDeleteUser_WhenUserExists() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.softDeleteUser(userId, actorId);

        verify(userWriteRepository).save(user);
        assertThat(user.isDeleted()).isTrue();
        verify(superAdminGuard).assertNotLastSuperAdminUser(userId);
    }

    @Test
    void softDeleteUser_ShouldThrowResourceNotFoundException_WhenUserNotFound() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.softDeleteUser(userId, actorId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found");
    }

    @Test
    @DisplayName("softDeleteUser blocks self-delete via admin endpoint")
    void softDeleteUser_shouldBlockSelfDelete() {
        assertThatThrownBy(() -> userService.softDeleteUser(userId, userId))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("You cannot delete your own account");
        verify(userWriteRepository, never()).save(any());
    }

    @Test
    @DisplayName("deleteOwnAccount allows self-delete after last-super-admin guard")
    void deleteOwnAccount_shouldDeleteWhenAllowed() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.deleteOwnAccount(userId);

        verify(superAdminGuard).assertNotLastSuperAdminUser(userId);
        verify(userWriteRepository).save(user);
        assertThat(user.isDeleted()).isTrue();
    }

    @Test
    @DisplayName("deleteOwnAccount blocks last SUPER_ADMIN deletion")
    void deleteOwnAccount_shouldBlockLastSuperAdmin() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
        doThrow(new BusinessRuleViolationException("Cannot delete or disable the last SUPER_ADMIN account"))
                .when(superAdminGuard).assertNotLastSuperAdminUser(userId);

        assertThatThrownBy(() -> userService.deleteOwnAccount(userId))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Cannot delete or disable the last SUPER_ADMIN account");
        verify(userWriteRepository, never()).save(any());
    }

    @Test
    void hardDeleteUser_ShouldDeleteUser_WhenUserExists() {
        when(userQueryRepository.existsByIdWithDeleted(userId)).thenReturn(true);

        userService.hardDeleteUser(userId);

        verify(userWriteRepository).deleteById(userId);
    }

    @Test
    void hardDeleteUser_ShouldThrowResourceNotFoundException_WhenUserNotFound() {
        when(userQueryRepository.existsByIdWithDeleted(userId)).thenReturn(false);

        assertThatThrownBy(() -> userService.hardDeleteUser(userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found");
    }

    @Test
    void toggleStatus_ShouldActivateUser_WhenActiveFlagIsTrue() {
        user.deactivate();
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.toggleStatus(new ToggleUserStatusCommand(userId, true, actorId));

        verify(userWriteRepository).save(user);
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void toggleStatus_ShouldDeactivateUser_WhenActiveFlagIsFalse() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.toggleStatus(new ToggleUserStatusCommand(userId, false, actorId));

        verify(userWriteRepository).save(user);
        assertThat(user.isActive()).isFalse();
        verify(superAdminGuard).assertNotLastSuperAdminUser(userId);
    }

    @Test
    @DisplayName("toggleStatus blocks self-disable")
    void toggleStatus_shouldBlockSelfDisable() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.toggleStatus(new ToggleUserStatusCommand(userId, false, userId)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("You cannot disable your own account");
        verify(userWriteRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleStatus blocks disabling last SUPER_ADMIN")
    void toggleStatus_shouldBlockLastSuperAdmin() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
        doThrow(new BusinessRuleViolationException("Cannot delete or disable the last SUPER_ADMIN account"))
                .when(superAdminGuard).assertNotLastSuperAdminUser(userId);

        assertThatThrownBy(() -> userService.toggleStatus(new ToggleUserStatusCommand(userId, false, actorId)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Cannot delete or disable the last SUPER_ADMIN account");
        verify(userWriteRepository, never()).save(any());
    }

    @Test
    void recordSuccessfulLogin_ShouldResetLoginFailures_WhenUserExists() {
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.recordSuccessfulLogin(new RecordSuccessfulLoginCommand(userId));

        verify(userWriteRepository).save(user);
    }

    @Test
    void recordFailedLogin_ShouldRecordFailedAttempt_WhenUserExists() {
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));

        userService.recordFailedLogin(new RecordFailedLoginCommand("john_doe"));

        verify(userWriteRepository).save(user);
    }
}
