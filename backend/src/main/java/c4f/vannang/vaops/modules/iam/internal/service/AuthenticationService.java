package c4f.vannang.vaops.modules.iam.internal.service;

import c4f.vannang.vaops.modules.iam.internal.dto.LoginCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.LoginCommandResult;
import c4f.vannang.vaops.modules.iam.internal.dto.LogoutCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.LogoutCommandResult;
import c4f.vannang.vaops.modules.iam.internal.dto.RefreshTokenCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.RefreshTokenCommandResult;
import c4f.vannang.vaops.modules.iam.internal.dto.RegisterCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.RegisterCommandResult;

public interface AuthenticationService {
  LoginCommandResult login(LoginCommand command);

  RegisterCommandResult register(RegisterCommand command);

  RefreshTokenCommandResult refreshToken(RefreshTokenCommand command);

  LogoutCommandResult logout(LogoutCommand command);
}
