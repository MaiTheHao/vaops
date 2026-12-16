package c4f.vannang.vaops.module.iam.port.service.impl;

import org.springframework.stereotype.Service;

import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.module.iam.port.dto.CheckAvailableUserQuery;
import c4f.vannang.vaops.module.iam.port.mapper.IdentityMapper;
import c4f.vannang.vaops.module.iam.port.service.IdentityUserAPIService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class IdentityUserAPIServiceImpl implements IdentityUserAPIService {

  private final UserService userService;
  private final IdentityMapper identityMapper;

  @Override
  public void checkAvailableUser(CheckAvailableUserQuery query) {
    CheckAvailableUserCommand internalQuery = identityMapper.toInternal(query);
    userService.checkAvailableUser(internalQuery);
  }
}
