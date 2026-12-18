package c4f.vannang.vaops.module.iam.internal.service.impl;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.module.iam.internal.domain.Permission;
import c4f.vannang.vaops.module.iam.internal.domain.RefreshToken;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.dto.FindByAccountNameCommand;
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
import c4f.vannang.vaops.module.iam.internal.service.AuthenticationService;
import c4f.vannang.vaops.module.iam.internal.service.PermissionService;
import c4f.vannang.vaops.module.iam.internal.service.RoleService;
import c4f.vannang.vaops.module.iam.internal.service.UserRoleService;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.module.iam.internal.util.PermissionUtils;
import c4f.vannang.vaops.shared.enumeration.DeterministicHashAlgorithm;
import c4f.vannang.vaops.shared.exception.AbstractPlatformException;
import c4f.vannang.vaops.shared.exception.InternalServerException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.feature.crypto.DeterministicHashStrategy;
import c4f.vannang.vaops.shared.feature.crypto.DeterministicHashStrategyFactory;
import c4f.vannang.vaops.shared.feature.token.AccessTokenDenylist;
import c4f.vannang.vaops.shared.feature.token.AccessTokenSpec;
import c4f.vannang.vaops.shared.feature.token.RefreshTokenSpec;
import c4f.vannang.vaops.shared.feature.token.claims.AccessTokenClaims;
import c4f.vannang.vaops.shared.feature.token.claims.RefreshTokenClaims;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
class AuthenticationServiceImpl implements AuthenticationService {

  private final UserService userService;
  private final UserRoleService userRoleService;
  private final RoleService roleService;
  private final PermissionService permissionService;
  private final AccessTokenSpec accessTokenSpec;
  private final AccessTokenDenylist accessTokenDenylist;
  private final RefreshTokenSpec refreshTokenSpec;
  private final AuthProperties authProperties;
  private final RefreshTokenQueryRepository refreshTokenQueryRepository;
  private final RefreshTokenWriteRepository refreshTokenWriteRepository;
  private final DeterministicHashStrategyFactory deterministicHashStrategyFactory;

  @Override
  public LoginCommandResult login(LoginCommand command) {
    try {
      User user = userService.verifyCredentials(
          new FindByAccountNameCommand(command.accountName()), command.password());
      UUID userId = user.getId();

      AccessTokenClaims accessClaims = buildAccessTokenClaims(userId, user.getAccountName().value());
      RefreshTokenClaims refreshClaims = new RefreshTokenClaims(userId);
      String accessToken = accessTokenSpec.generate(accessClaims);
      String refreshToken = refreshTokenSpec.generate(refreshClaims);

      String tokenHash = deterministicHashStrategyFactory.getStrategy(DeterministicHashAlgorithm.SHA_256).hash(refreshToken);
      Instant expiredAt = Instant.now().plusMillis(authProperties.getJwt().getRefreshExpirationMs());

      refreshTokenWriteRepository.save(RefreshToken.create(userId, tokenHash, expiredAt));
      userService.recordSuccessfulLogin(new RecordSuccessfulLoginCommand(userId));
      return new LoginCommandResult(accessToken, refreshToken);
    } catch (AbstractPlatformException ex) {
      throw ex;
    } catch (Exception ex) {
      log.error("Unexpected error while logging in", ex);
      throw new InternalServerException("Unexpected error while logging in. Please try again.", ex);
    }
  }

  @Override
  public RegisterCommandResult register(RegisterCommand command) {
    try {
      RegisterUserCommand registerCommand = new RegisterUserCommand(
          command.accountName(),
          command.password(),
          command.displayName(),
          command.avatarUrl());

      User registeredUser = userService.register(registerCommand);
      userRoleService.assignDefaultRoleToUser(registeredUser.getId());

      return new RegisterCommandResult(
          registeredUser.getId(),
          registeredUser.getAccountName().value(),
          registeredUser.getDisplayName() != null ? registeredUser.getDisplayName().value() : null,
          registeredUser.getAvatarUrl() != null ? registeredUser.getAvatarUrl().value() : null);
    } catch (AbstractPlatformException e) {
      throw e;
    } catch (Exception e) {
      log.error("Unexpected error during registration for account: {}", command.accountName(), e);
      throw new InternalServerException("Unexpected error while registering. Please try again.", e);
    }
  }

