package c4f.vannang.vaops.shared.feature.token.provider;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.shared.exception.TokenExpiredException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.feature.token.AccessTokenSpec;
import c4f.vannang.vaops.shared.feature.token.claims.AccessTokenClaims;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public final class JwtAccessTokenProvider implements AccessTokenSpec {

  private final SecretKey accessKey;
  private final SecretKey previousKey;
  private final AuthProperties authProperties;

  public JwtAccessTokenProvider(AuthProperties authProperties) {
    this.authProperties = authProperties;
    this.accessKey = Keys.hmacShaKeyFor(
        authProperties.getJwt().getAccessSecret().getBytes(StandardCharsets.UTF_8));
    String previousSecret = authProperties.getJwt().getPreviousAccessSecret();
    this.previousKey = (previousSecret != null && !previousSecret.isBlank())
        ? Keys.hmacShaKeyFor(previousSecret.getBytes(StandardCharsets.UTF_8))
        : null;
  }

  @Override
  public String generate(AccessTokenClaims claims) {
    Instant now = Instant.now();
    Instant expiry = now.plusMillis(authProperties.getJwt().getAccessExpirationMs());
    String jti = claims.jti() != null ? claims.jti() : UUID.randomUUID().toString();

    return Jwts.builder()
        .header().keyId(authProperties.getJwt().getAccessKeyId()).and()
        .issuer(authProperties.getJwt().getIssuer())
        .subject(claims.accountName())
        .id(jti)
        .audience().add(authProperties.getJwt().getAudience()).and()
        .claim("userId", claims.userId().toString())
        .claim("roles", claims.roles())
        .claim("permissions", claims.permissions())
        .issuedAt(Date.from(now))
        .expiration(Date.from(expiry))
        .signWith(accessKey)
        .compact();
  }

  private Claims parseClaims(String token) {
    try {
      return Jwts.parser()
          .verifyWith(accessKey)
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
  @SuppressWarnings("unchecked")
  public AccessTokenClaims validate(String token) {
    try {
      Claims claims = parseClaims(token);

      String userIdStr = claims.get("userId", String.class);
      if (userIdStr == null) {
        throw new UnauthenticatedException("Invalid token claims");
      }

      List<String> roles = claims.get("roles", List.class);
      List<String> permissions = claims.get("permissions", List.class);

      return new AccessTokenClaims(
          UUID.fromString(userIdStr),
          claims.getSubject(),
          roles != null ? roles : List.of(),
          permissions != null ? permissions : List.of(),
          claims.getId(),
          claims.getExpiration().toInstant()
      );
    } catch (ExpiredJwtException e) {
      throw new TokenExpiredException("Access token expired");
    } catch (Exception e) {
      throw new UnauthenticatedException("Invalid token");
    }
  }
}