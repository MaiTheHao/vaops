package c4f.vannang.vaops.modules.identity.port.service.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import c4f.vannang.vaops.modules.identity.internal.domain.User;
import c4f.vannang.vaops.modules.identity.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.FindByAccountNameCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.RecordFailedLoginCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.RegisterCommand;
import c4f.vannang.vaops.modules.identity.internal.mapper.IdentityMapper;
import c4f.vannang.vaops.modules.identity.internal.service.UserService;
import c4f.vannang.vaops.modules.identity.port.dto.CheckAvailableUserQuery;
import c4f.vannang.vaops.modules.identity.port.dto.FindByIdQuery;
import c4f.vannang.vaops.modules.identity.port.dto.FindForAuthQuery;
import c4f.vannang.vaops.modules.identity.port.dto.RecordFailedLoginRequest;
import c4f.vannang.vaops.modules.identity.port.dto.RecordSuccessfulLoginRequest;
import c4f.vannang.vaops.modules.identity.port.dto.RegisterRequest;
import c4f.vannang.vaops.modules.identity.port.dto.UserAuthDto;
import c4f.vannang.vaops.modules.identity.port.dto.UserDto;
import c4f.vannang.vaops.modules.identity.port.mapper.UserDtoMapper;
import c4f.vannang.vaops.modules.identity.port.service.IdentityUserAPIService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class IdentityUserAPIServiceImpl implements IdentityUserAPIService {

  private final UserService userService;
  private final UserDtoMapper userDtoMapper;
  private final IdentityMapper identityMapper;

  @Override
  public Optional<UserAuthDto> getUserForAuth(FindForAuthQuery query) {
    FindByAccountNameCommand internalQuery = identityMapper.toInternal(query);
    return userService.findUserByAccountName(internalQuery)
        .map(userDtoMapper::toAuthDto);
  }

  @Override
  public UserDto verifyCredentials(String accountName, String rawPassword) {
    User user = userService.verifyCredentials(new FindByAccountNameCommand(accountName), rawPassword);
    return userDtoMapper.toDto(user);
  }

  @Override
  public void checkAvailableUser(CheckAvailableUserQuery query) {
    CheckAvailableUserCommand internalQuery = identityMapper.toInternal(query);
    userService.checkAvailableUser(internalQuery);
  }

  @Override
  public void recordSuccessfulLogin(RecordSuccessfulLoginRequest command) {
    RecordSuccessfulLoginCommand internalCommand = identityMapper.toInternal(command);
    userService.recordSuccessfulLogin(internalCommand);
  }

  @Override
  public void recordFailedLogin(RecordFailedLoginRequest command) {
    RecordFailedLoginCommand internalCommand = identityMapper.toInternal(command);
    userService.recordFailedLogin(internalCommand);
  }

  @Override
  @Transactional
  public UserDto register(RegisterRequest registerDto) {
    RegisterCommand internalCommand = identityMapper.toInternal(registerDto);
    User user = userService.register(internalCommand);
    return userDtoMapper.toDto(user);
  }

  @Override
  public Optional<UserDto> getUserById(FindByIdQuery query) {
    FindByIdCommand internalQuery = identityMapper.toInternal(query);
    return userService.findUserById(internalQuery)
        .map(userDtoMapper::toDto);
  }
}
