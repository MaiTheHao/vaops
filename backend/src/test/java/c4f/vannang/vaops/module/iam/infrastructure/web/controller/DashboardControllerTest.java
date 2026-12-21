package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import c4f.vannang.vaops.core.web.filter.AuthenticationFilter;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.DashboardSummaryWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.RoleDistributionWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserStatsWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserWebResponseDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.DashboardWebMapper;
import c4f.vannang.vaops.module.iam.internal.dto.DashboardSummaryResult;
import c4f.vannang.vaops.module.iam.internal.service.DashboardService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DashboardController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(DashboardControllerTest.MethodSecurityConfig.class)
class DashboardControllerTest {

  @TestConfiguration
  @EnableMethodSecurity
  static class MethodSecurityConfig {
  }

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private DashboardService dashboardService;

  @MockitoBean
  private DashboardWebMapper dashboardWebMapper;

  @MockitoBean
  private AuthenticationFilter authenticationFilter;

  private DashboardSummaryWebResponse dashboardResponse() {
    UUID userId = UUID.randomUUID();
    UUID roleId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-20T08:00:00Z");
    UserWebResponseDto recentUser = new UserWebResponseDto(
        userId, "admin", "Quản trị viên", null, true, List.of(), now, now, now);
    return new DashboardSummaryWebResponse(
        new UserStatsWebResponse(20, 18, 2),
        4,
        27,
        List.of(new RoleDistributionWebResponse(roleId, "USER",
            "Standard User with basic privileges", 9, 50.0)),
        List.of(recentUser),
        List.of(recentUser));
  }

  private void stubSummary() {
    when(dashboardService.getSummary()).thenReturn(new DashboardSummaryResult(
        20, 18, 2, 4, 27, List.of(), List.of(), List.of()));
    when(dashboardWebMapper.toWebResponse(any())).thenReturn(dashboardResponse());
  }

  @Test
  @WithMockUser(authorities = "DASHBOARD:READ")
  @DisplayName("GET /dashboard/summary returns dashboard JSON for DASHBOARD:READ")
  void getSummary_returnsDashboardJson() throws Exception {
    stubSummary();

    mockMvc.perform(get("/api/v1/iam/dashboard/summary"))
        .andDo(print())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userStats.total").value(20))
        .andExpect(jsonPath("$.userStats.active").value(18))
        .andExpect(jsonPath("$.userStats.inactive").value(2))
        .andExpect(jsonPath("$.roleCount").value(4))
        .andExpect(jsonPath("$.permissionCount").value(27))
        .andExpect(jsonPath("$.roleDistribution[0].roleCode").value("USER"))
        .andExpect(jsonPath("$.roleDistribution[0].percentage").value(50.0))
        .andExpect(jsonPath("$.recentUsers[0].accountName").value("admin"))
        .andExpect(jsonPath("$.recentLogins[0].accountName").value("admin"));
  }

  @Test
  @WithMockUser(roles = "SUPER_ADMIN")
  @DisplayName("GET /dashboard/summary returns 200 for SUPER_ADMIN without DASHBOARD:READ")
  void getSummary_superAdminAllowed() throws Exception {
    stubSummary();

    mockMvc.perform(get("/api/v1/iam/dashboard/summary"))
        .andExpect(status().isOk());
  }

  @Test
  @WithMockUser(authorities = "PROFILE:READ")
  @DisplayName("GET /dashboard/summary returns 403 without DASHBOARD:READ")
  void getSummary_withoutDashboardRead_returns403() throws Exception {
    mockMvc.perform(get("/api/v1/iam/dashboard/summary"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(dashboardService);
  }
}
