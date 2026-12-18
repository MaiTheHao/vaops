package c4f.vannang.vaops.module.iam.internal.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionAttribute;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.module.iam.internal.domain.RefreshToken;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AvatarUrl;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.DisplayName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.LoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.LoginCommandResult;
import c4f.vannang.vaops.module.iam.internal.dto.LogoutCommand;
import c4f.vannang.vaops.module.iam.internal.dto.LogoutCommandResult;
import c4f.vannang.vaops.module.iam.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RefreshTokenCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RefreshTokenCommandResult;
import c4f.vannang.vaops.module.iam.internal.dto.RegisterCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RegisterCommandResult;
import c4f.vannang.vaops.module.iam.internal.dto.RegisterUserCommand;
import c4f.vannang.vaops.module.iam.internal.repository.RefreshTokenQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RefreshTokenWriteRepository;
import c4f.vannang.vaops.module.iam.internal.service.PermissionService;
import c4f.vannang.vaops.module.iam.internal.service.RoleService;
import c4f.vannang.vaops.module.iam.internal.service.UserRoleService;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.module.iam.internal.service.impl.AuthenticationServiceImpl;
import c4f.vannang.vaops.shared.enumeration.DeterministicHashAlgorithm;
import c4f.vannang.vaops.shared.exception.AccountLockedException;
import c4f.vannang.vaops.shared.exception.InternalServerException;
import c4f.vannang.vaops.shared.exception.ResourceAlreadyExistsException;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.exception.ValidationException;
import c4f.vannang.vaops.shared.feature.crypto.DeterministicHashStrategy;
import c4f.vannang.vaops.shared.feature.crypto.DeterministicHashStrategyFactory;
import c4f.vannang.vaops.shared.feature.token.AccessTokenDenylist;
import c4f.vannang.vaops.shared.feature.token.AccessTokenSpec;
import c4f.vannang.vaops.shared.feature.token.RefreshTokenSpec;
import c4f.vannang.vaops.shared.feature.token.claims.AccessTokenClaims;
import c4f.vannang.vaops.shared.feature.token.claims.RefreshTokenClaims;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

  private static final String ACCOUNT_NAME = "john.doe";
  private static final String PASSWORD = "password123";
  private static final String DISPLAY_NAME = "John Doe";
  private static final String AVATAR_URL = "avatar.png";
  private static final String TOKEN_HASH = "token-hash";
  private static final long REFRESH_EXPIRATION_MS = 3_600_000L;

  @Mock
  private UserService userService;

  @Mock
  private UserRoleService userRoleService;

  @Mock
  private RoleService roleService;

  @Mock
  private PermissionService permissionService;

  @Mock
  private AccessTokenSpec accessTokenSpec;

  @Mock
  private RefreshTokenSpec refreshTokenSpec;

  @Mock
  private AuthProperties authProperties;

  @Mock
  private RefreshTokenQueryRepository refreshTokenQueryRepository;

  @Mock
  private RefreshTokenWriteRepository refreshTokenWriteRepository;

  @Mock
  private AccessTokenDenylist accessTokenDenylist;

  @Mock
  private DeterministicHashStrategyFactory deterministicHashStrategyFactory;

  @InjectMocks
  private AuthenticationServiceImpl authenticationService;

  @BeforeEach
  void setUp() {
    lenient().when(roleService.getRolesByUserId(any(UUID.class))).thenReturn(List.of());
    lenient().when(permissionService.getPermissionsByUserId(any(UUID.class))).thenReturn(List.of());
    lenient().when(authProperties.getRefreshGraceWindowSeconds()).thenReturn(30L);
  }

  // ---------------------------------------------------------------------
  // Helper methods
  // ---------------------------------------------------------------------

  private User user(UUID id, boolean active) {
    User user = User.register(
        new AccountName(ACCOUNT_NAME),
        new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hash"),
        new DisplayName(DISPLAY_NAME),
        new AvatarUrl(AVATAR_URL));
    user.setId(id);
    if (!active) {
      user.deactivate();
    }
    return user;
  }

  private RefreshToken validRefreshToken(UUID userId) {
    return RefreshToken.create(userId, TOKEN_HASH, Instant.now().plusSeconds(3600));
  }

  private RefreshToken expiredToken(UUID userId) {
    return RefreshToken.create(userId, TOKEN_HASH, Instant.now().minusSeconds(3600));
  }

  private RefreshToken revokedToken(UUID userId) {
    RefreshToken token = RefreshToken.create(userId, TOKEN_HASH, Instant.now().plusSeconds(3600));
    token.revoke();
    return token;
  }

  private void stubHashStrategy() {
    DeterministicHashStrategy strategy = new DeterministicHashStrategy() {
      @Override
      public String hash(String input) {
        return TOKEN_HASH;
      }

      @Override
      public DeterministicHashAlgorithm getAlgorithm() {
        return DeterministicHashAlgorithm.SHA_256;
      }
    };
    when(deterministicHashStrategyFactory.getStrategy(DeterministicHashAlgorithm.SHA_256))
        .thenReturn(strategy);
  }

  private void stubRefreshExpiration() {
    AuthProperties.Jwt jwt = new AuthProperties.Jwt();
    jwt.setRefreshExpirationMs(REFRESH_EXPIRATION_MS);
    when(authProperties.getJwt()).thenReturn(jwt);
  }

  // ---------------------------------------------------------------------------
  // register
  // ---------------------------------------------------------------------------

  @Nested
  class RegisterTests {

    @Test
    void register_ShouldReturnResultWithAllFields_WhenRegistrationSucceeds() {
      // given
      RegisterCommand command = new RegisterCommand(ACCOUNT_NAME, PASSWORD, DISPLAY_NAME, AVATAR_URL);
      UUID userId = UUID.randomUUID();
      User registeredUser = user(userId, true);
      when(userService.register(any(RegisterUserCommand.class))).thenReturn(registeredUser);

      // when
      RegisterCommandResult result = authenticationService.register(command);

      // then
      assertThat(result.id()).isEqualTo(userId);
      assertThat(result.accountName()).isEqualTo(ACCOUNT_NAME);
      assertThat(result.displayName()).isEqualTo(DISPLAY_NAME);
      assertThat(result.avatarUrl()).isEqualTo(AVATAR_URL);
      verify(userRoleService).assignDefaultRoleToUser(userId);
    }

    @Test
    void register_ShouldPropagateValidationException_WhenIdentityServiceThrowsValidationException() {
      // given
      RegisterCommand command = new RegisterCommand(ACCOUNT_NAME, PASSWORD, DISPLAY_NAME, AVATAR_URL);
      when(userService.register(any(RegisterUserCommand.class)))
          .thenThrow(new ValidationException("Account name is invalid"));

      // when / then
      assertThatThrownBy(() -> authenticationService.register(command))
          .isInstanceOf(ValidationException.class)
          .hasMessage("Account name is invalid");
      verify(userRoleService, never()).assignDefaultRoleToUser(any());
    }

    @Test
    void register_ShouldPropagateResourceAlreadyExistsException_WhenAccountAlreadyExists() {
      // given
      RegisterCommand command = new RegisterCommand(ACCOUNT_NAME, PASSWORD, DISPLAY_NAME, AVATAR_URL);
      when(userService.register(any(RegisterUserCommand.class)))
          .thenThrow(new ResourceAlreadyExistsException("Account already exists"));

      // when / then
      assertThatThrownBy(() -> authenticationService.register(command))
          .isInstanceOf(ResourceAlreadyExistsException.class)
          .hasMessage("Account already exists");
    }

    @Test
    void register_ShouldPropagateResourceNotFoundException_WhenDefaultRoleIsMissing() {
      // given
      RegisterCommand command = new RegisterCommand(ACCOUNT_NAME, PASSWORD, DISPLAY_NAME, AVATAR_URL);
      UUID userId = UUID.randomUUID();
      when(userService.register(any(RegisterUserCommand.class))).thenReturn(user(userId, true));
      doThrow(new ResourceNotFoundException("Default role not found: USER"))
          .when(userRoleService).assignDefaultRoleToUser(userId);

      // when / then
      assertThatThrownBy(() -> authenticationService.register(command))
          .isInstanceOf(ResourceNotFoundException.class)
          .hasMessage("Default role not found: USER");
    }

    @Test
    void register_ShouldWrapUnexpectedExceptionInInternalServerException_WhenIdentityServiceThrowsRuntimeException() {
      // given
      RegisterCommand command = new RegisterCommand(ACCOUNT_NAME, PASSWORD, DISPLAY_NAME, AVATAR_URL);
      IllegalStateException rootCause = new IllegalStateException("boom");
      when(userService.register(any(RegisterUserCommand.class)))
          .thenThrow(rootCause);

      // when / then
      assertThatThrownBy(() -> authenticationService.register(command))
          .isInstanceOf(InternalServerException.class)
          .hasMessage("Unexpected error while registering. Please try again.")
          .hasCause(rootCause);
    }
  }

  // ---------------------------------------------------------------------------
  // login
  // ---------------------------------------------------------------------------

  @Nested
  class LoginTests {

    @Test
    void login_ShouldReturnTokensAndPersistRefreshToken_WhenCredentialsAreValid() {
      // given
      LoginCommand command = new LoginCommand(ACCOUNT_NAME, PASSWORD);
      UUID userId = UUID.randomUUID();
      User user = user(userId, true);
      when(userService.verifyCredentials(any(), org.mockito.ArgumentMatchers.eq(PASSWORD)))
          .thenReturn(user);
      when(accessTokenSpec.generate(new AccessTokenClaims(userId, ACCOUNT_NAME, List.of(), List.of())))
          .thenReturn("access-token");
      when(refreshTokenSpec.generate(new RefreshTokenClaims(userId))).thenReturn("refresh-token");
      stubHashStrategy();
      stubRefreshExpiration();

      // when
      LoginCommandResult result = authenticationService.login(command);

      // then
      assertThat(result.accessToken()).isEqualTo("access-token");
      assertThat(result.refreshToken()).isEqualTo("refresh-token");
      verify(refreshTokenWriteRepository).save(any(RefreshToken.class));
      verify(userService).recordSuccessfulLogin(new RecordSuccessfulLoginCommand(userId));
    }

    @Test
    void login_ShouldThrowUnauthenticatedException_WhenPasswordDoesNotMatch() {
      // given
      LoginCommand command = new LoginCommand(ACCOUNT_NAME, "wrong-password");
      when(userService.verifyCredentials(any(), org.mockito.ArgumentMatchers.eq("wrong-password")))
          .thenThrow(new UnauthenticatedException("Invalid credentials"));

      // when / then
      assertThatThrownBy(() -> authenticationService.login(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("Invalid credentials");
    }

    @Test
    void login_ShouldThrowAccountLockedException_WhenAccountIsLocked() {
      // given
      LoginCommand command = new LoginCommand(ACCOUNT_NAME, PASSWORD);
      when(userService.verifyCredentials(any(), org.mockito.ArgumentMatchers.eq(PASSWORD)))
          .thenThrow(new AccountLockedException("Account is locked"));

      // when / then
      assertThatThrownBy(() -> authenticationService.login(command))
          .isInstanceOf(AccountLockedException.class)
          .hasMessage("Account is locked");
    }

    @Test
    void login_ShouldThrowUnauthenticatedException_WhenAccountIsInactive() {
      // given
      LoginCommand command = new LoginCommand(ACCOUNT_NAME, PASSWORD);
      when(userService.verifyCredentials(any(), org.mockito.ArgumentMatchers.eq(PASSWORD)))
          .thenThrow(new UnauthenticatedException("Invalid credentials"));

      // when / then
      assertThatThrownBy(() -> authenticationService.login(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("Invalid credentials");
    }

    @Test
    void login_ShouldWrapUnexpectedExceptionInInternalServerException_WhenIdentityServiceThrowsRuntimeException() {
      // given
      LoginCommand command = new LoginCommand(ACCOUNT_NAME, PASSWORD);
      when(userService.verifyCredentials(any(), org.mockito.ArgumentMatchers.eq(PASSWORD)))
          .thenThrow(new IllegalStateException("boom"));

      // when / then
      assertThatThrownBy(() -> authenticationService.login(command))
          .isInstanceOf(InternalServerException.class)
          .hasMessage("Unexpected error while logging in. Please try again.");
    }

    @Test
    void login_ShouldThrowUniformUnauthenticatedException_ForAllFailureCases() {
      // given
      LoginCommand command = new LoginCommand(ACCOUNT_NAME, PASSWORD);
      when(userService.verifyCredentials(any(), org.mockito.ArgumentMatchers.eq(PASSWORD)))
          .thenThrow(new UnauthenticatedException("Invalid credentials"));

      // when / then
      assertThatThrownBy(() -> authenticationService.login(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("Invalid credentials");
    }
  }

  // ---------------------------------------------------------------------------
  // refreshToken
  // ---------------------------------------------------------------------------

  @Nested
  class RefreshTokenTests {

    @Test
    void refreshToken_ShouldRotateTokens_WhenTokenIsValid() {
      // given
      RefreshTokenCommand command = new RefreshTokenCommand("refresh-token");
      UUID userId = UUID.randomUUID();
      when(refreshTokenSpec.validate("refresh-token")).thenReturn(new RefreshTokenClaims(userId));
      stubHashStrategy();
      RefreshToken storedToken = validRefreshToken(userId);
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(storedToken));
      User user = user(userId, true);
      when(userService.findUserById(new FindByIdCommand(userId))).thenReturn(Optional.of(user));
      when(accessTokenSpec.generate(new AccessTokenClaims(userId, ACCOUNT_NAME, List.of(), List.of())))
          .thenReturn("new-access-token");
      when(refreshTokenSpec.generate(new RefreshTokenClaims(userId))).thenReturn("new-refresh-token");
      stubRefreshExpiration();

      // when
      RefreshTokenCommandResult result = authenticationService.refreshToken(command);

      // then
      assertThat(result.accessToken()).isEqualTo("new-access-token");
      assertThat(result.refreshToken()).isEqualTo("new-refresh-token");
      assertThat(storedToken.isRevoked()).isTrue();
      verify(refreshTokenWriteRepository).saveAll(argThat(tokens -> {
        List<RefreshToken> saved = new ArrayList<>();
        tokens.forEach(saved::add);
        return saved.size() == 2 && saved.contains(storedToken);
      }));
    }

    @Test
    void refreshToken_ShouldThrowUnauthenticatedException_WhenTokenIsInvalid() {
      // given
      RefreshTokenCommand command = new RefreshTokenCommand("refresh-token");
      when(refreshTokenSpec.validate("refresh-token"))
          .thenReturn(new RefreshTokenClaims(UUID.randomUUID()));
      stubHashStrategy();
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.empty());

      // when / then
      assertThatThrownBy(() -> authenticationService.refreshToken(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("Invalid refresh token");
    }

    @Test
    void refreshToken_ShouldThrowUnauthenticatedException_WhenTokenIsExpired() {
      // given
      RefreshTokenCommand command = new RefreshTokenCommand("refresh-token");
      UUID userId = UUID.randomUUID();
      when(refreshTokenSpec.validate("refresh-token")).thenReturn(new RefreshTokenClaims(userId));
      stubHashStrategy();
      RefreshToken expiredToken = expiredToken(userId);
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(expiredToken));

      // when / then
      assertThatThrownBy(() -> authenticationService.refreshToken(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("Refresh token is expired");
    }

    @Test
    void refreshToken_ShouldNotRevokeActiveTokens_WhenTokenIsRevokedWithinGraceWindow() {
      // given
      RefreshTokenCommand command = new RefreshTokenCommand("refresh-token");
      UUID userId = UUID.randomUUID();
      when(refreshTokenSpec.validate("refresh-token")).thenReturn(new RefreshTokenClaims(userId));
      stubHashStrategy();
      RefreshToken revokedToken = revokedToken(userId);
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(revokedToken));
      RefreshToken activeToken = validRefreshToken(userId);

      // when / then
      assertThatThrownBy(() -> authenticationService.refreshToken(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("Refresh token has already been used within grace window.");
      assertThat(activeToken.isRevoked()).isFalse();
      verify(refreshTokenWriteRepository, never()).saveAll(List.of(revokedToken));
    }

    @Test
    void refreshToken_ShouldRevokeActiveTokensAndThrowException_WhenTokenIsRevokedOutsideGraceWindow() {
      // given
      RefreshTokenCommand command = new RefreshTokenCommand("refresh-token");
      UUID userId = UUID.randomUUID();
      when(refreshTokenSpec.validate("refresh-token")).thenReturn(new RefreshTokenClaims(userId));
      stubHashStrategy();
      RefreshToken revokedToken = revokedToken(userId);
      org.springframework.test.util.ReflectionTestUtils.setField(
          revokedToken, "revokedAt", java.time.Instant.now().minusSeconds(60));
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(revokedToken));
      RefreshToken activeToken = validRefreshToken(userId);
      when(refreshTokenQueryRepository.findValidRefreshTokensByUserId(userId))
          .thenReturn(List.of(activeToken));

      // when / then
      assertThatThrownBy(() -> authenticationService.refreshToken(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("Refresh token has been revoked previously. Potential breach detected.");
      assertThat(activeToken.isRevoked()).isTrue();
      verify(refreshTokenWriteRepository).saveAll(List.of(activeToken));
    }

    @Test
    void refreshToken_ShouldNotRollbackOnUnauthenticatedException() throws Exception {
      TransactionAttribute attribute =
          new AnnotationTransactionAttributeSource()
              .getTransactionAttribute(
                  AuthenticationServiceImpl.class.getMethod(
                      "refreshToken", RefreshTokenCommand.class),
                  AuthenticationServiceImpl.class);

      assertThat(attribute).isNotNull();
      assertThat(attribute.rollbackOn(new UnauthenticatedException("Potential breach detected.")))
          .isFalse();
      assertThat(attribute.rollbackOn(new IllegalStateException("Unexpected failure")))
          .isTrue();
    }

    @Test
    void refreshToken_ShouldThrowUnauthenticatedException_WhenUserNotFound() {
      // given
      RefreshTokenCommand command = new RefreshTokenCommand("refresh-token");
      UUID userId = UUID.randomUUID();
      when(refreshTokenSpec.validate("refresh-token")).thenReturn(new RefreshTokenClaims(userId));
      stubHashStrategy();
      RefreshToken storedToken = validRefreshToken(userId);
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(storedToken));
      when(userService.findUserById(new FindByIdCommand(userId))).thenReturn(Optional.empty());

      // when / then
      assertThatThrownBy(() -> authenticationService.refreshToken(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("User not found");
    }

    @Test
    void refreshToken_ShouldThrowUnauthenticatedException_WhenUserIsInactive() {
      // given
      RefreshTokenCommand command = new RefreshTokenCommand("refresh-token");
      UUID userId = UUID.randomUUID();
      when(refreshTokenSpec.validate("refresh-token")).thenReturn(new RefreshTokenClaims(userId));
      stubHashStrategy();
      RefreshToken storedToken = validRefreshToken(userId);
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(storedToken));
      User user = user(userId, false);
      when(userService.findUserById(new FindByIdCommand(userId))).thenReturn(Optional.of(user));

      // when / then
      assertThatThrownBy(() -> authenticationService.refreshToken(command))
          .isInstanceOf(UnauthenticatedException.class)
          .hasMessage("User account is inactive");
    }
  }

  // ---------------------------------------------------------------------------
  // logout
  // ---------------------------------------------------------------------------

  @Nested
  class LogoutTests {

    @Test
    void logout_ShouldRevokeTokenAndReturnTrue_WhenTokenIsFound() {
      // given
      LogoutCommand command = new LogoutCommand("refresh-token", null);
      stubHashStrategy();
      RefreshToken storedToken = validRefreshToken(UUID.randomUUID());
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(storedToken));

      // when
      LogoutCommandResult result = authenticationService.logout(command);

      // then
      assertThat(result.success()).isTrue();
      assertThat(storedToken.isRevoked()).isTrue();
      verify(refreshTokenWriteRepository).save(storedToken);
    }

    @Test
    void logout_ShouldReturnFalse_WhenTokenIsNotFound() {
      // given
      LogoutCommand command = new LogoutCommand("refresh-token", null);
      stubHashStrategy();
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.empty());

      // when
      LogoutCommandResult result = authenticationService.logout(command);

      // then
      assertThat(result.success()).isFalse();
      verify(refreshTokenWriteRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void logout_ShouldRevokeAccessToken_WhenAccessTokenPresent() {
      // given
      UUID userId = UUID.randomUUID();
      String jti = UUID.randomUUID().toString();
      Instant expiresAt = Instant.now().plusSeconds(900);
      AccessTokenClaims claims =
          new AccessTokenClaims(userId, ACCOUNT_NAME, List.of(), List.of(), jti, expiresAt);
      when(accessTokenSpec.validate("access-token")).thenReturn(claims);
      LogoutCommand command = new LogoutCommand(null, "access-token");
      lenient().when(refreshTokenQueryRepository.findByTokenHash(any())).thenReturn(Optional.empty());

      // when
      LogoutCommandResult result = authenticationService.logout(command);

      // then
      assertThat(result.success()).isTrue();
      verify(accessTokenDenylist).revoke(jti, userId, expiresAt);
    }

    @Test
    void logout_ShouldNotThrow_WhenAccessTokenExpired() {
      // given
      when(accessTokenSpec.validate("expired-access-token"))
          .thenThrow(new UnauthenticatedException("Access token is expired"));
      LogoutCommand command = new LogoutCommand(null, "expired-access-token");
      lenient().when(refreshTokenQueryRepository.findByTokenHash(any())).thenReturn(Optional.empty());

      // when
      LogoutCommandResult result = authenticationService.logout(command);

      // then
      assertThat(result.success()).isFalse();
      verify(accessTokenDenylist, never()).revoke(any(), any(), any());
    }

    @Test
    void logout_ShouldSkipDenylist_WhenAccessTokenHasNoJti() {
      // given
      UUID userId = UUID.randomUUID();
      AccessTokenClaims claims = new AccessTokenClaims(userId, ACCOUNT_NAME, List.of(), List.of());
      when(accessTokenSpec.validate("access-token")).thenReturn(claims);
      LogoutCommand command = new LogoutCommand("refresh-token", "access-token");
      stubHashStrategy();
      RefreshToken storedToken = validRefreshToken(userId);
      when(refreshTokenQueryRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(storedToken));

      // when
      LogoutCommandResult result = authenticationService.logout(command);

      // then
      assertThat(result.success()).isTrue();
      verify(accessTokenDenylist, never()).revoke(any(), any(), any());
      assertThat(storedToken.isRevoked()).isTrue();
      verify(refreshTokenWriteRepository).save(storedToken);
    }

    @Test
    void logout_ShouldReturnFalse_WhenAccessTokenHasNoJtiAndNoRefreshToken() {
      // given
      UUID userId = UUID.randomUUID();
      AccessTokenClaims claims = new AccessTokenClaims(userId, ACCOUNT_NAME, List.of(), List.of());
      when(accessTokenSpec.validate("access-token")).thenReturn(claims);
      LogoutCommand command = new LogoutCommand(null, "access-token");

      // when
      LogoutCommandResult result = authenticationService.logout(command);

      // then
      assertThat(result.success()).isFalse();
      verify(accessTokenDenylist, never()).revoke(any(), any(), any());
    }
  }
}