  @Override
  @Transactional(noRollbackFor = UnauthenticatedException.class)
  public RefreshTokenCommandResult refreshToken(RefreshTokenCommand command) {
    RefreshTokenClaims claims = refreshTokenSpec.validate(command.refreshToken());
    DeterministicHashStrategy hashStrategy = deterministicHashStrategyFactory.getStrategy(DeterministicHashAlgorithm.SHA_256);

    String tokenHash = hashStrategy.hash(command.refreshToken());
    RefreshToken storedToken = refreshTokenQueryRepository
        .findByTokenHash(tokenHash)
        .orElseThrow(() -> new UnauthenticatedException("Invalid refresh token"));

    if (storedToken.isExpired())
      throw new UnauthenticatedException("Refresh token is expired");

    if (storedToken.isRevoked()) {
      Instant revokedAt = storedToken.getRevokedAt();
      boolean withinGraceWindow = revokedAt != null
          && Instant.now().isBefore(revokedAt.plusSeconds(authProperties.getRefreshGraceWindowSeconds()));

      if (!withinGraceWindow) {
        List<RefreshToken> activeTokens = refreshTokenQueryRepository.findValidRefreshTokensByUserId(claims.userId());
        activeTokens.forEach(refreshToken -> refreshToken.revoke());
        refreshTokenWriteRepository.saveAll(activeTokens);

        throw new UnauthenticatedException("Refresh token has been revoked previously. Potential breach detected.");
      }

      throw new UnauthenticatedException("Refresh token has already been used within grace window.");
    }

    User user = userService
        .findUserById(new FindByIdCommand(claims.userId()))
        .orElseThrow(() -> new UnauthenticatedException("User not found"));

    if (!user.isActive())
      throw new UnauthenticatedException("User account is inactive");

    List<RefreshToken> tokensToSave = new ArrayList<>();
    storedToken.revoke();
    tokensToSave.add(storedToken);

    AccessTokenClaims accessClaims = buildAccessTokenClaims(claims.userId(), user.getAccountName().value());
    RefreshTokenClaims refreshClaims = new RefreshTokenClaims(claims.userId());
    String newAccessToken = accessTokenSpec.generate(accessClaims);
    String newRefreshToken = refreshTokenSpec.generate(refreshClaims);
    String newTokenHash = hashStrategy.hash(newRefreshToken);

    Instant expiredAt = Instant.now().plusMillis(authProperties.getJwt().getRefreshExpirationMs());
    RefreshToken newEntity = RefreshToken.create(claims.userId(), newTokenHash, expiredAt);
    tokensToSave.add(newEntity);
    refreshTokenWriteRepository.saveAll(tokensToSave);

    return new RefreshTokenCommandResult(newAccessToken, newRefreshToken);
  }

  @Override
  public LogoutCommandResult logout(LogoutCommand command) {
    boolean accessRevoked = false;
    String accessToken = command.accessToken();
    if (accessToken != null && !accessToken.isBlank()) {
      try {
        AccessTokenClaims claims = accessTokenSpec.validate(accessToken);
        if (claims.jti() != null && !claims.jti().isBlank()) {
          accessTokenDenylist.revoke(claims.jti(), claims.userId(), claims.expiresAt());
          accessRevoked = true;
        }
      } catch (AbstractPlatformException ignored) {
        log.debug("Ignoring access token revocation failure during logout");
      }
    }

    boolean refreshRevoked = false;
    String refreshToken = command.refreshToken();
    if (refreshToken != null && !refreshToken.isBlank()) {
      String tokenHash = deterministicHashStrategyFactory
          .getStrategy(DeterministicHashAlgorithm.SHA_256)
          .hash(refreshToken);

      Optional<RefreshToken> storedToken = refreshTokenQueryRepository.findByTokenHash(tokenHash);

      if (storedToken.isPresent()) {
        storedToken.get().revoke();
        refreshTokenWriteRepository.save(storedToken.get());
        refreshRevoked = true;
      }
    }

    return new LogoutCommandResult(accessRevoked || refreshRevoked);
  }

  private AccessTokenClaims buildAccessTokenClaims(UUID userId, String accountName) {
    List<Role> roles = roleService.getRolesByUserId(userId);
    List<Permission> permissions = permissionService.getPermissionsByUserId(userId);

    List<String> roleCodes = roles.stream()
        .map(role -> role.getCode().value())
        .toList();
    List<String> permissionCodes = permissions.stream()
        .map(permission -> PermissionUtils.format(
            permission.getResource().value(),
            permission.getAction().value()))
        .toList();

    return new AccessTokenClaims(userId, accountName, roleCodes, permissionCodes);
  }
}
