package c4f.vannang.vaops.module.iam.port.service.impl;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.port.mapper.IdentityMapper;
import c4f.vannang.vaops.module.iam.port.service.impl.IdentityUserAPIServiceImpl;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.module.iam.port.dto.CheckAvailableUserQuery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IdentityUserAPIServiceImplTest {

  @Mock
  private UserService userService;

  @Mock
  private IdentityMapper identityMapper;

  @InjectMocks
  private IdentityUserAPIServiceImpl identityUserService;

  @Test
  void checkAvailableUser_ShouldDelegateToUserService() {
    // given
    UUID userId = UUID.randomUUID();
    CheckAvailableUserQuery query = new CheckAvailableUserQuery(userId);
    CheckAvailableUserCommand internalQuery = new CheckAvailableUserCommand(userId);

    when(identityMapper.toInternal(query)).thenReturn(internalQuery);

    // when
    identityUserService.checkAvailableUser(query);

    // then
    verify(userService).checkAvailableUser(internalQuery);
  }
}
