package c4f.vannang.vaops.module.iam.internal.service;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.CreateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByAccountNameCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordFailedLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RegisterUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.SoftDeleteUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ToggleUserStatusCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UserSearchCriteria;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;

public interface UserService {
  User register(RegisterUserCommand dto);
  UserWithRoles createUser(CreateUserCommand command);
  UserWithRoles updateUser(UpdateUserCommand command);
  UserWithRoles getUserDetails(UUID userId);
  List<Role> getUserRoles(UUID userId);
  Page<UserWithRoles> searchUsers(UserSearchCriteria criteria);
  Optional<User> findUserById(FindByIdCommand command);
  Optional<User> findUserByAccountName(FindByAccountNameCommand command);
  User verifyCredentials(FindByAccountNameCommand command, String rawPassword);
  void checkAvailableUser(CheckAvailableUserCommand command);
  void softDelete(SoftDeleteUserCommand command);
  void softDeleteUser(UUID userId, UUID deletedBy);
  void deleteOwnAccount(UUID userId);
  void hardDeleteUser(UUID userId);
  void toggleStatus(ToggleUserStatusCommand command);
  void recordSuccessfulLogin(RecordSuccessfulLoginCommand command);
  void recordFailedLogin(RecordFailedLoginCommand command);
}
