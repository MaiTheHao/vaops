package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.DashboardSummaryWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.DashboardWebMapper;
import c4f.vannang.vaops.module.iam.internal.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/iam/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Home dashboard summary statistics")
public class DashboardController {

  private final DashboardService dashboardService;
  private final DashboardWebMapper dashboardWebMapper;

  @GetMapping("/summary")
  @PreAuthorize("hasAuthority('DASHBOARD:READ') or hasRole('SUPER_ADMIN')")
  @Operation(summary = "Get home dashboard summary: user/role/permission counts, role distribution, recent users and recent logins")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Dashboard summary retrieved successfully"),
      @ApiResponse(responseCode = "401", description = "Unauthenticated"),
      @ApiResponse(responseCode = "403", description = "Forbidden")
  })
  public ResponseEntity<DashboardSummaryWebResponse> getSummary() {
    return ResponseEntity.ok(dashboardWebMapper.toWebResponse(dashboardService.getSummary()));
  }
}
