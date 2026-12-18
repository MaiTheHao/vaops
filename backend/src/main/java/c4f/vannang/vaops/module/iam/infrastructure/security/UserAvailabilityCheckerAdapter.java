package c4f.vannang.vaops.module.iam.infrastructure.security;

import c4f.vannang.vaops.core.security.UserAvailabilityChecker;
import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class UserAvailabilityCheckerAdapter implements UserAvailabilityChecker {

  private final UserService userService;

  @Override
  public void checkAvailable(UUID userId) {
    userService.checkAvailableUser(new CheckAvailableUserCommand(userId));
  }
}
