package c4f.vannang.vaops.modules.identity.port.service;

import c4f.vannang.vaops.modules.identity.port.dto.ChangePasswordRequest;
import c4f.vannang.vaops.modules.identity.port.dto.FindByIdQuery;
import c4f.vannang.vaops.modules.identity.port.dto.UpdateProfileRequest;
import c4f.vannang.vaops.modules.identity.port.dto.UserDto;

public interface IdentityProfileAPIService {

  UserDto getProfile(FindByIdQuery query);

  UserDto updateProfile(UpdateProfileRequest request);

  void changePassword(ChangePasswordRequest request);
}
