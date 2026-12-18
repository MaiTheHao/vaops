package c4f.vannang.vaops.core.web.advice;

import c4f.vannang.vaops.core.web.filter.RequestTraceFilter;
import c4f.vannang.vaops.shared.enumeration.ErrorCode;
import c4f.vannang.vaops.shared.exception.ErrorResponse;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
public class SecurityErrorWriter {

  private final ObjectMapper objectMapper;

  public SecurityErrorWriter(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public void write(HttpServletRequest request, HttpServletResponse response, RuntimeException ex)
      throws IOException {
    if (response.isCommitted()) {
      log.warn("Response already committed, skipping security error body for {}", ex.getClass().getSimpleName());
      return;
    }
    if (ex instanceof AuthenticationException) {
      log.warn("Authentication failed: {}", ex.getMessage());
      writeBody(
          request,
          response,
          HttpStatus.UNAUTHORIZED,
          ErrorCode.UNAUTHENTICATED,
          "Authentication failed. Please sign in again.");
    } else if (ex instanceof AccessDeniedException) {
      log.warn("Access denied: {}", ex.getMessage());
      writeBody(
          request,
          response,
          HttpStatus.FORBIDDEN,
          ErrorCode.UNAUTHORIZED,
          "Insufficient permissions");
    } else {
      throw ex;
    }
  }

  private void writeBody(
      HttpServletRequest request,
      HttpServletResponse response,
      HttpStatus status,
      ErrorCode errorCode,
      String message)
      throws IOException {
    String requestId = MDC.get(RequestTraceFilter.MDC_KEY);
    if (!StringUtils.hasText(requestId)) {
      requestId = "N/A";
    }
    String path = request != null ? request.getRequestURI() : "N/A";
    ErrorResponse body =
        ErrorResponse.of(status.value(), errorCode.code(), message, path, requestId, null);
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8");
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    objectMapper.writeValue(response.getWriter(), body);
  }
}
