package c4f.vannang.vaops.module.iam.internal.service;

import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateProfileCommand;

public interface UserProfileService {
  User getProfile(FindByIdCommand command);
  User updateProfile(UpdateProfileCommand command);
  void changePassword(ChangePasswordCommand command);
}
