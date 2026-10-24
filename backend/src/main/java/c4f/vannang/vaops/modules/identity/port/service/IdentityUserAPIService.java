package c4f.vannang.vaops.modules.identity.port.service;

import java.util.Optional;

import c4f.vannang.vaops.modules.identity.port.dto.CheckAvailableUserQuery;
import c4f.vannang.vaops.modules.identity.port.dto.FindByIdQuery;
import c4f.vannang.vaops.modules.identity.port.dto.FindForAuthQuery;
import c4f.vannang.vaops.modules.identity.port.dto.RecordFailedLoginRequest;
import c4f.vannang.vaops.modules.identity.port.dto.RecordSuccessfulLoginRequest;
import c4f.vannang.vaops.modules.identity.port.dto.RegisterRequest;
import c4f.vannang.vaops.modules.identity.port.dto.UserAuthDto;
import c4f.vannang.vaops.modules.identity.port.dto.UserDto;

public interface IdentityUserAPIService {

  Optional<UserAuthDto> getUserForAuth(FindForAuthQuery query);

  UserDto verifyCredentials(String accountName, String rawPassword);

  void checkAvailableUser(CheckAvailableUserQuery query);

  void recordSuccessfulLogin(RecordSuccessfulLoginRequest command);

  void recordFailedLogin(RecordFailedLoginRequest command);

  UserDto register(RegisterRequest registerDto);

  Optional<UserDto> getUserById(FindByIdQuery query);
}
