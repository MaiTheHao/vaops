package c4f.vannang.vaops.modules.iam.internal.service;

import c4f.vannang.vaops.modules.iam.internal.domain.User;
import c4f.vannang.vaops.modules.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.UpdateProfileCommand;

public interface UserProfileService {
  User getProfile(FindByIdCommand command);
  User updateProfile(UpdateProfileCommand command);
  void changePassword(ChangePasswordCommand command);
}
