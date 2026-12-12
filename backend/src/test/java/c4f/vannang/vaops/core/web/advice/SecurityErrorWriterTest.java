package c4f.vannang.vaops.core.web.advice;

import static org.assertj.core.api.Assertions.assertThat;

import c4f.vannang.vaops.shared.enumeration.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

class SecurityErrorWriterTest {

  private SecurityErrorWriter writer;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper();
    objectMapper.findAndRegisterModules();
    writer = new SecurityErrorWriter(objectMapper);
    MDC.clear();
  }

  @Test
  void writesUnauthorizedOnAuthenticationException() throws Exception {
    // given
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/v1/iam/profile");
    MockHttpServletResponse response = new MockHttpServletResponse();

    // when
    writer.write(request, response, new BadCredentialsException("bad credentials"));

    // then
    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentType()).contains("application/json");
    JsonNode body = objectMapper.readTree(response.getContentAsString());
    assertThat(body.get("code").asText()).isEqualTo(ErrorCode.UNAUTHENTICATED.code());
    assertThat(body.get("status").asInt()).isEqualTo(401);
  }

  @Test
  void writesForbiddenOnAccessDeniedException() throws Exception {
    // given
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/v1/iam/admin");
    MockHttpServletResponse response = new MockHttpServletResponse();

    // when
    writer.write(request, response, new AccessDeniedException("denied"));

    // then
    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getContentType()).contains("application/json");
    JsonNode body = objectMapper.readTree(response.getContentAsString());
    assertThat(body.get("code").asText()).isEqualTo(ErrorCode.UNAUTHORIZED.code());
    assertThat(body.get("status").asInt()).isEqualTo(403);
  }
}
