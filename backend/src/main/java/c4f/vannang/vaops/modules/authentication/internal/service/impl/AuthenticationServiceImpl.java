package c4f.vannang.vaops.modules.authentication.internal.service.impl;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.modules.authentication.internal.domain.RefreshToken;
import c4f.vannang.vaops.modules.authentication.internal.dto.LoginCommand;
import c4f.vannang.vaops.modules.authentication.internal.dto.LoginCommandResult;
import c4f.vannang.vaops.modules.authentication.internal.dto.LogoutCommand;
import c4f.vannang.vaops.modules.authentication.internal.dto.LogoutCommandResult;
import c4f.vannang.vaops.modules.authentication.internal.dto.RefreshTokenCommand;
import c4f.vannang.vaops.modules.authentication.internal.dto.RefreshTokenCommandResult;
import c4f.vannang.vaops.modules.authentication.internal.dto.RegisterCommand;
import c4f.vannang.vaops.modules.authentication.internal.dto.RegisterCommandResult;
import c4f.vannang.vaops.modules.authentication.internal.repository.RefreshTokenQueryRepository;
import c4f.vannang.vaops.modules.authentication.internal.repository.RefreshTokenWriteRepository;
import c4f.vannang.vaops.modules.authentication.internal.service.AuthenticationService;
import c4f.vannang.vaops.modules.authorization.port.dto.PermissionDto;
import c4f.vannang.vaops.modules.authorization.port.dto.RoleDto;
import c4f.vannang.vaops.modules.authorization.port.service.AuthorizationAPIService;
import c4f.vannang.vaops.modules.authorization.port.util.PermissionUtils;
import c4f.vannang.vaops.modules.identity.port.dto.FindByIdQuery;
import c4f.vannang.vaops.modules.identity.port.dto.RecordSuccessfulLoginRequest;
import c4f.vannang.vaops.modules.identity.port.dto.RegisterRequest;
import c4f.vannang.vaops.modules.identity.port.dto.UserDto;
import c4f.vannang.vaops.modules.identity.port.service.IdentityUserAPIService;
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
@RequiredArgsConstructor
class AuthenticationServiceImpl implements AuthenticationService {

  private final IdentityUserAPIService identityUserService;
  private final AccessTokenSpec accessTokenSpec;
  private final AccessTokenDenylist denylist;
  private final RefreshTokenSpec refreshTokenSpec;
  private final AuthProperties authProperties;
  private final RefreshTokenQueryRepository refreshTokenQueryRepository;
  private final RefreshTokenWriteRepository refreshTokenWriteRepository;
  private final DeterministicHashStrategyFactory deterministicHashStrategyFactory;
  private final AuthorizationAPIService authorizationAPIService;

  @Override
  public LoginCommandResult login(LoginCommand command) {
    try {
      UserDto user = identityUserService.verifyCredentials(command.accountName(), command.password());
      UUID userId = user.id();

      AccessTokenClaims accessClaims = buildAccessTokenClaims(userId, user.accountName());
      RefreshTokenClaims refreshClaims = new RefreshTokenClaims(userId);
      String accessToken = accessTokenSpec.generate(accessClaims);
      String refreshToken = refreshTokenSpec.generate(refreshClaims);

      String tokenHash = deterministicHashStrategyFactory.getStrategy(DeterministicHashAlgorithm.SHA_256).hash(refreshToken);
      Instant expiredAt = Instant.now().plusMillis(authProperties.getJwt().getRefreshExpirationMs());

      refreshTokenWriteRepository.save(RefreshToken.create(userId, tokenHash, expiredAt));
      identityUserService.recordSuccessfulLogin(new RecordSuccessfulLoginRequest(userId));
      return new LoginCommandResult(accessToken, refreshToken);
    } catch (AbstractPlatformException ex) {
      throw ex;
    } catch (Exception ex) {
      log.error("Unexpected error while logging in", ex);
      throw new InternalServerException("Unexpected error while logging in. Please try again.", ex);
    }
  }

  @Override
  @Transactional
  public RegisterCommandResult register(RegisterCommand command) {
    try {
      RegisterRequest identityRegisterRequest = new RegisterRequest(command.accountName(), command.password(),
          command.displayName(),
          command.avatarUrl());

      UserDto registeredUser = identityUserService.register(identityRegisterRequest);
      authorizationAPIService.assignDefaultRoleToUser(registeredUser.id());

      return new RegisterCommandResult(registeredUser.id(), registeredUser.accountName(),
          registeredUser.displayName(), registeredUser.avatarUrl());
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

    UserDto user = identityUserService
        .getUserById(new FindByIdQuery(claims.userId()))
        .orElseThrow(() -> new UnauthenticatedException("User not found"));

    if (!user.active())
      throw new UnauthenticatedException("User account is inactive");

    List<RefreshToken> tokensToSave = new ArrayList<>();
    storedToken.revoke();
    tokensToSave.add(storedToken);

    AccessTokenClaims accessClaims = buildAccessTokenClaims(claims.userId(), user.accountName());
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
  @Transactional
  public LogoutCommandResult logout(LogoutCommand command) {
    boolean accessRevoked = false;
    String accessToken = command.accessToken();
    if (accessToken != null && !accessToken.isBlank()) {
      try {
        AccessTokenClaims claims = accessTokenSpec.validate(accessToken);
        if (claims.jti() != null && !claims.jti().isBlank()) {
          denylist.revoke(claims.jti(), claims.userId(), claims.expiresAt());
        }
        accessRevoked = true;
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
    List<RoleDto> roleDtos = authorizationAPIService.getRolesByUserId(userId);
    List<PermissionDto> permDtos = authorizationAPIService.getPermissionsByUserId(userId);

    List<String> roles = roleDtos.stream().map(RoleDto::code).toList();
    List<String> permissions = permDtos.stream().map(PermissionUtils::format).toList();

    return new AccessTokenClaims(userId, accountName, roles, permissions);
  }
}
