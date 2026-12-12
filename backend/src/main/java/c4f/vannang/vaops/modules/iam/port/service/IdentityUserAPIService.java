package c4f.vannang.vaops.modules.iam.port.service;

import java.util.Optional;

import c4f.vannang.vaops.modules.iam.port.dto.CheckAvailableUserQuery;
import c4f.vannang.vaops.modules.iam.port.dto.FindByIdQuery;
import c4f.vannang.vaops.modules.iam.port.dto.FindForAuthQuery;
import c4f.vannang.vaops.modules.iam.port.dto.RecordFailedLoginRequest;
import c4f.vannang.vaops.modules.iam.port.dto.RecordSuccessfulLoginRequest;
import c4f.vannang.vaops.modules.iam.port.dto.RegisterRequest;
import c4f.vannang.vaops.modules.iam.port.dto.UserAuthDto;
import c4f.vannang.vaops.modules.iam.port.dto.UserDto;

public interface IdentityUserAPIService {

  Optional<UserAuthDto> getUserForAuth(FindForAuthQuery query);

  UserDto verifyCredentials(String accountName, String rawPassword);

  void checkAvailableUser(CheckAvailableUserQuery query);

  void recordSuccessfulLogin(RecordSuccessfulLoginRequest command);

  void recordFailedLogin(RecordFailedLoginRequest command);

  UserDto register(RegisterRequest registerDto);

  Optional<UserDto> getUserById(FindByIdQuery query);
}
