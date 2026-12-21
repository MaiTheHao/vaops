package c4f.vannang.vaops.module.iam.internal.service;

import c4f.vannang.vaops.module.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ProfileDetails;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateProfileCommand;

public interface UserProfileService {
  ProfileDetails getProfile(FindByIdCommand command);
  ProfileDetails updateProfile(UpdateProfileCommand command);
  void changePassword(ChangePasswordCommand command);
}
