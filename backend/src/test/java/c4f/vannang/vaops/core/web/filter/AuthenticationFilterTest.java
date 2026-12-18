package c4f.vannang.vaops.core.web.filter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import c4f.vannang.vaops.core.security.UserAvailabilityChecker;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.feature.security.AuthenticatedPrincipal;
import c4f.vannang.vaops.shared.feature.security.UserAuthenticationToken;
import c4f.vannang.vaops.shared.feature.token.AccessTokenDenylist;
import c4f.vannang.vaops.shared.feature.token.AccessTokenSpec;
import c4f.vannang.vaops.shared.feature.token.AuthConstant;
import c4f.vannang.vaops.shared.feature.token.claims.AccessTokenClaims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@ExtendWith(MockitoExtension.class)
class AuthenticationFilterTest {

  @Mock private AccessTokenSpec accessTokenSpec;
  @Mock private AccessTokenDenylist accessTokenDenylist;
  @Mock private UserAvailabilityChecker userAvailabilityChecker;
  @Mock private HttpServletRequest request;
  @Mock private HttpServletResponse response;
  @Mock private FilterChain filterChain;

  private AuthenticationFilter filter;

  @BeforeEach
  void setUp() {
    SecurityContextHolder.clearContext();
    filter = new AuthenticationFilter(accessTokenSpec, accessTokenDenylist, userAvailabilityChecker);
  }

  @Test
  void doFilterInternal_shouldPopulateAuthorities_withInternalRolePrefix() throws Exception {
    UUID userId = UUID.randomUUID();
    List<String> roles = List.of("ADMIN");
    List<String> permissions = List.of("USER:READ", "ROLE:CREATE");
    AccessTokenClaims claims = new AccessTokenClaims(userId, "admin.user", roles, permissions,
        "jti-123", Instant.now().plusSeconds(900));

    when(request.getCookies()).thenReturn(
        new Cookie[] { new Cookie(AuthConstant.ACCESS_TOKEN_KEY, "sample-valid-token") });
    when(accessTokenSpec.validate("sample-valid-token")).thenReturn(claims);
    when(accessTokenDenylist.isRevoked(claims.jti())).thenReturn(false);

    filter.doFilterInternal(request, response, filterChain);

    UserAuthenticationToken auth = (UserAuthenticationToken) SecurityContextHolder.getContext().getAuthentication();
    assertNotNull(auth);

    AuthenticatedPrincipal principal = auth.getPrincipal();
    assertEquals(userId, principal.userId());
    assertEquals("admin.user", principal.accountName());
    assertEquals(roles, principal.roles()); // Raw "ADMIN" in principal
    assertEquals(permissions, principal.permissions());

    List<String> authorityStrings = auth.getAuthorities().stream()
        .map(t -> t.getAuthority())
        .toList();

    // Internal Spring Security GrantedAuthorities have ROLE_ prefix for roles
    assertTrue(authorityStrings.contains("ROLE_ADMIN"));
    assertTrue(authorityStrings.contains("USER:READ"));
    assertTrue(authorityStrings.contains("ROLE:CREATE"));

    verify(userAvailabilityChecker).checkAvailable(userId);
    verify(filterChain).doFilter(request, response);
  }

  @Test
  void doFilterInternal_shouldPropagateUnavailableUser_withoutAuthenticationOrFilterChain() throws Exception {
    UUID userId = UUID.randomUUID();
    AccessTokenClaims claims = new AccessTokenClaims(userId, "admin.user", List.of("ADMIN"), List.of());

    when(request.getCookies()).thenReturn(
        new Cookie[] { new Cookie(AuthConstant.ACCESS_TOKEN_KEY, "sample-valid-token") });
    when(accessTokenSpec.validate("sample-valid-token")).thenReturn(claims);
    UnauthenticatedException failure = new UnauthenticatedException("user unavailable");
    doThrow(failure).when(userAvailabilityChecker).checkAvailable(userId);

    UnauthenticatedException thrown = assertThrows(
        UnauthenticatedException.class,
        () -> filter.doFilterInternal(request, response, filterChain));
    assertEquals(failure, thrown);

    assertNull(SecurityContextHolder.getContext().getAuthentication());
    verify(filterChain, never()).doFilter(request, response);
  }

  @Test
  void shouldNotFilter_shouldReturnTrue_forLogoutPath() {
    when(request.getServletPath()).thenReturn("/api/v1/iam/auth/logout");
    assertTrue(filter.shouldNotFilter(request));

    when(request.getServletPath()).thenReturn("/api/v1/iam/auth/refresh");
    assertFalse(filter.shouldNotFilter(request));
  }

  @Test
  void doFilterInternal_ShouldSkipDenylistLookup_WhenJtiIsNull() throws Exception {
    UUID userId = UUID.randomUUID();
    AccessTokenClaims claims = new AccessTokenClaims(userId, "legacy.user", List.of(), List.of());

    when(request.getCookies()).thenReturn(
        new Cookie[] { new Cookie(AuthConstant.ACCESS_TOKEN_KEY, "legacy-token") });
    when(accessTokenSpec.validate("legacy-token")).thenReturn(claims);

    filter.doFilterInternal(request, response, filterChain);

    verify(accessTokenDenylist, never()).isRevoked(any());
    assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    verify(filterChain).doFilter(request, response);
  }

  @Test
  void doFilterInternal_ShouldLeaveRequestUnauthenticated_WhenJtiIsRevoked() throws Exception {
    UUID userId = UUID.randomUUID();
    AccessTokenClaims claims = new AccessTokenClaims(userId, "revoked.user", List.of(), List.of(),
        "revoked-jti", Instant.now().plusSeconds(900));

    when(request.getCookies()).thenReturn(
        new Cookie[] { new Cookie(AuthConstant.ACCESS_TOKEN_KEY, "revoked-token") });
    when(accessTokenSpec.validate("revoked-token")).thenReturn(claims);
    when(accessTokenDenylist.isRevoked("revoked-jti")).thenReturn(true);

    filter.doFilterInternal(request, response, filterChain);

    assertNull(SecurityContextHolder.getContext().getAuthentication());
    verify(userAvailabilityChecker, never()).checkAvailable(any());
    verify(filterChain).doFilter(request, response);
  }
}
