package c4f.vannang.vaops.module.iam.port.service.impl;

import c4f.vannang.vaops.core.security.UserAvailabilityChecker;
import c4f.vannang.vaops.module.iam.port.dto.CheckAvailableUserQuery;
import c4f.vannang.vaops.module.iam.port.service.IdentityUserAPIService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class IamUserAvailabilityChecker implements UserAvailabilityChecker {

  private final IdentityUserAPIService identityUserAPIService;

  @Override
  public void checkAvailable(UUID userId) {
    identityUserAPIService.checkAvailableUser(new CheckAvailableUserQuery(userId));
  }
}
