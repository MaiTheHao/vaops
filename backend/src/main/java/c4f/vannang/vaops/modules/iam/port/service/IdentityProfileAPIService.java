package c4f.vannang.vaops.modules.iam.port.service;

import c4f.vannang.vaops.modules.iam.port.dto.ChangePasswordRequest;
import c4f.vannang.vaops.modules.iam.port.dto.FindByIdQuery;
import c4f.vannang.vaops.modules.iam.port.dto.UpdateProfileRequest;
import c4f.vannang.vaops.modules.iam.port.dto.UserDto;

public interface IdentityProfileAPIService {

  UserDto getProfile(FindByIdQuery query);

  UserDto updateProfile(UpdateProfileRequest request);

  void changePassword(ChangePasswordRequest request);
}
