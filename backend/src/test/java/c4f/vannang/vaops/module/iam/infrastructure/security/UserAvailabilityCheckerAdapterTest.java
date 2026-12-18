package c4f.vannang.vaops.module.iam.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import c4f.vannang.vaops.core.security.UserAvailabilityChecker;
import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserAvailabilityCheckerAdapterTest {

  @Mock private UserService userService;

  @InjectMocks private UserAvailabilityCheckerAdapter checker;

  @Test
  void delegatesToUserServiceWithSameUuid() {
    UUID userId = UUID.randomUUID();

    checker.checkAvailable(userId);

    ArgumentCaptor<CheckAvailableUserCommand> captor =
        ArgumentCaptor.forClass(CheckAvailableUserCommand.class);
    verify(userService).checkAvailableUser(captor.capture());
    assertEquals(userId, captor.getValue().userId());
  }

  @Test
  void propagatesUnavailableUserExceptionUnchanged() {
    UUID userId = UUID.randomUUID();
    UnauthenticatedException failure = new UnauthenticatedException("user unavailable");
    doThrow(failure).when(userService)
        .checkAvailableUser(new CheckAvailableUserCommand(userId));

    UnauthenticatedException thrown =
        assertThrows(UnauthenticatedException.class, () -> checker.checkAvailable(userId));
    assertSame(failure, thrown);
  }

  @Test
  void singleUserAvailabilityCheckerImplementation() {
    JavaClasses classes = new ClassFileImporter().importPackages("c4f.vannang.vaops");

    List<String> implementations = classes.stream()
        .filter(clazz -> !clazz.isInterface()
            && !clazz.getSimpleName().contains("Mock")
            && !clazz.getSimpleName().contains("Mockito"))
        .filter(clazz -> clazz.isAssignableTo(UserAvailabilityChecker.class)
            && !clazz.getName().equals(UserAvailabilityChecker.class.getName()))
        .map(clazz -> clazz.getName())
        .toList();

    assertEquals(
        List.of(UserAvailabilityCheckerAdapter.class.getName()), implementations);
  }
}
