package c4f.vannang.vaops.shared.feature.token.provider;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.shared.exception.TokenExpiredException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.feature.token.RefreshTokenSpec;
import c4f.vannang.vaops.shared.feature.token.claims.RefreshTokenClaims;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public final class JwtRefreshTokenProvider implements RefreshTokenSpec {

  private final SecretKey refreshKey;
  private final SecretKey previousKey;
  private final AuthProperties authProperties;

  public JwtRefreshTokenProvider(AuthProperties authProperties) {
    this.authProperties = authProperties;
    this.refreshKey = Keys.hmacShaKeyFor(
        authProperties.getJwt().getRefreshSecret().getBytes(StandardCharsets.UTF_8));
    String previousSecret = authProperties.getJwt().getPreviousRefreshSecret();
    this.previousKey = (previousSecret != null && !previousSecret.isBlank())
        ? Keys.hmacShaKeyFor(previousSecret.getBytes(StandardCharsets.UTF_8))
        : null;
  }

  @Override
  public String generate(RefreshTokenClaims claims) {
    Instant now = Instant.now();
    Instant expiry = now.plusMillis(authProperties.getJwt().getRefreshExpirationMs());

    return Jwts.builder()
        .header().keyId(authProperties.getJwt().getRefreshKeyId()).and()
        .issuer(authProperties.getJwt().getIssuer())
        .subject(claims.userId().toString())
        .id(UUID.randomUUID().toString())
        .audience().add(authProperties.getJwt().getAudience()).and()
        .issuedAt(Date.from(now))
        .expiration(Date.from(expiry))
        .signWith(refreshKey)
        .compact();
  }

  private Claims parseClaims(String token) {
    try {
      return Jwts.parser()
          .verifyWith(refreshKey)
          .requireIssuer(authProperties.getJwt().getIssuer())
          .requireAudience(authProperties.getJwt().getAudience())
          .build()
          .parseSignedClaims(token)
          .getPayload();
    } catch (SignatureException e) {
      if (previousKey == null) {
        throw e;
      }
      return Jwts.parser()
          .verifyWith(previousKey)
          .requireIssuer(authProperties.getJwt().getIssuer())
          .requireAudience(authProperties.getJwt().getAudience())
          .build()
          .parseSignedClaims(token)
          .getPayload();
    }
  }

  @Override
  public RefreshTokenClaims validate(String token) {
    try {
      Claims claims = parseClaims(token);

      return new RefreshTokenClaims(UUID.fromString(claims.getSubject()));
    } catch (ExpiredJwtException e) {
      throw new TokenExpiredException("Refresh token expired");
    } catch (Exception e) {
      throw new UnauthenticatedException("Invalid refresh token");
    }
  }
}
