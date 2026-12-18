package c4f.vannang.vaops.module.iam.internal.service.impl;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByAccountNameCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordFailedLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RegisterUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.SoftDeleteUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ToggleUserStatusCommand;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserWriteRepository;
import c4f.vannang.vaops.module.iam.internal.service.impl.UserServiceImpl;
import c4f.vannang.vaops.shared.exception.AccountLockedException;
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

    private UserServiceImpl userService;

    private UUID userId;
    private User user;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(DUMMY_RAW_PASSWORD)).thenReturn(DUMMY_ARGON2_HASH);
        userService = new UserServiceImpl(userQueryRepository, userWriteRepository, passwordEncoder);
        userId = UUID.randomUUID();
        user = User.register(
                new AccountName("john_doe"),
                new PasswordHash("encoded_pass"),
                null,
                null
        );
    }

    @Test
    void register_ShouldSaveNewUser_WhenAccountNameIsAvailable() {
        // given
        RegisterUserCommand cmd = new RegisterUserCommand("john_doe", "Pass123!", "John", null);
        when(userQueryRepository.existsByAccountName(new AccountName("john_doe"))).thenReturn(false);
        when(passwordEncoder.encode("Pass123!")).thenReturn("encoded_pass");
        when(userWriteRepository.save(argThat(u -> u != null))).thenAnswer(inv -> inv.getArgument(0));

        // when
        User registered = userService.register(cmd);

        // then
        assertThat(registered).isNotNull();
        assertThat(registered.getAccountName().value()).isEqualTo("john_doe");
    }

    @Test
    void register_ShouldThrowResourceAlreadyExistsException_WhenAccountNameAlreadyExists() {
        // given
        RegisterUserCommand cmd = new RegisterUserCommand("john_doe", "Pass123!", "John", null);
        when(userQueryRepository.existsByAccountName(new AccountName("john_doe"))).thenReturn(true);

        // when
        assertThatThrownBy(() -> userService.register(cmd))
                // then
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessage("Account name already exists");
    }

    @Test
    void checkAvailableUser_ShouldSucceed_WhenUserIsActiveAndUnlocked() {
        // given
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        // when
        userService.checkAvailableUser(new CheckAvailableUserCommand(userId));

        // then
        assertThat(user.isActive()).isTrue();
        assertThat(user.isLocked()).isFalse();
    }

    @Test
    void checkAvailableUser_ShouldThrowUnauthenticatedException_WhenUserNotFound() {
        // given
        when(userQueryRepository.findById(userId)).thenReturn(Optional.empty());

        // when
        assertThatThrownBy(() -> userService.checkAvailableUser(new CheckAvailableUserCommand(userId)))
                // then
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessage("Invalid credentials");
    }

    @Test
    void softDelete_ShouldSoftDeleteUser_WhenUserExists() {
        // given
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        // when
        userService.softDelete(new SoftDeleteUserCommand(userId, userId));

        // then
        verify(userWriteRepository).save(user);
        assertThat(user.isDeleted()).isTrue();
    }

    @Test
    void softDeleteUser_ShouldSoftDeleteUser_WhenUserExists() {
        // given
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        // when
        userService.softDeleteUser(userId, userId);

        // then
        verify(userWriteRepository).save(user);
        assertThat(user.isDeleted()).isTrue();
    }

    @Test
    void softDeleteUser_ShouldThrowResourceNotFoundException_WhenUserNotFound() {
        // given
        when(userQueryRepository.findById(userId)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> userService.softDeleteUser(userId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found");
    }

    @Test
    void hardDeleteUser_ShouldDeleteUser_WhenUserExists() {
        // given
        when(userQueryRepository.existsByIdWithDeleted(userId)).thenReturn(true);

        // when
        userService.hardDeleteUser(userId);

        // then
        verify(userWriteRepository).deleteById(userId);
    }

    @Test
    void hardDeleteUser_ShouldThrowResourceNotFoundException_WhenUserNotFound() {
        // given
        when(userQueryRepository.existsByIdWithDeleted(userId)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> userService.hardDeleteUser(userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found");
    }

    @Test
    void toggleStatus_ShouldActivateUser_WhenActiveFlagIsTrue() {
        // given
        user.deactivate();
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        // when
        userService.toggleStatus(new ToggleUserStatusCommand(userId, true));

        // then
        verify(userWriteRepository).save(user);
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void toggleStatus_ShouldDeactivateUser_WhenActiveFlagIsFalse() {
        // given
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        // when
        userService.toggleStatus(new ToggleUserStatusCommand(userId, false));

        // then
        verify(userWriteRepository).save(user);
        assertThat(user.isActive()).isFalse();
    }

    @Test
    void recordSuccessfulLogin_ShouldResetLoginFailures_WhenUserExists() {
        // given
        when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));

        // when
        userService.recordSuccessfulLogin(new RecordSuccessfulLoginCommand(userId));

        // then
        verify(userWriteRepository).save(user);
    }

    @Test
    void recordFailedLogin_ShouldRecordFailedAttempt_WhenUserExists() {
        // given
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));

        // when
        userService.recordFailedLogin(new RecordFailedLoginCommand("john_doe"));

        // then
        verify(userWriteRepository).save(user);
    }

    @Test
    void verifyCredentials_UsesDummyArgon2HashOnUserNotFound_andNoRehashOnWrongPassword() {
        // given: user not found
        when(userQueryRepository.findByAccountName(new AccountName("missing_user")))
                .thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> userService.verifyCredentials(
                new FindByAccountNameCommand("missing_user"), "Pass123!"))
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessage("Invalid credentials");

        ArgumentCaptor<String> dummyHashCaptor = ArgumentCaptor.forClass(String.class);
        verify(passwordEncoder).matches(eq("Pass123!"), dummyHashCaptor.capture());
        assertThat(dummyHashCaptor.getValue()).startsWith("{argon2}$argon2id$");

        // given: wrong password for existing user
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded_pass")).thenReturn(false);

        // when / then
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
        // given
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded_pass")).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> userService.verifyCredentials(
                new FindByAccountNameCommand("john_doe"), "wrong-password"))
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessage("Invalid credentials");

        verify(userWriteRepository).save(user);
        assertThat(user.getFailedLoginCount()).isEqualTo(1);
    }

    @Test
    void verifyCredentials_ShouldThrowAccountLockedException_WhenPasswordMatchesAndUserLocked() {
        // given
        for (int i = 0; i < User.MAX_FAILED_ATTEMPTS; i++) {
            user.recordFailedLogin();
        }
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Pass123!", "encoded_pass")).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> userService.verifyCredentials(
                new FindByAccountNameCommand("john_doe"), "Pass123!"))
                .isInstanceOf(AccountLockedException.class)
                .hasMessage("Account is locked");
    }

    @Test
    void verifyCredentials_ShouldReturnUser_WhenPasswordMatchesAndUserIsActive() {
        // given
        when(userQueryRepository.findByAccountName(new AccountName("john_doe")))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Pass123!", "encoded_pass")).thenReturn(true);

        // when
        User result = userService.verifyCredentials(new FindByAccountNameCommand("john_doe"), "Pass123!");

        // then
        assertThat(result).isSameAs(user);
    }

    @Test
    void verifyCredentials_RehashesLegacyHashOnSuccessfulLogin() {
        // given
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

        // when
        User result = userService.verifyCredentials(new FindByAccountNameCommand("john_doe"), "Pass123!");

        // then
        assertThat(result).isSameAs(user);
        verify(userWriteRepository).save(user);
        assertThat(user.getPasswordHash().value()).startsWith("{argon2}$argon2id$");
        assertThat(user.getPasswordHash().value()).isEqualTo(REHASHED_ARGON2_HASH);
    }
}
